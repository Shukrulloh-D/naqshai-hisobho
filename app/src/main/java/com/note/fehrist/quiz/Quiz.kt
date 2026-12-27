package com.note.fehrist.quiz

import com.note.fehrist.data.AccountCatalog
import com.note.fehrist.data.AccountDomain
import com.note.fehrist.data.AppLanguage
import kotlin.random.Random

/**
 * Where wrong answers come from: EASY — other sections (clearly different), NORMAL — the same section,
 * HARD — the same group (almost identical). Not chosen by the user: see [Quiz.levelAfter].
 */
enum class QuizLevel { EASY, NORMAL, HARD }

/** NAME — a number is shown, pick the name; NUMBER — a name is shown, pick the number. */
enum class QuestionKind { NAME, NUMBER }

/** TRAIN — the answer is shown at once; EXAM — answers and the grade at the end; CARDS — recall, then flip. */
enum class QuizMode { TRAIN, EXAM, CARDS }

/** Which accounts are asked about, see [matches]. */
enum class QuizSource { ALL, NEW, MISTAKES, REVIEW, FAVORITES }

/** Account numbers "from" and "to"; an empty side has no limit. The beginning of a number is enough, see [contains]. */
data class NumberRange(val from: String, val to: String) {
    /** An incomplete number is a whole group: from 101 to 102 means 10100–10299. */
    operator fun contains(number: String): Boolean =
        (from.isEmpty() || number >= from.padEnd(number.length, '0')) && (to.isEmpty() || number <= to.padEnd(number.length, '9'))
}

data class QuizConfig(
    val domain: AccountDomain,
    /** Key of a top-level section, or null for the whole chart. */
    val section: String?,
    val size: Int,
    val source: QuizSource = QuizSource.ALL,
    val mode: QuizMode = QuizMode.TRAIN,
    /** An exam with a time limit, see [Quiz.examMinutes]. */
    val timed: Boolean = false,
    val range: NumberRange? = null,
) {
    /** Records are kept per set of settings; the format matches the web version. */
    val key: String
        get() {
            val exam = if (mode == QuizMode.EXAM) "exam|" else ""
            val numbers = range?.let { "|${it.from}-${it.to}" }.orEmpty()
            return "$exam${domain.code}|${section ?: "*"}|$size$numbers"
        }
}

data class Question(
    val kind: QuestionKind,
    val key: String,
    /** Answer options for every level: the level is known only when the question is reached. */
    val options: Map<QuizLevel, List<String>>,
)

data class QuizScore(val correct: Int, val total: Int) {
    val ratio: Double get() = if (total == 0) 0.0 else correct.toDouble() / total
}

/** The same rules as the web version (src/features/quiz/model in naqshai-hisobho-web). */
object Quiz {
    const val OPTIONS_PER_QUESTION = 4
    val SIZES = listOf(10, 20, 30, 50)

    /** "All" is offered only up to this many accounts: more is not one sitting. */
    const val MAX_SIZE = 100

    /** Right answers in a row that make the next question harder. */
    const val STREAK_TO_LEVEL_UP = 3

    /** Accounts that can be asked about: a real number (not a range) and a name in the current language. */
    fun pool(
        catalog: AccountCatalog,
        domain: AccountDomain,
        section: String?,
        language: AppLanguage,
    ): List<AccountCatalog.Entry> = catalog.entries(domain).filter {
        '–' !in it.account.number && it.account.name[language].isNotBlank() &&
            (section == null || it.root.account.key == section)
    }

    /** Sizes offered for [count] accounts. The last one is all of them, if that is at most [MAX_SIZE]. */
    fun sizesFor(count: Int): List<Int> = SIZES.filter { it < count } + if (count <= MAX_SIZE) listOf(count) else emptyList()

    /**
     * [keys] limits the questions to these accounts (a range, mistakes, favorites), while wrong options still come from
     * the whole section. [only] repeats exactly these questions.
     */
    fun generate(
        catalog: AccountCatalog,
        config: QuizConfig,
        language: AppLanguage,
        random: Random = Random.Default,
        keys: Set<String>? = null,
        only: List<Question>? = null,
    ): List<Question> {
        val pool = pool(catalog, config.domain, config.section, language)
        if (pool.size < OPTIONS_PER_QUESTION) return emptyList()

        val nameOf = { e: AccountCatalog.Entry -> AccountCatalog.normalize(e.account.name[language]) }
        val nameCount = pool.groupingBy(nameOf).eachCount()
        // "Other expenses" appears in many groups: a number can't be guessed from such a name.
        val hasUniqueName = { e: AccountCatalog.Entry -> nameCount[nameOf(e)] == 1 }

        val targets: List<Pair<AccountCatalog.Entry, QuestionKind>> = only?.mapNotNull { q ->
            catalog.find(q.key)?.let { it to q.kind }
        } ?: pool.filter { keys == null || it.account.key in keys }.shuffled(random).take(config.size).map { entry ->
            entry to if (random.nextBoolean() && hasUniqueName(entry)) QuestionKind.NUMBER else QuestionKind.NAME
        }

        // Walking up to the root for every pair of accounts would be slow on the 2600 Islamic ones.
        val byRoot = pool.groupBy { it.root }
        val byParent = pool.groupBy { it.parent }

        return targets.map { (entry, kind) ->
            val root = entry.root
            val section = byRoot[root].orEmpty()
            val group = byParent[entry.parent].orEmpty()
            val options = QuizLevel.entries.associateWith { level ->
                // Tried in order until three wrong answers are found.
                val tiers = when (level) {
                    QuizLevel.EASY -> sequenceOf({ byRoot.filterKeys { it !== root }.values.flatten() }, { pool - group.toSet() }, { pool })
                    QuizLevel.NORMAL -> sequenceOf({ section - group.toSet() }, { section }, { pool })
                    QuizLevel.HARD -> sequenceOf({ group }, { section }, { pool })
                }
                (listOf(entry) + distractors(entry, tiers, kind, nameOf, random)).shuffled(random).map { it.account.key }
            }
            Question(kind, entry.account.key, options)
        }
    }

    private fun distractors(
        entry: AccountCatalog.Entry,
        tiers: Sequence<() -> List<AccountCatalog.Entry>>,
        kind: QuestionKind,
        nameOf: (AccountCatalog.Entry) -> String,
        random: Random,
    ): List<AccountCatalog.Entry> {
        val label = { e: AccountCatalog.Entry -> if (kind == QuestionKind.NAME) nameOf(e) else e.account.number }
        val used = mutableSetOf(label(entry))
        val result = mutableListOf<AccountCatalog.Entry>()
        for (tier in tiers) {
            for (e in tier().shuffled(random)) {
                if (result.size == OPTIONS_PER_QUESTION - 1) return result
                if (used.add(label(e))) result.add(e)
            }
        }
        return result
    }

    /**
     * Difficulty of the next question: starts easy, [STREAK_TO_LEVEL_UP] right answers in a row raise it,
     * a mistake lowers it. An answer given with the 50/50 hint doesn't count towards the streak.
     */
    fun levelAfter(questions: List<Question>, answers: List<String?>, hinted: Set<Int>): QuizLevel {
        var level = 0
        var streak = 0
        answers.forEachIndexed { i, answer ->
            if (answer != questions[i].key) {
                level = maxOf(level - 1, 0)
                streak = 0
            } else if (i !in hinted && ++streak == STREAK_TO_LEVEL_UP) {
                level = minOf(level + 1, QuizLevel.entries.lastIndex)
                streak = 0
            }
        }
        return QuizLevel.entries[level]
    }

    /** How many of the last answers in a row are right. */
    fun streak(questions: List<Question>, answers: List<String?>): Int =
        answers.indices.reversed().takeWhile { answers[it] == questions[it].key }.size

    /** Half a minute per question. */
    fun examMinutes(questions: Int): Int = maxOf(1, (questions + 1) / 2)

    /** The five-point grade for a share of right answers. */
    fun grade(percent: Int): Int = when {
        percent >= 86 -> 5
        percent >= 71 -> 4
        percent >= 56 -> 3
        else -> 2
    }

    fun countCorrect(questions: List<Question>, answers: List<String?>): Int =
        questions.indices.count { it < answers.size && answers[it] == questions[it].key }

    /** The two wrong options removed by the 50/50 hint. */
    fun pickHidden(options: List<String>, right: String, random: Random = Random.Default): List<String> {
        val wrong = options.filter { it != right }.toMutableList()
        wrong.removeAt(random.nextInt(wrong.size))
        return wrong
    }

    /** A better share of right answers, or the same share on a longer quiz. */
    fun isBetter(result: QuizScore, best: QuizScore?): Boolean =
        best == null || result.ratio > best.ratio || (result.ratio == best.ratio && result.total > best.total)
}

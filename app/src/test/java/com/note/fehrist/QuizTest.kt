package com.note.fehrist

import com.note.fehrist.data.AccountCatalog
import com.note.fehrist.data.AccountDomain
import com.note.fehrist.data.AppLanguage
import com.note.fehrist.quiz.Memory
import com.note.fehrist.quiz.NumberRange
import com.note.fehrist.quiz.Question
import com.note.fehrist.quiz.QuestionKind
import com.note.fehrist.quiz.Quiz
import com.note.fehrist.quiz.QuizConfig
import com.note.fehrist.quiz.QuizLevel
import com.note.fehrist.quiz.QuizMode
import com.note.fehrist.quiz.QuizProgress
import com.note.fehrist.quiz.QuizScore
import com.note.fehrist.quiz.QuizSource
import com.note.fehrist.quiz.QuizState
import com.note.fehrist.quiz.dayNumber
import com.note.fehrist.quiz.matches
import com.note.fehrist.quiz.memoryAfter
import com.note.fehrist.quiz.plainWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class QuizTest {

    private val catalog = AccountCatalog(AccountCatalog.parse(File("src/main/assets/accounts.json").readText()))

    private fun config(domain: AccountDomain = AccountDomain.CREDIT) = QuizConfig(domain, null, 20)

    @Test
    fun everyQuestionHasFourDistinctOptionsWithTheAnswer() {
        for (domain in AccountDomain.entries) for (language in AppLanguage.entries) {
            val questions = Quiz.generate(catalog, config(domain), language, Random(42))
            assertEquals("$domain $language", 20, questions.size)
            assertEquals(20, questions.map { it.key }.distinct().size)
            for (q in questions) for (level in QuizLevel.entries) {
                val options = q.options.getValue(level)
                assertEquals(Quiz.OPTIONS_PER_QUESTION, options.size)
                assertTrue(q.key in options)
                val labels = options.map {
                    val account = catalog.find(it)!!.account
                    if (q.kind == QuestionKind.NAME) AccountCatalog.normalize(account.name[language]) else account.number
                }
                assertEquals("same label twice in $q at $level", 4, labels.distinct().size)
            }
        }
    }

    @Test
    fun rangesAreNeverAsked() {
        val pool = Quiz.pool(catalog, AccountDomain.ISLAMIC, null, AppLanguage.RU)
        assertTrue(pool.size > 100)
        assertFalse(pool.any { '–' in it.account.number })
    }

    @Test
    fun hardLevelTakesWrongAnswersFromTheSameGroupWhenPossible() {
        val questions = Quiz.generate(catalog, config(), AppLanguage.RU, Random(1))
        val sameGroup = questions.sumOf { q ->
            val parent = catalog.find(q.key)!!.parent
            q.options.getValue(QuizLevel.HARD).count { it != q.key && catalog.find(it)!!.parent === parent }
        }
        // Most wrong answers come from the same group (small groups borrow from the section).
        assertTrue(sameGroup > questions.size)
    }

    @Test
    fun retryUsesOnlyTheGivenQuestions() {
        val first = Quiz.generate(catalog, config(), AppLanguage.TJ, Random(7)).take(3)
        val retry = Quiz.generate(catalog, config(), AppLanguage.TJ, Random(8), only = first)
        assertEquals(first.map { it.key to it.kind }, retry.map { it.key to it.kind })
    }

    @Test
    fun hintRemovesTwoWrongOptions() {
        repeat(10) {
            val hidden = Quiz.pickHidden(listOf("b", "a", "c", "d"), "a", Random(it))
            assertEquals(2, hidden.size)
            assertFalse("a" in hidden)
        }
    }

    @Test
    fun easyLevelTakesWrongAnswersFromOtherSections() {
        for (q in Quiz.generate(catalog, config(), AppLanguage.RU, Random(1))) {
            val root = catalog.find(q.key)!!.root
            assertTrue(q.options.getValue(QuizLevel.EASY).all { it == q.key || catalog.find(it)!!.root !== root })
        }
    }

    @Test
    fun sizesEndWithAllAccountsWhenThereAreFew() {
        assertEquals(listOf(1), Quiz.sizesFor(1))
        assertEquals(listOf(10), Quiz.sizesFor(10))
        assertEquals(listOf(10, 20, 25), Quiz.sizesFor(25))
        assertEquals(Quiz.SIZES + 100, Quiz.sizesFor(100))
        assertEquals(Quiz.SIZES, Quiz.sizesFor(101))
        assertEquals(Quiz.SIZES, Quiz.sizesFor(2647))
    }

    @Test
    fun mistakesAndFavoritesAskOnlyAboutTheirAccounts() {
        val keys = setOf("credit:10101", "credit:10103", "budget:111141")
        val questions = Quiz.generate(catalog, config(), AppLanguage.RU, Random(2), keys = keys)
        assertEquals(setOf("credit:10101", "credit:10103"), questions.map { it.key }.toSet())
        assertTrue(questions.all { q -> q.options.values.all { it.distinct().size == Quiz.OPTIONS_PER_QUESTION && q.key in it } })
        assertTrue(Quiz.generate(catalog, config(), AppLanguage.RU, keys = emptySet()).isEmpty())
    }

    @Test
    fun rangeTakesWholeGroupsFromTheBeginningOfANumber() {
        val numbers = listOf("10100", "10101", "10299", "10300", "20100")
        fun pick(from: String, to: String) = numbers.filter { it in NumberRange(from, to) }
        assertEquals(listOf("10101", "10299", "10300"), pick("10101", "10300"))
        assertEquals(listOf("10100", "10101", "10299"), pick("101", "102"))
        assertEquals(listOf("10300", "20100"), pick("10300", ""))
        assertEquals(listOf("10100"), pick("", "10100"))
        assertTrue(pick("20100", "10100").isEmpty())
    }

    @Test
    fun memoryBringsAnAccountBackLessAndLessOften() {
        val wrong = memoryAfter(null, right = false, hinted = false, today = 10)
        assertEquals(Memory(0, 10), wrong)
        assertEquals(wrong, memoryAfter(wrong, right = true, hinted = true, today = 10))
        val first = memoryAfter(wrong, right = true, hinted = false, today = 10)
        assertEquals(Memory(1, 11), first)
        // Too early: nothing changes. In time: the next step.
        assertEquals(first, memoryAfter(first, right = true, hinted = false, today = 10))
        assertEquals(Memory(2, 14), memoryAfter(first, right = true, hinted = false, today = 11))
        assertEquals(Memory(6, 110), memoryAfter(Memory(6, 20), right = true, hinted = false, today = 20))
        assertEquals(Memory(0, 11), memoryAfter(first, right = false, hinted = false, today = 11))
    }

    @Test
    fun sourcesFollowTheMemory() {
        val memory = mapOf("wrong" to Memory(0, 5), "due" to Memory(1, 10), "later" to Memory(2, 11))
        fun pick(source: QuizSource) = listOf("new", "wrong", "due", "later").filter { source.matches(it, memory, setOf("later"), 10) }
        assertEquals(4, pick(QuizSource.ALL).size)
        assertEquals(listOf("new"), pick(QuizSource.NEW))
        assertEquals(listOf("wrong"), pick(QuizSource.MISTAKES))
        assertEquals(listOf("due"), pick(QuizSource.REVIEW))
        assertEquals(listOf("later"), pick(QuizSource.FAVORITES))
    }

    @Test
    fun aNewDayStartsAtLocalMidnight() {
        val dushanbe = java.util.TimeZone.getTimeZone("GMT+5")
        val midnight = 19 * 3_600_000L
        assertEquals(0, dayNumber(midnight - 1, dushanbe))
        assertEquals(1, dayNumber(midnight, dushanbe))
    }

    private fun progress(mode: QuizMode) =
        QuizProgress(config().copy(mode = mode), Quiz.generate(catalog, config().copy(size = 3), AppLanguage.RU, Random(3)), startedAt = 0)

    @Test
    fun examCountsUnansweredQuestionsAndLetsAnswersChange() {
        val exam = progress(QuizMode.EXAM)
        assertFalse(exam.started)
        val key = exam.questions[1].key
        val answered = exam.withAnswer(1, "x").withAnswer(1, key)
        assertEquals(listOf(null, key, null), answered.answers)
        assertTrue(answered.isRight(1))
        assertEquals(listOf(0, 1, 2), answered.scored)
        assertEquals(exam.questions[0].options[QuizLevel.NORMAL], exam.options(0))
        assertEquals(5, Quiz.examMinutes(10))
        assertEquals(1, Quiz.examMinutes(1))
        assertEquals(listOf(2, 3, 4, 5), listOf(55, 56, 71, 86).map(Quiz::grade))
    }

    @Test
    fun unknownCardComesBackButOnlyTheFirstTryCounts() {
        var cards = QuizState.Cards(progress(QuizMode.CARDS), listOf(0, 1, 2))
        cards = cards.graded(false)
        assertEquals(listOf(1, 2, 0), cards.queue)
        assertEquals(listOf(0), cards.progress.scored)
        repeat(3) { cards = cards.graded(true) }
        assertTrue(cards.queue.isEmpty())
        assertEquals(listOf(1, 2), cards.progress.scored.filter(cards.progress::isRight))
    }

    @Test
    fun plainWordsCoverEverySection() {
        for (domain in AccountDomain.entries) for (section in catalog.sections(domain)) {
            assertTrue(section.account.key, plainWords(section) != null)
        }
    }

    @Test
    fun streakCountsTheLastRightAnswers() {
        val questions = List(5) { question("a") }
        assertEquals(0, Quiz.streak(questions, emptyList()))
        assertEquals(3, Quiz.streak(questions, listOf("a", "a", "a")))
        assertEquals(0, Quiz.streak(questions, listOf("a", "a", "x")))
        assertEquals(2, Quiz.streak(questions, listOf("a", "x", "a", "a")))
    }

    @Test
    fun everySectionGivesACompleteQuiz() {
        for (domain in AccountDomain.entries) for (section in catalog.sections(domain)) {
            val key = section.account.key
            val poolSize = Quiz.pool(catalog, domain, key, AppLanguage.TJ).size
            if (poolSize < Quiz.OPTIONS_PER_QUESTION) continue
            val size = minOf(poolSize, Quiz.MAX_SIZE)
            val questions = Quiz.generate(catalog, QuizConfig(domain, key, size), AppLanguage.TJ, Random(5))
            assertEquals(key, size, questions.size)
            assertTrue(key, questions.all { q -> q.options.values.all { it.size == Quiz.OPTIONS_PER_QUESTION && q.key in it } })
        }
    }

    private fun question(key: String) = Question(QuestionKind.NAME, key, emptyMap())

    @Test
    fun levelFollowsTheAnswers() {
        val questions = List(12) { question("a") }
        // "+" right, "-" wrong, "h" right with the hint.
        fun level(answers: String) = Quiz.levelAfter(
            questions,
            answers.map { if (it == '-') "x" else "a" },
            answers.indices.filter { answers[it] == 'h' }.toSet(),
        )
        assertEquals(QuizLevel.EASY, level(""))
        assertEquals(QuizLevel.EASY, level("++"))
        assertEquals(QuizLevel.NORMAL, level("+++"))
        assertEquals(QuizLevel.NORMAL, level("+++++"))
        assertEquals(QuizLevel.HARD, level("++++++"))
        assertEquals(QuizLevel.HARD, level("+++++++++"))
        assertEquals(QuizLevel.NORMAL, level("++++++-"))
        assertEquals(QuizLevel.EASY, level("++-+"))
        assertEquals(QuizLevel.EASY, level("---"))
        assertEquals(QuizLevel.EASY, level("++h"))
        assertEquals(QuizLevel.NORMAL, level("++h+"))
    }

    @Test
    fun recordsAndScoring() {
        assertTrue(Quiz.isBetter(QuizScore(5, 10), null))
        assertTrue(Quiz.isBetter(QuizScore(8, 10), QuizScore(7, 10)))
        assertTrue(Quiz.isBetter(QuizScore(20, 20), QuizScore(10, 10)))
        assertFalse(Quiz.isBetter(QuizScore(7, 10), QuizScore(7, 10)))
        val q = listOf(question("a"), question("b"))
        assertEquals(1, Quiz.countCorrect(q, listOf("a", "x")))
        assertEquals(1, Quiz.countCorrect(q, listOf("a")))
        assertEquals("credit|*|10", QuizConfig(AccountDomain.CREDIT, null, 10).key)
        val exam = QuizConfig(AccountDomain.CREDIT, null, 10, mode = QuizMode.EXAM, range = NumberRange("101", ""))
        assertEquals("exam|credit|*|10|101-", exam.key)
    }
}

package com.note.fehrist.data.search

import com.note.fehrist.data.AccountCatalog
import com.note.fehrist.data.AppLanguage
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/** Найденные счета и [marks] — слова счетов, которые совпали с запросом: их подсвечивает список. */
class SearchResult(val entries: List<AccountCatalog.Entry>, val marks: Set<String> = emptySet())

// Насколько слово счета похоже на слово запроса.
private const val EXACT = 1.0
private const val SAME_STEM = 0.95
private const val PREFIX = 0.9
private const val RELATED = 0.8
private const val SYNONYM = 0.75
private const val TYPO = 0.6
private const val INSIDE = 0.45

// Где слово нашлось.
private const val NAME = 1.0
private const val OTHER_NAME = 0.85
private const val ANCESTOR = 0.4
private const val DESCRIPTION = 0.25

private const val RARE = 5

/** Служебные слова не должны влиять на поиск: «куда записать бензин» = «бензин». */
private val STOP_WORDS = (
    "в во на по и или для за от из с со к ко о об у при до не что где куда как какой какая какие это мне " +
        "записать провести отнести учесть учитывать купил купили купить покупку " +
        "бо аз дар ба барои ва е ки кадом кучо the a an of for to in on and or by with how where"
    ).split(' ').toSet()

private class IntList {
    var values = IntArray(4)
    var size = 0

    /** Счета добавляются по порядку, поэтому повтор — это всегда последнее значение. */
    fun addOnce(value: Int) {
        if (size > 0 && values[size - 1] == value) return
        if (size == values.size) values = values.copyOf(size * 2)
        values[size++] = value
    }

    inline fun forEach(action: (Int) -> Unit) {
        for (i in 0 until size) action(values[i])
    }
}

private class Word(val text: String, val stem: String, val language: AppLanguage) {
    /** Счета, у которых слово в названии и в описании. */
    val names = IntList()
    val descriptions = IntList()
}

/** Оценивает, насколько слово счета подходит; 0 — не подходит. */
private fun interface Matcher {
    fun quality(word: Word): Double
}

/** Одно понятие запроса: слово или устойчивое выражение вроде «заработная плата». */
private class Term(
    /** Лучшая оценка каждого счета по его собственному тексту. */
    val own: FloatArray,
    /** То же с учетом групп, в которые входит счет. */
    val inherited: FloatArray,
    /** Редкое слово важнее частого. */
    val weight: Double,
)

/**
 * Индекс одного плана: слово → счета. Запрос сверяется со словарем (тысячи слов), а не с текстами (мегабайты).
 * Порт search-index.ts из веб-версии: те же оценки и тот же порядок. После создания не меняется.
 */
internal class SearchIndex(private val entries: List<AccountCatalog.Entry>) {

    private val words = ArrayList<Word>()
    private val parents: IntArray
    private val nameLengths = AppLanguage.entries.associateWith { IntArray(entries.size) }
    private val firstWords = AppLanguage.entries.associateWith { Array(entries.size) { "" } }

    init {
        val position = HashMap<AccountCatalog.Entry, Int>()
        entries.forEachIndexed { i, entry -> position[entry] = i }
        parents = IntArray(entries.size) { i -> entries[i].parent?.let { position.getValue(it) } ?: -1 }

        for (language in AppLanguage.entries) {
            val vocabulary = LinkedHashMap<String, Word>()
            fun word(text: String) = vocabulary.getOrPut(text) { Word(text, stemOf(text, language), language) }
            entries.forEachIndexed { i, entry ->
                val name = wordsOf(entry.account.name[language])
                nameLengths.getValue(language)[i] = name.size
                firstWords.getValue(language)[i] = name.firstOrNull().orEmpty()
                name.forEach { word(it).names.addOnce(i) }
                wordsOf(entry.account.description[language]).forEach { word(it).descriptions.addOnce(i) }
            }
            words += vocabulary.values
        }
    }

    fun search(query: String, language: AppLanguage): SearchResult {
        searchNumber(query)?.let { return SearchResult(it) }

        val found = searchWords(query, language)
        if (found.isNotEmpty) return if (found.complete) found.result else searchWords(query, language, withTypos = true).result
        val respelled = respell(query)
        for (variant in respelled) {
            val other = searchWords(variant, language)
            if (other.isNotEmpty) return other.result
        }
        // Опечатки — последними: пока слово находится как есть, похожие слова только мешают.
        val variants = if (hasLatin(query)) listOf(query) + respelled.take(1) else listOf(query)
        for (variant in variants) {
            val other = searchWords(variant, language, withTypos = true)
            if (other.isNotEmpty) return other.result
        }
        return found.result
    }

    /** Порядок: начало номера, затем номер в любом месте. Внутри — порядок плана. Null, если это не номер. */
    private fun searchNumber(query: String): List<AccountCatalog.Entry>? {
        val digits = query.filterNot { it.isWhitespace() || it in ".-–—" }
        if (digits.isEmpty() || digits.any { it !in '0'..'9' }) return null
        val (starts, others) = entries.partition { it.account.number.startsWith(digits) }
        val found = starts + others.filter { digits in it.account.number }
        if (found.isNotEmpty()) return found
        // Лицевой счет банка начинается с балансового: 10101972… → 10101.
        // Последние цифры могут быть и просто лишними, поэтому отбрасываем их по одной.
        for (length in digits.length - 1 downTo 3) {
            val head = digits.take(length)
            val near = entries.filter { it.account.number.startsWith(head) }
            if (near.isNotEmpty()) return near
        }
        return emptyList()
    }

    private class Found(val result: SearchResult, val complete: Boolean) {
        val isNotEmpty get() = result.entries.isNotEmpty()
    }

    private fun searchWords(query: String, language: AppLanguage, withTypos: Boolean = false): Found {
        val marks = HashSet<String>()
        var groups = splitTerms(wordsOf(query.replace("з/п", "зп", ignoreCase = true)))
        groups = groups.filter { it.size > 1 || it[0] !in STOP_WORDS }.ifEmpty { groups }
        // «счет касса» — человек ищет кассу, а не слово «счет».
        if (groups.size > 1 && groups[0].singleOrNull().let { it == "счет" || it == "хисоб" }) groups = groups.drop(1)

        val terms = groups.map { matchTerm(it, language, withTypos, marks) }.filter { it.weight > 0 }
        val ranked = rank(terms, groups.sumOf { it.size }, language, marks)
        return Found(SearchResult(ranked.map { entries[it] }, marks), complete = terms.size == groups.size)
    }

    /** «заработная плата отпуск» → [заработная плата] [отпуск] */
    private fun splitTerms(words: List<String>): List<List<String>> {
        val terms = ArrayList<List<String>>()
        var i = 0
        while (i < words.size) {
            val length = intArrayOf(3, 2).firstOrNull { n ->
                i + n <= words.size && meaningsOf(words.subList(i, i + n)).isNotEmpty()
            } ?: 1
            terms += words.subList(i, i + length)
            i += length
        }
        return terms
    }

    private fun meaningsOf(term: List<String>): List<String> = SYNONYM_RULES
        .filter { rule -> rule.says.size == term.size && rule.says.indices.all { isSameWord(rule.says[it], term[it]) } }
        .flatMap { it.means }

    private fun matchTerm(words: List<String>, language: AppLanguage, withTypos: Boolean, marks: MutableSet<String>): Term {
        var own = matchAll(words.map(::asTyped), language, marks)
        val first = words[0]
        // «касса 101» — слово вместе с началом номера.
        if (first.all { it in '0'..'9' }) {
            entries.forEachIndexed { i, entry -> if (entry.account.number.startsWith(first)) own[i] = EXACT.toFloat() }
        }
        var meanings = meaningsOf(words)

        val hits = own.count { it > 0 }
        // Слово почти не встречается и только похоже на настоящее — возможно, это опечатка: «кредет», «дебеторская».
        val doubtful = hits in 1..RARE && own.none { it.toDouble() > RELATED }
        if (words.size == 1 && meanings.isEmpty() && (doubtful || (withTypos && hits == 0))) {
            val fixed = fixTypo(first)
            own = maxOf(own, matchAll(listOf(Matcher { if (it.text in fixed) TYPO else 0.0 }), language, marks))
            meanings = SYNONYM_RULES.filter { it.says.size == 1 && it.says[0] in fixed }.flatMap { it.means }
        }

        for (phrase in meanings) {
            own = maxOf(own, matchAll(phrase.split(' ').map(::asSynonym), language, marks, namesOnly = true))
        }

        val inherited = own.copyOf()
        // Родитель всегда стоит в плане раньше своих счетов, поэтому хватает одного прохода.
        parents.forEachIndexed { i, parent ->
            if (parent >= 0) {
                inherited[i] = max(own[i].toDouble(), min(inherited[parent].toDouble(), 1.0) * ANCESTOR).toFloat()
            }
        }
        val matched = own.count { it > 0 }
        return Term(own, inherited, weight = if (matched > 0) ln(1 + entries.size.toDouble() / matched) else 0.0)
    }

    /** Счет подходит, если в нем есть все слова. Оценка — средняя по словам. */
    private fun matchAll(
        matchers: List<Matcher>,
        language: AppLanguage,
        marks: MutableSet<String>,
        namesOnly: Boolean = false,
    ): FloatArray {
        val total = FloatArray(entries.size)
        val matched = ArrayList<String>()
        matchers.forEachIndexed { step, matcher ->
            val scores = FloatArray(entries.size)
            for (word in words) {
                val quality = matcher.quality(word)
                if (quality == 0.0) continue
                matched += word.text
                val inName = (quality * if (word.language == language) NAME else OTHER_NAME).toFloat()
                word.names.forEach { if (inName > scores[it]) scores[it] = inName }
                if (namesOnly) continue
                val inDescription = (quality * DESCRIPTION).toFloat()
                word.descriptions.forEach { if (inDescription > scores[it]) scores[it] = inDescription }
            }
            for (i in total.indices) {
                total[i] = if (step == 0) scores[i] else if (total[i] > 0 && scores[i] > 0) total[i] + scores[i] else 0f
            }
        }
        if (total.any { it > 0 }) marks += matched
        for (i in total.indices) total[i] /= matchers.size
        return total
    }

    private fun fixTypo(typed: String): Set<String> {
        var best = typosAllowed(typed)
        if (best == 0) return emptySet()
        val fixed = HashSet<String>()
        val stem = stemOf(typed, AppLanguage.RU)
        // Короткое слово сверяем целиком и только на ту же букву, иначе похожим окажется что угодно.
        val short = typed.length < 6

        fun check(word: String) {
            if (word.length < 3 || word.startsWith(typed) || (short && word[0] != typed[0])) return
            val whole = typoDistance(typed, word, best, short)
            val distance = if (short) whole else min(whole, typoDistance(stem, word, if (stem.length < 5) 0 else best))
            if (distance > best) return
            if (distance < best) fixed.clear()
            best = distance
            fixed += word
        }
        words.forEach { check(it.text) }
        SYNONYM_RULES.forEach { if (it.says.size == 1) check(it.says[0]) }
        return fixed
    }

    private class Candidate(val index: Int, val covered: Double, val score: Long)

    private fun rank(terms: List<Term>, queryLength: Int, language: AppLanguage, marks: Set<String>): List<Int> {
        if (terms.isEmpty()) return emptyList()
        // Слово из названия группы засчитываем, только если ни один счет не содержит все слова сам.
        val complete = entries.indices.any { i -> terms.all { it.own[i] > 0 } }
        val lengths = nameLengths.getValue(language)
        val starts = firstWords.getValue(language)
        val candidates = ArrayList<Candidate>()
        for (i in entries.indices) {
            if (terms.none { it.own[i] > 0 }) continue
            var covered = 0.0
            var score = 0.0
            for (term in terms) {
                val value = (if (complete) term.own else term.inherited)[i]
                if (value > 0) covered += term.weight
                score += value
            }
            score /= terms.size
            // Чем короче название, тем точнее попадание: «Бензин» выше, чем «Налог на бензин и масла».
            if (score >= SYNONYM * OTHER_NAME) {
                score += 0.2 / (1 + max(0, lengths[i] - queryLength))
                if (starts[i] in marks) score += 0.1
            }
            candidates += Candidate(i, covered, Math.round(score * 20))
        }
        // Если всех слов вместе нет нигде, остаются счета, где нашлись самые важные из них.
        val bestCovered = candidates.maxOfOrNull { it.covered } ?: return emptyList()
        return candidates
            .filter { it.covered >= bestCovered - 1e-6 }
            .sortedByDescending { it.score } // сортировка стабильна: при равенстве остается порядок плана
            .map { it.index }
    }
}

private fun maxOf(a: FloatArray, b: FloatArray) = FloatArray(a.size) { max(a[it], b[it]) }

private fun isSameWord(a: String, b: String): Boolean =
    a == b || AppLanguage.entries.any { stemOf(a, it) == stemOf(b, it) }

private fun asTyped(typed: String): Matcher {
    val stems = AppLanguage.entries.associateWith { stemOf(typed, it) }
    return Matcher { word ->
        val own = stems.getValue(word.language)
        when {
            word.text == typed -> EXACT
            word.stem == own -> SAME_STEM
            word.text.startsWith(typed) -> PREFIX
            own.length >= 4 && (word.text.startsWith(own) || isRelated(word.stem, own)) -> RELATED
            typed.length >= 4 && typed in word.text -> INSIDE
            else -> 0.0
        }
    }
}

private fun asSynonym(pattern: String): Matcher {
    if (pattern.endsWith('*')) {
        val start = pattern.dropLast(1)
        return Matcher { if (it.language == AppLanguage.RU && it.text.startsWith(start)) SYNONYM else 0.0 }
    }
    val stem = stemOf(pattern, AppLanguage.RU)
    return Matcher { if (it.language == AppLanguage.RU && (it.text == pattern || it.stem == stem)) SYNONYM else 0.0 }
}

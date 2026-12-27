package com.note.fehrist.data.search

import com.note.fehrist.data.AccountCatalog
import com.note.fehrist.data.AppLanguage

// Чистые функции над словами. Порт src/entities/account/model/search/text.ts из веб-версии.

/** Слова текста в нормальной форме: «Ҳисоби (нақд)» → [хисоби, накд]. */
internal fun wordsOf(text: String): List<String> {
    val normal = AccountCatalog.normalize(text)
    val words = ArrayList<String>()
    var start = -1
    for (i in 0..normal.length) {
        val inWord = i < normal.length && normal[i].isLetterOrDigit()
        if (inWord && start < 0) start = i
        if (!inWord && start >= 0) {
            words += normal.substring(start, i)
            start = -1
        }
    }
    return words
}

private fun endings(list: String) = list.split(' ').sortedByDescending { it.length }

private val ENDINGS = mapOf(
    AppLanguage.RU to endings(
        "иями ями ами иях ях ах иям ям ам ием ией ого его ому ему ыми ими ую юю ая яя ое ее ые ие ый ий ой ых их " +
            "ым им ом ем ей ов ев ия ии ию а я о е ы и у ю ь й"
    ),
    AppLanguage.TJ to endings("хояшон хоямон хои хоро хою хо ро и у ю"),
    AppLanguage.EN to endings("ations ation ings ing ies ed es s y e"),
)
private const val MIN_STEM = 3

/** Основа слова без окончания: «кассе», «кассу», «касса» → «касс». */
internal fun stemOf(word: String, language: AppLanguage): String {
    val ending = ENDINGS.getValue(language).firstOrNull { word.endsWith(it) } ?: return word
    return if (word.length - ending.length >= MIN_STEM) word.dropLast(ending.length) else word
}

/** Однокоренные слова с разными суффиксами: «командировк-а» и «командировочн-ые». */
internal fun isRelated(a: String, b: String): Boolean {
    val shorter = minOf(a.length, b.length)
    val common = a.commonPrefixWith(b).length
    return common >= 5 && common.toDouble() / shorter > 0.75 && maxOf(a.length, b.length) - common <= 3
}

/** Сколько опечаток прощаем: в коротких словах ни одной, иначе «банк» нашел бы «бланк». */
internal fun typosAllowed(word: String): Int = when {
    word.length < 4 -> 0
    word.length < 7 -> 1
    else -> 2
}

internal const val TOO_FAR = Int.MAX_VALUE

/**
 * Расстояние Дамерау — Левенштейна от [query] до [word] или до любого начала [word]: человек мог не допечатать.
 * [whole] — сравнивать только со словом целиком. [TOO_FAR], если опечаток больше [limit].
 */
internal fun typoDistance(query: String, word: String, limit: Int, whole: Boolean = false): Int {
    if (word.length < query.length - limit) return TOO_FAR
    val width = minOf(word.length, query.length + limit)
    var beforePrevious = IntArray(width + 1)
    var previous = IntArray(width + 1) { it }
    var current = IntArray(width + 1)
    for (i in 1..query.length) {
        current[0] = i
        var best = i
        for (j in 1..width) {
            val replace = previous[j - 1] + if (query[i - 1] == word[j - 1]) 0 else 1
            var value = minOf(previous[j] + 1, current[j - 1] + 1, replace)
            // Две буквы местами: «зарлпата».
            if (i > 1 && j > 1 && query[i - 1] == word[j - 2] && query[i - 2] == word[j - 1]) {
                value = minOf(value, beforePrevious[j - 2] + 1)
            }
            current[j] = value
            best = minOf(best, value)
        }
        if (best > limit) return TOO_FAR
        val reused = beforePrevious
        beforePrevious = previous
        previous = current
        current = reused
    }
    val result = if (!whole) previous.min() else if (word.length > width) TOO_FAR else previous[width]
    return if (result > limit) TOO_FAR else result
}

private const val LATIN_KEYS = "qwertyuiop[]asdfghjkl;'zxcvbnm,.`"
private const val RUSSIAN_KEYS = "йцукенгшщзхъфывапролджэячсмитьбюе"

private fun swapKeys(text: String, from: String, to: String): String =
    text.map { to.getOrNull(from.indexOf(it)) ?: it }.joinToString("")

private val TRANSLIT: List<Pair<String, Char>> = listOf(
    "shch" to 'щ', "sch" to 'щ', "yo" to 'е', "zh" to 'ж', "kh" to 'х', "gh" to 'г',
    "ts" to 'ц', "ch" to 'ч', "sh" to 'ш', "yu" to 'ю', "ya" to 'я',
) + "абцдефгхичклмнопкрстуввхиз".mapIndexed { i, cyrillic -> ('a' + i).toString() to cyrillic }

private fun toCyrillic(text: String): String = buildString {
    var i = 0
    while (i < text.length) {
        val pair = TRANSLIT.firstOrNull { text.startsWith(it.first, i) }
        append(pair?.second ?: text[i])
        i += pair?.first?.length ?: 1
    }
}

internal fun hasLatin(text: String): Boolean = text.any { it in 'a'..'z' || it in 'A'..'Z' }

/** Запрос набран не той раскладкой («rfccf» → «касса», «сфыр» → «cash») или латиницей («hisob» → «хисоб»). */
internal fun respell(query: String): List<String> {
    val text = query.lowercase()
    if (hasLatin(text)) return listOf(toCyrillic(text), swapKeys(text, LATIN_KEYS, RUSSIAN_KEYS))
    if (text.none { it in 'а'..'я' }) return emptyList()
    val swapped = swapKeys(text, RUSSIAN_KEYS, LATIN_KEYS)
    // Знаки внутри слова («,f[f») значат, что раскладка была правильной.
    return if (wordsOf(swapped).size == wordsOf(text).size) listOf(swapped) else emptyList()
}

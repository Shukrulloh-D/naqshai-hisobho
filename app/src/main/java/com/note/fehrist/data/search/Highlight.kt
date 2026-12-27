package com.note.fehrist.data.search

import com.note.fehrist.data.AccountCatalog
import com.note.fehrist.data.AppLanguage

private const val BEFORE_MATCH = 24
private const val EXCERPT = 160

/** Места слов из [marks] в тексте. */
internal fun matchRanges(text: String, marks: Set<String>): List<IntRange> {
    if (marks.isEmpty()) return emptyList()
    val ranges = ArrayList<IntRange>()
    var start = -1
    for (i in 0..text.length) {
        val inWord = i < text.length && text[i].isLetterOrDigit()
        if (inWord && start < 0) start = i
        if (!inWord && start >= 0) {
            if (AccountCatalog.normalize(text.substring(start, i)) in marks) ranges += start until i
            start = -1
        }
    }
    return ranges
}

/**
 * Почему счет найден, если в видимом названии совпадения нет: кусок [description] или название на другом языке.
 */
internal fun matchReason(
    entry: AccountCatalog.Entry,
    language: AppLanguage,
    description: String,
    marks: Set<String>,
): String? {
    val name = entry.account.name
    if (marks.isEmpty() || matchRanges(name[language], marks).isNotEmpty()) return null
    matchRanges(description, marks).firstOrNull()?.let { return excerpt(description, it.first) }
    return AppLanguage.entries.firstOrNull { it != language && matchRanges(name[it], marks).isNotEmpty() }?.let { name[it] }
}

/** Кусок длинного описания, начиная чуть раньше первого совпадения. */
private fun excerpt(text: String, match: Int): String {
    if (match <= BEFORE_MATCH) return text.take(EXCERPT)
    val start = text.indexOf(' ', match - BEFORE_MATCH) + 1
    return "…" + text.substring(start).take(EXCERPT)
}

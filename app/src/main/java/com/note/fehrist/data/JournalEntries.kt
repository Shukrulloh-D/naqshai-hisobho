package com.note.fehrist.data

import org.json.JSONArray
import org.json.JSONObject

/** Accounts of one entry. Several accounts on one side are alternatives to choose from. */
data class JournalEntry(
    val debit: List<String>,
    val credit: List<String>,
    val text: Localized,
    /** Pages of the Order No. 41 PDF: it holds both the Tajik and the Russian text. */
    val pageTj: Int,
    val pageRu: Int,
) {
    fun page(language: AppLanguage): Int = if (language == AppLanguage.TJ) pageTj else pageRu
}

data class EntryTopic(val id: String, val title: Localized, val entries: List<JournalEntry>)

/** Typical journal entries of enterprises; `entries.json` is the same file as on the web. */
object JournalEntries {

    fun parse(json: String): List<EntryTopic> = JSONArray(json).objects().map { topic ->
        EntryTopic(
            id = topic.getString("id"),
            title = topic.getJSONObject("title").localized(),
            entries = topic.getJSONArray("entries").objects().map { entry ->
                val page = entry.getJSONObject("page")
                JournalEntry(
                    debit = entry.getJSONArray("debit").strings(),
                    credit = entry.getJSONArray("credit").strings(),
                    text = entry.getJSONObject("text").localized(),
                    pageTj = page.getInt("tj"),
                    pageRu = page.getInt("ru"),
                )
            },
        )
    }

    /** Digits match the start of an account number, words match the text and the account names; all words are required. */
    fun filter(topics: List<EntryTopic>, query: String, language: AppLanguage, name: (String) -> String): List<EntryTopic> {
        val words = AccountCatalog.normalize(query).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return topics
        return topics.mapNotNull { topic ->
            val found = topic.entries.filter { entry ->
                val numbers = entry.debit + entry.credit
                val text = AccountCatalog.normalize((listOf(entry.text[language]) + numbers.map(name)).joinToString(" "))
                words.all { word ->
                    if (word.all { it.isDigit() }) numbers.any { it.startsWith(word) } else text.contains(word)
                }
            }
            if (found.isEmpty()) null else topic.copy(entries = found)
        }
    }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

    private fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }

    private fun JSONObject.localized() = Localized(tj = getString("tj"), ru = getString("ru"), en = getString("en"))
}

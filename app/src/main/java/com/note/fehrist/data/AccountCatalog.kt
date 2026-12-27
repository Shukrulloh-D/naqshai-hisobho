package com.note.fehrist.data

import com.note.fehrist.data.search.SearchIndex
import com.note.fehrist.data.search.SearchResult
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Immutable, pre-indexed chart of accounts.
 *
 * Hierarchy is derived from the numbers themselves: an account's parent is the closest
 * account whose number, without trailing zeros, is a prefix of this account's number
 * (10101 → 10100 → 10000; 111141 → 111140 → 111100 → 111000 → 110000).
 */
class AccountCatalog(accounts: List<Account>) {

    class Entry(
        val account: Account,
        val parent: Entry?,
        val depth: Int,
    ) {
        val children = mutableListOf<Entry>()

        /** Top-level section (class) the account belongs to; the account itself for a section. */
        val root: Entry
            get() = generateSequence(this) { it.parent }.last()

        /** Ancestors from the root down to the direct parent. */
        val ancestors: List<Entry>
            get() = generateSequence(parent) { it.parent }.toList().asReversed()
    }

    private val byDomain: Map<AccountDomain, List<Entry>>
    private val byKey: Map<String, Entry>

    /** Built on the first search in a chart, so that opening the app stays fast. */
    private val indexes = ConcurrentHashMap<AccountDomain, SearchIndex>()

    init {
        val result = mutableMapOf<AccountDomain, List<Entry>>()
        for ((domain, list) in accounts.groupBy { it.domain }) {
            result[domain] = if (list.any { it.parentNumber != null }) buildExplicit(list) else buildByNumber(list)
        }
        byDomain = result
        byKey = result.values.flatten().associateBy { it.account.key }
    }

    val domains: Set<AccountDomain> get() = byDomain.keys

    /** Hierarchy from the numbers: 10101 → 10100 → 10000. */
    private fun buildByNumber(list: List<Account>): List<Entry> {
        val stack = ArrayList<Entry>()
        return list.sortedBy { it.number }.map { account ->
            val stem = account.number.trimEnd('0')
            while (stack.isNotEmpty()) {
                val top = stack.last()
                val topStem = top.account.number.trimEnd('0')
                if (topStem.length < stem.length && stem.startsWith(topStem)) break
                stack.removeAt(stack.lastIndex)
            }
            val parent = stack.lastOrNull()
            Entry(account, parent, stack.size).also {
                parent?.children?.add(it)
                stack.add(it)
            }
        }
    }

    /** Hierarchy given by the data (Islamic chart); the document order is kept. */
    private fun buildExplicit(list: List<Account>): List<Entry> {
        val byNumber = HashMap<String, Entry>()
        return list.map { account ->
            val parent = account.parentNumber?.let { byNumber[it] }
            val depth = if (parent == null) 0 else parent.depth + 1
            Entry(account, parent, depth).also {
                parent?.children?.add(it)
                byNumber[account.number] = it
            }
        }
    }

    fun entries(domain: AccountDomain): List<Entry> = byDomain[domain].orEmpty()

    fun find(key: String): Entry? = byKey[key]

    /** Top-level sections of a chart (assets, liabilities, ...). */
    fun sections(domain: AccountDomain): List<Entry> = entries(domain).filter { it.parent == null }

    /**
     * Smart search inside one domain: word endings, typos, synonyms, wrong keyboard layout.
     * The order and the rules are described in [SearchIndex].
     */
    fun search(domain: AccountDomain, query: String, language: AppLanguage, section: String? = null): SearchResult {
        val result = if (query.isBlank()) SearchResult(entries(domain)) else index(domain).search(query, language)
        if (section == null) return result
        return SearchResult(result.entries.filter { it.root.account.key == section }, result.marks)
    }

    /** Builds the search index ahead of time, so that the first letter typed does not wait for it. */
    fun warmUp(domain: AccountDomain) {
        index(domain)
    }

    // computeIfAbsent: a search that starts during warm-up waits for the same index instead of building a second one.
    private fun index(domain: AccountDomain): SearchIndex = indexes.computeIfAbsent(domain) { SearchIndex(entries(it)) }

    companion object {
        private val FOLD = mapOf(
            'ё' to 'е', 'ҳ' to 'х', 'ҷ' to 'ч', 'қ' to 'к', 'ғ' to 'г', 'ӣ' to 'и', 'ӯ' to 'у',
            '–' to '-', '—' to '-',
        )

        fun normalize(text: String): String {
            val sb = StringBuilder(text.length)
            var lastSpace = false
            for (c in text.lowercase()) {
                val folded = FOLD[c] ?: c
                if (folded.isWhitespace()) {
                    if (!lastSpace) sb.append(' ')
                    lastSpace = true
                } else {
                    sb.append(folded)
                    lastSpace = false
                }
            }
            return sb.toString()
        }

        /** Parses the bundled `accounts.json`. Records with an unknown domain or no number are skipped. */
        fun parse(json: String): List<Account> {
            val array = JSONArray(json)
            return (0 until array.length()).mapNotNull { i ->
                val obj = array.getJSONObject(i)
                val number = obj.optString("number").trim()
                val domain = AccountDomain.fromCode(obj.optString("domain"))
                if (number.isEmpty() || domain == null) return@mapNotNull null
                Account(
                    number = number,
                    domain = domain,
                    name = obj.optJSONObject("name").toLocalized(),
                    description = obj.optJSONObject("desc").toLocalized(),
                    parentNumber = obj.optString("parent").takeIf { it.isNotEmpty() },
                )
            }
        }

        private fun JSONObject?.toLocalized(): Localized {
            if (this == null) return Localized.EMPTY
            return Localized(
                tj = optString("tj").trim(),
                ru = optString("ru").trim(),
                en = optString("en").trim(),
            )
        }
    }
}

package com.note.fehrist

import com.note.fehrist.data.AccountCatalog
import com.note.fehrist.data.AccountDomain
import com.note.fehrist.data.AppLanguage
import com.note.fehrist.data.JournalEntries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class JournalEntriesTest {

    private val topics = JournalEntries.parse(File("src/main/assets/entries.json").readText())
    private val entries = topics.flatMap { it.entries }
    private val catalog = AccountCatalog(AccountCatalog.parse(File("src/main/assets/accounts.json").readText()))

    private fun account(number: String) = catalog.find("${AccountDomain.BUSINESS.code}:$number")?.account

    private fun find(query: String) =
        JournalEntries.filter(topics, query, AppLanguage.RU) { account(it)?.name?.ru.orEmpty() }.flatMap { it.entries }

    @Test
    fun everyAccountIsInTheEnterpriseChart() {
        val unknown = entries.flatMap { it.debit + it.credit }.filter { account(it) == null }
        assertTrue("Unknown accounts: $unknown", unknown.isEmpty())
    }

    @Test
    fun entriesAreComplete() {
        assertTrue(entries.isNotEmpty())
        for (entry in entries) {
            assertTrue(entry.text.ru, entry.debit.isNotEmpty() && entry.credit.isNotEmpty())
            assertTrue(entry.text.ru, entry.debit.none { it in entry.credit })
            for (language in AppLanguage.entries) assertTrue(entry.text.ru, entry.text[language].isNotBlank())
        }
        // The list uses the text as a key inside a topic.
        for (topic in topics) assertEquals(topic.id, topic.entries.size, topic.entries.distinctBy { it.text.ru }.size)
    }

    @Test
    fun searchByNumberAndWords() {
        assertTrue(find("22210").isNotEmpty())
        assertTrue(find("22210").all { "22210" in it.debit + it.credit })
        assertEquals(1, find("выплата зарплаты").size)
        assertEquals(entries.size, find("  ").size)
        assertTrue(find("такого нет").isEmpty())
    }
}

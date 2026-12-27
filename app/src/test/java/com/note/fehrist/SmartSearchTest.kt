package com.note.fehrist

import com.note.fehrist.data.Account
import com.note.fehrist.data.AccountCatalog
import com.note.fehrist.data.AccountDomain
import com.note.fehrist.data.AppLanguage
import com.note.fehrist.data.Localized
import com.note.fehrist.data.search.TOO_FAR
import com.note.fehrist.data.search.matchReason
import com.note.fehrist.data.search.stemOf
import com.note.fehrist.data.search.typoDistance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Те же случаи, что в search-index.test.ts веб-версии: поиск должен вести себя одинаково. */
class SmartSearchTest {

    private fun acc(number: String, ru: String, tj: String, en: String, desc: String = "") =
        Account(number, AccountDomain.BUSINESS, Localized(tj = tj, ru = ru, en = en), Localized(tj = "", ru = desc, en = ""))

    private val catalog = AccountCatalog(
        listOf(
            acc("10100", "Денежные средства в кассе", "Воситаҳои пулӣ дар хазина", "Cash on hand"),
            acc("10110", "Денежные средства в национальной валюте", "Воситаҳои пулӣ бо асъори миллӣ", "Cash in national currency"),
            acc("10760", "Топливо", "Сӯзишворӣ", "Fuel"),
            acc("11050", "Транспортные средства", "Воситаҳои нақлиёт", "Vehicles", "Автомобили, купленные для перевозок"),
            acc("22210", "Зарплата к выплате", "Музди меҳнати пардохтшаванда", "Wages payable"),
            acc("22310", "Налог на прибыль к оплате", "Андоз аз фоидаи барои пардохт", "Profit tax payable"),
            acc("22320", "НДС к оплате", "Андоз аз арзиши иловагӣ барои пардохт", "VAT payable"),
            acc("55310", "Расходы на оплату труда", "Хароҷоти музди меҳнат", "Staff costs"),
            acc("55318", "Командировочные расходы", "Хароҷоти сафари хизматӣ", "Business travel expenses"),
            acc("55326", "Коммуникационные расходы", "Хароҷоти коммуникатсионӣ (алоқа)", "Communication expenses"),
        )
    )

    private fun result(query: String) = catalog.search(AccountDomain.BUSINESS, query, AppLanguage.RU)

    private fun search(query: String) = result(query).entries.map { it.account.number }

    @Test
    fun findsWhatPersonMeans() {
        val cases = listOf(
            Triple("другое окончание", "касса", "10100"),
            Triple("другой суффикс", "командировка", "55318"),
            Triple("опечатка", "камандировка", "55318"),
            Triple("опечатка в одном из слов", "налог на прибль", "22310"),
            Triple("буквы местами", "зарлпата", "22210"),
            Triple("не та раскладка", "rfccf", "10100"),
            Triple("русский вместо английской раскладки", "агуд", "10760"),
            Triple("латиница", "zarplata", "22210"),
            Triple("таджикский без особых букв", "сузишвори", "10760"),
            Triple("таджикский латиницей", "andoz foida", "22310"),
            Triple("синоним", "бензин", "10760"),
            Triple("синоним на таджикском", "маош", "22210"),
            Triple("синоним с опечаткой", "интирнет", "55326"),
            Triple("сокращение", "з/п", "22210"),
            Triple("фраза", "куда записать бензин", "10760"),
            Triple("слово вместе с номером", "расходы 55326", "55326"),
            Triple("длинный лицевой счет", "10110972000123", "10110"),
        )
        for ((why, query, number) in cases) assertEquals("$why: «$query»", number, search(query).firstOrNull())
    }

    @Test
    fun phraseSynonymFindsDifferentNames() {
        assertTrue(search("заработная плата").containsAll(listOf("22210", "55310")))
    }

    @Test
    fun wordInNameBeatsSynonymAndDescription() {
        assertEquals(listOf("10760"), search("топливо"))
        assertEquals(listOf("11050"), search("автомобили"))
    }

    @Test
    fun nonsenseFindsNothing() {
        for (query in listOf("ыыыыы", "qwerty", "!!!")) assertEquals(query, emptyList<String>(), search(query))
    }

    @Test
    fun explainsMatchThatNameDoesNotShow() {
        fun reason(query: String): String? {
            val found = result(query)
            val entry = found.entries.first()
            return matchReason(entry, AppLanguage.RU, entry.account.description.ru, found.marks)
        }
        assertTrue(reason("перевозок")!!.contains("перевозок"))
        assertEquals("Communication expenses", reason("communication"))
        assertNull(reason("топливо"))
    }

    @Test
    fun wordHelpers() {
        assertEquals(1, listOf("касса", "кассе", "кассу", "кассы").map { stemOf(it, AppLanguage.RU) }.toSet().size)
        assertEquals(stemOf("хисоб", AppLanguage.TJ), stemOf("хисобхои", AppLanguage.TJ))
        assertEquals(1, typoDistance("налок", "налог", 1))
        assertEquals(1, typoDistance("зарлпата", "зарплата", 2))
        assertEquals(TOO_FAR, typoDistance("банк", "касса", 1))
    }
}

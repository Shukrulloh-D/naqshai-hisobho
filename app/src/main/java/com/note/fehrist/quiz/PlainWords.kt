package com.note.fehrist.quiz

import com.note.fehrist.data.AccountCatalog
import com.note.fehrist.data.AccountDomain
import com.note.fehrist.data.Localized

/** A short explanation of a section in everyday words. This is our own text, not an official one; the same as on the web. */
private object Plain {
    val ASSETS = Localized(
        tj = "Дороиҳо — он чизест, ки ташкилот дорад: пул, бино, қарзи дигарон ба он.",
        ru = "Активы — это то, что есть у организации: деньги, здания, долги других перед ней.",
        en = "Assets are what the organization has: money, buildings, debts owed to it.",
    )
    val LIABILITIES = Localized(
        tj = "Ӯҳдадориҳо — он чизест, ки ташкилот аз дигарон қарздор аст.",
        ru = "Обязательства — это то, что организация должна другим.",
        en = "Liabilities are what the organization owes to others.",
    )
    val CAPITAL = Localized(
        tj = "Сармоя — он чизест, ки баъди пардохти ҳамаи қарзҳо ба ташкилот мемонад.",
        ru = "Капитал — это то, что останется у организации, если вернуть все долги.",
        en = "Capital is what the organization keeps after paying all its debts.",
    )
    val INCOME = Localized(
        tj = "Даромад — он чизест, ки ташкилот дар як давра ба даст овардааст.",
        ru = "Доходы — это то, что организация получила за период.",
        en = "Income is what the organization has earned over a period.",
    )
    val EXPENSES = Localized(
        tj = "Хароҷот — он чизест, ки ташкилот барои кори худ сарф кардааст.",
        ru = "Расходы — это то, что организация потратила на свою работу.",
        en = "Expenses are what the organization has spent to do its work.",
    )
    val OFF_BALANCE = Localized(
        tj = "Ҳисобҳои ғайритавозунӣ — баҳисобгирии он чизҳое, ки ба тавозун дохил намешаванд, масалан кафолатҳо.",
        ru = "Внебалансовые счета — это учёт того, что не входит в баланс, например гарантий.",
        en = "Off-balance accounts track what is not part of the balance sheet, such as guarantees.",
    )
    val NON_OPERATING = Localized(
        tj = "Ин ҷо даромаду хароҷот аз фаъолияти ғайриасосӣ ҳисоб карда мешаванд.",
        ru = "Здесь доходы и расходы не от основной деятельности.",
        en = "Income and expenses that do not come from the main activity.",
    )
    val SUMMARY = Localized(
        tj = "Дар охири давра даромаду хароҷот ин ҷо ҷамъ мешаванд, то фоида ё зарар маълум шавад.",
        ru = "Сюда в конце периода собирают доходы и расходы, чтобы узнать прибыль или убыток.",
        en = "At the end of a period, income and expenses are gathered here to find the profit or loss.",
    )
}

fun plainWords(entry: AccountCatalog.Entry): Localized? {
    val section = entry.root.account
    // The first digit of a number is the section of the chart.
    return when (section.number.first()) {
        '1' -> Plain.ASSETS
        '2' -> Plain.LIABILITIES
        '3' -> Plain.CAPITAL
        '4' -> Plain.INCOME
        '5' -> Plain.EXPENSES
        '6' -> when (section.domain) {
            AccountDomain.BUSINESS -> Plain.NON_OPERATING
            AccountDomain.BUDGET -> Plain.SUMMARY
            else -> null
        }
        '7' -> when (section.domain) {
            AccountDomain.BUSINESS -> Plain.SUMMARY
            AccountDomain.BUDGET -> Plain.OFF_BALANCE
            else -> null
        }
        '9' -> Plain.OFF_BALANCE.takeIf { section.domain == AccountDomain.CREDIT || section.domain == AccountDomain.ISLAMIC }
        else -> null
    }
}

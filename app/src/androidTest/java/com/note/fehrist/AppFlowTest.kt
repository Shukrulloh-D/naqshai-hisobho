package com.note.fehrist

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.note.fehrist.data.AppLanguage
import com.note.fehrist.data.SettingsRepository
import com.note.fehrist.data.ThemeMode
import com.note.fehrist.ui.Strings
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.platform.app.InstrumentationRegistry

@RunWith(AndroidJUnit4::class)
class AppFlowTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val ru = Strings.Russian

    @Before
    fun resetSettings() = runBlocking<Unit> {
        val repo = SettingsRepository(InstrumentationRegistry.getInstrumentation().targetContext)
        repo.completeOnboarding(AppLanguage.RU)
        repo.setThemeMode(ThemeMode.SYSTEM)
    }

    private fun waitForText(text: String) {
        compose.waitUntil(10_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun pressBack() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    @Test
    fun searchByNumberOpensAccountDetails() {
        waitForText(ru.appTitle)
        compose.onNodeWithTag("search").performTextInput("10101")
        waitForText("Касса – национальная валюта")
        compose.onAllNodesWithText("Касса – национальная валюта").onFirst().performClick()

        waitForText(ru.description)
        // The description comes first, the names in other languages are below it.
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Cash on hand – national currency"))
        compose.onNodeWithText("Cash on hand – national currency").assertIsDisplayed()
        compose.onNodeWithContentDescription(ru.back).performClick()
        waitForText(ru.appTitle)
    }

    @Test
    fun quizCanBeAnsweredToTheEnd() {
        waitForText(ru.appTitle)
        compose.onNodeWithTag("open_quiz").performClick()
        waitForText(ru.quizStart)
        compose.onNodeWithTag("quiz_start").performClick()
        waitForText(ru.quizProgress(1, 10))
        compose.onNodeWithTag("quiz_hint").performClick()
        repeat(10) {
            // After the hint some options are gone: pick the first one still shown.
            val n = (1..4).first { compose.onAllNodes(hasTestTag("quiz_option_$it")).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("quiz_option_$n").performClick()
            compose.onNodeWithTag("quiz_next").performClick()
        }
        waitForText(ru.quizReview)
    }

    /** One favorite account: a wrong answer, its description inside the quiz, and the account among the mistakes. */
    @Test
    fun favoriteAnsweredWrongMovesToMistakes() {
        runBlocking { SettingsRepository(InstrumentationRegistry.getInstrumentation().targetContext).toggleFavorite("credit:10101") }
        waitForText(ru.appTitle)
        compose.onNodeWithTag("open_quiz").performClick()
        waitForText("${ru.favorites} · 1")
        compose.onNodeWithText("${ru.favorites} · 1").performScrollTo().performClick()
        compose.onNodeWithTag("quiz_start").performClick()
        waitForText(ru.quizProgress(1, 1))
        compose.onNodeWithTag("quiz_next").assertIsNotEnabled()

        // The account is asked either by its number or by its name.
        val right = hasText("10101") or hasText("Касса – национальная валюта")
        val wrong = (1..4).first { compose.onAllNodes(hasTestTag("quiz_option_$it") and right).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("quiz_option_$wrong").performScrollTo().performClick()
        compose.onNodeWithTag("quiz_note").performClick()
        compose.onNodeWithTag("account_note").assertExists()

        // Back ends the quiz with the result of the answered part, then returns to the setup.
        pressBack()
        waitForText(ru.quizReview)
        pressBack()
        waitForText("${ru.quizMistakes} · 1")
    }

    /** An exam on one group of accounts: answers can be left empty, and leaving asks once. */
    @Test
    fun examOnARangeEndsWithAGrade() {
        waitForText(ru.appTitle)
        compose.onNodeWithTag("open_quiz").performClick()
        waitForText(ru.quizStart)
        compose.onNodeWithTag("quiz_mode_EXAM").performClick()
        compose.onNodeWithTag("quiz_from").performScrollTo().performTextInput("101")
        compose.onNodeWithTag("quiz_to").performScrollTo().performTextInput("101")
        compose.onNodeWithTag("quiz_start").performClick()
        waitForText(ru.quizProgress(1, 10))
        compose.onNodeWithTag("quiz_option_1").performClick()
        compose.onNodeWithTag("quiz_next").performClick()
        waitForText(ru.quizProgress(2, 10))
        compose.onNodeWithTag("quiz_quit").performClick()
        waitForText(ru.quizConfirmFinish)
        compose.onNodeWithTag("quiz_quit").performClick()
        waitForText(ru.quizReview)
        compose.onNodeWithTag("quiz_grade").assertExists()
    }

    @Test
    fun cardsComeBackUntilKnown() {
        runBlocking { SettingsRepository(InstrumentationRegistry.getInstrumentation().targetContext).toggleFavorite("credit:10101") }
        waitForText(ru.appTitle)
        compose.onNodeWithTag("open_quiz").performClick()
        waitForText("${ru.favorites} · 1")
        compose.onNodeWithTag("quiz_mode_CARDS").performClick()
        compose.onNodeWithText("${ru.favorites} · 1").performScrollTo().performClick()
        compose.onNodeWithTag("quiz_start").performClick()
        compose.onNodeWithTag("quiz_flip").performClick()
        compose.onNodeWithTag("quiz_card_answer").assertExists()
        compose.onNodeWithTag("quiz_unknown").performClick()
        compose.onNodeWithTag("quiz_flip").performClick()
        compose.onNodeWithTag("quiz_known").performClick()
        waitForText(ru.quizReview)
        waitForText(ru.quizScore(0, 1))
    }

    @Test
    fun smartSearchForgivesTyposAndOffersAnotherChart() {
        waitForText(ru.appTitle)
        compose.onNodeWithTag("search").performTextInput("камандировка")
        waitForText("Командировочные и транспортные расходы")
        compose.onNodeWithTag("search").performTextReplacement("мурабаха")
        waitForText(ru.nothingFound)
        compose.onNodeWithTag("elsewhere_islamic").performClick()
        waitForText("Финансирование по мурабаха")
    }

    @Test
    fun budgetChartIsAvailable() {
        waitForText(ru.budgetDomain)
        compose.onNodeWithText(ru.budgetDomain).performClick()
        compose.onNodeWithTag("search").performTextInput("111141")
        waitForText("Чеки в российских рублях")
    }

    @Test
    fun journalEntryOpensItsAccount() {
        waitForText(ru.businessDomain)
        compose.onNodeWithText(ru.businessDomain).performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("open_entries")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("open_entries").performScrollTo().performClick()
        // The list opens from its first topic.
        waitForText("Товары")
        compose.onNodeWithTag("entries_search").performTextInput("выплата зарплаты")
        waitForText("Выплата зарплаты")
        compose.onNodeWithText("10100").performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(hasContentDescription(ru.copy)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun languageCanBeSwitchedInSettings() {
        waitForText(ru.appTitle)
        compose.onNodeWithContentDescription(ru.settings).performClick()
        waitForText(ru.language)
        compose.onNodeWithText(AppLanguage.TJ.nativeName).performClick()
        waitForText(Strings.Tajik.settings)
        compose.onNodeWithContentDescription(Strings.Tajik.back).performClick()
        waitForText(Strings.Tajik.appTitle)
    }

    @Test
    fun aboutShowsOfficialSources() {
        waitForText(ru.appTitle)
        compose.onNodeWithContentDescription(ru.settings).performClick()
        compose.onNodeWithTag("open_about").performClick()
        waitForText(ru.disclaimer)
    }

    @Test
    fun favoritesFilterShowsEmptyStateAndToggles() {
        waitForText(ru.appTitle)
        compose.onNodeWithTag("search").performTextInput("10103")
        // The full list has this account too: wait for the search result, not for the name.
        waitForText(ru.foundCount(1))
        compose.onAllNodes(hasContentDescription(ru.addToFavorites)).onFirst().performClick()
        compose.onNodeWithText(ru.favorites).performClick()
        waitForText("В банкоматах – национальная валюта")
        compose.onAllNodes(hasContentDescription(ru.removeFromFavorites)).onFirst().performClick()
        waitForText(ru.nothingFound)
    }
}

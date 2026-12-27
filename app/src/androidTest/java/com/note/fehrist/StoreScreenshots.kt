package com.note.fehrist

import android.graphics.Bitmap
import android.view.WindowInsets
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.note.fehrist.data.AccountDomain
import com.note.fehrist.data.AppLanguage
import com.note.fehrist.data.SettingsRepository
import com.note.fehrist.data.ThemeMode
import com.note.fehrist.ui.Strings
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Screens for the Google Play page. */
@RunWith(AndroidJUnit4::class)
class StoreScreenshots {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val repo = SettingsRepository(instrumentation.targetContext)

    private fun waitTag(tag: String) =
        compose.waitUntil(15_000) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }

    private fun waitText(text: String) =
        compose.waitUntil(15_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun toList() {
        repeat(6) {
            compose.waitForIdle()
            if (compose.onAllNodes(hasTestTag("account_list")).fetchSemanticsNodes().isNotEmpty()) return
            compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
            Thread.sleep(700)
        }
        waitTag("account_list")
    }

    private fun shot(name: String) {
        compose.runOnUiThread { compose.activity.window.insetsController?.hide(WindowInsets.Type.ime()) }
        compose.waitForIdle()
        Thread.sleep(1200)
        val dir = File(InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")!!).apply { mkdirs() }
        File(dir, "$name.png").outputStream().use {
            instrumentation.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun takeAll() {
        for ((language, query) in listOf(AppLanguage.RU to "деньги", AppLanguage.EN to "cash")) {
            val s = Strings.of(language)
            val code = language.code
            runBlocking {
                repo.completeOnboarding(language)
                repo.setThemeMode(ThemeMode.LIGHT)
                repo.setDomain(AccountDomain.CREDIT)
            }
            waitText(s.appTitle)
            waitTag("account_list")
            shot("$code-1-list")

            compose.onNodeWithTag("search").performTextInput(query)
            Thread.sleep(1500)
            shot("$code-2-search")
            compose.onNodeWithTag("search").performTextClearance()
            compose.onNodeWithTag("search").performTextInput("10101")
            val name = if (language == AppLanguage.RU) "Касса – национальная валюта" else "Cash on hand – national currency"
            waitText(name)
            compose.onAllNodesWithText(name).onFirst().performClick()
            waitText(s.description)
            shot("$code-3-account")
            runBlocking { repo.setThemeMode(ThemeMode.DARK) }
            shot("$code-7-dark")
            runBlocking { repo.setThemeMode(ThemeMode.LIGHT) }
            toList()
            compose.onNodeWithTag("search").performTextClearance()

            compose.onNodeWithTag("open_quiz").performClick()
            waitTag("quiz_start")
            shot("$code-4-quiz")
            compose.onNodeWithTag("quiz_start").performClick()
            waitTag("quiz_option_1")
            compose.onNodeWithTag("quiz_option_2").performScrollTo().performClick()
            shot("$code-5-question")
            toList()

            compose.onNodeWithText(s.businessDomain).performScrollTo().performClick()
            waitTag("open_entries")
            compose.onNodeWithTag("open_entries").performScrollTo().performClick()
            waitTag("entries_list")
            shot("$code-6-entries")
            toList()
        }
    }
}

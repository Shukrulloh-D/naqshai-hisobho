package com.note.fehrist.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.note.fehrist.quiz.Memory
import com.note.fehrist.quiz.NumberRange
import com.note.fehrist.quiz.Quiz
import com.note.fehrist.quiz.QuizConfig
import com.note.fehrist.quiz.QuizMode
import com.note.fehrist.quiz.QuizScore
import com.note.fehrist.quiz.memoryAfter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Text size multiplier chosen by the user (on top of the system font scale). */
enum class TextSize(val scale: Float) { NORMAL(1f), LARGE(1.15f), LARGEST(1.3f) }

data class Settings(
    val onboarded: Boolean,
    val language: AppLanguage,
    val themeMode: ThemeMode,
    val textSize: TextSize,
    val domain: AccountDomain,
    val favorites: Set<String>,
    /** Recently opened account keys, most recent first. */
    val recent: List<String>,
)

data class QuizRecords(
    /** Best result for each set of quiz settings (see [QuizConfig.key]). */
    val best: Map<String, QuizScore> = emptyMap(),
    /** Settings of the last quiz, so they don't have to be chosen again. */
    val last: QuizConfig? = null,
    /** What the user remembers about each account that has been asked. */
    val memory: Map<String, Memory> = emptyMap(),
)

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(context: Context) {

    private val store = context.applicationContext.settingsStore

    val settings: Flow<Settings> = store.data.map { prefs ->
        Settings(
            onboarded = prefs[ONBOARDED] ?: false,
            // Most users are Tajik, while phones in Tajikistan usually run in Russian or English.
            language = prefs[LANGUAGE]?.let { code -> AppLanguage.entries.firstOrNull { it.name == code } }
                ?: AppLanguage.TJ,
            themeMode = prefs[THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            textSize = prefs[TEXT_SIZE]?.let { runCatching { TextSize.valueOf(it) }.getOrNull() }
                ?: TextSize.NORMAL,
            domain = prefs[DOMAIN]?.let { runCatching { AccountDomain.valueOf(it) }.getOrNull() }
                ?: AccountDomain.CREDIT,
            favorites = prefs[FAVORITES].orEmpty(),
            recent = prefs[RECENT]?.split(',')?.filter { it.isNotBlank() }.orEmpty(),
        )
    }

    suspend fun completeOnboarding(language: AppLanguage) = store.edit {
        it[LANGUAGE] = language.name
        it[ONBOARDED] = true
    }

    suspend fun setLanguage(language: AppLanguage) = store.edit { it[LANGUAGE] = language.name }

    suspend fun setThemeMode(mode: ThemeMode) = store.edit { it[THEME] = mode.name }

    suspend fun setTextSize(size: TextSize) = store.edit { it[TEXT_SIZE] = size.name }

    suspend fun setDomain(domain: AccountDomain) = store.edit { it[DOMAIN] = domain.name }

    suspend fun toggleFavorite(key: String) = store.edit { prefs ->
        val current = prefs[FAVORITES].orEmpty()
        prefs[FAVORITES] = if (key in current) current - key else current + key
    }

    suspend fun addRecent(key: String) = store.edit { prefs ->
        val current = prefs[RECENT]?.split(',')?.filter { it.isNotBlank() }.orEmpty()
        prefs[RECENT] = (listOf(key) + (current - key)).take(MAX_RECENT).joinToString(",")
    }

    suspend fun clearRecent() = store.edit { it.remove(RECENT) }

    val quizRecords: Flow<QuizRecords> = store.data.map { prefs ->
        QuizRecords(
            best = parseBest(prefs[QUIZ_BEST]),
            last = parseConfig(prefs[QUIZ_LAST]),
            memory = parseMemory(prefs),
        )
    }

    suspend fun rememberQuizConfig(config: QuizConfig) = store.edit { it[QUIZ_LAST] = configToJson(config) }

    /** Pairs of an account key and whether it was answered right. */
    suspend fun recordQuizAnswers(answers: List<Pair<String, Boolean>>, hinted: Boolean, today: Int) = store.edit { prefs ->
        val memory = parseMemory(prefs).toMutableMap()
        for ((key, right) in answers) memoryAfter(memory[key], right, hinted, today)?.let { memory[key] = it }
        val json = JSONObject()
        for ((key, m) in memory) json.put(key, JSONArray().put(m.step).put(m.due))
        prefs[QUIZ_MEMORY] = json.toString()
        prefs.remove(QUIZ_MISTAKES)
    }

    /** Saves the result if it beats the record. True when an earlier record was beaten (the first result isn't one). */
    suspend fun submitQuizResult(config: QuizConfig, result: QuizScore): Boolean {
        var beaten = false
        store.edit { prefs ->
            val best = parseBest(prefs[QUIZ_BEST])
            val old = best[config.key]
            if (Quiz.isBetter(result, old)) {
                beaten = old != null
                val json = JSONObject()
                for ((key, score) in best + (config.key to result)) {
                    json.put(key, JSONObject().put("correct", score.correct).put("total", score.total))
                }
                prefs[QUIZ_BEST] = json.toString()
            }
        }
        return beaten
    }

    private companion object {
        const val MAX_RECENT = 10
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val LANGUAGE = stringPreferencesKey("language")
        val THEME = stringPreferencesKey("theme_mode")
        val TEXT_SIZE = stringPreferencesKey("text_size")
        val DOMAIN = stringPreferencesKey("account_domain")
        val FAVORITES = stringSetPreferencesKey("favorites")
        val RECENT = stringPreferencesKey("recent")
        val QUIZ_BEST = stringPreferencesKey("quiz_best")
        val QUIZ_LAST = stringPreferencesKey("quiz_last")
        val QUIZ_MEMORY = stringPreferencesKey("quiz_memory")
        /** Version 7.3 kept only the list of mistakes: it is moved into [QUIZ_MEMORY] with the next answer. */
        val QUIZ_MISTAKES = stringSetPreferencesKey("quiz_mistakes")

        fun parseMemory(prefs: Preferences): Map<String, Memory> {
            val memory = prefs[QUIZ_MISTAKES].orEmpty().associateWithTo(mutableMapOf()) { Memory(0, 0) }
            runCatching {
                val obj = JSONObject(prefs[QUIZ_MEMORY] ?: return memory)
                for (key in obj.keys()) obj.optJSONArray(key)?.let { memory[key] = Memory(it.getInt(0), it.getInt(1)) }
            }
            return memory
        }

        fun parseBest(json: String?): Map<String, QuizScore> = runCatching {
            val obj = JSONObject(json ?: return emptyMap())
            obj.keys().asSequence().mapNotNull { key ->
                val score = obj.optJSONObject(key) ?: return@mapNotNull null
                val total = score.optInt("total")
                if (total <= 0) null else key to QuizScore(score.optInt("correct"), total)
            }.toMap()
        }.getOrDefault(emptyMap())

        fun configToJson(config: QuizConfig): String = JSONObject()
            .put("domain", config.domain.name)
            .put("section", config.section ?: JSONObject.NULL)
            .put("size", config.size)
            .put("mode", config.mode.name)
            .put("timed", config.timed)
            .put("from", config.range?.from.orEmpty())
            .put("to", config.range?.to.orEmpty())
            .toString()

        fun parseConfig(json: String?): QuizConfig? = runCatching {
            val obj = JSONObject(json ?: return null)
            QuizConfig(
                domain = AccountDomain.valueOf(obj.getString("domain")),
                section = if (obj.isNull("section")) null else obj.getString("section"),
                size = obj.getInt("size").takeIf { it > 0 } ?: return null,
                mode = QuizMode.entries.firstOrNull { it.name == obj.optString("mode") } ?: QuizMode.TRAIN,
                timed = obj.optBoolean("timed"),
                range = NumberRange(obj.optString("from"), obj.optString("to")).takeIf { it.from.isNotEmpty() || it.to.isNotEmpty() },
            )
        }.getOrNull()
    }
}

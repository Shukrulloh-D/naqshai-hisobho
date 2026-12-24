package com.note.fehrist.quiz

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.note.fehrist.data.AccountCatalog
import com.note.fehrist.data.AppLanguage
import com.note.fehrist.data.QuizRecords
import com.note.fehrist.data.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class QuizProgress(
    val config: QuizConfig,
    val questions: List<Question>,
    /** answers[i] — key of the option chosen for question i. */
    val answers: List<String> = emptyList(),
    /** Options removed by the 50/50 hint, by question index. */
    val hidden: Map<Int, List<String>> = emptyMap(),
    /** Practice of mistakes or favorites: does not count for records. */
    val practice: Boolean = false,
    val startedAt: Long,
) {
    /** Options of question [index] at the level the user has reached by then. */
    fun options(index: Int): List<String> {
        val question = questions[index]
        return question.options.getValue(Quiz.levelAfter(questions, answers.take(index), hidden.keys))
    }
}

sealed interface QuizState {
    data object Setup : QuizState
    data class Play(val progress: QuizProgress, val index: Int) : QuizState
    data class Result(val progress: QuizProgress, val durationMs: Long, val newBest: Boolean) : QuizState
}

class QuizViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SettingsRepository(application)

    /** Null until DataStore has been read, so the setup screen starts with the last settings. */
    val records: StateFlow<QuizRecords?> = repository.quizRecords
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _state = MutableStateFlow<QuizState>(QuizState.Setup)
    val state: StateFlow<QuizState> = _state.asStateFlow()

    fun start(
        catalog: AccountCatalog,
        config: QuizConfig,
        language: AppLanguage,
        favorites: Set<String>,
        only: List<Question>? = null,
    ) {
        val keys = when (config.source) {
            QuizSource.ALL -> null
            QuizSource.MISTAKES -> records.value?.mistakes.orEmpty()
            QuizSource.FAVORITES -> favorites
        }
        val questions = Quiz.generate(catalog, config, language, keys = keys, only = only)
        // "Again" after every mistake has been corrected: nothing left to ask.
        if (questions.isEmpty()) return toSetup()
        val practice = only != null || config.source != QuizSource.ALL
        if (!practice) viewModelScope.launch { repository.rememberQuizConfig(config) }
        _state.value = QuizState.Play(
            QuizProgress(config, questions, practice = practice, startedAt = SystemClock.elapsedRealtime()),
            index = 0,
        )
    }

    fun hint() = _state.update { state ->
        if (state !is QuizState.Play) return@update state
        val p = state.progress
        if (p.answers.size > state.index || state.index in p.hidden) return@update state
        state.copy(progress = p.copy(hidden = p.hidden + (state.index to Quiz.pickHidden(p.options(state.index), p.questions[state.index].key))))
    }

    fun answer(key: String) {
        val state = _state.value as? QuizState.Play ?: return
        val p = state.progress
        if (p.answers.size > state.index) return
        _state.value = state.copy(progress = p.copy(answers = p.answers + key))
        val asked = p.questions[state.index].key
        viewModelScope.launch { repository.recordQuizAnswer(asked, right = key == asked, hinted = state.index in p.hidden) }
    }

    fun next() {
        val state = _state.value as? QuizState.Play ?: return
        if (state.progress.answers.size <= state.index) return
        if (state.index == state.progress.questions.lastIndex) finish() else _state.value = state.copy(index = state.index + 1)
    }

    /** Leaving in the middle shows the result for the questions already answered. */
    fun quit() {
        val state = _state.value as? QuizState.Play ?: return
        if (state.progress.answers.isEmpty()) _state.value = QuizState.Setup else finish()
    }

    fun toSetup() {
        _state.value = QuizState.Setup
    }

    /** Back inside the quiz: a running quiz ends with its result, so answers are never lost. False — leave the screen. */
    fun back(): Boolean {
        when (_state.value) {
            is QuizState.Setup -> return false
            is QuizState.Play -> quit()
            is QuizState.Result -> toSetup()
        }
        return true
    }

    private fun finish() {
        val state = _state.value as? QuizState.Play ?: return
        val p = state.progress
        val durationMs = SystemClock.elapsedRealtime() - p.startedAt
        val complete = p.answers.size == p.questions.size
        _state.value = QuizState.Result(p, durationMs, newBest = false)
        // Only complete quizzes count for records, not practice of mistakes.
        if (complete && !p.practice) {
            viewModelScope.launch {
                val newBest = repository.submitQuizResult(p.config, QuizScore(Quiz.countCorrect(p.questions, p.answers), p.questions.size))
                _state.update { if (it is QuizState.Result && it.progress === p) it.copy(newBest = newBest) else it }
            }
        }
    }
}

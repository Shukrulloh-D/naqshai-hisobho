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
        val memory = records.value?.memory.orEmpty()
        val today = dayNumber()
        val range = config.range
        val keys = if (range == null && config.source == QuizSource.ALL) null
        else Quiz.pool(catalog, config.domain, config.section, language)
            .filter { (range == null || it.account.number in range) && config.source.matches(it.account.key, memory, favorites, today) }
            .mapTo(HashSet()) { it.account.key }
        val questions = Quiz.generate(catalog, config, language, keys = keys, only = only)
        // "Again" after every mistake has been corrected: nothing left to ask.
        if (questions.isEmpty()) return toSetup()
        if (only == null && config.source == QuizSource.ALL) viewModelScope.launch { repository.rememberQuizConfig(config) }
        val now = SystemClock.elapsedRealtime()
        val progress = QuizProgress(
            config = config,
            questions = questions,
            practice = only != null || config.source != QuizSource.ALL || config.mode == QuizMode.CARDS,
            startedAt = now,
            deadline = if (config.mode == QuizMode.EXAM && config.timed) now + Quiz.examMinutes(questions.size) * 60_000L else null,
        )
        _state.value = if (config.mode == QuizMode.CARDS) QuizState.Cards(progress, questions.indices.toList())
        else QuizState.Play(progress, index = 0)
    }

    fun hint() = _state.update { state ->
        if (state !is QuizState.Play || state.progress.isExam) return@update state
        val p = state.progress
        if (p.answers.size > state.index || state.index in p.hidden) return@update state
        state.copy(progress = p.copy(hidden = p.hidden + (state.index to Quiz.pickHidden(p.options(state.index), p.questions[state.index].key))))
    }

    fun answer(key: String) {
        val state = _state.value as? QuizState.Play ?: return
        val p = state.progress
        // Until the end of an exam an answer can be changed, so it is recorded in finish().
        if (p.isExam) {
            _state.value = state.copy(progress = p.withAnswer(state.index, key))
            return
        }
        if (p.answers.size > state.index) return
        _state.value = state.copy(progress = p.copy(answers = p.answers + key))
        val asked = p.questions[state.index].key
        record(listOf(asked to (key == asked)), hinted = state.index in p.hidden)
    }

    fun next() {
        val state = _state.value as? QuizState.Play ?: return
        if (state.progress.answers.size <= state.index) return
        if (state.index == state.progress.questions.lastIndex) finish() else _state.value = state.copy(index = state.index + 1)
    }

    /** Moving between the questions of an exam. */
    fun goTo(index: Int) = _state.update { state ->
        if (state is QuizState.Play && state.progress.isExam && index in state.progress.questions.indices) state.copy(index = index) else state
    }

    fun grade(known: Boolean) {
        val state = _state.value as? QuizState.Cards ?: return
        val current = state.queue.firstOrNull() ?: return
        if (state.progress.answers[current] == null) record(listOf(state.progress.questions[current].key to known), hinted = false)
        _state.value = state.graded(known)
        if (known && state.queue.size == 1) finish()
    }

    /** Leaving in the middle shows the result for the questions already answered. */
    fun quit() {
        val progress = when (val state = _state.value) {
            is QuizState.Play -> state.progress
            is QuizState.Cards -> state.progress
            else -> return
        }
        if (progress.started) finish() else toSetup()
    }

    fun toSetup() {
        _state.value = QuizState.Setup
    }

    /** Back inside the quiz: a running quiz ends with its result, so answers are never lost. False — leave the screen. */
    fun back(): Boolean {
        when (_state.value) {
            is QuizState.Setup -> return false
            is QuizState.Play, is QuizState.Cards -> quit()
            is QuizState.Result -> toSetup()
        }
        return true
    }

    private fun record(answers: List<Pair<String, Boolean>>, hinted: Boolean) {
        viewModelScope.launch { repository.recordQuizAnswers(answers, hinted, dayNumber()) }
    }

    fun finish() {
        val p = when (val state = _state.value) {
            is QuizState.Play -> state.progress
            is QuizState.Cards -> state.progress
            else -> return
        }
        val now = SystemClock.elapsedRealtime()
        _state.value = QuizState.Result(p, now - p.startedAt, timeUp = p.deadline != null && now >= p.deadline)
        if (p.isExam) {
            record(p.questions.indices.filter { p.answers[it] != null }.map { p.questions[it].key to p.isRight(it) }, hinted = false)
        }
        // Only complete quizzes count for records, not practice of mistakes.
        if (p.answers.size == p.questions.size && !p.practice) {
            viewModelScope.launch {
                val newBest = repository.submitQuizResult(p.config, QuizScore(Quiz.countCorrect(p.questions, p.answers), p.questions.size))
                _state.update { if (it is QuizState.Result && it.progress === p) it.copy(newBest = newBest) else it }
            }
        }
    }
}

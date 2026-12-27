package com.note.fehrist.quiz

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.note.fehrist.data.AccountCatalog
import com.note.fehrist.data.AccountDomain
import com.note.fehrist.data.AppLanguage
import com.note.fehrist.ui.AppIcons
import com.note.fehrist.ui.LocalStrings
import com.note.fehrist.ui.SoftButton
import com.note.fehrist.ui.softIconColors
import com.note.fehrist.ui.theme.LocalAnswerColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizScreen(
    viewModel: QuizViewModel,
    catalog: AccountCatalog?,
    language: AppLanguage,
    listDomain: AccountDomain,
    favorites: Set<String>,
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val records by viewModel.records.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()
    // Once opened, the description stays open for the next questions until it is folded.
    var noteOpen by rememberSaveable { mutableStateOf(false) }
    // Every screen and every new question starts from the top.
    val screenKey = when (val s = state) {
        is QuizState.Setup -> "setup"
        is QuizState.Play -> "play${s.index}"
        is QuizState.Cards -> "cards${s.shown}"
        is QuizState.Result -> "result"
    }
    // An exam is easy to leave by accident, so the first press only asks. The next question starts over.
    var quitAsked by rememberSaveable(screenKey) { mutableStateOf(false) }
    val running = when (val s = state) {
        is QuizState.Play -> s.progress
        is QuizState.Cards -> s.progress
        else -> null
    }
    val quit = { if (running != null && running.isExam && running.started && !quitAsked) quitAsked = true else viewModel.quit() }
    val goBack = {
        if (running != null) quit() else if (!viewModel.back()) onBack()
    }
    BackHandler(enabled = state !is QuizState.Setup) { goBack() }

    LaunchedEffect(screenKey) { scroll.scrollTo(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(AppIcons.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.quiz, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = goBack, colors = softIconColors()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
                    }
                },
                actions = {
                    if (running != null) {
                        running.deadline?.let { ExamTimer(it, onEnd = viewModel::finish) }
                        val modifier = Modifier.padding(horizontal = 8.dp).testTag("quiz_quit")
                        if (quitAsked) {
                            Button(onClick = quit, shape = MaterialTheme.shapes.small, modifier = modifier) { Text(strings.quizConfirmFinish) }
                        } else {
                            SoftButton(onClick = quit, modifier = modifier) { Text(strings.quizQuit) }
                        }
                    }
                },
            )
        },
    ) { padding ->
        val currentRecords = records
        if (catalog == null || currentRecords == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .wrapContentWidth()
                .widthIn(max = 640.dp),
        ) {
            when (val s = state) {
                is QuizState.Setup -> QuizSetup(
                    catalog = catalog,
                    language = language,
                    records = currentRecords,
                    listDomain = listDomain,
                    favorites = favorites,
                    scroll = scroll,
                    onStart = { viewModel.start(catalog, it, language, favorites) },
                )
                is QuizState.Play -> if (s.progress.isExam) QuizExam(
                    catalog = catalog,
                    language = language,
                    progress = s.progress,
                    index = s.index,
                    scroll = scroll,
                    onAnswer = viewModel::answer,
                    onGoTo = viewModel::goTo,
                    onFinish = viewModel::finish,
                ) else QuizQuestion(
                    catalog = catalog,
                    language = language,
                    progress = s.progress,
                    index = s.index,
                    scroll = scroll,
                    onHint = viewModel::hint,
                    onAnswer = viewModel::answer,
                    onNext = viewModel::next,
                    noteOpen = noteOpen,
                    onToggleNote = { noteOpen = !noteOpen },
                )
                is QuizState.Cards -> s.queue.firstOrNull()?.let { current ->
                    // The same card can come back at once: it is shown closed again.
                    key(s.shown) {
                        QuizCard(
                            catalog = catalog,
                            language = language,
                            question = s.progress.questions[current],
                            left = s.queue.size,
                            total = s.progress.questions.size,
                            scroll = scroll,
                            onGrade = viewModel::grade,
                        )
                    }
                }
                is QuizState.Result -> QuizResult(
                    catalog = catalog,
                    language = language,
                    result = s,
                    scroll = scroll,
                    onAgain = { viewModel.start(catalog, s.progress.config, language, favorites) },
                    onRetryMistakes = {
                        // Mistakes of an exam are practiced with the answer shown at once.
                        val config = s.progress.config
                        val mode = if (config.mode == QuizMode.EXAM) QuizMode.TRAIN else config.mode
                        viewModel.start(catalog, config.copy(mode = mode), language, favorites, only = it)
                    },
                    onSetup = viewModel::toSetup,
                )
            }
        }
    }
}

/** Scrolling content with the main action pinned below it, so the button is always in the same place. */
@Composable
internal fun ColumnScope.Page(
    scroll: ScrollState,
    action: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
    if (action != null) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), content = action)
    }
}


/** Time left in an exam. Counted from the deadline, so it stays right after the phone has slept. */
@Composable
private fun ExamTimer(deadline: Long, onEnd: () -> Unit) {
    var left by remember(deadline) { mutableStateOf(secondsUntil(deadline)) }
    LaunchedEffect(deadline) {
        while (left > 0) {
            delay(500)
            left = secondsUntil(deadline)
        }
        onEnd()
    }
    val color = if (left <= 60) LocalAnswerColors.current.wrong else MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(QuizIcons.Timer, contentDescription = LocalStrings.current.quizTimeLimit, tint = color, modifier = Modifier.size(18.dp))
        Text(formatTime(left), style = MaterialTheme.typography.titleSmall, color = color)
    }
}

private fun secondsUntil(deadline: Long): Long = ((deadline - SystemClock.elapsedRealtime() + 999) / 1000).coerceAtLeast(0)

/** 65 → 1:05 */
internal fun formatTime(seconds: Long): String = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"

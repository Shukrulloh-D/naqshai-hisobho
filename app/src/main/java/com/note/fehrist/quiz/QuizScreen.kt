package com.note.fehrist.quiz

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.note.fehrist.data.AccountCatalog
import com.note.fehrist.data.AccountDomain
import com.note.fehrist.data.AppLanguage
import com.note.fehrist.data.QuizRecords
import com.note.fehrist.ui.LocalStrings
import com.note.fehrist.ui.SoftButton
import com.note.fehrist.ui.detail.AccountNote
import com.note.fehrist.ui.list.sectionLabel
import com.note.fehrist.ui.softChipColors
import com.note.fehrist.ui.softIconColors
import com.note.fehrist.ui.theme.LocalAnswerColors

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
    val goBack = { if (!viewModel.back()) onBack() }
    BackHandler(enabled = state !is QuizState.Setup) { goBack() }

    // Every screen and every new question starts from the top.
    val screenKey = when (val s = state) {
        is QuizState.Setup -> "setup"
        is QuizState.Play -> "play${s.index}"
        is QuizState.Result -> "result"
    }
    LaunchedEffect(screenKey) { scroll.scrollTo(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.quiz) },
                navigationIcon = {
                    IconButton(onClick = goBack, colors = softIconColors()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
                    }
                },
                actions = {
                    if (state is QuizState.Play) {
                        SoftButton(onClick = viewModel::quit, modifier = Modifier.padding(end = 8.dp).testTag("quiz_quit")) { Text(strings.quizQuit) }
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
                is QuizState.Play -> QuizQuestion(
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
                is QuizState.Result -> QuizResult(
                    catalog = catalog,
                    language = language,
                    result = s,
                    scroll = scroll,
                    onAgain = { viewModel.start(catalog, s.progress.config, language, favorites) },
                    onRetryMistakes = { viewModel.start(catalog, s.progress.config, language, favorites, only = it) },
                    onSetup = viewModel::toSetup,
                )
            }
        }
    }
}

/** Scrolling content with the main action pinned below it, so the button is always in the same place. */
@Composable
private fun ColumnScope.Page(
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

// ---------- Setup ----------

@Composable
private fun ColumnScope.QuizSetup(
    catalog: AccountCatalog,
    language: AppLanguage,
    records: QuizRecords,
    listDomain: AccountDomain,
    favorites: Set<String>,
    scroll: ScrollState,
    onStart: (QuizConfig) -> Unit,
) {
    val strings = LocalStrings.current
    // The chart opened in the list; the section of the last quiz is kept if it was on the same chart.
    val last = records.last
    var domainName by rememberSaveable { mutableStateOf(listDomain.name) }
    var section by rememberSaveable { mutableStateOf(last?.section?.takeIf { last.domain == listDomain }) }
    var wantedSize by rememberSaveable { mutableStateOf(last?.size ?: Quiz.SIZES.first()) }
    var wantedSource by rememberSaveable { mutableStateOf(QuizSource.ALL) }

    val domain = AccountDomain.valueOf(domainName)
    val domains = AccountDomain.entries.filter { it in catalog.domains }

    // Sections with too few accounts for four options are not offered.
    val sections = remember(catalog, domain, language) {
        catalog.sections(domain).filter {
            Quiz.pool(catalog, domain, it.account.key, language).size >= Quiz.OPTIONS_PER_QUESTION
        }
    }
    val effectiveSection = section.takeIf { key -> sections.any { it.account.key == key } }
    val pool = remember(catalog, domain, effectiveSection, language) { Quiz.pool(catalog, domain, effectiveSection, language) }
    val counts = remember(pool, records.mistakes, favorites) {
        mapOf(
            QuizSource.ALL to pool.size,
            QuizSource.MISTAKES to pool.count { it.account.key in records.mistakes },
            QuizSource.FAVORITES to pool.count { it.account.key in favorites },
        )
    }
    val sources = QuizSource.entries.filter { it == QuizSource.ALL || counts.getValue(it) > 0 }
    val source = wantedSource.takeIf { it in sources } ?: QuizSource.ALL
    val count = counts.getValue(source)
    val sizes = Quiz.sizesFor(count)
    val size = sizes.lastOrNull { it <= wantedSize } ?: sizes.first()
    val tooFew = pool.size < Quiz.OPTIONS_PER_QUESTION
    val config = if (tooFew) null else QuizConfig(domain, effectiveSection, size, source)
    val record = config?.takeIf { source == QuizSource.ALL }?.let { records.best[it.key] }
    val note = if (tooFew) strings.quizTooFew else record?.let { strings.quizBest(it.correct, it.total) }
    val start = { if (config != null) onStart(config) }

    Page(
        scroll = scroll,
        action = {
            if (note != null) {
                Text(
                    note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                )
            }
            Button(
                onClick = start,
                enabled = config != null,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("quiz_start"),
            ) { Text(strings.quizStart, style = MaterialTheme.typography.titleMedium) }
        },
    ) {
        Setting(strings.chart) {
            ChipRow(domains, selected = { it == domain }, label = { strings.domainShort(it) }) {
                domainName = it.name
                section = null
            }
        }
        Setting(strings.quizSection) {
            ChipRow(
                listOf<AccountCatalog.Entry?>(null) + sections,
                selected = { it?.account?.key == effectiveSection },
                label = { it?.let { e -> sectionLabel(e.account.name[language]) } ?: strings.allSections },
            ) { section = it?.account?.key }
        }
        // Nothing to choose from at first: the row appears with the first mistake or favorite.
        if (sources.size > 1) {
            Setting(strings.quizSource) {
                ChipRow(
                    sources,
                    selected = { it == source },
                    label = {
                        when (it) {
                            QuizSource.ALL -> strings.allSections
                            QuizSource.MISTAKES -> "${strings.quizMistakes} · ${counts[it]}"
                            QuizSource.FAVORITES -> "${strings.favorites} · ${counts[it]}"
                        }
                    },
                ) { wantedSource = it }
            }
        }
        if (sizes.size > 1) {
            Setting(strings.quizStepSize) {
                ChipRow(
                    sizes,
                    selected = { it == size },
                    label = { if (it == count && count <= Quiz.MAX_SIZE) "${strings.allSections} · $it" else "$it" },
                ) { wantedSize = it }
            }
        }
    }
}

@Composable
private fun Setting(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        content()
    }
}

@Composable
private fun <T> ChipRow(values: List<T>, selected: (T) -> Boolean, label: (T) -> String, onSelect: (T) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 2.dp)) {
        items(values) { item ->
            FilterChip(
                selected = selected(item),
                onClick = { onSelect(item) },
                label = { Text(label(item), maxLines = 1) },
                colors = softChipColors(),
            )
        }
    }
}

// ---------- Question ----------

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ColumnScope.QuizQuestion(
    catalog: AccountCatalog,
    language: AppLanguage,
    progress: QuizProgress,
    index: Int,
    scroll: ScrollState,
    onHint: () -> Unit,
    onAnswer: (String) -> Unit,
    onNext: () -> Unit,
    noteOpen: Boolean,
    onToggleNote: () -> Unit,
) {
    val strings = LocalStrings.current
    val question = progress.questions[index]
    val answer = progress.answers.getOrNull(index)
    val answered = answer != null
    val options = progress.options(index)
    val colors = LocalAnswerColors.current
    val isLast = index == progress.questions.lastIndex
    val correct = Quiz.countCorrect(progress.questions, progress.answers)
    val streak = Quiz.streak(progress.questions, progress.answers)
    val hidden = progress.hidden[index].orEmpty()
    val entry = catalog.find(question.key) ?: return
    val account = entry.account
    val haptics = LocalHapticFeedback.current
    // Option labels follow the current language, so a language change mid-quiz translates them.
    val label = { key: String ->
        val a = catalog.find(key)?.account
        if (a == null) "" else if (question.kind == QuestionKind.NAME) a.name[language] else a.number
    }

    Page(
        scroll = scroll,
        action = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (answered) {
                    SoftButton(onClick = onToggleNote, modifier = Modifier.heightIn(min = 52.dp).testTag("quiz_note")) {
                        Text(strings.description)
                        Icon(if (noteOpen) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, contentDescription = null)
                    }
                }
                Button(
                    onClick = onNext,
                    enabled = answered,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("quiz_next"),
                ) {
                    Text(if (isLast) strings.quizShowResult else strings.quizNext, style = MaterialTheme.typography.titleMedium)
                }
            }
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(strings.quizProgress(index + 1, progress.questions.size), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            if (streak >= Quiz.STREAK_TO_LEVEL_UP) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.padding(end = 12.dp)) {
                    Text(
                        strings.quizStreak(streak),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            }
            Icon(Icons.Filled.Check, contentDescription = null, tint = colors.right, modifier = Modifier.size(18.dp))
            Text("$correct", style = MaterialTheme.typography.labelLarge, color = colors.right)
            Spacer(Modifier.width(12.dp))
            Icon(Icons.Filled.Clear, contentDescription = null, tint = colors.wrong, modifier = Modifier.size(18.dp))
            Text("${progress.answers.size - correct}", style = MaterialTheme.typography.labelLarge, color = colors.wrong)
        }

        // A segment per question: green — right, red — wrong. In a long quiz gaps would eat the segments up.
        val gap = if (progress.questions.size > Quiz.SIZES.last()) 0.dp else 2.dp
        Row(
            Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            progress.questions.forEachIndexed { i, q ->
                val color = when {
                    i < progress.answers.size && progress.answers[i] == q.key -> colors.right
                    i < progress.answers.size -> colors.wrong
                    i == index -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                Box(Modifier.weight(1f).fillMaxHeight().background(color, RoundedCornerShape(gap)))
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(20.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (question.kind == QuestionKind.NAME) strings.quizAskNameLead else strings.quizAskNumberLead,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                if (question.kind == QuestionKind.NAME) {
                    Text(
                        account.number,
                        style = MaterialTheme.typography.displaySmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Text(account.name[language], style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { i, key ->
                if (key in hidden) return@forEachIndexed
                OptionButton(
                    number = i + 1,
                    text = label(key),
                    monospace = question.kind == QuestionKind.NUMBER,
                    state = when {
                        !answered -> OptionState.Idle
                        key == question.key -> OptionState.Right
                        key == answer -> OptionState.Wrong
                        else -> OptionState.Dim
                    },
                    onClick = {
                        haptics.performHapticFeedback(
                            if (key == question.key) HapticFeedbackType.Confirm else HapticFeedbackType.Reject,
                        )
                        onAnswer(key)
                    },
                )
            }
        }

        if (!answered) {
            SoftButton(
                onClick = onHint,
                enabled = hidden.isEmpty(),
                modifier = Modifier.fillMaxWidth().testTag("quiz_hint"),
            ) { Text(strings.quizHint) }
        } else {
            // The marks above already show the answer; the only thing left to add is where the account belongs.
            entry.parent?.let {
                Text(
                    "${strings.quizGroup}: ${it.account.number} · ${it.account.name[language]}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (noteOpen) {
                val requester = remember { BringIntoViewRequester() }
                LaunchedEffect(Unit) { requester.bringIntoView() }
                AccountNote(entry, language, Modifier.bringIntoViewRequester(requester).testTag("account_note"))
            }
        }
    }
}

private enum class OptionState { Idle, Right, Wrong, Dim }

@Composable
private fun OptionButton(number: Int, text: String, monospace: Boolean, state: OptionState, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val answerColors = LocalAnswerColors.current
    val strings = LocalStrings.current
    val border = when (state) {
        OptionState.Right -> answerColors.right
        OptionState.Wrong -> answerColors.wrong
        else -> colors.outlineVariant
    }
    val container = when (state) {
        OptionState.Right -> answerColors.rightContainer
        OptionState.Wrong -> answerColors.wrongContainer
        else -> colors.surfaceContainerLow
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = container,
        border = BorderStroke(if (state == OptionState.Right || state == OptionState.Wrong) 2.dp else 1.dp, border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = state == OptionState.Idle, role = Role.Button, onClick = onClick)
            // Screen readers announce the verdict as soon as it appears.
            .semantics { if (state == OptionState.Right || state == OptionState.Wrong) liveRegion = LiveRegionMode.Polite }
            .testTag("quiz_option_$number"),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(28.dp).background(colors.surfaceVariant, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text("$number", style = MaterialTheme.typography.labelLarge) }
            Spacer(Modifier.width(12.dp))
            Text(
                text,
                style = if (monospace) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                fontFamily = if (monospace) FontFamily.Monospace else null,
                color = if (state == OptionState.Dim) colors.onSurfaceVariant else colors.onSurface,
                modifier = Modifier.weight(1f),
            )
            when (state) {
                OptionState.Right -> Icon(Icons.Filled.Check, contentDescription = strings.quizCorrect, tint = answerColors.right)
                OptionState.Wrong -> Icon(Icons.Filled.Clear, contentDescription = strings.quizWrong, tint = answerColors.wrong)
                else -> {}
            }
        }
    }
}

// ---------- Result ----------

private fun formatDuration(ms: Long): String {
    val seconds = Math.round(ms / 1000.0)
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}

@Composable
private fun ColumnScope.QuizResult(
    catalog: AccountCatalog,
    language: AppLanguage,
    result: QuizState.Result,
    scroll: ScrollState,
    onAgain: () -> Unit,
    onRetryMistakes: (List<Question>) -> Unit,
    onSetup: () -> Unit,
) {
    val strings = LocalStrings.current
    val colors = LocalAnswerColors.current
    val p = result.progress
    // After quitting early only the answered questions count.
    val answered = p.questions.take(p.answers.size)
    val correct = Quiz.countCorrect(answered, p.answers)
    val percent = if (answered.isEmpty()) 0 else Math.round(correct * 100f / answered.size)
    val praise = strings.quizPraise[when {
        percent >= 90 -> 0
        percent >= 70 -> 1
        percent >= 50 -> 2
        else -> 3
    }]
    val mistakes = answered.filterIndexed { i, q -> p.answers[i] != q.key }
    val hints = p.hidden.size

    Page(scroll) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { percent / 100f },
                    modifier = Modifier.size(132.dp),
                    strokeWidth = 10.dp,
                    color = if (percent >= 50) colors.right else colors.wrong,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Text("$percent%", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Text(strings.quizScore(correct, answered.size), style = MaterialTheme.typography.titleLarge)
            Text(praise, style = MaterialTheme.typography.bodyLarge)
            Text(
                "${strings.quizTime} ${formatDuration(result.durationMs)}" + if (hints > 0) " · ${strings.quizHintsUsed(hints)}" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (result.newBest) {
                Text(strings.quizNewBest, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.tertiary)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (mistakes.isNotEmpty()) {
                Button(onClick = { onRetryMistakes(mistakes) }, modifier = Modifier.fillMaxWidth().testTag("quiz_retry")) {
                    Text("${strings.quizRetryMistakes} · ${mistakes.size}")
                }
                FilledTonalButton(onClick = onAgain, modifier = Modifier.fillMaxWidth()) { Text(strings.quizAgain) }
            } else {
                Button(onClick = onAgain, modifier = Modifier.fillMaxWidth().testTag("quiz_again")) { Text(strings.quizAgain) }
            }
            SoftButton(onClick = onSetup, modifier = Modifier.fillMaxWidth()) { Text(strings.quizSettings) }
        }

        Text(strings.quizReview, style = MaterialTheme.typography.titleMedium)
        if (mistakes.isEmpty()) {
            Text(strings.quizNoMistakes, style = MaterialTheme.typography.bodyMedium, color = colors.right)
        }
        // Mistakes first, then the right answers.
        val review = answered.indices.sortedBy { if (p.answers[it] == answered[it].key) 1 else 0 }
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth(),
        ) {
            review.forEach { i ->
                val q = answered[i]
                val right = p.answers[i] == q.key
                val entry = catalog.find(q.key) ?: return@forEach
                val account = entry.account
                var open by remember(q.key) { mutableStateOf(false) }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClickLabel = strings.description) { open = !open }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        if (right) Icons.Filled.Check else Icons.Filled.Clear,
                        contentDescription = null,
                        tint = if (right) colors.right else colors.wrong,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${account.number} – ${account.name[language]}", style = MaterialTheme.typography.bodyMedium)
                        if (!right) {
                            val yours = catalog.find(p.answers[i])?.account
                            val yoursText = if (yours == null) "" else if (q.kind == QuestionKind.NAME) yours.name[language] else yours.number
                            Row {
                                Text("${strings.quizYourAnswer}: ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    yoursText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.wrong,
                                    textDecoration = TextDecoration.LineThrough,
                                )
                            }
                        }
                        if (i in p.hidden) {
                            Text(strings.quizWithHint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Icon(
                        if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                if (open) AccountNote(entry, language, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
            }
        }
    }
}

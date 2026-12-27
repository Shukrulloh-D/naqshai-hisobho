package com.note.fehrist.quiz

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.note.fehrist.data.AccountCatalog
import com.note.fehrist.data.AccountDomain
import com.note.fehrist.data.AppLanguage
import com.note.fehrist.data.QuizRecords
import com.note.fehrist.ui.LocalStrings
import com.note.fehrist.ui.list.sectionLabel
import com.note.fehrist.ui.softChipColors

private const val RANGE_FIELD_WIDTH = 112

/** Everything is already chosen: the chart opened in the list, the last section and size. The quiz can be started at once. */
@Composable
internal fun ColumnScope.QuizSetup(
    catalog: AccountCatalog,
    language: AppLanguage,
    records: QuizRecords,
    listDomain: AccountDomain,
    favorites: Set<String>,
    scroll: ScrollState,
    onStart: (QuizConfig) -> Unit,
) {
    val strings = LocalStrings.current
    val last = records.last
    // The section and the range are kept only if the last quiz was on the same chart.
    val lastHere = last?.takeIf { it.domain == listDomain }
    var domain by rememberSaveable { mutableStateOf(listDomain) }
    var section by rememberSaveable { mutableStateOf(lastHere?.section) }
    var from by rememberSaveable { mutableStateOf(lastHere?.range?.from.orEmpty()) }
    var to by rememberSaveable { mutableStateOf(lastHere?.range?.to.orEmpty()) }
    var mode by rememberSaveable { mutableStateOf(last?.mode ?: QuizMode.TRAIN) }
    var timed by rememberSaveable { mutableStateOf(last?.timed ?: false) }
    var wantedSize by rememberSaveable { mutableStateOf(last?.size ?: Quiz.SIZES.first()) }
    var wantedSource by rememberSaveable { mutableStateOf(QuizSource.ALL) }
    val clearRange = {
        from = ""
        to = ""
    }

    // Sections with too few accounts for four options are not offered.
    val sections = remember(catalog, domain, language) {
        catalog.sections(domain).filter {
            Quiz.pool(catalog, domain, it.account.key, language).size >= Quiz.OPTIONS_PER_QUESTION
        }
    }
    val effectiveSection = section.takeIf { key -> sections.any { it.account.key == key } }
    val sectionPool = remember(catalog, domain, effectiveSection, language) { Quiz.pool(catalog, domain, effectiveSection, language) }
    val limits = remember(sectionPool) { sectionPool.minOfOrNull { it.account.number }.orEmpty() to sectionPool.maxOfOrNull { it.account.number }.orEmpty() }
    val range = NumberRange(from, to).takeIf { from.isNotEmpty() || to.isNotEmpty() }
    val pool = remember(sectionPool, range) { if (range == null) sectionPool else sectionPool.filter { it.account.number in range } }
    val today = remember { dayNumber() }
    val counts = remember(pool, records.memory, favorites) {
        QuizSource.entries.associateWith { s -> pool.count { s.matches(it.account.key, records.memory, favorites, today) } }
    }
    val learned = remember(pool, records.memory) { pool.count { records.memory[it.account.key]?.learned == true } }
    // While every account is new, "New" is the same as "All".
    val sources = QuizSource.entries.filter { it == QuizSource.ALL || counts.getValue(it) in 1 until pool.size }
    val source = wantedSource.takeIf { it in sources } ?: QuizSource.ALL
    val count = counts.getValue(source)
    val sizes = Quiz.sizesFor(count)
    val size = sizes.lastOrNull { it <= wantedSize } ?: sizes.first()
    val tooFew = sectionPool.size < Quiz.OPTIONS_PER_QUESTION
    val config = if (tooFew || count == 0) null else QuizConfig(domain, effectiveSection, size, source, mode, timed, range)
    val record = config?.takeIf { source == QuizSource.ALL && mode != QuizMode.CARDS }?.let { records.best[it.key] }
    val note = when {
        tooFew -> strings.quizTooFew
        count == 0 -> strings.quizRangeEmpty
        else -> record?.let { strings.quizBest(it.correct, it.total) }
    }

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
                onClick = { config?.let(onStart) },
                enabled = config != null,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("quiz_start"),
            ) { Text(strings.quizStart, style = MaterialTheme.typography.titleMedium) }
        },
    ) {
        Text(strings.quizLead, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ModePicker(mode) { mode = it }
        if (mode == QuizMode.EXAM) {
            Setting(strings.quizTimeLimit) {
                Chips(
                    listOf(false, true),
                    selected = { it == timed },
                    label = { if (it) strings.quizMinutes(Quiz.examMinutes(size)) else strings.quizNoLimit },
                ) { timed = it }
            }
        }
        Setting(strings.chart) {
            Chips(AccountDomain.entries.filter { it in catalog.domains }, selected = { it == domain }, label = { strings.domainShort(it) }) {
                domain = it
                section = null
                clearRange()
            }
        }
        Setting(strings.quizSection) {
            Chips(
                listOf<AccountCatalog.Entry?>(null) + sections,
                selected = { it?.account?.key == effectiveSection },
                label = { it?.let { e -> sectionLabel(e.account.name[language]) } ?: strings.allSections },
            ) {
                section = it?.account?.key
                clearRange()
            }
            if (learned > 0) {
                Text(
                    strings.quizLearned(learned, pool.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Setting(strings.quizRange) {
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                // Empty fields are the whole section: its limits are shown inside them.
                RangeField(strings.quizRangeFrom, from, limits.first, "quiz_from") { from = it }
                RangeField(strings.quizRangeTo, to, limits.second, "quiz_to") { to = it }
                Text(
                    strings.quizRangeCount(pool.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // Nothing to choose from at first: the row appears with the first answer or favorite.
        if (sources.size > 1) {
            Setting(strings.quizSource) {
                Chips(
                    sources,
                    selected = { it == source },
                    label = {
                        val title = when (it) {
                            QuizSource.ALL -> return@Chips strings.allSections
                            QuizSource.NEW -> strings.quizNew
                            QuizSource.MISTAKES -> strings.quizMistakes
                            QuizSource.REVIEW -> strings.quizReviewDue
                            QuizSource.FAVORITES -> strings.favorites
                        }
                        "$title · ${counts[it]}"
                    },
                ) { wantedSource = it }
            }
        }
        if (sizes.size > 1) {
            Setting(strings.quizStepSize) {
                Chips(
                    sizes,
                    selected = { it == size },
                    label = { if (it == count && count <= Quiz.MAX_SIZE) "${strings.allSections} · $it" else "$it" },
                ) { wantedSize = it }
            }
        }
    }
}

/** Three tiles with an explanation each, so the difference is clear without trying. */
@Composable
private fun ModePicker(selected: QuizMode, onSelect: (QuizMode) -> Unit) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    Row(Modifier.height(IntrinsicSize.Max).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        QuizMode.entries.forEach { mode ->
            val isSelected = mode == selected
            Surface(
                selected = isSelected,
                onClick = { onSelect(mode) },
                shape = MaterialTheme.shapes.medium,
                color = if (isSelected) colors.surfaceContainer else colors.surface,
                border = if (isSelected) BorderStroke(2.dp, colors.primary) else BorderStroke(1.dp, colors.outlineVariant),
                modifier = Modifier.weight(1f).fillMaxHeight().semantics { role = Role.RadioButton }.testTag("quiz_mode_${mode.name}"),
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        when (mode) {
                            QuizMode.TRAIN -> QuizIcons.Bolt
                            QuizMode.EXAM -> QuizIcons.Timer
                            QuizMode.CARDS -> QuizIcons.Layers
                        },
                        contentDescription = null,
                        tint = if (isSelected) colors.primary else colors.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(strings.quizModeTitles[mode.ordinal], style = MaterialTheme.typography.titleSmall)
                    Text(strings.quizModeHints[mode.ordinal], style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun RangeField(label: String, value: String, limit: String, tag: String, onChange: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = value,
            onValueChange = { text -> onChange(text.filter { it in '0'..'9' }.take(limit.length)) },
            placeholder = { Text(limit, color = MaterialTheme.colorScheme.outline) },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            modifier = Modifier.width(RANGE_FIELD_WIDTH.dp).semantics { contentDescription = label }.testTag(tag),
        )
    }
}

@Composable
private fun Setting(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Chips(values: List<T>, selected: (T) -> Boolean, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach { item ->
            FilterChip(
                selected = selected(item),
                onClick = { onSelect(item) },
                label = { Text(label(item), maxLines = 1) },
                shape = MaterialTheme.shapes.small,
                colors = softChipColors(),
            )
        }
    }
}

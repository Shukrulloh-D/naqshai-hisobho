package com.note.fehrist.quiz

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.note.fehrist.data.Account
import com.note.fehrist.data.AccountCatalog
import com.note.fehrist.data.AppLanguage
import com.note.fehrist.ui.LocalStrings
import com.note.fehrist.ui.SoftButton
import com.note.fehrist.ui.detail.AccountNote
import com.note.fehrist.ui.theme.LocalAnswerColors

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ColumnScope.QuizQuestion(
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
                    shape = MaterialTheme.shapes.small,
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
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.padding(end = 12.dp)) {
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

        ProgressTrack(progress.questions.size) { i ->
            when {
                i < progress.answers.size -> if (progress.isRight(i)) colors.right else colors.wrong
                i == index -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
        }

        Prompt(question, account, language)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { i, key ->
                if (key in hidden) return@forEachIndexed
                OptionButton(
                    number = i + 1,
                    text = catalog.label(question.kind, key, language),
                    isNumber = question.kind == QuestionKind.NUMBER,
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
                QuizNote(entry, language, Modifier.bringIntoViewRequester(requester).testTag("account_note"))
            }
        }
    }
}

/** What an option is called: the opposite of what the question shows. Follows the current language. */
internal fun AccountCatalog.label(kind: QuestionKind, key: String?, language: AppLanguage): String {
    val account = key?.let { find(it) }?.account ?: return ""
    return if (kind == QuestionKind.NAME) account.name[language] else account.number
}

/** A segment per question. In a long quiz gaps would eat the segments up. */
@Composable
internal fun ProgressTrack(count: Int, color: @Composable (Int) -> Color) {
    val gap = if (count > Quiz.SIZES.last()) 0.dp else 2.dp
    Row(
        Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        repeat(count) { Box(Modifier.weight(1f).fillMaxHeight().background(color(it), RoundedCornerShape(gap))) }
    }
}

/** The question: the number or the name of an account. */
@Composable
internal fun Prompt(question: Question, account: Account, language: AppLanguage) {
    val strings = LocalStrings.current
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val byNumber = question.kind == QuestionKind.NAME
            Text(
                if (byNumber) strings.quizAskNameLead else strings.quizAskNumberLead,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (byNumber) {
                Text(account.number, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            } else {
                Text(account.name[language], style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** The account inside the quiz: its description and what its section means in plain words. */
@Composable
internal fun QuizNote(entry: AccountCatalog.Entry, language: AppLanguage, modifier: Modifier = Modifier) {
    AccountNote(entry, language, modifier) {
        val plain = plainWords(entry) ?: return@AccountNote
        HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text(LocalStrings.current.quizPlainWords, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(plain[language], style = MaterialTheme.typography.bodyMedium)
    }
}

/** Selected — chosen in an exam, where right or wrong is not shown yet. */
internal enum class OptionState { Idle, Selected, Right, Wrong, Dim }

@Composable
internal fun OptionButton(number: Int, text: String, isNumber: Boolean, state: OptionState, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val answerColors = LocalAnswerColors.current
    val strings = LocalStrings.current
    val border = when (state) {
        OptionState.Right -> answerColors.right
        OptionState.Wrong -> answerColors.wrong
        OptionState.Selected -> colors.primary
        else -> colors.outlineVariant
    }
    val container = when (state) {
        OptionState.Right -> answerColors.rightContainer
        OptionState.Wrong -> answerColors.wrongContainer
        OptionState.Selected -> colors.surfaceContainerHigh
        else -> colors.surfaceContainerLow
    }
    val open = state == OptionState.Idle || state == OptionState.Selected
    val shape = MaterialTheme.shapes.small
    Surface(
        shape = shape,
        color = container,
        border = BorderStroke(if (state == OptionState.Idle || state == OptionState.Dim) 1.dp else 2.dp, border),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(enabled = open, role = Role.Button, onClick = onClick)
            // Screen readers announce the verdict as soon as it appears.
            .semantics {
                if (state == OptionState.Selected) selected = true
                if (state == OptionState.Right || state == OptionState.Wrong) liveRegion = LiveRegionMode.Polite
            }
            .testTag("quiz_option_$number"),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(28.dp).background(colors.surfaceVariant, MaterialTheme.shapes.extraSmall),
                contentAlignment = Alignment.Center,
            ) { Text("$number", style = MaterialTheme.typography.labelLarge) }
            Spacer(Modifier.width(12.dp))
            Text(
                text,
                style = if (isNumber) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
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

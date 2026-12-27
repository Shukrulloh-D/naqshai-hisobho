package com.note.fehrist.quiz

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.note.fehrist.data.AccountCatalog
import com.note.fehrist.data.AppLanguage
import com.note.fehrist.ui.LocalStrings
import com.note.fehrist.ui.SoftButton
import com.note.fehrist.ui.theme.LocalAnswerColors

@Composable
internal fun ColumnScope.QuizResult(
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
    val scored = p.scored
    val correct = scored.count(p::isRight)
    val percent = if (scored.isEmpty()) 0 else Math.round(correct * 100f / scored.size)
    val praise = strings.quizPraise[when {
        percent >= 90 -> 0
        percent >= 70 -> 1
        percent >= 50 -> 2
        else -> 3
    }]
    val mistakes = scored.filterNot(p::isRight).map { p.questions[it] }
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
            Text(strings.quizScore(correct, scored.size), style = MaterialTheme.typography.titleLarge)
            if (p.isExam) {
                Text(strings.quizGrade(Quiz.grade(percent)), style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("quiz_grade"))
            }
            Text(if (result.timeUp) strings.quizTimeUp else praise, style = MaterialTheme.typography.bodyLarge)
            Text(
                "${strings.quizTime} ${formatTime(Math.round(result.durationMs / 1000.0))}" + if (hints > 0) " · ${strings.quizHintsUsed(hints)}" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (result.newBest) {
                Text(strings.quizNewBest, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.tertiary)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (mistakes.isNotEmpty()) {
                Button(onClick = { onRetryMistakes(mistakes) }, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth().testTag("quiz_retry")) {
                    Text("${strings.quizRetryMistakes} · ${mistakes.size}")
                }
                FilledTonalButton(onClick = onAgain, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) { Text(strings.quizAgain) }
            } else {
                Button(onClick = onAgain, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth().testTag("quiz_again")) { Text(strings.quizAgain) }
            }
            SoftButton(onClick = onSetup, modifier = Modifier.fillMaxWidth()) { Text(strings.quizSettings) }
        }

        Text(strings.quizReview, style = MaterialTheme.typography.titleMedium)
        if (mistakes.isEmpty()) {
            Text(strings.quizNoMistakes, style = MaterialTheme.typography.bodyMedium, color = colors.right)
        }
        // Mistakes first, then the right answers.
        val review = scored.sortedBy(p::isRight)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth(),
        ) {
            review.forEach { i ->
                val q = p.questions[i]
                val right = p.isRight(i)
                val entry = catalog.find(q.key) ?: return@forEach
                val account = entry.account
                var open by rememberSaveable(q.key) { mutableStateOf(false) }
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
                        val yours = p.answers[i]
                        if (yours == null) {
                            Text(strings.quizNoAnswer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else if (!right && yours != UNKNOWN) {
                            Row {
                                Text("${strings.quizYourAnswer}: ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    catalog.label(q.kind, yours, language),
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
                if (open) QuizNote(entry, language, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
            }
        }
    }
}

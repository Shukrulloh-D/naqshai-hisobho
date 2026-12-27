package com.note.fehrist.quiz

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.note.fehrist.data.AccountCatalog
import com.note.fehrist.data.AppLanguage
import com.note.fehrist.ui.LocalStrings
import com.note.fehrist.ui.SoftButton

/** A question of an exam: right or wrong is seen only at the end, and until then the answer can be changed. */
@Composable
internal fun ColumnScope.QuizExam(
    catalog: AccountCatalog,
    language: AppLanguage,
    progress: QuizProgress,
    index: Int,
    scroll: ScrollState,
    onAnswer: (String) -> Unit,
    onGoTo: (Int) -> Unit,
    onFinish: () -> Unit,
) {
    val strings = LocalStrings.current
    val question = progress.questions[index]
    val account = catalog.find(question.key)?.account ?: return
    val isLast = index == progress.questions.lastIndex
    val unanswered = progress.answers.count { it == null }

    Page(
        scroll = scroll,
        action = {
            if (isLast && unanswered > 0) {
                SoftButton(
                    onClick = { onGoTo(progress.answers.indexOf(null)) },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("quiz_unanswered"),
                ) { Text(strings.quizUnanswered(unanswered)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SoftButton(
                    onClick = { onGoTo(index - 1) },
                    enabled = index > 0,
                    modifier = Modifier.heightIn(min = 52.dp).testTag("quiz_previous"),
                ) { Text(strings.back) }
                Button(
                    onClick = { if (isLast) onFinish() else onGoTo(index + 1) },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("quiz_next"),
                ) { Text(if (isLast) strings.quizFinish else strings.quizNext, style = MaterialTheme.typography.titleMedium) }
            }
        },
    ) {
        Text(strings.quizProgress(index + 1, progress.questions.size), style = MaterialTheme.typography.labelLarge)
        ProgressTrack(progress.questions.size) { i ->
            when {
                i == index -> MaterialTheme.colorScheme.outline
                progress.answers[i] != null -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
        }
        Prompt(question, account, language)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            progress.options(index).forEachIndexed { i, key ->
                OptionButton(
                    number = i + 1,
                    text = catalog.label(question.kind, key, language),
                    isNumber = question.kind == QuestionKind.NUMBER,
                    state = if (progress.answers[index] == key) OptionState.Selected else OptionState.Idle,
                    onClick = { onAnswer(key) },
                )
            }
        }
    }
}

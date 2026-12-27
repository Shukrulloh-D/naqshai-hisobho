package com.note.fehrist.quiz

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.note.fehrist.data.AccountCatalog
import com.note.fehrist.data.AppLanguage
import com.note.fehrist.ui.LocalStrings
import com.note.fehrist.ui.theme.LocalAnswerColors

/** A card without options: recalling is harder than recognizing, but it is remembered better. */
@Composable
internal fun ColumnScope.QuizCard(
    catalog: AccountCatalog,
    language: AppLanguage,
    question: Question,
    left: Int,
    total: Int,
    scroll: ScrollState,
    onGrade: (Boolean) -> Unit,
) {
    val strings = LocalStrings.current
    val colors = LocalAnswerColors.current
    val entry = catalog.find(question.key) ?: return
    var flipped by rememberSaveable { mutableStateOf(false) }

    Page(
        scroll = scroll,
        action = {
            if (flipped) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GradeButton(strings.quizDontKnow, Icons.Filled.Clear, colors.wrong, colors.wrongContainer, "quiz_unknown") { onGrade(false) }
                    GradeButton(strings.quizKnow, Icons.Filled.Check, colors.right, colors.rightContainer, "quiz_known") { onGrade(true) }
                }
            } else {
                Button(
                    onClick = { flipped = true },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("quiz_flip"),
                ) { Text(strings.quizShowAnswer, style = MaterialTheme.typography.titleMedium) }
            }
        },
    ) {
        Text(strings.quizCardsLeft(left), style = MaterialTheme.typography.labelLarge)
        ProgressTrack(total) { if (it < total - left) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant }
        Prompt(question, entry.account, language)
        if (flipped) {
            Text(
                catalog.label(question.kind, question.key, language),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("quiz_card_answer"),
            )
            QuizNote(entry, language)
        }
    }
}

@Composable
private fun RowScope.GradeButton(text: String, icon: ImageVector, color: Color, container: Color, tag: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = color),
        modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag(tag),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

package com.note.fehrist.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.note.fehrist.data.Account
import com.note.fehrist.data.AccountCatalog
import com.note.fehrist.data.AppLanguage
import com.note.fehrist.ui.LocalStrings

/** Description in [language]; English falls back to the official Russian text where no English exists. */
internal fun descriptionOf(account: Account, language: AppLanguage): String =
    account.description[language].ifBlank {
        if (language == AppLanguage.EN) account.description[AppLanguage.RU] else ""
    }

internal data class ResolvedDescription(
    val text: String,
    /** The group whose text is shown, because the account has none of its own. */
    val group: Account?,
    /** The Ministry of Finance publishes some texts only in Tajik and Russian. */
    val shownInRussian: Boolean,
)

/** Accounts without their own text show the description of the closest group that has one. */
internal fun resolveDescription(entry: AccountCatalog.Entry, language: AppLanguage): ResolvedDescription {
    val own = descriptionOf(entry.account, language)
    val group = if (own.isNotBlank()) null
    else entry.ancestors.lastOrNull { descriptionOf(it.account, language).isNotBlank() }?.account
    val text = own.ifBlank { group?.let { descriptionOf(it, language) }.orEmpty() }
    val shownInRussian = language == AppLanguage.EN && text.isNotBlank() && (group ?: entry.account).description.en.isBlank()
    return ResolvedDescription(text, group, shownInRussian)
}

/** The account's description inside another screen: in the quiz it is read without leaving the question. */
@Composable
internal fun AccountNote(
    entry: AccountCatalog.Entry,
    language: AppLanguage,
    modifier: Modifier = Modifier,
    extra: @Composable ColumnScope.() -> Unit = {},
) {
    val strings = LocalStrings.current
    val description = resolveDescription(entry, language)
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val notes = listOfNotNull(
                description.group?.let { strings.groupDescription(it.number) },
                strings.officialTextInRussian.takeIf { description.shownInRussian },
            )
            notes.forEach {
                Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(description.text.ifBlank { strings.noDescription }, style = MaterialTheme.typography.bodyMedium)
            extra()
        }
    }
}

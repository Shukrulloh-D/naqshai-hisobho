package com.note.fehrist.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.note.fehrist.BuildConfig
import com.note.fehrist.data.AccountDomain
import com.note.fehrist.ui.APP_BRAND
import com.note.fehrist.ui.LocalStrings
import com.note.fehrist.ui.SoftButton
import com.note.fehrist.ui.welcome.AppLogo

private const val PRIVACY_POLICY_URL = "https://shukrulloh-d.github.io/fehrist-privacy/"

// Official sources of the data (Google Play: government information must link to its source).
private val SOURCE_URLS = linkedMapOf(
    AccountDomain.CREDIT to "https://nbt.tj/",
    AccountDomain.ISLAMIC to "https://nbt.tj/files/islamik_banking/FEHRAST%20HT_TQI.pdf",
    AccountDomain.BUSINESS to "https://moliya.tj/Documents/Index/366",
    AccountDomain.BUDGET to "https://moliya.tj/Documents/Index/366",
)

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val strings = LocalStrings.current
    val uriHandler = LocalUriHandler.current

    SettingsPage(strings.about, onBack) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppLogo(size = 48)
            Spacer(Modifier.width(12.dp))
            Text(APP_BRAND, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Text(strings.aboutText, style = MaterialTheme.typography.bodyMedium)
        Text(strings.legalBasisTitle, style = MaterialTheme.typography.titleSmall)
        Text(strings.legalBasis, style = MaterialTheme.typography.bodySmall)
        Text(strings.islamicBasis, style = MaterialTheme.typography.bodySmall)
        Text(strings.businessBasis, style = MaterialTheme.typography.bodySmall)
        Text(strings.budgetBasis, style = MaterialTheme.typography.bodySmall)
        Text(strings.dataSource, style = MaterialTheme.typography.bodySmall)
        Text(strings.sourcesTitle, style = MaterialTheme.typography.titleSmall)
        Column {
            SOURCE_URLS.forEach { (domain, url) ->
                SoftButton(onClick = { uriHandler.openUri(url) }) {
                    Text(strings.sourceName(domain), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Text(
            strings.disclaimer,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SoftButton(
            onClick = { uriHandler.openUri(PRIVACY_POLICY_URL) },
            modifier = Modifier.testTag("privacy_policy"),
        ) { Text(strings.privacyPolicy) }
        Text(
            strings.version(BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

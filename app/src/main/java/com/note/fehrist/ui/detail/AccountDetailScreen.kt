package com.note.fehrist.ui.detail

import android.content.ClipData
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.note.fehrist.data.AccountCatalog
import com.note.fehrist.data.AppLanguage
import com.note.fehrist.ui.AppIcons
import com.note.fehrist.ui.LocalStrings
import com.note.fehrist.ui.Strings
import com.note.fehrist.ui.list.AccountNumber
import com.note.fehrist.ui.list.sectionLabel
import com.note.fehrist.ui.softIconColors
import com.note.fehrist.ui.theme.LocalHighlightColors
import kotlinx.coroutines.launch

/** The large number and the name come right after the path. */
private const val HEADER_INDEX = 1

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountDetailScreen(
    loading: Boolean,
    entry: AccountCatalog.Entry?,
    language: AppLanguage,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onOpenAccount: (String) -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val headerScrolledAway by remember { derivedStateOf { listState.firstVisibleItemIndex > HEADER_INDEX } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    // The large number is on the page: the bar repeats it only when that one is scrolled away.
                    if (entry != null && headerScrolledAway) Text(entry.account.number, fontWeight = FontWeight.Bold)
                },
                navigationIcon = {
                    IconButton(onClick = onBack, colors = softIconColors()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
                    }
                },
                actions = {
                    if (entry != null) {
                        IconButton(onClick = onToggleFavorite, colors = softIconColors()) {
                            Icon(
                                if (isFavorite) Icons.Filled.Star else AppIcons.StarBorder,
                                contentDescription = if (isFavorite) strings.removeFromFavorites else strings.addToFavorites,
                                tint = if (isFavorite) LocalHighlightColors.current.star else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(colors = softIconColors(), onClick = {
                            val text = shareText(entry, language, strings)
                            scope.launch {
                                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(entry.account.number, text)))
                                snackbar.showSnackbar(strings.copied)
                            }
                        }) {
                            Icon(AppIcons.ContentCopy, contentDescription = strings.copy)
                        }
                        IconButton(colors = softIconColors(), onClick = {
                            val intent = Intent(Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, shareText(entry, language, strings))
                            context.startActivity(Intent.createChooser(intent, strings.share))
                        }) {
                            Icon(Icons.Filled.Share, contentDescription = strings.share)
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (entry == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                if (loading) CircularProgressIndicator()
                else Text(strings.notFound, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Scaffold
        }
        val account = entry.account
        val description = resolveDescription(entry, language)

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .wrapContentWidth()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "path") { Path(entry, language, onOpenAccount) }

            item(key = "header") {
                SelectionContainer {
                    Column {
                        Text(
                            account.number,
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            account.name[language],
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            item(key = "description") {
                Section(description.group?.let { strings.groupDescription(it.number) } ?: strings.description) {
                    if (description.shownInRussian) {
                        Text(
                            strings.officialTextInRussian,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                    SelectionContainer {
                        Text(
                            description.text.ifBlank { strings.noDescription },
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (description.text.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            item(key = "translations") {
                Section(strings.inOtherLanguages) {
                    SelectionContainer {
                        Column {
                            AppLanguage.entries.filter { it != language }.forEach { other ->
                                Row(Modifier.padding(vertical = 3.dp)) {
                                    Text(
                                        other.nativeName,
                                        modifier = Modifier.widthIn(min = 72.dp).alignByBaseline(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        account.name[other],
                                        modifier = Modifier.weight(1f).alignByBaseline(),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (entry.children.isNotEmpty()) {
                item(key = "children") {
                    Section("${strings.subaccounts} · ${entry.children.size}") {
                        entry.children.forEachIndexed { index, child ->
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ChildRow(child, language) { onOpenAccount(child.account.key) }
                        }
                    }
                }
            }
        }
    }
}

/** Where the account is in the chart: "Кредитные › Активы › Ссуды". Every step but the chart opens its group. */
@Composable
private fun Path(entry: AccountCatalog.Entry, language: AppLanguage, onOpenAccount: (String) -> Unit) {
    val strings = LocalStrings.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
        Text(strings.domainShort(entry.account.domain), style = MaterialTheme.typography.bodyMedium, color = muted)
        entry.ancestors.forEach { ancestor ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.padding(horizontal = 2.dp).size(18.dp),
                    tint = muted,
                )
                Text(
                    sectionLabel(ancestor.account.name[language]),
                    modifier = Modifier.clickable { onOpenAccount(ancestor.account.key) }.padding(vertical = 10.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** A part of the page under a bold rule, as in a ledger. */
@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.onSurface)
        Text(title, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp), style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
private fun ChildRow(child: AccountCatalog.Entry, language: AppLanguage, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AccountNumber(child.account.number)
        Spacer(Modifier.width(12.dp))
        Text(
            child.account.name[language],
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
        )
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
        )
    }
}

internal fun shareText(entry: AccountCatalog.Entry, language: AppLanguage, strings: Strings): String {
    val account = entry.account
    return buildString {
        append(strings.account).append(' ').append(account.number).append(" — ").append(account.name[language])
        val description = descriptionOf(account, language)
        if (description.isNotBlank()) append("\n\n").append(description)
    }
}

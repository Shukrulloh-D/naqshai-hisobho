package com.note.fehrist.ui.entries

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.note.fehrist.data.AccountCatalog
import com.note.fehrist.data.AccountDomain
import com.note.fehrist.data.AppLanguage
import com.note.fehrist.data.EntryTopic
import com.note.fehrist.data.JournalEntries
import com.note.fehrist.data.JournalEntry
import com.note.fehrist.ui.LocalStrings
import com.note.fehrist.ui.SoftButton
import com.note.fehrist.ui.softIconColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// The address of the PDF itself changes; the page with the list of documents is permanent.
private const val SOURCE_URL = "https://moliya.tj/Documents/Index/366"

/** Typical journal entries of enterprises: the operation, then its debit and credit. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntriesScreen(
    catalog: AccountCatalog?,
    language: AppLanguage,
    onOpenAccount: (String) -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    val assets = LocalContext.current.applicationContext.assets
    val uriHandler = LocalUriHandler.current
    val focusManager = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }
    val topics by produceState(emptyList<EntryTopic>()) {
        value = withContext(Dispatchers.IO) {
            JournalEntries.parse(assets.open("entries.json").bufferedReader().use { it.readText() })
        }
    }

    fun key(number: String) = "${AccountDomain.BUSINESS.code}:$number"
    fun name(number: String) = catalog?.find(key(number))?.account?.name?.get(language).orEmpty()
    val shown = remember(topics, query, language, catalog) { JournalEntries.filter(topics, query, language, ::name) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.entries, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, colors = softIconColors()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .wrapContentWidth()
                .widthIn(max = 640.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("entries_search"),
                placeholder = { Text(strings.entriesSearch, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = strings.clearSearch)
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            )
            // Before the entries are read there is only the source at the end, and the list would open scrolled to it.
            if (topics.isEmpty()) return@Column
            LazyColumn(
                state = rememberSaveable(query, saver = LazyListState.Saver) { LazyListState() },
                modifier = Modifier.fillMaxSize().testTag("entries_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            ) {
                if (shown.isEmpty()) {
                    item(key = "empty") { Text(strings.nothingFound, Modifier.padding(vertical = 24.dp)) }
                }
                shown.forEach { topic ->
                    item(key = topic.id, contentType = "title") {
                        Text(
                            topic.title[language],
                            modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.onSurface)
                    }
                    items(topic.entries, key = { "${topic.id}|${it.text.ru}" }, contentType = { "entry" }) { entry ->
                        EntryRow(entry, language, ::name) { onOpenAccount(key(it)) }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
                item(key = "source", contentType = "source") {
                    Column(Modifier.padding(top = 24.dp)) {
                        SoftButton(onClick = { uriHandler.openUri(SOURCE_URL) }) { Text(strings.entriesSource) }
                        Text(
                            strings.entriesNote,
                            modifier = Modifier.padding(top = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryRow(entry: JournalEntry, language: AppLanguage, name: (String) -> String, onOpen: (String) -> Unit) {
    val strings = LocalStrings.current
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(entry.text[language], style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        Text(
            strings.entriesPage(entry.page(language)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Side(strings.debit, entry.debit, name, onOpen)
        Side(strings.credit, entry.credit, name, onOpen)
    }
}

@Composable
private fun Side(label: String, numbers: List<String>, name: (String) -> String, onOpen: (String) -> Unit) {
    numbers.forEachIndexed { index, number ->
        Row(
            Modifier.fillMaxWidth().clickable { onOpen(number) }.heightIn(min = 48.dp).padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (index == 0) label else "",
                modifier = Modifier.widthIn(min = 64.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                number,
                modifier = Modifier.widthIn(min = 60.dp),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(name(number), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

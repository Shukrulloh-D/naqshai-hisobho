package com.note.fehrist.ui.list

import androidx.compose.material3.FilledTonalButton
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.note.fehrist.data.AccountCatalog
import com.note.fehrist.data.AccountDomain
import com.note.fehrist.data.AppLanguage
import com.note.fehrist.data.search.matchRanges
import com.note.fehrist.data.search.matchReason
import com.note.fehrist.ui.AppIcons
import com.note.fehrist.ui.LocalStrings
import com.note.fehrist.ui.SoftButton
import com.note.fehrist.ui.detail.descriptionOf
import com.note.fehrist.ui.softChipColors
import com.note.fehrist.ui.softIconColors
import com.note.fehrist.ui.theme.LocalHighlightColors
import com.note.fehrist.ui.welcome.AppLogo
import kotlinx.coroutines.launch

private const val RECENT_SHOWN = 5

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountListScreen(
    loading: Boolean,
    items: List<AccountCatalog.Entry>,
    searching: Boolean,
    sections: List<AccountCatalog.Entry>,
    section: String?,
    onSectionChange: (String?) -> Unit,
    recent: List<AccountCatalog.Entry>,
    onClearRecent: () -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    domain: AccountDomain,
    availableDomains: Set<AccountDomain>,
    onDomainChange: (AccountDomain) -> Unit,
    onlyFavorites: Boolean,
    onOnlyFavoritesChange: (Boolean) -> Unit,
    favorites: Set<String>,
    onToggleFavorite: (String) -> Unit,
    language: AppLanguage,
    onOpenAccount: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenQuiz: () -> Unit,
    onOpenEntries: () -> Unit,
    selectedKey: String? = null,
    marks: Set<String> = emptySet(),
    elsewhere: Map<AccountDomain, Int> = emptyMap(),
) {
    val strings = LocalStrings.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val showScrollUp by remember { derivedStateOf { listState.firstVisibleItemIndex > 8 } }
    val flat = searching || onlyFavorites
    val showRecent = !flat && section == null && recent.isNotEmpty()

    // A new filter produces a new list: start it from the top. The saved key keeps the scroll
    // position when the screen is re-entered (e.g. after returning from account details).
    val filterKey = "${domain.name}|$onlyFavorites|$query|$section"
    var lastFilterKey by rememberSaveable { mutableStateOf(filterKey) }
    LaunchedEffect(filterKey) {
        if (filterKey != lastFilterKey) {
            lastFilterKey = filterKey
            listState.scrollToItem(0)
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppLogo(size = 32)
                        Spacer(Modifier.width(12.dp))
                        Text(strings.appTitle, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = onOpenQuiz,
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(start = 10.dp, end = 14.dp),
                        modifier = Modifier.height(36.dp).testTag("open_quiz"),
                    ) {
                        Icon(AppIcons.School, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.quiz, style = MaterialTheme.typography.labelLarge)
                    }
                    IconButton(onClick = onOpenSettings, colors = softIconColors()) {
                        Icon(Icons.Filled.Settings, contentDescription = strings.settings)
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            AnimatedVisibility(visible = showScrollUp, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                SmallFloatingActionButton(onClick = { scope.launch { listState.animateScrollToItem(0) } }) {
                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null)
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .fillMaxSize()
        ) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                SearchField(query, onQueryChange, onSearch = { focusManager.clearFocus() })
                Spacer(Modifier.height(4.dp))
                if (availableDomains.size > 1) {
                    DomainSelector(
                        domains = AccountDomain.entries.filter { it in availableDomains },
                        selected = domain,
                        onSelect = onDomainChange,
                    )
                }
            }
            FilterRow(
                sections = sections,
                section = section,
                onSectionChange = onSectionChange,
                onlyFavorites = onlyFavorites,
                onOnlyFavoritesChange = onOnlyFavoritesChange,
                language = language,
                // The entries are official only for enterprises (Order No. 41).
                onOpenEntries = onOpenEntries.takeIf { domain == AccountDomain.BUSINESS },
            )
            if (!loading && (flat || section != null)) {
                Text(
                    if (flat) strings.foundCount(items.size) else strings.accountsCount(items.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, bottom = 6.dp),
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }

                items.isEmpty() -> EmptyState(if (onlyFavorites && !searching) strings.noFavorites else strings.nothingFound) {
                    FoundElsewhere(
                        elsewhere = elsewhere,
                        domain = domain,
                        onSelect = { if (it == domain) onSectionChange(null) else onDomainChange(it) },
                    )
                }

                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().testTag("account_list"),
                    contentPadding = PaddingValues(bottom = 88.dp),
                ) {
                    if (showRecent) {
                        item(key = "recent-title", contentType = "title") {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    strings.recent,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                SoftButton(onClick = onClearRecent) { Text(strings.clear) }
                            }
                        }
                        items(recent.take(RECENT_SHOWN), key = { "recent-" + it.account.key }, contentType = { 2 }) { entry ->
                            AccountRow(
                                entry = entry,
                                language = language,
                                flat = true,
                                isFavorite = entry.account.key in favorites,
                                onToggleFavorite = { onToggleFavorite(entry.account.key) },
                                onClick = { onOpenAccount(entry.account.key) },
                            )
                        }
                        item(key = "recent-divider", contentType = "divider") {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                    items(items, key = { it.account.key }, contentType = { if (it.depth == 0) 0 else 1 }) { entry ->
                        AccountRow(
                            entry = entry,
                            language = language,
                            flat = flat,
                            isFavorite = entry.account.key in favorites,
                            selected = entry.account.key == selectedKey,
                            marks = marks,
                            onToggleFavorite = { onToggleFavorite(entry.account.key) },
                            onClick = { onOpenAccount(entry.account.key) },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

/** Chart switch: underlined tabs. The row scrolls, and the selected tab stays visible at any width and font size. */
@Composable
private fun DomainSelector(domains: List<AccountDomain>, selected: AccountDomain, onSelect: (AccountDomain) -> Unit) {
    val strings = LocalStrings.current
    Row(
        Modifier.testTag("domains").horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        domains.forEach { DomainTab(strings.domainShort(it), it == selected) { onSelect(it) } }
    }
}

@Composable
private fun DomainTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val intoView = remember { BringIntoViewRequester() }
    LaunchedEffect(selected) { if (selected) intoView.bringIntoView() }
    Box(
        Modifier
            .bringIntoViewRequester(intoView)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .heightIn(min = 48.dp)
            .drawBehind {
                val line = 3.dp.toPx()
                if (selected) drawRect(colors.primary, Offset(0f, size.height - line), Size(size.width, line))
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) colors.onSurface else colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun FilterRow(
    sections: List<AccountCatalog.Entry>,
    section: String?,
    onSectionChange: (String?) -> Unit,
    onlyFavorites: Boolean,
    onOnlyFavoritesChange: (Boolean) -> Unit,
    language: AppLanguage,
    onOpenEntries: (() -> Unit)?,
) {
    val strings = LocalStrings.current
    // The row keeps its place by item key, so a chip added in front would stay hidden on the left: start anew.
    val rowState = rememberSaveable(onOpenEntries != null, saver = LazyListState.Saver) { LazyListState() }
    LazyRow(
        state = rowState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (onOpenEntries != null) {
            item(key = "entries") {
                AssistChip(
                    onClick = onOpenEntries,
                    label = { Text(strings.entries) },
                    trailingIcon = {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            modifier = Modifier.size(AssistChipDefaults.IconSize),
                        )
                    },
                    modifier = Modifier.testTag("open_entries"),
                )
            }
        }
        item(key = "favorites") {
            FilterChip(
                selected = onlyFavorites,
                onClick = { onOnlyFavoritesChange(!onlyFavorites) },
                label = { Text(strings.favorites) },
                colors = softChipColors(),
                leadingIcon = {
                    Icon(
                        if (onlyFavorites) Icons.Filled.Star else AppIcons.StarBorder,
                        contentDescription = null,
                        tint = if (onlyFavorites) LocalHighlightColors.current.star else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                    )
                },
            )
        }
        item(key = "all") {
            FilterChip(
                selected = section == null,
                onClick = { onSectionChange(null) },
                label = { Text(strings.allSections) },
                colors = softChipColors(),
            )
        }
        items(sections, key = { it.account.key }) { s ->
            FilterChip(
                selected = section == s.account.key,
                onClick = { onSectionChange(if (section == s.account.key) null else s.account.key) },
                label = { Text(sectionLabel(s.account.name[language]), maxLines = 1) },
                colors = softChipColors(),
            )
        }
    }
}

/** "Часть 2. ОБЯЗАТЕЛЬСТВА" → "Обязательства": chips need short, calm labels. */
fun sectionLabel(name: String): String {
    val text = name.substringAfter(". ", name).trim()
    return if (text.length > 1 && text.uppercase() == text) text.lowercase().replaceFirstChar { it.uppercase() } else text
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, onSearch: () -> Unit) {
    val strings = LocalStrings.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth().testTag("search"),
        placeholder = { Text(strings.searchHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Filled.Clear, contentDescription = strings.clearSearch)
                }
            }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
    )
}

/** Numbers form a straight column, as in a printed chart. */
@Composable
fun AccountNumber(number: String) {
    Text(
        number,
        modifier = Modifier.widthIn(min = 64.dp),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun AccountRow(
    entry: AccountCatalog.Entry,
    language: AppLanguage,
    flat: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
    selected: Boolean = false,
    marks: Set<String> = emptySet(),
) {
    val strings = LocalStrings.current
    val account = entry.account
    val isHeader = entry.depth == 0 && !flat
    val indent = if (flat) 0.dp else (12 * (entry.depth - 1).coerceIn(0, 3)).dp
    val colors = MaterialTheme.colorScheme

    Row(
        Modifier
            .fillMaxWidth()
            .then(
                when {
                    selected -> Modifier.background(LocalHighlightColors.current.marker)
                    isHeader -> Modifier.background(colors.surfaceContainerLow)
                    else -> Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(start = 16.dp + indent, end = 4.dp, top = if (isHeader) 12.dp else 10.dp, bottom = if (isHeader) 12.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AccountNumber(account.number)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                highlighted(account.name[language], marks),
                style = if (isHeader) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                fontWeight = if (isHeader || entry.children.isNotEmpty()) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            // Найдено не по названию — показываем, по чему именно; иначе группу, в которую входит счет.
            val reason = remember(entry, language, marks) {
                matchReason(entry, language, descriptionOf(account, language), marks)
            }
            val note = reason ?: entry.parent?.takeIf { flat }?.account?.name?.get(language)
            if (note != null) {
                Text(
                    if (reason != null) highlighted(note, marks) else AnnotatedString(note),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onToggleFavorite) {
            Icon(
                if (isFavorite) Icons.Filled.Star else AppIcons.StarBorder,
                contentDescription = if (isFavorite) strings.removeFromFavorites else strings.addToFavorites,
                tint = if (isFavorite) LocalHighlightColors.current.star else colors.outline,
            )
        }
    }
}

/** Marks the words that matched the query. */
@Composable
private fun highlighted(text: String, marks: Set<String>): AnnotatedString {
    val color = MaterialTheme.colorScheme.secondaryContainer
    return remember(text, marks, color) {
        buildAnnotatedString {
            append(text)
            matchRanges(text, marks).forEach { addStyle(SpanStyle(background = color), it.first, it.last + 1) }
        }
    }
}

/** Nothing here, but the account is nearby: in the other sections of this chart or in another chart. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoundElsewhere(elsewhere: Map<AccountDomain, Int>, domain: AccountDomain, onSelect: (AccountDomain) -> Unit) {
    val strings = LocalStrings.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        elsewhere.forEach { (d, count) ->
            FilterChip(
                selected = false,
                onClick = { onSelect(d) },
                label = { Text("${if (d == domain) strings.allSections else strings.domainShort(d)} · $count") },
                colors = softChipColors(),
                modifier = Modifier.testTag("elsewhere_${d.code}"),
            )
        }
    }
}

@Composable
private fun EmptyState(text: String, action: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        action()
    }
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.search

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.AppBarWithSearch
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExpandedDockedSearchBar
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.navigation.NavigableListDetailPaneScaffold
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.aurora.extensions.emptyPagingItems
import com.aurora.gplayapi.api.SearchSuggestion
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraDropdownMenu
import com.aurora.store.compose.composable.AuroraListItem
import com.aurora.store.compose.composable.AuroraTextButton
import com.aurora.store.compose.composable.ContainedLoadingIndicator
import com.aurora.store.compose.composable.ErrorPlaceholder
import com.aurora.store.compose.composable.Placeholder
import com.aurora.store.compose.composable.ScrollHint
import com.aurora.store.compose.composable.SearchSuggestionListItem
import com.aurora.store.compose.composable.ShimmerAppList
import com.aurora.store.compose.composable.TooltipIconButton
import com.aurora.store.compose.composable.app.LargeAppListItem
import com.aurora.store.compose.composable.appKey
import com.aurora.store.compose.composable.bottomOnly
import com.aurora.store.compose.composable.exceptBottom
import com.aurora.store.compose.composable.pagingFooter
import com.aurora.store.compose.composable.plus
import com.aurora.store.compose.composable.searchFieldFocus
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.preview.AppPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.ui.details.AppDetailsScreen
import com.aurora.store.compose.ui.details.composable.compactCount
import com.aurora.store.data.model.SearchFilter
import com.aurora.store.viewmodel.search.SearchViewModel
import java.text.NumberFormat
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(
    initialQuery: String = "",
    viewModel: SearchViewModel = hiltViewModel(),
    onNavigateTo: (Destination) -> Unit = {}
) {
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val results = viewModel.apps.collectAsLazyPagingItems()
    val unfilteredResults = viewModel.unfilteredApps.collectAsLazyPagingItems()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()

    val onSearchCallback = remember<(String) -> Unit> { { query -> viewModel.search(query) } }
    val onFetchSuggestionsCallback =
        remember<(String) -> Unit> { { query -> viewModel.fetchSuggestions(query) } }

    ScreenContent(
        initialQuery = initialQuery,
        suggestions = suggestions,
        recentSearches = recentSearches,
        onRemoveRecentSearch = { recent -> viewModel.removeRecentSearch(recent) },
        onClearRecentSearches = { viewModel.clearRecentSearches() },
        results = results,
        unfilteredResults = unfilteredResults,
        onSearch = onSearchCallback,
        onFetchSuggestions = onFetchSuggestionsCallback,
        isSearching = query != null,
        filter = filter,
        onFilter = { newFilter -> viewModel.filterResults(newFilter) },
        onNavigateTo = onNavigateTo
    )
}

@Composable
private fun ScreenContent(
    initialQuery: String = "",
    suggestions: List<SearchSuggestion> = emptyList(),
    recentSearches: List<String> = emptyList(),
    onRemoveRecentSearch: (String) -> Unit = {},
    onClearRecentSearches: () -> Unit = {},
    results: LazyPagingItems<App> = emptyPagingItems(),
    unfilteredResults: LazyPagingItems<App> = results,
    onFetchSuggestions: (String) -> Unit = {},
    onSearch: (String) -> Unit = {},
    isSearching: Boolean = false,
    filter: SearchFilter = SearchFilter(),
    onFilter: (filter: SearchFilter) -> Unit = {},
    onNavigateTo: (Destination) -> Unit = {}
) {
    val activity = LocalActivity.current as? ComponentActivity
    val textFieldState = rememberTextFieldState()
    // Collapsed from the start for a search link: collapsing it from the first effect, before
    // the bar is laid out, left its suggestions covering the results
    val searchBarState = rememberSearchBarState(
        initialValue = if (initialQuery.isBlank()) {
            SearchBarValue.Expanded
        } else {
            SearchBarValue.Collapsed
        }
    )

    val scaffoldNavigator = rememberListDetailPaneScaffoldNavigator<String>()
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(key1 = textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .collectLatest { query ->
                if (query.isNotBlank()) delay(SUGGESTIONS_DEBOUNCE_MS)
                onFetchSuggestions(query)
            }
    }

    fun showDetailPane(packageName: String) {
        coroutineScope.launch {
            scaffoldNavigator.navigateTo(ListDetailPaneScaffoldRole.Detail, packageName)
        }
    }

    fun onRequestSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        if (textFieldState.text.toString() != trimmed) {
            textFieldState.setTextAndPlaceCursorAtEnd(trimmed)
        }
        onSearch(trimmed)
        coroutineScope.launch { searchBarState.animateToCollapsed() }
    }

    // Filters apply to the pages loaded so far. While one result shows, reading it makes Paging
    // load on; when they hide all, nothing is read, so ask for further pages here (up to a limit)
    // rather than end on an empty list while Play has more
    val unfilteredAppend = unfilteredResults.loadState.append
    LaunchedEffect(filter, results.itemCount, unfilteredResults.itemCount, unfilteredAppend) {
        if (filter.isActive &&
            results.itemCount == 0 &&
            unfilteredResults.itemCount in 1 until FILTERED_PREFETCH_LIMIT &&
            unfilteredAppend is LoadState.NotLoading &&
            !unfilteredAppend.endOfPaginationReached
        ) {
            // Reading the last item asks the pager for the page after it
            unfilteredResults[unfilteredResults.itemCount - 1]
        }
    }

    LaunchedEffect(Unit) {
        if (initialQuery.isNotBlank() && !isSearching) onRequestSearch(initialQuery)
    }

    @Composable
    fun SearchBar() {
        val inputModeManager = LocalInputModeManager.current
        val inputField = @Composable {
            SearchBarDefaults.InputField(
                // Restored focus mustn't reopen it; Tab and D-pad must still get in
                modifier = Modifier.searchFieldFocus(searchBarState, inputModeManager),
                searchBarState = searchBarState,
                textFieldState = textFieldState,
                onSearch = { query -> onRequestSearch(query) },
                placeholder = {
                    Text(
                        text = stringResource(R.string.search_hint),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    TooltipIconButton(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        label = stringResource(R.string.action_back),
                        onClick = { activity?.onBackPressedDispatcher?.onBackPressed() }
                    )
                },
                trailingIcon = {
                    if (textFieldState.text.isNotBlank()) {
                        TooltipIconButton(
                            painter = painterResource(R.drawable.ic_close),
                            label = stringResource(R.string.action_clear),
                            onClick = { textFieldState.clearText() }
                        )
                    }
                }
            )
        }

        AppBarWithSearch(
            state = searchBarState,
            inputField = inputField,
            colors = SearchBarDefaults.appBarWithSearchColors(
                appBarContainerColor = Color.Transparent
            )
        )
        ExpandedDockedSearchBar(state = searchBarState, inputField = inputField) {
            if (textFieldState.text.isBlank()) {
                RecentSearches(
                    queries = recentSearches,
                    onSearch = { query -> onRequestSearch(query) },
                    onRemove = onRemoveRecentSearch,
                    onClear = onClearRecentSearches
                )
                return@ExpandedDockedSearchBar
            }
            if (suggestions.isEmpty()) {
                val query = textFieldState.text.toString().trim()
                AuroraListItem(
                    headline = stringResource(R.string.search_for, query),
                    headlineMaxLines = 1,
                    onClick = { onRequestSearch(query) },
                    leading = {
                        Icon(
                            painter = painterResource(R.drawable.ic_search_suggestion),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
                return@ExpandedDockedSearchBar
            }
            suggestions.forEach { suggestion ->
                SearchSuggestionListItem(
                    searchSuggestion = suggestion,
                    onClick = { query -> onRequestSearch(query) },
                    onAction = { query -> textFieldState.setTextAndPlaceCursorAtEnd(query.trim()) }
                )
            }
        }
    }

    @Composable
    fun ListPane() {
        Scaffold(
            topBar = { SearchBar() }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .padding(paddingValues.exceptBottom())
                    .fillMaxSize()
                    .padding(top = dimensionResource(R.dimen.spacing_medium))
            ) {
                if (isSearching) FilterHeader(filter = filter, onFilter = onFilter)

                when (results.loadState.refresh) {
                    is LoadState.Loading -> ShimmerAppList()

                    is LoadState.Error -> {
                        ErrorPlaceholder(
                            modifier = Modifier.padding(paddingValues.bottomOnly()),
                            error = (results.loadState.refresh as? LoadState.Error)?.error,
                            onRetry = { results.retry() }
                        )
                    }

                    else -> {
                        val hidden = unfilteredResults.itemCount - results.itemCount
                        val filteredOut = isSearching &&
                            results.itemCount == 0 &&
                            filter.isActive &&
                            hidden > 0
                        if (filteredOut) {
                            if (unfilteredAppend is LoadState.Loading) {
                                ContainedLoadingIndicator()
                            } else {
                                Placeholder(
                                    modifier = Modifier.padding(paddingValues.bottomOnly()),
                                    painter = painterResource(R.drawable.ic_tune),
                                    message = pluralStringResource(
                                        R.plurals.search_filtered_empty,
                                        hidden,
                                        hidden
                                    ),
                                    actionLabel = stringResource(R.string.search_clear_filters),
                                    onAction = { onFilter(SearchFilter()) }
                                )
                            }
                        } else if (isSearching && results.itemCount == 0) {
                            Placeholder(
                                modifier = Modifier.padding(paddingValues.bottomOnly()),
                                painter = painterResource(R.drawable.ic_round_search),
                                message = stringResource(R.string.no_apps_available),
                                description = stringResource(R.string.search_no_results_desc)
                            )
                        } else {
                            val listState = rememberLazyListState()
                            Box(modifier = Modifier.fillMaxSize()) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = paddingValues.bottomOnly() +
                                        PaddingValues(
                                            bottom = dimensionResource(R.dimen.spacing_medium)
                                        )
                                ) {
                                    items(
                                        count = results.itemCount,
                                        key = { index -> results.appKey(index) }
                                    ) { index ->
                                        results[index]?.let { app ->
                                            LargeAppListItem(
                                                app = app,
                                                onClick = { showDetailPane(app.packageName) }
                                            )
                                        }
                                    }
                                    pagingFooter(results)
                                }
                                ScrollHint(
                                    listState = listState,
                                    modifier = Modifier.align(Alignment.BottomCenter),
                                    bottomPadding = paddingValues.calculateBottomPadding()
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun DetailPane() {
        with(scaffoldNavigator.currentDestination?.contentKey) {
            when {
                this != null -> {
                    AppDetailsScreen(
                        packageName = this,
                        onNavigateTo = { destination ->
                            if (destination is Destination.AppDetails) {
                                showDetailPane(destination.packageName)
                            } else {
                                onNavigateTo(destination)
                            }
                        },
                        forceSinglePane = true
                    )
                }

                else -> {
                    if (isSearching && results.itemCount > 0) {
                        Placeholder(
                            painter = painterResource(R.drawable.ic_round_search),
                            message = stringResource(R.string.select_app_for_details)
                        )
                    }
                }
            }
        }
    }

    NavigableListDetailPaneScaffold(
        navigator = scaffoldNavigator,
        listPane = { AnimatedPane { ListPane() } },
        detailPane = { AnimatedPane { DetailPane() } }
    )
}

@Composable
private fun RecentSearches(
    queries: List<String>,
    onSearch: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit
) {
    if (queries.isEmpty()) {
        Text(
            modifier = Modifier.padding(
                horizontal = dimensionResource(R.dimen.margin_page),
                vertical = dimensionResource(R.dimen.spacing_medium)
            ),
            text = stringResource(R.string.search_empty_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = dimensionResource(R.dimen.margin_page)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
            text = stringResource(R.string.search_recent_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        AuroraTextButton(onClick = onClear) {
            Text(text = stringResource(R.string.action_clear))
        }
    }
    queries.forEach { query ->
        AuroraListItem(
            headline = query,
            headlineMaxLines = 1,
            onClick = { onSearch(query) },
            leading = {
                Icon(
                    painter = painterResource(R.drawable.ic_history),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailing = {
                TooltipIconButton(
                    painter = painterResource(R.drawable.ic_close),
                    label = stringResource(R.string.remove_named, query),
                    onClick = { onRemove(query) }
                )
            }
        )
    }
}

private val RATING_STEPS = listOf(1f, 2f, 3f, 4f, 4.5f)
private val DOWNLOAD_STEPS = listOf(100_000L, 1_000_000L, 10_000_000L, 50_000_000L, 100_000_000L)

@Composable
private fun FilterHeader(filter: SearchFilter, onFilter: (filter: SearchFilter) -> Unit) {
    val configuration = LocalConfiguration.current
    val numberFormat = NumberFormat.getNumberInstance(LocalLocale.current.platformLocale)
    fun ratingLabel(rating: Float) = numberFormat.format(rating)
    fun downloadsLabel(installs: Long) =
        compactCount(installs, configuration) ?: installs.toString()

    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = dimensionResource(R.dimen.margin_page)),
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small))
    ) {
        item(key = "rating") {
            MenuFilterChip(
                name = stringResource(R.string.action_filter_rating),
                value = filter.minRating.takeIf { it > 0f }?.let {
                    stringResource(R.string.search_filter_min_rating, ratingLabel(it))
                },
                options = RATING_STEPS.map { step ->
                    stringResource(R.string.search_filter_min_rating, ratingLabel(step)) to {
                        onFilter(filter.copy(minRating = step))
                    }
                },
                onClear = { onFilter(filter.copy(minRating = 0f)) }
            )
        }
        item(key = "downloads") {
            MenuFilterChip(
                name = stringResource(R.string.app_info_downloads),
                value = filter.minInstalls.takeIf { it > 0 }?.let {
                    stringResource(R.string.details_downloads, downloadsLabel(it))
                },
                options = DOWNLOAD_STEPS.map { step ->
                    stringResource(R.string.details_downloads, downloadsLabel(step)) to {
                        onFilter(filter.copy(minInstalls = step))
                    }
                },
                onClear = { onFilter(filter.copy(minInstalls = 0)) }
            )
        }
        item(key = "free") {
            ToggleFilterChip(
                label = stringResource(R.string.details_free),
                selected = filter.isFree,
                onClick = { onFilter(filter.copy(isFree = !filter.isFree)) }
            )
        }
        item(key = "noAds") {
            ToggleFilterChip(
                label = stringResource(R.string.action_filter_no_ads),
                selected = filter.noAds,
                onClick = { onFilter(filter.copy(noAds = !filter.noAds)) }
            )
        }
    }
}

@Composable
private fun ToggleFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label) },
        leadingIcon = {
            if (selected) {
                Icon(painter = painterResource(R.drawable.ic_check), contentDescription = null)
            }
        }
    )
}

@Composable
private fun MenuFilterChip(
    name: String,
    value: String?,
    options: List<Pair<String, () -> Unit>>,
    onClear: () -> Unit
) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    val selected = value != null
    val clearLabel = stringResource(R.string.search_filter_clear, name)

    Box {
        FilterChip(
            modifier = Modifier.clearAndSetSemantics {
                contentDescription = name
                role = Role.DropdownList
                if (selected) stateDescription = value
                onClick {
                    isExpanded = !isExpanded
                    true
                }
                if (isExpanded) {
                    collapse {
                        isExpanded = false
                        true
                    }
                } else {
                    expand {
                        isExpanded = true
                        true
                    }
                }
                if (selected) {
                    customActions = listOf(
                        CustomAccessibilityAction(clearLabel) {
                            onClear()
                            true
                        }
                    )
                }
            },
            selected = selected,
            onClick = { isExpanded = !isExpanded },
            label = { Text(text = value ?: name) },
            leadingIcon = {
                if (selected) {
                    Icon(painter = painterResource(R.drawable.ic_check), contentDescription = null)
                }
            },
            trailingIcon = {
                if (selected) {
                    Icon(
                        modifier = Modifier
                            .size(FilterChipDefaults.IconSize)
                            .clickable(
                                onClickLabel = clearLabel,
                                role = Role.Button,
                                onClick = onClear
                            ),
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = clearLabel
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_drop_down),
                        contentDescription = null
                    )
                }
            }
        )

        AuroraDropdownMenu(expanded = isExpanded, onDismissRequest = { isExpanded = false }) {
            options.forEach { (label, choose) ->
                DropdownMenuItem(
                    text = { Text(text = label) },
                    onClick = {
                        choose()
                        isExpanded = false
                    }
                )
            }
        }
    }
}

private const val SUGGESTIONS_DEBOUNCE_MS = 250L

private const val FILTERED_PREFETCH_LIMIT = 100

@PreviewWrapper(ThemePreviewProvider::class)
@PreviewScreenSizes
@Composable
private fun SearchScreenPreview(@PreviewParameter(AppPreviewProvider::class) app: App) {
    val apps = List(10) { app.copy(id = Random.nextInt()) }
    val results = MutableStateFlow(PagingData.from(apps)).collectAsLazyPagingItems()
    ScreenContent(results = results)
}

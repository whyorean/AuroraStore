/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.installed

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.aurora.extensions.emptyPagingItems
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraDropdownMenu
import com.aurora.store.compose.composable.AuroraTextButton
import com.aurora.store.compose.composable.ConfirmDialog
import com.aurora.store.compose.composable.ContainedLoadingIndicator
import com.aurora.store.compose.composable.ErrorPlaceholder
import com.aurora.store.compose.composable.Placeholder
import com.aurora.store.compose.composable.ScrollHint
import com.aurora.store.compose.composable.TooltipIconButton
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.composable.app.InstalledAppListItem
import com.aurora.store.compose.composable.bottomOnly
import com.aurora.store.compose.composable.collapsingBar
import com.aurora.store.compose.composable.exceptBottom
import com.aurora.store.compose.composable.pagingFooter
import com.aurora.store.compose.composable.rememberShortWindowBarBehavior
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.preview.AppPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.ui.commons.InstalledAppMeta
import com.aurora.store.compose.ui.commons.SortFilterSheet
import com.aurora.store.compose.ui.commons.SortFilterState
import com.aurora.store.compose.ui.commons.isFiltering
import com.aurora.store.data.installer.AppInstaller
import com.aurora.store.util.PackageUtil
import com.aurora.store.viewmodel.all.InstalledViewModel
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@Composable
fun InstalledScreen(
    onNavigateTo: (Destination) -> Unit,
    viewModel: InstalledViewModel = hiltViewModel()
) {
    val apps = viewModel.apps.collectAsLazyPagingItems()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val installers by viewModel.installers.collectAsStateWithLifecycle()
    val metadata by viewModel.metadata.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val listed by viewModel.listed.collectAsStateWithLifecycle()

    ScreenContent(
        apps = apps,
        state = state,
        installers = installers,
        metadata = metadata,
        query = query,
        listed = listed,
        onSearch = viewModel::search,
        onStateChange = viewModel::updateState,
        onFavourite = viewModel::favourite,
        onUnfavourite = viewModel::unfavourite,
        onNavigateTo = onNavigateTo
    )
}

@Composable
private fun ScreenContent(
    apps: LazyPagingItems<App> = emptyPagingItems(),
    state: SortFilterState = SortFilterState(),
    installers: Map<String, String> = emptyMap(),
    metadata: Map<String, InstalledAppMeta> = emptyMap(),
    query: String = String(),
    listed: List<String> = emptyList(),
    onSearch: (String) -> Unit = {},
    onStateChange: (SortFilterState) -> Unit = {},
    onFavourite: (packageNames: Collection<String>, loaded: List<App>) -> Unit = { _, _ -> },
    onUnfavourite: (Collection<String>) -> Unit = {},
    onNavigateTo: (Destination) -> Unit = {}
) {
    val context = LocalContext.current
    val selected = rememberSaveable(
        saver = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() })
    ) { mutableStateListOf<String>() }

    var selecting by rememberSaveable { mutableStateOf(false) }
    val inSelection = selecting || selected.isNotEmpty()
    fun endSelection() {
        selected.clear()
        selecting = false
    }
    var confirmUninstall by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = inSelection) { endSelection() }
    val selectLabel = stringResource(R.string.action_select)
    val deselectLabel = stringResource(R.string.action_deselect)

    fun toggle(app: App) {
        if (!selected.remove(app.packageName)) selected.add(app.packageName)
    }

    /*
     * For some reason paging3 frequently out-of-nowhere invalidates the list which causes
     * the loading animation to play again even if the keys are same causing a glitching effect.
     *
     * Save the initial loading state to make sure we don't replay the loading animation again.
     */
    var initialLoad by rememberSaveable { mutableStateOf(true) }
    var sheetVisible by rememberSaveable { mutableStateOf(false) }

    // Rows are positioned by index, not keyed by package name: with keys, a new sort or
    // filter keeps the previous first app in view and hides everything now above it.
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    fun changeState(newState: SortFilterState) {
        if (newState == state) return
        onStateChange(newState)
        coroutineScope.launch { listState.scrollToItem(0) }
    }

    val barBehavior = rememberShortWindowBarBehavior()
    Scaffold(
        modifier = Modifier.collapsingBar(barBehavior),
        topBar = {
            if (!inSelection) {
                TopAppBar(
                    scrollBehavior = barBehavior,
                    title = stringResource(R.string.title_apps_games),
                    actions = {
                        TooltipIconButton(
                            painter = painterResource(R.drawable.ic_list_check),
                            label = stringResource(R.string.action_select),
                            onClick = { selecting = true }
                        )
                        val filterLabel = if (state.isFiltering) {
                            stringResource(R.string.installed_sort_filter_on)
                        } else {
                            stringResource(R.string.installed_sort_filter)
                        }
                        TooltipIconButton(
                            label = filterLabel,
                            onClick = { sheetVisible = true }
                        ) {
                            BadgedBox(
                                badge = { if (state.isFiltering) Badge() }
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_tune),
                                    contentDescription = filterLabel
                                )
                            }
                        }
                    }
                )
            } else {
                TopAppBar(
                    scrollBehavior = barBehavior,
                    title = pluralStringResource(
                        R.plurals.installed_selected,
                        selected.size,
                        selected.size
                    ),
                    navigationIcon = painterResource(R.drawable.ic_close),
                    navigationLabel = stringResource(R.string.action_clear_selection),
                    actions = {
                        AuroraTextButton(
                            enabled = selected.size < listed.size,
                            onClick = {
                                selected.clear()
                                selected.addAll(listed)
                            }
                        ) {
                            Text(stringResource(R.string.action_select_all))
                        }
                        TooltipIconButton(
                            painter = painterResource(R.drawable.ic_delete),
                            label = stringResource(R.string.action_uninstall),
                            enabled = selected.isNotEmpty(),
                            onClick = { confirmUninstall = true }
                        )
                        SelectionMenu(
                            enabled = selected.isNotEmpty(),
                            onFavourite = {
                                onFavourite(selected.toList(), apps.itemSnapshotList.items)
                                endSelection()
                            },
                            onUnfavourite = {
                                onUnfavourite(selected.toList())
                                endSelection()
                            }
                        )
                    }
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues.exceptBottom())
                .consumeWindowInsets(paddingValues)
                .imePadding()
                .fillMaxSize()
        ) {
            // Set from an effect: written while composing the branch below, it is read a frame late
            LaunchedEffect(apps.loadState.refresh) {
                if (apps.loadState.refresh !is LoadState.Loading) initialLoad = false
            }

            InstalledSearchField(
                query = query,
                onSearch = onSearch,
                count = listed.size.takeUnless { initialLoad }
            )

            when {
                apps.loadState.refresh is LoadState.Loading && initialLoad -> {
                    ContainedLoadingIndicator()
                }

                apps.loadState.refresh is LoadState.Error -> {
                    ErrorPlaceholder(
                        modifier = Modifier.padding(paddingValues.bottomOnly()),
                        error = (apps.loadState.refresh as? LoadState.Error)?.error,
                        onRetry = { apps.retry() }
                    )
                }

                else -> {
                    if (apps.itemCount == 0 && (query.isNotBlank() || state.isFiltering)) {
                        Placeholder(
                            modifier = Modifier.padding(paddingValues.bottomOnly()),
                            painter = painterResource(
                                if (query.isNotBlank()) {
                                    R.drawable.ic_round_search
                                } else {
                                    R.drawable.ic_tune
                                }
                            ),
                            message = stringResource(R.string.installed_no_match),
                            description = stringResource(R.string.installed_no_match_desc),
                            actionLabel = stringResource(R.string.action_reset),
                            onAction = {
                                onSearch(String())
                                changeState(
                                    SortFilterState(
                                        sortBy = state.sortBy,
                                        sortOrder = state.sortOrder
                                    )
                                )
                            }
                        )
                    } else if (apps.itemCount == 0) {
                        Placeholder(
                            modifier = Modifier.padding(paddingValues.bottomOnly()),
                            painter = painterResource(R.drawable.ic_apps),
                            message = stringResource(R.string.no_apps_available)
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = listState,
                                contentPadding = paddingValues.bottomOnly()
                            ) {
                                items(count = apps.itemCount) { index ->
                                    apps[index]?.let { app ->
                                        val meta = metadata[app.packageName]
                                        InstalledAppListItem(
                                            app = app,
                                            sizeBytes = meta?.sizeBytes ?: 0L,
                                            lastUpdateTime = meta?.lastUpdateTime ?: 0L,
                                            installerLabel = meta?.installer
                                                ?.let { installers[it] },
                                            selected = app.packageName in selected,
                                            onClick = {
                                                if (inSelection) {
                                                    toggle(app)
                                                } else {
                                                    onNavigateTo(
                                                        Destination.AppDetails(app.packageName)
                                                    )
                                                }
                                            },
                                            onLongClick = { toggle(app) },
                                            onClickLabel = when {
                                                !inSelection -> null
                                                app.packageName in selected -> deselectLabel
                                                else -> selectLabel
                                            },
                                            onLongClickLabel = if (app.packageName in selected) {
                                                deselectLabel
                                            } else {
                                                selectLabel
                                            }
                                        )
                                    }
                                }
                                pagingFooter(apps)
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

    if (confirmUninstall) {
        val removable = selected.filter { PackageUtil.canUninstall(context, it) }
        UninstallSelectedDialog(
            labels = removable.map { metadata[it]?.label ?: it },
            skipped = selected.size - removable.size,
            onConfirm = {
                confirmUninstall = false
                removable.forEach { AppInstaller.uninstall(context, it) }
                endSelection()
            },
            onDismiss = { confirmUninstall = false }
        )
    }

    if (sheetVisible) {
        SortFilterSheet(
            state = state,
            installers = installers,
            onStateChange = ::changeState,
            onDismiss = { sheetVisible = false }
        )
    }
}

@Composable
private fun SelectionMenu(enabled: Boolean, onFavourite: () -> Unit, onUnfavourite: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TooltipIconButton(
            painter = painterResource(R.drawable.ic_more_vert),
            label = stringResource(R.string.action_more_options),
            enabled = enabled,
            onClick = { expanded = true }
        )
        AuroraDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_favourite)) },
                onClick = {
                    expanded = false
                    onFavourite()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_unfavourite)) },
                onClick = {
                    expanded = false
                    onUnfavourite()
                }
            )
        }
    }
}

@Composable
private fun UninstallSelectedDialog(
    labels: List<String>,
    skipped: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val shown = labels.take(MAX_LISTED_APPS)
    val more = labels.size - shown.size
    val text = buildList {
        add(
            shown.joinToString("\n") +
                if (more > 0) {
                    "\n" + pluralStringResource(R.plurals.installed_uninstall_more, more, more)
                } else {
                    ""
                }
        )
        if (skipped > 0) {
            add(pluralStringResource(R.plurals.installed_uninstall_skipped, skipped, skipped))
        }
        add(stringResource(R.string.installed_uninstall_each))
    }.joinToString("\n\n")
    if (labels.isEmpty()) {
        ConfirmDialog(
            title = stringResource(R.string.installed_uninstall_none),
            text = pluralStringResource(R.plurals.installed_uninstall_skipped, skipped, skipped),
            confirmLabel = stringResource(R.string.action_close),
            onConfirm = onDismiss,
            onDismiss = onDismiss
        )
        return
    }
    ConfirmDialog(
        title = pluralStringResource(R.plurals.installed_uninstall_title, labels.size, labels.size),
        text = text,
        confirmLabel = stringResource(R.string.action_uninstall),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        destructive = true
    )
}

private const val MAX_LISTED_APPS = 8

@Composable
private fun InstalledSearchField(query: String, onSearch: (String) -> Unit, count: Int?) {
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = dimensionResource(R.dimen.margin_page),
                vertical = dimensionResource(R.dimen.spacing_xsmall)
            ),
        value = query,
        onValueChange = onSearch,
        singleLine = true,
        placeholder = { Text(stringResource(R.string.action_search)) },
        leadingIcon = {
            Icon(painter = painterResource(R.drawable.ic_round_search), contentDescription = null)
        },
        trailingIcon = if (query.isNotEmpty()) {
            {
                TooltipIconButton(
                    painter = painterResource(R.drawable.ic_close),
                    label = stringResource(R.string.action_clear),
                    onClick = { onSearch(String()) }
                )
            }
        } else {
            null
        },
        supportingText = count?.let {
            { Text(pluralStringResource(R.plurals.installed_count, it, it)) }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        shape = CircleShape
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun InstalledScreenPreview(@PreviewParameter(AppPreviewProvider::class) app: App) {
    val apps = List(15) { app.copy(packageName = Random.nextInt().toString()) }
    val pagedApps = MutableStateFlow(PagingData.from(apps)).collectAsLazyPagingItems()
    ScreenContent(apps = pagedApps)
}

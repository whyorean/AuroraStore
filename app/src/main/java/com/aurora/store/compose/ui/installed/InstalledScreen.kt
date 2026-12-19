/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.installed

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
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
import com.aurora.store.compose.composable.ContainedLoadingIndicator
import com.aurora.store.compose.composable.Placeholder
import com.aurora.store.compose.composable.ScrollHint
import com.aurora.store.compose.composable.TooltipIconButton
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.composable.app.InstalledAppListItem
import com.aurora.store.compose.composable.collapsingBar
import com.aurora.store.compose.composable.pagingFooter
import com.aurora.store.compose.composable.rememberShortWindowBarBehavior
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.preview.AppPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.ui.commons.InstalledAppMeta
import com.aurora.store.compose.ui.commons.SortFilterSheet
import com.aurora.store.compose.ui.commons.SortFilterState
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

    ScreenContent(
        apps = apps,
        state = state,
        installers = installers,
        metadata = metadata,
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
    onStateChange: (SortFilterState) -> Unit = {},
    onFavourite: (List<App>) -> Unit = {},
    onUnfavourite: (Collection<String>) -> Unit = {},
    onNavigateTo: (Destination) -> Unit = {}
) {
    val context = LocalContext.current
    val selected = rememberSaveable(
        saver = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() })
    ) { mutableStateListOf<String>() }

    BackHandler(enabled = selected.isNotEmpty()) { selected.clear() }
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
            if (selected.isEmpty()) {
                TopAppBar(
                    scrollBehavior = barBehavior,
                    title = stringResource(R.string.title_apps_games),
                    actions = {
                        TooltipIconButton(
                            painter = painterResource(R.drawable.ic_tune),
                            label = stringResource(R.string.installed_sort_filter),
                            onClick = { sheetVisible = true }
                        )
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
                    navigationIcon = painterResource(R.drawable.ic_cancel),
                    navigationLabel = stringResource(R.string.action_clear_selection),
                    actions = {
                        TooltipIconButton(
                            painter = painterResource(R.drawable.ic_favorite_checked),
                            label = stringResource(R.string.action_favourite),
                            onClick = {
                                onFavourite(
                                    apps.itemSnapshotList.items
                                        .filter { it.packageName in selected }
                                )
                                selected.clear()
                            }
                        )
                        TooltipIconButton(
                            painter = painterResource(R.drawable.ic_favorite_unchecked),
                            label = stringResource(R.string.action_unfavourite),
                            onClick = {
                                onUnfavourite(selected.toList())
                                selected.clear()
                            }
                        )
                        TooltipIconButton(
                            painter = painterResource(R.drawable.ic_delete),
                            label = stringResource(R.string.action_uninstall),
                            onClick = {
                                selected
                                    .filter { PackageUtil.canUninstall(context, it) }
                                    .forEach { AppInstaller.uninstall(context, it) }
                                selected.clear()
                            }
                        )
                    }
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
        ) {
            // Set from an effect: written while composing the branch below, it is read a frame late
            LaunchedEffect(apps.loadState.refresh) {
                if (apps.loadState.refresh !is LoadState.Loading) initialLoad = false
            }

            when {
                apps.loadState.refresh is LoadState.Loading && initialLoad -> {
                    ContainedLoadingIndicator()
                }

                apps.loadState.refresh is LoadState.Error -> {
                    Placeholder(
                        painter = painterResource(R.drawable.ic_refresh),
                        message = stringResource(R.string.error),
                        actionLabel = stringResource(R.string.action_retry),
                        onAction = { apps.retry() }
                    )
                }

                else -> {
                    if (apps.itemCount == 0) {
                        Placeholder(
                            painter = painterResource(R.drawable.ic_apps_outage),
                            message = stringResource(R.string.no_apps_available)
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(state = listState) {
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
                                                if (selected.isNotEmpty()) {
                                                    toggle(app)
                                                } else {
                                                    onNavigateTo(
                                                        Destination.AppDetails(app.packageName)
                                                    )
                                                }
                                            },
                                            onLongClick = { toggle(app) },
                                            onClickLabel = when {
                                                selected.isEmpty() -> null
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
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }
            }
        }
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

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun InstalledScreenPreview(@PreviewParameter(AppPreviewProvider::class) app: App) {
    val apps = List(15) { app.copy(packageName = Random.nextInt().toString()) }
    val pagedApps = MutableStateFlow(PagingData.from(apps)).collectAsLazyPagingItems()
    ScreenContent(apps = pagedApps)
}

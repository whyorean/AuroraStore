/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.downloads

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import com.aurora.extensions.emptyPagingItems
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.compose.composable.ContainedLoadingIndicator
import com.aurora.store.compose.composable.DownloadListItem
import com.aurora.store.compose.composable.ErrorPlaceholder
import com.aurora.store.compose.composable.Placeholder
import com.aurora.store.compose.composable.ScrollHint
import com.aurora.store.compose.composable.SectionHeader
import com.aurora.store.compose.composable.TooltipIconButton
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.composable.bottomOnly
import com.aurora.store.compose.composable.collapsingBar
import com.aurora.store.compose.composable.exceptBottom
import com.aurora.store.compose.composable.pagingFooter
import com.aurora.store.compose.composable.plus
import com.aurora.store.compose.composable.rememberShortWindowBarBehavior
import com.aurora.store.compose.composition.LocalMessenger
import com.aurora.store.compose.composition.MessengerHost
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.preview.AppPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.ui.commons.SortSheet
import com.aurora.store.compose.ui.downloads.menu.DownloadsMenu
import com.aurora.store.compose.ui.downloads.menu.MenuItem
import com.aurora.store.compose.ui.sheets.DownloadActionsSheet
import com.aurora.store.data.model.DownloadGroup
import com.aurora.store.data.model.DownloadSortBy
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.room.download.Download
import com.aurora.store.viewmodel.downloads.DownloadCounts
import com.aurora.store.viewmodel.downloads.DownloadRow
import com.aurora.store.viewmodel.downloads.DownloadsViewModel
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow

@Composable
fun DownloadsScreen(
    onNavigateTo: (Destination) -> Unit,
    viewModel: DownloadsViewModel = hiltViewModel()
) {
    val resources = LocalResources.current
    val messenger = LocalMessenger.current
    val downloads = viewModel.downloads.collectAsLazyPagingItems()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val counts by viewModel.counts.collectAsStateWithLifecycle()

    // With a zip type the picker turns a name like app.apks into app.apks.zip
    val exportMimeType = "application/octet-stream"
    // Saved state crosses binder: keep the download's key, not the whole download
    var requestedExport by rememberSaveable { mutableStateOf<String?>(null) }
    val documentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(exportMimeType),
        onResult = {
            if (it != null) {
                requestedExport?.let { key -> viewModel.export(key, it) }
            }
            requestedExport = null
        }
    )

    ScreenContent(
        downloads = downloads,
        counts = counts,
        sort = sort,
        onSortChange = { viewModel.updateSort(it) },
        onNavigateTo = onNavigateTo,
        onCancelAll = { viewModel.cancelAll() },
        onForceClearAll = { viewModel.clearAll() },
        onClearFinished = { viewModel.clearFinished() },
        onCancel = { download -> viewModel.cancel(download) },
        onRetry = { download -> viewModel.retry(download) },
        onInstall = { download -> viewModel.install(download) },
        onClear = { download ->
            viewModel.clear(download)
            messenger.show(
                message = resources.getString(R.string.download_cleared, download.displayName),
                actionLabel = resources.getString(R.string.action_undo),
                onDismiss = { viewModel.commitClear(download.key) }
            ) { viewModel.undoClear(download.key) }
        },
        onExport = { download ->
            requestedExport = download.key
            documentLauncher.launch("${download.packageName}-${download.versionCode}.zip")
        }
    )
}

@Composable
private fun ScreenContent(
    downloads: LazyPagingItems<DownloadRow> = emptyPagingItems(),
    counts: DownloadCounts = DownloadCounts(),
    sort: DownloadSort = DownloadSort(),
    onSortChange: (DownloadSort) -> Unit = {},
    onNavigateTo: (Destination) -> Unit = {},
    onCancel: (download: Download) -> Unit = {},
    onRetry: (download: Download) -> Unit = {},
    onClear: (download: Download) -> Unit = {},
    onExport: (download: Download) -> Unit = {},
    onInstall: (download: Download) -> Unit = {},
    onCancelAll: () -> Unit = {},
    onForceClearAll: () -> Unit = {},
    onClearFinished: () -> Unit = {}
) {
    /*
     * For some reason paging3 frequently out-of-nowhere invalidates the list which causes
     * the loading animation to play again even if the keys are same causing a glitching effect.
     *
     * Save the initial loading state to make sure we don't replay the loading animation again.
     */
    var initialLoad by rememberSaveable { mutableStateOf(true) }
    // The download's key, not a copy of its row: the sheet must offer what the row's status
    // allows now, not when it was opened
    var actionsTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var sortSheetVisible by rememberSaveable { mutableStateOf(false) }
    var pendingMenuAction by remember { mutableStateOf<MenuItem?>(null) }

    if (sortSheetVisible) {
        SortSheet(
            options = DownloadSortBy.entries,
            sortBy = sort.sortBy,
            sortOrder = sort.sortOrder,
            labelRes = { it.labelRes() },
            onSortByChange = { onSortChange(sort.copy(sortBy = it)) },
            onSortOrderChange = { onSortChange(sort.copy(sortOrder = it)) },
            onDismiss = { sortSheetVisible = false }
        )
    }

    actionsTarget?.let { key ->
        val target = downloads.itemSnapshotList.items
            .filterIsInstance<DownloadRow.Item>()
            .firstOrNull { it.download.key == key }
            ?.download
        if (target == null) {
            actionsTarget = null
            return@let
        }
        DownloadActionsSheet(
            download = target,
            onDismiss = { actionsTarget = null },
            onShowDetails = { onNavigateTo(Destination.AppDetails(target.packageName)) },
            onCancel = { onCancel(target) },
            onInstall = { onInstall(target) },
            onExport = { onExport(target) },
            onClear = { onClear(target) },
            onRetry = { onRetry(target) }
        )
    }

    pendingMenuAction?.let { action ->
        val confirm = when (action) {
            MenuItem.CANCEL_ALL -> MenuConfirm(
                title = pluralStringResource(
                    R.plurals.download_cancel_all_title,
                    counts.cancellable,
                    counts.cancellable
                ),
                message = R.string.download_cancel_all_confirm,
                confirmLabel = R.string.download_cancel_all,
                dismissLabel = R.string.download_keep,
                onConfirm = onCancelAll
            )

            MenuItem.FORCE_CLEAR_ALL -> MenuConfirm(
                title = pluralStringResource(
                    R.plurals.download_force_clear_all_title,
                    counts.total,
                    counts.total
                ),
                message = R.string.download_force_clear_all_confirm,
                confirmLabel = R.string.download_force_clear_all,
                onConfirm = onForceClearAll
            )

            MenuItem.CLEAR_FINISHED -> MenuConfirm(
                title = pluralStringResource(
                    R.plurals.download_clear_finished_title,
                    counts.finished,
                    counts.finished
                ),
                message = R.string.download_clear_finished_confirm,
                confirmLabel = R.string.download_clear_finished,
                onConfirm = onClearFinished
            )
        }
        AlertDialog(
            title = { Text(text = confirm.title) },
            text = { Text(text = stringResource(confirm.message)) },
            onDismissRequest = { pendingMenuAction = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingMenuAction = null
                        confirm.onConfirm()
                    }
                ) {
                    Text(text = stringResource(confirm.confirmLabel))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingMenuAction = null }) {
                    Text(text = stringResource(confirm.dismissLabel))
                }
            }
        )
    }

    @Composable
    fun SetupMenu() {
        DownloadsMenu(
            canCancelAll = counts.cancellable > 0,
            canClearFinished = counts.finished > 0
        ) { menuItem ->
            pendingMenuAction = menuItem
        }
    }

    val barBehavior = rememberShortWindowBarBehavior()
    Scaffold(
        modifier = Modifier.collapsingBar(barBehavior),
        snackbarHost = { MessengerHost() },
        topBar = {
            TopAppBar(
                scrollBehavior = barBehavior,
                title = stringResource(R.string.title_download_manager),
                actions = {
                    if (downloads.itemCount != 0) {
                        TooltipIconButton(
                            painter = painterResource(R.drawable.ic_tune),
                            label = stringResource(R.string.installed_sort_by),
                            onClick = { sortSheetVisible = true }
                        )
                        SetupMenu()
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues.exceptBottom())
                .fillMaxSize()
                .padding(top = dimensionResource(R.dimen.spacing_medium))
        ) {
            // Set from an effect: written while composing the branch below, it is read a frame late
            LaunchedEffect(downloads.loadState.refresh) {
                if (downloads.loadState.refresh !is LoadState.Loading) initialLoad = false
            }

            when {
                downloads.loadState.refresh is LoadState.Loading && initialLoad -> {
                    ContainedLoadingIndicator()
                }

                downloads.loadState.refresh is LoadState.Error -> {
                    ErrorPlaceholder(
                        modifier = Modifier.padding(paddingValues.bottomOnly()),
                        error = (downloads.loadState.refresh as? LoadState.Error)?.error,
                        onRetry = { downloads.retry() }
                    )
                }

                else -> {
                    if (downloads.itemCount == 0) {
                        Placeholder(
                            modifier = Modifier.padding(paddingValues.bottomOnly()),
                            painter = painterResource(R.drawable.ic_download_manager),
                            message = stringResource(R.string.download_none),
                            description = stringResource(R.string.download_none_desc)
                        )
                    } else {
                        val listState = rememberLazyListState()
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = listState,
                                contentPadding = paddingValues.bottomOnly() +
                                    PaddingValues(
                                        bottom = dimensionResource(R.dimen.spacing_medium)
                                    )
                            ) {
                                items(
                                    count = downloads.itemCount,
                                    key = downloads.itemKey { it.key },
                                    contentType = downloads.itemContentType { it::class }
                                ) { index ->
                                    when (val row = downloads[index]) {
                                        is DownloadRow.Header -> SectionHeader(
                                            modifier = Modifier
                                                .animateItem()
                                                .semantics { heading() },
                                            title = stringResource(row.group.title)
                                        )

                                        is DownloadRow.Item -> DownloadListItem(
                                            modifier = Modifier.animateItem(),
                                            download = row.download,
                                            onClick = {
                                                actionsTarget = row.download.key
                                            }
                                        )

                                        null -> Unit
                                    }
                                }
                                pagingFooter(downloads)
                            }
                            ScrollHint(
                                listState = listState,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(paddingValues.bottomOnly())
                            )
                        }
                    }
                }
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun DownloadsScreenPreview(@PreviewParameter(AppPreviewProvider::class) app: App) {
    val downloads = List(10) {
        Download.fromApp(app).copy(
            packageName = Random.nextInt().toString(),
            status = DownloadStatus.entries.random()
        )
    }
    val rows = downloads.sortedBy { DownloadGroup.of(it.status) }
        .groupBy { DownloadGroup.of(it.status) }
        .flatMap { (group, items) ->
            listOf(DownloadRow.Header(group)) + items.map { DownloadRow.Item(it) }
        }
    val pagedDownloads = MutableStateFlow(PagingData.from(rows)).collectAsLazyPagingItems()
    ScreenContent(downloads = pagedDownloads)
}

private data class MenuConfirm(
    val title: String,
    @StringRes val message: Int,
    @StringRes val confirmLabel: Int,
    @StringRes val dismissLabel: Int = R.string.action_cancel,
    val onConfirm: () -> Unit
)

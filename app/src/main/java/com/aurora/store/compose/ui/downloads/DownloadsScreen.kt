/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.downloads

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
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
import androidx.paging.compose.itemKey
import com.aurora.extensions.emptyPagingItems
import com.aurora.extensions.toast
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.compose.composable.ContainedLoadingIndicator
import com.aurora.store.compose.composable.DownloadListItem
import com.aurora.store.compose.composable.Placeholder
import com.aurora.store.compose.composable.ScrollHint
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.composable.pagingFooter
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.preview.AppPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.ui.commons.SortSheet
import com.aurora.store.compose.ui.downloads.menu.DownloadsMenu
import com.aurora.store.compose.ui.downloads.menu.MenuItem
import com.aurora.store.compose.ui.sheets.DownloadActionsSheet
import com.aurora.store.data.model.DownloadSortBy
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.room.download.Download
import com.aurora.store.viewmodel.downloads.DownloadsViewModel
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow

@Composable
fun DownloadsScreen(
    onNavigateTo: (Destination) -> Unit,
    viewModel: DownloadsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val downloads = viewModel.downloads.collectAsLazyPagingItems()
    val sort by viewModel.sort.collectAsStateWithLifecycle()

    // With a zip type the picker turns a name like app.apks into app.apks.zip
    val exportMimeType = "application/octet-stream"
    var requestedExport by rememberSaveable { mutableStateOf<String?>(null) }
    val documentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(exportMimeType),
        onResult = {
            if (it != null) {
                requestedExport?.let { packageName -> viewModel.export(packageName, it) }
            } else {
                context.toast(R.string.failed_apk_export)
            }
            requestedExport = null
        }
    )

    ScreenContent(
        downloads = downloads,
        sort = sort,
        onSortChange = { viewModel.updateSort(it) },
        onNavigateTo = onNavigateTo,
        onCancelAll = { viewModel.cancelAll() },
        onForceClearAll = { viewModel.clearAll() },
        onClearFinished = { viewModel.clearFinished() },
        onCancel = { packageName -> viewModel.cancel(packageName) },
        onRetry = { packageName -> viewModel.retry(packageName) },
        onInstall = { download -> viewModel.install(download) },
        onClear = { download ->
            viewModel.clear(download.packageName, download.versionCode)
        },
        onExport = { download ->
            requestedExport = download.packageName
            documentLauncher.launch("${download.packageName}.zip")
        }
    )
}

@Composable
private fun ScreenContent(
    downloads: LazyPagingItems<Download> = emptyPagingItems(),
    sort: DownloadSort = DownloadSort(),
    onSortChange: (DownloadSort) -> Unit = {},
    onNavigateTo: (Destination) -> Unit = {},
    onCancel: (packageName: String) -> Unit = {},
    onRetry: (packageName: String) -> Unit = {},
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
    var actionsTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var sortSheetVisible by remember { mutableStateOf(false) }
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

    actionsTarget?.let { packageName ->
        val target = downloads.itemSnapshotList.items.firstOrNull {
            it.packageName == packageName
        }
        if (target == null) {
            actionsTarget = null
            return@let
        }
        DownloadActionsSheet(
            download = target,
            onDismiss = { actionsTarget = null },
            onShowDetails = { onNavigateTo(Destination.AppDetails(target.packageName)) },
            onCancel = { onCancel(target.packageName) },
            onInstall = { onInstall(target) },
            onExport = { onExport(target) },
            onClear = { onClear(target) },
            onRetry = { onRetry(target.packageName) }
        )
    }

    pendingMenuAction?.let { action ->
        val (label, message) = when (action) {
            MenuItem.FORCE_CLEAR_ALL ->
                R.string.download_force_clear_all to R.string.download_force_clear_all_confirm

            else -> R.string.download_clear_finished to R.string.download_clear_finished_confirm
        }
        AlertDialog(
            title = { Text(text = stringResource(label)) },
            text = { Text(text = stringResource(message)) },
            onDismissRequest = { pendingMenuAction = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingMenuAction = null
                        if (action == MenuItem.FORCE_CLEAR_ALL) {
                            onForceClearAll()
                        } else {
                            onClearFinished()
                        }
                    }
                ) {
                    Text(text = stringResource(label))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingMenuAction = null }) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            }
        )
    }

    @Composable
    fun SetupMenu() {
        DownloadsMenu { menuItem ->
            when (menuItem) {
                MenuItem.CANCEL_ALL -> onCancelAll()
                MenuItem.FORCE_CLEAR_ALL, MenuItem.CLEAR_FINISHED -> pendingMenuAction = menuItem
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.title_download_manager),
                actions = {
                    if (downloads.itemCount != 0) {
                        IconButton(onClick = { sortSheetVisible = true }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_tune),
                                contentDescription = stringResource(R.string.installed_sort_by)
                            )
                        }
                        SetupMenu()
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .padding(vertical = dimensionResource(R.dimen.spacing_medium))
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
                    Placeholder(
                        painter = painterResource(R.drawable.ic_refresh),
                        message = stringResource(R.string.error),
                        actionLabel = stringResource(R.string.action_retry),
                        onAction = { downloads.retry() }
                    )
                }

                else -> {
                    if (downloads.itemCount == 0) {
                        Placeholder(
                            painter = painterResource(R.drawable.ic_download_manager),
                            message = stringResource(R.string.download_none)
                        )
                    } else {
                        val listState = rememberLazyListState()
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = listState
                            ) {
                                items(
                                    count = downloads.itemCount,
                                    key = downloads.itemKey { it.packageName }
                                ) { index ->
                                    downloads[index]?.let { download ->
                                        DownloadListItem(
                                            modifier = Modifier.animateItem(),
                                            download = download,
                                            onClick = { actionsTarget = download.packageName }
                                        )
                                    }
                                }
                                pagingFooter(downloads)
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
    val pagedDownloads = MutableStateFlow(PagingData.from(downloads)).collectAsLazyPagingItems()
    ScreenContent(downloads = pagedDownloads)
}

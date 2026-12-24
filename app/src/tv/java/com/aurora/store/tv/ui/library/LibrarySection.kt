/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.library

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import com.aurora.store.R
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.room.download.Download
import com.aurora.store.tv.navigation.LibraryTab
import com.aurora.store.tv.ui.commons.AppListRow
import com.aurora.store.tv.ui.commons.SectionTabs
import com.aurora.store.tv.ui.commons.rememberFocusMemory
import com.aurora.store.tv.ui.commons.remembersFocus
import com.aurora.store.viewmodel.all.FavouriteViewModel
import com.aurora.store.viewmodel.all.InstalledViewModel
import com.aurora.store.viewmodel.downloads.DownloadRow
import com.aurora.store.viewmodel.downloads.DownloadsViewModel

@Composable
fun LibrarySection(initialTab: LibraryTab, onNavigateTo: (Destination) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    val onAppClick: (String) -> Unit = { onNavigateTo(Destination.AppDetails(it)) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = dimensionResource(R.dimen.spacing_xlarge),
                    vertical = dimensionResource(R.dimen.spacing_medium)
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionTabs(
                labels = LibraryTab.entries.map { stringResource(it.label) },
                selected = tab.ordinal,
                onSelect = { tab = LibraryTab.entries[it] }
            )
            OutlinedButton(onClick = { onNavigateTo(Destination.Blacklist) }) {
                Text(stringResource(R.string.title_blacklist_manager))
            }
        }

        when (tab) {
            LibraryTab.INSTALLED -> InstalledTab(onAppClick)
            LibraryTab.DOWNLOADS -> DownloadsTab(onAppClick)
            LibraryTab.FAVOURITES -> FavouritesTab(onAppClick)
        }
    }
}

private val LibraryTab.label: Int
    @StringRes get() = when (this) {
        LibraryTab.INSTALLED -> R.string.title_installed
        LibraryTab.DOWNLOADS -> R.string.title_download_manager
        LibraryTab.FAVOURITES -> R.string.title_favourites_manager
    }

@Composable
private fun InstalledTab(
    onAppClick: (String) -> Unit,
    viewModel: InstalledViewModel = hiltViewModel()
) {
    val apps = viewModel.apps.collectAsLazyPagingItems()
    val focus = rememberFocusMemory()
    PagedList(items = apps, emptyText = R.string.no_apps_available) {
        items(count = apps.itemCount, key = apps.itemKey { it.packageName }) { index ->
            val app = apps[index] ?: return@items
            AppListRow(
                iconUrl = app.iconArtwork.url,
                title = app.displayName,
                lines = listOf(app.developerName, app.versionName),
                onClick = { onAppClick(app.packageName) },
                rowModifier = Modifier.remembersFocus(focus, app.packageName)
            )
        }
    }
}

@Composable
private fun DownloadsTab(
    onAppClick: (String) -> Unit,
    viewModel: DownloadsViewModel = hiltViewModel()
) {
    val rows = viewModel.downloads.collectAsLazyPagingItems()
    val focus = rememberFocusMemory()
    PagedList(items = rows, emptyText = R.string.download_none) {
        items(count = rows.itemCount, key = rows.itemKey { it.key }) { index ->
            when (val row = rows[index]) {
                is DownloadRow.Header -> Text(
                    text = stringResource(row.group.title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = dimensionResource(R.dimen.spacing_medium))
                )

                is DownloadRow.Item -> DownloadItem(
                    download = row.download,
                    onClick = { onAppClick(row.download.packageName) },
                    viewModel = viewModel,
                    rowModifier = Modifier.remembersFocus(focus, row.key)
                )

                null -> Unit
            }
        }
    }
}

@Composable
private fun DownloadItem(
    download: Download,
    onClick: () -> Unit,
    viewModel: DownloadsViewModel,
    rowModifier: Modifier = Modifier
) {
    val status = stringResource(download.status.localized)
    AppListRow(
        iconUrl = download.iconURL,
        title = download.displayName,
        lines = listOf(
            if (download.status == DownloadStatus.DOWNLOADING) {
                "$status  •  ${download.progress}%"
            } else {
                status
            }
        ),
        onClick = onClick,
        rowModifier = rowModifier,
        inProgress = download.status in DownloadStatus.running,
        progress = download.progress.toFloat()
    ) {
        DownloadActionButton(
            status = download.status,
            onCancel = { viewModel.cancel(download) },
            onInstall = { viewModel.install(download) },
            onRetry = { viewModel.retry(download) },
            onClear = {
                viewModel.clear(download)
                viewModel.commitClear(download.key)
            }
        )
    }
}

@Composable
internal fun DownloadActionButton(
    status: DownloadStatus,
    onCancel: () -> Unit,
    onInstall: () -> Unit,
    onRetry: () -> Unit,
    onClear: () -> Unit
) {
    // One button whose label changes: a disabled or replaced button loses focus to the sidebar
    val (label, onClick) = when (status) {
        DownloadStatus.INSTALLING -> R.string.action_installing to {}
        in DownloadStatus.running, DownloadStatus.VERIFYING -> R.string.action_cancel to onCancel
        DownloadStatus.COMPLETED, DownloadStatus.AWAITING_INSTALL ->
            R.string.action_install to
                onInstall
        DownloadStatus.FAILED, DownloadStatus.CANCELLED, DownloadStatus.UNAVAILABLE ->
            R.string.action_retry to onRetry
        else -> R.string.action_clear to onClear
    }
    Button(onClick = onClick) {
        Text(stringResource(label))
    }
}

@Composable
private fun FavouritesTab(
    onAppClick: (String) -> Unit,
    viewModel: FavouriteViewModel = hiltViewModel()
) {
    val favourites = viewModel.favourites.collectAsLazyPagingItems()
    val focus = rememberFocusMemory()
    PagedList(items = favourites, emptyText = R.string.details_no_favourites) {
        items(count = favourites.itemCount, key = favourites.itemKey { it.packageName }) { index ->
            val favourite = favourites[index] ?: return@items
            AppListRow(
                iconUrl = favourite.iconURL,
                title = favourite.displayName,
                lines = listOf(favourite.packageName),
                onClick = { onAppClick(favourite.packageName) },
                rowModifier = Modifier.remembersFocus(focus, favourite.packageName)
            ) {
                OutlinedButton(onClick = { viewModel.removeFavourite(favourite.packageName) }) {
                    Text(stringResource(R.string.action_unfavourite))
                }
            }
        }
    }
}

@Composable
private fun <T : Any> PagedList(
    items: LazyPagingItems<T>,
    @StringRes emptyText: Int,
    content: LazyListScope.() -> Unit
) {
    val loaded = items.loadState.refresh is LoadState.NotLoading
    if (loaded && items.itemCount == 0) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(emptyText))
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        // contentPadding (not Modifier.padding) keeps focused rows from clipping at the edges.
        contentPadding = PaddingValues(dimensionResource(R.dimen.spacing_xlarge)),
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium)),
        content = content
    )
}

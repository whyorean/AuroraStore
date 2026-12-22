/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.library

import androidx.annotation.StringRes
import androidx.compose.foundation.focusGroup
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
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
import androidx.tv.material3.Tab
import androidx.tv.material3.TabRow
import androidx.tv.material3.Text
import com.aurora.store.R
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.room.download.Download
import com.aurora.store.tv.navigation.LibraryTab
import com.aurora.store.tv.ui.commons.AppListRow
import com.aurora.store.viewmodel.all.FavouriteViewModel
import com.aurora.store.viewmodel.all.InstalledViewModel
import com.aurora.store.viewmodel.downloads.DownloadRow
import com.aurora.store.viewmodel.downloads.DownloadsViewModel

@Composable
fun LibrarySection(initialTab: LibraryTab, onNavigateTo: (Destination) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    val tabFocus = remember { LibraryTab.entries.map { FocusRequester() } }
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
            TabRow(
                selectedTabIndex = tab.ordinal,
                modifier = Modifier
                    .focusProperties { onEnter = { tabFocus[tab.ordinal].requestFocus() } }
                    .focusGroup()
            ) {
                LibraryTab.entries.forEach { entry ->
                    Tab(
                        selected = tab == entry,
                        onFocus = { tab = entry },
                        modifier = Modifier.focusRequester(tabFocus[entry.ordinal])
                    ) {
                        Text(
                            text = stringResource(entry.label),
                            modifier = Modifier.padding(
                                horizontal = dimensionResource(R.dimen.spacing_medium),
                                vertical = dimensionResource(R.dimen.spacing_small)
                            )
                        )
                    }
                }
            }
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
    PagedList(items = apps, emptyText = R.string.no_apps_available) {
        items(count = apps.itemCount, key = apps.itemKey { it.packageName }) { index ->
            val app = apps[index] ?: return@items
            AppListRow(
                iconUrl = app.iconArtwork.url,
                title = app.displayName,
                lines = listOf(app.developerName, app.versionName),
                onClick = { onAppClick(app.packageName) }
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
                    viewModel = viewModel
                )

                null -> Unit
            }
        }
    }
}

@Composable
private fun DownloadItem(download: Download, onClick: () -> Unit, viewModel: DownloadsViewModel) {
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
        inProgress = download.status in DownloadStatus.running,
        progress = download.progress.toFloat()
    ) {
        when (download.status) {
            DownloadStatus.INSTALLING -> Button(onClick = {}, enabled = false) {
                Text(stringResource(R.string.action_installing))
            }

            in DownloadStatus.running, DownloadStatus.VERIFYING -> Button(
                onClick = { viewModel.cancel(download) }
            ) {
                Text(stringResource(R.string.action_cancel))
            }

            DownloadStatus.COMPLETED, DownloadStatus.AWAITING_INSTALL -> Button(
                onClick = { viewModel.install(download) }
            ) {
                Text(stringResource(R.string.action_install))
            }

            DownloadStatus.FAILED, DownloadStatus.CANCELLED, DownloadStatus.UNAVAILABLE -> Button(
                onClick = { viewModel.retry(download) }
            ) {
                Text(stringResource(R.string.action_retry))
            }

            else -> OutlinedButton(
                onClick = {
                    viewModel.clear(download)
                    viewModel.commitClear(download.key)
                }
            ) {
                Text(stringResource(R.string.action_clear))
            }
        }
    }
}

@Composable
private fun FavouritesTab(
    onAppClick: (String) -> Unit,
    viewModel: FavouriteViewModel = hiltViewModel()
) {
    val favourites = viewModel.favourites.collectAsLazyPagingItems()
    PagedList(items = favourites, emptyText = R.string.details_no_favourites) {
        items(count = favourites.itemCount, key = favourites.itemKey { it.packageName }) { index ->
            val favourite = favourites[index] ?: return@items
            AppListRow(
                iconUrl = favourite.iconURL,
                title = favourite.displayName,
                lines = listOf(favourite.packageName),
                onClick = { onAppClick(favourite.packageName) }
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

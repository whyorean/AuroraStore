/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.updates

import android.text.format.Formatter
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraButton
import com.aurora.store.compose.composable.AuroraTextButton
import com.aurora.store.compose.composable.Placeholder
import com.aurora.store.compose.composable.RetryWhenBackOnline
import com.aurora.store.compose.composable.ScrollToTopEffect
import com.aurora.store.compose.composable.SectionHeader
import com.aurora.store.compose.composable.ShimmerGroup
import com.aurora.store.compose.composable.ShimmerUpdateItem
import com.aurora.store.compose.composable.app.AppUpdateItem
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.ui.commons.SortSheet
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.room.download.Download
import com.aurora.store.data.room.update.Update
import com.aurora.store.data.room.update.UpdateRefusal
import com.aurora.store.data.room.update.refusalIn
import com.aurora.store.viewmodel.all.SectionAction
import com.aurora.store.viewmodel.all.UpdateSortBy
import com.aurora.store.viewmodel.all.UpdatesViewModel
import com.aurora.store.viewmodel.all.labelRes

@Composable
fun UpdatesScreen(
    viewModel: UpdatesViewModel = hiltViewModel(),
    onNavigateTo: (Destination) -> Unit = {},
    onRequestUpdate: (Update) -> Unit = {},
    onRequestUpdateAll: (List<Update>) -> Unit = {},
    onCancelUpdate: (String) -> Unit = {},
    onCancelAll: (List<String>) -> Unit = {},
    checkingPackages: Set<String> = emptySet(),
    isHeldBack: (Update) -> Boolean = { false }
) {
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val ignoredUpdates by viewModel.ignoredUpdates.collectAsStateWithLifecycle()
    val downloads by viewModel.downloadsList.collectAsStateWithLifecycle()
    val fetchingUpdates by viewModel.fetchingUpdates.collectAsStateWithLifecycle()
    val installing by viewModel.installing.collectAsStateWithLifecycle()
    val refusals by viewModel.refusals.collectAsStateWithLifecycle()
    val checkStatus by viewModel.checkStatus.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val trackerLookupFailed by viewModel.trackerLookupFailed.collectAsStateWithLifecycle()

    RetryWhenBackOnline(failed = trackerLookupFailed, retry = viewModel::retryTrackerLookups)
    val notice = checkStatus.notice(checking = fetchingUpdates)
    var sortSheetVisible by rememberSaveable { mutableStateOf(false) }

    if (sortSheetVisible) {
        SortSheet(
            options = UpdateSortBy.entries,
            sortBy = sort.sortBy,
            sortOrder = sort.sortOrder,
            labelRes = { it.labelRes() },
            onSortByChange = { viewModel.setSort(sort.copy(sortBy = it)) },
            onSortOrderChange = { viewModel.setSort(sort.copy(sortOrder = it)) },
            onDismiss = { sortSheetVisible = false }
        )
    }

    fun LazyListScope.statusItems(sortable: Boolean = false) {
        item(key = "status") {
            UpdatesStatusRow(
                checking = fetchingUpdates,
                lastChecked = checkStatus.lastChecked,
                onCheckNow = { viewModel.fetchUpdates() },
                onSort = if (sortable) {
                    { sortSheetVisible = true }
                } else {
                    null
                }
            )
        }
        notice?.let {
            item(key = "notice") {
                UpdatesNoticeCard(
                    notice = it,
                    onRetry = { viewModel.fetchUpdates() },
                    onSignIn = { onNavigateTo(Destination.Accounts) },
                    onOpenSettings = { onNavigateTo(Destination.UpdatesPreference) },
                    onDismissOff = { viewModel.dismissAutoChecksOffNotice() }
                )
            }
        }
    }

    val downloadByVersion = remember(downloads, installing) {
        downloads.associate { download ->
            val shown = if (download.isAwaitingInstall && download.packageName in installing) {
                download.copy(status = DownloadStatus.INSTALLING)
            } else {
                download
            }
            download.key to shown
        }
    }

    fun List<Update>.withDownloads(): List<Pair<Update, Download?>> = map { update ->
        update to downloadByVersion["${update.packageName}/${update.versionCode}"]
    }

    val selfEntries = remember(groups, downloadByVersion) { groups?.self.orEmpty().withDownloads() }
    val mainEntries = remember(groups, downloadByVersion) { groups?.main.orEmpty().withDownloads() }
    val approvalEntries = remember(groups, downloadByVersion) {
        groups?.approval.orEmpty().withDownloads()
    }
    val incompatibleEntries = remember(groups, downloadByVersion) {
        groups?.incompatible.orEmpty().withDownloads()
    }

    fun onSectionAction(action: SectionAction) = when (action) {
        is SectionAction.UpdateAll -> onRequestUpdateAll(action.updates)
        is SectionAction.CancelAll -> onCancelAll(action.packageNames)
    }

    PullToRefreshBox(
        modifier = Modifier.fillMaxSize(),
        isRefreshing = fetchingUpdates,
        onRefresh = { viewModel.fetchUpdates() }
    ) {
        when {
            groups == null -> {
                ShimmerGroup(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(10) { ShimmerUpdateItem() }
                    }
                }
            }

            groups?.isEmpty == true && ignoredUpdates.isEmpty() -> {
                // PullToRefreshBox only sees a pull through a scrollable child
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    statusItems()
                    when {
                        checkStatus.confirmsNoUpdates -> item(key = "empty") {
                            Placeholder(
                                modifier = Modifier.fillParentMaxHeight(EMPTY_STATE_HEIGHT),
                                painter = painterResource(R.drawable.ic_updates),
                                message = stringResource(R.string.details_no_updates)
                            )
                        }

                        notice == null && !fetchingUpdates -> item(key = "empty") {
                            Placeholder(
                                modifier = Modifier.fillParentMaxHeight(EMPTY_STATE_HEIGHT),
                                painter = painterResource(R.drawable.ic_updates),
                                message = stringResource(R.string.updates_not_checked),
                                actionLabel = stringResource(R.string.check_updates),
                                onAction = { viewModel.fetchUpdates() }
                            )
                        }
                    }
                }
            }

            else -> {
                val listState = rememberLazyListState()
                ScrollToTopEffect(listState)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(
                        bottom = dimensionResource(R.dimen.fab_clearance)
                    )
                ) {
                    statusItems(sortable = groups?.installableCount?.let { it > 1 } == true)

                    if (selfEntries.isNotEmpty()) {
                        item(key = "header_self") {
                            SectionHeader(
                                title = stringResource(R.string.updates_self_header),
                                subtitle = stringResource(R.string.updates_self_desc)
                            )
                        }
                        items(
                            items = selfEntries,
                            key = { "self-${it.first.packageName}" }
                        ) { (update, download) ->
                            AppUpdateItem(
                                modifier = Modifier.animateItem(),
                                update = update,
                                download = download,
                                isChecking = update.packageName in checkingPackages,
                                // Served from the Aurora OSS feed, not Play — there is
                                // no app details page to open.
                                onUpdate = { onRequestUpdate(update) },
                                onCancel = { onCancelUpdate(update.packageName) }
                            )
                        }
                    }

                    if (mainEntries.isNotEmpty()) {
                        item(key = "header_main") {
                            val title = pluralStringResource(
                                R.plurals.notification_updates_available,
                                mainEntries.size,
                                mainEntries.size
                            )
                            val total = mainEntries.sumOf { (update, _) -> update.shownSize }
                            SectionHeader(
                                title = title,
                                subtitle = total.takeIf { it > 0 }?.let {
                                    stringResource(
                                        R.string.updates_total_size,
                                        Formatter.formatShortFileSize(LocalContext.current, it)
                                    )
                                },
                                trailing = {
                                    SectionActionButton(SectionAction.of(mainEntries)) {
                                        onSectionAction(it)
                                    }
                                }
                            )
                        }
                        updateItems(
                            entries = mainEntries,
                            keyPrefix = "main",
                            onNavigateTo = onNavigateTo,
                            onRequestUpdate = onRequestUpdate,
                            onCancelUpdate = onCancelUpdate,
                            checkingPackages = checkingPackages,
                            refusals = refusals,
                            isHeldBack = isHeldBack
                        )
                    }

                    if (approvalEntries.isNotEmpty()) {
                        item(key = "header_approval") {
                            SectionHeader(
                                title = stringResource(R.string.updates_approval_header),
                                subtitle = stringResource(R.string.updates_approval_desc),
                                trailing = {
                                    SectionActionButton(SectionAction.of(approvalEntries)) {
                                        onSectionAction(it)
                                    }
                                }
                            )
                        }
                        updateItems(
                            entries = approvalEntries,
                            keyPrefix = "approval",
                            onNavigateTo = onNavigateTo,
                            onRequestUpdate = onRequestUpdate,
                            onCancelUpdate = onCancelUpdate,
                            checkingPackages = checkingPackages,
                            refusals = refusals,
                            isHeldBack = isHeldBack
                        )
                    }

                    if (incompatibleEntries.isNotEmpty()) {
                        item(key = "header_incompatible") {
                            SectionHeader(
                                title = stringResource(R.string.updates_incompatible_header),
                                subtitle = stringResource(R.string.updates_incompatible_desc)
                            )
                        }
                        updateItems(
                            entries = incompatibleEntries,
                            keyPrefix = "incompatible",
                            onNavigateTo = onNavigateTo,
                            onRequestUpdate = onRequestUpdate,
                            onCancelUpdate = onCancelUpdate,
                            checkingPackages = checkingPackages,
                            refusals = refusals,
                            isHeldBack = isHeldBack
                        )
                    }

                    if (ignoredUpdates.isNotEmpty()) {
                        item(key = "header_ignored") {
                            SectionHeader(
                                title = stringResource(R.string.updates_ignored_header),
                                subtitle = stringResource(R.string.updates_ignored_desc)
                            )
                        }
                        items(
                            items = ignoredUpdates,
                            key = { "ignored-${it.packageName}" }
                        ) { update ->
                            AppUpdateItem(
                                update = update,
                                onUnignore = { viewModel.unignore(update.packageName) }
                            )
                        }
                    }
                }
            }
        }
    }
}

private const val EMPTY_STATE_HEIGHT = 0.7f

@Composable
private fun SectionActionButton(action: SectionAction, onClick: (SectionAction) -> Unit) {
    when (action) {
        is SectionAction.UpdateAll -> AuroraButton(onClick = { onClick(action) }) {
            Text(stringResource(R.string.action_update_all))
        }
        is SectionAction.CancelAll -> AuroraTextButton(onClick = { onClick(action) }) {
            Text(stringResource(R.string.download_cancel_all))
        }
    }
}

private val Update.shownSize: Long
    get() = if (downloadSize > 0) downloadSize else size

private fun LazyListScope.updateItems(
    entries: List<Pair<Update, Download?>>,
    keyPrefix: String,
    onNavigateTo: (Destination) -> Unit,
    onRequestUpdate: (Update) -> Unit,
    onCancelUpdate: (String) -> Unit,
    checkingPackages: Set<String>,
    refusals: Map<String, UpdateRefusal>,
    isHeldBack: (Update) -> Boolean
) {
    items(
        items = entries,
        key = { "$keyPrefix-${it.first.packageName}" }
    ) { (update, download) ->
        AppUpdateItem(
            modifier = Modifier.animateItem(),
            update = update,
            download = download,
            isChecking = update.packageName in checkingPackages,
            onClick = {
                onNavigateTo(Destination.AppUpdate(update))
            },
            onUpdate = { onRequestUpdate(update) },
            onCancel = { onCancelUpdate(update.packageName) },
            refusal = update.refusalIn(refusals)?.reason,
            heldBack = isHeldBack(update)
        )
    }
}

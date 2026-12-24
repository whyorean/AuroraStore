/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.home

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Button
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import com.aurora.extensions.requiresObbDir
import com.aurora.store.R
import com.aurora.store.compose.composition.LocalMessenger
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.model.PermissionType
import com.aurora.store.data.room.download.Download
import com.aurora.store.data.room.update.Update
import com.aurora.store.data.room.update.UpdateRefusal
import com.aurora.store.data.room.update.refusalIn
import com.aurora.store.tv.ui.browse.CenteredProgress
import com.aurora.store.tv.ui.commons.AppListRow
import com.aurora.store.tv.ui.commons.StorageWarnings
import com.aurora.store.tv.ui.commons.UpdateCheckDialogs
import com.aurora.store.tv.ui.commons.rememberFocusMemory
import com.aurora.store.tv.ui.commons.rememberUpdateCheck
import com.aurora.store.tv.ui.commons.remembersFocus
import com.aurora.store.viewmodel.all.UpdatesViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

@Composable
fun UpdatesSection(
    onAppClick: (String) -> Unit,
    checkNow: Boolean,
    onChecked: () -> Unit,
    onNavigateTo: (Destination) -> Unit,
    viewModel: UpdatesViewModel = hiltViewModel(),
    modifier: Modifier = Modifier
) {
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val updates = groups?.let { it.self + it.main + it.approval }
    val downloads by viewModel.downloadsList.collectAsStateWithLifecycle()
    val ignored by viewModel.ignoredUpdates.collectAsStateWithLifecycle()
    val fetching by viewModel.fetchingUpdates.collectAsStateWithLifecycle()
    val refusals by viewModel.refusals.collectAsStateWithLifecycle()
    val checking = shownForAtLeast(fetching, minMillis = 1_000)

    LaunchedEffect(checkNow) {
        if (checkNow) {
            viewModel.fetchUpdates()
            onChecked()
        }
    }
    StorageWarnings(viewModel.storageWarning)
    val updateCheck = rememberUpdateCheck(
        newTrackers = viewModel::getNewTrackers,
        refusals = { viewModel.refusals.value },
        askForObbAccess = {
            onNavigateTo(Destination.PermissionRationale(PermissionType.OBB_ACCESS))
        }
    )
    UpdateCheckDialogs(updateCheck)
    val messenger = LocalMessenger.current
    val resources = LocalResources.current

    val updateMap = remember(updates, downloads) {
        updates?.associateWith { update ->
            downloads.find {
                it.packageName == update.packageName && it.versionCode == update.versionCode
            }
        }
    }

    when {
        updateMap == null -> CenteredProgress(modifier)

        updateMap.isEmpty() && ignored.isEmpty() -> {
            Column(
                modifier = modifier.fillMaxSize().padding(
                    dimensionResource(R.dimen.spacing_xlarge)
                ),
                verticalArrangement = Arrangement.spacedBy(
                    dimensionResource(R.dimen.spacing_large),
                    Alignment.CenterVertically
                ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(stringResource(R.string.details_no_updates))
                Button(onClick = { if (!checking) viewModel.fetchUpdates() }) {
                    CheckUpdatesLabel(checking)
                }
            }
        }

        else -> {
            val entries = updateMap.entries.toList()
            val anyActive = entries.any { it.value.isActive() }
            val packageNames = entries.map { it.key.packageName }
            val focus = rememberFocusMemory()

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                // contentPadding (not Modifier.padding) keeps focused rows from clipping at the edges.
                contentPadding = PaddingValues(dimensionResource(R.dimen.spacing_xlarge)),
                verticalArrangement = Arrangement.spacedBy(
                    dimensionResource(R.dimen.spacing_medium)
                )
            ) {
                item(key = "header") {
                    UpdatesHeader(
                        count = entries.size,
                        anyActive = anyActive,
                        checking = checking,
                        onUpdateAll = {
                            updateCheck.updateAll(entries.map { it.key }) { selected, skipped ->
                                if (selected.isNotEmpty()) viewModel.downloadAll(selected)
                                skipped.message(resources)?.let(messenger::show)
                            }
                        },
                        onCancelAll = { viewModel.cancelDownloads(packageNames) },
                        onCheck = viewModel::fetchUpdates
                    )
                }

                if (entries.isNotEmpty()) {
                    items(items = entries, key = { "update-${it.key.packageName}" }) { entry ->
                        UpdateItem(
                            update = entry.key,
                            download = entry.value,
                            refusal = entry.key.refusalIn(refusals)?.reason,
                            onClick = { onAppClick(entry.key.packageName) },
                            onUpdate = {
                                updateCheck.update(
                                    entry.key.packageName,
                                    entry.key.newPermissions,
                                    needsObbAccess = entry.key.fileList.requiresObbDir()
                                ) { viewModel.download(entry.key) }
                            },
                            onCancel = { viewModel.cancelDownload(entry.key.packageName) },
                            rowModifier = Modifier.remembersFocus(
                                focus,
                                "update-${entry.key.packageName}"
                            )
                        )
                    }
                }

                if (ignored.isNotEmpty()) {
                    item(key = "header_ignored") {
                        Text(
                            text = stringResource(R.string.updates_ignored_header),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(
                                top = dimensionResource(R.dimen.spacing_medium)
                            )
                        )
                    }
                    items(items = ignored, key = { "ignored-${it.packageName}" }) { update ->
                        UpdateItem(
                            update = update,
                            download = null,
                            onClick = { onAppClick(update.packageName) },
                            onUpdate = { viewModel.unignore(update.packageName) },
                            updateLabel = R.string.action_unignore,
                            rowModifier = Modifier.remembersFocus(
                                focus,
                                "ignored-${update.packageName}"
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateItem(
    update: Update,
    download: Download?,
    onClick: () -> Unit,
    onUpdate: () -> Unit,
    refusal: UpdateRefusal.Reason? = null,
    onCancel: () -> Unit = {},
    updateLabel: Int = R.string.action_update,
    rowModifier: Modifier = Modifier
) {
    // A finished download that isn't installed offers the update again, as on the phone
    val inProgress = download != null && !download.isFinished
    val installing = download?.status == DownloadStatus.INSTALLING
    val progress = if (download?.status == DownloadStatus.DOWNLOADING) {
        download.progress.toFloat()
    } else {
        0f
    }
    val failureReason = download?.failureReason
        ?.takeIf { download.versionCode == update.versionCode && !inProgress && !installing }

    AppListRow(
        iconUrl = update.iconURL,
        title = update.displayName,
        lines = listOf(update.developerName, statusLine(update, download)),
        onClick = onClick,
        rowModifier = rowModifier,
        inProgress = inProgress,
        progress = progress,
        error = refusal?.let {
            stringResource(R.string.update_refused, stringResource(it.label))
        } ?: failureReason
    ) {
        UpdateActionButton(
            installing = installing,
            inProgress = inProgress,
            onUpdate = onUpdate,
            onCancel = onCancel,
            updateLabel = updateLabel
        )
    }
}

@Composable
internal fun UpdateActionButton(
    installing: Boolean,
    inProgress: Boolean,
    onUpdate: () -> Unit,
    onCancel: () -> Unit,
    updateLabel: Int = R.string.action_update
) {
    // One button whose label changes, so focus stays on it as an update starts and installs. A
    // disabled or replaced button loses focus, and the sidebar takes it.
    Button(
        onClick = when {
            installing -> ({})
            inProgress -> onCancel
            else -> onUpdate
        }
    ) {
        Text(
            stringResource(
                when {
                    installing -> R.string.action_installing
                    inProgress -> R.string.action_cancel
                    else -> updateLabel
                }
            )
        )
    }
}

/**
 * Supporting line for an update row: shows live download state/progress while a download is in
 * flight, otherwise the target version and download size.
 */
@Composable
private fun statusLine(update: Update, download: Download?): String = when {
    download == null || download.isFinished -> {
        val size = Formatter.formatShortFileSize(LocalContext.current, update.size)
        "${update.versionName}  •  $size"
    }

    download.status == DownloadStatus.DOWNLOADING -> {
        "${stringResource(download.status.localized)}  •  ${download.progress}%"
    }

    else -> stringResource(download.status.localized)
}

private fun Download?.isActive(): Boolean {
    if (this == null) return false
    return !isFinished || status == DownloadStatus.COMPLETED
}

@Composable
internal fun UpdatesHeader(
    count: Int,
    anyActive: Boolean,
    checking: Boolean,
    onUpdateAll: () -> Unit,
    onCancelAll: () -> Unit,
    onCheck: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (count > 0) {
                pluralStringResource(R.plurals.notification_updates_available, count, count)
            } else {
                ""
            },
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        OutlinedButton(onClick = { if (!checking) onCheck() }) {
            CheckUpdatesLabel(checking)
        }
        if (count > 0) {
            Button(onClick = if (anyActive) onCancelAll else onUpdateAll) {
                Text(
                    stringResource(
                        if (anyActive) R.string.download_cancel_all else R.string.action_update_all
                    )
                )
            }
        }
    }
}

@Composable
private fun RowScope.CheckUpdatesLabel(checking: Boolean) {
    if (checking) {
        CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            color = LocalContentColor.current,
            strokeWidth = 2.dp
        )
        Spacer(Modifier.width(dimensionResource(R.dimen.spacing_small)))
    }
    Text(stringResource(if (checking) R.string.checking_updates else R.string.check_updates))
}

/** [busy], held for at least [minMillis] once it starts, so a quick check doesn't just flicker. */
@Composable
internal fun shownForAtLeast(busy: Boolean, minMillis: Long): Boolean {
    var held by remember { mutableStateOf(false) }
    val current by rememberUpdatedState(busy)
    LaunchedEffect(Unit) {
        while (true) {
            snapshotFlow { current }.first { it }
            held = true
            delay(minMillis)
            snapshotFlow { current }.first { !it }
            held = false
        }
    }
    return busy || held
}

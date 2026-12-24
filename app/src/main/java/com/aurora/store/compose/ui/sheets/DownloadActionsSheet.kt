/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.sheets

import android.text.format.Formatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import com.aurora.store.R
import com.aurora.store.compose.composable.ActionItem
import com.aurora.store.compose.composable.AuroraBottomSheet
import com.aurora.store.compose.composable.AuroraFilledTonalButton
import com.aurora.store.compose.composable.DisclosureRow
import com.aurora.store.compose.composable.Info
import com.aurora.store.compose.composable.SheetDivider
import com.aurora.store.compose.composable.app.AnimatedAppIcon
import com.aurora.store.data.room.download.Download
import com.aurora.store.util.DownloadFile
import com.aurora.store.util.PackageUtil
import com.aurora.store.util.PathUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun DownloadActionsSheet(
    download: Download,
    onDismiss: () -> Unit,
    onShowDetails: () -> Unit,
    onCancel: () -> Unit,
    onInstall: () -> Unit,
    onExport: () -> Unit,
    onClear: () -> Unit,
    onRetry: () -> Unit = {}
) {
    val context = LocalContext.current
    val canInstall = download.canInstall(context)
    val canExport = PathUtil.getExportableFiles(context, download).isNotEmpty()

    AuroraBottomSheet(onDismiss = onDismiss) {
        DownloadHeader(
            download = download,
            onShowDetails = {
                onShowDetails()
                onDismiss()
            }
        )

        download.failureReason?.let { reason ->
            Text(
                text = reason,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(
                    horizontal = dimensionResource(R.dimen.margin_page),
                    vertical = dimensionResource(R.dimen.spacing_xsmall)
                )
            )
        }

        SheetDivider()

        downloadActions(download.status).forEach { action ->
            val (label, onClick) = when (action) {
                DownloadAction.CANCEL -> R.string.action_cancel to onCancel
                DownloadAction.CLEAR -> R.string.action_clear to onClear
                DownloadAction.RETRY -> R.string.action_retry to onRetry
            }
            ActionItem(
                label = stringResource(label),
                onClick = {
                    onClick()
                    onDismiss()
                }
            )
        }

        if (!PackageUtil.isInstalled(context, download.packageName)) {
            ActionItem(
                label = stringResource(R.string.action_install),
                enabled = canInstall,
                onClick = {
                    onInstall()
                    onDismiss()
                }
            )
        }

        ActionItem(
            label = stringResource(R.string.action_export),
            enabled = canExport,
            onClick = {
                onExport()
                onDismiss()
            }
        )

        SheetDivider()

        DownloadFiles(download)
    }
}

@Composable
private fun DownloadFiles(download: Download) {
    val context = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val files by produceState(emptyList<Pair<DownloadFile, Long?>>(), download) {
        value = withContext(Dispatchers.IO) {
            PathUtil.getDownloadFiles(context, download).map { entry ->
                entry to entry.file.takeIf { it.isFile }?.length()
            }
        }
    }
    val onDisk = files.mapNotNull { it.second }

    DisclosureRow(
        modifier = Modifier.padding(horizontal = dimensionResource(R.dimen.spacing_xsmall)),
        title = stringResource(R.string.details_more_files),
        description = if (onDisk.isEmpty()) {
            stringResource(R.string.status_unavailable).takeIf { files.isNotEmpty() }
        } else {
            Formatter.formatShortFileSize(context, onDisk.sum())
        },
        expanded = expanded,
        onToggle = { expanded = !expanded }
    )

    AnimatedVisibility(
        visible = expanded,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        Column {
            files.forEach { (entry, size) ->
                val missing = stringResource(
                    if (download.isActive) {
                        R.string.status_downloading
                    } else {
                        R.string.status_unavailable
                    }
                )
                Info(
                    title = AnnotatedString(entry.path),
                    titleMaxLines = 3,
                    description = AnnotatedString(
                        if (size != null) {
                            Formatter.formatShortFileSize(context, size)
                        } else {
                            stringResource(
                                R.string.pref_summary_joined,
                                Formatter.formatShortFileSize(context, entry.expectedSize),
                                missing
                            )
                        }
                    )
                )
            }
        }
    }
}

@Composable
private fun DownloadHeader(download: Download, onShowDetails: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = dimensionResource(R.dimen.margin_page),
                vertical = dimensionResource(R.dimen.spacing_xsmall)
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
    ) {
        AnimatedAppIcon(
            modifier = Modifier.requiredSize(dimensionResource(R.dimen.icon_size_medium)),
            iconUrl = download.iconURL,
            inProgress = download.isRunning,
            progress = download.progress.toFloat()
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = download.displayName,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = download.packageName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val version = when {
                download.versionName.isNotBlank() -> stringResource(
                    R.string.version,
                    download.versionName,
                    download.versionCode
                )

                download.versionCode > 0 -> download.versionCode.toString()
                else -> null
            }
            Text(
                text = listOfNotNull(
                    version,
                    Formatter.formatShortFileSize(LocalContext.current, download.size)
                ).joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        AuroraFilledTonalButton(onClick = onShowDetails) {
            Text(stringResource(R.string.updates_app_details))
        }
    }
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable.app

import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.store.R
import com.aurora.store.compose.composable.LabelBadge
import com.aurora.store.compose.composable.ROW_ACTION_MIN_WIDTH
import com.aurora.store.compose.composable.VersionChangeText
import com.aurora.store.compose.composable.WithTooltip
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.room.download.Download
import com.aurora.store.data.room.update.Update
import com.aurora.store.data.room.update.UpdateRefusal
import java.text.NumberFormat

@Composable
fun AppUpdateItem(
    modifier: Modifier = Modifier,
    update: Update,
    download: Download? = null,
    isChecking: Boolean = false,
    onClick: (() -> Unit)? = null,
    onUpdate: () -> Unit = {},
    onCancel: () -> Unit = {},
    onUnignore: (() -> Unit)? = null,
    refusal: UpdateRefusal.Reason? = null,
    heldBack: Boolean = false
) {
    // Only the INSTALLING status shows as "Installing"; a downloaded-but-not-installed
    // (COMPLETED) app falls back to the "Update" action. isChecking is the pre-download
    // tracker check, shown with the same indeterminate progress + Cancel as an active download.
    val inProgress = isChecking ||
        (download != null && !download.isFinished && !download.isAwaitingInstall)
    val installing = download?.status == DownloadStatus.INSTALLING
    val shownSize = if (update.downloadSize > 0) update.downloadSize else update.size
    val failureReason = download?.failureReason
        ?.takeIf { download.versionCode == update.versionCode && !inProgress && !installing }
    val progress = if (download?.status == DownloadStatus.DOWNLOADING) {
        download.progress.toFloat()
    } else {
        0f
    }

    val optionsLabel = stringResource(R.string.updates_more_options, update.displayName)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClickLabel = optionsLabel, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(
                horizontal = dimensionResource(R.dimen.spacing_medium),
                vertical = dimensionResource(R.dimen.spacing_small)
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .requiredSize(dimensionResource(R.dimen.icon_size_medium))
                .semantics {
                    if (download?.status == DownloadStatus.DOWNLOADING) {
                        progressBarRangeInfo = ProgressBarRangeInfo(progress / 100f, 0f..1f)
                    }
                }
        ) {
            AnimatedAppIcon(
                modifier = Modifier.requiredSize(dimensionResource(R.dimen.icon_size_medium)),
                iconUrl = update.iconURL,
                inProgress = inProgress,
                progress = progress
            )
        }
        Spacer(Modifier.width(dimensionResource(R.dimen.spacing_medium)))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = update.displayName,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = listOf(update.developerName, update.updatedOn)
                    .filter { it.isNotBlank() }
                    .joinToString("  •  "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            VersionChangeText(
                packageName = update.packageName,
                versionName = update.versionName,
                versionCode = update.versionCode,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                showVersionCodes = false,
                prefix = shownSize.takeIf { it > 0 }
                    ?.let { "${Formatter.formatShortFileSize(LocalContext.current, it)}  •  " },
                maxLines = 1
            )
            updateStatus(isChecking, download)?.let { status ->
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (heldBack && !inProgress && !installing) {
                LabelBadge(
                    modifier = Modifier.padding(top = dimensionResource(R.dimen.spacing_xsmall)),
                    text = stringResource(R.string.updates_new_permissions_badge)
                )
            }
            if (refusal != null) {
                Text(
                    text = stringResource(R.string.update_refused, stringResource(refusal.label)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            } else if (failureReason != null) {
                Text(
                    text = failureReason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        Spacer(Modifier.width(dimensionResource(R.dimen.spacing_small)))
        val slot = Modifier.widthIn(min = ROW_ACTION_MIN_WIDTH)
        when {
            onUnignore != null -> {
                OutlinedButton(modifier = slot, onClick = onUnignore) {
                    Text(stringResource(R.string.action_unignore))
                }
            }

            installing -> {
                OutlinedButton(modifier = slot, onClick = {}, enabled = false) {
                    Text(stringResource(R.string.action_installing))
                }
            }

            inProgress -> {
                OutlinedButton(modifier = slot, onClick = onCancel) {
                    Text(stringResource(R.string.action_cancel))
                }
            }

            else -> {
                Button(modifier = slot, onClick = onUpdate) {
                    Text(stringResource(R.string.action_update))
                }
            }
        }
        if (onClick != null) {
            WithTooltip(label = stringResource(R.string.action_more_options)) {
                IconButton(onClick = onClick) {
                    Icon(
                        painter = painterResource(R.drawable.ic_more_vert),
                        contentDescription = optionsLabel
                    )
                }
            }
        }
    }
}

@Composable
private fun updateStatus(isChecking: Boolean, download: Download?): String? = when {
    isChecking -> stringResource(R.string.preparing_to_download)
    download == null || download.isFinished || download.isAwaitingInstall -> null
    else -> when (download.status) {
        DownloadStatus.QUEUED -> stringResource(R.string.status_queued)
        DownloadStatus.PURCHASING -> stringResource(R.string.preparing_to_download)
        DownloadStatus.DOWNLOADING -> stringResource(
            R.string.details_downloading_percent,
            NumberFormat.getPercentInstance(LocalLocale.current.platformLocale)
                .format(download.progress / 100.0)
        )
        DownloadStatus.VERIFYING -> stringResource(R.string.verifying_downloads)
        else -> null
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun AppUpdateItemPreview() {
    val update = Update(
        packageName = "com.example.app",
        versionCode = 100,
        versionName = "1.0.0",
        displayName = "Example App",
        iconURL = "",
        changelog = "• Bug fixes<br>• Performance improvements",
        id = 1,
        developerName = "Developer",
        size = 5_000_000,
        updatedOn = "May 2025",
        hasValidCert = true,
        offerType = 1,
        fileList = emptyList(),
        sharedLibs = emptyList()
    )
    AppUpdateItem(update = update)
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun AppUpdateItemDownloadingPreview() {
    val update = Update(
        packageName = "com.example.app",
        versionCode = 100,
        versionName = "1.0.0",
        displayName = "Example App",
        iconURL = "",
        changelog = "",
        id = 1,
        developerName = "Developer",
        size = 5_000_000,
        updatedOn = "May 2025",
        hasValidCert = true,
        offerType = 1,
        fileList = emptyList(),
        sharedLibs = emptyList()
    )
    val download = Download.fromUpdate(update).copy(
        status = DownloadStatus.DOWNLOADING,
        progress = 45
    )
    AppUpdateItem(update = update, download = download)
}

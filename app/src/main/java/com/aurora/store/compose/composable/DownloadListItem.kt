/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.compose.composable.app.AnimatedAppIcon
import com.aurora.store.compose.preview.AppPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.theme.successColor
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.room.download.Download
import com.aurora.store.util.CommonUtil.getETAString
import com.aurora.store.util.PackageUtil

@Composable
fun DownloadListItem(modifier: Modifier = Modifier, download: Download, onClick: () -> Unit = {}) {
    val context = LocalContext.current

    val installedVersionCode = remember(download.packageName, download.status) {
        PackageUtil.getInstalledVersionCode(context, download.packageName)
    }
    val uninstalled = download.status == DownloadStatus.INSTALLED && installedVersionCode == 0L
    val versionLabel = remember(download.packageName, download.versionCode, installedVersionCode) {
        // Recorded with the download since an app can have several versions downloaded; older
        // rows don't have it
        if (download.versionName.isNotBlank()) {
            download.versionName
        } else if (installedVersionCode == download.versionCode) {
            PackageUtil.getInstalledVersionName(context, download.packageName)
                .ifBlank { download.versionCode.toString() }
        } else {
            download.versionCode.toString()
        }
    }
    val statusLine = listOfNotNull(
        if (uninstalled) {
            stringResource(R.string.download_uninstalled)
        } else {
            stringResource(download.status.localized)
        },
        versionLabel.takeIf { download.versionCode > 0 },
        download.size.takeIf { it > 0 }?.let { Formatter.formatShortFileSize(context, it) }
    ).joinToString(" • ")
    val tertiaryLine = if (download.failureReason != null) {
        download.failureReason
    } else if (download.status in DownloadStatus.running) {
        if (download.status == DownloadStatus.DOWNLOADING) {
            val progress = "${download.progress}%"
            val speed = "${Formatter.formatShortFileSize(context, download.speed)}/s"
            val eta = getETAString(context, download.timeRemaining)
            "$progress • $speed • $eta"
        } else {
            null
        }
    } else {
        DateUtils.formatDateTime(context, download.downloadedAt, DateUtils.FORMAT_SHOW_DATE)
    }

    AuroraListItem(
        modifier = modifier,
        headline = download.displayName,
        supporting = statusLine,
        tertiary = tertiaryLine,
        headlineStyle = MaterialTheme.typography.bodyMedium,
        supportingMaxLines = 1,
        tertiaryMaxLines = 2,
        onClick = onClick,
        verticalPadding = dimensionResource(R.dimen.spacing_small),
        leading = {
            AnimatedAppIcon(
                modifier = Modifier.requiredSize(dimensionResource(R.dimen.icon_size_medium)),
                iconUrl = download.iconURL,
                inProgress = download.isRunning,
                progress = download.progress.toFloat()
            )
        },
        trailing = when {
            uninstalled -> null

            else -> downloadMark(download.status)
        }
    )
}

@Composable
private fun downloadMark(status: DownloadStatus): (@Composable () -> Unit)? = when (status) {
    DownloadStatus.COMPLETED, DownloadStatus.INSTALLED -> {
        {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = successColor
            )
        }
    }

    DownloadStatus.FAILED -> {
        {
            Icon(
                painter = painterResource(R.drawable.ic_disclaimer),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        }
    }

    DownloadStatus.CANCELLED -> {
        {
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    else -> {
        null
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun DownloadListItemPreview(@PreviewParameter(AppPreviewProvider::class) app: App) {
    DownloadListItem(download = Download.fromApp(app))
}

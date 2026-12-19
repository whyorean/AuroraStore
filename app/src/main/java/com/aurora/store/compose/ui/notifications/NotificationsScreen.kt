/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.notifications

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraListItem
import com.aurora.store.compose.composable.Placeholder
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.composable.app.AnimatedAppIcon
import com.aurora.store.compose.composable.isLargeFontScale
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.preview.AppPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.model.NotificationEntry
import com.aurora.store.data.room.download.Download
import com.aurora.store.viewmodel.notifications.NotificationsViewModel

@Composable
fun NotificationsScreen(
    onNavigateTo: (Destination) -> Unit,
    viewModel: NotificationsViewModel = hiltViewModel()
) {
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val installing by viewModel.installing.collectAsStateWithLifecycle()

    ScreenContent(
        entries = entries,
        installing = installing,
        onInstall = { viewModel.install(it.download.packageName) },
        onDismiss = { viewModel.dismiss(it) },
        onClick = { entry ->
            viewModel.markRead(entry)
            val packageName = when (entry) {
                is NotificationEntry.PendingInstall -> entry.download.packageName
                is NotificationEntry.Remote -> entry.notification.packageName
            }
            packageName?.let { onNavigateTo(Destination.AppDetails(it)) }
        }
    )
}

@Composable
private fun ScreenContent(
    entries: List<NotificationEntry> = emptyList(),
    installing: Set<String> = emptySet(),
    onInstall: (NotificationEntry.PendingInstall) -> Unit = {},
    onDismiss: (NotificationEntry) -> Unit = {},
    onClick: (NotificationEntry) -> Unit = {}
) {
    var pendingDiscard by remember { mutableStateOf<NotificationEntry.PendingInstall?>(null) }

    pendingDiscard?.let { entry ->
        DiscardDownloadDialog(
            displayName = entry.download.displayName,
            onConfirm = {
                pendingDiscard = null
                onDismiss(entry)
            },
            onDismiss = { pendingDiscard = null }
        )
    }

    Scaffold(
        topBar = { TopAppBar(title = stringResource(R.string.title_notifications)) }
    ) { paddingValues ->
        if (entries.isEmpty()) {
            Placeholder(
                modifier = Modifier.padding(paddingValues),
                painter = painterResource(R.drawable.ic_notifications),
                message = stringResource(R.string.notification_none),
                description = stringResource(R.string.notification_none_desc)
            )
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                vertical = dimensionResource(R.dimen.spacing_small)
            )
        ) {
            items(items = entries, key = { it.id }) { entry ->
                when (entry) {
                    is NotificationEntry.PendingInstall -> PendingInstallItem(
                        modifier = Modifier.animateItem(),
                        download = entry.download,
                        isInstalling = entry.download.packageName in installing,
                        onInstall = { onInstall(entry) },
                        onDiscard = { pendingDiscard = entry },
                        onClick = { onClick(entry) }
                    )

                    is NotificationEntry.Remote -> AuroraListItem(
                        modifier = Modifier.animateItem(),
                        headline = entry.notification.title,
                        supporting = entry.notification.body,
                        tertiary = relativeTime(entry.timestamp),
                        headlineStyle = if (entry.notification.isRead) {
                            MaterialTheme.typography.bodyLarge
                        } else {
                            MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                        },
                        onClick = { onClick(entry) },
                        trailing = {
                            TextButton(onClick = { onDismiss(entry) }) {
                                Text(stringResource(R.string.action_dismiss))
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PendingInstallItem(
    modifier: Modifier = Modifier,
    download: Download,
    isInstalling: Boolean,
    onInstall: () -> Unit,
    onDiscard: () -> Unit,
    onClick: () -> Unit
) {
    AuroraListItem(
        modifier = modifier,
        headline = download.displayName,
        supporting = if (isInstalling) {
            stringResource(DownloadStatus.INSTALLING.localized)
        } else {
            stringResource(download.status.localized)
        },
        tertiary = relativeTime(download.downloadedAt),
        headlineStyle = MaterialTheme.typography.bodyMedium,
        onClick = onClick,
        leading = {
            AnimatedAppIcon(
                modifier = Modifier.requiredSize(dimensionResource(R.dimen.icon_size_medium)),
                iconUrl = download.iconURL,
                inProgress = isInstalling
            )
        },
        trailing = {
            val actions: @Composable () -> Unit = {
                TextButton(onClick = onDiscard) {
                    Text(stringResource(R.string.action_discard))
                }
                if (!isInstalling) {
                    FilledTonalButton(onClick = onInstall) {
                        Text(stringResource(R.string.action_install))
                    }
                }
            }
            if (isLargeFontScale()) {
                Column(horizontalAlignment = Alignment.End) { actions() }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(
                        dimensionResource(R.dimen.spacing_xsmall)
                    )
                ) { actions() }
            }
        }
    )
}

@Composable
private fun DiscardDownloadDialog(
    displayName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        title = { Text(text = stringResource(R.string.notification_discard_title)) },
        text = {
            Text(text = stringResource(R.string.notification_discard_message, displayName))
        },
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = stringResource(R.string.action_discard))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel))
            }
        }
    )
}

private fun relativeTime(timestamp: Long): String? {
    if (timestamp <= 0) return null
    val now = System.currentTimeMillis()
    if (now - timestamp < DateUtils.MINUTE_IN_MILLIS) return null
    return DateUtils.getRelativeTimeSpanString(timestamp, now, DateUtils.MINUTE_IN_MILLIS)
        .toString()
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun NotificationsScreenPreview(@PreviewParameter(AppPreviewProvider::class) app: App) {
    ScreenContent(
        entries = listOf(NotificationEntry.PendingInstall(Download.fromApp(app)))
    )
}

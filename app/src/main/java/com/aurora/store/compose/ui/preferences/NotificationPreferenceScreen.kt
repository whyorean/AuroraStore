/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.preferences

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.aurora.Constants
import com.aurora.extensions.areNotificationsEnabled
import com.aurora.extensions.isOAndAbove
import com.aurora.store.R
import com.aurora.store.compose.composable.InfoButton
import com.aurora.store.compose.composable.InfoEntry
import com.aurora.store.compose.composable.SwitchListItem
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_NOTIFICATION_PROGRESS
import com.aurora.store.util.TvSupport
import com.aurora.store.util.save

@Composable
fun NotificationPreferenceScreen() {
    ScreenContent()
}

@Composable
private fun ScreenContent() {
    val context = LocalContext.current

    var notificationsEnabled by remember { mutableStateOf(context.areNotificationsEnabled()) }
    var showProgress by remember {
        mutableStateOf(Preferences.getBoolean(context, PREFERENCE_NOTIFICATION_PROGRESS, true))
    }

    // Re-read the system notification state when returning from settings.
    LifecycleResumeEffect(Unit) {
        notificationsEnabled = context.areNotificationsEnabled()
        onPauseOrDispose {}
    }

    // The channels users most likely want to fine-tune (sound, importance, on/off), paired
    // with their display-name strings, deep-linked into the system per-channel settings.
    val channels = listOf(
        ChannelRow(
            Constants.NOTIFICATION_CHANNEL_DOWNLOADS,
            R.string.notification_channel_downloads,
            R.string.notification_channel_downloads_desc
        ),
        ChannelRow(
            Constants.NOTIFICATION_CHANNEL_INSTALL,
            R.string.notification_channel_install,
            R.string.notification_channel_install_desc
        ),
        ChannelRow(
            Constants.NOTIFICATION_CHANNEL_UPDATES,
            R.string.notification_channel_updates,
            R.string.notification_channel_updates_desc
        ),
        ChannelRow(
            Constants.NOTIFICATION_CHANNEL_ALERTS,
            R.string.notification_channel_alerts,
            R.string.notification_channel_alerts_desc
        ),
        ChannelRow(
            Constants.NOTIFICATION_CHANNEL_EXPORT,
            R.string.notification_channel_export,
            R.string.notification_channel_export_desc
        )
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.title_notifications),
                actions = {
                    if (isOAndAbove && TvSupport.hasNotificationSettings()) {
                        InfoButton(
                            title = stringResource(R.string.pref_notification_categories),
                            entries = channels.map { channel ->
                                InfoEntry(
                                    title = stringResource(channel.name),
                                    text = stringResource(channel.description)
                                )
                            }
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = paddingValues
        ) {
            if (!notificationsEnabled && TvSupport.hasNotificationSettings()) {
                item {
                    ListItem(
                        modifier = Modifier.clickable { openAppNotificationSettings(context) },
                        headlineContent = {
                            Text(stringResource(R.string.pref_notification_disabled))
                        },
                        supportingContent = {
                            Text(stringResource(R.string.pref_notification_disabled_desc))
                        }
                    )
                }
                item { HorizontalDivider() }
            }

            item {
                SwitchListItem(
                    title = stringResource(R.string.pref_notification_progress),
                    summary = stringResource(R.string.pref_notification_progress_desc),
                    checked = showProgress,
                    onCheckedChange = { checked ->
                        showProgress = checked
                        context.save(PREFERENCE_NOTIFICATION_PROGRESS, checked)
                    }
                )
            }

            // Per-channel system settings are only meaningful on Android O+ where channels
            // exist; on older versions the app-level toggle above is the only control.
            if (isOAndAbove && TvSupport.hasNotificationSettings()) {
                item { HorizontalDivider() }
                item {
                    ListItem(
                        headlineContent = {
                            Text(stringResource(R.string.pref_notification_categories))
                        },
                        supportingContent = {
                            Text(stringResource(R.string.pref_notification_categories_desc))
                        }
                    )
                }
                channels.forEach { channel ->
                    item {
                        ListItem(
                            modifier = Modifier.clickable {
                                openChannelSettings(context, channel.id)
                            },
                            headlineContent = { Text(stringResource(channel.name)) },
                            trailingContent = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_open_in_new),
                                    contentDescription = null
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

private data class ChannelRow(
    val id: String,
    @StringRes val name: Int,
    @StringRes val description: Int
)

internal fun openAppNotificationSettings(context: android.content.Context) {
    val intent = if (isOAndAbove) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData("package:${context.packageName}".toUri())
    }
    context.startSettings(intent)
}

private fun openChannelSettings(context: android.content.Context, channelId: String) {
    val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
    context.startSettings(intent)
}

/** Some ROMs ship without these settings pages */
private fun android.content.Context.startSettings(intent: Intent) {
    try {
        startActivity(intent)
    } catch (exception: ActivityNotFoundException) {
        Log.w("NotificationPreferences", "No settings page for ${intent.action}", exception)
        Toast.makeText(this, R.string.toast_no_settings_page, Toast.LENGTH_SHORT).show()
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun NotificationPreferenceScreenPreview() {
    ScreenContent()
}

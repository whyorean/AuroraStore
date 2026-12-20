/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.preferences

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.aurora.store.BuildConfig
import com.aurora.store.R
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.composable.collapsingBar
import com.aurora.store.compose.composable.rememberShortWindowBarBehavior
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.ui.preferences.updates.selectedFrequencyIndex
import com.aurora.store.data.installer.AppInstaller
import com.aurora.store.data.model.PermissionType
import com.aurora.store.data.model.UpdateMode
import com.aurora.store.viewmodel.preferences.SettingsState
import com.aurora.store.viewmodel.preferences.SettingsViewModel

private data class SettingsEntry(
    @StringRes val title: Int,
    @DrawableRes val icon: Int,
    val destination: Destination
)

private val entries = listOf(
    SettingsEntry(R.string.title_updates, R.drawable.ic_updates, Destination.UpdatesPreference),
    SettingsEntry(
        R.string.title_installation,
        R.drawable.ic_installation,
        Destination.InstallationPreference
    ),
    SettingsEntry(
        R.string.title_notifications,
        R.drawable.ic_notification_settings,
        Destination.NotificationPreference
    ),
    SettingsEntry(R.string.title_languages, R.drawable.ic_language, Destination.LanguagePreference),
    SettingsEntry(R.string.pref_ui_title, R.drawable.ic_ui, Destination.UIPreference),
    SettingsEntry(
        R.string.title_accounts_sign_in,
        R.drawable.ic_account,
        Destination.AccountsPreference
    ),
    SettingsEntry(
        R.string.title_privacy_security,
        R.drawable.ic_privacy,
        Destination.SecurityPreference
    ),
    SettingsEntry(
        R.string.details_compatibility_title,
        R.drawable.ic_spoof,
        Destination.CompatibilityPreference
    ),
    SettingsEntry(
        R.string.onboarding_title_permissions,
        R.drawable.ic_list_check,
        Destination.PermissionRationale(PermissionType.entries.toSet())
    ),
    SettingsEntry(R.string.title_about, R.drawable.ic_menu_about, Destination.About)
)

@Composable
fun SettingsScreen(
    onNavigateTo: (Destination) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    // Not lifecycle-bound: the screen isn't started until its transition ends, and the rows
    // wait for the state
    val state by viewModel.state.collectAsState()
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    ScreenContent(state = state, onNavigateTo = onNavigateTo)
}

@Composable
private fun ScreenContent(state: SettingsState? = null, onNavigateTo: (Destination) -> Unit = {}) {
    val barBehavior = rememberShortWindowBarBehavior()
    Scaffold(
        modifier = Modifier.collapsingBar(barBehavior),
        topBar = {
            TopAppBar(
                scrollBehavior = barBehavior,
                title = stringResource(R.string.title_settings)
            )
        }
    ) { paddingValues ->
        AnimatedVisibility(visible = state != null, enter = fadeIn()) {
            val loaded = state ?: return@AnimatedVisibility
            SettingsList(state = loaded, paddingValues = paddingValues, onNavigateTo = onNavigateTo)
        }
    }
}

@Composable
private fun SettingsList(
    state: SettingsState,
    paddingValues: PaddingValues,
    onNavigateTo: (Destination) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = paddingValues
    ) {
        items(items = entries, key = { it.title }) { entry ->
            val summary = summaryFor(entry.destination, state)
            ListItem(
                modifier = Modifier.clickable { onNavigateTo(entry.destination) },
                leadingContent = {
                    Icon(painter = painterResource(entry.icon), contentDescription = null)
                },
                headlineContent = { Text(stringResource(entry.title)) },
                supportingContent = summary?.let {
                    {
                        Text(
                            text = it.text,
                            color = if (it.attention) {
                                MaterialTheme.colorScheme.error
                            } else {
                                Color.Unspecified
                            }
                        )
                    }
                }
            )
        }
    }
}

private data class Summary(val text: String, val attention: Boolean = false)

@Composable
private fun summaryFor(destination: Destination, state: SettingsState): Summary? =
    when (destination) {
        Destination.UpdatesPreference -> {
            val mode = stringArrayResource(R.array.pref_updates_auto).getOrElse(state.updateMode) {
                ""
            }
            if (state.updateMode == UpdateMode.DISABLED.ordinal) {
                Summary(mode)
            } else {
                val frequency = stringArrayResource(R.array.pref_updates_check_frequency_options)[
                    selectedFrequencyIndex(state.checkIntervalHours)
                ]
                Summary(stringResource(R.string.pref_summary_joined, mode, frequency))
            }
        }

        Destination.InstallationPreference -> {
            val installer = stringResource(AppInstaller.getInstallerInfo(state.installer).title)
            if (state.installerUsable) {
                Summary(installer)
            } else {
                Summary(
                    stringResource(R.string.installer_fallback_session),
                    attention = true
                )
            }
        }

        Destination.NotificationPreference -> if (state.notificationsEnabled) {
            null
        } else {
            Summary(stringResource(R.string.pref_notifications_off_summary), attention = true)
        }

        Destination.LanguagePreference -> state.languages.takeIf { it.isNotEmpty() }?.let {
            val shown = it.take(2).joinToString { locale -> locale.displayName }
            Summary(
                if (it.size > 2) {
                    stringResource(R.string.pref_language_summary_more, shown, it.size - 2)
                } else {
                    shown
                }
            )
        }

        Destination.UIPreference -> stringArrayResource(R.array.pref_theme_style)
            .getOrNull(state.themeStyle)
            ?.let { Summary(it) }

        Destination.AccountsPreference -> state.isAnonymous?.let { anonymous ->
            Summary(
                stringResource(
                    if (anonymous) {
                        R.string.pref_accounts_summary_anonymous
                    } else {
                        R.string.pref_accounts_summary_google
                    }
                )
            )
        }

        Destination.SecurityPreference -> listOfNotNull(
            if (state.appLock) stringResource(R.string.pref_privacy_summary_lock) else null,
            if (state.proxy) stringResource(R.string.pref_privacy_summary_proxy) else null
        ).takeIf { it.isNotEmpty() }?.let { Summary(it.joinToString(" · ")) }

        Destination.CompatibilityPreference -> state.spoofedDevice?.let {
            Summary(stringResource(R.string.pref_compatibility_summary_device, it))
        }

        is Destination.PermissionRationale -> when {
            state.requiredPermissionsMissing > 0 -> Summary(
                pluralStringResource(
                    R.plurals.pref_permissions_summary_required,
                    state.requiredPermissionsMissing,
                    state.requiredPermissionsMissing
                ),
                attention = true
            )

            state.optionalPermissionsMissing > 0 -> Summary(
                pluralStringResource(
                    R.plurals.pref_permissions_summary_optional,
                    state.optionalPermissionsMissing,
                    state.optionalPermissionsMissing
                )
            )

            else -> Summary(stringResource(R.string.pref_permissions_summary_all))
        }

        Destination.About -> Summary(
            stringResource(R.string.pref_about_summary, BuildConfig.VERSION_NAME)
        )

        else -> null
    }

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun SettingsScreenPreview() {
    ScreenContent(state = SettingsState(requiredPermissionsMissing = 1))
}

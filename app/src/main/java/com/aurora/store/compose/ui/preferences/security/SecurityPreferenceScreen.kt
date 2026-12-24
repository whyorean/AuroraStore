/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.preferences.security

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.aurora.Constants.URL_POLICY
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraAlertDialog
import com.aurora.store.compose.composable.AuroraTextButton
import com.aurora.store.compose.composable.InfoButton
import com.aurora.store.compose.composable.InfoEntry
import com.aurora.store.compose.composable.PreferenceHeader
import com.aurora.store.compose.composable.SwitchListItem
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.composable.rememberLinkOpener
import com.aurora.store.compose.composition.LocalMessenger
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.ui.commons.ForceRestartDialog
import com.aurora.store.compose.ui.preferences.SingleChoiceDialog
import com.aurora.store.data.AppLockManager
import com.aurora.store.util.AppLockAuthenticator
import com.aurora.store.util.CommonUtil
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_APP_LOCK_ENABLED
import com.aurora.store.util.Preferences.PREFERENCE_APP_LOCK_TIMEOUT
import com.aurora.store.util.Preferences.PREFERENCE_CONFIRM_EXTERNAL_DEEPLINK
import com.aurora.store.util.Preferences.PREFERENCE_PRIVACY_REPORTS
import com.aurora.store.util.Preferences.PREFERENCE_PROXY_INFO
import com.aurora.store.util.Preferences.PREFERENCE_PROXY_URL
import com.aurora.store.util.save
import com.aurora.store.viewmodel.preferences.ProxyURLViewModel
import com.jakewharton.processphoenix.ProcessPhoenix

@Composable
fun SecurityPreferenceScreen(viewModel: ProxyURLViewModel = hiltViewModel()) {
    val context = LocalContext.current
    ScreenContent(
        onSaveProxyUrl = { url ->
            val proxyInfo = CommonUtil.parseProxyUrl(url)
            if (proxyInfo != null) {
                context.save(PREFERENCE_PROXY_URL, url)
                context.save(PREFERENCE_PROXY_INFO, viewModel.json.encodeToString(proxyInfo))
                true
            } else {
                false
            }
        },
        onDeleteProxyUrl = {
            Preferences.remove(context, PREFERENCE_PROXY_URL)
            Preferences.remove(context, PREFERENCE_PROXY_INFO)
        }
    )
}

@Composable
private fun ScreenContent(
    onSaveProxyUrl: (String) -> Boolean = { false },
    onDeleteProxyUrl: () -> Unit = {}
) {
    val context = LocalContext.current
    val openLink = rememberLinkOpener()
    val resources = LocalResources.current
    val messenger = LocalMessenger.current
    var appLockEnabled by remember {
        mutableStateOf(Preferences.getBoolean(context, PREFERENCE_APP_LOCK_ENABLED, false))
    }
    var lockTimeout by remember { mutableIntStateOf(AppLockManager.timeoutSeconds(context)) }
    var timeoutDialogVisible by rememberSaveable { mutableStateOf(false) }
    var confirmDeepLink by remember {
        mutableStateOf(
            Preferences.getBoolean(context, PREFERENCE_CONFIRM_EXTERNAL_DEEPLINK, true)
        )
    }

    fun setAppLock(enabled: Boolean) {
        // Refuse to enable the lock when the device has no biometric or screen-lock to fall back on
        if (enabled && !AppLockAuthenticator.canAuthenticate(context)) {
            messenger.show(
                message = resources.getString(R.string.app_lock_no_credential),
                actionLabel = resources.getString(R.string.app_lock_set_screen_lock),
                onAction = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
                    }
                }
            )
            return
        }
        appLockEnabled = enabled
        context.save(PREFERENCE_APP_LOCK_ENABLED, enabled)
    }

    fun setLockTimeout(seconds: Int) {
        lockTimeout = seconds
        context.save(PREFERENCE_APP_LOCK_TIMEOUT, seconds)
    }

    if (timeoutDialogVisible) {
        val options = AppLockManager.TIMEOUT_OPTIONS
        SingleChoiceDialog(
            title = stringResource(R.string.app_lock_timeout_title),
            options = options.map { timeoutLabel(it) },
            selected = options.indexOf(lockTimeout),
            onSelect = { index ->
                setLockTimeout(options[index])
                timeoutDialogVisible = false
            },
            onDismiss = { timeoutDialogVisible = false }
        )
    }

    fun setConfirmDeepLink(enabled: Boolean) {
        confirmDeepLink = enabled
        context.save(PREFERENCE_CONFIRM_EXTERNAL_DEEPLINK, enabled)
    }

    var privacyReports by remember {
        mutableStateOf(Preferences.getBoolean(context, PREFERENCE_PRIVACY_REPORTS, true))
    }

    fun setPrivacyReports(enabled: Boolean) {
        privacyReports = enabled
        context.save(PREFERENCE_PRIVACY_REPORTS, enabled)
    }

    var showProxyDialog by rememberSaveable { mutableStateOf(false) }
    var proxyLabel by remember {
        mutableStateOf(
            CommonUtil.proxyDisplayUrl(Preferences.getString(context, PREFERENCE_PROXY_URL))
        )
    }
    var showForceRestartDialog by rememberSaveable { mutableStateOf(false) }

    if (showForceRestartDialog) {
        ForceRestartDialog(
            onConfirm = { ProcessPhoenix.triggerRebirth(context) },
            onDismiss = { showForceRestartDialog = false }
        )
    }

    if (showProxyDialog) {
        ProxyURLDialog(
            currentUrl = Preferences.getString(context, PREFERENCE_PROXY_URL),
            onSave = { url ->
                onSaveProxyUrl(url).also { saved ->
                    if (saved) {
                        proxyLabel = CommonUtil.proxyDisplayUrl(url)
                        showProxyDialog = false
                        showForceRestartDialog = true
                    }
                }
            },
            onDelete = {
                showProxyDialog = false
                onDeleteProxyUrl()
                proxyLabel = null
                showForceRestartDialog = true
            },
            onDismiss = { showProxyDialog = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.title_privacy_security),
                actions = {
                    InfoButton(
                        title = stringResource(R.string.title_privacy_security),
                        entries = listOf(
                            InfoEntry(
                                title = stringResource(R.string.privacy_reports_title),
                                text = stringResource(R.string.privacy_reports_summary)
                            )
                        )
                    )
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = paddingValues
        ) {
            if (AppLockManager.isSupported) {
                item {
                    SwitchListItem(
                        title = stringResource(R.string.app_lock_title),
                        summary = stringResource(R.string.app_lock_summary),
                        checked = appLockEnabled,
                        onCheckedChange = { setAppLock(it) }
                    )
                }
            }

            if (AppLockManager.isSupported && appLockEnabled) {
                item {
                    ListItem(
                        modifier = Modifier.clickable { timeoutDialogVisible = true },
                        headlineContent = { Text(stringResource(R.string.app_lock_timeout_title)) },
                        supportingContent = { Text(timeoutLabel(lockTimeout)) }
                    )
                }
            }

            item {
                SwitchListItem(
                    title = stringResource(R.string.confirm_deeplink_title),
                    summary = stringResource(R.string.confirm_deeplink_summary),
                    checked = confirmDeepLink,
                    onCheckedChange = { setConfirmDeepLink(it) }
                )
            }

            item { PreferenceHeader(title = stringResource(R.string.pref_network_title)) }
            item {
                ListItem(
                    modifier = Modifier.clickable { showProxyDialog = true },
                    headlineContent = { Text(stringResource(R.string.pref_network_proxy_url)) },
                    supportingContent = {
                        Text(proxyLabel ?: stringResource(R.string.pref_network_proxy_off))
                    }
                )
            }

            item { PreferenceHeader(title = stringResource(R.string.pref_group_your_data)) }
            item {
                SwitchListItem(
                    title = stringResource(R.string.privacy_reports_title),
                    checked = privacyReports,
                    onCheckedChange = { setPrivacyReports(it) }
                )
            }
            item {
                val policyTitle = stringResource(R.string.privacy_policy_title)
                ListItem(
                    modifier = Modifier.clickable { openLink(URL_POLICY, policyTitle) },
                    headlineContent = { Text(policyTitle) },
                    supportingContent = { Text(stringResource(R.string.privacy_policy_subtitle)) }
                )
            }
        }
    }
}

@Composable
private fun ProxyURLDialog(
    currentUrl: String,
    onSave: (String) -> Boolean,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var url by remember { mutableStateOf(currentUrl) }
    var isInvalid by remember { mutableStateOf(false) }
    AuroraAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pref_network_proxy_url)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.pref_network_proxy_url_message),
                    modifier = Modifier.padding(bottom = dimensionResource(R.dimen.spacing_small))
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        isInvalid = false
                    },
                    label = { Text(stringResource(R.string.pref_network_proxy_url)) },
                    placeholder = { Text(stringResource(R.string.pref_network_proxy_url_hint)) },
                    isError = isInvalid,
                    supportingText = if (isInvalid) {
                        { Text(stringResource(R.string.toast_proxy_invalid)) }
                    } else {
                        null
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            AuroraTextButton(
                enabled = url.isNotBlank(),
                onClick = { isInvalid = !onSave(url.trim()) }
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            Row {
                if (currentUrl.isNotBlank()) {
                    AuroraTextButton(onClick = onDelete) {
                        Text(stringResource(R.string.action_turn_off))
                    }
                }
                Spacer(Modifier.width(dimensionResource(R.dimen.spacing_small)))
                AuroraTextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    )
}

@Composable
private fun timeoutLabel(seconds: Int): String = when {
    seconds == 0 -> stringResource(R.string.app_lock_timeout_immediately)
    seconds < 60 -> pluralStringResource(R.plurals.app_lock_timeout_seconds, seconds, seconds)
    else -> pluralStringResource(R.plurals.app_lock_timeout_minutes, seconds / 60, seconds / 60)
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun SecurityPreferenceScreenPreview() {
    ScreenContent()
}

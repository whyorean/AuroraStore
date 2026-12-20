/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.preferences.compatibility

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.aurora.store.R
import com.aurora.store.compose.composable.ConfirmDialog
import com.aurora.store.compose.composable.InfoButton
import com.aurora.store.compose.composable.InfoEntry
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.ui.commons.ForceRestartDialog
import com.aurora.store.compose.ui.preferences.SingleChoiceDialog
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_VENDING_VERSION
import com.aurora.store.util.save
import com.aurora.store.viewmodel.preferences.CompatibilityViewModel
import com.jakewharton.processphoenix.ProcessPhoenix

@Composable
fun CompatibilityPreferenceScreen(
    onNavigateTo: (Destination) -> Unit,
    viewModel: CompatibilityViewModel = hiltViewModel()
) {
    ScreenContent(
        onNavigateTo = onNavigateTo,
        onResetAllSettings = viewModel::resetAllSettings
    )
}

@Composable
private fun ScreenContent(
    onNavigateTo: (Destination) -> Unit = {},
    onResetAllSettings: () -> Unit = {}
) {
    val context = LocalContext.current

    // These build strings are what Aurora Store sends to Google Play (SpoofProvider): shown here
    // by version number, with the full build under it, and never changed
    val vendingBuilds = stringArrayResource(R.array.pref_vending_version)
    val vendingNamed = stringResource(R.string.pref_vending_version_named)
    val vendingEntries = vendingBuilds.mapIndexed { index, build ->
        if (index == 0) build else vendingNamed.format(vendingVersionNumber(build))
    }
    val vendingDescriptions = vendingBuilds.mapIndexed { index, build ->
        if (index == 0) stringResource(R.string.pref_vending_version_default_desc) else build
    }
    var vendingVersion by remember {
        mutableIntStateOf(Preferences.getInteger(context, PREFERENCE_VENDING_VERSION))
    }
    var showVendingDialog by rememberSaveable { mutableStateOf(false) }
    var showForceRestartDialog by rememberSaveable { mutableStateOf(false) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }

    if (showResetDialog) {
        ConfirmDialog(
            title = stringResource(R.string.pref_reset_all),
            text = stringResource(R.string.pref_reset_all_message),
            confirmLabel = stringResource(R.string.action_reset),
            onConfirm = {
                showResetDialog = false
                onResetAllSettings()
            },
            onDismiss = { showResetDialog = false },
            destructive = true
        )
    }

    if (showForceRestartDialog) {
        ForceRestartDialog(
            onConfirm = { ProcessPhoenix.triggerRebirth(context) },
            onDismiss = { showForceRestartDialog = false }
        )
    }

    if (showVendingDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.pref_vending_version_title),
            options = vendingEntries,
            descriptions = vendingDescriptions,
            selected = vendingVersion,
            onSelect = { index ->
                // Play calls keep the version they were started with until a restart applies it
                val changed = index != vendingVersion
                vendingVersion = index
                context.save(PREFERENCE_VENDING_VERSION, index)
                showVendingDialog = false
                if (changed) showForceRestartDialog = true
            },
            onDismiss = { showVendingDialog = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.details_compatibility_title),
                actions = {
                    InfoButton(
                        title = stringResource(R.string.details_compatibility_title),
                        entries = listOf(
                            InfoEntry(
                                title = stringResource(R.string.title_spoof_manager),
                                text = stringResource(R.string.pref_device_profile_summary)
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
            item {
                ListItem(
                    modifier = Modifier.clickable { onNavigateTo(Destination.Spoof) },
                    headlineContent = { Text(stringResource(R.string.title_spoof_manager)) }
                )
            }
            item {
                ListItem(
                    modifier = Modifier.clickable { showVendingDialog = true },
                    headlineContent = { Text(stringResource(R.string.pref_vending_version_title)) },
                    supportingContent = { Text(vendingEntries.getOrElse(vendingVersion) { "" }) }
                )
            }
            item { HorizontalDivider() }
            item {
                ListItem(
                    modifier = Modifier.clickable { showResetDialog = true },
                    headlineContent = {
                        Text(
                            text = stringResource(R.string.pref_reset_all),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                )
            }
        }
    }
}

internal fun vendingVersionNumber(build: String): String =
    Regex("""^\d+(\.\d+)+""").find(build)?.value ?: build

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun CompatibilityPreferenceScreenPreview() {
    ScreenContent()
}

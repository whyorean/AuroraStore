/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.preferences.compatibility

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ListItem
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
import com.aurora.store.R
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.ui.commons.ForceRestartDialog
import com.aurora.store.compose.ui.preferences.SingleChoiceDialog
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_VENDING_VERSION
import com.aurora.store.util.save
import com.jakewharton.processphoenix.ProcessPhoenix

@Composable
fun CompatibilityPreferenceScreen(onNavigateTo: (Destination) -> Unit) {
    ScreenContent(onNavigateTo = onNavigateTo)
}

@Composable
private fun ScreenContent(onNavigateTo: (Destination) -> Unit = {}) {
    val context = LocalContext.current

    val vendingEntries = stringArrayResource(R.array.pref_vending_version)
    var vendingVersion by remember {
        mutableIntStateOf(Preferences.getInteger(context, PREFERENCE_VENDING_VERSION))
    }
    var showVendingDialog by rememberSaveable { mutableStateOf(false) }
    var showForceRestartDialog by rememberSaveable { mutableStateOf(false) }

    if (showForceRestartDialog) {
        ForceRestartDialog(
            onConfirm = { ProcessPhoenix.triggerRebirth(context) },
            onDismiss = { showForceRestartDialog = false }
        )
    }

    if (showVendingDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.pref_vending_version_title),
            options = vendingEntries.toList(),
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
        topBar = { TopAppBar(title = stringResource(R.string.title_compatibility)) }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
        ) {
            item {
                ListItem(
                    modifier = Modifier.clickable { onNavigateTo(Destination.Spoof) },
                    headlineContent = { Text(stringResource(R.string.title_spoof_manager)) },
                    supportingContent = {
                        Text(stringResource(R.string.pref_device_profile_summary))
                    }
                )
            }
            item {
                ListItem(
                    modifier = Modifier.clickable { showVendingDialog = true },
                    headlineContent = { Text(stringResource(R.string.pref_vending_version_title)) },
                    supportingContent = { Text(vendingEntries.getOrElse(vendingVersion) { "" }) }
                )
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun CompatibilityPreferenceScreenPreview() {
    ScreenContent()
}

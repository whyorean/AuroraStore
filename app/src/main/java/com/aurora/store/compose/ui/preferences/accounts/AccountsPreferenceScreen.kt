/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.preferences.accounts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.store.R
import com.aurora.store.compose.composable.SwitchListItem
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.util.PackageUtil
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_MICROG_AUTH
import com.aurora.store.util.save

@Composable
fun AccountsPreferenceScreen(onNavigateTo: (Destination) -> Unit) {
    val context = LocalContext.current
    val hasMicroG = remember { PackageUtil.hasSupportedMicroGVariant(context) }
    ScreenContent(onNavigateTo = onNavigateTo, hasMicroG = hasMicroG)
}

@Composable
private fun ScreenContent(onNavigateTo: (Destination) -> Unit = {}, hasMicroG: Boolean = false) {
    val context = LocalContext.current
    var microGAuth by remember {
        mutableStateOf(Preferences.getBoolean(context, PREFERENCE_MICROG_AUTH, true))
    }

    Scaffold(
        topBar = { TopAppBar(title = stringResource(R.string.title_accounts_sign_in)) }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
        ) {
            item {
                ListItem(
                    modifier = Modifier.clickable { onNavigateTo(Destination.Accounts) },
                    headlineContent = { Text(stringResource(R.string.title_account_manager)) },
                    supportingContent = { Text(stringResource(R.string.pref_accounts_summary)) }
                )
            }
            item {
                ListItem(
                    modifier = Modifier.clickable { onNavigateTo(Destination.Dispenser) },
                    headlineContent = { Text(stringResource(R.string.pref_dispenser_title)) },
                    supportingContent = { Text(stringResource(R.string.pref_dispenser_summary)) }
                )
            }
            if (hasMicroG) {
                item {
                    SwitchListItem(
                        title = stringResource(R.string.pref_network_microg_login_title),
                        summary = stringResource(R.string.pref_network_microg_login_desc),
                        checked = microGAuth,
                        onCheckedChange = { checked ->
                            microGAuth = checked
                            context.save(PREFERENCE_MICROG_AUTH, checked)
                        }
                    )
                }
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun AccountsPreferenceScreenPreview() {
    ScreenContent(hasMicroG = true)
}

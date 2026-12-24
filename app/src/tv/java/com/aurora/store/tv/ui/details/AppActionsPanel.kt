/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import androidx.compose.foundation.clickable
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.aurora.extensions.appInfo
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.ui.details.ManualDownloadScreen
import com.aurora.store.compose.ui.sheets.AccountPickerSheet
import com.aurora.store.data.model.AppState
import com.aurora.store.data.room.account.Account
import com.aurora.store.data.room.download.OlderVersionApproval
import com.aurora.store.tv.ui.panel.SidePanel

enum class AppAction { MANUAL_DOWNLOAD, OTHER_ACCOUNT, APP_INFO }

internal fun appActions(state: AppState, canAcquire: Boolean, accountCount: Int): List<AppAction> =
    listOfNotNull(
        AppAction.MANUAL_DOWNLOAD.takeIf { canAcquire && !state.inProgress() },
        AppAction.OTHER_ACCOUNT.takeIf {
            accountCount > 1 && !state.inProgress() && state !is AppState.Installed
        },
        AppAction.APP_INFO.takeIf { state is AppState.Installed || state is AppState.Updatable }
    )

@Composable
fun AppActionsPanel(
    app: App,
    state: AppState,
    actions: List<AppAction>,
    accounts: List<Account>,
    onManualInstall: (requestedApp: App, olderVersionApproval: OlderVersionApproval) -> Unit,
    onInstallWith: (Account) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showManualDownload by rememberSaveable { mutableStateOf(false) }
    var showAccountPicker by rememberSaveable { mutableStateOf(false) }
    val otherAccountLabel = stringResource(
        if (state is AppState.Updatable) {
            R.string.action_update_other_account
        } else {
            R.string.action_install_other_account
        }
    )

    SidePanel(onDismissRequest = onDismiss) {
        TopAppBar(title = app.displayName)
        actions.forEach { action ->
            ListItem(
                modifier = Modifier.clickable {
                    when (action) {
                        AppAction.MANUAL_DOWNLOAD -> showManualDownload = true
                        AppAction.OTHER_ACCOUNT -> showAccountPicker = true
                        AppAction.APP_INFO -> context.appInfo(app.packageName)
                    }
                },
                headlineContent = {
                    Text(
                        when (action) {
                            AppAction.MANUAL_DOWNLOAD -> stringResource(
                                R.string.title_manual_download
                            )
                            AppAction.OTHER_ACCOUNT -> otherAccountLabel
                            AppAction.APP_INFO -> stringResource(R.string.action_info)
                        }
                    )
                }
            )
        }
    }

    if (showManualDownload) {
        SidePanel(onDismissRequest = { showManualDownload = false }) {
            ManualDownloadScreen(
                packageName = app.packageName,
                onRequestInstall = { requestedApp, approval ->
                    showManualDownload = false
                    onManualInstall(requestedApp, approval)
                    onDismiss()
                }
            )
        }
    }

    if (showAccountPicker) {
        AccountPickerSheet(
            title = otherAccountLabel,
            accounts = accounts,
            onSelect = { account ->
                showAccountPicker = false
                onInstallWith(account)
                onDismiss()
            },
            onDismiss = { showAccountPicker = false }
        )
    }
}

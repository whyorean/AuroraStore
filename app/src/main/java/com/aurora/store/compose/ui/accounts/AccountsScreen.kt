/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.accounts

import android.accounts.AccountManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurora.Constants.URL_DISCLAIMER
import com.aurora.Constants.URL_LICENSE
import com.aurora.Constants.URL_TOS
import com.aurora.store.BuildConfig
import com.aurora.store.R
import com.aurora.store.compose.composable.AccountListItem
import com.aurora.store.compose.composable.ActionItem
import com.aurora.store.compose.composable.AuroraAlertDialog
import com.aurora.store.compose.composable.AuroraBottomSheet
import com.aurora.store.compose.composable.AuroraDropdownMenu
import com.aurora.store.compose.composable.AuroraTextButton
import com.aurora.store.compose.composable.ConfirmDialog
import com.aurora.store.compose.composable.InfoButton
import com.aurora.store.compose.composable.InfoEntry
import com.aurora.store.compose.composable.SectionHeader
import com.aurora.store.compose.composable.SectionHeaderTextButton
import com.aurora.store.compose.composable.TooltipIconButton
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.composable.bottomOnly
import com.aurora.store.compose.composable.exceptBottom
import com.aurora.store.compose.composable.rememberLinkOpener
import com.aurora.store.compose.composition.LocalMessenger
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.ui.commons.LoadingDialog
import com.aurora.store.compose.ui.sheets.AccountActionsSheet
import com.aurora.store.data.room.account.Account
import com.aurora.store.util.CertUtil.GOOGLE_ACCOUNT_TYPE
import com.aurora.store.util.PackageUtil
import com.aurora.store.util.Preferences
import com.aurora.store.util.RestartUtil
import com.aurora.store.viewmodel.accounts.AccountsViewModel

@Composable
fun AccountsScreen(
    onNavigateTo: (Destination) -> Unit,
    viewModel: AccountsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val messenger = LocalMessenger.current
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    var selectedAccount by remember { mutableStateOf<Account?>(null) }
    var accountToRemove by remember { mutableStateOf<Account?>(null) }
    var accountToSetDefault by remember { mutableStateOf<Account?>(null) }
    var isSwitchingDefault by remember { mutableStateOf(false) }
    var isAddingAccount by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }

    val canMicroGLogin = remember {
        PackageUtil.hasSupportedMicroGVariant(context) &&
            Preferences.getBoolean(context, Preferences.PREFERENCE_MICROG_AUTH, true)
    }

    val accountChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val accountName = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
        when {
            accountName.isNullOrBlank() -> isAddingAccount = false
            accounts.any { it.email.equals(accountName, ignoreCase = true) } -> {
                isAddingAccount = false
                messenger.show(resources.getString(R.string.account_exists))
            }
            else -> viewModel.addSystemAccount(accountName)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.switched.collect { ok ->
            if (ok) {
                RestartUtil.restart(context)
            } else {
                isSwitchingDefault = false
                messenger.show(resources.getString(R.string.account_switch_failed))
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.removeResult.collect { result ->
            when (result) {
                AccountsViewModel.RemoveResult.LOGGED_OUT -> onNavigateTo(Destination.Splash())
                AccountsViewModel.RemoveResult.RESTART -> RestartUtil.restart(context)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.addResult.collect { added ->
            isAddingAccount = false
            if (!added) messenger.show(resources.getString(R.string.account_add_failed))
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshResult.collect { failures ->
            isRefreshing = false
            val message = if (failures == 0) {
                resources.getString(R.string.account_refresh_done)
            } else {
                resources.getQuantityString(
                    R.plurals.account_refresh_failed,
                    failures,
                    failures
                )
            }
            messenger.show(message)
        }
    }

    ScreenContent(
        accounts = accounts,
        onAccountClick = { selectedAccount = it },
        onAddAccount = { showAddSheet = true },
        onRefreshAll = {
            isRefreshing = true
            viewModel.refreshAll()
        }
    )

    selectedAccount?.let { account ->
        AccountActionsSheet(
            account = account,
            onSetDefault = {
                selectedAccount = null
                accountToSetDefault = account
            },
            onRemove = {
                selectedAccount = null
                accountToRemove = account
            },
            onDismiss = { selectedAccount = null }
        )
    }

    accountToSetDefault?.let { account ->
        AuroraAlertDialog(
            onDismissRequest = { accountToSetDefault = null },
            title = { Text(text = stringResource(R.string.account_set_default_title)) },
            text = { Text(text = stringResource(R.string.account_set_default_message)) },
            confirmButton = {
                AuroraTextButton(
                    onClick = {
                        accountToSetDefault = null
                        isSwitchingDefault = true
                        viewModel.setDefault(account)
                    }
                ) {
                    Text(text = stringResource(R.string.action_restart))
                }
            },
            dismissButton = {
                AuroraTextButton(onClick = { accountToSetDefault = null }) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (isSwitchingDefault) {
        LoadingDialog(message = stringResource(R.string.account_switching))
    }

    if (isAddingAccount) {
        LoadingDialog(
            message = stringResource(R.string.account_adding),
            onCancel = {
                viewModel.cancelPending()
                isAddingAccount = false
            }
        )
    }

    if (isRefreshing) {
        LoadingDialog(
            message = stringResource(R.string.account_refreshing),
            onCancel = {
                viewModel.cancelPending()
                isRefreshing = false
            }
        )
    }

    accountToRemove?.let { account ->
        val isLast = accounts.size <= 1
        val name = if (account.isAnonymous) {
            stringResource(R.string.account_anonymous)
        } else {
            account.displayName ?: account.email
        }
        val restarts = account.isDefault && !isLast
        ConfirmDialog(
            title = stringResource(R.string.account_remove_title),
            text = when {
                isLast -> stringResource(R.string.account_remove_last_message)
                restarts -> stringResource(R.string.account_remove_default_message, name)
                else -> stringResource(R.string.account_remove_message, name)
            },
            confirmLabel = stringResource(
                if (restarts) R.string.account_remove_restart else R.string.account_remove
            ),
            onConfirm = {
                accountToRemove = null
                viewModel.remove(account)
            },
            onDismiss = { accountToRemove = null },
            destructive = true
        )
    }

    if (showAddSheet) {
        val deviceEmails by produceState(initialValue = emptyList()) {
            value = viewModel.discoverableEmails()
        }

        AuroraBottomSheet(
            onDismiss = { showAddSheet = false },
            title = stringResource(R.string.account_add)
        ) {
            HorizontalDivider(
                modifier = Modifier.padding(bottom = dimensionResource(R.dimen.spacing_xsmall))
            )

            if (deviceEmails.isNotEmpty()) {
                SectionLabel(text = stringResource(R.string.account_add_device))
                deviceEmails.forEach { email ->
                    ActionItem(
                        icon = painterResource(R.drawable.ic_account),
                        label = email,
                        onClick = {
                            showAddSheet = false
                            isAddingAccount = true
                            viewModel.addSystemAccount(email)
                        }
                    )
                }
                HorizontalDivider(
                    modifier = Modifier.padding(
                        vertical = dimensionResource(R.dimen.spacing_xsmall)
                    )
                )
            }

            ActionItem(
                icon = painterResource(R.drawable.ic_google),
                label = stringResource(R.string.account_add_google),
                onClick = {
                    showAddSheet = false
                    if (canMicroGLogin) {
                        isAddingAccount = true
                        accountChooserLauncher.launch(
                            AccountManager.newChooseAccountIntent(
                                null,
                                null,
                                arrayOf(GOOGLE_ACCOUNT_TYPE),
                                null,
                                null,
                                null,
                                null
                            )
                        )
                    } else {
                        onNavigateTo(Destination.GoogleLogin(addAccount = true))
                    }
                }
            )

            if (BuildConfig.SHOW_ANONYMOUS_LOGIN) {
                val hasAnonymous = accounts.any { it.isAnonymous }
                ActionItem(
                    icon = painterResource(R.drawable.ic_anonymous),
                    label = stringResource(R.string.account_add_anonymous),
                    description = if (hasAnonymous) {
                        stringResource(R.string.account_add_anonymous_exists)
                    } else {
                        null
                    },
                    enabled = !hasAnonymous,
                    onClick = {
                        showAddSheet = false
                        isAddingAccount = true
                        viewModel.addAnonymousAccount()
                    }
                )
            }
        }
    }
}

@Composable
private fun ScreenContent(
    accounts: List<Account> = emptyList(),
    onAccountClick: (Account) -> Unit = {},
    onAddAccount: () -> Unit = {},
    onRefreshAll: () -> Unit = {}
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.title_account_manager),
                actions = {
                    InfoButton(
                        title = stringResource(R.string.title_account_manager),
                        entries = listOf(
                            InfoEntry(stringResource(R.string.account_default_explainer))
                        )
                    )
                    OverflowMenu(onRefreshAll = onRefreshAll)
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues.exceptBottom())
                .fillMaxSize()
        ) {
            SectionHeader(
                title = pluralStringResource(R.plurals.account_count, accounts.size, accounts.size),
                trailing = {
                    SectionHeaderTextButton(
                        text = stringResource(R.string.account_add),
                        onClick = onAddAccount
                    )
                }
            )

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = paddingValues.bottomOnly()
            ) {
                items(items = accounts, key = { it.id }) { account ->
                    AccountListItem(
                        account = account,
                        onClick = { onAccountClick(account) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(
            horizontal = dimensionResource(R.dimen.spacing_large),
            vertical = dimensionResource(R.dimen.spacing_xsmall)
        )
    )
}

@Composable
private fun OverflowMenu(onRefreshAll: () -> Unit) {
    val openLink = rememberLinkOpener()
    var expanded by remember { mutableStateOf(false) }
    val links = mapOf(
        R.string.menu_terms to URL_TOS,
        R.string.menu_disclaimer to URL_DISCLAIMER,
        R.string.menu_license to URL_LICENSE
    )

    Box {
        TooltipIconButton(
            painter = painterResource(R.drawable.ic_more_vert),
            label = stringResource(R.string.menu),
            onClick = { expanded = true }
        )
        AuroraDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(text = stringResource(R.string.account_refresh_all)) },
                onClick = {
                    expanded = false
                    onRefreshAll()
                }
            )
            HorizontalDivider()
            links.forEach { (label, url) ->
                val title = stringResource(label)
                DropdownMenuItem(
                    text = { Text(text = title) },
                    onClick = {
                        expanded = false
                        openLink(url, title)
                    }
                )
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun AccountsScreenPreview() {
    ScreenContent()
}

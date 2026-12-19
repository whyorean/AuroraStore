/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.preferences.installation

import android.app.admin.DevicePolicyManager
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.core.content.getSystemService
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurora.store.R
import com.aurora.store.compose.composable.InstallerListItem
import com.aurora.store.compose.composable.PreferenceHeader
import com.aurora.store.compose.composable.SwitchListItem
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.ui.commons.MicroGInstallerPrerequisiteDialog
import com.aurora.store.data.installer.RootInstaller
import com.aurora.store.data.installer.SessionInstaller
import com.aurora.store.data.model.Installer
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_AUTO_DELETE
import com.aurora.store.util.save
import com.aurora.store.viewmodel.preferences.InstallerOption
import com.aurora.store.viewmodel.preferences.InstallerViewModel
import kotlinx.coroutines.launch

private const val TAG = "InstallationPreferences"

private enum class InstallerGroup(@StringRes val title: Int) {
    RECOMMENDED(R.string.installer_group_recommended),
    ADVANCED(R.string.installer_group_advanced),
    LEGACY(R.string.installer_group_legacy)
}

private val Installer.group: InstallerGroup
    get() = when (this) {
        Installer.SESSION -> InstallerGroup.RECOMMENDED
        Installer.NATIVE, Installer.SERVICE -> InstallerGroup.LEGACY
        else -> InstallerGroup.ADVANCED
    }

@Composable
fun InstallationPreferenceScreen(viewModel: InstallerViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val devicePolicyManager = context.getSystemService<DevicePolicyManager>()
    fun readDeviceOwner() = devicePolicyManager?.isDeviceOwnerApp(context.packageName) ?: false
    var isDeviceOwner by remember { mutableStateOf(readDeviceOwner()) }
    val currentInstallerId by viewModel.currentInstaller.collectAsStateWithLifecycle()
    val installers by viewModel.installers.collectAsStateWithLifecycle()
    val snackBarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val removedAsOwner = stringResource(R.string.pref_clear_device_owner_done)

    LaunchedEffect(key1 = Unit) {
        viewModel.error.collect { error ->
            snackBarHostState.showSnackbar(message = error, duration = SnackbarDuration.Long)
        }
    }

    // A manager grants in its own screen, and its result callback may never reach us
    LifecycleResumeEffect(Unit) {
        viewModel.onResumed()
        isDeviceOwner = readDeviceOwner()
        onPauseOrDispose {}
    }

    ScreenContent(
        snackBarHostState = snackBarHostState,
        currentInstaller = Installer.fromId(currentInstallerId),
        installers = installers,
        onInstallerSelected = { installer -> viewModel.save(installer) },
        isDeviceOwner = isDeviceOwner,
        onClearDeviceOwner = {
            // Clearing throws once Aurora Store is no longer the owner
            try {
                @Suppress("DEPRECATION")
                devicePolicyManager?.clearDeviceOwnerApp(context.packageName)
            } catch (exception: SecurityException) {
                Log.w(TAG, "Could not clear device owner", exception)
            }
            isDeviceOwner = readDeviceOwner()
            if (!isDeviceOwner) scope.launch { snackBarHostState.showSnackbar(removedAsOwner) }
        }
    )
}

@Composable
private fun ScreenContent(
    snackBarHostState: SnackbarHostState = SnackbarHostState(),
    currentInstaller: Installer = Installer.SESSION,
    installers: List<InstallerOption> = emptyList(),
    onInstallerSelected: (installer: Installer) -> Unit = {},
    isDeviceOwner: Boolean = false,
    onClearDeviceOwner: () -> Unit = {}
) {
    val context = LocalContext.current
    var autoDelete by remember {
        mutableStateOf(Preferences.getBoolean(context, PREFERENCE_AUTO_DELETE, true))
    }
    var showClearOwnerDialog by rememberSaveable { mutableStateOf(false) }
    var showMicroGPrerequisite by rememberSaveable { mutableStateOf(false) }
    val current = installers.find { it.info.installer == currentInstaller }

    if (showMicroGPrerequisite) {
        MicroGInstallerPrerequisiteDialog(
            onConfirm = {
                showMicroGPrerequisite = false
                onInstallerSelected(Installer.MICROG)
            },
            onDismiss = { showMicroGPrerequisite = false }
        )
    }

    if (showClearOwnerDialog) {
        AlertDialog(
            onDismissRequest = { showClearOwnerDialog = false },
            title = { Text(stringResource(R.string.pref_clear_device_owner_confirm)) },
            text = { Text(stringResource(R.string.pref_clear_device_owner_desc)) },
            confirmButton = {
                TextButton(onClick = {
                    showClearOwnerDialog = false
                    onClearDeviceOwner()
                }) {
                    Text(stringResource(R.string.remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearOwnerDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackBarHostState) },
        topBar = { TopAppBar(title = stringResource(R.string.title_installation)) }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
        ) {
            item {
                Text(
                    modifier = Modifier.padding(
                        horizontal = dimensionResource(R.dimen.spacing_large),
                        vertical = dimensionResource(R.dimen.spacing_small)
                    ),
                    text = stringResource(R.string.installer_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (current?.isSetUp == false) {
                item {
                    FallbackNotice(
                        installerName = stringResource(current.info.title)
                    )
                }
            }

            installers
                // Aurora Services is retired: offered to those who have it, not to set up anew
                .filter { option ->
                    option.info.installer != Installer.SERVICE ||
                        option.isSetUp == true ||
                        option.info.installer == currentInstaller
                }
                .groupBy { it.info.installer.group }
                .toSortedMap()
                .forEach { (group, options) ->
                    item(key = group.name) { PreferenceHeader(title = stringResource(group.title)) }
                    items(items = options, key = { option -> option.info.id }) { option ->
                        InstallerListItem(
                            installerInfo = option.info,
                            isSelected = option.info.installer == currentInstaller,
                            isSetUp = option.isSetUp,
                            onClick = {
                                if (option.info.installer == Installer.MICROG &&
                                    option.isSetUp == true
                                ) {
                                    showMicroGPrerequisite = true
                                } else {
                                    onInstallerSelected(option.info.installer)
                                }
                            }
                        )
                    }
                }

            item { PreferenceHeader(title = stringResource(R.string.pref_group_after_installing)) }
            item {
                SwitchListItem(
                    title = stringResource(R.string.pref_install_delete_title),
                    summary = stringResource(
                        if (autoDelete) {
                            R.string.pref_install_delete_summary
                        } else {
                            R.string.pref_install_delete_summary_off
                        }
                    ),
                    checked = autoDelete,
                    onCheckedChange = { checked ->
                        autoDelete = checked
                        context.save(PREFERENCE_AUTO_DELETE, checked)
                    }
                )
            }

            if (isDeviceOwner) {
                item { PreferenceHeader(title = stringResource(R.string.pref_group_more)) }
                item {
                    ListItem(
                        modifier = Modifier.clickable { showClearOwnerDialog = true },
                        headlineContent = {
                            Text(stringResource(R.string.pref_clear_device_owner_title))
                        },
                        supportingContent = {
                            Text(stringResource(R.string.pref_clear_device_owner_summary))
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FallbackNotice(installerName: String) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = dimensionResource(R.dimen.spacing_medium),
                vertical = dimensionResource(R.dimen.spacing_xsmall)
            ),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer
    ) {
        Row(
            modifier = Modifier.padding(dimensionResource(R.dimen.spacing_medium)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
        ) {
            Icon(painter = painterResource(R.drawable.ic_disclaimer), contentDescription = null)
            Text(
                text = stringResource(R.string.installer_unavailable_fallback, installerName),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun InstallationPreferenceScreenPreview() {
    ScreenContent(
        currentInstaller = Installer.ROOT,
        installers = listOf(
            InstallerOption(SessionInstaller.installerInfo, isSetUp = true),
            InstallerOption(RootInstaller.installerInfo, isSetUp = false)
        )
    )
}

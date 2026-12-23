/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.aurora.extensions.requiresObbDir
import com.aurora.gplayapi.model.App
import com.aurora.store.compose.composable.AssetPackWarningDialog
import com.aurora.store.compose.composable.shouldWarnAboutAssetPacks
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.ui.commons.ForceRestartDialog
import com.aurora.store.data.model.PermissionType
import com.aurora.store.data.providers.PermissionProvider
import com.aurora.store.util.PackageUtil

internal class AssetPackWarning(val displayName: String, val proceed: () -> Unit)

/**
 * Asks for what an install needs before it starts, as the phone does: install access, storage
 * access for OBB files, and a go-ahead when Aurora can't fetch the app's asset packs.
 */
@Stable
internal class InstallCheck(
    private val isInstalled: (App) -> Boolean,
    private val isPermitted: (App) -> Boolean,
    private val isGranted: (PermissionType) -> Boolean,
    private val onNavigateTo: (Destination) -> Unit
) {
    var assetPackWarning by mutableStateOf<AssetPackWarning?>(null)
    var needsRestart by mutableStateOf(false)

    fun install(app: App, proceed: () -> Unit) {
        if (!isPermitted(app)) {
            val required = setOfNotNull(
                PermissionType.INSTALL_UNKNOWN_APPS,
                PermissionType.EXTERNAL_STORAGE.takeIf { app.fileList.requiresObbDir() }
            )
            if (required.all(isGranted)) {
                needsRestart = true
            } else {
                onNavigateTo(Destination.PermissionRationale(required))
            }
            return
        }
        if (shouldWarnAboutAssetPacks(app.assetPacks, isInstalled(app))) {
            assetPackWarning = AssetPackWarning(app.displayName, proceed)
            return
        }
        proceed()
    }
}

@Composable
internal fun rememberInstallCheck(onNavigateTo: (Destination) -> Unit): InstallCheck {
    val context = LocalContext.current
    val navigate by rememberUpdatedState(onNavigateTo)
    return remember {
        InstallCheck(
            isInstalled = { PackageUtil.isInstalled(context, it.packageName) },
            isPermitted = { PermissionProvider.isPermittedToInstall(context, it) },
            isGranted = { PermissionProvider.isGranted(context, it) },
            onNavigateTo = { navigate(it) }
        )
    }
}

@Composable
internal fun InstallCheckDialogs(check: InstallCheck, onRestart: () -> Unit) {
    check.assetPackWarning?.let { warning ->
        AssetPackWarningDialog(
            displayName = warning.displayName,
            onConfirm = {
                check.assetPackWarning = null
                warning.proceed()
            },
            onDismiss = { check.assetPackWarning = null }
        )
    }
    if (check.needsRestart) {
        ForceRestartDialog(onConfirm = onRestart, onDismiss = { check.needsRestart = false })
    }
}

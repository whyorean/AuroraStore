/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.commons

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.aurora.extensions.canWriteObbs
import com.aurora.store.data.model.PermissionType
import com.aurora.store.data.providers.PermissionProvider.Companion.isGranted
import com.aurora.store.util.RestartUtil

/** [PermissionRationaleScreen], offering a restart when a grant only applies after one. */
@Composable
fun PermissionRationaleRoute(requiredPermissions: Set<PermissionType>) {
    val context = LocalContext.current
    fun needsRestart() = !context.canWriteObbs() &&
        requiredPermissions.all { isGranted(context, it) }
    var showRestartDialog by remember { mutableStateOf(needsRestart()) }
    if (showRestartDialog) {
        ForceRestartDialog(
            onConfirm = { RestartUtil.restart(context) },
            onDismiss = { showRestartDialog = false }
        )
    }
    PermissionRationaleScreen(
        requiredPermissions = requiredPermissions,
        onPermissionCallback = { showRestartDialog = needsRestart() }
    )
}

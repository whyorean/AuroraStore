/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.preferences.updates

import android.os.Build
import com.aurora.store.data.model.Installer
import com.aurora.store.data.model.UpdateMode

internal enum class AutoInstallLimit {
    BATTERY_OPTIMISED,

    NEEDS_CONFIRMATION,

    OWNED_APPS_ONLY
}

/** Mirrors UpdateWorker and AppInstaller.canInstallSilently: keep them in step. */
internal fun autoInstallLimit(
    mode: UpdateMode,
    ignoringBatteryOptimizations: Boolean,
    installer: Installer,
    sdk: Int
): AutoInstallLimit? = when {
    mode != UpdateMode.CHECK_AND_INSTALL -> null
    !ignoringBatteryOptimizations -> AutoInstallLimit.BATTERY_OPTIMISED
    installer == Installer.NATIVE || installer == Installer.AM || installer == Installer.MICROG ->
        AutoInstallLimit.NEEDS_CONFIRMATION
    installer == Installer.SESSION && sdk < Build.VERSION_CODES.S ->
        AutoInstallLimit.NEEDS_CONFIRMATION
    installer == Installer.SESSION -> AutoInstallLimit.OWNED_APPS_ONLY
    else -> null
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.preferences.updates

import com.aurora.store.isPackageName

internal enum class InstallerEntryError { EMPTY, INVALID, DUPLICATE }

internal fun installerEntryError(value: String, existing: Set<String>): InstallerEntryError? {
    val trimmed = value.trim()
    return when {
        trimmed.isEmpty() -> InstallerEntryError.EMPTY
        !isPackageName(trimmed) -> InstallerEntryError.INVALID
        trimmed in existing -> InstallerEntryError.DUPLICATE
        else -> null
    }
}

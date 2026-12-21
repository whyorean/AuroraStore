/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.room.download

/**
 * What the user agreed to for a version older than the one installed. Stored by position and
 * compared by strength, so new values go at the end.
 */
enum class OlderVersionApproval {
    NONE,

    /** Installed over the newer version, keeping the app's data */
    INSTALL_OVER,

    /** The newer version uninstalled first, deleting the app's data */
    UNINSTALL_FIRST
}

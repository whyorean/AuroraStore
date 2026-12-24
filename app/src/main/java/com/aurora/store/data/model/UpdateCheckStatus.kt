/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.model

enum class UpdateCheckResult {
    SUCCESS,
    FAILED,
    NEEDS_ACCOUNT;

    companion object {
        fun fromName(name: String?): UpdateCheckResult? = entries.firstOrNull { it.name == name }
    }
}

enum class UpdatesNotice {
    CHECK_FAILED,
    NEEDS_ACCOUNT,
    AUTO_CHECKS_OFF
}

data class UpdateCheckStatus(
    val lastChecked: Long = 0L,
    val lastResult: UpdateCheckResult? = null,
    val autoMode: UpdateMode = UpdateMode.DISABLED,
    val offNoticeDismissed: Boolean = false
) {

    /**
     * "No updates available" is only true after a check that worked. Installs from before the
     * result was recorded have only [lastChecked], which is written on success alone.
     */
    val confirmsNoUpdates: Boolean
        get() = when (lastResult) {
            UpdateCheckResult.SUCCESS -> true
            null -> lastChecked > 0
            else -> false
        }

    fun notice(checking: Boolean): UpdatesNotice? = when {
        !checking && lastResult == UpdateCheckResult.NEEDS_ACCOUNT -> UpdatesNotice.NEEDS_ACCOUNT
        !checking && lastResult == UpdateCheckResult.FAILED -> UpdatesNotice.CHECK_FAILED
        autoMode == UpdateMode.DISABLED && !offNoticeDismissed -> UpdatesNotice.AUTO_CHECKS_OFF
        else -> null
    }
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer

/**
 * Only an install under way can be cancelled: downloads call `cancelInstall` on every
 * cancel, so one with nothing under way is dropped, not held against the next install.
 */
internal class InstallCancels {

    private val underWay = mutableSetOf<String>()
    private val cancelled = mutableSetOf<String>()

    @Synchronized
    fun begin(packageName: String) {
        underWay.add(packageName)
        cancelled.remove(packageName)
    }

    @Synchronized
    fun cancel(packageName: String) {
        if (packageName in underWay) cancelled.add(packageName)
    }

    @Synchronized
    fun isCancelled(packageName: String): Boolean = packageName in cancelled

    @Synchronized
    fun finish(packageName: String) {
        underWay.remove(packageName)
        cancelled.remove(packageName)
    }
}

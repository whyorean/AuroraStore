/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer.base

/**
 * Runs [install] unless [packageName] is claimed, holding the claim until it returns or
 * throws: a competing session would report a stale failure. Only for installers whose
 * install blocks until pm is done; the set must be thread safe.
 * @return whether [install] ran
 */
internal inline fun MutableSet<String>.runClaimed(
    packageName: String,
    install: () -> Unit
): Boolean {
    if (!add(packageName)) return false
    try {
        install()
    } finally {
        remove(packageName)
    }
    return true
}

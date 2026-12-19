/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.work

/**
 * How many failures in a row without progress a download may have before it's given up.
 * Not WorkManager's runAttemptCount, which every system stop raises. Kept for the life of
 * the process: a restart grants a fresh budget.
 */
internal class RetryBudget(private val maxFailures: Int) {

    // Synchronized, not ConcurrentHashMap.compute: that is API 24, and minSdk is 23
    private val failures = HashMap<String, Int>()

    @Synchronized
    fun onFailure(key: String, madeProgress: Boolean): Boolean {
        val previous = failures[key]
        val count = if (madeProgress || previous == null) 1 else previous + 1
        failures[key] = count
        return count <= maxFailures
    }

    @Synchronized
    fun reset(key: String) {
        failures.remove(key)
    }
}

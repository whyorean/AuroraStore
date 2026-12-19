/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.work

import java.util.concurrent.ConcurrentHashMap

/**
 * How many failures in a row without progress a download may have before it's given up.
 * Not WorkManager's runAttemptCount, which every system stop raises. Kept for the life of
 * the process: a restart grants a fresh budget.
 */
internal class RetryBudget(private val maxFailures: Int) {

    private val failures = ConcurrentHashMap<String, Int>()

    fun onFailure(key: String, madeProgress: Boolean): Boolean {
        val count = failures.compute(key) { _, previous ->
            if (madeProgress || previous == null) 1 else previous + 1
        }!!
        return count <= maxFailures
    }

    fun reset(key: String) {
        failures.remove(key)
    }
}

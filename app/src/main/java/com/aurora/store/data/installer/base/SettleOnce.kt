/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer.base

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

internal class SettleOnce {

    private val settled = AtomicBoolean(false)
    private val latch = CountDownLatch(1)

    fun settle(action: () -> Unit = {}): Boolean {
        if (!settled.compareAndSet(false, true)) return false
        try {
            action()
        } finally {
            latch.countDown()
        }
        return true
    }

    fun await(timeout: Long, unit: TimeUnit): Boolean = latch.await(timeout, unit)
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.model

object DownloadMath {

    fun percent(downloaded: Long, total: Long): Int =
        if (total <= 0) 0 else ((downloaded * 100) / total).coerceIn(0, 100).toInt()

    /** Milliseconds left, or -1 ("calculating") until a speed is known. */
    fun etaMillis(remaining: Long, bytesPerSecond: Long): Long = when {
        bytesPerSecond <= 0 -> -1
        remaining <= 0 -> 0
        else -> remaining * 1000 / bytesPerSecond
    }

    fun etaParts(millis: Long): Triple<Long, Long, Long> {
        val seconds = millis / 1000
        return Triple(seconds / 3600, seconds % 3600 / 60, seconds % 60)
    }
}

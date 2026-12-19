/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.model

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class DownloadMathTest {

    @Test
    fun `progress stays between 0 and 100`() {
        assertWithMessage("half").that(DownloadMath.percent(50, 100)).isEqualTo(50)
        assertWithMessage("nothing to download").that(DownloadMath.percent(0, 0)).isEqualTo(0)
        assertWithMessage("bytes but no size").that(DownloadMath.percent(10, 0)).isEqualTo(0)
        assertWithMessage("more than declared").that(DownloadMath.percent(150, 100)).isEqualTo(100)
        assertWithMessage("over 2 GiB")
            .that(DownloadMath.percent(5_000_000_000, 10_000_000_000)).isEqualTo(50)
    }

    @Test
    fun `no speed yet means no estimate`() {
        assertWithMessage("speed 0").that(DownloadMath.etaMillis(1_000, 0)).isEqualTo(-1)
        assertWithMessage("2 s left").that(DownloadMath.etaMillis(1_000, 500)).isEqualTo(2_000)
        assertWithMessage("overshoot").that(DownloadMath.etaMillis(-5, 100)).isEqualTo(0)
        assertWithMessage("3 GB at 1 B/s")
            .that(DownloadMath.etaMillis(3_000_000_000, 1)).isEqualTo(3_000_000_000_000)
    }

    @Test
    fun `long estimates split into hours without wrapping negative`() {
        assertWithMessage("1 h 1 min 1 s")
            .that(DownloadMath.etaParts(3_661_000)).isEqualTo(Triple(1L, 1L, 1L))
        assertWithMessage("past Int seconds")
            .that(DownloadMath.etaParts(3_000_000_000_000)).isEqualTo(Triple(833_333L, 20L, 0L))
    }
}

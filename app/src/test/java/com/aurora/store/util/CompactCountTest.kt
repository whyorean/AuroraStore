/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CompactCountTest {

    @Test
    fun tiersReadAsCountsNotSizes() {
        assertThat(CommonUtil.addDiPrefix(1_000_000_000L)).isEqualTo("1B")
        assertThat(CommonUtil.addDiPrefix(10_000_000_000L)).isEqualTo("10B")
        assertThat(CommonUtil.addDiPrefix(500_000_000L)).isEqualTo("500M")
        assertThat(CommonUtil.addDiPrefix(100_000L)).isEqualTo("100K")
        assertThat(CommonUtil.addDiPrefix(5_000L)).isEqualTo("5K")
        assertThat(CommonUtil.addDiPrefix(500L)).isEqualTo("500")
    }

    @Test
    fun theLowestTierIsShown() {
        assertThat(CommonUtil.addDiPrefix(1L)).isEqualTo("1")
    }

    @Test
    fun billionsIsTheLargestSuffix() {
        assertThat(CommonUtil.addDiPrefix(1_000_000_000_000L)).isEqualTo("1000B")
        assertThat(CommonUtil.addDiPrefix(25_000_000_000_000L)).isEqualTo("25000B")
    }

    @Test
    fun anUnknownCountIsNotShown() {
        assertThat(CommonUtil.addDiPrefix(0L)).isNull()
        assertThat(CommonUtil.addDiPrefix(-1L)).isNull()
    }
}

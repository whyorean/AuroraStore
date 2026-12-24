/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PinnedTest {

    private var setting = "Pixel 5a"
    private var reads = 0
    private val applied = Pinned {
        reads++
        setting
    }

    @Test
    fun readOnFirstUse() {
        assertThat(reads).isEqualTo(0)
        assertThat(applied.current).isEqualTo("Pixel 5a")
        assertThat(reads).isEqualTo(1)
    }

    @Test
    fun aChangedSettingWaitsUntilApplied() {
        assertThat(applied.current).isEqualTo("Pixel 5a")
        setting = "Galaxy S24"
        assertThat(applied.current).isEqualTo("Pixel 5a")
        assertThat(reads).isEqualTo(1)
    }

    @Test
    fun refreshAppliesTheChange() {
        assertThat(applied.current).isEqualTo("Pixel 5a")
        setting = "Galaxy S24"
        applied.refresh()
        assertThat(applied.current).isEqualTo("Galaxy S24")
    }

    @Test
    fun refreshBeforeFirstUseReadsOnce() {
        applied.refresh()
        assertThat(applied.current).isEqualTo("Pixel 5a")
        assertThat(reads).isEqualTo(1)
    }
}

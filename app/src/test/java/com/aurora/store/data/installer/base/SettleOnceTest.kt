/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer.base

import com.google.common.truth.Truth.assertThat
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import org.junit.Test

class SettleOnceTest {

    @Test
    fun onlyTheFirstSettlementRuns() {
        val wait = SettleOnce()
        val ran = mutableListOf<String>()

        assertThat(wait.settle { ran += "result" }).isTrue()
        assertThat(wait.settle { ran += "disconnected" }).isFalse()

        assertThat(ran).containsExactly("result")
    }

    @Test
    fun theWaitEndsWhenAnotherThreadSettles() {
        val wait = SettleOnce()

        thread { wait.settle() }

        assertThat(wait.await(5, TimeUnit.SECONDS)).isTrue()
    }

    @Test
    fun theWaitTimesOutAndThenOnlyTheTimeoutCounts() {
        val wait = SettleOnce()
        val ran = mutableListOf<String>()

        assertThat(wait.await(10, TimeUnit.MILLISECONDS)).isFalse()
        assertThat(wait.settle { ran += "timeout" }).isTrue()
        assertThat(wait.settle { ran += "disconnected" }).isFalse()

        assertThat(ran).containsExactly("timeout")
    }

    @Test
    fun aFailingSettlementStillEndsTheWait() {
        val wait = SettleOnce()

        runCatching { wait.settle { error("boom") } }

        assertThat(wait.await(0, TimeUnit.MILLISECONDS)).isTrue()
    }
}

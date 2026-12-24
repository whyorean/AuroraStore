/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import com.aurora.store.data.model.NetworkStatus
import com.aurora.store.data.model.NetworkStatus.AVAILABLE
import com.aurora.store.data.model.NetworkStatus.UNAVAILABLE
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

class OfflineGraceTest {

    private val grace = 1_500L

    /** Sends each status at its time (ms) and returns what a screen would see. */
    private fun collect(vararg events: Pair<Long, NetworkStatus>): List<NetworkStatus> {
        var result = emptyList<NetworkStatus>()
        runTest {
            val source = MutableSharedFlow<NetworkStatus>()
            val out = mutableListOf<NetworkStatus>()
            val job = launch { source.withOfflineGrace(grace).toList(out) }
            runCurrent()
            var now = 0L
            events.forEach { (at, status) ->
                advanceTimeBy(at - now)
                runCurrent()
                now = at
                source.emit(status)
                runCurrent()
            }
            advanceTimeBy(10_000L)
            runCurrent()
            job.cancel()
            result = out.toList()
        }
        return result
    }

    @Test
    fun `a start without a network is reported at once`() {
        var first: NetworkStatus? = null
        runTest {
            val source = MutableSharedFlow<NetworkStatus>()
            val out = mutableListOf<NetworkStatus>()
            val job = launch { source.withOfflineGrace(grace).toList(out) }
            runCurrent()
            source.emit(UNAVAILABLE)
            runCurrent()
            first = out.firstOrNull()
            job.cancel()
        }
        assertThat(first).isEqualTo(UNAVAILABLE)
    }

    @Test
    fun `a short drop, like a network handover, is not reported`() {
        assertThat(collect(0L to AVAILABLE, 1_000L to UNAVAILABLE, 1_800L to AVAILABLE))
            .containsExactly(AVAILABLE)
    }

    @Test
    fun `a drop that lasts past the grace is reported`() {
        assertThat(collect(0L to AVAILABLE, 1_000L to UNAVAILABLE))
            .containsExactly(AVAILABLE, UNAVAILABLE)
            .inOrder()
    }

    @Test
    fun `coming back online is reported at once`() {
        var seenAfterReconnect: List<NetworkStatus> = emptyList()
        runTest {
            val source = MutableSharedFlow<NetworkStatus>()
            val out = mutableListOf<NetworkStatus>()
            val job = launch { source.withOfflineGrace(grace).toList(out) }
            runCurrent()
            source.emit(UNAVAILABLE)
            runCurrent()
            source.emit(AVAILABLE)
            runCurrent()
            seenAfterReconnect = out.toList()
            job.cancel()
        }
        assertThat(seenAfterReconnect).containsExactly(UNAVAILABLE, AVAILABLE).inOrder()
    }
}

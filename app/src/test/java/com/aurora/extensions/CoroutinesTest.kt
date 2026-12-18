/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.extensions

import com.google.common.truth.Truth.assertThat
import java.net.UnknownHostException
import kotlin.coroutines.cancellation.CancellationException
import org.junit.Assert.assertThrows
import org.junit.Test

class CoroutinesTest {

    @Test
    fun returnsValue() {
        assertThat(runCatchingCancellable { 42 }.getOrNull()).isEqualTo(42)
    }

    @Test
    fun capturesNetworkFailure() {
        val result = runCatchingCancellable<Int> { throw UnknownHostException("play.google.com") }
        assertThat(result.exceptionOrNull()).isInstanceOf(UnknownHostException::class.java)
    }

    @Test
    fun rethrowsCancellation() {
        assertThrows(CancellationException::class.java) {
            runCatchingCancellable<Int> { throw CancellationException("cancelled") }
        }
    }
}

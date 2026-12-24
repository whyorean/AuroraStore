/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Test

class LatestRequestTest {

    @Test
    fun anOlderAnswerThatArrivesLastIsDropped() = runBlocking<Unit> {
        val first = CompletableDeferred<String>()
        val second = CompletableDeferred<String>()
        val delivered = mutableListOf<String>()
        val latest = LatestRequest(this)

        latest.launch({ first.await() }) { delivered += it.getOrThrow() }
        yield() // the first request is now waiting for its answer
        latest.launch({ second.await() }) { delivered += it.getOrThrow() }
        second.complete("aurora")
        yield()
        first.complete("a")
        yield()

        assertThat(delivered).containsExactly("aurora")
    }

    @Test
    fun aFailureIsDeliveredAsAFailure() = runBlocking {
        var result: Result<String>? = null
        val latest = LatestRequest(this)

        latest.launch({ error("offline") }) { result = it }
        yield()

        assertThat(result?.exceptionOrNull()?.message).isEqualTo("offline")
    }
}

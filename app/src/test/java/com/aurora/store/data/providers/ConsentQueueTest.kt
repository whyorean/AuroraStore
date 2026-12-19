/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Test

class ConsentQueueTest {

    @Test
    fun aRequestWaitsUntilItsScreenCloses() = runBlocking {
        val queue = ConsentQueue<String>()
        val waiting = launch(start = CoroutineStart.UNDISPATCHED) { queue.await("consent") }

        assertThat(queue.pending.value?.content).isEqualTo("consent")
        assertThat(waiting.isActive).isTrue()

        queue.closed()
        waiting.join()
        assertThat(queue.pending.value).isNull()
    }

    @Test
    fun aScreenThatCannotOpenFailsTheRequest() = runBlocking {
        val queue = ConsentQueue<String>()
        val waiting = async(start = CoroutineStart.UNDISPATCHED) {
            runCatching { queue.await("consent") }
        }

        queue.failed(SecurityException("not exported"))
        assertThat(waiting.await().exceptionOrNull()).isInstanceOf(SecurityException::class.java)
        assertThat(queue.pending.value).isNull()
    }

    @Test
    fun aRecreatedActivityDoesNotShowItAgain() = runBlocking {
        val queue = ConsentQueue<String>()
        val waiting = launch(start = CoroutineStart.UNDISPATCHED) { queue.await("consent") }
        val request = queue.pending.value!!

        assertThat(request.claim()).isTrue()
        assertThat(request.claim()).isFalse()

        queue.closed()
        waiting.join()
    }

    @Test
    fun requestsAreShownOneAtATime() = runBlocking {
        val queue = ConsentQueue<String>()
        val first = launch(start = CoroutineStart.UNDISPATCHED) { queue.await("first") }
        val second = launch(start = CoroutineStart.UNDISPATCHED) { queue.await("second") }

        assertThat(queue.pending.value?.content).isEqualTo("first")
        queue.closed()
        first.join()
        yield()

        assertThat(queue.pending.value?.content).isEqualTo("second")
        queue.closed()
        second.join()
        assertThat(queue.pending.value).isNull()
    }

    @Test
    fun aCancelledRequestIsWithdrawn() = runBlocking {
        val queue = ConsentQueue<String>()
        val waiting = launch(start = CoroutineStart.UNDISPATCHED) { queue.await("consent") }

        waiting.cancel()
        waiting.join()
        assertThat(queue.pending.value).isNull()
    }
}

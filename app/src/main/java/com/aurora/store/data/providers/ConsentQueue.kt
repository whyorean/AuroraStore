/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Consent screens a token request waits on, shown by whichever activity is up. The
 * request outlives a rotation, so the activity registers its launcher again on every
 * create: one registered for the request alone never gets its result after a recreate.
 */
internal class ConsentQueue<T : Any> {

    class Request<T : Any>(val content: T) {
        internal val done = CompletableDeferred<Unit>()
        private val shown = AtomicBoolean(false)

        /** True the first time only: a recreated activity must not show it again. */
        fun claim(): Boolean = shown.compareAndSet(false, true)
    }

    private val lock = Mutex()
    private val _pending = MutableStateFlow<Request<T>?>(null)

    val pending: StateFlow<Request<T>?> = _pending.asStateFlow()

    suspend fun await(content: T) = lock.withLock {
        val request = Request(content)
        _pending.value = request
        try {
            request.done.await()
        } finally {
            _pending.compareAndSet(request, null)
        }
    }

    fun closed() {
        _pending.value?.done?.complete(Unit)
    }

    fun failed(exception: Throwable) {
        _pending.value?.done?.completeExceptionally(exception)
    }
}

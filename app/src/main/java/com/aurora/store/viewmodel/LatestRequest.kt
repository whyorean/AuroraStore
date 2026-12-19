/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel

import com.aurora.extensions.runCatchingCancellable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/**
 * Runs one request at a time in [scope]: starting another cancels the one before, which
 * never delivers. Call [launch] from [scope]'s thread (main in a view model), so
 * cancelling and delivering cannot interleave.
 */
internal class LatestRequest(private val scope: CoroutineScope) {

    private var job: Job? = null

    fun <T> launch(fetch: suspend () -> T, deliver: (Result<T>) -> Unit) {
        job?.cancel()
        job = scope.launch {
            val result = runCatchingCancellable { fetch() }
            // A blocking fetch can still return after it was cancelled
            ensureActive()
            deliver(result)
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
    }
}

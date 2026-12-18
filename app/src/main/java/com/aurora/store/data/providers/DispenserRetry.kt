/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import com.aurora.extensions.runCatchingCancellable
import kotlinx.coroutines.delay
import okhttp3.Response

private const val DISPENSER_ATTEMPTS = 3
private const val DISPENSER_RETRY_DELAY_MS = 2000L

/** Retries server errors and failed connections, on the next of the [urls] when there is one. */
internal suspend fun requestFromDispensers(
    urls: List<String>,
    retryDelayMs: Long = DISPENSER_RETRY_DELAY_MS,
    post: (url: String) -> Response
): Response {
    require(urls.isNotEmpty()) { "No token dispenser is configured" }

    repeat(DISPENSER_ATTEMPTS) { attempt ->
        val isLast = attempt == DISPENSER_ATTEMPTS - 1
        val result = runCatchingCancellable { post(urls[attempt % urls.size]) }

        val response = result.getOrNull()
        if (response != null) {
            if (isLast || response.code < 500) return response
            response.close()
        } else if (isLast) {
            throw result.exceptionOrNull()!!
        }

        // A malformed URL will not get better by waiting, move straight on to the next one
        if (result.exceptionOrNull() !is IllegalArgumentException) {
            delay(retryDelayMs * (attempt + 1))
        }
    }
    error("unreachable")
}

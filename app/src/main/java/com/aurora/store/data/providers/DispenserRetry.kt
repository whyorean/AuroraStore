/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import kotlinx.coroutines.delay
import okhttp3.Response

private const val DISPENSER_ATTEMPTS = 3
private const val DISPENSER_RETRY_DELAY_MS = 2000L

/** Retries server errors, on the next of the [urls] when there is one. */
internal suspend fun requestFromDispensers(
    urls: List<String>,
    retryDelayMs: Long = DISPENSER_RETRY_DELAY_MS,
    post: (url: String) -> Response
): Response {
    require(urls.isNotEmpty()) { "No token dispenser is configured" }

    repeat(DISPENSER_ATTEMPTS - 1) { attempt ->
        val response = post(urls[attempt % urls.size])
        if (response.code < 500) return response
        response.close()
        delay(retryDelayMs * (attempt + 1))
    }
    return post(urls[(DISPENSER_ATTEMPTS - 1) % urls.size])
}

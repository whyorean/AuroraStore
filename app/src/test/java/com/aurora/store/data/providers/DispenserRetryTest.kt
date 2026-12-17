/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.Test

class DispenserRetryTest {

    private val posted = mutableListOf<String>()

    private fun request(urls: List<String>, vararg codes: Int): Int = runBlocking {
        requestFromDispensers(urls, retryDelayMs = 0) { url ->
            posted += url
            Response.Builder()
                .request(Request.Builder().url(url).build())
                .protocol(Protocol.HTTP_1_1)
                .code(codes[posted.size - 1])
                .message("")
                .build()
        }.use { it.code }
    }

    @Test
    fun retriesAServerError() {
        assertThat(request(listOf(FIRST), 500, 200)).isEqualTo(200)
        assertThat(posted).containsExactly(FIRST, FIRST)
    }

    @Test
    fun movesOnToTheNextDispenser() {
        assertThat(request(listOf(FIRST, SECOND), 502, 200)).isEqualTo(200)
        assertThat(posted).containsExactly(FIRST, SECOND).inOrder()
    }

    @Test
    fun reportsTheLastErrorOnceAttemptsRunOut() {
        assertThat(request(listOf(FIRST), 500, 502, 503)).isEqualTo(503)
        assertThat(posted).hasSize(3)
    }

    @Test
    fun doesNotRetryARefusal() {
        assertThat(request(listOf(FIRST), 429)).isEqualTo(429)
        assertThat(posted).hasSize(1)
    }

    private companion object {
        const val FIRST = "https://first.example/api/auth"
        const val SECOND = "https://second.example/api/auth"
    }
}

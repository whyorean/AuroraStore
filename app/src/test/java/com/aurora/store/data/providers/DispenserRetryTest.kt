/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import com.google.common.truth.Truth.assertThat
import java.io.IOException
import kotlinx.coroutines.runBlocking
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.Assert.assertThrows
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

    private fun response(url: String, code: Int) = Response.Builder()
        .request(Request.Builder().url(url).build())
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message("")
        .build()

    @Test
    fun movesOnAfterAnIoFailure() = runBlocking {
        val result = requestFromDispensers(listOf(FIRST, SECOND), retryDelayMs = 0) { url ->
            posted += url
            if (url == FIRST) throw IOException("refused") else response(url, 200)
        }
        assertThat(result.code).isEqualTo(200)
        assertThat(posted).containsExactly(FIRST, SECOND).inOrder()
    }

    @Test
    fun movesOnAfterAnInvalidUrl() = runBlocking {
        val result = requestFromDispensers(listOf("not a url", SECOND), retryDelayMs = 0) { url ->
            posted += url
            if (url == SECOND) response(url, 200) else throw IllegalArgumentException("bad url")
        }
        assertThat(result.code).isEqualTo(200)
        assertThat(posted).containsExactly("not a url", SECOND).inOrder()
    }

    @Test
    fun throwsTheLastFailureWhenEveryAttemptFails() {
        val failure = assertThrows(IOException::class.java) {
            runBlocking {
                requestFromDispensers(listOf(FIRST, SECOND), retryDelayMs = 0) { url ->
                    posted += url
                    throw IOException("down $url")
                }
            }
        }
        assertThat(posted).hasSize(3)
        assertThat(failure).hasMessageThat().isEqualTo("down $FIRST")
    }

    private companion object {
        const val FIRST = "https://first.example/api/auth"
        const val SECOND = "https://second.example/api/auth"
    }
}

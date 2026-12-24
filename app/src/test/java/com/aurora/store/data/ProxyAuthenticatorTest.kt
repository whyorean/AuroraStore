/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data

import com.aurora.store.data.network.proxyAuthenticator
import com.google.common.truth.Truth.assertThat
import okhttp3.Credentials
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.Test

class ProxyAuthenticatorTest {

    private fun challenge(request: Request) = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(407)
        .message("Proxy Authentication Required")
        .build()

    @Test
    fun answersAProxyChallengeWithTheCredentials() {
        val retry = proxyAuthenticator("me", "secret")
            .authenticate(null, challenge(Request.Builder().url("https://example.com").build()))

        assertThat(retry?.header("Proxy-Authorization"))
            .isEqualTo(Credentials.basic("me", "secret"))
    }

    @Test
    fun givesUpWhenTheCredentialsWereAlreadyRejected() {
        val sent = Request.Builder().url("https://example.com")
            .header("Proxy-Authorization", Credentials.basic("me", "wrong"))
            .build()

        assertThat(proxyAuthenticator("me", "wrong").authenticate(null, challenge(sent))).isNull()
    }
}

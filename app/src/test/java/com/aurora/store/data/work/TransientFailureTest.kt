/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.work

import com.aurora.gplayapi.PlayException
import com.google.common.truth.Truth.assertThat
import java.io.EOFException
import java.io.IOException
import java.net.ProtocolException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.CertificateException
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import org.junit.Test

class TransientFailureTest {

    @Test
    fun networkLossIsTransient() {
        assertThat(isTransientFailure(SocketException())).isTrue()
        assertThat(isTransientFailure(SocketTimeoutException())).isTrue()
        assertThat(isTransientFailure(UnknownHostException())).isTrue()
    }

    @Test
    fun brokenStreamsAreTransient() {
        assertThat(isTransientFailure(ProtocolException("unexpected end of stream"))).isTrue()
        assertThat(isTransientFailure(EOFException())).isTrue()
        assertThat(isTransientFailure(SSLException("connection reset"))).isTrue()
    }

    @Test
    fun rateLimitsAndServerErrorsAreTransient() {
        assertThat(isTransientFailure(PlayException.RateLimited())).isTrue()
        assertThat(isTransientFailure(PlayException.ServerError())).isTrue()
    }

    @Test
    fun cdnStatusesThatMayClearAreTransient() {
        assertThat(isTransientFailure(TransientHttpException(408))).isTrue()
        assertThat(isTransientFailure(TransientHttpException(429))).isTrue()
        assertThat(isTransientFailure(TransientHttpException(503))).isTrue()
    }

    @Test
    fun aWrappedCauseIsFound() {
        assertThat(isTransientFailure(Exception("download failed", SocketTimeoutException())))
            .isTrue()
    }

    @Test
    fun certificateProblemsAreNotTransient() {
        assertThat(isTransientFailure(SSLPeerUnverifiedException("pin mismatch"))).isFalse()
        assertThat(
            isTransientFailure(
                SSLHandshakeException("bad").apply {
                    initCause(CertificateException())
                }
            )
        )
            .isFalse()
    }

    @Test
    fun everythingElseIsNot() {
        assertThat(isTransientFailure(null)).isFalse()
        assertThat(isTransientFailure(IOException("No space left on device"))).isFalse()
        assertThat(isTransientFailure(IllegalStateException())).isFalse()
        assertThat(isTransientFailure(PlayException.Unauthorized(401))).isFalse()
    }
}

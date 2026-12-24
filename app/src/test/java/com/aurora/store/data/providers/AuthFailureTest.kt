/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import com.aurora.gplayapi.PlayException
import com.aurora.store.R
import com.google.common.truth.Truth.assertThat
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.serialization.SerializationException
import org.junit.Test

class AuthFailureTest {

    private val fallback = R.string.failed_to_generate_session

    @Test
    fun offlineReadsAsNoNetwork() {
        assertThat(authFailureRes(UnknownHostException("play.googleapis.com"), fallback))
            .isEqualTo(R.string.title_no_network)
        assertThat(authFailureRes(ConnectException("failed to connect to /10.0.0.1"), fallback))
            .isEqualTo(R.string.title_no_network)
    }

    @Test
    fun otherTransportErrorsReadAsUnreachable() {
        assertThat(authFailureRes(SocketTimeoutException("timeout"), fallback))
            .isEqualTo(R.string.server_unreachable)
        assertThat(authFailureRes(IOException("unexpected end of stream"), fallback))
            .isEqualTo(R.string.server_unreachable)
    }

    @Test
    fun playRefusalsAreNamedNotBadRequest() {
        assertThat(authFailureRes(PlayException.RateLimited(), fallback))
            .isEqualTo(R.string.login_rate_limited)
        assertThat(authFailureRes(PlayException.ServerError(503), fallback))
            .isEqualTo(R.string.server_unreachable)
    }

    @Test
    fun aNewSessionPlayRefusesSaysPlayRejectedIt() {
        assertThat(authFailureRes(SessionRejectedException(), fallback))
            .isEqualTo(R.string.session_rejected)
    }

    @Test
    fun aDispenserRefusalKeepsItsOwnWording() {
        assertThat(authFailureRes(DispenserException("You are rate limited"), fallback)).isNull()
    }

    @Test
    fun anythingElseGetsTheFallbackNotItsMessage() {
        assertThat(
            authFailureRes(
                SerializationException("Unexpected JSON token {\"auth\":\"ya29"),
                fallback
            )
        )
            .isEqualTo(fallback)
        assertThat(authFailureRes(IllegalStateException(), fallback)).isEqualTo(fallback)
    }

    @Test
    fun anotherDispenserMightHelpWhenOneRefusedOrBrokeOff() {
        assertThat(isDispenserProblem(DispenserException("No dispensers available"))).isTrue()
        assertThat(isDispenserProblem(PlayException.RateLimited())).isTrue()
        assertThat(isDispenserProblem(SocketTimeoutException("timeout"))).isTrue()
        assertThat(isDispenserProblem(IOException("unexpected end of stream"))).isTrue()
    }

    @Test
    fun noNetworkOrAnUnknownFailureIsNotADispenserProblem() {
        assertThat(isDispenserProblem(UnknownHostException("auroraoss.com"))).isFalse()
        assertThat(isDispenserProblem(ConnectException("failed to connect"))).isFalse()
        assertThat(isDispenserProblem(IllegalStateException())).isFalse()
    }
}

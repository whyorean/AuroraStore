/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.work

import androidx.work.ListenableWorker.Result
import com.aurora.gplayapi.PlayException
import com.aurora.store.data.providers.DispenserException
import com.google.common.truth.Truth.assertThat
import java.net.SocketTimeoutException
import org.junit.Test

class UpdateAuthRetryTest {

    @Test
    fun networkAndServerFailuresMayBeRetried() {
        assertThat(AuthOutcome.of(SocketTimeoutException())).isEqualTo(AuthOutcome.RETRY)
        assertThat(AuthOutcome.of(PlayException.ServerError())).isEqualTo(AuthOutcome.RETRY)
    }

    @Test
    fun refusalsWaitForTheNextRun() {
        assertThat(AuthOutcome.of(PlayException.Unauthorized(401))).isEqualTo(AuthOutcome.FAILED)
        assertThat(AuthOutcome.of(DispenserException("refused"))).isEqualTo(AuthOutcome.FAILED)
        assertThat(AuthOutcome.of(IllegalStateException())).isEqualTo(AuthOutcome.FAILED)
    }

    @Test
    fun aValidSessionGoesOn() {
        assertThat(authFailureResult(AuthOutcome.VALID, runAttemptCount = 0)).isNull()
    }

    @Test
    fun aPermanentFailureDoesNotRetry() {
        assertThat(authFailureResult(AuthOutcome.FAILED, runAttemptCount = 0))
            .isEqualTo(Result.failure())
    }

    @Test
    fun aTransientFailureRetriesAFewTimesOnly() {
        assertThat(authFailureResult(AuthOutcome.RETRY, runAttemptCount = 0))
            .isEqualTo(Result.retry())
        assertThat(authFailureResult(AuthOutcome.RETRY, runAttemptCount = MAX_AUTH_RETRIES - 1))
            .isEqualTo(Result.retry())
        assertThat(authFailureResult(AuthOutcome.RETRY, runAttemptCount = MAX_AUTH_RETRIES))
            .isEqualTo(Result.failure())
    }
}

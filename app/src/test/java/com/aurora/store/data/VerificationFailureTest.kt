/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data

import com.aurora.store.data.work.isCorruption
import com.google.common.truth.Truth.assertThat
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import org.junit.Test

class VerificationFailureTest {

    @Test
    fun aStopDuringVerificationIsNotCorruption() {
        assertThat(isCorruption(CancellationException("stopped"))).isFalse()
    }

    @Test
    fun otherFailuresStillCountAsCorruption() {
        assertThat(isCorruption(IllegalArgumentException("hash mismatch"))).isTrue()
        assertThat(isCorruption(IOException("unreadable"))).isTrue()
    }
}

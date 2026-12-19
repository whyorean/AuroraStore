/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose

import com.aurora.store.compose.composable.isNetworkError
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorPlaceholderTest {

    @Test
    fun anUnreachableServerIsANetworkError() {
        assertTrue(UnknownHostException("play.googleapis.com").isNetworkError())
    }

    @Test
    fun aWrappedTimeoutIsStillANetworkError() {
        assertTrue(IllegalStateException("load failed", SocketTimeoutException()).isNetworkError())
    }

    @Test
    fun otherFailuresAreNot() {
        assertFalse(IllegalStateException("bad response").isNetworkError())
        assertFalse((null as Throwable?).isNetworkError())
    }

    @Test
    fun aCauseCycleEnds() {
        val first = IllegalStateException("first")
        val second = IllegalStateException("second", first)
        first.initCause(second)
        assertFalse(first.isNetworkError())
    }
}

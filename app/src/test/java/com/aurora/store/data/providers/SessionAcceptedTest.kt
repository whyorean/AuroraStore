/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import com.aurora.gplayapi.device.DeviceRegistry
import com.aurora.gplayapi.net.HttpEngine
import com.aurora.gplayapi.net.HttpResponse
import com.aurora.gplayapi.session.AuthenticatedSession
import com.aurora.gplayapi.session.SessionFactory
import com.google.common.truth.Truth.assertThat
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SessionAcceptedTest {

    private val session = AuthenticatedSession(
        email = "user@example.com",
        authToken = "token",
        device = DeviceRegistry.available().first(),
        locale = Locale.US,
        gsfId = "1234",
        deviceConfigToken = "config",
        checkinConsistencyToken = "checkin"
    )

    @Test
    fun aNewSessionPlayRefusesIsNotKept() = runTest {
        val play = SessionFactory(HttpEngine { HttpResponse(401, ByteArray(0)) })

        val result = runCatching { play.accepted(session) }

        assertThat(result.exceptionOrNull()).isInstanceOf(SessionRejectedException::class.java)
    }

    @Test
    fun playBeingUnreachableIsNotARefusal() = runTest {
        val play = SessionFactory(HttpEngine { throw IOException("unexpected end of stream") })

        val result = runCatching { play.accepted(session) }

        assertThat(result.exceptionOrNull()).isInstanceOf(IOException::class.java)
    }
}

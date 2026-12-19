/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.room.update

import com.aurora.gplayapi.PlayException
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import java.io.IOException
import org.junit.Test

class UpdateRefusalTest {

    @Test
    fun playsRefusalsOfAVersionAreKept() {
        val cases = mapOf(
            PlayException.AppNotPurchased(3) to UpdateRefusal.Reason.NOT_AVAILABLE_TO_ACCOUNT,
            PlayException.AppNotPurchased(403) to UpdateRefusal.Reason.NOT_AVAILABLE_TO_ACCOUNT,
            PlayException.AppNotSupported(2) to UpdateRefusal.Reason.NOT_IN_COUNTRY,
            PlayException.AppNotSupported(9) to UpdateRefusal.Reason.INCOMPATIBLE,
            PlayException.AppRemoved(7) to UpdateRefusal.Reason.REMOVED,
            PlayException.RequiresAccount("Download") to UpdateRefusal.Reason.NEEDS_ACCOUNT
        )
        cases.forEach { (exception, reason) ->
            assertWithMessage("$exception").that(UpdateRefusal.reasonOf(exception))
                .isEqualTo(reason)
        }
    }

    @Test
    fun transientFailuresAreNotRefusals() {
        listOf(
            PlayException.RateLimited(),
            PlayException.ServerError(),
            PlayException.Unauthorized(401),
            PlayException.Unknown(418),
            PlayException.NoFilesAvailable(-1),
            IOException("reset")
        ).forEach {
            assertWithMessage("$it").that(UpdateRefusal.reasonOf(it)).isNull()
        }
    }

    @Test
    fun storedEntriesRoundTripAndBadOnesAreDropped() {
        val refusal = UpdateRefusal("com.example.app", 42L, UpdateRefusal.Reason.INCOMPATIBLE)
        assertThat(UpdateRefusal.decode(refusal.encode())).isEqualTo(refusal)
        listOf("", "x", "com.example/notanumber/INCOMPATIBLE", "com.example/1/NO_SUCH_REASON")
            .forEach { assertWithMessage(it).that(UpdateRefusal.decode(it)).isNull() }
    }

    @Test
    fun onlyTheRefusedVersionIsSkipped() {
        val refusals = listOf(UpdateRefusal("a.b", 10L, UpdateRefusal.Reason.NOT_IN_COUNTRY))
            .associateBy { it.packageName }
        assertThat(UpdateRefusal.refusalFor("a.b", 10L, refusals)?.reason)
            .isEqualTo(UpdateRefusal.Reason.NOT_IN_COUNTRY)
        assertWithMessage("a newer version is offered again")
            .that(UpdateRefusal.refusalFor("a.b", 11L, refusals)).isNull()
        assertThat(UpdateRefusal.refusalFor("c.d", 10L, refusals)).isNull()
    }
}

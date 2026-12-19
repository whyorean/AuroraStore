/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer

import com.aurora.store.data.model.SessionInfo
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SessionSetTest {

    private val lib = SessionInfo(1, "com.example.lib", 3, mainPackageName = "com.example.app")
    private val app = SessionInfo(2, "com.example.app", 7, "Example")

    @Test
    fun anInstalledLibraryIsFollowedByItsApp() {
        val set = linkedSetOf(lib, app)

        val settled = set.settle(lib.sessionId, success = true)!!

        assertThat(settled.next).isEqualTo(app)
        assertThat(settled.abandoned).isEmpty()
        assertThat(set).containsExactly(app)
    }

    @Test
    fun aFailedLibraryAbandonsItsApp() {
        val set = linkedSetOf(lib, app)

        val settled = set.settle(lib.sessionId, success = false)!!

        assertThat(settled.next).isNull()
        assertThat(settled.abandoned).containsExactly(app)
        assertThat(set).isEmpty()
    }

    @Test
    fun theAppFinishingEndsTheSet() {
        val set = linkedSetOf(app)

        assertThat(set.settle(app.sessionId, success = true)).isEqualTo(Settled(null, emptyList()))
        assertThat(set).isEmpty()
    }

    @Test
    fun aSessionNotInTheSetChangesNothing() {
        val set = linkedSetOf(lib, app)

        assertThat(set.settle(99, success = false)).isNull()
        assertThat(set).containsExactly(lib, app).inOrder()
    }
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StaleSessionsTest {

    @Test
    fun aSessionNeverCommittedIsAbandoned() {
        assertThat(staleSessionIds(listOf(SessionState(1, isCommitted = false))))
            .containsExactly(1)
    }

    @Test
    fun aCommittedSessionIsKept() {
        assertThat(staleSessionIds(listOf(SessionState(2, isCommitted = true)))).isEmpty()
    }

    @Test
    fun aSessionThatCannotBeToldIsKept() {
        assertThat(staleSessionIds(listOf(SessionState(3, isCommitted = null)))).isEmpty()
    }

    @Test
    fun onlyTheStaleOnesOfAMixAreAbandoned() {
        val sessions = listOf(
            SessionState(1, isCommitted = true),
            SessionState(2, isCommitted = false),
            SessionState(3, isCommitted = true),
            SessionState(4, isCommitted = false)
        )
        assertThat(staleSessionIds(sessions)).containsExactly(2, 4).inOrder()
    }
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RepeatInstallTest {

    @Test
    fun aSessionWaitingOnTheUserGetsItsConfirmationShownAgain() {
        assertThat(repeatInstallAction(headCommitted = true, awaitsConfirmation = true))
            .isEqualTo(RepeatInstallAction.SHOW_CONFIRMATION)
    }

    @Test
    fun aSessionAlreadyInstallingIsLeftAlone() {
        assertThat(repeatInstallAction(headCommitted = true, awaitsConfirmation = false))
            .isEqualTo(RepeatInstallAction.NOTHING)
    }

    @Test
    fun aSessionNotCommittedYetIsCommitted() {
        assertThat(repeatInstallAction(headCommitted = false, awaitsConfirmation = false))
            .isEqualTo(RepeatInstallAction.COMMIT)
    }
}

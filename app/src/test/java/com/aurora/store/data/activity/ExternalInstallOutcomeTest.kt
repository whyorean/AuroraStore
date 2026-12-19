/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.activity

import android.app.Activity
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ExternalInstallOutcomeTest {

    @Test
    fun theTargetVersionInstalledIsSuccessWhateverTheAnswer() {
        listOf(Activity.RESULT_OK, Activity.RESULT_CANCELED, Activity.RESULT_FIRST_USER).forEach {
            assertThat(externalInstallOutcome(it, installedVersion = 42, targetVersion = 42))
                .isEqualTo(ExternalInstallOutcome.INSTALLED)
        }
    }

    @Test
    fun aDeclinedPromptIsCancelled() {
        assertThat(externalInstallOutcome(Activity.RESULT_CANCELED, 41, 42))
            .isEqualTo(ExternalInstallOutcome.CANCELLED)
        assertThat(externalInstallOutcome(Activity.RESULT_CANCELED, null, 42))
            .isEqualTo(ExternalInstallOutcome.CANCELLED)
    }

    @Test
    fun aFailedInstallIsFailed() {
        assertThat(externalInstallOutcome(Activity.RESULT_FIRST_USER, 41, 42))
            .isEqualTo(ExternalInstallOutcome.FAILED)
    }

    @Test
    fun okWithoutTheNewVersionIsLeftToThePackageBroadcast() {
        assertThat(externalInstallOutcome(Activity.RESULT_OK, 41, 42))
            .isEqualTo(ExternalInstallOutcome.INSTALLED)
    }
}

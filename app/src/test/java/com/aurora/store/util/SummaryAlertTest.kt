/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import com.aurora.store.util.NotificationUtil.SummaryGroup
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SummaryAlertTest {

    @Test
    fun anInstallDoesNotRingTheFailureSummaryAgain() {
        assertThat(NotificationUtil.summaryAlerts(SummaryGroup.FAILED, SummaryGroup.INSTALLED))
            .isFalse()
    }

    @Test
    fun aNewFailureRingsTheFailureSummary() {
        assertThat(NotificationUtil.summaryAlerts(SummaryGroup.FAILED, SummaryGroup.FAILED))
            .isTrue()
    }

    @Test
    fun clearingANotificationRingsNothing() {
        SummaryGroup.entries.forEach { group ->
            assertThat(NotificationUtil.summaryAlerts(group, newChildIn = null)).isFalse()
        }
    }
}

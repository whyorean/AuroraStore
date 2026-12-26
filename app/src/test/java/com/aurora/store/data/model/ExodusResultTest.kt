/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.model

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class ExodusResultTest {

    @Test
    fun noReportIsNotAFailure() {
        assertWithMessage("404 from aurora-api")
            .that(ReportsResult.NotFound.hasNoReport).isTrue()
        assertWithMessage("an empty list of reports")
            .that(ReportsResult.Reports(emptyList(), emptyMap()).hasNoReport).isTrue()
    }

    @Test
    fun failuresAndReportsAreNotMissing() {
        assertWithMessage("a failed lookup")
            .that(ReportsResult.Failed.hasNoReport).isFalse()
        assertWithMessage("a report")
            .that(ReportsResult.Reports(listOf(Report(id = 1)), emptyMap()).hasNoReport)
            .isFalse()
    }
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.details.composable

import com.aurora.gplayapi.model.DataSafetyEntry
import com.aurora.gplayapi.model.DataSafetyEntryType
import com.aurora.gplayapi.model.DataSafetyEntryType.DATA_COLLECTED
import com.aurora.gplayapi.model.DataSafetyEntryType.DATA_SHARED
import com.aurora.gplayapi.model.DataSafetyEntryType.SECURITY_PRACTICES
import com.aurora.gplayapi.model.DataSafetyReport
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DataSafetySectionTest {

    private fun entry(
        type: DataSafetyEntryType,
        name: String = "",
        description: String = "",
        rows: List<String> = emptyList()
    ) = DataSafetyEntry(
        type = type,
        name = name,
        description = description,
        subEntries = rows.map { DataSafetyEntry(name = it, description = "") }
    )

    private fun report(vararg entries: DataSafetyEntry) =
        DataSafetyReport(packageName = "com.example", entries = entries.toList())

    @Test
    fun declaredDataTypesAreListed() {
        val report = report(
            entry(
                DATA_COLLECTED,
                "Data collected",
                "Data this app may collect",
                listOf("Location", "Messages")
            )
        )

        assertThat(report.sectionFor(DATA_COLLECTED))
            .isEqualTo(DataSafetySection.Listed(listOf("Location", "Messages")))
    }

    @Test
    fun aSectionPlayHeadsAsNoneIsDeclaredNone() {
        val report = report(
            entry(
                DATA_SHARED,
                "No data shared with third parties",
                "The developer says this app doesn't share user data with other companies"
            ),
            entry(
                DATA_COLLECTED,
                "No data collected",
                "The developer says this app doesn’t collect user data"
            )
        )

        assertThat(report.sectionFor(DATA_SHARED)).isEqualTo(DataSafetySection.DeclaredNone)
        assertThat(report.sectionFor(DATA_COLLECTED)).isEqualTo(DataSafetySection.DeclaredNone)
    }

    @Test
    fun aBlankSectionIsNotProvidedNotNone() {
        val report = report(entry(DATA_SHARED), entry(DATA_COLLECTED), entry(SECURITY_PRACTICES))

        assertThat(report.sectionFor(DATA_SHARED)).isEqualTo(DataSafetySection.NotProvided)
        assertThat(report.sectionFor(DATA_COLLECTED)).isEqualTo(DataSafetySection.NotProvided)
    }

    @Test
    fun aMissingSectionIsNotProvided() {
        assertThat(report().sectionFor(DATA_SHARED)).isEqualTo(DataSafetySection.NotProvided)
    }

    @Test
    fun blankRowNamesAreDropped() {
        val report = report(entry(DATA_COLLECTED, "Data collected", rows = listOf("", "Location")))

        assertThat(report.sectionFor(DATA_COLLECTED))
            .isEqualTo(DataSafetySection.Listed(listOf("Location")))
    }
}

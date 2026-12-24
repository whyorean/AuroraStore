/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.commons

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SortFilterSearchTest {

    private data class Meta(
        override val packageName: String,
        override val label: String,
        override val firstInstallTime: Long = 0L,
        override val lastUpdateTime: Long = 0L,
        override val sizeBytes: Long = 0L,
        override val isSystem: Boolean = false,
        override val installer: String? = null
    ) : InstalledAppMeta

    private val maps = Meta("org.example.maps", "Street Maps")
    private val notes = Meta("com.sample.notes", "Notes")
    private val apps = listOf(maps, notes)

    @Test
    fun aBlankQueryKeepsEverything() {
        assertThat(apps.applySearch("  ")).containsExactly(maps, notes).inOrder()
    }

    @Test
    fun matchesTheLabelIgnoringCase() {
        assertThat(apps.applySearch("street")).containsExactly(maps)
    }

    @Test
    fun matchesThePackageName() {
        assertThat(apps.applySearch("com.sample")).containsExactly(notes)
    }

    @Test
    fun surroundingSpacesAreIgnored() {
        assertThat(apps.applySearch(" notes ")).containsExactly(notes)
    }

    @Test
    fun sortingAloneIsNotFiltering() {
        val sorted = SortFilterState(sortBy = SortBy.SIZE, sortOrder = SortOrder.DESC)

        assertThat(sorted.isFiltering).isFalse()
        assertThat(SortFilterState().copy(installer = "x").isFiltering).isTrue()
        assertThat(
            SortFilterState(appTypes = setOf(AppType.USER, AppType.SYSTEM)).isFiltering
        ).isTrue()
    }
}

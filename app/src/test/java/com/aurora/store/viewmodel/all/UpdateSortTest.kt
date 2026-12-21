/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.all

import com.aurora.store.compose.ui.commons.SortOrder
import com.aurora.store.data.room.update.Update
import com.google.common.truth.Truth.assertThat
import java.util.Locale
import org.junit.Test

class UpdateSortTest {

    private fun update(
        name: String,
        packageName: String = "com.$name",
        updatedOn: String = "",
        newPermissions: List<String> = emptyList()
    ) = Update(
        packageName = packageName,
        versionCode = 2,
        versionName = "2",
        displayName = name,
        iconURL = "",
        changelog = "",
        id = 0,
        developerName = "",
        size = 0,
        updatedOn = updatedOn,
        hasValidCert = true,
        offerType = 0,
        fileList = emptyList(),
        sharedLibs = emptyList(),
        newPermissions = newPermissions
    )

    private fun List<Update>.names() = map { it.displayName }

    private fun List<Update>.sorted(
        sortBy: UpdateSortBy,
        order: SortOrder = SortOrder.ASC,
        newTrackers: Map<String, Int>? = emptyMap()
    ) = sortedFor(UpdateSort(sortBy, order), newTrackers, Locale.US)

    @Test
    fun namesSortWithoutRegardToCase() {
        val updates = listOf(update("beta"), update("Alpha"), update("gamma"))
        assertThat(updates.sorted(UpdateSortBy.NAME).names())
            .containsExactly("Alpha", "beta", "gamma").inOrder()
        assertThat(updates.sorted(UpdateSortBy.NAME, SortOrder.DESC).names())
            .containsExactly("gamma", "beta", "Alpha").inOrder()
    }

    @Test
    fun theNewestUpdateComesFirstDescendingAndAnUnreadableDateLast() {
        val updates = listOf(
            update("a", updatedOn = "Jan 3, 2026"),
            update("b", updatedOn = "soon"),
            update("c", updatedOn = "Aug 27, 2026")
        )
        assertThat(updates.sorted(UpdateSortBy.DATE_UPDATED, SortOrder.DESC).names())
            .containsExactly("c", "a", "b").inOrder()
    }

    @Test
    fun packageNamesSortAlphabetically() {
        val updates = listOf(update("x", "org.b"), update("y", "com.z"), update("z", "org.a"))
        assertThat(updates.sorted(UpdateSortBy.PACKAGE_NAME).names())
            .containsExactly("y", "z", "x").inOrder()
    }

    @Test
    fun relevanceListsUpdatesWithNothingNewFirstThenByName() {
        val permissions = update("a", newPermissions = listOf("android.permission.CAMERA"))
        val trackers = update("b")
        val updates = listOf(trackers, update("d"), permissions, update("c"))
        val found = mapOf(trackers.key to 2)
        assertThat(updates.sorted(UpdateSortBy.RELEVANCE, newTrackers = found).names())
            .containsExactly("c", "d", "a", "b").inOrder()
    }

    @Test
    fun relevanceKeepsNameOrderUntilTrackersAreKnown() {
        val updates = listOf(update("b"), update("a", newPermissions = listOf("x")), update("c"))
        assertThat(updates.sorted(UpdateSortBy.RELEVANCE, newTrackers = null).names())
            .containsExactly("a", "b", "c").inOrder()
    }

    @Test
    fun anUnknownSavedSortFallsBackToName() {
        assertThat(UpdateSort.of(sortBy = "SIZE", sortOrder = "")).isEqualTo(UpdateSort())
    }
}

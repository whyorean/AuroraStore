/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import com.aurora.store.data.providers.RecentSearchesProvider.Companion.decodeRecent
import com.aurora.store.data.providers.RecentSearchesProvider.Companion.withRecent
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import org.junit.Test

class RecentSearchesTest {

    @Test
    fun theNewestComesFirst() {
        assertThat(withRecent(listOf("maps", "notes"), "camera"))
            .containsExactly("camera", "maps", "notes").inOrder()
    }

    @Test
    fun aRepeatMovesToTheTopOnceWhateverItsCase() {
        assertThat(withRecent(listOf("maps", "Notes"), "notes"))
            .containsExactly("notes", "maps").inOrder()
    }

    @Test
    fun theOldestDropsOffPastTheLimit() {
        val full = List(RecentSearchesProvider.MAX_RECENT_SEARCHES) { "q$it" }

        val after = withRecent(full, "new")

        assertThat(after).hasSize(RecentSearchesProvider.MAX_RECENT_SEARCHES)
        assertThat(after.first()).isEqualTo("new")
        assertThat(after).doesNotContain(full.last())
    }

    @Test
    fun aBlankQueryIsNotKept() {
        assertThat(withRecent(listOf("maps"), "   ")).containsExactly("maps")
    }

    @Test
    fun spacesAroundAQueryAreTrimmed() {
        assertThat(withRecent(emptyList(), "  maps ")).containsExactly("maps")
    }

    @Test
    fun anUnreadableStoreReadsAsEmpty() {
        val json = Json
        assertThat(decodeRecent(json, null)).isEmpty()
        assertThat(decodeRecent(json, "not json")).isEmpty()
        assertThat(decodeRecent(json, """["maps","notes"]""")).containsExactly("maps", "notes")
    }
}

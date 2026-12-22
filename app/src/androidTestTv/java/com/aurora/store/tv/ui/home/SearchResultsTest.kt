/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.home

import androidx.compose.ui.test.onAllNodesWithText
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import com.aurora.gplayapi.model.App
import com.aurora.store.IsolatedTest
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchResultsTest : IsolatedTest() {

    @Test
    fun anAppPlayRepeatsAcrossPagesStillShows() {
        val vlc = App(packageName = "org.videolan.vlc", displayName = "VLC")
        val kodi = App(packageName = "org.xbmc.kodi", displayName = "Kodi")
        setContent {
            SearchResults(
                results = flowOf(
                    PagingData.from(listOf(vlc, kodi, vlc))
                ).collectAsLazyPagingItems(),
                onAppClick = {}
            )
        }

        assertEquals(2, composeTestRule.onAllNodesWithText("VLC").fetchSemanticsNodes().size)
    }
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.browse

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import com.aurora.gplayapi.model.App
import com.aurora.store.IsolatedTest
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Test

class BrowseGridTest : IsolatedTest() {

    @Test
    fun anAppPlayRepeatsAcrossPagesStillShows() {
        val vlc = App(packageName = "org.videolan.vlc", displayName = "VLC")
        val kodi = App(packageName = "org.xbmc.kodi", displayName = "Kodi")
        setContent {
            BrowseGrid(
                title = "Players",
                apps = flowOf(PagingData.from(listOf(vlc, kodi, vlc))).collectAsLazyPagingItems(),
                onAppClick = {}
            )
        }

        val shown = composeTestRule.onAllNodesWithText("VLC").fetchSemanticsNodes()
        assertEquals(2, shown.size)
        composeTestRule.onAllNodesWithText("Kodi")[0].assertIsDisplayed()
    }
}

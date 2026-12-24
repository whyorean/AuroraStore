/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.browse

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.tv.material3.Button
import androidx.tv.material3.Text
import com.aurora.gplayapi.model.App
import com.aurora.store.IsolatedTest
import com.aurora.store.compose.composable.firstFocusOnTv
import com.aurora.store.tv.theme.Theme
import java.io.IOException
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class BrowseGridTest : IsolatedTest() {

    @Test
    fun aFailedLoadFocusesRetryWhichLoadsAgain() {
        var attempts = 0
        val pager = Pager(PagingConfig(pageSize = 20)) {
            object : PagingSource<Int, App>() {
                override fun getRefreshKey(state: PagingState<Int, App>): Int? = null

                override suspend fun load(params: LoadParams<Int>): LoadResult<Int, App> =
                    if (attempts++ == 0) {
                        LoadResult.Error(IOException("offline"))
                    } else {
                        LoadResult.Page(
                            listOf(App(packageName = "org.videolan.vlc", displayName = "VLC")),
                            prevKey = null,
                            nextKey = null
                        )
                    }
            }
        }
        composeTestRule.setContent {
            Theme {
                BrowseGrid(
                    title = "Players",
                    apps = pager.flow.collectAsLazyPagingItems(),
                    onAppClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNode(isFocused())
            .assert(hasText("Retry"))
            .performKeyInput { pressKey(Key.DirectionCenter) }

        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithText("VLC").fetchSemanticsNodes().isNotEmpty()
        }
    }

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

    @Test
    fun aGridUnderTabsLeavesTheRemoteOnTheTabs() {
        val vlc = App(packageName = "org.videolan.vlc", displayName = "VLC")
        setContent {
            Column {
                Button(onClick = {}, modifier = Modifier.firstFocusOnTv()) { Text("Top free") }
                PagedAppGrid(
                    apps = remember { flowOf(PagingData.from(listOf(vlc))) }
                        .collectAsLazyPagingItems(),
                    onAppClick = {}
                )
            }
        }
        composeTestRule.onAllNodesWithText("VLC")[0].assertIsDisplayed()
        composeTestRule.waitForIdle()

        composeTestRule.onNode(isFocused()).assert(hasText("Top free"))
    }

    @Test
    fun aGridUnderTabsKeepsRetryOffTheRemote() {
        val pager = Pager(PagingConfig(pageSize = 20)) {
            object : PagingSource<Int, App>() {
                override fun getRefreshKey(state: PagingState<Int, App>): Int? = null

                override suspend fun load(params: LoadParams<Int>): LoadResult<Int, App> =
                    LoadResult.Error(IOException("offline"))
            }
        }
        setContent {
            Column {
                Button(onClick = {}, modifier = Modifier.firstFocusOnTv()) { Text("Top free") }
                PagedAppGrid(apps = pager.flow.collectAsLazyPagingItems(), onAppClick = {})
            }
        }
        composeTestRule.onNodeWithText("Retry").assertIsDisplayed()
        composeTestRule.waitForIdle()

        composeTestRule.onNode(isFocused()).assert(hasText("Top free"))
    }
}

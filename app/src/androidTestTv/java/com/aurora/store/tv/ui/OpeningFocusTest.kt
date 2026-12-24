/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.tv.material3.NavigationDrawerItem
import androidx.tv.material3.Text
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.ContentType
import com.aurora.gplayapi.model.StreamBundle
import com.aurora.gplayapi.model.StreamCluster
import com.aurora.store.data.model.ViewState
import com.aurora.store.tv.theme.Theme
import com.aurora.store.tv.ui.browse.BrowseGrid
import com.aurora.store.tv.ui.home.HomeDrawer
import com.aurora.store.tv.ui.home.StoreTabs
import com.aurora.store.tv.ui.home.StreamRows
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test

class OpeningFocusTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun app(name: String) = App(packageName = "pkg.${name.lowercase()}", displayName = name)

    private val bundle = StreamBundle(
        id = "page",
        clusters = listOf(
            StreamCluster(id = "first", title = "First", apps = listOf(app("A1"), app("A2"))),
            StreamCluster(id = "second", title = "Second", apps = listOf(app("B1"), app("B2")))
        )
    )

    @Test
    fun aBrowsePageOpensWithItsFirstCardFocused() {
        val apps = (1..12).map { app("Grid$it") }
        composeTestRule.setContent {
            Theme {
                BrowseGrid(
                    title = "Players",
                    apps = remember { flowOf(PagingData.from(apps)) }.collectAsLazyPagingItems(),
                    onAppClick = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Grid1").assertIsFocused()
    }

    @Test
    fun aPageOfRowsOpensWithItsFirstCardFocused() {
        composeTestRule.setContent {
            Theme { StreamRows(streamBundle = bundle, onAppClick = {}, focusFirstCard = true) }
        }

        composeTestRule.onNodeWithText("A1").assertIsFocused()
    }

    @Test
    fun theHomeRowsLeaveFocusOnTheTabs() {
        composeTestRule.setContent {
            Theme {
                HomeDrawer(
                    modifier = Modifier.fillMaxSize(),
                    drawerContent = {
                        NavigationDrawerItem(selected = true, onClick = {}, leadingContent = {}) {
                            Text("Apps")
                        }
                    }
                ) {
                    StoreTabs(
                        type = ContentType.APPLICATION,
                        forYou = ViewState.Success(mutableMapOf(ContentType.APPLICATION to bundle)),
                        onRetryForYou = {},
                        onLoadMoreForYou = {},
                        onNavigateTo = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("A1").assertIsNotFocused()
    }
}

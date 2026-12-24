/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.tv.material3.Button
import androidx.tv.material3.NavigationDrawerItem
import androidx.tv.material3.Text
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.Category
import com.aurora.gplayapi.model.ContentType
import com.aurora.gplayapi.model.StreamBundle
import com.aurora.gplayapi.model.StreamCluster
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.data.model.ViewState
import com.aurora.store.tv.theme.Theme
import com.aurora.store.tv.ui.browse.BrowseGrid
import com.aurora.store.tv.ui.browse.PagedAppGrid
import com.aurora.store.tv.ui.commons.AppListRow
import com.aurora.store.tv.ui.commons.rememberFocusMemory
import com.aurora.store.tv.ui.commons.remembersFocus
import com.aurora.store.tv.ui.home.CategoryGrid
import com.aurora.store.tv.ui.home.HomeDrawer
import com.aurora.store.tv.ui.home.SearchResults
import com.aurora.store.tv.ui.home.StoreTabs
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class FocusReturnTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private var onDetails by mutableStateOf(false)

    private fun app(name: String) = App(packageName = "pkg.${name.lowercase()}", displayName = name)

    private fun cluster(id: String, vararg names: String) =
        StreamCluster(id = id, title = id, apps = names.map(::app))

    private val bundle = StreamBundle(
        id = "home",
        clusters = listOf(
            cluster("First", "A1", "A2", "A3", "A4", "A5", "A6", "A7"),
            cluster("Second", "B1", "B2", "B3", "B4", "B5", "B6", "B7"),
            cluster("Third", "C1", "C2", "C3", "Shared", "C5"),
            cluster("Fourth", "D1", "Shared", "D3", "D4", "D5"),
            cluster("Fifth", "E1", "E2", "E3", "E4", "E5")
        )
    )

    /** [page], swapped for an app's details and back the way navigation does it. */
    private fun setPage(page: @Composable () -> Unit) {
        composeTestRule.setContent {
            Theme {
                val holder = rememberSaveableStateHolder()
                if (onDetails) {
                    holder.SaveableStateProvider("details") { DetailsStandIn() }
                } else {
                    holder.SaveableStateProvider("page") { page() }
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    @Composable
    private fun DetailsStandIn() {
        val install = remember { FocusRequester() }
        Button(onClick = {}, modifier = Modifier.focusRequester(install)) { Text("Install") }
        LaunchedEffect(Unit) { install.requestFocus() }
    }

    private fun press(key: Key, times: Int = 1) = repeat(times) {
        composeTestRule.onNode(isFocused()).performKeyInput { pressKey(key) }
        composeTestRule.waitForIdle()
    }

    private fun focusedText(): String = composeTestRule.onNode(isFocused()).fetchSemanticsNode()
        .config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString()

    /** Opens the focused card's details, comes back and returns what had focus before and after. */
    private fun openAndComeBack(): Pair<String, String> {
        val opened = focusedText()
        press(Key.DirectionCenter)
        composeTestRule.onNodeWithText("Install").assertIsFocused()
        onDetails = false
        composeTestRule.waitForIdle()
        return opened to focusedText()
    }

    @Composable
    private fun Home() {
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
                onNavigateTo = { if (it is Destination.AppDetails) onDetails = true }
            )
        }
    }

    @Test
    fun comingBackToTheRowsFocusesTheCardThatWasOpened() {
        setPage { Home() }
        composeTestRule.onNodeWithText("A1").requestFocus()
        press(Key.DirectionDown)
        press(Key.DirectionRight, times = 5)

        val (opened, focusedAfter) = openAndComeBack()

        assertTrue(opened, opened.startsWith("B6"))
        assertEquals(opened, focusedAfter)
    }

    @Test
    fun anAppInTwoRowsComesBackToTheRowItWasOpenedFrom() {
        setPage { Home() }
        composeTestRule.onNodeWithText("A1").requestFocus()
        press(Key.DirectionDown, times = 3)
        press(Key.DirectionRight)
        composeTestRule.onAllNodesWithText("Shared")[1].assertIsFocused()

        openAndComeBack()

        composeTestRule.onAllNodesWithText("Shared")[1].assertIsFocused()
    }

    @Test
    fun comingBackToABrowsePageFocusesTheCardThatWasOpened() {
        val apps = (1..40).map { app("Grid$it") }
        setPage {
            BrowseGrid(
                title = "Players",
                apps = remember { flowOf(PagingData.from(apps)) }.collectAsLazyPagingItems(),
                onAppClick = { onDetails = true }
            )
        }
        composeTestRule.onNodeWithText("Grid1").requestFocus()
        press(Key.DirectionDown, times = 4)
        press(Key.DirectionRight)

        val (opened, focusedAfter) = openAndComeBack()

        assertEquals(opened, focusedAfter)
    }

    @Test
    fun comingBackToATopChartFocusesTheCardThatWasOpened() {
        val apps = (1..40).map { app("Chart$it") }
        setPage {
            PagedAppGrid(
                apps = remember { flowOf(PagingData.from(apps)) }.collectAsLazyPagingItems(),
                onAppClick = { onDetails = true }
            )
        }
        composeTestRule.onNodeWithText("Chart1").requestFocus()
        press(Key.DirectionDown, times = 4)
        press(Key.DirectionRight)

        val (opened, focusedAfter) = openAndComeBack()

        assertEquals(opened, focusedAfter)
    }

    @Test
    fun comingBackToCategoriesFocusesTheTileThatWasOpened() {
        val categories = (1..40).map { Category(title = "Topic$it", browseUrl = "browse?cat=T$it") }
        setPage { CategoryGrid(categories = categories, onCategoryClick = { onDetails = true }) }
        composeTestRule.onNodeWithText("Topic1").requestFocus()
        press(Key.DirectionDown, times = 4)
        press(Key.DirectionRight)

        val (opened, focusedAfter) = openAndComeBack()

        assertTrue(opened, opened.startsWith("Topic"))
        assertEquals(opened, focusedAfter)
    }

    @Test
    fun comingBackToSearchResultsFocusesTheCardThatWasOpened() {
        val apps = (1..40).map { app("Found$it") }
        setPage {
            SearchResults(
                results = remember { flowOf(PagingData.from(apps)) }.collectAsLazyPagingItems(),
                onAppClick = { onDetails = true }
            )
        }
        composeTestRule.onNodeWithText("Found1").requestFocus()
        press(Key.DirectionDown, times = 4)
        press(Key.DirectionRight)

        val (opened, focusedAfter) = openAndComeBack()

        assertEquals(opened, focusedAfter)
    }

    @Test
    fun comingBackToAListFocusesTheRowThatWasOpened() {
        setPage {
            val focus = rememberFocusMemory()
            LazyColumn {
                items(items = (1..30).toList(), key = { it }) { n ->
                    AppListRow(
                        iconUrl = "",
                        title = "Row$n",
                        lines = emptyList(),
                        onClick = { onDetails = true },
                        rowModifier = Modifier.remembersFocus(focus, "$n")
                    ) {
                        Button(onClick = {}) { Text("Update") }
                    }
                }
            }
        }
        composeTestRule.onNodeWithText("Row1").requestFocus()
        press(Key.DirectionDown, times = 9)

        val (opened, focusedAfter) = openAndComeBack()

        assertTrue(opened, opened.startsWith("Row10"))
        assertEquals(opened, focusedAfter)
    }
}

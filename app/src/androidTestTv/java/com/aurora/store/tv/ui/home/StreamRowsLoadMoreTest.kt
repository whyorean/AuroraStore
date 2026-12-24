/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.home

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.BundleCursor
import com.aurora.gplayapi.model.StreamBundle
import com.aurora.gplayapi.model.StreamCluster
import com.aurora.store.tv.theme.Theme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

class StreamRowsLoadMoreTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun bundle(next: BundleCursor?) = StreamBundle(
        id = "home",
        clusters = (1..12).map { row ->
            StreamCluster(
                id = "row$row",
                title = "Row $row",
                apps = listOf(App(packageName = "p$row", displayName = "R$row"))
            )
        },
        next = next
    )

    private fun scrollToTheBottomOf(rows: StreamBundle): Int {
        var asked = 0
        composeTestRule.setContent {
            Theme {
                StreamRows(streamBundle = rows, onAppClick = {}, onScrolledToEnd = { asked++ })
            }
        }
        composeTestRule.onNodeWithText("R1").requestFocus()
        composeTestRule.runOnIdle { assertThat(asked).isEqualTo(0) }
        repeat(11) {
            composeTestRule.onNode(isFocused()).performKeyInput { pressKey(Key.DirectionDown) }
            composeTestRule.waitForIdle()
        }
        return composeTestRule.runOnIdle { asked }
    }

    @Test
    fun nearingTheLastRowAsksForMore() {
        assertThat(scrollToTheBottomOf(bundle(BundleCursor("home", "page2")))).isAtLeast(1)
    }

    @Test
    fun theLastPageAsksForNothing() {
        assertThat(scrollToTheBottomOf(bundle(next = null))).isEqualTo(0)
    }
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.browse

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasText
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
import com.aurora.store.data.model.ViewState
import com.aurora.store.tv.theme.Theme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class RowsPageTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun aPageOfRowsAsksForMoreNearItsEnd() {
        val bundle = StreamBundle(
            id = "category",
            clusters = (1..12).map { row ->
                StreamCluster(
                    id = "row$row",
                    title = "Row $row",
                    apps = listOf(App(packageName = "p$row", displayName = "R$row"))
                )
            },
            next = BundleCursor(bundleId = "category", nextPageUrl = "page2")
        )
        var asked = 0
        composeTestRule.setContent {
            Theme {
                RowsPage(
                    title = "Art & Design",
                    state = ViewState.Success(bundle),
                    bundle = bundle,
                    onRetry = {},
                    onLoadMore = { asked++ },
                    onNavigateTo = {}
                )
            }
        }
        composeTestRule.onNodeWithText("R1").requestFocus()
        repeat(11) {
            composeTestRule.onNode(isFocused()).performKeyInput { pressKey(Key.DirectionDown) }
            composeTestRule.waitForIdle()
        }

        composeTestRule.runOnIdle { assertThat(asked).isAtLeast(1) }
    }

    @Test
    fun anErrorFocusesRetry() {
        var retried = false
        composeTestRule.setContent {
            Theme {
                RowsPage(
                    title = "Example Studio",
                    state = ViewState.Error("offline"),
                    bundle = null,
                    onRetry = { retried = true },
                    onLoadMore = {},
                    onNavigateTo = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNode(isFocused())
            .assert(hasText("Retry"))
            .performKeyInput { pressKey(Key.DirectionCenter) }

        composeTestRule.runOnIdle { assertThat(retried).isTrue() }
    }
}

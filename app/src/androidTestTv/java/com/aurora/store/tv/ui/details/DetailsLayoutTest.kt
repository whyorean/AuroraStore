/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.Text
import com.aurora.store.tv.theme.Theme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DetailsLayoutTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private var outerBacks = 0

    private fun setLayout(withRows: Boolean = true) {
        val main = FocusRequester()
        composeTestRule.setContent {
            Theme {
                BackHandler { outerBacks++ }
                DetailsLayout(
                    hero = { collapsed ->
                        Row {
                            Button(
                                onClick = {},
                                modifier = Modifier.testTag("main").focusRequester(main)
                            ) { Text("Install") }
                            if (!collapsed) Text("About this player")
                        }
                    },
                    mainActionFocus = main
                ) {
                    if (withRows) {
                        repeat(2) { row ->
                            item {
                                LazyRow {
                                    items(3) { card ->
                                        Card(
                                            onClick = {},
                                            modifier = Modifier
                                                .width(200.dp)
                                                .testTag("row$row-card$card")
                                        ) { Text("Card $card") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        composeTestRule.runOnIdle { main.requestFocus() }
        composeTestRule.waitForIdle()
    }

    private fun pressDown() {
        composeTestRule.onNodeWithTag("main").performKeyInput { pressKey(Key.DirectionDown) }
        composeTestRule.waitForIdle()
    }

    @Test
    fun downMovesIntoRows() {
        setLayout()

        pressDown()

        composeTestRule.onNodeWithTag("row0-card0").assertIsFocused()
    }

    @Test
    fun backFromRowsReturnsToMainAction() {
        setLayout()
        pressDown()

        Espresso.pressBack()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("main").assertIsFocused()
        assertEquals(0, outerBacks)
    }

    @Test
    fun upFromTopRowBringsBackTheBanner() {
        setLayout()
        pressDown()
        composeTestRule.onNodeWithTag("row0-card0").performKeyInput { pressKey(Key.DirectionDown) }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("row1-card0").assertIsFocused()

        listOf("row1-card0", "row0-card0").forEach { tag ->
            composeTestRule.onNodeWithTag(tag).performKeyInput { pressKey(Key.DirectionUp) }
            composeTestRule.waitForIdle()
        }

        composeTestRule.onNodeWithText("About this player").assertIsDisplayed()
        composeTestRule.onNodeWithTag("main").assertIsFocused()
    }

    @Test
    fun backOnHeroLeaves() {
        setLayout()

        Espresso.pressBack()
        composeTestRule.waitForIdle()

        assertEquals(1, outerBacks)
    }

    @Test
    fun noRowsKeepsFocusOnHero() {
        setLayout(withRows = false)

        pressDown()

        composeTestRule.onNodeWithTag("main").assertIsFocused()
    }
}

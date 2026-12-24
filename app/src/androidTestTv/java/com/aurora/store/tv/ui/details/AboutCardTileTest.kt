/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import androidx.compose.foundation.layout.Row
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.aurora.store.tv.theme.Theme
import org.junit.Rule
import org.junit.Test

class AboutCardTileTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun cardsShowTheirFigureAndInitial() {
        composeTestRule.setContent {
            Theme {
                Row {
                    AboutCardTile(
                        card = AboutCard.PRIVACY,
                        title = "Privacy",
                        status = "2 known trackers found",
                        style = AboutCardStyle(tone = AboutTone.WARNING, figure = "2"),
                        onClick = {}
                    )
                    AboutCardTile(
                        card = AboutCard.DEVELOPER,
                        title = "Developer profile",
                        status = "Disney",
                        style = AboutCardStyle(monogram = "D"),
                        onClick = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("2").assertIsDisplayed()
        composeTestRule.onNodeWithText("2 known trackers found").assertIsDisplayed()
        composeTestRule.onNodeWithText("D").assertIsDisplayed()
    }
}

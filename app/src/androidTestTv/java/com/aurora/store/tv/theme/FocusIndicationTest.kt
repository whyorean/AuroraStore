/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.theme

import androidx.compose.foundation.clickable
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FocusIndicationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun focusedRowIsHighlighted() {
        val focus = FocusRequester()
        composeTestRule.setContent {
            Theme {
                ListItem(
                    modifier = Modifier
                        .testTag("row")
                        .focusRequester(focus)
                        .clickable {},
                    headlineContent = { Text("Updates") }
                )
            }
        }

        val row = composeTestRule.onNodeWithTag("row")
        val before = row.captureToImage().toPixelMap()
        composeTestRule.runOnIdle { focus.requestFocus() }
        composeTestRule.waitForIdle()
        val after = row.captureToImage().toPixelMap()

        // Material3's own focus layer is a faint tint over the whole row; from across a room
        // only a bright edge reads as selected
        val y = before.height / 2
        val gain = after[1, y].luminance() - before[1, y].luminance()
        assertTrue("edge brightened by only $gain", gain > 0.3f)
    }
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.browse

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.aurora.store.tv.theme.Theme
import com.aurora.store.tv.ui.commons.OutlinedRow
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PageListTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun rowsScrolledUpStopShortOfThePageTitle() {
        composeTestRule.setContent {
            Theme {
                Column {
                    PageTitle("Permission")
                    PageList {
                        items(count = 60) { row ->
                            OutlinedRow(
                                onClick = {},
                                modifier = Modifier.fillMaxWidth().testTag("row$row")
                            ) {
                                Text("Row $row")
                            }
                        }
                    }
                }
            }
        }
        composeTestRule.onNodeWithTag("row0").requestFocus()
        repeat(12) {
            composeTestRule.onNode(isFocused()).performKeyInput { pressKey(Key.DirectionDown) }
            composeTestRule.waitForIdle()
        }

        val titleBottom = composeTestRule.onNodeWithText("Permission").getBoundsInRoot().bottom
        val rowsTop = (0 until 60).mapNotNull { row ->
            runCatching { composeTestRule.onNodeWithTag("row$row").getBoundsInRoot() }.getOrNull()
        }.filter { it.bottom > it.top }.minOf { it.top }
        assertTrue(
            "rows reach $rowsTop under a title ending at $titleBottom",
            rowsTop - titleBottom >= 12.dp
        )
    }
}

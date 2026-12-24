/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.aurora.store.tv.theme.Theme
import org.junit.Rule
import org.junit.Test

class PermissionRowTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun aNewPermissionKeepsItsNameAndShowsANewBadge() {
        composeTestRule.setContent {
            Theme {
                PermissionRow(label = "Camera", description = "Take pictures", isNew = true)
            }
        }

        composeTestRule.onNodeWithText("Camera", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("New", useUnmergedTree = true).assertIsDisplayed()
    }
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import com.aurora.store.BuildConfig
import com.aurora.store.IsolatedTest
import org.junit.Test

class DrawerHeaderTest : IsolatedTest() {

    @Test
    fun openSidebarShowsNameAndVersion() {
        setContent { DrawerHeader(open = true) }

        composeTestRule.onNodeWithText("Aurora Store").assertIsDisplayed()
        composeTestRule.onNodeWithText(BuildConfig.VERSION_NAME).assertIsDisplayed()
    }

    @Test
    fun closedSidebarShowsOnlyTheLogo() {
        setContent { DrawerHeader(open = false) }

        composeTestRule.onNodeWithText("Aurora Store").assertDoesNotExist()
        composeTestRule.onNodeWithText(BuildConfig.VERSION_NAME).assertDoesNotExist()
    }
}

/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.test.platform.app.InstrumentationRegistry
import com.aurora.store.IsolatedTest
import com.aurora.store.compose.composition.LocalInSidePanel
import org.junit.Test

class TopAppBarTest : IsolatedTest() {

    @Test
    fun testTitleWithNoNavigationAction() {
        setContent {
            TopAppBar(title = "About", showNavigationIcon = false)
        }

        composeTestRule.onNodeWithText("About")
            .assertIsDisplayed()

        composeTestRule.onNodeWithContentDescription("Back")
            .assertDoesNotExist()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun downFromTheBarReachesContentDrawnUnderIt() {
        // Phones start in touch mode, where buttons take no focus until a key is pressed
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        setContent {
            Scaffold(topBar = { TopAppBar(title = "Settings") }) { paddingValues ->
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = paddingValues) {
                    item {
                        Button(onClick = {}, modifier = Modifier.testTag("first")) {
                            Text("First")
                        }
                    }
                }
            }
        }

        composeTestRule.onNodeWithContentDescription("Back").run {
            requestFocus()
            performKeyInput { pressKey(Key.DirectionDown) }
        }

        composeTestRule.onNodeWithTag("first").assertIsFocused()
    }

    @Test
    fun inSidePanelHasNoBackButton() {
        setContent {
            CompositionLocalProvider(LocalInSidePanel provides true) {
                TopAppBar(title = "Updates")
            }
        }

        composeTestRule.onNodeWithText("Updates").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Back").assertDoesNotExist()
    }
}

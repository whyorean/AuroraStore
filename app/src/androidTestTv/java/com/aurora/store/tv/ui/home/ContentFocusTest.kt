/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.tv.material3.Button
import androidx.tv.material3.NavigationDrawerItem
import androidx.tv.material3.Text
import com.aurora.store.tv.theme.Theme
import com.aurora.store.tv.ui.commons.SectionTabs
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class ContentFocusTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun setHome(content: @androidx.compose.runtime.Composable () -> Unit) {
        composeTestRule.setContent {
            Theme {
                HomeDrawer(
                    drawerContent = {
                        NavigationDrawerItem(
                            selected = true,
                            onClick = {},
                            leadingContent = {},
                            modifier = Modifier.testTag("drawer")
                        ) { Text("Updates") }
                    }
                ) {
                    content()
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun buttonReplacedUnderFocusKeepsFocusInTheContent() {
        setHome {
            var started by remember { mutableStateOf(false) }
            Column {
                Button(onClick = {}, modifier = Modifier.testTag("other")) { Text("Open") }
                if (started) {
                    Button(onClick = {}, modifier = Modifier.testTag("cancel")) { Text("Cancel") }
                } else {
                    Button(onClick = { started = true }, modifier = Modifier.testTag("update")) {
                        Text("Update")
                    }
                }
            }
        }
        composeTestRule.onNodeWithTag("update").requestFocus()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("update").performKeyInput { pressKey(Key.DirectionCenter) }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("drawer").assertIsNotFocused()
        composeTestRule.onNode(isFocused() and (hasTestTag("other") or hasTestTag("cancel")))
            .assertExists()
    }

    @Test
    fun updateButtonKeepsFocusThroughCancelAndInstalling() {
        var inProgress by mutableStateOf(false)
        var installing by mutableStateOf(false)
        composeTestRule.setContent {
            Theme {
                UpdateActionButton(
                    installing = installing,
                    inProgress = inProgress,
                    onUpdate = { inProgress = true },
                    onCancel = {}
                )
            }
        }
        composeTestRule.onNodeWithText("Update").requestFocus()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Update").performKeyInput { pressKey(Key.DirectionCenter) }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Cancel").assertIsFocused()

        installing = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Installing").assertIsFocused()
    }

    @Test
    fun leftFromTheContentStillOpensTheDrawer() {
        setHome {
            Button(onClick = {}, modifier = Modifier.testTag("update")) { Text("Update") }
        }
        composeTestRule.onNodeWithTag("update").requestFocus()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("update").performKeyInput { pressKey(Key.DirectionLeft) }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("drawer").assertIsFocused()
    }

    @Test
    fun clearingTheLastRowLeavesFocusOnTheOpenTab() {
        setHome {
            var rows by remember { mutableStateOf(true) }
            Column {
                SectionTabs(labels = listOf("Installed", "Downloads"), selected = 1, onSelect = {})
                if (rows) {
                    LazyColumn {
                        item {
                            Button(onClick = {
                                rows = false
                            }, modifier = Modifier.testTag("clear")) {
                                Text("Clear")
                            }
                        }
                    }
                } else {
                    Text("No downloads")
                }
            }
        }
        composeTestRule.onNodeWithTag("clear").requestFocus()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("clear").performKeyInput { pressKey(Key.DirectionCenter) }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("drawer").assertIsNotFocused()
        composeTestRule.onNodeWithText("Downloads").assertIsFocused()
    }
}

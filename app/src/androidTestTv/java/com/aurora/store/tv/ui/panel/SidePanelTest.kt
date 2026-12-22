/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.panel

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.SinglePaneSceneStrategy
import androidx.navigation3.ui.NavDisplay
import androidx.test.espresso.Espresso
import com.aurora.store.compose.composable.AuroraAlertDialog
import com.aurora.store.compose.composable.ConfirmDialog
import com.aurora.store.compose.composition.LocalMessenger
import com.aurora.store.tv.navigation.SidePanelSceneStrategy
import com.aurora.store.tv.theme.Theme
import org.junit.Rule
import org.junit.Test

class SidePanelTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun panelEntryDrawsOverThePageBelow() {
        composeTestRule.setContent {
            Theme {
                val backStack = remember { mutableStateListOf("below", "panel") }
                NavDisplay(
                    backStack = backStack,
                    onBack = { backStack.removeLastOrNull() },
                    sceneStrategies = listOf(SidePanelSceneStrategy(), SinglePaneSceneStrategy()),
                    entryProvider = { key ->
                        NavEntry(
                            key,
                            metadata = if (key ==
                                "panel"
                            ) {
                                SidePanelSceneStrategy.panel()
                            } else {
                                emptyMap()
                            }
                        ) { Text(if (key == "panel") "Panel" else "Below") }
                    }
                )
            }
        }

        composeTestRule.onNodeWithText("Below").assertIsDisplayed()
        composeTestRule.onNodeWithText("Panel").assertIsDisplayed()
    }

    @Test
    fun choicePopupOpensAsNextLevelAndBackReturnsFocus() {
        composeTestRule.setContent {
            Theme {
                SidePanel(onDismissRequest = {}) {
                    var open by remember { mutableStateOf(false) }
                    Button(onClick = { open = true }) { Text("Accounts") }
                    if (open) {
                        ConfirmDialog(
                            title = "Remove account",
                            text = "Sign out of this account",
                            confirmLabel = "Remove",
                            onConfirm = { open = false },
                            onDismiss = { open = false }
                        )
                    }
                }
            }
        }

        composeTestRule.onNodeWithText("Accounts").assertIsFocused().performClick()
        composeTestRule.onNodeWithText("Remove account").assertIsDisplayed()
        composeTestRule.onNodeWithText("Remove").assertIsFocused()

        Espresso.pressBack()

        composeTestRule.onNodeWithText("Remove account").assertDoesNotExist()
        composeTestRule.onNodeWithText("Accounts").assertIsFocused()
    }

    @Test
    fun messageInPanelIsShown() {
        composeTestRule.setContent {
            Theme {
                SidePanel(onDismissRequest = {}) {
                    val messenger = LocalMessenger.current
                    Button(onClick = { messenger.show("Checking for updates") }) { Text("Check") }
                }
            }
        }

        composeTestRule.onNodeWithText("Check").performClick()
        composeTestRule.onNodeWithText("Checking for updates").assertIsDisplayed()
    }

    @Test
    fun popupFromFullScreenPageOpensAsPanel() {
        composeTestRule.setContent {
            Theme {
                AuroraAlertDialog(
                    onDismissRequest = {},
                    title = { Text("Proxy URL") },
                    confirmButton = { TextButton(onClick = {}) { Text("Save") } },
                    dismissButton = { TextButton(onClick = {}) { Text("Cancel") } }
                )
            }
        }

        composeTestRule.onNodeWithText("Proxy URL").assertIsDisplayed()
        composeTestRule.onNodeWithText("Save").assertIsFocused()
    }
}

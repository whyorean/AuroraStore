/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.panel

import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.SinglePaneSceneStrategy
import androidx.navigation3.ui.NavDisplay
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraAlertDialog
import com.aurora.store.compose.composable.AuroraTextButton
import com.aurora.store.compose.composable.ConfirmDialog
import com.aurora.store.compose.composable.InfoButton
import com.aurora.store.compose.composable.InfoEntry
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.composition.LocalMessenger
import com.aurora.store.tv.navigation.SidePanelSceneStrategy
import com.aurora.store.tv.theme.Theme
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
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
    fun aPanelPageOpenedOnItsOwnDrawsAsAPage() {
        composeTestRule.setContent {
            Theme {
                val backStack = remember { mutableStateListOf("panel") }
                NavDisplay(
                    backStack = backStack,
                    onBack = { backStack.removeLastOrNull() },
                    sceneStrategies = listOf(SidePanelSceneStrategy(), SinglePaneSceneStrategy()),
                    entryProvider = { key ->
                        NavEntry(key, metadata = SidePanelSceneStrategy.panel()) { Text("Panel") }
                    }
                )
            }
        }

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
                    confirmButton = { AuroraTextButton(onClick = {}) { Text("Save") } },
                    dismissButton = { AuroraTextButton(onClick = {}) { Text("Cancel") } }
                )
            }
        }

        composeTestRule.onNodeWithText("Proxy URL").assertIsDisplayed()
        composeTestRule.onNodeWithText("Save").assertIsFocused()
    }

    private fun setProxyDialog(): ColorScheme {
        lateinit var scheme: ColorScheme
        composeTestRule.setContent {
            Theme {
                scheme = MaterialTheme.colorScheme
                AuroraAlertDialog(
                    onDismissRequest = {},
                    title = { Text("Proxy URL") },
                    confirmButton = { AuroraTextButton(onClick = {}) { Text("Save") } },
                    dismissButton = { AuroraTextButton(onClick = {}) { Text("Cancel") } }
                )
            }
        }
        composeTestRule.waitForIdle()
        return scheme
    }

    private fun pillColour(label: String): Color {
        val pixels = composeTestRule.onNodeWithText(label).captureToImage().toPixelMap()
        return pixels[pixels.width / 20, pixels.height / 2]
    }

    private fun assertSameColour(expected: Color, actual: Color) {
        val close = listOf(
            expected.red - actual.red,
            expected.green - actual.green,
            expected.blue - actual.blue
        ).all { abs(it) < 0.03f }
        assertTrue("expected $expected, was $actual", close)
    }

    @Test
    fun dialogButtonsShareThePanelWidth() {
        setProxyDialog()

        val save = composeTestRule.onNodeWithText("Save").fetchSemanticsNode().size
        val cancel = composeTestRule.onNodeWithText("Cancel").fetchSemanticsNode().size
        assertEquals(save.width, cancel.width)
        assertTrue("Save is ${save.width}x${save.height}", save.width > save.height * 3)
    }

    private fun setDialogWithField(addEnabled: Boolean) {
        composeTestRule.setContent {
            Theme {
                AuroraAlertDialog(
                    onDismissRequest = {},
                    title = { Text("Add dispenser") },
                    text = { Button(onClick = {}) { Text("Dispenser URL") } },
                    confirmButton = {
                        AuroraTextButton(onClick = {}, enabled = addEnabled) { Text("Add") }
                    },
                    dismissButton = { AuroraTextButton(onClick = {}) { Text("Cancel") } }
                )
            }
        }
        composeTestRule.onNodeWithText("Dispenser URL").assertIsFocused()
    }

    @Test
    fun downFromContentLandsOnPrimaryButton() {
        setDialogWithField(addEnabled = true)

        composeTestRule.onNodeWithText("Dispenser URL")
            .performKeyInput { pressKey(Key.DirectionDown) }

        composeTestRule.onNodeWithText("Add").assertIsFocused()
    }

    @Test
    fun downFromContentLandsOnOtherButtonWhilePrimaryIsDisabled() {
        setDialogWithField(addEnabled = false)

        composeTestRule.onNodeWithText("Dispenser URL")
            .performKeyInput { pressKey(Key.DirectionDown) }

        composeTestRule.onNodeWithText("Cancel").assertIsFocused()
    }

    @Test
    fun loneButtonSpansThePanel() {
        composeTestRule.setContent {
            Theme {
                AuroraAlertDialog(
                    onDismissRequest = {},
                    title = { Text("Automatic updates") },
                    confirmButton = {},
                    dismissButton = { AuroraTextButton(onClick = {}) { Text("Cancel") } }
                )
            }
        }

        val cancel = composeTestRule.onNodeWithText("Cancel").fetchSemanticsNode().size
        assertTrue("Cancel is ${cancel.width}x${cancel.height}", cancel.width > cancel.height * 6)
        composeTestRule.onNodeWithText("Cancel").assertIsFocused()
    }

    @Test
    fun primaryDialogButtonSitsOnTheRightWithFocus() {
        setProxyDialog()

        val save = composeTestRule.onNodeWithText("Save").fetchSemanticsNode().boundsInRoot
        val cancel = composeTestRule.onNodeWithText("Cancel").fetchSemanticsNode().boundsInRoot
        assertTrue("Save $save, Cancel $cancel", save.left > cancel.right)
        assertEquals(save.top, cancel.top)
        composeTestRule.onNodeWithText("Save").assertIsFocused()
    }

    @Test
    fun focusedDialogButtonFillsWithTextColour() {
        val scheme = setProxyDialog()

        composeTestRule.onNodeWithText("Save").assertIsFocused()
        assertSameColour(scheme.onSurface, pillColour("Save"))
        assertNotEquals(scheme.onSurface, pillColour("Cancel"))

        composeTestRule.onNodeWithText("Save").performKeyInput { pressKey(Key.DirectionLeft) }

        composeTestRule.onNodeWithText("Cancel").assertIsFocused()
        assertSameColour(scheme.onSurface, pillColour("Cancel"))
        assertNotEquals(scheme.onSurface, pillColour("Save"))
    }

    private fun keyboardShown(): Boolean {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val output = automation.executeShellCommand("dumpsys input_method")
        val dump = ParcelFileDescriptor.AutoCloseInputStream(output).bufferedReader().readText()
        return dump.contains("mInputShown=true")
    }

    private fun setSearchPanel() {
        composeTestRule.setContent {
            Theme {
                SidePanel(onDismissRequest = {}) {
                    var query by remember { mutableStateOf("") }
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.testTag("search")
                    )
                    Button(onClick = {}) { Text("English") }
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun panelOpeningOnTextBoxKeepsKeyboardDown() {
        setSearchPanel()

        composeTestRule.onNodeWithTag("search").assertIsFocused()
        SystemClock.sleep(1500)
        assertFalse(keyboardShown())
    }

    @Test
    fun movingOntoTextBoxKeepsKeyboardDown() {
        composeTestRule.setContent {
            Theme {
                SidePanel(onDismissRequest = {}) {
                    var query by remember { mutableStateOf("") }
                    Button(onClick = {}, modifier = Modifier.testTag("above")) { Text("Restart") }
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.testTag("search")
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        SystemClock.sleep(1500)

        composeTestRule.onNodeWithTag("above")
            .assertIsFocused()
            .performKeyInput { pressKey(Key.DirectionDown) }
        composeTestRule.onNodeWithTag("search").assertIsFocused()
        SystemClock.sleep(1500)

        val shown = keyboardShown()
        if (shown) Espresso.pressBack()
        assertFalse(shown)
    }

    @Test
    fun centreOnTextBoxRaisesKeyboard() {
        setSearchPanel()
        SystemClock.sleep(1500)
        // Dismissed the way a viewer would, so this doesn't depend on how the panel opened
        if (keyboardShown()) Espresso.pressBack()
        composeTestRule.waitUntil(timeoutMillis = 5_000) { !keyboardShown() }

        composeTestRule.onNodeWithTag("search")
            .assertIsFocused()
            .performKeyInput { pressKey(Key.DirectionCenter) }

        composeTestRule.waitUntil(timeoutMillis = 5_000) { keyboardShown() }
        Espresso.pressBack()
    }

    @Test
    fun aPageOpensOnItsFirstRowRatherThanItsBarButton() {
        composeTestRule.setContent {
            Theme {
                SidePanel(onDismissRequest = {}) {
                    Scaffold(
                        topBar = {
                            TopAppBar(
                                title = "Interface",
                                actions = {
                                    InfoButton(
                                        title = "Interface",
                                        entries = listOf(InfoEntry("?"))
                                    )
                                }
                            )
                        }
                    ) { padding ->
                        LazyColumn(contentPadding = padding) {
                            item {
                                ListItem(
                                    headlineContent = { Text("Theme") },
                                    modifier = Modifier.testTag("theme").clickable {}
                                )
                            }
                        }
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("theme")
            .assertIsFocused()
            .performKeyInput { pressKey(Key.DirectionUp) }
        composeTestRule.onNodeWithContentDescription(
            InstrumentationRegistry.getInstrumentation().targetContext
                .getString(R.string.details_more_info)
        ).assertIsFocused()
    }
}

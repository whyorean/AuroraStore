/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.onboarding

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.aurora.store.BuildConfig
import com.aurora.store.compose.composable.LocalLinkOpener
import com.aurora.store.data.model.Permission
import com.aurora.store.data.model.PermissionType
import com.aurora.store.tv.theme.Theme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class OnboardingContentTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private var permissions by mutableStateOf(
        listOf(
            Permission(
                type = PermissionType.INSTALL_UNKNOWN_APPS,
                title = "Installer permission",
                subtitle = "Allow installing apps from Aurora Store",
                optional = false,
                isGranted = false
            ),
            Permission(
                type = PermissionType.POST_NOTIFICATIONS,
                title = "Notifications",
                subtitle = "Send notifications regarding installations status",
                optional = true,
                isGranted = false
            )
        )
    )
    private val opened = mutableListOf<Pair<String, String>>()
    private var finished = 0

    private fun setOnboarding() {
        composeTestRule.setContent {
            Theme {
                CompositionLocalProvider(
                    LocalLinkOpener provides { url, title -> opened += url to title }
                ) {
                    OnboardingContent(
                        permissions = permissions,
                        onRequestPermission = {},
                        onFinish = { finished++ }
                    )
                }
            }
        }
    }

    private fun press(text: String) {
        composeTestRule.onNodeWithText(text)
            .requestFocus()
            .performKeyInput { pressKey(Key.DirectionCenter) }
    }

    @Test
    fun welcomeShowsThePhonesEntriesAndFocusesNext() {
        setOnboarding()

        listOf("Welcome", "How you doing?", "About", "FAQs", "Source code", "License")
            .forEach { composeTestRule.onNodeWithText(it).assertIsDisplayed() }
        listOf("Privacy policy", "Disclaimer")
            .forEach { composeTestRule.onNodeWithText(it).assertExists() }
        composeTestRule.onNodeWithText("Next").assertIsFocused()
    }

    @Test
    fun theSideShowsTheNameAndVersionWithoutATagline() {
        setOnboarding()

        composeTestRule.onNodeWithText("Aurora Store").assertIsDisplayed()
        composeTestRule.onNodeWithText(BuildConfig.VERSION_NAME).assertIsDisplayed()
        composeTestRule.onNodeWithText("Download apps from Google Play", substring = true)
            .assertDoesNotExist()
    }

    @Test
    fun nextOpensPermissionsAndBackReturns() {
        setOnboarding()

        press("Next")
        composeTestRule.onNodeWithText("Permissions").assertIsDisplayed()

        composeTestRule.runOnUiThread {
            composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeTestRule.onNodeWithText("Welcome").assertIsDisplayed()
    }

    @Test
    fun aboutOpensTheAboutDialog() {
        setOnboarding()

        press("About")

        composeTestRule.onNodeWithText("About Aurora Store").assertIsDisplayed()
    }

    @Test
    fun anEntryOpensItsPageThroughTheOpener() {
        setOnboarding()

        press("FAQs")

        composeTestRule.runOnIdle {
            assertThat(opened).containsExactly(
                "https://gitlab.com/AuroraOSS/AuroraStore/-/wikis/Frequently%20Asked%20Questions" to
                    "FAQs"
            )
        }
    }

    @Test
    fun permissionsFocusTheFirstNotGranted() {
        setOnboarding()

        press("Next")

        composeTestRule.onNodeWithContentDescription("Grant Installer permission")
            .assertIsFocused()
        composeTestRule.onNodeWithText("Required").assertIsDisplayed()
        composeTestRule.onNodeWithText("Optional").assertIsDisplayed()
    }

    @Test
    fun aGrantedPermissionShowsItsMarkAndFocusMovesOn() {
        setOnboarding()
        press("Next")

        permissions = permissions.map {
            if (it.type == PermissionType.INSTALL_UNKNOWN_APPS) it.copy(isGranted = true) else it
        }

        composeTestRule.onNodeWithText("Granted").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Grant Notifications").assertIsFocused()
    }

    @Test
    fun finishCallsOnFinish() {
        setOnboarding()
        press("Next")

        press("Finish")

        composeTestRule.runOnIdle { assertThat(finished).isEqualTo(1) }
    }

    @Test
    fun theStepSurvivesRecreation() {
        val restoration = StateRestorationTester(composeTestRule)
        restoration.setContent {
            Theme {
                OnboardingContent(
                    permissions = permissions,
                    onRequestPermission = {},
                    onFinish = {}
                )
            }
        }
        press("Next")

        restoration.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithText("Permissions").assertIsDisplayed()
    }
}

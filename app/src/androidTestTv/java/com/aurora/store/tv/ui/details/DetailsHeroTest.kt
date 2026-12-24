/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.assertTopPositionInRootIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.Artwork
import com.aurora.store.R
import com.aurora.store.data.model.AppState
import com.aurora.store.tv.theme.Theme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DetailsHeroTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources

    private val app = App(
        packageName = "com.example.player",
        displayName = "Example Player",
        developerName = "Example Studio",
        shortDescription = "Plays everything",
        versionName = "5.0",
        versionCode = 5,
        coverArtwork = Artwork(url = "https://example.invalid/banner.png")
    )

    private fun setHero(
        app: App = this.app,
        onFavourite: () -> Unit = {},
        onMore: () -> Unit = {},
        onOpenSpoof: () -> Unit = {},
        modifier: Modifier = Modifier
    ) {
        composeTestRule.setContent {
            Theme {
                DetailsHero(
                    app = app,
                    state = AppState.Unavailable,
                    favourite = false,
                    canUninstall = false,
                    onInstall = {},
                    onCancel = {},
                    onOpen = {},
                    onUninstall = {},
                    onFavourite = onFavourite,
                    onMore = onMore,
                    onOpenSpoof = onOpenSpoof,
                    mainActionFocus = remember { FocusRequester() },
                    modifier = modifier
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun button(label: Int) =
        composeTestRule.onNode(hasClickAction() and hasText(resources.getString(label)))

    private fun SemanticsNodeInteraction.pressCentre() {
        requestFocus()
        performKeyInput { pressKey(Key.DirectionCenter) }
    }

    @Test
    fun opensWithFocusOnMainAction() {
        setHero()

        button(R.string.action_install).assertIsFocused()
    }

    @Test
    fun uninstallGoingAwayMovesFocusToMainAction() {
        var state: AppState by mutableStateOf(AppState.Installed("5.0", 5))
        composeTestRule.setContent {
            Theme {
                DetailsHero(
                    app = app,
                    state = state,
                    favourite = false,
                    canUninstall = true,
                    onInstall = {},
                    onCancel = {},
                    onOpen = {},
                    onUninstall = {},
                    onFavourite = {},
                    onMore = {},
                    onOpenSpoof = {},
                    mainActionFocus = remember { FocusRequester() }
                )
            }
        }
        button(R.string.action_uninstall).requestFocus().assertIsFocused()

        composeTestRule.runOnIdle { state = AppState.Unavailable }

        button(R.string.action_install).assertIsFocused()
    }

    @Test
    fun favouriteCallsBack() {
        var calls = 0
        setHero(onFavourite = { calls++ })

        button(R.string.action_favourite).pressCentre()

        composeTestRule.runOnIdle { assertEquals(1, calls) }
    }

    @Test
    fun moreCallsBack() {
        var calls = 0
        setHero(onMore = { calls++ })

        button(R.string.title_more).pressCentre()

        composeTestRule.runOnIdle { assertEquals(1, calls) }
    }

    @Test
    fun appWithAVersionShowsIt() {
        setHero()

        composeTestRule.onNodeWithText(resources.getString(R.string.version, "5.0", 5L))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(resources.getString(R.string.toast_app_unavailable))
            .assertDoesNotExist()
    }

    @Test
    fun appWithNoVersionExplainsInsteadOfShowingVersionZero() {
        setHero(app = app.copy(versionName = "", versionCode = 0))

        composeTestRule.onNodeWithText(resources.getString(R.string.toast_app_unavailable))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("(0)", substring = true).assertDoesNotExist()
    }

    @Test
    fun upFromMainActionReachesTheSpoofManager() {
        var calls = 0
        setHero(app = app.copy(versionName = "", versionCode = 0), onOpenSpoof = { calls++ })

        button(R.string.action_install).performKeyInput { pressKey(Key.DirectionUp) }
        composeTestRule.waitForIdle()
        button(R.string.title_spoof_manager).assertIsFocused()
        button(R.string.title_spoof_manager).performKeyInput { pressKey(Key.DirectionCenter) }

        composeTestRule.runOnIdle { assertEquals(1, calls) }
    }

    @Test
    fun bannerIsDrawnWholeAcrossTheHero() {
        setHero(modifier = Modifier.size(960.dp, 540.dp))

        composeTestRule.onNodeWithTag("heroBanner")
            .assertLeftPositionInRootIsEqualTo(0.dp)
            .assertTopPositionInRootIsEqualTo(0.dp)
            .assertWidthIsEqualTo(960.dp)
            .assertHeightIsEqualTo(960.dp * 500 / 1024)
    }

    @Test
    fun bannerlessAppStillShowsName() {
        setHero(app = app.copy(coverArtwork = Artwork()))

        composeTestRule.onNodeWithText("Example Player").assertIsDisplayed()
        button(R.string.action_install).assertIsDisplayed()
    }
}

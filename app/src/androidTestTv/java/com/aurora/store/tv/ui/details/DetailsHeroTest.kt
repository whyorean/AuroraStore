/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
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
        onOpenSpoof: () -> Unit = {}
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
                    mainActionFocus = FocusRequester()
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
    fun bannerlessAppStillShowsName() {
        setHero(app = app.copy(coverArtwork = Artwork()))

        composeTestRule.onNodeWithText("Example Player").assertIsDisplayed()
        button(R.string.action_install).assertIsDisplayed()
    }
}

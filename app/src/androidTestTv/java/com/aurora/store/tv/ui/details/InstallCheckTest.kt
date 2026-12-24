/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.AppAssetPack
import com.aurora.store.R
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.data.model.PermissionType
import com.aurora.store.tv.theme.Theme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

class InstallCheckTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun string(id: Int) =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private val app = App(packageName = "a", displayName = "App")
    private val game = App(
        packageName = "g",
        displayName = "Game",
        assetPacks = listOf(AppAssetPack(name = "levels"))
    )
    private val opened = mutableListOf<Destination>()
    private var installed = 0
    private var restarted = 0

    private fun show(permitted: Boolean = true, granted: Boolean = true): InstallCheck {
        val check = InstallCheck(
            isInstalled = { false },
            isPermitted = { permitted },
            isGranted = { granted },
            onNavigateTo = { opened += it }
        )
        composeTestRule.setContent {
            Theme { InstallCheckDialogs(check, onRestart = { restarted++ }) }
        }
        return check
    }

    @Test
    fun anAppWithNothingMissingInstallsStraightAway() {
        val check = show()
        composeTestRule.runOnIdle { check.install(app) { installed++ } }

        assertThat(installed).isEqualTo(1)
        assertThat(opened).isEmpty()
    }

    @Test
    fun withoutInstallAccessItAsksForItInstead() {
        val check = show(permitted = false, granted = false)
        composeTestRule.runOnIdle { check.install(app) { installed++ } }

        assertThat(installed).isEqualTo(0)
        assertThat(opened).containsExactly(
            Destination.PermissionRationale(setOf(PermissionType.INSTALL_UNKNOWN_APPS))
        )
    }

    @Test
    fun accessGrantedButNotYetInEffectOffersARestart() {
        val check = show(permitted = false, granted = true)
        composeTestRule.runOnIdle { check.install(app) { installed++ } }

        composeTestRule.onNodeWithText(string(R.string.force_restart_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(string(R.string.action_restart)).performClick()
        composeTestRule.runOnIdle {
            assertThat(restarted).isEqualTo(1)
            assertThat(installed).isEqualTo(0)
        }
    }

    @Test
    fun anAppWithAssetPacksInstallsOnlyOnceTheViewerAgrees() {
        val check = show()
        composeTestRule.runOnIdle { check.install(game) { installed++ } }

        composeTestRule.onNodeWithText(
            string(R.string.asset_pack_warning_title)
        ).assertIsDisplayed()
        composeTestRule.runOnIdle { assertThat(installed).isEqualTo(0) }
        composeTestRule.onNodeWithText(string(R.string.action_install_anyway)).performClick()
        composeTestRule.runOnIdle { assertThat(installed).isEqualTo(1) }
    }
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.aurora.store.tv.navigation.HomeSection
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

class CheckUpdatesOnFirstVisitTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun updatesAreCheckedOnlyTheFirstTimeTheyOpen() {
        var checks = 0
        var section by mutableStateOf(HomeSection.APPS)
        composeTestRule.setContent { CheckUpdatesOnFirstVisit(section) { checks++ } }
        composeTestRule.waitForIdle()

        section = HomeSection.UPDATES
        composeTestRule.waitForIdle()
        section = HomeSection.APPS
        composeTestRule.waitForIdle()
        section = HomeSection.UPDATES
        composeTestRule.waitForIdle()

        assertThat(checks).isEqualTo(1)
    }

    @Test
    fun comingBackFromAnAppsDetailsDoesNotCheckAgain() {
        var checks = 0
        val restoration = StateRestorationTester(composeTestRule)
        restoration.setContent { CheckUpdatesOnFirstVisit(HomeSection.UPDATES) { checks++ } }
        composeTestRule.waitForIdle()

        restoration.emulateSavedInstanceStateRestore()
        composeTestRule.waitForIdle()

        assertThat(checks).isEqualTo(1)
    }
}

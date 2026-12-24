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

class LoadOnFirstVisitTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun aSectionLoadsAgainWhenTheAppComesBackFromBeingKilled() {
        val loads = mutableListOf<HomeSection>()
        val restoration = StateRestorationTester(composeTestRule)
        restoration.setContent { LoadOnFirstVisit(HomeSection.APPS) { loads += it } }
        composeTestRule.waitForIdle()

        restoration.emulateSavedInstanceStateRestore()
        composeTestRule.waitForIdle()

        assertThat(loads).containsExactly(HomeSection.APPS, HomeSection.APPS)
    }

    @Test
    fun goingBackToASectionDoesNotLoadItAgain() {
        val loads = mutableListOf<HomeSection>()
        var section by mutableStateOf(HomeSection.APPS)
        composeTestRule.setContent { LoadOnFirstVisit(section) { loads += it } }
        composeTestRule.waitForIdle()

        section = HomeSection.GAMES
        composeTestRule.waitForIdle()
        section = HomeSection.APPS
        composeTestRule.waitForIdle()

        assertThat(loads).containsExactly(HomeSection.APPS, HomeSection.GAMES).inOrder()
    }
}

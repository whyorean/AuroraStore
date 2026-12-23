/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

class ShownForAtLeastTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun aQuickCheckStaysShownLongEnoughToSee() {
        var busy by mutableStateOf(false)
        var shown = false
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent { shown = shownForAtLeast(busy, minMillis = 1_000) }

        busy = true
        composeTestRule.mainClock.advanceTimeBy(100)
        busy = false
        composeTestRule.mainClock.advanceTimeBy(500)
        assertThat(shown).isTrue()

        composeTestRule.mainClock.advanceTimeBy(1_000)
        assertThat(shown).isFalse()
    }

    @Test
    fun aLongCheckStopsShowingWhenItEnds() {
        var busy by mutableStateOf(false)
        var shown = false
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent { shown = shownForAtLeast(busy, minMillis = 1_000) }

        busy = true
        composeTestRule.mainClock.advanceTimeBy(3_000)
        assertThat(shown).isTrue()
        busy = false
        composeTestRule.mainClock.advanceTimeBy(100)

        assertThat(shown).isFalse()
    }
}

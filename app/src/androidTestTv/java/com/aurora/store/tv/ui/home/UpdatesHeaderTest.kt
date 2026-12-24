/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.home

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.aurora.store.tv.theme.Theme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class UpdatesHeaderTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun updatesCanBeCheckedAgainWhileSomeAreListed() {
        var checked = false
        composeTestRule.setContent {
            Theme {
                UpdatesHeader(
                    count = 3,
                    anyActive = false,
                    checking = false,
                    onUpdateAll = {},
                    onCancelAll = {},
                    onCheck = { checked = true }
                )
            }
        }

        composeTestRule.onNodeWithText("Check for updates")
            .requestFocus()
            .performKeyInput { pressKey(Key.DirectionCenter) }

        composeTestRule.runOnIdle { assertThat(checked).isTrue() }
    }

    @Test
    fun aRunningCheckShowsASpinnerAndIsNotStartedAgain() {
        var checks = 0
        composeTestRule.setContent {
            Theme {
                UpdatesHeader(
                    count = 3,
                    anyActive = false,
                    checking = true,
                    onUpdateAll = {},
                    onCancelAll = {},
                    onCheck = { checks++ }
                )
            }
        }

        composeTestRule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Checking for updates")
            .requestFocus()
            .performKeyInput { pressKey(Key.DirectionCenter) }

        composeTestRule.runOnIdle { assertThat(checks).isEqualTo(0) }
    }
}

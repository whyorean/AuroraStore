/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.home

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.aurora.gplayapi.model.ContentType
import com.aurora.store.R
import com.aurora.store.data.model.ViewState
import com.aurora.store.tv.theme.Theme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

class ForYouTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun string(id: Int) =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private val spinner = SemanticsMatcher.expectValue(
        SemanticsProperties.StateDescription,
        string(R.string.loading)
    )

    @Test
    fun rowsStillLoadingSpin() {
        composeTestRule.setContent {
            Theme {
                ForYou(ContentType.APPLICATION, ViewState.Loading, {}, {}, {})
            }
        }

        composeTestRule.onNode(spinner).assertExists()
    }

    @Test
    fun rowsThatFailedToLoadOfferRetry() {
        var retries = 0
        composeTestRule.setContent {
            Theme {
                ForYou(ContentType.APPLICATION, ViewState.Error("down"), { retries++ }, {}, {})
            }
        }

        composeTestRule.onNodeWithText(string(R.string.action_retry)).performClick()
        composeTestRule.runOnIdle { assertThat(retries).isAtLeast(1) }
    }
}

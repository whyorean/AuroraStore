/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.browse

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import com.aurora.store.R
import com.aurora.store.tv.theme.Theme
import org.junit.Rule
import org.junit.Test

class CenteredProgressTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val loading =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.loading)

    @Test
    fun showsOnlyASpinnerButStillSaysItIsLoading() {
        composeTestRule.setContent { Theme { CenteredProgress() } }

        composeTestRule.onNodeWithText(loading).assertDoesNotExist()
        composeTestRule.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, loading)
        ).assertIsDisplayed()
    }
}

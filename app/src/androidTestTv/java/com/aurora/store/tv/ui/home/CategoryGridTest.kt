/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.home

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

class CategoryGridTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun string(id: Int) =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private val spinner = SemanticsMatcher.expectValue(
        SemanticsProperties.StateDescription,
        string(R.string.loading)
    )

    @Test
    fun anEmptyListSaysSoInsteadOfSpinning() {
        composeTestRule.setContent {
            Theme { CategoryGrid(categories = emptyList(), onCategoryClick = {}) }
        }

        composeTestRule.onNodeWithText(string(R.string.no_categories_available)).assertIsDisplayed()
        composeTestRule.onNode(spinner).assertDoesNotExist()
    }

    @Test
    fun categoriesStillLoadingSpin() {
        composeTestRule.setContent {
            Theme { CategoryGrid(categories = null, onCategoryClick = {}) }
        }

        composeTestRule.onNode(spinner).assertExists()
    }
}

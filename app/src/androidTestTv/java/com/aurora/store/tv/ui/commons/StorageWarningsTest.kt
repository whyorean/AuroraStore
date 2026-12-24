/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.commons

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.aurora.store.R
import com.aurora.store.compose.composition.LocalMessenger
import com.aurora.store.compose.composition.rememberMessenger
import com.aurora.store.data.model.StorageRequirement
import com.aurora.store.tv.theme.Theme
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class StorageWarningsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun string(id: Int) =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    @Test
    fun aDownloadThatWontFitSaysSoUntilDismissed() {
        val warnings = MutableSharedFlow<StorageRequirement>()
        composeTestRule.setContent {
            Theme {
                CompositionLocalProvider(LocalMessenger provides rememberMessenger()) {
                    StorageWarnings(warnings)
                }
            }
        }
        composeTestRule.waitForIdle()

        runBlocking {
            warnings.emit(
                StorageRequirement(required = 2_000_000_000, available = 1, appName = "Game")
            )
        }

        composeTestRule.onNodeWithText(
            string(R.string.insufficient_storage_title)
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText(string(R.string.action_cancel)).performClick()
        composeTestRule.onNodeWithText(
            string(R.string.insufficient_storage_title)
        ).assertDoesNotExist()
    }
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import com.aurora.store.R
import com.aurora.store.compose.ui.splash.SignInChoices
import com.aurora.store.tv.theme.Theme
import org.junit.Rule
import org.junit.Test

class SignInFocusTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun theGoogleButtonTakesFirstFocusOverTheSettingsGear() {
        composeTestRule.setContent {
            Theme {
                Column {
                    IconButton(onClick = {}, modifier = Modifier.testTag("settings")) {
                        Text("Settings")
                    }
                    SignInChoices(
                        enabled = true,
                        isPickingAccount = false,
                        onGoogle = {},
                        onAnonymous = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(
            InstrumentationRegistry.getInstrumentation().targetContext
                .getString(R.string.account_google)
        ).assertIsFocused()
    }
}

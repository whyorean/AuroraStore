/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.shared

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.aurora.gplayapi.model.DataSafetyReport
import com.aurora.store.compose.composable.LocalLinkOpener
import com.aurora.store.compose.composable.rememberLinkOpener
import com.aurora.store.compose.ui.details.composable.DataSafety
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

class LinkOpenerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val opened = mutableListOf<Pair<String, String>>()

    @Test
    fun providedOpenerReceivesUrlAndTitle() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLinkOpener provides { url, title -> opened += url to title }
            ) {
                val open = rememberLinkOpener()
                Button(onClick = { open("https://a.b/", "T") }) {
                    Text("Open")
                }
            }
        }

        composeTestRule.onNodeWithText("Open").performClick()

        composeTestRule.runOnIdle { assertThat(opened).containsExactly("https://a.b/" to "T") }
    }

    @Test
    fun dataSafetyPolicyOpensThroughTheProvidedOpener() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLinkOpener provides { url, title -> opened += url to title }
            ) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DataSafety(
                        report = DataSafetyReport(
                            packageName = "com.example",
                            entries = emptyList()
                        ),
                        privacyPolicyUrl = "https://example.com/policy"
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("Privacy policy").performScrollTo().performClick()

        composeTestRule.runOnIdle {
            assertThat(opened).containsExactly("https://example.com/policy" to "Privacy policy")
        }
    }
}

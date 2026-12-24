/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.aurora.gplayapi.model.Country
import com.aurora.store.data.availability.CountryAvailability
import com.aurora.store.tv.theme.Theme
import com.aurora.store.viewmodel.details.NotOnPlay
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class NotOnPlayPageTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun setPage(availability: CountryAvailability, onRetry: () -> Unit = {}) {
        composeTestRule.setContent {
            Theme {
                NotOnPlayPage(
                    notOnPlay = NotOnPlay("com.example.app", availability),
                    onRetry = onRetry
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun pressOnFocused(key: Key) {
        composeTestRule.onNode(isFocused()).performKeyInput { pressKey(key) }
        composeTestRule.waitForIdle()
    }

    @Test
    fun showsWhereTheAppIsOffered() {
        setPage(
            CountryAvailability.Found(
                countries = listOf(Country("US", "United States"), Country("IN", "India")),
                app = null
            )
        )

        composeTestRule.onNodeWithText("com.example.app").assertIsDisplayed()
        composeTestRule.onNodeWithText("Not offered in this account's country").assertIsDisplayed()
        composeTestRule.onNodeWithText("Available in 2 countries").assertIsDisplayed()
        composeTestRule.onNodeWithText("United States").assertIsDisplayed()
        composeTestRule.onNode(isFocused()).assert(hasText("United States"))
    }

    @Test
    fun longCountryListScrollsWithTheRemote() {
        setPage(
            CountryAvailability.Found(
                countries = (1..60).map { Country("X$it", "Region $it") },
                app = null
            )
        )

        repeat(30) { pressOnFocused(Key.DirectionDown) }

        composeTestRule.onNodeWithText("Region 60").assertIsDisplayed()
    }

    @Test
    fun failedLookupOffersRetry() {
        var retried = false
        setPage(CountryAvailability.Failed) { retried = true }

        composeTestRule.onNodeWithText("Google Play has no page for this app").assertIsDisplayed()
        composeTestRule.onNode(isFocused()).assert(hasText("Retry"))
        pressOnFocused(Key.DirectionCenter)

        assertThat(retried).isTrue()
    }

    @Test
    fun unlistedAppOffersRetry() {
        var retried = false
        setPage(CountryAvailability.NotListed) { retried = true }

        composeTestRule.onNodeWithText("Google Play has no page for this app").assertIsDisplayed()
        composeTestRule.onNode(isFocused()).assert(hasText("Retry"))
        pressOnFocused(Key.DirectionCenter)

        assertThat(retried).isTrue()
    }
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.details

import com.aurora.store.data.availability.CountryAvailability
import com.aurora.store.data.model.AppState
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class NotOnPlayTest {

    private val notListed = NotOnPlay("a.b", CountryAvailability.NotListed)
    private val error = AppState.Error("Google Play has no page for this app")

    @Test
    fun theNoPageAnswerShowingForThisAppIsKept() {
        assertThat(notOnPlayShown(notListed, error, "a.b")).isTrue()
    }

    @Test
    fun anotherAppsAnswerIsNotKept() {
        assertThat(notOnPlayShown(notListed, error, "c.d")).isFalse()
    }

    @Test
    fun anAnswerStillLoadingIsNotKept() {
        assertThat(notOnPlayShown(notListed, AppState.Loading, "a.b")).isFalse()
    }

    @Test
    fun anOrdinaryErrorIsNotKept() {
        assertThat(notOnPlayShown(null, error, "a.b")).isFalse()
    }
}

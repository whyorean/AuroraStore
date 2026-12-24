/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store

import com.aurora.store.compose.navigation.NavigationToken
import com.aurora.store.compose.navigation.Screen
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DeepLinkTest {

    @Test
    fun aDetailsLinkOpensThatApp() {
        assertThat(listingFor("details", "org.mozilla.firefox"))
            .isEqualTo(Screen.AppDetails("org.mozilla.firefox"))
    }

    @Test
    fun aBlankIdOpensNoListing() {
        assertThat(listingFor("details", "")).isNull()
        assertThat(listingFor("details", "   ")).isNull()
        assertThat(listingFor("details", null)).isNull()
        assertThat(listingFor("dev", "")).isNull()
    }

    @Test
    fun somethingThatIsNotAPackageNameOpensNoListing() {
        assertThat(listingFor("details", "not a package")).isNull()
        assertThat(listingFor("details", "firefox")).isNull()
        assertThat(listingFor("details", "org.mozilla..firefox")).isNull()
        assertThat(listingFor("details", "a".repeat(300) + ".b")).isNull()
    }

    @Test
    fun developerLinksOpenTheDeveloperOrPublisher() {
        assertThat(listingFor("dev", "5700313618786177705"))
            .isEqualTo(Screen.DevProfile("5700313618786177705"))
        assertThat(listingFor("developer", "Mozilla"))
            .isEqualTo(Screen.PublisherProfile("Mozilla"))
    }

    @Test
    fun onlyTheAppsOwnTokenIsAccepted() {
        val token = "0f3c1d8e-6a8b-4d2e-9a77-3c1b2e4f5a6d"
        assertThat(NavigationToken.matches(token, token)).isTrue()
        assertThat(NavigationToken.matches(token, null)).isFalse()
        assertThat(NavigationToken.matches(token, "")).isFalse()
        assertThat(NavigationToken.matches(token, token.uppercase())).isFalse()
    }

    @Test
    fun aSearchLinkOpensSearchWithItsQuery() {
        assertThat(searchFor(" signal ")).isEqualTo(Screen.Search("signal"))
    }

    @Test
    fun aSearchLinkWithoutAQueryOpensNoSearch() {
        assertThat(searchFor("")).isNull()
        assertThat(searchFor("   ")).isNull()
        assertThat(searchFor(null)).isNull()
    }

    @Test
    fun aLongQueryIsCut() {
        assertThat((searchFor("a".repeat(1000)) as Screen.Search).query).hasLength(100)
    }
}

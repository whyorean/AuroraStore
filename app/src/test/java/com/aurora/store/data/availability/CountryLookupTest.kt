/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.availability

import com.aurora.gplayapi.PlayException
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.Country
import com.google.common.truth.Truth.assertThat
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertThrows
import org.junit.Test

class CountryLookupTest {

    private val japan = Country("JP", "Japan")
    private val korea = Country("KR", "South Korea")
    private val app = App(packageName = "a.b")

    /** A region that answers with [countries] or throws [failure], and counts the asks. */
    private class FakeRegion(
        private val countries: List<Country> = emptyList(),
        private val failure: Throwable? = null,
        private val detailsFailure: Throwable? = null,
        private val app: App = App(packageName = "a.b"),
        private val stallCountries: Boolean = false,
        private val stallDetails: Boolean = false
    ) : RegionLookup {
        var countryCalls = 0
        var detailsCalls = 0

        override suspend fun countries(packageName: String): List<Country> {
            countryCalls++
            if (stallCountries) awaitCancellation()
            failure?.let { throw it }
            return countries
        }

        override suspend fun details(packageName: String): App {
            detailsCalls++
            if (stallDetails) awaitCancellation()
            detailsFailure?.let { throw it }
            return app
        }
    }

    private fun lookup(vararg regions: RegionLookup) = CountryLookup { regions.toList() }

    @Test
    fun theFirstRegionThatListsTheAppAnswers() = runBlocking {
        val first = FakeRegion(countries = listOf(japan), app = app)
        val second = FakeRegion(countries = listOf(korea))

        val result = lookup(first, second).lookup("a.b", withApp = true)

        assertThat(result).isEqualTo(CountryAvailability.Found(listOf(japan), app))
        assertThat(second.countryCalls).isEqualTo(0)
    }

    @Test
    fun notFoundAsksTheNextRegion() = runBlocking {
        val first = FakeRegion(failure = PlayException.NotFound())
        val second = FakeRegion(countries = listOf(korea))

        val result = lookup(first, second).lookup("a.b", withApp = false)

        assertThat(result).isEqualTo(CountryAvailability.Found(listOf(korea), null))
    }

    @Test
    fun notFoundEverywhereIsNotListed() = runBlocking {
        val result = lookup(
            FakeRegion(failure = PlayException.NotFound()),
            FakeRegion(failure = PlayException.NotFound())
        ).lookup("a.b", withApp = true)

        assertThat(result).isEqualTo(CountryAvailability.NotListed)
    }

    @Test
    fun anotherErrorIsFailed() = runBlocking {
        val second = FakeRegion(countries = listOf(korea))

        val result = lookup(FakeRegion(failure = PlayException.ServerError()), second)
            .lookup("a.b", withApp = true)

        assertThat(result).isEqualTo(CountryAvailability.Failed)
        assertThat(second.countryCalls).isEqualTo(0)
    }

    @Test
    fun cancellationIsNotAFailure() {
        val region = FakeRegion(failure = CancellationException("left the page"))

        assertThrows(CancellationException::class.java) {
            runBlocking { lookup(region).lookup("a.b", withApp = true) }
        }
    }

    @Test
    fun detailsFailureStillGivesTheCountries() = runBlocking {
        val region = FakeRegion(
            countries = listOf(japan),
            detailsFailure = PlayException.ServerError()
        )

        val result = lookup(region).lookup("a.b", withApp = true)

        assertThat(result).isEqualTo(CountryAvailability.Found(listOf(japan), null))
    }

    @Test
    fun withoutAppNoDetailsRequest() = runBlocking {
        val region = FakeRegion(countries = listOf(japan))

        val result = lookup(region).lookup("a.b", withApp = false)

        assertThat(result).isEqualTo(CountryAvailability.Found(listOf(japan), null))
        assertThat(region.detailsCalls).isEqualTo(0)
    }

    @Test
    fun aStalledRegionIsFailed() = runBlocking {
        val second = FakeRegion(countries = listOf(korea))
        val lookup = CountryLookup(timeoutMillis = 50) {
            listOf(FakeRegion(stallCountries = true), second)
        }

        assertThat(lookup.lookup("a.b", withApp = true)).isEqualTo(CountryAvailability.Failed)
        assertThat(second.countryCalls).isEqualTo(0)
    }

    @Test
    fun stalledDetailsStillGiveTheCountries() = runBlocking {
        val lookup = CountryLookup(timeoutMillis = 50) {
            listOf(FakeRegion(countries = listOf(japan), stallDetails = true))
        }

        assertThat(lookup.lookup("a.b", withApp = true))
            .isEqualTo(CountryAvailability.Found(listOf(japan), null))
    }

    @Test
    fun aUsRegionNeedsNoFallback() {
        assertThat(needsUsFallback("US")).isFalse()
        assertThat(needsUsFallback("us")).isFalse()
    }

    @Test
    fun aLocaleWithoutCountryStillFallsBack() {
        assertThat(needsUsFallback("")).isTrue()
        assertThat(needsUsFallback("IN")).isTrue()
    }

    @Test
    fun flagsComeFromTheCode() {
        assertThat(flagEmoji("JP")).isEqualTo("\uD83C\uDDEF\uD83C\uDDF5")
        assertThat(flagEmoji("jp")).isEqualTo("\uD83C\uDDEF\uD83C\uDDF5")
        assertThat(flagEmoji("")).isEmpty()
        assertThat(flagEmoji("J1")).isEmpty()
        assertThat(flagEmoji("JPN")).isEmpty()
    }
}

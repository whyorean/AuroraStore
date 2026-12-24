/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.availability

import com.aurora.gplayapi.PlayException
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.Country
import com.aurora.gplayapi.web.WebPlayClient
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

sealed interface CountryAvailability {
    data class Found(val countries: List<Country>, val app: App?) : CountryAvailability

    /** No region asked has a page for the app. */
    data object NotListed : CountryAvailability

    data object Failed : CountryAvailability
}

/** One Play region to ask. */
interface RegionLookup {
    suspend fun countries(packageName: String): List<Country>
    suspend fun details(packageName: String): App
}

class WebRegionLookup(private val client: WebPlayClient) : RegionLookup {
    override suspend fun countries(packageName: String): List<Country> =
        client.apps.availableCountries(packageName)

    override suspend fun details(packageName: String): App = client.apps.details(packageName)
}

private const val REQUEST_TIMEOUT_MILLIS = 8_000L

/**
 * Play answers the country list from the asking region only, and an app it doesn't offer
 * there looks exactly like an unknown one ([PlayException.NotFound]). So [regions] is the
 * user's own region first, then a fallback, and the first region that lists the app wins.
 * A request that takes longer than [timeoutMillis] counts as failed.
 */
class CountryLookup(
    private val timeoutMillis: Long = REQUEST_TIMEOUT_MILLIS,
    private val regions: () -> List<RegionLookup>
) {

    suspend fun lookup(packageName: String, withApp: Boolean): CountryAvailability {
        for (region in regions()) {
            val countries = try {
                withTimeout(timeoutMillis) { region.countries(packageName) }
            } catch (_: TimeoutCancellationException) {
                return CountryAvailability.Failed
            } catch (e: CancellationException) {
                throw e
            } catch (_: PlayException.NotFound) {
                continue
            } catch (_: Exception) {
                return CountryAvailability.Failed
            }
            val app = if (withApp) appOrNull(region, packageName) else null
            return CountryAvailability.Found(countries, app)
        }
        return CountryAvailability.NotListed
    }

    private suspend fun appOrNull(region: RegionLookup, packageName: String): App? = try {
        withTimeout(timeoutMillis) { region.details(packageName) }
    } catch (_: TimeoutCancellationException) {
        null
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

/** The US region is the fallback, so a US locale has nothing more to ask. */
fun needsUsFallback(country: String): Boolean = !country.equals("US", ignoreCase = true)

private const val REGIONAL_INDICATOR_A = 0x1F1E6

fun flagEmoji(code: String): String {
    if (code.length != 2 || code.any { it !in 'A'..'Z' && it !in 'a'..'z' }) return ""
    return code.uppercase().fold(StringBuilder()) { flag, letter ->
        flag.appendCodePoint(REGIONAL_INDICATOR_A + (letter - 'A'))
    }.toString()
}

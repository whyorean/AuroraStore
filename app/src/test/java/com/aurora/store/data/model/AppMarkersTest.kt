/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.model

import com.aurora.extensions.averageRating
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.Rating
import com.google.common.truth.Truth.assertThat
import java.util.Locale
import org.junit.Test

class AppMarkersTest {

    private val markers = AppMarkers(
        installed = setOf("com.example.installed", "com.example.updatable"),
        updatable = setOf("com.example.updatable", "com.example.removed")
    )

    @Test
    fun anInstalledAppIsMarkedInstalled() {
        assertThat(markers.markerFor("com.example.installed")).isEqualTo(AppMarker.INSTALLED)
    }

    @Test
    fun anUpdateWinsOverInstalled() {
        assertThat(markers.markerFor("com.example.updatable")).isEqualTo(AppMarker.UPDATE)
    }

    @Test
    fun anUpdateForAnAppNoLongerInstalledShowsNothing() {
        assertThat(markers.markerFor("com.example.removed")).isNull()
    }

    @Test
    fun anAppTheUserDoesNotHaveShowsNothing() {
        assertThat(markers.markerFor("com.example.other")).isNull()
        assertThat(AppMarkers().markerFor("com.example.installed")).isNull()
    }

    @Test
    fun theRatingFollowsTheLocale() {
        val app = App(packageName = "a", rating = Rating(average = 4.26f))

        assertThat(app.averageRating(Locale.US)).isEqualTo("4.3")
        assertThat(app.averageRating(Locale.GERMANY)).isEqualTo("4,3")
    }

    @Test
    fun playsLabelStandsInForAMissingAverage() {
        val app = App(packageName = "a", labeledRating = "4.0")

        assertThat(app.averageRating(Locale.GERMANY)).isEqualTo("4,0")
    }

    @Test
    fun noRatingIsNull() {
        assertThat(App(packageName = "a").averageRating(Locale.US)).isNull()
        assertThat(App(packageName = "a", labeledRating = "0.0").averageRating(Locale.US)).isNull()
    }
}

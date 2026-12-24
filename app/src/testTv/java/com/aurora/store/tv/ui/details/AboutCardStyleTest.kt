/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.AppDependencies
import com.aurora.store.R
import com.aurora.store.data.model.Report
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AboutCardStyleTest {

    private val app = App(packageName = "org.videolan.vlc", developerName = "Videolabs")

    private fun style(
        card: AboutCard,
        app: App = this.app,
        report: Report? = null,
        privacyEnabled: Boolean = true,
        gmsVerdict: Int = R.string.details_compatibility_gms_required_title
    ) = aboutCardStyle(card, app, report, privacyEnabled, gmsVerdict)

    @Test
    fun noTrackersIsGoodAndCountsZero() {
        val style = style(AboutCard.PRIVACY, report = Report(id = 7, trackers = emptyList()))

        assertThat(style).isEqualTo(AboutCardStyle(tone = AboutTone.GOOD, figure = "0"))
    }

    @Test
    fun trackersWarnWithTheirCount() {
        val style = style(AboutCard.PRIVACY, report = Report(id = 7, trackers = listOf(1, 2)))

        assertThat(style).isEqualTo(AboutCardStyle(tone = AboutTone.WARNING, figure = "2"))
    }

    @Test
    fun privacyWithoutAReportStaysNeutral() {
        val neutral = AboutCardStyle()
        assertThat(style(AboutCard.PRIVACY, report = null)).isEqualTo(neutral)
        assertThat(style(AboutCard.PRIVACY, report = Report())).isEqualTo(neutral)
        assertThat(
            style(AboutCard.PRIVACY, report = Report(id = 7), privacyEnabled = false)
        ).isEqualTo(neutral)
    }

    @Test
    fun compatibilityToneFollowsTheVerdict() {
        val needsGms = App(
            packageName = "com.example",
            dependencies = AppDependencies(dependentPackages = listOf("com.google.android.gms"))
        )
        fun tone(app: App, verdict: Int) =
            style(AboutCard.COMPATIBILITY, app, gmsVerdict = verdict).tone

        assertThat(tone(app, R.string.details_compatibility_gms_required_title))
            .isEqualTo(AboutTone.GOOD)
        assertThat(tone(needsGms, R.string.details_compatibility_gms_used_title))
            .isEqualTo(AboutTone.GOOD)
        assertThat(tone(needsGms, R.string.details_compatibility_microg_title))
            .isEqualTo(AboutTone.WARNING)
        assertThat(tone(needsGms, R.string.details_compatibility_gms_required_title))
            .isEqualTo(AboutTone.BAD)
    }

    @Test
    fun permissionsShowTheirCount() {
        val withPermissions = App(
            packageName = "com.example",
            permissions = mutableListOf("android.permission.INTERNET", "android.permission.CAMERA")
        )

        assertThat(style(AboutCard.PERMISSIONS, withPermissions).figure).isEqualTo("2")
        assertThat(style(AboutCard.PERMISSIONS).figure).isNull()
    }

    @Test
    fun developerShowsTheirInitial() {
        assertThat(style(AboutCard.DEVELOPER).monogram).isEqualTo("V")
        assertThat(
            style(AboutCard.DEVELOPER, App(packageName = "x", developerName = "  ")).monogram
        ).isNull()
    }
}

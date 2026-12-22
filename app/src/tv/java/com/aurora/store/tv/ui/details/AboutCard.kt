/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import com.aurora.extensions.requiresGMS
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.data.model.Report

enum class AboutCard {
    WHATS_NEW,
    DESCRIPTION,
    PERMISSIONS,
    PRIVACY,
    DATA_SAFETY,
    COMPATIBILITY,
    DEVELOPER,
    MORE_INFO
}

internal fun aboutCards(app: App, hasDataSafety: Boolean): List<AboutCard> =
    AboutCard.entries.filter { card ->
        when (card) {
            AboutCard.WHATS_NEW -> app.changes.isNotBlank()
            AboutCard.DATA_SAFETY -> hasDataSafety
            else -> true
        }
    }

enum class AboutTone { NEUTRAL, GOOD, WARNING, BAD }

/** How a card dresses its status: a colour, a big figure and, for a developer, their initial. */
internal data class AboutCardStyle(
    val tone: AboutTone = AboutTone.NEUTRAL,
    val figure: String? = null,
    val monogram: String? = null
)

/** [gmsVerdict] is the title gmsVerdict gives the app, read only when it needs Google Play services. */
internal fun aboutCardStyle(
    card: AboutCard,
    app: App,
    privacyReport: Report?,
    privacyEnabled: Boolean,
    gmsVerdict: Int
): AboutCardStyle = when (card) {
    AboutCard.PERMISSIONS -> AboutCardStyle(
        figure = app.permissions.size.takeIf { it > 0 }?.toString()
    )
    AboutCard.PRIVACY -> privacyStyle(privacyReport, privacyEnabled)
    AboutCard.COMPATIBILITY -> AboutCardStyle(
        tone = when {
            !app.requiresGMS() -> AboutTone.GOOD
            gmsVerdict == R.string.details_compatibility_gms_used_title -> AboutTone.GOOD
            gmsVerdict == R.string.details_compatibility_microg_title -> AboutTone.WARNING
            else -> AboutTone.BAD
        }
    )
    AboutCard.DEVELOPER -> AboutCardStyle(monogram = initial(app.developerName))
    else -> AboutCardStyle()
}

private fun privacyStyle(report: Report?, enabled: Boolean): AboutCardStyle {
    // An id of -1 is a report still on its way
    if (!enabled || report == null || report.id == -1) return AboutCardStyle()
    val trackers = report.trackers.size
    return AboutCardStyle(
        tone = if (trackers == 0) AboutTone.GOOD else AboutTone.WARNING,
        figure = trackers.toString()
    )
}

private fun initial(name: String): String? {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return null
    return String(Character.toChars(trimmed.codePointAt(0))).uppercase()
}

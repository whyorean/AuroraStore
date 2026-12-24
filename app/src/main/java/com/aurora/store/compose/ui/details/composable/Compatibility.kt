/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.details.composable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.store.R
import com.aurora.store.compose.composable.Info
import com.aurora.store.compose.composable.SectionHeader
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.theme.successColor
import com.aurora.store.compose.theme.warningColor
import com.aurora.store.data.model.PlexusState
import com.aurora.store.data.model.Scores

/**
 * Composable to display app compatibility rating from Plexus, supposed to be used as a part
 * of the Column with proper vertical arrangement spacing in the AppDetailsScreen.
 * @param needsGms Whether this app needs Google Play Services to work properly
 * @param plexusScores Scores from the Plexus, null when the app has no report
 * @param plexusState Whether the Plexus lookup is still running, done or failed
 * @param showScores Whether Plexus is looked up at all (Settings > Security > Privacy reports)
 */
@Composable
fun Compatibility(
    needsGms: Boolean,
    plexusScores: Scores? = null,
    plexusState: PlexusState = PlexusState.LOADED,
    showScores: Boolean = true
) {
    SectionHeader(
        title = stringResource(R.string.details_compatibility_title),
        subtitle = if (showScores) stringResource(R.string.plexus_powered) else null
    )

    if (!needsGms) {
        Info(
            painter = painterResource(R.drawable.ic_check_circle),
            titleColor = successColor,
            title = AnnotatedString(
                text = stringResource(R.string.details_compatibility_gms_not_required_title)
            ),
            description = AnnotatedString(
                text = stringResource(R.string.details_compatibility_gms_not_required_subtitle)
            )
        )

        // Nothing more to show
        return
    }

    val (title, subtitle) = gmsVerdict(plexusScores, plexusState, showScores)
    val works = title == R.string.details_compatibility_gms_used_title
    val icon = if (works) R.drawable.ic_check_circle else R.drawable.ic_disclaimer
    Info(
        painter = painterResource(icon),
        titleColor = if (works) successColor else warningColor,
        title = AnnotatedString(text = stringResource(title)),
        description = AnnotatedString(text = stringResource(subtitle))
    )

    if (!showScores) return

    val scoresStatus = mapOf(
        R.string.details_compatibility_no_gms to plexusScores?.aosp,
        R.string.details_compatibility_microg to plexusScores?.microG
    )
    scoresStatus.forEach { (rowTitle, rating) ->
        val status = when (plexusState) {
            PlexusState.LOADING -> R.string.plexus_progress
            PlexusState.FAILED -> R.string.details_compatibility_reports_failed
            PlexusState.LOADED -> rating?.status ?: R.string.details_compatibility_status_no_reports
        }
        Info(
            painter = painterResource(R.drawable.ic_android),
            title = AnnotatedString(text = stringResource(rowTitle)),
            description = AnnotatedString(text = stringResource(status))
        )
    }
}

/** Title and subtitle string resources for how an app that needs Google services runs without them. */
internal fun gmsVerdict(
    plexusScores: Scores?,
    plexusState: PlexusState,
    showScores: Boolean
): Pair<Int, Int> {
    val reported = showScores && plexusState == PlexusState.LOADED
    val aosp = plexusScores?.aosp?.status.takeIf { reported }
    val microG = plexusScores?.microG?.status.takeIf { reported }
    return when {
        aosp == R.string.details_compatibility_status_compatible ->
            R.string.details_compatibility_gms_used_title to
                R.string.details_compatibility_gms_used_subtitle

        microG == R.string.details_compatibility_status_compatible ||
            microG == R.string.details_compatibility_status_limited ->
            R.string.details_compatibility_microg_title to
                R.string.details_compatibility_microg_subtitle

        else ->
            R.string.details_compatibility_gms_required_title to
                R.string.details_compatibility_gms_required_subtitle
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun CompatibilityPreview() {
    Column(
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
    ) {
        Compatibility(needsGms = true)
    }
}

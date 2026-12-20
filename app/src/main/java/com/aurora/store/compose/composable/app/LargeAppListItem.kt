/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable.app

import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.unit.dp
import com.aurora.extensions.averageRating
import com.aurora.extensions.requiresGMS
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.compose.composable.AppIcon
import com.aurora.store.compose.composable.AuroraListItem
import com.aurora.store.compose.composition.LocalAppMarkers
import com.aurora.store.compose.preview.AppPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.theme.successColor
import com.aurora.store.compose.ui.details.composable.compactCount
import com.aurora.store.data.model.AppMarker

@Composable
fun LargeAppListItem(
    modifier: Modifier = Modifier,
    app: App,
    rank: Int? = null,
    showDeveloper: Boolean = true,
    onClick: () -> Unit = {}
) {
    val marker = LocalAppMarkers.current.markerFor(app.packageName)

    AuroraListItem(
        modifier = modifier,
        headline = app.displayName,
        supporting = app.developerName.takeIf { showDeveloper },
        tertiary = if (marker == null) appFacts(app) else null,
        headlineStyle = MaterialTheme.typography.bodyMedium,
        supportingMaxLines = 1,
        tertiaryMaxLines = 2,
        onClick = onClick,
        verticalPadding = dimensionResource(R.dimen.spacing_small),
        leading = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(
                    dimensionResource(R.dimen.spacing_small)
                )
            ) {
                if (rank != null) {
                    val rankStyle = MaterialTheme.typography.labelLarge
                    Text(
                        modifier = Modifier.widthIn(
                            min = with(LocalDensity.current) {
                                (rankStyle.fontSize * 1.5f).toDp()
                            }
                        ),
                        text = rank.toString(),
                        style = rankStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
                AppIcon(
                    model = app.iconArtwork.url,
                    modifier = Modifier.requiredSize(dimensionResource(R.dimen.icon_size_medium))
                )
            }
        },
        below = marker?.let {
            {
                AppMarkerChip(
                    modifier = Modifier.padding(top = dimensionResource(R.dimen.spacing_xsmall)),
                    marker = it
                )
            }
        }
    )
}

@Composable
fun AppMarkerChip(marker: AppMarker, modifier: Modifier = Modifier) {
    val color = if (marker == AppMarker.UPDATE) {
        MaterialTheme.colorScheme.primary
    } else {
        successColor
    }
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = color,
        border = BorderStroke(1.dp, color)
    ) {
        Text(
            modifier = Modifier.padding(
                horizontal = dimensionResource(R.dimen.spacing_small),
                vertical = 2.dp
            ),
            text = stringResource(marker.label),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

val AppMarker.label: Int
    get() = when (this) {
        AppMarker.INSTALLED -> R.string.title_installed
        AppMarker.UPDATE -> R.string.app_marker_update
    }

@Composable
private fun appFacts(app: App): String {
    val configuration = LocalConfiguration.current
    val locale = LocalLocale.current.platformLocale
    return buildList {
        app.averageRating(locale)?.let { add("$it★") }
        if (app.size > 0) {
            add(Formatter.formatShortFileSize(LocalContext.current, app.size))
        } else {
            compactCount(app.installs, configuration)
                ?.let { add(stringResource(R.string.details_downloads, it)) }
        }
        // A free app fetched anonymously may not say it is free; a paid one always has a price
        if (!app.isFree && app.price.isNotBlank()) add(app.price)
        if (app.containsAds) add(stringResource(R.string.details_contains_ads))
        if (app.requiresGMS()) add(stringResource(R.string.details_gsf_dependent))
    }.joinToString(separator = "  •  ")
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
fun LargeAppListItemPreview(@PreviewParameter(AppPreviewProvider::class) app: App) {
    LargeAppListItem(app = app, rank = 1)
}

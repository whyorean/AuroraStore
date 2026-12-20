/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.details.composable

import android.text.format.Formatter
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.compose.composable.VersionChangeText
import com.aurora.store.compose.composable.app.AnimatedAppIcon
import com.aurora.store.compose.composable.offersNoVersion
import com.aurora.store.compose.preview.AppPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.data.model.AppState
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.util.CommonUtil
import java.text.NumberFormat

/**
 * Composable to display basic app details, supposed to be used as a part
 * of the Column with proper vertical arrangement spacing in the AppDetailsScreen.
 * @param app App to show details about
 * @param state State of the app
 * @param downloadStatus Status of the app's download, to tell a failed one from a finished one
 * @param onNavigateToDetailsDevProfile Callback when the developer name is tapped
 */
@Composable
fun Details(
    app: App,
    state: AppState = AppState.Unavailable,
    downloadStatus: DownloadStatus? = null,
    onNavigateToDetailsDevProfile: (developerName: String) -> Unit = {}
) {
    val context = LocalContext.current
    val versionName = if (state is AppState.Installed) state.versionName else app.versionName
    val versionCode = if (state is AppState.Installed) state.versionCode else app.versionCode
    val speed = if (state is AppState.Downloading) state.speed else 0
    val timeRemaining = if (state is AppState.Downloading) state.timeRemaining else 0

    val milestone = progressMilestone(state, downloadStatus)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = dimensionResource(R.dimen.margin_page),
                vertical = dimensionResource(R.dimen.spacing_medium)
            )
    ) {
        Box(
            modifier = Modifier.clearAndSetSemantics {
                if (milestone != null) {
                    contentDescription = milestone
                    liveRegion = LiveRegionMode.Polite
                }
            }
        ) {
            AnimatedAppIcon(
                modifier = Modifier.requiredSize(dimensionResource(R.dimen.icon_size_large)),
                iconUrl = app.iconArtwork.url,
                inProgress = state.inProgress(),
                progress = state.progress(),
                shape = MaterialTheme.shapes.large
            )
        }
        Column(modifier = Modifier.padding(horizontal = dimensionResource(R.dimen.spacing_small))) {
            Text(
                modifier = Modifier.semantics { heading() },
                text = app.displayName,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                // No 48 dp touch target: it spreads the name, developer and version apart
                modifier = Modifier
                    .clickable(
                        role = Role.Button,
                        onClick = { onNavigateToDetailsDevProfile(app.developerName) }
                    ),
                text = app.developerName,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.primary
            )
            AnimatedContent(targetState = state::class) { cState ->
                if (cState == AppState.Updatable::class) {
                    VersionChangeText(
                        packageName = app.packageName,
                        versionName = versionName,
                        versionCode = versionCode
                    )
                    return@AnimatedContent
                }

                val status = when (cState) {
                    AppState.Downloading::class -> {
                        "${Formatter.formatShortFileSize(context, speed)}/s" +
                            ", " + CommonUtil.getETAString(context, timeRemaining)
                    }

                    AppState.Installing::class -> stringResource(R.string.action_installing)

                    AppState.Queued::class -> stringResource(R.string.status_queued)

                    AppState.Purchasing::class ->
                        stringResource(R.string.preparing_to_download)

                    AppState.Verifying::class ->
                        stringResource(R.string.verifying_downloads)

                    else -> stringResource(R.string.version, versionName, versionCode)
                        .takeUnless { offersNoVersion(versionCode) }
                }
                if (status != null) {
                    Text(style = MaterialTheme.typography.bodySmall, text = status)
                }
            }
        }
    }
}

@Composable
private fun progressMilestone(state: AppState, downloadStatus: DownloadStatus?): String? {
    var sawProgress by remember { mutableStateOf(false) }
    LaunchedEffect(state) { if (state.inProgress()) sawProgress = true }
    val locale = LocalLocale.current.platformLocale
    return when (state) {
        AppState.Queued -> stringResource(R.string.status_queued)
        AppState.Purchasing -> stringResource(R.string.preparing_to_download)
        AppState.Verifying -> stringResource(R.string.verifying_downloads)
        is AppState.Installing -> stringResource(R.string.action_installing)
        is AppState.Downloading -> {
            val quarter = (state.progress / QUARTER).toInt() * QUARTER
            stringResource(
                R.string.details_downloading_percent,
                NumberFormat.getPercentInstance(locale).format(quarter / 100.0)
            )
        }

        is AppState.Installed -> if (sawProgress) {
            stringResource(R.string.status_installed)
        } else {
            null
        }

        else -> when {
            !sawProgress -> null
            downloadStatus == DownloadStatus.FAILED -> stringResource(R.string.download_failed)
            downloadStatus == DownloadStatus.CANCELLED ->
                stringResource(R.string.details_download_canceled)
            else -> null
        }
    }
}

private const val QUARTER = 25

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun DetailsPreview(@PreviewParameter(AppPreviewProvider::class) app: App) {
    Column(
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
    ) {
        Details(app = app)
    }
}

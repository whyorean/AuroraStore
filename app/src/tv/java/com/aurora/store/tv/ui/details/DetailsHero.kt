/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.compose.composable.app.AnimatedAppIcon
import com.aurora.store.compose.composable.offersNoVersion
import com.aurora.store.compose.theme.warningColor
import com.aurora.store.data.model.AppState
import kotlinx.coroutines.android.awaitFrame

@Composable
fun DetailsHero(
    app: App,
    state: AppState,
    favourite: Boolean,
    canUninstall: Boolean,
    onInstall: () -> Unit,
    onCancel: () -> Unit,
    onOpen: () -> Unit,
    onUninstall: () -> Unit,
    onFavourite: () -> Unit,
    onMore: (() -> Unit)?,
    onOpenSpoof: () -> Unit,
    mainActionFocus: FocusRequester,
    modifier: Modifier = Modifier,
    collapsed: Boolean = false
) {
    var focusPending by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        if (!focusPending) return@LaunchedEffect
        awaitFrame()
        focusPending = runCatching { mainActionFocus.requestFocus() }.isFailure
    }

    val mainAction = @Composable {
        InstallButton(
            state = state,
            onInstall = onInstall,
            onCancel = onCancel,
            onOpen = onOpen,
            modifier = Modifier.focusRequester(mainActionFocus)
        )
    }

    if (collapsed) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(
                    horizontal = dimensionResource(R.dimen.tv_content_padding),
                    vertical = dimensionResource(R.dimen.spacing_medium)
                ),
            horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_large)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedAppIcon(
                modifier = Modifier.size(48.dp),
                iconUrl = app.iconArtwork.url,
                progress = state.progress(),
                inProgress = state.inProgress()
            )
            Text(
                text = app.displayName,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            mainAction()
        }
        return
    }

    Box(modifier = modifier.fillMaxSize()) {
        Banner(app = app, modifier = Modifier.matchParentSize())

        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth(0.55f)
                .padding(horizontal = dimensionResource(R.dimen.tv_screen_padding)),
            verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(
                    dimensionResource(R.dimen.spacing_large)
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedAppIcon(
                    modifier = Modifier.size(dimensionResource(R.dimen.tv_detail_icon_size)),
                    iconUrl = app.iconArtwork.url,
                    progress = state.progress(),
                    inProgress = state.inProgress()
                )
                Column {
                    Text(
                        text = app.displayName,
                        style = MaterialTheme.typography.displaySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = app.developerName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            val facts = heroFacts(app).mapNotNull { heroFactLabel(it) }
            if (facts.isNotEmpty()) {
                Text(
                    text = facts.joinToString("  •  "),
                    style = MaterialTheme.typography.bodyLarge
                )
            }

            if (app.shortDescription.isNotBlank()) {
                Text(
                    text = app.shortDescription,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val status = statusText(app.versionName, app.versionCode, state)
            if (status != null) {
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                NoVersionNotice(onOpenSpoof = onOpenSpoof)
            }

            Row(
                modifier = Modifier.padding(top = dimensionResource(R.dimen.spacing_small)),
                horizontalArrangement = Arrangement.spacedBy(
                    dimensionResource(R.dimen.spacing_medium)
                )
            ) {
                mainAction()
                val label = installButtonLabel(state)
                if (canUninstall && (label == InstallLabel.OPEN || label == InstallLabel.UPDATE)) {
                    OutlinedButton(onClick = onUninstall) {
                        Text(stringResource(R.string.action_uninstall))
                    }
                }
                FavouriteButton(favourite = favourite, onClick = onFavourite)
                onMore?.let { more ->
                    OutlinedButton(onClick = more) {
                        Icon(
                            painter = painterResource(R.drawable.ic_more_vert),
                            contentDescription = null
                        )
                        Spacer(Modifier.width(dimensionResource(R.dimen.spacing_small)))
                        Text(stringResource(R.string.title_more))
                    }
                }
            }
        }
    }
}

@Composable
private fun FavouriteButton(favourite: Boolean, onClick: () -> Unit) {
    val stateLabel = stringResource(
        if (favourite) R.string.favorite_state_on else R.string.favorite_state_off
    )
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.semantics { stateDescription = stateLabel }
    ) {
        Icon(
            painter = painterResource(
                if (favourite) R.drawable.ic_favorite_checked else R.drawable.ic_favorite_unchecked
            ),
            contentDescription = null
        )
        Spacer(Modifier.width(dimensionResource(R.dimen.spacing_small)))
        Text(stringResource(R.string.action_favourite))
    }
}

private const val BANNER_ASPECT_RATIO = 1024f / 500f

/** Play's image server sends half the banner's size unless the URL asks for one. */
internal fun bannerUrl(url: String, width: Int): String = "${url.substringBefore('=')}=w$width-rw"

@Composable
private fun Banner(app: App, modifier: Modifier = Modifier) {
    val background = MaterialTheme.colorScheme.background
    if (app.coverArtwork.url.isBlank()) {
        Box(
            modifier = modifier.background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                        background
                    ),
                    start = Offset(Float.POSITIVE_INFINITY, 0f),
                    end = Offset(0f, Float.POSITIVE_INFINITY)
                )
            )
        )
        return
    }

    BoxWithConstraints(modifier = modifier) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(bannerUrl(app.coverArtwork.url, constraints.maxWidth))
                .crossfade(true)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .testTag("heroBanner")
                .fillMaxWidth()
                .aspectRatio(BANNER_ASPECT_RATIO)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.horizontalGradient(
                            0f to background,
                            0.3f to background.copy(alpha = 0.95f),
                            0.55f to background.copy(alpha = 0.75f),
                            0.85f to Color.Transparent
                        )
                    )
                    drawRect(
                        Brush.verticalGradient(
                            0.6f to Color.Transparent,
                            1f to background
                        )
                    )
                }
        )
    }
}

/** Null when Play offers no version to show, which [NoVersionNotice] explains instead. */
@Composable
internal fun statusText(versionName: String, versionCode: Long, state: AppState): String? =
    when (state) {
        is AppState.Downloading -> "${state.progress.toInt()}%"
        is AppState.Installing -> stringResource(R.string.action_installing)
        is AppState.Queued -> stringResource(R.string.status_queued)
        is AppState.Purchasing -> stringResource(R.string.preparing_to_download)
        is AppState.Verifying -> stringResource(R.string.verifying_downloads)
        else -> stringResource(R.string.version, versionName, versionCode)
            .takeUnless { offersNoVersion(versionCode) }
    }

@Composable
private fun NoVersionNotice(onOpenSpoof: () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_disclaimer),
            contentDescription = null,
            tint = warningColor,
            modifier = Modifier.size(24.dp)
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small))
        ) {
            Text(
                text = stringResource(R.string.toast_app_unavailable),
                style = MaterialTheme.typography.titleMedium,
                color = warningColor
            )
            Text(
                text = stringResource(R.string.no_version_offered),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            OutlinedButton(onClick = onOpenSpoof) {
                Text(stringResource(R.string.title_spoof_manager))
            }
        }
    }
}

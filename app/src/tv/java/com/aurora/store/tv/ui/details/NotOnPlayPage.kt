/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aurora.gplayapi.model.Country
import com.aurora.store.R
import com.aurora.store.compose.composable.AppIcon
import com.aurora.store.compose.composable.AuroraButton
import com.aurora.store.compose.theme.warningColor
import com.aurora.store.compose.ui.details.composable.rememberPagelessApp
import com.aurora.store.data.availability.CountryAvailability
import com.aurora.store.data.availability.flagEmoji
import com.aurora.store.viewmodel.details.NotOnPlay
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.flow.first

private val CountryWidth = 200.dp
private val CountryHeight = 40.dp

@Composable
internal fun NotOnPlayPage(
    notOnPlay: NotOnPlay,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val availability = notOnPlay.availability
    val countries = (availability as? CountryAvailability.Found)?.countries.orEmpty()
    val firstFocus = remember { FocusRequester() }
    val gridState = rememberLazyGridState()
    LaunchedEffect(availability) {
        if (countries.isEmpty()) {
            awaitFrame()
        } else {
            // A grid makes its items as it lays out, which comes after the first frame
            snapshotFlow { gridState.layoutInfo.visibleItemsInfo.isNotEmpty() }.first { it }
        }
        runCatching { firstFocus.requestFocus() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(
                horizontal = dimensionResource(R.dimen.tv_screen_padding),
                vertical = dimensionResource(R.dimen.tv_content_padding)
            ),
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_large))
    ) {
        PagelessHeader(notOnPlay)
        Verdict(availability, onRetry, firstFocus)
        if (countries.isNotEmpty()) {
            Text(
                text = pluralStringResource(
                    R.plurals.details_available_countries,
                    countries.size,
                    countries.size
                ),
                style = MaterialTheme.typography.titleMedium
            )
            LazyVerticalGrid(
                columns = GridCells.Adaptive(CountryWidth),
                state = gridState,
                contentPadding = PaddingValues(bottom = dimensionResource(R.dimen.spacing_large)),
                horizontalArrangement = Arrangement.spacedBy(
                    dimensionResource(R.dimen.spacing_small)
                ),
                verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small))
            ) {
                itemsIndexed(countries, key = { _, country -> country.code }) { index, country ->
                    CountryTile(
                        country = country,
                        modifier = if (index == 0) Modifier.focusRequester(firstFocus) else Modifier
                    )
                }
            }
        }
    }
}

@Composable
private fun PagelessHeader(notOnPlay: NotOnPlay) {
    val (name, icon) = rememberPagelessApp(notOnPlay.packageName, notOnPlay.availability)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_large))
    ) {
        AppIcon(
            model = icon,
            modifier = Modifier.size(dimensionResource(R.dimen.tv_detail_icon_size)),
            shape = MaterialTheme.shapes.large
        )
        Column {
            Text(
                text = name ?: notOnPlay.packageName,
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (name != null) {
                Text(
                    text = notOnPlay.packageName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun Verdict(
    availability: CountryAvailability,
    onRetry: () -> Unit,
    retryFocus: FocusRequester
) {
    val inCountry = availability is CountryAvailability.Found
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
    ) {
        Icon(
            painter = painterResource(
                if (inCountry) R.drawable.ic_public_off else R.drawable.ic_disclaimer
            ),
            contentDescription = null,
            tint = warningColor,
            modifier = Modifier.size(28.dp)
        )
        Column(modifier = Modifier.widthIn(max = 640.dp)) {
            Text(
                text = stringResource(
                    if (inCountry) R.string.details_not_in_country else R.string.details_not_on_play
                ),
                style = MaterialTheme.typography.titleLarge,
                color = warningColor
            )
            if (!inCountry) {
                Text(
                    text = stringResource(R.string.details_not_on_play_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
    if (availability == CountryAvailability.Failed) {
        AuroraButton(onClick = onRetry, modifier = Modifier.focusRequester(retryFocus)) {
            Text(stringResource(R.string.action_retry))
        }
    }
}

@Composable
private fun CountryTile(country: Country, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val colors = MaterialTheme.colorScheme
    val flag = flagEmoji(country.code)
    Row(
        modifier = modifier
            .height(CountryHeight)
            .semantics(mergeDescendants = true) {}
            .focusable(interactionSource = interactionSource)
            .background(
                if (focused) colors.onSurface else colors.surfaceVariant.copy(alpha = 0.4f),
                CircleShape
            )
            .padding(horizontal = dimensionResource(R.dimen.spacing_medium)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small))
    ) {
        if (flag.isNotEmpty()) {
            Text(text = flag, modifier = Modifier.clearAndSetSemantics {})
        }
        Text(
            text = country.name,
            style = MaterialTheme.typography.bodyMedium,
            color = if (focused) colors.inverseOnSurface else colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

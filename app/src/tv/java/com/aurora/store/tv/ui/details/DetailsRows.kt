/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Card
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.aurora.gplayapi.model.Artwork
import com.aurora.gplayapi.model.Review
import com.aurora.store.R

private val ScreenshotHeight = 180.dp
private val CardHeight = 180.dp
private val AboutCardHeight = 120.dp

internal fun screenshotWidth(artwork: Artwork, height: Dp = ScreenshotHeight): Dp {
    val aspect = if (artwork.width > 0 && artwork.height > 0) {
        artwork.width.toFloat() / artwork.height
    } else {
        16f / 9f
    }
    return height * aspect
}

@Composable
private fun DetailsRow(title: String, content: LazyListScope.() -> Unit) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(
                start = dimensionResource(R.dimen.tv_screen_padding),
                bottom = dimensionResource(R.dimen.spacing_small)
            )
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium)),
            contentPadding = PaddingValues(
                horizontal = dimensionResource(R.dimen.tv_screen_padding)
            ),
            content = content
        )
    }
}

internal fun LazyListScope.screenshotsRow(screenshots: List<Artwork>, onOpen: (Int) -> Unit) {
    if (screenshots.isEmpty()) return
    item(key = "screenshots") {
        val context = LocalContext.current
        DetailsRow(title = stringResource(R.string.details_screenshots)) {
            itemsIndexed(screenshots) { index, artwork ->
                Card(
                    onClick = { onOpen(index) },
                    modifier = Modifier
                        .height(ScreenshotHeight)
                        .width(screenshotWidth(artwork))
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(artwork.url)
                            .crossfade(true)
                            .build(),
                        contentDescription = stringResource(
                            R.string.details_screenshot_of,
                            index + 1,
                            screenshots.size
                        ),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

internal fun LazyListScope.reviewsRow(
    score: String?,
    average: Float,
    reviewCount: String?,
    reviews: List<Review>,
    onOpen: () -> Unit
) {
    if (score == null && reviews.isEmpty()) return
    item(key = "reviews") {
        DetailsRow(title = stringResource(R.string.details_ratings)) {
            if (score != null) {
                item(key = "summary") {
                    Card(
                        onClick = onOpen,
                        modifier = Modifier.width(240.dp).height(CardHeight)
                    ) {
                        Column(
                            modifier = Modifier.padding(dimensionResource(R.dimen.spacing_large))
                        ) {
                            Text(text = score, style = MaterialTheme.typography.displayMedium)
                            Text(
                                text = stars(kotlin.math.round(average).toInt()),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            reviewCount?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            itemsIndexed(reviews) { _, review ->
                Card(onClick = onOpen, modifier = Modifier.width(360.dp).height(CardHeight)) {
                    Column(
                        modifier = Modifier.padding(dimensionResource(R.dimen.spacing_medium)),
                        verticalArrangement = Arrangement.spacedBy(
                            dimensionResource(R.dimen.spacing_xsmall)
                        )
                    ) {
                        Text(
                            text = review.userName,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stars(review.rating),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = review.comment,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun stars(count: Int): String {
    val filled = count.coerceIn(0, 5)
    return "★".repeat(filled) + "☆".repeat(5 - filled)
}

internal fun LazyListScope.aboutRow(
    cards: List<AboutCard>,
    title: @Composable (AboutCard) -> String,
    status: @Composable (AboutCard) -> String?,
    cardModifier: (AboutCard) -> Modifier = { Modifier },
    onOpen: (AboutCard) -> Unit
) {
    if (cards.isEmpty()) return
    item(key = "about") {
        DetailsRow(title = stringResource(R.string.details_more_about_app)) {
            itemsIndexed(cards, key = { _, card -> card.name }) { _, card ->
                Card(
                    onClick = { onOpen(card) },
                    modifier = cardModifier(card).width(280.dp).height(AboutCardHeight)
                ) {
                    Column(
                        modifier = Modifier.padding(dimensionResource(R.dimen.spacing_medium)),
                        verticalArrangement = Arrangement.spacedBy(
                            dimensionResource(R.dimen.spacing_xsmall)
                        )
                    ) {
                        Text(
                            text = title(card),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        status(card)?.takeIf { it.isNotBlank() }?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.details.composable

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.tooling.preview.datasource.LoremIpsum
import androidx.compose.ui.util.fastForEach
import com.aurora.extensions.isWindowCompact
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.Rating
import com.aurora.gplayapi.model.Review
import com.aurora.store.R
import com.aurora.store.compose.composable.SectionHeader
import com.aurora.store.compose.composable.details.RatingListItem
import com.aurora.store.compose.composable.details.ReviewListItem
import com.aurora.store.compose.composable.fontScaled
import com.aurora.store.compose.preview.AppPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider
import java.text.NumberFormat
import kotlinx.coroutines.launch

/**
 * Composable to display reviews of the app, supposed to be used as a part
 * of the Column with proper vertical arrangement spacing in the AppDetailsScreen.
 * @param rating Rating of the app
 * @param featuredReviews Featured app reviews
 * @param onNavigateToDetailsReview Callback when the user navigates
 * @param windowAdaptiveInfo Adaptive window information
 */
@Composable
fun RatingAndReviews(
    rating: Rating,
    featuredReviews: List<Review> = emptyList(),
    onNavigateToDetailsReview: () -> Unit = {},
    windowAdaptiveInfo: WindowAdaptiveInfo = currentWindowAdaptiveInfoV2()
) {
    val stars = listOf(
        rating.oneStar,
        rating.twoStar,
        rating.threeStar,
        rating.fourStar,
        rating.fiveStar
    ).map { it.toFloat() }.also {
        // No ratings available, nothing to show
        if (it.sum() == 0F) return
    }

    val avgRating = when {
        windowAdaptiveInfo.isWindowCompact -> {
            String.format(LocalLocale.current.platformLocale, "%.1f", rating.average)
        }

        else -> {
            String.format(
                LocalLocale.current.platformLocale,
                "%.1f / %.1f",
                rating.average,
                MAX_RATING
            )
        }
    }

    SectionHeader(
        title = stringResource(R.string.details_ratings),
        onClick = onNavigateToDetailsReview
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = dimensionResource(R.dimen.margin_page),
                vertical = dimensionResource(R.dimen.spacing_medium)
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_large))
    ) {
        val locale = LocalLocale.current.platformLocale
        val reviews = reviewsLabel(rating) ?: rating.abbreviatedLabel
        val summary = listOf(
            stringResource(
                R.string.details_rating_out_of_5,
                String.format(locale, "%.1f", rating.average)
            ),
            reviews
        ).filter { it.isNotBlank() }.joinToString(", ")
        Column(
            modifier = Modifier
                .padding(dimensionResource(R.dimen.spacing_medium))
                .clearAndSetSemantics { contentDescription = summary },
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = avgRating,
                maxLines = 1,
                style = MaterialTheme.typography.displayMedium,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = reviews,
                maxLines = 1,
                style = MaterialTheme.typography.bodySmall,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small))
        ) {
            val percent = remember(locale) { NumberFormat.getPercentInstance(locale) }
            histogramRows(stars).fastForEach { (label, fraction) ->
                val count = label.toInt()
                RatingListItem(
                    label = label,
                    rating = fraction,
                    description = stringResource(
                        R.string.details_rating_row,
                        pluralStringResource(R.plurals.details_stars, count, count),
                        percent.format(fraction)
                    )
                )
            }
        }
    }

    if (featuredReviews.isNotEmpty()) {
        val pagerState = rememberPagerState { featuredReviews.size }
        val coroutineScope = rememberCoroutineScope()
        val nextLabel = stringResource(R.string.details_review_next)
        val previousLabel = stringResource(R.string.details_review_previous)
        fun pageBy(step: Int): Boolean {
            val target = pagerState.currentPage + step
            if (target !in 0 until pagerState.pageCount) return false
            coroutineScope.launch { pagerState.animateScrollToPage(target) }
            return true
        }
        HorizontalPager(
            modifier = Modifier.semantics {
                customActions = listOf(
                    CustomAccessibilityAction(nextLabel) { pageBy(1) },
                    CustomAccessibilityAction(previousLabel) { pageBy(-1) }
                )
            },
            state = pagerState,
            contentPadding = PaddingValues(horizontal = dimensionResource(R.dimen.margin_page)),
            pageSpacing = dimensionResource(R.dimen.spacing_medium)
        ) { page ->
            val readAllLabel = stringResource(R.string.details_reviews_read_all)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .background(color = MaterialTheme.colorScheme.surfaceContainer)
                    .clickable(
                        onClickLabel = readAllLabel,
                        role = Role.Button,
                        onClick = onNavigateToDetailsReview
                    )
                    .requiredHeight(fontScaled(dimensionResource(R.dimen.review_height)))
            ) {
                ReviewListItem(
                    review = featuredReviews[page],
                    maxCommentLines = FEATURED_REVIEW_LINES
                )
            }
        }
    }
}

private const val MAX_RATING = 5F
private const val FEATURED_REVIEW_LINES = 6

internal fun Rating.hasStars(): Boolean =
    listOf(oneStar, twoStar, threeStar, fourStar, fiveStar).any { it > 0 }

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun RatingAndReviewsPreview(@PreviewParameter(AppPreviewProvider::class) app: App) {
    val reviews = List(3) {
        Review(
            userName = "Rahul Kumar Patel",
            timeStamp = 1745750879,
            rating = 4,
            comment = LoremIpsum(40).values.first()
        )
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
    ) {
        RatingAndReviews(rating = app.rating, featuredReviews = reviews)
    }
}

internal fun histogramRows(stars: List<Float>): List<Pair<String, Float>> {
    val total = stars.sum()
    return stars.indices.reversed().map { index ->
        (index + 1).toString() to if (total > 0f) stars[index] / total else 0f
    }
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.OutlinedButtonDefaults
import androidx.tv.material3.Text
import com.aurora.gplayapi.model.Review
import com.aurora.store.R
import com.aurora.store.compose.composable.ErrorPlaceholder
import com.aurora.store.compose.composable.details.ReviewListItem
import com.aurora.store.tv.ui.browse.CenteredProgress
import com.aurora.store.tv.ui.browse.CenteredText
import com.aurora.store.tv.ui.browse.PageTitle
import com.aurora.store.tv.ui.commons.OutlinedRow
import com.aurora.store.viewmodel.details.ReviewViewModel
import kotlinx.coroutines.android.awaitFrame

private val FILTERS = listOf(
    Review.Filter.ALL to R.string.filter_review_all,
    Review.Filter.NEWEST to R.string.filter_latest,
    Review.Filter.CRITICAL to R.string.filter_review_critical,
    Review.Filter.POSITIVE to R.string.filter_review_positive,
    Review.Filter.FIVE to R.string.filter_review_five,
    Review.Filter.FOUR to R.string.filter_review_four,
    Review.Filter.THREE to R.string.filter_review_three,
    Review.Filter.TWO to R.string.filter_review_two,
    Review.Filter.ONE to R.string.filter_review_one
)

@Composable
fun ReviewsScreen(
    packageName: String,
    viewModel: ReviewViewModel = hiltViewModel(
        key = "$packageName/review",
        creationCallback = { factory: ReviewViewModel.Factory -> factory.create(packageName) }
    )
) {
    val reviews = viewModel.reviews.collectAsLazyPagingItems()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val filtersFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { filtersFocus.requestFocus() }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PageTitle(stringResource(R.string.details_ratings))
        LazyRow(
            modifier = Modifier.focusRequester(filtersFocus).focusGroup(),
            contentPadding = PaddingValues(
                horizontal = dimensionResource(R.dimen.spacing_xlarge),
                vertical = dimensionResource(R.dimen.spacing_medium)
            ),
            horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small))
        ) {
            items(items = FILTERS, key = { it.first }) { (entry, label) ->
                OutlinedButton(
                    onClick = { viewModel.selectFilter(entry) },
                    colors = if (filter == entry) {
                        OutlinedButtonDefaults.colors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        OutlinedButtonDefaults.colors()
                    }
                ) {
                    Text(stringResource(label))
                }
            }
        }
        when {
            reviews.loadState.refresh is LoadState.Error -> ErrorPlaceholder(
                error = (reviews.loadState.refresh as LoadState.Error).error,
                onRetry = reviews::retry
            )
            reviews.itemCount > 0 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(dimensionResource(R.dimen.spacing_xlarge)),
                verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small))
            ) {
                // By position: pages can overlap and ids can be blank
                items(count = reviews.itemCount) { index ->
                    reviews[index]?.let { review ->
                        OutlinedRow(onClick = {}, modifier = Modifier.fillMaxWidth()) {
                            ReviewListItem(review = review, showReply = true)
                        }
                    }
                }
            }
            reviews.loadState.refresh is LoadState.NotLoading -> CenteredText(
                stringResource(R.string.details_reviews_empty)
            )
            else -> CenteredProgress()
        }
    }
}

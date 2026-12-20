/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.aurora.extensions.adaptiveNavigationIcon
import com.aurora.extensions.adaptiveNavigationLabel
import com.aurora.extensions.emptyPagingItems
import com.aurora.extensions.isWindowCompact
import com.aurora.gplayapi.model.Review
import com.aurora.store.R
import com.aurora.store.compose.composable.ContainedLoadingIndicator
import com.aurora.store.compose.composable.ErrorPlaceholder
import com.aurora.store.compose.composable.Placeholder
import com.aurora.store.compose.composable.ScrollHint
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.composable.bottomOnly
import com.aurora.store.compose.composable.details.ReviewListItem
import com.aurora.store.compose.composable.exceptBottom
import com.aurora.store.compose.composable.pagingFooter
import com.aurora.store.compose.preview.ReviewPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.viewmodel.details.AppDetailsViewModel
import com.aurora.store.viewmodel.details.ReviewViewModel
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow

@Composable
fun ReviewScreen(
    packageName: String,
    appDetailsViewModel: AppDetailsViewModel = hiltViewModel(key = packageName),
    reviewViewModel: ReviewViewModel = hiltViewModel(
        key = "$packageName/review",
        creationCallback = { factory: ReviewViewModel.Factory ->
            factory.create(appDetailsViewModel.app.value!!.packageName)
        }
    ),
    windowAdaptiveInfo: WindowAdaptiveInfo = currentWindowAdaptiveInfoV2()
) {
    val app by appDetailsViewModel.app.collectAsStateWithLifecycle()
    val reviews = reviewViewModel.reviews.collectAsLazyPagingItems()
    val filter by reviewViewModel.filter.collectAsStateWithLifecycle()

    val topAppBarTitle = when {
        windowAdaptiveInfo.isWindowCompact -> app!!.displayName
        else -> stringResource(R.string.details_ratings)
    }

    ScreenContent(
        topAppBarTitle = topAppBarTitle,
        reviews = reviews,
        filter = filter,
        onFilter = reviewViewModel::selectFilter
    )
}

@Composable
private fun ScreenContent(
    topAppBarTitle: String? = null,
    reviews: LazyPagingItems<Review> = emptyPagingItems(),
    filter: Review.Filter = Review.Filter.ALL,
    onFilter: (filter: Review.Filter) -> Unit = {},
    windowAdaptiveInfo: WindowAdaptiveInfo = currentWindowAdaptiveInfoV2()
) {
    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = topAppBarTitle,
                    navigationIcon = windowAdaptiveInfo.adaptiveNavigationIcon,
                    navigationLabel = windowAdaptiveInfo.adaptiveNavigationLabel
                )
                FilterHeader(selected = filter, onClick = onFilter)
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues.exceptBottom())
                .fillMaxSize()
        ) {
            when (reviews.loadState.refresh) {
                is LoadState.Loading -> ContainedLoadingIndicator()

                is LoadState.Error -> {
                    ErrorPlaceholder(
                        modifier = Modifier.padding(paddingValues.bottomOnly()),
                        error = (reviews.loadState.refresh as? LoadState.Error)?.error,
                        onRetry = { reviews.retry() }
                    )
                }

                else -> if (reviews.itemCount == 0) {
                    Placeholder(
                        modifier = Modifier.padding(paddingValues.bottomOnly()),
                        painter = painterResource(R.drawable.ic_star),
                        message = stringResource(R.string.details_reviews_empty),
                        description = if (filter != Review.Filter.ALL) {
                            stringResource(R.string.details_reviews_empty_filter)
                        } else {
                            null
                        }
                    )
                } else {
                    val listState = rememberLazyListState()
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            state = listState,
                            contentPadding = paddingValues.bottomOnly()
                        ) {
                            // By position: pages can overlap and ids can be blank, and a
                            // repeated key crashes the list
                            items(count = reviews.itemCount) { index ->
                                reviews[index]?.let { review ->
                                    ReviewListItem(review = review, showReply = true)
                                }
                            }
                            pagingFooter(reviews)
                        }
                        ScrollHint(
                            listState = listState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(paddingValues.bottomOnly())
                        )
                    }
                }
            }
        }
    }
}

/**
 * Composable to hold sticky header for filtering through the reviews
 */
@Composable
private fun FilterHeader(selected: Review.Filter, onClick: (filter: Review.Filter) -> Unit) {
    val filters = mapOf(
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

    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        contentPadding = PaddingValues(horizontal = dimensionResource(R.dimen.margin_page)),
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
    ) {
        items(items = filters.keys.toList(), key = { item -> item }) { filter ->
            val isSelected = selected == filter
            val label = stringResource(filters.getValue(filter))
            FilterChip(
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = label
                    role = Role.RadioButton
                    this.selected = isSelected
                    onClick {
                        onClick(filter)
                        true
                    }
                },
                onClick = { onClick(filter) },
                label = { Text(text = stringResource(filters.getValue(filter))) },
                selected = isSelected,
                leadingIcon = {
                    if (isSelected) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null
                        )
                    }
                }
            )
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun ReviewScreenPreview(@PreviewParameter(ReviewPreviewProvider::class) review: Review) {
    val reviews = List(10) { review.copy(commentId = Random.nextInt().toString()) }
    val reviewsFlow = MutableStateFlow(PagingData.from(reviews)).collectAsLazyPagingItems()

    ScreenContent(reviews = reviewsFlow)
}

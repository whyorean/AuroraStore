/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.details

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.aurora.gplayapi.PlayClient
import com.aurora.gplayapi.PlayException
import com.aurora.gplayapi.model.Review
import com.aurora.store.AuroraApp
import com.aurora.store.data.PageResult
import com.aurora.store.data.event.AuthEvent
import com.aurora.store.data.paging.GenericPagingSource.Companion.manualPager
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest

private const val TAG = "ReviewViewModel"
private const val FILTER = "filter"

@HiltViewModel(assistedFactory = ReviewViewModel.Factory::class)
class ReviewViewModel @AssistedInject constructor(
    @Assisted private val packageName: String,
    private val playClient: PlayClient,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(packageName: String): ReviewViewModel
    }

    val filter: StateFlow<Review.Filter> = savedStateHandle.getStateFlow(FILTER, Review.Filter.ALL)

    @OptIn(ExperimentalCoroutinesApi::class)
    val reviews: Flow<PagingData<Review>> = filter
        .flatMapLatest { reviewsFor(it) }
        .cachedIn(viewModelScope)

    fun selectFilter(filter: Review.Filter) {
        savedStateHandle[FILTER] = filter
    }

    private fun reviewsFor(filter: Review.Filter): Flow<PagingData<Review>> {
        var reviewsNextPageUrl: String? = null

        return manualPager { page ->
            val items = try {
                when (page) {
                    1 -> playClient.reviews.reviews(packageName, filter).also {
                        reviewsNextPageUrl = it.nextPageUrl
                    }.reviews

                    else -> {
                        if (!reviewsNextPageUrl.isNullOrBlank()) {
                            playClient.reviews.next(reviewsNextPageUrl!!).also {
                                reviewsNextPageUrl = it.nextPageUrl
                            }.reviews
                        } else {
                            emptyList()
                        }
                    }
                }
            } catch (exception: PlayException.Unauthorized) {
                Log.w(TAG, "Reviews fetch returned ${exception.code}, redirecting to Splash")
                AuroraApp.events.send(AuthEvent.SessionExpired(packageName))
                emptyList()
            }
            PageResult(items)
        }.flow
    }
}

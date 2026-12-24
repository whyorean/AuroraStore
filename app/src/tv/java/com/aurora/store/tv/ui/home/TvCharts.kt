/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.aurora.gplayapi.PlayClient
import com.aurora.gplayapi.PlayException
import com.aurora.gplayapi.api.TopChartType
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.ClusterCursor
import com.aurora.gplayapi.model.ContentType
import com.aurora.gplayapi.model.StreamCluster
import com.aurora.gplayapi.web.WebPlayClient
import com.aurora.store.data.PageResult
import com.aurora.store.data.paging.GenericPagingSource.Companion.manualPager
import com.aurora.store.viewmodel.topchart.ChartKey
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** A chart's pages: the first from [first], then each from the cursor the last one left. */
internal class ChartPages(
    private val first: suspend () -> StreamCluster,
    private val next: suspend (ClusterCursor) -> StreamCluster,
    private val fallback: suspend () -> StreamCluster
) {
    private var cursor: ClusterCursor? = null

    suspend fun page(number: Int): PageResult<App> {
        val cluster = when {
            number == 1 -> try {
                first()
            } catch (_: PlayException.RequiresAccount) {
                fallback()
            }
            else -> next(cursor ?: return PageResult(emptyList(), hasMore = false))
        }
        cursor = cluster.next
        return PageResult(cluster.apps, hasMore = cluster.next != null)
    }
}

/**
 * Top charts for this TV. Play's web charts only list phone apps; the signed-in charts answer
 * for the session's device, and fall back to the web ones for a session without an account.
 */
@HiltViewModel
class TvChartViewModel @Inject constructor(
    private val playClient: PlayClient,
    private val webPlayClient: WebPlayClient
) : ViewModel() {

    private val charts = mutableMapOf<ChartKey, Flow<PagingData<App>>>()

    fun apps(type: ContentType, chart: TopChartType): Flow<PagingData<App>> =
        charts.getOrPut(ChartKey(type, chart)) {
            val pages = ChartPages(
                first = { playClient.charts.cluster(type.value, chart) },
                next = { playClient.streams.next(it) },
                fallback = { webPlayClient.charts.cluster(type.value, chart) }
            )
            manualPager { pages.page(it) }.flow.cachedIn(viewModelScope)
        }
}

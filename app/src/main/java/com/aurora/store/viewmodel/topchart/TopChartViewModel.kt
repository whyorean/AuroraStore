/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.topchart

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aurora.gplayapi.api.TopChartType
import com.aurora.gplayapi.model.ContentType
import com.aurora.gplayapi.web.WebPlayClient
import com.aurora.store.data.model.ViewState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/**
 * `WebChartApi`/[com.aurora.gplayapi.api.ChartApi] has no continuation for a chart cluster
 * - v3's own web helper had none either (`getNextStreamCluster` always answered
 * `StreamCluster.EMPTY`, "irrelevant for web client as it doesn't support pagination", per
 * its own comment), so unlike v3's Aurora view model this has no `nextCluster`: it would
 * never have had anything to fetch.
 */
@HiltViewModel
class TopChartViewModel @Inject constructor(
    webPlayClient: WebPlayClient
) : ViewModel() {

    private val loader = ChartLoader(viewModelScope) { type, chart ->
        withContext(Dispatchers.IO) { webPlayClient.charts.cluster(type.value, chart) }
    }

    val states: StateFlow<Map<ChartKey, ViewState>> = loader.states

    fun getStreamCluster(type: ContentType, chart: TopChartType) = loader.load(type, chart)
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.topchart

import com.aurora.gplayapi.api.TopChartType
import com.aurora.gplayapi.model.ContentType
import com.aurora.gplayapi.model.StreamCluster
import com.aurora.store.data.model.ViewState
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChartKey(val type: ContentType, val chart: TopChartType)

fun Map<ChartKey, ViewState>.stateOf(key: ChartKey): ViewState = this[key] ?: ViewState.Loading

/**
 * Loads top charts, one [ViewState] each, so a slow answer never shows under a later one.
 * Call [load] on [scope]'s thread (main): only it touches the stash and in-flight set.
 */
internal class ChartLoader(
    private val scope: CoroutineScope,
    private val fetch: suspend (ContentType, TopChartType) -> StreamCluster
) {

    private val stash = mutableMapOf<ChartKey, StreamCluster>()
    private val inFlight = mutableSetOf<ChartKey>()

    private val _states = MutableStateFlow<Map<ChartKey, ViewState>>(emptyMap())
    val states: StateFlow<Map<ChartKey, ViewState>> = _states.asStateFlow()

    fun load(type: ContentType, chart: TopChartType) {
        val key = ChartKey(type, chart)
        val loaded = stash[key]
        if (loaded != null && loaded.apps.isNotEmpty()) {
            set(key, ViewState.Success(loaded))
            return
        }
        if (!inFlight.add(key)) return

        set(key, ViewState.Loading)
        scope.launch {
            try {
                val cluster = fetch(type, chart)
                stash[key] = cluster
                set(key, ViewState.Success(cluster))
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                set(key, ViewState.Error(exception.message))
            } finally {
                inFlight.remove(key)
            }
        }
    }

    private fun set(key: ChartKey, state: ViewState) = _states.update { it + (key to state) }
}

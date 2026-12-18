/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.topchart

import com.aurora.gplayapi.api.TopChartType
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.ContentType
import com.aurora.gplayapi.model.StreamCluster
import com.aurora.store.data.model.ViewState
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Test

class ChartLoaderTest {

    private val type = ContentType.APPLICATION
    private val grossing = ChartKey(type, TopChartType.TOP_GROSSING)
    private val trending = ChartKey(type, TopChartType.MOVERS_SHAKERS)

    @Test
    fun aSlowAnswerForOneChartNeverShowsUnderAnother() = runBlocking {
        val answers = mapOf(
            grossing to CompletableDeferred<StreamCluster>(),
            trending to CompletableDeferred<StreamCluster>()
        )
        val loader = ChartLoader(this) { t, chart -> answers.getValue(ChartKey(t, chart)).await() }

        loader.load(grossing.type, grossing.chart)
        loader.load(trending.type, trending.chart)
        answers.getValue(trending).complete(StreamCluster(id = "trending"))
        yield()
        answers.getValue(grossing).complete(StreamCluster(id = "grossing"))
        yield()

        assertThat(loader.states.value.stateOf(trending).cluster()?.id).isEqualTo("trending")
        assertThat(loader.states.value.stateOf(grossing).cluster()?.id).isEqualTo("grossing")
    }

    @Test
    fun aChartBeingLoadedIsNotRequestedAgain() = runBlocking {
        val answer = CompletableDeferred<StreamCluster>()
        var requests = 0
        val loader = ChartLoader(this) { _, _ ->
            requests++
            answer.await()
        }

        loader.load(grossing.type, grossing.chart)
        loader.load(grossing.type, grossing.chart)
        yield()
        answer.complete(StreamCluster(id = "grossing"))
        yield()

        assertThat(requests).isEqualTo(1)
    }

    @Test
    fun aChartThatLoadedIsServedFromTheStash() = runBlocking {
        var requests = 0
        val loader = ChartLoader(this) { _, _ ->
            requests++
            StreamCluster(id = "grossing", apps = listOf(App(packageName = "a.b")))
        }

        loader.load(grossing.type, grossing.chart)
        yield()
        loader.load(grossing.type, grossing.chart)
        yield()

        assertThat(requests).isEqualTo(1)
        assertThat(
            loader.states.value.stateOf(grossing)
        ).isInstanceOf(ViewState.Success::class.java)
    }

    @Test
    fun aFailureIsKeptForThatChartOnlyAndCanBeRetried() = runBlocking {
        var fail = true
        val loader = ChartLoader(this) { _, chart ->
            if (fail) error("offline") else StreamCluster(id = chart.name)
        }

        loader.load(grossing.type, grossing.chart)
        yield()
        assertThat(loader.states.value.stateOf(grossing)).isInstanceOf(ViewState.Error::class.java)
        assertThat(loader.states.value.stateOf(trending)).isEqualTo(ViewState.Loading)

        fail = false
        loader.load(grossing.type, grossing.chart)
        yield()
        assertThat(loader.states.value.stateOf(grossing).cluster()?.id).isEqualTo("TOP_GROSSING")
    }

    private fun ViewState.cluster(): StreamCluster? =
        (this as? ViewState.Success<*>)?.data as? StreamCluster
}

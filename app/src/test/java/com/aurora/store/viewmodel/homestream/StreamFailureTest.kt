/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.homestream

import com.aurora.gplayapi.model.ContentType
import com.aurora.gplayapi.model.StreamBundle
import com.aurora.gplayapi.model.StreamCluster
import com.aurora.store.HomeStash
import com.aurora.store.data.model.ViewState
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StreamFailureTest {

    private val category = ContentType.APPLICATION

    @Test
    fun aFirstLoadThatFailsIsAnError() {
        val stash: HomeStash = mutableMapOf(category to StreamBundle(id = "home"))

        val state = failureState(stash, "boom")

        assertThat(state).isInstanceOf(ViewState.Error::class.java)
        assertThat((state as ViewState.Error).error).isEqualTo("boom")
    }

    @Test
    fun anEmptyStashIsAnError() {
        assertThat(failureState(mutableMapOf(), null)).isInstanceOf(ViewState.Error::class.java)
    }

    @Test
    fun aFailedLoadMoreKeepsTheFeedThatIsShown() {
        val bundle = StreamBundle(id = "home", clusters = listOf(StreamCluster(id = "c1")))
        val stash: HomeStash = mutableMapOf(category to bundle)

        val state = failureState(stash, "boom")

        assertThat(state).isInstanceOf(ViewState.Success::class.java)
        @Suppress("UNCHECKED_CAST")
        assertThat((state as ViewState.Success<*>).data as HomeStash).containsKey(category)
    }
}

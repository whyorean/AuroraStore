/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.subcategory

import com.aurora.gplayapi.model.StreamBundle
import com.aurora.gplayapi.model.StreamCluster
import com.aurora.store.data.model.ViewState
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PageFailureTest {

    @Test
    fun aFirstPageThatFailsIsAnError() {
        val state = pageFailureState(StreamBundle(id = "cat"), "boom")

        assertThat(state).isEqualTo(ViewState.Error("boom"))
    }

    @Test
    fun aNextPageThatFailsKeepsTheRowsShown() {
        val shown = StreamBundle(id = "cat", clusters = listOf(StreamCluster(id = "c1")))

        val state = pageFailureState(shown, "boom")

        assertThat(state).isEqualTo(ViewState.Success(shown))
    }
}

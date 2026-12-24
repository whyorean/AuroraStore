/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose

import androidx.paging.LoadState
import com.aurora.store.compose.composable.PagingFooterState
import com.aurora.store.compose.composable.pagingFooterState
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PagingFooterTest {

    @Test
    fun aFailedNextPageIsShownNotSwallowed() {
        assertThat(pagingFooterState(LoadState.Error(Exception("offline"))))
            .isEqualTo(PagingFooterState.ERROR)
    }

    @Test
    fun aLoadingNextPageIsShown() {
        assertThat(pagingFooterState(LoadState.Loading)).isEqualTo(PagingFooterState.LOADING)
    }

    @Test
    fun nothingWhenThereIsNothingToLoad() {
        assertThat(pagingFooterState(LoadState.NotLoading(endOfPaginationReached = true))).isNull()
        assertThat(pagingFooterState(LoadState.NotLoading(endOfPaginationReached = false)))
            .isNull()
    }
}

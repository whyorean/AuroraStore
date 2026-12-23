/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.details

import com.aurora.gplayapi.model.DeveloperStream
import com.aurora.store.data.model.ViewState
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FirstPageTest {

    @Test
    fun aPageOpenedAgainKeepsWhatItShows() {
        assertThat(needsFirstPage(ViewState.Success(DeveloperStream.EMPTY), loading = false))
            .isFalse()
    }

    @Test
    fun aPageStillLoadingIsNotAskedForTwice() {
        assertThat(needsFirstPage(null, loading = true)).isFalse()
    }

    @Test
    fun aPageThatFailedOrNeverLoadedAsksForItsFirstPage() {
        assertThat(needsFirstPage(ViewState.Error("offline"), loading = false)).isTrue()
        assertThat(needsFirstPage(null, loading = false)).isTrue()
    }
}

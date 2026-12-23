/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.details

import com.aurora.gplayapi.model.BundleCursor
import com.aurora.gplayapi.model.StreamBundle
import com.aurora.gplayapi.model.StreamCluster
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class NextPageTest {

    private val page2 = BundleCursor(bundleId = "dev", nextPageUrl = "page2")
    private val page3 = BundleCursor(bundleId = "dev", nextPageUrl = "page3")
    private val shown =
        StreamBundle(id = "dev", clusters = listOf(StreamCluster(id = "a")), next = page2)

    @Test
    fun aNextPageAddsItsRowsAfterTheShownOnes() {
        val next =
            StreamBundle(id = "dev", clusters = listOf(StreamCluster(id = "b")), next = page3)

        val merged = shown.plusPage(next)

        assertThat(merged.clusters.map { it.id }).containsExactly("a", "b").inOrder()
        assertThat(merged.next).isEqualTo(page3)
    }

    @Test
    fun theLastPageLeavesNothingMoreToFetch() {
        val last = StreamBundle(id = "dev", clusters = listOf(StreamCluster(id = "b")))

        assertThat(shown.plusPage(last).hasNext()).isFalse()
    }
}

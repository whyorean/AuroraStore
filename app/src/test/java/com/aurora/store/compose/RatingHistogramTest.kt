/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose

import com.aurora.store.compose.ui.details.composable.histogramRows
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RatingHistogramTest {

    @Test
    fun equalCountsKeepTheirOwnLabels() {
        val rows = histogramRows(listOf(0f, 0f, 0f, 1f, 9f))

        assertThat(rows.map { it.first }).containsExactly("5", "4", "3", "2", "1").inOrder()
        assertThat(rows[0].second).isEqualTo(0.9f)
        assertThat(rows[1].second).isEqualTo(0.1f)
    }

    @Test
    fun anEmptyHistogramIsNotNaN() {
        assertThat(histogramRows(listOf(0f, 0f, 0f, 0f, 0f)).map { it.second })
            .containsExactly(0f, 0f, 0f, 0f, 0f)
    }
}

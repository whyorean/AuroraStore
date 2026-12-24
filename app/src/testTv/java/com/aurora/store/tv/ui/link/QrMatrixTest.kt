/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.link

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class QrMatrixTest {

    @Test
    fun drawsTheCornerFinderPattern() {
        val matrix = qrMatrix("https://auroraoss.com/")

        assertThat(matrix.width).isEqualTo(matrix.height)
        assertThat(matrix.get(0, 0)).isTrue()
        assertThat(matrix.get(3, 3)).isTrue()
        assertThat(matrix.get(7, 7)).isFalse()
    }

    @Test
    fun encodesALongLink() {
        val matrix = qrMatrix(
            "https://gitlab.com/AuroraOSS/AuroraStore/-/wikis/Frequently%20Asked%20Questions"
        )

        assertThat(matrix.width).isEqualTo(matrix.height)
        assertThat(matrix.width).isAtLeast(25)
    }

    @Test
    fun showsTheAddressWithoutItsScheme() {
        assertThat(displayAddress("https://auroraoss.com/policy")).isEqualTo("auroraoss.com/policy")
        assertThat(displayAddress("http://a.b/c")).isEqualTo("a.b/c")
    }
}

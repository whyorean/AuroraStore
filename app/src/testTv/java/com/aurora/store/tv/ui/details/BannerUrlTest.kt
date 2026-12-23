/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class BannerUrlTest {

    @Test
    fun asksForTheBannerAtTheGivenWidth() {
        assertThat(bannerUrl("https://play-lh.googleusercontent.com/abc_-1", 1344))
            .isEqualTo("https://play-lh.googleusercontent.com/abc_-1=w1344-rw")
    }

    @Test
    fun replacesASizeTheUrlAlreadyAsksFor() {
        assertThat(bannerUrl("https://play-lh.googleusercontent.com/abc=w526-h296", 1344))
            .isEqualTo("https://play-lh.googleusercontent.com/abc=w1344-rw")
    }
}

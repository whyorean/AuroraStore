/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import com.google.common.truth.Truth.assertThat
import java.util.Locale
import org.junit.Test

class BadgeTextTest {

    @Test
    fun smallCountsAreShownAsTheyAre() {
        assertThat(badgeText(7, Locale.US)).isEqualTo("7")
        assertThat(badgeText(99, Locale.US)).isEqualTo("99")
    }

    @Test
    fun largeCountsAreCapped() {
        assertThat(badgeText(100, Locale.US)).isEqualTo("99+")
        assertThat(badgeText(1234, Locale.US)).isEqualTo("99+")
    }

    @Test
    fun digitsFollowTheLocale() {
        assertThat(badgeText(12, Locale.forLanguageTag("ar-EG"))).isEqualTo("١٢")
    }
}

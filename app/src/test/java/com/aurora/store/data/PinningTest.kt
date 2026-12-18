/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data

import com.aurora.store.data.network.OkHttpClientModule
import com.google.common.truth.Truth.assertThat
import okhttp3.CertificatePinner
import org.junit.Test

class PinningTest {

    @Test
    fun unreadableRootsPinToNothingRatherThanTurningPinningOff() {
        val pins = OkHttpClientModule.googlePins(emptyList())

        assertThat(pins).asList().containsExactly(OkHttpClientModule.UNMATCHABLE_PIN)
        val pinner = CertificatePinner.Builder().add("**.google.com", *pins).build()
        assertThat(pinner.findMatchingPins("www.google.com")).isNotEmpty()
    }

    @Test
    fun readableRootsArePinnedAsSha256() {
        assertThat(OkHttpClientModule.googlePins(listOf("abc="))).asList()
            .containsExactly("sha256/abc=")
    }
}

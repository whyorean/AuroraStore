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

    @Test
    fun everyPinnedHostHasABackupPin() {
        val pinner = OkHttpClientModule.certificatePinner(
            googleRootHashes = listOf(
                "hxqRlPTu1bMS/0DITB1SSu0vd4u/8l8TjPgfaAp63Gc=",
                "Vfd95BwDeSQo+NUYxVEEIlvkOlWY2SalKK1lPhzOx78="
            )
        )

        listOf(
            "android.clients.google.com",
            "play-fe.googleapis.com",
            "auroraoss.com",
            "api.auroraoss.com",
            "gitlab.com",
            "plexus.techlore.tech"
        ).forEach { host ->
            assertThat(pinner.findMatchingPins(host).size).isAtLeast(2)
        }
    }

    @Test
    fun auroraOssKeepsItsPinsWhenGoogleRootsCannotBeRead() {
        val pinner = OkHttpClientModule.certificatePinner(googleRootHashes = emptyList())
        val pins = pinner.findMatchingPins("api.auroraoss.com").map { it.toString() }

        assertThat(pins).contains("sha256/mEflZT5enoR1FuXLgYYGqnVEoZvmf9c2bVBpiOjYQ0c=")
        assertThat(pins).contains("sha256/C5+lpZ7tcVwmwQIMcRtPbsQtWLABXhQzejna0wHFr8M=")
        assertThat(pins).doesNotContain(OkHttpClientModule.UNMATCHABLE_PIN)
    }
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data

import com.aurora.store.data.work.noStoreGet
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class NoStoreRequestTest {

    @Test
    fun downloadRequestsAreNotCached() {
        val request = noStoreGet("https://example.com/app.apk", mapOf("Range" to "bytes=10-"))

        assertThat(request.cacheControl.noStore).isTrue()
        assertThat(request.header("Range")).isEqualTo("bytes=10-")
        assertThat(request.method).isEqualTo("GET")
    }
}

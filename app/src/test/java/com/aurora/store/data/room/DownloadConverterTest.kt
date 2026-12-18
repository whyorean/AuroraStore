/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.room

import com.aurora.store.data.room.download.DownloadConverter
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import org.junit.Test

class DownloadConverterTest {

    private val converter = DownloadConverter(Json { ignoreUnknownKeys = true })

    @Test
    fun roundTripsAStringList() {
        val list = listOf("a", "b")
        assertThat(converter.toStringList(converter.fromStringList(list))).isEqualTo(list)
    }

    @Test
    fun anEmptyListRoundTrips() {
        assertThat(converter.toGPlayFileList(converter.fromGPlayFileList(emptyList()))).isEmpty()
        assertThat(converter.toSharedLibList(converter.fromSharedLibList(emptyList()))).isEmpty()
    }

    @Test
    fun anUndecodableFileListDoesNotThrow() {
        assertThat(converter.toGPlayFileList("not json")).isEmpty()
        assertThat(converter.toGPlayFileList("")).isEmpty()
    }

    @Test
    fun anUndecodableSharedLibListDoesNotThrow() {
        assertThat(converter.toSharedLibList("{broken")).isEmpty()
    }

    @Test
    fun anUndecodableStringListDoesNotThrow() {
        assertThat(converter.toStringList("{\"not\":\"a list\"}")).isEmpty()
    }
}

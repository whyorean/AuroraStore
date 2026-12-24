/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RequiredBytesTest {

    private val mb = 1024L * 1024
    private val buffer = 64 * mb

    @Test
    fun oneAppNeedsItsDownloadAndItsInstallCopy() {
        assertThat(StorageUtil.requiredBytes(listOf(100 * mb), autoDelete = true))
            .isEqualTo(200 * mb + buffer)
        assertThat(StorageUtil.requiredBytes(listOf(100 * mb), autoDelete = false))
            .isEqualTo(200 * mb + buffer)
    }

    @Test
    fun withAutoDeleteOnlyTheLargestCounts() {
        val sizes = List(40) { 50 * mb } + 300 * mb

        assertThat(StorageUtil.requiredBytes(sizes, autoDelete = true))
            .isEqualTo(600 * mb + buffer)
    }

    @Test
    fun withoutAutoDeleteEveryDownloadStays() {
        val sizes = listOf(50 * mb, 300 * mb, 100 * mb)

        assertThat(StorageUtil.requiredBytes(sizes, autoDelete = false))
            .isEqualTo(450 * mb + 300 * mb + buffer)
    }

    @Test
    fun unknownSizesNeverBlock() {
        assertThat(StorageUtil.requiredBytes(listOf(0, -1), autoDelete = true)).isEqualTo(0)
        assertThat(StorageUtil.requiredBytes(emptyList(), autoDelete = false)).isEqualTo(0)
    }
}

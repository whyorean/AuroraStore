/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.work

import com.aurora.gplayapi.model.AppFile
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DownloadFallbackTest {

    private val base = AppFile(name = "base.apk", type = AppFile.Type.BASE)

    @Test
    fun theUnpatchedListGivesTheFullUrl() {
        val unpatched = listOf(
            AppFile(name = "config.en.apk", url = "https://play/en", type = AppFile.Type.SPLIT),
            AppFile(name = "base.apk", url = "https://play/base", type = AppFile.Type.BASE)
        )
        assertThat(fullDownloadUrl(base, unpatched)).isEqualTo("https://play/base")
    }

    @Test
    fun noFullUrlWhenPlayStillGivesNone() {
        assertThat(fullDownloadUrl(base, listOf(base))).isNull()
        assertThat(fullDownloadUrl(base, emptyList())).isNull()
    }

    @Test
    fun aSplitOfTheSameNameIsNotTheBase() {
        val unpatched = listOf(
            AppFile(name = "base.apk", url = "https://play/odd", type = AppFile.Type.SPLIT)
        )
        assertThat(fullDownloadUrl(base, unpatched)).isNull()
    }

    @Test
    fun aHashlessFileIsCheckedBySize() {
        assertThat(hashlessFileComplete(fetchedNow = true, expectedSize = 1024, actualSize = 1024))
            .isTrue()
        assertThat(hashlessFileComplete(fetchedNow = true, expectedSize = 1024, actualSize = 1000))
            .isFalse()
    }

    @Test
    fun aHashlessFileOfUnknownSizeFails() {
        assertThat(hashlessFileComplete(fetchedNow = true, expectedSize = 0, actualSize = 0))
            .isFalse()
        assertThat(hashlessFileComplete(fetchedNow = true, expectedSize = 0, actualSize = 512))
            .isFalse()
    }

    @Test
    fun aHashlessCopyAlreadyOnDiskIsNeverTrusted() {
        assertThat(hashlessFileComplete(fetchedNow = false, expectedSize = 1024, actualSize = 1024))
            .isFalse()
    }
}

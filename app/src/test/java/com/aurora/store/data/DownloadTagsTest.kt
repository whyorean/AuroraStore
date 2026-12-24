/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data

import com.aurora.store.data.helper.DownloadHelper
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DownloadTagsTest {

    @Test
    fun cancellingEverythingAlsoStopsUpdateDownloads() {
        assertThat(DownloadHelper.tagsToCancel(updatesOnly = false))
            .containsExactly(DownloadHelper.DOWNLOAD_APP, DownloadHelper.DOWNLOAD_UPDATE)
    }

    @Test
    fun cancellingUpdatesLeavesAppDownloadsAlone() {
        assertThat(DownloadHelper.tagsToCancel(updatesOnly = true))
            .containsExactly(DownloadHelper.DOWNLOAD_UPDATE)
    }
}

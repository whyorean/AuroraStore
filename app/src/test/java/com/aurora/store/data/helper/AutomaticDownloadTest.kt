/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.helper

import androidx.work.NetworkType
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.room.download.Download
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AutomaticDownloadTest {

    @Test
    fun onlyAutomaticDownloadsWaitForAnUnmeteredNetwork() {
        assertThat(downloadNetworkType(isAutomatic = true, unmeteredOnly = true))
            .isEqualTo(NetworkType.UNMETERED)
        assertThat(downloadNetworkType(isAutomatic = true, unmeteredOnly = false))
            .isEqualTo(NetworkType.CONNECTED)
        assertThat(downloadNetworkType(isAutomatic = false, unmeteredOnly = true))
            .isEqualTo(NetworkType.CONNECTED)
    }

    @Test
    fun aManualDownloadStartsBeforeAnAutomaticOneQueuedEarlier() {
        val queue = listOf(
            download("auto.first", automatic = true),
            download("manual", automatic = false),
            download("auto.second", automatic = true)
        )

        assertThat(nextQueued(queue)?.packageName).isEqualTo("manual")
    }

    @Test
    fun theQueueKeepsItsOrderOtherwise() {
        val queue = listOf(
            download("done", automatic = false, status = DownloadStatus.COMPLETED),
            download("auto.first", automatic = true),
            download("auto.second", automatic = true)
        )

        assertThat(nextQueued(queue)?.packageName).isEqualTo("auto.first")
        assertThat(nextQueued(queue.take(1))).isNull()
    }

    private fun download(
        packageName: String,
        automatic: Boolean,
        status: DownloadStatus = DownloadStatus.QUEUED
    ) = Download(
        packageName = packageName,
        versionCode = 1,
        offerType = 1,
        isInstalled = true,
        displayName = packageName,
        iconURL = "",
        size = 0,
        id = 0,
        status = status,
        progress = 0,
        speed = 0,
        timeRemaining = 0,
        totalFiles = 0,
        downloadedFiles = 0,
        fileList = emptyList(),
        sharedLibs = emptyList(),
        isAutomatic = automatic
    )
}

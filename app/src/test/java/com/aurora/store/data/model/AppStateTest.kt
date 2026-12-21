/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.model

import com.aurora.store.data.room.download.Download
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AppStateTest {

    private val fallback = AppState.Updatable

    private fun download(status: DownloadStatus, versionCode: Long = 20) = Download(
        packageName = "com.example",
        versionCode = versionCode,
        offerType = 0,
        isInstalled = true,
        displayName = "Example",
        iconURL = "",
        size = 0,
        id = 1,
        status = status,
        progress = 0,
        speed = 0,
        timeRemaining = 0,
        totalFiles = 0,
        downloadedFiles = 0,
        fileList = emptyList(),
        sharedLibs = emptyList()
    )

    private fun stateFor(
        status: DownloadStatus,
        installedVersionCode: Long,
        versionCode: Long = 20
    ) = appStateFor(download(status, versionCode), installedVersionCode) { fallback }

    @Test
    fun anUpdateBeingInstalledShowsInstalling() {
        assertThat(stateFor(DownloadStatus.COMPLETED, installedVersionCode = 10))
            .isInstanceOf(AppState.Installing::class.java)
        assertThat(stateFor(DownloadStatus.INSTALLING, installedVersionCode = 10))
            .isInstanceOf(AppState.Installing::class.java)
    }

    @Test
    fun aFreshInstallShowsInstalling() {
        assertThat(stateFor(DownloadStatus.COMPLETED, installedVersionCode = 0))
            .isInstanceOf(AppState.Installing::class.java)
    }

    @Test
    fun aStaleRowAfterTheInstallFinishedFallsBack() {
        assertThat(
            stateFor(DownloadStatus.COMPLETED, installedVersionCode = 20)
        ).isEqualTo(fallback)
        assertThat(
            stateFor(DownloadStatus.INSTALLING, installedVersionCode = 25)
        ).isEqualTo(fallback)
    }

    @Test
    fun activeStatesMapDirectly() {
        assertThat(stateFor(DownloadStatus.QUEUED, 10)).isEqualTo(AppState.Queued)
        assertThat(stateFor(DownloadStatus.PURCHASING, 10)).isEqualTo(AppState.Purchasing)
        assertThat(stateFor(DownloadStatus.VERIFYING, 10)).isEqualTo(AppState.Verifying)
        assertThat(stateFor(DownloadStatus.DOWNLOADING, 10))
            .isInstanceOf(AppState.Downloading::class.java)
    }

    @Test
    fun aPageLeftWithoutItsDownloadStopsShowingProgress() {
        val downloading = AppState.Downloading(40f, 0, 0)
        assertThat(followedState(downloading, null, 10) { fallback }).isEqualTo(fallback)
        assertThat(followedState(AppState.Queued, null, 10) { fallback }).isEqualTo(fallback)
    }

    @Test
    fun aPageWithoutADownloadKeepsItsOwnState() {
        val installed = AppState.Installed("1.0", 10)
        assertThat(followedState(installed, null, 10) { fallback }).isEqualTo(installed)
    }

    @Test
    fun failedAndCancelledFallBack() {
        assertThat(stateFor(DownloadStatus.FAILED, 10)).isEqualTo(fallback)
        assertThat(stateFor(DownloadStatus.CANCELLED, 10)).isEqualTo(fallback)
    }
}

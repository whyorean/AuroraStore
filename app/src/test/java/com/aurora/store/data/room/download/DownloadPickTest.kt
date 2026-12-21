/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.room.download

import com.aurora.store.data.model.DownloadStatus
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DownloadPickTest {

    private val older = download(versionCode = 7, status = DownloadStatus.COMPLETED, at = 1)
    private val newer = download(versionCode = 8, status = DownloadStatus.INSTALLED, at = 2)
    private val other = download(packageName = "com.other", versionCode = 8, at = 3)

    @Test
    fun aVersionIsFoundByItsCode() {
        val rows = listOf(older, newer, other)
        assertThat(rows.forVersion("com.example", 7)).isEqualTo(older)
        assertThat(rows.forVersion("com.example", 9)).isNull()
    }

    @Test
    fun aPageShowsTheVersionInFlightWhateverItIs() {
        val downloading = older.copy(status = DownloadStatus.DOWNLOADING)
        assertThat(listOf(downloading, newer).forPackage("com.example", 8)).isEqualTo(downloading)
    }

    @Test
    fun withNothingInFlightAPageShowsItsOwnVersion() {
        assertThat(listOf(older, newer).forPackage("com.example", 7)).isEqualTo(older)
        assertThat(listOf(newer).forPackage("com.example", 7)).isNull()
    }

    @Test
    fun aPageKeepsFollowingAVersionOnceItStops() {
        val cancelled = older.copy(status = DownloadStatus.CANCELLED)
        assertThat(listOf(cancelled).forPackage("com.example", 8, followed = 7))
            .isEqualTo(cancelled)
    }

    @Test
    fun aVersionInFlightOutranksTheFollowedOne() {
        val cancelled = older.copy(status = DownloadStatus.CANCELLED)
        val queued = newer.copy(status = DownloadStatus.QUEUED)
        assertThat(listOf(cancelled, queued).forPackage("com.example", 8, followed = 7))
            .isEqualTo(queued)
    }

    @Test
    fun withNoVersionAskedForTheNewestDownloadSpeaks() {
        assertThat(listOf(older, newer, other).forPackage("com.example")).isEqualTo(newer)
    }

    @Test
    fun anInstallResultLandsOnTheVersionHandedToTheInstaller() {
        assertThat(listOf(older, newer).installTarget("com.example", 7)).isEqualTo(older)
    }

    @Test
    fun withoutAVersionItLandsOnTheOneWaitingToInstall() {
        val waiting = older.copy(status = DownloadStatus.AWAITING_INSTALL)
        assertThat(listOf(waiting, newer).installTarget("com.example", null)).isEqualTo(waiting)
        assertThat(listOf(newer).installTarget("com.example", null)).isEqualTo(newer)
        assertThat(listOf(other).installTarget("com.example", null)).isNull()
    }

    private fun download(
        packageName: String = "com.example",
        versionCode: Long,
        status: DownloadStatus = DownloadStatus.COMPLETED,
        at: Long
    ) = Download(
        packageName = packageName,
        versionCode = versionCode,
        offerType = 0,
        isInstalled = false,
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
        downloadedAt = at
    )
}

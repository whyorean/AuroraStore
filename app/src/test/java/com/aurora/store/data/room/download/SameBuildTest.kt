/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.room.download

import com.aurora.gplayapi.model.AppFile
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.work.restartsFromZero
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SameBuildTest {

    @Test
    fun aNightlyWithTheSameVersionCodeButAnotherApkIsAnotherBuild() {
        val old = download(versionCode = 7, apk("store.apk", sha256 = "aaaa"))
        val new = download(versionCode = 7, apk("store.apk", sha256 = "bbbb"))

        assertThat(new.isSameBuild(old)).isFalse()
    }

    @Test
    fun theSameFilesAreTheSameBuild() {
        val old = download(versionCode = 7, apk("store.apk", sha256 = "aaaa"))
        val new = download(versionCode = 7, apk("store.apk", sha256 = "aaaa"))

        assertThat(new.isSameBuild(old)).isTrue()
    }

    @Test
    fun aRequestWithoutFilesYetMatchesItsVersionCode() {
        val downloaded = download(versionCode = 7, apk("base.apk", sha256 = "aaaa"))

        assertThat(download(versionCode = 7).isSameBuild(downloaded)).isTrue()
        assertThat(download(versionCode = 8).isSameBuild(downloaded)).isFalse()
    }

    @Test
    fun hashesAreComparedOnlyWhenBothSidesHaveOne() {
        val sha1Only = download(versionCode = 7, apk("base.apk", sha1 = "1111"))
        val sha256Only = download(versionCode = 7, apk("base.apk", sha256 = "aaaa"))
        val otherSplit = download(versionCode = 7, apk("config.de.apk", sha256 = "cccc"))

        assertThat(sha256Only.isSameBuild(sha1Only)).isTrue()
        assertThat(otherSplit.isSameBuild(sha256Only)).isTrue()
        assertThat(
            download(versionCode = 7, apk("base.apk", sha1 = "2222")).isSameBuild(sha1Only)
        ).isFalse()
    }

    @Test
    fun aRangeTheServerCannotServeRestartsTheFile() {
        assertThat(restartsFromZero(code = 416, existingBytes = 10)).isTrue()
        assertThat(restartsFromZero(code = 416, existingBytes = 0)).isFalse()
        assertThat(restartsFromZero(code = 404, existingBytes = 10)).isFalse()
    }

    private fun apk(name: String, sha1: String = "", sha256: String = "") = AppFile(
        name = name,
        url = "https://example.invalid/$name",
        size = 1,
        type = AppFile.Type.BASE,
        sha1 = sha1,
        sha256 = sha256
    )

    private fun download(versionCode: Long, vararg files: AppFile) = Download(
        packageName = "com.aurora.store.nightly",
        versionCode = versionCode,
        offerType = 1,
        isInstalled = true,
        displayName = "Aurora Store",
        iconURL = "",
        size = 0,
        id = 0,
        status = DownloadStatus.QUEUED,
        progress = 0,
        speed = 0,
        timeRemaining = 0,
        totalFiles = files.size,
        downloadedFiles = 0,
        fileList = files.toList(),
        sharedLibs = emptyList()
    )
}

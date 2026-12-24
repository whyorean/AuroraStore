/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.helper

import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.room.download.Download
import com.aurora.store.data.room.download.OlderVersionApproval
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StalledInstallTest {

    @Test
    fun aDownloadWhoseVersionIsNotInstalledStalled() {
        assertThat(isStalledInstall(download(), installedVersionCode = 0, hasFiles = true))
            .isTrue()
        assertThat(isStalledInstall(download(), installedVersionCode = 9, hasFiles = true))
            .isTrue()
    }

    @Test
    fun aDownloadWithItsVersionOrANewerOneInstalledDidNotStall() {
        assertThat(isStalledInstall(download(), installedVersionCode = 10, hasFiles = true))
            .isFalse()
        assertThat(isStalledInstall(download(), installedVersionCode = 11, hasFiles = true))
            .isFalse()
    }

    @Test
    fun anApprovedOlderVersionWithTheNewerOneStillInstalledStalled() {
        val older = download(approval = OlderVersionApproval.UNINSTALL_FIRST)
        assertThat(isStalledInstall(older, installedVersionCode = 11, hasFiles = true)).isTrue()
        assertThat(isStalledInstall(older, installedVersionCode = 10, hasFiles = true)).isFalse()
    }

    @Test
    fun nothingStalledWithoutItsFilesOrOutsideAnInstall() {
        assertThat(isStalledInstall(download(), installedVersionCode = 0, hasFiles = false))
            .isFalse()
        assertThat(
            isStalledInstall(
                download(status = DownloadStatus.DOWNLOADING),
                installedVersionCode = 0,
                hasFiles = true
            )
        ).isFalse()
    }

    private fun download(
        status: DownloadStatus = DownloadStatus.INSTALLING,
        approval: OlderVersionApproval = OlderVersionApproval.NONE
    ) = Download(
        packageName = "com.example",
        versionCode = 10,
        offerType = 1,
        isInstalled = true,
        displayName = "Example",
        iconURL = "",
        size = 0,
        id = 0,
        status = status,
        progress = 100,
        speed = 0,
        timeRemaining = 0,
        totalFiles = 1,
        downloadedFiles = 1,
        fileList = emptyList(),
        sharedLibs = emptyList(),
        olderVersionApproval = approval
    )
}

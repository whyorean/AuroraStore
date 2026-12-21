/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.room.download

import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.room.download.OlderVersionApproval.INSTALL_OVER
import com.aurora.store.data.room.download.OlderVersionApproval.NONE
import com.aurora.store.data.room.download.OlderVersionApproval.UNINSTALL_FIRST
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import org.junit.Test

class OlderVersionApprovalTest {

    @Test
    fun aRequestApprovingMoreRaisesTheApprovalOfTheDownloadAlreadyThere() {
        assertThat(download(NONE).withApprovalOf(download(INSTALL_OVER)))
            .isEqualTo(download(INSTALL_OVER))
        assertThat(download(INSTALL_OVER).withApprovalOf(download(UNINSTALL_FIRST)))
            .isEqualTo(download(UNINSTALL_FIRST))
    }

    @Test
    fun aRequestApprovingLessLeavesAnEarlierApprovalInPlace() {
        assertThat(download(UNINSTALL_FIRST).withApprovalOf(download(NONE)))
            .isEqualTo(download(UNINSTALL_FIRST))
        assertThat(download(UNINSTALL_FIRST).withApprovalOf(download(INSTALL_OVER)))
            .isEqualTo(download(UNINSTALL_FIRST))
    }

    @Test
    fun approvalsAreStoredByPositionSoTheColumnStaysAnInteger() {
        val converter = DownloadConverter(Json)
        OlderVersionApproval.entries.forEach {
            assertThat(converter.toOlderVersionApproval(converter.fromOlderVersionApproval(it)))
                .isEqualTo(it)
        }
        assertThat(converter.fromOlderVersionApproval(NONE)).isEqualTo(0)
        assertThat(converter.toOlderVersionApproval(99)).isEqualTo(NONE)
    }

    private fun download(approval: OlderVersionApproval) = Download(
        packageName = "com.example",
        versionCode = 10,
        offerType = 1,
        isInstalled = true,
        displayName = "Example",
        iconURL = "",
        size = 0,
        id = 0,
        status = DownloadStatus.COMPLETED,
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

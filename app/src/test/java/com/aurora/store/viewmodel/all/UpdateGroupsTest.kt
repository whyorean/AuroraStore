/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.all

import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.room.download.Download
import com.aurora.store.data.room.update.Update
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class UpdateGroupsTest {

    private fun update(packageName: String, isIncompatible: Boolean = false) = Update(
        packageName = packageName,
        versionCode = 2,
        versionName = "2",
        displayName = packageName,
        iconURL = "",
        changelog = "",
        id = 0,
        developerName = "",
        size = 0,
        updatedOn = "",
        hasValidCert = true,
        offerType = 0,
        fileList = emptyList(),
        sharedLibs = emptyList(),
        isIncompatible = isIncompatible
    )

    private fun download(packageName: String, status: DownloadStatus) = Download(
        packageName = packageName,
        versionCode = 2,
        offerType = 0,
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
        sharedLibs = emptyList()
    )

    private fun group(updates: List<Update>) = UpdateGroups.of(
        updates,
        isSelf = { it.packageName == "self" },
        needsApproval = { it.packageName.startsWith("owned") }
    )

    @Test
    fun eachUpdateLandsInOneSectionInListOrder() {
        val groups = group(
            listOf(
                update("a"),
                update("owned.b"),
                update("c", isIncompatible = true),
                update("self", isIncompatible = true),
                update("owned.d", isIncompatible = true),
                update("e")
            )
        )

        assertThat(groups.self.map { it.packageName }).containsExactly("self")
        assertThat(groups.main.map { it.packageName }).containsExactly("a", "e").inOrder()
        assertThat(groups.approval.map { it.packageName }).containsExactly("owned.b")
        assertThat(groups.incompatible.map { it.packageName })
            .containsExactly("c", "owned.d").inOrder()
    }

    @Test
    fun theBadgeCountsWhatTheNotificationCounts() {
        val groups = group(
            listOf(
                update("a"),
                update("b"),
                update("c"),
                update("x", isIncompatible = true),
                update("y", isIncompatible = true)
            )
        )

        assertThat(groups.installableCount).isEqualTo(groups.main.size)
        assertThat(groups.installableCount).isEqualTo(3)
    }

    @Test
    fun theBadgeCountsSelfAndApprovalUpdatesToo() {
        val groups = group(listOf(update("self"), update("owned.a"), update("b")))

        assertThat(groups.installableCount).isEqualTo(3)
    }

    @Test
    fun withNothingRunningTheButtonUpdatesEverything() {
        val action = SectionAction.of(listOf(update("a") to null, update("b") to null))

        assertThat(action).isEqualTo(SectionAction.UpdateAll(listOf(update("a"), update("b"))))
    }

    @Test
    fun withOneUpdateRunningTheButtonStillStartsTheRest() {
        val action = SectionAction.of(
            listOf(
                update("a") to download("a", DownloadStatus.DOWNLOADING),
                update("b") to null,
                update("c") to download("c", DownloadStatus.FAILED)
            )
        )

        assertThat(action).isEqualTo(SectionAction.UpdateAll(listOf(update("b"), update("c"))))
    }

    @Test
    fun onlyWhenEverythingRunsTheButtonCancelsAndOnlyThisSection() {
        val action = SectionAction.of(
            listOf(
                update("a") to download("a", DownloadStatus.DOWNLOADING),
                update("b") to download("b", DownloadStatus.QUEUED),
                update("c") to download("c", DownloadStatus.COMPLETED)
            )
        )

        assertThat(action).isEqualTo(SectionAction.CancelAll(listOf("a", "b", "c")))
    }

    @Test
    fun aDownloadWaitingToBeInstalledIsOfferedForUpdateAll() {
        val action = SectionAction.of(
            listOf(update("a") to download("a", DownloadStatus.AWAITING_INSTALL))
        )

        assertThat(action).isEqualTo(SectionAction.UpdateAll(listOf(update("a"))))
    }
}

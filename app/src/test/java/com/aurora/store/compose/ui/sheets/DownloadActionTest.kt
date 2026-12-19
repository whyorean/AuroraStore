/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.sheets

import com.aurora.store.data.model.DownloadStatus
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DownloadActionTest {

    @Test
    fun verifyingIsCancelledNotCleared() {
        assertThat(downloadActions(DownloadStatus.VERIFYING)).containsExactly(DownloadAction.CANCEL)
    }

    @Test
    fun installingIsCancelledNotCleared() {
        assertThat(downloadActions(DownloadStatus.INSTALLING))
            .containsExactly(DownloadAction.CANCEL)
    }

    @Test
    fun runningIsCancelled() {
        DownloadStatus.running.forEach {
            assertThat(downloadActions(it)).containsExactly(DownloadAction.CANCEL)
        }
    }

    @Test
    fun failedAndCancelledOfferRetryFirst() {
        listOf(DownloadStatus.FAILED, DownloadStatus.CANCELLED).forEach {
            assertThat(downloadActions(it))
                .containsExactly(DownloadAction.RETRY, DownloadAction.CLEAR)
                .inOrder()
        }
    }

    @Test
    fun settledDownloadsAreCleared() {
        listOf(
            DownloadStatus.COMPLETED,
            DownloadStatus.AWAITING_INSTALL,
            DownloadStatus.INSTALLED,
            DownloadStatus.UNAVAILABLE
        ).forEach {
            assertThat(downloadActions(it)).containsExactly(DownloadAction.CLEAR)
        }
    }
}

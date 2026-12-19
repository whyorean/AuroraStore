/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.downloads

import com.aurora.store.data.model.DownloadGroup
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.room.download.Download

sealed interface DownloadRow {
    val key: String

    data class Header(val group: DownloadGroup) : DownloadRow {
        override val key get() = "header:${group.name}"
    }

    data class Item(val download: Download) : DownloadRow {
        override val key get() = download.packageName
    }
}

data class DownloadCounts(val total: Int = 0, val cancellable: Int = 0, val finished: Int = 0) {
    companion object {
        // What cancelAll stops: running work, and downloads not yet handed to the installer
        private val cancellableStatuses = DownloadStatus.running +
            DownloadStatus.VERIFYING +
            DownloadStatus.COMPLETED

        fun of(downloads: List<Download>) = DownloadCounts(
            total = downloads.size,
            cancellable = downloads.count { it.status in cancellableStatuses },
            finished = downloads.count { it.isFinished }
        )
    }
}

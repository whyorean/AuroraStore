/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.sheets

import com.aurora.store.data.model.DownloadStatus

internal enum class DownloadAction { CANCEL, CLEAR, RETRY }

/** States with a worker or installer still on the files, which Clear would delete under it. */
private val inProgress =
    DownloadStatus.running + DownloadStatus.VERIFYING + DownloadStatus.INSTALLING

internal fun downloadActions(status: DownloadStatus): List<DownloadAction> = buildList {
    add(if (status in inProgress) DownloadAction.CANCEL else DownloadAction.CLEAR)
    if (status == DownloadStatus.FAILED || status == DownloadStatus.CANCELLED) {
        add(DownloadAction.RETRY)
    }
}

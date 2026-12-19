/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.model

import androidx.annotation.StringRes
import com.aurora.store.R

enum class DownloadGroup(@StringRes val title: Int) {
    IN_PROGRESS(R.string.download_group_in_progress),
    WAITING_TO_INSTALL(R.string.download_group_waiting),
    FINISHED(R.string.download_group_finished);

    companion object {

        fun of(status: DownloadStatus): DownloadGroup = when (status) {
            DownloadStatus.QUEUED,
            DownloadStatus.PURCHASING,
            DownloadStatus.DOWNLOADING,
            DownloadStatus.VERIFYING,
            DownloadStatus.INSTALLING -> IN_PROGRESS

            DownloadStatus.COMPLETED,
            DownloadStatus.AWAITING_INSTALL -> WAITING_TO_INSTALL

            DownloadStatus.FAILED,
            DownloadStatus.CANCELLED,
            DownloadStatus.UNAVAILABLE,
            DownloadStatus.INSTALLED -> FINISHED
        }

        fun sqlOrder(statusColumn: String): String {
            val clauses = DownloadStatus.entries
                .groupBy { of(it) }
                .toSortedMap()
                .map { (group, statuses) ->
                    val names = statuses.joinToString { "'${it.name}'" }
                    "WHEN $statusColumn IN ($names) THEN ${group.ordinal}"
                }
            return clauses.joinToString(separator = " ", prefix = "CASE ", postfix = " END")
        }

        fun headerBetween(before: DownloadStatus?, after: DownloadStatus?): DownloadGroup? {
            if (after == null) return null
            val next = of(after)
            return next.takeIf { before == null || of(before) != next }
        }
    }
}

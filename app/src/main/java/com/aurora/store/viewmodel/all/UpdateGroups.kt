/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.all

import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.room.download.Download
import com.aurora.store.data.room.update.Update

/**
 * The sections of the Updates screen. Telling an approval update apart is a binder call
 * per update, so build this once per update list, off the main thread, not per tick.
 */
data class UpdateGroups(
    val self: List<Update> = emptyList(),
    val main: List<Update> = emptyList(),
    val approval: List<Update> = emptyList(),
    val incompatible: List<Update> = emptyList()
) {
    val installableCount: Int get() = self.size + main.size + approval.size

    val isEmpty: Boolean get() = installableCount == 0 && incompatible.isEmpty()

    companion object {
        fun of(
            updates: List<Update>,
            isSelf: (Update) -> Boolean,
            needsApproval: (Update) -> Boolean
        ): UpdateGroups {
            val (self, others) = updates.partition(isSelf)
            val (incompatible, compatible) = others.partition { it.isIncompatible }
            val (approval, main) = compatible.partition(needsApproval)
            return UpdateGroups(self, main, approval, incompatible)
        }
    }
}

sealed interface SectionAction {
    data class UpdateAll(val updates: List<Update>) : SectionAction
    data class CancelAll(val packageNames: List<String>) : SectionAction

    companion object {
        fun of(entries: List<Pair<Update, Download?>>): SectionAction {
            val notRunning = entries.filterNot { (_, download) -> download.isActive() }
            return if (notRunning.isNotEmpty()) {
                UpdateAll(notRunning.map { (update, _) -> update })
            } else {
                CancelAll(entries.map { (update, _) -> update.packageName })
            }
        }
    }
}

internal fun Download?.isActive(): Boolean {
    if (this == null) return false
    if (isAwaitingInstall) return false
    return !isFinished || status == DownloadStatus.COMPLETED
}

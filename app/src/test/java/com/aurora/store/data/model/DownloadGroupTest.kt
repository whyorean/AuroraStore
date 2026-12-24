/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadGroupTest {

    @Test
    fun `work still running is in progress, downloaded files wait to install`() {
        assertEquals(DownloadGroup.IN_PROGRESS, DownloadGroup.of(DownloadStatus.QUEUED))
        assertEquals(DownloadGroup.IN_PROGRESS, DownloadGroup.of(DownloadStatus.DOWNLOADING))
        assertEquals(DownloadGroup.IN_PROGRESS, DownloadGroup.of(DownloadStatus.INSTALLING))
        assertEquals(DownloadGroup.WAITING_TO_INSTALL, DownloadGroup.of(DownloadStatus.COMPLETED))
        assertEquals(
            DownloadGroup.WAITING_TO_INSTALL,
            DownloadGroup.of(DownloadStatus.AWAITING_INSTALL)
        )
        assertEquals(DownloadGroup.FINISHED, DownloadGroup.of(DownloadStatus.FAILED))
        assertEquals(DownloadGroup.FINISHED, DownloadGroup.of(DownloadStatus.INSTALLED))
    }

    @Test
    fun `the query orders every status by its group`() {
        val order = DownloadGroup.sqlOrder("downloadStatus")
        DownloadStatus.entries.forEach { status ->
            val clause = order.substringBefore("'${status.name}'")
                .substringAfterLast("WHEN")
            val position = order.substringAfter("'${status.name}'")
                .substringAfter("THEN ")
                .substringBefore(" ")
                .toInt()
            assertTrue(status.name, clause.contains("downloadStatus IN"))
            assertEquals(status.name, DownloadGroup.of(status).ordinal, position)
        }
        assertTrue(order.startsWith("CASE ") && order.endsWith(" END"))
    }

    @Test
    fun `a header starts the list and each new group, never between rows of one group`() {
        assertEquals(
            DownloadGroup.IN_PROGRESS,
            DownloadGroup.headerBetween(null, DownloadStatus.QUEUED)
        )
        assertNull(DownloadGroup.headerBetween(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING))
        assertEquals(
            DownloadGroup.FINISHED,
            DownloadGroup.headerBetween(DownloadStatus.COMPLETED, DownloadStatus.FAILED)
        )
        assertNull(DownloadGroup.headerBetween(DownloadStatus.FAILED, null))
        assertNull(DownloadGroup.headerBetween(null, null))
    }
}

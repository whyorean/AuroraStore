/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckStatusTest {

    private val on = UpdateMode.CHECK_AND_NOTIFY

    @Test
    fun `only a check that worked confirms there are no updates`() {
        assertTrue(UpdateCheckStatus(1L, UpdateCheckResult.SUCCESS, on).confirmsNoUpdates)
        assertFalse(UpdateCheckStatus(1L, UpdateCheckResult.FAILED, on).confirmsNoUpdates)
        assertFalse(UpdateCheckStatus(1L, UpdateCheckResult.NEEDS_ACCOUNT, on).confirmsNoUpdates)
        assertFalse(UpdateCheckStatus(0L, null, on).confirmsNoUpdates)
    }

    @Test
    fun `a check from before results were recorded counts when it has a time`() {
        assertTrue(UpdateCheckStatus(1L, null, on).confirmsNoUpdates)
    }

    @Test
    fun `a failure is the notice, but not while a new check runs`() {
        val failed = UpdateCheckStatus(1L, UpdateCheckResult.FAILED, on)
        assertEquals(UpdatesNotice.CHECK_FAILED, failed.notice(checking = false))
        assertNull(failed.notice(checking = true))

        val needsAccount = UpdateCheckStatus(1L, UpdateCheckResult.NEEDS_ACCOUNT, on)
        assertEquals(UpdatesNotice.NEEDS_ACCOUNT, needsAccount.notice(checking = false))
    }

    @Test
    fun `checks turned off are said once nothing more urgent is`() {
        val off = UpdateCheckStatus(1L, UpdateCheckResult.SUCCESS, UpdateMode.DISABLED)
        assertEquals(UpdatesNotice.AUTO_CHECKS_OFF, off.notice(checking = false))
        assertEquals(UpdatesNotice.AUTO_CHECKS_OFF, off.notice(checking = true))

        val failedAndOff = off.copy(lastResult = UpdateCheckResult.FAILED)
        assertEquals(UpdatesNotice.CHECK_FAILED, failedAndOff.notice(checking = false))
    }

    @Test
    fun `a closed checks-off notice stays closed, but problems still show`() {
        val closed = UpdateCheckStatus(
            lastChecked = 1L,
            lastResult = UpdateCheckResult.SUCCESS,
            autoMode = UpdateMode.DISABLED,
            offNoticeDismissed = true
        )
        assertNull(closed.notice(checking = false))

        val failed = closed.copy(lastResult = UpdateCheckResult.FAILED)
        assertEquals(UpdatesNotice.CHECK_FAILED, failed.notice(checking = false))
    }

    @Test
    fun `nothing to say when checks run and the last one worked`() {
        assertNull(UpdateCheckStatus(1L, UpdateCheckResult.SUCCESS, on).notice(checking = false))
    }

    @Test
    fun `unknown stored results read as none`() {
        assertNull(UpdateCheckResult.fromName("SOMETHING_ELSE"))
        assertNull(UpdateCheckResult.fromName(null))
        assertEquals(UpdateCheckResult.FAILED, UpdateCheckResult.fromName("FAILED"))
    }
}

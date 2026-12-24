/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AppLockManagerTest {

    private val lock = AppLockManager()
    private val timeout = 30_000L

    private fun shouldLock(now: Long, enabled: Boolean = true) =
        lock.shouldLock(enabled, timeout, now)

    @Test
    fun startsLocked() {
        assertThat(shouldLock(now = 0)).isTrue()
    }

    @Test
    fun neverLocksWhenDisabled() {
        assertThat(shouldLock(now = 0, enabled = false)).isFalse()
    }

    @Test
    fun staysUnlockedWithinTheGracePeriod() {
        lock.markUnlocked()
        lock.onBackgrounded(now = 1_000)
        assertThat(shouldLock(now = 1_000 + timeout - 1)).isFalse()
    }

    @Test
    fun locksAfterTheGracePeriod() {
        lock.markUnlocked()
        lock.onBackgrounded(now = 1_000)
        assertThat(shouldLock(now = 1_000 + timeout)).isTrue()
    }

    @Test
    fun recreatingTheActivityWhileThePromptShowsDoesNotUnlock() {
        lock.markUnlocked()
        lock.onBackgrounded(now = 1_000)
        assertThat(shouldLock(now = 100_000)).isTrue()

        lock.onBackgrounded(now = 100_500)
        assertThat(shouldLock(now = 100_600)).isTrue()
    }

    @Test
    fun unlockingAfterThePromptWorks() {
        lock.markUnlocked()
        lock.onBackgrounded(now = 1_000)
        assertThat(shouldLock(now = 100_000)).isTrue()

        lock.markUnlocked()
        assertThat(shouldLock(now = 100_100)).isFalse()
    }

    @Test
    fun returningWithinTheGracePeriodRestartsTheClock() {
        lock.markUnlocked()
        lock.onBackgrounded(now = 1_000)
        assertThat(shouldLock(now = 1_000 + timeout - 1)).isFalse()

        assertThat(shouldLock(now = 1_000 + 10 * timeout)).isFalse()
    }

    @Test
    fun lockingImmediatelyLocksAsSoonAsTheAppLeavesTheScreen() {
        lock.markUnlocked()
        lock.onBackgrounded(now = 1_000)
        assertThat(lock.shouldLock(enabled = true, timeoutMillis = 0, now = 1_000)).isTrue()
    }

    @Test
    fun theSettingOffersTheDefaultAndImmediately() {
        assertThat(AppLockManager.TIMEOUT_OPTIONS).contains(AppLockManager.DEFAULT_TIMEOUT_SECONDS)
        assertThat(AppLockManager.TIMEOUT_OPTIONS).contains(0)
    }

    @Test
    fun lockedWindowsAreSecure() {
        val privacy = windowPrivacy(lockEnabled = true, locked = true, canHideRecentsOnly = true)
        assertThat(privacy.secure).isTrue()
        assertThat(privacy.recentsScreenshot).isFalse()
    }

    @Test
    fun unlockedWindowsStayOutOfRecentsButAllowScreenshots() {
        val privacy = windowPrivacy(lockEnabled = true, locked = false, canHideRecentsOnly = true)
        assertThat(privacy.secure).isFalse()
        assertThat(privacy.recentsScreenshot).isFalse()
    }

    @Test
    fun belowAndroid13OnlyFlagSecureKeepsRecentsBlank() {
        val privacy = windowPrivacy(lockEnabled = true, locked = false, canHideRecentsOnly = false)
        assertThat(privacy.secure).isTrue()
    }

    @Test
    fun withoutTheLockNothingIsHidden() {
        val privacy = windowPrivacy(lockEnabled = false, locked = false, canHideRecentsOnly = true)
        assertThat(privacy.secure).isFalse()
        assertThat(privacy.recentsScreenshot).isTrue()
    }
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data

import android.content.Context
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_APP_LOCK_ENABLED
import com.aurora.store.util.Preferences.PREFERENCE_APP_LOCK_TIMEOUT
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tracks the app-lock state at process scope. The unlocked flag lives only in memory, so a
 * fresh process (cold start or process death) always starts locked. Re-locking after the
 * app is backgrounded is governed by a short grace [timeout] to avoid re-prompting during
 * transient stops such as the system install dialog or the biometric sheet itself.
 */
@Singleton
class AppLockManager @Inject constructor() {

    companion object {
        // Grace period before a backgrounded app re-locks, in seconds
        private const val DEFAULT_TIMEOUT_SECONDS = 30
    }

    private var unlocked = false
    private var backgroundedAt = 0L

    /**
     * Whether the app should currently present the lock screen, i.e. the feature is enabled
     * and the session is not (still) unlocked within the grace [timeout].
     */
    fun shouldLock(context: Context): Boolean = shouldLock(
        enabled = Preferences.getBoolean(context, PREFERENCE_APP_LOCK_ENABLED, false),
        timeoutMillis = timeoutMillis(context)
    )

    internal fun shouldLock(
        enabled: Boolean,
        timeoutMillis: Long,
        now: Long = System.currentTimeMillis()
    ): Boolean {
        if (!enabled) return false
        if (!unlocked) return true

        if (backgroundedAt == 0L) return false
        if (now - backgroundedAt < timeoutMillis) return false

        // Latch: once the lock is required it stays until markUnlocked(). Otherwise an activity
        // recreation while the prompt is showing re-stamps the background time (onBackgrounded)
        // and the next check would find the session "freshly" unlocked.
        unlocked = false
        return true
    }

    /** Marks the current session as authenticated. */
    fun markUnlocked() {
        unlocked = true
        backgroundedAt = 0L
    }

    /** Records when the app went to the background so the grace timeout can be measured. */
    fun onBackgrounded(now: Long = System.currentTimeMillis()) {
        if (unlocked) backgroundedAt = now
    }

    private fun timeoutMillis(context: Context): Long {
        val seconds = Preferences.getInteger(
            context,
            PREFERENCE_APP_LOCK_TIMEOUT,
            DEFAULT_TIMEOUT_SECONDS
        )
        return seconds * 1000L
    }
}

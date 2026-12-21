/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data

import android.content.Context
import com.aurora.Constants
import com.aurora.store.BuildConfig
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
        /** False on TV, whose activity has no lock to enforce the setting with. */
        val isSupported: Boolean
            get() = BuildConfig.FLAVOR != Constants.FLAVOUR_TV

        // Grace period before a backgrounded app re-locks, in seconds
        const val DEFAULT_TIMEOUT_SECONDS = 30

        /** The grace periods settings offers, in seconds; 0 locks once the app leaves the screen. */
        val TIMEOUT_OPTIONS = listOf(0, DEFAULT_TIMEOUT_SECONDS, 60, 300)

        fun timeoutSeconds(context: Context): Int =
            Preferences.getInteger(context, PREFERENCE_APP_LOCK_TIMEOUT, DEFAULT_TIMEOUT_SECONDS)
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
        if (now - backgroundedAt < timeoutMillis) {
            // Back in time: the app is in the foreground again, so the clock stops. Left
            // running, a later check (an activity recreated by a rotation) would count the
            // whole time since and lock a session that never left the screen again.
            backgroundedAt = 0L
            return false
        }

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

    private fun timeoutMillis(context: Context): Long = timeoutSeconds(context) * 1000L
}

internal data class WindowPrivacy(val secure: Boolean, val recentsScreenshot: Boolean)

/**
 * While locked the window is secure. Unlocked with the lock on, it only stays out of Recents,
 * where the platform can do that alone (Android 13+, [canHideRecentsOnly]): below that,
 * FLAG_SECURE is the only way, and a thumbnail would show what the lock hides.
 */
internal fun windowPrivacy(lockEnabled: Boolean, locked: Boolean, canHideRecentsOnly: Boolean) =
    WindowPrivacy(
        secure = locked || (lockEnabled && !canHideRecentsOnly),
        recentsScreenshot = !lockEnabled
    )

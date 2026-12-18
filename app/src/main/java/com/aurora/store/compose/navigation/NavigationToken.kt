/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.navigation

import android.content.Context
import android.content.Intent
import android.os.Parcelable
import androidx.core.content.IntentCompat
import com.aurora.store.util.Preferences
import java.security.MessageDigest
import java.util.UUID

/**
 * ComposeActivity is exported, so it honours only a [Screen] with this install's private
 * token. It is stored, so notification intents outlive a process death.
 */
object NavigationToken {

    private const val EXTRA = "SCREEN_TOKEN"
    private const val PREFERENCE = "PREFERENCE_NAVIGATION_TOKEN"

    @Synchronized
    private fun get(context: Context): String {
        val prefs = Preferences.getPrefs(context)
        prefs.getString(PREFERENCE, null)?.let { return it }
        return UUID.randomUUID().toString().also {
            prefs.edit().putString(PREFERENCE, it).commit()
        }
    }

    internal fun matches(expected: String, presented: String?): Boolean =
        !presented.isNullOrEmpty() &&
            MessageDigest.isEqual(expected.toByteArray(), presented.toByteArray())

    fun Intent.putScreen(context: Context, screen: Screen): Intent = apply {
        putExtra(Screen.PARCEL_KEY, screen as Parcelable)
        putExtra(EXTRA, get(context))
    }

    /** Null unless Aurora built it, or when the extras can't be read (a malformed parcel) */
    fun Intent.trustedScreen(context: Context): Screen? = runCatching {
        if (!matches(get(context), getStringExtra(EXTRA))) return null
        IntentCompat.getParcelableExtra(this, Screen.PARCEL_KEY, Screen::class.java)
    }.getOrNull()
}

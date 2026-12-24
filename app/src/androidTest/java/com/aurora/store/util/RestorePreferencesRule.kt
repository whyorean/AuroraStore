/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/** Puts the app's settings back as they were before the test, for tests run on a used install. */
class RestorePreferencesRule : TestWatcher() {

    private val prefs: SharedPreferences
        get() = Preferences.getPrefs(InstrumentationRegistry.getInstrumentation().targetContext)

    private var saved: Map<String, Any?> = emptyMap()

    override fun starting(description: Description) {
        saved = prefs.all.toMap()
    }

    override fun finished(description: Description) {
        // apply() may still be writing when the instrumentation process exits
        prefs.edit(commit = true) {
            clear()
            saved.forEach { (key, value) ->
                when (value) {
                    is String -> putString(key, value)
                    is Int -> putInt(key, value)
                    is Long -> putLong(key, value)
                    is Float -> putFloat(key, value)
                    is Boolean -> putBoolean(key, value)
                    is Set<*> -> putStringSet(key, value.filterIsInstance<String>().toSet())
                }
            }
        }
    }
}

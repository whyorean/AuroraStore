/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.extensions

import android.app.UiModeManager
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.getSystemService

/**
 * AppCompat's night mode reaches only AppCompat activities, not the window or the splash
 * screen drawn from the XML theme, so from Android 12 the system gets the app's mode too.
 */
fun setAppTheme(context: Context, themeStyle: Int) {
    AppCompatDelegate.setDefaultNightMode(
        when (themeStyle) {
            1 -> AppCompatDelegate.MODE_NIGHT_NO
            2 -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
    )

    if (isSAndAbove) {
        context.getSystemService<UiModeManager>()?.setApplicationNightMode(
            when (themeStyle) {
                1 -> UiModeManager.MODE_NIGHT_NO
                2 -> UiModeManager.MODE_NIGHT_YES
                // For an app's own mode, AUTO means none of its own: the system's applies
                else -> UiModeManager.MODE_NIGHT_AUTO
            }
        )
    }
}

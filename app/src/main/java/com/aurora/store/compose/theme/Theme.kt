/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2024-2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.theme

import android.content.SharedPreferences
import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.aurora.store.util.Preferences

// enableEdgeToEdge's own defaults, which it doesn't expose
private val LightScrim = AndroidColor.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DarkScrim = AndroidColor.argb(0x80, 0x1b, 0x1b, 0x1b)

/**
 * App theme for Aurora Store based on [MaterialExpressiveTheme]
 */
@Composable
fun AuroraTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current

    var themeStyle by remember {
        mutableIntStateOf(Preferences.getInteger(context, Preferences.PREFERENCE_THEME_STYLE))
    }
    var dynamicColor by remember {
        mutableStateOf(
            Preferences.getBoolean(
                context,
                Preferences.PREFERENCE_DYNAMIC_COLORS,
                Preferences.dynamicColorsDefault
            )
        )
    }
    var blackTheme by remember {
        mutableStateOf(Preferences.getBoolean(context, Preferences.PREFERENCE_BLACK_THEME))
    }
    DisposableEffect(Unit) {
        val prefs = Preferences.getPrefs(context)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                Preferences.PREFERENCE_THEME_STYLE ->
                    themeStyle = Preferences.getInteger(context, key)

                Preferences.PREFERENCE_DYNAMIC_COLORS ->
                    dynamicColor =
                        Preferences.getBoolean(context, key, Preferences.dynamicColorsDefault)

                Preferences.PREFERENCE_BLACK_THEME ->
                    blackTheme = Preferences.getBoolean(context, key)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val useDynamicColor = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val lightScheme = if (useDynamicColor) {
        dynamicLightColorScheme(context)
    } else {
        BrandLightColorScheme
    }

    val darkScheme = if (useDynamicColor) {
        dynamicDarkColorScheme(context)
    } else {
        BrandDarkColorScheme
    }

    val darkTheme = when (themeStyle) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }

    val colorScheme = when {
        !darkTheme -> lightScheme
        blackTheme -> darkScheme.toBlack()
        else -> darkScheme
    }

    // enableEdgeToEdge picks the bars' icons and pre-Q scrim from the system's dark mode, which
    // the user can override here; re-apply it with the theme's
    val activity = LocalActivity.current
    if (!LocalView.current.isInEditMode) {
        SideEffect {
            (activity as? ComponentActivity)?.enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.auto(
                    AndroidColor.TRANSPARENT,
                    AndroidColor.TRANSPARENT
                ) { darkTheme },
                navigationBarStyle = SystemBarStyle.auto(LightScrim, DarkScrim) { darkTheme }
            )
        }
    }

    MaterialExpressiveTheme(colorScheme = colorScheme, shapes = AuroraShapes, content = content)
}

private fun ColorScheme.toBlack(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black
)

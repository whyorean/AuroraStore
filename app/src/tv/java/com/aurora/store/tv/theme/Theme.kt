/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme as Material3ColorScheme
import androidx.compose.material3.LocalContentColor as Material3LocalContentColor
import androidx.compose.material3.MaterialTheme as Material3Theme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.tv.material3.ColorScheme
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.darkColorScheme
import androidx.tv.material3.lightColorScheme
import com.aurora.store.compose.composition.LocalButtonHost
import com.aurora.store.compose.composition.LocalPopupHost
import com.aurora.store.compose.theme.AuroraTheme
import com.aurora.store.tv.ui.panel.PanelPopupHost

/** The phone's theme, which reused phone pages draw with, mirrored into Compose for TV. */
@Composable
fun Theme(content: @Composable () -> Unit) {
    AuroraTheme {
        val material3 = Material3Theme.colorScheme
        MaterialTheme(colorScheme = material3.toTv()) {
            Surface(modifier = Modifier.fillMaxSize()) {
                CompositionLocalProvider(
                    Material3LocalContentColor provides material3.onSurface,
                    LocalIndication provides remember(material3.onSurface) {
                        FocusIndication(material3.onSurface)
                    },
                    LocalPopupHost provides PanelPopupHost,
                    LocalButtonHost provides TvButtonHost
                ) {
                    content()
                }
            }
        }
    }
}

private fun Material3ColorScheme.toTv(): ColorScheme {
    val scheme = if (background.luminance() < 0.5f) darkColorScheme() else lightColorScheme()
    return scheme.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        inversePrimary = inversePrimary,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceTint = surfaceTint,
        inverseSurface = inverseSurface,
        inverseOnSurface = inverseOnSurface,
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
        border = outline,
        borderVariant = outlineVariant,
        scrim = scrim
    )
}

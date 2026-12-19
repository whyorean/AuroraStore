/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Whether the active [MaterialTheme] is dark.
 *
 * Derived from the resolved color scheme rather than [androidx.compose.foundation.isSystemInDarkTheme]
 * so it stays correct when the user forces a light/dark theme that differs from the system setting.
 */
@Composable
@ReadOnlyComposable
private fun isAppInDarkTheme(): Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f

/**
 * Amber used to flag warnings/caveats. Lightened in dark theme for adequate contrast.
 */
val warningColor: Color
    @Composable @ReadOnlyComposable
    get() = if (isAppInDarkTheme()) Color(0xFFFFB74D) else Color(0xFFB85000)

/**
 * Green used to flag positive/success states. Lightened in dark theme for adequate contrast.
 */
val successColor: Color
    @Composable @ReadOnlyComposable
    get() = if (isAppInDarkTheme()) Color(0xFF5BD27A) else Color(0xFF177A32)

val colorGreen: Color
    @Composable @ReadOnlyComposable
    get() = if (isAppInDarkTheme()) Color(0xFF81C784) else Color(0xFF388E3C)

val colorRed: Color
    @Composable @ReadOnlyComposable
    get() = if (isAppInDarkTheme()) Color(0xFFE57373) else Color(0xFFD32F2F)

/**
 * Brand color schemes seeded from Aurora's accent (#6C63FF), used on devices that don't support
 * dynamic color (Android 11 and below) so the full palette stays on-brand instead of falling back
 * to Material's default purple baseline.
 */
val BrandLightColorScheme = lightColorScheme(
    primary = Color(0xFF5B52EE),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE4DFFF),
    onPrimaryContainer = Color(0xFF1A0066),
    secondary = Color(0xFF5C5D72),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE1E0F9),
    onSecondaryContainer = Color(0xFF191A2C),
    tertiary = Color(0xFF78536B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD8EE),
    onTertiaryContainer = Color(0xFF2E1126),
    background = Color(0xFFFCF8FF),
    onBackground = Color(0xFF1B1B21),
    surface = Color(0xFFFCF8FF),
    onSurface = Color(0xFF1B1B21),
    surfaceVariant = Color(0xFFE4E1EC),
    onSurfaceVariant = Color(0xFF47464F),
    outline = Color(0xFF777680),
    outlineVariant = Color(0xFFC8C5D0),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    inversePrimary = Color(0xFFC4C0FF),
    inverseSurface = Color(0xFF313034),
    inverseOnSurface = Color(0xFFF3EFF4),
    surfaceDim = Color(0xFFDCD8E3),
    surfaceBright = Color(0xFFFCF8FF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F2FD),
    surfaceContainer = Color(0xFFF0ECF7),
    surfaceContainerHigh = Color(0xFFEAE6F2),
    surfaceContainerHighest = Color(0xFFE4E1EC),
    primaryFixed = Color(0xFFE3DFFF),
    primaryFixedDim = Color(0xFFC4C0FF),
    onPrimaryFixed = Color(0xFF100069),
    onPrimaryFixedVariant = Color(0xFF3622CA),
    secondaryFixed = Color(0xFFE3E0F9),
    secondaryFixedDim = Color(0xFFC7C4DD),
    onSecondaryFixed = Color(0xFF1A1A2C),
    onSecondaryFixedVariant = Color(0xFF464559),
    tertiaryFixed = Color(0xFFFFD8EA),
    tertiaryFixedDim = Color(0xFFEAB9D1),
    onTertiaryFixed = Color(0xFF2F1123),
    onTertiaryFixedVariant = Color(0xFF603B4F)
)

val BrandDarkColorScheme = darkColorScheme(
    primary = Color(0xFFC8BFFF),
    onPrimary = Color(0xFF31149C),
    primaryContainer = Color(0xFF534BD6),
    onPrimaryContainer = Color(0xFFE4DFFF),
    secondary = Color(0xFFC5C4DD),
    onSecondary = Color(0xFF2E2F42),
    secondaryContainer = Color(0xFF444559),
    onSecondaryContainer = Color(0xFFE1E0F9),
    tertiary = Color(0xFFE8B9D5),
    onTertiary = Color(0xFF46263B),
    tertiaryContainer = Color(0xFF5E3C52),
    onTertiaryContainer = Color(0xFFFFD8EE),
    background = Color(0xFF131318),
    onBackground = Color(0xFFE4E1E9),
    surface = Color(0xFF131318),
    onSurface = Color(0xFFE4E1E9),
    surfaceVariant = Color(0xFF47464F),
    onSurfaceVariant = Color(0xFFC8C5D0),
    outline = Color(0xFF918F9A),
    outlineVariant = Color(0xFF47464F),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    // The light scheme's primary, for actions on the light inverse surface (snackbars)
    inversePrimary = Color(0xFF5B52EE),
    inverseSurface = Color(0xFFE5E1E6),
    inverseOnSurface = Color(0xFF313034),
    surfaceDim = Color(0xFF13131A),
    surfaceBright = Color(0xFF393841),
    surfaceContainerLowest = Color(0xFF0E0D15),
    surfaceContainerLow = Color(0xFF1B1B23),
    surfaceContainer = Color(0xFF1F1F27),
    surfaceContainerHigh = Color(0xFF2A2931),
    surfaceContainerHighest = Color(0xFF35343C),
    primaryFixed = Color(0xFFE3DFFF),
    primaryFixedDim = Color(0xFFC4C0FF),
    onPrimaryFixed = Color(0xFF100069),
    onPrimaryFixedVariant = Color(0xFF3622CA),
    secondaryFixed = Color(0xFFE3E0F9),
    secondaryFixedDim = Color(0xFFC7C4DD),
    onSecondaryFixed = Color(0xFF1A1A2C),
    onSecondaryFixedVariant = Color(0xFF464559),
    tertiaryFixed = Color(0xFFFFD8EA),
    tertiaryFixedDim = Color(0xFFEAB9D1),
    onTertiaryFixed = Color(0xFF2F1123),
    onTertiaryFixedVariant = Color(0xFF603B4F)
)

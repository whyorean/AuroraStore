/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLocale
import java.text.NumberFormat
import java.util.Locale

private const val MAX_BADGE_COUNT = 99

fun badgeText(count: Int, locale: Locale): String {
    val format = NumberFormat.getIntegerInstance(locale)
    return if (count > MAX_BADGE_COUNT) {
        "${format.format(MAX_BADGE_COUNT)}+"
    } else {
        format.format(count)
    }
}

@Composable
fun badgeText(count: Int): String = badgeText(count, LocalLocale.current.platformLocale)

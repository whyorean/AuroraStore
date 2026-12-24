/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.spoof

import androidx.annotation.StringRes
import com.aurora.store.R
import java.util.Properties

enum class DeviceFormFactor(@StringRes val title: Int) {
    PHONE(R.string.device_group_phones),
    TABLET(R.string.device_group_tablets),
    COMPUTER(R.string.device_group_computers),
    TV(R.string.device_group_tvs),
    WATCH(R.string.device_group_watches),
    CAR(R.string.device_group_cars)
}

private const val TABLET_MIN_WIDTH_DP = 600
private const val DENSITY_BASELINE = 160

fun Properties.formFactor(): DeviceFormFactor {
    val features = getProperty("Features").orEmpty().split(',').map { it.trim() }.toSet()
    return when {
        "android.hardware.type.watch" in features -> DeviceFormFactor.WATCH
        "android.hardware.type.automotive" in features -> DeviceFormFactor.CAR
        "android.hardware.type.television" in features ||
            "android.software.leanback" in features -> DeviceFormFactor.TV
        "android.hardware.type.pc" in features -> DeviceFormFactor.COMPUTER
        smallestWidthDp() >= TABLET_MIN_WIDTH_DP -> DeviceFormFactor.TABLET
        else -> DeviceFormFactor.PHONE
    }
}

private fun Properties.smallestWidthDp(): Int {
    val width = getProperty("Screen.Width")?.toIntOrNull() ?: return 0
    val height = getProperty("Screen.Height")?.toIntOrNull() ?: return 0
    val density = getProperty("Screen.Density")?.toIntOrNull()?.takeIf { it > 0 } ?: return 0
    return minOf(width, height) * DENSITY_BASELINE / density
}

fun Properties.matches(query: String): Boolean {
    val words = query.lowercase().split(' ').filter { it.isNotBlank() }
    if (words.isEmpty()) return true
    val text = listOf("UserReadableName", "Build.MANUFACTURER", "Build.MODEL", "Build.PRODUCT")
        .joinToString(" ") { getProperty(it).orEmpty() }
        .lowercase()
    return words.all { it in text }
}

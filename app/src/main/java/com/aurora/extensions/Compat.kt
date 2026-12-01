/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.extensions

import android.content.Context
import android.os.Build
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.StreamCluster
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_COMPAT_FILTER

/**
 * Device-compatibility filtering for the whole store surface.
 *
 * Aurora OSS upstream ships every app Play knows about; this fork hides apps the
 * running device cannot run:
 *  - **Android version**: Play lists each app's required OS as display text
 *    ("9", "6.0", "4.0.3") in [App.appInfo] under "REQUIRES"; it is parsed to an API
 *    level and apps requiring a newer Android than [Build.VERSION.SDK_INT] are hidden.
 *  - **CPU architecture**: when Play exposes the app's per-ABI config splits
 *    (`config.arm64_v8a`, `config.armeabi_v7a`, `config.x86`, `config.x86_64`), an app
 *    whose ABI set shares nothing with [Build.SUPPORTED_ABIS] is hidden. When Play does
 *    not expose splits (most catalog listings), the app is left in — Play's own
 *    device-targeted delivery already refuses to install it.
 *
 * Toggled by [Preferences.PREFERENCE_COMPAT_FILTER] (default on).
 */
private val KNOWN_ABIS =
    setOf("arm64-v8a", "armeabi-v7a", "armeabi", "x86", "x86_64", "mips", "mips64")

private val SPLIT_NAME = Regex("""^config\.(.+)$""")

/** Play's "requires Android" display text for this app, e.g. "9", "6.0"; null when unknown. */
fun App.minAndroidVersion(): String? = appInfo.appInfoMap["REQUIRES"]?.takeIf { it.isNotBlank() }

/** API level of [minAndroidVersion]; null when Play sent no parseable value. */
fun App.minSdkLevel(): Int? = minAndroidVersion()?.let(::apiLevelOf)

/** ABIs this app ships config splits for, e.g. {"arm64-v8a"}; empty when Play sent none. */
fun App.splitAbis(): Set<String> = dependencies.splits.mapNotNull { split ->
    SPLIT_NAME.find(split.name)?.groupValues?.get(1)?.let { raw ->
        when (raw) {
            "x86_64", "x86-64" -> "x86_64"
            "armeabi_v7a", "armeabi-v7a" -> "armeabi-v7a"
            "arm64_v8a", "arm64-v8a" -> "arm64-v8a"
            "mips64", "mips-64" -> "mips64"
            else -> raw.takeIf { it in KNOWN_ABIS }
        }
    }
}.toSet()

/** Whether this app can run on this device; unknown data never fails the check. */
fun App.isDeviceCompatible(context: Context): Boolean {
    if (!Preferences.getBoolean(context, PREFERENCE_COMPAT_FILTER, true)) return true

    val minSdk = minSdkLevel()
    if (minSdk != null && minSdk > Build.VERSION.SDK_INT) return false

    val abis = splitAbis()
    if (abis.isNotEmpty() && abis.none { it in Build.SUPPORTED_ABIS }) return false

    return true
}

/** Drops apps this device cannot run. */
fun List<App>.onlyCompatible(context: Context): List<App> =
    filter { it.isDeviceCompatible(context) }

/** Drops apps this device cannot run from a stream cluster. */
fun StreamCluster.onlyCompatibleClusters(context: Context): StreamCluster =
    copy(apps = apps.onlyCompatible(context))

/** Drops apps this device cannot run from every cluster of a stream bundle. */
fun List<StreamCluster>.onlyCompatibleClusters(context: Context): List<StreamCluster> =
    map { it.onlyCompatibleClusters(context) }

/**
 * Maps Play's display version ("9", "6.0", "4.0.3") to an API level.
 * Returns null for values it does not recognize ("Varies with device" never reaches
 * [App.minAndroidVersion], but defensive anyway).
 */
private fun apiLevelOf(version: String): Int? {
    val parts = version.trim().split(".")
    val major = parts.firstOrNull()?.toIntOrNull() ?: return null
    val minor = parts.getOrNull(1)?.toIntOrNull() ?: 0
    val micro = parts.getOrNull(2)?.toIntOrNull() ?: 0

    return when {
        major in 9..11 -> 28 + (major - 9) // 9 -> 28, 10 -> 29, 11 -> 30
        major == 12 -> 31
        major == 13 -> 33
        major == 14 -> 34
        major == 15 -> 35
        major == 16 -> 36
        major > 16 -> 36 + (major - 16) // Best guess for future releases
        major == 8 -> if (minor >= 1) 27 else 26
        major == 7 -> if (minor >= 1) 25 else 24
        major == 6 -> 23
        major == 5 -> if (minor >= 1) 22 else 21
        major == 4 -> when {
            micro >= 3 && minor == 0 -> 15 // 4.0.3
            minor >= 4 -> 19 // 4.4
            minor == 3 -> 18
            minor == 2 -> 17
            minor == 1 -> 16
            else -> 14 // 4.0
        }
        major == 3 -> 11 + minor // 3.0 -> 11, 3.1 -> 12, 3.2 -> 13
        major == 2 -> when {
            minor == 3 -> 9
            minor == 2 -> 8
            minor == 1 -> 7
            micro >= 1 -> 6 // 2.0.1
            else -> 5 // 2.0
        }
        major == 1 -> when {
            minor == 6 -> 4
            minor == 5 -> 3
            minor == 1 -> 2
            else -> 1
        }
        else -> null
    }
}

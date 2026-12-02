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
 *    The mapping covers every Android release from 1.0 up (see [apiLevelOf]).
 *  - **CPU architecture**: when Play exposes the app's per-ABI config splits
 *    (`config.arm64_v8a`, `config.armeabi_v7a`, `config.x86`, `config.x86_64`, ...), an
 *    app whose ABI set shares nothing with this device is hidden. The comparison
 *    understands ABI compatibility relationships:
 *      * 64-bit ARM devices that still ship 32-bit runtime run armeabi-v7a and armeabi
 *        apps; arm64-only devices (32-bit support dropped) do not.
 *      * A legacy armeabi (ARMv5) app runs on any device that still executes 32-bit
 *        ARM code.
 *    When Play does not expose splits (most catalog listings), the app is left in —
 *    Play's own device-targeted delivery already refuses to install it.
 *
 * Toggled by [Preferences.PREFERENCE_COMPAT_FILTER] (default on).
 */

/** Every ABI Android has ever shipped, canonical hyphenated spelling. */
private val KNOWN_ABIS =
    setOf("arm64-v8a", "armeabi-v7a", "armeabi", "x86", "x86_64", "mips", "mips64", "riscv64")

/** `config.arm64_v8a` style split names, as Play writes them. */
private val SPLIT_NAME = Regex("""^config\.(.+)$""")

/** Canonicalizes a split-name ABI token ("arm64_v8a", "x86-64", ...) to its Play spelling. */
private fun canonicalAbi(raw: String): String? {
    val token = raw.replace('-', '_').lowercase()
    return when (token) {
        "arm64_v8a" -> "arm64-v8a"
        "armeabi_v7a" -> "armeabi-v7a"
        "armeabi" -> "armeabi"
        "x86" -> "x86"
        "x86_64" -> "x86_64"
        "mips" -> "mips"
        "mips64", "mips_64" -> "mips64"
        "riscv64" -> "riscv64"
        else -> null
    }.takeIf { it in KNOWN_ABIS }
}

/** Whether this device can execute native code built for [appAbi]. */
private fun deviceSupports(appAbi: String): Boolean {
    if (appAbi in Build.SUPPORTED_ABIS) return true

    return when (appAbi) {
        // armeabi-v7a apps run on any device that still executes 32-bit ARM code; a
        // device that dropped 32-bit support does not list it in SUPPORTED_32_BIT_ABIS.
        "armeabi-v7a" -> Build.SUPPORTED_32_BIT_ABIS.any { it == "armeabi" || it == "armeabi-v7a" }
        // Legacy ARMv5 code runs wherever 32-bit ARM code runs.
        "armeabi" ->
            Build.SUPPORTED_32_BIT_ABIS.any { it == "armeabi" || it == "armeabi-v7a" } &&
                Build.SUPPORTED_ABIS.any { it == "armeabi" || it == "armeabi-v7a" }
        else -> false
    }
}

/** Play's "requires Android" display text for this app, e.g. "9", "6.0"; null when unknown. */
fun App.minAndroidVersion(): String? = appInfo.appInfoMap["REQUIRES"]?.takeIf { it.isNotBlank() }

/** API level of [minAndroidVersion]; null when Play sent no parseable value. */
fun App.minSdkLevel(): Int? = minAndroidVersion()?.let(::apiLevelOf)

/** ABIs this app ships config splits for, e.g. {"arm64-v8a"}; empty when Play sent none. */
fun App.splitAbis(): Set<String> = dependencies.splits.mapNotNull { split ->
    SPLIT_NAME.find(split.name)?.groupValues?.get(1)?.let(::canonicalAbi)
}.toSet()

/** Whether this app can run on this device; unknown data never fails the check. */
fun App.isDeviceCompatible(context: Context): Boolean {
    if (!Preferences.getBoolean(context, PREFERENCE_COMPAT_FILTER, true)) return true

    val minSdk = minSdkLevel()
    if (minSdk != null && minSdk > Build.VERSION.SDK_INT) return false

    val abis = splitAbis()
    if (abis.isNotEmpty() && abis.none { deviceSupports(it) }) return false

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
 * Maps Play's display version ("9", "6.0", "4.0.3", "4.4W", "12L") to an API level,
 * covering every Android release from 1.0 on. Returns null for values it does not
 * recognize ("Varies with device" never reaches [App.minAndroidVersion], but defensive
 * anyway). Localized digit scripts are normalized to ASCII first.
 */
private fun apiLevelOf(display: String): Int? {
    val version = asciiDigits(display.trim())
    if (version.isEmpty()) return null

    val parts = version.split(".")
    val head = parts.firstOrNull() ?: return null

    // Wear kernels ride the "4.4W" wording; Android 12L is "12L".
    val majorText = head.takeWhile { it.isDigit() }
    val suffix = head.dropWhile { it.isDigit() }.uppercase()
    if (suffix.contains('W')) return 20 // 4.4W / 4.4W.2

    val major = majorText.toIntOrNull() ?: return null
    val minor = parts.getOrNull(1)?.takeWhile { it.isDigit() }?.toIntOrNull() ?: 0
    val micro = parts.getOrNull(2)?.takeWhile { it.isDigit() }?.toIntOrNull() ?: 0

    return when {
        major == 12 && suffix.contains('L') -> 32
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
            micro >= 3 && minor == 0 -> 15 // 4.0.3 / 4.0.4
            minor >= 4 -> 19 // 4.4
            minor == 3 -> 18
            minor == 2 -> 17
            minor == 1 -> 16
            else -> 14 // 4.0
        }
        major == 3 -> 11 + minor // 3.0 -> 11, 3.1 -> 12, 3.2 -> 13
        major == 2 -> when {
            minor == 3 -> if (micro >= 3) 10 else 9 // 2.3.3+ -> 10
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

/** Normalizes any Unicode decimal digits to ASCII ("١٢" -> "12", "९" -> "9"). */
private fun asciiDigits(text: String): String = buildString {
    for (char in text) append(if (char.isDigit() && char !in '0'..'9') '0' + Character.digit(char, 10) else char)
}

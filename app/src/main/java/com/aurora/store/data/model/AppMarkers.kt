/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.model

import androidx.compose.runtime.Immutable

enum class AppMarker {
    INSTALLED,
    UPDATE
}

@Immutable
data class AppMarkers(
    val installed: Set<String> = emptySet(),
    val updatable: Set<String> = emptySet()
) {

    fun markerFor(packageName: String): AppMarker? = when {
        packageName !in installed -> null
        packageName in updatable -> AppMarker.UPDATE
        else -> AppMarker.INSTALLED
    }
}

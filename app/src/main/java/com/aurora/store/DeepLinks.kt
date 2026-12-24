/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store

import com.aurora.store.compose.navigation.Screen

private val packageName = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")
private const val MAX_PACKAGE_NAME_LENGTH = 255
private const val MAX_SEARCH_QUERY_LENGTH = 100

internal fun isPackageName(value: String): Boolean =
    value.length <= MAX_PACKAGE_NAME_LENGTH && packageName.matches(value)

internal fun listingFor(keyword: String?, id: String?): Screen? {
    val value = id?.trim().orEmpty()
    if (value.isEmpty()) return null
    return when (keyword) {
        "dev", "developer" -> when {
            value.toLongOrNull() != null -> Screen.DevProfile(value)
            else -> Screen.PublisherProfile(value)
        }

        else -> if (isPackageName(value)) Screen.AppDetails(value) else null
    }
}

internal fun searchFor(query: String?): Screen? = query?.trim()
    ?.take(MAX_SEARCH_QUERY_LENGTH)
    ?.takeIf { it.isNotEmpty() }
    ?.let { Screen.Search(it) }

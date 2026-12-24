/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import java.util.Properties
import kotlinx.serialization.Serializable

/**
 * Device properties gplayapi reads from the live Configuration. They follow a display
 * size change or an attached keyboard, so read fresh they would move the fingerprint,
 * and every move re-registers the device: a new GSF id, or another dispenser request.
 */
private val CONFIGURATION_KEYS = listOf(
    "Screen.Density",
    "ScreenLayout",
    "Keyboard",
    "HasHardKeyboard",
    "Navigation",
    "HasFiveWayNavigation",
    "TouchScreen"
)

@Serializable
internal data class PinnedConfiguration(val build: String, val values: Map<String, String>)

internal fun pinConfiguration(
    properties: Properties,
    pinned: PinnedConfiguration?
): PinnedConfiguration? {
    val build = properties.getProperty("Build.FINGERPRINT").orEmpty()
    if (pinned != null && pinned.build == build) {
        pinned.values.forEach { (key, value) -> properties.setProperty(key, value) }
        return null
    }
    val values = CONFIGURATION_KEYS.mapNotNull { key ->
        properties.getProperty(key)?.let { key to it }
    }.toMap()
    return PinnedConfiguration(build, values)
}

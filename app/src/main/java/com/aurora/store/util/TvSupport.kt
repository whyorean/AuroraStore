/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import com.aurora.Constants
import com.aurora.store.BuildConfig
import com.aurora.store.data.model.PermissionType
import com.aurora.store.util.Preferences.PREFERENCES_UPDATES_RESTRICTIONS_BATTERY
import com.aurora.store.util.Preferences.PREFERENCES_UPDATES_RESTRICTIONS_IDLE
import com.aurora.store.util.Preferences.PREFERENCES_UPDATES_RESTRICTIONS_METERED

/** What the TV app leaves out of shared settings because a TV lacks the hardware or system screen. */
object TvSupport {

    val isTv: Boolean
        get() = BuildConfig.FLAVOR == Constants.FLAVOUR_TV

    /** TVs run on mains power: the system never reports a low battery. */
    fun updateRestrictions(isTv: Boolean = this.isTv): List<String> = listOfNotNull(
        PREFERENCES_UPDATES_RESTRICTIONS_METERED,
        PREFERENCES_UPDATES_RESTRICTIONS_IDLE,
        PREFERENCES_UPDATES_RESTRICTIONS_BATTERY.takeUnless { isTv }
    )

    /** Android TV has no screen to exempt an app from battery optimization or to set its links. */
    fun permissionTypes(isTv: Boolean = this.isTv): List<PermissionType> = if (isTv) {
        PermissionType.entries - setOf(PermissionType.DOZE_WHITELIST, PermissionType.APP_LINKS)
    } else {
        PermissionType.entries
    }

    /** Android TV has no per-app or per-channel notification settings screens. */
    fun hasNotificationSettings(isTv: Boolean = this.isTv): Boolean = !isTv

    /** The TV home has no default tab and always shows For you. */
    fun hasHomeLayoutOptions(isTv: Boolean = this.isTv): Boolean = !isTv

    /** Doze never starts on a device that is always plugged in, so TV needs no exemption. */
    fun ignoresBatteryOptimizations(isTv: Boolean = this.isTv, exemptedBySystem: Boolean): Boolean =
        isTv || exemptedBySystem
}

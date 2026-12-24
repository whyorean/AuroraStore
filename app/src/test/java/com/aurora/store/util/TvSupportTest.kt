/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import com.aurora.store.data.model.PermissionType
import com.aurora.store.util.Preferences.PREFERENCES_UPDATES_RESTRICTIONS_BATTERY
import com.aurora.store.util.Preferences.PREFERENCES_UPDATES_RESTRICTIONS_IDLE
import com.aurora.store.util.Preferences.PREFERENCES_UPDATES_RESTRICTIONS_METERED
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TvSupportTest {

    @Test
    fun batteryRestrictionHiddenOnTv() {
        assertThat(TvSupport.updateRestrictions(isTv = true)).containsExactly(
            PREFERENCES_UPDATES_RESTRICTIONS_METERED,
            PREFERENCES_UPDATES_RESTRICTIONS_IDLE
        ).inOrder()
        assertThat(TvSupport.updateRestrictions(isTv = false)).containsExactly(
            PREFERENCES_UPDATES_RESTRICTIONS_METERED,
            PREFERENCES_UPDATES_RESTRICTIONS_IDLE,
            PREFERENCES_UPDATES_RESTRICTIONS_BATTERY
        ).inOrder()
    }

    @Test
    fun batteryExemptionAndAppLinksHiddenOnTv() {
        assertThat(TvSupport.permissionTypes(isTv = true))
            .containsNoneOf(PermissionType.DOZE_WHITELIST, PermissionType.APP_LINKS)
        assertThat(TvSupport.permissionTypes(isTv = false))
            .containsExactlyElementsIn(PermissionType.entries)
    }

    @Test
    fun notificationSystemLinksHiddenOnTv() {
        assertThat(TvSupport.hasNotificationSettings(isTv = true)).isFalse()
        assertThat(TvSupport.hasNotificationSettings(isTv = false)).isTrue()
    }

    @Test
    fun homeLayoutOptionsHiddenOnTv() {
        assertThat(TvSupport.hasHomeLayoutOptions(isTv = true)).isFalse()
        assertThat(TvSupport.hasHomeLayoutOptions(isTv = false)).isTrue()
    }

    @Test
    fun tvRunsUnrestrictedByBatteryOptimizations() {
        assertThat(TvSupport.ignoresBatteryOptimizations(isTv = true, exemptedBySystem = false))
            .isTrue()
        assertThat(TvSupport.ignoresBatteryOptimizations(isTv = false, exemptedBySystem = false))
            .isFalse()
        assertThat(TvSupport.ignoresBatteryOptimizations(isTv = false, exemptedBySystem = true))
            .isTrue()
    }
}

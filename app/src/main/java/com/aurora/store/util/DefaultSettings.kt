/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import android.app.LocaleManager
import android.content.Context
import android.content.SharedPreferences
import android.os.LocaleList
import androidx.core.content.edit
import androidx.core.content.getSystemService
import com.aurora.extensions.areNotificationsEnabled
import com.aurora.extensions.isIgnoringBatteryOptimizations
import com.aurora.extensions.isTAndAbove
import com.aurora.store.data.model.UpdateMode
import com.aurora.store.data.providers.SpoofProvider
import com.aurora.store.util.Preferences.PREFERENCES_UPDATES_RESTRICTIONS
import com.aurora.store.util.Preferences.PREFERENCES_UPDATES_RESTRICTIONS_BATTERY
import com.aurora.store.util.Preferences.PREFERENCES_UPDATES_RESTRICTIONS_IDLE
import com.aurora.store.util.Preferences.PREFERENCES_UPDATES_RESTRICTIONS_METERED
import com.aurora.store.util.Preferences.PREFERENCE_APP_LOCK_ENABLED
import com.aurora.store.util.Preferences.PREFERENCE_APP_LOCK_TIMEOUT
import com.aurora.store.util.Preferences.PREFERENCE_AUTO_DELETE
import com.aurora.store.util.Preferences.PREFERENCE_BLACK_THEME
import com.aurora.store.util.Preferences.PREFERENCE_CONFIRM_EXTERNAL_DEEPLINK
import com.aurora.store.util.Preferences.PREFERENCE_DEFAULT_SELECTED_TAB
import com.aurora.store.util.Preferences.PREFERENCE_DISPENSER_URLS
import com.aurora.store.util.Preferences.PREFERENCE_DOWNLOAD_SYSTEM_LANGUAGES
import com.aurora.store.util.Preferences.PREFERENCE_DYNAMIC_COLORS
import com.aurora.store.util.Preferences.PREFERENCE_FILTER_AURORA_ONLY
import com.aurora.store.util.Preferences.PREFERENCE_FILTER_FDROID
import com.aurora.store.util.Preferences.PREFERENCE_FILTER_INSTALLERS
import com.aurora.store.util.Preferences.PREFERENCE_FOR_YOU
import com.aurora.store.util.Preferences.PREFERENCE_INSTALLER_ID
import com.aurora.store.util.Preferences.PREFERENCE_LANGUAGES
import com.aurora.store.util.Preferences.PREFERENCE_MICROG_AUTH
import com.aurora.store.util.Preferences.PREFERENCE_NOTIFICATION_PROGRESS
import com.aurora.store.util.Preferences.PREFERENCE_PRIVACY_REPORTS
import com.aurora.store.util.Preferences.PREFERENCE_PROXY_INFO
import com.aurora.store.util.Preferences.PREFERENCE_PROXY_URL
import com.aurora.store.util.Preferences.PREFERENCE_SELF_UPDATE_ENABLED
import com.aurora.store.util.Preferences.PREFERENCE_THEME_STYLE
import com.aurora.store.util.Preferences.PREFERENCE_UPDATES_AUTO
import com.aurora.store.util.Preferences.PREFERENCE_UPDATES_CHECK_INTERVAL
import com.aurora.store.util.Preferences.PREFERENCE_UPDATES_EXTENDED
import com.aurora.store.util.Preferences.PREFERENCE_UPDATES_WARN_PERMISSIONS
import com.aurora.store.util.Preferences.PREFERENCE_UPDATES_WARN_TRACKERS
import com.aurora.store.util.Preferences.PREFERENCE_VENDING_VERSION

object DefaultSettings {

    /**
     * Every key the Settings screens write, removed by a reset. Accounts, favorites, hidden
     * apps, onboarding, recent searches and update or download state are not settings.
     */
    val KEYS: Set<String> = setOf(
        // Updates
        PREFERENCE_UPDATES_AUTO,
        PREFERENCE_UPDATES_CHECK_INTERVAL,
        PREFERENCES_UPDATES_RESTRICTIONS,
        PREFERENCES_UPDATES_RESTRICTIONS_METERED,
        PREFERENCES_UPDATES_RESTRICTIONS_IDLE,
        PREFERENCES_UPDATES_RESTRICTIONS_BATTERY,
        PREFERENCE_UPDATES_EXTENDED,
        PREFERENCE_UPDATES_WARN_TRACKERS,
        PREFERENCE_UPDATES_WARN_PERMISSIONS,
        PREFERENCE_SELF_UPDATE_ENABLED,
        PREFERENCE_FILTER_FDROID,
        PREFERENCE_FILTER_AURORA_ONLY,
        PREFERENCE_FILTER_INSTALLERS,
        PREFERENCE_INSTALLER_ID,
        PREFERENCE_AUTO_DELETE,
        PREFERENCE_NOTIFICATION_PROGRESS,
        PREFERENCE_LANGUAGES,
        PREFERENCE_DOWNLOAD_SYSTEM_LANGUAGES,
        PREFERENCE_THEME_STYLE,
        PREFERENCE_DYNAMIC_COLORS,
        PREFERENCE_BLACK_THEME,
        PREFERENCE_FOR_YOU,
        PREFERENCE_DEFAULT_SELECTED_TAB,
        PREFERENCE_DISPENSER_URLS,
        PREFERENCE_MICROG_AUTH,
        PREFERENCE_PROXY_URL,
        PREFERENCE_PROXY_INFO,
        PREFERENCE_APP_LOCK_ENABLED,
        PREFERENCE_APP_LOCK_TIMEOUT,
        PREFERENCE_CONFIRM_EXTERNAL_DEEPLINK,
        PREFERENCE_PRIVACY_REPORTS,
        PREFERENCE_VENDING_VERSION
    ) + SpoofProvider.SETTINGS_KEYS

    fun updateMode(context: Context): UpdateMode = when {
        context.isIgnoringBatteryOptimizations() -> UpdateMode.CHECK_AND_INSTALL
        context.areNotificationsEnabled() -> UpdateMode.CHECK_AND_NOTIFY
        else -> UpdateMode.DISABLED
    }

    fun write(context: Context) {
        Preferences.getPrefs(context).edit(commit = true) { putDefaults(context) }
    }

    /**
     * Puts every setting back as a new install has it, in one write to disk, so the restart
     * straight after can't lose part of it. The caller reschedules updates and restarts.
     */
    fun reset(context: Context) {
        Preferences.getPrefs(context).edit(commit = true) {
            KEYS.forEach { remove(it) }
            putDefaults(context)
        }
        if (isTAndAbove) {
            context.getSystemService<LocaleManager>()?.applicationLocales =
                LocaleList.getEmptyLocaleList()
        }
    }

    private fun SharedPreferences.Editor.putDefaults(context: Context) {
        // Filters
        putBoolean(PREFERENCE_FILTER_AURORA_ONLY, false)
        putBoolean(PREFERENCE_FILTER_FDROID, true)

        // Network
        putStringSet(PREFERENCE_DISPENSER_URLS, FlavouredUtil.defaultDispensers)
        putInt(PREFERENCE_VENDING_VERSION, 0)

        // Customization
        putInt(PREFERENCE_THEME_STYLE, 0)
        putInt(PREFERENCE_DEFAULT_SELECTED_TAB, 0)
        putBoolean(PREFERENCE_FOR_YOU, true)

        // Installer
        putBoolean(PREFERENCE_AUTO_DELETE, true)
        putInt(PREFERENCE_INSTALLER_ID, 0)

        // Updates
        putBoolean(PREFERENCE_UPDATES_EXTENDED, false)
        // On for new installs only: an upgrade never wrote it, so it reads the old default, off
        putBoolean(PREFERENCE_UPDATES_WARN_PERMISSIONS, true)
        putInt(PREFERENCE_UPDATES_AUTO, updateMode(context).ordinal)
        putInt(PREFERENCE_UPDATES_CHECK_INTERVAL, 3)
    }
}

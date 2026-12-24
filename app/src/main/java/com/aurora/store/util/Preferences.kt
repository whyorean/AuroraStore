/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.fragment.app.Fragment
import androidx.preference.PreferenceManager
import com.aurora.Constants
import com.aurora.extensions.isOneUI
import com.aurora.store.BuildConfig
import com.aurora.store.data.security.Secrets

object Preferences {

    /**
     * Keys whose values are credentials. They are sealed with the device's Keystore on write and
     * opened on read, so a backup of the preferences file does not carry them in the clear.
     */
    private val SECRET_KEYS = setOf(
        Constants.ACCOUNT_AAS_PLAIN,
        Constants.ACCOUNT_AUTH_PLAIN,
        PREFERENCE_AUTH_DATA,
        PREFERENCE_PROXY_INFO,
        // The URL as typed, which may carry the proxy's user:password
        PREFERENCE_PROXY_URL
    )

    // Defaults of keys read from more than one place: a key that is absent (restore, upgrade)
    // must behave as every toggle shows it
    const val DEFAULT_FILTER_FDROID = true
    const val DEFAULT_FOR_YOU = true

    const val PREFERENCE_DEFAULT = "PREFERENCE_DEFAULT"

    /**
     * Default for [PREFERENCE_DYNAMIC_COLORS]. Dynamic color is opt-out everywhere except One UI,
     * where Samsung's palette extraction tends to look off, so it defaults off and users can opt in.
     */
    val dynamicColorsDefault: Boolean
        get() = !isOneUI

    const val PREFERENCE_AUTH_DATA = "PREFERENCE_AUTH_DATA"
    const val PREFERENCE_INSTALLER_ID = "PREFERENCE_INSTALLER_ID"
    const val PREFERENCE_THEME_STYLE = "PREFERENCE_THEME_STYLE"
    const val PREFERENCE_DYNAMIC_COLORS = "PREFERENCE_DYNAMIC_COLORS"
    const val PREFERENCE_BLACK_THEME = "PREFERENCE_BLACK_THEME"
    const val PREFERENCE_FOR_YOU = "PREFERENCE_FOR_YOU"
    const val PREFERENCE_DEFAULT_SELECTED_TAB = "PREFERENCE_DEFAULT_SELECTED_TAB"
    const val PREFERENCE_INTRO = "PREFERENCE_INTRO"

    const val PREFERENCE_FILTER_FDROID = "PREFERENCE_FILTER_FDROID"
    const val PREFERENCE_FILTER_AURORA_ONLY = "PREFERENCE_FILTER_AURORA_ONLY"
    const val PREFERENCE_FILTER_INSTALLERS = "PREFERENCE_FILTER_INSTALLERS"
    const val PREFERENCE_PLAY_ATTRIBUTED_INSTALLS = "PREFERENCE_PLAY_ATTRIBUTED_INSTALLS"
    const val PREFERENCE_DHIZUKU_ATTRIBUTED_INSTALLS = "PREFERENCE_DHIZUKU_ATTRIBUTED_INSTALLS"
    const val PREFERENCE_REFUSED_UPDATES = "PREFERENCE_REFUSED_UPDATES"

    const val PREFERENCE_AUTO_DELETE = "PREFERENCE_AUTO_DELETE"

    const val PREFERENCE_NOTIFICATION_PROGRESS = "PREFERENCE_NOTIFICATION_PROGRESS"

    const val PREFERENCE_INSTALLATION_DEVICE_OWNER = "PREFERENCE_INSTALLATION_DEVICE_OWNER"
    const val PREFERENCE_DOWNLOAD_SYSTEM_LANGUAGES = "PREFERENCE_DOWNLOAD_SYSTEM_LANGUAGES"
    const val PREFERENCE_LANGUAGES = "PREFERENCE_LANGUAGES"

    const val PREFERENCE_PROXY_URL = "PREFERENCE_PROXY_URL"
    const val PREFERENCE_PROXY_INFO = "PREFERENCE_PROXY_INFO"

    const val PREFERENCE_MICROG_AUTH = "PREFERENCE_MICROG_AUTH"
    const val PREFERENCE_AUTH_VIA_MICROG = "PREFERENCE_AUTH_VIA_MICROG"

    const val PREFERENCE_DISPENSER_URLS = "PREFERENCE_DISPENSER_URLS"
    const val PREFERENCE_VENDING_VERSION = "PREFERENCE_VENDING_VERSION"

    const val PREFERENCE_UPDATES_EXTENDED = "PREFERENCE_UPDATES_EXTENDED"
    const val PREFERENCE_UPDATES_AUTO = "PREFERENCE_UPDATES_AUTO"
    const val PREFERENCE_UPDATES_LAST_CHECKED = "PREFERENCE_UPDATES_LAST_CHECKED"
    const val PREFERENCE_UPDATES_LAST_RESULT = "PREFERENCE_UPDATES_LAST_RESULT"
    const val PREFERENCE_UPDATES_OFF_NOTICE_DISMISSED = "PREFERENCE_UPDATES_OFF_NOTICE_DISMISSED"
    const val PREFERENCE_UPDATES_CHECK_INTERVAL = "PREFERENCE_UPDATES_CHECK_INTERVAL"
    const val PREFERENCE_UPDATES_WARN_TRACKERS = "PREFERENCE_UPDATES_WARN_TRACKERS"
    const val PREFERENCE_UPDATES_WARN_PERMISSIONS = "PREFERENCE_UPDATES_WARN_PERMISSIONS"
    const val PREFERENCE_UPDATES_SORT_BY = "PREFERENCE_UPDATES_SORT_BY"
    const val PREFERENCE_UPDATES_SORT_ORDER = "PREFERENCE_UPDATES_SORT_ORDER"
    const val PREFERENCES_UPDATES_RESTRICTIONS = "PREFERENCES_UPDATES_RESTRICTIONS"
    const val PREFERENCES_UPDATES_RESTRICTIONS_METERED = "PREFERENCES_UPDATES_RESTRICTIONS_METERED"
    const val PREFERENCES_UPDATES_RESTRICTIONS_IDLE = "PREFERENCES_UPDATES_RESTRICTIONS_IDLE"
    const val PREFERENCES_UPDATES_RESTRICTIONS_BATTERY = "PREFERENCES_UPDATES_RESTRICTIONS_BATTERY"

    const val PREFERENCE_INSTALLED_SORT_BY = "PREFERENCE_INSTALLED_SORT_BY"
    const val PREFERENCE_INSTALLED_SORT_ORDER = "PREFERENCE_INSTALLED_SORT_ORDER"
    const val PREFERENCE_INSTALLED_APP_TYPES = "PREFERENCE_INSTALLED_APP_TYPES"
    const val PREFERENCE_INSTALLED_INSTALLER = "PREFERENCE_INSTALLED_INSTALLER"

    const val PREFERENCE_BLACKLIST_SORT_BY = "PREFERENCE_BLACKLIST_SORT_BY"
    const val PREFERENCE_BLACKLIST_SORT_ORDER = "PREFERENCE_BLACKLIST_SORT_ORDER"
    const val PREFERENCE_BLACKLIST_APP_TYPES = "PREFERENCE_BLACKLIST_APP_TYPES"
    const val PREFERENCE_BLACKLIST_INSTALLER = "PREFERENCE_BLACKLIST_INSTALLER"

    const val PREFERENCE_DOWNLOADS_SORT_BY = "PREFERENCE_DOWNLOADS_SORT_BY"
    const val PREFERENCE_DOWNLOADS_SORT_ORDER = "PREFERENCE_DOWNLOADS_SORT_ORDER"

    const val PREFERENCE_MIGRATION_VERSION = "PREFERENCE_MIGRATION_VERSION"

    const val PREFERENCE_SELF_UPDATE_ENABLED = "PREFERENCE_SELF_UPDATE_ENABLED"

    const val PREFERENCE_APP_LOCK_ENABLED = "PREFERENCE_APP_LOCK_ENABLED"
    const val PREFERENCE_APP_LOCK_TIMEOUT = "PREFERENCE_APP_LOCK_TIMEOUT"

    const val PREFERENCE_CONFIRM_EXTERNAL_DEEPLINK = "PREFERENCE_CONFIRM_EXTERNAL_DEEPLINK"

    const val PREFERENCE_PRIVACY_REPORTS = "PREFERENCE_PRIVACY_REPORTS"

    private var prefs: SharedPreferences? = null

    fun getPrefs(context: Context): SharedPreferences = when (BuildConfig.FLAVOR) {
        "vanilla" -> {
            prefs ?: PreferenceManager.getDefaultSharedPreferences(context).also { prefs = it }
        }

        else -> {
            val prefName = "${context.packageName}_${BuildConfig.FLAVOR}_preferences"
            prefs ?: context.getSharedPreferences(prefName, Context.MODE_PRIVATE)
                .also { prefs = it }
        }
    }

    fun remove(context: Context, key: String) {
        getPrefs(context).edit { remove(key) }
    }

    /** Like [remove] but written to disk before returning, for code that may be killed next. */
    fun removeNow(context: Context, key: String) {
        getPrefs(context).edit(commit = true) { remove(key) }
    }

    fun putString(context: Context, key: String, value: String) {
        getPrefs(context).edit {
            putString(
                key,
                if (key in
                    SECRET_KEYS
                ) {
                    Secrets.codec.seal(value)
                } else {
                    value
                }
            )
        }
    }

    fun putStringSet(context: Context, key: String, value: Set<String>) {
        getPrefs(context).edit { putStringSet(key, value) }
    }

    fun putInteger(context: Context, key: String, value: Int) {
        getPrefs(context).edit { putInt(key, value) }
    }

    fun putFloat(context: Context, key: String, value: Float) {
        getPrefs(context).edit { putFloat(key, value) }
    }

    fun putLong(context: Context, key: String, value: Long) {
        getPrefs(context).edit { putLong(key, value) }
    }

    fun putBoolean(context: Context, key: String, value: Boolean) {
        getPrefs(context).edit { putBoolean(key, value) }
    }

    fun putBooleanNow(context: Context, key: String, value: Boolean) {
        getPrefs(context).edit(true) { putBoolean(key, value) }
    }

    fun getString(context: Context, key: String, default: String = ""): String {
        val value = getPrefs(context).getString(key, default).toString()
        return if (key in SECRET_KEYS) Secrets.codec.open(value) else value
    }

    fun sealStoredSecrets(context: Context): Boolean {
        val prefs = getPrefs(context)
        fun plain() = SECRET_KEYS.mapNotNull { key ->
            prefs.getString(key, null)
                ?.takeIf { it.isNotEmpty() && !Secrets.codec.isSealed(it) }
                ?.let { key to it }
        }

        val legacy = plain()
        if (legacy.isNotEmpty()) {
            prefs.edit(commit = true) {
                legacy.forEach { (key, value) -> putString(key, Secrets.codec.seal(value)) }
            }
        }
        return plain().isEmpty()
    }

    fun getStringSet(
        context: Context,
        key: String,
        default: Set<String> = emptySet()
    ): Set<String> = getPrefs(context).getStringSet(key, default) ?: emptySet()

    fun getInteger(context: Context, key: String, default: Int = 0): Int =
        getPrefs(context).getInt(key, default)

    fun getFloat(context: Context, key: String): Float = getPrefs(context).getFloat(key, 0.0f)

    fun getLong(context: Context, key: String): Long = getPrefs(context).getLong(key, 0L)

    fun getBoolean(context: Context, key: String, default: Boolean = false): Boolean =
        getPrefs(context).getBoolean(key, default)
}

/*Preference Extensions*/

fun Context.save(key: String, value: Int) = Preferences.putInteger(this, key, value)

fun Context.save(key: String, value: Boolean) = Preferences.putBoolean(this, key, value)

fun Context.save(key: String, value: String) = Preferences.putString(this, key, value)

fun Context.save(key: String, value: Set<String>) = Preferences.putStringSet(this, key, value)

fun Context.remove(key: String) = Preferences.remove(this, key)

fun Fragment.save(key: String, value: Int) = requireContext().save(key, value)

fun Fragment.save(key: String, value: Boolean) = requireContext().save(key, value)

fun Fragment.save(key: String, value: String) = requireContext().save(key, value)

fun Fragment.save(key: String, value: Set<String>) = requireContext().save(key, value)

fun Fragment.remove(key: String) = requireContext().remove(key)

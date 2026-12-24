/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import android.content.Context
import android.util.Log
import androidx.core.app.LocaleManagerCompat
import androidx.core.content.edit
import com.aurora.extensions.isHuawei
import com.aurora.extensions.toast
import com.aurora.extensions.withPlayRegion
import com.aurora.gplayapi.android.NativeDeviceProperties
import com.aurora.gplayapi.device.DeviceProfile
import com.aurora.gplayapi.device.DeviceRegistry
import com.aurora.store.R
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_DOWNLOAD_SYSTEM_LANGUAGES
import com.aurora.store.util.Preferences.PREFERENCE_LANGUAGES
import com.aurora.store.util.Preferences.PREFERENCE_VENDING_VERSION
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import java.util.Properties
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json

private const val TAG = "SpoofProvider"

/**
 * Provider class to work with device and locale spoofs
 */
@Singleton
class SpoofProvider @Inject constructor(
    private val json: Json,
    @ApplicationContext val context: Context
) : SpoofDeviceProvider(context) {

    companion object {
        private const val LOCALE_SPOOF_ENABLED = "LOCALE_SPOOF_ENABLED"
        private const val LOCALE_SPOOF_LANG = "LOCALE_SPOOF_LANG"
        private const val LOCALE_SPOOF_COUNTRY = "LOCALE_SPOOF_COUNTRY"

        private const val DEVICE_SPOOF_ENABLED = "DEVICE_SPOOF_ENABLED"
        private const val DEVICE_SPOOF_PROPERTIES = "DEVICE_SPOOF_PROPERTIES"
        private const val PINNED_CONFIGURATION = "PINNED_DEVICE_CONFIGURATION"

        val SETTINGS_KEYS = setOf(
            LOCALE_SPOOF_ENABLED,
            LOCALE_SPOOF_LANG,
            LOCALE_SPOOF_COUNTRY,
            DEVICE_SPOOF_ENABLED,
            DEVICE_SPOOF_PROPERTIES
        )

        /**
         * Gated decision 4: the live path always sends these, regardless of what GSF/Vending
         * build is actually installed. [NativeDeviceProperties] reads the real installed
         * versions - right for the device-config export flow, which wants the true values -
         * but Aurora's protocol (Finsky's User-Agent, `PsRhSigner.finskyVersion`, `AuthParams`,
         * `CheckinRequestBuilder`) has only ever been exercised against this exact vintage.
         * Sending the real installed version on the live path would announce a current Play
         * Store build while still speaking a 21.5.17-vintage protocol, a combination no real
         * Aurora install has ever sent.
         */
        private const val PINNED_GSF_VERSION = "203019037"
        private const val PINNED_VENDING_VERSION = "82151710"
        private const val PINNED_VENDING_VERSION_STRING = "21.5.17-21 [0] [PR] 326734551"
    }

    val availableSpoofDeviceProperties get() = availableDeviceProperties

    val availableLocales: List<Locale> by lazy {
        Locale.getAvailableLocales()
            .map { it.withPlayRegion() }
            .filter { it.language.isNotBlank() }
            .distinct()
            .sortedBy { it.displayName }
    }

    val deviceProperties: Properties
        get() {
            val currentProperties = if (isDeviceSpoofEnabled) {
                spoofDeviceProperties ?: nativeDeviceProperties
            } else {
                nativeDeviceProperties
            }
            setVendingVersion(currentProperties)
            return currentProperties
        }

    /**
     * The running device's real properties: gplayapi-android's [NativeDeviceProperties] reading
     * plus two things that are app policy rather than device reading, so the library
     * deliberately leaves them out - the live-path GSF/Vending version pin (see
     * [PINNED_GSF_VERSION]) and, on Huawei hardware, the Pixel 7a substitution
     * ([stripHuaweiProperties]), which depends on Aurora's own [isHuawei] and chooses which
     * device to present rather than reading the one actually running.
     *
     * Returns a fresh copy of [cachedNativeDeviceProperties] each time, since callers such as
     * [setVendingVersion] write into it.
     */
    val nativeDeviceProperties: Properties
        get() = Properties().apply { putAll(cachedNativeDeviceProperties) }

    /**
     * Read once per process. [deviceProfile] backs every Play call through gplayapi's session
     * supplier, and [NativeDeviceProperties.read] enumerates every EGL config, so reading it
     * per call cost GPU-driver work on each request.
     *
     * Deliberately never refreshed mid-process: gplayapi only uses the signed-in session while
     * its device fingerprint matches this profile, so a profile that moved under a running
     * process (a display-size change, a keyboard plugged in) would silently drop every call to
     * an anonymous session until restart. Frozen, the session keeps matching. Across cold
     * starts the configuration-derived values are pinned too ([pinConfiguration]), so only a
     * real device change (an OS update) makes AuthProvider re-authenticate.
     */
    private val cachedNativeDeviceProperties: Properties by lazy {
        val properties = NativeDeviceProperties.read(context)
        pinConfiguration(properties, storedConfigurationPin())?.let { pin ->
            Preferences.putString(context, PINNED_CONFIGURATION, json.encodeToString(pin))
        }
        properties.setProperty("GSF.version", PINNED_GSF_VERSION)
        properties.setProperty("Vending.version", PINNED_VENDING_VERSION)
        properties.setProperty("Vending.versionString", PINNED_VENDING_VERSION_STRING)
        if (isHuawei) stripHuaweiProperties(properties) else properties
    }

    private fun storedConfigurationPin(): PinnedConfiguration? =
        Preferences.getString(context, PINNED_CONFIGURATION).takeIf { it.isNotBlank() }?.let {
            runCatching { json.decodeFromString<PinnedConfiguration>(it) }.getOrNull()
        }

    /** Play request languages, primary first; the rest are fetched as extra language splits. */
    val languages: List<Locale>
        get() {
            val stored = Preferences.getString(context, PREFERENCE_LANGUAGES)
            if (stored.isNotBlank()) {
                val tags = runCatching { json.decodeFromString<List<String>>(stored) }
                    .getOrDefault(emptyList())
                val locales = tags.map { Locale.forLanguageTag(it).withPlayRegion() }
                    .filter { it.language.isNotBlank() }
                if (locales.isNotEmpty()) return locales.distinct()
            }
            return defaultLanguages()
        }

    fun setLanguages(locales: List<Locale>) {
        Preferences.putString(
            context,
            PREFERENCE_LANGUAGES,
            json.encodeToString(locales.map { it.toLanguageTag() })
        )
    }

    val followsSystemLanguage: Boolean
        get() = Preferences.getString(context, PREFERENCE_LANGUAGES).isBlank() &&
            !Preferences.getBoolean(context, LOCALE_SPOOF_ENABLED)

    fun useSystemLanguages() {
        Preferences.getPrefs(context).edit {
            remove(PREFERENCE_LANGUAGES)
            remove(LOCALE_SPOOF_ENABLED)
        }
    }

    fun systemLanguages(): List<Locale> = withSystemLanguages(phoneLocale())

    // What the user had before the language list existed: a spoofed locale, else the app
    // language set in Android's settings, else the phone's
    private fun defaultLanguages(): List<Locale> = withSystemLanguages(
        if (Preferences.getBoolean(context, LOCALE_SPOOF_ENABLED)) {
            spoofLocale
        } else {
            LocaleManagerCompat.getApplicationLocales(context)[0] ?: phoneLocale()
        }
    )

    // Asked of the system rather than Locale.getDefault(), which keeps an app language that was
    // just cleared until the activity restarts
    private fun phoneLocale(): Locale =
        LocaleManagerCompat.getSystemLocales(context)[0] ?: Locale.getDefault()

    private fun withSystemLanguages(locale: Locale): List<Locale> {
        val primary = locale.withPlayRegion()
        if (!Preferences.getBoolean(context, PREFERENCE_DOWNLOAD_SYSTEM_LANGUAGES)) {
            return listOf(primary)
        }
        val configured = LocaleManagerCompat.getSystemLocales(context)
        val system = (0 until configured.size())
            .mapNotNull { configured[it] }
            .filter { it.language.isNotBlank() }
            .map { it.withPlayRegion() }
        return (listOf(primary) + system).distinctBy { it.language }
    }

    /**
     * The device and primary language Play calls use, pinned until Splash calls
     * [applyChanges]: gplayapi answers any call whose device or locale differs from its
     * session's anonymously, so a change applied at once would quietly sign the user out.
     */
    private val applied = Pinned(::readApplied)

    private class Applied(
        val properties: Properties,
        val profile: DeviceProfile,
        val locale: Locale
    )

    fun applyChanges() = applied.refresh()

    val hasPendingChanges: Boolean
        get() {
            val stored = parseProfile(deviceProperties) ?: DeviceRegistry.default
            return stored.fingerprint != deviceProfile().fingerprint || languages.first() != locale
        }

    val locale: Locale
        get() = applied.current.locale

    /** Further languages for split APKs. Only a request header, so these apply at once. */
    val additionalLocales: List<Locale>
        get() = languages.filter { it.language != locale.language }.distinctBy { it.language }

    val appliedDeviceProperties: Properties
        get() = Properties().apply { putAll(applied.current.properties) }

    fun deviceProfile(): DeviceProfile = applied.current.profile

    /**
     * A device config selected before gplayapi v4 validated (33 required keys, 11 numeric)
     * can fail that validation now. Rather than let an [IllegalArgumentException] break every
     * Play call, an invalid *active* spoof is disabled here so Play calls fall back to the real
     * device, and the user is told once rather than left to wonder why Play requests started
     * failing.
     */
    private fun readApplied(): Applied {
        if (isDeviceSpoofEnabled && spoofDeviceProperties == null) {
            Log.e(TAG, "Active device spoof can't be read, disabling it")
            removeSpoofDeviceProperties()
            context.toast(R.string.toast_spoof_device_invalid)
        }
        var properties = deviceProperties
        val profile = parseProfile(properties) ?: run {
            if (isDeviceSpoofEnabled) {
                Log.e(TAG, "Active device spoof is invalid, disabling it")
                removeSpoofDeviceProperties()
                context.toast(R.string.toast_spoof_device_invalid)
                properties = deviceProperties
            }
            parseProfile(properties) ?: DeviceRegistry.default
        }
        return Applied(properties, profile, languages.first())
    }

    private fun parseProfile(properties: Properties): DeviceProfile? = try {
        DeviceRegistry.parse(properties.getProperty("Build.PRODUCT", "spoofed"), properties)
    } catch (exception: IllegalArgumentException) {
        Log.e(TAG, "Device properties are not a valid device profile", exception)
        null
    }

    val isDeviceSpoofEnabled: Boolean
        get() = Preferences.getBoolean(context, DEVICE_SPOOF_ENABLED)

    private val spoofLocale: Locale
        get() = Locale.Builder()
            .setLanguage(Preferences.getString(context, LOCALE_SPOOF_LANG))
            .setRegion(Preferences.getString(context, LOCALE_SPOOF_COUNTRY))
            .build()

    private val spoofDeviceProperties: Properties?
        get() = try {
            json.decodeFromString<Properties>(
                Preferences.getString(context, DEVICE_SPOOF_PROPERTIES)
            )
        } catch (exception: IllegalArgumentException) {
            Log.e(TAG, "Stored device spoof can't be decoded", exception)
            null
        }

    fun setSpoofDeviceProperties(properties: Properties) {
        Preferences.putBoolean(context, DEVICE_SPOOF_ENABLED, true)
        Preferences.putString(context, DEVICE_SPOOF_PROPERTIES, json.encodeToString(properties))
    }

    fun removeSpoofDeviceProperties() {
        Preferences.remove(context, DEVICE_SPOOF_ENABLED)
        Preferences.remove(context, DEVICE_SPOOF_PROPERTIES)
    }

    private fun setVendingVersion(currentProperties: Properties) {
        val vendingVersionIndex = Preferences.getInteger(context, PREFERENCE_VENDING_VERSION)
        if (vendingVersionIndex > 0) {
            val resources = context.resources
            val versionCode = resources.getStringArray(R.array.pref_vending_version_codes)
                .getOrNull(vendingVersionIndex) ?: return
            val versionString = resources.getStringArray(R.array.pref_vending_version)
                .getOrNull(vendingVersionIndex) ?: return

            currentProperties.setProperty("Vending.version", versionCode)
            currentProperties.setProperty("Vending.versionString", versionString)
        }
    }

    private fun stripHuaweiProperties(properties: Properties): Properties {
        properties["Build.HARDWARE"] = "lynx"
        properties["Build.BOOTLOADER"] = "lynx-1.0-9716681"
        properties["Build.BRAND"] = "google"
        properties["Build.DEVICE"] = "lynx"
        properties["Build.MODEL"] = "Pixel 7a"
        properties["Build.MANUFACTURER"] = "Google"
        properties["Build.PRODUCT"] = "lynx"
        properties["Build.ID"] = "TQ2A.230505.002"
        return properties
    }
}

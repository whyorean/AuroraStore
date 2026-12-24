/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_LANGUAGES
import com.aurora.store.util.RestorePreferencesRule
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.util.Locale
import java.util.Properties
import javax.inject.Inject
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class SpoofProviderTest {

    @get:Rule
    var hiltAndroidRule = HiltAndroidRule(this)

    @get:Rule
    val restorePreferences = RestorePreferencesRule()

    @Inject
    lateinit var spoofProvider: SpoofProvider

    @Before
    fun setup() {
        hiltAndroidRule.inject()
        Preferences.remove(spoofProvider.context, PREFERENCE_LANGUAGES)
        spoofProvider.removeSpoofDeviceProperties()
    }

    @Test
    fun testSettingLanguages() {
        assertThat(spoofProvider.locale).isNotEqualTo(Locale.JAPAN)

        spoofProvider.setLanguages(listOf(Locale.JAPAN, Locale.GERMANY))
        spoofProvider.applyChanges()
        assertThat(spoofProvider.locale).isEqualTo(Locale.JAPAN)
        assertThat(spoofProvider.additionalLocales).containsExactly(Locale.GERMANY)
    }

    @Test
    fun testSettingLanguagesDropsRegionUnknownToPlay() {
        spoofProvider.setLanguages(listOf(Locale.forLanguageTag("es-419")))
        spoofProvider.applyChanges()
        assertThat(spoofProvider.locale).isEqualTo(Locale.forLanguageTag("es"))
    }

    @Test
    fun testSpoofingDeviceProperties() {
        assertThat(spoofProvider.isDeviceSpoofEnabled).isFalse()

        val properties = Properties().apply {
            setProperty("UserReadableName", "Test")
        }
        spoofProvider.setSpoofDeviceProperties(properties)
        assertThat(spoofProvider.isDeviceSpoofEnabled).isTrue()
        assertThat(spoofProvider.deviceProperties == properties).isTrue()
    }
}

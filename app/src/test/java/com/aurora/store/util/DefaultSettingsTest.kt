/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DefaultSettingsTest {

    @Test
    fun resetKeepsAccountsHiddenAppsOnboardingAndState() {
        val kept = listOf(
            Preferences.PREFERENCE_AUTH_DATA,
            Preferences.PREFERENCE_AUTH_VIA_MICROG,
            "PREFERENCE_CREDENTIALS_SEALED",
            "PREFERENCE_BLACKLIST",
            "PREFERENCE_RECENT_SEARCHES",
            Preferences.PREFERENCE_INTRO,
            Preferences.PREFERENCE_MIGRATION_VERSION,
            Preferences.PREFERENCE_UPDATES_LAST_CHECKED,
            Preferences.PREFERENCE_UPDATES_LAST_RESULT,
            Preferences.PREFERENCE_REFUSED_UPDATES,
            Preferences.PREFERENCE_PLAY_ATTRIBUTED_INSTALLS,
            Preferences.PREFERENCE_DHIZUKU_ATTRIBUTED_INSTALLS,
            Preferences.PREFERENCE_INSTALLATION_DEVICE_OWNER
        )
        assertThat(DefaultSettings.KEYS).containsNoneIn(kept)
    }

    @Test
    fun resetCoversTheSettingsBehindARestartPrompt() {
        assertThat(DefaultSettings.KEYS).containsAtLeast(
            Preferences.PREFERENCE_LANGUAGES,
            Preferences.PREFERENCE_VENDING_VERSION,
            Preferences.PREFERENCE_PROXY_URL,
            "DEVICE_SPOOF_PROPERTIES"
        )
    }
}

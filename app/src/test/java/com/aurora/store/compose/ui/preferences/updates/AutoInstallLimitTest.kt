/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.preferences.updates

import android.os.Build
import com.aurora.store.data.helper.keepsAutomatedCheck
import com.aurora.store.data.model.Installer
import com.aurora.store.data.model.UpdateMode
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AutoInstallLimitTest {

    private val s = Build.VERSION_CODES.S
    private val r = Build.VERSION_CODES.R

    @Test
    fun onlyInstallModeHasALimit() {
        for (mode in listOf(UpdateMode.DISABLED, UpdateMode.CHECK_AND_NOTIFY)) {
            assertThat(autoInstallLimit(mode, false, Installer.NATIVE, r)).isNull()
        }
    }

    @Test
    fun batteryOptimisationMeansNotifyOnlyWhateverTheInstaller() {
        for (installer in Installer.entries) {
            assertThat(autoInstallLimit(UpdateMode.CHECK_AND_INSTALL, false, installer, s))
                .isEqualTo(AutoInstallLimit.BATTERY_OPTIMISED)
        }
    }

    @Test
    fun installersThatAlwaysAskAreNamed() {
        for (installer in listOf(Installer.NATIVE, Installer.AM, Installer.MICROG)) {
            assertThat(autoInstallLimit(UpdateMode.CHECK_AND_INSTALL, true, installer, s))
                .isEqualTo(AutoInstallLimit.NEEDS_CONFIRMATION)
        }
        assertThat(autoInstallLimit(UpdateMode.CHECK_AND_INSTALL, true, Installer.SESSION, r))
            .isEqualTo(AutoInstallLimit.NEEDS_CONFIRMATION)
    }

    @Test
    fun sessionInstallerOnAndroid12UpdatesOnlyAppsAuroraOwns() {
        assertThat(autoInstallLimit(UpdateMode.CHECK_AND_INSTALL, true, Installer.SESSION, s))
            .isEqualTo(AutoInstallLimit.OWNED_APPS_ONLY)
    }

    @Test
    fun silentInstallersHaveNoLimitHere() {
        for (installer in listOf(
            Installer.ROOT,
            Installer.SERVICE,
            Installer.SHIZUKU,
            Installer.DHIZUKU
        )) {
            assertThat(autoInstallLimit(UpdateMode.CHECK_AND_INSTALL, true, installer, s)).isNull()
        }
    }

    @Test
    fun theCheckIsRescheduledAtStartOnlyAfterOnboardingAndWhenOn() {
        assertThat(keepsAutomatedCheck(introDone = true, mode = UpdateMode.CHECK_AND_INSTALL))
            .isTrue()
        assertThat(keepsAutomatedCheck(introDone = true, mode = UpdateMode.CHECK_AND_NOTIFY))
            .isTrue()
        assertThat(keepsAutomatedCheck(introDone = true, mode = UpdateMode.DISABLED)).isFalse()
        assertThat(keepsAutomatedCheck(introDone = true, mode = null)).isFalse()
        assertThat(keepsAutomatedCheck(introDone = false, mode = UpdateMode.CHECK_AND_INSTALL))
            .isFalse()
    }
}

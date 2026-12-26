/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer

import com.aurora.store.data.model.Installer
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class InstallsAsAuroraTest {

    @Test
    fun sessionAndNativeInstallAsAurora() {
        listOf(Installer.SESSION, Installer.NATIVE).forEach { installer ->
            assertWithMessage("$installer installs with Aurora's own access")
                .that(AppInstaller.installsAsAurora(installer) { true })
                .isTrue()
        }
    }

    @Test
    fun anAvailableShizukuInstallsAsItsServer() {
        assertWithMessage("Shizuku runs pm as its own server")
            .that(AppInstaller.installsAsAurora(Installer.SHIZUKU) { true })
            .isFalse()
    }

    @Test
    fun installersThatHandTheApkToAnotherAppDoNotNeedAuroraAccess() {
        val others = Installer.entries - setOf(Installer.SESSION, Installer.NATIVE)
        others.forEach { installer ->
            assertWithMessage("$installer installs through another app or user")
                .that(AppInstaller.installsAsAurora(installer) { true })
                .isFalse()
        }
    }

    @Test
    fun anUnavailableInstallerFallsBackToTheSessionInstaller() {
        assertWithMessage("Shizuku not running or not granted: the session installer runs")
            .that(AppInstaller.installsAsAurora(Installer.SHIZUKU) { false })
            .isTrue()
    }
}

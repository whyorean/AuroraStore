/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import com.aurora.Constants.PACKAGE_NAME_PLAY_STORE
import com.aurora.store.data.installer.DhizukuInstaller.Companion.DHIZUKU_PACKAGE_NAME
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class AuroraOwnedTest {

    private val aurora = "com.aurora.store"
    private val auroraInstallers =
        setOf(aurora, "com.aurora.store.nightly", "com.aurora.services", PACKAGE_NAME_PLAY_STORE)

    private fun owned(
        owner: String?,
        isSystemApp: Boolean = false,
        googlePlayPresent: Boolean = true,
        playAttributed: Boolean = false,
        dhizukuAttributed: Boolean = false
    ) = CertUtil.isAuroraOwned(
        owner = owner,
        isSystemApp = isSystemApp,
        auroraInstallers = auroraInstallers,
        googlePlayPresent = googlePlayPresent,
        playAttributed = playAttributed,
        dhizukuAttributed = dhizukuAttributed
    )

    @Test
    fun auroraAndItsServicesCount() {
        assertWithMessage("session/native install").that(owned(aurora)).isTrue()
        assertWithMessage("Aurora Services").that(owned("com.aurora.services")).isTrue()
        assertWithMessage("an updated system app").that(owned(aurora, isSystemApp = true))
            .isTrue()
    }

    @Test
    fun otherStoresAndRestoreAgentsDoNot() {
        assertWithMessage("F-Droid").that(owned("org.fdroid.fdroid")).isFalse()
        assertWithMessage("GrapheneOS Apps").that(owned("app.grapheneos.apps")).isFalse()
        assertWithMessage("Seedvault restore").that(owned("com.stevesoltys.seedvault")).isFalse()
    }

    @Test
    fun appWithNoInstallerCountsUnlessItShippedWithTheOs() {
        assertWithMessage("user app, no installer").that(owned(null)).isTrue()
        assertWithMessage("system app, no installer").that(owned(null, isSystemApp = true))
            .isFalse()
    }

    @Test
    fun playCountsWhenAuroraRecordedItOrThereIsNoGooglePlay() {
        assertWithMessage("Root/Shizuku install Aurora recorded")
            .that(owned(PACKAGE_NAME_PLAY_STORE, playAttributed = true)).isTrue()
        assertWithMessage("installed by Google Play")
            .that(owned(PACKAGE_NAME_PLAY_STORE)).isFalse()
        assertWithMessage("no Google Play (absent, disabled or microG's companion)")
            .that(owned(PACKAGE_NAME_PLAY_STORE, googlePlayPresent = false)).isTrue()
    }

    @Test
    fun dhizukuCountsOnlyWithAurorasRecord() {
        assertWithMessage("recorded").that(owned(DHIZUKU_PACKAGE_NAME, dhizukuAttributed = true))
            .isTrue()
        assertWithMessage("another Dhizuku client").that(owned(DHIZUKU_PACKAGE_NAME)).isFalse()
    }
}

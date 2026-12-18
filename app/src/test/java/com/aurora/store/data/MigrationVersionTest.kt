/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data

import com.aurora.store.data.receiver.MigrationReceiver
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MigrationVersionTest {

    @Test
    fun aFreshInstallBornAtTheLatestVersionMigratesNothing() {
        assertThat(MigrationReceiver.needsMigration(true, MigrationReceiver.PREF_VERSION)).isFalse()
    }

    @Test
    fun anOlderInstallMigrates() {
        assertThat(MigrationReceiver.needsMigration(true, 3)).isTrue()
        assertThat(MigrationReceiver.needsMigration(true, 0)).isTrue()
    }

    @Test
    fun nothingMigratesBeforeOnboardingFinished() {
        assertThat(MigrationReceiver.needsMigration(false, 0)).isFalse()
    }
}

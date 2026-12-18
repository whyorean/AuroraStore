/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.preferences.updates

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class InstallerEntryTest {

    @Test
    fun aPackageNameNotYetListedIsAccepted() {
        assertThat(installerEntryError("org.fdroid.fdroid", emptySet())).isNull()
        assertThat(installerEntryError("  org.fdroid.fdroid ", emptySet())).isNull()
    }

    @Test
    fun anythingButAPackageNameIsRefused() {
        for (value in listOf(
            "F-Droid",
            "fdroid",
            "org.fdroid.",
            "org fdroid",
            "https://f-droid.org"
        )) {
            assertThat(
                installerEntryError(value, emptySet())
            ).isEqualTo(InstallerEntryError.INVALID)
        }
    }

    @Test
    fun anInstallerAlreadyListedIsRefused() {
        assertThat(installerEntryError("org.fdroid.fdroid", setOf("org.fdroid.fdroid")))
            .isEqualTo(InstallerEntryError.DUPLICATE)
    }

    @Test
    fun anEmptyFieldIsNotAnErrorYet() {
        assertThat(installerEntryError("", emptySet())).isEqualTo(InstallerEntryError.EMPTY)
        assertThat(installerEntryError("   ", emptySet())).isEqualTo(InstallerEntryError.EMPTY)
    }
}

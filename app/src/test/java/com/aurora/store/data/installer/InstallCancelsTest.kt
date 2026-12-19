/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class InstallCancelsTest {

    @Test
    fun aCancelDuringTheInstallIsSeen() {
        val cancels = InstallCancels()
        cancels.begin("app")
        assertThat(cancels.isCancelled("app")).isFalse()
        cancels.cancel("app")
        assertThat(cancels.isCancelled("app")).isTrue()
    }

    @Test
    fun aCancelOnlyConcernsItsPackage() {
        val cancels = InstallCancels()
        cancels.begin("app")
        cancels.begin("other")
        cancels.cancel("app")
        assertThat(cancels.isCancelled("other")).isFalse()
    }

    @Test
    fun aCancelWithNoInstallUnderWayIsDropped() {
        val cancels = InstallCancels()
        cancels.cancel("app")
        cancels.begin("app")
        assertThat(cancels.isCancelled("app")).isFalse()
    }

    @Test
    fun theNextInstallStartsClean() {
        val cancels = InstallCancels()
        cancels.begin("app")
        cancels.cancel("app")
        cancels.finish("app")
        cancels.begin("app")
        assertThat(cancels.isCancelled("app")).isFalse()
    }
}

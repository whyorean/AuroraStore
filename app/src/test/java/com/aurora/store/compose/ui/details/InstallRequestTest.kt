/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.details

import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.AppDependencies
import com.aurora.store.data.model.VersionEntry
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class InstallRequestTest {

    private val app = App(
        packageName = "com.example",
        versionCode = 30,
        versionName = "3.0",
        dependencies = AppDependencies(
            dependentLibraries = listOf(App(packageName = "com.example.lib", versionCode = 30))
        )
    )

    @Test
    fun aPlainRequestInstallsTheLatestVersion() {
        assertThat(InstallRequest().appFrom(app)).isSameInstanceAs(app)
    }

    @Test
    fun aManualDownloadRequestKeepsItsVersionAndItsLibrariesVersion() {
        val requested = InstallRequest(versionCode = 12).appFrom(app)

        assertThat(requested.packageName).isEqualTo("com.example")
        assertThat(requested.versionCode).isEqualTo(12)
        assertThat(requested.dependencies.dependentLibraries.map { it.versionCode })
            .containsExactly(12L)
    }

    @Test
    fun aManualDownloadRequestCarriesTheVersionsName() {
        val requested = InstallRequest(versionCode = 12, versionName = "1.2").appFrom(app)

        assertThat(requested.versionName).isEqualTo("1.2")
    }

    @Test
    fun aVersionWithoutAKnownNameDoesNotTakeTheLatestOnes() {
        val requested = InstallRequest(versionCode = 12).appFrom(app)

        assertThat(requested.versionName).isEmpty()
    }

    @Test
    fun aTypedCodeIsNamedFromTheLatestVersionOrTheKnownOnes() {
        val known = listOf(VersionEntry(versionCode = 12, version = "1.2"))

        assertThat(versionNameOf(30, app, known)).isEqualTo("3.0")
        assertThat(versionNameOf(12, app, known)).isEqualTo("1.2")
        assertThat(versionNameOf(11, app, known)).isEmpty()
    }

    @Test
    fun anOtherAccountRequestStillInstallsTheLatestVersion() {
        val request = InstallRequest(accountId = "second")

        assertThat(request.appFrom(app)).isSameInstanceAs(app)
        assertThat(request.accountId).isEqualTo("second")
    }
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.all

import com.aurora.gplayapi.model.App
import com.aurora.store.compose.ui.commons.InstalledAppMeta
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class InstalledListTest {

    private class Local(override val packageName: String, override val label: String) :
        InstalledAppMeta {
        override val firstInstallTime = 0L
        override val lastUpdateTime = 0L
        override val sizeBytes = 0L
        override val isSystem = false
        override val installer: String? = null
    }

    private val local = listOf(
        Local("com.play.app", "Play App"),
        Local("org.fdroid.app", "F-Droid App"),
        Local("com.side.loaded", "Sideloaded")
    )

    @Test
    fun appsPlayDoesNotKnowStillShowUpFromTheDevice() {
        val remote = listOf(App(packageName = "com.play.app", displayName = "Play App (Play)"))

        val result = mergeWithLocal(local, remote)

        assertThat(result.map { it.packageName })
            .containsExactly("com.play.app", "org.fdroid.app", "com.side.loaded").inOrder()
        assertThat(result[1].displayName).isEqualTo("F-Droid App")
        assertThat(result[2].displayName).isEqualTo("Sideloaded")
    }

    @Test
    fun playMetadataWinsWhereItExists() {
        val remote = listOf(App(packageName = "com.play.app", displayName = "Play App (Play)"))

        assertThat(mergeWithLocal(local, remote)[0].displayName).isEqualTo("Play App (Play)")
    }

    @Test
    fun theDeviceOrderIsKeptWhateverOrderPlayAnswersIn() {
        val remote = listOf(
            App(packageName = "com.side.loaded", displayName = "x"),
            App(packageName = "com.play.app", displayName = "y")
        )

        assertThat(mergeWithLocal(local, remote).map { it.packageName })
            .containsExactly("com.play.app", "org.fdroid.app", "com.side.loaded").inOrder()
    }

    @Test
    fun whenPlayCannotBeReachedEveryInstalledAppIsStillListed() {
        val result = mergeWithLocal(local, remote = emptyList())

        assertThat(result.map { it.displayName })
            .containsExactly("Play App", "F-Droid App", "Sideloaded").inOrder()
    }
}

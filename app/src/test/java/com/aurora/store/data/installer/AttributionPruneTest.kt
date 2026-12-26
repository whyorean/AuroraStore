/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class AttributionPruneTest {

    @Test
    fun uninstalledAppsAreForgotten() {
        val keys = setOf(
            "com.kept/1700000000000",
            "com.gone/1700000000000",
            "com.kept.dhizuku/1700000000000/com.owner"
        )
        val installed = setOf("com.kept", "com.kept.dhizuku")

        assertWithMessage("Play and Dhizuku keys of installed apps stay")
            .that(AppInstaller.keepInstalled(keys) { it in installed })
            .containsExactly("com.kept/1700000000000", "com.kept.dhizuku/1700000000000/com.owner")
    }

    @Test
    fun nothingInstalledLeavesNothing() {
        assertWithMessage("all gone")
            .that(AppInstaller.keepInstalled(setOf("a.b/1")) { false })
            .isEmpty()
    }
}

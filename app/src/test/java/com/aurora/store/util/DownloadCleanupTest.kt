/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import com.google.common.truth.Truth.assertWithMessage
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DownloadCleanupTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun versionDir(packageDir: File, versionCode: Long): File =
        File(packageDir, versionCode.toString()).apply {
            mkdirs()
            File(this, "base.apk").writeText("apk")
        }

    @Test
    fun lastVersionTakesThePackageFolderWithIt() {
        val packageDir = File(tmp.root, "com.example.app")
        val only = versionDir(packageDir, 10)

        PathUtil.deleteVersionDir(only)

        assertWithMessage("an emptied package folder should go too")
            .that(packageDir.exists()).isFalse()
        assertWithMessage("the downloads folder itself stays")
            .that(tmp.root.exists()).isTrue()
    }

    @Test
    fun otherVersionsKeepThePackageFolder() {
        val packageDir = File(tmp.root, "com.example.app")
        val installed = versionDir(packageDir, 10)
        val other = versionDir(packageDir, 11)

        PathUtil.deleteVersionDir(installed)

        assertWithMessage("the installed version's files are gone")
            .that(installed.exists()).isFalse()
        assertWithMessage("another downloaded version is kept")
            .that(File(other, "base.apk").exists()).isTrue()
    }
}

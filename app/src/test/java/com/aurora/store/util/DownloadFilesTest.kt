/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import com.aurora.gplayapi.model.AppFile
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.room.download.Download
import com.aurora.store.data.room.download.SharedLib
import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test

class DownloadFilesTest {

    private val appDir = File("/cache/Downloads/com.example/7")
    private val obbDir = File("/sdcard/Android/obb/com.example")

    @Test
    fun theBaseApkComesFirstThenSplitsThenLibrariesThenObbs() {
        val download = download(
            files = listOf(
                AppFile(name = "main.7.com.example.obb", size = 40, type = AppFile.Type.OBB),
                AppFile(
                    name = "com.example.7.config.xxhdpi.apk",
                    size = 3,
                    type = AppFile.Type.SPLIT
                ),
                AppFile(name = "com.example.7.apk", size = 20, type = AppFile.Type.BASE),
                AppFile(name = "com.example.7.config.en.apk", size = 1, type = AppFile.Type.SPLIT)
            ),
            libs = listOf(
                SharedLib(
                    "com.lib",
                    3,
                    listOf(AppFile(name = "com.lib.3.apk", size = 5, type = AppFile.Type.BASE))
                )
            )
        )

        assertThat(PathUtil.downloadFiles(appDir, obbDir, download).map { it.path })
            .containsExactly(
                "com.example.7.apk",
                "com.example.7.config.en.apk",
                "com.example.7.config.xxhdpi.apk",
                "libraries/com.lib/com.lib.3.apk",
                "Android/obb/com.example/main.7.com.example.obb"
            )
            .inOrder()
    }

    @Test
    fun eachFileIsWhereTheDownloaderPutsIt() {
        val download = download(
            files = listOf(
                AppFile(name = "com.example.7.apk", size = 20, type = AppFile.Type.BASE),
                AppFile(name = "patch.7.com.example.obb", size = 9, type = AppFile.Type.PATCH)
            ),
            libs = listOf(
                SharedLib(
                    "com.lib",
                    3,
                    listOf(AppFile(name = "com.lib.3.apk", size = 5, type = AppFile.Type.BASE))
                )
            )
        )

        val files = PathUtil.downloadFiles(appDir, obbDir, download).associate { it.path to it }
        assertThat(files.getValue("com.example.7.apk").file)
            .isEqualTo(File(appDir, "com.example.7.apk"))
        assertThat(files.getValue("libraries/com.lib/com.lib.3.apk").file)
            .isEqualTo(File(appDir, "libraries/com.lib/com.lib.3.apk"))
        assertThat(files.getValue("Android/obb/com.example/patch.7.com.example.obb").file)
            .isEqualTo(File(obbDir, "patch.7.com.example.obb"))
        assertThat(files.getValue("com.example.7.apk").expectedSize).isEqualTo(20)
    }

    private fun download(files: List<AppFile>, libs: List<SharedLib> = emptyList()) = Download(
        packageName = "com.example",
        versionCode = 7,
        offerType = 0,
        isInstalled = false,
        displayName = "Example",
        iconURL = "",
        size = 0,
        id = 0,
        status = DownloadStatus.COMPLETED,
        progress = 100,
        speed = 0,
        timeRemaining = 0,
        totalFiles = files.size,
        downloadedFiles = files.size,
        fileList = files,
        sharedLibs = libs
    )
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.room.download

import com.aurora.gplayapi.model.AppFile
import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ListedApksTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun apk(name: String, type: AppFile.Type = AppFile.Type.SPLIT) =
        AppFile(name = name, type = type)

    private fun dirWith(vararg names: String): File =
        folder.newFolder().also { dir -> names.forEach { File(dir, it).writeText("apk") } }

    @Test
    fun aSplitLeftFromAnEarlierAttemptIsNotInstalled() {
        val dir = dirWith("base.apk", "config.en.apk", "config.de.apk")
        val fileList = listOf(apk("base.apk", AppFile.Type.BASE), apk("config.en.apk"))

        assertThat(listedApks(fileList, dir)?.map { it.name })
            .containsExactly("base.apk", "config.en.apk")
    }

    @Test
    fun anIncompleteSetIsNothingToInstall() {
        val dir = dirWith("base.apk")
        val fileList = listOf(apk("base.apk", AppFile.Type.BASE), apk("config.arm64_v8a.apk"))

        assertThat(listedApks(fileList, dir)).isEmpty()
    }

    @Test
    fun onlyApksCount() {
        val dir = dirWith("base.apk")
        val fileList = listOf(
            apk("base.apk", AppFile.Type.BASE),
            apk("main.1.com.game.obb", AppFile.Type.OBB),
            apk("base.apk.patch", AppFile.Type.PATCH)
        )

        assertThat(listedApks(fileList, dir)?.map { it.name }).containsExactly("base.apk")
    }

    @Test
    fun aListWithoutApksLeavesItToTheDirectory() {
        val dir = dirWith("base.apk")

        assertThat(listedApks(emptyList(), dir)).isNull()
        assertThat(listedApks(listOf(apk("main.obb", AppFile.Type.OBB)), dir)).isNull()
    }
}

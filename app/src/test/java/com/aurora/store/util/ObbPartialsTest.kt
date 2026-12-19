/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ObbPartialsTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun onlyPartialDownloadsAreLeftovers() {
        val dir = folder.newFolder("com.example.game")
        listOf(
            "main.12.com.example.game.obb",
            "patch.12.com.example.game.obb",
            "main.13.com.example.game.obb.tmp",
            "main.13.com.example.game.obb.patch",
            "main.13.com.example.game.obb.patch.tmp",
            "main.13.com.example.game.obb.patched"
        ).forEach { File(dir, it).writeText("x") }
        File(dir, "folder.tmp").mkdir()

        assertThat(PathUtil.obbPartials(dir).map { it.name }).containsExactly(
            "main.13.com.example.game.obb.tmp",
            "main.13.com.example.game.obb.patch",
            "main.13.com.example.game.obb.patch.tmp",
            "main.13.com.example.game.obb.patched"
        )
    }

    @Test
    fun aMissingFolderHasNone() {
        assertThat(PathUtil.obbPartials(File(folder.root, "absent"))).isEmpty()
    }
}

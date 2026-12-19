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

class ExportFilesTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun aCompleteSetIsExported() {
        val base = folder.newFile("base.apk")
        val split = folder.newFile("config.en.apk")
        val expected = mapOf("base.apk" to base, "config.en.apk" to split)
        assertThat(PathUtil.allPresent(expected)).isEqualTo(expected)
    }

    @Test
    fun aSetMissingAFileIsNot() {
        val base = folder.newFile("base.apk")
        val gone = File(folder.root, "config.en.apk")
        assertThat(PathUtil.allPresent(mapOf("base.apk" to base, "config.en.apk" to gone)))
            .isNull()
    }

    @Test
    fun anEmptySetIsNot() {
        assertThat(PathUtil.allPresent(emptyMap<String, File>())).isNull()
    }
}

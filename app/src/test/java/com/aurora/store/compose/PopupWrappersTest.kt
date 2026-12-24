/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose

import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test

class PopupWrappersTest {

    private val wrappers =
        setOf("AuroraAlertDialog.kt", "AuroraDropdownMenu.kt", "AuroraBottomSheet.kt")

    private val rawPopups = listOf(
        Regex("^import androidx\\.compose\\.material3\\.AlertDialog$", RegexOption.MULTILINE),
        Regex("^import androidx\\.compose\\.material3\\.DropdownMenu$", RegexOption.MULTILINE),
        Regex("ModalBottomSheet\\(")
    )

    @Test
    fun sharedCodeOpensPopupsThroughAuroraWrappers() {
        val sources = File("src/main/java")
        assertThat(sources.isDirectory).isTrue()

        val offenders = sources.walk()
            .filter { it.isFile && it.extension == "kt" && it.name !in wrappers }
            .filter { file ->
                file.readText().let { text -> rawPopups.any { it.containsMatchIn(text) } }
            }
            .map { it.relativeTo(sources).path }
            .sorted()
            .toList()

        assertThat(offenders).isEmpty()
    }
}

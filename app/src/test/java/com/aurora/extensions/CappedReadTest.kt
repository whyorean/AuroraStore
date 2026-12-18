/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.extensions

import com.google.common.truth.Truth.assertThat
import java.io.ByteArrayInputStream
import java.io.IOException
import org.junit.Assert.assertThrows
import org.junit.Test

class CappedReadTest {

    @Test
    fun readsAFileWithinTheCap() {
        assertThat(ByteArrayInputStream("[\"a\"]".toByteArray()).readTextCapped(16))
            .isEqualTo("[\"a\"]")
    }

    @Test
    fun aFileExactlyAtTheCapIsAccepted() {
        assertThat(ByteArrayInputStream(ByteArray(8) { 'x'.code.toByte() }).readTextCapped(8))
            .hasLength(8)
    }

    @Test
    fun refusesAFileOverTheCapInsteadOfReadingItAll() {
        assertThrows(IOException::class.java) {
            ByteArrayInputStream(ByteArray(9)).readTextCapped(8)
        }
    }
}

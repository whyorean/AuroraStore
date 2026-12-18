/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class VersionCodeTest {

    @Test
    fun parsesPlainNumbers() {
        assertThat("0".toVersionCodeOrNull()).isEqualTo(0L)
        assertThat("2026121800".toVersionCodeOrNull()).isEqualTo(2026121800L)
    }

    @Test
    fun rejectsEmptyAndNonDigits() {
        assertThat("".toVersionCodeOrNull()).isNull()
        assertThat("12a".toVersionCodeOrNull()).isNull()
        assertThat("-5".toVersionCodeOrNull()).isNull()
    }

    @Test
    fun rejectsValuesThatOverflowLong() {
        assertThat("99999999999999999999".toVersionCodeOrNull()).isNull()
        assertThat(Long.MAX_VALUE.toString().toVersionCodeOrNull()).isEqualTo(Long.MAX_VALUE)
    }
}

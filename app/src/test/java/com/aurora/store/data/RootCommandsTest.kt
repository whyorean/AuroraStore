/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data

import com.aurora.store.data.installer.failureText
import com.aurora.store.data.installer.parseSessionId
import com.aurora.store.data.installer.shellQuote
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RootCommandsTest {

    @Test
    fun readsTheSessionIdFromPmOutput() {
        assertThat(parseSessionId(listOf("Success: created install session [1234]")))
            .isEqualTo(1234)
    }

    @Test
    fun noOutputIsNoSessionRatherThanACrash() {
        assertThat(parseSessionId(emptyList())).isNull()
        assertThat(parseSessionId(listOf("Failure [INSTALL_FAILED]"))).isNull()
    }

    @Test
    fun aNameCannotBreakOutOfItsQuotes() {
        assertThat(shellQuote("a b.apk")).isEqualTo("'a b.apk'")
        assertThat(shellQuote("x'; rm -rf /; '")).isEqualTo("'x'\\''; rm -rf /; '\\'''")
    }

    @Test
    fun failureTextFallsBackToStdout() {
        assertThat(failureText(listOf("err"), listOf("out"))).isEqualTo("err")
        assertThat(failureText(emptyList(), listOf("out"))).isEqualTo("out")
    }
}

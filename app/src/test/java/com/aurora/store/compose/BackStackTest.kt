/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose

import com.aurora.store.compose.navigation.pushIfNew
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class BackStackTest {

    @Test
    fun aRepeatedTapDoesNotStackTheScreenTwice() {
        val stack = mutableListOf("main")

        assertThat(stack.pushIfNew("search")).isTrue()
        assertThat(stack.pushIfNew("search")).isFalse()

        assertThat(stack).containsExactly("main", "search").inOrder()
    }

    @Test
    fun theSameScreenIsAllowedAgainOnceAnotherIsOnTop() {
        val stack = mutableListOf("main", "search")

        stack.pushIfNew("details")
        stack.pushIfNew("search")

        assertThat(stack).containsExactly("main", "search", "details", "search").inOrder()
    }
}

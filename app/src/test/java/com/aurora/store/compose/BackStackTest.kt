/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose

import com.aurora.store.compose.navigation.isShowing
import com.aurora.store.compose.navigation.popIfShowing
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

    @Test
    fun aScreenAlreadyCoveredCannotOpenAnother() {
        val stack = mutableListOf("main")

        if (stack.isShowing("main")) stack.pushIfNew("details-a")
        if (stack.isShowing("main")) stack.pushIfNew("details-b")

        assertThat(stack).containsExactly("main", "details-a").inOrder()
    }

    @Test
    fun aScreenThatClosesLeavesTheOneBelowOnTop() {
        val stack = mutableListOf("main", "accounts", "login")

        assertThat(stack.popIfShowing("login")).isTrue()

        assertThat(stack).containsExactly("main", "accounts").inOrder()
    }

    @Test
    fun aScreenNoLongerOnTopCannotCloseAnother() {
        val stack = mutableListOf("main", "accounts", "login")

        stack.popIfShowing("login")
        assertThat(stack.popIfShowing("login")).isFalse()

        assertThat(stack).containsExactly("main", "accounts").inOrder()
    }
}

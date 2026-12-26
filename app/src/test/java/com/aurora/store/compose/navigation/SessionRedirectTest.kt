/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.navigation

import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SessionRedirectTest {

    private val open =
        listOf(Screen.Main(1), Screen.Search("maps"), Screen.AppDetails("com.example"))

    @Test
    fun `a redirect to Splash keeps the open screens to come back to`() {
        val backstack = open.toMutableList<NavKey>()

        backstack.redirectToSplash(keepScreens = true)

        assertThat(backstack).containsExactly(Screen.Splash(resume = open))
    }

    @Test
    fun `a redirect after a repeated rejection keeps nothing`() {
        val backstack = open.toMutableList<NavKey>()

        backstack.redirectToSplash(keepScreens = false)

        assertThat(backstack).containsExactly(Screen.Splash())
    }

    @Test
    fun `a checked session reopens the kept screens`() {
        val splash = Screen.Splash(resume = open)
        val backstack = mutableListOf<NavKey>(splash)

        assertThat(backstack.resumeAfter(splash)).isTrue()
        assertThat(backstack).containsExactlyElementsIn(open).inOrder()
    }

    @Test
    fun `a Splash with nothing kept leaves the stack alone`() {
        val splash = Screen.Splash()
        val backstack = mutableListOf<NavKey>(splash)

        assertThat(backstack.resumeAfter(splash)).isFalse()
        assertThat(backstack).containsExactly(splash)
    }

    private val provider: (NavKey) -> NavEntry<NavKey> = { key ->
        NavEntry(key, metadata = mapOf("transition" to "slide")) {}
    }

    @Test
    fun `a screen reopened after a redirect is a new screen`() {
        val before = provider.inGeneration(0)(Screen.AppDetails("com.example"))

        val sameGeneration = provider.inGeneration(0)(Screen.AppDetails("com.example"))
        val nextGeneration = provider.inGeneration(1)(Screen.AppDetails("com.example"))

        assertThat(sameGeneration.contentKey).isEqualTo(before.contentKey)
        assertThat(nextGeneration.contentKey).isNotEqualTo(before.contentKey)
        assertThat(nextGeneration.metadata).isEqualTo(before.metadata)
    }
}

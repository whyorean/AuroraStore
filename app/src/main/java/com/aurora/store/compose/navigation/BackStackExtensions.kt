/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.navigation

import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey

fun <T> MutableList<T>.pushIfNew(item: T): Boolean = if (lastOrNull() == item) {
    false
} else {
    add(item)
}

/** Taps on two rows at once both arrive; only the screen still on top may open another. */
fun <T> List<T>.isShowing(source: T): Boolean = lastOrNull() == source

fun <T> MutableList<T>.popIfShowing(source: T): Boolean = isShowing(source) &&
    removeLastOrNull() != null

/**
 * Swaps the stack for Splash to check the session again. With [keepScreens], Splash keeps the
 * screens to reopen afterwards, so Back still leads where it did.
 */
fun MutableList<NavKey>.redirectToSplash(keepScreens: Boolean) {
    val resume = filterIsInstance<Screen>().filterNot { it is Screen.Splash }.takeIf { keepScreens }
    clear()
    add(Screen.Splash(resume = resume.orEmpty()))
}

/** Reopens the screens [splash] kept, freshly loaded. False when it kept none. */
fun MutableList<NavKey>.resumeAfter(splash: Screen.Splash): Boolean {
    if (splash.resume.isEmpty()) return false
    clear()
    addAll(splash.resume)
    return true
}

/**
 * Entries told apart by [generation] as well as their keys. Navigation keeps a screen that is
 * re-added while still on screen, its ViewModel included, so after a redirect to Splash the
 * screens it reopens would otherwise come back as the ones that failed.
 */
fun <T : Any> ((T) -> NavEntry<T>).inGeneration(generation: Int): (T) -> NavEntry<T> = { key ->
    val entry = this(key)
    NavEntry(key, contentKey = generation to entry.contentKey, metadata = entry.metadata) {
        entry.Content()
    }
}

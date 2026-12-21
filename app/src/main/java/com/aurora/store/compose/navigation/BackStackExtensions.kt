/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.navigation

fun <T> MutableList<T>.pushIfNew(item: T): Boolean = if (lastOrNull() == item) {
    false
} else {
    add(item)
}

/** Taps on two rows at once both arrive; only the screen still on top may open another. */
fun <T> List<T>.isShowing(source: T): Boolean = lastOrNull() == source

fun <T> MutableList<T>.popIfShowing(source: T): Boolean = isShowing(source) &&
    removeLastOrNull() != null

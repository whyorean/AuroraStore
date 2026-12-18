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

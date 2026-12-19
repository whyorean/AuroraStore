/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

internal class Pinned<T : Any>(private val read: () -> T) {

    @Volatile
    private var value: T? = null

    val current: T
        get() = value ?: synchronized(this) { value ?: read().also { value = it } }

    fun refresh() {
        val fresh = read()
        synchronized(this) { value = fresh }
    }
}

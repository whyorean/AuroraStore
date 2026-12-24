/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.dispenser

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

enum class DispenserUrlProblem {
    NOT_HTTP,

    DUPLICATE
}

/** Sign-in parses it as an HTTP URL, so reject what it would, "example.com" too. */
fun dispenserUrlProblem(input: String, existing: Set<String>): DispenserUrlProblem? {
    val url = input.trim()
    return when {
        url.toHttpUrlOrNull() == null -> DispenserUrlProblem.NOT_HTTP
        url in existing -> DispenserUrlProblem.DUPLICATE
        else -> null
    }
}

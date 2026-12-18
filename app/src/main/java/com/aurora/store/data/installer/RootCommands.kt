/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer

private val SESSION_ID = Regex("(\\d+)")

internal fun parseSessionId(output: List<String>): Int? = output.firstNotNullOfOrNull { line ->
    SESSION_ID.find(line)?.value?.toIntOrNull()
}

/** Single-quotes [value] for a root shell, so a file name cannot break out of its argument. */
internal fun shellQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

internal fun failureText(err: List<String>, out: List<String>): String =
    err.ifEmpty { out }.joinToString(separator = "\n")

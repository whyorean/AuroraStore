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

/**
 * `pm install-create` for root and Shizuku, both attributing the install to Play. Android lets
 * only root install an [olderVersion] over a newer one (keeping its data), and only with `-d`.
 */
internal fun installCreateArgs(userId: Int, totalSize: Long, olderVersion: Boolean): List<String> =
    listOfNotNull(
        "pm",
        "install-create",
        "-i",
        RootInstaller.PLAY_PACKAGE_NAME,
        "--user",
        userId.toString(),
        "-r",
        "-d".takeIf { olderVersion },
        "-S",
        totalSize.toString()
    )

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

/** Longest run of digits that always fits in a [Long] (Long.MAX_VALUE has 19). */
const val MAX_VERSION_CODE_DIGITS = 18

fun String.toVersionCodeOrNull(): Long? =
    takeIf { it.isNotEmpty() && it.all(Char::isDigit) }?.toLongOrNull()

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.extensions

import kotlin.coroutines.cancellation.CancellationException

/**
 * Like [runCatching] but never swallows [CancellationException], so structured concurrency
 * keeps working when a scope is cancelled while the block is suspended.
 */
inline fun <T> runCatchingCancellable(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (exception: CancellationException) {
    throw exception
} catch (exception: Exception) {
    Result.failure(exception)
}

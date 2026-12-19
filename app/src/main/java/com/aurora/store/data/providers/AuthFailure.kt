/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import android.content.Context
import androidx.annotation.StringRes
import com.aurora.gplayapi.PlayException
import com.aurora.store.R
import java.io.IOException
import java.net.ConnectException
import java.net.UnknownHostException

/** A token dispenser refused, or none is set up. The message is already worded for the user. */
class DispenserException(message: String) : Exception(message)

/**
 * What Splash shows for [exception]; null for a [DispenserException], worded already.
 * Anything else unrecognised gets [fallback], never its own message: a library's is
 * English at best, and a kotlinx decode error quotes the response it choked on.
 */
@StringRes
internal fun authFailureRes(exception: Throwable, @StringRes fallback: Int): Int? =
    when (exception) {
        is DispenserException -> null
        is UnknownHostException, is ConnectException -> R.string.title_no_network
        is IOException -> R.string.server_unreachable
        is PlayException.RateLimited -> R.string.login_rate_limited
        is PlayException.ServerError -> R.string.server_unreachable
        else -> fallback
    }

internal fun isDispenserProblem(exception: Throwable): Boolean = when (exception) {
    is DispenserException, is PlayException.RateLimited -> true
    is UnknownHostException, is ConnectException -> false
    is IOException -> true
    else -> false
}

internal fun Context.authFailureMessage(exception: Throwable, @StringRes fallback: Int): String =
    authFailureRes(exception, fallback)?.let(::getString)
        ?: exception.message?.takeIf { it.isNotBlank() }
        ?: getString(fallback)

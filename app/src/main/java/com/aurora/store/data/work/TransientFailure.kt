/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.work

import com.aurora.gplayapi.PlayException
import java.io.EOFException
import java.io.IOException
import java.net.ProtocolException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.CertificateException
import javax.net.ssl.SSLException
import javax.net.ssl.SSLPeerUnverifiedException

class TransientHttpException(val code: Int) : IOException("HTTP $code")

internal fun isTransientHttpStatus(code: Int): Boolean = code == 408 || code == 429 || code >= 500

internal fun restartsFromZero(code: Int, existingBytes: Long): Boolean =
    code == 416 && existingBytes > 0

internal fun isTransientFailure(throwable: Throwable?): Boolean = when (throwable) {
    null -> false
    is SSLPeerUnverifiedException -> false
    // A connection reset or a stream closed mid-way, unless the cause is a bad certificate
    is SSLException -> throwable.cause !is CertificateException
    is SocketException,
    is SocketTimeoutException,
    is UnknownHostException,
    is ProtocolException,
    is EOFException,
    is TransientHttpException,
    is PlayException.RateLimited,
    is PlayException.ServerError -> true
    else -> isTransientFailure(throwable.cause)
}

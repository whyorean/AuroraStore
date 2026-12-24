/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.network

import okhttp3.Authenticator
import okhttp3.Credentials

/**
 * Answers an HTTP proxy's 407 with Basic credentials: OkHttp never consults
 * `java.net.Authenticator` for HTTP proxies. Returns null once these were rejected.
 */
fun proxyAuthenticator(user: String, password: String): Authenticator =
    Authenticator { _, response ->
        if (response.request.header("Proxy-Authorization") != null) {
            null
        } else {
            response.request.newBuilder()
                .header("Proxy-Authorization", Credentials.basic(user, password))
                .build()
        }
    }

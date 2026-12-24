/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.work

import okhttp3.CacheControl
import okhttp3.Headers.Companion.toHeaders
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request

/**
 * A GET that stays out of the shared client's disk cache. An APK is written to its own file
 * anyway; caching it as well doubles the I/O and can evict API responses from the 100 MB cache.
 */
internal fun noStoreGet(url: String, headers: Map<String, String> = emptyMap()): Request =
    Request.Builder()
        .url(url.toHttpUrl())
        .headers(headers.toHeaders())
        .cacheControl(CacheControl.Builder().noStore().build())
        .build()

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import com.aurora.store.data.model.NetworkStatus

/**
 * Not thread-safe: callbacks arrive on one thread. With [defaultOnly], only the latest
 * network is kept: that callback reports a new default without the old one lost.
 */
internal class NetworkTracker<K>(private val defaultOnly: Boolean) {

    companion object {

        /**
         * A captive portal claims internet access but serves only its sign-in page. Android's
         * validation is not required as well: it fails wherever its check server is blocked,
         * and a false "offline" would stop sign-in at Splash.
         */
        fun isOnline(hasInternet: Boolean, captivePortal: Boolean): Boolean =
            hasInternet && !captivePortal
    }

    private val networks = mutableMapOf<K, Boolean>()

    fun update(network: K, online: Boolean): NetworkStatus {
        if (defaultOnly) networks.keys.retainAll { it == network }
        networks[network] = online
        return status()
    }

    fun lost(network: K): NetworkStatus {
        networks.remove(network)
        return status()
    }

    private fun status(): NetworkStatus =
        if (true in networks.values) NetworkStatus.AVAILABLE else NetworkStatus.UNAVAILABLE
}

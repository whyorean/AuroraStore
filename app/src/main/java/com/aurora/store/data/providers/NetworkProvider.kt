/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.core.content.getSystemService
import com.aurora.extensions.isNAndAbove
import com.aurora.store.data.model.NetworkStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * A simple provider with a flow to observe internet connectivity changes
 */
@Singleton
class NetworkProvider @Inject constructor(@ApplicationContext private val context: Context) {

    private val connectivityManager = context.getSystemService<ConnectivityManager>()!!

    val status: Flow<NetworkStatus>
        get() = callbackFlow {
            val tracker = NetworkTracker<Network>(defaultOnly = isNAndAbove)

            val networkCallback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    // From Android 8 the capabilities follow at once; before that they may not
                    // come until they change, so read them here, and count unknown as online
                    val capabilities = connectivityManager.getNetworkCapabilities(network)
                    val online = capabilities?.let { isOnline(it) } ?: true
                    trySend(tracker.update(network, online))
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    trySend(tracker.update(network, isOnline(networkCapabilities)))
                }

                override fun onLost(network: Network) {
                    trySend(tracker.lost(network))
                }
            }

            // The callback stays silent when there is no network at all, so seed the current state;
            // before registering, so a network arriving in between isn't overwritten
            if (connectivityManager.activeNetwork == null) trySend(NetworkStatus.UNAVAILABLE)

            if (isNAndAbove) {
                connectivityManager.registerDefaultNetworkCallback(networkCallback)
            } else {
                connectivityManager.registerNetworkCallback(
                    NetworkRequest.Builder().build(),
                    networkCallback
                )
            }

            awaitClose { connectivityManager.unregisterNetworkCallback(networkCallback) }
        }.distinctUntilChanged()

    private fun isOnline(capabilities: NetworkCapabilities): Boolean = NetworkTracker.isOnline(
        hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
        captivePortal = capabilities.hasCapability(
            NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL
        )
    )
}

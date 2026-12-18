/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.aurora.store.compose.composition.LocalNetworkStatus
import com.aurora.store.data.model.NetworkStatus

internal fun shouldRetryOnReconnect(
    previous: NetworkStatus?,
    current: NetworkStatus,
    failed: Boolean
): Boolean = failed && previous == NetworkStatus.UNAVAILABLE && current == NetworkStatus.AVAILABLE

@Composable
internal fun RetryWhenBackOnline(failed: Boolean, retry: () -> Unit) {
    val networkStatus = LocalNetworkStatus.current
    val currentFailed by rememberUpdatedState(failed)
    val currentRetry by rememberUpdatedState(retry)
    val previous = remember { mutableStateOf<NetworkStatus?>(null) }

    LaunchedEffect(networkStatus) {
        if (shouldRetryOnReconnect(previous.value, networkStatus, currentFailed)) currentRetry()
        previous.value = networkStatus
    }
}

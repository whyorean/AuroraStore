/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import com.aurora.store.data.model.NetworkStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.withIndex

const val OFFLINE_GRACE_MS = 1_500L

/**
 * Holds back a change to [NetworkStatus.UNAVAILABLE] for [graceMillis], so a Wi-Fi to
 * mobile handover doesn't flash offline. The first status passes at once, so a start
 * without a network says so straight away.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun Flow<NetworkStatus>.withOfflineGrace(
    graceMillis: Long = OFFLINE_GRACE_MS
): Flow<NetworkStatus> = withIndex()
    .transformLatest { (index, status) ->
        if (index > 0 && status == NetworkStatus.UNAVAILABLE) delay(graceMillis)
        emit(status)
    }
    .distinctUntilChanged()

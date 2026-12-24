/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose

import com.aurora.store.compose.composable.shouldRetryOnReconnect
import com.aurora.store.data.model.NetworkStatus.AVAILABLE
import com.aurora.store.data.model.NetworkStatus.UNAVAILABLE
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RetryWhenBackOnlineTest {

    @Test
    fun aFailedPageRetriesWhenTheNetworkComesBack() {
        assertTrue(
            shouldRetryOnReconnect(previous = UNAVAILABLE, current = AVAILABLE, failed = true)
        )
    }

    @Test
    fun aPageThatLoadedIsLeftAlone() {
        assertFalse(
            shouldRetryOnReconnect(previous = UNAVAILABLE, current = AVAILABLE, failed = false)
        )
    }

    @Test
    fun onlyTheReturnOfTheNetworkTriggersARetry() {
        assertFalse(shouldRetryOnReconnect(previous = null, current = AVAILABLE, failed = true))
        assertFalse(
            shouldRetryOnReconnect(previous = AVAILABLE, current = AVAILABLE, failed = true)
        )
        assertFalse(
            shouldRetryOnReconnect(previous = UNAVAILABLE, current = UNAVAILABLE, failed = true)
        )
        assertFalse(
            shouldRetryOnReconnect(previous = AVAILABLE, current = UNAVAILABLE, failed = true)
        )
    }
}

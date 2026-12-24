/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import com.aurora.store.data.model.NetworkStatus
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class NetworkTrackerTest {

    @Test
    fun captivePortalIsNotOnline() {
        assertThat(NetworkTracker.isOnline(hasInternet = true, captivePortal = true)).isFalse()
        assertThat(NetworkTracker.isOnline(hasInternet = true, captivePortal = false)).isTrue()
        assertThat(NetworkTracker.isOnline(hasInternet = false, captivePortal = false)).isFalse()
    }

    @Test
    fun portalDetectedAfterConnectGoesOffline() {
        val tracker = NetworkTracker<String>(defaultOnly = true)
        assertThat(tracker.update("wifi", online = true)).isEqualTo(NetworkStatus.AVAILABLE)
        assertThat(tracker.update("wifi", online = false)).isEqualTo(NetworkStatus.UNAVAILABLE)
    }

    @Test
    fun losingOneOfSeveralNetworksKeepsOnline() {
        val tracker = NetworkTracker<String>(defaultOnly = false)
        tracker.update("wifi", online = true)
        tracker.update("mobile", online = true)
        assertThat(tracker.lost("mobile")).isEqualTo(NetworkStatus.AVAILABLE)
        assertThat(tracker.lost("wifi")).isEqualTo(NetworkStatus.UNAVAILABLE)
    }

    @Test
    fun anyOnlineNetworkIsEnough() {
        val tracker = NetworkTracker<String>(defaultOnly = false)
        tracker.update("portal", online = false)
        assertThat(tracker.update("mobile", online = true)).isEqualTo(NetworkStatus.AVAILABLE)
        assertThat(tracker.lost("mobile")).isEqualTo(NetworkStatus.UNAVAILABLE)
    }

    @Test
    fun defaultSwitchForgetsThePreviousNetwork() {
        val tracker = NetworkTracker<String>(defaultOnly = true)
        tracker.update("wifi", online = true)
        assertThat(tracker.update("portal", online = false)).isEqualTo(NetworkStatus.UNAVAILABLE)
    }

    @Test
    fun losingAnOldDefaultDoesNotDropTheCurrentOne() {
        val tracker = NetworkTracker<String>(defaultOnly = true)
        tracker.update("wifi", online = true)
        tracker.update("mobile", online = true)
        assertThat(tracker.lost("wifi")).isEqualTo(NetworkStatus.AVAILABLE)
        assertThat(tracker.lost("mobile")).isEqualTo(NetworkStatus.UNAVAILABLE)
    }
}

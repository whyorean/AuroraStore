/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data

import com.aurora.store.data.event.EventFlow
import com.aurora.store.data.event.InstallerEvent
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Test

class EventFlowTest {

    @Test
    fun aTerminalEventSurvivesAFloodOfProgressEvents() = runBlocking {
        val events = EventFlow()
        val received = mutableListOf<InstallerEvent>()

        // Subscribed but not running yet: it is the slow collector
        val collector = launch(start = CoroutineStart.UNDISPATCHED) {
            events.installerEvent.collect { received.add(it) }
        }

        repeat(500) { events.send(InstallerEvent.Installing("pkg", it / 500f)) }
        events.send(InstallerEvent.Installed("pkg"))
        delay(50)
        collector.cancel()

        assertThat(received.last()).isEqualTo(InstallerEvent.Installed("pkg"))
    }
}

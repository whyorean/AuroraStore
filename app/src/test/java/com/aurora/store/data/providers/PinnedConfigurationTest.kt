/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import com.google.common.truth.Truth.assertThat
import java.util.Properties
import org.junit.Test

class PinnedConfigurationTest {

    private fun device(
        build: String = "google/barbet/barbet:14/UQ1A/1:user/release-keys",
        density: String = "440",
        keyboard: String = "1"
    ) = Properties().apply {
        setProperty("Build.FINGERPRINT", build)
        setProperty("Screen.Density", density)
        setProperty("Screen.Width", "1080")
        setProperty("Screen.Height", "2400")
        setProperty("ScreenLayout", "2")
        setProperty("Keyboard", keyboard)
        setProperty("HasHardKeyboard", (keyboard == "2").toString())
        setProperty("Navigation", "1")
        setProperty("HasFiveWayNavigation", "false")
        setProperty("TouchScreen", "3")
    }

    @Test
    fun firstStartRecordsTheLiveValues() {
        val properties = device()
        val pin = pinConfiguration(properties, pinned = null)

        assertThat(pin).isNotNull()
        assertThat(pin!!.build).isEqualTo(properties.getProperty("Build.FINGERPRINT"))
        assertThat(pin.values).containsEntry("Screen.Density", "440")
        assertThat(pin.values).containsEntry("Keyboard", "1")
        assertThat(pin.values.keys).doesNotContain("Screen.Width")
        assertThat(properties).isEqualTo(device())
    }

    @Test
    fun laterStartsKeepTheRecordedValues() {
        val pin = pinConfiguration(device(), pinned = null)
        val changed = device(density = "480", keyboard = "2")

        assertThat(pinConfiguration(changed, pin)).isNull()
        assertThat(changed).isEqualTo(device())
    }

    @Test
    fun anOsUpdateRecordsAgain() {
        val pin = pinConfiguration(device(), pinned = null)
        val updated =
            device(build = "google/barbet/barbet:15/AP1A/2:user/release-keys", density = "480")

        val repinned = pinConfiguration(updated, pin)

        assertThat(repinned).isNotNull()
        assertThat(repinned!!.values).containsEntry("Screen.Density", "480")
        assertThat(updated.getProperty("Screen.Density")).isEqualTo("480")
    }

    @Test
    fun otherKeysAreLeftAlone() {
        val pin = pinConfiguration(device(), pinned = null)
        val properties = device().apply { setProperty("Screen.Width", "1200") }

        pinConfiguration(properties, pin)

        assertThat(properties.getProperty("Screen.Width")).isEqualTo("1200")
    }
}

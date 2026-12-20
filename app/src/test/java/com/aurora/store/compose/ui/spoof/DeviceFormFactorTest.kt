/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.spoof

import com.google.common.truth.Truth.assertThat
import java.util.Properties
import org.junit.Test

class DeviceFormFactorTest {

    private fun device(
        features: String = "android.hardware.camera",
        width: Int = 1080,
        height: Int = 2424,
        density: Int = 420,
        name: String = "Google Pixel 9a"
    ) = Properties().apply {
        setProperty("Features", features)
        setProperty("Screen.Width", width.toString())
        setProperty("Screen.Height", height.toString())
        setProperty("Screen.Density", density.toString())
        setProperty("UserReadableName", name)
        setProperty("Build.MANUFACTURER", "Google")
    }

    @Test
    fun aNarrowScreenIsAPhone() {
        assertThat(device().formFactor()).isEqualTo(DeviceFormFactor.PHONE)
    }

    @Test
    fun aScreenAtLeast600dpWideIsATablet() {
        assertThat(device(width = 1600, height = 2496, density = 320).formFactor())
            .isEqualTo(DeviceFormFactor.TABLET)
    }

    @Test
    fun hardwareTypesWinOverScreenSize() {
        val googlebook = device(features = "android.hardware.type.pc", width = 2880, density = 240)
        assertThat(googlebook.formFactor()).isEqualTo(DeviceFormFactor.COMPUTER)
        val tv = device(features = "android.software.leanback_only,android.software.leanback")
        assertThat(tv.formFactor()).isEqualTo(DeviceFormFactor.TV)
        assertThat(device(features = "android.hardware.type.watch").formFactor())
            .isEqualTo(DeviceFormFactor.WATCH)
    }

    @Test
    fun leanbackOnlyAloneIsNotEnoughForATv() {
        assertThat(device(features = "android.software.leanback_only").formFactor())
            .isEqualTo(DeviceFormFactor.PHONE)
    }

    @Test
    fun searchMatchesEveryWordAnywhere() {
        assertThat(device().matches("pixel google")).isTrue()
        assertThat(device().matches("  ")).isTrue()
        assertThat(device().matches("pixel samsung")).isFalse()
    }
}

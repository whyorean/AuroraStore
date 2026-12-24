/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.module

import com.aurora.gplayapi.web.PlayFormFactor
import com.google.common.truth.Truth.assertThat
import java.util.Properties
import org.junit.Test

class WebFormFactorTest {

    private fun device(features: String, width: Int = 1080, density: Int = 420) =
        Properties().apply {
            setProperty("Features", features)
            setProperty("Screen.Width", width.toString())
            setProperty("Screen.Height", "2424")
            setProperty("Screen.Density", density.toString())
        }

    private val phone = device("android.hardware.camera")
    private val tv = device("android.software.leanback", width = 1920, density = 320)

    @Test
    fun spoofedPhoneAsksForThePhoneStore() {
        assertThat(webFormFactor(PlayFormFactor.TV, spoofedDevice = phone))
            .isEqualTo(PlayFormFactor.PHONE)
    }

    @Test
    fun withoutASpoofTheBuildsStoreStays() {
        assertThat(webFormFactor(PlayFormFactor.TV, spoofedDevice = null))
            .isEqualTo(PlayFormFactor.TV)
        assertThat(webFormFactor(PlayFormFactor.PHONE, spoofedDevice = null))
            .isEqualTo(PlayFormFactor.PHONE)
    }

    @Test
    fun spoofedTvKeepsTheTvStore() {
        assertThat(webFormFactor(PlayFormFactor.TV, spoofedDevice = tv))
            .isEqualTo(PlayFormFactor.TV)
    }
}

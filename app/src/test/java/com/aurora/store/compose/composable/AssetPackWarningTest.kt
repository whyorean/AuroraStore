/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import com.aurora.gplayapi.model.AppAssetPack
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class AssetPackWarningTest {

    private val packs = listOf(
        AppAssetPack(name = "levels", size = 300_000_000, compressedSize = 250_000_000),
        AppAssetPack(name = "voices", size = 50_000_000)
    )

    @Test
    fun aFirstInstallOfAnAppWithAssetPacksIsWarned() {
        assertThat(shouldWarnAboutAssetPacks(packs, isInstalled = false)).isTrue()
    }

    @Test
    fun noWarningWithoutAssetPacksOrWhenAlreadyInstalled() {
        assertWithMessage("no packs").that(shouldWarnAboutAssetPacks(emptyList(), false)).isFalse()
        assertWithMessage("installed").that(shouldWarnAboutAssetPacks(packs, isInstalled = true))
            .isFalse()
    }
}

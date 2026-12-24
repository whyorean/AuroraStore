/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.home

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.platform.app.InstrumentationRegistry
import androidx.tv.material3.NavigationDrawer
import com.aurora.store.compose.ui.commons.AccountIdentity
import com.aurora.store.tv.navigation.HomeSection
import com.aurora.store.tv.theme.Theme
import java.io.File
import org.junit.Rule
import org.junit.Test

class DrawerAccountTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun redPicture(): String {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "avatar-red.png")
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.RED)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return "file://${file.absolutePath}"
    }

    private fun isRed(color: Color) = color.red > 0.8f && color.green < 0.2f && color.blue < 0.2f

    @Test
    fun accountsEntryShowsTheAccountsPicture() {
        val account = AccountIdentity(isAnonymous = false, name = "Ada", pictureUrl = redPicture())
        composeTestRule.setContent {
            Theme {
                NavigationDrawer(
                    drawerContent = {
                        Column(modifier = Modifier.testTag("drawer")) {
                            HomeDrawerItems(
                                section = HomeSection.APPS,
                                account = account,
                                onSection = {},
                                onNavigateTo = {}
                            )
                        }
                    }
                ) {}
            }
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            val pixels = composeTestRule.onNodeWithTag("drawer").captureToImage().toPixelMap()
            (0 until pixels.height step 2).any { y ->
                (0 until pixels.width step 2).any { x -> isRed(pixels[x, y]) }
            }
        }
    }
}

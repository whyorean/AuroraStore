/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.link

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.espresso.Espresso
import com.aurora.store.tv.theme.Theme
import com.google.common.truth.Truth.assertThat
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class LinkQrDialogTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private var dismissed = 0

    private fun setDialog(url: String = "https://auroraoss.com/policy") {
        composeTestRule.setContent {
            Theme {
                LinkQrDialog(
                    title = "Privacy policy",
                    url = url,
                    onDismiss = { dismissed++ }
                )
            }
        }
    }

    @Test
    fun showsTitleAddressAndCode() {
        setDialog()

        composeTestRule.onNodeWithText("Privacy policy").assertIsDisplayed()
        composeTestRule.onNodeWithText("auroraoss.com/policy").assertIsDisplayed()
        composeTestRule.onNodeWithTag("linkQr", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun theDrawnCodeReadsBackAsALongLink() {
        val url = "https://gitlab.com/AuroraOSS/AuroraStore/-/wikis/Frequently%20Asked%20Questions"
        setDialog(url)

        val image = composeTestRule.onNodeWithTag("linkQr", useUnmergedTree = true)
            .captureToImage()
        val pixels = IntArray(image.width * image.height)
        image.readPixels(pixels)
        val bitmap =
            BinaryBitmap(HybridBinarizer(RGBLuminanceSource(image.width, image.height, pixels)))

        assertThat(QRCodeReader().decode(bitmap).text).isEqualTo(url)
    }

    @Test
    fun closeHasFocusAndCloses() {
        setDialog()

        composeTestRule.onNodeWithText("Close").assertIsFocused()
            .performKeyInput { pressKey(Key.DirectionCenter) }

        composeTestRule.runOnIdle { assertThat(dismissed).isEqualTo(1) }
    }

    @Test
    fun backClosesOnlyTheDialog() {
        setDialog()
        composeTestRule.onNode(isDialog()).assertExists()

        Espresso.pressBackUnconditionally()

        composeTestRule.runOnIdle { assertThat(dismissed).isEqualTo(1) }
    }
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.theme

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aurora.store.tv.ui.panel.SidePanel
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FocusIndicationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private var outline = Color.Unspecified

    private fun focus(content: @Composable (Modifier) -> Unit): PixelMap {
        val focus = FocusRequester()
        composeTestRule.setContent {
            Theme {
                outline = MaterialTheme.colorScheme.onSurface
                content(Modifier.testTag("item").focusRequester(focus))
            }
        }
        composeTestRule.runOnIdle { focus.requestFocus() }
        composeTestRule.waitForIdle()
        return composeTestRule.onRoot().captureToImage().toPixelMap()
    }

    private fun itemBounds(): Rect =
        composeTestRule.onNodeWithTag("item").fetchSemanticsNode().boundsInRoot

    private fun px(dp: Dp): Float = with(composeTestRule.density) { dp.toPx() }

    private fun PixelMap.isOutline(x: Float, y: Float): Boolean {
        val pixel = this[x.roundToInt(), y.roundToInt()]
        return listOf(
            pixel.red - outline.red,
            pixel.green - outline.green,
            pixel.blue - outline.blue
        ).all { abs(it) < 0.05f }
    }

    @Test
    fun outlineLeavesAGapAroundTheItem() {
        val pixels = focus { modifier ->
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Updates", modifier = modifier.clickable {})
            }
        }

        val item = itemBounds()
        val y = item.center.y
        assertTrue(pixels.isOutline(item.left - px(11.dp), y))
        assertFalse(pixels.isOutline(item.left - px(6.dp), y))
        assertTrue(pixels.isOutline(item.right + px(11.dp), y))
        assertFalse(pixels.isOutline(item.right + px(6.dp), y))
    }

    @Test
    fun outlineIsAThinLine() {
        val pixels = focus { modifier ->
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Updates", modifier = modifier.clickable {})
            }
        }

        val outer = itemBounds().left - px(12.dp)
        val y = itemBounds().center.y
        assertTrue(pixels.isOutline(outer + px(0.75.dp), y))
        assertFalse(pixels.isOutline(outer + px(1.75.dp), y))
    }

    @Test
    fun fullWidthRowOutlineStaysClearOfTheWindowEdge() {
        val pixels = focus { modifier ->
            ListItem(
                modifier = modifier.clickable {},
                headlineContent = { Text("Updates") }
            )
        }

        val item = itemBounds()
        val y = item.center.y
        assertFalse(pixels.isOutline(px(4.dp), y))
        assertTrue(pixels.isOutline(px(9.dp), y))
        assertTrue(pixels.isOutline(item.right - px(9.dp), y))
        assertFalse(pixels.isOutline(item.right - px(4.dp), y))
    }

    @Test
    fun rowFocusedAsAPanelSlidesInIsOutlinedEdgeToEdge() {
        composeTestRule.setContent {
            Theme {
                outline = MaterialTheme.colorScheme.onSurface
                SidePanel(onDismissRequest = {}) {
                    ListItem(
                        modifier = Modifier.testTag("item").clickable {},
                        headlineContent = { Text("Updates") }
                    )
                }
            }
        }
        composeTestRule.onNodeWithTag("item").assertIsFocused()

        val pixels = composeTestRule.onNodeWithTag("item").captureToImage().toPixelMap()
        val y = pixels.height / 2f
        assertTrue(pixels.isOutline(px(9.dp), y))
        assertTrue(pixels.isOutline(pixels.width - px(9.dp), y))
    }
}

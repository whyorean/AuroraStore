/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraButton
import com.aurora.store.compose.composable.AuroraFilledTonalButton
import com.aurora.store.compose.composable.AuroraFloatingActionButton
import com.aurora.store.compose.composable.AuroraIconButton
import com.aurora.store.compose.composable.AuroraOutlinedButton
import com.aurora.store.compose.composable.AuroraTextButton
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TvButtonHostTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var colors: ColorScheme

    private val tags = listOf("filled", "tonal", "outlined", "text", "icon", "fab")

    private fun setButtons() {
        composeTestRule.setContent {
            Theme {
                colors = MaterialTheme.colorScheme
                Column {
                    AuroraButton(onClick = {}, modifier = Modifier.testTag("filled")) {
                        Text("Install")
                    }
                    AuroraFilledTonalButton(onClick = {}, modifier = Modifier.testTag("tonal")) {
                        Text("Grant")
                    }
                    AuroraOutlinedButton(onClick = {}, modifier = Modifier.testTag("outlined")) {
                        Text("Sign in")
                    }
                    AuroraTextButton(
                        onClick = {},
                        modifier = Modifier.testTag("text"),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Remove")
                    }
                    AuroraIconButton(onClick = {}, modifier = Modifier.testTag("icon")) {
                        Icon(painterResource(R.drawable.ic_more_vert), contentDescription = null)
                    }
                    AuroraFloatingActionButton(onClick = {}, modifier = Modifier.testTag("fab")) {
                        Icon(painterResource(R.drawable.ic_add), contentDescription = null)
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun pixels(tag: String): PixelMap =
        composeTestRule.onNodeWithTag(tag).captureToImage().toPixelMap()

    private fun fill(tag: String): Color = pixels(tag).let { it[it.width / 2, it.height / 8] }

    private fun Color.near(other: Color, tolerance: Float = 0.04f): Boolean = listOf(
        red - other.red,
        green - other.green,
        blue - other.blue
    ).all { abs(it) < tolerance }

    @Test
    fun everyButtonFillsWhenFocused() {
        setButtons()

        tags.forEach { focusedTag ->
            composeTestRule.onNodeWithTag(focusedTag).requestFocus()
            composeTestRule.waitForIdle()
            tags.forEach { tag ->
                val filled = fill(tag).near(colors.onSurface)
                if (tag == focusedTag) {
                    assertTrue("$tag should fill when focused", filled)
                } else {
                    assertFalse("$tag filled while $focusedTag has focus", filled)
                }
            }
        }
    }

    @Test
    fun buttonsAreOnlyAsTallAsTheyLook() {
        setButtons()

        val height = with(composeTestRule.density) { 40.dp.roundToPx() }
        tags.forEach { tag ->
            val node = composeTestRule.onNodeWithTag(tag).fetchSemanticsNode()
            assertEquals(tag, height, node.size.height)
        }
    }

    @Test
    fun destructiveLabelKeepsItsColour() {
        setButtons()

        val label = pixels("text")
        val red = (0 until label.width).any { x ->
            label[x, label.height / 2].near(colors.error, 0.1f)
        }
        assertTrue("no pixel of the error colour in the label", red)
    }

    @Test
    fun textButtonAtTheEdgeKeepsAMargin() {
        composeTestRule.setContent {
            Theme {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    AuroraTextButton(onClick = {}, modifier = Modifier.testTag("edge")) {
                        Text("Add account")
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        val pixels = composeTestRule.onRoot().captureToImage().toPixelMap()
        val y = composeTestRule.onNodeWithTag("edge").fetchSemanticsNode().boundsInRoot.center.y
            .toInt()
        val background = pixels[0, y]
        val pillEnd = (pixels.width - 1 downTo 0).first { x -> !pixels[x, y].near(background) }
        val margin = with(composeTestRule.density) { 10.dp.toPx() }
        assertTrue(
            "pill ends ${pixels.width - 1 - pillEnd}px from the edge",
            pixels.width - 1 - pillEnd >= margin
        )
    }
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.aurora.store.IsolatedTest
import org.junit.Assert.assertTrue
import org.junit.Test

class AuroraAlertDialogTest : IsolatedTest() {

    @Test
    fun withoutHostDrawsMaterialDialog() {
        var confirmed = false
        setContent {
            AuroraAlertDialog(
                onDismissRequest = {},
                title = { Text("Proxy URL") },
                text = { Text("Route traffic through a proxy") },
                confirmButton = { TextButton(onClick = { confirmed = true }) { Text("Save") } },
                dismissButton = { TextButton(onClick = {}) { Text("Cancel") } }
            )
        }

        composeTestRule.onNodeWithText("Proxy URL").assertIsDisplayed()
        composeTestRule.onNodeWithText("Route traffic through a proxy").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel").assertIsDisplayed()
        composeTestRule.onNodeWithText("Save").performClick()
        assertTrue(confirmed)
    }
}

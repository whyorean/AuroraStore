/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import android.content.Intent
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.aurora.store.IsolatedTest
import com.aurora.store.R
import com.aurora.store.compose.composition.LocalMessenger
import com.aurora.store.compose.composition.MessengerHost
import com.aurora.store.compose.composition.rememberMessenger
import com.aurora.store.data.model.StorageRequirement
import org.junit.Test

class FreeUpSpaceTest : IsolatedTest() {

    private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources

    @Test
    fun saysSoWhenNoStorageScreenOpens() {
        setContent {
            CompositionLocalProvider(LocalMessenger provides rememberMessenger()) {
                val freeUpSpace = rememberFreeUpSpace {
                    listOf(Intent("com.aurora.store.test.NO_SUCH_SCREEN"))
                }
                Button(onClick = { freeUpSpace(StorageRequirement(required = 2, available = 1)) }) {
                    Text("Free up space")
                }
                MessengerHost()
            }
        }

        composeTestRule.onNodeWithText("Free up space").performClick()

        composeTestRule.onNodeWithText(resources.getString(R.string.free_up_space_unavailable))
            .assertIsDisplayed()
    }
}

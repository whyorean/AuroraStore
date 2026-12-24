/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.library

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.requestFocus
import androidx.test.platform.app.InstrumentationRegistry
import androidx.tv.material3.Button
import androidx.tv.material3.Text
import com.aurora.store.R
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.tv.theme.Theme
import org.junit.Rule
import org.junit.Test

class DownloadActionButtonTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun string(id: Int) =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    @Test
    fun focusStaysOnTheButtonAsTheDownloadMovesOn() {
        var status by mutableStateOf(DownloadStatus.DOWNLOADING)
        composeTestRule.setContent {
            Theme {
                Row {
                    Button(onClick = {}) { Text("Sidebar") }
                    DownloadActionButton(status, {}, {}, {}, {})
                }
            }
        }
        composeTestRule.onNodeWithText(string(R.string.action_cancel)).requestFocus()

        listOf(
            DownloadStatus.VERIFYING to R.string.action_cancel,
            DownloadStatus.AWAITING_INSTALL to R.string.action_install,
            DownloadStatus.INSTALLING to R.string.action_installing,
            DownloadStatus.INSTALLED to R.string.action_clear
        ).forEach { (next, label) ->
            status = next
            composeTestRule.onNodeWithText(string(label)).assertIsFocused()
        }
    }
}

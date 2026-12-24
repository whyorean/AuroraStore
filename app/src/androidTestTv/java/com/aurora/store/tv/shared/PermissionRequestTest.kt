/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.shared

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.core.app.ActivityOptionsCompat
import com.aurora.store.compose.composable.rememberPermissionRequest
import com.aurora.store.data.model.PermissionType
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

class PermissionRequestTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val launched = mutableListOf<Pair<ActivityResultContract<*, *>, Any?>>()

    private val owner = object : ActivityResultRegistryOwner {
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?
            ) {
                launched += contract to input
            }
        }
    }

    private fun request(type: PermissionType) {
        lateinit var request: (PermissionType) -> Unit
        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                request = rememberPermissionRequest()
            }
        }
        composeTestRule.runOnIdle { request(type) }
    }

    @Test
    fun installerPermissionOpensTheInstallSourcesScreen() {
        request(PermissionType.INSTALL_UNKNOWN_APPS)

        composeTestRule.runOnIdle {
            val (contract, input) = launched.single()
            val opensScreen = ActivityResultContracts.StartActivityForResult::class.java
            assertThat(contract).isInstanceOf(opensScreen)
            val action = (input as Intent).action
            assertThat(action).isEqualTo(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
        }
    }

    @Test
    fun notificationsAskAtRuntime() {
        request(PermissionType.POST_NOTIFICATIONS)

        composeTestRule.runOnIdle {
            val (contract, input) = launched.single()
            assertThat(contract).isInstanceOf(ActivityResultContracts.RequestPermission::class.java)
            assertThat(input).isEqualTo(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

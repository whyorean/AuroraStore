/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import android.os.storage.StorageManager
import android.provider.Settings
import androidx.core.content.getSystemService
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import java.util.UUID
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StorageUtilTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun asksForTheMissingBytesOnTheDownloadVolume() {
        val manage = StorageUtil.freeUpSpaceIntents(context, 123L).first()

        val storageManager = context.getSystemService<StorageManager>()!!
        assertThat(manage.action).isEqualTo(StorageManager.ACTION_MANAGE_STORAGE)
        assertThat(manage.getLongExtra(StorageManager.EXTRA_REQUESTED_BYTES, -1)).isEqualTo(123L)
        @Suppress("DEPRECATION")
        assertThat(manage.getSerializableExtra(StorageManager.EXTRA_UUID) as UUID?).isEqualTo(
            storageManager.getUuidForPath(PathUtil.getDownloadDirectory(context))
        )
    }

    @Test
    fun fallsBackToTheStorageSettingsPage() {
        val intents = StorageUtil.freeUpSpaceIntents(context, 123L)

        assertThat(intents.last().action).isEqualTo(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
    }
}

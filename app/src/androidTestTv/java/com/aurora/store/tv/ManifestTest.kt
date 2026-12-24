/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.platform.app.InstrumentationRegistry
import com.aurora.store.ComposeActivity
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ManifestTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun otherAppsCannotOpenThePhoneScreens() {
        val phone = context.packageManager.getActivityInfo(
            ComponentName(context, ComposeActivity::class.java),
            0
        )

        assertThat(phone.exported).isFalse()
    }

    @Test
    fun theTvAppCanBePickedAsTheAppStore() {
        val market = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_APP_MARKET)
            .setPackage(context.packageName)

        val found = context.packageManager.queryIntentActivities(
            market,
            PackageManager.MATCH_DEFAULT_ONLY
        )

        assertThat(found.map { it.activityInfo.name })
            .containsExactly(MainActivity::class.java.name)
    }
}

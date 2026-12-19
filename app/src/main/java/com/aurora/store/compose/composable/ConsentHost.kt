/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import android.content.ActivityNotFoundException
import android.content.Intent
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurora.store.data.providers.ConsentQueue

private const val TAG = "ConsentHost"

/**
 * Stays in the activity's content for its whole life, so its launcher, registered again
 * under the same key after a rotation, takes the result of a screen opened before it.
 */
@Composable
internal fun ConsentHost(consent: ConsentQueue<Intent>, enabled: Boolean) {
    val request by consent.pending.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { consent.closed() }

    LaunchedEffect(request, enabled) {
        val pending = request ?: return@LaunchedEffect
        if (!enabled || !pending.claim()) return@LaunchedEffect
        try {
            launcher.launch(pending.content)
        } catch (exception: SecurityException) {
            Log.e(TAG, "Couldn't open microG's consent screen", exception)
            consent.failed(exception)
        } catch (exception: ActivityNotFoundException) {
            Log.e(TAG, "Couldn't open microG's consent screen", exception)
            consent.failed(exception)
        }
    }
}

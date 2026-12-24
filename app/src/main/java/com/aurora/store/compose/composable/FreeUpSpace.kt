/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.aurora.store.R
import com.aurora.store.compose.composition.LocalMessenger
import com.aurora.store.data.model.StorageRequirement
import com.aurora.store.util.StorageUtil

/** Opens a screen to free the space a [StorageRequirement] is short of, or says none opened. */
@Composable
fun rememberFreeUpSpace(): (StorageRequirement) -> Unit {
    val context = LocalContext.current
    return rememberFreeUpSpace { StorageUtil.freeUpSpaceIntents(context, it.shortfall) }
}

@Composable
internal fun rememberFreeUpSpace(
    intentsFor: (StorageRequirement) -> List<Intent>
): (StorageRequirement) -> Unit {
    // ACTION_MANAGE_STORAGE names the app asking for space only when opened for a result
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {}
    val messenger = LocalMessenger.current
    val unavailable = stringResource(R.string.free_up_space_unavailable)
    val currentIntentsFor by rememberUpdatedState(intentsFor)
    return remember(launcher, messenger, unavailable) {
        { requirement ->
            val opened = currentIntentsFor(requirement).any { intent ->
                try {
                    launcher.launch(intent)
                    true
                } catch (_: ActivityNotFoundException) {
                    false
                }
            }
            if (!opened) messenger.show(unavailable)
        }
    }
}

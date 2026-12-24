/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.lock

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraButton
import com.aurora.store.compose.composable.AuroraTextButton
import com.aurora.store.compose.preview.ThemePreviewProvider

/**
 * Full-screen lock placeholder shown in place of the app content while the app is locked.
 * The actual authentication prompt is driven by the hosting activity; [onUnlock] re-triggers
 * it, e.g. after the user dismissed the prompt.
 */
@Composable
fun AppLockScreen(
    canAuthenticate: Boolean = true,
    onUnlock: () -> Unit = {},
    onTurnOff: () -> Unit = {}
) {
    val context = LocalContext.current
    Scaffold { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(dimensionResource(R.dimen.spacing_xlarge)),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_lock),
                contentDescription = null,
                modifier = Modifier
                    .size(dimensionResource(R.dimen.icon_size))
                    .padding(bottom = dimensionResource(R.dimen.spacing_large))
            )
            Text(
                text = stringResource(
                    if (canAuthenticate) {
                        R.string.app_lock_locked_message
                    } else {
                        R.string.app_lock_no_screen_lock_message
                    }
                ),
                modifier = Modifier.padding(bottom = dimensionResource(R.dimen.spacing_xlarge)),
                textAlign = TextAlign.Center
            )
            if (canAuthenticate) {
                AuroraButton(onClick = onUnlock) {
                    Text(stringResource(R.string.app_lock_unlock))
                }
            } else {
                AuroraButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
                        }
                    }
                ) {
                    Text(stringResource(R.string.app_lock_set_screen_lock))
                }
                AuroraTextButton(onClick = onTurnOff) {
                    Text(stringResource(R.string.app_lock_turn_off))
                }
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun AppLockScreenPreview() {
    AppLockScreen()
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun AppLockScreenNoScreenLockPreview() {
    AppLockScreen(canAuthenticate = false)
}

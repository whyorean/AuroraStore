/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.commons

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.extensions.isQAndAbove
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraIconButton
import com.aurora.store.compose.composable.AuroraTextButton
import com.aurora.store.compose.composable.WithTooltip
import com.aurora.store.compose.preview.ThemePreviewProvider

private const val TAG = "OfflineBanner"

@Composable
fun OfflineBanner(modifier: Modifier = Modifier, onDismiss: () -> Unit = {}) {
    val context = LocalContext.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Row(
            modifier = Modifier.padding(
                start = dimensionResource(R.dimen.margin_page),
                top = dimensionResource(R.dimen.spacing_xsmall),
                bottom = dimensionResource(R.dimen.spacing_xsmall)
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small))
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_cloud_off),
                contentDescription = null,
                modifier = Modifier.requiredSize(dimensionResource(R.dimen.icon_size_default))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.offline_banner_title),
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = stringResource(R.string.offline_banner_desc),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            AuroraTextButton(onClick = { context.openConnectivitySettings() }) {
                Text(stringResource(R.string.action_network_settings))
            }
            WithTooltip(label = stringResource(R.string.action_dismiss)) {
                AuroraIconButton(onClick = onDismiss) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.action_dismiss)
                    )
                }
            }
        }
    }
}

private fun Context.openConnectivitySettings() {
    try {
        if (isQAndAbove) {
            startActivity(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
        } else {
            startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
        }
    } catch (_: ActivityNotFoundException) {
        Log.i(TAG, "Unable to launch network settings")
        try {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        } catch (_: Exception) { }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun OfflineBannerPreview() {
    OfflineBanner()
}

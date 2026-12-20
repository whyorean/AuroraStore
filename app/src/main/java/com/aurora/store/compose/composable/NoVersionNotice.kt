/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.store.R
import com.aurora.store.compose.preview.ThemePreviewProvider

/** Play sends version 0 when it offers no build of the app for the device profile. */
internal fun offersNoVersion(versionCode: Long): Boolean = versionCode <= 0L

@Composable
fun NoVersionNotice(onOpenSpoof: () -> Unit = {}) {
    NoticeCard(
        icon = R.drawable.ic_disclaimer,
        title = stringResource(R.string.toast_app_unavailable),
        description = stringResource(R.string.no_version_offered),
        actionLabel = stringResource(R.string.title_spoof_manager),
        onAction = onOpenSpoof,
        actionBelow = true
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun NoVersionNoticePreview() {
    NoVersionNotice()
}

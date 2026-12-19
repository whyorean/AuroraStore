/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.updates

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.store.R
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.data.model.UpdatesNotice
import kotlinx.coroutines.delay

@Composable
fun UpdatesStatusRow(
    checking: Boolean,
    lastChecked: Long,
    onCheckNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lastChecked) {
        while (true) {
            now = System.currentTimeMillis()
            delay(DateUtils.MINUTE_IN_MILLIS)
        }
    }

    val status = when {
        checking -> stringResource(R.string.updates_checking)
        lastChecked <= 0L -> stringResource(R.string.updates_not_checked)
        now - lastChecked < DateUtils.MINUTE_IN_MILLIS ->
            stringResource(R.string.updates_checked_just_now)
        else -> stringResource(
            R.string.updates_last_checked,
            DateUtils.getRelativeTimeSpanString(lastChecked, now, DateUtils.MINUTE_IN_MILLIS)
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = dimensionResource(R.dimen.spacing_medium),
                end = dimensionResource(R.dimen.spacing_xsmall)
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            modifier = Modifier
                .weight(1f)
                .semantics { liveRegion = LiveRegionMode.Polite },
            text = status,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        IconButton(onClick = onCheckNow, enabled = !checking) {
            Icon(
                painter = painterResource(R.drawable.ic_refresh),
                contentDescription = stringResource(R.string.check_updates)
            )
        }
    }
}

@Composable
fun UpdatesNoticeCard(
    notice: UpdatesNotice,
    onRetry: () -> Unit,
    onSignIn: () -> Unit,
    onTurnOn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isProblem = notice != UpdatesNotice.AUTO_CHECKS_OFF
    val (title, description) = when (notice) {
        UpdatesNotice.CHECK_FAILED ->
            R.string.updates_notice_failed_title to R.string.updates_notice_failed_desc
        UpdatesNotice.NEEDS_ACCOUNT ->
            R.string.updates_notice_account_title to R.string.updates_notice_account_desc
        UpdatesNotice.AUTO_CHECKS_OFF ->
            R.string.updates_notice_off_title to R.string.updates_notice_off_desc
    }
    val (actionLabel, onAction) = when (notice) {
        UpdatesNotice.CHECK_FAILED -> R.string.action_retry to onRetry
        UpdatesNotice.NEEDS_ACCOUNT -> R.string.action_sign_in to onSignIn
        UpdatesNotice.AUTO_CHECKS_OFF -> R.string.action_turn_on to onTurnOn
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = dimensionResource(R.dimen.spacing_medium),
                vertical = dimensionResource(R.dimen.spacing_xsmall)
            ),
        shape = MaterialTheme.shapes.medium,
        color = if (isProblem) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        contentColor = if (isProblem) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.onSecondaryContainer
        }
    ) {
        Row(
            modifier = Modifier.padding(
                start = dimensionResource(R.dimen.spacing_medium),
                end = dimensionResource(R.dimen.spacing_small),
                top = dimensionResource(R.dimen.spacing_small),
                bottom = dimensionResource(R.dimen.spacing_small)
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
        ) {
            Icon(
                painter = painterResource(
                    if (isProblem) R.drawable.ic_disclaimer else R.drawable.ic_updates
                ),
                contentDescription = null,
                modifier = Modifier.requiredSize(dimensionResource(R.dimen.icon_size_default))
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            ) {
                Text(
                    text = stringResource(title),
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = stringResource(description),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            TextButton(onClick = onAction) {
                Text(stringResource(actionLabel))
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun UpdatesStatusPreview() {
    Column {
        UpdatesStatusRow(
            checking = false,
            lastChecked = System.currentTimeMillis() - 3 * DateUtils.HOUR_IN_MILLIS,
            onCheckNow = {}
        )
        UpdatesNoticeCard(
            notice = UpdatesNotice.CHECK_FAILED,
            onRetry = {},
            onSignIn = {},
            onTurnOn = {}
        )
        UpdatesNoticeCard(
            notice = UpdatesNotice.AUTO_CHECKS_OFF,
            onRetry = {},
            onSignIn = {},
            onTurnOn = {}
        )
    }
}

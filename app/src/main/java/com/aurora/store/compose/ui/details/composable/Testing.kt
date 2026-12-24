/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.details.composable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.unit.dp
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraFilledTonalButton
import com.aurora.store.compose.composable.Info
import com.aurora.store.compose.composable.SectionHeader
import com.aurora.store.compose.preview.AppPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider

/**
 * Composable to display app's beta testing status, supposed to be used as a part of the
 * Column with proper vertical arrangement spacing in the AppDetailsScreen.
 *
 * @param isSubscribed Whether the user is subscribed to the beta testing program
 * @param onTestingSubscriptionChange Callback when the the subscription button is clicked
 */
@Composable
fun Testing(
    isSubscribed: Boolean,
    isUpdating: Boolean = false,
    onTestingSubscriptionChange: (subscribe: Boolean) -> Unit = {}
) {
    SectionHeader(title = stringResource(R.string.details_beta))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = dimensionResource(R.dimen.margin_page),
                vertical = dimensionResource(R.dimen.spacing_medium)
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small))
    ) {
        Info(
            modifier = Modifier.weight(1F),
            painter = painterResource(R.drawable.ic_experiment),
            title = AnnotatedString(
                text = if (isSubscribed) {
                    stringResource(R.string.details_beta_subscribed)
                } else {
                    stringResource(R.string.details_beta_available)
                }
            ),
            description = AnnotatedString(text = stringResource(R.string.details_beta_description))
        )
        AuroraFilledTonalButton(
            enabled = !isUpdating,
            onClick = { onTestingSubscriptionChange(!isSubscribed) }
        ) {
            if (isUpdating) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(end = dimensionResource(R.dimen.spacing_xsmall))
                        .size(ButtonDefaults.IconSize),
                    strokeWidth = 2.dp
                )
            }
            Text(
                text = if (isSubscribed) {
                    stringResource(R.string.action_leave)
                } else {
                    stringResource(R.string.action_join)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun TestingPreview(@PreviewParameter(AppPreviewProvider::class) app: App) {
    Column(
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
    ) {
        Testing(isSubscribed = app.testingProgram!!.isSubscribed)
    }
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.compose.preview.AppPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider

/**
 * Composable to show some information
 * @param modifier The modifier to be applied to the composable
 * @param title Title of the information
 * @param description Information to show
 * @param painter Optional painter to draw the icon
 * @param titleColor Optional color for the title
 * @param onClickLabel What tapping does, for TalkBack ("Copy", "Open in browser")
 * @param onClick Callback when this composable is clicked
 */
@Composable
fun Info(
    modifier: Modifier = Modifier,
    title: AnnotatedString,
    description: AnnotatedString? = null,
    painter: Painter? = null,
    titleColor: Color = Color.Unspecified,
    descriptionColor: Color = Color.Unspecified,
    titleMaxLines: Int = 2,
    trailing: (@Composable () -> Unit)? = null,
    onClickLabel: String? = null,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                // A disabled clickable would announce the row as "disabled": static rows are
                // only grouped, so the title and value read together
                if (onClick != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(
                            onClickLabel = onClickLabel,
                            role = Role.Button,
                            onClick = onClick
                        )
                } else {
                    Modifier.semantics(mergeDescendants = true) {}
                }
            )
            .padding(
                horizontal = dimensionResource(R.dimen.spacing_medium),
                vertical = dimensionResource(R.dimen.spacing_xsmall)
            ),
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (painter != null) Icon(painter = painter, contentDescription = null)
        Column(modifier = Modifier.weight(1F)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = titleMaxLines,
                overflow = TextOverflow.Ellipsis,
                color = titleColor
            )
            if (!description.isNullOrBlank()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = descriptionColor.takeOrElse {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
        if (trailing != null) trailing()
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun InfoPreview(@PreviewParameter(AppPreviewProvider::class) app: App) {
    Info(
        title = AnnotatedString(text = stringResource(R.string.details_dev_website)),
        description = AnnotatedString.fromHtml(htmlString = app.developerWebsite),
        painter = painterResource(R.drawable.ic_network)
    )
}

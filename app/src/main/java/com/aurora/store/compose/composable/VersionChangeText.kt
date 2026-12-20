/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import com.aurora.store.R
import com.aurora.store.util.PackageUtil

@Composable
fun VersionChangeText(
    packageName: String,
    versionName: String,
    versionCode: Long,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodySmall,
    color: Color = Color.Unspecified,
    showVersionCodes: Boolean = true,
    prefix: String? = null,
    maxLines: Int = Int.MAX_VALUE
) {
    val context = LocalContext.current
    val installedName = PackageUtil.getInstalledVersionName(context, packageName)
    val updateVersion = if (showVersionCodes) {
        stringResource(R.string.version, versionName, versionCode)
    } else {
        versionName
    }
    val localVersion = if (showVersionCodes) {
        stringResource(
            R.string.version,
            installedName,
            PackageUtil.getInstalledVersionCode(context, packageName)
        )
    } else {
        installedName
    }
    val arrowText = stringResource(R.string.version_change_to)
    Text(
        modifier = modifier,
        style = style,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        text = buildAnnotatedString {
            prefix?.let { append(it) }
            // Not swapped for RTL: the paragraph and the arrow already mirror. Each version is
            // isolated, or a Latin name ("2.1-beta") makes the line left-to-right in an RTL layout
            if (installedName.isNotBlank()) {
                append(localVersion.isolated())
                append(" ")
                appendInlineContent("iconId", arrowText)
                append(" ")
            }
            append(updateVersion.isolated())
        },
        inlineContent = mapOf(
            "iconId" to InlineTextContent(
                Placeholder(
                    width = style.fontSize,
                    height = style.fontSize,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                )
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_forward),
                    contentDescription = null
                )
            }
        )
    )
}

/** Wraps in Unicode first-strong isolates (FSI ... PDI), neutral to the text around */
private fun String.isolated(): String = "\u2068$this\u2069"

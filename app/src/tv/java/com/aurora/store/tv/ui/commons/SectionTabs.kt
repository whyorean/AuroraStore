/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.commons

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.dimensionResource
import androidx.tv.material3.Tab
import androidx.tv.material3.TabRow
import androidx.tv.material3.Text
import com.aurora.store.R

/** Tabs that switch as focus moves along them; focus coming in from below lands on [selected]. */
@Composable
fun SectionTabs(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val focus = remember(labels.size) { List(labels.size) { FocusRequester() } }
    TabRow(
        selectedTabIndex = selected,
        modifier = modifier
            .focusProperties { onEnter = { focus[selected].requestFocus() } }
            .focusGroup()
    ) {
        labels.forEachIndexed { index, label ->
            Tab(
                selected = selected == index,
                onFocus = { onSelect(index) },
                modifier = Modifier.focusRequester(focus[index])
            ) {
                Text(
                    text = label,
                    modifier = Modifier.padding(
                        horizontal = dimensionResource(R.dimen.spacing_medium),
                        vertical = dimensionResource(R.dimen.spacing_small)
                    )
                )
            }
        }
    }
}

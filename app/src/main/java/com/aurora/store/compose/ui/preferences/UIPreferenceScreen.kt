/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.preferences

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.extensions.isSAndAbove
import com.aurora.extensions.setAppTheme
import com.aurora.store.R
import com.aurora.store.compose.composable.InfoButton
import com.aurora.store.compose.composable.InfoEntry
import com.aurora.store.compose.composable.PreferenceHeader
import com.aurora.store.compose.composable.SwitchListItem
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_BLACK_THEME
import com.aurora.store.util.Preferences.PREFERENCE_DEFAULT_SELECTED_TAB
import com.aurora.store.util.Preferences.PREFERENCE_DYNAMIC_COLORS
import com.aurora.store.util.Preferences.PREFERENCE_FOR_YOU
import com.aurora.store.util.Preferences.PREFERENCE_THEME_STYLE
import com.aurora.store.util.TvSupport
import com.aurora.store.util.save

@Composable
fun UIPreferenceScreen() {
    ScreenContent()
}

@Composable
private fun ScreenContent() {
    val context = LocalContext.current

    val themeEntries = stringArrayResource(R.array.pref_theme_style)
    var themeStyle by remember {
        mutableIntStateOf(Preferences.getInteger(context, PREFERENCE_THEME_STYLE))
    }
    val tabEntries = stringArrayResource(R.array.pref_default_tab)
    var selectedTab by remember {
        mutableIntStateOf(Preferences.getInteger(context, PREFERENCE_DEFAULT_SELECTED_TAB))
    }
    var forYou by remember {
        mutableStateOf(
            Preferences.getBoolean(context, PREFERENCE_FOR_YOU, Preferences.DEFAULT_FOR_YOU)
        )
    }
    var dynamicColors by remember {
        mutableStateOf(
            Preferences.getBoolean(
                context,
                PREFERENCE_DYNAMIC_COLORS,
                Preferences.dynamicColorsDefault
            )
        )
    }
    var blackTheme by remember {
        mutableStateOf(Preferences.getBoolean(context, PREFERENCE_BLACK_THEME))
    }
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }
    var showTabDialog by rememberSaveable { mutableStateOf(false) }

    if (showThemeDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.pref_ui_theme),
            options = themeEntries.toList(),
            selected = themeStyle,
            onSelect = { index ->
                themeStyle = index
                context.save(PREFERENCE_THEME_STYLE, index)
                setAppTheme(context, index)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false }
        )
    }

    if (showTabDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.pref_ui_layout_tab),
            options = tabEntries.toList(),
            selected = selectedTab,
            onSelect = { index ->
                selectedTab = index
                context.save(PREFERENCE_DEFAULT_SELECTED_TAB, index)
                showTabDialog = false
            },
            onDismiss = { showTabDialog = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.pref_ui_title),
                actions = {
                    InfoButton(
                        title = stringResource(R.string.pref_ui_title),
                        entries = listOf(
                            InfoEntry(
                                title = stringResource(R.string.pref_ui_black_theme),
                                text = stringResource(R.string.pref_ui_black_theme_desc)
                            )
                        )
                    )
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = paddingValues
        ) {
            item {
                ListItem(
                    modifier = Modifier.clickable { showThemeDialog = true },
                    headlineContent = { Text(stringResource(R.string.pref_ui_theme)) },
                    supportingContent = { Text(themeEntries.getOrElse(themeStyle) { "" }) }
                )
            }
            item {
                val lightOnly = themeStyle == 1
                SwitchListItem(
                    title = stringResource(R.string.pref_ui_black_theme),
                    summary = if (lightOnly) {
                        stringResource(R.string.pref_ui_black_theme_light)
                    } else {
                        null
                    },
                    checked = blackTheme,
                    enabled = !lightOnly,
                    onCheckedChange = { checked ->
                        blackTheme = checked
                        context.save(PREFERENCE_BLACK_THEME, checked)
                    }
                )
            }
            if (isSAndAbove) {
                item {
                    SwitchListItem(
                        title = stringResource(R.string.pref_ui_dynamic_color),
                        summary = stringResource(R.string.pref_ui_dynamic_color_desc),
                        checked = dynamicColors,
                        onCheckedChange = { checked ->
                            dynamicColors = checked
                            context.save(PREFERENCE_DYNAMIC_COLORS, checked)
                        }
                    )
                }
            }
            if (TvSupport.hasHomeLayoutOptions()) {
                item { PreferenceHeader(title = stringResource(R.string.pref_ui_layout)) }
                item {
                    ListItem(
                        modifier = Modifier.clickable { showTabDialog = true },
                        headlineContent = { Text(stringResource(R.string.pref_ui_layout_tab)) },
                        supportingContent = { Text(tabEntries.getOrElse(selectedTab) { "" }) }
                    )
                }
                item {
                    SwitchListItem(
                        title = stringResource(R.string.pref_ui_no_for_you),
                        summary = stringResource(R.string.pref_ui_no_for_you_desc),
                        checked = forYou,
                        onCheckedChange = { checked ->
                            forYou = checked
                            context.save(PREFERENCE_FOR_YOU, checked)
                        }
                    )
                }
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun UIPreferenceScreenPreview() {
    ScreenContent()
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.contains
import androidx.navigation3.runtime.metadata
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import com.aurora.store.tv.ui.panel.SidePanel

/** Draws entries marked with [panel] in a [SidePanel] over the entries below them. */
class SidePanelSceneStrategy<T : Any> : SceneStrategy<T> {

    override fun SceneStrategyScope<T>.calculateScene(entries: List<NavEntry<T>>): Scene<T>? {
        val last = entries.lastOrNull() ?: return null
        if (PanelKey !in last.metadata) return null
        val below = entries.dropLast(1)
        // NavDisplay rejects an overlay with nothing under it; a lone panel draws as a page
        if (below.isEmpty()) return null
        return SidePanelScene(
            key = last.contentKey,
            entry = last,
            previousEntries = below,
            onBack = onBack
        )
    }

    companion object {
        private object PanelKey : NavMetadataKey<Boolean>

        fun panel(): Map<String, Any> = metadata { put(PanelKey, true) }
    }
}

private class SidePanelScene<T : Any>(
    override val key: Any,
    private val entry: NavEntry<T>,
    override val previousEntries: List<NavEntry<T>>,
    private val onBack: () -> Unit
) : OverlayScene<T> {

    override val entries: List<NavEntry<T>> = listOf(entry)

    override val overlaidEntries: List<NavEntry<T>> = previousEntries

    override val content: @Composable () -> Unit = {
        val lifecycleOwner = rememberLifecycleOwner()
        SidePanel(onDismissRequest = onBack) {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                entry.Content()
            }
        }
    }

    override fun equals(other: Any?): Boolean = other is SidePanelScene<*> &&
        key == other.key &&
        entry == other.entry &&
        previousEntries == other.previousEntries

    override fun hashCode(): Int = (key.hashCode() * 31 + entry.hashCode()) * 31 +
        previousEntries.hashCode()
}

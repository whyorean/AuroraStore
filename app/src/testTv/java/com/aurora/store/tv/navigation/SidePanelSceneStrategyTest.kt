/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.navigation

import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.SceneStrategyScope
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SidePanelSceneStrategyTest {

    private val home = NavEntry("home") {}
    private val settings = NavEntry("settings", metadata = SidePanelSceneStrategy.panel()) {}
    private val login = NavEntry("login") {}

    private fun sceneFor(vararg entries: NavEntry<String>) =
        with(SidePanelSceneStrategy<String>()) {
            SceneStrategyScope<String>().calculateScene(entries.toList())
        }

    @Test
    fun panelOnTopOverlaysTheRest() {
        val scene = sceneFor(home, settings)

        assertThat(scene).isInstanceOf(OverlayScene::class.java)
        scene as OverlayScene<String>
        assertThat(scene.entries).containsExactly(settings)
        assertThat(scene.overlaidEntries).containsExactly(home)
        assertThat(scene.previousEntries).containsExactly(home)
    }

    @Test
    fun noPanelOnTopGivesNoScene() {
        assertThat(sceneFor(home)).isNull()
    }

    @Test
    fun fullScreenAbovePanelGivesNoScene() {
        assertThat(sceneFor(home, settings, login)).isNull()
    }

    @Test
    fun aPanelWithNothingUnderItDrawsAsAPage() {
        assertThat(sceneFor(settings)).isNull()
    }
}

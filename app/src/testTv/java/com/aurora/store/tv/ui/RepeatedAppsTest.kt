/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui

import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.StreamBundle
import com.aurora.gplayapi.model.StreamCluster
import com.aurora.store.tv.ui.browse.gridApps
import com.aurora.store.tv.ui.home.tvClusters
import org.junit.Assert.assertEquals
import org.junit.Test

class RepeatedAppsTest {

    private val vlc = App(packageName = "org.videolan.vlc")
    private val kodi = App(packageName = "org.xbmc.kodi")

    @Test
    fun rowsAndTheirAppsAreShownOnce() {
        val bundle = StreamBundle(
            id = "home",
            clusters = listOf(
                StreamCluster(id = "a", title = "Players", apps = listOf(vlc, vlc, kodi)),
                StreamCluster(id = "a", title = "Players", apps = listOf(kodi)),
                StreamCluster(id = "b", title = "", apps = listOf(vlc))
            )
        )

        val rows = tvClusters(bundle)

        assertEquals(listOf("a"), rows.map { it.id })
        assertEquals(listOf(vlc, kodi), rows.single().apps)
    }

    @Test
    fun gridAppsAreShownOnce() {
        assertEquals(listOf(vlc, kodi), gridApps(listOf(vlc, kodi, vlc)))
    }
}

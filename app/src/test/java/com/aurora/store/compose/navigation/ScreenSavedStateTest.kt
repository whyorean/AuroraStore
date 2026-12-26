/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.navigation

import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.Artwork
import com.aurora.gplayapi.model.StreamCluster
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import java.lang.reflect.Modifier
import kotlinx.serialization.json.Json
import org.junit.Test

/**
 * The back stack goes into saved state, which crosses binder: 1 MB per transaction for
 * everything. A [Screen] holds ids and short values, and a stream cluster only slimmed.
 */
class ScreenSavedStateTest {

    private val smallTypes = setOf(
        String::class.java,
        Int::class.javaPrimitiveType,
        Int::class.javaObjectType,
        Long::class.javaPrimitiveType,
        Long::class.javaObjectType,
        Boolean::class.javaPrimitiveType,
        Boolean::class.javaObjectType,
        // Of PermissionType, an enum: as many as there are permission kinds at most
        Set::class.java
    )

    @Test
    fun `screens hold ids and short values, not models`() {
        val screens = Screen::class.java.declaredClasses
            .filter { Screen::class.java.isAssignableFrom(it) }
        assertThat(screens.map { it.simpleName }).containsAtLeast("AppDetails", "StreamBrowse")

        val unbounded = screens.flatMap { screen ->
            screen.declaredFields
                .filterNot { Modifier.isStatic(it.modifiers) }
                .filterNot { it.type in smallTypes }
                .filterNot {
                    screen == Screen.StreamBrowse::class.java &&
                        it.type == StreamCluster::class.java
                }
                // Replaces the stack it was taken from, so the saved state doesn't grow
                .filterNot { screen == Screen.Splash::class.java && it.name == "resume" }
                .map { "${screen.simpleName}.${it.name}: ${it.type.simpleName}" }
        }
        assertWithMessage("Screen fields that can grow past what saved state allows")
            .that(unbounded)
            .isEmpty()
    }

    @Test
    fun `a slimmed stream cluster stays small on the back stack`() {
        val cluster = StreamCluster(
            id = "cluster",
            title = "Recommended for you",
            apps = List(APPS) { heavyApp(it) }
        )

        val full = encodedSize(Screen.StreamBrowse(cluster))
        val slim = encodedSize(Screen.StreamBrowse(cluster.slim()))

        assertThat(full).isGreaterThan(1_000_000)
        assertThat(slim / APPS).isLessThan(1024)
    }

    @Test
    fun `slimming keeps what a stream list shows`() {
        val app = heavyApp(7).slimmed()

        assertThat(app.packageName).isEqualTo("com.example.app7")
        assertThat(app.displayName).isEqualTo("App 7")
        assertThat(app.developerName).isEqualTo("Developer 7")
        assertThat(app.iconArtwork.url).endsWith("icon7")
        assertThat(app.size).isEqualTo(7_000_000)
        assertThat(app.labeledRating).isEqualTo("4.5")
        assertThat(app.description).isEmpty()
        assertThat(app.screenshots).isEmpty()
        assertThat(app.permissions).isEmpty()
    }

    private fun App.slimmed(): App =
        StreamCluster(id = "one", apps = listOf(this)).slim().apps.single()

    private fun encodedSize(screen: Screen): Int =
        Json.encodeToString(Screen.serializer(), screen).length

    private fun heavyApp(index: Int) = App(
        packageName = "com.example.app$index",
        id = index,
        displayName = "App $index",
        developerName = "Developer $index",
        iconArtwork = Artwork(url = "https://play-lh.googleusercontent.com/icon$index"),
        size = index * 1_000_000L,
        labeledRating = "4.5",
        isFree = true,
        description = "A long description. ".repeat(400),
        shortDescription = "A short description",
        changes = "What's new. ".repeat(150),
        screenshots = List(20) {
            Artwork(
                url =
                "https://play-lh.googleusercontent.com/" + "s".repeat(120) + it
            )
        },
        permissions = List(60) { "android.permission.SOME_PERMISSION_$it" }
    )

    private companion object {
        const val APPS = 100
    }
}

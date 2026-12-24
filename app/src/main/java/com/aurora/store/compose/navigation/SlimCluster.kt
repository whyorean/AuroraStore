/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.navigation

import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.StreamCluster

/** Cut down for the back stack's saved state: full apps exceed the binder limit. */
internal fun StreamCluster.slim(): StreamCluster = copy(
    apps = apps.map { app ->
        App(
            packageName = app.packageName,
            id = app.id,
            displayName = app.displayName,
            developerName = app.developerName,
            iconArtwork = app.iconArtwork,
            size = app.size,
            downloadString = app.downloadString,
            labeledRating = app.labeledRating,
            isFree = app.isFree,
            containsAds = app.containsAds,
            dependencies = app.dependencies,
            source = app.source
        )
    }
)

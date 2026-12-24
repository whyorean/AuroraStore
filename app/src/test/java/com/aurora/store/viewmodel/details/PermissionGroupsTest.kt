/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.details

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PermissionGroupsTest {

    private val camera = "android.permission.CAMERA"
    private val internet = "android.permission.INTERNET"
    private val c2d = "com.example.permission.C2D_MESSAGE"
    private val vendor = "com.vendor.permission.BADGE"
    private val fineLocation = "android.permission.ACCESS_FINE_LOCATION"
    private val locationExtras = "android.permission.ACCESS_LOCATION_EXTRA_COMMANDS"

    private val known = mapOf(
        camera to ("Camera" to true),
        internet to ("Android system" to false),
        fineLocation to ("Location" to true),
        locationExtras to ("Location" to true)
    )

    private fun group(
        permissions: List<String>,
        new: Set<String> = emptySet(),
        sensitive: Set<String> = emptySet()
    ) = groupPermissions(
        permissions,
        new,
        groupOf = { known[it] },
        unknownLabel = "Unknown",
        isSensitive = { it in sensitive }
    )

    @Test
    fun everyRequestedPermissionGetsARow() {
        val requested = listOf(camera, c2d, internet, vendor)

        val rows = group(requested).flatMap { it.permissions }

        assertThat(rows).containsExactlyElementsIn(requested)
    }

    @Test
    fun permissionsThisDeviceDoesNotDefineComeLastUnderTheirOwnHeader() {
        val groups = group(listOf(c2d, camera, vendor, internet))

        assertThat(groups.map { it.label })
            .containsExactly("Camera", "Android system", "Unknown").inOrder()
        assertThat(groups.last().permissions).containsExactly(c2d, vendor).inOrder()
    }

    @Test
    fun anAppWithOnlyUnknownPermissionsStillShowsThem() {
        val groups = group(listOf(c2d, vendor))

        assertThat(
            groups
        ).containsExactly(PermissionViewModel.Group("Unknown", listOf(c2d, vendor)))
    }

    @Test
    fun newUnknownPermissionsLeadTheirGroup() {
        val groups = group(listOf(c2d, vendor), new = setOf(vendor))

        assertThat(groups.single().permissions).containsExactly(vendor, c2d).inOrder()
    }

    @Test
    fun aRepeatedPermissionIsListedOnce() {
        val rows = group(listOf(camera, camera, c2d, c2d)).flatMap { it.permissions }

        assertThat(rows).containsExactly(camera, c2d)
    }

    @Test
    fun groupsWithASensitivePermissionComeFirst() {
        val groups = group(
            listOf(camera, internet, locationExtras, fineLocation),
            sensitive = setOf(fineLocation)
        )

        assertThat(groups.map { it.label })
            .containsExactly("Location", "Camera", "Android system").inOrder()
        assertThat(groups.map { it.sensitive }).containsExactly(true, false, false).inOrder()
    }

    @Test
    fun sensitivePermissionsLeadTheirGroup() {
        val groups = group(listOf(locationExtras, fineLocation), sensitive = setOf(fineLocation))

        assertThat(groups.single().permissions)
            .containsExactly(fineLocation, locationExtras).inOrder()
    }

    @Test
    fun aNewPermissionStillOutranksASensitiveOne() {
        val groups = group(
            listOf(fineLocation, internet),
            new = setOf(internet),
            sensitive = setOf(fineLocation)
        )

        assertThat(groups.map { it.label }).containsExactly("Android system", "Location").inOrder()
    }

    @Test
    fun noUnknownGroupWhenEverythingIsKnown() {
        assertThat(group(listOf(camera, internet)).map { it.label }).doesNotContain("Unknown")
    }
}

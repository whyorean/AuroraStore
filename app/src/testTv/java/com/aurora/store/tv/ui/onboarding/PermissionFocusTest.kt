/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.onboarding

import com.aurora.store.data.model.Permission
import com.aurora.store.data.model.PermissionType
import com.aurora.store.data.model.PermissionType.INSTALL_UNKNOWN_APPS
import com.aurora.store.data.model.PermissionType.POST_NOTIFICATIONS
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PermissionFocusTest {

    private fun permission(type: PermissionType, optional: Boolean, granted: Boolean) =
        Permission(type, type.name, "", optional, granted)

    @Test
    fun focusGoesToTheFirstRequiredNotGranted() {
        val permissions = listOf(
            permission(POST_NOTIFICATIONS, optional = true, granted = false),
            permission(INSTALL_UNKNOWN_APPS, optional = false, granted = false)
        )

        assertThat(permissionToFocus(permissions)).isEqualTo(INSTALL_UNKNOWN_APPS)
    }

    @Test
    fun optionalComesAfterRequired() {
        val permissions = listOf(
            permission(INSTALL_UNKNOWN_APPS, optional = false, granted = true),
            permission(POST_NOTIFICATIONS, optional = true, granted = false)
        )

        assertThat(permissionToFocus(permissions)).isEqualTo(POST_NOTIFICATIONS)
    }

    @Test
    fun allGrantedFocusesNothing() {
        val permissions = listOf(
            permission(INSTALL_UNKNOWN_APPS, optional = false, granted = true),
            permission(POST_NOTIFICATIONS, optional = true, granted = true)
        )

        assertThat(permissionToFocus(permissions)).isNull()
    }
}

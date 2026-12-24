/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.model

enum class PermissionType {
    EXTERNAL_STORAGE,
    INSTALL_UNKNOWN_APPS,
    POST_NOTIFICATIONS,
    DOZE_WHITELIST,
    APP_LINKS;

    companion object {
        // The permission screen leaves out those the running Android version doesn't have
        val OBB_ACCESS = setOf(INSTALL_UNKNOWN_APPS, EXTERNAL_STORAGE)
    }
}

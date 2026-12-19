/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.model

enum class UpdateMode {
    DISABLED,
    CHECK_AND_NOTIFY,
    CHECK_AND_INSTALL,
    CHECK_ONLY;

    companion object {
        fun fromOrdinal(ordinal: Int): UpdateMode = entries.getOrElse(ordinal) { DISABLED }
    }
}

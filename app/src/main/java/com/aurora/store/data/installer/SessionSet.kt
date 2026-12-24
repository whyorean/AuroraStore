/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer

import com.aurora.store.data.model.SessionInfo

internal data class Settled(val next: SessionInfo?, val abandoned: List<SessionInfo>)

/**
 * After a failure the rest are abandoned: the app can't install without its libraries,
 * and a declined library is no reason to ask about the app.
 */
internal fun MutableSet<SessionInfo>.settle(sessionId: Int, success: Boolean): Settled? {
    if (!removeAll { it.sessionId == sessionId }) return null
    if (success) return Settled(firstOrNull(), emptyList())

    val rest = toList()
    clear()
    return Settled(null, rest)
}

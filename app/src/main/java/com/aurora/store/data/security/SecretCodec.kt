/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.security

import android.util.Log

private const val TAG = "SecretCodec"

interface SecretCipher {
    fun encrypt(plain: String): String?
    fun decrypt(encoded: String): String?
}

/**
 * Seals credentials before they are written to the preferences or the database. The key
 * never leaves this device's Keystore, so a copy in a backup is unreadable elsewhere.
 * Plain values from older versions pass through [open] as they are.
 */
class SecretCodec(private val cipher: SecretCipher) {

    fun isSealed(stored: String): Boolean = stored.startsWith(PREFIX)

    /**
     * The sealed form of [plain]. If the Keystore cannot encrypt, which happens on a few broken
     * devices, the plain value is returned: losing the login would be worse than the exposure.
     */
    fun seal(plain: String): String {
        if (plain.isEmpty() || isSealed(plain)) return plain
        val encrypted = cipher.encrypt(plain)
        if (encrypted == null) {
            Log.w(TAG, "Keystore could not encrypt, keeping the value as plain text")
            return plain
        }
        return PREFIX + encrypted
    }

    /**
     * The plain value of [stored]. Empty when it was sealed but cannot be opened, as after a
     * restore on another device: the caller sees a signed-out state, never garbage.
     */
    fun open(stored: String): String {
        if (!isSealed(stored)) return stored
        return cipher.decrypt(stored.removePrefix(PREFIX)).orEmpty()
    }

    private companion object {
        const val PREFIX = "enc1:"
    }
}

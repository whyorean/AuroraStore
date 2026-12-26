/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import android.content.Context
import com.aurora.Constants
import com.aurora.gplayapi.session.TokenType
import com.aurora.store.data.model.AccountType
import com.aurora.store.data.room.account.Account
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_AUTH_DATA
import com.aurora.store.util.Preferences.PREFERENCE_AUTH_VIA_MICROG

/** The signed-in account older versions kept in settings, before accounts moved to the database. */
interface LegacyAccountSettings {
    /** The account they describe, or null when none was signed in. */
    fun read(): Account?

    fun clear()
}

/**
 * Pass [synchronous] when the process may be killed right after clearing (a backup restore): an
 * async write could be lost, leaving the restored credentials behind.
 */
class LegacyAccountPrefs(
    private val context: Context,
    private val synchronous: Boolean = false
) : LegacyAccountSettings {

    override fun read(): Account? {
        if (!Preferences.getBoolean(context, Constants.ACCOUNT_SIGNED_IN, false)) return null

        val type = if (Preferences.getString(context, Constants.ACCOUNT_TYPE) == "GOOGLE") {
            AccountType.GOOGLE
        } else {
            AccountType.ANONYMOUS
        }
        val email = Preferences.getString(context, Constants.ACCOUNT_EMAIL_PLAIN)
        val aas = Preferences.getString(context, Constants.ACCOUNT_AAS_PLAIN).ifBlank { null }
        val auth = Preferences.getString(context, Constants.ACCOUNT_AUTH_PLAIN).ifBlank { null }

        return Account(
            id = Account.idFor(type, email),
            type = type,
            email = email.ifBlank { "anonymous@aurora" },
            aasToken = aas,
            authToken = auth,
            tokenType = if (aas != null) TokenType.AAS else TokenType.AUTH,
            authViaMicroG = Preferences.getBoolean(context, PREFERENCE_AUTH_VIA_MICROG, false),
            authDataJson = Preferences.getString(context, PREFERENCE_AUTH_DATA).ifBlank { null },
            isDefault = true
        )
    }

    override fun clear() {
        KEYS.forEach {
            if (synchronous) Preferences.removeNow(context, it) else Preferences.remove(context, it)
        }
    }

    private companion object {
        val KEYS = listOf(
            PREFERENCE_AUTH_DATA,
            Constants.ACCOUNT_SIGNED_IN,
            Constants.ACCOUNT_TYPE,
            Constants.ACCOUNT_EMAIL_PLAIN,
            Constants.ACCOUNT_AAS_PLAIN,
            Constants.ACCOUNT_AUTH_PLAIN,
            PREFERENCE_AUTH_VIA_MICROG
        )
    }
}

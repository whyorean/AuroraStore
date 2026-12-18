/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import android.content.Context
import com.aurora.Constants
import com.aurora.gplayapi.session.TokenType
import com.aurora.store.data.model.AccountType
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_AUTH_DATA

object AccountProvider {

    fun getAccountType(context: Context): AccountType {
        val rawType = Preferences.getString(context, Constants.ACCOUNT_TYPE)
        return when (rawType) {
            "GOOGLE" -> AccountType.GOOGLE
            else -> AccountType.ANONYMOUS
        }
    }

    fun isLoggedIn(context: Context): Boolean =
        Preferences.getBoolean(context, Constants.ACCOUNT_SIGNED_IN, false)

    fun getLoginEmail(context: Context): String? {
        val email = Preferences.getString(context, Constants.ACCOUNT_EMAIL_PLAIN)
        return email.ifBlank { null }
    }

    fun getLoginToken(context: Context): Pair<String, TokenType>? {
        val email = Preferences.getString(context, Constants.ACCOUNT_EMAIL_PLAIN)
        val aasToken = Preferences.getString(context, Constants.ACCOUNT_AAS_PLAIN)
        val authToken = Preferences.getString(context, Constants.ACCOUNT_AUTH_PLAIN)

        if (email.isBlank() && (aasToken.isBlank() || authToken.isBlank())) return null

        val tokenType = if (aasToken.isBlank()) TokenType.AUTH else TokenType.AAS
        return Pair(aasToken.ifBlank { authToken }, tokenType)
    }

    fun login(
        context: Context,
        email: String,
        token: String,
        tokenType: TokenType,
        accountType: AccountType
    ) {
        Preferences.putBoolean(context, Constants.ACCOUNT_SIGNED_IN, true)
        Preferences.putString(context, Constants.ACCOUNT_EMAIL_PLAIN, email)
        Preferences.putString(context, Constants.ACCOUNT_TYPE, accountType.name)

        // Only one token kind belongs to the signed-in account. Leaving the other behind would
        // pair the new email with the previous account's token (getLoginToken prefers AAS).
        if (tokenType == TokenType.AAS) {
            Preferences.putString(context, Constants.ACCOUNT_AAS_PLAIN, token)
            Preferences.remove(context, Constants.ACCOUNT_AUTH_PLAIN)
        } else {
            Preferences.putString(context, Constants.ACCOUNT_AUTH_PLAIN, token)
            Preferences.remove(context, Constants.ACCOUNT_AAS_PLAIN)
        }
    }

    /**
     * Pass [synchronous] when the process may be killed right after (a backup restore): an
     * async write could be lost, leaving the restored credentials behind.
     */
    fun logout(context: Context, synchronous: Boolean = false) {
        val remove: (String) -> Unit = {
            if (synchronous) Preferences.removeNow(context, it) else Preferences.remove(context, it)
        }
        remove(PREFERENCE_AUTH_DATA)
        remove(Constants.ACCOUNT_SIGNED_IN)
        remove(Constants.ACCOUNT_TYPE)
        remove(Constants.ACCOUNT_EMAIL_PLAIN)
        remove(Constants.ACCOUNT_AAS_PLAIN)
        remove(Constants.ACCOUNT_AUTH_PLAIN)
        remove(Preferences.PREFERENCE_AUTH_VIA_MICROG)
    }
}

/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.work

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.aurora.gplayapi.session.AuthenticatedSession
import com.aurora.gplayapi.session.TokenType
import com.aurora.store.data.model.AccountType
import com.aurora.store.data.providers.AccountProvider
import com.aurora.store.data.providers.AuthProvider
import com.aurora.store.data.providers.GoogleAccountTokenProvider
import com.aurora.store.util.Preferences
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlin.coroutines.cancellation.CancellationException

private const val TAG = "AuthWorker"

enum class AuthOutcome {
    VALID,

    RETRY,

    FAILED;

    companion object {
        fun of(exception: Throwable): AuthOutcome =
            if (isTransientFailure(exception)) RETRY else FAILED
    }
}

/**
 * Worker to refresh [AuthenticatedSession] in background
 * @see UpdateWorker
 */
@HiltWorker
open class AuthWorker @AssistedInject constructor(
    private val authProvider: AuthProvider,
    private val tokenProvider: GoogleAccountTokenProvider,
    @Assisted private val context: Context,
    @Assisted workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result =
        if (refreshAuth() == AuthOutcome.VALID) Result.success() else Result.failure()

    protected suspend fun refreshAuth(): AuthOutcome {
        if (!AccountProvider.isLoggedIn(context)) {
            Log.i(TAG, "User has logged out!")
            return AuthOutcome.FAILED
        }

        // Checked under the lock, so a session another refresh just made is used, not re-minted
        return authProvider.exclusiveRefresh { refreshDefaultSession() }
    }

    private suspend fun refreshDefaultSession(): AuthOutcome {
        val isValid = try {
            authProvider.isSavedAuthDataValid()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            // IOException, or a PlayException such as a 429/5xx answer. DownloadWorker runs this
            // as a probe and ignores the result, so an uncaught failure here would leave the
            // download queued with no notification instead of reaching its own error handling.
            Log.e(TAG, "Couldn't validate AuthData with Play", exception)
            return AuthOutcome.of(exception)
        }

        if (isValid) {
            Log.i(TAG, "Saved AuthData is valid")
            return AuthOutcome.VALID
        }

        // Generate and validate new auth
        try {
            val accountType = AccountProvider.getAccountType(context)
            val authData = when (accountType) {
                AccountType.GOOGLE -> {
                    val email = AccountProvider.getLoginEmail(context)
                    val tokenPair = AccountProvider.getLoginToken(context)

                    if (email == null || tokenPair == null) {
                        throw Exception()
                    }

                    when (tokenPair.second) {
                        TokenType.AAS -> {
                            Log.i(TAG, "Refreshing AuthData for personal account")
                            authProvider.buildGoogleAuthData(
                                email,
                                tokenPair.first,
                                TokenType.AAS
                            ).getOrThrow()
                        }

                        TokenType.AUTH -> {
                            Log.i(TAG, "Refreshing AuthData via AccountManager")
                            val newToken = tokenProvider.fetchAuthToken(email, tokenPair.first)
                            authProvider.buildGoogleAuthData(email, newToken, TokenType.AUTH)
                                .getOrThrow()
                        }
                    }
                }

                AccountType.ANONYMOUS -> {
                    Log.i(TAG, "Refreshing AuthData for anonymous account")
                    authProvider.buildAnonymousAuthData().getOrThrow()
                }
            }

            require(verifyAndSaveAuth(authData, accountType) != null)
            authProvider.persistAccount(
                authData = authData,
                accountType = accountType,
                authViaMicroG = Preferences.getBoolean(
                    context,
                    Preferences.PREFERENCE_AUTH_VIA_MICROG,
                    false
                ),
                makeDefault = true
            )
            Log.i(TAG, "Refreshed AuthData successfully")
            return AuthOutcome.VALID
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            Log.e(TAG, "Failed to refresh authData!", exception)
            return AuthOutcome.of(exception)
        }
    }

    private suspend fun verifyAndSaveAuth(
        authData: AuthenticatedSession,
        accountType: AccountType
    ): AuthenticatedSession? =
        if (authData.authToken.isNotEmpty() && authData.deviceConfigToken.isNotEmpty()) {
            authProvider.saveAuthData(authData)
            AccountProvider.login(
                context,
                authData.email,
                authData.aasToken?.ifBlank { authData.authToken } ?: authData.authToken,
                if (authData.aasToken.isNullOrBlank()) TokenType.AUTH else TokenType.AAS,
                accountType
            )
            authData
        } else {
            authProvider.removeFailedAccount(accountType, authData.email)
            null
        }
}

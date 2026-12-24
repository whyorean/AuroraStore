/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.auth

import android.content.Context
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aurora.Constants
import com.aurora.gplayapi.session.AuthenticatedSession
import com.aurora.gplayapi.session.TokenType
import com.aurora.store.AuroraApp
import com.aurora.store.R
import com.aurora.store.data.event.AuthEvent
import com.aurora.store.data.model.AccountType
import com.aurora.store.data.model.AuthState
import com.aurora.store.data.providers.AccountProvider
import com.aurora.store.data.providers.AuthProvider
import com.aurora.store.data.providers.GoogleAccountTokenProvider
import com.aurora.store.data.providers.SpoofProvider
import com.aurora.store.data.providers.authFailureMessage
import com.aurora.store.data.providers.isDispenserProblem
import com.aurora.store.util.AC2DMTask
import com.aurora.store.util.PackageUtil
import com.aurora.store.util.Preferences
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "AuthViewModel"

@HiltViewModel
class AuthViewModel @Inject constructor(
    val authProvider: AuthProvider,
    @ApplicationContext private val context: Context,
    private val aC2DMTask: AC2DMTask,
    private val tokenProvider: GoogleAccountTokenProvider,
    private val spoofProvider: SpoofProvider
) : ViewModel() {

    private val _authState: MutableStateFlow<AuthState> = MutableStateFlow(AuthState.Init)
    val authState = _authState.asStateFlow()

    /** Emits null once a Google account (non-default) is added, otherwise the error to show. */
    private val _accountAdded = MutableSharedFlow<String?>()
    val accountAdded = _accountAdded.asSharedFlow()

    private var sessionChecked = false

    /** Only the splash screen should call this: a failed check rebuilds the default session. */
    fun checkSession() {
        if (sessionChecked) return
        sessionChecked = true
        viewModelScope.launch {
            // A changed spoof, language or Play version takes effect here, before the session is
            // checked against it (see SpoofProvider.applied). Off the main thread: the first
            // read of the device's properties enumerates its EGL configs.
            withContext(Dispatchers.IO) { spoofProvider.applyChanges() }
            updateAuthState()
        }
        viewModelScope.launch {
            authProvider.sessionRejections.drop(1).collect { updateAuthState() }
        }
    }

    fun buildMicroGAuthData(email: String, oldToken: String?) {
        // Set here, not once the token arrives: Splash shows its progress from this alone, and a
        // check started meanwhile (a reconnect, a session rejection) leaves a Fetching state alone
        _authState.value = AuthState.Fetching
        viewModelScope.launch {
            try {
                val token = tokenProvider.fetchAuthToken(email, oldToken, interactive = true)
                buildGoogleAuthData(email, token, TokenType.AUTH)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to get authToken for Google login", exception)
                _authState.value = AuthState.Failed(
                    context.authFailureMessage(exception, R.string.failed_to_generate_session)
                )
            }
        }
    }

    fun buildGoogleAuthData(email: String, token: String, tokenType: TokenType) {
        _authState.value = AuthState.Fetching
        viewModelScope.launch(Dispatchers.IO) {
            authProvider.exclusiveRefresh { saveGoogleAuthData(email, token, tokenType) }
        }
    }

    // Call under AuthProvider.exclusiveRefresh
    private suspend fun saveGoogleAuthData(email: String, token: String, tokenType: TokenType) {
        try {
            verifyAndSaveAuth(
                authProvider.buildGoogleAuthData(email, token, tokenType).getOrThrow(),
                AccountType.GOOGLE
            )
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            _authState.value = AuthState.Failed(
                context.authFailureMessage(exception, R.string.failed_to_generate_session)
            )
            Log.e(TAG, "Failed to generate Session", exception)
        }
    }

    /**
     * Adds a Google account WITHOUT changing the active default (used by the account screen's
     * "add account" flow). Does not touch [authState], so the current session/UI is unaffected.
     * Re-syncs the prefs to the real default afterwards, because the AC2DM step
     * ([buildAuthData]) writes the new account's e-mail/token into the legacy prefs mid-flow.
     */
    fun addGoogleAuthData(email: String, token: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val authData = authProvider
                    .buildGoogleAuthData(email, token, TokenType.AAS)
                    .getOrThrow()
                require(authData.authToken.isNotEmpty() && authData.deviceConfigToken.isNotEmpty())
                authProvider.persistAccount(
                    authData = authData,
                    accountType = AccountType.GOOGLE,
                    authViaMicroG = false,
                    makeDefault = false
                )
            }
            authProvider.syncDefaultToPrefs()
            _accountAdded.emit(
                result.exceptionOrNull()?.let {
                    googleLoginError(it, R.string.failed_to_generate_session)
                }
            )
        }
    }

    fun buildAnonymousAuthData() {
        _authState.value = AuthState.Fetching
        viewModelScope.launch(Dispatchers.IO) {
            authProvider.exclusiveRefresh { saveAnonymousAuthData() }
        }
    }

    // Call under AuthProvider.exclusiveRefresh
    private suspend fun saveAnonymousAuthData() {
        try {
            verifyAndSaveAuth(
                authProvider.buildAnonymousAuthData().getOrThrow(),
                AccountType.ANONYMOUS
            )
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            Log.e(TAG, "Failed to generate Session", exception)
            _authState.value = AuthState.Failed(
                status = context.authFailureMessage(exception, R.string.failed_to_generate_session),
                dispenserProblem = isDispenserProblem(exception)
            )
        }
    }

    fun buildAuthData(context: Context, email: String, oauthToken: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val response = aC2DMTask.getAC2DMResponse(email, oauthToken)
                if (response.isNotEmpty()) {
                    val aasToken = response["Token"]
                    if (aasToken != null) {
                        val accountEmail = response["Email"]?.takeIf { it.isNotBlank() } ?: email
                        Preferences.putString(context, Constants.ACCOUNT_EMAIL_PLAIN, accountEmail)
                        Preferences.putString(context, Constants.ACCOUNT_AAS_PLAIN, aasToken)
                        AuroraApp.events.send(
                            AuthEvent.GoogleLogin(true, accountEmail, aasToken)
                        )
                    } else {
                        Preferences.putString(context, Constants.ACCOUNT_EMAIL_PLAIN, "")
                        Preferences.putString(context, Constants.ACCOUNT_AAS_PLAIN, "")
                        AuroraApp.events.send(AuthEvent.GoogleLogin(false, "", ""))
                    }
                } else {
                    AuroraApp.events.send(AuthEvent.GoogleLogin(false, "", ""))
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to build AuthData", exception)
                AuroraApp.events.send(
                    AuthEvent.GoogleLogin(
                        success = false,
                        email = "",
                        token = "",
                        error = googleLoginError(exception, R.string.toast_aas_token_failed)
                    )
                )
            }
        }
    }

    private fun googleLoginError(exception: Throwable, @StringRes fallback: Int): String =
        context.getString(
            when (exception) {
                is SocketTimeoutException -> R.string.google_login_timeout
                is UnknownHostException, is ConnectException -> R.string.check_connectivity
                else -> fallback
            }
        )

    fun retry() = updateAuthState()

    val canRetrySavedSession: Boolean
        get() = AccountProvider.isLoggedIn(context) && !authProvider.isSessionRepeatedlyRejected

    val canContinueOffline: Boolean
        get() {
            if (!AccountProvider.isLoggedIn(context) || authProvider.wasSessionRejected) {
                return false
            }
            val session = authProvider.authData ?: return false
            return authProvider.matchesActiveSpoof(session.device, session.locale)
        }

    private fun updateAuthState() {
        if (_authState.value != AuthState.Fetching) {
            if (authProvider.isSessionRepeatedlyRejected) {
                Log.w(TAG, "Session rejected again right after re-validation, not retrying")
                _authState.value = AuthState.Failed(context.getString(R.string.session_rejected))
            } else if (AccountProvider.isLoggedIn(context)) {
                _authState.value = AuthState.Available
                buildSavedAuthData()
            } else {
                _authState.value = AuthState.Unavailable
            }
        }
    }

    // The check, any re-mint and its save under one lock, so a worker refreshing the same
    // account meanwhile is waited for, and its fresh session found valid rather than minted again
    private fun buildSavedAuthData() = viewModelScope.launch(Dispatchers.IO) {
        authProvider.exclusiveRefresh {
            try {
                if (authProvider.isSavedAuthDataValid()) {
                    _authState.value = AuthState.Valid
                } else {
                    // Generate and validate new auth
                    when (AccountProvider.getAccountType(context)) {
                        AccountType.ANONYMOUS -> {
                            _authState.value = AuthState.Fetching
                            saveAnonymousAuthData()
                        }

                        AccountType.GOOGLE -> {
                            val email = AccountProvider.getLoginEmail(context)
                            val tokenPair = AccountProvider.getLoginToken(context)

                            if (email == null || tokenPair == null) {
                                throw Exception()
                            }

                            when (tokenPair.second) {
                                TokenType.AAS -> {
                                    _authState.value = AuthState.Fetching
                                    saveGoogleAuthData(email, tokenPair.first, TokenType.AAS)
                                }

                                TokenType.AUTH -> {
                                    _authState.value =
                                        AuthState.PendingAccountManager(email, tokenPair.first)
                                }
                            }
                        }
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to check the saved session", exception)
                _authState.value = AuthState.Failed(
                    context.authFailureMessage(exception, R.string.failed_to_generate_session)
                )
            }
        }
    }

    private suspend fun verifyAndSaveAuth(
        authData: AuthenticatedSession,
        accountType: AccountType
    ) {
        _authState.value = AuthState.Verifying
        if (authData.authToken.isNotEmpty() && authData.deviceConfigToken.isNotEmpty()) {
            authProvider.saveAuthData(authData)
            val tokenType =
                if (authData.aasToken.isNullOrBlank()) TokenType.AUTH else TokenType.AAS
            AccountProvider.login(
                context,
                authData.email,
                authData.aasToken?.ifBlank { authData.authToken } ?: authData.authToken,
                tokenType,
                accountType
            )
            // Record whether this Google session relies on microG's AccountManager so we
            // can warn the user if microG is later uninstalled.
            Preferences.putBoolean(
                context,
                Preferences.PREFERENCE_AUTH_VIA_MICROG,
                accountType == AccountType.GOOGLE &&
                    tokenType == TokenType.AUTH &&
                    PackageUtil.hasSupportedMicroGVariant(context)
            )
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
            _authState.value = AuthState.SignedIn
        } else {
            authProvider.removeFailedAccount(accountType, authData.email)
            _authState.value =
                AuthState.Failed(context.getString(R.string.failed_to_generate_session))
        }
    }
}

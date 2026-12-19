/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aurora.gplayapi.session.TokenType
import com.aurora.store.data.AccountRepository
import com.aurora.store.data.model.AccountType
import com.aurora.store.data.providers.AuthProvider
import com.aurora.store.data.providers.GoogleAccountTokenProvider
import com.aurora.store.data.room.account.Account
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class AccountsViewModel @Inject constructor(
    val authProvider: AuthProvider,
    private val accountRepository: AccountRepository,
    private val tokenProvider: GoogleAccountTokenProvider
) : ViewModel() {

    val accounts = accountRepository.accounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Emits true when the default switched (caller should restart), false on failure. */
    private val _switched = MutableSharedFlow<Boolean>()
    val switched = _switched.asSharedFlow()

    /** Post-removal navigation signal for the screen. */
    enum class RemoveResult { RESTART, LOGGED_OUT }

    private val _removeResult = MutableSharedFlow<RemoveResult>()
    val removeResult = _removeResult.asSharedFlow()

    /** Emits the outcome of an account add (true = added) so the screen can dismiss progress. */
    private val _addResult = MutableSharedFlow<Boolean>()
    val addResult = _addResult.asSharedFlow()

    /** Number of accounts that failed to refresh in the last refresh-all (0 = all succeeded). */
    private val _refreshResult = MutableSharedFlow<Int>()
    val refreshResult = _refreshResult.asSharedFlow()

    private var pendingJob: Job? = null

    /** Refreshes the session/token for every account; the default's prefs mirror is re-synced. */
    fun refreshAll() {
        pendingJob = viewModelScope.launch(Dispatchers.IO) {
            val all = accountRepository.getAll()
            val failures = all.count { authProvider.refresh(it.id, interactive = true).isFailure }
            authProvider.syncDefaultToPrefs()
            _refreshResult.emit(failures)
        }
    }

    fun cancelPending() {
        pendingJob?.cancel()
        pendingJob = null
    }

    fun setDefault(account: Account) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = authProvider.setDefaultAccount(account.id).isSuccess
            _switched.emit(ok)
        }
    }

    fun remove(account: Account) {
        viewModelScope.launch(Dispatchers.IO) {
            val wasDefault = account.isDefault
            accountRepository.removeAccount(account.id)
            // Keep the legacy login gate / refresh prefs in sync with the new DB default (or clear
            // them when nothing is left) — otherwise removing the active account doesn't log out.
            authProvider.syncDefaultToPrefs()
            when {
                accountRepository.getDefault() == null -> _removeResult.emit(
                    RemoveResult.LOGGED_OUT
                )
                wasDefault -> _removeResult.emit(RemoveResult.RESTART)
                else -> Unit
            }
        }
    }

    /** Adds an anonymous account (non-default) so it can be used without making it active. */
    fun addAnonymousAccount() {
        pendingJob = viewModelScope.launch(Dispatchers.IO) {
            val added = runCatching {
                val authData = authProvider.buildAnonymousAuthData().getOrThrow()
                // runCatching also catches a cancel: check before saving, not only at the end
                ensureActive()
                authProvider.persistAccount(
                    authData = authData,
                    accountType = AccountType.ANONYMOUS,
                    authViaMicroG = false,
                    makeDefault = false
                )
            }.isSuccess
            ensureActive()
            _addResult.emit(added)
        }
    }

    /** Google accounts present on-device (via microG) that aren't already added. */
    suspend fun discoverableEmails(): List<String> {
        val existing = accountRepository.getAll().map { it.email.lowercase() }.toSet()
        return tokenProvider.systemGoogleAccountEmails().filter { it.lowercase() !in existing }
    }

    /** Adds a device (microG) Google account by minting an AUTH token and building AuthData. */
    fun addSystemAccount(email: String) {
        pendingJob = viewModelScope.launch(Dispatchers.IO) {
            val added = runCatching {
                val token = tokenProvider.fetchAuthToken(email = email, interactive = true)
                val authData = authProvider
                    .buildGoogleAuthData(email, token, TokenType.AUTH)
                    .getOrThrow()
                ensureActive()
                authProvider.persistAccount(
                    authData = authData,
                    accountType = AccountType.GOOGLE,
                    authViaMicroG = true,
                    makeDefault = false
                )
            }.isSuccess
            ensureActive()
            _addResult.emit(added)
        }
    }
}

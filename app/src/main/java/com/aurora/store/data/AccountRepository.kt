/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data

import com.aurora.store.data.providers.LegacyAccountSettings
import com.aurora.store.data.room.account.Account
import com.aurora.store.data.room.account.AccountDao
import com.aurora.store.data.room.account.AppAccountBinding
import com.aurora.store.data.room.account.AppAccountBindingDao
import com.aurora.store.data.security.SecretCodec
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class AccountRepository @Inject constructor(
    private val accountDao: AccountDao,
    private val bindingDao: AppAccountBindingDao,
    private val secrets: SecretCodec
) {
    // The tokens and the session JSON are stored sealed (see SecretCodec) and opened on the way
    // out, so callers only ever see plain values.
    val accounts: Flow<List<Account>> =
        accountDao.accounts().map { list -> list.map { it.opened() } }
    val defaultAccount: Flow<Account?> = accountDao.observeDefault().map { it?.opened() }

    suspend fun getAll(): List<Account> = accountDao.getAll().map { it.opened() }

    suspend fun getDefault(): Account? = accountDao.getDefault()?.opened()

    suspend fun getById(id: String): Account? = accountDao.getById(id)?.opened()

    private fun Account.sealed() = copy(
        aasToken = aasToken?.let(secrets::seal),
        authToken = authToken?.let(secrets::seal),
        authDataJson = authDataJson?.let(secrets::seal)
    )

    private fun Account.opened() = copy(
        aasToken = aasToken?.let(secrets::open),
        authToken = authToken?.let(secrets::open),
        authDataJson = authDataJson?.let(secrets::open)
    )

    /**
     * Seals credentials stored in plain text; cheap once done, so it runs at every start.
     * @return false when the Keystore couldn't encrypt (the value is kept): try again later.
     */
    suspend fun sealStoredCredentials(): Boolean {
        accountDao.getAll().filter { it.hasUnsealed() }.forEach { accountDao.upsert(it.sealed()) }
        return accountDao.getAll().none { it.hasUnsealed() }
    }

    private fun Account.hasUnsealed(): Boolean = listOfNotNull(aasToken, authToken, authDataJson)
        .any { it.isNotEmpty() && !secrets.isSealed(it) }

    /**
     * Inserts/updates an account. Enforces the single-anonymous invariant. An existing row keeps
     * its default flag and position; use [setDefault] to change the default.
     */
    suspend fun upsertAccount(account: Account) {
        val normalized = if (account.isAnonymous) {
            account.copy(id = Account.ANONYMOUS_ID)
        } else {
            account
        }
        val existing = accountDao.getById(normalized.id)
        accountDao.upsert(
            (
                existing?.let { normalized.copy(isDefault = it.isDefault, addedAt = it.addedAt) }
                    ?: normalized
                ).sealed()
        )
    }

    suspend fun setDefault(id: String) = accountDao.replaceDefault(id)

    /**
     * Removes an account and its bindings. If it was the default, promotes a new default
     * (anonymous preferred, else the oldest remaining). The default promotion is atomic.
     */
    /**
     * Moves the account [legacy] describes in, unless accounts are already here, then drops
     * [legacy]: only once that account is saved.
     */
    suspend fun importLegacy(legacy: LegacyAccountSettings) {
        if (getAll().isEmpty()) legacy.read()?.let { upsertAccount(it) }
        legacy.clear()
    }

    suspend fun removeAccount(id: String) {
        bindingDao.deleteByAccountId(id)
        accountDao.deleteAndEnsureDefault(id)
    }

    /**
     * The account [packageName] was explicitly bound to, or null when it simply uses whichever
     * account is default — or no account at all, which gplayapi answers anonymously. This
     * replaced a `resolveAccountId` that fell back to the default account's id (and to
     * [Account.ANONYMOUS_ID] when there was none): a caller needs to know *whether* an app is
     * pinned to a particular account, and that fallback could not say.
     */
    suspend fun boundAccountId(packageName: String): String? =
        bindingDao.getForPackage(packageName)?.accountId

    /**
     * Records the account an app was installed with. Binding to the current default clears any
     * existing binding (default-account installs are never tagged).
     */
    suspend fun bindApp(packageName: String, accountId: String) {
        val defaultId = accountDao.getDefault()?.id
        if (accountId == defaultId) {
            bindingDao.delete(packageName)
        } else {
            bindingDao.upsert(AppAccountBinding(packageName, accountId))
        }
    }

    suspend fun unbindApp(packageName: String) = bindingDao.delete(packageName)
}

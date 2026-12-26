/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data

import com.aurora.store.data.model.AccountType
import com.aurora.store.data.providers.LegacyAccountSettings
import com.aurora.store.data.room.account.Account
import com.aurora.store.data.room.account.AccountDao
import com.aurora.store.data.room.account.AppAccountBindingDao
import com.aurora.store.data.security.SecretCipher
import com.aurora.store.data.security.SecretCodec
import com.google.common.truth.Truth.assertThat
import java.lang.reflect.Proxy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Test

class AccountRepositoryTest {

    private class FakeAccountDao : AccountDao {
        val rows = mutableMapOf<String, Account>()

        var failWrites = false

        override suspend fun upsert(account: Account) {
            if (failWrites) error("disk full")
            rows[account.id] = account
        }

        override fun accounts(): Flow<List<Account>> = emptyFlow()
        override suspend fun getAll(): List<Account> = rows.values.sortedBy { it.addedAt }
        override suspend fun getById(id: String): Account? = rows[id]
        override suspend fun getDefault(): Account? = rows.values.firstOrNull { it.isDefault }
        override fun observeDefault(): Flow<Account?> = emptyFlow()
        override suspend fun countByType(type: AccountType): Int =
            rows.values.count { it.type == type }

        override suspend fun delete(id: String) {
            rows.remove(id)
        }

        override suspend fun setDefaultOnly(id: String) {
            rows.replaceAll { key, account -> account.copy(isDefault = key == id) }
        }
    }

    private class FakeLegacySettings(private var account: Account?) : LegacyAccountSettings {
        var cleared = false

        override fun read(): Account? = account

        override fun clear() {
            account = null
            cleared = true
        }
    }

    private val dao = FakeAccountDao()
    private val bindings = Proxy.newProxyInstance(
        javaClass.classLoader,
        arrayOf(AppAccountBindingDao::class.java)
    ) { _, _, _ -> error("bindings are not used here") } as AppAccountBindingDao
    private val codec = SecretCodec(
        object : SecretCipher {
            override fun encrypt(plain: String) = plain.reversed()
            override fun decrypt(encoded: String) = encoded.reversed()
        }
    )
    private val repository = AccountRepository(dao, bindings, codec)

    private fun google(email: String, isDefault: Boolean = false, addedAt: Long = 1L) = Account(
        id = Account.idFor(AccountType.GOOGLE, email),
        type = AccountType.GOOGLE,
        email = email,
        isDefault = isDefault,
        addedAt = addedAt
    )

    @Test
    fun reAddingTheDefaultAccountKeepsItDefault() = runBlocking {
        dao.upsert(google("a@example.com", isDefault = true, addedAt = 10L))

        repository.upsertAccount(google("a@example.com", isDefault = false, addedAt = 99L))

        val stored = dao.getById("a@example.com")!!
        assertThat(stored.isDefault).isTrue()
        assertThat(stored.addedAt).isEqualTo(10L)
    }

    @Test
    fun refreshingANonDefaultAccountKeepsItNonDefault() = runBlocking {
        dao.upsert(google("a@example.com", isDefault = true))
        dao.upsert(google("b@example.com", isDefault = false, addedAt = 5L))

        repository.upsertAccount(google("b@example.com", addedAt = 99L))

        assertThat(dao.getById("b@example.com")!!.isDefault).isFalse()
        assertThat(dao.getById("b@example.com")!!.addedAt).isEqualTo(5L)
        assertThat(dao.getDefault()!!.email).isEqualTo("a@example.com")
    }

    @Test
    fun aNewAccountIsStoredAsGiven() = runBlocking {
        repository.upsertAccount(google("new@example.com", addedAt = 7L))

        assertThat(
            dao.getById("new@example.com")
        ).isEqualTo(google("new@example.com", addedAt = 7L))
    }

    private fun withTokens(email: String) = google(email).copy(
        aasToken = "aas-secret",
        authToken = "auth-secret",
        authDataJson = "{\"token\":\"json-secret\"}"
    )

    @Test
    fun tokensAreStoredSealedAndReadBackPlain() = runBlocking {
        repository.upsertAccount(withTokens("a@example.com"))

        val raw = dao.getById("a@example.com")!!
        assertThat(raw.aasToken).isNotEqualTo("aas-secret")
        assertThat(raw.authToken).isNotEqualTo("auth-secret")
        assertThat(raw.authDataJson).doesNotContain("json-secret")

        val read = repository.getById("a@example.com")!!
        assertThat(read.aasToken).isEqualTo("aas-secret")
        assertThat(read.authToken).isEqualTo("auth-secret")
        assertThat(read.authDataJson).isEqualTo("{\"token\":\"json-secret\"}")
    }

    @Test
    fun legacyPlaintextRowsAreReadableAndGetSealed() = runBlocking {
        dao.upsert(withTokens("a@example.com").copy(isDefault = true))

        assertThat(repository.getDefault()!!.aasToken).isEqualTo("aas-secret")

        repository.sealStoredCredentials()

        val raw = dao.getById("a@example.com")!!
        assertThat(raw.aasToken).isNotEqualTo("aas-secret")
        assertThat(raw.isDefault).isTrue()
        assertThat(repository.getById("a@example.com")!!.aasToken).isEqualTo("aas-secret")
    }

    @Test
    fun anAccountWithoutTokensStaysWithoutTokens() = runBlocking {
        repository.upsertAccount(google("a@example.com"))

        val read = repository.getById("a@example.com")!!
        assertThat(read.aasToken).isNull()
        assertThat(read.authToken).isNull()
    }

    @Test
    fun sealingReportsDoneWhenEverythingIsSealed() = runBlocking {
        dao.upsert(withTokens("a@example.com"))

        assertThat(repository.sealStoredCredentials()).isTrue()
        assertThat(repository.sealStoredCredentials()).isTrue()
    }

    @Test
    fun sealingReportsNotDoneWhenTheKeystoreCannotEncrypt() = runBlocking {
        val broken = AccountRepository(
            dao,
            bindings,
            SecretCodec(
                object : SecretCipher {
                    override fun encrypt(plain: String): String? = null
                    override fun decrypt(encoded: String): String? = null
                }
            )
        )
        dao.upsert(withTokens("a@example.com"))

        assertThat(broken.sealStoredCredentials()).isFalse()
        assertThat(dao.getById("a@example.com")!!.aasToken).isEqualTo("aas-secret")
    }

    @Test
    fun anAccountOlderVersionsKeptInSettingsMovesIntoTheDatabase() = runBlocking {
        val legacy = FakeLegacySettings(google("old@example.com", isDefault = true))

        repository.importLegacy(legacy)

        assertThat(repository.getDefault()?.email).isEqualTo("old@example.com")
        assertThat(legacy.cleared).isTrue()
    }

    @Test
    fun theSettingsCopyIsDroppedWhenTheDatabaseAlreadyHasTheAccounts() = runBlocking {
        dao.upsert(google("current@example.com", isDefault = true))
        val legacy = FakeLegacySettings(google("stale@example.com", isDefault = true))

        repository.importLegacy(legacy)

        assertThat(dao.getAll().map { it.email }).containsExactly("current@example.com")
        assertThat(legacy.cleared).isTrue()
    }

    @Test
    fun theSettingsCopyStaysUntilTheAccountIsSaved() = runBlocking {
        dao.failWrites = true
        val legacy = FakeLegacySettings(google("old@example.com", isDefault = true))

        runCatching { repository.importLegacy(legacy) }

        assertThat(legacy.cleared).isFalse()
    }
}

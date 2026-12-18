/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data

import com.aurora.store.data.model.AccountType
import com.aurora.store.data.room.account.Account
import com.aurora.store.data.room.account.AccountDao
import com.aurora.store.data.room.account.AppAccountBindingDao
import com.google.common.truth.Truth.assertThat
import java.lang.reflect.Proxy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Test

class AccountRepositoryTest {

    private class FakeAccountDao : AccountDao {
        val rows = mutableMapOf<String, Account>()

        override suspend fun upsert(account: Account) {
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

    private val dao = FakeAccountDao()
    private val bindings = Proxy.newProxyInstance(
        javaClass.classLoader,
        arrayOf(AppAccountBindingDao::class.java)
    ) { _, _, _ -> error("bindings are not used here") } as AppAccountBindingDao
    private val repository = AccountRepository(dao, bindings)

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
}

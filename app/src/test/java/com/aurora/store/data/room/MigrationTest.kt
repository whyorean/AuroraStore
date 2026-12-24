/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.room

import androidx.sqlite.db.SupportSQLiteDatabase
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import java.io.File
import java.lang.reflect.Proxy
import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertThrows
import org.junit.Test

class MigrationTest {

    private val schemas = File("schemas/com.aurora.store.data.room.AuroraDatabase")
    private val versions = schemas.listFiles().orEmpty()
        .mapNotNull { it.nameWithoutExtension.toIntOrNull() }
        .sorted()

    @Test
    fun theMigrationsStepThroughEveryVersionToTheLatestSchema() {
        val steps = MigrationHelper.ALL_MIGRATIONS.map { it.startVersion to it.endVersion }

        assertThat(steps).isEqualTo((1 until versions.last()).map { it to it + 1 })
    }

    @Test
    fun eachMigrationLeavesTheNextSchema() {
        versions.zipWithNext().forEach { (from, to) ->
            withDatabase(from) { connection, db ->
                migration(from).migrate(db)
                assertTablesMatch(connection, to, "after $from -> $to")
            }
        }
    }

    @Test
    fun theWholeChainLeavesTheLatestSchema() {
        withDatabase(versions.first()) { connection, db ->
            MigrationHelper.ALL_MIGRATIONS
                .filter { it.startVersion >= versions.first() }
                .forEach { it.migrate(db) }
            assertTablesMatch(connection, versions.last(), "after the whole chain")
        }
    }

    @Test
    fun aFailedStatementFailsTheMigration() {
        // 17 -> 18 adds a column, which fails on a schema that has it; later migrations that
        // rebuild a table can run twice without failing.
        withDatabase(18) { _, db ->
            assertThrows(StatementFailed::class.java) {
                migration(17).migrate(db)
            }
        }
    }

    @Test
    fun downloadsKeepTheirRowsWhenKeyedByVersion() {
        withDatabase(18) { connection, db ->
            db.execSQL(insertDownload(versionCode = 7))
            migration(18).migrate(db)

            connection.createStatement().use { statement ->
                statement.executeQuery(
                    "SELECT packageName, versionCode, versionName, downloadStatus FROM download"
                ).use { rows ->
                    assertThat(rows.next()).isTrue()
                    assertThat(rows.getString(1)).isEqualTo("com.example")
                    assertThat(rows.getLong(2)).isEqualTo(7)
                    assertThat(rows.getString(3)).isEmpty()
                    assertThat(rows.getString(4)).isEqualTo("COMPLETED")
                    assertThat(rows.next()).isFalse()
                }
            }

            db.execSQL(insertDownload(versionCode = 8))
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT COUNT(*) FROM download").use { rows ->
                    rows.next()
                    assertThat(rows.getInt(1)).isEqualTo(2)
                }
            }
        }
    }

    @Test
    fun downloadsHaveNoOlderVersionApprovedAfterTheMigration() {
        withDatabase(19) { connection, db ->
            db.execSQL(insertDownload(versionCode = 7))
            migration(19).migrate(db)

            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT olderVersionApproved FROM download").use { rows ->
                    assertThat(rows.next()).isTrue()
                    assertThat(rows.getInt(1)).isEqualTo(0)
                }
            }
        }
    }

    private fun insertDownload(versionCode: Long) =
        "INSERT INTO download (packageName, versionCode, offerType, isInstalled, " +
            "displayName, iconURL, size, id, downloadStatus, progress, speed, timeRemaining, " +
            "totalFiles, downloadedFiles, fileList, sharedLibs, targetSdk, downloadedAt, " +
            "requiresGMS) VALUES ('com.example', $versionCode, 1, 0, 'Example', '', 10, 0, " +
            "'COMPLETED', 100, 0, 0, 1, 1, '[]', '[]', 34, 5, 0)"

    private fun migration(from: Int) = MigrationHelper.ALL_MIGRATIONS.single {
        it.startVersion == from
    }

    private fun schema(version: Int): JsonObject = Json.parseToJsonElement(
        File(schemas, "$version.json").readText()
    ).jsonObject.getValue("database").jsonObject

    private fun entities(version: Int) = schema(version).getValue("entities").jsonArray.map {
        it.jsonObject
    }

    private fun withDatabase(version: Int, block: (Connection, SupportSQLiteDatabase) -> Unit) {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { connection ->
            entities(version).forEach { entity ->
                val table = entity.getValue("tableName").jsonPrimitive.content
                val statements = listOf(entity.getValue("createSql").jsonPrimitive.content) +
                    entity["indices"]?.jsonArray.orEmpty().map {
                        it.jsonObject.getValue("createSql").jsonPrimitive.content
                    }
                statements.forEach { sql ->
                    connection.createStatement().use {
                        it.execute(sql.replace("\${TABLE_NAME}", table))
                    }
                }
            }
            block(connection, jdbcDatabase(connection))
        }
    }

    private data class Column(val name: String, val type: String, val notNull: Boolean)

    private fun assertTablesMatch(connection: Connection, version: Int, step: String) {
        val expected = entities(version).associate { entity ->
            entity.getValue("tableName").jsonPrimitive.content to entity
        }
        val tables = connection.createStatement().use { statement ->
            statement.executeQuery(
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'"
            ).use { rows ->
                generateSequence { if (rows.next()) rows.getString(1) else null }.toSet()
            }
        }
        assertWithMessage("tables $step").that(tables).containsExactlyElementsIn(expected.keys)

        expected.forEach { (table, entity) ->
            val columns = mutableSetOf<Column>()
            val primaryKey = sortedMapOf<Int, String>()
            connection.createStatement().use { statement ->
                statement.executeQuery("PRAGMA table_info(`$table`)").use { rows ->
                    while (rows.next()) {
                        val name = rows.getString("name")
                        columns += Column(name, rows.getString("type"), rows.getInt("notnull") == 1)
                        rows.getInt("pk").takeIf { it > 0 }?.let { primaryKey[it] = name }
                    }
                }
            }
            val wanted = entity.getValue("fields").jsonArray.map { it.jsonObject }.map {
                Column(
                    it.getValue("columnName").jsonPrimitive.content,
                    it.getValue("affinity").jsonPrimitive.content,
                    it["notNull"]?.jsonPrimitive?.boolean ?: false
                )
            }
            assertWithMessage(
                "columns of $table $step"
            ).that(columns).containsExactlyElementsIn(wanted)
            assertWithMessage(
                "primary key of $table $step"
            ).that(primaryKey.values.toList()).isEqualTo(
                entity.getValue("primaryKey").jsonObject.getValue("columnNames").jsonArray.map {
                    it.jsonPrimitive.content
                }
            )
        }
    }

    /** What SQLite refused: unchecked, so the proxy below can throw it as it is. */
    private class StatementFailed(cause: SQLException) : RuntimeException(cause)

    private fun jdbcDatabase(connection: Connection): SupportSQLiteDatabase {
        val successful = ArrayDeque<Boolean>()
        var failed = false
        return Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            when (method.name) {
                "beginTransaction" -> {
                    if (successful.isEmpty()) {
                        connection.autoCommit = false
                        failed = false
                    }
                    successful.addLast(false)
                    null
                }

                "setTransactionSuccessful" -> {
                    successful[successful.lastIndex] = true
                    null
                }

                "endTransaction" -> {
                    if (!successful.removeLast()) failed = true
                    if (successful.isEmpty()) {
                        if (failed) connection.rollback() else connection.commit()
                        connection.autoCommit = true
                    }
                    null
                }

                "execSQL" -> {
                    try {
                        connection.createStatement().use { it.execute(args!![0] as String) }
                    } catch (exception: SQLException) {
                        throw StatementFailed(exception)
                    }
                    null
                }

                "inTransaction" -> successful.isNotEmpty()
                else -> throw UnsupportedOperationException(method.name)
            }
        } as SupportSQLiteDatabase
    }
}

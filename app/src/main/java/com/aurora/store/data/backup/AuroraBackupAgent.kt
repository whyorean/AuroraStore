/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.backup

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.os.ParcelFileDescriptor
import android.util.Log
import com.aurora.store.data.providers.LegacyAccountPrefs
import com.aurora.store.data.room.RoomModule

private const val TAG = "AuroraBackupAgent"

/**
 * Signs out after a restore: a restored session belongs to the install it was issued to, and
 * refreshing it on the new one can leave microG asking for consent in a loop.
 */
class AuroraBackupAgent : BackupAgent() {

    // Never called: the manifest sets fullBackupOnly
    override fun onBackup(
        oldState: ParcelFileDescriptor?,
        data: BackupDataOutput?,
        newState: ParcelFileDescriptor?
    ) = Unit

    override fun onRestore(
        data: BackupDataInput?,
        appVersionCode: Int,
        newState: ParcelFileDescriptor?
    ) = Unit

    override fun onRestoreFinished() {
        // Synchronous: this process is usually killed right after the restore finishes
        LegacyAccountPrefs(this, synchronous = true).clear()

        val database = getDatabasePath(RoomModule.DATABASE)
        if (!database.exists()) return
        try {
            SQLiteDatabase.openDatabase(database.path, null, SQLiteDatabase.OPEN_READWRITE).use {
                it.delete("app_account_binding", null, null)
                it.delete("account", null, null)
            }
        } catch (exception: SQLiteException) {
            Log.w(TAG, "Couldn't clear restored accounts", exception)
        }
    }
}

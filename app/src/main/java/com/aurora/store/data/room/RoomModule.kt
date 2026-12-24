/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.room

import android.content.Context
import androidx.room.Room
import com.aurora.store.data.room.account.AccountConverter
import com.aurora.store.data.room.account.AccountDao
import com.aurora.store.data.room.account.AppAccountBindingDao
import com.aurora.store.data.room.download.DownloadConverter
import com.aurora.store.data.room.download.DownloadDao
import com.aurora.store.data.room.favourite.FavouriteDao
import com.aurora.store.data.room.notification.NotificationDao
import com.aurora.store.data.room.review.ReviewDao
import com.aurora.store.data.room.update.IgnoredUpdateDao
import com.aurora.store.data.room.update.UpdateDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RoomModule {

    const val DATABASE = "aurora_database"

    @Singleton
    @Provides
    fun providesRoomInstance(
        @ApplicationContext context: Context,
        downloadConverter: DownloadConverter,
        accountConverter: AccountConverter
    ): AuroraDatabase = Room.databaseBuilder(context, AuroraDatabase::class.java, DATABASE)
        .addMigrations(*MigrationHelper.ALL_MIGRATIONS)
        // An older build installed over a newer one (a backup restore, a switch from nightly)
        // can't read the newer schema: start empty rather than crash on every launch
        .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
        .addTypeConverter(downloadConverter)
        .addTypeConverter(accountConverter)
        .build()

    @Provides
    fun providesDownloadDao(auroraDatabase: AuroraDatabase): DownloadDao =
        auroraDatabase.downloadDao()

    @Provides
    fun providesFavouriteDao(auroraDatabase: AuroraDatabase): FavouriteDao =
        auroraDatabase.favouriteDao()

    @Provides
    fun providesUpdateDao(auroraDatabase: AuroraDatabase): UpdateDao = auroraDatabase.updateDao()

    @Provides
    fun providesIgnoredUpdateDao(auroraDatabase: AuroraDatabase): IgnoredUpdateDao =
        auroraDatabase.ignoredUpdateDao()

    @Provides
    fun providesReviewDao(auroraDatabase: AuroraDatabase): ReviewDao = auroraDatabase.reviewDao()

    @Provides
    fun providesAccountDao(auroraDatabase: AuroraDatabase): AccountDao = auroraDatabase.accountDao()

    @Provides
    fun providesAppAccountBindingDao(auroraDatabase: AuroraDatabase): AppAccountBindingDao =
        auroraDatabase.appAccountBindingDao()

    @Provides
    fun providesNotificationDao(auroraDatabase: AuroraDatabase): NotificationDao =
        auroraDatabase.notificationDao()
}

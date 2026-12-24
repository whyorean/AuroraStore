#
# SPDX-FileCopyrightText: 2021-2025 Rahul Kumar Patel <whyorean@gmail.com>
# SPDX-FileCopyrightText: 2023-2025 The Calyx Institute
# SPDX-License-Identifier: GPL-3.0-or-later
#

-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Favourites are exported to and imported from a JSON file, whose field
# names must not change between versions.
-keep class com.aurora.store.data.room.favourite.ImportExport { *; }
-keep class com.aurora.store.data.room.favourite.Favourite { *; }

# Parcels are read back by class name, and some outlive the process or the
# version that wrote them (notification PendingIntents, saved state), so the
# app's Parcelable class names stay as they are.
-keepnames class com.aurora.store.** implements android.os.Parcelable

# GPlay API: protobuf-lite messages and the models built from them.
-keep public class com.aurora.gplayapi.** { *; }

# Huawei flavour: AppGallery core service.
-keep class com.huawei.** { *; }
-dontwarn com.huawei.**
-keep class com.hihonor.** { *; }
-dontwarn com.hihonor.**

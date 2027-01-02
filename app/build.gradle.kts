/*
 * SPDX-FileCopyrightText: 2021-2025 Rahul Kumar Patel <whyorean@gmail.com>
 * SPDX-FileCopyrightText: 2022-2025 The Calyx Institute
 * SPDX-FileCopyrightText: 2023 grrfe <grrfe@420blaze.it>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.variant.BuiltArtifactsLoader
import groovy.json.JsonGenerator
import groovy.json.JsonOutput
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.HexFormat
import java.util.Locale
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.jetbrains.kotlin.compose)
    alias(libs.plugins.jetbrains.kotlin.parcelize)
    alias(libs.plugins.jetbrains.kotlin.serialization)
    alias(libs.plugins.google.ksp)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.hilt.android.plugin)
}

val lastCommitHash = providers.exec {
    commandLine("git", "rev-parse", "--short", "HEAD")
}.standardOutput.asText.map { it.trim() }

val lastCommitTimestamp = providers.exec {
    commandLine("git", "log", "-1", "--format=%ct")
}.standardOutput.asText.map { it.trim() }

// signing.properties (git-ignored) at the repository root; without it release and nightly
// APKs are unsigned. STORE_PASSWORD falls back to KEY_PASSWORD: older files lack it.
val signingProperties: File = rootProject.file("signing.properties")

fun buildsReleaseApk(task: String): Boolean {
    val name = task.substringAfterLast(':').lowercase()
    return "release" in name || "nightly" in name || name in setOf("assemble", "build", "bundle")
}

val injectedSigning = gradle.startParameter.projectProperties
    .containsKey("android.injected.signing.store.file")

if (!signingProperties.exists() &&
    !injectedSigning &&
    gradle.startParameter.taskNames.any(::buildsReleaseApk)
) {
    logger.warn("No ${signingProperties.path}: release and nightly APKs will be unsigned.")
}

val releaseDistRequested = gradle.startParameter.taskNames
    .any { it.substringAfterLast(':') == "releaseDist" }

if (!signingProperties.exists() && !injectedSigning && releaseDistRequested) {
    throw GradleException(
        "releaseDist needs ${signingProperties.path}: it would publish unsigned APKs."
    )
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

kotlin {
    compilerOptions {
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi",
            "coil3.annotation.ExperimentalCoilApi",
            "kotlin.uuid.ExperimentalUuidApi"
        )
    }
}

configure<ApplicationExtension> {
    namespace = "com.aurora.store"
    compileSdk {
        version = release(37) {
            minorApiLevel = 0
        }
    }

    defaultConfig {
        applicationId = "com.aurora.store"
        minSdk {
            version = release(23)
        }
        targetSdk {
            version = release(37)
        }

        versionCode = 500
        versionName = "5.0.0"

        testInstrumentationRunner = "com.aurora.store.HiltInstrumentationTestRunner"
        testInstrumentationRunnerArguments["disableAnalytics"] = "true"

        buildConfigField("long", "BUILD_TIMESTAMP", "${lastCommitTimestamp.get()}L")
        buildConfigField(
            "com.aurora.gplayapi.web.PlayFormFactor",
            "PLAY_FORM_FACTOR",
            "com.aurora.gplayapi.web.PlayFormFactor.PHONE"
        )
        buildConfigField("String", "MAIN_ACTIVITY", "\"com.aurora.store.ComposeActivity\"")

        missingDimensionStrategy("device", "vanilla")
    }

    signingConfigs {
        if (signingProperties.exists()) {
            create("release") {
                val properties = Properties().apply {
                    signingProperties.inputStream().use { load(it) }
                }

                fun required(key: String): String = properties.getProperty(key)
                    ?: throw GradleException("${signingProperties.path} has no $key")

                keyAlias = required("KEY_ALIAS")
                keyPassword = required("KEY_PASSWORD")
                storeFile = file(required("STORE_FILE"))
                storePassword = properties.getProperty("STORE_PASSWORD") ?: keyPassword
            }
        }
        create("aosp") {
            // Generated from the AOSP test key:
            // https://android.googlesource.com/platform/build/+/refs/tags/android-11.0.0_r29/target/product/security/testkey.pk8
            keyAlias = "testkey"
            keyPassword = "testkey"
            storeFile = file("testkey.jks")
            storePassword = "testkey"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (signingProperties.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }

        register("nightly") {
            initWith(getByName("release"))
            applicationIdSuffix = ".nightly"
            versionNameSuffix = "-${lastCommitHash.get()}"
        }

        debug {
            applicationIdSuffix = ".debug"
            signingConfig = signingConfigs.getByName("aosp")
        }
    }

    flavorDimensions += "device"

    productFlavors {
        create("vanilla") {
            isDefault = true
            dimension = "device"
            buildConfigField("Boolean", "SHOW_ANONYMOUS_LOGIN", "true")
        }

        create("huawei") {
            dimension = "device"
            versionNameSuffix = "-hw"
            buildConfigField("Boolean", "SHOW_ANONYMOUS_LOGIN", "false")
        }

        // This flavor is only for preloaded devices / users who push the app to system
        create("preload") {
            dimension = "device"
            versionNameSuffix = "-preload"
            buildConfigField("Boolean", "SHOW_ANONYMOUS_LOGIN", "true")
        }

        create("tv") {
            dimension = "device"
            applicationId = "com.aurora.store.tv"
            versionNameSuffix = "-tv"
            buildConfigField("Boolean", "SHOW_ANONYMOUS_LOGIN", "true")
            buildConfigField(
                "com.aurora.gplayapi.web.PlayFormFactor",
                "PLAY_FORM_FACTOR",
                "com.aurora.gplayapi.web.PlayFormFactor.TV"
            )
            buildConfigField("String", "MAIN_ACTIVITY", "\"com.aurora.store.tv.MainActivity\"")
        }
    }

    sourceSets {
        getByName("tv") {
            kotlin.directories += "src/vanilla/java"
        }
    }

    packaging {
        jniLibs {
            // Already stripped upstream; listed so AGP stops warning that it can't strip it
            keepDebugSymbols += "**/libandroidx.graphics.path.so"
        }
    }

    buildFeatures {
        buildConfig = true
        aidl = true
        compose = true
    }

    lint {
        lintConfig = file("lint.xml")
    }

    testOptions {
        // Let code under test log through android.util.Log instead of throwing "not mocked"
        unitTests.isReturnDefaultValues = true
    }

    androidResources {
        generateLocaleConfig = true
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

val appExtension = the<ApplicationExtension>()

if (releaseDistRequested) {
    val versionName = appExtension.defaultConfig.versionName
    val headTags = providers.exec { commandLine("git", "tag", "--points-at", "HEAD") }
        .standardOutput.asText.get().lines()
    if (versionName !in headTags) {
        throw GradleException(
            "releaseDist builds $versionName, but HEAD isn't tagged $versionName. " +
                "Tag the release commit first."
        )
    }
    val changes = providers.exec {
        commandLine("git", "status", "--porcelain", "--untracked-files=no")
    }.standardOutput.asText.get()
    if (changes.isNotBlank()) {
        throw GradleException("releaseDist needs a clean checkout: tracked files have changes.")
    }
}

val releaseDist = tasks.register<ReleaseDistTask>("releaseDist") {
    group = "distribution"
    description = "Builds every release APK under its published name, with feeds and SHA256SUMS."
    outputDirectory.set(layout.buildDirectory.dir("dist/${appExtension.defaultConfig.versionName}"))
}

// File names must match the feed URLs in Constants.kt
val releaseFeeds = mapOf(
    "vanilla" to "release_feed.json",
    "preload" to "preload_release_feed.json",
    "tv" to "tv_release_feed.json"
)

androidComponents {
    beforeVariants(selector().all()) { variant ->
        val flavour = variant.flavorName
        if ((flavour == "huawei" || flavour == "preload" || flavour == "tv") &&
            variant.buildType == "nightly"
        ) {
            variant.enable = false
        }
    }

    onVariants(selector().withBuildType("release")) { variant ->
        val flavor = variant.flavorName.orEmpty()
        val suffix = appExtension.productFlavors.getByName(flavor).versionNameSuffix.orEmpty()
        val output = variant.outputs.single()
        val changelogs = rootProject.layout.projectDirectory
            .dir("fastlane/metadata/android/en-US/changelogs")

        val apkTask = tasks.register<ReleaseApkTask>(
            "releaseDist${variant.name.replaceFirstChar(Char::uppercase)}"
        ) {
            apkFolder.set(variant.artifacts.get(SingleArtifact.APK))
            builtArtifactsLoader.set(variant.artifacts.getBuiltArtifactsLoader())
            apkName.set("AuroraStore$suffix-${appExtension.defaultConfig.versionName}.apk")
            feedName.set(releaseFeeds[flavor])
            versionName.set(output.versionName)
            versionCode.set(output.versionCode)
            packageName.set(variant.applicationId)
            commitHash.set(lastCommitHash)
            commitTimestamp.set(lastCommitTimestamp.map(String::toLong))
            changelog.set(output.versionCode.map { changelogs.file("$it.txt") })
            outputDirectory.set(
                layout.buildDirectory.dir("intermediates/releaseDist/${variant.name}")
            )
        }
        releaseDist.configure { parts.from(apkTask.flatMap { it.outputDirectory }) }
    }
}

abstract class ReleaseApkTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val apkFolder: DirectoryProperty

    @get:Internal
    abstract val builtArtifactsLoader: Property<BuiltArtifactsLoader>

    @get:Input
    abstract val apkName: Property<String>

    @get:Input
    @get:Optional
    abstract val feedName: Property<String>

    @get:Input
    abstract val versionName: Property<String>

    @get:Input
    abstract val versionCode: Property<Int>

    @get:Input
    abstract val packageName: Property<String>

    @get:Input
    abstract val commitHash: Property<String>

    @get:Input
    abstract val commitTimestamp: Property<Long>

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val changelog: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun run() {
        val builtApk = builtArtifactsLoader.get().load(apkFolder.get())?.elements?.singleOrNull()
            ?: throw GradleException("Expected exactly one APK in ${apkFolder.get()}")

        val changelogFile = changelog.get().asFile
        val changes = changelogFile.readText().trim()
        if (changes.isEmpty()) throw GradleException("$changelogFile is empty")

        val output = outputDirectory.get().asFile
        output.deleteRecursively()
        output.mkdirs()
        val apk = File(builtApk.outputFile).copyTo(output.resolve(apkName.get()))

        val feedFile = feedName.orNull ?: return
        val bytes = apk.readBytes()
        val hex = HexFormat.of()
        val updatedOn = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
            .withZone(ZoneOffset.UTC)
            .format(Instant.ofEpochSecond(commitTimestamp.get()))
        val feed = linkedMapOf(
            "version_name" to versionName.get(),
            "version_code" to versionCode.get().toString(),
            "package_name" to packageName.get(),
            "download_url" to "https://www.auroraoss.com/downloads/AuroraStore/Release/${apk.name}",
            "icon_url" to "https://auroraoss.com/downloads/Assets/Icons/${packageName.get()}.png",
            "changelog" to changes,
            "size" to bytes.size.toString(),
            "sha1" to hex.formatHex(MessageDigest.getInstance("SHA-1").digest(bytes)),
            "sha256" to hex.formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)),
            "last_commit" to commitHash.get(),
            "updated_on" to updatedOn,
            "timestamp" to commitTimestamp.get().toString()
        )
        val json = JsonGenerator.Options().disableUnicodeEscaping().build().toJson(feed)
        output.resolve(feedFile).writeText(JsonOutput.prettyPrint(json, true) + "\n")
    }
}

@UntrackedTask(because = "Its folder is uploaded as is, so it must hold only this run's files")
abstract class ReleaseDistTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val parts: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun run() {
        val output = outputDirectory.get().asFile
        output.deleteRecursively()
        output.mkdirs()
        parts.asFileTree.forEach { it.copyTo(output.resolve(it.name)) }

        val hex = HexFormat.of()
        val sums = output.listFiles { file -> file.extension == "apk" }.orEmpty()
            .sortedBy { it.name }
            .joinToString("") { apk ->
                val sha256 = MessageDigest.getInstance("SHA-256").digest(apk.readBytes())
                "${hex.formatHex(sha256)}  ${apk.name}\n"
            }
        output.resolve("SHA256SUMS").writeText(sums)
    }
}

tasks.withType<Test>().configureEach {
    providers.gradleProperty("frosted.apk").orNull?.let { systemProperty("frosted.apk", it) }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

ktlint {
    android = true
    verbose = true
}

dependencies {

    // Google's Goodies
    implementation(libs.google.android.material)
    implementation(libs.google.protobuf.javalite)

    // AndroidX
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.navigation3)
    implementation(libs.androidx.preference.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.paging.runtime)

    implementation(libs.androidx.adaptive.core)
    implementation(libs.androidx.adaptive.navigation)
    implementation(libs.androidx.adaptive.layout)
    implementation(libs.androidx.paging.compose)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))

    implementation(libs.androidx.material3)
    implementation(libs.androidx.compose.runtime.livedata)
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

    // Coil
    implementation(libs.coil.kt)
    implementation(libs.coil.compose)
    implementation(libs.coil.network)

    // HTTP Clients
    implementation(libs.squareup.okhttp)

    // Lib-SU
    implementation(libs.github.topjohnwu.libsu)

    // GPlayApi
    implementation(libs.auroraoss.gplayapi)

    // Shizuku
    implementation(libs.rikka.shizuku.api)
    implementation(libs.rikka.shizuku.provider)
    implementation(libs.iamr0s.dhizuku.api)
    implementation(libs.lsposed.hiddenapibypass)

    // Test
    testImplementation(libs.junit)
    testImplementation(libs.androidx.junit)
    testImplementation(libs.google.truth)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.sqlite.jdbc)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.google.truth)
    androidTestImplementation(libs.androidx.espresso.core)

    // Hilt
    ksp(libs.hilt.android.compiler)
    ksp(libs.hilt.androidx.compiler)
    implementation(libs.androidx.hilt.viewmodel)
    implementation(libs.hilt.android.core)
    implementation(libs.hilt.androidx.work)

    kspAndroidTest(libs.hilt.android.compiler)
    androidTestImplementation(libs.hilt.android.testing)

    // Room
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.paging)

    implementation(libs.process.phoenix)

    "huaweiImplementation"(libs.huawei.hms.coreservice)
    "tvImplementation"(libs.androidx.tv.material)
    "tvImplementation"(libs.zxing.core)

    // LeakCanary
    debugImplementation(libs.squareup.leakcanary.android)
}

# Aurora Store – Compat Fork

A fork of [Aurora Store](https://gitlab.com/AuroraOSS/AuroraStore) 4.8.5 that **only shows apps your device can actually run** — filtered by your device's **Android version** and **CPU architecture**.

## 📥 Download

**This fork (prebuilt APK):**

> https://github.com/Yitz890/AuroraStore/releases/download/First_Release/AuroraStore-Compat-4.8.5-release.apk

**Original (stock) Aurora Store:**

- Source: https://gitlab.com/AuroraOSS/AuroraStore
- APK releases: https://gitlab.com/AuroraOSS/AuroraStore/-/releases
- F-Droid: https://f-droid.org/packages/com.aurora.store/

> **Note:** both apps share the package id `com.aurora.store` — uninstall the stock app before installing this fork (or vice versa).

## 🔀 How this fork is different

Every Aurora Store fork keeps the same catalog behavior: it lists **everything Google Play knows about**, and apps your device can't run still appear in search results, charts, and category pages — you only find out they don't work when the install fails.

**This fork is the only one that changes what the store shows.** It hides incompatible apps before you ever see them:

| | Stock Aurora Store & other forks | This fork |
|---|---|---|
| Search results | Includes apps that need a newer Android or a different CPU | Hidden |
| Home / For You streams | Includes incompatible apps | Hidden |
| Apps / Games top charts | Includes incompatible apps | Hidden |
| Category & "more" streams | Includes incompatible apps | Hidden |
| App details "related" streams | Includes incompatible apps | Hidden |
| Developer pages | Includes incompatible apps | Hidden |
| Updates tab | Offers updates you may not be able to install | Skipped |
| Setting to turn it off | — | ✅ `Settings → UI → Only show compatible apps` (on by default) |

### How it decides

1. **Android version** — Google Play ships every app's "requires Android" text (`"9"`, `"6.0"`, `"4.0.3"`). The fork parses it to an API level and compares it against your device's `Build.VERSION.SDK_INT`. Every Android release is mapped, from 1.0 up — including edge cases like **4.4W** (Wear), **12L**, and localized digit scripts.
2. **CPU architecture** — when Play exposes an app's per-ABI split APKs (`config.arm64_v8a`, `config.armeabi_v7a`, `config.x86`, `config.x86_64`, …), the fork checks them against your device's `Build.SUPPORTED_ABIS`. The comparison is compatibility-aware, not naive:
   - a device that still executes 32-bit ARM code runs **armeabi-v7a / armeabi** apps,
   - an **arm64-only** device (32-bit support dropped, e.g. Pixel 7 and later) hides them,
   - legacy **armeabi (ARMv5)**, **mips**, **mips64** and **riscv64** are all handled.

> One honest limitation: Google Play doesn't declare an app's ABI requirement in its catalog metadata (it decides per-device at delivery time). Where Play doesn't send split data the app stays listed — but Play's own delivery layer still refuses to install anything your device can't run, exactly like stock Aurora.

Everything else works exactly like upstream: anonymous Google accounts, app downloads straight from Google Play's servers, updates, dispensers, Shizuku/Session installer support — unchanged.

## 🛠️ Build from source

### Requirements

- JDK 17 or newer — the build provisions JDK 21 automatically (Gradle foojay resolver is configured)
- Android SDK with platform **android-37** (set `ANDROID_HOME` or create `local.properties` with `sdk.dir=...`)

### Build

```bash
git clone https://github.com/Yitz890/AuroraStore.git
cd AuroraStore

# Debug APK (auto-signed, installable right away)
./gradlew assembleVanillaDebug

# Release APK (unsigned)
./gradlew assembleVanillaRelease
```

Windows: use `gradlew.bat` instead of `./gradlew`.

### Where the APK ends up

```
app/build/outputs/apk/vanilla/debug/app-vanilla-debug.apk
app/build/outputs/apk/vanilla/release/app-vanilla-release-unsigned.apk
```

The debug APK installs as-is. To install the release build, sign it first:

```bash
keytool -genkeypair -keystore my-release.jks -alias mykey -keyalg RSA -keysize 4096 -validity 10000
zipalign -f 4 app/build/outputs/apk/vanilla/release/app-vanilla-release-unsigned.apk aligned.apk
apksigner sign --ks my-release.jks --out AuroraStore-Compat.apk aligned.apk
```

Other flavors: `assembleHuaweiDebug`, `assemblePreloadDebug` (and matching `Release` variants).

## 📄 License

GPL-3.0-or-later, same as upstream Aurora Store — see [LICENSE](LICENSE). All changes in this fork carry the same license; the full license texts are in [LICENSES](LICENSES).

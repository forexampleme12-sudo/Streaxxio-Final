# Streaxxio

A CloudStream-compatible streaming app for Android (movies · TV · anime), built with
Jetpack Compose and a liquid-glass UI. Streaxxio loads its content **exclusively from
CloudStream repositories** (`repo.json` → `plugins.json` → `.cs3` plugins) through an
in-app compatibility layer that mirrors CloudStream's plugin API byte-for-byte.

## Features

- **Only CloudStream repos** – the app speaks exactly CloudStream's repository format;
  no other source type exists in the codebase. Eight curated repos are seeded on first
  launch (official CloudStream, Phisher, Raghav, Indflix, FLUMMOX, CSX, doGior,
  Hungrysturdy) covering movies, TV and anime.
- **Dubbed anime by default** – Settings ▸ *Anime audio* defaults to **Dubbed**. Home
  rows, search results and episode lists are filtered to anime entries that actually
  carry a dub track (English/Hindi dubs, dual-audio, `(dub)` markers, Dubbed dub-status).
  Switch to Subbed or Both any time.
- **First-run setup is automatic** – repositories sync and a starter set of up to 60
  working English/Hindi providers installs itself on first launch. Everything is
  manageable in the **Extensions** screen.
- **Player** – ExoPlayer/Media3 with HLS/DASH, per-source headers & referer, quality
  switcher, subtitle passthrough, resume position ("Continue watching"), and resumable
  downloads via a foreground service.
- **CloudStream plugin loading** – `.cs3` files (zip with `manifest.json` + `classes.dex`)
  are loaded with `PathClassLoader` exactly like CloudStream does; one broken plugin can
  never crash the app (every load is isolated and reported).

## Get an APK (GitHub Actions)

1. Create a new **public** GitHub repository and push this folder:
   ```bash
   cd Streaxxio
   git init
   git add .
   git commit -m "Streaxxio"
   git branch -M main
   git remote add origin https://github.com/<you>/Streaxxio.git
   git push -u origin main
   ```
2. Open the repo on GitHub → **Actions** → select **“Build APK”** → *Run workflow*.
   The workflow builds with JDK 17 + Gradle 8.9 + Android SDK 35.
3. When the run finishes, open the run → **Artifacts** → download `Streaxxio-APK`
   (contains `Streaxxio-debug.apk` and `Streaxxio-release.apk`).
4. Optional: tag a release to attach the APKs automatically:
   ```bash
   git tag v1.0.0 && git push origin v1.0.0
   ```
   → the APKs appear under **Releases**.

Both APKs are signed with the debug key (no secrets needed) and install directly on
your phone. On the install screen choose *“Install anyway”* for the unsigned-source
prompt if it appears.

## Build locally

Requires JDK 17+, Android SDK (platform 35, build-tools 35.0.0).

```bash
export ANDROID_HOME=/path/to/android-sdk
gradle :app:assembleDebug        # or ./gradlew after running `gradle wrapper`
```

## Device support

- `minSdk 24` (Android 7.0+) · `targetSdk 35`
- Verified target: **Vivo Y53s, Android 13** (arm64, Snapdragon 480) — no native
  libraries, no minification on the plugin-facing API, cleartext HTTP allowed for
  older sources, legacy JNI packaging enabled.
- RAM-conscious build settings are in `gradle.properties` (single worker, in-process
  Kotlin compiler) so the project also builds on small CI runners.

## Project layout

```
Streaxxio/
├── app/          # Compose UI, repos, plugin loader, downloads, player
├── csapi/        # CloudStream compatibility surface (ported from CloudStream's
│                 # library module: MainAPI, ExtractorApi, BasePlugin, extractors…)
├── gradle/       # version catalog
└── .github/workflows/build.yml
```

### Why `csapi` is a verbatim port

CloudStream plugins are pre-compiled against CloudStream's `com.lagradost.cloudstream3.*`
classes. For any plugin from any CloudStream repo to load, those classes must exist with
identical names, packages, method descriptors and default-argument positions. `csapi`
therefore contains the actual CloudStream library sources (adapted to a single-module
Android build), including the on-device networking helper (`app`), JSON helpers, HLS
parsing, and the shared extractor set. On-device Kotlin compilation was removed on
purpose: CloudStream plugins ship as compiled dex (`.cs3`), so shipping a compiler only
added crash surface and ~80 MB.

## Notes

- Minification is **off** for release: plugin bytecode and Jackson/kotlin-reflect
  resolve classes by exact name. Debug and release behave identically.
- Repos/plugins are third-party; Streaxxio hosts no media of its own.

# Architecture Overview

ModdyLauncher is a **Desktop-only** Minecraft launcher built with **Kotlin** and **Compose Multiplatform (JVM Desktop)** targeting **Windows**, **Linux**, and **macOS** exclusively.

## Module Structure

- **`gradle.properties`** — Single source of truth for `appVersion`, propagated to `desktopApp/build.gradle.kts` (`nativeDistributions` & `packagePortableForCurrentOS`) and generated into `moddy-version.txt` by `:shared:generateVersionResource` for `AppConfig.APP_VERSION`.
- **`desktopApp/`** — JVM desktop entrypoint (`MainKt`, centered startup + 2-state Windowed/Maximized geometry restore), cross-platform JVM GC/memory tuning (`jvmArgs`), and Compose `nativeDistributions` + versioned portable archive packaging for Windows, Linux, and macOS.
- **`shared/build.gradle.kts`** — Also registers `:shared:generateSkinsIndex` (auto-indexes `resources/skins/*.png`) and `:shared:generateBuildSecrets` (injects `CURSEFORGE_API_KEY` at build time from env, Gradle property, or untracked `local.properties`).
- **`shared/src/commonMain/kotlin/com/moddy/moddylauncher/`**
  - `core/` — Config (`AppConfig`, `LauncherPaths`), icon/skin managers (`SkinLibraryManager`, `LocalSkinInjector`), logging (`LauncherActivityLogger`), native file picker, and process/sandbox management (`InstanceProcessManager`, `SandboxLaunchWrapper`).
  - `data/` — Local repositories (SQLDelight DB, settings, accounts, Adoptium JRE, Minecraft launcher) and remote APIs (Mojang, Modrinth, CurseForge, Microsoft OAuth + Minecraft Services skin upload, GitHub updater).
  - `di/` — Koin modules (`DatabaseModule`, `NetworkModule`, `RepositoryModule`, `UseCaseModule`, `ViewModelModule`).
  - `domain/` — Models (including `InstalledResourceMetadata` / `InstalledResourceMatcher`, `LauncherSettings` with max-3 FIFO `recentAccentColors`), repository interfaces, and use cases.
  - `presentation/` — Compose UI screens, reusable components (`RemoteImage`, `L4DHtmlWebView`, `InstanceIconPicker`, `CircularColorPicker`, `TrackingSkinHead` with `LocalPointerPositionState`), and ViewModels.
- **`shared/src/commonMain/resources/`**
  - `i18n/` — XML translation catalogs (`strings_en.xml`, `strings_es.xml`).
  - `skins/` — Bundled 64×64 default skins (auto-indexed at build time).
- **`.github/workflows/release.yml`** — CI build matrix for Linux (`x64`), Windows (`x64`), and macOS (`arm64` & `x64`), outputting versioned `ModdyLauncher-<version>-<os>-<arch>.<ext>` assets.

## Image Loading & Caching

- **Loader & caches:** `shared/src/commonMain/kotlin/com/moddy/moddylauncher/presentation/components/RemoteImage.kt`
  - `BitmapLruCache`: Byte-bounded in-memory LRU cache (`MAX_BYTES = 24 MiB`, `MAX_ENTRIES = 96`) storing downscaled `ImageBitmap` instances. Exposes `trimToHalf()` and `clear()`.
  - `ImageDiskCache`: SHA-256 keyed disk cache under `LauncherPaths.imageCacheDir` (`<launcher>/cache/images`) with `MAX_CACHE_BYTES = 64 MiB` (prunes oldest-first down to 75% when exceeded) and `MAX_SINGLE_FILE_BYTES = 4 MiB`.
  - `decodeAndDownscale()`: Uses Skia `Surface` + `SamplingMode.LINEAR` (defaults: `128px` for `RemoteResourceLogo`, `256px` for `LocalFileBitmap`) and closes intermediate Skia handles via `.use {}`.
- **Bundled icons:** `shared/src/commonMain/composeResources/drawable/` — built-in instance icons are 256×256 PNGs (~0.25 MiB raw RGBA each), plus `skin.png` (64×64) used by `TrackingSkinHead`.

## In-Memory State, Logs & JVM Tuning

- **HTTP & JSON:** `di/NetworkModule.kt` — Ktor `CIO` client without unbounded in-memory `HttpCache`, and `Json { prettyPrint = false }`.
- **Embedded console buffer:** `core/process/InstanceProcessManager.kt`
  - Active running sessions capped at `MAX_LOG_LINES = 1_000`.
  - Stopped sessions trimmed to `MAX_STOPPED_LOG_LINES = 250`.
  - Individual lines capped at `MAX_LINE_LENGTH = 2_000` characters.
- **Transient ViewModel cleanup:** Because panels inside `HomeScreen` share `Route.Home`'s `ViewModelStoreOwner`, `DisposableEffect` hooks release heavy state on exit:
  - `InstanceDetailPanel` → `InstanceDetailViewModel.clearTransientState()` (cancels log observer, drops logs/resources/worlds/screenshots/loader lists).
  - `ModsPanel` → `ModsViewModel.clearTransientState()` (drops search results and modal metadata when idle).
  - `ModDetailDialog` → `ModDetailViewModel.clear()` (drops HTML README/changelog).
- **JVM memory & GC flags:** `desktopApp/build.gradle.kts` (`compose.desktop.application.jvmArgs`) — applies to Linux, Windows, and macOS:
  - `-Xms32m`, `-Xmx256m`, `-XX:+UseG1GC`, `-XX:MaxGCPauseMillis=50`, `-XX:+UseStringDeduplication`, `-XX:MinHeapFreeRatio=15`, `-XX:MaxHeapFreeRatio=35`, `-XX:G1PeriodicGCInterval=30000`, `-XX:G1PeriodicGCSystemLoadThreshold=0.5`, `-XX:+G1PeriodicGCInvokesConcurrent`, `-XX:SoftRefLRUPolicyMSPerMB=50`.

## OS-Specific Integration (Windows, Linux, macOS)

| Concern | Location |
|---|---|
| Data directories & OS detection | `core/config/LauncherPaths.kt` (`%APPDATA%`, `$XDG_CONFIG_HOME` / `~/.config`, `~/Library/Application Support`) |
| Java executable resolution | `LauncherPaths.resolveJavaExecutable()` (`bin/javaw.exe`, `bin/java`, `Contents/Home/bin/java`) |
| Adoptium JRE download | `data/local/AdoptiumRepositoryImpl.kt` (`windows`/`linux`/`mac`, `x64`/`aarch64`) |
| Sandbox isolation | `core/process/SandboxLaunchWrapper.kt` (Win32 Job Object, Linux `bwrap`/`firejail`, macOS `sandbox-exec`) |
| Native file picker | `core/files/NativeFilePicker.kt` (PowerShell WinForms, `zenity`/`kdialog`, `osascript`) |
| Self-updater installer launch | `data/remote/GitHubUpdaterRepositoryImpl.kt` (`.msi`/`.exe`, `.AppImage`, `.dmg` via `open`) |
| Packaging configs | `desktopApp/build.gradle.kts` (`windows {}`, `linux {}`, `macOS {}`) |

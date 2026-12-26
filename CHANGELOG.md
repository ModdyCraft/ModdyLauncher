# Changelog

All notable changes to ModdyLauncher are documented in this file.

## [1.2.8] - 2026-12-26

### Fixed & Improved (Android `feat/android-experimental`)
- **Native Temp Directories & JNA Initialization:** Pre-creates `cacheDir/tmp`, `cacheDir/jna`, `cacheDir/lwjgl`, and `cacheDir/netty` (`AndroidNativeTempDirs.ensureCreated`) before `JNI_CreateJavaVM`, passes `-Djna.tmpdir`, `-Dorg.lwjgl.system.SharedLibraryExtractPath`, `-Dio.netty.native.workdir`, `-Djna.library.path`, `-Djna.boot.library.path`, `-Djna.nosys=false`, and `-Djna.nounpack=true`, and marks `libjnidispatch.so` as required in `AndroidRuntimeRegistry`.
- **Minecraft Crash Report Header Surfacing & SDL3/GLFW Diagnostics:** Automatically prints the top of the latest `crash-reports/crash-*.txt` (`Description:` + exception stacktrace) in both the launcher console and `GameActivity` log drawer, verifies `ANativeWindow` attachment before launching the JVM, auto-wires `-Dorg.lwjgl.sdl.libname` if a user provides `arm64-v8a` `libSDL3.so`, and emits an actionable diagnostic when Minecraft `26.3+` (which switched from GLFW to SDL3 in LWJGL 3.4.3) or Controlify requests `libSDL3.so` while only `libglfw.so` (MC `<= 26.2`) is bundled.

## [1.2.7] - 2026-12-26

### Fixed & Improved (Android `feat/android-experimental`)
- **Android AArch64 OpenJDK 25 `assembler_aarch64.hpp` Crash Mitigation:** Added `-XX:+UnlockDiagnosticVMOptions`, `-XX:-UseCompressedOops`, `-XX:-UseCompressedClassPointers`, `-XX:-SegmentedCodeCache`, `-XX:ReservedCodeCacheSize=64m`, `-XX:TieredStopAtLevel=1`, `-XX:UseSVE=0`, and `-XX:ErrorFile=.../hs_err_pid%p.log` to `AndroidGameLauncher` and `ModdyApplication.headlessJarRunner`, plus an optional persisted **Diagnostic Interpreter Mode (`-Xint`)** toggle in `TouchControlsSettingsDialog`.
- **Full `vmOptions` Logcat Logging & Automatic `hs_err_pid*.log` Surfacing:** `moddy_bridge.cpp` now logs every `vmOptions[i]` entry to Logcat before invoking `JNI_CreateJavaVM`, and both `hotspot_abort_hook()` (in `:game`) and `AndroidGameLauncher`'s `Messenger`/`DeathRecipient` handler (in the main process) automatically read and surface the header + crashing thread/stack-trace section of `hs_err_pid*.log` into Logcat and the launcher console.

## [1.2.6] - 2026-12-26

### Fixed (Android `feat/android-experimental`)
- **Fixed `FORTIFY: pthread_mutex_lock called on a destroyed mutex` (`SIGABRT` on `RenderThread`):**
  - Replaced `JLI_Launch` (which called `CreateExecutionEnvironment` → `execve(".../bin/java")` causing SELinux `avc: denied { execute_no_trans }` and C `exit()` tearing down live `RenderThread` mutexes) with direct in-process **`JNI_CreateJavaVM`** from `libjvm.so` across both `GameActivity` and `ModdyApplication.headlessJarRunner`, plus POSIX `_exit` HotSpot exit/abort hooks inside `:game`.
  - Removed eager `System.load` and `RTLD_GLOBAL` preloading of `libgl4es_114.so`; `moddy_glfw_android.cpp` now loads `libgl4es_114.so` lazily with **`RTLD_LOCAL | RTLD_NOW`** strictly on Minecraft's GLFW render thread after `LIBGL_ES=2` / `LIBGL_GL=21` env vars and `eglMakeCurrent` succeed, preventing any EGL/GL symbol collision with Compose/Skia's HWUI `RenderThread`.
  - Replaced static C++ `std::mutex` globals with immortal heap-allocated mutexes and guarded `ANativeWindow` lifetimes with `ANativeWindow_acquire` / `ANativeWindow_release` refcounting.
- **Isolated `GameActivity` in `android:process=":game"`:** Added `android:process=":game"` to `GameActivity` with a bidirectional Binder `Messenger` (`GameProcessIpc`) streaming live logs, exit codes, remote Stop commands, and `DeathRecipient` crash detection back to the main launcher process, plus cache-file launch spec handoff to prevent `TransactionTooLargeException` on large modpacks.

## [1.2.5] - 2026-12-26

### Fixed (Android `feat/android-experimental`)
- **Bundled `libc++_shared.so` in APK (`lib/arm64-v8a/`):** Configured `-DANDROID_STL=c++_shared` in `androidApp/build.gradle.kts` so `libc++_shared.so` is packaged directly into the APK, resolving `dlopen failed: library "libc++_shared.so" not found: needed by .../libjli.so`.
- **Topological JRE Sibling Preloading:** Preloads `libc++_shared.so` first via `System.loadLibrary("c++_shared")` and `dlopen(..., RTLD_GLOBAL | RTLD_NOW)`, then preloads all sibling OpenJDK shared libraries (`libjsig`, `libjvm`, `libjli`, `libverify`, `libjava`, `libjimage`, `libzip`, `libnet`, `libextnet`, `libnio`, `libmanagement*`, `libprefs`, `libinstrument`, `libfreetype`, `libawt*`, `libfontmanager`, etc.) in strict dependency order before invoking `JLI_Launch`.

## [1.2.4] - 2026-12-26

### Fixed (Android `feat/android-experimental`)
- **Always Compile & Bundle `arm64-v8a` Native Libraries:** Removed the conditional `ANDROID_HOME` bypass in `androidApp/build.gradle.kts` that silently skipped CMake/NDK builds when building from Android Studio or `local.properties`, ensuring `lib/arm64-v8a/libmoddy_bridge.so` and `lib/arm64-v8a/libglfw.so` are always compiled and packaged into every APK.
- **Android Bionic Absolute-Path Preloading:** Updated `moddy_bridge.cpp` and `NativeGameBridge` to preload OpenJDK (`libjvm.so`, `libjava.so`, etc.) and downloaded LWJGL/GL4ES/OpenAL `.so` files by absolute path before `JLI_Launch`.
- **Real `DOWNLOAD RUNTIME` Progress & Auto-Start:** Wired real byte-level download progress, ELF header verification, dynamic `NativeGameBridge.ensureLoaded()`, `SurfaceView` re-attachment, launch spec refresh, and automatic Minecraft JVM startup once extraction completes in `GameActivity`.

## [1.2.3] - 2026-12-26

### Fixed & Improved (Android `feat/android-experimental`)
- **Fixed Broken EN/ES Translations on Android:** Replaced `javax.xml.parsers.DocumentBuilderFactory` in `TranslationXmlCodec` (which threw `ParserConfigurationException` / `UnsupportedOperationException` on Android's Harmony/Expat parser) with a pure-Kotlin XXE-proof XML parser, added `BundledResourceReader`, and switched `LocalStrings` to `compositionLocalOf` for immediate EN/ES recomposition.
- **Real Android Minecraft Java Execution (`arm64-v8a`):** Built both `libmoddy_bridge.so` (JNI + `JLI_Launch` on an 8 MiB pthread stack + live stdout/stderr pipe + cursor-grab events) and `libglfw.so` (`moddy_glfw_android.cpp`, full Android EGL + `ANativeWindow` GLFW 3.3 bridge) directly into the APK using Android NDK 27 + CMake 3.22.1; replaced shell `tar` with pure-Java Apache Commons Compress + Tukaani XZ extraction; wired verified automatic downloading for Android OpenJDK 8/17/21/25 and GL4ES/LWJGL 3/OpenAL shared libraries; added Forge/NeoForge/Quilt manifest JVM arg resolution, desktop native JAR filtering, and in-process Forge/NeoForge headless installer execution.
- **Restructured Mobile Tabs & Android Compatibility:** Redesigned mobile navigation (`Discover`, `Library`, `Browse`, `Skins`, `More`), `InstanceDetailPanel` (stacked mobile hero, scrollable tab strip, top Config pills, scrollable Resources categories, stacked Logs), `InstanceEditorPanel` (3-tab top pill bar replacing the 220dp rail), `EmbeddedInstanceConsole`, `ModsPanel` (mobile cards & paginator), `DownloadsPanel`, and `AboutPanel`; added `FileProvider` sharing, `WAKE_LOCK`, and native Android `PlatformBackHandler`.

## [1.2.2] - 2026-12-26

### Added
- **Experimental Android Target (`:androidApp` + `:shared` KMP Android Library):** Integrated AGP 9 `com.android.kotlin.multiplatform.library` into `:shared` and added `:androidApp` (`arm64-v8a`) while isolating all OS-dependent desktop APIs behind `expect`/`actual` platform bridges (`PlatformBridge`, `PlatformImageCodec`, `PlatformDatabaseDriver`, `DiscordIpcTransport`, `PlatformUiBridge`) with zero Desktop regressions.
- **Responsive Mobile Compose UI:** Added `WindowWidthSizeClass` (`COMPACT` / `MEDIUM` / `EXPANDED`) via `LocalWindowLayout` with `MobileTopBar`, `MobileBottomNavigationBar`, `ModalNavigationDrawer`, safe-area insets, and adaptive layouts for phones/tablets while keeping Desktop (`EXPANDED`) layouts identical.
- **Android Minecraft Execution & NDK Bridge Scaffolding:** Implemented `AndroidRuntimeManager` (bionic `arm64-v8a` OpenJDK 8/17/21 download/extraction in `filesDir`), `AndroidGameLauncher` (Vanilla/Fabric/Forge/NeoForge args, mobile RAM capping, GL4ES/ANGLE/MobileGL-Zink profiles), `GameActivity` (`SurfaceView` + physical keyboard/mouse forwarding + honest missing-binary diagnostics), and NDK/CMake JNI bridge scaffolding (`moddy_bridge.cpp`).
- **Customizable On-Screen Touch Controls (`TouchControlsOverlay`):** Full virtual controls (D-Pad/Thumbstick, Sprint, Sneak toggle/hold, Jump, Attack LMB, Use RMB, Drop, Inventory, Esc, Chat, F3, F5, Hotbar 1–9), camera touch-drag look + toggleable Virtual Mouse Cursor mode, opacity/scale/sensitivity settings, quick hide/show, and `SharedPreferences` persistence.
- **Documentation:** Added `ANDROID_EXPERIMENT.md` detailing architecture, build requirements, and external native runtime dependencies.

## [1.2.1] - 2026-12-26

### Added
- **Discord Rich Presence (Pure Kotlin/JVM IPC):** Implemented a lightweight pure Kotlin/JVM Discord IPC v1 client (`DiscordIpcClient`, `DiscordPresenceFormatter`, `DiscordRpcManager`) using JDK Unix domain sockets on Linux/macOS (including Flatpak and Snap paths) and Windows Named Pipes (`\\.\pipe\discord-ipc-0..9`) with zero native binaries.
- **Dynamic Launcher & Gameplay Presence:** Displays `"In the launcher"` while idle and automatically switches to `"Playing <Instance Name>"` / `"Minecraft <Version> (<ModLoader>)"` with loader art assets (`vanilla`, `fabric`, `forge`, `neoforge`, `quilt`), per-session timers, and a ModdyLauncher website button; reverts automatically when Minecraft exits and shuts down cleanly on launcher exit.
- **Settings Toggle & EN/ES Localization:** Added a persisted **Discord Rich Presence** toggle (enabled by default) in **Settings → Personalization** with English and Spanish XML translations.

## [1.2.0] - 2026-12-25

### Release Highlights (since `1.1.0`)
- **Cross-Platform RAM Optimizations & macOS Support:** Byte-bounded 24 MiB `BitmapLruCache`, Skia downscaling, 64 MiB disk cache, tuned cross-platform `jvmArgs`, Linux JRE downloader fix, and full macOS packaging (`arm64` + `x64` `.dmg` & portable `.tar.gz`).
- **Versioned Artifact Filenames:** Added `:desktopApp:packagePortableForCurrentOS` and updated `.github/workflows/release.yml` so every Windows, Linux, and macOS installer and portable archive includes `appVersion` (`ModdyLauncher-<version>-<os>-<arch>.<ext>`).
- **Built-In CurseForge Support:** Build-time `CURSEFORGE_API_KEY` secret injection (`:shared:generateBuildSecrets` + GitHub Actions secrets) with graceful Settings/`local.properties` fallback.
- **3D Skin Library Overhaul:** Local/offline & official-priority skin injection (`LocalSkinInjector`), fixed Mojang multipart skin uploads, inline skin renaming, **Default Skin** reset button, and auto-indexed `shared/src/commonMain/resources/skins/`.
- **`#FF7719` Orange Theme, Color Wheel & Window/Console Polish:** Exact `#FF7719` default accent, interactive HSV `CircularColorPicker` modal + persisted max-3 FIFO recent colors, centered 2-state Windowed/Maximized toggle with bounds restore, cursor-tracking `TrackingSkinHead`, and non-blocking 2-row Console with Full Window & Export.

## [1.1.9] - 2026-12-25

### Added
- **Build-Time CurseForge API Key Injection:** Added `:shared:generateBuildSecrets` in `shared/build.gradle.kts` to inject `CURSEFORGE_API_KEY` from environment variables, Gradle properties, or untracked `local.properties` at compile time, and wired `${{ secrets.CURSEFORGE_API_KEY }}` into all OS build jobs in `.github/workflows/release.yml`.
- **Simplified CurseForge Settings UI:** When a built-in CurseForge key is present, users can browse/download CurseForge content without configuration and the manual input is collapsed behind an optional developer override toggle; local/fork builds without a key fall back cleanly to the Settings field.

## [1.1.8] - 2026-12-25

### Fixed
- **Strictly 2-State Window Toggle:** Eliminated competing AWT/Compose `WindowPlacement` state races in `desktopApp/main.kt` so the maximize/restore button strictly toggles between **Windowed** and **Maximized** and accurately restores the saved `(x, y, width, height)` windowed geometry.
- **Circular Color Picker Visibility:** Added a prominent **`+` ("Add color")** button right beside the accent presets in Personalization that opens a centered **Circular Color Picker** dialog.

### Added
- **Persisted Recent Colors (Max 3 FIFO):** Confirmed custom colors from the circular color picker are stored in `LauncherSettings.recentAccentColors` (separate from presets, persisted across restarts) with a hard limit of 3 entries (adding a 4th evicts the oldest).

## [1.1.7] - 2026-12-25

### Added
- **Interactive Circular Color Picker:** Added `CircularColorPicker` (HSV color wheel + brightness slider) inside Personalization for real-time accent selection.
- **Default Skin Button:** Added a **Default Skin** button in `SkinEditorPanel` that resets to Minecraft Steve/Alex (offline) or the official Microsoft account skin (online).

### Changed
- **Exact `#FF7719` Primary Orange Theme:** Updated default primary accent across `LauncherSettings`, `ModernPalette`, and personalization reset to `#FF7719`.
- **Reliable 2-State Window Controls:** Removed True Fullscreen; window toggle now cleanly switches between **Windowed** and **Maximized** (respecting OS taskbar insets and saving/restoring windowed bounds while opening centered on startup).
- **Non-Blocking Console & UX Polish:** Only locks navigation when the game is actively running on the Console tab; redesigned `EmbeddedInstanceConsole` with a clean 2-row responsive toolbar and smoother animations across panels and tabs.
- **Local Skin Priority for Official Accounts:** `LocalSkinInjector` now also overrides Minecraft's local `assets/skins/<2>/<hash>` cache when an official account selects a local/bundled skin, and cleanly clears the override when reset to Default Skin.

## [1.1.6] - 2026-12-25

### Added
- **Local & Offline Skin Injection:** Added `LocalSkinInjector` wired into `MinecraftLauncherImpl` so the selected local/bundled skin is automatically applied in-game via an auto-managed resource pack (`ModdyLauncher_LocalSkin.zip`) without requiring an online Mojang upload.
- **Skin Renaming & Auto-Indexed Default Skins:** Added `SkinLibraryManager.renameLocalSkin()` + inline rename UI in `SkinEditorPanel`, and added the `:shared:generateSkinsIndex` Gradle task to automatically index any `.png` placed in `shared/src/commonMain/resources/skins/`.
- **Console Navigation Lock, Export & Full-Window Mode:** Locked launcher/tab navigation while viewing an instance's console until explicitly clicking **Exit Console**, and added **Full Window** expansion and **Export** log buttons.
- **3-State Window Display Mode:** Updated the window caption control to cycle cleanly between **Windowed → Maximized → Fullscreen**.

### Changed
- **Orange Default Theme & Streamlined Personalization:** Set Orange (`#F97316`) as the default primary accent color across `LauncherSettings` and `ModernPalette`, and simplified the Personalization settings section into two compact cards.

### Fixed
- **Mojang Skin Upload Error:** Fixed the duplicate `form-data; name="file";` in Ktor's multipart `Content-Disposition` header inside `MicrosoftAuthRepositoryImpl.applySkinToProfile()` and added actionable HTTP status logging.
- **Centered Window Startup:** Configured `WindowPosition.Aligned(Alignment.Center)` and `setLocationRelativeTo(null)` in `desktopApp/main.kt` so the launcher opens centered on screen.

## [1.1.5] - 2026-12-25

### Fixed
- **Locale-Independent Byte Formatting:** Pinned `ByteFormatter.format()` to `Locale.US` so decimal separators are consistent across non-US OS locales.
- **Windows `.offline_bypass` Overwrite:** Cleared `dos:hidden` before overwriting an existing `.offline_bypass` file on Windows to prevent `AccessDeniedException`.
- **Pagination Unicode Glitches:** Restored proper ellipsis (`…`) and separator (`·`) characters in `ModsPanel` and `InstanceScopedContentBrowser`.
- **Outdated Skin Labels & Docs:** Updated EN/ES skin library labels, `desktopApp` description, `README.md`, and `ARCHITECTURE.md`.

### Added
- **Project-Local Skill:** Added `.agents/skills/auto-version-release/SKILL.md` for automated PATCH version bumps and explicit MINOR PR/release workflows.

## [1.1.4] - 2026-12-22

### Added
- **Official Minecraft Skin Upload:** Added `MicrosoftAuthRepository.applySkinToProfile()` (`POST https://api.minecraftservices.com/minecraft/profile/skins`) and "Apply to Minecraft account" actions in `SkinEditorPanel`, with persisted `selectedSkinId` and `selectedSkinModel` in `LauncherSettings`.
- **Animated Cursor-Tracking Sidebar Head:** Replaced the static sidebar launcher icon with `TrackingSkinHead` backed by window-wide `LocalPointerPositionState` in `HomeScreen`.
- **Numbered Pagination & Auto-Scroll:** Added direct page-number navigation and automatic scroll-to-top in `ModsPanel` and `InstanceScopedContentBrowser`.

## [1.1.3] - 2026-12-22

### Changed
- **Overhauled Skins System (Modrinth-inspired):** Simplified the Skins screen to a clean skin library/selector with live 3D preview. Removed the region customization/editor, color swatches, and PNG export functionality.
- **Bundled Default Skins Folder:** Added `shared/src/commonMain/resources/skins/` with default 64×64 PNG skins (`skins_index.txt` manifest) loaded automatically alongside account and user-imported skins.
- **Centralized Versioning (Single Source of Truth):** Defined `appVersion=1.1.3` once in `gradle.properties`, feeding `desktopApp/build.gradle.kts` (`packageVersion`, `debPackageVersion`, `macOS.packageVersion`) and a generated `moddy-version.txt` resource read by `AppConfig.APP_VERSION`.

### Fixed & Improved
- **Duplicate Resource Install Prevention:** Persisted per-instance resource metadata in `<profile>/.moddy_resources.json` (project ID, slug, title, author, description, icon URL, version, SHA-1) and added `InstalledResourceMatcher` to detect already-installed mods, shaders, resource packs, and datapacks across restarts.
- **Hide Installed Filter Toggle:** Added a **Hide installed** toggle in `InstanceScopedContentBrowser` applied consistently to Mods, Shaders, Resource Packs, and Datapacks.
- **Browser-Style Installed Resource Cards:** Updated `InstanceInstalledFilesList` in `InstanceDetailPanel` to display installed resources with icons, titles, authors, version/platform badges, and summaries (falling back cleanly for untracked local files).

## [1.1.2] - 2026-12-22

### Performance & RAM Optimizations (Linux, Windows, macOS)
- Replaced entry-only `BitmapLruCache` with a **24 MiB / 96-entry byte-bounded LRU cache** and added `trimToHalf()` / `clear()`.
- Added Skia **image downscaling** (`128px` remote logos, `256px` local icons) with deterministic `.use {}` cleanup of native Skia handles.
- Added a **64 MiB SHA-256 disk cache** (`ImageDiskCache`) under `<launcher>/cache/images` with oldest-first pruning.
- Downscaled bundled `INSTANCE_DEFAULT.png` from 1254×1254 (6.0 MiB decoded RGBA) to **256×256** (0.25 MiB decoded).
- Removed Ktor's unbounded in-memory `HttpCache` and disabled `prettyPrint` on the global `Json` serializer in `NetworkModule.kt`.
- Capped embedded console log buffers to **1,000 lines** while running, **250 lines** when stopped, and **2,000 characters** per line, with single-allocation `ArrayList` appends.
- Added `DisposableEffect` cleanup hooks in `InstanceDetailPanel`, `ModsPanel`, and `ModDetailDialog` to release transient lists, logs, screenshots, and README HTML on exit.
- Added tuned cross-platform JVM flags in `desktopApp/build.gradle.kts` (`-Xms32m`, `-Xmx256m`, G1GC, string deduplication, periodic concurrent GC, heap free ratios, and `SoftReference` LRU policy).

### Added
- **macOS packaging configuration** in `desktopApp/build.gradle.kts` (`bundleID`, `dockName`, `packageVersion`, HiDPI `infoPlist`, optional `icon.icns`, `TargetFormat.Dmg`).
- **macOS CI release matrix** (`build-macos`) in `.github/workflows/release.yml` for Apple Silicon (`macos-latest` / `arm64`) and Intel (`macos-15-intel` / `x64`), publishing `.dmg` and portable `ModdyLauncher.app` `.tar.gz` assets.

## [1.1.0]

### Added
- Epic Games Launcher-inspired shell with collapsible sidebar, global search, Discover hub, Library (Grid/List views), and Personalization settings (accent color, OLED black, compact mode, UI scale, reduce motion).
- Multi-loader support (Vanilla, Fabric, Forge, NeoForge, Quilt) including 1.20+, 26.1+, Java 25 detection, Repair Instance, Update Loader + resource update check, and embedded selectable Console tab.
- Optional Sandbox Mode (Linux `bwrap`/`firejail`, Windows Job Object, macOS `sandbox-exec`), instance export/import (`.moddyinst`/`.zip`/`.mrpack`), and Microsoft OAuth2 sign-in.
- Interactive 3D skin viewer/editor, playtime statistics, exportable daily rotating activity logs, native OS file pickers, EN/ES XML i18n, and GitHub auto-updater.

# ModdyLauncher — Android Experimental Prototype (`feat/android-experimental`)

> **Branch:** `feat/android-experimental` (branched off `development`; `development` and `main` remain untouched)
> **Target ABI:** `arm64-v8a` (Android 8.0 / API 26+, compiled with API 35)
> **Desktop Safety:** Existing Windows, Linux, and macOS JVM builds, packaging, and UI layouts are preserved with zero regressions.

---

## 1. What Is Implemented

### A. Kotlin Multiplatform & AGP 9 Module Architecture
ModdyLauncher's KMP project targets both **Desktop JVM** (`:desktopApp`) and **Android** (`:androidApp`) sharing `:shared` via the AGP 9 `com.android.kotlin.multiplatform.library` plugin:

| Module | Plugin(s) | Purpose |
|---|---|---|
| `:shared` | `kotlinMultiplatform` + `androidMultiplatformLibrary` + `composeMultiplatform` + `sqldelight` | Shared domain, Mojang/Modrinth/CurseForge/Microsoft Auth APIs, SQLDelight schema, pure-Kotlin EN/ES i18n, ViewModels, responsive Compose UI, and `expect`/`actual` platform bridges |
| `:desktopApp` | `kotlinJvm` + `composeMultiplatform` | Unchanged Windows / Linux / macOS desktop entrypoint & native distribution packaging |
| `:androidApp` | `androidApplication` (AGP 9 built-in Kotlin) + `composeMultiplatform` | Android entrypoint (`ModdyApplication`, `MainActivity`), `FileProvider`, `AndroidRuntimeManager`, `AndroidGameLauncher`, dedicated `GameActivity`, customizable `TouchControlsOverlay`, and compiled NDK/CMake native libraries (`libmoddy_bridge.so` + `libglfw.so`) |

### B. Fixed Translations (EN / ES) on Android & Desktop
- **Root Cause Fixed:** Android's built-in Harmony/Expat `DocumentBuilderFactoryImpl` throws `ParserConfigurationException` / `UnsupportedOperationException` on `XMLConstants.FEATURE_SECURE_PROCESSING` and `isXIncludeAware = false`, causing every `strings_en.xml` / `strings_es.xml` parse to fail silently on Android and render raw keys (`epic.nav_discover`, etc.).
- **Solution:**
  - Replaced DOM parsing in `TranslationXmlCodec` with a self-contained, XXE-proof pure-Kotlin XML parser (disallows `<!DOCTYPE` / `<!ENTITY`, decodes XML entities + escapes identically on Android API 26–36 and Desktop JVM).
  - Added `BundledResourceReader` for reliable classpath resource reading (`i18n/strings_*.xml`, `moddy-version.txt`, `skins/skins_index.txt`, bundled PNG skins) across Android `PathClassLoader` and Desktop JVM.
  - Switched `LocalStrings` to `compositionLocalOf` so switching between **English** and **Español** in Settings immediately recomposes every screen and tab, and automatically recovers empty/corrupt exported XML files on disk.

### C. Android Compatibility, Permissions, `FileProvider` & Lifecycle
- **`FileProvider`:** Registered `androidx.core.content.FileProvider` (`res/xml/file_paths.xml`) in `AndroidManifest.xml` so opening/sharing logs, screenshots, and exported archives uses content URIs (`FLAG_GRANT_READ_URI_PERMISSION`) without `FileUriExposedException`.
- **Permissions & Storage:** Configured `INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `usesCleartextTraffic="false"`, app-internal `Context.filesDir/.ModdyLauncher` storage (required for `dlopen`), and SAF `OpenDocument` import copying.
- **Lifecycle & Back Gesture:** Added `PlatformBackHandler` (`androidx.activity.compose.BackHandler` on Android, no-op on Desktop) wired in `HomeScreen` so the Android back button/gesture cleanly closes the navigation drawer, exits `InstanceDetail`/`CreateInstance` back to Library, and returns from tabs back to Discover.
- **In-Process Modloader Installer Hook:** Registered `AndroidPlatformHost.headlessJarRunner` so Forge & NeoForge headless installers execute purely in-process via `JNI_CreateJavaVM` (`libjvm.so` + `Main-Class` from `MANIFEST.MF`) on Android 10–15 (`targetSdk = 35`), avoiding SELinux W^X `execve` denials on `bin/java` in `filesDir`.

### D. Real Android Minecraft Java Execution (`arm64-v8a`)
- **Compiled Native Bridge + EGL/GLFW 3 Library (`androidApp/src/main/cpp/`):**
  - **`libmoddy_bridge.so` (`moddy_bridge.cpp`):** Manages refcounted `ANativeWindow` (`ANativeWindow_acquire`/`release`) and immortal mutex lifetimes, GLFW input event ring buffer, live `stdout`/`stderr` POSIX pipe streaming into the UI console (`NativeGameBridge.onNativeLogLine`), cursor-grab notifications (`NativeGameBridge.onCursorGrabChanged`), `chdir(gameDir)`, and purely in-process **`JNI_CreateJavaVM`** directly on `libjvm.so` (8 MiB pthread stack, zero `bin/java` `execve`, POSIX `_exit` HotSpot hooks in `:game` so C `exit()` never tears down live mutexes).
  - **`libglfw.so` (`moddy_glfw_android.cpp`):** Full Android EGL + `ANativeWindow` GLFW 3.3 C ABI implementation compiled directly into `lib/arm64-v8a/libglfw.so` inside the APK. Creates an EGL RGBA8888 + Depth24/16 + OpenGL ES 2.0/3.0 context aligned with `LIBGL_ES=2`, lazily loads `libgl4es_114.so` with **`RTLD_LOCAL | RTLD_NOW`** strictly on Minecraft's GLFW render thread after `eglMakeCurrent` (never polluting Compose/Skia's HWUI `RenderThread`), resolves OpenGL symbols via `gl4es_GetProcAddress` / `dlsym` / `eglGetProcAddress`, drains `moddy_bridge_poll_event()` in `glfwPollEvents()`, and syncs `GLFW_CURSOR_DISABLED` with `TouchControlsOverlay`.
- **Automatic Pure-Java Runtime Provisioning (`AndroidRuntimeManager.kt` & `AndroidRuntimeRegistry.kt`):**
  - Uses **Apache Commons Compress** + **Tukaani XZ** (`org.tukaani:xz`) for pure-Java `.tar.xz`, `.tar.gz`, and `.zip` extraction (preserving symlinks via `Os.symlink` and `+x` bits) — no dependency on OEM `toybox tar`.
  - Automatically downloads verified open-source Android bionic `arm64-v8a` **OpenJDK 8, 17, 21, and 25** split archives (`universal.tar.xz` + `bin-arm64.tar.xz` from ZalithLauncher, with PojavLauncher `android-openjdk-build-multiarch` release fallbacks for Java 8 & 17).
  - Automatically downloads verified `arm64-v8a` OpenGL ES + LWJGL 3 shared libraries (`libgl4es_114.so`, `liblwjgl.so`, `liblwjgl_opengl.so`, `liblwjgl_stb.so`, `liblwjgl_tinyfd.so`, `liblwjgl_nanovg.so`, `libopenal.so`, `libfreetype.so`, `libjnidispatch.so`) into `filesDir/.ModdyLauncher/android_runtime_libs/arm64-v8a/`.
- **Isolated `:game` Process & Launch Pipeline (`AndroidGameLauncher.kt` & `GameActivity.kt`):**
  - Runs `GameActivity` in a dedicated **`android:process=":game"`** process with a bidirectional Binder `Messenger` (`GameProcessIpc`) streaming live stdout/stderr, exit codes, remote Stop requests, and `DeathRecipient` crash detection back to the main launcher process, while handing off large modpack specs via a cache file to avoid `TransactionTooLargeException`.
  - Supports **Vanilla, Fabric, Forge, NeoForge, and Quilt** by filtering out incompatible desktop `natives-linux/windows/macos` JARs, normalizing manifest `arguments.jvm` (`-p`, `--add-modules`, `--add-opens`, `--add-exports`, `-DlibraryDirectory`) into `JNI_CreateJavaVM`-compatible single-token options, applying Android AArch64 HotSpot stability flags (`-XX:+UnlockDiagnosticVMOptions`, `-XX:-UseCompressedOops`, `-XX:-UseCompressedClassPointers`, `-XX:-SegmentedCodeCache`, `-XX:ReservedCodeCacheSize=64m`, `-XX:TieredStopAtLevel=1`, `-XX:UseSVE=0`, optional `-Xint` diagnostic toggle, and `-XX:ErrorFile=.../hs_err_pid%p.log`), capping JVM heap safely via `ActivityManager.MemoryInfo` (~42% of physical RAM, 512–3072 MiB), and wiring `-Dorg.lwjgl.glfw.libname=libglfw.so`, `-Dorg.lwjgl.opengl.libname=<abs path to libgl4es_114.so>`, `-Dorg.lwjgl.openal.libname=libopenal.so`, and `LIBGL_ES=2` / `LIBGL_GL=21` env vars.
  - Logs the exact final `vmOptions` array to Logcat prior to `JNI_CreateJavaVM` and automatically surfaces the header + crashing thread/stack-trace section of `hs_err_pid*.log` to Logcat and the launcher console on JVM abort or `:game` process termination.
  - Dedicated landscape sticky-immersive `GameActivity` with live JVM stdout/stderr console drawer, automatic cursor-grab sync between in-game touch-drag look and GUI virtual mouse cursor, and a one-tap **Download Runtime** retry card if any download was interrupted offline.

### E. Completely Restructured Mobile Tabs & Screens (`Compact` Width)
Because `:desktopApp` enforces a minimum window width of `980.dp`, Desktop is **always** `WindowWidthSizeClass.EXPANDED` and keeps its exact original layout untouched. On `Compact` / `Narrow` Android screens:
- **Bottom Navigation Bar & Drawer (`MobileNavigation.kt`):** Clean 5-tab bar (**Discover**, **Library**, **Browse**, **Skins**, **More**) with `66.dp` height + `navigationBarsPadding()`, single-line non-wrapping labels (`softWrap = false, maxLines = 1`), Material-3 active icon pills, and a full-height sectioned drawer with status/nav bar insets.
- **Instance Detail (`InstanceDetailPanel.kt`):** Stacked mobile hero card (40dp Back button + icon + scrollable badges + full-width Play & Repair buttons), horizontally scrollable 5-tab strip (`Config`, `Resources`, `Console`, `Logs`, `Screenshots`), top 3-pill Config bar replacing the 220dp rail, horizontally scrollable Resource category pills, and stacked mobile Logs filter/selector layout.
- **Instance Editor (`InstanceEditorPanel.kt`):** Replaced the 220dp left sidebar rail with a clean top 3-tab pill strip (`Identity`, `Version`, `Java`), full-width vertical form, and 2-button mobile footer.
- **Embedded Console (`EmbeddedInstanceConsole.kt`):** 3-row non-overflowing mobile toolbar with horizontally scrollable action buttons and log-level filter pills.
- **Modrinth / CurseForge Browser (`ModsPanel.kt`):** Stacked single-column mobile resource cards (icon + title + author/downloads, 2-line description, full-width Info + Install action row), horizontally scrollable category pills, collapsible inline filter panel, and clean `Previous | X / Y | Next` mobile paginator.
- **Library, Discover, Skins, Settings, Downloads, Statistics, About:** Single-column mobile vertical cards, `14.dp` mobile padding, horizontally scrollable chip/category strips, and `>= 48dp` touch targets.

---

## 2. Requirements & Build Instructions

### Required Tooling
| Component | Required Version |
|---|---|
| **JDK** | JDK 17 or JDK 21 (recommended: JDK 21) |
| **Gradle** | 9.1.0 (via bundled `./gradlew`) |
| **Android Gradle Plugin (AGP)** | 9.0.1 |
| **Android SDK** | `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`, Build-Tools `36.0.0` (AGP 9.0.1 default) |
| **Android NDK + CMake** | NDK `27.2.12479018` (or r26b+), CMake `3.22.1` |

### Build the Android Debug APK (Always Bundles `libmoddy_bridge.so` + `libglfw.so`)
```bash
# Build debug APK (always compiles and packages arm64-v8a libmoddy_bridge.so + libglfw.so;
# AGP resolves the Android SDK from local.properties or ANDROID_HOME and auto-installs NDK/CMake if needed)
./gradlew :androidApp:assembleDebug --no-daemon

# Verify bundled arm64-v8a native libraries inside the APK
unzip -l androidApp/build/outputs/apk/debug/androidApp-debug.apk | grep "lib/arm64-v8a/"
```
Output APK: `androidApp/build/outputs/apk/debug/androidApp-debug.apk`
Bundled `arm64-v8a` native libraries inside APK: `lib/arm64-v8a/libc++_shared.so`, `lib/arm64-v8a/libmoddy_bridge.so`, `lib/arm64-v8a/libglfw.so`.

### Verify Desktop Build & Tests (Unchanged)
```bash
./gradlew :desktopApp:compileKotlin :shared:jvmTest --no-daemon
```

---

## 3. Runtime Notes & Offline Overrides
- On first launch of an instance on an `arm64-v8a` Android device with internet access, `AndroidRuntimeManager` automatically downloads and extracts the matching OpenJDK (`8`, `17`, `21`, or `25`) and `libgl4es_114.so` + `liblwjgl*.so` + `libopenal.so` + `libjnidispatch.so` into app-internal storage (`filesDir/.ModdyLauncher/`).
- Native extraction/temp directories (`cacheDir/{tmp,jna,lwjgl,netty}`) are pre-created before `JNI_CreateJavaVM` and passed via `-Djava.io.tmpdir`, `-Djna.tmpdir`, `-Dorg.lwjgl.system.SharedLibraryExtractPath`, and `-Dio.netty.native.workdir` alongside `-Djna.boot.library.path` / `-Djna.nounpack=true`.
- **Windowing Backend (GLFW vs. SDL3):**
  - **Minecraft `<= 26.2` (e.g. `1.21.11`, `26.1`, `26.2`):** Uses **GLFW (`libglfw.so`)**, which is compiled and bundled directly inside the APK (`moddy_glfw_android.cpp`).
  - **Minecraft `26.3+` (and mods like Controlify's `sdl-backend-ffm`):** Mojang switched Minecraft `26.3` (starting in `26.3-snapshot-4`) from GLFW to **SDL3 (`libSDL3.so`)** via LWJGL `3.4.3` and removed the GLFW backend. ModdyLauncher detects `26.3+` / `libSDL3.so` crashes in the console and automatically wires `-Dorg.lwjgl.sdl.libname` if an Android `arm64-v8a` `libSDL3.so` is placed in `filesDir/.ModdyLauncher/android_runtime_libs/arm64-v8a/`.
- To use custom mirrors or offline archives, place a JSON array of `AndroidJreArtifactSpec` entries in `filesDir/.ModdyLauncher/jre/runtime_sources.json`, or place custom renderer `.so` files (e.g. `libEGL_angle.so`, `libmobileglues.so`) into `filesDir/.ModdyLauncher/android_runtime_libs/arm64-v8a/`.
- **Isolated Game Process (`android:process=":game"`):** `GameActivity` runs in its own `:game` process so OpenJDK (`JNI_CreateJavaVM`) and `libgl4es_114.so` never share a HWUI `RenderThread` or address space with `MainActivity`, and every subsequent game launch starts with a fresh OS process.

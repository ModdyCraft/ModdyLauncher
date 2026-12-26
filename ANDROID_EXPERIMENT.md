# ModdyLauncher — Android Experimental Prototype (`feat/android-experimental`)

> **Branch:** `feat/android-experimental` (branched off `development`; `development` and `main` remain untouched)
> **Target ABI:** `arm64-v8a` (Android 8.0 / API 26+, compiled with API 35)
> **Desktop Safety:** Existing Windows, Linux, and macOS JVM builds, packaging, and UI layouts are preserved with zero regressions.

---

## 1. What Is Implemented

### A. Kotlin Multiplatform & AGP 9 Module Architecture
ModdyLauncher's KMP project now targets both **Desktop JVM** (`:desktopApp`) and **Android** (`:androidApp`) sharing `:shared` via the modern AGP 9 `com.android.kotlin.multiplatform.library` plugin:

| Module | Plugin(s) | Purpose |
|---|---|---|
| `:shared` | `kotlinMultiplatform` + `androidMultiplatformLibrary` + `composeMultiplatform` + `sqldelight` | Shared domain, Mojang/Modrinth/CurseForge/Microsoft Auth APIs, SQLDelight schema, ViewModels, Compose UI, and `expect`/`actual` platform bridges |
| `:desktopApp` | `kotlinJvm` + `composeMultiplatform` | Unchanged Windows / Linux / macOS desktop entrypoint & native distribution packaging |
| `:androidApp` | `androidApplication` (AGP 9 built-in Kotlin) + `composeMultiplatform` | Android app entrypoint (`ModdyApplication`, `MainActivity`), `AndroidRuntimeManager`, `AndroidGameLauncher`, dedicated `GameActivity`, customizable `TouchControlsOverlay`, and NDK/CMake JNI bridge (`src/main/cpp/`) |

### B. Platform Abstraction (`expect` / `actual` & Koin DI Separation)
All desktop-only APIs (`java.awt.*`, `javax.swing.*`, `javax.imageio.*`, `org.jetbrains.skia.*`, `DialogWindow`, `onPointerEvent`, JDK 16 `UnixDomainSocketAddress`, `JdbcSqliteDriver`) were cleanly isolated behind platform abstractions without altering Desktop behavior:

| Concern | `commonMain` Contract | `jvmMain` (Desktop) | `androidMain` / `:androidApp` (Android) |
|---|---|---|---|
| **Data Paths** | `platformLauncherBaseDir()`, `LauncherPaths` | `%APPDATA%` / `~/Library/Application Support` / `~/.config` | `Context.filesDir/.ModdyLauncher` (app-internal storage) |
| **Database Driver** | `createPlatformSqlDriver()` | `JdbcSqliteDriver` (`db.db`) | `AndroidSqliteDriver` (`moddylauncher.db`) |
| **Clipboard & Links** | `platformCopyToClipboard`, `platformOpenUrl`, `platformOpenFileOrDirectory` | `java.awt.Toolkit` & `java.awt.Desktop` | `ClipboardManager` & `Intent.ACTION_VIEW` |
| **Image Decoding / Icons / Skins** | `PlatformImageCodec` (`platformDecodeAndDownscaleBitmap`, `platformDecodeToArgb`, `platformEncodeArgbToPng`, `platformCenterCropAndResizeToPng`) | Skia + `ImageIO` / `BufferedImage` | Android `BitmapFactory` & `Bitmap` |
| **Embedded HTML Viewer** | `expect fun L4DHtmlWebView(...)` | Swing `JEditorPane` inside `SwingPanel` | Android `WebView` inside `AndroidView` |
| **Mod Detail Window** | `expect fun PlatformModDetailWindow(...)` | Resizable `DialogWindow` (880×640) | Adaptive near-fullscreen `Dialog` |
| **Hover Tracking** | `Modifier.onDesktopPointerMove` / `Exit` | `onPointerEvent(Move/Exit)` | No-op on touch screens |
| **File Picker** | `FilePickerController` + `platformPickFile` | PowerShell / `zenity` / `kdialog` / `osascript` + in-app fallback | Android SAF (`ActivityResultContracts.OpenDocument`) + in-app fallback |
| **Discord Rich Presence** | `createDefaultDiscordIpcTransportFactory()` | Unix domain sockets & Windows Named Pipes | No-op (desktop-only IPC) |
| **JRE & Game Launch** | `AdoptiumRepository`, `MinecraftLauncher` (Koin DI) | `AdoptiumRepositoryImpl` + `MinecraftLauncherImpl` | `AndroidRuntimeManager` + `AndroidGameLauncher` |

### C. Responsive Compose Multiplatform UI
- Introduced `WindowWidthSizeClass` (`COMPACT < 600.dp`, `MEDIUM 600–839.dp`, `EXPANDED >= 840.dp`) provided via `LocalWindowLayout` in `shared/.../presentation/theme/ResponsiveLayout.kt`.
- Because `:desktopApp` enforces a minimum window width of `980.dp`, Desktop is **always** `EXPANDED` and keeps the exact original `EpicSidebar`, `EpicTopBar`, grids, split panes, and dialogs untouched.
- On `COMPACT` / `MEDIUM` (Android phones & small tablets):
  - Replaces the wide persistent sidebar with `MobileTopBar` (status-bar safe-area padding, drawer button, expandable search, downloads badge, account avatar), `MobileBottomNavigationBar` (navigation-bar safe-area padding, 48dp+ touch targets), and `ModalNavigationDrawer` (`MobileDrawerSheetContent`).
  - Adapts `HeroCarousel` (stacked banner + horizontal slide pills), `EpicLibraryScreen` (2-column `152.dp` adaptive grid + horizontally scrollable filter bar), `SettingsPanel` (top horizontal category pills), `ModsPanel` (collapsible inline filter drawer + scrollable category pills), `SkinEditorPanel` (vertical 3D viewport + library stack), `StatisticsPanel` (2×2 metric cards), `AuthScreen`, `SplashScreen`, and modal dialogs.

### D. Android Minecraft Java Execution Architecture
- **`AndroidRuntimeManager`** (`androidApp/.../runtime/AndroidRuntimeManager.kt`):
  - Manages Android bionic-compiled `arm64-v8a` OpenJDK runtimes (Java 8, 17, 21) in `context.filesDir/.ModdyLauncher/jre/<major>-jre`.
  - Supports downloading configured `arm64-v8a` runtime tarballs (`.zip`, `.tar.gz`, `.tar.xz`), SHA-256 verification, zip-slip safe extraction, executable permission restoration, custom mirrors via `filesDir/.ModdyLauncher/jre/runtime_sources.json`, and offline local archive import (`importLocalRuntimeArchive`).
- **`AndroidGameLauncher`** (`androidApp/.../runtime/AndroidGameLauncher.kt`):
  - Reuses shared Mojang, Fabric, Forge, and NeoForge manifest/library/classpath resolution, Microsoft auth verification, and local skin injection.
  - Builds Android-safe JVM flags: mobile heap capping via `ActivityManager.MemoryInfo` (capped at ~42% of physical RAM, 512–3072 MiB), `-XX:+UseG1GC`, `-Djava.awt.headless=true`, `-Dfml.earlyprogresswindow=false`, `-Dorg.lwjgl.opengl.libname=...`, and `-Dglfwstub.windowWidth/Height`.
  - Configures OpenGL ES translation environment variables (`GL4ES`, `ANGLE`, `MobileGL/Zink`) and returns an `AndroidGameSessionProcess` (`Process` adapter) so shared `InstanceProcessManager` streams live logs, tracks playtime, and supports clean game termination.
- **`GameActivity` & JNI Bridge** (`androidApp/.../game/GameActivity.kt`, `runtime/NativeGameBridge.kt`, `src/main/cpp/moddy_bridge.cpp`):
  - Dedicated landscape, sticky-immersive `ComponentActivity` hosting a native `SurfaceView` (`ANativeWindow_fromSurface`) and forwarding touch, virtual cursor, physical keyboard (`KeyEvent` → GLFW 3), and hardware mouse/scroll events into `NativeGameBridge`.
  - `moddy_bridge.cpp` implements the JNI event ring buffer, C ABI exports (`moddy_bridge_get_native_window`, `moddy_bridge_poll_event`), `dlopen` renderer loading, and `dlopen("libjli.so")` → `JLI_Launch` JVM invocation scaffold.
  - **Honest diagnostics (no fake stubs):** When native binaries (`libmoddy_bridge.so`, `libjli.so`, GL4ES/ANGLE, LWJGL ARM64 `.so`) are not yet provisioned, `GameActivity` explicitly lists the exact missing artifacts in a dismissible diagnostic banner and logs while keeping the `SurfaceView`, input telemetry, and touch controls live and testable.

### E. Customizable On-Screen Touch Controls (`TouchControlsOverlay.kt`)
- **Movement:** Switchable Virtual **D-Pad** (`W/A/S/D`) or analog-style **Thumbstick**, **Sprint** toggle (`Left Ctrl`), **Sneak** (`Left Shift`, configurable Toggle or Hold), **Jump** (`Space`).
- **Actions:** Holdable **Attack/Break** (`LMB`), **Use/Place** (`RMB`), **Drop** (`Q`), **Inventory** (`E`), **Pause** (`Esc`), **Chat** (`T`), **F3 Debug**, **Perspective** (`F5`), and interactive **Hotbar (1–9)** strip.
- **Camera & Virtual Mouse Cursor:** Background touch-drag look in-game (relative delta mode) + toggleable **Virtual Mouse Cursor** reticle mode (drag cursor + tap to left-click) for menus, inventories, and chests.
- **Customization & Persistence:** In-game HUD settings dialog with **Opacity slider** (`20%–100%`), **Button Scale** (`Small / Medium / Large`), **Movement style**, **Camera/Cursor Sensitivity**, **Sneak Toggle/Hold**, **Hotbar visibility**, **Quick Hide/Show HUD** toggle, and **Renderer profile** selector — persisted automatically in Android `SharedPreferences` (`TouchControlsPreferences`).

---

## 2. Requirements & Build Instructions

### Required Tooling
| Component | Required Version |
|---|---|
| **JDK** | JDK 17 or JDK 21 (recommended: JDK 21) |
| **Gradle** | 9.1.0 (via bundled `./gradlew`) |
| **Android Gradle Plugin (AGP)** | 9.0.1 |
| **Android SDK** | `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`, Build-Tools `36.0.0` (AGP 9.0.1 default) |
| **Android NDK + CMake** *(optional for APK UI build, required for `libmoddy_bridge.so`)* | NDK r26b+ (`26.1.10909125` or `27.x`), CMake `3.22.1` |

### Build the Android Debug APK
```bash
# Ensure ANDROID_HOME points to your Android SDK (e.g. /opt/android-sdk or ~/Android/Sdk)
export ANDROID_HOME=/path/to/android-sdk

# Build debug APK (automatically compiles libmoddy_bridge.so if NDK + CMake are installed)
./gradlew :androidApp:assembleDebug --no-daemon

# Force-enable native CMake JNI bridge compilation (fails fast if NDK/CMake are missing)
./gradlew :androidApp:assembleDebug -PenableNativeBridge=true --no-daemon
```
Output APK:
`androidApp/build/outputs/apk/debug/androidApp-debug.apk`

### Verify Desktop Build & Tests (Unchanged)
```bash
./gradlew :desktopApp:compileKotlin :shared:jvmTest --no-daemon
```

---

## 3. External Native Runtime Dependencies Needed for End-to-End Gameplay

This repository intentionally avoids committing large prebuilt `.so` binaries or 80+ MB OpenJDK tarballs directly into Git. To execute full Minecraft Java Edition rendering end-to-end on a physical `arm64-v8a` Android device, supply the following open-source native artifacts:

1. **Compile `libmoddy_bridge.so` (Included C++ Source)**
   - Install Android NDK (`ndk;27.x`) and `cmake;3.22.1` via `sdkmanager`, then build with `-PenableNativeBridge=true`.
   - Produces `libmoddy_bridge.so` inside the APK's `lib/arm64-v8a/`.

2. **Android Bionic OpenJDK (`arm64-v8a`) Runtime Tarballs**
   - Desktop Adoptium builds link against `glibc` and will NOT load on Android (`bionic` libc).
   - Provide bionic-built OpenJDK 8 / 17 / 21 tarballs (e.g., from [PojavLauncherTeam/android-openjdk-build-multiarch](https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases)) either:
     - Automatically downloaded by `AndroidRuntimeManager` (or overridden in `filesDir/.ModdyLauncher/jre/runtime_sources.json`), or
     - Extracted manually into `<app filesDir>/.ModdyLauncher/jre/<major>-jre/` so `lib/jli/libjli.so` exists.

3. **OpenGL ES Translation Renderer (`arm64-v8a`)**
   - Place one or more prebuilt renderer shared libraries in `androidApp/src/main/jniLibs/arm64-v8a/` (or `<app filesDir>/.ModdyLauncher/android_runtime_libs/arm64-v8a/`):
     - **GL4ES:** `libgl4es_114.so` (from [PojavLauncherTeam/gl4es-114-extra](https://github.com/PojavLauncherTeam/gl4es-114-extra))
     - **ANGLE:** `libEGL_angle.so` + `libGLESv2_angle.so`
     - **MobileGL / Zink:** `libmobileglues.so` (or Mesa Zink + Turnip/Vulkan ICD)

4. **Android LWJGL 3 + GLFW Bridge Native Libraries (`arm64-v8a`)**
   - Place Android-compiled LWJGL 3 binaries (`liblwjgl.so`, `liblwjgl_opengl.so`, `liblwjgl_stb.so`, `libopenal.so`) and an Android `libglfw.so` stub wired to `moddy_bridge_get_native_window()` / `moddy_bridge_poll_event()` (exported in `moddy_bridge.h`) into `androidApp/src/main/jniLibs/arm64-v8a/` or `<app filesDir>/.ModdyLauncher/android_runtime_libs/arm64-v8a/`.
   - Standard desktop LWJGL JAR natives target X11/Wayland and must be shadowed by the Android `arm64-v8a` LWJGL bridge.

5. **Recommended Future Production Hardening**
   - Isolate `GameActivity` in a dedicated `android:process=":game"` process with a `Binder`/`LocalSocket` console log stream so a native JVM/SIGSEGV crash inside Minecraft cannot terminate the main launcher UI process.
   - Add pure-Kotlin/Java XZ decompressor (e.g., `org.tukaani:xz`) so `.tar.xz` runtimes extract uniformly even on older Android devices whose system `toybox tar` lacks `-J` support.

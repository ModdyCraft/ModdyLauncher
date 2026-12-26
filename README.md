# ModdyLauncher `v1.2.0`

An open-source, lightweight **Minecraft Desktop Launcher** built with **Kotlin Multiplatform** and **Compose Multiplatform** for **Windows**, **Linux**, and **macOS** — featuring an **Epic Games Launcher-inspired** interface, `#FF7719` orange theme with circular color picker, modern modloader tooling, optional sandboxed launches, and a Modrinth-inspired 3D skin library.

> **Heads-up:** ModdyLauncher is a hobby project built by its creator alongside an AI coding agent. Feedback, ideas, and contributions are always welcome!

- **Website:** [moddycraft.github.io/ModdyLauncher-Web](https://moddycraft.github.io/ModdyLauncher-Web/)
- **Discord:** [discord.gg/7as4nD5aU6](https://discord.gg/7as4nD5aU6)
- **Downloads:** [GitHub Releases](https://github.com/ModdyCraft/ModdyLauncher/releases)

---

## What's New in `v1.2.0`

### Built-In CurseForge & Improved Content Discovery
- **Zero-Config CurseForge in Official Releases:** Official CI builds inject `CURSEFORGE_API_KEY` at compile time so users can browse and download CurseForge mods/modpacks out of the box (with a graceful Settings / `local.properties` fallback for forks and source builds).
- **Duplicate Install Prevention & Hide Installed:** Persisted per-instance resource metadata (`.moddy_resources.json`), project/slug/filename matching across Mods, Shaders, Resource Packs, and Datapacks, a **Hide installed** toggle, browser-style installed resource cards, and numbered pagination with auto-scroll.

### 3D Skin Library, Offline/Local Injection & Mojang Uploads
- **Play with Selected Skin Offline & Online:** Selected local or bundled skins are applied in-game automatically via `LocalSkinInjector` (auto-managed resource pack + official-account cache priority override) without needing an online upload.
- **Official Account Uploads & Default Skin Reset:** Fixed Mojang multipart skin uploads, added persisted skin selection, inline renaming for saved skins, a **Default Skin** reset button (Steve/Alex offline; official Microsoft skin online), and automatic Gradle indexing of any `.png` dropped into `shared/src/commonMain/resources/skins/`.

### `#FF7719` Theme, Circular Color Picker, Window & Console Polish
- **Orange Theme & Circular Color Picker:** Set `#FF7719` as the default primary accent, streamlined Personalization into two compact cards, added a **`+ Add color`** button opening an interactive HSV **Circular Color Picker** dialog, and persisted up to **3 Recent Colors** (FIFO).
- **Centered Startup & Strict 2-State Window Toggle:** Launcher opens centered on screen and cleanly toggles **Windowed ↔ Maximized** while restoring exact `(x, y, width, height)` geometry.
- **Animated Sidebar Head & Non-Blocking Console:** Replaced the static sidebar icon with the cursor-tracking `TrackingSkinHead`; redesigned the embedded Console with a responsive 2-row control bar, **Full Window** mode, **Export Log**, and running-only navigation lock.

### Cross-Platform RAM Optimizations & macOS Packaging
- **Lower Memory Footprint (Linux, Windows, macOS):** Byte-bounded **24 MiB / 96-entry** `BitmapLruCache`, Skia downscaling (`128px` / `256px`), **64 MiB** SHA-256 disk cache (`<launcher>/cache/images`), removed unbounded Ktor `HttpCache`, capped console buffers (**1,000** active / **250** stopped lines), `DisposableEffect` ViewModel cleanup, and tuned cross-platform `jvmArgs` (`-Xms32m`, `-Xmx256m`, G1GC).
- **macOS Support & Versioned Release Artifacts:** Added `macOS` packaging (`bundleID`, `dockName`, HiDPI `infoPlist`, `.dmg` + portable `.tar.gz` for **Apple Silicon `arm64`** and **Intel `x64`**), Linux JRE downloader fix, single-source-of-truth versioning (`appVersion=1.2.0` in `gradle.properties`), and versioned artifact filenames (`ModdyLauncher-<version>-<os>-<arch>.<ext>`) across all platforms.

---

## Core Features

- **Modern Shell & Personalization:** Collapsible sidebar with cursor-tracking head, unified global search, Discover hero hub, Library (Grid/List views), `#FF7719` orange theme + circular color wheel + max-3 recent colors, OLED Black mode, Compact mode, Reduce Motion, and Factory Reset.
- **Multi-Loader Instance Manager:** **Vanilla**, **Fabric**, **Forge**, **NeoForge**, and **Quilt** (including 1.20+, 26.1+, Java 25 detection, and beta builds), Repair Instance, one-click Update Loader + resource update checks, and an **embedded selectable Console** tab with Full Window mode and Export.
- **Content Discovery:** Browse Modrinth & CurseForge for **Modpacks**, **Mods**, **Shaders**, **Resource Packs**, and **Datapacks**, with numbered pagination, scoped in-instance browsing, duplicate-install prevention, and modpack version selection.
- **Security & Sandbox Mode:** Optional OS-level isolation (Linux `bwrap` / `firejail`, Windows Win32 Job Object + isolated profile paths, macOS `sandbox-exec`), instance export/import (`.moddyinst`, `.zip`, `.mrpack`), and official Microsoft OAuth2 sign-in.
- **3D Skin Library, Stats & Diagnostics:** Interactive 3D skin viewer with offline/local injection and Mojang profile uploads, playtime statistics, daily rotating exportable logs (`.zip`/`.log`), native OS file pickers, downloads queue, EN/ES XML i18n, and GitHub auto-updater.

---

## Downloads & Installation

Prebuilt installers and portable archives are available on **[GitHub Releases](https://github.com/ModdyCraft/ModdyLauncher/releases)**:

- **Windows (`x64`):** `ModdyLauncher-<version>-windows-x64.msi` installer and `ModdyLauncher-<version>-windows-x64.zip` portable archive.
- **Linux (`x64`):** `ModdyLauncher-<version>-linux-x64.deb` package (Debian/Ubuntu) and `ModdyLauncher-<version>-linux-x64.tar.gz` portable archive.
- **macOS (`arm64` & `x64`):** `ModdyLauncher-<version>-macos-<arch>.dmg` installer and `ModdyLauncher-<version>-macos-<arch>.tar.gz` portable `ModdyLauncher.app` archive.

> **Unsigned App Notices:**
> - **Windows:** Click **More info** → **Run anyway** if SmartScreen prompts *"Windows protected your PC"*.
> - **macOS:** If Gatekeeper blocks the first launch, right-click `ModdyLauncher.app` → **Open**, or run `xattr -cr /Applications/ModdyLauncher.app`.

> **Optional API Keys (*Settings → General*):**
> - **Modrinth** works out of the box.
> - **CurseForge** works out of the box in official release builds; local/fork builds can set `CURSEFORGE_API_KEY` via environment variable, untracked `local.properties`, or in **Settings → General**.
> - **Microsoft sign-in** ships with a default public Client ID (or supply your own Azure Entra ID App Client ID).

---

## Build & Run from Source

### Prerequisites
- **JDK 21** (required for Gradle and `jpackage`)
- **Windows** (`.msi`): WiX Toolset v3
- **Linux** (`.deb`): `dpkg-deb` and `fakeroot`
- **macOS** (`.dmg`): Xcode Command Line Tools

### Commands

```bash
# Run in development
./gradlew :desktopApp:run

# Run unit tests
./gradlew :shared:jvmTest

# Build versioned portable archive (ModdyLauncher-<version>-<os>-<arch>) for the current OS
./gradlew :desktopApp:packagePortableForCurrentOS

# Build native installer (.msi / .deb / .dmg) for the current OS
./gradlew :desktopApp:packageDistributionForCurrentOS
```

Build outputs are written under `desktopApp/build/compose/binaries/main/`.

---

## Project Structure

- `shared/src/commonMain/kotlin/` — Domain models, repositories, use cases, native file picker, sandbox launcher, activity logger, 3D skin renderer, XML i18n codec, and Compose UI.
- `shared/src/commonMain/resources/i18n/` — `strings_en.xml` (default) and `strings_es.xml` catalogs.
- `desktopApp/` — JVM Desktop entrypoint, tuned `jvmArgs`, and `nativeDistributions` packaging for Windows, Linux, and macOS.

---

## Disclaimer

ModdyLauncher is **an unofficial Minecraft project** and is not affiliated with, approved by, or associated with Mojang Studios or Microsoft. Please support the developers by purchasing an official copy of Minecraft at **[minecraft.net](https://www.minecraft.net/)**.

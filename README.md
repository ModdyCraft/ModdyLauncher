# ModdyLauncher `v1.1.3`

An open-source, lightweight **Minecraft Desktop Launcher** built with **Kotlin Multiplatform** and **Compose Multiplatform** for **Windows**, **Linux**, and **macOS** — featuring an **Epic Games Launcher-inspired** interface, deep personalization, modern modloader tooling, optional sandboxed launches, and an interactive 3D skin viewer/editor.

> **Heads-up:** ModdyLauncher is a hobby project built by its creator alongside an AI coding agent. Feedback, ideas, and contributions are always welcome!

- **Website:** [moddycraft.github.io/ModdyLauncher-Web](https://moddycraft.github.io/ModdyLauncher-Web/)
- **Discord:** [discord.gg/7as4nD5aU6](https://discord.gg/7as4nD5aU6)
- **Downloads:** [GitHub Releases](https://github.com/ModdyCraft/ModdyLauncher/releases)

---

## What's New in `v1.1.3`

### Simplified Skins Library (Modrinth-Inspired)
- Clean, focused skin selector with live 3D preview (removed skin editor/coloring and PNG export).
- Ships with bundled default skins in `shared/src/commonMain/resources/skins/` loaded automatically alongside your account skin and imported PNGs.

### Improved Instance Resource Management
- Fixed duplicate resource installs across **Mods**, **Shaders**, **Resource Packs**, and **Datapacks** with persistent metadata (`.moddy_resources.json`) and project ID / slug / filename matching.
- Added a **Hide installed** toggle in the in-instance browser for Mods, Shaders, Resource Packs, and Datapacks.
- Upgraded installed item rows to match source browser cards (icon, title, author, version/platform badge, summary, with clean fallback for local files).

### Single Source of Truth Versioning
- Project version is now defined once in `gradle.properties` (`appVersion=1.1.3`) and propagated automatically to desktop packaging (`nativeDistributions`) and `AppConfig.APP_VERSION`.

### Cross-Platform RAM & Performance Optimizations (from `v1.1.2`)
Tuned across **Linux**, **Windows**, and **macOS** to keep launcher memory usage low while Minecraft runs in its own JVM:
- **Byte-Bounded Image Cache & Downscaling:** Replaced the entry-only bitmap cache with a **24 MiB / 96-entry LRU cache**, added **Skia downscaling** (128px logos, 256px local icons), deterministic `.use {}` cleanup of native Skia handles, and a **64 MiB SHA-256 disk cache** under `<launcher>/cache/images`.
- **Optimized Default Icon:** Resized bundled `INSTANCE_DEFAULT.png` from 1254×1254 (6 MB decoded RGBA) to **256×256** (0.25 MB decoded — ~24× less RAM).
- **Removed Unbounded HTTP Cache:** Eliminated Ktor's default in-memory `HttpCache` (`CacheStorage.Unlimited()`) and disabled `prettyPrint` on the global `Json` serializer.
- **Capped Console Log Buffers:** Lowered active console retention to **1,000 lines**, trimmed stopped sessions to **250 lines**, capped line length at **2,000 characters**, and reduced per-line list allocations.
- **Transient ViewModel Cleanup:** Added `DisposableEffect` cleanup hooks on `InstanceDetailPanel`, `ModsPanel`, and `ModDetailDialog` to release lists, logs, screenshots, and README HTML when closing panels/dialogs.
- **Tuned JVM Arguments:** Added shared `jvmArgs` in `desktopApp/build.gradle.kts` (`-Xms32m`, `-Xmx256m`, G1GC with `-XX:MaxGCPauseMillis=50`, `-XX:+UseStringDeduplication`, `-XX:MinHeapFreeRatio=15`, `-XX:MaxHeapFreeRatio=35`, periodic concurrent GC, and aggressive `SoftReference` cleanup).

### macOS Support & Packaging
- Added `macOS` packaging configuration to `nativeDistributions` (`bundleID`, `dockName`, `packageVersion`, HiDPI `infoPlist`, optional `icon.icns`, and `TargetFormat.Dmg`).
- Verified macOS paths (`~/Library/Application Support`), Adoptium JRE detection (`mac` / `aarch64` / `x64`), `sandbox-exec` wrapper, `osascript` native file picker, and `.dmg` updater handling.
- Added a `build-macos` GitHub Actions matrix job (`macos-latest` for **Apple Silicon `arm64`** and `macos-15-intel` for **Intel `x64`**) to [release.yml](.github/workflows/release.yml).

---

## Core Features

- **Modern Shell & Personalization:** Collapsible sidebar, unified global search, Discover hero hub, Library (Grid/List views), Accent color picker, OLED Black mode, Compact mode, UI scaling, Reduce Motion, and Factory Reset.
- **Multi-Loader Instance Manager:** **Vanilla**, **Fabric**, **Forge**, **NeoForge**, and **Quilt** (including 1.20+, 26.1+, Java 25 detection, and beta builds), Repair Instance, one-click Update Loader + resource update checks, and an **embedded selectable Console** tab.
- **Content Discovery:** Browse Modrinth & CurseForge for **Modpacks**, **Mods**, **Shaders**, **Resource Packs**, and **Datapacks**, with scoped in-instance browsing and modpack version selection.
- **Security & Sandbox Mode:** Optional OS-level isolation (Linux `bwrap` / `firejail`, Windows Win32 Job Object + isolated profile paths, macOS `sandbox-exec`), instance export/import (`.moddyinst`, `.zip`, `.mrpack`), and official Microsoft OAuth2 sign-in.
- **3D Skins, Stats & Diagnostics:** Interactive 3D skin viewer/editor, playtime statistics, daily rotating exportable logs (`.zip`/`.log`), native OS file pickers, downloads queue, EN/ES XML i18n, and GitHub auto-updater.

---

## Downloads & Installation

Prebuilt installers and portable archives are available on **[GitHub Releases](https://github.com/ModdyCraft/ModdyLauncher/releases)**:

- **Windows:** `.msi` installer and portable `.zip` archive (`x64`).
- **Linux:** `.deb` package (Debian/Ubuntu) and portable `.tar.gz` archive (`x64`).
- **macOS:** `.dmg` installer and portable `ModdyLauncher.app` `.tar.gz` archive (**Apple Silicon `arm64`** and **Intel `x64`**).

> **Unsigned App Notices:**
> - **Windows:** Click **More info** → **Run anyway** if SmartScreen prompts *"Windows protected your PC"*.
> - **macOS:** If Gatekeeper blocks the first launch, right-click `ModdyLauncher.app` → **Open**, or run `xattr -cr /Applications/ModdyLauncher.app`.

> **Optional API Keys (*Settings → General*):**
> - **Modrinth** works out of the box.
> - **CurseForge** requires a free API key from [console.curseforge.com](https://console.curseforge.com).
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

# Build portable distributable for the current OS
./gradlew :desktopApp:createDistributable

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

# ModdyLauncher `v1.1.9`

An open-source, lightweight **Minecraft Desktop Launcher** built with **Kotlin Multiplatform** and **Compose Multiplatform** for **Windows**, **Linux**, and **macOS** — featuring an **Epic Games Launcher-inspired** interface, deep personalization, modern modloader tooling, optional sandboxed launches, and a Modrinth-inspired 3D skin library.

> **Heads-up:** ModdyLauncher is a hobby project built by its creator alongside an AI coding agent. Feedback, ideas, and contributions are always welcome!

- **Website:** [moddycraft.github.io/ModdyLauncher-Web](https://moddycraft.github.io/ModdyLauncher-Web/)
- **Discord:** [discord.gg/7as4nD5aU6](https://discord.gg/7as4nD5aU6)
- **Downloads:** [GitHub Releases](https://github.com/ModdyCraft/ModdyLauncher/releases)

---

## What's New in `v1.1.9`

### Built-In CurseForge Support (Build-Time Secret Injection) (`v1.1.9`)
- **Zero-Config CurseForge in Official Builds:** Official CI builds inject `CURSEFORGE_API_KEY` at compile time so users can browse and download CurseForge mods/modpacks out of the box without configuring a token.
- **Graceful Fallback for Forks & Developers:** Source builds without `CURSEFORGE_API_KEY` fall back cleanly to the optional CurseForge API key field in **Settings → General** (or can supply `CURSEFORGE_API_KEY` via environment variable or untracked `local.properties`).

### Strict 2-State Window Toggle & Color Picker Modal + Recent Colors (`v1.1.8`)
- **Strictly 2-State Window Toggle:** Removed competing OS/AWT window states so the window control reliably alternates between **Windowed** and **Maximized** while saving and restoring your exact windowed `(x, y, width, height)` geometry.
- **Visible `+ Add color` Button & Circular Color Picker Dialog:** Added a prominent **`+` ("Add color")** button right beside the accent presets in Personalization that opens the interactive HSV **Circular Color Picker** dialog.
- **Persisted Recent Colors (Max 3 FIFO):** Confirmed custom colors are saved in a separate **Recent Colors** row (persisted across restarts) with a strict limit of 3 entries — adding a 4th automatically removes the oldest.

### Window Controls, Console Polish, `#FF7719` Theme & Skin Priority (`v1.1.7`)
- **Non-Blocking Console & 2-Row Toolbar:** Navigation only locks while the game is actively running on the Console tab; polished into a clean 2-row responsive control bar with smooth animations.
- **`#FF7719` Orange Theme:** Updated default primary accent to exact `#FF7719` and refined UI animations across panels and tabs.
- **Local Skin Priority & Default Skin Button:** Selected local/bundled skins are prioritized in-game even for official Microsoft accounts, and the **Default Skin** button resets cleanly to Steve/Alex (offline) or your official Microsoft account skin (online).

### Local/Offline Skins, Upload Fix, Renaming & Console/Window Upgrades (`v1.1.6`)
- **Offline & Local Skin Injection:** Selected local or bundled skins are automatically applied in-game on launch via an auto-managed resource pack (`ModdyLauncher_LocalSkin.zip`) without needing an online Mojang upload.
- **Fixed Mojang Skin Upload:** Fixed the duplicate Ktor multipart `Content-Disposition` header that caused HTTP 400 errors when uploading skins to official Minecraft accounts, and added actionable error logging.
- **Skin Renaming & Auto-Indexed Default Skins:** Rename manually added skins directly in the Skins screen; drop any 64×64 `.png` skin into `shared/src/commonMain/resources/skins/` and Gradle auto-indexes it.

### Stability & Audit Fixes (`v1.1.5`)
- **Locale-Independent Byte Formatting:** Pinned `ByteFormatter.format()` to `Locale.US` so size formatting and tests behave consistently across non-US OS locales.
- **Windows `.offline_bypass` Overwrite Fix:** Cleared `dos:hidden` before overwriting an existing `.offline_bypass` file on Windows to prevent `AccessDeniedException`.
- **Pagination Unicode & UI Copy Polish:** Restored proper ellipsis (`…`) and separator (`·`) glyphs in global/scoped catalog pagination and updated EN/ES skin library labels.

### Official Skin Uploads, Persisted Selection & Animated Sidebar Head (`v1.1.4`)
- **Apply Skins to Minecraft Account:** Upload your selected skin directly to your official Minecraft profile (`CLASSIC` or `SLIM`) via Minecraft Services from the Skins screen, with selection persisted across restarts.
- **Cursor-Tracking Sidebar Head:** Replaced the static sidebar launcher icon with an animated Minecraft head (`TrackingSkinHead`) that smoothly tracks your cursor across the entire launcher window via lightweight shared pointer state.
- **Numbered Pagination & Auto-Scroll:** Added direct page-number navigation and automatic scroll-to-top in both the global **Browse** catalog and the in-instance content browser.

### Simplified Skins Library & Resource Deduplication (`v1.1.3`)
- Clean, Modrinth-inspired skin selector with live 3D preview and bundled default skins in `shared/src/commonMain/resources/skins/` (removed the legacy skin editor/coloring and PNG export).
- Fixed duplicate resource installs across **Mods**, **Shaders**, **Resource Packs**, and **Datapacks** with persistent per-instance metadata (`.moddy_resources.json`), a **Hide installed** toggle, and browser-style installed resource cards.
- Centralized versioning as a single source of truth in `gradle.properties` (`appVersion=1.1.9`), automatically propagated to `nativeDistributions` and `AppConfig.APP_VERSION` via generated `moddy-version.txt`.

### Cross-Platform RAM Optimizations, Linux JRE Fix & macOS Support (`v1.1.1`–`v1.1.2`)
- **Linux JRE Downloader Fix:** Made Adoptium `Binary.installer` nullable so Linux JRE tar.gz releases without installer metadata deserialize cleanly.
- **RAM & Performance Optimizations:** Byte-bounded **24 MiB / 96-entry** `BitmapLruCache`, Skia downscaling (`128px` logos / `256px` local icons), **64 MiB** SHA-256 disk cache (`<launcher>/cache/images`), 256×256 bundled default icon, removed unbounded Ktor `HttpCache`, capped console buffers (**1,000** active / **250** stopped lines), `DisposableEffect` ViewModel cleanup hooks, and tuned cross-platform `jvmArgs` (`-Xms32m`, `-Xmx256m`, G1GC).
- **macOS Support & Packaging:** Added `macOS` configuration in `desktopApp/build.gradle.kts` (`bundleID`, `dockName`, HiDPI `infoPlist`, optional `icon.icns`, `TargetFormat.Dmg`) and a `build-macos` GitHub Actions matrix (`macos-latest` `arm64` + `macos-15-intel` `x64`) in [release.yml](.github/workflows/release.yml).

---

## Core Features

- **Modern Shell & Personalization:** Collapsible sidebar with cursor-tracking head, unified global search, Discover hero hub, Library (Grid/List views), Accent color picker, OLED Black mode, Compact mode, UI scaling, Reduce Motion, and Factory Reset.
- **Multi-Loader Instance Manager:** **Vanilla**, **Fabric**, **Forge**, **NeoForge**, and **Quilt** (including 1.20+, 26.1+, Java 25 detection, and beta builds), Repair Instance, one-click Update Loader + resource update checks, and an **embedded selectable Console** tab.
- **Content Discovery:** Browse Modrinth & CurseForge for **Modpacks**, **Mods**, **Shaders**, **Resource Packs**, and **Datapacks**, with numbered pagination, scoped in-instance browsing, duplicate-install prevention, and modpack version selection.
- **Security & Sandbox Mode:** Optional OS-level isolation (Linux `bwrap` / `firejail`, Windows Win32 Job Object + isolated profile paths, macOS `sandbox-exec`), instance export/import (`.moddyinst`, `.zip`, `.mrpack`), and official Microsoft OAuth2 sign-in.
- **3D Skin Library, Stats & Diagnostics:** Interactive 3D skin viewer with Mojang profile uploads, playtime statistics, daily rotating exportable logs (`.zip`/`.log`), native OS file pickers, downloads queue, EN/ES XML i18n, and GitHub auto-updater.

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

# ModdyLauncher `v1.3.16`

An open-source, lightweight **Desktop-only Minecraft Launcher** built with **Kotlin** and **Compose Multiplatform (JVM Desktop)** exclusively for **Windows**, **Linux**, and **macOS** — featuring a clean Modrinth-inspired interface, `#FF7719` orange accent with `System` / `Light` / `Dark` themes, mandatory two-step auto-updates, autonomous JSON storage, native `.moddyinst` OS integration, modern modloader tooling, optional sandboxed launches, Discord Rich Presence, and a 3D skin library.

> **Heads-up:** ModdyLauncher is a hobby project built by its creator alongside an AI coding agent. Feedback, ideas, and contributions are always welcome!

- **Website:** [moddycraft.github.io/ModdyLauncher-Web](https://moddycraft.github.io/ModdyLauncher-Web/)
- **Discord:** [discord.gg/fdZdz5Yfc](https://discord.gg/fdZdz5Yfc)
- **Downloads:** [GitHub Releases](https://github.com/ModdyCraft/ModdyLauncher/releases)

---

## What's New in `v1.3.0`

### Mandatory Two-Step Auto-Updater (`:autoupdater`)
- **Automatic Mandatory Splash Updates:** Detects newer GitHub Releases on startup, automatically downloads the OS/architecture portable archive with localized progress (blocking skip/cancel while staying offline-resilient if unreachable), hands off to the detached `autoupdater` helper, and exits cleanly.
- **Standalone Self-Updating `autoupdater`:** Bundled & SHA-256 self-updated on startup; waits for the launcher PID to exit, verifies SHA-256, stages extraction, replaces app binaries without touching user data (`profiles/`, `settings.json`, `accounts.json`, `languages/`, `cache/`), deletes the downloaded archive on success, logs to `updater/update.log`, and relaunches ModdyLauncher.

### Zero-SQLite Autonomous Storage & Auto-Discovery
- **Removed SQLDelight, `sqlite-jdbc`, `db.db`, and `java.sql`:** Reduced packaged distribution sizes by ~10+ MB and unified active user state directly over `accounts.json`.
- **Self-Contained `profiles/<slug>/instance.json`:** Readable, sanitized folder names (`my-survival`, `my-survival-2`) with full backward compatibility for legacy folders, automatic on-disk instance discovery, and resurrection-proof Windows deletion quarantine.

### Native `.moddyinst` OS Integration & Single-Instance IPC
- **Double-Click `.moddyinst` Files:** Native OS file associations with the launcher icon on Windows, Linux, and macOS (plus no-admin user-level registration in Settings for portable builds).
- **Single-Instance Forwarding & 1-Click Import:** Opening `.moddyinst` forwards the package to the already-running launcher via loopback IPC and opens a preloaded **Import Instance** modal.

### Modrinth-Inspired Flat UI, Themes & Responsive Desktop Polish
- **Flat Charcoal & Light Palettes + `#FF7719` Orange Accent:** Selectable `System`, `Light`, and `Dark` theme cards with real-time OS theme sync, auto-collapsing icon-only sidebar (`< 1100.dp`) with flash-free hover animations, Back/Forward breadcrumbs, and a **Continue** recently-played worlds strip.
- **Unified Floating-Card Modals & Single-Page New Instance:** Redesigned Global Settings and Instance Settings with shared floating cards (`1040×920.dp`) and toggleable `12.dp` backdrop blur, a clean single-page **New Instance** screen, full-page in-app **Project Detail** views, a global **Screenshots** gallery, and a built-in instance **Files** browser.
- **100% EN/ES Localization & UTF-8 Cleanliness:** Full EN/ES i18n parity, zero mojibake, vector navigation chevrons, and cross-platform UTF-8 enforcement.

### Instant Splash Preloading, Hardware Safety & Reliability
- **Zero Fake Delays & Parallel Boot:** Preloads instances, recent/per-instance worlds, disk summaries, Minecraft release versions, and Adoptium JREs in parallel via `StartupPreloadCache` (`4s` offline timeouts) for zero post-splash flicker.
- **OS-Safe Tiered RAM Allocation:** Shared `RamAllocationSlider` in Global and Per-Instance settings reserving OS headroom and clamping loaded settings & `-Xmx`/`-Xms` launch flags.
- **Discord Rich Presence, Crash Diagnostics & Backups:** Pure Kotlin/JVM Discord IPC, automated `CrashReportAnalyzer` console banners, timestamped `.zip` instance backups, CurseForge required dependency resolution, and EWMA download speed/ETA tracking.

### Highlights from `v1.2.0`
- **Zero-Config CurseForge in Official Releases:** Official CI builds inject `CURSEFORGE_API_KEY` at compile time so users can browse and download CurseForge mods/modpacks out of the box (with a graceful Settings / `local.properties` fallback for forks and source builds).
- **Duplicate Install Prevention & Hide Installed:** Persisted per-instance resource metadata (`.moddy_resources.json`), project/slug/filename matching across Mods, Shaders, Resource Packs, and Datapacks, a **Hide installed** toggle, browser-style installed resource cards, and numbered pagination with auto-scroll.
- **3D Skin Library & Offline/Local Injection:** Selected local or bundled skins are applied in-game automatically via `LocalSkinInjector`, with Mojang multipart uploads, inline renaming, and Default Skin reset.
- **`#FF7719` Theme, Circular Color Picker & Cross-Platform Optimizations:** `#FF7719` default accent, interactive HSV Circular Color Picker + max-3 FIFO recent colors, centered 2-state Windowed/Maximized toggle, cursor-tracking `TrackingSkinHead`, memory-bounded image caches, and macOS/Linux/Windows versioned packaging (`appVersion=1.2.9`).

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

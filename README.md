# ModdyLauncher `v1.2.27`

An open-source, lightweight **Minecraft Desktop Launcher** built with **Kotlin Multiplatform** and **Compose Multiplatform** for **Windows**, **Linux**, and **macOS** — featuring a clean Modrinth-inspired interface, `#FF7719` orange accent with `System` / `Light` / `Dark` themes, modern modloader tooling, optional sandboxed launches, Discord Rich Presence, and a 3D skin library.

> **Heads-up:** ModdyLauncher is a hobby project built by its creator alongside an AI coding agent. Feedback, ideas, and contributions are always welcome!

- **Website:** [moddycraft.github.io/ModdyLauncher-Web](https://moddycraft.github.io/ModdyLauncher-Web/)
- **Discord:** [discord.gg/7as4nD5aU6](https://discord.gg/7as4nD5aU6)
- **Downloads:** [GitHub Releases](https://github.com/ModdyCraft/ModdyLauncher/releases)

---

## What's New in `v1.2.27`

### Mandatory Two-Step Auto-Updater (`:autoupdater`)
- **Automatic Mandatory Splash Updates:** Detects newer GitHub Releases on startup, automatically downloads the OS/architecture portable archive with localized progress (blocking skip/cancel while still remaining offline-resilient if unreachable), hands off to the detached `autoupdater` helper, and exits cleanly.
- **Standalone Self-Updating `autoupdater`:** Waits for the launcher PID to exit, verifies SHA-256, stages extraction, replaces app binaries without touching user data (`profiles/`, `settings.json`, `accounts.json`), deletes the downloaded archive on success, logs to `logs/updater.log`, and relaunches ModdyLauncher.

### Highlights from `v1.2.26`

### Unified Instance & Global Settings Modal Design
- **Shared Floating-Card Settings Architecture:** Extracted `SettingsModalNavItem` and `SettingsModalCard` so Global Settings and Instance Settings share identical floating rounded sidebar/content cards, `#FF7719` left active indicator bars, equal-width icon action buttons, and clean bottom footer alignment across Light and Dark themes.

### Highlights from `v1.2.25`

### Flash-Free Sidebar Hover Transitions
- **Fixed Black Flash on Hover Exit:** Switched all sidebar button hover animations from `Color.Transparent` color interpolation to alpha-only fades (`ModdyColors.SurfaceHover.copy(alpha = hoverAlpha)`), eliminating the dark flash in both Dark and Light themes.

### Highlights from `v1.2.24`

### Unified Single-Page New Instance Screen
- **No Internal Sidebar or Tabs:** Redesigned `New instance` into a single, breathable, scrollable page matching the Instance Detail aesthetic—featuring an inline clickable icon + name header, horizontal `#FF7719` mod loader pills, version/loader selectors, the safe-capped RAM slider, a collapsed-by-default Advanced section, and a sticky summary footer.

### Highlights from `v1.2.23`

### Crisp Per-Item Sidebar Hover Tracking
- **Fixed Stuck/Lagged Sidebar Hover Highlights:** Removed duplicate `hoverable` + `clickable` `InteractionSource` stacking and switched every sidebar item to isolated `PointerEventType.Enter` / `Exit` state with smooth per-item `animateColorAsState` fades.

### Highlights from `v1.2.22`

### Splash Screen Status Alignment Fix
- **Clean Two-Line Boot Status:** Stacked the primary status label and secondary task checklist (`Instances • Worlds • Versions • Updates`) cleanly below the progress bar so they never collide or wrap awkwardly.

### Highlights from `v1.2.21`

### Instant Worlds, Versions & JRE Preloading During Splash
- **Shared `StartupPreloadCache`:** The splash screen now preloads all recent worlds/saves, per-instance world lists, readiness flags, disk summaries, parsed Minecraft release versions, and available JRE runtimes in parallel on `Dispatchers.IO` (offline-safe with `4s` timeouts).
- **Zero Post-Splash Flicker:** `HomeViewModel` and `InstanceEditorViewModel` consume the cached snapshot immediately on frame 1 without duplicate scans or loading delays.

### Highlights from `v1.2.20`

### Clean Empty-State Startup & Resurrection-Proof Instance Deletion
- **Zero Default/Seed Instances:** Removed the unused `hasCreatedLegacyTest` flag and confirmed zero seed/fallback instance creation logic exists anywhere—an empty `profiles/` directory stays empty until you create or import an instance.
- **Locked-Folder Quarantine on Windows:** If a file inside a deleted instance is momentarily locked on Windows, the folder is tombstoned (`.moddy_deleted`) and quarantined to a hidden `.deleted-*` folder so auto-discovery never resurrects it.

### Highlights from `v1.2.19`

### Parallel Offline-Resilient Splash Screen & Instance Preloading
- **Zero Fake Delays & Parallel Boot:** Removed all cosmetic `delay(...)` calls; the splash screen now preloads local instances, syncs the Mojang manifest, and checks GitHub updates in parallel with a `4s` offline timeout fallback.
- **Instant Home Library & Localized Boot Status:** `HomeViewModel` immediately reuses the preloaded instance cache without rescanning `profiles/`, and all splash messages now follow the user's selected EN/ES language.

### Highlights from `v1.2.18`

### Crisp Unblurred Browse Install Modal
- **Fixed Modal Blur Layering:** Moved the Browse resource/modpack Install modal into a top-level Compose `Dialog` outside the blurred app shell so only the backdrop blurs and the modal itself stays 100% sharp.

### Highlights from `v1.2.17`

### Permanent Instance Deletion Fix & Atomic Settings Persistence
- **Fixed Instance Resurrection on Delete:** Resolved a bug where deleting any instance with Minecraft files (`mods/`, `saves/`, `options.txt`) only removed `instance.json` before auto-discovery ran, immediately recreating the instance and blocking folder deletion.
- **Atomic `settings.json` Writes:** Hardened `SettingsRepositoryImpl` to use atomic UTF-8 `Files.move` so `hasCreatedLegacyTest` and all preferences persist reliably across restarts.

### Highlights from `v1.2.16`

### OS-Safe RAM Allocation Cap & Automatic Launch Clamping
- **Tiered Safe Maximum RAM:** Both Global and Per-Instance RAM sliders now reserve headroom for the OS (1 GB on `<= 4 GB`, 2 GB on `5–8 GB`, and `min(total - 3/4 GB, 75%)` on `> 8 GB` systems) with clear helper labels.
- **Safe Clamping on Load & Launch:** Previously saved configs exceeding the safe cap are automatically clamped when loaded and when building `-Xmx`/`-Xms` launch arguments.

### Highlights from `v1.2.15`

### SQLite / SQLDelight Removal & Lean JSON Storage
- **Zero SQL Dependencies:** Completely removed SQLDelight, `sqlite-jdbc`, `db.db`, and the `java.sql` runtime module from packaged desktop builds (~10+ MB smaller distributions).
- **Unified Account-Backed `UserRepository`:** `AccountBackedUserRepository` now reads and writes active user state directly through `accounts.json` (`AccountRepository`), eliminating duplicate storage.

### Highlights from `v1.2.14`

### First-Run Legacy Persistence, Global RAM Slider & Login Discord Link
- **One-Time Legacy Setup (`hasCreatedLegacyTest`):** Persisted a first-run flag in `settings.json` so deleted legacy instances (such as `"Legacy Test"`) are never recreated on restart.
- **Unified Global RAM Slider:** Replaced the global RAM selector in Launcher Settings with a shared `RamAllocationSlider` matching Per-Instance Settings (system-aware min/max, steps, warning threshold, and MB readout).
- **Login Screen Discord Link:** Added a clean footer link to the ModdyLauncher Discord community (`https://discord.gg/fdZdz5Yfc`) on the Sign-In screen.

### Highlights from `v1.2.13`

### Native `.moddyinst` File Association, Single-Instance IPC & 1-Click Import
- **Native OS Integration:** Associated `.moddyinst` files (`application/x-moddyinst`) with ModdyLauncher's icon on Windows, Linux, and macOS, plus a user-level **Register `.moddyinst`** button in Settings → Advanced for portable installs (no admin required).
- **Single-Instance Double-Click Open:** Double-clicking a `.moddyinst` file opens the launcher (or forwards the file and focuses the already-running window via loopback IPC) and immediately displays a preloaded **Import Instance** modal with version, loader, mod count, and size details.

### Highlights from `v1.2.12`

### Self-Contained `instance.json` Storage, Readable Folders & Auto-Discovery
- **Portable Folder-Autonomous Instances:** Replaced `.db` dependency for instances with self-contained `instance.json` manifests inside each profile folder (with automatic one-time migration from legacy `db.db`).
- **Clean Readable Folder Names:** New instances use sanitized, collision-safe folder names (`my-survival`, `my-survival-2`) while keeping full backward compatibility with legacy numeric folders (`profiles/1`, `profiles/2`).
- **Automatic Instance Detection:** Any real Minecraft folder in `profiles/` missing metadata is automatically discovered, inferred (loader, version, name), and registered with its own `instance.json`.

### Highlights from `v1.2.11`

### Sidebar Hover Polish & Global UTF-8 Encoding Cleanup
- **Clean Sidebar Hover States:** Fixed hover artifacts and clipping on all sidebar buttons, quick-access instances, and top bar controls across both Dark and Light themes.
- **Zero Mojibake & Vector Navigation Icons:** Replaced all double-encoded UTF-8 symbols across 18 files with explicit Unicode escapes and Compose vector icons (`ChevronLeft` / `ChevronRight`), and enforced UTF-8 across Gradle compile, test, and desktop runtime tasks.

### Highlights from `v1.2.10`

### Larger Settings Modals & System / Light / Dark Theme Cards
- **Expanded Modal Proportions:** Global Settings and Instance Settings modals now use up to `86%` of available window height (`max 920.dp`) and `92%` width (`max 1040.dp`) for a more breathable layout with internal scrolling.
- **Theme Card Selector (`System`, `Light`, `Dark`):** Removed the accent color picker in favor of a clean 3-card theme switcher with live visual previews, real-time theme switching, OS theme detection, and persistence across restarts.

### Highlights from `v1.2.9`

### Clean Architecture Refactoring & Naming Standardization
- **SRP Modularization:** Split large UI and data files (`InstanceDetailPanel`, `SettingsPanel`, `ModsPanel`, `HomeScreen`, `ModCatalogRepositoryImpl`) into focused, maintainable modules and removed orphaned legacy views (`ModDetailDialog`, `HeroCarousel`, `BrowseResourcesContent`).
- **Unified Moddy Naming:** Migrated `presentation/components/epic/` → `presentation/shell/` (`AppSidebar`, `AppTopBar`, `LibraryScreen`) and standardized all legacy `L4D*` design-system symbols to `Moddy*` (`ModdyTheme`, `ModdyColors`, `ModdyButton`, `ModdyIcons`, `ModdyI18n`).

### Highlights from `v1.2.8`

### Modal Sizing, Backdrop Blur, Tab Accuracy & i18n Polish
- **Balanced Modal Sizing & Backdrop Blur:** Constrained Global Settings, Instance Settings, and Install Project modals to clean centered max bounds (`920×680.dp` / `620×620.dp`) with a smooth `12.dp` backdrop blur + dark scrim (toggleable in Appearance settings).
- **Accurate `Console` & `Logs` Tabs + 100% EN/ES Parity:** Fixed swapped Console/Logs tab labels and audited all 599 EN/ES translation keys (zero duplicates, zero missing keys).

### Highlights from `v1.2.7`

### Modrinth Layout + `#FF7719` Orange Accent, Full-Page Project Views & Categorized Settings
- **Flat Charcoal + `#FF7719` Orange Identity:** Borderless `#16181C` / `#1B1E22` / `#22252A` / `#2A2E35` surfaces paired exclusively with `#FF7719` orange accents, active pills, switches, and primary buttons.
- **Full-Page In-App Project Details:** Clicking any mod, modpack, shader, resource pack, or datapack opens a spacious in-app detail page (`Description`, `Versions`, `Links`) directly inside the main stage instead of a popup modal.
- **Categorized Instance & Global Settings Modals:** Modrinth-style grouped left sidebar (`General`, `Installation`, `Troubleshooting`, `Isolation / Sandbox`, `Java & Memory`, `Window`, `Launch Hooks`, `Synchronization`) with Java auto-detect, content list copy, and debug `.zip` export.

### Highlights from `v1.2.6`

### Modrinth App Visual Identity Overhaul
- **Flat, Borderless Charcoal & Modrinth Green (`#1BD96A`):** Replaced wireframe borders and `#FF7719` orange accents with `#16181C` canvas, `#111316` rail, `#22252A` flat cards, `#2A2E35` hover surfaces, and `#1BD96A` primary actions.
- **Decluttered Top Bar, Instance Header & Logs:** Minimal Back/Forward + Breadcrumb + Running Status top bar, clean Instance Header (`Play` + Settings Modal gear + `⋮` overflow menu), 4-tab workspace, sleek borderless Logs view, and flat Add Content / Browse cards.

### Highlights from `v1.2.5`

### Modrinth-Style UI/UX Architecture Overhaul
- **Slim Navigation Rail + Quick-Access Instances:** Top global icons (**Library**, **Browse**, **Skins**, **Screenshots**), middle quick-access instance icons + `+` button, and bottom **Downloads / Settings / Account**—auto-collapsing to a `68.dp` icon-only rail with tooltips below `1100.dp`.
- **History, Breadcrumbs & Running Pill:** Top header now features Back/Forward history navigation, live breadcrumbs, and a clickable running-instance status pill.
- **Continue Strip, Screenshots Gallery, Built-in File Browser & Settings Modal:** Unified Home/Library with a horizontal **Continue** world strip, global **Screenshots** gallery, **Content**-first instance workspace with a built-in **Files** browser tab, and a centered **Settings Modal** overlay.

### Highlights from `v1.2.4`

### Modrinth-Inspired Adaptive Navigation & Browse Overhaul
- **Auto-Collapsing Icon-Only Sidebar:** Automatically collapses into a crisp `68.dp` icon-only rail with hover tooltips and `#FF7719` active bar when the window width is `< 1100.dp`, while respecting your Sidebar Style preference on wider windows.
- **Spacious Browse Layout & Collapsible Filters:** Top-aligned `Filters` sidebar on wide screens, toggleable **Filters** drawer on narrow widths so mod cards span full width, clean `clipToBounds()` + bottom padding above pagination, and streamlined single-CTA Modrinth-style cards (click card for details, crisp `Install` button).
- **Unified EN/ES Catalog Labels:** Localized all Sort and Category filter options so no mixed Spanish/English labels appear.

### Highlights from `v1.2.3`

### Responsive Desktop UI Polish
- **Zero Clipped Buttons or Wrapped Chips:** Upgraded **Browse** tabs, **Skins 3D** header & viewer controls, **Settings → Personalization / Advanced** cards, **Downloads**, **Statistics**, and **Library** with `BoxWithConstraints` breakpoints, `FlowRow` wrapping, `Modifier.weight(1f)` text columns, and `softWrap = false` on all buttons and badges.
- **Formatted About Release Notes:** Replaced raw Markdown in **About → Latest Release Summary** with styled headings, bullet points, inline code/bold formatting, and clickable links.

### Highlights from `v1.2.2`

### Reliability, Crash Diagnostics & UX Polish
- **Automated Crash Diagnostics & Virtualized Console:** Non-zero exits now analyze trailing logs, `crash-reports/*.txt`, and `hs_err_pid*.log` to display actionable crash banners (**Copy Crash Summary** & **Open Crash Report**) inside a virtualized `LazyColumn` console with inline search, **Open Logs**, and **Jump to Bottom**.
- **System-Aware RAM & Java Runtime Detection:** Detects physical host RAM for safe slider limits/warnings, auto-discovers system JDKs/JREs alongside managed Adoptium runtimes, and supports custom per-instance Java binaries.
- **Hardened Downloads, Auth, Backups & Mod Dependencies:** Added SHA-1/SHA-256 checksum verification, HTTP `Range` resume, EWMA speed/ETA, CurseForge & improved Modrinth required dependency resolution, timestamped instance backup/restore use cases, atomic persistence, SQLite WAL mode, persisted window geometry, and instant zero-animation screen navigation.

### Highlights from `v1.2.1`

### Discord Rich Presence (Pure Kotlin/JVM IPC)
- **Cross-Platform Discord IPC Without Native Binaries:** Added a pure Kotlin/JVM Discord IPC v1 client (`DiscordIpcClient` & `DiscordRpcManager`) using JDK `UnixDomainSocketAddress` on Linux/macOS (including Flatpak and Snap socket paths) and Windows Named Pipes (`\\.\pipe\discord-ipc-0..9`), with silent background reconnection and clean shutdown.
- **Dynamic Presence & Modloader Badges:** Displays `"In the launcher"` when browsing and automatically switches to `"Playing <Instance Name>"` / `"Minecraft <Version> (<ModLoader>)"` with loader art assets (`vanilla`, `fabric`, `forge`, `neoforge`, `quilt`) and a ModdyLauncher website button.
- **Settings Toggle & EN/ES i18n:** Added a persisted **Discord Rich Presence** toggle (enabled by default) in **Settings → Personalization** with full English and Spanish localization.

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

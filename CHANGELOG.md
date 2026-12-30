# Changelog

All notable changes to ModdyLauncher are documented in this file.

## [1.3.0] - 2026-12-30

Major release consolidating all improvements from `v1.2.1` through `v1.2.27`:

### Added
- **Mandatory Two-Step Auto-Updater (`:autoupdater`):** Standalone console `autoupdater.jar` bundled & SHA-256 self-updating on startup; automatically downloads compatible OS/architecture portable archives on the splash screen (blocking skip/cancel while staying offline-resilient), waits for PID exit, verifies SHA-256, replaces app binaries without touching user data (`profiles/`, `settings.json`, `accounts.json`, `languages/`, `cache/`), deletes the downloaded archive on success, and relaunches ModdyLauncher.
- **Native `.moddyinst` OS Integration:** Native file associations with the launcher icon on Windows (`.ico`), Linux (`shared-mime-info` + `.desktop`), and macOS (`CFBundleDocumentTypes`), portable user-level registration in Settings (no admin needed), `SingleInstanceBridge` loopback IPC + `main(args)` handling, and a preloaded 1-click `ModdyInstImportModal`.
- **System / Light / Dark Theme Selector:** Added a full `LightPalette`, real-time OS theme sync, and selectable `System` / `Light` / `Dark` theme cards in Settings.
- **Full-Page In-App Project Detail Views (`ProjectDetailPage`):** Mods, modpacks, shaders, resource packs, and datapacks open directly inside the app with breadcrumb history, Description, Versions, and Links tabs instead of external windows or popups.
- **Global Screenshots Gallery & Built-In Instance File Browser:** Added a unified Screenshots gallery with lightbox preview and a profile-rooted **Files** tab inside every instance.
- **Discord Rich Presence & Community Link:** Added native Discord RPC IPC integration and a Discord community link on the Login screen.
- **Crash Diagnostics, Backups & Dependency Resolution:** Added `CrashReportAnalyzer` with actionable console banners, safe timestamped instance backups (`.zip` with ZipSlip-safe restore), `JavaRuntimeDetector`, CurseForge required dependency resolution, and EWMA download speed/ETA tracking.

### Changed & Redesigned
- **Modrinth-Inspired Flat UI with `#FF7719` Orange Accent:** Complete visual overhaul featuring flat charcoal/light surfaces (`#16181C` / `#22252A` / `#2A2E35`), `#FF7719` orange accents, auto-collapsing icon-only sidebar (`< 1100.dp`), navigation history Back/Forward breadcrumbs, Continue recently-played worlds strip, and responsive layouts across all desktop widths.
- **Unified Floating-Card Settings Modals & Single-Page New Instance:** Unified Global Settings and Instance Settings with shared floating rounded sidebar/content cards (`1040×920.dp`) and toggleable `12.dp` backdrop blur; redesigned **New Instance** into a clean single-page scrollable form without internal tabs.
- **Zero-SQLite Autonomous Storage:** Completely removed SQLDelight, `sqlite-jdbc`, `db.db`, and `java.sql` (~10+ MB smaller builds); migrated instances to self-contained `profiles/<slug>/instance.json` with readable folder names, automatic on-disk instance discovery, locked-folder deletion quarantine, and `AccountBackedUserRepository` over `accounts.json`.
- **Fast Parallel Offline-Resilient Splash Preloading:** Removed all artificial `delay(...)` sleeps; preloads instances, recent/per-instance worlds, disk summaries, Minecraft versions, and Adoptium JREs in parallel via `StartupPreloadCache` (`4s` offline timeout) for zero post-splash flicker.
- **OS-Safe Tiered RAM Allocation:** Shared `RamAllocationSlider` in Global & Per-Instance settings enforcing dynamic OS headroom caps and clamping loaded settings & `-Xmx`/`-Xms` launch arguments.
- **Clean Architecture & Naming:** Split monolithic screens/stores by SRP, removed dead code, migrated `components/epic` → `shell`, and standardized legacy `L4D*` symbols to `Moddy*`.

### Fixed
- Eliminated sidebar hover black flash and pointer desync across all sidebar items and account tiles.
- Fixed unblurred Browse Install modal layering (`Dialog` outside blurred app shell) and Splash screen status line wrapping.
- Fixed instance auto-discovery resurrection on deletion and hardened atomic UTF-8 `settings.json` writes; removed legacy default/seed instance creation completely.
- Fixed swapped `Console` / `Logs` tab labels, achieved 100% EN/ES i18n parity, cleaned up UTF-8 mojibake across 18 files, replaced text arrows with vector icons, and enforced `-Dfile.encoding=UTF-8` across builds and runtime.

## [1.2.27] - 2026-12-30

### Added
- **Mandatory JetBrains-Style Two-Step Auto-Updater (`:autoupdater`, `AutoUpdaterManager`, `SplashViewModel`, `SplashScreen`):**
  - Created standalone console helper module `:autoupdater` (`AutoUpdaterMain.kt`) built as a runnable `autoupdater.jar` with embedded Kotlin stdlib.
  - Embedded `autoupdater.jar` + SHA-256 hash into `shared` resources via Gradle `embedAutoUpdater` task; `AutoUpdaterManager.syncBundledUpdater()` self-updates the on-disk helper on every startup when outdated/missing (preserving `+x` permissions on Linux/macOS).
  - Updated Splash startup flow to **automatically download** the OS/architecture-matching portable archive whenever a newer GitHub Release is detected, locking the screen (no skip/cancel) with localized progress, spawning `autoupdater` detached (`--archive`, `--install-dir`, `--relaunch`, `--pid`, `--log-file`, `--sha256`), and exiting immediately.
  - `autoupdater` waits for parent PID exit, verifies SHA-256, stages extraction to a temp folder, replaces app files while preserving all user data (`profiles/`, `settings.json`, `accounts.json`, `languages/`, `cache/`, etc.), deletes the downloaded update archive + temp folder on success, logs to `.ModdyLauncher/logs/updater.log`, and relaunches ModdyLauncher.
  - Preserved offline resilience: if offline or GitHub API times out (`4s`), boots straight into offline mode as before.

## [1.2.26] - 2026-12-30

### Redesigned
- **Unified Global & Instance Settings Modals (`SettingsModalComponents`, `InstanceSettingsModal`, `SettingsPanel`):**
  - Extracted shared `SettingsModalNavItem` (subtle tinted active state + left vertical `#FF7719` indicator bar + crisp primary text) and `SettingsModalCard` composables reused across both modals in Light and Dark themes.
  - Redesigned `InstanceSettingsModal` with a clean title/subtitle header above a floating rounded sidebar card (`224.dp`) and floating rounded content container card, equal-width `Upload` and `Randomize` icon buttons in the General tab, and a bottom `Cancel`/`Save` bar aligned cleanly inside the right content card.

## [1.2.25] - 2026-12-30

### Fixed
- **Eliminated Black Flash on Sidebar Hover Exit (`AppSidebar`):** Replaced `animateColorAsState` transitions to `Color.Transparent` (`#00000000`, which interpolated RGB channels through black mid-fade) with `animateFloatAsState` alpha fades on `ModdyColors.SurfaceHover.copy(alpha = hoverAlpha)` across all sidebar buttons and the account tile, making hover-exit smooth and flash-free in both Dark and Light themes.

## [1.2.24] - 2026-12-30

### Redesigned
- **Single-Page Unified New Instance Screen (`InstanceEditorPanel`):**
  - Removed the cluttered internal left sidebar and multi-tab switching (`General & Identity` / `Version & Loader` / `Java & Memory`) so all essential controls are visible on one clean, flat, scrollable page matching the Instance Detail visual language.
  - Merged the clickable Instance Icon (`Edit` badge toggling an inline icon picker) alongside the Instance Name input and compact live summary (`Loader Version • X GB`).
  - Added horizontal `#FF7719`-accented Mod Loader pills (`Vanilla`, `Fabric`, `Forge`, `NeoForge`, `Quilt`), Minecraft Version & Loader Version selectors, the shared safe-capped `RamAllocationSlider`, a collapsed-by-default **Advanced (Java Executable / JVM Args / Window)** accordion, and a clean sticky footer bar.

## [1.2.23] - 2026-12-30

### Fixed
- **Sidebar Hover Desync & Stuck Highlight Fix (`AppSidebar`, `AppTopBar`, `AuthScreen`):** Removed duplicate `.hoverable(interactionSource)` stacked on `.clickable(interactionSource)` (which emitted duplicate `HoverInteraction.Enter` events on the same `MutableInteractionSource`) and switched all sidebar items to isolated per-item `onPointerEvent(PointerEventType.Enter / Exit)` state with smooth `80ms` `animateColorAsState` background fades strictly clipped to each item's rounded bounds.

## [1.2.22] - 2026-12-30

### Fixed
- **Splash Screen Status Layout (`SplashScreen`):** Stacked the primary status line and secondary task checklist into a clean `Column` (`4.dp` spacing, `maxLines = 1`, `TextOverflow.Ellipsis`) and widened the container to `540.dp` so status text and detail items never collide or wrap awkwardly.

## [1.2.21] - 2026-12-30

### Improved
- **Parallel Splash Preloading for Worlds, Disk Summaries, Versions & JREs (`StartupPreloadCache`, `SplashViewModel`, `HomeViewModel`, `InstanceEditorViewModel`):**
  - Added a shared `StartupPreloadCache` singleton populated in parallel during the splash screen on `Dispatchers.IO`: recent worlds/saves across all instances, per-instance worlds map, instance readiness flags, disk summaries, parsed Minecraft release versions, and available Adoptium JRE versions (with `4s` offline timeouts).
  - `HomeViewModel` now renders the Continue/Worlds strip, readiness badges, and disk summaries on frame 1 with zero redundant scans, and `InstanceEditorViewModel` opens `+ New instance` immediately without waiting on Adoptium/manifest I/O.

## [1.2.20] - 2026-12-30

### Removed & Hardened
- **Removed `hasCreatedLegacyTest` Flag & All Legacy Test References (`LauncherSettings`, `FileSystemInstanceRepository`, `RepositoryModule`):** Removed the unused `hasCreatedLegacyTest` flag and `markInitialSetupCompletedOnce()` helper; verified zero default/seed instance creation logic exists anywhere in the codebase so an empty `profiles/` folder stays empty.
- **Resurrection-Proof Deletion on Windows (`FileSystemInstanceRepository`):** If a locked file prevents immediate `deleteRecursively()` on Windows, the instance folder is marked with `.moddy_deleted` and quarantined to a hidden `.deleted-<timestamp>-<name>` directory ignored by `shouldIgnoreDirectory(...)` so auto-discovery can never resurrect it.

## [1.2.19] - 2026-12-30

### Improved
- **Fast, Parallel, Offline-Resilient Splash Screen (`SplashViewModel`, `SplashScreen`):**
  - Removed all artificial `delay(160)` / `delay(320)` pauses so progress strictly tracks real completed tasks.
  - Runs local instance preloading, Mojang version manifest sync, and GitHub update checks **in parallel** on `Dispatchers.IO` with a `4000 ms` per-call timeout (`withTimeoutOrNull`), falling back cleanly to cached local files when offline and pausing only when a newer update is available.
  - Localized all splash status and detail strings into EN/ES (`splash.*` keys in `strings_en.xml` / `strings_es.xml`).
- **Preloaded Instance Sharing (`FileSystemInstanceRepository`, `GetInstancesUseCase`, `HomeViewModel`):**
  - Added an in-memory instance cache populated during the splash screen (`getCachedOrLoad()`), reused immediately by `HomeViewModel` on frame 1 to eliminate duplicate disk scans and post-splash loading flicker.

## [1.2.18] - 2026-12-30

### Fixed
- **Unblurred Browse Install Modal (`ModsPanel`):** Moved the Browse Install modal (`LoadingCompatibilityCard`, `SelectCompatibleInstanceModal`, `CreateModpackInstanceModal`) out of the inline `Box` inside the blurred app shell into a top-level Compose `Dialog`, so only the background content blurs while the Install modal renders 100% sharp and crisp.

## [1.2.17] - 2026-12-30

### Fixed
- **Permanent Instance Deletion & Auto-Discovery Resurrection Fix (`FileSystemInstanceRepository`, `DeleteInstanceUseCase`):**
  - Fixed a critical race where `FileSystemInstanceRepository.delete(id)` only removed `instance.json` before `DeleteInstanceUseCase` called `getAll()`, causing `scanAndDiscoverInstances()` to immediately re-discover the still-present Minecraft folder (`mods/`, `saves/`, `options.txt`), regenerate `instance.json`, and block directory deletion.
  - `FileSystemInstanceRepository.delete(id)` now removes the entire instance directory atomically inside `synchronized(lock)`, and `DeleteInstanceUseCase` computes remaining directories *before* deletion.
- **Atomic UTF-8 `settings.json` Writes (`SettingsRepositoryImpl`):** Replaced `file.delete() + renameTo()` with `Files.move(..., REPLACE_EXISTING, ATOMIC_MOVE)` in UTF-8 so persisted flags like `hasCreatedLegacyTest` are never lost on Windows.

## [1.2.16] - 2026-12-30

### Improved
- **OS-Safe Maximum RAM Cap & Launch Clamping (`SystemHardware`, `RamAllocationSlider`, `MinecraftLauncherImpl`):**
  - Enforced a tiered OS headroom cap across both Global and Per-Instance RAM sliders (`<= 4 GB`: `total - 1 GB`, `5..8 GB`: `total - 2 GB`, `> 8 GB`: `min(total - 3/4 GB, floor(total * 0.75))`, with a `1 GB` minimum) so users can never allocate 100% of physical RAM.
  - Added `SystemHardware.clampRamGb(...)` and `SystemHardware.clampJvmMemoryArgs(...)` to clamp loaded settings and `-Xmx`/`-Xms` launch flags safely.
  - Updated slider helper text to clearly display `Safe max: X GB of Y GB total (Z GB reserved for OS • Recommended: R GB)`.

## [1.2.15] - 2026-12-30

### Removed & Simplified
- **Removed SQLite & SQLDelight Completely:**
  - Replaced SQLite-backed `UserRepositoryImpl` with `AccountBackedUserRepository` backed directly by `accounts.json` (`AccountRepository`) with reactive `StateFlow` updates and zero duplicate user storage.
  - Deleted `DatabaseFactory.kt`, `DatabaseModule.kt`, `InstanceRepositoryImpl.kt`, `InstanceMapper.kt`, `UserRepositoryImpl.kt`, `User.sq`, and `Instance.sq`, and removed legacy SQLite migration logic from `FileSystemInstanceRepository.kt`.
  - Removed the `sqldelight` Gradle plugin, `sqldelight-runtime`, `sqldelight-driver`, and `sqlite-jdbc` dependencies from `shared/build.gradle.kts` and `gradle/libs.versions.toml`, and removed the `java.sql` module from `desktopApp/build.gradle.kts` `nativeDistributions` (reducing packaged app size by ~10+ MB).

## [1.2.14] - 2026-12-30

### Fixed & Improved
- **One-Time Legacy Instance Initialization (`LauncherSettings`, `FileSystemInstanceRepository`, `DatabaseModule`):** Added persisted `hasCreatedLegacyTest` flag in `settings.json` so legacy SQLite instance migration (including `"Legacy Test"`) runs only once on first launch and never recreates deleted instances on subsequent restarts.
- **Shared System-Aware Global RAM Slider (`RamAllocationSlider`, `SettingsPanel`, `InstanceSettingsModal`):** Extracted `RamAllocationSlider` and replaced the global RAM segmented buttons in Launcher Settings with the exact same system-aware slider, step increments, warning threshold, and MB readout used in Per-Instance Settings.
- **Discord Community Link on Login Screen (`AuthScreen`, `strings_en.xml`, `strings_es.xml`):** Added a clean, theme-consistent Discord community link (`https://discord.gg/fdZdz5Yfc`) below the login panel that opens safely in the user's default system browser.

## [1.2.13] - 2026-12-28

### Added
- **Native `.moddyinst` OS File Associations (`desktopApp/build.gradle.kts`, `FileAssociationManager`):**
  - Configured native `fileAssociation` for `.moddyinst` (`application/x-moddyinst`) with the official launcher icon across Windows (`.ico`), Linux (`.png` + `shared-mime-info` XML), and macOS (`CFBundleDocumentTypes` + `UTExportedTypeDeclarations`).
  - Added one-click user-level association registration/repair in **Settings → Advanced** (`HKCU\Software\Classes` on Windows, `~/.local/share/mime` & `.desktop` on Linux — no admin privileges required) for portable builds.
- **Single-Instance IPC & Direct Double-Click Launch (`main.kt`, `SingleInstanceBridge`, `PendingFileImportBus`):**
  - Updated `main(args: Array<String>)` to handle `.moddyinst` CLI arguments and macOS Finder open-file events.
  - Added `SingleInstanceBridge` (`FileLock` + localhost TCP loopback IPC) so opening a `.moddyinst` file while ModdyLauncher is already running forwards the file to the active window and brings it to the front instead of spawning duplicate launcher processes.
- **Preloaded `.moddyinst` Import Modal (`ModdyInstImportModal`, `InspectInstanceArchiveUseCase`):**
  - Automatically inspects incoming `.moddyinst` packages and opens a clean confirmation dialog preloaded with editable instance name, Minecraft version, loader, package/estimated size, mod count, saves indicator, and Sandbox notice for 1-click import.

## [1.2.12] - 2026-12-28

### Refactored & Added
- **Folder-Autonomous Instance Storage (`FileSystemInstanceRepository`, `InstanceManifest`):** Replaced SQLite `db.db` as the source of truth for Minecraft instances with self-contained `profiles/<folder>/instance.json` manifests (written atomically in UTF-8), with automatic one-time non-destructive migration of any existing legacy `db.db` rows.
- **Readable Sanitized Folder Names (`InstancePaths`):** New instances now create clean, cross-platform folder slugs (`mi-perfil`, `mi-perfil-2`, avoiding Windows reserved names and illegal characters) while maintaining full backward compatibility with legacy numeric folders (`profiles/1`, `profiles/2`) across launching, mods, worlds, logs, screenshots, backups, exports, and file browsing.
- **Automatic On-Disk Instance Discovery:** Scanning `profiles/` automatically detects unmanaged valid Minecraft folders (checking `instance.json`, `options.txt`, `saves/`, `mods/`, `config/`, `versions/`, etc.), ignores empty/temp/hidden folders, infers display name, loader (Fabric/Quilt/NeoForge/Forge/Vanilla), and version, and auto-generates `instance.json` so they immediately appear and can be managed in the launcher.

## [1.2.11] - 2026-12-28

### Fixed
- **Sidebar Hover Artifacts (`AppSidebar`):** Added explicit `Modifier.hoverable(...)` + `indication = null` and strict `.clip(shape).background(...)` modifier ordering across all sidebar items (brand header, global navigation items, downloads tile, quick-access instances, `+ New instance` button, and account tile), eliminating default Material hover box leaks and improving active/hover contrast across both Dark and Light themes.
- **Global UTF-8 Mojibake Cleanup (18 Kotlin files):** Fixed all corrupted UTF-8 / Windows-1252 mojibake sequences (`â€¦`, `Â·`, `â€¢`, `â€”`, `â†’`, `â€º`, `EspaÃ±ol`, `â‹®`) using explicit Unicode escapes (`\u2026`, `\u00B7`, `\u2022`, `\u2014`, `\u2192`, `\u00F1`).
- **Vector Navigation Icons (`ModdyIcons`, `AppTopBar`, `InstanceSettingsModal`):** Added `ModdyIcons.ChevronLeft` and `ModdyIcons.ChevronRight` and replaced text `<`, `>`, and breadcrumb chevrons with crisp Compose vector icons.
- **Cross-Platform UTF-8 Build & Runtime Enforcement (`build.gradle.kts`, `desktopApp/build.gradle.kts`):** Configured `JavaCompile` (`options.encoding = "UTF-8"`), `Test` tasks, and packaged desktop `jvmArgs` with `-Dfile.encoding=UTF-8`.

## [1.2.10] - 2026-12-28

### Changed & Added
- **Expanded Settings & Instance Settings Modals (`HomeScreen`, `InstanceSettingsModal`):** Increased modal dimensions to `widthIn(max = 1040.dp)` / `heightIn(max = 920.dp)` with `fillMaxWidth(0.92f)` and `fillMaxHeight(0.86f)` for noticeably better vertical utilization, balanced margins, and comfortable content spacing.
- **System / Light / Dark Theme Selector (`ModdyTheme`, `LauncherSettings`, `SettingsAppearanceSection`):**
  - Replaced accent color customization and removed `CircularColorPicker.kt`, `AccentColorPreset`, and custom accent state/methods.
  - Added a persisted `ThemeMode` (`SYSTEM`, `LIGHT`, `DARK`) with a clean flat `LightPalette`, real-time OS theme detection via `isSystemInDarkTheme()`, and 3 selectable theme preview cards with active `#FF7719` indicators.
  - Updated EN/ES localization keys (`strings_en.xml`, `strings_es.xml`) and unit tests (`SharedLogicDesktopTest`).

## [1.2.9] - 2026-12-28

### Refactored
- **Dead Code Removal:** Deleted orphaned `ModDetailDialog.kt`, `HeroCarousel.kt` (`EpicDiscoverHub`), and unused `BrowseResourcesContent`.
- **SRP Modularization of Monolithic Files:**
  - Split `HomeScreen.kt` → `HomeScreen.kt` + `HomeAccountsAndDialogs.kt`.
  - Split `ModsPanel.kt` → `ModsPanel.kt` + `ModInstallModals.kt`.
  - Split `InstanceDetailPanel.kt` → `InstanceDetailPanel.kt` + `InstanceContentSections.kt` + `InstanceExportDialog.kt` + `PostLoaderUpdateModal.kt`.
  - Split `SettingsPanel.kt` → `SettingsPanel.kt` + `SettingsAppearanceSection.kt` + `SettingsResetDialog.kt`.
  - Extracted thread-safe atomic `.moddy_resources.json` persistence from `ModCatalogRepositoryImpl.kt` into `InstanceResourceMetadataStore.kt`.
- **Consistent Naming & Package Structure:**
  - Moved `presentation/components/epic/` → `presentation/shell/` and renamed `EpicSidebar` → `AppSidebar`, `EpicTopBar` → `AppTopBar`, `EpicLibraryComponents` → `LibraryScreen`, `EpicNavSection` → `AppNavSection`.
  - Renamed legacy `L4D*` design system files and symbols (`L4DTheme`, `L4DColors`, `L4DControls`, `L4DIcons`, `L4DI18n`, `L4DHtmlWebView`, `L4DBackground`) to `Moddy*` (`ModdyTheme`, `ModdyColors`, `ModdyControls`, `ModdyIcons`, `ModdyI18n`, `ModdyHtmlWebView`, `ModdyBackground`) across 42 Kotlin files.

## [1.2.8] - 2026-12-28

### Fixed & Improved
- **Constrained Modal Sizing (`HomeScreen`, `InstanceSettingsModal`, `ModsPanel`):** Applied strict `widthIn(max = 920.dp).heightIn(max = 680.dp)` bounds (`620×620.dp` for Install Project) with responsive `fillMaxWidth(0.90f)` fallback and fixed `224.dp` Settings sidebars so modals stay centered and balanced on 1080p, 1440p, and ultrawide displays.
- **Backdrop Blur Effect + Performance Toggle (`ModalBlurScope`, `HomeScreen`, `SettingsPanel`, `LauncherSettings`):** Added automatic `12.dp` backdrop blur + `45%` dark scrim behind active modals (Global Settings, Instance Settings, Install Project), paired with a persisted **Modal Backdrop Blur** toggle in Appearance settings.
- **Fixed Swapped `Console` & `Logs` Tabs (`InstanceDetailPanel`):** Restored accurate labels so **Console** shows live real-time Minecraft process output and **Logs** shows historical saved `.log` files and crash reports.
- **EN/ES i18n Parity Audit (`strings_en.xml`, `strings_es.xml`, `ProjectDetailPage`, `InstanceSettingsModal`):** Localized project detail tabs, instance settings categories, and blur controls across English and Spanish (599/599 keys, 0 duplicates, 0 missing keys).

## [1.2.7] - 2026-12-28

### Added & Changed
- **Modrinth Charcoal Palette + `#FF7719` Orange Accent (`L4DTheme`, `LauncherSettings`):** Combined Modrinth App's flat borderless surfaces (`#16181C` canvas, `#1B1E22` sidebar/modals, `#22252A` cards, `#2A2E35` elevated/hover) exclusively with ModdyLauncher's `#FF7719` orange accent (hover `#E5650D`, subtle `rgba(255, 119, 25, 0.16)` active nav pills)—removing green `#1BD96A` completely.
- **Full-Page In-App Project Detail Views (`ProjectDetailPage`, `ModsPanel`, `InstanceScopedContentBrowser`):** Clicking any mod, modpack, shader, resource pack, or datapack now opens a full-page in-app view directly on the `#16181C` canvas (Description, Versions, Links) instead of a popup modal or external window.
- **Categorized Modrinth-Style Instance Settings Modal (`InstanceSettingsModal`, `InstanceDetailPanel`):** Replaced the single-page config dialog with a centered categorized modal featuring a grouped left sidebar (`INSTANCE`: General, Installation, Troubleshooting; `GAME`: Isolation / Sandbox [Beta], Java & Memory, Window, Launch Hooks, Synchronization), `"Using default app settings"` override bar, `#FF7719` switches/sliders, Java runtime detection, copy content list, and debug `.zip` export.
- **Unified Global Settings Modal (`HomeScreen`):** Aligned the Global Settings overlay with the same flat borderless modal header and circular `X` close button.

## [1.2.6] - 2026-12-28

### Changed
- **Modrinth App Visual Identity Overhaul (`L4DTheme`, `LauncherSettings`, `L4DControls`):**
  - Replaced the heavy-bordered dark/orange theme with Modrinth App's flat, borderless charcoal palette (`#16181C` canvas, `#111316` rail/inset, `#22252A` flat cards, `#2A2E35` hover) and **Modrinth Green `#1BD96A`** (`#14B858` hover, `#111814` primary button text).
  - Defaulted `BorderIntensity` to `BORDERLESS`, stripped wireframe 1px borders from cards, sidebar, top bar, buttons, and muted badges.
- **Minimal Top Bar & Decluttered Instance Header (`EpicTopBar`, `InstanceDetailPanel`):**
  - Stripped duplicate search/settings/account clutter from the top bar, keeping Back/Forward arrows, Breadcrumb trail, subtle running-instances status pill, and window controls.
  - Cleaned up the Instance Header to show only Icon, Title, subtle inline metadata (`Fabric 26.4 • 4 GB • playtime`), primary green **Play** button, **Settings gear** (opening a clean centered Instance Settings modal), and a **`⋮` overflow menu** (`Open Folder`, `Play in Sandbox`, `Repair`, `Duplicate`, `Export`, `Delete`).
  - Simplified the instance tab bar to 4 flat borderless tabs (`Content`, `Files`, `Logs`, `Saved Logs`).
- **Sleek Modrinth Logs & Flat Add Content / Browse (`EmbeddedInstanceConsole`, `InstanceScopedContentBrowser`, `ModsPanel`):**
  - Replaced the crowded console toolbar and huge red crash box with a clean search row, compact icon actions (`Copy`, `Clear`, `Expand`), subtle level pills (`All`, `Error`, `Warn`, `Info`), subtle crash hint pill, and borderless `#111316` monospace log viewport.
  - Flattened Add Content and Browse rows into borderless `#22252A` cards on `#16181C` canvas.

## [1.2.5] - 2026-12-28

### Added
- **Modrinth-Style Global Shell & Navigation Rail (`EpicSidebar`, `EpicTopBar`, `HomeScreen`, `HomeViewModel`):**
  - Left rail now organizes **Home / Library**, **Browse**, **Skins**, and **Screenshots** at the top, a scrollable **Quick-Access Instances** strip (rounded square icons + `+` new instance button) in the middle, and **Downloads**, **Settings**, and **Account** at the bottom—auto-collapsing cleanly to a `68.dp` icon-only rail with tooltips below `1100.dp`.
  - Top bar now includes **Back / Forward** navigation history arrows (`‹` / `›`), a live **Breadcrumb trail**, and a clickable **Running Instances** status pill (`No instances running` / `Running: <Instance>`).
- **Unified Home / Library with Continue Strip (`EpicLibraryComponents`):** Default landing screen now stacks a horizontal **Continue** strip of recently played worlds (with instant orange **Play** buttons) directly above the searchable, filterable **Library** grid.
- **Global Screenshots Gallery (`ScreenshotsPanel`):** Aggregates screenshots across all instances into a responsive grid with click-to-preview lightbox, **Open Folder**, and clean empty state.
- **Built-in Instance File Browser (`InstanceFilesBrowser`):** Added a **Files** tab to `InstanceDetailPanel` (with **Content** as the new default tab) providing a safe profile-rooted file browser with breadcrumb path, search, upload, open-in-OS, and delete confirmation.
- **Categorized Settings Modal Overlay:** Clicking Settings opens a centered modal overlay (dismissible via `Close`, scrim click, or `Esc`) without losing your active screen.

## [1.2.4] - 2026-12-27

### Improved
- **Auto-Collapsing Icon-Only Sidebar (`EpicSidebar`, `HomeScreen`):** Automatically collapses the navigation sidebar into a clean `68.dp` icon-only rail when the window width drops below `1100.dp` (while respecting the user's Sidebar Style preference on wider windows), complete with hover tooltips, a crisp `#FF7719` left active bar, compact logo/account avatar, and a subtle active-download dot overlay.
- **Modrinth-Style Browse Layout & Filters Drawer (`ModsPanel`):**
  - Strictly top-aligned the right `Filters` panel on wide screens (`>= 900.dp` stage width) and collapsed it into a toggleable **Filters** button + inline drawer on narrower windows so mod cards span 100% full width.
  - Added clean `LazyColumn` bottom `contentPadding` + `clipToBounds()` so the bottom mod card is never awkwardly sliced behind the sticky pagination bar.
  - Streamlined mod result cards to Modrinth App's single-CTA hierarchy (clicking the card opens details/Info; single crisp `Install` button on the right, freeing ~85dp per card).
- **Consistent Localized Filter Labels (`strings_en.xml`, `strings_es.xml`, `ModsViewModel`):** Unified all Sort (`Relevance`, `Downloads`, `Updated`, `Newest`) and Category (`All`, `Optimization`, `Adventure`, etc.) dropdown options and empty-state copy to follow the selected launcher language with zero mixed Spanish/English labels.

## [1.2.3] - 2026-12-27

### Fixed
- **Browse Screen Responsive Tabs & Header (`ModsPanel`):** Replaced the rigid horizontal category row with a wrapping `FlowRow` enforcing `maxLines = 1, softWrap = false`, and added a `BoxWithConstraints` breakpoint (`< 860.dp`) so "Browse" and category tabs stack cleanly without clipping or wrapping `"Datapacks"` vertically; made the filter sidebar scrollable and responsive.
- **Skins 3D Responsive Header & Controls (`SkinEditorPanel`):** Added `BoxWithConstraints` + `FlowRow` header actions so **"Import Skin (.png)"** is never pushed off-screen at narrow widths, and replaced the squeezed bottom control row with a wrapping `FlowRow` so `Slim (3px)`, `Outer Layer: On`, `Walk: On`, and `Reset` never truncate.
- **Settings Responsive Cards (`SettingsPanel`):** Fixed **"Reset Personalization"** collapsing into an empty box by giving `SectionHeader` `Modifier.weight(1f)` with a narrow vertical stack fallback, wrapped accent swatches in `FlowRow`, and made **"Launcher Activity Logs"** and **Factory Reset** stack buttons cleanly below text at narrow widths.
- **About Screen Markdown Release Notes (`AboutPanel`):** Replaced raw Markdown rendering with a native Compose `MarkdownReleaseNotes` renderer supporting headings (`#`/`##`/`###`), bullet lists, bold text, inline code, and clickable links, plus `FlowRow` wrapping for author badges and links.
- **Global Responsive Polish (`L4DControls`, `DownloadsPanel`, `StatisticsPanel`, `EpicLibraryComponents`):** Added `softWrap = false` to `L4DButton` and `L4DBadge`, made Statistics metric cards switch to a 2×2 grid on narrow windows, and added `Modifier.weight(1f)` on Downloads and Library headers.

## [1.2.2] - 2026-12-27

### Added
- **Automated Crash Diagnostics (`CrashReportAnalyzer`):** Parses non-zero exits, trailing console logs, `crash-reports/*.txt`, and `hs_err_pid*.log` to surface actionable crash banners (OutOfMemoryError, wrong Java version, missing mod dependencies, Mixin conflicts, OpenGL/GPU crashes, missing libraries) with **Copy Crash Summary** and **Open Crash Report** actions directly inside the embedded console.
- **System Hardware & Java Runtime Auto-Detection (`SystemHardware`, `JavaRuntimeDetector`):** Detects physical host RAM for safe, system-aware RAM slider bounds/warnings, and scans `JAVA_HOME`, `PATH`, standard OS JVM directories, and managed Adoptium JREs with custom per-instance Java binary support.
- **Safe Instance Backups (`CreateInstanceBackupUseCase`, `ListInstanceBackupsUseCase`, `RestoreInstanceBackupUseCase`):** Timestamped `.zip` backups of `saves/`, `config/`, `defaultconfigs/`, `options.txt`, `servers.dat`, and `.moddy_resources.json` with automatic retention pruning and ZipSlip-safe restore.
- **CurseForge Required Dependency Resolution & Download ETA:** Added automatic CurseForge required dependency installation (`relationType == 3`), improved Modrinth transitive dependency resolution (depth 5, already-installed check, metadata persistence), and EWMA-smoothed download speed + ETA tracking.
- **Persisted Window Geometry:** Saves and restores window position, size, and maximized state across restarts with multi-monitor visibility validation.

### Improved
- **Instant Zero-Animation Navigation:** Removed transition animations in `NavGraph` and `HomeScreen` stage/sidebar switching for immediate panel transitions.
- **Virtualized Embedded Console:** Upgraded `EmbeddedInstanceConsole` to a `LazyColumn` viewport with inline log search, **Open Logs** folder button, **Jump to Bottom**, and full EN/ES i18n keys.
- **Download, Launch & Auth Reliability:** Added SHA-1/SHA-256 checksum verification, unique `.part` temp files, HTTP `Range` resume, Adoptium SHA-256 verification + atomic staging extraction + `tar` stream draining, `Mutex`-synchronized token refresh with offline fallback, atomic writes for `accounts.json` / `.moddy_resources.json` / `instance_stats.json`, SQLite WAL + `busy_timeout` + synchronized access, force-kill escalation in `stopInstance()`, Windows sandbox script cleanup, and `HTTP 429` retry handling.
- **Complete Instance Cloning & Modpack Fixes:** `DuplicateInstanceUseCase` now preserves `saves/`, `servers.dat`, `defaultconfigs/`, `kubejs/`, and `.moddy_resources.json`; `.mrpack` import respects `env.client` and extracts `overrides/` before `client-overrides/`; fixed `InstalledResourceMatcher` prefix false positives (`sodium` vs `sodium-extra`) and `ModsViewModel` search cancellation.
- **UI/UX & Threading Polish:** Moved synchronous file I/O off the UI thread in `FilePickerHost` and `SettingsViewModel`, enabled one-click Console jump on running `InstancePosterCard` hover CTA, added `Ctrl+N` / `Esc` shortcuts in `HomeScreen`, and fixed cross-platform Windows test compatibility in `DiscordRpcTest`.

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

# ModdyLauncher `v1.1.1`

An open-source, free **Minecraft Desktop Launcher** built with **Kotlin Multiplatform** and **Compose Multiplatform**, featuring a sleek **Epic Games Launcher-inspired** interface, deep personalization, modern modloader tooling, optional sandboxed launches, and an interactive 3D skin viewer/editor.

> **Just a heads-up:** This is a fun hobby project made to play around like a good guy — built with the help of an AI coding agent alongside its human creator. Ideas, feedback, and contributions are always welcome!

- **Official Website:** [moddycraft.github.io/ModdyLauncher-Web](https://moddycraft.github.io/ModdyLauncher-Web/)
- **Discord Community:** [discord.gg/7as4nD5aU6](https://discord.gg/7as4nD5aU6)
- **Downloads:** [GitHub Releases](https://github.com/ModdyCraft/ModdyLauncher/releases)

---

## What's Inside `v1.1.1`

### Modern Epic Games-Inspired Shell & Personalization
- **Full Layout Overhaul:** Persistent collapsible sidebar, integrated custom window frame with unified global search bar, Discover hero hub (always featuring your **last played instance**), Library (Grid/List views sorted by most recently played), Browse storefront, Downloads manager, 3D Skins, Statistics, Settings, and About.
- **Settings → Personalization:** Customize your launcher without leaving the app:
  - **Accent Color Picker** (curated swatches + custom `#RRGGBB` hex).
  - **Corner Radius** (`Sharp`, `Balanced`, `Rounded`) & **Border Intensity** (`Subtle`, `High Contrast`, `Borderless`).
  - **Pure Black (OLED) Mode** (`#000000` matte surfaces) & **Compact Mode**.
  - **UI Scale / Font Density**, **Sidebar Width Style** (`Standard`, `Compact`, `Slim Icons`), **Reduce Motion**, live preview, and one-click **Reset Personalization**.
- **Factory Reset:** Clean **Reset Launcher** option in *Settings → Advanced* with confirmation and an optional checkbox to keep or wipe saved instances and worlds.

### Upgraded Instance Manager, Loaders & Embedded Console
- **Multi-Loader Support:** **Vanilla**, **Fabric**, **Forge**, **NeoForge**, and **Quilt** across Releases, Snapshots, and classic Old Beta / Old Alpha versions — including **Forge/NeoForge 1.20+ and 26.1+**, **Java 25** detection, and **beta/non-release loader builds** with clear stability badges.
- **Compact Icon Picker & Safe Local Storage:** Clean modal picker dynamically filtered to built-in `instance` icons plus custom image upload (`.png`, `.jpg`, `.jpeg`, `.webp`) that resizes and stores a safe managed copy inside the launcher directory (surviving deletion of the original file). Modpacks automatically extract/download and cache their own icons.
- **Repair Instance:** Verifies and repairs missing or SHA-1 corrupted client JARs, manifests, libraries, natives, assets, Java runtimes, and loader files without touching your worlds, configs, or mods.
- **Update Loader + Resource Check:** One-click loader update followed by an automatic check across your installed mods and resource packs for compatible updates.
- **Embedded Selectable Console:** Live color-coded `INFO`/`WARN`/`ERROR` log stream embedded directly inside each instance's **Console** tab with full text selection (`Ctrl+C`), Copy All, Clear, and Auto-Scroll — no separate pop-out window.
- **All Played Worlds:** View and launch all played Minecraft worlds sorted by most recently played directly from Discover (*View All*) or inside each instance.

### Content Discovery, Modpacks & Scoped Search
- **Global Storefront (Modrinth & CurseForge):** Browse **Modpacks**, **Mods**, **Shaders**, **Resource Packs**, and **Datapacks** with filters, pagination, and rich descriptions.
- **Modpack Version Selector:** Choose from available published Minecraft versions and modpack releases when creating an instance from a Modrinth, CurseForge, or local `.mrpack` modpack.
- **Scoped In-Instance Content Browser:** Adding Mods, Resource Packs, Shaders, or Datapacks inside an instance opens a dedicated browser locked directly to that instance's Minecraft version, loader, and content type.

### Security, Sandbox Mode & Instance Export/Import
- **Optional Sandboxed Launch Mode:** Configure globally in *Settings → Sandbox* (or trigger a one-off *"Play in Sandbox"* launch from Instance Detail). Uses OS-appropriate isolation where available (Linux **Bubblewrap `bwrap`** / **Firejail**, Windows **Win32 Job Object + isolated profile paths**, macOS `sandbox-exec`, with honest performance & fallback notices).
- **Instance Export & Import:** Export full instances (`.moddyinst` / `.zip`) or Modrinth `.mrpack` archives with a clear security advisory for shared modpacks. Imported instances automatically enable **Sandbox Mode by default** for safety.
- **Official Microsoft Account Sign-In:** Microsoft OAuth2 Device Code authentication with Xbox Live / XSTS verification, avatars, and automatic token refresh. Offline profiles unlock after signing in with an official Microsoft/Minecraft account.

### 3D Skins, Statistics, Diagnostics & UX Polish
- **3D Skin Viewer & Editor:** Interactive 3D Minecraft character model (Classic 4px & Slim 3px arms + outer layers) whose head smoothly tracks your mouse cursor, with 360° drag-orbit, walk animation, official account skin loading, built-in presets, quick region color customization, and PNG import/export.
- **Statistics View:** Track total hours played, active days & daily streaks, total session count, average session length, most played instance, and per-instance playtime breakdown.
- **Activity Logging & Export:** Daily rotating logs written to `logs/` capturing launcher events, launches, downloads, and errors — exportable as `.zip` or `.log` from *Settings → Advanced*.
- **Native / Custom File Pickers:** Zero Java Swing/AWT file choosers — uses native OS dialogs on Windows, Linux (`zenity`/`kdialog`), and macOS with a sleek themed in-app browser fallback.
- **Clean Downloads Queue:** Live speeds, byte progress, ETA, cancel/retry controls, auto-dismissing completion toasts, and automatic cleanup of completed tasks.
- **About Hub & XML Localization:** Live GitHub release notes & author info, English (default) & Spanish XML catalogs with custom XML template export, and GitHub auto-updater.

---

## Downloads & Installation

Prebuilt installers and portable archives for **Windows** and **Linux** are available on the **[GitHub Releases](https://github.com/ModdyCraft/ModdyLauncher/releases)** page:

- **Windows:** `.msi` installer and portable `.zip` archive.
- **Linux:** `.deb` package (Debian/Ubuntu) and portable `.tar.gz` archive.

> **Windows SmartScreen Notice (Unsigned App):**  
> Because ModdyLauncher is a free, open-source community project without a paid code-signing certificate, Windows Defender SmartScreen may display *"Windows protected your PC"* when launching the installer or binary for the first time. To proceed, click **More info** → **Run anyway**.

> **Optional API Keys (Settings → General):**
> - **Modrinth** works out of the box with no API key.
> - **CurseForge** requires a free API key from [console.curseforge.com](https://console.curseforge.com).
> - **Microsoft sign-in** includes a default public Client ID; you can optionally provide your own Azure Entra ID Application Client ID with *"Allow public client flows"* enabled.

---

## Build & Run from Source

### Prerequisites
- **JDK 21** (required for Gradle and `jpackage` native distributions)
- **Windows** (for `.msi` installers): WiX Toolset v3
- **Linux** (for `.deb` packages): `dpkg-deb` and `fakeroot`

### Commands

```bash
# Run the desktop app in development
./gradlew :desktopApp:run

# Run unit tests
./gradlew :shared:jvmTest

# Build portable distributable for the current OS
./gradlew :desktopApp:createDistributable

# Build native installer for the current OS (.deb on Linux, .msi on Windows, .dmg on macOS)
./gradlew :desktopApp:packageDistributionForCurrentOS
```

Build outputs are written under `desktopApp/build/compose/binaries/main/`.

---

## Project Structure

- `shared/src/commonMain/kotlin/` — Shared domain models, repositories, use cases, native/custom file picker, sandbox launcher, activity logger, 3D skin renderer, XML i18n codec, and Compose UI screens.
- `shared/src/commonMain/resources/i18n/` — Master `strings_en.xml` (default) and `strings_es.xml` localization catalogs.
- `desktopApp/` — JVM Desktop entrypoint and Compose `nativeDistributions` packaging configuration.

---

## Disclaimer

ModdyLauncher is **an unofficial Minecraft project** and is not affiliated with, approved by, or associated with Mojang Studios or Microsoft. It does not aim to replace the official Minecraft Launcher. Please support the developers by purchasing an official copy of Minecraft at **[minecraft.net](https://www.minecraft.net/)**.
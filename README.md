# ModdyLauncher

An open-source, free **Minecraft Desktop Launcher** built with **Kotlin Multiplatform** and **Compose Multiplatform**, combining a clean Left 4 Dead-inspired tactical UI with full modern modded-Minecraft tooling.

> **Just a heads-up:** This is just a fun hobby project made to play around like a good guy. Expect cool experiments, chill open-source vibes, and occasional rough edges — contributions and ideas are always welcome!

---

## Features

- **Accounts & Authentication**
  - Official **Microsoft / Minecraft** OAuth2 Device Code sign-in with Xbox Live / XSTS verification, real skins/avatars, and silent token refresh.
  - **Offline mode** for local singleplayer and LAN worlds.
  - Built-in **multi-account switcher** in the sidebar and Accounts panel.
- **Instance Management**
  - Supports **Vanilla**, **Fabric**, **Forge**, **NeoForge**, and **Quilt** across Releases, Snapshots, and classic Old Beta / Old Alpha versions.
  - **Play Hub** with your last 2 played worlds, Grid / List view toggle (persisted), custom instance icons, playtime tracking, duplication, and clean full-folder deletion on disk.
  - Dedicated **4-tab Instance Detail** view: **Settings**, **Resources** (Mods, Shaders, Resource Packs, Datapacks, Worlds + bulk *Update All*), **Logs** (`latest.log` & `crash-reports/` viewer), and **Screenshots** gallery.
  - Full **`.mrpack` import and export** support.
  - Automatic **Adoptium JRE** management (Java 8, 17, 21) and live download HUD that blocks launching until files are ready.
- **Global Content Browser**
  - Decoupled **Modrinth** and **CurseForge** search for **Mods**, **Modpacks**, **Shaders**, **Resource Packs**, and **Datapacks** with version, loader, category, sort filters, pagination, and rich HTML descriptions.
  - Compatible-instance picker modal on install, automatic required dependency resolution (Modrinth), and one-click instance creation directly from Modpacks.
- **Visual Launcher Addons & Sandboxed Lua**
  - Preinstalled themes exported as real addons in `~/.ModdyLauncher/addons/` (`L4D Classic`, `Modrinth Nocturne`, `Blood Harvest`, `Dark Carnival`, `Dead Center`, plus a `Neon Pill` Lua visual demo).
  - Customize **button styles** (`Solid`, `Outline`, `Glass`, `Gradient`, `Soft`) and **corner radius** (`0dp`–`24dp`), import `.zip`/`.json`/`.lua` addons, export your current style as a new addon, and write **visual-only Lua scripts** safely inside a sandboxed engine (`ui.setColor`, `ui.setPalette`, `ui.setButtonRadius`, `ui.setButtonStyle`, etc.).
- **XML Internationalization (`i18n`)**
  - **English by default**, with full **Spanish** translation bundled.
  - Translations live as standard XML files in `~/.ModdyLauncher/languages/` with `translatable="false"` support for brand/technical terms, live language switching in Settings, and one-click XML template export.
- **GitHub Auto-Updater**
  - Automatically checks GitHub Releases on startup and downloads the matching installer for your OS.

---

## Downloads & Releases

Prebuilt installers and portable archives for **Windows** and **Linux** are published on the **[GitHub Releases](https://github.com/ModdyCraft/ModdyLauncher/releases)** page:

- **Linux:** `.deb` package (Debian/Ubuntu) and portable `.tar.gz` archive.
- **Windows:** `.msi` installer and portable `.zip` archive.

> **Optional API Keys (Settings → General):**
> - **Modrinth** works out of the box with no API key.
> - **CurseForge** requires a free API key from [console.curseforge.com](https://console.curseforge.com).
> - **Microsoft sign-in** includes a default public Client ID; you can optionally set your own Azure Entra ID Application Client ID (with *"Allow public client flows"* enabled).

---

## Build & Run from Source

### Prerequisites
- **JDK 21** (required for Gradle and `jpackage` native distributions)
- On Windows (for `.msi` installers): **WiX Toolset v3**
- On Linux (for `.deb` packages): `dpkg-deb` and `fakeroot`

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

Outputs are generated under `desktopApp/build/compose/binaries/main/`.

---

## Project Structure

- `shared/src/commonMain/kotlin/` — Shared domain models, repositories, use cases, Lua visual sandbox, XML i18n codec, and Compose UI screens.
- `shared/src/commonMain/resources/i18n/` — Master `strings_en.xml` (default) and `strings_es.xml` translation catalogs.
- `desktopApp/` — JVM Desktop entrypoint and Compose `nativeDistributions` packaging configuration.

---

## Disclaimer

ModdyLauncher is **not an official Minecraft product** and is not approved by or associated with Mojang Studios or Microsoft. If you enjoy Minecraft, please support the developers by purchasing an official copy.
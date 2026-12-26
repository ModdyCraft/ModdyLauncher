---
name: auto-version-release
description: Automatically bumps PATCH versions and pushes after every completed change in ModdyLauncher, and handles MINOR version bumps, Pull Requests, tags, and GitHub latest releases when explicitly requested.
---

# Auto Version & Release Workflow

Follow these versioning, commit, and release rules strictly for the **ModdyLauncher** repository.

## Version Format
- Always use semantic versioning `MAJOR.MINOR.PATCH` (e.g., `1.1.4`).
- The single source of truth for the app version is `appVersion` in `gradle.properties` (which automatically propagates to `desktopApp/build.gradle.kts` `nativeDistributions` and `shared`'s generated `moddy-version.txt` read by `AppConfig.APP_VERSION`).
- Keep any version references in `README.md` (and `CHANGELOG.md` when applicable) consistent with `gradle.properties`.

## After Every Completed Change (Default)
Whenever a requested change in this repository is completed:
1. **Bump PATCH only:** Increment only the `PATCH` number by 1 (e.g., `1.1.1` -> `1.1.2`). Do not bump `MINOR` or `MAJOR`.
2. **Update version files consistently:** Update `appVersion` in `gradle.properties` and any matching version headers/references in `README.md` (and `CHANGELOG.md` if updating release notes).
3. **Run available checks:** Verify the build and tests pass before committing:
   ```bash
   bash ./gradlew :desktopApp:compileKotlin :shared:jvmTest --no-daemon
   ```
4. **Stage, commit, and push:**
   ```bash
   git add -A
   git commit -m "<descriptive message> (vX.Y.Z)"
   git push origin HEAD
   ```
5. **Never force-push** (`--force`, `-f`, or `--force-with-lease`).

## Pull Request & Latest Release (Explicit Request Only)
**Only** when the user explicitly asks to open a Pull Request and publish a `latest` release:
1. **Bump MINOR and reset PATCH to `0`:** Increment `MINOR` by 1 and set `PATCH` to `0` (e.g., `1.1.1` -> `1.2.0`).
2. **Update version & docs:** Update `appVersion` in `gradle.properties`, and update `README.md` and `CHANGELOG.md` (if present) to reflect `vX.Y.0`.
3. **Run available checks:**
   ```bash
   bash ./gradlew :desktopApp:compileKotlin :shared:jvmTest --no-daemon
   ```
4. **Commit and push:**
   ```bash
   git add -A
   git commit -m "chore(release): prepare ModdyLauncher vX.Y.0"
   git push origin HEAD
   ```
5. **Open a Pull Request** targeting the repository's default branch (e.g., `master` or `main`):
   ```bash
   gh pr create --base <default-branch> --title "ModdyLauncher vX.Y.0" --body "<concise changelog summary>"
   ```
6. **Tag and push the release tag:**
   ```bash
   git tag vX.Y.0
   git push origin vX.Y.0
   ```
7. **Publish the GitHub Release as `latest`:**
   ```bash
   gh release create vX.Y.0 --latest --generate-notes
   ```
   *(Note: pushing the `v*` tag also triggers `.github/workflows/release.yml`, which builds and attaches Linux, Windows, and macOS release assets automatically.)*

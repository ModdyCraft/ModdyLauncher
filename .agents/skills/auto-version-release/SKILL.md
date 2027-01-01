---
name: auto-version-release
description: Automatically bumps PATCH versions and pushes after every completed change in ModdyLauncher, and handles Pull Requests, tags, and GitHub latest releases while only bumping MINOR/MAJOR when explicitly requested or for major features.
---

# Auto Version & Release Workflow

Follow these versioning, commit, and release rules strictly for the **ModdyLauncher** repository.

## Version Format (Semantic Versioning)
- Always use semantic versioning `MAJOR.MINOR.PATCH` (e.g., `1.3.4`).
- The single source of truth for the app version is `appVersion` in `gradle.properties` (which automatically propagates to `desktopApp/build.gradle.kts` `nativeDistributions` and `shared`'s generated `moddy-version.txt` read by `AppConfig.APP_VERSION`).
- Keep any version references in `README.md` (and `CHANGELOG.md` when applicable) consistent with `gradle.properties`.
- **PATCH** (`X.Y.Z` → `X.Y.(Z+1)`): Incremented automatically on every completed change/commit.
- **MINOR** (`X.Y.Z` → `X.(Y+1).0`) and **MAJOR** (`X.Y.Z` → `(X+1).0.0`): **Never** bump automatically just because a release is being published. Only increment `MINOR` or `MAJOR` when there are major new features / breaking changes **or when the user explicitly requests it**.

## After Every Completed Change (Default)
Whenever a requested change in this repository is completed:
1. **Bump PATCH only:** Increment only the `PATCH` number by 1 (e.g., `1.3.3` -> `1.3.4`). Do not bump `MINOR` or `MAJOR`.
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
1. **Keep the current `MAJOR.MINOR` by default:** Do **NOT** automatically bump `MINOR` or reset `PATCH` to `0` on release. Publish the current `appVersion` (`vX.Y.Z`, bumping `PATCH` by 1 only if there are unreleased/uncommitted changes). Only bump `MINOR` (resetting `PATCH` to `0`) or `MAJOR` if the user explicitly asks for it or explicitly approves a major/minor release.
2. **Update version & docs (if version changed):** Keep `appVersion` in `gradle.properties`, `README.md`, and `CHANGELOG.md` (if present) consistent with `vX.Y.Z`.
3. **Run available checks:**
   ```bash
   bash ./gradlew :desktopApp:compileKotlin :shared:jvmTest --no-daemon
   ```
4. **Commit and push (if there are changes):**
   ```bash
   git add -A
   git commit -m "chore(release): prepare ModdyLauncher vX.Y.Z"
   git push origin HEAD
   ```
5. **Open a Pull Request** targeting the repository's default branch (e.g., `master` or `main`):
   ```bash
   gh pr create --base <default-branch> --title "ModdyLauncher vX.Y.Z" --body "<concise changelog summary>"
   ```
6. **Tag and push the release tag:**
   ```bash
   git tag vX.Y.Z
   git push origin vX.Y.Z
   ```
7. **Publish the GitHub Release as `latest`:**
   ```bash
   gh release create vX.Y.Z --latest --generate-notes
   ```
   *(Note: pushing the `v*` tag also triggers `.github/workflows/release.yml`, which builds and attaches Linux, Windows, and macOS release assets automatically.)*

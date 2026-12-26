package com.moddy.moddylauncher.core.auth

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.model.MinecraftAccount
import java.io.File
import java.nio.file.Files

/**
 * Manages the hidden offline-account bypass configuration file (`.offline_bypass`)
 * inside ModdyLauncher's root data directory.
 *
 * Policy:
 * - By default, launching Minecraft and creating/using offline accounts require at least one
 *   signed-in official Microsoft/Minecraft account.
 * - When the hidden `.offline_bypass` dotfile is present (and not explicitly set to `false` / `0` / `disabled`),
 *   offline accounts are unlocked and allowed to launch without an official Microsoft sign-in.
 * - This configuration is intentionally NOT exposed as a toggle in the launcher UI.
 */
object OfflineBypassConfig {

    /**
     * Checks whether the hidden bypass file is present and active.
     * Supports an empty dotfile or key/value content such as `enabled=true` / `true` / `1`.
     * Explicit `false`, `0`, `off`, or `disabled` disables the bypass even if the file exists.
     */
    fun isBypassEnabled(file: File = LauncherPaths.offlineBypassFile): Boolean {
        if (!file.exists() || !file.isFile) return false
        val text = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("").trim()
        if (text.isBlank()) return true

        val normalizedLines = text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .toList()
        if (normalizedLines.isEmpty()) return true

        for (line in normalizedLines) {
            val value = if ('=' in line) line.substringAfter('=').trim() else line
            when (value.lowercase()) {
                "false", "0", "off", "no", "disabled" -> return false
                "true", "1", "on", "yes", "enabled" -> return true
            }
        }
        return true
    }

    /**
     * Helper to write/initialize the hidden bypass file (marks `dos:hidden` on Windows as well).
     */
    fun writeHiddenBypassFile(
        enabled: Boolean,
        file: File = LauncherPaths.offlineBypassFile,
    ): File {
        file.parentFile?.mkdirs()
        if (LauncherPaths.isWindows && file.exists()) {
            runCatching {
                Files.setAttribute(file.toPath(), "dos:hidden", false)
            }
        }
        file.writeText("# ModdyLauncher hidden offline bypass config\nenabled=$enabled\n", Charsets.UTF_8)
        applyHiddenAttribute(file)
        return file
    }

    fun applyHiddenAttribute(file: File) {
        if (LauncherPaths.isWindows && file.exists()) {
            runCatching {
                Files.setAttribute(file.toPath(), "dos:hidden", true)
            }
        }
    }

    /**
     * True when the user has at least one official Microsoft/Minecraft account signed in.
     */
    fun hasOfficialAccount(accounts: List<MinecraftAccount>): Boolean =
        accounts.any { it.isOfficial }

    /**
     * True when offline accounts may be created or selected.
     */
    fun isOfflineAccountUnlocked(
        accounts: List<MinecraftAccount>,
        bypassFile: File = LauncherPaths.offlineBypassFile,
    ): Boolean = hasOfficialAccount(accounts) || isBypassEnabled(bypassFile)

    /**
     * True when launching Minecraft is permitted for the given account list and active account.
     */
    fun canLaunchMinecraft(
        accounts: List<MinecraftAccount>,
        activeAccount: MinecraftAccount?,
        bypassFile: File = LauncherPaths.offlineBypassFile,
    ): Boolean {
        if (activeAccount == null) return false
        if (activeAccount.isOfficial) return true
        return hasOfficialAccount(accounts) || isBypassEnabled(bypassFile)
    }
}

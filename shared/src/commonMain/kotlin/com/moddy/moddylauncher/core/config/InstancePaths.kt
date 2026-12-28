package com.moddy.moddylauncher.core.config

import com.moddy.moddylauncher.domain.model.InstanceData
import java.io.File
import java.text.Normalizer

/**
 * Centralized, cross-platform folder naming and resolution for Minecraft instances.
 *
 * New instances use human-readable, filesystem-safe folder names (e.g. `my-survival`, `my-survival-2`).
 * Legacy numeric folders (e.g. `profiles/1`, `profiles/2`) remain fully supported when
 * `instance.directory` is blank or points to that numeric folder name.
 */
object InstancePaths {

    const val MANIFEST_FILE_NAME = "instance.json"

    private val WINDOWS_RESERVED_NAMES = setOf(
        "con", "prn", "aux", "nul",
        "com1", "com2", "com3", "com4", "com5", "com6", "com7", "com8", "com9",
        "lpt1", "lpt2", "lpt3", "lpt4", "lpt5", "lpt6", "lpt7", "lpt8", "lpt9",
    )

    private val COMBINING_MARKS = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val INVALID_CHARS = Regex("[^a-z0-9._-]+")
    private val MULTI_DASH = Regex("-{2,}")

    /**
     * Converts an arbitrary instance display name into a clean, cross-platform folder slug
     * safe for Windows, Linux, and macOS (e.g. `"Mi Perfil 1.21!"` -> `"mi-perfil-1.21"`).
     */
    fun sanitizeFolderName(instanceName: String): String {
        val normalized = Normalizer.normalize(instanceName.trim(), Normalizer.Form.NFD)
            .replace(COMBINING_MARKS, "")
            .lowercase()
            .replace(Regex("\\s+"), "-")
            .replace(INVALID_CHARS, "-")
            .replace(MULTI_DASH, "-")
            .trim('-', '.', '_', ' ')
            .take(64)
            .trim('-', '.', '_', ' ')

        val base = normalized.ifBlank { "instance" }
        return if (base in WINDOWS_RESERVED_NAMES) "${base}-profile" else base
    }

    /**
     * Allocates a unique folder name inside [profilesDir] based on [instanceName],
     * appending `-2`, `-3`, etc. on collision (case-insensitive check for Windows/macOS safety).
     */
    fun allocateUniqueFolderName(
        instanceName: String,
        profilesDir: File = LauncherPaths.profiles,
    ): String {
        val base = sanitizeFolderName(instanceName)
        val existingLower = profilesDir.listFiles()
            ?.map { it.name.lowercase() }
            ?.toSet()
            .orEmpty()

        if (base.lowercase() !in existingLower && !File(profilesDir, base).exists()) {
            return base
        }

        var suffix = 2
        while (true) {
            val candidate = "$base-$suffix"
            if (candidate.lowercase() !in existingLower && !File(profilesDir, candidate).exists()) {
                return candidate
            }
            suffix++
        }
    }

    /**
     * Resolves the root folder on disk for [instance], supporting both modern readable
     * folder names stored in `instance.directory` and legacy numeric `profiles/<id>` folders.
     */
    fun resolveProfileDir(
        instance: InstanceData,
        profilesDir: File = LauncherPaths.profiles,
    ): File {
        val rawDir = instance.directory.trim()
        if (rawDir.isNotBlank()) {
            val candidate = File(rawDir)
            return if (candidate.isAbsolute) candidate else File(profilesDir, rawDir)
        }
        return File(profilesDir, instance.id.toString())
    }

    /**
     * Returns the folder identifier relative to [profilesDir] when inside it,
     * or the absolute path if located externally.
     */
    fun relativeFolderName(instance: InstanceData): String =
        instance.directory.trim().ifBlank { instance.id.toString() }

    /**
     * Ensures and returns the full [LauncherPaths.ProfileDirectory] structure for [instance].
     */
    fun profileDirectory(
        instance: InstanceData,
        profilesDir: File = LauncherPaths.profiles,
    ): LauncherPaths.ProfileDirectory =
        LauncherPaths.ProfileDirectory(resolveProfileDir(instance, profilesDir))

    /**
     * Resolves an instance's root directory by [instanceId] when only the ID is available,
     * falling back to `profiles/<instanceId>` if not found in [knownInstances].
     */
    fun resolveProfileDirById(
        instanceId: Int,
        knownInstances: List<InstanceData>,
        profilesDir: File = LauncherPaths.profiles,
    ): File {
        val match = knownInstances.firstOrNull { it.id == instanceId }
        return if (match != null) {
            resolveProfileDir(match, profilesDir)
        } else {
            File(profilesDir, instanceId.toString())
        }
    }
}

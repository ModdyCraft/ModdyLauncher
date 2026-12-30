package com.moddy.moddylauncher.data.local

import co.touchlab.kermit.Logger
import com.moddy.moddylauncher.cache.AppDatabase
import com.moddy.moddylauncher.core.config.InstancePaths
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.data.local.database.toDomain
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.InstanceIcon
import com.moddy.moddylauncher.domain.model.VersionType
import com.moddy.moddylauncher.domain.repository.InstanceRepository
import com.moddy.moddylauncher.domain.repository.SettingsRepository
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipFile

@Serializable
data class InstanceManifest(
    val schemaVersion: Int = 1,
    val id: Int = 0,
    val instanceName: String,
    val versionFilter: String = VersionType.release.name,
    val clientFilter: String = ClientType.vanilla.name,
    val version: String = "1.21.4",
    val loaderVersion: String = "",
    val javaExec: String = "Default",
    val jvmArgs: String = "",
    val width: Long = 0L,
    val height: Long = 0L,
    val fullWindow: Boolean = false,
    val iconKey: String = InstanceIcon.DEFAULT.key,
    val sandboxEnabled: Boolean = false,
) {
    fun toDomain(folderName: String): InstanceData = InstanceData(
        id = id,
        instanceName = instanceName,
        versionFilter = versionFilter,
        clientFilter = clientFilter,
        version = version,
        loaderVersion = loaderVersion,
        directory = folderName,
        javaExec = javaExec,
        jvmArgs = jvmArgs,
        width = width,
        height = height,
        fullWindow = fullWindow,
        iconKey = iconKey.ifBlank { InstanceIcon.DEFAULT.key },
        sandboxEnabled = sandboxEnabled,
    )

    companion object {
        fun fromDomain(instance: InstanceData): InstanceManifest = InstanceManifest(
            id = instance.id,
            instanceName = instance.instanceName,
            versionFilter = instance.versionFilter.ifBlank { VersionType.release.name },
            clientFilter = instance.clientFilter.ifBlank { ClientType.vanilla.name },
            version = instance.version.ifBlank { "1.21.4" },
            loaderVersion = instance.loaderVersion,
            javaExec = instance.javaExec.ifBlank { "Default" },
            jvmArgs = instance.jvmArgs,
            width = instance.width,
            height = instance.height,
            fullWindow = instance.fullWindow,
            iconKey = instance.iconKey.ifBlank { InstanceIcon.DEFAULT.key },
            sandboxEnabled = instance.sandboxEnabled,
        )
    }
}

/**
 * Folder-autonomous [InstanceRepository] backed directly by `profiles/<folder>/instance.json`.
 *
 * Key guarantees:
 * - Each instance folder is self-contained and portable (no external `.db` needed as source of truth).
 * - New instances get clean, sanitized folder names (`my-survival`, `my-survival-2`).
 * - Legacy SQLite records from `db.db` are migrated once into `instance.json` without losing data.
 * - Any valid Minecraft instance folder on disk (even legacy `profiles/2` missing from the old DB)
 *   is automatically discovered, assigned a generated `instance.json`, and surfaced in the launcher.
 */
class FileSystemInstanceRepository(
    private val profilesDir: File = LauncherPaths.profiles,
    private val json: Json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
        isLenient = true
    },
    private val legacyDatabase: AppDatabase? = null,
    private val settingsRepository: SettingsRepository? = null,
) : InstanceRepository {

    private val lock = Any()
    private val logger = Logger.withTag("FileSystemInstanceRepository")
    private var legacyMigrated = false

    override fun getAll(): List<InstanceData> = synchronized(lock) {
        profilesDir.mkdirs()
        migrateLegacyDatabaseOnce()
        scanAndDiscoverInstances()
    }

    override fun getById(id: Int): InstanceData? = synchronized(lock) {
        if (id <= 0) return@synchronized null
        getAll().firstOrNull { it.id == id }
    }

    override fun insert(instance: InstanceData) {
        synchronized(lock) {
            profilesDir.mkdirs()
            migrateLegacyDatabaseOnce()
            val existing = scanAndDiscoverInstances()
            val assignedId = if (instance.id > 0 && existing.none { it.id == instance.id }) {
                instance.id
            } else {
                (existing.maxOfOrNull { it.id } ?: 0) + 1
            }

            val folderName = instance.directory.trim().takeIf {
                it.isNotBlank() && !File(it).isAbsolute && !File(profilesDir, it).exists()
            } ?: InstancePaths.allocateUniqueFolderName(instance.instanceName, profilesDir)

            val instanceDir = File(profilesDir, folderName).apply { mkdirs() }
            val persisted = instance.copy(
                id = assignedId,
                directory = folderName,
            )
            writeManifestAtomic(instanceDir, InstanceManifest.fromDomain(persisted))
        }
    }

    override fun update(instance: InstanceData) {
        synchronized(lock) {
            profilesDir.mkdirs()
            val existing = scanAndDiscoverInstances().firstOrNull { it.id == instance.id }
            val folderName = when {
                existing != null && existing.directory.isNotBlank() -> existing.directory
                instance.directory.isNotBlank() && !File(instance.directory).isAbsolute -> instance.directory
                else -> InstancePaths.allocateUniqueFolderName(instance.instanceName, profilesDir)
            }
            val instanceDir = File(profilesDir, folderName).apply { mkdirs() }
            val updated = instance.copy(directory = folderName)
            writeManifestAtomic(instanceDir, InstanceManifest.fromDomain(updated))
        }
    }

    override fun delete(id: Int) {
        synchronized(lock) {
            val target = scanAndDiscoverInstances().firstOrNull { it.id == id } ?: return
            val dir = InstancePaths.resolveProfileDir(target, profilesDir)
            val manifestFile = File(dir, InstancePaths.MANIFEST_FILE_NAME)
            if (manifestFile.exists()) {
                runCatching { manifestFile.delete() }
            }
            // Also clean up legacy DB row if present so it won't be re-migrated
            runCatching { legacyDatabase?.instanceQueries?.deleteInstance(id.toLong()) }
        }
    }

    /**
     * One-time non-destructive migration of any rows from the legacy SQLite `db.db`
     * into self-contained `instance.json` files inside each instance folder.
     *
     * Guarded by the persisted `LauncherSettings.hasCreatedLegacyTest` flag so that
     * once initial setup/migration has run on first launch, deleted legacy instances
     * (such as "Legacy Test") are never recreated on subsequent restarts.
     */
    private fun migrateLegacyDatabaseOnce() {
        if (legacyMigrated) return
        legacyMigrated = true

        if (settingsRepository?.getSettings()?.hasCreatedLegacyTest == true) {
            return
        }

        val db = legacyDatabase
        if (db != null) {
            val legacyRows = runCatching {
                db.instanceQueries.getInstances().executeAsList().map { it.toDomain() }
            }.getOrElse { err ->
                logger.w(err) { "Unable to read legacy SQLite instances during migration" }
                emptyList()
            }

            legacyRows.forEach { row ->
                val targetDir = resolveLegacyTargetDir(row)
                val manifestFile = File(targetDir, InstancePaths.MANIFEST_FILE_NAME)
                if (!manifestFile.exists()) {
                    targetDir.mkdirs()
                    val migrated = row.copy(directory = targetDir.name)
                    writeManifestAtomic(targetDir, InstanceManifest.fromDomain(migrated))
                    logger.i { "Migrated legacy instance #${row.id} ('${row.instanceName}') -> ${targetDir.name}/instance.json" }
                }
                // Remove migrated row from legacy DB so it can never be re-imported
                runCatching { db.instanceQueries.deleteInstance(row.id.toLong()) }
            }
        }

        // Persist the first-run flag immediately so subsequent launches never recreate legacy instances
        runCatching {
            settingsRepository?.updateSettings { current ->
                if (current.hasCreatedLegacyTest) current else current.copy(hasCreatedLegacyTest = true)
            }
        }
    }

    private fun resolveLegacyTargetDir(legacy: InstanceData): File {
        val numericDir = File(profilesDir, legacy.id.toString())
        if (numericDir.isDirectory) return numericDir

        val explicitDir = legacy.directory.trim()
        if (explicitDir.isNotBlank()) {
            val candidate = File(explicitDir)
            val resolved = if (candidate.isAbsolute) candidate else File(profilesDir, explicitDir)
            if (resolved.isDirectory) return resolved
        }

        // Folder did not exist yet on disk: give it a clean readable folder name
        val slug = InstancePaths.allocateUniqueFolderName(legacy.instanceName, profilesDir)
        return File(profilesDir, slug)
    }

    /**
     * Scans [profilesDir] for all real Minecraft instance folders:
     * 1. Reads existing `instance.json` manifests (ensuring unique positive IDs).
     * 2. Auto-detects valid unmanaged Minecraft folders (e.g. `profiles/2`, copied Prism/Modrinth folders)
     *    and generates an `instance.json` for them automatically.
     * 3. Ignores hidden folders, temporary folders, empty folders, and stray files.
     */
    private fun scanAndDiscoverInstances(): List<InstanceData> {
        val subdirs = profilesDir.listFiles()
            ?.filter { it.isDirectory && !shouldIgnoreDirectory(it) }
            ?.sortedBy { it.name.lowercase() }
            .orEmpty()

        val loaded = mutableListOf<Pair<File, InstanceManifest>>()
        val unmanagedValidDirs = mutableListOf<File>()

        for (dir in subdirs) {
            val manifestFile = File(dir, InstancePaths.MANIFEST_FILE_NAME)
            if (manifestFile.isFile) {
                val parsed = readManifest(manifestFile)
                if (parsed != null) {
                    loaded += dir to parsed
                } else if (isValidMinecraftInstanceDir(dir)) {
                    unmanagedValidDirs += dir
                }
            } else if (isValidMinecraftInstanceDir(dir)) {
                unmanagedValidDirs += dir
            }
        }

        // Normalize IDs so every loaded manifest has a unique positive ID
        val usedIds = mutableSetOf<Int>()
        var nextId = (loaded.mapNotNull { it.second.id.takeIf { id -> id > 0 } }.maxOrNull() ?: 0) + 1
        val result = mutableListOf<InstanceData>()

        for ((dir, manifest) in loaded) {
            val finalManifest = if (manifest.id <= 0 || manifest.id in usedIds) {
                val fixed = manifest.copy(id = nextId++)
                writeManifestAtomic(dir, fixed)
                fixed
            } else {
                manifest
            }
            usedIds += finalManifest.id
            result += finalManifest.toDomain(folderName = dir.name)
        }

        // Auto-register unmanaged valid Minecraft instance directories
        for (dir in unmanagedValidDirs) {
            val preferredNumericId = dir.name.toIntOrNull()?.takeIf { it > 0 && it !in usedIds }
            val assignedId = preferredNumericId ?: run {
                while (nextId in usedIds) nextId++
                nextId++
            }
            usedIds += assignedId

            val inferred = inferManifestForDirectory(dir, assignedId)
            writeManifestAtomic(dir, inferred)
            logger.i { "Auto-discovered Minecraft instance in '${dir.name}' -> generated instance.json (id=$assignedId)" }
            result += inferred.toDomain(folderName = dir.name)
        }

        return result.sortedBy { it.id }
    }

    private fun readManifest(file: File): InstanceManifest? = runCatching {
        json.decodeFromString(InstanceManifest.serializer(), file.readText(Charsets.UTF_8))
    }.onFailure { err ->
        logger.w(err) { "Failed to parse ${file.absolutePath}" }
    }.getOrNull()

    private fun writeManifestAtomic(instanceDir: File, manifest: InstanceManifest) {
        instanceDir.mkdirs()
        val target = File(instanceDir, InstancePaths.MANIFEST_FILE_NAME)
        val tmp = File(instanceDir, "${InstancePaths.MANIFEST_FILE_NAME}.tmp")
        val content = json.encodeToString(InstanceManifest.serializer(), manifest)
        tmp.writeText(content, Charsets.UTF_8)
        runCatching {
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }.onFailure {
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    companion object {
        private val IGNORED_DIR_NAMES = setOf("tmp", "temp", "cache", ".cache", ".trash")

        private val MINECRAFT_MARKER_FILES = setOf(
            "options.txt",
            "servers.dat",
            "servers.dat_old",
            ".moddy_resources.json",
            "modrinth.index.json",
            "mmc-pack.json",
            "instance.cfg",
            "usercache.json",
        )

        private val MINECRAFT_MARKER_DIRS = setOf(
            "saves",
            "mods",
            "config",
            "versions",
            "resourcepacks",
            "shaderpacks",
            "datapacks",
            "logs",
            "crash-reports",
            "screenshots",
        )

        internal fun shouldIgnoreDirectory(dir: File): Boolean {
            val lower = dir.name.lowercase()
            return lower.startsWith(".") ||
                lower.endsWith(".tmp") ||
                lower.endsWith(".temp") ||
                lower in IGNORED_DIR_NAMES
        }

        /**
         * Determines whether [dir] represents a real Minecraft instance folder rather than
         * an empty, temporary, or unrelated folder.
         */
        internal fun isValidMinecraftInstanceDir(dir: File): Boolean {
            if (!dir.isDirectory || shouldIgnoreDirectory(dir)) return false
            val entries = dir.listFiles() ?: return false
            if (entries.isEmpty()) return false

            // Direct Minecraft marker file (options.txt, servers.dat, .moddy_resources.json, etc.)
            if (entries.any { it.isFile && it.name.lowercase() in MINECRAFT_MARKER_FILES }) {
                return true
            }

            // Standard Minecraft subdirectories
            val matchingDirs = entries.filter { it.isDirectory && it.name.lowercase() in MINECRAFT_MARKER_DIRS }
            if (matchingDirs.isEmpty()) return false

            // Any standard Minecraft subdir that actually contains files/worlds/mods
            if (matchingDirs.any { sub -> (sub.listFiles()?.isNotEmpty() == true) }) {
                return true
            }

            // Or at least 3 standard Minecraft subdirectories together (e.g., an initialized ProfileDirectory)
            return matchingDirs.size >= 3
        }

        /**
         * Builds a reasonable default [InstanceManifest] for an unmanaged Minecraft folder on disk,
         * inferring display name, modloader (Fabric / Quilt / NeoForge / Forge / Vanilla), and version.
         */
        internal fun inferManifestForDirectory(dir: File, assignedId: Int): InstanceManifest {
            val displayName = inferDisplayName(dir.name)
            val inferredLoader = inferLoaderFromMods(File(dir, "mods"))
            val inferredVersion = inferMinecraftVersion(dir) ?: "1.21.4"

            return InstanceManifest(
                id = assignedId,
                instanceName = displayName,
                versionFilter = VersionType.release.name,
                clientFilter = inferredLoader.name,
                version = inferredVersion,
                iconKey = InstanceIcon.DEFAULT.key,
            )
        }

        private fun inferDisplayName(folderName: String): String {
            if (folderName.all(Char::isDigit)) {
                return "Instance $folderName"
            }
            return folderName
                .replace('-', ' ')
                .replace('_', ' ')
                .trim()
                .split(Regex("\\s+"))
                .filter { it.isNotBlank() }
                .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
                .ifBlank { folderName }
        }

        private fun inferLoaderFromMods(modsDir: File): ClientType {
            if (!modsDir.isDirectory) return ClientType.vanilla
            val jars = modsDir.listFiles { f -> f.isFile && f.extension.equals("jar", ignoreCase = true) }
                ?.take(12)
                .orEmpty()
            if (jars.isEmpty()) return ClientType.vanilla

            var sawFabric = false
            var sawQuilt = false
            var sawNeoForge = false
            var sawForge = false

            for (jar in jars) {
                runCatching {
                    ZipFile(jar).use { zip ->
                        if (zip.getEntry("quilt.mod.json") != null) sawQuilt = true
                        if (zip.getEntry("fabric.mod.json") != null) sawFabric = true
                        if (zip.getEntry("META-INF/neoforge.mods.toml") != null) sawNeoForge = true
                        if (zip.getEntry("META-INF/mods.toml") != null || zip.getEntry("mcmod.info") != null) sawForge = true
                    }
                }
            }

            return when {
                sawQuilt -> ClientType.quilt
                sawFabric -> ClientType.fabric
                sawNeoForge -> ClientType.neo_forge
                sawForge -> ClientType.forge
                else -> ClientType.vanilla
            }
        }

        private fun inferMinecraftVersion(dir: File): String? {
            val versionRegex = Regex("\\b(1\\.\\d+(?:\\.\\d+)?|2\\d\\.\\d+(?:\\.\\d+)?)\\b")
            // 1. Check versions/ subfolder names
            val versionsDir = File(dir, "versions")
            if (versionsDir.isDirectory) {
                val found = versionsDir.listFiles()
                    ?.filter { it.isDirectory }
                    ?.firstNotNullOfOrNull { versionRegex.find(it.name)?.value }
                if (found != null) return found
            }
            // 2. Check folder name itself (e.g. "survival-1.21.4")
            versionRegex.find(dir.name)?.value?.let { return it }
            return null
        }
    }
}

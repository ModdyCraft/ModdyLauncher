package com.moddy.moddylauncher.data.local

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.util.LaunchArgResolver
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.FabricLoaderEntry
import com.moddy.moddylauncher.domain.model.LoaderVersionStability
import com.moddy.moddylauncher.domain.model.ModLoaderLibrary
import com.moddy.moddylauncher.domain.model.ModLoaderProfile
import com.moddy.moddylauncher.domain.model.ModLoaderVersion
import com.moddy.moddylauncher.domain.model.NeoForgeVersionsResponse
import com.moddy.moddylauncher.domain.repository.DownloadRepository
import com.moddy.moddylauncher.domain.repository.ModLoaderRepository
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.util.zip.ZipFile

class ModLoaderRepositoryImpl(
    private val httpClient: HttpClient,
    private val downloader: DownloadRepository,
    private val json: Json,
) : ModLoaderRepository {

    private var cachedForgeVersions: List<String>? = null
    private var cachedForgePromotions: Map<String, String>? = null
    private var cachedNeoForgeVersions: List<String>? = null

    override suspend fun getLoaderVersions(
        loader: ClientType,
        minecraftVersion: String,
    ): List<ModLoaderVersion> {
        if (minecraftVersion.isBlank()) return emptyList()
        return when (loader) {
            ClientType.fabric -> fetchFabricVersions(minecraftVersion)
            ClientType.quilt -> fetchQuiltVersions(minecraftVersion)
            ClientType.neo_forge -> fetchNeoForgeVersions(minecraftVersion)
            ClientType.forge -> fetchForgeVersions(minecraftVersion)
            else -> emptyList()
        }
    }

    override fun isModLoaderReady(
        loader: ClientType,
        minecraftVersion: String,
        loaderVersion: String,
    ): Boolean {
        if (loader == ClientType.vanilla || loader == ClientType.optifine) return true
        if (loaderVersion.isBlank()) return false
        val profileFile = profileFileFor(loader, minecraftVersion, loaderVersion)
        if (!profileFile.exists() || profileFile.length() == 0L) return false
        return when (loader) {
            ClientType.fabric, ClientType.quilt -> true
            ClientType.forge, ClientType.neo_forge -> installedMarkerFor(loader, minecraftVersion, loaderVersion).exists()
            ClientType.vanilla, ClientType.optifine -> true
        }
    }

    override suspend fun prepareModLoader(
        loader: ClientType,
        minecraftVersion: String,
        loaderVersion: String,
        jre: File,
        output: (String) -> Unit,
        forceReinstall: Boolean,
    ): ModLoaderProfile? {
        if (loader == ClientType.vanilla || loader == ClientType.optifine) return null

        val resolvedLoaderVersion = loaderVersion.ifBlank {
            getLoaderVersions(loader, minecraftVersion).firstOrNull()?.version
                ?: error("No ${loader.displayName} builds available for Minecraft $minecraftVersion.")
        }

        return when (loader) {
            ClientType.fabric -> prepareFabric(minecraftVersion, resolvedLoaderVersion, output, forceReinstall)
            ClientType.quilt -> prepareQuilt(minecraftVersion, resolvedLoaderVersion, output, forceReinstall)
            ClientType.neo_forge -> prepareInstallerLoader(
                loader = ClientType.neo_forge,
                minecraftVersion = minecraftVersion,
                loaderVersion = resolvedLoaderVersion,
                installerUrl = "https://maven.neoforged.net/releases/net/neoforged/neoforge/$resolvedLoaderVersion/neoforge-$resolvedLoaderVersion-installer.jar",
                defaultMavenRepo = "https://maven.neoforged.net/releases/",
                jre = jre,
                output = output,
                forceReinstall = forceReinstall,
            )

            ClientType.forge -> {
                val fullForgeId = if (resolvedLoaderVersion.startsWith("$minecraftVersion-")) {
                    resolvedLoaderVersion
                } else {
                    "$minecraftVersion-$resolvedLoaderVersion"
                }
                prepareInstallerLoader(
                    loader = ClientType.forge,
                    minecraftVersion = minecraftVersion,
                    loaderVersion = resolvedLoaderVersion,
                    installerUrl = "https://maven.minecraftforge.net/net/minecraftforge/forge/$fullForgeId/forge-$fullForgeId-installer.jar",
                    defaultMavenRepo = "https://maven.minecraftforge.net/",
                    jre = jre,
                    output = output,
                    forceReinstall = forceReinstall,
                )
            }

            ClientType.vanilla, ClientType.optifine -> null
        }
    }

    // ==============================
    // Fabric & Quilt
    // ==============================

    private suspend fun fetchFabricVersions(minecraftVersion: String): List<ModLoaderVersion> {
        val entries = httpClient
            .get("https://meta.fabricmc.net/v2/versions/loader/$minecraftVersion")
            .body<List<FabricLoaderEntry>>()
        val firstStableVersion = entries.firstOrNull {
            LoaderVersionStability.infer(it.loader.version, it.loader.stable) == LoaderVersionStability.RELEASE
        }?.loader?.version
        return entries.mapIndexed { idx, entry ->
            val stability = LoaderVersionStability.infer(entry.loader.version, entry.loader.stable)
            ModLoaderVersion(
                loader = ClientType.fabric,
                version = entry.loader.version,
                stable = stability == LoaderVersionStability.RELEASE,
                stability = stability,
                recommended = entry.loader.version == firstStableVersion,
                isLatest = idx == 0,
            )
        }
    }

    private suspend fun fetchQuiltVersions(minecraftVersion: String): List<ModLoaderVersion> {
        val entries = httpClient
            .get("https://meta.quiltmc.org/v3/versions/loader/$minecraftVersion")
            .body<List<FabricLoaderEntry>>()
        val firstStableVersion = entries.firstOrNull {
            LoaderVersionStability.infer(it.loader.version, it.loader.stable) == LoaderVersionStability.RELEASE
        }?.loader?.version
        return entries.mapIndexed { idx, entry ->
            val stability = LoaderVersionStability.infer(entry.loader.version, entry.loader.stable)
            ModLoaderVersion(
                loader = ClientType.quilt,
                version = entry.loader.version,
                stable = stability == LoaderVersionStability.RELEASE,
                stability = stability,
                recommended = entry.loader.version == firstStableVersion,
                isLatest = idx == 0,
            )
        }
    }

    private suspend fun prepareFabric(
        minecraftVersion: String,
        loaderVersion: String,
        output: (String) -> Unit,
        forceReinstall: Boolean,
    ): ModLoaderProfile {
        val profileFile = profileFileFor(ClientType.fabric, minecraftVersion, loaderVersion)
        val profile = if (!forceReinstall && profileFile.exists() && profileFile.length() > 0L) {
            output("[FABRIC] Using cached Fabric profile $loaderVersion")
            json.decodeFromString<ModLoaderProfile>(profileFile.readText())
        } else {
            output("[FABRIC] Fetching Fabric $loaderVersion profile for Minecraft $minecraftVersion...")
            val raw = httpClient
                .get("https://meta.fabricmc.net/v2/versions/loader/$minecraftVersion/$loaderVersion/profile/json")
                .bodyAsText()
            profileFile.parentFile?.mkdirs()
            profileFile.writeText(raw)
            json.decodeFromString<ModLoaderProfile>(raw)
        }

        downloadProfileLibraries(
            libraries = profile.libraries.filter(::isModLoaderLibraryAllowed),
            defaultMavenRepo = "https://maven.fabricmc.net/",
            output = output,
            forceRedownload = forceReinstall,
        )
        return profile
    }

    private suspend fun prepareQuilt(
        minecraftVersion: String,
        loaderVersion: String,
        output: (String) -> Unit,
        forceReinstall: Boolean,
    ): ModLoaderProfile {
        val profileFile = profileFileFor(ClientType.quilt, minecraftVersion, loaderVersion)
        val profile = if (!forceReinstall && profileFile.exists() && profileFile.length() > 0L) {
            output("[QUILT] Using cached Quilt profile $loaderVersion")
            json.decodeFromString<ModLoaderProfile>(profileFile.readText())
        } else {
            output("[QUILT] Fetching Quilt $loaderVersion profile for Minecraft $minecraftVersion...")
            val raw = httpClient
                .get("https://meta.quiltmc.org/v3/versions/loader/$minecraftVersion/$loaderVersion/profile/json")
                .bodyAsText()
            profileFile.parentFile?.mkdirs()
            profileFile.writeText(raw)
            json.decodeFromString<ModLoaderProfile>(raw)
        }

        downloadProfileLibraries(
            libraries = profile.libraries.filter(::isModLoaderLibraryAllowed),
            defaultMavenRepo = "https://maven.quiltmc.org/repository/release/",
            output = output,
            forceRedownload = forceReinstall,
        )
        return profile
    }

    // ==============================
    // Forge & NeoForge
    // ==============================

    private suspend fun fetchNeoForgeVersions(minecraftVersion: String): List<ModLoaderVersion> {
        val all = cachedNeoForgeVersions ?: httpClient
            .get("https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/neoforge")
            .body<NeoForgeVersionsResponse>()
            .versions
            .also { cachedNeoForgeVersions = it }

        val prefixes = neoForgePrefixesFor(minecraftVersion)
        if (prefixes.isEmpty()) return emptyList()

        val matched = prefixes
            .asSequence()
            .map { prefix -> all.filter { it.startsWith(prefix) } }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()

        val sorted = matched.sortedWith(::compareLoaderVersionsDesc)
        val firstStableVersion = sorted.firstOrNull { LoaderVersionStability.infer(it) == LoaderVersionStability.RELEASE }
        return sorted.mapIndexed { idx, version ->
            val stability = LoaderVersionStability.infer(version)
            ModLoaderVersion(
                loader = ClientType.neo_forge,
                version = version,
                stable = stability == LoaderVersionStability.RELEASE,
                stability = stability,
                recommended = version == firstStableVersion,
                isLatest = idx == 0,
            )
        }
    }

    private suspend fun fetchForgePromotions(): Map<String, String> {
        cachedForgePromotions?.let { return it }
        val promos = runCatching {
            val raw = httpClient
                .get("https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json")
                .bodyAsText()
            val root = json.parseToJsonElement(raw).jsonObject
            val mapObj = root["promos"]?.jsonObject ?: return@runCatching emptyMap()
            mapObj.entries.mapNotNull { (k, v) ->
                (v as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }?.let { k to it }
            }.toMap()
        }.getOrDefault(emptyMap())
        if (promos.isNotEmpty()) {
            cachedForgePromotions = promos
        }
        return promos
    }

    private suspend fun fetchForgeVersions(minecraftVersion: String): List<ModLoaderVersion> {
        val all = cachedForgeVersions ?: parseForgeMetadataXml(
            httpClient
                .get("https://maven.minecraftforge.net/net/minecraftforge/forge/maven-metadata.xml")
                .bodyAsText(),
        ).also { cachedForgeVersions = it }

        val promos = fetchForgePromotions()
        val promoRecommended = promos["$minecraftVersion-recommended"]
        val promoLatest = promos["$minecraftVersion-latest"]

        val prefix = "$minecraftVersion-"
        val sorted = all
            .filter { it.startsWith(prefix) }
            .map { it.removePrefix(prefix) }
            .distinct()
            .sortedWith(::compareLoaderVersionsDesc)

        val fallbackRecommended = promoRecommended
            ?: sorted.firstOrNull { LoaderVersionStability.infer(it) == LoaderVersionStability.RELEASE }

        return sorted.mapIndexed { idx, version ->
            val stability = LoaderVersionStability.infer(version)
            ModLoaderVersion(
                loader = ClientType.forge,
                version = version,
                stable = stability == LoaderVersionStability.RELEASE,
                stability = stability,
                recommended = version == fallbackRecommended,
                isLatest = idx == 0 || version == promoLatest,
            )
        }
    }

    private suspend fun prepareInstallerLoader(
        loader: ClientType,
        minecraftVersion: String,
        loaderVersion: String,
        installerUrl: String,
        defaultMavenRepo: String,
        jre: File,
        output: (String) -> Unit,
        forceReinstall: Boolean,
    ): ModLoaderProfile {
        val profileFile = profileFileFor(loader, minecraftVersion, loaderVersion)
        val installedMarker = installedMarkerFor(loader, minecraftVersion, loaderVersion)

        // Ensure official Mojang subdirectory layout (<meta>/versions/<mc>/<mc>.jar + .json)
        // exists so Forge & NeoForge headless installers locate the vanilla client JAR cleanly
        // and execute all client-mapping / patching processors.
        syncOfficialMojangVersionLayout(minecraftVersion)

        if (forceReinstall || !profileFile.exists() || !installedMarker.exists()) {
            val installersDir = File(LauncherPaths.meta, "installers").apply { mkdirs() }
            val installerJar = File(installersDir, "${loader.name}-$minecraftVersion-$loaderVersion-installer.jar")

            output("[${loader.displayName.uppercase()}] Downloading installer $loaderVersion...")
            downloader.downloadFile(
                url = installerUrl,
                destination = installerJar,
                output = output,
                forceRedownload = forceReinstall,
            )

            // Extract version.json (or legacy install_profile.json -> versionInfo)
            val extractedProfileJson = withContext(Dispatchers.IO) {
                extractVersionProfileFromInstaller(installerJar)
            }
            profileFile.parentFile?.mkdirs()
            profileFile.writeText(extractedProfileJson)

            // Ensure launcher_profiles.json exists in LauncherPaths.meta for headless installer
            val launcherProfiles = File(LauncherPaths.meta, "launcher_profiles.json")
            if (!launcherProfiles.exists()) {
                launcherProfiles.writeText("""{"profiles":{}}""")
            }

            output("[${loader.displayName.uppercase()}] Running headless installer (processors & patches)...")
            runHeadlessInstaller(jre, installerJar, output)

            // Prefer installer-generated profile JSON under meta/versions/<profileId>/<profileId>.json if written
            val extractedProfile = runCatching { json.decodeFromString<ModLoaderProfile>(extractedProfileJson) }.getOrNull()
            val installerWrittenJson = extractedProfile?.id?.takeIf { it.isNotBlank() }?.let { id ->
                File(File(LauncherPaths.versions, id), "$id.json")
            }
            if (installerWrittenJson != null && installerWrittenJson.exists() && installerWrittenJson.length() > 0L) {
                profileFile.writeText(installerWrittenJson.readText())
            }

            installedMarker.writeText("installed=$loaderVersion\njava=${jre.absolutePath}")
        } else {
            output("[${loader.displayName.uppercase()}] Using cached ${loader.displayName} $loaderVersion installation.")
        }

        val profile = json.decodeFromString<ModLoaderProfile>(profileFile.readText())
        val allowedLibs = profile.libraries.filter(::isModLoaderLibraryAllowed)
        downloadProfileLibraries(
            libraries = allowedLibs,
            defaultMavenRepo = defaultMavenRepo,
            output = output,
            forceRedownload = false,
        )
        return profile.copy(libraries = allowedLibs)
    }

    /**
     * Mirrors ModdyLauncher's flat `meta/versions/<mc>.jar` & `.json` into the standard
     * Mojang subdirectory `meta/versions/<mc>/<mc>.jar` & `.json` expected by Forge and
     * NeoForge headless `--installClient` processors.
     */
    private fun syncOfficialMojangVersionLayout(minecraftVersion: String) {
        val flatJar = File(LauncherPaths.versions, "$minecraftVersion.jar")
        val flatJson = File(LauncherPaths.versions, "$minecraftVersion.json")
        val nestedDir = File(LauncherPaths.versions, minecraftVersion).apply { mkdirs() }
        val nestedJar = File(nestedDir, "$minecraftVersion.jar")
        val nestedJson = File(nestedDir, "$minecraftVersion.json")

        if (flatJar.exists() && flatJar.length() > 0L && (!nestedJar.exists() || nestedJar.length() != flatJar.length())) {
            runCatching { flatJar.copyTo(nestedJar, overwrite = true) }
        }
        if (flatJson.exists() && flatJson.length() > 0L && (!nestedJson.exists() || nestedJson.length() != flatJson.length())) {
            runCatching { flatJson.copyTo(nestedJson, overwrite = true) }
        }
    }

    private suspend fun runHeadlessInstaller(
        jre: File,
        installerJar: File,
        output: (String) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val javaCmd = if (LauncherPaths.isWindows && jre.name.equals("javaw.exe", ignoreCase = true)) {
            File(jre.parentFile, "java.exe").takeIf { it.exists() } ?: jre
        } else {
            jre
        }

        val process = ProcessBuilder(
            javaCmd.absolutePath,
            "-Djava.awt.headless=true",
            "-jar",
            installerJar.absolutePath,
            "--installClient",
            LauncherPaths.meta.absolutePath,
        )
            .directory(LauncherPaths.meta)
            .redirectErrorStream(true)
            .start()

        val tailLines = ArrayDeque<String>(20)
        process.inputStream.bufferedReader().useLines { lines ->
            lines.forEach { line ->
                if (line.isNotBlank()) {
                    output("[INSTALLER] $line")
                    if (tailLines.size >= 15) tailLines.removeFirst()
                    tailLines.addLast(line)
                }
            }
        }

        val finished = process.waitFor(5L, java.util.concurrent.TimeUnit.MINUTES)
        if (!finished) {
            process.destroyForcibly()
            error("Modloader installer timed out after 5 minutes.")
        }
        val exitCode = process.exitValue()
        if (exitCode != 0) {
            val detail = tailLines.lastOrNull { it.contains("error", ignoreCase = true) || it.contains("exception", ignoreCase = true) }
                ?: tailLines.lastOrNull()
                ?: "exit code $exitCode"
            error("Modloader installer failed (code $exitCode): $detail")
        }
    }

    private fun extractVersionProfileFromInstaller(installerJar: File): String {
        ZipFile(installerJar).use { zip ->
            val versionEntry = zip.getEntry("version.json")
            if (versionEntry != null) {
                return zip.getInputStream(versionEntry).bufferedReader().readText()
            }
            val legacyProfile = zip.getEntry("install_profile.json")
                ?: error("Installer archive does not contain version.json or install_profile.json.")
            val root = json.parseToJsonElement(zip.getInputStream(legacyProfile).bufferedReader().readText()).jsonObject
            val versionInfo = root["versionInfo"]
                ?: error("install_profile.json does not contain versionInfo.")
            return versionInfo.toString()
        }
    }

    private suspend fun downloadProfileLibraries(
        libraries: List<ModLoaderLibrary>,
        defaultMavenRepo: String,
        output: (String) -> Unit,
        forceRedownload: Boolean = false,
    ) {
        val downloads = libraries.mapNotNull { lib ->
            resolveLibraryDownload(lib, defaultMavenRepo, forceRedownload)
        }
        if (downloads.isNotEmpty()) {
            if (forceRedownload) {
                downloads.forEach { (url, dest) ->
                    downloader.downloadFile(url = url, destination = dest, output = output, forceRedownload = true)
                }
            } else {
                downloader.downloadFilesInParallel(
                    files = downloads,
                    maxParallelDownloads = 6,
                    output = output,
                )
            }
        }
    }

    private fun profileFileFor(loader: ClientType, mcVersion: String, loaderVersion: String): File {
        val safeName = "${loader.name}-$mcVersion-$loaderVersion".replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(LauncherPaths.versions, "$safeName.json")
    }

    private fun installedMarkerFor(loader: ClientType, mcVersion: String, loaderVersion: String): File {
        val safeName = "${loader.name}-$mcVersion-$loaderVersion".replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(LauncherPaths.versions, "$safeName.installed")
    }

    companion object {
        fun isModLoaderLibraryAllowed(
            lib: ModLoaderLibrary,
            currentOs: String = LauncherPaths.currentMojangOs(),
        ): Boolean {
            val rules = lib.rules ?: return true
            if (rules.isEmpty()) return true
            var allowed = false
            for (rule in rules) {
                val os = rule.os
                if (os == null) {
                    allowed = rule.action == "allow"
                } else if (os.name.equals(currentOs, ignoreCase = true)) {
                    allowed = rule.action == "allow"
                }
            }
            return allowed
        }

        /**
         * Detects modern Forge (1.17+ / 1.20+ / 1.21+) and NeoForge (1.20+ / 26.1+)
         * JPMS / BootstrapLauncher profiles that patch and load Minecraft via `-p` module-path
         * and must NOT have the raw vanilla `<mc>.jar` appended to `-cp`.
         */
        fun isModularBootstrapLoader(profile: ModLoaderProfile): Boolean {
            val main = profile.mainClass.lowercase()
            if (
                main.contains("bootstraplauncher") ||
                main.contains("forgebootstrap") ||
                main.contains("net.neoforged.fml.startup") ||
                main.contains("modlauncher.launcher")
            ) {
                return true
            }
            val jvmTokens = profile.arguments?.jvm.orEmpty().flatMap { el ->
                when (el) {
                    is JsonPrimitive -> listOf(el.content)
                    is JsonObject -> when (val v = el["value"]) {
                        is JsonPrimitive -> listOf(v.content)
                        is JsonArray -> v.filterIsInstance<JsonPrimitive>().map { it.content }
                        else -> emptyList()
                    }
                    else -> emptyList()
                }
            }
            return jvmTokens.any { token ->
                token == "-p" ||
                    token == "--module-path" ||
                    token == "--add-modules" ||
                    token.startsWith("-DignoreList=")
            }
        }

        fun resolveLibraryFile(lib: ModLoaderLibrary): File {
            val path = lib.downloads?.artifact?.path?.takeIf { it.isNotBlank() }
                ?: mavenCoordinateToPath(lib.name)
            return File(LauncherPaths.libraries, path)
        }

        fun resolveLibraryDownload(
            lib: ModLoaderLibrary,
            defaultMavenRepo: String,
            forceRedownload: Boolean = false,
        ): Pair<String, File>? {
            val dest = resolveLibraryFile(lib)
            if (!forceRedownload && dest.exists() && dest.length() > 0L) return null

            // Forge/NeoForge installer-generated artifacts (e.g. client-srg, universal patches)
            // have an explicit empty `downloads.artifact.url == ""` and are created locally by processors.
            val artifact = lib.downloads?.artifact
            if (artifact != null && artifact.url.isBlank() && lib.url.isNullOrBlank()) {
                return null
            }

            val explicitUrl = artifact?.url?.takeIf { it.isNotBlank() }
            val url = explicitUrl ?: run {
                val repoBase = (lib.url?.takeIf { it.isNotBlank() } ?: defaultMavenRepo).let {
                    if (it.endsWith("/")) it else "$it/"
                }
                repoBase + mavenCoordinateToPath(lib.name)
            }
            return url to dest
        }

        /**
         * Deduplication key for libraries preserving distinct classifiers (e.g. `natives-linux`,
         * `universal`, `client`, `extra`) so native/classifier jars are never dropped.
         */
        fun libraryDedupeKey(coordinate: String): String {
            val withoutExt = coordinate.substringBefore("@")
            val parts = withoutExt.split(":")
            if (parts.size < 2) return coordinate.lowercase()
            val group = parts[0].lowercase()
            val artifact = parts[1].lowercase()
            val classifier = parts.getOrNull(3)?.lowercase().orEmpty()
            return if (classifier.isNotBlank()) "$group:$artifact:$classifier" else "$group:$artifact"
        }

        /**
         * Converts Maven coordinates (`group:artifact:version[:classifier][@ext]`)
         * to relative repository path (`group/path/artifact/version/artifact-version[-classifier].ext`).
         */
        fun mavenCoordinateToPath(coordinate: String): String {
            val extSplit = coordinate.split("@", limit = 2)
            val extension = extSplit.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "jar"
            val parts = extSplit[0].split(":")
            require(parts.size >= 3) { "Invalid Maven coordinate: $coordinate" }

            val groupPath = parts[0].replace('.', '/')
            val artifact = parts[1]
            val version = parts[2]
            val classifier = parts.getOrNull(3)?.takeIf { it.isNotBlank() }
            val fileName = if (classifier != null) {
                "$artifact-$version-$classifier.$extension"
            } else {
                "$artifact-$version.$extension"
            }
            return "$groupPath/$artifact/$version/$fileName"
        }

        /**
         * Maps Minecraft version to NeoForge version prefixes:
         * - Legacy 1.x scheme: `1.21.4` -> `21.4.`, `1.21` -> `21.0.`, `1.20.4` -> `20.4.`
         * - Year-based 26.x+ scheme: `26.1` -> `26.1.`, `26.1.1` -> `26.1.1.` (fallback `26.1.`)
         */
        fun neoForgePrefixesFor(mcVersion: String): List<String> {
            val cleaned = mcVersion.trim().substringBefore('-').substringBefore('+')
            val parts = cleaned.split(".")
            val first = parts.getOrNull(0)?.toIntOrNull() ?: return emptyList()
            val second = parts.getOrNull(1)?.toIntOrNull() ?: return emptyList()

            return if (first == 1) {
                if (second < 20) return emptyList()
                val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0
                listOf("$second.$patch.")
            } else if (first >= 26) {
                val patch = parts.getOrNull(2)?.toIntOrNull()
                if (patch != null) {
                    listOf("$first.$second.$patch.", "$first.$second.")
                } else {
                    listOf("$first.$second.")
                }
            } else {
                emptyList()
            }
        }

        fun neoForgePrefixFor(mcVersion: String): String? =
            neoForgePrefixesFor(mcVersion).firstOrNull()

        fun parseForgeMetadataXml(xml: String): List<String> {
            return Regex("<version>([^<]+)</version>")
                .findAll(xml)
                .map { it.groupValues[1].trim() }
                .filter { it.isNotEmpty() }
                .toList()
        }

        /**
         * Compares two loader version strings numerically (newest first), e.g.
         * `36.2.42` > `36.2.34` > `36.0.0`, and stable `21.4.0` > prerelease `21.4.0-beta`.
         */
        fun compareLoaderVersionsDesc(a: String, b: String): Int = compareLoaderVersionsAsc(b, a)

        fun compareLoaderVersionsAsc(a: String, b: String): Int {
            val (aCore, aPre) = splitVersionCore(a)
            val (bCore, bPre) = splitVersionCore(b)
            val maxLen = maxOf(aCore.size, bCore.size)
            for (i in 0 until maxLen) {
                val n1 = aCore.getOrElse(i) { 0 }
                val n2 = bCore.getOrElse(i) { 0 }
                if (n1 != n2) return n1.compareTo(n2)
            }
            if (aPre == null && bPre != null) return 1
            if (aPre != null && bPre == null) return -1
            if (aPre != null && bPre != null) return aPre.compareTo(bPre)
            return a.compareTo(b)
        }

        private fun splitVersionCore(version: String): Pair<List<Int>, String?> {
            val trimmed = version.trim()
            val dashIdx = trimmed.indexOf('-')
            val core = if (dashIdx >= 0) trimmed.substring(0, dashIdx) else trimmed
            val pre = if (dashIdx >= 0) trimmed.substring(dashIdx + 1).lowercase().takeIf { it.isNotBlank() } else null
            val numbers = core.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
            return numbers to pre
        }
    }
}

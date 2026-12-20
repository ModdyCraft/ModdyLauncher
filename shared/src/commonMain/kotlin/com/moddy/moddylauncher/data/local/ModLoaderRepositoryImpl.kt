package com.moddy.moddylauncher.data.local

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.FabricLoaderEntry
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
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.util.zip.ZipFile

class ModLoaderRepositoryImpl(
    private val httpClient: HttpClient,
    private val downloader: DownloadRepository,
    private val json: Json,
) : ModLoaderRepository {

    private var cachedForgeVersions: List<String>? = null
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
        if (!profileFile.exists()) return false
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
    ): ModLoaderProfile? {
        if (loader == ClientType.vanilla || loader == ClientType.optifine) return null

        val resolvedLoaderVersion = loaderVersion.ifBlank {
            getLoaderVersions(loader, minecraftVersion).firstOrNull()?.version
                ?: error("No hay versiones de ${loader.displayName} disponibles para Minecraft $minecraftVersion.")
        }

        return when (loader) {
            ClientType.fabric -> prepareFabric(minecraftVersion, resolvedLoaderVersion, output)
            ClientType.quilt -> prepareQuilt(minecraftVersion, resolvedLoaderVersion, output)
            ClientType.neo_forge -> prepareInstallerLoader(
                loader = ClientType.neo_forge,
                minecraftVersion = minecraftVersion,
                loaderVersion = resolvedLoaderVersion,
                installerUrl = "https://maven.neoforged.net/releases/net/neoforged/neoforge/$resolvedLoaderVersion/neoforge-$resolvedLoaderVersion-installer.jar",
                defaultMavenRepo = "https://maven.neoforged.net/releases/",
                jre = jre,
                output = output,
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
        return entries.map {
            ModLoaderVersion(
                loader = ClientType.fabric,
                version = it.loader.version,
                stable = it.loader.stable,
            )
        }
    }

    private suspend fun fetchQuiltVersions(minecraftVersion: String): List<ModLoaderVersion> {
        val entries = httpClient
            .get("https://meta.quiltmc.org/v3/versions/loader/$minecraftVersion")
            .body<List<FabricLoaderEntry>>()
        return entries.map {
            ModLoaderVersion(
                loader = ClientType.quilt,
                version = it.loader.version,
                stable = !it.loader.version.contains("beta", ignoreCase = true),
            )
        }
    }

    private suspend fun prepareFabric(
        minecraftVersion: String,
        loaderVersion: String,
        output: (String) -> Unit,
    ): ModLoaderProfile {
        val profileFile = profileFileFor(ClientType.fabric, minecraftVersion, loaderVersion)
        val profile = if (profileFile.exists()) {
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
            libraries = profile.libraries,
            defaultMavenRepo = "https://maven.fabricmc.net/",
            output = output,
        )
        return profile
    }

    private suspend fun prepareQuilt(
        minecraftVersion: String,
        loaderVersion: String,
        output: (String) -> Unit,
    ): ModLoaderProfile {
        val profileFile = profileFileFor(ClientType.quilt, minecraftVersion, loaderVersion)
        val profile = if (profileFile.exists()) {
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
            libraries = profile.libraries,
            defaultMavenRepo = "https://maven.quiltmc.org/repository/release/",
            output = output,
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

        val prefix = neoForgePrefixFor(minecraftVersion) ?: return emptyList()
        return all
            .filter { it.startsWith(prefix) }
            .reversed()
            .map { version ->
                ModLoaderVersion(
                    loader = ClientType.neo_forge,
                    version = version,
                    stable = !version.contains("beta", ignoreCase = true) && !version.contains("alpha", ignoreCase = true),
                )
            }
    }

    private suspend fun fetchForgeVersions(minecraftVersion: String): List<ModLoaderVersion> {
        val all = cachedForgeVersions ?: parseForgeMetadataXml(
            httpClient
                .get("https://maven.minecraftforge.net/net/minecraftforge/forge/maven-metadata.xml")
                .bodyAsText(),
        ).also { cachedForgeVersions = it }

        val prefix = "$minecraftVersion-"
        return all
            .filter { it.startsWith(prefix) }
            .map { it.removePrefix(prefix) }
            .reversed()
            .map { version ->
                ModLoaderVersion(
                    loader = ClientType.forge,
                    version = version,
                    stable = true,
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
    ): ModLoaderProfile {
        val profileFile = profileFileFor(loader, minecraftVersion, loaderVersion)
        val installedMarker = installedMarkerFor(loader, minecraftVersion, loaderVersion)

        if (!profileFile.exists() || !installedMarker.exists()) {
            val installersDir = File(LauncherPaths.meta, "installers").apply { mkdirs() }
            val installerJar = File(installersDir, "${loader.name}-$minecraftVersion-$loaderVersion-installer.jar")

            output("[${loader.displayName.uppercase()}] Downloading installer $loaderVersion...")
            downloader.downloadFile(
                url = installerUrl,
                destination = installerJar,
                output = output,
            )

            // Extract version.json (or legacy install_profile.json -> versionInfo)
            val extractedProfileJson = withContext(Dispatchers.IO) {
                extractVersionProfileFromInstaller(installerJar)
            }
            profileFile.parentFile?.mkdirs()
            profileFile.writeText(extractedProfileJson)

            // Ensure launcher_profiles.json exists in LauncherPaths.meta for Forge/NeoForge headless installer
            val launcherProfiles = File(LauncherPaths.meta, "launcher_profiles.json")
            if (!launcherProfiles.exists()) {
                launcherProfiles.writeText("""{"profiles":{}}""")
            }

            output("[${loader.displayName.uppercase()}] Running headless installer (processors & patches)...")
            runHeadlessInstaller(jre, installerJar, output)

            installedMarker.writeText("installed=$loaderVersion")
        } else {
            output("[${loader.displayName.uppercase()}] Using cached ${loader.displayName} $loaderVersion installation.")
        }

        val profile = json.decodeFromString<ModLoaderProfile>(profileFile.readText())
        downloadProfileLibraries(
            libraries = profile.libraries,
            defaultMavenRepo = defaultMavenRepo,
            output = output,
        )
        return profile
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
            "-jar",
            installerJar.absolutePath,
            "--installClient",
            LauncherPaths.meta.absolutePath,
        )
            .directory(LauncherPaths.meta)
            .redirectErrorStream(true)
            .start()

        process.inputStream.bufferedReader().useLines { lines ->
            lines.forEach { line ->
                if (line.isNotBlank()) output("[INSTALLER] $line")
            }
        }

        val exitCode = process.waitFor()
        if (exitCode != 0) {
            error("El instalador devolvio codigo de salida $exitCode.")
        }
    }

    private fun extractVersionProfileFromInstaller(installerJar: File): String {
        ZipFile(installerJar).use { zip ->
            val versionEntry = zip.getEntry("version.json")
            if (versionEntry != null) {
                return zip.getInputStream(versionEntry).bufferedReader().readText()
            }
            val legacyProfile = zip.getEntry("install_profile.json")
                ?: error("El instalador no contiene version.json ni install_profile.json.")
            val root = json.parseToJsonElement(zip.getInputStream(legacyProfile).bufferedReader().readText()).jsonObject
            val versionInfo = root["versionInfo"]
                ?: error("install_profile.json no contiene versionInfo.")
            return versionInfo.toString()
        }
    }

    private suspend fun downloadProfileLibraries(
        libraries: List<ModLoaderLibrary>,
        defaultMavenRepo: String,
        output: (String) -> Unit,
    ) {
        val downloads = libraries.mapNotNull { lib ->
            resolveLibraryDownload(lib, defaultMavenRepo)
        }
        if (downloads.isNotEmpty()) {
            downloader.downloadFilesInParallel(
                files = downloads,
                maxParallelDownloads = 6,
                output = output,
            )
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
        fun resolveLibraryFile(lib: ModLoaderLibrary): File {
            val path = lib.downloads?.artifact?.path ?: mavenCoordinateToPath(lib.name)
            return File(LauncherPaths.libraries, path)
        }

        fun resolveLibraryDownload(
            lib: ModLoaderLibrary,
            defaultMavenRepo: String,
        ): Pair<String, File>? {
            val dest = resolveLibraryFile(lib)
            if (dest.exists() && dest.length() > 0L) return null

            val explicitUrl = lib.downloads?.artifact?.url?.takeIf { it.isNotBlank() }
            val url = explicitUrl ?: run {
                val repoBase = (lib.url?.takeIf { it.isNotBlank() } ?: defaultMavenRepo).let {
                    if (it.endsWith("/")) it else "$it/"
                }
                repoBase + mavenCoordinateToPath(lib.name)
            }
            return url to dest
        }

        /**
         * Converts Maven coordinates (`group:artifact:version[:classifier][@ext]`)
         * to relative repository path (`group/path/artifact/version/artifact-version[-classifier].ext`).
         */
        fun mavenCoordinateToPath(coordinate: String): String {
            val extSplit = coordinate.split("@", limit = 2)
            val extension = extSplit.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "jar"
            val parts = extSplit[0].split(":")
            require(parts.size >= 3) { "Coordenada Maven invalida: $coordinate" }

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
         * Maps Minecraft version to NeoForge major.minor prefix:
         * e.g. `1.21.4` -> `21.4.`, `1.21` -> `21.0.`, `1.20.4` -> `20.4.`.
         */
        fun neoForgePrefixFor(mcVersion: String): String? {
            val parts = mcVersion.trim().split(".")
            if (parts.size < 2 || parts[0] != "1") return null
            val minor = parts[1].toIntOrNull() ?: return null
            if (minor < 20) return null
            val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0
            return "$minor.$patch."
        }

        fun parseForgeMetadataXml(xml: String): List<String> {
            return Regex("<version>([^<]+)</version>")
                .findAll(xml)
                .map { it.groupValues[1].trim() }
                .filter { it.isNotEmpty() }
                .toList()
        }
    }
}

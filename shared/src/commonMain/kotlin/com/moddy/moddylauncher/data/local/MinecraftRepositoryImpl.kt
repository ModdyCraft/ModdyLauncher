package com.moddy.moddylauncher.data.local

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.ModLoaderProfile
import com.moddy.moddylauncher.domain.repository.AdoptiumRepository
import com.moddy.moddylauncher.domain.repository.DownloadRepository
import com.moddy.moddylauncher.domain.repository.DownloadStateTracker
import com.moddy.moddylauncher.domain.repository.MinecraftApi
import com.moddy.moddylauncher.domain.repository.MinecraftLauncher
import com.moddy.moddylauncher.domain.repository.MinecraftRepository
import com.moddy.moddylauncher.domain.repository.ModLoaderRepository
import com.moddy.moddylauncher.domain.version.Arguments
import com.moddy.moddylauncher.domain.version.Library
import com.moddy.moddylauncher.domain.version.VersionManifest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.zip.ZipInputStream

class MinecraftRepositoryImpl(
    private val api: MinecraftApi,
    private val downloader: DownloadRepository,
    private val client: HttpClient,
    private val launcher: MinecraftLauncher,
    private val jreRepository: AdoptiumRepository,
    private val modLoaderRepository: ModLoaderRepository,
    private val downloadTracker: DownloadStateTracker,
    private val json: Json,
) : MinecraftRepository {

    private data class PreparedArtifacts(
        val version: VersionManifest,
        val jre: File,
        val libraries: List<Pair<String, File>>,
    )

    override fun isInstanceReady(instance: InstanceData): Boolean {
        val jarFile = File(LauncherPaths.versions, "${instance.version}.jar")
        val manifestFile = File(LauncherPaths.versions, "${instance.version}.json")
        if (!jarFile.exists() || jarFile.length() == 0L || !manifestFile.exists()) {
            return false
        }
        val manifest = runCatching {
            json.decodeFromString<VersionManifest>(manifestFile.readText())
        }.getOrNull() ?: return false

        val targetJava = resolveJavaMajorVersion(instance, manifest).toIntOrNull() ?: 8
        if (!LauncherPaths.isManagedJreInstalled(targetJava)) return false

        val loader = ClientType.fromName(instance.clientFilter)
        if (loader != ClientType.vanilla && loader != ClientType.optifine) {
            if (!modLoaderRepository.isModLoaderReady(loader, instance.version, instance.loaderVersion)) {
                return false
            }
        }
        return true
    }

    override suspend fun prepareInstance(instance: InstanceData, output: (String) -> Unit) {
        downloadAndVerifyAll(instance, output)
    }

    override suspend fun playVersion(instance: InstanceData, output: (String) -> Unit): Process {
        val prepared = downloadAndVerifyAll(instance, output)

        val clientJar = File(LauncherPaths.versions, "${prepared.version.id}.jar")
        require(clientJar.exists() && clientJar.length() > 0L) {
            "El archivo cliente de Minecraft (${clientJar.name}) no se descargo correctamente."
        }
        require(prepared.jre.exists()) {
            "El ejecutable de Java (${prepared.jre.absolutePath}) no existe."
        }

        return launcher.launch(
            version = prepared.version,
            instance = instance,
            jre = prepared.jre,
            libraries = prepared.libraries,
            output = output,
        )
    }

    private suspend fun downloadAndVerifyAll(
        instance: InstanceData,
        output: (String) -> Unit,
    ): PreparedArtifacts {
        downloadTracker.start(
            instanceId = instance.id,
            title = instance.instanceName,
            stage = "Obteniendo manifest de ${instance.version}...",
        )

        try {
            output("[MANIFEST] Fetching Minecraft ${instance.version}...")
            val baseVersion = api.getVersion(instance.version)
            output("[MANIFEST] Loaded version ${baseVersion.id} (${baseVersion.type})")

            // 1. Client JAR (0.05 -> 0.22)
            downloadTracker.updateProgress(
                stage = "Descargando cliente Minecraft ${baseVersion.id}...",
                detail = "Verificando JAR del cliente",
                progress = 0.06f,
            )
            output("[CLIENT] Checking Minecraft client JAR...")
            val clientJar = File(LauncherPaths.versions, "${baseVersion.id}.jar")
            downloader.downloadFile(
                url = baseVersion.downloads.client.url,
                destination = clientJar,
                output = output,
                onProgress = { downloaded, total ->
                    val ratio = if (total > 0) downloaded.toFloat() / total else 0.5f
                    val detail = if (total > 0) {
                        "${ByteFormatter.format(downloaded)} / ${ByteFormatter.format(total)}"
                    } else {
                        ByteFormatter.format(downloaded)
                    }
                    downloadTracker.updateProgress(
                        stage = "Descargando cliente Minecraft ${baseVersion.id}...",
                        detail = detail,
                        progress = 0.06f + ratio * 0.16f,
                    )
                },
            )

            // 2. Resolve Vanilla Libraries & Legacy Natives
            output("[LIBRARIES] Resolving platform libraries...")
            val vanillaLibraries = mutableListOf<Pair<String, File>>()
            val nativeJars = mutableListOf<Pair<String, File>>()
            val currentOs = LauncherPaths.currentMojangOs()

            for (library in baseVersion.libraries) {
                if (!isLibraryAllowed(library)) continue
                library.downloads?.artifact?.let { artifact ->
                    vanillaLibraries += artifact.url to File(LauncherPaths.libraries, artifact.path)
                }

                val classifierKey = library.natives?.get(currentOs)?.replace("\${arch}", "64")
                if (classifierKey != null) {
                    val nativeArtifact = library.downloads?.classifiers?.get(classifierKey)
                    if (nativeArtifact != null) {
                        nativeJars += nativeArtifact.url to File(LauncherPaths.libraries, nativeArtifact.path)
                    }
                }
            }
            output("[LIBRARIES] Resolved ${vanillaLibraries.size} libraries and ${nativeJars.size} natives.")

            // 3. Java Runtime (0.22 -> 0.38)
            val targetJavaVersion = resolveJavaMajorVersion(instance, baseVersion)
            downloadTracker.updateProgress(
                stage = "Verificando Java $targetJavaVersion...",
                detail = "Preparando entorno de ejecucion",
                progress = 0.24f,
            )
            output("[JRE] Preparing Java $targetJavaVersion runtime...")
            val jre = jreRepository.downloadAdoptium(targetJavaVersion) { jreLog ->
                output(jreLog)
                downloadTracker.updateProgress(
                    stage = "Preparando Java $targetJavaVersion...",
                    detail = jreLog.removePrefix("[JRE] ").removePrefix("[DOWNLOAD] "),
                    progress = 0.32f,
                )
            }

            // 4. Vanilla Libraries + Natives (0.38 -> 0.58)
            val allVanillaFiles = vanillaLibraries + nativeJars
            downloadTracker.updateProgress(
                stage = "Descargando librerias...",
                detail = "0 / ${allVanillaFiles.size} archivos",
                progress = 0.38f,
            )
            output("[LIBRARIES] Downloading libraries...")
            downloader.downloadFilesInParallel(
                files = allVanillaFiles,
                maxParallelDownloads = 6,
                output = output,
                onBatchProgress = { done, total ->
                    val ratio = if (total > 0) done.toFloat() / total else 1f
                    downloadTracker.updateProgress(
                        stage = "Descargando librerias...",
                        detail = "$done / $total archivos",
                        progress = 0.38f + ratio * 0.20f,
                    )
                },
            )

            if (nativeJars.isNotEmpty()) {
                extractLegacyNatives(nativeJars.map { it.second }, output)
            }

            // 5. Save Vanilla Manifest (needed by Forge/NeoForge installers too!)
            LauncherPaths.versions.mkdirs()
            File(LauncherPaths.versions, "${baseVersion.id}.json").writeText(json.encodeToString(baseVersion))

            // 6. Modloader Preparation (Fabric / Forge / NeoForge) (0.58 -> 0.74)
            val loader = ClientType.fromName(instance.clientFilter)
            var effectiveVersion = baseVersion
            var mergedLibraries: List<Pair<String, File>> = vanillaLibraries

            if (loader != ClientType.vanilla && loader != ClientType.optifine) {
                downloadTracker.updateProgress(
                    stage = "Instalando ${loader.displayName} ${instance.loaderVersion}...",
                    detail = "Descargando perfil y librerias del modloader",
                    progress = 0.60f,
                )
                val loaderProfile = modLoaderRepository.prepareModLoader(
                    loader = loader,
                    minecraftVersion = baseVersion.id,
                    loaderVersion = instance.loaderVersion,
                    jre = jre,
                    output = output,
                )
                if (loaderProfile != null) {
                    effectiveVersion = mergeModLoaderManifest(baseVersion, loaderProfile)
                    mergedLibraries = mergeModLoaderLibraries(vanillaLibraries, loaderProfile)
                    output("[${loader.displayName.uppercase()}] Merged ${loaderProfile.libraries.size} loader libraries (mainClass=${effectiveVersion.mainClass})")
                }
            }

            // 7. Assets (0.74 -> 0.98)
            downloadTracker.updateProgress(
                stage = "Descargando recursos (assets)...",
                detail = "Verificando indice de assets",
                progress = 0.74f,
            )
            output("[ASSETS] Checking game assets...")
            downloadAssets(baseVersion, output)

            downloadTracker.complete("${instance.instanceName} (${baseVersion.id}) listo para jugar.")
            return PreparedArtifacts(version = effectiveVersion, jre = jre, libraries = mergedLibraries)
        } catch (e: Exception) {
            downloadTracker.fail(e.message ?: "Error preparando ${instance.instanceName}")
            throw e
        }
    }

    private fun mergeModLoaderManifest(
        vanilla: VersionManifest,
        profile: ModLoaderProfile,
    ): VersionManifest {
        val mergedMainClass = profile.mainClass.ifBlank { vanilla.mainClass }
        val mergedArguments = when {
            profile.arguments != null && vanilla.arguments != null -> Arguments(
                defaultUserJvm = vanilla.arguments.defaultUserJvm,
                game = vanilla.arguments.game + profile.arguments.game,
                jvm = vanilla.arguments.jvm + profile.arguments.jvm,
            )

            profile.arguments != null -> profile.arguments
            else -> vanilla.arguments
        }
        val mergedLegacyArgs = profile.minecraftArguments ?: vanilla.minecraftArguments

        return vanilla.copy(
            mainClass = mergedMainClass,
            arguments = mergedArguments,
            minecraftArguments = mergedLegacyArgs,
        )
    }

    private fun mergeModLoaderLibraries(
        vanillaLibraries: List<Pair<String, File>>,
        profile: ModLoaderProfile,
    ): List<Pair<String, File>> {
        val loaderEntries = profile.libraries.map { lib ->
            "" to ModLoaderRepositoryImpl.resolveLibraryFile(lib)
        }
        // Deduplicate by group/artifact folder so modloader overrides older vanilla libraries (e.g. ASM)
        val loaderArtifactKeys = profile.libraries
            .map { it.name.split(":").take(2).joinToString("/") }
            .toSet()

        val filteredVanilla = vanillaLibraries.filterNot { (_, file) ->
            val normalized = file.absolutePath.replace('\\', '/')
            loaderArtifactKeys.any { key ->
                val pathKey = key.replace('.', '/')
                normalized.contains("/$pathKey/")
            }
        }

        return (loaderEntries + filteredVanilla).distinctBy { it.second.absolutePath }
    }

    private fun resolveJavaMajorVersion(instance: InstanceData, version: VersionManifest): String {
        if (!instance.javaExec.equals("Default", ignoreCase = true) && instance.javaExec.isNotBlank()) {
            return instance.javaExec
        }
        return (version.javaVersion?.majorVersion ?: 8).toString()
    }

    private suspend fun downloadAssets(version: VersionManifest, output: (String) -> Unit) {
        LauncherPaths.index.mkdirs()
        val manifestFile = LauncherPaths.index.resolve("${version.assetIndex.id}.json")

        val manifest = if (manifestFile.exists()) {
            json.parseToJsonElement(manifestFile.readText())
        } else {
            client.get(version.assetIndex.url).body<JsonElement>().also { element ->
                manifestFile.writeText(json.encodeToString(element))
            }
        }

        val objects = manifest.jsonObject["objects"]?.jsonObject
            ?: error("Asset index does not contain 'objects'")

        val assets = objects.values.map { value ->
            val hash = value.jsonObject["hash"]?.jsonPrimitive?.content
                ?: error("Asset manifest entry does not contain a hash")
            val folder = hash.take(2)
            val url = "https://resources.download.minecraft.net/$folder/$hash"
            val destination = LauncherPaths.objects.resolve(folder).resolve(hash)
            url to destination
        }

        downloader.downloadFilesInParallel(
            files = assets,
            maxParallelDownloads = 12,
            output = output,
            onBatchProgress = { done, total ->
                val ratio = if (total > 0) done.toFloat() / total else 1f
                downloadTracker.updateProgress(
                    stage = "Descargando recursos (assets)...",
                    detail = "$done / $total archivos",
                    progress = 0.74f + ratio * 0.24f,
                )
            },
        )
    }

    private fun extractLegacyNatives(nativeJars: List<File>, output: (String) -> Unit) {
        val targetDir = LauncherPaths.nativeDirectory.canonicalFile
        targetDir.mkdirs()
        output("[NATIVES] Extracting ${nativeJars.size} native archives...")

        nativeJars.forEach { jar ->
            if (!jar.exists()) return@forEach
            runCatching {
                ZipInputStream(jar.inputStream().buffered()).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        if (entry.isDirectory || entry.name.startsWith("META-INF/")) {
                            zip.closeEntry()
                            continue
                        }
                        val outFile = File(targetDir, entry.name).canonicalFile
                        if (outFile.path.startsWith(targetDir.path + File.separator)) {
                            outFile.parentFile?.mkdirs()
                            outFile.outputStream().buffered().use { zip.copyTo(it) }
                        }
                        zip.closeEntry()
                    }
                }
            }
        }
    }

    private fun isLibraryAllowed(library: Library): Boolean {
        val rules = library.rules ?: return true
        val currentOs = LauncherPaths.currentMojangOs()
        var allowed = false

        for ((action, os) in rules) {
            if (os == null) {
                allowed = action == "allow"
                continue
            }
            if (os.name == currentOs) {
                allowed = action == "allow"
            }
        }

        return allowed
    }
}

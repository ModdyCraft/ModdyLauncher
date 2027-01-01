package com.moddy.moddylauncher.data.local

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.DownloadTaskKind
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.InstanceRepairReport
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
import java.security.MessageDigest
import java.util.zip.ZipInputStream

class MinecraftRepositoryImpl(
    private val api: MinecraftApi,
    private val downloader: DownloadRepository,
    private val client: HttpClient,
    private val launcher: MinecraftLauncher,
    private val jreRepository: AdoptiumRepository,
    private val modLoaderRepository: ModLoaderRepository,
    private val downloadTracker: DownloadStateTracker,
    private val settingsRepository: com.moddy.moddylauncher.domain.repository.SettingsRepository,
    private val json: Json,
) : MinecraftRepository {

    private data class PreparedArtifacts(
        val version: VersionManifest,
        val jre: File,
        val libraries: List<Pair<String, File>>,
        val excludeVanillaClientJar: Boolean,
        val profileVersionName: String,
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

        if (com.moddy.moddylauncher.core.java.JavaRuntimeDetector.isCustomExecutablePath(instance.javaExec)) {
            if (!File(instance.javaExec).exists()) return false
        } else {
            val targetJava = resolveJavaMajorVersion(instance, manifest).toIntOrNull()
                ?: resolveRequiredJavaMajor(instance.version, manifest)
            if (!LauncherPaths.isManagedJreInstalled(targetJava)) return false
        }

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

    /**
     * Verifies and repairs an instance's Minecraft client JAR, version JSON, libraries,
     * natives, asset index/objects (SHA-1 checksum verification), Java runtime, and modloader
     * processors/libraries WITHOUT touching the user's worlds, saves, configs, or installed mods.
     */
    override suspend fun repairInstance(
        instance: InstanceData,
        output: (String) -> Unit,
    ): InstanceRepairReport {
        val taskId = downloadTracker.enqueueTask(
            title = "Repair: ${instance.instanceName}",
            kind = DownloadTaskKind.INSTANCE_PREP,
            stage = "Fetching manifest for ${instance.version}...",
            instanceId = instance.id,
        )

        var checked = 0
        var repaired = 0
        var loaderRepaired = false
        val errors = mutableListOf<String>()

        try {
            output("[REPAIR] Starting integrity verification for '${instance.instanceName}' (MC ${instance.version})...")
            val baseVersion = api.getVersion(instance.version)

            // 1. Refresh vanilla manifest JSON
            LauncherPaths.versions.mkdirs()
            val manifestFile = File(LauncherPaths.versions, "${baseVersion.id}.json")
            manifestFile.writeText(json.encodeToString(baseVersion))
            checked++

            // 2. Verify & repair Client JAR via SHA-1
            downloadTracker.updateTaskProgress(
                taskId = taskId,
                stage = "Verifying client JAR (${baseVersion.id})...",
                detail = "Checking SHA-1 integrity",
                progress = 0.08f,
            )
            val clientJar = File(LauncherPaths.versions, "${baseVersion.id}.jar")
            checked++
            if (!verifyFileSha1(clientJar, baseVersion.downloads.client.sha1)) {
                output("[REPAIR] Client JAR missing or checksum mismatch — re-downloading...")
                downloader.downloadFile(
                    url = baseVersion.downloads.client.url,
                    destination = clientJar,
                    output = output,
                    forceRedownload = true,
                )
                repaired++
            }

            // 3. Verify & repair Java Runtime
            val targetJava = resolveJavaMajorVersion(instance, baseVersion)
            downloadTracker.updateTaskProgress(
                taskId = taskId,
                stage = "Verifying Java $targetJava runtime...",
                detail = "Checking managed Adoptium JRE",
                progress = 0.18f,
            )
            val jre = jreRepository.downloadAdoptium(targetJava, output)

            // 4. Verify & repair Vanilla Libraries + Legacy Natives via SHA-1
            val currentOs = LauncherPaths.currentMojangOs()
            val expectedLibs = mutableListOf<Triple<String, File, String>>()
            val nativeJars = mutableListOf<Triple<String, File, String>>()

            for (library in baseVersion.libraries) {
                if (!isLibraryAllowed(library)) continue
                library.downloads?.artifact?.let { artifact ->
                    expectedLibs += Triple(artifact.url, File(LauncherPaths.libraries, artifact.path), artifact.sha1)
                }
                val classifierKey = library.natives?.get(currentOs)?.replace("\${arch}", "64")
                if (classifierKey != null) {
                    library.downloads?.classifiers?.get(classifierKey)?.let { nativeArt ->
                        nativeJars += Triple(nativeArt.url, File(LauncherPaths.libraries, nativeArt.path), nativeArt.sha1)
                    }
                }
            }

            val allLibs = expectedLibs + nativeJars
            val brokenLibs = mutableListOf<Pair<String, File>>()
            allLibs.forEachIndexed { idx, (url, file, sha1) ->
                checked++
                if (!verifyFileSha1(file, sha1)) {
                    brokenLibs += url to file
                }
                if (idx % 25 == 0 || idx == allLibs.lastIndex) {
                    val ratio = if (allLibs.isNotEmpty()) (idx + 1).toFloat() / allLibs.size else 1f
                    downloadTracker.updateTaskProgress(
                        taskId = taskId,
                        stage = "Verifying libraries (${idx + 1}/${allLibs.size})...",
                        detail = "${brokenLibs.size} to repair",
                        progress = 0.20f + ratio * 0.18f,
                    )
                }
            }

            if (brokenLibs.isNotEmpty()) {
                output("[REPAIR] Re-downloading ${brokenLibs.size} missing or corrupted libraries...")
                brokenLibs.forEachIndexed { idx, (url, dest) ->
                    runCatching {
                        downloader.downloadFile(url = url, destination = dest, output = output, forceRedownload = true)
                        repaired++
                    }.onFailure { err ->
                        errors += "Library ${dest.name}: ${err.message}"
                    }
                    val ratio = (idx + 1).toFloat() / brokenLibs.size
                    downloadTracker.updateTaskProgress(
                        taskId = taskId,
                        stage = "Repairing libraries (${idx + 1}/${brokenLibs.size})...",
                        detail = dest.name,
                        progress = 0.38f + ratio * 0.14f,
                    )
                }
            }

            if (nativeJars.isNotEmpty()) {
                extractLegacyNatives(nativeJars.map { it.second }, output)
            }

            // 5. Re-run & repair Modloader installation / processors (preserves user mods, worlds & configs)
            val loader = ClientType.fromName(instance.clientFilter)
            if (loader != ClientType.vanilla && loader != ClientType.optifine) {
                downloadTracker.updateTaskProgress(
                    taskId = taskId,
                    stage = "Repairing ${loader.displayName} ${instance.loaderVersion}...",
                    detail = "Re-verifying loader libraries & processors",
                    progress = 0.55f,
                )
                output("[REPAIR] Re-installing & verifying ${loader.displayName} ${instance.loaderVersion}...")
                runCatching {
                    modLoaderRepository.prepareModLoader(
                        loader = loader,
                        minecraftVersion = baseVersion.id,
                        loaderVersion = instance.loaderVersion,
                        jre = jre,
                        output = output,
                        forceReinstall = true,
                    )
                    loaderRepaired = true
                }.onFailure { err ->
                    errors += "${loader.displayName}: ${err.message}"
                }
            }

            // 6. Verify & repair Asset Index + Asset Objects via SHA-1
            downloadTracker.updateTaskProgress(
                taskId = taskId,
                stage = "Verifying game assets...",
                detail = "Checking asset index & hashes",
                progress = 0.72f,
            )
            val (assetsChecked, assetsRepaired, assetErrors) = verifyAndRepairAssets(baseVersion, taskId, output)
            checked += assetsChecked
            repaired += assetsRepaired
            errors += assetErrors

            val summary = buildString {
                append("Checked $checked files, repaired $repaired")
                if (loaderRepaired) append(", loader verified")
                if (errors.isNotEmpty()) append(" (${errors.size} errors)")
            }
            output("[REPAIR] $summary")
            if (errors.isEmpty()) {
                downloadTracker.completeTask(taskId, summary)
            } else {
                downloadTracker.failTask(taskId, summary)
            }
            return InstanceRepairReport(
                checkedFiles = checked,
                repairedFiles = repaired,
                loaderRepaired = loaderRepaired,
                errors = errors,
            )
        } catch (e: Exception) {
            val msg = e.message ?: "Repair failed"
            output("[ERROR] Repair failed: $msg")
            downloadTracker.failTask(taskId, msg)
            throw e
        }
    }

    override suspend fun playVersion(
        instance: InstanceData,
        output: (String) -> Unit,
        sandboxOverride: Boolean?,
    ): Process {
        val prepared = downloadAndVerifyAll(instance, output)

        val clientJar = File(LauncherPaths.versions, "${prepared.version.id}.jar")
        require(clientJar.exists() && clientJar.length() > 0L) {
            "Minecraft client JAR (${clientJar.name}) is missing or empty."
        }
        require(prepared.jre.exists()) {
            "Java executable (${prepared.jre.absolutePath}) does not exist."
        }

        val settings = settingsRepository.getSettings()
        val effectiveSandbox = sandboxOverride ?: (settings.sandboxDefaultEnabled || instance.sandboxEnabled)
        val sandboxConfig = com.moddy.moddylauncher.core.process.SandboxLaunchConfig(
            enabled = effectiveSandbox,
            readOnlySharedDirs = settings.sandboxReadOnlySharedDirs,
            blockNetwork = settings.sandboxBlockNetwork,
        )

        return launcher.launch(
            version = prepared.version,
            instance = instance,
            jre = prepared.jre,
            libraries = prepared.libraries,
            output = output,
            excludeVanillaClientJar = prepared.excludeVanillaClientJar,
            profileVersionName = prepared.profileVersionName,
            sandboxConfig = sandboxConfig,
        )
    }

    private suspend fun downloadAndVerifyAll(
        instance: InstanceData,
        output: (String) -> Unit,
    ): PreparedArtifacts {
        downloadTracker.start(
            instanceId = instance.id,
            title = instance.instanceName,
            stage = "Fetching manifest for ${instance.version}...",
        )

        try {
            output("[MANIFEST] Fetching Minecraft ${instance.version}...")
            val baseVersion = api.getVersion(instance.version)
            output("[MANIFEST] Loaded version ${baseVersion.id} (${baseVersion.type}, Java ${resolveRequiredJavaMajor(baseVersion.id, baseVersion)})")

            // 1. Client JAR (0.05 -> 0.22)
            downloadTracker.updateProgress(
                stage = "Downloading Minecraft ${baseVersion.id}...",
                detail = "Verifying client JAR",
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
                        stage = "Downloading Minecraft ${baseVersion.id}...",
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
            val requiredJava = resolveRequiredJavaMajor(baseVersion.id, baseVersion)
            val jre: File = if (com.moddy.moddylauncher.core.java.JavaRuntimeDetector.isCustomExecutablePath(instance.javaExec)) {
                val customFile = File(instance.javaExec)
                if (!customFile.exists() || !customFile.isFile) {
                    error("Configured Java executable does not exist: ${instance.javaExec}")
                }
                val probed = com.moddy.moddylauncher.core.java.JavaRuntimeDetector.probeJavaExecutable(customFile)
                if (probed != null && probed.majorVersion < requiredJava) {
                    output("[WARN] Custom Java ${probed.majorVersion} (${customFile.name}) is older than recommended Java $requiredJava+ for Minecraft ${baseVersion.id}.")
                }
                output("[JRE] Using custom Java runtime: ${customFile.absolutePath}")
                downloadTracker.updateProgress(
                    stage = "Using custom Java runtime...",
                    detail = customFile.name,
                    progress = 0.36f,
                )
                customFile
            } else {
                val targetJavaVersion = resolveJavaMajorVersion(instance, baseVersion)
                val chosenJavaNum = targetJavaVersion.toIntOrNull()
                if (targetJavaVersion == AdoptiumRepositoryImpl.LEGACY_JAVA8_VERSION) {
                    output("[JRE] Legacy Forge ${instance.loaderVersion} on Minecraft ${baseVersion.id} requires Java 8 (< 8u321) to avoid ManifestEntryVerifier crash; using managed Temurin 8u312.")
                } else if (chosenJavaNum != null && chosenJavaNum < requiredJava) {
                    output("[WARN] Instance is configured for Java $chosenJavaNum, but Minecraft ${baseVersion.id} recommends Java $requiredJava+.")
                }
                downloadTracker.updateProgress(
                    stage = "Preparing Java $targetJavaVersion...",
                    detail = "Verifying Adoptium runtime",
                    progress = 0.24f,
                )
                output("[JRE] Preparing Java $targetJavaVersion runtime...")
                jreRepository.downloadAdoptium(targetJavaVersion) { jreLog ->
                    output(jreLog)
                    downloadTracker.updateProgress(
                        stage = "Preparing Java $targetJavaVersion...",
                        detail = jreLog.removePrefix("[JRE] ").removePrefix("[DOWNLOAD] "),
                        progress = 0.32f,
                    )
                }
            }

            // 4. Vanilla Libraries + Natives (0.38 -> 0.58)
            val allVanillaFiles = vanillaLibraries + nativeJars
            downloadTracker.updateProgress(
                stage = "Downloading libraries...",
                detail = "0 / ${allVanillaFiles.size} files",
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
                        stage = "Downloading libraries...",
                        detail = "$done / $total files",
                        progress = 0.38f + ratio * 0.20f,
                    )
                },
            )

            if (nativeJars.isNotEmpty()) {
                extractLegacyNatives(nativeJars.map { it.second }, output)
            }

            // 5. Save Vanilla Manifest (also synced into Mojang subdirectory by ModLoaderRepositoryImpl)
            LauncherPaths.versions.mkdirs()
            File(LauncherPaths.versions, "${baseVersion.id}.json").writeText(json.encodeToString(baseVersion))

            // 6. Modloader Preparation (Fabric / Quilt / Forge / NeoForge) (0.58 -> 0.74)
            val loader = ClientType.fromName(instance.clientFilter)
            var effectiveVersion = baseVersion
            var mergedLibraries: List<Pair<String, File>> = vanillaLibraries
            var excludeVanillaJar = false
            var profileVersionName = baseVersion.id

            if (loader != ClientType.vanilla && loader != ClientType.optifine) {
                downloadTracker.updateProgress(
                    stage = "Installing ${loader.displayName} ${instance.loaderVersion}...",
                    detail = "Downloading loader profile & libraries",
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
                    mergedLibraries = mergeModLoaderLibraries(baseVersion.libraries, vanillaLibraries, loaderProfile)
                    excludeVanillaJar = ModLoaderRepositoryImpl.isModularBootstrapLoader(loaderProfile)
                    profileVersionName = loaderProfile.id.ifBlank { baseVersion.id }
                    output(
                        "[${loader.displayName.uppercase()}] Merged ${loaderProfile.libraries.size} loader libraries " +
                            "(mainClass=${effectiveVersion.mainClass}, modular=$excludeVanillaJar)",
                    )
                }
            }

            // 7. Assets (0.74 -> 0.98)
            downloadTracker.updateProgress(
                stage = "Downloading game assets...",
                detail = "Checking asset index",
                progress = 0.74f,
            )
            output("[ASSETS] Checking game assets...")
            downloadAssets(baseVersion, output)

            downloadTracker.complete("${instance.instanceName} (${baseVersion.id}) ready to play.")
            return PreparedArtifacts(
                version = effectiveVersion,
                jre = jre,
                libraries = mergedLibraries,
                excludeVanillaClientJar = excludeVanillaJar,
                profileVersionName = profileVersionName,
            )
        } catch (e: Exception) {
            downloadTracker.fail(e.message ?: "Error preparing ${instance.instanceName}")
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
        vanillaLibraryDefs: List<Library>,
        vanillaLibraries: List<Pair<String, File>>,
        profile: ModLoaderProfile,
    ): List<Pair<String, File>> {
        // Deduplicate intra-loader libs by group:artifact[:classifier] as well as vs vanilla
        val allowedLoaderLibs = profile.libraries
            .filter { ModLoaderRepositoryImpl.isModLoaderLibraryAllowed(it) }
            .distinctBy { ModLoaderRepositoryImpl.libraryDedupeKey(it.name) }
        val loaderEntries = allowedLoaderLibs.map { lib ->
            "" to ModLoaderRepositoryImpl.resolveLibraryFile(lib)
        }

        // Deduplicate by group:artifact[:classifier] so loader overrides older vanilla JARs (e.g. ASM)
        // WITHOUT accidentally stripping platform native classifier JARs (e.g. lwjgl:natives-linux).
        val loaderDedupeKeys = allowedLoaderLibs
            .map { ModLoaderRepositoryImpl.libraryDedupeKey(it.name) }
            .toSet()

        val vanillaPathToKey = buildMap {
            for (lib in vanillaLibraryDefs) {
                val path = lib.downloads?.artifact?.path ?: continue
                put(File(LauncherPaths.libraries, path).absolutePath, ModLoaderRepositoryImpl.libraryDedupeKey(lib.name))
            }
        }

        val filteredVanilla = vanillaLibraries.filterNot { (_, file) ->
            val key = vanillaPathToKey[file.absolutePath]
            key != null && key in loaderDedupeKeys
        }

        return (loaderEntries + filteredVanilla)
            .distinctBy { it.second.absolutePath }
    }

    private fun resolveJavaMajorVersion(instance: InstanceData, version: VersionManifest): String {
        val isLegacyForge1165 = requiresLegacyJava8ForForge(
            clientFilter = instance.clientFilter,
            mcVersion = version.id,
            loaderVersion = instance.loaderVersion,
        )
        if (!instance.javaExec.equals("Default", ignoreCase = true) && instance.javaExec.isNotBlank()) {
            if (isLegacyForge1165 && instance.javaExec.trim() == "8") {
                return AdoptiumRepositoryImpl.LEGACY_JAVA8_VERSION
            }
            return instance.javaExec
        }
        if (isLegacyForge1165) {
            return AdoptiumRepositoryImpl.LEGACY_JAVA8_VERSION
        }
        return resolveRequiredJavaMajor(version.id, version).toString()
    }

    private suspend fun downloadAssets(version: VersionManifest, output: (String) -> Unit) {
        LauncherPaths.index.mkdirs()
        val manifestFile = LauncherPaths.index.resolve("${version.assetIndex.id}.json")

        val manifest = if (manifestFile.exists() && manifestFile.length() > 0L) {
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
                    stage = "Downloading game assets...",
                    detail = "$done / $total files",
                    progress = 0.74f + ratio * 0.24f,
                )
            },
        )
    }

    private suspend fun verifyAndRepairAssets(
        version: VersionManifest,
        taskId: String,
        output: (String) -> Unit,
    ): Triple<Int, Int, List<String>> {
        LauncherPaths.index.mkdirs()
        val manifestFile = LauncherPaths.index.resolve("${version.assetIndex.id}.json")
        var checked = 1
        var repaired = 0
        val errors = mutableListOf<String>()

        if (!verifyFileSha1(manifestFile, version.assetIndex.sha1)) {
            output("[REPAIR] Asset index missing or checksum mismatch — refreshing...")
            val element = client.get(version.assetIndex.url).body<JsonElement>()
            manifestFile.writeText(json.encodeToString(element))
            repaired++
        }

        val manifest = json.parseToJsonElement(manifestFile.readText())
        val objects = manifest.jsonObject["objects"]?.jsonObject ?: return Triple(checked, repaired, errors)
        val entries = objects.values.mapNotNull { value ->
            val hash = value.jsonObject["hash"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val folder = hash.take(2)
            Triple(
                "https://resources.download.minecraft.net/$folder/$hash",
                LauncherPaths.objects.resolve(folder).resolve(hash),
                hash,
            )
        }

        val broken = mutableListOf<Pair<String, File>>()
        entries.forEachIndexed { idx, (url, dest, expectedSha1) ->
            checked++
            if (!verifyFileSha1(dest, expectedSha1)) {
                broken += url to dest
            }
            if (idx % 200 == 0 || idx == entries.lastIndex) {
                val ratio = if (entries.isNotEmpty()) (idx + 1).toFloat() / entries.size else 1f
                downloadTracker.updateTaskProgress(
                    taskId = taskId,
                    stage = "Verifying assets (${idx + 1}/${entries.size})...",
                    detail = "${broken.size} to repair",
                    progress = 0.72f + ratio * 0.14f,
                )
            }
        }

        if (broken.isNotEmpty()) {
            output("[REPAIR] Re-downloading ${broken.size} missing or corrupted assets...")
            broken.forEachIndexed { idx, (url, dest) ->
                runCatching {
                    downloader.downloadFile(url = url, destination = dest, output = output, forceRedownload = true)
                    repaired++
                }.onFailure { err ->
                    errors += "Asset ${dest.name}: ${err.message}"
                }
                if (idx % 10 == 0 || idx == broken.lastIndex) {
                    val ratio = (idx + 1).toFloat() / broken.size
                    downloadTracker.updateTaskProgress(
                        taskId = taskId,
                        stage = "Repairing assets (${idx + 1}/${broken.size})...",
                        detail = "${idx + 1} / ${broken.size}",
                        progress = 0.86f + ratio * 0.12f,
                    )
                }
            }
        }

        return Triple(checked, repaired, errors)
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

    companion object {
        /**
         * Older Forge 1.16.5 builds (< 36.2.34, ModLauncher 8.0.9) crash on Java 8u321+ with
         * `NoSuchMethodError: sun.security.util.ManifestEntryVerifier.<init>`.
         * Automatically routes those builds to managed Temurin `8u312`.
         */
        fun requiresLegacyJava8ForForge(
            clientFilter: String,
            mcVersion: String,
            loaderVersion: String,
        ): Boolean {
            if (ClientType.fromName(clientFilter) != ClientType.forge) return false
            if (mcVersion.trim() != "1.16.5") return false
            val cleanLoader = loaderVersion.trim().removePrefix("1.16.5-")
            if (cleanLoader.isBlank()) return false
            return ModLoaderRepositoryImpl.compareLoaderVersionsAsc(cleanLoader, "36.2.34") < 0
        }

        /**
         * Resolves the required Java major version for a Minecraft version:
         * uses the manifest's `javaVersion.majorVersion` when present, falling back to
         * version-based inference (26.1+ -> Java 25, 1.20.5–1.21.x -> Java 21, 1.17–1.20.4 -> Java 17, <=1.16.5 -> Java 8).
         */
        fun resolveRequiredJavaMajor(mcVersion: String, manifest: VersionManifest? = null): Int {
            manifest?.javaVersion?.majorVersion?.takeIf { it >= 8 }?.let { return it }

            val cleaned = mcVersion.trim().substringBefore('-').substringBefore('+')
            val parts = cleaned.split(".")
            val first = parts.getOrNull(0)?.toIntOrNull()
            val second = parts.getOrNull(1)?.toIntOrNull() ?: 0
            val third = parts.getOrNull(2)?.toIntOrNull() ?: 0

            if (first != null) {
                return when {
                    first >= 26 -> 25
                    first == 1 && (second > 20 || (second == 20 && third >= 5)) -> 21
                    first == 1 && second >= 17 -> 17
                    else -> 8
                }
            }

            // Snapshot IDs like 26w01a / 25w14a / 24w14a
            val snapYear = Regex("^(\\d{2})w\\d{2}[a-z]$").find(mcVersion.trim().lowercase())
                ?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (snapYear != null) {
                return when {
                    snapYear >= 26 -> 25
                    snapYear >= 24 -> 21
                    snapYear >= 21 -> 17
                    else -> 8
                }
            }

            return 21
        }

        internal fun verifyFileSha1(file: File, expectedSha1: String?): Boolean {
            if (!file.exists() || !file.isFile || file.length() == 0L) return false
            val expected = expectedSha1?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: return true
            return runCatching {
                val md = MessageDigest.getInstance("SHA-1")
                file.inputStream().buffered().use { input ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        md.update(buf, 0, read)
                    }
                }
                val actual = md.digest().joinToString("") { "%02x".format(it) }
                actual == expected
            }.getOrDefault(false)
        }
    }
}

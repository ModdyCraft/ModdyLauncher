package com.moddy.moddylauncher.data.local

import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.util.LaunchArgResolver
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.MemoryRam
import com.moddy.moddylauncher.domain.model.MinecraftAccount
import com.moddy.moddylauncher.domain.model.UserData
import com.moddy.moddylauncher.domain.repository.AccountRepository
import com.moddy.moddylauncher.domain.repository.MinecraftLauncher
import com.moddy.moddylauncher.domain.repository.UserRepository
import com.moddy.moddylauncher.domain.version.DefaultUserJvm
import com.moddy.moddylauncher.domain.version.VersionManifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import kotlin.concurrent.thread

class MinecraftLauncherImpl(
    private val userRepository: UserRepository,
    private val accountRepository: AccountRepository? = null,
    private val settingsRepository: com.moddy.moddylauncher.domain.repository.SettingsRepository? = null,
) : MinecraftLauncher {

    override suspend fun launch(
        version: VersionManifest,
        instance: InstanceData,
        jre: File,
        libraries: List<Pair<String, File>>,
        output: (String) -> Unit,
        excludeVanillaClientJar: Boolean,
        profileVersionName: String,
        sandboxConfig: com.moddy.moddylauncher.core.process.SandboxLaunchConfig,
    ): Process {
        val account = accountRepository?.let { repo ->
            output("[AUTH] Verifying active account session...")
            val allAccounts = repo.observeAccounts().value
            val currentActive = repo.getActiveAccount()
            if (!com.moddy.moddylauncher.core.auth.OfflineBypassConfig.canLaunchMinecraft(allAccounts, currentActive)) {
                val msg = "An official Microsoft/Minecraft account is required to launch the game."
                output("[ERROR] $msg")
                com.moddy.moddylauncher.core.logging.LauncherActivityLogger.warn("AUTH", "Blocked launch for '${instance.instanceName}': no official account signed in")
                error(msg)
            }
            repo.ensureFreshActiveAccount()
        }
        val resolvedAuth = resolveAuthTriple(account)
        if (account != null) {
            if (account.isOfficial) {
                output("[AUTH] Official Microsoft account verified: ${account.username}")
            } else {
                output("[AUTH] Offline profile active: ${account.username}")
            }
        }

        val profileFolderName = com.moddy.moddylauncher.core.config.InstancePaths.relativeFolderName(instance)
        val profileDir = com.moddy.moddylauncher.core.config.InstancePaths.resolveProfileDir(instance).apply { mkdirs() }
        val resolvedProfileName = profileVersionName.ifBlank { version.id }

        // Apply selected local/bundled skin into the instance (prioritized over official account skin)
        settingsRepository?.getSettings()?.let { currentSettings ->
            com.moddy.moddylauncher.core.skin.LocalSkinInjector.syncForLaunch(
                profileDir = profileDir,
                settings = currentSettings,
                mcVersion = version.id,
                output = output,
                activeAccount = account,
            )
        }

        output("[LAUNCHING] Preparing game arguments (profile=$resolvedProfileName)...")

        val width = instance.width.takeIf { it > 0 && !instance.fullWindow }?.toString().orEmpty()
        val height = instance.height.takeIf { it > 0 && !instance.fullWindow }?.toString().orEmpty()

        val gameArgs = when {
            version.arguments != null -> buildGameArgsInternal(
                args = version.arguments.game,
                assetIndex = version.assetIndex.id,
                versionId = resolvedProfileName,
                versionType = version.type,
                directory = profileFolderName,
                width = width,
                height = height,
                auth = resolvedAuth,
            )

            !version.minecraftArguments.isNullOrBlank() -> buildLegacyGameArgsInternal(
                minecraftArguments = version.minecraftArguments,
                assetIndex = version.assetIndex.id,
                versionId = resolvedProfileName,
                versionType = version.type,
                directory = profileFolderName,
                width = width,
                height = height,
                auth = resolvedAuth,
            )

            else -> emptyList()
        }

        output("[LAUNCHING] Building classpath (${libraries.size} libraries, modular=$excludeVanillaClientJar)...")
        val classPath = buildClasspathInternal(
            libraries = libraries,
            versionId = version.id,
            excludeVanillaClientJar = excludeVanillaClientJar,
        )

        output("[LAUNCHING] Preparing JVM arguments...")
        val jvmArgs = if (version.arguments != null) {
            buildJvmArgsInternal(
                args = version.arguments.jvm,
                launcherName = AppConfig.APP_NAME,
                launcherVersion = AppConfig.APP_VERSION,
                versionId = resolvedProfileName,
                gameDirectory = profileDir.absolutePath,
                classpath = classPath,
            )
        } else {
            // Legacy Minecraft (pre-1.13 / old_beta / old_alpha) requires explicit natives path
            listOf(
                "-Djava.library.path=${LauncherPaths.nativeDirectory.absolutePath}",
                "-Dminecraft.launcher.brand=${AppConfig.APP_NAME}",
                "-Dminecraft.launcher.version=${AppConfig.APP_VERSION}",
            )
        }

        val rawUserJvmTokens = parseJvmArgs(instance.jvmArgs).ifEmpty {
            val defaultMaxGb = com.moddy.moddylauncher.core.system.SystemHardware.clampRamGb(
                settingsRepository?.getSettings()?.defaultRamGb ?: 4,
            )
            val defaultMinGb = if (defaultMaxGb >= 4) 2 else 1
            listOf("-Xms${defaultMinGb}G", "-Xmx${defaultMaxGb}G")
        }
        val userJvmTokens = com.moddy.moddylauncher.core.system.SystemHardware.clampJvmMemoryArgs(rawUserJvmTokens)
        val hasLibraryPath = jvmArgs.any { it.startsWith("-Djava.library.path=") }

        val javaCommand = buildList {
            add(jre.absolutePath)
            addAll(userJvmTokens)
            if (!hasLibraryPath) {
                add("-Djava.library.path=${LauncherPaths.nativeDirectory.absolutePath}")
            }
            addAll(jvmArgs)
            add("-cp")
            add(classPath)
            add(version.mainClass)
            addAll(gameArgs)

            if (instance.fullWindow && !gameArgs.contains("--fullscreen")) {
                add("--fullscreen")
            }
        }

        val jreRoot = jre.parentFile?.parentFile ?: jre.parentFile ?: LauncherPaths.javaJRE
        val sandboxSpec = com.moddy.moddylauncher.core.process.SandboxLaunchWrapper.wrapCommand(
            javaCommand = javaCommand,
            profileDir = profileDir,
            jreRoot = jreRoot,
            metaDir = LauncherPaths.meta,
            config = sandboxConfig,
        )
        sandboxSpec.logs.forEach(output)

        output("[LAUNCHING] Java: ${jre.absolutePath}")
        output("[LAUNCHING] MainClass: ${version.mainClass}")
        output("[LAUNCHING] GameDir: ${profileDir.absolutePath}")
        output("[LAUNCHING] Starting Minecraft ${version.id}${if (sandboxConfig.enabled) " [SANDBOX]" else ""}...")

        val process = withContext(Dispatchers.IO) {
            val pb = ProcessBuilder(sandboxSpec.command)
                .directory(profileDir)
                .redirectErrorStream(false)
            if (sandboxSpec.environmentOverrides.isNotEmpty()) {
                pb.environment().putAll(sandboxSpec.environmentOverrides)
            }
            pb.start()
        }

        output("[PROCESS] Minecraft started (PID: ${process.pid()})")

        val stdoutThread = thread(isDaemon = true, name = "mc-stdout-${process.pid()}") {
            runCatching {
                process.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach(output)
                }
            }
        }

        val stderrThread = thread(isDaemon = true, name = "mc-stderr-${process.pid()}") {
            runCatching {
                process.errorStream.bufferedReader().useLines { lines ->
                    lines.forEach { line -> output("[STDERR] $line") }
                }
            }
        }

        thread(isDaemon = true, name = "mc-exit-${process.pid()}") {
            val exitCode = process.waitFor()
            // Drain stdout & stderr completely before reporting exit so crash stack traces are never truncated
            runCatching { stdoutThread.join(3_000L) }
            runCatching { stderrThread.join(3_000L) }
            if (exitCode == 0) {
                output("[PROCESS] Minecraft closed normally (exit code 0).")
            } else {
                output("[ERROR] Minecraft exited abnormally with code $exitCode. Review error lines above for crash details.")
            }
        }

        return process
    }

    override fun buildDefaultJvmArgs(
        args: List<DefaultUserJvm>,
        minMem: MemoryRam,
        maxMem: MemoryRam,
    ): List<String> {
        val resolved = args
            .mapNotNull { if (LaunchArgResolver.isArgAllowed(it)) it.value else null }
            .flatten()
            .toMutableList()

        resolved.remove("-Xms2G")
        resolved.remove("-Xmx4G")

        resolved.add(0, "-Xmx${maxMem.flagValue}")
        resolved.add(0, "-Xms${minMem.flagValue}")

        return resolved
    }

    override fun buildGameArgs(
        args: List<JsonElement>,
        assetIndex: String,
        versionId: String,
        directory: String,
        versionType: String,
        width: String,
        height: String,
    ): List<String> = buildGameArgsInternal(
        args = args,
        assetIndex = assetIndex,
        versionId = versionId,
        directory = directory,
        versionType = versionType,
        width = width,
        height = height,
        auth = resolveAuthTriple(accountRepository?.getActiveAccount()),
    )

    private fun buildGameArgsInternal(
        args: List<JsonElement>,
        assetIndex: String,
        versionId: String,
        directory: String,
        versionType: String,
        width: String,
        height: String,
        auth: ResolvedAuth,
    ): List<String> {
        val hasCustomResolution = width.isNotBlank() && height.isNotBlank()
        val features = mapOf(
            "has_custom_resolution" to hasCustomResolution,
            "is_demo_user" to false,
            "has_quick_plays_support" to false,
            "is_quick_play_singleplayer" to false,
            "is_quick_play_multiplayer" to false,
            "is_quick_play_realms" to false,
        )

        val ignoredArgs = setOf(
            "--demo",
            "--quickPlayPath",
            "--quickPlaySingleplayer",
            "--quickPlayMultiplayer",
            "--quickPlayRealms",
            $$"${quickPlayPath}",
            $$"${quickPlaySingleplayer}",
            $$"${quickPlayMultiplayer}",
            $$"${quickPlayRealms}",
        )

        val profilePath = LauncherPaths.newProfile(directory).root.absolutePath

        val rawTokens = args
            .filter { element ->
                element is JsonPrimitive ||
                    (element is JsonObject && LaunchArgResolver.isArgAllowed(element, features = features))
            }
            .flatMap { element -> extractArgValues(element) }
            .filterNot { it in ignoredArgs }
            .map { arg ->
                LaunchArgResolver.resolveGameArgument(
                    argument = arg,
                    versionId = versionId,
                    assetIndex = assetIndex,
                    versionType = versionType,
                    directory = profilePath,
                    width = width,
                    height = height,
                    userData = auth.userData,
                    accessToken = auth.accessToken,
                    userType = auth.userType,
                    xuid = auth.xuid,
                )
            }

        // Guard against any empty --width / --height flag pairs that crash joptsimple on 1.20+ / 26.1+
        return stripEmptyOptionPairs(rawTokens, setOf("--width", "--height"))
    }

    override fun buildLegacyGameArgs(
        minecraftArguments: String,
        assetIndex: String,
        versionId: String,
        directory: String,
        versionType: String,
        width: String,
        height: String,
    ): List<String> = buildLegacyGameArgsInternal(
        minecraftArguments = minecraftArguments,
        assetIndex = assetIndex,
        versionId = versionId,
        directory = directory,
        versionType = versionType,
        width = width,
        height = height,
        auth = resolveAuthTriple(accountRepository?.getActiveAccount()),
    )

    private fun buildLegacyGameArgsInternal(
        minecraftArguments: String,
        assetIndex: String,
        versionId: String,
        directory: String,
        versionType: String,
        width: String,
        height: String,
        auth: ResolvedAuth,
    ): List<String> {
        val profilePath = LauncherPaths.newProfile(directory).root.absolutePath

        val tokens = minecraftArguments
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .map { token ->
                LaunchArgResolver.resolveGameArgument(
                    argument = token,
                    versionId = versionId,
                    assetIndex = assetIndex,
                    versionType = versionType,
                    directory = profilePath,
                    width = width,
                    height = height,
                    userData = auth.userData,
                    accessToken = auth.accessToken,
                    userType = auth.userType,
                    xuid = auth.xuid,
                )
            }
            .toMutableList()

        if (width.isNotBlank() && height.isNotBlank() && !tokens.contains("--width")) {
            tokens += listOf("--width", width, "--height", height)
        }

        return tokens
    }

    private data class ResolvedAuth(
        val userData: UserData,
        val accessToken: String,
        val userType: String,
        val xuid: String,
    )

    private fun resolveAuthTriple(account: MinecraftAccount?): ResolvedAuth {
        if (account != null) {
            return ResolvedAuth(
                userData = account.toUserData(),
                accessToken = if (account.isOfficial && account.mcAccessToken.isNotBlank()) account.mcAccessToken else "0",
                userType = if (account.isOfficial) "msa" else "legacy",
                xuid = if (account.isOfficial && account.xuid.isNotBlank()) account.xuid else "0",
            )
        }
        val legacyUser = userRepository.getUser() ?: UserData(username = "Survivor")
        return ResolvedAuth(
            userData = legacyUser,
            accessToken = "0",
            userType = "legacy",
            xuid = "0",
        )
    }

    override fun buildJvmArgs(
        args: List<JsonElement>,
        launcherName: String,
        launcherVersion: String,
        versionId: String,
    ): List<String> = buildJvmArgsInternal(
        args = args,
        launcherName = launcherName,
        launcherVersion = launcherVersion,
        versionId = versionId,
        gameDirectory = "",
        classpath = "",
    )

    private fun buildJvmArgsInternal(
        args: List<JsonElement>,
        launcherName: String,
        launcherVersion: String,
        versionId: String,
        gameDirectory: String,
        classpath: String,
    ): List<String> {
        val raw = args
            .filter { element ->
                element is JsonPrimitive || (element is JsonObject && LaunchArgResolver.isArgAllowed(element))
            }
            .flatMap { element -> extractArgValues(element) }

        val cleaned = mutableListOf<String>()
        var i = 0
        while (i < raw.size) {
            val token = raw[i]
            // Strip manifest `-cp ${classpath}` pairs because launch() appends `-cp <classpath>` cleanly before mainClass
            if ((token == "-cp" || token == "-classpath") && i + 1 < raw.size && raw[i + 1] == $$"${classpath}") {
                i += 2
                continue
            }
            if (token == $$"${classpath}") {
                i++
                continue
            }
            val resolved = LaunchArgResolver.resolveJvmArgument(
                argument = token,
                launcherName = launcherName,
                launcherVersion = launcherVersion,
                versionId = versionId,
                gameDirectory = gameDirectory,
                classpath = classpath,
            )
            if (resolved.isNotBlank()) {
                cleaned += resolved
            }
            i++
        }
        return cleaned
    }

    override fun buildClasspath(libraries: List<Pair<String, File>>, versionId: String): String =
        buildClasspathInternal(libraries, versionId, excludeVanillaClientJar = false)

    private fun buildClasspathInternal(
        libraries: List<Pair<String, File>>,
        versionId: String,
        excludeVanillaClientJar: Boolean,
    ): String {
        val entries = linkedSetOf<String>()
        libraries.forEach { (_, file) ->
            if (file.exists() && file.length() > 0L) {
                entries += file.absolutePath
            }
        }
        if (!excludeVanillaClientJar) {
            val clientJar = File(LauncherPaths.versions, "$versionId.jar")
            entries += clientJar.absolutePath
        }
        return entries.joinToString(File.pathSeparator)
    }

    private fun extractArgValues(element: JsonElement): List<String> = when (element) {
        is JsonPrimitive -> listOf(element.content)
        is JsonObject -> when (val value = element["value"]) {
            is JsonPrimitive -> listOf(value.content)
            is JsonArray -> value.filterIsInstance<JsonPrimitive>().map { it.content }
            else -> emptyList()
        }
        else -> emptyList()
    }

    companion object {
        internal fun stripEmptyOptionPairs(tokens: List<String>, optionNames: Set<String>): List<String> {
            val result = mutableListOf<String>()
            var i = 0
            while (i < tokens.size) {
                val tok = tokens[i]
                if (tok in optionNames) {
                    val next = tokens.getOrNull(i + 1)
                    if (next.isNullOrBlank()) {
                        i += if (next != null) 2 else 1
                        continue
                    }
                }
                if (tok.isNotBlank()) {
                    result += tok
                }
                i++
            }
            return result
        }

        internal fun parseJvmArgs(raw: String): List<String> {
            if (raw.isBlank()) return emptyList()
            val tokens = mutableListOf<String>()
            val current = StringBuilder()
            var inQuotes = false
            var quoteChar = '"'
            for (ch in raw.trim()) {
                when {
                    inQuotes -> {
                        if (ch == quoteChar) {
                            inQuotes = false
                        } else {
                            current.append(ch)
                        }
                    }

                    ch == '"' || ch == '\'' -> {
                        inQuotes = true
                        quoteChar = ch
                    }

                    ch.isWhitespace() -> {
                        if (current.isNotEmpty()) {
                            tokens += current.toString()
                            current.clear()
                        }
                    }

                    else -> current.append(ch)
                }
            }
            if (current.isNotEmpty()) tokens += current.toString()
            return tokens
        }
    }
}
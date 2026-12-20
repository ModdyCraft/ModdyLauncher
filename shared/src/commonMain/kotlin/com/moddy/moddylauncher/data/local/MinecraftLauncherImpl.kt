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
) : MinecraftLauncher {

    private var activeLaunchAccount: MinecraftAccount? = null

    override suspend fun launch(
        version: VersionManifest,
        instance: InstanceData,
        jre: File,
        libraries: List<Pair<String, File>>,
        output: (String) -> Unit,
    ): Process {
        val account = accountRepository?.let { repo ->
            output("[AUTH] Verificando sesion activa...")
            repo.ensureFreshActiveAccount()
        }
        activeLaunchAccount = account
        if (account != null) {
            if (account.isOfficial) {
                output("[AUTH] Cuenta oficial Microsoft verificada: ${account.username}")
            } else {
                output("[AUTH] Modo sin conexion: ${account.username}")
            }
        }

        output("[LAUNCHING] Preparing game arguments...")

        val width = instance.width.takeIf { it > 0 && !instance.fullWindow }?.toString().orEmpty()
        val height = instance.height.takeIf { it > 0 && !instance.fullWindow }?.toString().orEmpty()

        val gameArgs = when {
            version.arguments != null -> buildGameArgs(
                args = version.arguments.game,
                assetIndex = version.assetIndex.id,
                versionId = version.id,
                versionType = version.type,
                directory = instance.id.toString(),
                width = width,
                height = height,
            )

            !version.minecraftArguments.isNullOrBlank() -> buildLegacyGameArgs(
                minecraftArguments = version.minecraftArguments,
                assetIndex = version.assetIndex.id,
                versionId = version.id,
                versionType = version.type,
                directory = instance.id.toString(),
                width = width,
                height = height,
            )

            else -> emptyList()
        }

        output("[LAUNCHING] Preparing JVM arguments...")

        val jvmArgs = if (version.arguments != null) {
            buildJvmArgs(
                args = version.arguments.jvm,
                launcherName = AppConfig.APP_NAME,
                launcherVersion = AppConfig.APP_VERSION,
                versionId = version.id,
            )
        } else {
            // Legacy Minecraft (pre-1.13 / old_beta / old_alpha) requires explicit natives path
            listOf(
                "-Djava.library.path=${LauncherPaths.nativeDirectory.absolutePath}",
                "-Dminecraft.launcher.brand=${AppConfig.APP_NAME}",
                "-Dminecraft.launcher.version=${AppConfig.APP_VERSION}",
            )
        }

        output("[LAUNCHING] Building classpath (${libraries.size} libraries)...")
        val classPath = buildClasspath(libraries = libraries, versionId = version.id)

        val command = buildList {
            add(jre.absolutePath)

            if (instance.jvmArgs.isNotBlank()) {
                addAll(instance.jvmArgs.trim().split(Regex("\\s+")))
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

        output("[LAUNCHING] Starting Minecraft ${version.id}...")

        val profileDir = LauncherPaths.newProfile(instance.id.toString()).root
        val process = withContext(Dispatchers.IO) {
            ProcessBuilder(command)
                .directory(profileDir)
                .redirectErrorStream(false)
                .start()
        }

        output("[PROCESS] Minecraft started (PID: ${process.pid()})")

        thread(isDaemon = true, name = "mc-stdout-${process.pid()}") {
            runCatching {
                process.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach(output)
                }
            }
        }

        thread(isDaemon = true, name = "mc-stderr-${process.pid()}") {
            runCatching {
                process.errorStream.bufferedReader().useLines { lines ->
                    lines.forEach { line -> output("[STDERR] $line") }
                }
            }
        }

        thread(isDaemon = true, name = "mc-exit-${process.pid()}") {
            val exitCode = process.waitFor()
            output(
                when (exitCode) {
                    0 -> "[PROCESS] Minecraft closed normally."
                    else -> "[PROCESS] Minecraft exited with code $exitCode."
                }
            )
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
    ): List<String> {
        val auth = resolveAuthTriple()
        val ignoredArgs = setOf(
            "--demo",
            "--quickPlayPath",
            "--quickPlaySingleplayer",
            "--quickPlayMultiplayer",
            "--quickPlayRealms",
            "\${quickPlayPath}",
            "\${quickPlaySingleplayer}",
            "\${quickPlayMultiplayer}",
            "\${quickPlayRealms}",
        )

        val profilePath = LauncherPaths.newProfile(directory).root.absolutePath

        return args
            .filter { element ->
                element is JsonPrimitive || (element is JsonObject && LaunchArgResolver.isArgAllowed(element))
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
    }

    override fun buildLegacyGameArgs(
        minecraftArguments: String,
        assetIndex: String,
        versionId: String,
        directory: String,
        versionType: String,
        width: String,
        height: String,
    ): List<String> {
        val auth = resolveAuthTriple()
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

    private fun resolveAuthTriple(): ResolvedAuth {
        val account = activeLaunchAccount ?: accountRepository?.getActiveAccount()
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
    ): List<String> {
        val ignoredArgs = setOf("-cp", "\${classpath}")

        return args
            .filter { element ->
                element is JsonPrimitive || (element is JsonObject && LaunchArgResolver.isArgAllowed(element))
            }
            .flatMap { element -> extractArgValues(element) }
            .filterNot { it in ignoredArgs }
            .map { arg ->
                LaunchArgResolver.resolveJvmArgument(
                    argument = arg,
                    launcherName = launcherName,
                    launcherVersion = launcherVersion,
                    versionId = versionId,
                )
            }
    }

    override fun buildClasspath(libraries: List<Pair<String, File>>, versionId: String): String {
        val libFiles = libraries.map { it.second.absolutePath }
        val clientJar = File(LauncherPaths.versions, "$versionId.jar").absolutePath
        return (libFiles + clientJar).joinToString(File.pathSeparator)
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
}
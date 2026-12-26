package com.moddy.moddylauncher.android.runtime

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import com.moddy.moddylauncher.android.controls.AndroidRendererProfile
import com.moddy.moddylauncher.android.controls.TouchControlsPreferences
import com.moddy.moddylauncher.android.game.ActiveGameSession
import com.moddy.moddylauncher.android.game.AndroidGameSessionProcess
import com.moddy.moddylauncher.android.game.GameActivity
import com.moddy.moddylauncher.android.game.GameLaunchSpec
import com.moddy.moddylauncher.android.game.GameSessionRegistry
import com.moddy.moddylauncher.core.auth.OfflineBypassConfig
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.logging.LauncherActivityLogger
import com.moddy.moddylauncher.core.process.SandboxLaunchConfig
import com.moddy.moddylauncher.core.skin.LocalSkinInjector
import com.moddy.moddylauncher.data.local.MinecraftLauncherImpl
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.MemoryRam
import com.moddy.moddylauncher.domain.repository.AccountRepository
import com.moddy.moddylauncher.domain.repository.MinecraftLauncher
import com.moddy.moddylauncher.domain.repository.SettingsRepository
import com.moddy.moddylauncher.domain.repository.UserRepository
import com.moddy.moddylauncher.domain.version.DefaultUserJvm
import com.moddy.moddylauncher.domain.version.VersionManifest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import java.io.File
import java.util.UUID

/**
 * Modular Android implementation of [MinecraftLauncher] targeting `arm64-v8a`.
 *
 * Reuses ModdyLauncher's shared Vanilla / Fabric / Forge / NeoForge argument & classpath
 * resolution while adapting JVM memory limits, headless/LWJGL/GLES environment variables,
 * and handoff to [GameActivity] for `SurfaceView` rendering and on-screen touch controls.
 */
class AndroidGameLauncher(
    private val context: Context,
    private val userRepository: UserRepository,
    private val accountRepository: AccountRepository? = null,
    private val settingsRepository: SettingsRepository? = null,
    private val json: Json = Json { ignoreUnknownKeys = true; encodeDefaults = true },
) : MinecraftLauncher {

    private val sharedArgBuilder = MinecraftLauncherImpl(
        userRepository = userRepository,
        accountRepository = accountRepository,
        settingsRepository = settingsRepository,
    )

    override suspend fun launch(
        version: VersionManifest,
        instance: InstanceData,
        jre: File,
        libraries: List<Pair<String, File>>,
        output: (String) -> Unit,
        excludeVanillaClientJar: Boolean,
        profileVersionName: String,
        sandboxConfig: SandboxLaunchConfig,
    ): Process {
        // 1. Account verification (same rules as Desktop)
        val account = accountRepository?.let { repo ->
            output("[AUTH] Verifying active account session...")
            val allAccounts = repo.observeAccounts().value
            val currentActive = repo.getActiveAccount()
            if (!OfflineBypassConfig.canLaunchMinecraft(allAccounts, currentActive)) {
                val msg = "An official Microsoft/Minecraft account is required to launch the game."
                output("[ERROR] $msg")
                LauncherActivityLogger.warn("AUTH", "Blocked Android launch for '${instance.instanceName}': no official account signed in")
                error(msg)
            }
            repo.ensureFreshActiveAccount()
        }
        if (account != null) {
            output(
                if (account.isOfficial) {
                    "[AUTH] Official Microsoft account verified: ${account.username}"
                } else {
                    "[AUTH] Offline profile active: ${account.username}"
                },
            )
        }

        // 2. Profile directory + local skin sync
        val profileDir = LauncherPaths.newProfile(instance.id.toString()).root.apply { mkdirs() }
        val resolvedProfileName = profileVersionName.ifBlank { version.id }
        settingsRepository?.getSettings()?.let { currentSettings ->
            LocalSkinInjector.syncForLaunch(
                profileDir = profileDir,
                settings = currentSettings,
                mcVersion = version.id,
                output = output,
                activeAccount = account,
            )
        }

        // 3. Display resolution & mobile-safe RAM calculation
        val metrics = context.resources.displayMetrics
        val surfaceW = maxOf(metrics.widthPixels, metrics.heightPixels).coerceAtLeast(1280)
        val surfaceH = minOf(metrics.widthPixels, metrics.heightPixels).coerceAtLeast(720)
        val allocatedRamMb = computeAndroidSafeRamMb(instance)

        val rendererProfile = TouchControlsPreferences(context).load().rendererProfile
        val jreRoot = inferJreRoot(jre)
        val jreMajor = inferJreMajor(jreRoot, version)
        val libJliFile = AndroidRuntimeRegistry.resolveLibJli(jreRoot)

        // 4. Build classpath & Vanilla/Fabric/Forge/NeoForge game args
        output("[ANDROID-LAUNCH] Resolving classpath (${libraries.size} libraries, modular=$excludeVanillaClientJar)...")
        val classPath = buildAndroidClasspath(libraries, version.id, excludeVanillaClientJar)

        val parsedArguments = version.arguments
        val legacyMinecraftArguments = version.minecraftArguments
        val gameArgs = when {
            parsedArguments != null -> sharedArgBuilder.buildGameArgs(
                args = parsedArguments.game,
                assetIndex = version.assetIndex.id,
                versionId = resolvedProfileName,
                directory = instance.id.toString(),
                versionType = version.type,
                width = surfaceW.toString(),
                height = surfaceH.toString(),
            )

            !legacyMinecraftArguments.isNullOrBlank() -> sharedArgBuilder.buildLegacyGameArgs(
                minecraftArguments = legacyMinecraftArguments,
                assetIndex = version.assetIndex.id,
                versionId = resolvedProfileName,
                directory = instance.id.toString(),
                versionType = version.type,
                width = surfaceW.toString(),
                height = surfaceH.toString(),
            )

            else -> emptyList()
        }

        // 5. Build Android-safe JVM flags & OpenGL ES translation environment
        val nativeLibDir = context.applicationInfo.nativeLibraryDir
        val androidRuntimeLibsDir = AndroidRuntimeRegistry.androidRuntimeLibsDir().apply { mkdirs() }
        val javaLibPath = listOf(
            nativeLibDir,
            androidRuntimeLibsDir.absolutePath,
            LauncherPaths.nativeDirectory.absolutePath,
            File(jreRoot, "lib").absolutePath,
            File(jreRoot, "lib/aarch64").absolutePath,
        ).distinct().joinToString(":")

        val jvmArgs = buildAndroidJvmArgs(
            allocatedRamMb = allocatedRamMb,
            javaLibPath = javaLibPath,
            profileDir = profileDir,
            rendererProfile = rendererProfile,
            surfaceWidth = surfaceW,
            surfaceHeight = surfaceH,
            userRawArgs = instance.jvmArgs,
            classPath = classPath,
            mainClass = version.mainClass,
            gameArgs = gameArgs,
        )

        val envVars = buildMap {
            put("HOME", profileDir.absolutePath)
            put("JAVA_HOME", jreRoot.absolutePath)
            put("LD_LIBRARY_PATH", javaLibPath)
            put("MODDY_ANDROID_GAME_DIR", profileDir.absolutePath)
            put("MODDY_RENDERER_PROFILE", rendererProfile.id)
            putAll(rendererProfile.defaultEnv)
        }

        // 6. Register live session and start dedicated GameActivity
        val sessionId = UUID.randomUUID().toString()
        val launchSpec = GameLaunchSpec(
            sessionId = sessionId,
            instanceId = instance.id,
            instanceName = instance.instanceName,
            mcVersion = version.id,
            loaderName = instance.clientFilter,
            loaderVersion = instance.loaderVersion,
            mainClass = version.mainClass,
            gameDir = profileDir.absolutePath,
            jreRoot = jreRoot.absolutePath,
            libJliPath = libJliFile?.absolutePath.orEmpty(),
            jreMajorVersion = jreMajor,
            classpath = classPath,
            jvmArgs = jvmArgs,
            gameArgs = gameArgs,
            envVars = envVars,
            rendererProfile = rendererProfile,
            allocatedRamMb = allocatedRamMb,
            requestedWidth = surfaceW,
            requestedHeight = surfaceH,
        )

        var sessionRef: ActiveGameSession? = null
        val process = AndroidGameSessionProcess(
            spec = launchSpec,
            onRequestStop = {
                sessionRef?.finishActivityCallback?.invoke()
            },
        )
        val session = ActiveGameSession(
            spec = launchSpec,
            process = process,
            externalLogCallback = output,
        )
        sessionRef = session
        GameSessionRegistry.register(session)

        output("[ANDROID-LAUNCH] Instance: ${instance.instanceName} (MC ${version.id} • ${instance.clientFilter})")
        output("[ANDROID-LAUNCH] Renderer: ${rendererProfile.displayName} | Heap: ${allocatedRamMb} MiB | Target: ${surfaceW}x${surfaceH}")
        output("[ANDROID-LAUNCH] Opening Android GameActivity...")

        val intent = Intent(context, GameActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(GameActivity.EXTRA_SESSION_ID, sessionId)
            putExtra(GameActivity.EXTRA_LAUNCH_SPEC_JSON, json.encodeToString(launchSpec))
        }
        context.startActivity(intent)

        return process
    }

    override fun buildDefaultJvmArgs(
        args: List<DefaultUserJvm>,
        minMem: MemoryRam,
        maxMem: MemoryRam,
    ): List<String> = sharedArgBuilder.buildDefaultJvmArgs(args, minMem, maxMem)

    override fun buildGameArgs(
        args: List<JsonElement>,
        assetIndex: String,
        versionId: String,
        directory: String,
        versionType: String,
        width: String,
        height: String,
    ): List<String> = sharedArgBuilder.buildGameArgs(args, assetIndex, versionId, directory, versionType, width, height)

    override fun buildLegacyGameArgs(
        minecraftArguments: String,
        assetIndex: String,
        versionId: String,
        directory: String,
        versionType: String,
        width: String,
        height: String,
    ): List<String> = sharedArgBuilder.buildLegacyGameArgs(minecraftArguments, assetIndex, versionId, directory, versionType, width, height)

    override fun buildJvmArgs(
        args: List<JsonElement>,
        launcherName: String,
        launcherVersion: String,
        versionId: String,
    ): List<String> = sharedArgBuilder.buildJvmArgs(args, launcherName, launcherVersion, versionId)

    override fun buildClasspath(libraries: List<Pair<String, File>>, versionId: String): String =
        sharedArgBuilder.buildClasspath(libraries, versionId)

    private fun buildAndroidClasspath(
        libraries: List<Pair<String, File>>,
        versionId: String,
        excludeVanillaClientJar: Boolean,
    ): String {
        val entries = libraries.map { it.second.absolutePath }.toMutableList()
        if (!excludeVanillaClientJar) {
            entries.add(File(LauncherPaths.versions, "$versionId.jar").absolutePath)
        }
        return entries.distinct().joinToString(":")
    }

    /**
     * Computes an Android-safe max JVM heap size (in MiB) based on physical device RAM
     * and the instance's configured JVM flags, preventing Android's LMKD (Low Memory Killer)
     * from immediately terminating the process on 4–8 GB mobile devices.
     */
    internal fun computeAndroidSafeRamMb(instance: InstanceData): Int {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        val totalRamMb = if (am != null) {
            am.getMemoryInfo(memInfo)
            (memInfo.totalMem / (1024L * 1024L)).toInt().coerceAtLeast(2048)
        } else {
            4096
        }
        val maxMobileCapMb = (totalRamMb * 0.42f).toInt().coerceIn(768, 3072)
        val requestedFromArgs = parseRequestedXmxMb(instance.jvmArgs)
        val desired = requestedFromArgs ?: 1536
        return desired.coerceIn(512, maxMobileCapMb)
    }

    private fun parseRequestedXmxMb(jvmArgs: String): Int? {
        val match = Regex("""-Xmx(\d+)([mMgG])""").find(jvmArgs) ?: return null
        val value = match.groupValues[1].toIntOrNull() ?: return null
        return when (match.groupValues[2].lowercase()) {
            "g" -> value * 1024
            else -> value
        }
    }

    private fun buildAndroidJvmArgs(
        allocatedRamMb: Int,
        javaLibPath: String,
        profileDir: File,
        rendererProfile: AndroidRendererProfile,
        surfaceWidth: Int,
        surfaceHeight: Int,
        userRawArgs: String,
        classPath: String,
        mainClass: String,
        gameArgs: List<String>,
    ): List<String> {
        val minRamMb = (allocatedRamMb / 2).coerceAtLeast(384)
        // Strip desktop-only memory/GC flags from user args before applying mobile-safe flags
        val sanitizedUserFlags = userRawArgs
            .trim()
            .split(Regex("\\s+"))
            .filter { token ->
                token.isNotBlank() &&
                    !token.startsWith("-Xms") &&
                    !token.startsWith("-Xmx") &&
                    !token.equals("-XstartOnFirstThread", ignoreCase = true)
            }

        return buildList {
            add("-Xms${minRamMb}M")
            add("-Xmx${allocatedRamMb}M")
            add("-XX:+UseG1GC")
            add("-XX:MaxGCPauseMillis=50")
            add("-Djava.awt.headless=true")
            add("-Djava.io.tmpdir=${context.cacheDir.absolutePath}")
            add("-Duser.home=${profileDir.absolutePath}")
            add("-Djava.library.path=$javaLibPath")
            add("-Dorg.lwjgl.librarypath=$javaLibPath")
            add("-Dorg.lwjgl.opengl.libname=${rendererProfile.lwjglGlLibName}")
            add("-Dglfwstub.windowWidth=$surfaceWidth")
            add("-Dglfwstub.windowHeight=$surfaceHeight")
            add("-Dfml.earlyprogresswindow=false")
            add("-Dminecraft.launcher.brand=${AppConfig.APP_NAME}-Android")
            add("-Dminecraft.launcher.version=${AppConfig.APP_VERSION}")
            addAll(sanitizedUserFlags)
            add("-cp")
            add(classPath)
            add(mainClass)
            addAll(gameArgs)
        }
    }

    private fun inferJreRoot(jre: File): File {
        var cur: File? = jre
        while (cur != null) {
            if (cur.name.endsWith("-jre")) return cur
            cur = cur.parentFile
        }
        return jre.parentFile?.parentFile ?: LauncherPaths.javaJRE
    }

    private fun inferJreMajor(jreRoot: File, version: VersionManifest): Int {
        jreRoot.name.removeSuffix("-jre").toIntOrNull()?.let { return it }
        return version.javaVersion?.majorVersion ?: 21
    }
}

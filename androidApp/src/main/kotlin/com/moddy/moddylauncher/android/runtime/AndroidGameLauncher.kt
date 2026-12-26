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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.UUID

/**
 * Full Android `arm64-v8a` implementation of [MinecraftLauncher].
 *
 * 1. Verifies active Microsoft/offline account & syncs local skins.
 * 2. Automatically provisions Android `arm64-v8a` OpenGL ES + LWJGL 3 native shared libraries.
 * 3. Resolves Vanilla, Fabric, Forge, NeoForge, and Quilt classpaths & modular JVM arguments
 *    (filtering out incompatible desktop native JARs so Android's `libglfw.so` + `liblwjgl*.so` bind cleanly).
 * 4. Applies mobile-safe heap capping, GLES translation env vars, and starts [GameActivity].
 */
class AndroidGameLauncher(
    private val context: Context,
    private val runtimeManager: AndroidRuntimeManager,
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
        // 1. Account verification (identical rules to Desktop)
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

        // 3. Ensure native bridge + Android arm64-v8a GLES renderer & LWJGL 3 libraries are provisioned
        NativeGameBridge.ensureLoaded(context)
        val rendererProfile = TouchControlsPreferences(context).load().rendererProfile
        val androidRuntimeLibsDir = runCatching {
            runtimeManager.ensureNativeRuntimeLibraries(rendererProfile, output)
        }.getOrElse { err ->
            output("[WARN] Native library auto-provisioning deferred to GameActivity (${err.message})")
            AndroidRuntimeRegistry.androidRuntimeLibsDir().apply { mkdirs() }
        }

        // 4. Display resolution, mobile-safe RAM, and JRE paths
        val metrics = context.resources.displayMetrics
        val surfaceW = maxOf(metrics.widthPixels, metrics.heightPixels).coerceAtLeast(1280)
        val surfaceH = minOf(metrics.widthPixels, metrics.heightPixels).coerceAtLeast(720)
        val allocatedRamMb = computeAndroidSafeRamMb(instance)

        val jreRoot = inferJreRoot(jre)
        val jreMajor = inferJreMajor(jreRoot, version)
        val libJliFile = AndroidRuntimeRegistry.resolveLibJli(jreRoot)

        // 5. Build Android classpath (filtering out incompatible desktop natives JARs) & args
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

        val nativeLibDir = context.applicationInfo.nativeLibraryDir
        val javaLibPath = listOf(
            nativeLibDir,
            androidRuntimeLibsDir.absolutePath,
            File(jreRoot, "lib").absolutePath,
            File(jreRoot, "lib/jli").absolutePath,
            File(jreRoot, "lib/server").absolutePath,
            File(jreRoot, "lib/aarch64").absolutePath,
            File(jreRoot, "lib/aarch64/jli").absolutePath,
            File(jreRoot, "lib/aarch64/server").absolutePath,
            LauncherPaths.nativeDirectory.absolutePath,
        ).distinct().joinToString(":")

        // Resolve manifest JVM arguments (essential for Forge, NeoForge, and Quilt module paths)
        val manifestJvmArgs = resolveAndroidManifestJvmArgs(
            rawJvmElements = parsedArguments?.jvm.orEmpty(),
            javaLibPath = javaLibPath,
            versionName = resolvedProfileName,
        )

        val rendererLibFile = AndroidRuntimeRegistry.resolveRendererLib(context, rendererProfile)
        val effectiveGlLibName = rendererLibFile?.name ?: rendererProfile.lwjglGlLibName

        val jvmArgs = buildAndroidJvmArgs(
            allocatedRamMb = allocatedRamMb,
            javaLibPath = javaLibPath,
            profileDir = profileDir,
            glLibName = effectiveGlLibName,
            surfaceWidth = surfaceW,
            surfaceHeight = surfaceH,
            manifestJvmArgs = manifestJvmArgs,
            userRawArgs = instance.jvmArgs,
            classPath = classPath,
            mainClass = version.mainClass,
            gameArgs = gameArgs,
        )

        val envVars = buildMap {
            put("HOME", profileDir.absolutePath)
            put("TMPDIR", context.cacheDir.absolutePath)
            put("JAVA_HOME", jreRoot.absolutePath)
            put("LD_LIBRARY_PATH", javaLibPath)
            put("MODDY_NATIVE_LIB_DIR", nativeLibDir)
            put("MODDY_RUNTIME_LIBS_DIR", androidRuntimeLibsDir.absolutePath)
            put("MODDY_ANDROID_GAME_DIR", profileDir.absolutePath)
            put("MODDY_RENDERER_PROFILE", rendererProfile.id)
            put("LIBGL_MIPMAP", "3")
            put("LIBGL_NORMALIZE", "1")
            put("LIBGL_NOINTOVLHACK", "1")
            put("LIBGL_NOERROR", "1")
            put("LIBGL_GL", "21")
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
        output("[ANDROID-LAUNCH] Renderer: ${rendererProfile.displayName} ($effectiveGlLibName) | Heap: ${allocatedRamMb} MiB | Target: ${surfaceW}x${surfaceH}")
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

    /**
     * Builds the Android classpath while filtering out desktop x86/glibc native JARs
     * (`natives-linux`, `natives-windows`, `natives-macos`) so LWJGL 3 resolves our
     * arm64-v8a `libglfw.so` / `liblwjgl*.so` / `libopenal.so` from `org.lwjgl.librarypath`.
     */
    private fun buildAndroidClasspath(
        libraries: List<Pair<String, File>>,
        versionId: String,
        excludeVanillaClientJar: Boolean,
    ): String {
        val entries = libraries
            .filterNot { (name, file) ->
                val lower = "${name.lowercase()}_${file.name.lowercase()}"
                lower.contains("natives-windows") ||
                    lower.contains("natives-macos") ||
                    lower.contains("natives-osx") ||
                    lower.contains("natives-linux")
            }
            .map { it.second.absolutePath }
            .toMutableList()
        if (!excludeVanillaClientJar) {
            entries.add(File(LauncherPaths.versions, "$versionId.jar").absolutePath)
        }
        return entries.distinct().joinToString(":")
    }

    /**
     * Resolves Mojang / Forge / NeoForge / Quilt manifest JVM arguments (`-p`, `--add-modules`,
     * `--add-opens`, `--add-exports`, `-DlibraryDirectory=...`, `-DignoreList=...`) with
     * Android-compatible placeholder expansion while filtering out `-cp`/`-Djava.library.path`
     * (which we set explicitly) and macOS-only `-XstartOnFirstThread`.
     */
    private fun resolveAndroidManifestJvmArgs(
        rawJvmElements: List<JsonElement>,
        javaLibPath: String,
        versionName: String,
    ): List<String> {
        val tokens = mutableListOf<String>()
        rawJvmElements.forEach { element ->
            when (element) {
                is JsonPrimitive -> tokens.add(element.content)
                is JsonObject -> {
                    val rules = element["rules"]?.jsonArray
                    val allowed = rules == null || rules.all { ruleEl ->
                        val ruleObj = ruleEl as? JsonObject ?: return@all true
                        val action = ruleObj["action"]?.jsonPrimitive?.content ?: "allow"
                        val osName = (ruleObj["os"] as? JsonObject)?.get("name")?.jsonPrimitive?.content
                        val osArch = (ruleObj["os"] as? JsonObject)?.get("arch")?.jsonPrimitive?.content
                        val features = ruleObj["features"] as? JsonObject
                        if (features != null) return@all false
                        val matches = (osName == null || osName == "linux") &&
                            (osArch == null || osArch == "aarch64" || osArch == "arm64")
                        if (action == "allow") matches else !matches
                    }
                    if (allowed) {
                        when (val value = element["value"]) {
                            is JsonPrimitive -> tokens.add(value.content)
                            else -> value?.jsonArray?.forEach { item ->
                                (item as? JsonPrimitive)?.content?.let(tokens::add)
                            }
                        }
                    }
                }
                else -> Unit
            }
        }

        val resolved = mutableListOf<String>()
        var i = 0
        while (i < tokens.size) {
            val raw = tokens[i]
                .replace("\${natives_directory}", javaLibPath)
                .replace("\${launcher_name}", "${AppConfig.APP_NAME}-Android")
                .replace("\${launcher_version}", AppConfig.APP_VERSION)
                .replace("\${library_directory}", LauncherPaths.libraries.absolutePath)
                .replace("\${classpath_separator}", ":")
                .replace("\${version_name}", versionName)

            if (raw == "-cp" || raw == "-classpath") {
                i += 2
                continue
            }
            if (raw.startsWith("-Djava.library.path=") ||
                raw.equals("-XstartOnFirstThread", ignoreCase = true) ||
                raw.startsWith("-XX:HeapDumpPath=") ||
                raw == "\${classpath}"
            ) {
                i++
                continue
            }
            resolved.add(raw)
            i++
        }
        return resolved
    }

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
        glLibName: String,
        surfaceWidth: Int,
        surfaceHeight: Int,
        manifestJvmArgs: List<String>,
        userRawArgs: String,
        classPath: String,
        mainClass: String,
        gameArgs: List<String>,
    ): List<String> {
        val minRamMb = (allocatedRamMb / 2).coerceAtLeast(384)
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
            add("-Dorg.lwjgl.glfw.libname=libglfw.so")
            add("-Dorg.lwjgl.opengl.libname=$glLibName")
            add("-Dorg.lwjgl.openal.libname=libopenal.so")
            add("-Dorg.lwjgl.system.SharedLibraryExtractPath=${context.cacheDir.absolutePath}")
            add("-Dglfwstub.windowWidth=$surfaceWidth")
            add("-Dglfwstub.windowHeight=$surfaceHeight")
            add("-Dfml.earlyprogresswindow=false")
            add("-Dminecraft.launcher.brand=${AppConfig.APP_NAME}-Android")
            add("-Dminecraft.launcher.version=${AppConfig.APP_VERSION}")
            addAll(manifestJvmArgs)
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

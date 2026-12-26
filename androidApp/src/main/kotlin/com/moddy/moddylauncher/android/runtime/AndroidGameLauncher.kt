package com.moddy.moddylauncher.android.runtime

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import com.moddy.moddylauncher.android.controls.TouchControlsPreferences
import com.moddy.moddylauncher.android.game.ActiveGameSession
import com.moddy.moddylauncher.android.game.AndroidGameSessionProcess
import com.moddy.moddylauncher.android.game.AndroidNativeTempDirs
import com.moddy.moddylauncher.android.game.GameActivity
import com.moddy.moddylauncher.android.game.GameLaunchSpec
import com.moddy.moddylauncher.android.game.GameProcessIpc
import com.moddy.moddylauncher.android.game.GameSessionRegistry
import com.moddy.moddylauncher.android.game.MinecraftCrashReportHelper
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
 * 3. Resolves Vanilla, Fabric, Forge, NeoForge, and Quilt classpaths & `JNI_CreateJavaVM`-safe
 *    JVM options (filtering out incompatible desktop native JARs so Android's `libglfw.so` +
 *    `liblwjgl*.so` bind cleanly without invoking `bin/java`).
 * 4. Applies mobile-safe heap capping, GLES translation env vars (`LIBGL_ES=2`, `LIBGL_GL=21`),
 *    and starts [GameActivity] inside its isolated `android:process=":game"` with a bidirectional
 *    Binder [Messenger] for live console streaming, remote stop, and crash detection.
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
        val touchConfig = TouchControlsPreferences(context).load()
        val rendererProfile = touchConfig.rendererProfile
        val interpreterFallbackMode = touchConfig.interpreterFallbackMode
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
        val libJvmFile = AndroidRuntimeRegistry.resolveLibJvm(jreRoot)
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
        // Use canonical absolute path so LWJGL 3 opens the exact same RTLD_LOCAL soinfo handle as libglfw.so
        val effectiveGlLibPath = rendererLibFile?.absolutePath ?: rendererProfile.lwjglGlLibName
        val sdl3LibFile = AndroidRuntimeRegistry.resolveSdl3Lib(context)
        val hasJnaDispatch = File(androidRuntimeLibsDir, "libjnidispatch.so").exists() ||
            File(nativeLibDir, "libjnidispatch.so").exists()
        val nativeTempDirs = AndroidNativeTempDirs.ensureCreated(context.cacheDir)

        val jvmOptions = buildAndroidJniVmOptions(
            allocatedRamMb = allocatedRamMb,
            jreMajor = jreMajor,
            javaLibPath = javaLibPath,
            jnaBootLibPath = "${androidRuntimeLibsDir.absolutePath}:$nativeLibDir",
            hasJnaDispatch = hasJnaDispatch,
            nativeTempDirs = nativeTempDirs,
            profileDir = profileDir,
            glLibName = effectiveGlLibPath,
            sdl3LibPath = sdl3LibFile?.absolutePath,
            surfaceWidth = surfaceW,
            surfaceHeight = surfaceH,
            manifestJvmArgs = manifestJvmArgs,
            userRawArgs = instance.jvmArgs,
            classPath = classPath,
            mainClass = version.mainClass,
            interpreterFallbackMode = interpreterFallbackMode,
        )

        val envVars = buildMap {
            put("HOME", profileDir.absolutePath)
            put("TMPDIR", nativeTempDirs.tmpDir.absolutePath)
            put("JAVA_HOME", jreRoot.absolutePath)
            put("LD_LIBRARY_PATH", javaLibPath)
            put("MODDY_NATIVE_LIB_DIR", nativeLibDir)
            put("MODDY_RUNTIME_LIBS_DIR", androidRuntimeLibsDir.absolutePath)
            put("MODDY_ANDROID_GAME_DIR", profileDir.absolutePath)
            put("MODDY_RENDERER_PROFILE", rendererProfile.id)
            put("LIBGL_ES", "2")
            put("LIBGL_GL", "21")
            put("LIBGL_MIPMAP", "3")
            put("LIBGL_NORMALIZE", "1")
            put("LIBGL_NOINTOVLHACK", "1")
            put("LIBGL_NOERROR", "1")
            putAll(rendererProfile.defaultEnv)
        }

        // 6. Register live session + bidirectional cross-process Messenger and start isolated GameActivity (:game)
        val sessionId = UUID.randomUUID().toString()
        val launchStartedMs = System.currentTimeMillis()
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
            libJvmPath = libJvmFile?.absolutePath.orEmpty(),
            libJliPath = libJliFile?.absolutePath.orEmpty(),
            jreMajorVersion = jreMajor,
            classpath = classPath,
            jvmOptions = jvmOptions,
            jvmArgs = jvmOptions + version.mainClass + gameArgs,
            gameArgs = gameArgs,
            envVars = envVars,
            rendererProfile = rendererProfile,
            allocatedRamMb = allocatedRamMb,
            requestedWidth = surfaceW,
            requestedHeight = surfaceH,
        )

        // Persist launchSpec to cache file to avoid Binder TransactionTooLargeException on large modpacks
        val sessionsDir = File(context.cacheDir, "game_sessions").apply { mkdirs() }
        val specFile = File(sessionsDir, "$sessionId.json")
        specFile.writeText(json.encodeToString(launchSpec))

        var sessionRef: ActiveGameSession? = null
        var remoteControlMessenger: Messenger? = null
        val hsErrAlreadyReported = java.util.concurrent.atomic.AtomicBoolean(false)
        val mcCrashAlreadyReported = java.util.concurrent.atomic.AtomicBoolean(false)
        val process = AndroidGameSessionProcess(
            spec = launchSpec,
            onRequestStop = {
                val ctrl = remoteControlMessenger
                if (ctrl != null) {
                    runCatching { ctrl.send(Message.obtain(null, GameProcessIpc.MSG_STOP_GAME)) }
                } else {
                    sessionRef?.finishActivityCallback?.invoke()
                }
            },
        )
        val session = ActiveGameSession(
            spec = launchSpec,
            process = process,
            externalLogCallback = output,
        )
        sessionRef = session
        GameSessionRegistry.register(session)

        val mainProcessMessenger = Messenger(
            Handler(Looper.getMainLooper()) { msg ->
                when (msg.what) {
                    GameProcessIpc.MSG_LOG -> {
                        val line = msg.data?.getString(GameProcessIpc.KEY_LINE).orEmpty()
                        if (line.isNotEmpty()) {
                            if (line.contains("[HS-ERR]")) hsErrAlreadyReported.set(true)
                            if (line.contains("[MC-CRASH]")) mcCrashAlreadyReported.set(true)
                            session.log(line)
                        }
                    }

                    GameProcessIpc.MSG_ERROR -> {
                        val line = msg.data?.getString(GameProcessIpc.KEY_LINE).orEmpty()
                        if (line.isNotEmpty()) {
                            if (line.contains("[HS-ERR]")) hsErrAlreadyReported.set(true)
                            if (line.contains("[MC-CRASH]")) mcCrashAlreadyReported.set(true)
                            session.logError(line)
                        }
                    }

                    GameProcessIpc.MSG_EXITED -> {
                        val code = msg.arg1
                        if (code != 0 && hsErrAlreadyReported.compareAndSet(false, true)) {
                            emitLatestHsErrReport(profileDir, launchStartedMs) { errLine ->
                                session.logError(errLine)
                            }
                        }
                        if (mcCrashAlreadyReported.compareAndSet(false, true)) {
                            MinecraftCrashReportHelper.emitLatestCrashReport(
                                profileDir = profileDir,
                                launchStartedMs = launchStartedMs,
                                mcVersion = version.id,
                            ) { crashLine ->
                                session.logError(crashLine)
                            }
                        }
                        runCatching { specFile.delete() }
                        session.finish(code)
                    }

                    GameProcessIpc.MSG_ATTACH_CONTROL -> {
                        val reply = msg.replyTo
                        if (reply != null) {
                            remoteControlMessenger = reply
                            runCatching {
                                reply.binder.linkToDeath(
                                    IBinder.DeathRecipient {
                                        if (process.isAlive) {
                                            session.log("[GAME-PROCESS] Isolated :game process terminated.")
                                            if (hsErrAlreadyReported.compareAndSet(false, true)) {
                                                emitLatestHsErrReport(profileDir, launchStartedMs) { errLine ->
                                                    session.logError(errLine)
                                                }
                                            }
                                            if (mcCrashAlreadyReported.compareAndSet(false, true)) {
                                                MinecraftCrashReportHelper.emitLatestCrashReport(
                                                    profileDir = profileDir,
                                                    launchStartedMs = launchStartedMs,
                                                    mcVersion = version.id,
                                                ) { crashLine ->
                                                    session.logError(crashLine)
                                                }
                                            }
                                            runCatching { specFile.delete() }
                                            session.finish(-1)
                                        }
                                    },
                                    0,
                                )
                            }
                        }
                    }
                }
                true
            },
        )

        output("[ANDROID-LAUNCH] Instance: ${instance.instanceName} (MC ${version.id} • ${instance.clientFilter})")
        output("[ANDROID-LAUNCH] Renderer: ${rendererProfile.displayName} (${rendererLibFile?.name ?: rendererProfile.lwjglGlLibName}) | Heap: ${allocatedRamMb} MiB | Target: ${surfaceW}x${surfaceH}")
        if (AndroidRuntimeRegistry.requiresSdl3Backend(version.id) && sdl3LibFile == null) {
            output(
                "[BRIDGE-DIAGNOSTIC] Note: Minecraft ${version.id} switched from GLFW to SDL3 (libSDL3.so) in LWJGL 3.4.3. " +
                    "Only libglfw.so (for MC <= 26.2) is bundled right now; window creation on ${version.id} will fail unless an Android arm64-v8a libSDL3.so is installed.",
            )
        }
        output("[ANDROID-LAUNCH] Opening isolated Android GameActivity (:game process)...")

        val intent = Intent(context, GameActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(GameActivity.EXTRA_SESSION_ID, sessionId)
            putExtra(GameActivity.EXTRA_LAUNCH_SPEC_PATH, specFile.absolutePath)
            putExtra(GameActivity.EXTRA_SESSION_MESSENGER, mainProcessMessenger)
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

    /**
     * Produces single-token `JavaVMOption` strings directly accepted by HotSpot's
     * `JNI_CreateJavaVM` (no `java` launcher CLI / `libjli.so` argument translation needed).
     *
     * Includes Android AArch64 stability flags to prevent OpenJDK 21/25 `assembler_aarch64.hpp`
     * immediate-field overflows caused by CompressedOops/CompressedClassPointers, SegmentedCodeCache
     * branch distances, or C2/SVE macro-assembler stubs in Android's fragmented virtual address space.
     */
    private fun buildAndroidJniVmOptions(
        allocatedRamMb: Int,
        jreMajor: Int,
        javaLibPath: String,
        jnaBootLibPath: String,
        hasJnaDispatch: Boolean,
        nativeTempDirs: AndroidNativeTempDirs,
        profileDir: File,
        glLibName: String,
        sdl3LibPath: String?,
        surfaceWidth: Int,
        surfaceHeight: Int,
        manifestJvmArgs: List<String>,
        userRawArgs: String,
        classPath: String,
        mainClass: String,
        interpreterFallbackMode: Boolean,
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
        val userHasJitOverride = sanitizedUserFlags.any { flag ->
            flag == "-Xint" ||
                flag == "-XX:-TieredCompilation" ||
                flag.startsWith("-XX:TieredStopAtLevel")
        }

        val rawCombined = buildList {
            add("-Xms${minRamMb}M")
            add("-Xmx${allocatedRamMb}M")
            add("-XX:+UnlockDiagnosticVMOptions")
            // Prevent AArch64 narrow-oop / narrow-klass shift & base immediate overflows on Android VA layout
            add("-XX:-UseCompressedOops")
            add("-XX:-UseCompressedClassPointers")
            // Keep all JIT code & stubs within AArch64's +/-128 MiB direct branch range
            add("-XX:-SegmentedCodeCache")
            add("-XX:ReservedCodeCacheSize=64m")
            // Disable C2/SVE AArch64 macro-assembler stubs (use fast C1 by default; -Xint only as diagnostic toggle)
            if (interpreterFallbackMode) {
                add("-Xint")
            } else if (!userHasJitOverride) {
                add("-XX:TieredStopAtLevel=1")
            }
            if (jreMajor >= 21) {
                add("-XX:UseSVE=0")
                add("--enable-native-access=ALL-UNNAMED")
            }
            add("-XX:+UseG1GC")
            add("-XX:MaxGCPauseMillis=50")
            add("-XX:ErrorFile=${profileDir.absolutePath}/hs_err_pid%p.log")
            add("-Djava.awt.headless=true")
            add("-Djava.io.tmpdir=${nativeTempDirs.tmpDir.absolutePath}")
            add("-Djna.tmpdir=${nativeTempDirs.jnaTmpDir.absolutePath}")
            add("-Djna.library.path=$javaLibPath")
            add("-Djna.boot.library.path=$jnaBootLibPath")
            add("-Djna.nosys=false")
            if (hasJnaDispatch) {
                // Prevent JNA from extracting desktop glibc linux-aarch64/libjnidispatch.so out of the JAR
                add("-Djna.nounpack=true")
            }
            add("-Dio.netty.native.workdir=${nativeTempDirs.nettyWorkDir.absolutePath}")
            add("-Duser.home=${profileDir.absolutePath}")
            add("-Djava.library.path=$javaLibPath")
            add("-Dorg.lwjgl.librarypath=$javaLibPath")
            add("-Dorg.lwjgl.glfw.libname=libglfw.so")
            add("-Dorg.lwjgl.opengl.libname=$glLibName")
            add("-Dorg.lwjgl.openal.libname=libopenal.so")
            if (!sdl3LibPath.isNullOrBlank()) {
                add("-Dorg.lwjgl.sdl.libname=$sdl3LibPath")
            }
            add("-Dorg.lwjgl.system.SharedLibraryExtractPath=${nativeTempDirs.lwjglExtractDir.absolutePath}")
            add("-Dglfwstub.windowWidth=$surfaceWidth")
            add("-Dglfwstub.windowHeight=$surfaceHeight")
            add("-Dfml.earlyprogresswindow=false")
            add("-Dminecraft.launcher.brand=${AppConfig.APP_NAME}-Android")
            add("-Dminecraft.launcher.version=${AppConfig.APP_VERSION}")
            add("-Dsun.java.command=$mainClass")
            addAll(manifestJvmArgs)
            addAll(sanitizedUserFlags)
        }

        return normalizeForJniCreateJavaVm(rawCombined, classPath)
    }

    private fun emitLatestHsErrReport(
        profileDir: File,
        launchStartedMs: Long,
        emit: (String) -> Unit,
    ) {
        val latest = profileDir.listFiles()
            ?.filter { f ->
                f.isFile &&
                    f.name.startsWith("hs_err_pid") &&
                    f.name.endsWith(".log") &&
                    f.lastModified() >= launchStartedMs - 2_000L
            }
            ?.maxByOrNull { it.lastModified() }
            ?: return

        runCatching {
            emit("[HS-ERR] === HotSpot crash report: ${latest.absolutePath} ===")
            var inHeader = true
            var headerLines = 0
            var inThreadSection = false
            var threadLines = 0
            latest.bufferedReader().useLines { lines ->
                for (rawLine in lines) {
                    val line = rawLine.trimEnd()
                    if (inHeader) {
                        if (line.startsWith("#")) {
                            if (headerLines < 25) {
                                emit("[HS-ERR] $line")
                                headerLines++
                            }
                            continue
                        } else if (headerLines > 0) {
                            inHeader = false
                        }
                    }
                    if (!inThreadSection && line.contains("T H R E A D")) {
                        inThreadSection = true
                        emit("[HS-ERR] $line")
                        threadLines++
                        continue
                    }
                    if (inThreadSection) {
                        if (line.contains("P R O C E S S") ||
                            line.startsWith("Register to memory mapping:") ||
                            threadLines >= 110
                        ) {
                            inThreadSection = false
                            continue
                        }
                        emit("[HS-ERR] $line")
                        threadLines++
                    } else if (line.startsWith("jvm_args:")) {
                        emit("[HS-ERR] $line")
                    }
                }
            }
            emit("[HS-ERR] === End of HotSpot crash summary ===")
        }
    }

    private fun normalizeForJniCreateJavaVm(
        rawTokens: List<String>,
        classPath: String,
    ): List<String> {
        val out = mutableListOf<String>()
        var hasClasspath = false
        var i = 0
        while (i < rawTokens.size) {
            val token = rawTokens[i]
            val next = rawTokens.getOrNull(i + 1)
            when (token) {
                "-cp", "-classpath" -> {
                    if (next != null) {
                        out.add("-Djava.class.path=$next")
                        hasClasspath = true
                        i += 2
                        continue
                    }
                }
                "-p", "--module-path" -> {
                    if (next != null) {
                        out.add("--module-path=$next")
                        i += 2
                        continue
                    }
                }
                "--add-opens",
                "--add-exports",
                "--add-modules",
                "--add-reads",
                "--patch-module",
                "--limit-modules",
                "--upgrade-module-path",
                "--enable-native-access",
                -> {
                    if (next != null) {
                        out.add("$token=$next")
                        i += 2
                        continue
                    }
                }
            }
            if (token.startsWith("-Djava.class.path=")) {
                hasClasspath = true
            }
            out.add(token)
            i++
        }
        if (!hasClasspath && classPath.isNotBlank()) {
            out.add("-Djava.class.path=$classPath")
        }
        return out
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

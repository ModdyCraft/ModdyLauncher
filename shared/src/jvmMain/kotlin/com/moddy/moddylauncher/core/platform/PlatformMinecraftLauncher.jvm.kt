package com.moddy.moddylauncher.core.platform

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.process.SandboxLaunchWrapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.concurrent.thread

actual suspend fun launchPlatformMinecraft(
    spec: PlatformLaunchSpec,
    output: (String) -> Unit,
): Process {
    val javaCommand = buildList {
        add(spec.jreExecutableOrLib.absolutePath)
        addAll(spec.jvmArgs)
        add("-cp")
        add(spec.classpath)
        add(spec.mainClass)
        addAll(spec.gameArgs)
        if (spec.fullWindow && !spec.gameArgs.contains("--fullscreen")) {
            add("--fullscreen")
        }
    }

    val sandboxSpec = SandboxLaunchWrapper.wrapCommand(
        javaCommand = javaCommand,
        profileDir = spec.profileDir,
        jreRoot = spec.jreRootDir,
        metaDir = LauncherPaths.meta,
        config = spec.sandboxConfig,
    )
    sandboxSpec.logs.forEach(output)

    output("[LAUNCHING] Java: ${spec.jreExecutableOrLib.absolutePath}")
    output("[LAUNCHING] MainClass: ${spec.mainClass}")
    output("[LAUNCHING] GameDir: ${spec.profileDir.absolutePath}")
    output("[LAUNCHING] Starting Minecraft ${spec.versionId}${if (spec.sandboxConfig.enabled) " [SANDBOX]" else ""}...")

    val process = withContext(Dispatchers.IO) {
        val pb = ProcessBuilder(sandboxSpec.command)
            .directory(spec.profileDir)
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

actual suspend fun ensurePlatformJavaRuntime(
    majorVersion: String,
    output: (String) -> Unit,
): File? = null

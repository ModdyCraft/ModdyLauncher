package com.moddy.moddylauncher.core.platform

import java.io.File

/**
 * Platform-specific Minecraft launch specification passed from [MinecraftLauncherImpl]
 * to the platform runtime (Desktop `ProcessBuilder` or Android JNI `:game` process).
 */
data class PlatformLaunchSpec(
    val instanceId: Int,
    val instanceName: String,
    val versionId: String,
    val mainClass: String,
    val jreExecutableOrLib: File,
    val jreRootDir: File,
    val profileDir: File,
    val nativesDir: File,
    val classpath: String,
    val jvmArgs: List<String>,
    val gameArgs: List<String>,
    val fullWindow: Boolean,
    val sandboxConfig: com.moddy.moddylauncher.core.process.SandboxLaunchConfig,
)

/**
 * Launches Minecraft using the platform-native execution model:
 * - Desktop (JVM): spawns a child JVM process via `ProcessBuilder` (+ optional sandbox wrapper).
 * - Android: launches `GameActivity` (`android:process=":game"`) which embeds OpenJDK ARM64 via JNI_CreateJavaVM.
 */
expect suspend fun launchPlatformMinecraft(
    spec: PlatformLaunchSpec,
    output: (String) -> Unit,
): Process

/**
 * Ensures the required Java major runtime (8, 17, 21, 25) is installed for the current platform.
 * Returns null on platforms that use the default Adoptium flow in [AdoptiumRepositoryImpl].
 */
expect suspend fun ensurePlatformJavaRuntime(
    majorVersion: String,
    output: (String) -> Unit,
): File?

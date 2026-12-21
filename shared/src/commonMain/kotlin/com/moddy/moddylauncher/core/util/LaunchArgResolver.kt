package com.moddy.moddylauncher.core.util

import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.model.UserData
import com.moddy.moddylauncher.domain.version.DefaultUserJvm
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

object LaunchArgResolver {

    fun currentJvmArchToken(): String {
        val raw = System.getProperty("os.arch").orEmpty().lowercase()
        return when {
            raw in setOf("x86", "i386", "i686") -> "x86"
            raw in setOf("aarch64", "arm64") -> "arm64"
            else -> "x64"
        }
    }

    fun isArgAllowed(arg: DefaultUserJvm): Boolean {
        val rules = arg.rules ?: return true
        val currentOs = LauncherPaths.currentMojangOs()
        var allowed = false

        for ((action, os) in rules) {
            if (os == null) {
                allowed = action == "allow"
                continue
            }
            if (os.name != currentOs) continue

            if (currentOs == "windows" && os.versionRange != null) {
                val currentVersion = LauncherPaths.osVersion
                val minVersion = os.versionRange.min
                val maxVersion = os.versionRange.max

                if (minVersion != null && compareVersions(currentVersion, minVersion) < 0) continue
                if (maxVersion != null && compareVersions(currentVersion, maxVersion) > 0) continue
            }

            allowed = action == "allow"
        }

        return allowed
    }

    /**
     * Evaluates Mojang/Forge/NeoForge argument rules including `os.name`, `os.arch`,
     * `os.version` regex, and `features` flags (such as `has_custom_resolution`,
     * `is_demo_user`, `has_quick_plays_support`).
     */
    fun isArgAllowed(
        element: JsonObject,
        features: Map<String, Boolean> = emptyMap(),
        currentOs: String = LauncherPaths.currentMojangOs(),
        currentArch: String = currentJvmArchToken(),
        currentOsVersion: String = LauncherPaths.osVersion,
    ): Boolean {
        val rules = element["rules"]?.jsonArray ?: return true
        if (rules.isEmpty()) return true
        var allowed = false

        for (rule in rules) {
            val ruleObject = rule.jsonObject
            val action = ruleObject["action"]?.jsonPrimitive?.content ?: continue

            val osObj = ruleObject["os"]?.jsonObject
            val osMatches = if (osObj == null) {
                true
            } else {
                val ruleOsName = osObj["name"]?.jsonPrimitive?.content
                val ruleArch = osObj["arch"]?.jsonPrimitive?.content
                val ruleVersionRegex = osObj["version"]?.jsonPrimitive?.content

                val nameOk = ruleOsName == null || ruleOsName.equals(currentOs, ignoreCase = true)
                val archOk = ruleArch == null || matchesArch(ruleArch, currentArch)
                val versionOk = ruleVersionRegex == null || runCatching {
                    Regex(ruleVersionRegex).containsMatchIn(currentOsVersion)
                }.getOrDefault(true)

                nameOk && archOk && versionOk
            }

            val featuresObj = ruleObject["features"]?.jsonObject
            val featuresMatch = if (featuresObj == null) {
                true
            } else {
                featuresObj.entries.all { (key, expectedEl) ->
                    val expected = expectedEl.jsonPrimitive.booleanOrNull ?: false
                    (features[key] ?: false) == expected
                }
            }

            if (osMatches && featuresMatch) {
                allowed = action == "allow"
            }
        }

        return allowed
    }

    private fun matchesArch(ruleArch: String, currentArch: String): Boolean {
        val normRule = ruleArch.lowercase()
        val normCur = currentArch.lowercase()
        if (normRule == normCur) return true
        if (normRule in setOf("amd64", "x86_64", "x64") && normCur in setOf("amd64", "x86_64", "x64")) return true
        if (normRule in setOf("arm64", "aarch64") && normCur in setOf("arm64", "aarch64")) return true
        return false
    }

    fun compareVersions(current: String, target: String): Int {
        val currentParts = current.split(".").map { it.toIntOrNull() ?: 0 }
        val targetParts = target.split(".").map { it.toIntOrNull() ?: 0 }
        val maxSize = maxOf(currentParts.size, targetParts.size)

        for (i in 0 until maxSize) {
            val currentPart = currentParts.getOrElse(i) { 0 }
            val targetPart = targetParts.getOrElse(i) { 0 }
            if (currentPart < targetPart) return -1
            if (currentPart > targetPart) return 1
        }
        return 0
    }

    fun resolveGameArgument(
        argument: String,
        versionId: String,
        assetIndex: String,
        versionType: String,
        directory: String,
        width: String,
        height: String,
        userData: UserData,
        accessToken: String = "0",
        userType: String = "legacy",
        xuid: String = "0",
    ): String {
        val variables = mapOf(
            "\${auth_player_name}" to userData.username,
            "\${version_name}" to versionId,
            "\${game_directory}" to directory,
            "\${assets_root}" to LauncherPaths.assets.absolutePath,
            "\${game_assets}" to LauncherPaths.assets.absolutePath,
            "\${assets_index_name}" to assetIndex,
            "\${auth_uuid}" to userData.uuid,
            "\${auth_access_token}" to accessToken,
            "\${auth_session}" to accessToken,
            "\${clientid}" to versionId,
            "\${auth_xuid}" to xuid,
            "\${user_type}" to userType,
            "\${user_properties}" to "{}",
            "\${version_type}" to versionType,
            "\${resolution_width}" to width,
            "\${resolution_height}" to height,
        )

        var result = argument
        for ((key, value) in variables) {
            if (result.contains(key)) {
                result = result.replace(key, value)
            }
        }
        return result
    }

    fun resolveJvmArgument(
        argument: String,
        launcherName: String = AppConfig.APP_NAME,
        launcherVersion: String = AppConfig.APP_VERSION,
        versionId: String = "",
        gameDirectory: String = "",
        classpath: String = "",
    ): String {
        val variables = mapOf(
            "\${natives_directory}" to LauncherPaths.nativeDirectory.absolutePath,
            "\${library_directory}" to LauncherPaths.libraries.absolutePath,
            "\${classpath_separator}" to File.pathSeparator,
            "\${launcher_name}" to launcherName,
            "\${launcher_version}" to launcherVersion,
            "\${version_name}" to versionId,
            "\${game_directory}" to gameDirectory,
            "\${classpath}" to classpath,
        )

        var result = argument
        for ((key, value) in variables) {
            if (result.contains(key)) {
                result = result.replace(key, value)
            }
        }
        return result
    }
}

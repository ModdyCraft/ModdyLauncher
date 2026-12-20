package com.moddy.moddylauncher.core.util

import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.model.UserData
import com.moddy.moddylauncher.domain.version.DefaultUserJvm
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object LaunchArgResolver {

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

    fun isArgAllowed(element: JsonObject): Boolean {
        val rules = element["rules"]?.jsonArray ?: return true
        val currentOs = LauncherPaths.currentMojangOs()
        var allowed = false

        for (rule in rules) {
            val ruleObject = rule.jsonObject
            val action = ruleObject["action"]?.jsonPrimitive?.content ?: continue
            val os = ruleObject["os"]?.jsonObject

            if (os == null) {
                allowed = action == "allow"
                continue
            }

            val ruleOs = os["name"]?.jsonPrimitive?.content
            if (ruleOs == currentOs) {
                allowed = action == "allow"
            }
        }

        return allowed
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
    ): String {
        val variables = mapOf(
            "\${natives_directory}" to LauncherPaths.nativeDirectory.absolutePath,
            "\${library_directory}" to LauncherPaths.libraries.absolutePath,
            "\${classpath_separator}" to java.io.File.pathSeparator,
            "\${launcher_name}" to launcherName,
            "\${launcher_version}" to launcherVersion,
            "\${version_name}" to versionId,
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

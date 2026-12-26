package com.moddy.moddylauncher.core.config

object AppConfig {
    const val APP_NAME = "ModdyLauncher"

    /** Single source of truth generated from `gradle.properties` (`appVersion`). */
    val APP_VERSION: String = AppConfig::class.java.classLoader
        ?.getResourceAsStream("moddy-version.txt")
        ?.bufferedReader(Charsets.UTF_8)
        ?.use { it.readText().trim() }
        ?.takeIf { it.isNotBlank() }
        ?: "0.0.0-dev"

    const val GITHUB_OWNER = "ModdyCraft"
    const val GITHUB_REPO = "ModdyLauncher"
    const val WEBSITE_URL = "https://moddycraft.github.io/ModdyLauncher-Web/"
    const val DISCORD_APP_ID = "1586299203292762215"
    const val MAX_USERNAME_LENGTH = 16

    /**
     * Build-time injected CurseForge API key (read from `CURSEFORGE_API_KEY` env var,
     * Gradle property, or untracked `local.properties` at compile time).
     * Remains empty on local/fork builds without a key, falling back to Settings.
     */
    val BUILT_IN_CURSEFORGE_API_KEY: String = AppConfig::class.java.classLoader
        ?.getResourceAsStream("moddy-curseforge-key.txt")
        ?.bufferedReader(Charsets.UTF_8)
        ?.use { it.readText().trim() }
        .orEmpty()

    val HAS_BUILT_IN_CURSEFORGE_KEY: Boolean
        get() = BUILT_IN_CURSEFORGE_API_KEY.isNotBlank()

    /**
     * Public OAuth2 client ID for Microsoft Device Code flow (can be overridden in Settings
     * or via the MODDY_MS_CLIENT_ID environment variable with your own Azure App Registration).
     */
    const val DEFAULT_MICROSOFT_CLIENT_ID = "c36a9fb6-4f2a-41ff-90bd-ae7cc92031eb"

    fun buildDefaultJvmArgs(ramGb: Int): String {
        val maxGb = ramGb.coerceIn(1, 32)
        val minGb = (maxGb / 2).coerceAtLeast(1)
        return "-Xms${minGb}G -Xmx${maxGb}G -XX:+AlwaysPreTouch -XX:+UseStringDeduplication"
    }

    val DEFAULT_JVM_ARGS: String = buildDefaultJvmArgs(4)
}

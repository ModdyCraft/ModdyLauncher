package com.moddy.moddylauncher.core.discord

import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.domain.model.ClientType

data class DiscordLoaderAsset(
    val assetKey: String,
    val displayName: String,
)

data class DiscordButton(
    val label: String,
    val url: String,
)

data class DiscordActivity(
    val details: String,
    val state: String,
    val largeImageKey: String = DiscordPresenceFormatter.LARGE_IMAGE_KEY,
    val largeImageText: String = DiscordPresenceFormatter.LARGE_IMAGE_TEXT,
    val smallImageKey: String? = null,
    val smallImageText: String? = null,
    val startTimestampSeconds: Long? = null,
    val buttons: List<DiscordButton> = listOf(DiscordPresenceFormatter.DEFAULT_BUTTON),
)

/**
 * Formats ModdyLauncher presence states and maps mod loaders to Discord Rich Presence art asset keys.
 */
object DiscordPresenceFormatter {
    const val LARGE_IMAGE_KEY = "default"
    const val LARGE_IMAGE_TEXT = AppConfig.APP_NAME
    const val DEFAULT_IN_LAUNCHER_DETAILS = "In the launcher"
    const val DEFAULT_PLAYING_TEMPLATE = $$"Playing %1$s"
    private const val MAX_DISCORD_FIELD_LENGTH = 128

    val DEFAULT_BUTTON = DiscordButton(
        label = AppConfig.APP_NAME,
        url = AppConfig.WEBSITE_URL,
    )

    /**
     * Maps a mod loader identifier (case-insensitive, ignoring underscores/hyphens/spaces)
     * to its Discord Developer Portal art asset key and hover label.
     * Returns `null` when unknown so the small image is omitted cleanly.
     */
    fun resolveModLoaderAsset(rawLoader: String?): DiscordLoaderAsset? {
        val normalized = rawLoader
            ?.trim()
            ?.lowercase()
            ?.replace("_", "")
            ?.replace("-", "")
            ?.replace(" ", "")
            .orEmpty()

        return when (normalized) {
            "vanilla" -> DiscordLoaderAsset(assetKey = "vanilla", displayName = "Vanilla")
            "fabric" -> DiscordLoaderAsset(assetKey = "fabric", displayName = "Fabric")
            "forge" -> DiscordLoaderAsset(assetKey = "forge", displayName = "Forge")
            "neoforge" -> DiscordLoaderAsset(assetKey = "neoforge", displayName = "NeoForge")
            "quilt" -> DiscordLoaderAsset(assetKey = "quilt", displayName = "Quilt")
            else -> null
        }
    }

    /**
     * Resolves the human-readable mod loader name shown inside `Minecraft <Version> (<ModLoader>)`.
     */
    fun resolveModLoaderLabel(rawLoader: String?): String {
        val trimmed = rawLoader?.trim().orEmpty()
        if (trimmed.isBlank()) return ""
        resolveModLoaderAsset(trimmed)?.let { return it.displayName }
        ClientType.entries.find { it.name.equals(trimmed, ignoreCase = true) }?.let { return it.displayName }
        return trimmed
    }

    fun inLauncher(
        startTimestampSeconds: Long,
        inLauncherDetails: String = DEFAULT_IN_LAUNCHER_DETAILS,
    ): DiscordActivity {
        val details = clampDiscordField(inLauncherDetails.ifBlank { DEFAULT_IN_LAUNCHER_DETAILS })
        return DiscordActivity(
            details = details,
            state = AppConfig.APP_NAME,
            largeImageKey = LARGE_IMAGE_KEY,
            largeImageText = LARGE_IMAGE_TEXT,
            smallImageKey = null,
            smallImageText = null,
            startTimestampSeconds = startTimestampSeconds,
            buttons = listOf(DEFAULT_BUTTON),
        )
    }

    fun playingInstance(
        instanceName: String,
        minecraftVersion: String,
        modLoader: String,
        startTimestampSeconds: Long,
        playingTemplate: String = DEFAULT_PLAYING_TEMPLATE,
    ): DiscordActivity {
        val cleanName = instanceName.trim().ifBlank { "Minecraft" }
        val detailsRaw = when {
            playingTemplate.contains($$"%1$s") -> playingTemplate.replace($$"%1$s", cleanName)
            playingTemplate.contains("%s") -> playingTemplate.replaceFirst("%s", cleanName)
            playingTemplate.isNotBlank() -> "$playingTemplate $cleanName"
            else -> "Playing $cleanName"
        }

        val cleanVersion = minecraftVersion.trim().ifBlank { "Unknown" }
        val loaderLabel = resolveModLoaderLabel(modLoader)
        val stateRaw = if (loaderLabel.isNotBlank()) {
            "Minecraft $cleanVersion ($loaderLabel)"
        } else {
            "Minecraft $cleanVersion"
        }

        val loaderAsset = resolveModLoaderAsset(modLoader)
        return DiscordActivity(
            details = clampDiscordField(detailsRaw),
            state = clampDiscordField(stateRaw),
            largeImageKey = LARGE_IMAGE_KEY,
            largeImageText = LARGE_IMAGE_TEXT,
            smallImageKey = loaderAsset?.assetKey,
            smallImageText = loaderAsset?.displayName,
            startTimestampSeconds = startTimestampSeconds,
            buttons = listOf(DEFAULT_BUTTON),
        )
    }

    internal fun clampDiscordField(raw: String): String {
        val trimmed = raw.trim()
        return when {
            trimmed.length > MAX_DISCORD_FIELD_LENGTH ->
                trimmed.take(MAX_DISCORD_FIELD_LENGTH - 3) + "..."
            trimmed.length == 1 -> "$trimmed "
            else -> trimmed
        }
    }
}

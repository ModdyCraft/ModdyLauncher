package com.moddy.moddylauncher.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class VersionType(val id: String, val displayName: String) {
    Release("release", "Release"),
    Snapshot("snapshot", "Snapshot"),
    OldBeta("old_beta", "Old Beta"),
    OldAlpha("old_alpha", "Old Alpha"),
    ;

    companion object {
        fun fromName(name: String): VersionType =
            entries.find {
                it.id.equals(name, ignoreCase = true) ||
                    it.name.equals(name, ignoreCase = true)
            } ?: Release

        fun availableFor(enableSnapshots: Boolean, enableOldVersions: Boolean): List<VersionType> = buildList {
            add(Release)
            if (enableSnapshots) add(Snapshot)
            if (enableOldVersions) {
                add(OldBeta)
                add(OldAlpha)
            }
        }
    }
}

enum class ClientType(val id: String, val displayName: String) {
    Vanilla("vanilla", "Vanilla"),
    Forge("forge", "Forge"),
    NeoForge("neo_forge", "NeoForge"),
    Optifine("optifine", "OptiFine"),
    Fabric("fabric", "Fabric"),
    Quilt("quilt", "Quilt"),
    ;

    companion object {
        fun fromName(name: String): ClientType =
            entries.find {
                it.id.equals(name, ignoreCase = true) ||
                    it.name.equals(name, ignoreCase = true)
            } ?: Vanilla
    }
}

@Serializable
enum class MemoryRam(val flagValue: String) {
    @SerialName("2G")
    G2("2G"),

    @SerialName("4G")
    G4("4G"),
}

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

@Serializable
enum class CornerRadiusPreset(
    val buttonDp: Float,
    val panelDp: Float,
    val inputDp: Float,
    val badgeDp: Float,
) {
    SHARP(buttonDp = 3f, panelDp = 4f, inputDp = 3f, badgeDp = 2f),
    BALANCED(buttonDp = 6f, panelDp = 10f, inputDp = 6f, badgeDp = 5f),
    ROUNDED(buttonDp = 12f, panelDp = 16f, inputDp = 10f, badgeDp = 9f),
}

@Serializable
enum class BorderIntensity(val widthDp: Float) {
    SUBTLE(1f),
    HIGH_CONTRAST(1.5f),
    BORDERLESS(0f),
}

@Serializable
enum class UiScalePreset(val scale: Float) {
    SMALL(0.92f),
    NORMAL(1.0f),
    LARGE(1.10f),
}

@Serializable
enum class SidebarStyle(val widthDp: Float, val iconsOnly: Boolean) {
    STANDARD(232f, false),
    COMPACT(192f, false),
    SLIM_ICONS(72f, true),
}

enum class InstanceIcon(val key: String, val label: String) {
    DEFAULT("default", "Moddy"),
    SURVIVAL("survival", "Survival"),
    NETHER("nether", "Nether"),
    END("end", "The End"),
    REDSTONE("redstone", "Redstone"),
    HARDCORE("hardcore", "Hardcore"),
    MODDED("modded", "Modded"),
    CREEPER("creeper", "Creeper"),
    DIAMOND("diamond", "Diamond"),
    EMERALD("emerald", "Emerald"),
    ENCHANTED("enchanted", "Enchanted"),
    OCEAN("ocean", "Ocean"),
    CHERRY("cherry", "Cherry"),
    SNOW("snow", "Snow"),
    AMETHYST("amethyst", "Amethyst"),
    SCULK("sculk", "Sculk"),
    ;

    companion object {
        fun fromKey(key: String?): InstanceIcon =
            entries.find { it.key.equals(key, ignoreCase = true) } ?: DEFAULT
    }
}

package com.moddy.moddylauncher.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class VersionType(val displayName: String) {
    release("Release"),
    snapshot("Snapshot"),
    old_beta("Old Beta"),
    old_alpha("Old Alpha"),
    ;

    companion object {
        fun fromName(name: String): VersionType =
            entries.find { it.name.equals(name, ignoreCase = true) } ?: release

        fun availableFor(enableSnapshots: Boolean, enableOldVersions: Boolean): List<VersionType> = buildList {
            add(release)
            if (enableSnapshots) add(snapshot)
            if (enableOldVersions) {
                add(old_beta)
                add(old_alpha)
            }
        }
    }
}

enum class ClientType(val displayName: String) {
    vanilla("Vanilla"),
    forge("Forge"),
    neo_forge("NeoForge"),
    optifine("OptiFine"),
    fabric("Fabric"),
    quilt("Quilt"),
    ;

    companion object {
        fun fromName(name: String): ClientType =
            entries.find { it.name.equals(name, ignoreCase = true) } ?: vanilla
    }
}

@Serializable
enum class MemoryRam(val gb: Int, val flagValue: String) {
    @SerialName("1G")
    G1(1, "1G"),

    @SerialName("2G")
    G2(2, "2G"),

    @SerialName("4G")
    G4(4, "4G"),

    @SerialName("6G")
    G6(6, "6G"),

    @SerialName("8G")
    G8(8, "8G"),

    @SerialName("12G")
    G12(12, "12G"),
}

@Serializable
enum class AppTheme(val displayName: String, val subtitle: String, val isOfficial: Boolean = false) {
    MODERN("Modern", "Matte obsidian & Epic-inspired clarity", isOfficial = true),
    OLD("Old", "Classic Left 4 Dead tactical dark HUD", isOfficial = true),
    L4D_CLASSIC("L4D Classic", "Legacy amber & nocturnal fog"),
    MODRINTH_NOCTURNE("Modrinth Nocturne", "Emerald & deep graphite"),
    BLOOD_HARVEST("Blood Harvest", "Crimson & dark steel"),
    DARK_CARNIVAL("Dark Carnival", "Toxic green & subtle neon"),
    DEAD_CENTER("Dead Center", "Cold steel & blue mist"),
}

enum class InstanceIcon(val key: String, val label: String) {
    DEFAULT("default", "Moddy"),
    SURVIVAL("survival", "Survival"),
    NETHER("nether", "Nether"),
    END("end", "The End"),
    REDSTONE("redstone", "Redstone"),
    HARDCORE("hardcore", "Hardcore"),
    MODDED("modded", "Modded"),
    ;

    companion object {
        fun fromKey(key: String?): InstanceIcon =
            entries.find { it.key.equals(key, ignoreCase = true) } ?: DEFAULT
    }
}

package com.moddy.moddylauncher.domain.model

import kotlinx.serialization.SerialName

enum class VersionType(val displayName: String) {
    release("Release"),
    snapshot("Snapshot"),
    old_beta("Old Beta"),
    ;

    companion object {
        fun fromName(name: String): VersionType =
            entries.find { it.name.equals(name, ignoreCase = true) } ?: release
    }
}

enum class ClientType(val displayName: String) {
    vanilla("Vanilla"),
    forge("Forge"),
    neo_forge("NeoForge"),
    optifine("OptiFine"),
    fabric("Fabric"),
    ;

    companion object {
        fun fromName(name: String): ClientType =
            entries.find { it.name.equals(name, ignoreCase = true) } ?: vanilla
    }
}

enum class MemoryRam(val flagValue: String) {
    @SerialName("1G")
    G1("1G"),

    @SerialName("2G")
    G2("2G"),

    @SerialName("4G")
    G4("4G"),

    @SerialName("6G")
    G6("6G"),

    @SerialName("8G")
    G8("8G"),
}

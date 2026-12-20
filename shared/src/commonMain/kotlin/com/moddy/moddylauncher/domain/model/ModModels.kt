package com.moddy.moddylauncher.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class ModPlatform(val displayName: String) {
    MODRINTH("Modrinth"),
    CURSEFORGE("CurseForge"),
}

data class ModLoaderVersion(
    val loader: ClientType,
    val version: String,
    val stable: Boolean = true,
)

data class ModSearchItem(
    val id: String,
    val slug: String,
    val title: String,
    val description: String,
    val author: String,
    val downloads: Long,
    val platform: ModPlatform,
    val categories: List<String> = emptyList(),
)

data class ModFileDownload(
    val fileName: String,
    val downloadUrl: String,
    val versionNumber: String,
    val sizeBytes: Long = 0L,
)

data class InstalledModFile(
    val fileName: String,
    val displayName: String,
    val sizeBytes: Long,
    val enabled: Boolean,
)

/**
 * Subset of a modloader profile JSON (Fabric Meta / Forge / NeoForge version.json).
 */
@Serializable
data class ModLoaderProfile(
    val id: String = "",
    val inheritsFrom: String = "",
    val mainClass: String = "",
    val minecraftArguments: String? = null,
    val arguments: com.moddy.moddylauncher.domain.version.Arguments? = null,
    val libraries: List<ModLoaderLibrary> = emptyList(),
)

@Serializable
data class ModLoaderLibrary(
    val name: String,
    val url: String? = null,
    val downloads: com.moddy.moddylauncher.domain.version.DownloadsX? = null,
    val rules: List<com.moddy.moddylauncher.domain.version.RuleX>? = null,
)

// ==============================
// Fabric Meta DTOs
// ==============================

@Serializable
data class FabricLoaderEntry(
    val loader: FabricLoaderInfo,
)

@Serializable
data class FabricLoaderInfo(
    val version: String,
    val stable: Boolean = true,
)

// ==============================
// NeoForge Maven API DTO
// ==============================

@Serializable
data class NeoForgeVersionsResponse(
    val versions: List<String> = emptyList(),
)

// ==============================
// Modrinth API v2 DTOs
// ==============================

@Serializable
data class ModrinthSearchResponse(
    val hits: List<ModrinthHit> = emptyList(),
)

@Serializable
data class ModrinthHit(
    @SerialName("project_id")
    val projectId: String,
    val slug: String = "",
    val title: String,
    val description: String = "",
    val author: String = "",
    val downloads: Long = 0L,
    val categories: List<String> = emptyList(),
)

@Serializable
data class ModrinthVersion(
    val id: String,
    @SerialName("version_number")
    val versionNumber: String = "",
    val files: List<ModrinthVersionFile> = emptyList(),
)

@Serializable
data class ModrinthVersionFile(
    val url: String,
    val filename: String,
    val primary: Boolean = false,
    val size: Long = 0L,
)

// ==============================
// CurseForge API v1 DTOs
// ==============================

@Serializable
data class CurseForgeSearchResponse(
    val data: List<CurseForgeMod> = emptyList(),
)

@Serializable
data class CurseForgeFilesResponse(
    val data: List<CurseForgeFile> = emptyList(),
)

@Serializable
data class CurseForgeMod(
    val id: Int,
    val slug: String = "",
    val name: String,
    val summary: String = "",
    val downloadCount: Long = 0L,
    val authors: List<CurseForgeAuthor> = emptyList(),
)

@Serializable
data class CurseForgeAuthor(
    val name: String = "",
)

@Serializable
data class CurseForgeFile(
    val id: Int,
    val displayName: String = "",
    val fileName: String,
    val fileLength: Long = 0L,
    val downloadUrl: String? = null,
)

// ==============================
// Full Mod Details (Modrinth & CurseForge)
// ==============================

data class ModDetailInfo(
    val id: String,
    val title: String,
    val summary: String,
    val author: String,
    val platform: ModPlatform,
    val downloads: Long,
    val webUrl: String,
    val bodyHtml: String,
    val categories: List<String> = emptyList(),
    val loaders: List<String> = emptyList(),
    val gameVersions: List<String> = emptyList(),
    val license: String = "",
    val sourceUrl: String? = null,
    val wikiUrl: String? = null,
    val issuesUrl: String? = null,
    val discordUrl: String? = null,
)

@Serializable
data class ModrinthProjectDetail(
    val id: String,
    val slug: String = "",
    val title: String = "",
    val description: String = "",
    val body: String = "",
    val downloads: Long = 0L,
    val categories: List<String> = emptyList(),
    val loaders: List<String> = emptyList(),
    @SerialName("game_versions")
    val gameVersions: List<String> = emptyList(),
    val license: ModrinthLicense? = null,
    @SerialName("source_url")
    val sourceUrl: String? = null,
    @SerialName("wiki_url")
    val wikiUrl: String? = null,
    @SerialName("issues_url")
    val issuesUrl: String? = null,
    @SerialName("discord_url")
    val discordUrl: String? = null,
)

@Serializable
data class ModrinthLicense(
    val id: String = "",
    val name: String = "",
)

@Serializable
data class CurseForgeModDetailResponse(
    val data: CurseForgeModDetail,
)

@Serializable
data class CurseForgeModDetail(
    val id: Int,
    val slug: String = "",
    val name: String = "",
    val summary: String = "",
    val downloadCount: Long = 0L,
    val authors: List<CurseForgeAuthor> = emptyList(),
    val links: CurseForgeLinks? = null,
    val categories: List<CurseForgeCategory> = emptyList(),
)

@Serializable
data class CurseForgeLinks(
    val websiteUrl: String? = null,
    val wikiUrl: String? = null,
    val issuesUrl: String? = null,
    val sourceUrl: String? = null,
)

@Serializable
data class CurseForgeCategory(
    val name: String = "",
)

@Serializable
data class CurseForgeDescriptionResponse(
    val data: String = "",
)


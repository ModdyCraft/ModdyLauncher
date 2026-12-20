package com.moddy.moddylauncher.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class AccountType(val displayName: String) {
    MICROSOFT("Oficial"),
    OFFLINE("Sin conexion"),
}

@Serializable
data class MinecraftAccount(
    val id: String,
    val username: String,
    val type: AccountType,
    val mcAccessToken: String = "",
    val msRefreshToken: String = "",
    val xuid: String = "",
    val expiresAtEpochSeconds: Long = 0L,
    val skinUrl: String? = null,
) {
    val isOfficial: Boolean get() = type == AccountType.MICROSOFT

    val avatarUrl: String
        get() = "https://mc-heads.net/avatar/${id.replace("-", "")}/64"

    fun isTokenExpired(nowEpochSeconds: Long = System.currentTimeMillis() / 1000L): Boolean {
        if (!isOfficial) return false
        return mcAccessToken.isBlank() || expiresAtEpochSeconds <= (nowEpochSeconds + 300L)
    }

    fun toUserData(): UserData = UserData(username = username, uuid = id)
}

@Serializable
data class AccountsStore(
    val accounts: List<MinecraftAccount> = emptyList(),
    val activeAccountId: String? = null,
)

data class MicrosoftDeviceCodeInfo(
    val userCode: String,
    val deviceCode: String,
    val verificationUri: String,
    val expiresInSeconds: Int,
    val intervalSeconds: Int,
    val message: String,
)

sealed interface MicrosoftAuthStep {
    data object Idle : MicrosoftAuthStep
    data object RequestingCode : MicrosoftAuthStep
    data class WaitingForUser(val codeInfo: MicrosoftDeviceCodeInfo) : MicrosoftAuthStep
    data object AuthenticatingXbox : MicrosoftAuthStep
    data object FetchingMinecraftProfile : MicrosoftAuthStep
    data class Success(val account: MinecraftAccount) : MicrosoftAuthStep
    data class Error(val message: String) : MicrosoftAuthStep
}

// ==============================
// Microsoft / Xbox / Minecraft Services DTOs
// ==============================

@Serializable
data class MsDeviceCodeResponse(
    @SerialName("user_code")
    val userCode: String = "",
    @SerialName("device_code")
    val deviceCode: String = "",
    @SerialName("verification_uri")
    val verificationUri: String = "https://www.microsoft.com/link",
    @SerialName("expires_in")
    val expiresIn: Int = 900,
    val interval: Int = 5,
    val message: String = "",
    val error: String? = null,
    @SerialName("error_description")
    val errorDescription: String? = null,
)

@Serializable
data class MsTokenResponse(
    @SerialName("access_token")
    val accessToken: String = "",
    @SerialName("refresh_token")
    val refreshToken: String = "",
    @SerialName("expires_in")
    val expiresIn: Int = 3600,
    val error: String? = null,
    @SerialName("error_description")
    val errorDescription: String? = null,
)

@Serializable
data class XboxAuthResponse(
    @SerialName("Token")
    val token: String = "",
    @SerialName("DisplayClaims")
    val displayClaims: XboxDisplayClaims? = null,
    @SerialName("XErr")
    val xErr: Long? = null,
    @SerialName("Message")
    val message: String? = null,
)

@Serializable
data class XboxDisplayClaims(
    val xui: List<XboxXuiClaim> = emptyList(),
)

@Serializable
data class XboxXuiClaim(
    val uhs: String = "",
)

@Serializable
data class McLoginWithXboxResponse(
    @SerialName("access_token")
    val accessToken: String = "",
    @SerialName("expires_in")
    val expiresIn: Int = 86400,
    val username: String = "",
)

@Serializable
data class McProfileResponse(
    val id: String = "",
    val name: String = "",
    val skins: List<McSkinInfo> = emptyList(),
)

@Serializable
data class McSkinInfo(
    val id: String = "",
    val state: String = "",
    val url: String = "",
)

// ==============================
// Instance Playtime / Logs / Screenshots Models
// ==============================

@Serializable
data class InstancePlayStats(
    val playTimeSeconds: Long = 0L,
    val lastPlayedEpochMillis: Long = 0L,
    val sessionCount: Int = 0,
    val activeDays: Set<String> = emptySet(),
    val firstPlayedEpochMillis: Long = 0L,
)

@Serializable
data class InstanceStatsStore(
    val stats: Map<Int, InstancePlayStats> = emptyMap(),
)

data class InstanceLogFileInfo(
    val name: String,
    val path: String,
    val isCrashReport: Boolean,
    val lastModifiedMillis: Long,
    val sizeBytes: Long,
)

data class InstanceScreenshotInfo(
    val fileName: String,
    val absolutePath: String,
    val lastModifiedMillis: Long,
    val sizeBytes: Long,
)

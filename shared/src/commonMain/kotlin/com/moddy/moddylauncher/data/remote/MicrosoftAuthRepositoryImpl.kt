package com.moddy.moddylauncher.data.remote

import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.domain.model.AccountType
import com.moddy.moddylauncher.domain.model.McLoginWithXboxResponse
import com.moddy.moddylauncher.domain.model.McProfileResponse
import com.moddy.moddylauncher.domain.model.MicrosoftAuthStep
import com.moddy.moddylauncher.domain.model.MicrosoftDeviceCodeInfo
import com.moddy.moddylauncher.domain.model.MinecraftAccount
import com.moddy.moddylauncher.domain.model.MsDeviceCodeResponse
import com.moddy.moddylauncher.domain.model.MsTokenResponse
import com.moddy.moddylauncher.domain.model.XboxAuthResponse
import com.moddy.moddylauncher.domain.repository.MicrosoftAuthRepository
import com.moddy.moddylauncher.domain.repository.SettingsRepository
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Full Official Microsoft -> Xbox Live -> XSTS -> Minecraft Services OAuth2 Device Code implementation.
 */
class MicrosoftAuthRepositoryImpl(
    private val httpClient: HttpClient,
    private val settingsRepository: SettingsRepository,
    private val json: Json,
) : MicrosoftAuthRepository {

    override suspend fun requestDeviceCode(): MicrosoftDeviceCodeInfo {
        val clientId = resolveClientId()
        val response = httpClient.submitForm(
            url = "https://login.microsoftonline.com/consumers/oauth2/v2.0/devicecode",
            formParameters = Parameters.build {
                append("client_id", clientId)
                append("scope", "XboxLive.signin offline_access")
            },
        )
        val raw = response.bodyAsText()
        val parsed = runCatching { json.decodeFromString<MsDeviceCodeResponse>(raw) }.getOrNull()
        if (!response.status.isSuccess() || parsed == null || parsed.userCode.isBlank()) {
            val detail = parsed?.errorDescription ?: parsed?.error ?: "HTTP ${response.status.value}"
            error("No se pudo iniciar el inicio de sesion Microsoft: $detail")
        }

        return MicrosoftDeviceCodeInfo(
            userCode = parsed.userCode,
            deviceCode = parsed.deviceCode,
            verificationUri = parsed.verificationUri.ifBlank { "https://www.microsoft.com/link" },
            expiresInSeconds = parsed.expiresIn.coerceAtLeast(120),
            intervalSeconds = parsed.interval.coerceIn(3, 15),
            message = parsed.message,
        )
    }

    override suspend fun completeDeviceCodeLogin(
        codeInfo: MicrosoftDeviceCodeInfo,
        onStep: (MicrosoftAuthStep) -> Unit,
    ): MinecraftAccount {
        val clientId = resolveClientId()
        val deadlineMs = System.currentTimeMillis() + codeInfo.expiresInSeconds * 1000L
        var pollIntervalMs = codeInfo.intervalSeconds * 1000L

        var msToken: MsTokenResponse? = null
        var consecutiveNetworkErrors = 0
        while (System.currentTimeMillis() < deadlineMs) {
            delay(pollIntervalMs)
            val response = try {
                val res = httpClient.submitForm(
                    url = "https://login.microsoftonline.com/consumers/oauth2/v2.0/token",
                    formParameters = Parameters.build {
                        append("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
                        append("client_id", clientId)
                        append("device_code", codeInfo.deviceCode)
                    },
                )
                consecutiveNetworkErrors = 0
                res
            } catch (e: Exception) {
                consecutiveNetworkErrors++
                if (consecutiveNetworkErrors >= 4) {
                    throw e
                }
                continue
            }
            val body = runCatching { json.decodeFromString<MsTokenResponse>(response.bodyAsText()) }.getOrNull()

            if (response.status.isSuccess() && body != null && body.accessToken.isNotBlank()) {
                msToken = body
                break
            }

            when (body?.error) {
                "authorization_pending" -> continue
                "slow_down" -> {
                    pollIntervalMs += 2_000L
                    continue
                }
                "expired_token" -> error("El codigo de Microsoft expiro. Solicita uno nuevo.")
                "authorization_declined" -> error("Inicio de sesion cancelado por el usuario en Microsoft.")
                else -> error(body?.errorDescription ?: body?.error ?: "Error autenticando con Microsoft.")
            }
        }

        val token = msToken ?: error("Se agoto el tiempo de espera para iniciar sesion en Microsoft.")
        return exchangeMicrosoftTokenForAccount(
            msAccessToken = token.accessToken,
            msRefreshToken = token.refreshToken,
            onStep = onStep,
        )
    }

    override suspend fun refreshAccount(account: MinecraftAccount): MinecraftAccount {
        require(account.isOfficial && account.msRefreshToken.isNotBlank()) {
            "Esta cuenta no tiene token de refresco de Microsoft."
        }
        val clientId = resolveClientId()
        val response = httpClient.submitForm(
            url = "https://login.microsoftonline.com/consumers/oauth2/v2.0/token",
            formParameters = Parameters.build {
                append("grant_type", "refresh_token")
                append("client_id", clientId)
                append("refresh_token", account.msRefreshToken)
                append("scope", "XboxLive.signin offline_access")
            },
        )
        val body = runCatching { json.decodeFromString<MsTokenResponse>(response.bodyAsText()) }.getOrNull()
        if (!response.status.isSuccess() || body == null || body.accessToken.isBlank()) {
            val isExpired = body?.error.equals("invalid_grant", ignoreCase = true) ||
                response.status == HttpStatusCode.Unauthorized ||
                response.status == HttpStatusCode.BadRequest
            if (isExpired) {
                throw SessionExpiredException("Your Microsoft session expired. Please sign in again in Profile.")
            }
            error("Microsoft authentication service returned HTTP ${response.status.value}. Please try again later.")
        }

        return exchangeMicrosoftTokenForAccount(
            msAccessToken = body.accessToken,
            msRefreshToken = body.refreshToken.ifBlank { account.msRefreshToken },
            onStep = {},
        )
    }

    private suspend fun exchangeMicrosoftTokenForAccount(
        msAccessToken: String,
        msRefreshToken: String,
        onStep: (MicrosoftAuthStep) -> Unit,
    ): MinecraftAccount {
        onStep(MicrosoftAuthStep.AuthenticatingXbox)

        // 1. Xbox Live (XBL) Token
        val xblBody = buildJsonObject {
            put(
                "Properties",
                buildJsonObject {
                    put("AuthMethod", "RPS")
                    put("SiteName", "user.auth.xboxlive.com")
                    put("RpsTicket", "d=$msAccessToken")
                },
            )
            put("RelyingParty", "http://auth.xboxlive.com")
            put("TokenType", "JWT")
        }.toString()

        val xblResp = httpClient.post("https://user.auth.xboxlive.com/user/authenticate") {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Accept, "application/json")
            setBody(xblBody)
        }
        if (!xblResp.status.isSuccess()) {
            error("Error en Xbox Live (HTTP ${xblResp.status.value}).")
        }
        val xbl = xblResp.body<XboxAuthResponse>()
        val uhs = xbl.displayClaims?.xui?.firstOrNull()?.uhs.orEmpty()
        if (xbl.token.isBlank() || uhs.isBlank()) {
            error("Xbox Live no devolvio un token valido.")
        }

        // 2. XSTS Token
        val xstsBody = buildJsonObject {
            put(
                "Properties",
                buildJsonObject {
                    put("SandboxId", "RETAIL")
                    put("UserTokens", buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive(xbl.token)) })
                },
            )
            put("RelyingParty", "rp://api.minecraftservices.com/")
            put("TokenType", "JWT")
        }.toString()

        val xstsResp = httpClient.post("https://xsts.auth.xboxlive.com/xsts/authorize") {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Accept, "application/json")
            setBody(xstsBody)
        }
        val xstsRaw = xstsResp.bodyAsText()
        val xsts = runCatching { json.decodeFromString<XboxAuthResponse>(xstsRaw) }.getOrNull()
        if (!xstsResp.status.isSuccess() || xsts == null || xsts.token.isBlank()) {
            error(describeXstsError(xsts?.xErr, xsts?.message))
        }

        // 3. Minecraft Services Login
        onStep(MicrosoftAuthStep.FetchingMinecraftProfile)

        val mcLoginBody = buildJsonObject {
            put("identityToken", "XBL3.0 x=$uhs;${xsts.token}")
        }.toString()

        val mcLoginResp = httpClient.post("https://api.minecraftservices.com/authentication/login_with_xbox") {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Accept, "application/json")
            setBody(mcLoginBody)
        }
        if (!mcLoginResp.status.isSuccess()) {
            error("Minecraft Services rechazo el inicio de sesion (HTTP ${mcLoginResp.status.value}).")
        }
        val mcLogin = mcLoginResp.body<McLoginWithXboxResponse>()
        if (mcLogin.accessToken.isBlank()) {
            error("Minecraft Services no devolvio un token de acceso.")
        }

        // 4. Fetch Official Minecraft Profile (verifies Java Edition ownership + UUID + Username + Skin)
        val profileResp = httpClient.get("https://api.minecraftservices.com/minecraft/profile") {
            header(HttpHeaders.Authorization, "Bearer ${mcLogin.accessToken}")
            header(HttpHeaders.Accept, "application/json")
        }
        if (profileResp.status == HttpStatusCode.NotFound) {
            error("Esta cuenta Microsoft no posee Minecraft Java Edition (o no ha creado perfil de jugador).")
        }
        if (!profileResp.status.isSuccess()) {
            error("No se pudo obtener tu perfil oficial de Minecraft (HTTP ${profileResp.status.value}).")
        }

        val profile = profileResp.body<McProfileResponse>()
        val formattedUuid = formatUuid(profile.id)
        val activeSkin = profile.skins.firstOrNull { it.state.equals("ACTIVE", ignoreCase = true) }?.url
            ?: profile.skins.firstOrNull()?.url

        val expiresAt = (System.currentTimeMillis() / 1000L) + mcLogin.expiresIn.toLong().coerceAtLeast(1800L)

        return MinecraftAccount(
            id = formattedUuid,
            username = profile.name.ifBlank { "Player" },
            type = AccountType.MICROSOFT,
            mcAccessToken = mcLogin.accessToken,
            msRefreshToken = msRefreshToken,
            xuid = uhs,
            expiresAtEpochSeconds = expiresAt,
            skinUrl = activeSkin,
        )
    }

    override suspend fun applySkinToProfile(
        account: MinecraftAccount,
        skinPngBytes: ByteArray,
        variant: String,
    ): MinecraftAccount {
        require(account.isOfficial) { "Only official Microsoft/Minecraft accounts can apply skins online." }
        require(account.mcAccessToken.isNotBlank()) { "Missing Minecraft access token. Sign in again." }
        require(skinPngBytes.isNotEmpty()) { "Skin file is empty." }
        val normalizedVariant = if (variant.equals("slim", ignoreCase = true)) "slim" else "classic"

        com.moddy.moddylauncher.core.logging.LauncherActivityLogger.info(
            "SKIN",
            "Uploading skin (${skinPngBytes.size} bytes, variant=$normalizedVariant) to Minecraft Services for '${account.username}'",
        )

        val response = httpClient.post("https://api.minecraftservices.com/minecraft/profile/skins") {
            header(HttpHeaders.Authorization, "Bearer ${account.mcAccessToken}")
            header(HttpHeaders.Accept, "application/json")
            setBody(
                io.ktor.client.request.forms.MultiPartFormDataContent(
                    io.ktor.client.request.forms.formData {
                        append("variant", normalizedVariant)
                        // Note: Ktor automatically prepends `form-data; name="file"; ` to Content-Disposition.
                        // Including it manually causes a duplicate header that Mojang rejects with HTTP 400.
                        append(
                            key = "file",
                            value = skinPngBytes,
                            headers = io.ktor.http.Headers.build {
                                append(HttpHeaders.ContentType, "image/png")
                                append(HttpHeaders.ContentDisposition, "filename=\"skin.png\"")
                            },
                        )
                    },
                )
            )
        }

        if (!response.status.isSuccess()) {
            val raw = runCatching { response.bodyAsText() }.getOrDefault("").trim()
            com.moddy.moddylauncher.core.logging.LauncherActivityLogger.error(
                "SKIN",
                "Mojang skin upload failed (HTTP ${response.status.value}): ${raw.take(400)}",
            )
            val actionable = when (response.status.value) {
                401 -> "Minecraft session expired or unauthorized (HTTP 401). Sign in again with Microsoft."
                400 -> "Mojang rejected the skin file (HTTP 400). Ensure it is a valid 64x64 or 64x32 PNG. ${raw.take(180)}".trim()
                429 -> "Too many skin uploads (HTTP 429). Wait a moment and try again."
                else -> "Minecraft Services rejected the skin upload (HTTP ${response.status.value}): ${raw.take(220).ifBlank { response.status.description }}"
            }
            error(actionable)
        }

        // Fetch refreshed profile so we store the actual active skin URL.
        val profileResp = httpClient.get("https://api.minecraftservices.com/minecraft/profile") {
            header(HttpHeaders.Authorization, "Bearer ${account.mcAccessToken}")
            header(HttpHeaders.Accept, "application/json")
        }
        if (!profileResp.status.isSuccess()) {
            com.moddy.moddylauncher.core.logging.LauncherActivityLogger.warn(
                "SKIN",
                "Skin upload succeeded but profile refresh returned HTTP ${profileResp.status.value}",
            )
            return account
        }
        val profile = profileResp.body<McProfileResponse>()
        val activeSkin = profile.skins.firstOrNull { it.state.equals("ACTIVE", ignoreCase = true) }?.url
            ?: profile.skins.firstOrNull()?.url
            ?: account.skinUrl
        val formattedUuid = formatUuid(profile.id.ifBlank { account.id.replace("-", "") })
        com.moddy.moddylauncher.core.logging.LauncherActivityLogger.info(
            "SKIN",
            "Skin uploaded and applied to '${profile.name.ifBlank { account.username }}'",
        )
        return account.copy(
            id = formattedUuid,
            username = profile.name.ifBlank { account.username },
            skinUrl = activeSkin,
        )
    }

    private fun resolveClientId(): String {
        val fromSettings = settingsRepository.getSettings().microsoftClientId.trim()
        if (fromSettings.isNotBlank()) return fromSettings
        val fromEnv = System.getenv("MODDY_MS_CLIENT_ID")?.trim().orEmpty()
        if (fromEnv.isNotBlank()) return fromEnv
        return AppConfig.DEFAULT_MICROSOFT_CLIENT_ID
    }

    class SessionExpiredException(message: String) : IllegalStateException(message)

    companion object {
        fun formatUuid(raw: String): String {
            val clean = raw.replace("-", "").trim()
            if (clean.length != 32) return raw
            return "${clean.substring(0, 8)}-${clean.substring(8, 12)}-${clean.substring(12, 16)}-${clean.substring(16, 20)}-${clean.substring(20, 32)}"
        }

        fun describeXstsError(xErr: Long?, fallback: String?): String = when (xErr) {
            2148916233L -> "Esta cuenta Microsoft no tiene un perfil de Xbox Live creado. Crea uno en xbox.com."
            2148916235L -> "Xbox Live no esta disponible en tu pais o region."
            2148916236L, 2148916237L -> "La cuenta requiere verificacion de adulto en Xbox Live."
            2148916238L -> "Cuenta de menor de edad: un adulto debe agregarla a un grupo familiar de Microsoft."
            else -> fallback?.takeIf { it.isNotBlank() } ?: "Error al autorizar con Xbox Live (XSTS)."
        }
    }
}

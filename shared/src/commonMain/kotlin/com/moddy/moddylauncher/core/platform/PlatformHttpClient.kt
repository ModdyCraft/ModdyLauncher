package com.moddy.moddylauncher.core.platform

import io.ktor.client.HttpClient
import kotlinx.serialization.json.Json

/**
 * Creates the platform-appropriate Ktor [HttpClient]:
 * - Desktop (JVM): CIO engine.
 * - Android: OkHttp engine.
 */
expect fun createPlatformHttpClient(json: Json): HttpClient

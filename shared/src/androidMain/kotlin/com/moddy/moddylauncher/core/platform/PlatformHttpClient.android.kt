package com.moddy.moddylauncher.core.platform

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpRedirect
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.serialization.kotlinx.KotlinxSerializationConverter
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import java.util.concurrent.TimeUnit

actual fun createPlatformHttpClient(json: Json): HttpClient = HttpClient(OkHttp) {
    engine {
        config {
            connectTimeout(30, TimeUnit.SECONDS)
            readTimeout(300, TimeUnit.SECONDS)
            writeTimeout(90, TimeUnit.SECONDS)
            followRedirects(true)
            followSslRedirects(true)
        }
    }

    install(ContentNegotiation) {
        register(
            ContentType.Application.Json,
            KotlinxSerializationConverter(json),
        )
    }

    install(HttpTimeout) {
        requestTimeoutMillis = 90_000
        connectTimeoutMillis = 30_000
        socketTimeoutMillis = 300_000
    }

    install(HttpRequestRetry) {
        maxRetries = 3
        retryIf { _, response -> response.status.value == 429 || response.status.value in 500..599 }
        retryOnExceptionIf { _, cause -> cause is IOException }
        exponentialDelay(respectRetryAfterHeader = true)
    }

    install(HttpRedirect) {
        checkHttpMethod = false
    }
}

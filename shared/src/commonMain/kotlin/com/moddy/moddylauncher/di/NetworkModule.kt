package com.moddy.moddylauncher.di

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpRedirect
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.serialization.kotlinx.KotlinxSerializationConverter
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import org.koin.dsl.module

val NetworkModule = module {
    single {
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
            prettyPrint = false
        }
    }

    single {
        val jsonInstance = get<Json>()
        HttpClient(CIO) {
            install(ContentNegotiation) {
                register(
                    ContentType.Application.Json,
                    KotlinxSerializationConverter(jsonInstance),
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
    }
}

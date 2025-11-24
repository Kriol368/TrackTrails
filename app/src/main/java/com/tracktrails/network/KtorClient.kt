package com.tracktrails.network


import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.logging.*
import io.ktor.client.request.header
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json
import java.util.concurrent.TimeUnit

object KtorClient {
    val instance: HttpClient by lazy {
        HttpClient(CIO) {
            install(HttpTimeout) {
                requestTimeoutMillis = TimeUnit.SECONDS.toMillis(10)
                connectTimeoutMillis = TimeUnit.SECONDS.toMillis(10)
                socketTimeoutMillis = TimeUnit.SECONDS.toMillis(10)
            }

            install(ContentNegotiation) {
                json(Json {
                    ignoreUnknownKeys = true
                    isLenient = true
                    prettyPrint = true
                })
            }

            install(Logging) {
                logger = object : Logger {
                    override fun log(message: String) {
                        println("Ktor: $message")
                    }
                }
                level = LogLevel.HEADERS
            }

            defaultRequest {
                header("User-Agent", "TrackTrails-App/1.0")
                header("Accept", "application/json")
            }
        }
    }
}
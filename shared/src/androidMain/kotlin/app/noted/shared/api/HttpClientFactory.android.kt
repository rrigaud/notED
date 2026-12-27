package app.noted.shared.api

import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android

actual fun createPlatformHttpClient(): HttpClient = HttpClient(Android) {
    engine {
        connectTimeout = 20_000
        socketTimeout = 20_000
    }
}

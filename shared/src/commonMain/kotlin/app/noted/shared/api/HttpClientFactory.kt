package app.noted.shared.api

import io.ktor.client.HttpClient

/**
 * Fabrique de client HTTP Ktor native par plateforme :
 * - iOS : engine Darwin (NSURLSession)
 * - JVM : engine CIO (tests unitaires)
 */
expect fun createPlatformHttpClient(): HttpClient

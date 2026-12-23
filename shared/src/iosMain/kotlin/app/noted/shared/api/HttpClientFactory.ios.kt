package app.noted.shared.api

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import platform.Foundation.NSHTTPCookieAcceptPolicy
import platform.Foundation.NSHTTPCookieStorage

actual fun createPlatformHttpClient(): HttpClient {
    NSHTTPCookieStorage.sharedHTTPCookieStorage.cookieAcceptPolicy =
        NSHTTPCookieAcceptPolicy.NSHTTPCookieAcceptPolicyAlways

    return HttpClient(Darwin) {
        engine {
            configureRequest {
                setAllowsCellularAccess(true)
                setTimeoutInterval(20.0)
            }
        }
    }
}

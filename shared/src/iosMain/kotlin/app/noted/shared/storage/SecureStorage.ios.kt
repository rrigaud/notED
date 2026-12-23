package app.noted.shared.storage

import com.russhwolf.settings.ExperimentalSettingsImplementation
import com.russhwolf.settings.KeychainSettings
import com.russhwolf.settings.Settings

@OptIn(ExperimentalSettingsImplementation::class)
actual fun createPlatformSecureSettings(serviceName: String): Settings =
    KeychainSettings(service = serviceName)

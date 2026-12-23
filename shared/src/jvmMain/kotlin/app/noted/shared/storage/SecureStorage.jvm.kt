package app.noted.shared.storage

import com.russhwolf.settings.MapSettings
import com.russhwolf.settings.Settings

actual fun createPlatformSecureSettings(serviceName: String): Settings = MapSettings()

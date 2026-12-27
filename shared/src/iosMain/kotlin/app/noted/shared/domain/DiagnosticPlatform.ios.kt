package app.noted.shared.domain

import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform
import platform.Foundation.NSRecursiveLock

private val diagnosticLock = NSRecursiveLock()

internal actual fun <T> withDiagnosticLock(block: () -> T): T {
    diagnosticLock.lock()
    return try {
        block()
    } finally {
        diagnosticLock.unlock()
    }
}

@OptIn(ExperimentalNativeApi::class)
internal actual fun isDebugBuild(): Boolean = Platform.isDebugBinary

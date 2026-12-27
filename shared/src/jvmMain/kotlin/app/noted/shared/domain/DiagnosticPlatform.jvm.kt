package app.noted.shared.domain

private val diagnosticLock = Any()

internal actual fun <T> withDiagnosticLock(block: () -> T): T =
    synchronized(diagnosticLock) { block() }

internal actual fun isDebugBuild(): Boolean = true

package app.noted.shared.domain

/**
 * Primitives plateforme légères pour la journalisation de diagnostic thread-safe
 * et l'activation des sorties console uniquement en build Debug.
 */
internal expect fun <T> withDiagnosticLock(block: () -> T): T

internal expect fun isDebugBuild(): Boolean

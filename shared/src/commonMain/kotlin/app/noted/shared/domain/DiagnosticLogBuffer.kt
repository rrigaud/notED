package app.noted.shared.domain

/**
 * Tampon mémoire circulaire conservant uniquement les derniers événements API **anonymisés**
 * (endpoint, HTTP, code retour, compteurs, noms de clés — jamais de nom, texte, note, ID ni jeton).
 * Exporté uniquement à la demande explicite de l'utilisateur via « Signaler un problème ».
 */
object DiagnosticLogBuffer {
    private const val MAX_ENTRIES = 30
    private val entries = mutableListOf<String>()

    fun record(event: String) {
        val cleaned = event.trim()
        if (cleaned.isEmpty()) return
        withDiagnosticLock {
            if (entries.size >= MAX_ENTRIES) {
                entries.removeAt(0)
            }
            entries.add(cleaned)
        }
    }

    fun snapshot(): List<String> = withDiagnosticLock { entries.toList() }

    fun clear() {
        withDiagnosticLock {
            entries.clear()
        }
    }
}

package app.noted.shared.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * Enveloppe générique retournée par tous les endpoints EcoleDirecte v3.
 */
@Serializable
data class ApiEnvelope<T>(
    val code: Int = 0,
    val token: String = "",
    val message: String = "",
    val data: T? = null,
)

/**
 * Enveloppe brute utilisée pour le diagnostic JSON et l'export anonymisé.
 */
@Serializable
data class RawApiEnvelope(
    val code: Int = 0,
    val token: String = "",
    val message: String = "",
    val data: JsonElement? = null,
)

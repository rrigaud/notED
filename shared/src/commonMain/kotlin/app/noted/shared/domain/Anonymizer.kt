package app.noted.shared.domain

import app.noted.shared.NotEdConfig
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject

/**
 * Anonymise un JSON brut EcoleDirecte avant export diagnostic (Réglages)
 * pour pouvoir calibrer les règles de calcul sans divulguer de données personnelles.
 */
object Anonymizer {
    private val nameKeys = setOf("nom", "prenom", "nomfamille", "nomusage", "email", "telephone", "adresse")
    private val idKeys = setOf("ideleve", "id", "identifiant", "token", "cn", "cv")

    fun anonymizeNotesJson(
        rawJson: String,
        studentIdToMask: Long? = null,
        knownNames: List<String> = emptyList(),
        json: Json = NotEdConfig.prettyJson,
    ): String {
        val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull()
            ?: return maskKnownStrings(rawJson, studentIdToMask, knownNames)
        val sanitized = sanitizeElement(root, currentKey = null)
        val formatted = json.encodeToString(JsonElement.serializer(), sanitized)
        return maskKnownStrings(formatted, studentIdToMask, knownNames)
    }

    private fun sanitizeElement(element: JsonElement, currentKey: String?): JsonElement =
        when (element) {
            is JsonObject -> buildJsonObject {
                for ((key, value) in element) {
                    val lower = key.lowercase()
                    when {
                        lower == "token" -> put(key, JsonPrimitive("ANONYMIZED_TOKEN"))
                        lower == "prenom" -> put(key, JsonPrimitive("Prénom"))
                        lower == "nom" && currentKey != "professeurs" -> put(key, JsonPrimitive("Nom"))
                        lower == "nom" && currentKey == "professeurs" -> put(key, JsonPrimitive("Prof. Anonyme"))
                        lower in nameKeys -> put(key, JsonPrimitive("ANONYMIZED"))
                        lower == "ideleve" -> put(key, JsonPrimitive(0))
                        lower == "identifiant" -> put(key, JsonPrimitive("eleve.demo"))
                        lower == "commentaire" -> put(key, JsonPrimitive(""))
                        lower in idKeys && value is JsonPrimitive && !value.isString && lower == "id" && currentKey == "eleves" ->
                            put(key, JsonPrimitive(0))
                        else -> put(key, sanitizeElement(value, currentKey = lower))
                    }
                }
            }

            is JsonArray -> buildJsonArray {
                for (item in element) {
                    add(sanitizeElement(item, currentKey = currentKey))
                }
            }

            is JsonPrimitive -> element
        }

    private fun maskKnownStrings(
        input: String,
        studentIdToMask: Long?,
        knownNames: List<String>,
    ): String {
        var result = input
        if (studentIdToMask != null && studentIdToMask > 0L) {
            result = result.replace(studentIdToMask.toString(), "000000")
        }
        for (name in knownNames) {
            val trimmed = name.trim()
            if (trimmed.length >= 2) {
                result = result.replace(trimmed, "ANONYMIZED", ignoreCase = true)
            }
        }
        return result
    }
}

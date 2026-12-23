package app.noted.shared.domain.calculator

import kotlin.math.round

/**
 * Parsing robuste et normalisation des notes EcoleDirecte.
 */
object GradeParser {
    private val excludedStatuses = setOf(
        "ABS",
        "DISP",
        "NE",
        "EA",
        "ND",
        "N.NOT",
        "NN",
        "NR",
        "AB",
        "DI",
        "EX",
    )

    /**
     * Convertit une chaîne numérique française ou anglaise (`"14,5"`, `"14.5"`, `" 12,00 "`)
     * en [Double], ou retourne `null` si vide ou non numérique.
     */
    fun parseNumber(raw: String?): Double? {
        val cleaned = raw
            ?.trim()
            ?.replace('\u00A0', ' ')
            ?.replace(" ", "")
            ?.replace(',', '.')
            ?: return null
        if (cleaned.isEmpty()) return null
        return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    /**
     * Indique si la valeur correspond à un statut spécial non comptabilisé (`Abs`, `Disp`, `NE`, `EA`, `ND`…).
     */
    fun isExcludedStatus(rawValue: String?): Boolean {
        val normalized = rawValue?.trim()?.uppercase() ?: return true
        if (normalized.isEmpty()) return true
        if (normalized in excludedStatuses) return true
        return parseNumber(normalized) == null
    }

    /**
     * Ramène une note sur 20 : `(valeur / noteSur) * 20.0`.
     */
    fun normalizeTo20(value: Double, outOf: Double): Double? {
        if (!value.isFinite() || !outOf.isFinite() || outOf <= 0.0) return null
        return (value / outOf) * 20.0
    }

    /**
     * Parse et normalise sur 20 une note brute avec son barème.
     */
    fun parseAndNormalizeTo20(rawValue: String?, rawOutOf: String?): Double? {
        if (isExcludedStatus(rawValue)) return null
        val value = parseNumber(rawValue) ?: return null
        val outOf = parseNumber(rawOutOf) ?: 20.0
        return normalizeTo20(value, outOf)
    }

    /**
     * Parse un coefficient EcoleDirecte (retourne `1.0` si absent, invalide ou ≤ 0).
     */
    fun parseCoefficient(rawCoef: String?): Double {
        val parsed = parseNumber(rawCoef) ?: return 1.0
        return if (parsed > 0.0) parsed else 1.0
    }

    /**
     * Arrondit à 2 décimales (`HALF_UP`-like standard).
     */
    fun roundTo2Decimals(value: Double): Double =
        round(value * 100.0) / 100.0
}

package app.noted.shared.domain

import kotlin.math.abs
import kotlin.math.min

data class EvaluationTextMatch(
    val startIndex: Int,
    val endIndex: Int,
    val matchedText: String,
)

/**
 * Détecte les évaluations / contrôles / interrogations dans le texte libre d'un devoir,
 * en tolérant les accents manquants, abréviations et petites fautes de frappe.
 */
object EvaluationKeywordDetector {
    private val multiWordPhrases = listOf(
        "brevet blanc",
        "bac blanc",
        "tache finale",
        "devoir surveille",
        "devoir commun",
        "interrogation ecrite",
        "controle bilan",
    )

    private val exactShortKeywords = setOf(
        "ds",
        "dst",
        "qcm",
        "eval",
        "evaluat",
        "ctrl",
        "exam",
        "oral",
        "dictee",
        "dicte",
        "interro",
        "intero",
        "interog",
        "expose",
        "epreuve",
        "examen",
        "controle",
        "evaluation",
        "interrogation",
    )

    // Mots ≥ 6 lettres tolérant 1 faute de frappe (insertion, suppression, substitution)
    private val fuzzyKeywords = listOf(
        "evaluation",
        "controle",
        "interrogation",
        "examen",
        "epreuve",
        "dictee",
        "expose",
    )

    // Mots indiquant qu'on parle d'un contrôle déjà passé (ex. "corriger le contrôle", "faire signer l'évaluation")
    private val excludedPrecedingWords = setOf(
        "corriger",
        "correction",
        "signer",
        "ramener",
        "rapporter",
        "coller",
    )

    private val ignoredConnectors = setOf(
        "le", "la", "l", "les", "un", "une", "son", "sa", "ses", "ton", "ta", "tes", "du", "de", "d", "faire",
    )

    private val wordRegex = Regex("""[\p{L}\p{N}]+""")

    private data class WordSpan(val start: Int, val end: Int, val normalized: String)

    fun findMatches(text: String): List<EvaluationTextMatch> {
        if (text.isBlank()) return emptyList()
        val spans = wordRegex.findAll(text).map { match ->
            WordSpan(
                start = match.range.first,
                end = match.range.last + 1,
                normalized = normalize(match.value),
            )
        }.toList()
        if (spans.isEmpty()) return emptyList()

        val matches = mutableListOf<EvaluationTextMatch>()
        var i = 0
        while (i < spans.size) {
            // 1. Expressions multi-mots prioritaires
            var matchedPhrase = false
            for (phrase in multiWordPhrases) {
                val parts = phrase.split(' ')
                if (i + parts.size <= spans.size) {
                    val equalsAll = parts.indices.all { k -> spans[i + k].normalized == parts[k] }
                    if (equalsAll) {
                        if (!isExcludedByContext(spans, i)) {
                            val start = spans[i].start
                            val end = spans[i + parts.size - 1].end
                            matches += EvaluationTextMatch(start, end, text.substring(start, end))
                        }
                        i += parts.size
                        matchedPhrase = true
                        break
                    }
                }
            }
            if (matchedPhrase) continue

            // 2. Mot isolé (exact ou tolérant 1 faute de frappe sur mots longs)
            val word = spans[i].normalized
            val isMatch = word in exactShortKeywords || isFuzzyMatch(word)
            if (isMatch && !isExcludedByContext(spans, i)) {
                matches += EvaluationTextMatch(
                    startIndex = spans[i].start,
                    endIndex = spans[i].end,
                    matchedText = text.substring(spans[i].start, spans[i].end),
                )
            }
            i += 1
        }
        return matches
    }

    fun isEvaluation(text: String, officialFlag: Boolean = false): Boolean =
        officialFlag || findMatches(text).isNotEmpty()

    private fun isExcludedByContext(spans: List<WordSpan>, targetIndex: Int): Boolean {
        var j = targetIndex - 1
        var checked = 0
        while (j >= 0 && checked < 3) {
            val prev = spans[j].normalized
            if (prev in excludedPrecedingWords) return true
            if (prev !in ignoredConnectors) return false
            j -= 1
            checked += 1
        }
        return false
    }

    private fun isFuzzyMatch(word: String): Boolean {
        if (word.length < 6) return false
        for (target in fuzzyKeywords) {
            if (abs(word.length - target.length) > 1) continue
            // Évite les faux positifs courts comme "expose" vs "exposes" déjà couvert
            if (word == "${target}s") return true
            if (levenshtein(word, target) <= 1) return true
        }
        return false
    }

    private fun normalize(raw: String): String {
        val lower = raw.lowercase()
        val sb = StringBuilder(lower.length)
        for (ch in lower) {
            val mapped = when (ch) {
                'à', 'â', 'ä', 'á', 'ã' -> 'a'
                'ç' -> 'c'
                'é', 'è', 'ê', 'ë' -> 'e'
                'î', 'ï', 'ì', 'í' -> 'i'
                'ô', 'ö', 'ò', 'ó', 'õ' -> 'o'
                'ù', 'û', 'ü', 'ú' -> 'u'
                'ÿ', 'ý' -> 'y'
                else -> ch
            }
            sb.append(mapped)
        }
        return sb.toString()
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }
}

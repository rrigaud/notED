package app.noted.shared

import app.noted.shared.domain.EvaluationKeywordDetector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EvaluationKeywordDetectorTest {
    @Test
    fun detectsStandardAndAbbreviatedEvaluations() {
        assertTrue(EvaluationKeywordDetector.isEvaluation("Contrôle sur les fractions"))
        assertTrue(EvaluationKeywordDetector.isEvaluation("Petite interro de vocabulaire"))
        assertTrue(EvaluationKeywordDetector.isEvaluation("Eval chap. 3"))
        assertTrue(EvaluationKeywordDetector.isEvaluation("DS de géométrie vendredi"))
        assertTrue(EvaluationKeywordDetector.isEvaluation("Dictée préparée p. 12"))
        assertTrue(EvaluationKeywordDetector.isEvaluation("Brevet blanc de mathématiques"))
    }

    @Test
    fun toleratesTyposAndMissingAccents() {
        assertTrue(EvaluationKeywordDetector.isEvaluation("evaluaton sur les suites"))
        assertTrue(EvaluationKeywordDetector.isEvaluation("contole d'histoire"))
        assertTrue(EvaluationKeywordDetector.isEvaluation("interogation ecrite"))
        assertTrue(EvaluationKeywordDetector.isEvaluation("dictee sur le passe compose"))
    }

    @Test
    fun avoidsCommonFalsePositivesAndPastCorrections() {
        assertFalse(EvaluationKeywordDetector.isEvaluation("Exercices 12 et 13 dans le cahier"))
        assertFalse(EvaluationKeywordDetector.isEvaluation("Relire le texte p. 42"))
        assertFalse(EvaluationKeywordDetector.isEvaluation("Corriger le contrôle"))
        assertFalse(EvaluationKeywordDetector.isEvaluation("Faire signer l'évaluation"))
        assertFalse(EvaluationKeywordDetector.isEvaluation("Coller la dictée dans le cahier"))
    }

    @Test
    fun returnsExactHighlightRanges() {
        val text = "Réviser pour le contrôle de lundi"
        val matches = EvaluationKeywordDetector.findMatches(text)
        assertEquals(1, matches.size)
        assertEquals("contrôle", matches[0].matchedText)
        assertEquals("contrôle", text.substring(matches[0].startIndex, matches[0].endIndex))
    }
}

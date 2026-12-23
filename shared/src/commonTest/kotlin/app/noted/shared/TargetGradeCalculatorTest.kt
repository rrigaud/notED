package app.noted.shared

import app.noted.shared.domain.calculator.AverageCalculator
import app.noted.shared.domain.calculator.TargetGradeCalculator
import app.noted.shared.model.ComputedGrade
import app.noted.shared.model.ComputedSubject
import app.noted.shared.model.PeriodSummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class TargetGradeCalculatorTest {
    private fun subjectWith14Coef2(): ComputedSubject = ComputedSubject(
        code = "MATH",
        name = "Mathématiques",
        coefficient = 4.0,
        average = 14.0,
        classAverage = 12.0,
        classMin = 7.0,
        classMax = 19.0,
        grades = listOf(
            ComputedGrade(
                id = "1",
                title = "DS1",
                date = "2026-10-01",
                rawValue = "14",
                outOf = 20.0,
                valueOn20 = 14.0,
                coefficient = 2.0,
                classAverageOn20 = 12.0,
                classMinOn20 = 7.0,
                classMaxOn20 = 19.0,
                isSignificant = true,
                isExcludedStatus = false,
            ),
        ),
    )

    @Test
    fun calculatesAchievableTargetGrade() {
        // Moyenne actuelle 14 (coef 2), cible 15, prochain devoir coef 2 -> 16/20
        val result = TargetGradeCalculator.calculateRequiredGrade(
            subject = subjectWith14Coef2(),
            targetAverageOn20 = 15.0,
            nextCoefficient = 2.0,
        )
        assertTrue(result.isAchievable)
        assertFalse(result.isAlreadyGuaranteed)
        assertEquals(16.0, result.requiredOn20)
        assertEquals(16.0, result.requiredGrade)
    }

    @Test
    fun detectsUnachievableTarget() {
        val result = TargetGradeCalculator.calculateRequiredGrade(
            subject = subjectWith14Coef2(),
            targetAverageOn20 = 19.0,
            nextCoefficient = 1.0,
        )
        assertFalse(result.isAchievable)
        assertTrue(result.requiredOn20 > 20.0)
    }

    @Test
    fun detectsAlreadyGuaranteedTarget() {
        val result = TargetGradeCalculator.calculateRequiredGrade(
            subject = subjectWith14Coef2(),
            targetAverageOn20 = 8.0,
            nextCoefficient = 1.0,
        )
        assertTrue(result.isAlreadyGuaranteed)
        assertTrue(result.isAchievable)
    }

    @Test
    fun calculatesRequiredGradeForGeneralAverageAndShortPeriodLabels() {
        val math = subjectWith14Coef2() // avg 14, coef 4
        val fran = math.copy(code = "FRAN", name = "Français", coefficient = 4.0, average = 12.0, grades = emptyList())
        val summary = PeriodSummary(
            periodCode = "A001",
            periodLabel = "Trimestre 1",
            shortLabel = AverageCalculator.shortPeriodLabel("Trimestre 1", "A001"),
            generalAverage = 13.0,
            classGeneralAverage = 12.0,
            gapWithClass = 1.0,
            subjects = listOf(math, fran),
            evolution = emptyList(),
        )
        // Pour passer de 13.0 à 14.0 en générale (total coef 8), MATH doit passer à 16.0
        // MATH est à 14.0 (coef devoirs 2), prochain devoir coef 2 -> 18/20 requis
        val result = TargetGradeCalculator.calculateRequiredGradeForGeneralAverage(
            periodSummary = summary,
            subjectCode = "MATH",
            targetGeneralAverageOn20 = 14.0,
            nextCoefficient = 2.0,
        )
        assertNotNull(result)
        assertEquals(18.0, result.requiredOn20)
        assertTrue(result.isAchievable)
        assertEquals("T1", AverageCalculator.shortPeriodLabel("Trimestre 1", "A001"))
        assertEquals("S2", AverageCalculator.shortPeriodLabel("Semestre 2", "A002"))
    }
}

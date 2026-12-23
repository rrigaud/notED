package app.noted.shared.domain.calculator

import app.noted.shared.model.ComputedSubject
import app.noted.shared.model.PeriodSummary
import app.noted.shared.model.TargetGradeResult

/**
 * Calculateur d'objectif (Pack Pro) :
 * détermine la note exacte à obtenir au prochain devoir pour atteindre une moyenne cible
 * (en matière ou en moyenne générale en boostant une matière choisie).
 */
object TargetGradeCalculator {

    fun calculateRequiredGradeForGeneralAverage(
        periodSummary: PeriodSummary,
        subjectCode: String,
        targetGeneralAverageOn20: Double,
        nextCoefficient: Double,
        outOf: Double = 20.0,
    ): TargetGradeResult? {
        val targetSubject = periodSummary.subjects.firstOrNull { it.code == subjectCode } ?: return null
        val eligibleSubjects = periodSummary.subjects.filter { it.average != null && it.coefficient > 0.0 }
        val totalCoef = eligibleSubjects.sumOf { it.coefficient }
        if (totalCoef <= 0.0) return null

        val otherWeightedSum = eligibleSubjects
            .filter { it.code != subjectCode }
            .sumOf { (it.average ?: 0.0) * it.coefficient }

        val neededSubjectAverage = ((targetGeneralAverageOn20 * totalCoef) - otherWeightedSum) / targetSubject.coefficient
        return calculateRequiredGrade(
            subject = targetSubject,
            targetAverageOn20 = neededSubjectAverage,
            nextCoefficient = nextCoefficient,
            outOf = outOf,
        )
    }

    fun calculateRequiredGrade(
        subject: ComputedSubject,
        targetAverageOn20: Double,
        nextCoefficient: Double,
        outOf: Double = 20.0,
    ): TargetGradeResult {
        val safeOutOf = if (outOf > 0.0) outOf else 20.0
        val safeCoef = if (nextCoefficient > 0.0) nextCoefficient else 1.0

        var currentWeightedSum = 0.0
        var currentTotalCoef = 0.0

        for (grade in subject.grades) {
            if (!grade.isSignificant || grade.isExcludedStatus) continue
            val valueOn20 = grade.valueOn20 ?: continue
            if (grade.coefficient <= 0.0) continue
            currentWeightedSum += valueOn20 * grade.coefficient
            currentTotalCoef += grade.coefficient
        }

        val requiredOn20Raw =
            ((targetAverageOn20 * (currentTotalCoef + safeCoef)) - currentWeightedSum) / safeCoef
        val requiredOn20 = GradeParser.roundTo2Decimals(requiredOn20Raw)
        val requiredGrade = GradeParser.roundTo2Decimals((requiredOn20Raw / 20.0) * safeOutOf)

        val isAlreadyGuaranteed = requiredOn20Raw <= 0.0
        val isAchievable = requiredOn20Raw <= 20.0

        val message = when {
            isAlreadyGuaranteed ->
                "Objectif déjà garanti, même avec 0/${formatOutOf(safeOutOf)}."
            isAchievable ->
                "Il faut obtenir ${formatFrench(requiredGrade)}/${formatOutOf(safeOutOf)}."
            else ->
                "Mathématiquement inatteignable en un devoir (${formatFrench(requiredGrade)}/${formatOutOf(safeOutOf)} nécessaires)."
        }

        return TargetGradeResult(
            requiredGrade = requiredGrade,
            requiredOn20 = requiredOn20,
            outOf = safeOutOf,
            isAchievable = isAchievable,
            isAlreadyGuaranteed = isAlreadyGuaranteed,
            message = message,
        )
    }

    private fun formatOutOf(outOf: Double): String {
        val asInt = outOf.toLong()
        return if (outOf == asInt.toDouble()) asInt.toString() else outOf.toString().replace('.', ',')
    }

    private fun formatFrench(value: Double): String =
        GradeParser.roundTo2Decimals(value).toString().replace('.', ',')
}

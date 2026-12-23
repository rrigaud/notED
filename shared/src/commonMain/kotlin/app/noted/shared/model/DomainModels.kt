package app.noted.shared.model

import kotlinx.serialization.Serializable

/**
 * Note fictive ajoutée dans le simulateur « Et si… » (Pack Pro).
 */
@Serializable
data class SimulatedGrade(
    val id: String,
    val subjectCode: String,
    val subSubjectCode: String = "",
    val title: String = "Devoir simulé",
    val value: Double,
    val outOf: Double = 20.0,
    val coefficient: Double = 1.0,
) {
    val valueOn20: Double
        get() = if (outOf > 0.0) (value / outOf) * 20.0 else 0.0
}

/**
 * Note normalisée prête à l'affichage et au calcul.
 */
data class ComputedGrade(
    val id: String,
    val title: String,
    val date: String,
    val rawValue: String,
    val outOf: Double,
    val valueOn20: Double?,
    val coefficient: Double,
    val classAverageOn20: Double?,
    val classMinOn20: Double?,
    val classMaxOn20: Double?,
    val isSignificant: Boolean,
    val isExcludedStatus: Boolean,
    val isSimulated: Boolean = false,
    val periodCode: String = "",
    val periodShortLabel: String = "",
    val subjectCode: String = "",
    val subjectName: String = "",
    val subjectCoefficient: Double = 1.0,
    val subSubjectCode: String = "",
    val subSubjectLabel: String = "",
)

/**
 * Résultat du calcul d'une sous-matière éventuelle.
 */
data class ComputedSubSubject(
    val code: String,
    val label: String,
    val average: Double?,
    val classAverage: Double?,
    val grades: List<ComputedGrade>,
)

/**
 * Résultat du calcul pour une matière donnée sur une période.
 */
data class ComputedSubject(
    val code: String,
    val name: String,
    val coefficient: Double,
    val average: Double?,
    val classAverage: Double?,
    val classMin: Double?,
    val classMax: Double?,
    val grades: List<ComputedGrade>,
    val subSubjects: List<ComputedSubSubject> = emptyList(),
)

/**
 * Point d'évolution chronologique pour les graphiques (Swift Charts / Compose).
 */
data class EvolutionPoint(
    val date: String,
    val label: String,
    val average: Double,
    val classAverage: Double? = null,
)

/**
 * Barre d'histogramme comparant les périodes écoulées (T1/T2, T1/T2/T3 ou S1/S2).
 */
data class PeriodBarEntry(
    val periodCode: String,
    val shortLabel: String,
    val average: Double,
    val classAverage: Double?,
)

/**
 * Synthèse complète d'une période (Trimestre 1/2/3, Semestre 1/2 ou Année).
 */
data class PeriodSummary(
    val periodCode: String,
    val periodLabel: String,
    val shortLabel: String = periodCode,
    val generalAverage: Double?,
    val classGeneralAverage: Double?,
    val classGeneralMin: Double? = null,
    val classGeneralMax: Double? = null,
    val gapWithClass: Double?,
    val subjects: List<ComputedSubject>,
    val evolution: List<EvolutionPoint>,
)

/**
 * Comparaison entre les moyennes réelles et celles obtenues avec des notes simulées.
 */
data class SimulationComparison(
    val baseline: PeriodSummary,
    val simulated: PeriodSummary,
    val generalAverageDelta: Double?,
    val subjectDeltas: Map<String, Double>,
)

/**
 * Résultat du calculateur d'objectif (Pack Pro).
 */
data class TargetGradeResult(
    val requiredGrade: Double,
    val requiredOn20: Double,
    val outOf: Double,
    val isAchievable: Boolean,
    val isAlreadyGuaranteed: Boolean,
    val message: String,
)

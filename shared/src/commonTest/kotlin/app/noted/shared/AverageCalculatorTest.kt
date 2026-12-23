package app.noted.shared

import app.noted.shared.domain.calculator.AverageCalculator
import app.noted.shared.model.DisciplineDto
import app.noted.shared.model.EnsembleMatieresDto
import app.noted.shared.model.GradeDto
import app.noted.shared.model.NotesPayloadDto
import app.noted.shared.model.PeriodDto
import app.noted.shared.model.SimulatedGrade
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AverageCalculatorTest {
    private fun samplePayload(): NotesPayloadDto = NotesPayloadDto(
        periodes = listOf(
            PeriodDto(
                idPeriode = "A001",
                codePeriode = "A001",
                periode = "Trimestre 1",
                ensembleMatieres = EnsembleMatieresDto(
                    disciplines = listOf(
                        DisciplineDto(codeMatiere = "MATH", discipline = "Mathématiques", coef = 3.0),
                        DisciplineDto(codeMatiere = "FRAN", discipline = "Français", coef = 1.0),
                        DisciplineDto(
                            codeMatiere = "FRAN",
                            codeSousMatiere = "GRAM",
                            discipline = "Grammaire",
                            sousMatiere = true,
                        ),
                    ),
                ),
            ),
        ),
        notes = listOf(
            // MATH : 16/20 (coef 2) + 8/10 -> 16/20 (coef 1) = 16.00
            GradeDto(id = 1, codePeriode = "A001", codeMatiere = "MATH", devoir = "DS1", valeur = "16", noteSur = "20", coef = "2", moyenneClasse = "12", date = "2026-09-15"),
            GradeDto(id = 2, codePeriode = "A001", codeMatiere = "MATH", devoir = "Interro", valeur = "8", noteSur = "10", coef = "1", moyenneClasse = "6", date = "2026-10-01"),
            // Ignorées
            GradeDto(id = 3, codePeriode = "A001", codeMatiere = "MATH", devoir = "Absent", valeur = "Abs", noteSur = "20", coef = "3", date = "2026-10-10"),
            GradeDto(id = 4, codePeriode = "A001", codeMatiere = "MATH", devoir = "Bonus", valeur = "4", noteSur = "20", coef = "2", nonSignificatif = true, date = "2026-10-12"),
            // FRAN : 12/20 (coef 1) avec sous-matière GRAM
            GradeDto(id = 5, codePeriode = "A001", codeMatiere = "FRAN", codeSousMatiere = "GRAM", devoir = "Grammaire", valeur = "12", noteSur = "20", coef = "1", moyenneClasse = "10", date = "2026-09-20"),
        ),
    )

    @Test
    fun computesSubjectAndWeightedGeneralAverages() {
        val summary = AverageCalculator.computePeriod(samplePayload(), "A001")

        val math = summary.subjects.first { it.code == "MATH" }
        val fran = summary.subjects.first { it.code == "FRAN" }

        assertEquals(16.0, math.average)
        assertEquals(12.0, math.classAverage)
        assertEquals(12.0, fran.average)
        assertEquals(10.0, fran.classAverage)
        assertEquals(1, fran.subSubjects.size)
        assertEquals("Grammaire", fran.subSubjects.first().label)

        // (16 * 3 + 12 * 1) / 4 = 15.00
        assertEquals(15.0, summary.generalAverage)
        // (12 * 3 + 10 * 1) / 4 = 11.50
        assertEquals(11.5, summary.classGeneralAverage)
        assertEquals(3.5, summary.gapWithClass)
    }

    @Test
    fun computesSimulationDelta() {
        val sim = listOf(
            SimulatedGrade(
                id = "1",
                subjectCode = "FRAN",
                title = "DS simulé",
                value = 18.0,
                outOf = 20.0,
                coefficient = 1.0,
            ),
        )
        val comparison = AverageCalculator.compareWithSimulation(samplePayload(), "A001", sim)

        // FRAN passe de 12 à 15 (+3.00), Générale de 15.00 à 15.75 (+0.75)
        assertEquals(15.0, comparison.baseline.generalAverage)
        assertEquals(15.75, comparison.simulated.generalAverage)
        assertEquals(0.75, comparison.generalAverageDelta)
        assertEquals(3.0, comparison.subjectDeltas["FRAN"])
    }

    @Test
    fun buildsEvolutionPoints() {
        val summary = AverageCalculator.computePeriod(samplePayload(), "A001")
        assertTrue(summary.evolution.isNotEmpty())
        assertNotNull(summary.evolution.lastOrNull())
    }

    @Test
    fun computesAnnualAverageAsSimpleMeanOfActivePeriods() {
        val payload = NotesPayloadDto(
            periodes = listOf(
                PeriodDto(
                    idPeriode = "A001",
                    codePeriode = "A001",
                    periode = "Trimestre 1",
                    ensembleMatieres = EnsembleMatieresDto(
                        disciplines = listOf(DisciplineDto(codeMatiere = "MATH", discipline = "Mathématiques", coef = 1.0)),
                    ),
                ),
                PeriodDto(
                    idPeriode = "A002",
                    codePeriode = "A002",
                    periode = "Trimestre 2",
                    ensembleMatieres = EnsembleMatieresDto(
                        disciplines = listOf(DisciplineDto(codeMatiere = "MATH", discipline = "Mathématiques", coef = 1.0)),
                    ),
                ),
                PeriodDto(
                    idPeriode = "X001",
                    codePeriode = "X001",
                    periode = "Relevé intermédiaire",
                    ensembleMatieres = EnsembleMatieresDto(
                        disciplines = listOf(DisciplineDto(codeMatiere = "MATH", discipline = "Mathématiques", coef = 1.0)),
                    ),
                ),
            ),
            notes = listOf(
                // T1 : 3 notes à 14 -> moyenne 14.00
                GradeDto(id = 1, codePeriode = "A001", codeMatiere = "MATH", devoir = "D1", valeur = "14", noteSur = "20", coef = "1", date = "2026-09-10"),
                GradeDto(id = 2, codePeriode = "A001", codeMatiere = "MATH", devoir = "D2", valeur = "14", noteSur = "20", coef = "1", date = "2026-10-10"),
                GradeDto(id = 3, codePeriode = "A001", codeMatiere = "MATH", devoir = "D3", valeur = "14", noteSur = "20", coef = "1", date = "2026-11-10"),
                // T2 : 1 note à 16 -> moyenne 16.00 (moyenne simple T1/T2 = 15.00, pas 14.50)
                GradeDto(id = 4, codePeriode = "A002", codeMatiere = "MATH", devoir = "D4", valeur = "16", noteSur = "20", coef = "1", date = "2026-12-10"),
                // Relevé intermédiaire masqué : 2/20 (ne doit PAS impacter la moyenne annuelle si exclu)
                GradeDto(id = 5, codePeriode = "X001", codeMatiere = "MATH", devoir = "RI", valeur = "2", noteSur = "20", coef = "1", date = "2026-11-20"),
            ),
        )

        val annual = AverageCalculator.computeAnnualSummary(
            payload = payload,
            includedPeriodCodes = setOf("A001", "A002"),
        )
        assertEquals(15.0, annual.generalAverage)
        assertEquals(15.0, annual.subjects.first().average)
    }
}

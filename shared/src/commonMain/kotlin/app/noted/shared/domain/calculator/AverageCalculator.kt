package app.noted.shared.domain.calculator

import app.noted.shared.model.ComputedGrade
import app.noted.shared.model.ComputedSubSubject
import app.noted.shared.model.ComputedSubject
import app.noted.shared.model.DisciplineDto
import app.noted.shared.model.EvolutionPoint
import app.noted.shared.model.GradeDto
import app.noted.shared.model.NotesPayloadDto
import app.noted.shared.model.PeriodBarEntry
import app.noted.shared.model.PeriodDto
import app.noted.shared.model.PeriodSummary
import app.noted.shared.model.SimulatedGrade
import app.noted.shared.model.SimulationComparison

/**
 * Moteur déterministe de calcul des moyennes EcoleDirecte.
 *
 * - Normalise toutes les notes sur `/20`.
 * - Ignore `nonSignificatif == true` et les statuts spéciaux (`Abs`, `Disp`, `NE`, `EA`, `ND`…).
 * - Supporte les sous-matières (`codeSousMatiere`).
 * - Calcule la moyenne générale pondérée ainsi que la moyenne générale de la classe en parallèle.
 * - Supporte les notes fictives du simulateur « Et si… ».
 */
object AverageCalculator {

    const val ANNUAL_PERIOD_CODE = "ALL_YEAR"

    /**
     * Retourne les périodes exploitables (en excluant les périodes annuelles si des trimestres/semestres existent).
     */
    fun selectablePeriods(payload: NotesPayloadDto): List<PeriodDto> {
        val nonAnnual = payload.periodes.filter { !it.annuel }
        return nonAnnual.ifEmpty { payload.periodes }
    }

    /**
     * Transforme un libellé EcoleDirecte en étiquette compacte (`"Trimestre 1"` -> `"T1"`, `"Semestre 2"` -> `"S2"`).
     */
    fun shortPeriodLabel(periodLabel: String, periodCode: String): String {
        if (periodCode == ANNUAL_PERIOD_CODE) return "Année"
        val lower = periodLabel.trim().lowercase()
        val digit = Regex("([1-9])").find(lower)?.value
        return when {
            lower.contains("semestre") && digit != null -> "S$digit"
            lower.contains("trimestre") && digit != null -> "T$digit"
            lower.contains("ann") -> "Année"
            periodLabel.isNotBlank() && periodLabel.length <= 6 -> periodLabel.trim()
            else -> periodCode
        }
    }

    /**
     * Retourne les barres d'histogramme des périodes ayant au moins une note (affiché dès la 2e période).
     */
    fun computePeriodComparison(
        payload: NotesPayloadDto,
        includedPeriodCodes: Set<String>? = null,
    ): List<PeriodBarEntry> {
        val periods = selectablePeriods(payload).filter {
            includedPeriodCodes == null || it.codePeriode in includedPeriodCodes
        }
        return periods.mapNotNull { period ->
            val summary = computePeriod(payload, period.codePeriode)
            val avg = summary.generalAverage ?: return@mapNotNull null
            PeriodBarEntry(
                periodCode = period.codePeriode,
                shortLabel = shortPeriodLabel(period.periode, period.codePeriode),
                average = avg,
                classAverage = summary.classGeneralAverage,
            )
        }
    }

    /**
     * Synthèse annuelle agrégeant dynamiquement les périodes actives (moyenne simple des périodes).
     */
    fun computeAnnualSummary(
        payload: NotesPayloadDto,
        simulatedGrades: List<SimulatedGrade> = emptyList(),
        includedPeriodCodes: Set<String>? = null,
    ): PeriodSummary = computePeriod(
        payload = payload,
        periodCode = ANNUAL_PERIOD_CODE,
        simulatedGrades = simulatedGrades,
        includedPeriodCodes = includedPeriodCodes,
    )

    /**
     * Toutes les notes du [PeriodSummary] triées de la plus récente à la plus ancienne.
     */
    fun allChronologicalGrades(summary: PeriodSummary): List<ComputedGrade> =
        summary.subjects
            .flatMap { it.grades }
            .sortedWith(compareByDescending<ComputedGrade> { it.date }.thenByDescending { it.id })

    /**
     * Calcule la synthèse complète d'une période donnée (ou [ANNUAL_PERIOD_CODE] pour l'année).
     */
    fun computePeriod(
        payload: NotesPayloadDto,
        periodCode: String,
        simulatedGrades: List<SimulatedGrade> = emptyList(),
        includedPeriodCodes: Set<String>? = null,
    ): PeriodSummary {
        val isAnnual = periodCode == ANNUAL_PERIOD_CODE
        val allSelectable = selectablePeriods(payload)
        val selectable = if (isAnnual && !includedPeriodCodes.isNullOrEmpty()) {
            allSelectable.filter { it.codePeriode in includedPeriodCodes }.ifEmpty { allSelectable }
        } else {
            allSelectable
        }
        val selectableCodes = selectable.map { it.codePeriode }.toSet()
        val periodLabelsByCode = selectable.associate {
            it.codePeriode to shortPeriodLabel(it.periode, it.codePeriode)
        }

        if (isAnnual && selectable.isNotEmpty()) {
            return computeAnnualFromPeriods(
                payload = payload,
                periods = selectable,
                simulatedGrades = simulatedGrades,
            )
        }

        val period = if (isAnnual) {
            selectable.lastOrNull() ?: payload.periodes.firstOrNull()
        } else {
            payload.periodes.firstOrNull { it.codePeriode == periodCode || it.idPeriode == periodCode }
        }

        val disciplines = if (isAnnual) {
            selectable.flatMap { it.ensembleMatieres?.disciplines.orEmpty() }
        } else {
            period?.ensembleMatieres?.disciplines.orEmpty()
        }
        val disciplineByCode = buildDisciplineMap(disciplines)
        val subDisciplineLabels = buildSubDisciplineLabels(disciplines)

        val scopedRawNotes = if (isAnnual) {
            payload.notes.filter { selectableCodes.isEmpty() || it.codePeriode in selectableCodes }
        } else {
            payload.notes.filter { it.codePeriode == periodCode }
        }

        val subjectNamesByCode = buildMap<String, String> {
            for (d in disciplines) {
                if (!d.sousMatiere && !d.groupeMatiere && d.codeMatiere.isNotBlank() && d.discipline.isNotBlank()) {
                    if (d.codeMatiere !in this) put(d.codeMatiere, d.discipline)
                }
            }
            for (n in scopedRawNotes) {
                if (n.codeMatiere.isNotBlank() && n.libelleMatiere.isNotBlank()) {
                    if (n.codeMatiere !in this) put(n.codeMatiere, n.libelleMatiere)
                }
            }
        }

        val realBySubject = scopedRawNotes
            .groupBy { it.codeMatiere }
            .mapValues { (subjectCode, list) ->
                val disc = disciplineByCode[subjectCode]
                val sName = subjectNamesByCode[subjectCode] ?: subjectCode
                val sCoef = disc?.coef?.takeIf { it > 0.0 } ?: 1.0
                list.map {
                    toComputedGrade(
                        dto = it,
                        subLabels = subDisciplineLabels,
                        periodShortLabel = periodLabelsByCode[it.codePeriode] ?: shortPeriodLabel(it.codePeriode, it.codePeriode),
                        subjectName = sName,
                        subjectCoefficient = sCoef,
                    )
                }
            }

        val simBySubject = simulatedGrades
            .groupBy { it.subjectCode }
            .mapValues { (subjectCode, list) ->
                val disc = disciplineByCode[subjectCode]
                val sName = subjectNamesByCode[subjectCode] ?: subjectCode
                val sCoef = disc?.coef?.takeIf { it > 0.0 } ?: 1.0
                val pLabel = if (isAnnual) "Année" else (periodLabelsByCode[periodCode] ?: periodCode)
                list.map {
                    toComputedGrade(
                        sim = it,
                        subLabels = subDisciplineLabels,
                        periodCode = periodCode,
                        periodShortLabel = pLabel,
                        subjectName = sName,
                        subjectCoefficient = sCoef,
                    )
                }
            }

        val subjectCodes = (realBySubject.keys + simBySubject.keys + disciplineByCode.keys)
            .filter { code -> code.isNotBlank() }
            .distinct()

        val computedSubjects = subjectCodes.mapNotNull { code ->
            val gradesForSubject = (realBySubject[code].orEmpty() + simBySubject[code].orEmpty())
                .sortedWith(compareBy({ it.date }, { it.id }))
            val discipline = disciplineByCode[code]

            // Ne pas inclure une ligne de groupe sans note
            if (gradesForSubject.isEmpty() && (discipline == null || discipline.groupeMatiere)) {
                return@mapNotNull null
            }

            val subjectName = subjectNamesByCode[code] ?: code
            val subjectCoef = discipline?.coef?.takeIf { it > 0.0 } ?: 1.0

            val subSubjects = buildSubSubjects(gradesForSubject, subDisciplineLabels)
            val average = computeWeightedAverage(gradesForSubject) { it.valueOn20 }
                ?: if (!isAnnual) GradeParser.parseNumber(discipline?.moyenne)?.let { GradeParser.roundTo2Decimals(it) } else null

            val classAverage = computeClassAverageFromGrades(gradesForSubject)
                ?: if (!isAnnual) GradeParser.parseNumber(discipline?.moyenneClasse)?.let { GradeParser.roundTo2Decimals(it) } else null

            val classMin = (if (!isAnnual) GradeParser.parseNumber(discipline?.moyenneMin)?.let { GradeParser.roundTo2Decimals(it) } else null)
                ?: gradesForSubject.mapNotNull { it.classMinOn20 }.minOrNull()?.let { GradeParser.roundTo2Decimals(it) }

            val classMax = (if (!isAnnual) GradeParser.parseNumber(discipline?.moyenneMax)?.let { GradeParser.roundTo2Decimals(it) } else null)
                ?: gradesForSubject.mapNotNull { it.classMaxOn20 }.maxOrNull()?.let { GradeParser.roundTo2Decimals(it) }

            ComputedSubject(
                code = code,
                name = subjectName,
                coefficient = subjectCoef,
                average = average,
                classAverage = classAverage,
                classMin = classMin,
                classMax = classMax,
                grades = gradesForSubject,
                subSubjects = subSubjects,
            )
        }.sortedBy { it.name.lowercase() }

        val generalAverage = computeGeneralAverage(computedSubjects) { it.average }
        val classGeneralAverage = computeGeneralAverage(computedSubjects) { it.classAverage }
            ?: if (!isAnnual) {
                GradeParser.parseNumber(period?.ensembleMatieres?.moyenneClasse)
                    ?.let { GradeParser.roundTo2Decimals(it) }
            } else {
                null
            }

        val gap = if (generalAverage != null && classGeneralAverage != null) {
            GradeParser.roundTo2Decimals(generalAverage - classGeneralAverage)
        } else {
            null
        }

        val classGeneralMin = (if (!isAnnual) {
            GradeParser.parseNumber(period?.ensembleMatieres?.moyenneMin)
                ?.let { GradeParser.roundTo2Decimals(it) }
        } else {
            null
        }) ?: computeGeneralAverage(computedSubjects) { it.classMin }
        val classGeneralMax = (if (!isAnnual) {
            GradeParser.parseNumber(period?.ensembleMatieres?.moyenneMax)
                ?.let { GradeParser.roundTo2Decimals(it) }
        } else {
            null
        }) ?: computeGeneralAverage(computedSubjects) { it.classMax }

        val evolution = computeGeneralEvolution(
            periodCode = periodCode,
            realGrades = scopedRawNotes,
            disciplineByCode = disciplineByCode,
            simulatedGrades = simulatedGrades,
        )

        val resolvedLabel = if (isAnnual) "Année" else (period?.periode?.takeIf { it.isNotBlank() } ?: periodCode)
        return PeriodSummary(
            periodCode = periodCode,
            periodLabel = resolvedLabel,
            shortLabel = shortPeriodLabel(resolvedLabel, periodCode),
            generalAverage = generalAverage,
            classGeneralAverage = classGeneralAverage,
            classGeneralMin = classGeneralMin,
            classGeneralMax = classGeneralMax,
            gapWithClass = gap,
            subjects = computedSubjects,
            evolution = evolution,
        )
    }

    /**
     * Moyenne annuelle = moyenne simple des moyennes des périodes actives (ex. `(T1 + T2) / 2`),
     * cohérente avec les bulletins scolaires et l'histogramme comparatif.
     */
    private fun computeAnnualFromPeriods(
        payload: NotesPayloadDto,
        periods: List<PeriodDto>,
        simulatedGrades: List<SimulatedGrade>,
    ): PeriodSummary {
        val lastActiveCode = periods.lastOrNull { p ->
            payload.notes.any { it.codePeriode == p.codePeriode }
        }?.codePeriode ?: periods.last().codePeriode

        val periodSummaries = periods.map { period ->
            val sims = if (simulatedGrades.isNotEmpty() && period.codePeriode == lastActiveCode) {
                simulatedGrades
            } else {
                emptyList()
            }
            computePeriod(payload, period.codePeriode, sims)
        }

        val allSubjectsByCode = mutableMapOf<String, MutableList<ComputedSubject>>()
        for (summary in periodSummaries) {
            for (subject in summary.subjects) {
                allSubjectsByCode.getOrPut(subject.code) { mutableListOf() }.add(subject)
            }
        }

        val annualSubjects = allSubjectsByCode.map { (code, entries) ->
            val latest = entries.last()
            val avgList = entries.mapNotNull { it.average }
            val clsAvgList = entries.mapNotNull { it.classAverage }
            val minVal = entries.mapNotNull { it.classMin }.minOrNull()
            val maxVal = entries.mapNotNull { it.classMax }.maxOrNull()
            val allGrades = entries.flatMap { it.grades }
                .sortedWith(compareBy({ it.date }, { it.id }))
            val allSubSubjects = entries.flatMap { it.subSubjects }
                .groupBy { it.code }
                .map { (subCode, subs) ->
                    val subAvgList = subs.mapNotNull { it.average }
                    val subClsList = subs.mapNotNull { it.classAverage }
                    ComputedSubSubject(
                        code = subCode,
                        label = subs.last().label,
                        average = subAvgList.takeIf { it.isNotEmpty() }?.let { GradeParser.roundTo2Decimals(it.average()) },
                        classAverage = subClsList.takeIf { it.isNotEmpty() }?.let { GradeParser.roundTo2Decimals(it.average()) },
                        grades = subs.flatMap { it.grades }.sortedWith(compareBy({ it.date }, { it.id })),
                    )
                }
                .sortedBy { it.label.lowercase() }

            ComputedSubject(
                code = code,
                name = latest.name,
                coefficient = latest.coefficient,
                average = avgList.takeIf { it.isNotEmpty() }?.let { GradeParser.roundTo2Decimals(it.average()) },
                classAverage = clsAvgList.takeIf { it.isNotEmpty() }?.let { GradeParser.roundTo2Decimals(it.average()) },
                classMin = minVal,
                classMax = maxVal,
                grades = allGrades,
                subSubjects = allSubSubjects,
            )
        }.sortedBy { it.name.lowercase() }

        val periodGeneralAvgs = periodSummaries.mapNotNull { it.generalAverage }
        val periodClassAvgs = periodSummaries.mapNotNull { it.classGeneralAverage }

        val generalAverage = periodGeneralAvgs.takeIf { it.isNotEmpty() }
            ?.let { GradeParser.roundTo2Decimals(it.average()) }
            ?: computeGeneralAverage(annualSubjects) { it.average }
        val classGeneralAverage = periodClassAvgs.takeIf { it.isNotEmpty() }
            ?.let { GradeParser.roundTo2Decimals(it.average()) }
            ?: computeGeneralAverage(annualSubjects) { it.classAverage }

        val gap = if (generalAverage != null && classGeneralAverage != null) {
            GradeParser.roundTo2Decimals(generalAverage - classGeneralAverage)
        } else {
            null
        }

        val activeCodes = periods.map { it.codePeriode }.toSet()
        val scopedRawNotes = payload.notes.filter { it.codePeriode in activeCodes }
        val disciplines = periods.flatMap { it.ensembleMatieres?.disciplines.orEmpty() }
        val evolution = computeGeneralEvolution(
            periodCode = ANNUAL_PERIOD_CODE,
            realGrades = scopedRawNotes,
            disciplineByCode = buildDisciplineMap(disciplines),
            simulatedGrades = simulatedGrades,
        )

        val periodGeneralMins = periodSummaries.mapNotNull { it.classGeneralMin }
        val periodGeneralMaxs = periodSummaries.mapNotNull { it.classGeneralMax }
        val classGeneralMin = periodGeneralMins.takeIf { it.isNotEmpty() }
            ?.let { GradeParser.roundTo2Decimals(it.average()) }
        val classGeneralMax = periodGeneralMaxs.takeIf { it.isNotEmpty() }
            ?.let { GradeParser.roundTo2Decimals(it.average()) }

        return PeriodSummary(
            periodCode = ANNUAL_PERIOD_CODE,
            periodLabel = "Année",
            shortLabel = "Année",
            generalAverage = generalAverage,
            classGeneralAverage = classGeneralAverage,
            classGeneralMin = classGeneralMin,
            classGeneralMax = classGeneralMax,
            gapWithClass = gap,
            subjects = annualSubjects,
            evolution = evolution,
        )
    }

    /**
     * Compare les moyennes réelles et simulées pour afficher les deltas (`+0,42 pt`).
     */
    fun compareWithSimulation(
        payload: NotesPayloadDto,
        periodCode: String,
        simulatedGrades: List<SimulatedGrade>,
        includedPeriodCodes: Set<String>? = null,
    ): SimulationComparison {
        val baseline = computePeriod(payload, periodCode, includedPeriodCodes = includedPeriodCodes)
        val simulated = computePeriod(payload, periodCode, simulatedGrades, includedPeriodCodes = includedPeriodCodes)

        val generalDelta = if (baseline.generalAverage != null && simulated.generalAverage != null) {
            GradeParser.roundTo2Decimals(simulated.generalAverage - baseline.generalAverage)
        } else {
            null
        }

        val baseByCode = baseline.subjects.associateBy { it.code }
        val subjectDeltas = buildMap {
            for (subject in simulated.subjects) {
                val baseAvg = baseByCode[subject.code]?.average
                val simAvg = subject.average
                if (baseAvg != null && simAvg != null) {
                    val delta = GradeParser.roundTo2Decimals(simAvg - baseAvg)
                    if (delta != 0.0) {
                        put(subject.code, delta)
                    }
                }
            }
        }

        return SimulationComparison(
            baseline = baseline,
            simulated = simulated,
            generalAverageDelta = generalDelta,
            subjectDeltas = subjectDeltas,
        )
    }

    /**
     * Calcule la moyenne pondérée d'une liste de notes significatives (ramenées sur 20).
     */
    fun computeWeightedAverage(
        grades: List<ComputedGrade>,
        valueSelector: (ComputedGrade) -> Double?,
    ): Double? {
        var weightedSum = 0.0
        var totalCoef = 0.0

        for (grade in grades) {
            if (!grade.isSignificant || grade.isExcludedStatus) continue
            val value = valueSelector(grade) ?: continue
            val coef = grade.coefficient
            if (coef <= 0.0) continue
            weightedSum += value * coef
            totalCoef += coef
        }

        if (totalCoef <= 0.0) return null
        return GradeParser.roundTo2Decimals(weightedSum / totalCoef)
    }

    /**
     * Calcule l'évolution chronologique de la moyenne d'une matière à chaque nouvelle note significative.
     */
    fun computeSubjectEvolution(subject: ComputedSubject): List<EvolutionPoint> {
        val eligible = subject.grades
            .filter { it.isSignificant && !it.isExcludedStatus && it.valueOn20 != null }
            .sortedWith(compareBy({ it.date }, { it.id }))

        val cumulative = mutableListOf<ComputedGrade>()
        val points = mutableListOf<EvolutionPoint>()
        for (grade in eligible) {
            cumulative += grade
            val avg = computeWeightedAverage(cumulative) { it.valueOn20 } ?: continue
            val clsAvg = computeWeightedAverage(cumulative.filter { !it.isSimulated }) { it.classAverageOn20 }
            points += EvolutionPoint(
                date = grade.date,
                label = grade.title,
                average = avg,
                classAverage = clsAvg,
            )
        }
        return points
    }

    private fun computeGeneralAverage(
        subjects: List<ComputedSubject>,
        averageSelector: (ComputedSubject) -> Double?,
    ): Double? {
        var weightedSum = 0.0
        var totalCoef = 0.0

        for (subject in subjects) {
            val avg = averageSelector(subject) ?: continue
            val coef = subject.coefficient
            if (coef <= 0.0) continue
            weightedSum += avg * coef
            totalCoef += coef
        }

        if (totalCoef <= 0.0) return null
        return GradeParser.roundTo2Decimals(weightedSum / totalCoef)
    }

    private fun computeClassAverageFromGrades(grades: List<ComputedGrade>): Double? =
        computeWeightedAverage(grades.filter { !it.isSimulated }) { it.classAverageOn20 }

    private fun computeGeneralEvolution(
        periodCode: String,
        realGrades: List<GradeDto>,
        disciplineByCode: Map<String, DisciplineDto>,
        simulatedGrades: List<SimulatedGrade>,
    ): List<EvolutionPoint> {
        data class TimedGrade(val subjectCode: String, val date: String, val sortKey: String, val grade: ComputedGrade)

        val emptyLabels = emptyMap<Pair<String, String>, String>()
        val allTimed = realGrades.map { dto ->
            TimedGrade(
                subjectCode = dto.codeMatiere,
                date = dto.date.ifBlank { dto.dateSaisie },
                sortKey = "${dto.date.ifBlank { dto.dateSaisie }}_${dto.id}",
                grade = toComputedGrade(dto, emptyLabels),
            )
        }.filter { it.grade.isSignificant && !it.grade.isExcludedStatus && it.grade.valueOn20 != null }
            .sortedBy { it.sortKey }

        if (allTimed.isEmpty() && simulatedGrades.isEmpty()) return emptyList()

        val bySubject = mutableMapOf<String, MutableList<ComputedGrade>>()
        val points = mutableListOf<EvolutionPoint>()

        // Regrouper par date pour produire une courbe lisible
        val groupedByDate = allTimed.groupBy { it.date }
        for ((date, items) in groupedByDate) {
            for (item in items) {
                bySubject.getOrPut(item.subjectCode) { mutableListOf() }.add(item.grade)
            }
            val avg = computeGeneralFromBuckets(bySubject, disciplineByCode) { it.valueOn20 } ?: continue
            val clsAvg = computeGeneralFromBuckets(bySubject, disciplineByCode) { it.classAverageOn20 }
            points += EvolutionPoint(
                date = date,
                label = date.ifBlank { periodCode },
                average = avg,
                classAverage = clsAvg,
            )
        }

        if (simulatedGrades.isNotEmpty()) {
            for (sim in simulatedGrades) {
                bySubject.getOrPut(sim.subjectCode) { mutableListOf() }.add(
                    toComputedGrade(sim, emptyLabels, periodCode, periodCode, sim.subjectCode, 1.0),
                )
            }
            computeGeneralFromBuckets(bySubject, disciplineByCode) { it.valueOn20 }?.let { avg ->
                points += EvolutionPoint(
                    date = "Simulation",
                    label = "Et si…",
                    average = avg,
                    classAverage = null,
                )
            }
        }

        return points
    }

    private fun computeGeneralFromBuckets(
        bySubject: Map<String, List<ComputedGrade>>,
        disciplineByCode: Map<String, DisciplineDto>,
        valueSelector: (ComputedGrade) -> Double?,
    ): Double? {
        var weightedSum = 0.0
        var totalCoef = 0.0
        for ((code, grades) in bySubject) {
            val subjectAvg = computeWeightedAverage(grades, valueSelector) ?: continue
            val coef = disciplineByCode[code]?.coef?.takeIf { it > 0.0 } ?: 1.0
            weightedSum += subjectAvg * coef
            totalCoef += coef
        }
        if (totalCoef <= 0.0) return null
        return GradeParser.roundTo2Decimals(weightedSum / totalCoef)
    }

    private fun buildSubSubjects(
        grades: List<ComputedGrade>,
        subLabels: Map<Pair<String, String>, String>,
    ): List<ComputedSubSubject> {
        val withSub = grades.filter { it.subSubjectCode.isNotBlank() }
        if (withSub.isEmpty()) return emptyList()

        return withSub.groupBy { it.subSubjectCode }
            .map { (subCode, subGrades) ->
                val label = subGrades.firstOrNull { it.subSubjectLabel.isNotBlank() }?.subSubjectLabel
                    ?: subLabels.entries.firstOrNull { it.key.second == subCode }?.value
                    ?: subCode
                ComputedSubSubject(
                    code = subCode,
                    label = label,
                    average = computeWeightedAverage(subGrades) { it.valueOn20 },
                    classAverage = computeClassAverageFromGrades(subGrades),
                    grades = subGrades,
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    private fun buildDisciplineMap(disciplines: List<DisciplineDto>): Map<String, DisciplineDto> {
        val map = mutableMapOf<String, DisciplineDto>()
        for (discipline in disciplines) {
            if (discipline.sousMatiere || discipline.groupeMatiere) continue
            if (discipline.codeMatiere.isNotBlank() && discipline.codeMatiere !in map) {
                map[discipline.codeMatiere] = discipline
            }
        }
        return map
    }

    private fun buildSubDisciplineLabels(
        disciplines: List<DisciplineDto>,
    ): Map<Pair<String, String>, String> = buildMap {
        for (discipline in disciplines) {
            if (discipline.codeSousMatiere.isNotBlank() && discipline.discipline.isNotBlank()) {
                put(discipline.codeMatiere to discipline.codeSousMatiere, discipline.discipline)
            }
        }
    }

    private fun toComputedGrade(
        dto: GradeDto,
        subLabels: Map<Pair<String, String>, String>,
        periodShortLabel: String = dto.codePeriode,
        subjectName: String = dto.libelleMatiere.ifBlank { dto.codeMatiere },
        subjectCoefficient: Double = 1.0,
    ): ComputedGrade {
        val outOf = GradeParser.parseNumber(dto.noteSur)?.takeIf { it > 0.0 } ?: 20.0
        val excluded = GradeParser.isExcludedStatus(dto.valeur)
        val valueOn20 = if (excluded) null else GradeParser.parseAndNormalizeTo20(dto.valeur, dto.noteSur)
        val classAvgOn20 = GradeParser.parseAndNormalizeTo20(dto.moyenneClasse, dto.noteSur)
        val classMinOn20 = GradeParser.parseAndNormalizeTo20(dto.minClasse, dto.noteSur)
        val classMaxOn20 = GradeParser.parseAndNormalizeTo20(dto.maxClasse, dto.noteSur)

        return ComputedGrade(
            id = dto.id.toString(),
            title = dto.devoir.ifBlank { dto.typeDevoir.ifBlank { "Évaluation" } },
            date = dto.date.ifBlank { dto.dateSaisie },
            rawValue = dto.valeur.trim(),
            outOf = outOf,
            valueOn20 = valueOn20?.let { GradeParser.roundTo2Decimals(it) },
            coefficient = GradeParser.parseCoefficient(dto.coef),
            classAverageOn20 = classAvgOn20?.let { GradeParser.roundTo2Decimals(it) },
            classMinOn20 = classMinOn20?.let { GradeParser.roundTo2Decimals(it) },
            classMaxOn20 = classMaxOn20?.let { GradeParser.roundTo2Decimals(it) },
            isSignificant = !dto.nonSignificatif,
            isExcludedStatus = excluded,
            isSimulated = false,
            periodCode = dto.codePeriode,
            periodShortLabel = periodShortLabel,
            subjectCode = dto.codeMatiere,
            subjectName = subjectName,
            subjectCoefficient = subjectCoefficient,
            subSubjectCode = dto.codeSousMatiere,
            subSubjectLabel = subLabels[dto.codeMatiere to dto.codeSousMatiere].orEmpty(),
        )
    }

    private fun toComputedGrade(
        sim: SimulatedGrade,
        subLabels: Map<Pair<String, String>, String>,
        periodCode: String = "",
        periodShortLabel: String = "",
        subjectName: String = sim.subjectCode,
        subjectCoefficient: Double = 1.0,
    ): ComputedGrade {
        val safeOutOf = if (sim.outOf > 0.0) sim.outOf else 20.0
        val valueOn20 = GradeParser.normalizeTo20(sim.value, safeOutOf)
            ?.let { GradeParser.roundTo2Decimals(it) }
        val formattedRaw = formatRawValue(sim.value)
        return ComputedGrade(
            id = "sim_${sim.id}",
            title = sim.title.ifBlank { "Devoir simulé" },
            date = "Simulation",
            rawValue = formattedRaw,
            outOf = safeOutOf,
            valueOn20 = valueOn20,
            coefficient = if (sim.coefficient > 0.0) sim.coefficient else 1.0,
            classAverageOn20 = null,
            classMinOn20 = null,
            classMaxOn20 = null,
            isSignificant = true,
            isExcludedStatus = false,
            isSimulated = true,
            periodCode = periodCode,
            periodShortLabel = periodShortLabel,
            subjectCode = sim.subjectCode,
            subjectName = subjectName,
            subjectCoefficient = subjectCoefficient,
            subSubjectCode = sim.subSubjectCode,
            subSubjectLabel = subLabels[sim.subjectCode to sim.subSubjectCode].orEmpty(),
        )
    }

    private fun formatRawValue(value: Double): String {
        val rounded = GradeParser.roundTo2Decimals(value)
        val asInt = rounded.toLong()
        return if (rounded == asInt.toDouble()) {
            asInt.toString()
        } else {
            rounded.toString().replace('.', ',')
        }
    }
}

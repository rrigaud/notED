package app.noted.client.views

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noted.client.MainUiState
import app.noted.client.MainViewModel
import app.noted.client.components.CompactWeatherGradeBar
import app.noted.client.components.EvolutionActiveGrade
import app.noted.client.components.EvolutionChart
import app.noted.client.components.EvolutionGradeDot
import app.noted.client.components.EvolutionPeriodBoundary
import app.noted.client.components.RadarChart
import app.noted.client.theme.NonCountedBadge
import app.noted.client.theme.NotEdCard
import app.noted.client.theme.NotEdPillSurface
import app.noted.client.theme.NotEdThemeId
import app.noted.client.theme.NumberFormatters
import app.noted.client.theme.PeriodDivider
import app.noted.client.theme.SubjectIconChoice
import app.noted.client.theme.SubjectIconGlyph
import app.noted.client.theme.SubjectPillDisplayMode
import app.noted.client.theme.highlighterActiveForeground
import app.noted.client.theme.highlighterPastelForeground
import app.noted.shared.domain.calculator.AverageCalculator
import app.noted.shared.model.ComputedGrade
import app.noted.shared.model.ComputedSubject
import app.noted.shared.model.PeriodSummary
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/**
 * Portage fidèle de `NotesView.swift` (tous les détails vérifiés ligne à ligne) :
 * - Bouton `MOY` figé à gauche + ruban des pastilles matières (`SubjectPillBadge`) respectant `subjectPillMode` et les personnalisations
 * - Mode `MOY` :
 *   1) Ligne du haut `68 dp` : **radar simplifié (`68×68`) à gauche** + **barre `MOY-GEN` à droite** (les deux ouvrent la vue d'ensemble Radar au clic) — **pas d'histogramme inline !**
 *   2) Courbe d'évolution dynamique : barre verticale magnétisée + date + note réelle `CODE · 17,5`, **synchronisée dans les 2 sens avec le scroll de la liste !**
 *   3) Liste unique compacte de `CompactGradeSheetRow` (repliées par défaut ; au clic/scroll la ligne active se déplie avec titre, `CoefBadge`, date, bordure gauche colorée et `min / moy / max`)
 * - Mode matière :
 *   1) Barre héro matière `68 dp` avec pastille **`SUBJ (coef)`**
 *   2) Courbe d'évolution avec points individuels + légende, **synchronisée dans les 2 sens avec le scroll !**
 *   3) Liste unique compacte de `CompactGradeSheetRow` avec pastille matière à gauche de chaque barre
 */
@Composable
fun NotesScreenContent(
    state: MainUiState,
    vm: MainViewModel,
    selectedSubjectCode: String?,
    onSelectSubjectCode: (String?) -> Unit,
) {
    val themeId = state.activeTheme
    val p = themeId.palette(isSystemInDarkTheme())
    val summary = state.periodSummary
    val subjects = remember(summary, state.subjectOrder) { vm.sortedSubjects(summary?.subjects.orEmpty()) }
    val activeSubject = selectedSubjectCode?.let { code -> subjects.firstOrNull { it.code == code } }
    var showRadarOverlay by remember { mutableStateOf(false) }

    if (summary == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Aucune note disponible pour cette période.", style = themeId.uiStyle(size = 14.sp, color = p.muted))
        }
        return
    }

    val isAnnual = state.selectedPeriodCode == AverageCalculator.ANNUAL_PERIOD_CODE

    Column(modifier = Modifier.fillMaxSize()) {
        // Ruban MOY figé + pastilles matières
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 2.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val isMoyActive = activeSubject == null
            NotEdPillSurface(
                themeId = themeId,
                color = if (isMoyActive) p.accent else p.cardFill,
                isActive = isMoyActive,
                strokeColor = if (!p.isHighlighter && !isMoyActive) p.cardBorder else null,
                modifier = Modifier.clickable { onSelectSubjectCode(null) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GridView,
                        contentDescription = null,
                        tint = if (isMoyActive) (if (p.isHighlighter) p.accent.highlighterActiveForeground else p.onAccent) else p.text,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "MOY",
                        style = themeId.uiStyle(
                            size = 12.5.sp,
                            weight = FontWeight.Bold,
                            color = if (isMoyActive) (if (p.isHighlighter) p.accent.highlighterActiveForeground else p.onAccent) else p.text,
                        ),
                    )
                }
            }

            LazyRow(
                contentPadding = PaddingValues(end = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(subjects, key = { it.code }) { subject ->
                    val isSelected = subject.code == activeSubject?.code
                    val color = vm.subjectColor(subject.code, subject.name).color
                    val icon = vm.subjectIcon(subject.code, subject.name)
                    SubjectPillBadge(
                        label = subject.code.ifBlank { subject.name.take(4) }.uppercase(),
                        icon = icon,
                        color = color,
                        pillMode = state.subjectPillMode,
                        themeId = themeId,
                        isSelected = isSelected,
                        compact = false,
                        modifier = Modifier.clickable { onSelectSubjectCode(subject.code) },
                    )
                }
            }
        }

        if (activeSubject != null) {
            androidx.compose.runtime.key(state.selectedPeriodCode, activeSubject.code) {
                SubjectNotesPane(
                    subject = activeSubject,
                    isAnnual = isAnnual,
                    showNonSignificant = state.showNonSignificant,
                    themeId = themeId,
                    vm = vm,
                )
            }
        } else {
            androidx.compose.runtime.key(state.selectedPeriodCode) {
                GeneralNotesPane(
                    summary = summary,
                    isAnnual = isAnnual,
                    showNonSignificant = state.showNonSignificant,
                    themeId = themeId,
                    vm = vm,
                    onExpandRadar = { showRadarOverlay = true },
                    onTapSelectedGrade = { onSelectSubjectCode(it.subjectCode) },
                )
            }
        }
    }

    if (showRadarOverlay) {
        RadarOverviewSheet(
            summary = summary,
            themeId = themeId,
            vm = vm,
            onSelectSubject = { code ->
                showRadarOverlay = false
                onSelectSubjectCode(code)
            },
            onDismiss = { showRadarOverlay = false },
        )
    }
}

@Composable
private fun GeneralNotesPane(
    summary: PeriodSummary,
    isAnnual: Boolean,
    showNonSignificant: Boolean,
    themeId: NotEdThemeId,
    vm: MainViewModel,
    onExpandRadar: () -> Unit,
    onTapSelectedGrade: (ComputedGrade) -> Unit,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val allGrades = remember(summary, showNonSignificant) {
        AverageCalculator.allChronologicalGrades(summary)
            .filter { showNonSignificant || !isHiddenNonCounted(it) }
            .sortedWith(compareByDescending<ComputedGrade> { it.date }.thenByDescending { it.id })
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var activeGradeId by remember(summary.periodCode) { mutableStateOf(allGrades.firstOrNull()?.id) }
    var suppressScrollSync by remember { mutableStateOf(false) }
    var isScrubbingChart by remember { mutableStateOf(false) }
    var scrollJob by remember { mutableStateOf<Job?>(null) }

    fun jumpToGrade(index: Int, gradeId: String, instant: Boolean) {
        if (index < 0 || index >= allGrades.size) return
        scrollJob?.cancel()
        scrollJob = scope.launch {
            suppressScrollSync = true
            try {
                if (instant) {
                    listState.scrollToItem(index, 0)
                } else {
                    val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
                    if (info != null) {
                        if (info.offset != 0) {
                            listState.animateScrollBy(
                                value = info.offset.toFloat(),
                                animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
                            )
                        }
                    } else {
                        listState.scrollToItem(index, 0)
                    }
                }
                // La cible est déjà exactement à offset=0 : sélection & dépliage instantanés, zéro queue de ressort !
                activeGradeId = gradeId
            } finally {
                suppressScrollSync = false
            }
        }
    }

    // Sélection immédiate dès que le scroll/snap arrive à ≤ 12 px du bord haut (ou à l'arrêt)
    LaunchedEffect(listState, allGrades) {
        snapshotFlow {
            val visible = listState.layoutInfo.visibleItemsInfo
            if (visible.isEmpty()) return@snapshotFlow null
            val first = visible.first()
            val nearTop = kotlin.math.abs(first.offset) <= 12
            if (!listState.isScrollInProgress || nearTop) {
                val targetIdx = if (first.size > 0 && -first.offset > first.size * 0.5f && visible.size > 1) {
                    visible[1].index
                } else {
                    first.index
                }
                Triple(targetIdx, first.offset, !listState.isScrollInProgress)
            } else {
                null
            }
        }
            .distinctUntilChanged()
            .filter { it != null && !suppressScrollSync && !isScrubbingChart }
            .collect { triple ->
                val (targetIdx, offset, stopped) = triple!!
                allGrades.getOrNull(targetIdx)?.let { g ->
                    if (stopped && offset != 0) {
                        suppressScrollSync = true
                        try {
                            listState.scrollToItem(targetIdx, 0)
                        } finally {
                            suppressScrollSync = false
                        }
                    }
                    if (g.id != activeGradeId) activeGradeId = g.id
                }
            }
    }

    val activeGradeModel = remember(allGrades, activeGradeId) {
        allGrades.firstOrNull { it.id == activeGradeId }
    }
    val activeStepIndex = remember(summary.evolution, activeGradeModel) {
        if (summary.evolution.isEmpty()) null
        else {
            val targetDate = activeGradeModel?.date
            if (targetDate == null) summary.evolution.lastIndex
            else summary.evolution.indexOfFirst { it.date == targetDate }
                .takeIf { it >= 0 }
                ?: summary.evolution.indexOfLast { it.date <= targetDate }.coerceAtLeast(0)
        }
    }
    val activeGradeMarker = remember(activeGradeModel, activeStepIndex) {
        val step = activeStepIndex ?: return@remember null
        val g = activeGradeModel ?: return@remember null
        val v20 = g.valueOn20 ?: return@remember null
        val code = g.subjectCode.ifBlank { g.subjectName.take(4) }.uppercase()
        val formatted = NumberFormatters.french(v20, if (abs(g.outOf - 20.0) < 0.001) 2 else 1)
        EvolutionActiveGrade(stepIndex = step, valueOn20 = v20, label = "$code · $formatted")
    }
    val activeHighlight = activeGradeModel?.let { vm.subjectColor(it.subjectCode, it.subjectName).color }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Ligne du haut : mini-radar simplifié (68x68) à gauche + barre MOY-GEN (68 dp) à droite
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NotEdCard(
                themeId = themeId,
                modifier = Modifier
                    .size(68.dp)
                    .clickable(onClick = onExpandRadar),
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                    RadarChart(
                        summary = summary,
                        themeId = themeId,
                        isSimplified = true,
                        showCenterAverage = false,
                        chartHeight = 60.dp,
                    )
                }
            }

            NotEdCard(
                themeId = themeId,
                modifier = Modifier
                    .weight(1f)
                    .height(68.dp)
                    .clickable(onClick = onExpandRadar),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    summary.generalAverage?.let { genAvg ->
                        CompactWeatherGradeBar(
                            value = genAvg,
                            outOf = 20.0,
                            classAverage = summary.classGeneralAverage,
                            classMin = summary.classGeneralMin,
                            classMax = summary.classGeneralMax,
                            barColor = p.accent,
                            themeId = themeId,
                            isAverage = true,
                            isHero = true,
                            showClassLabels = true,
                        ) {
                            NotEdPillSurface(
                                themeId = themeId,
                                color = if (p.isHighlighter) p.accent else p.solidCardFill,
                                strokeColor = if (p.isHighlighter) null else p.accent.copy(alpha = 0.55f),
                                strokeWidth = 1.2.dp,
                                paperBacking = p.solidCardFill,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GridView,
                                        contentDescription = null,
                                        tint = if (p.isHighlighter) p.accent.highlighterPastelForeground else p.accent,
                                        modifier = Modifier.size(10.dp),
                                    )
                                    Text(
                                        text = "MOY-GEN",
                                        style = themeId.uiStyle(
                                            size = 10.5.sp,
                                            weight = FontWeight.SemiBold,
                                            color = if (p.isHighlighter) p.accent.highlighterPastelForeground else p.accent,
                                        ),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    } ?: Text("—", style = themeId.numberStyle(size = 18.sp, weight = FontWeight.Bold, color = p.muted))
                }
            }
        }

        // Courbe d'évolution dynamique (barre verticale ↔ scroll liste)
        if (summary.evolution.size >= 2) {
            NotEdCard(
                themeId = themeId,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    EvolutionChart(
                        points = summary.evolution,
                        themeId = themeId,
                        height = 98.dp,
                        activeStepIndex = activeStepIndex,
                        activeGrade = activeGradeMarker,
                        highlightColor = activeHighlight,
                        onScrubStateChanged = { scrubbing ->
                            isScrubbingChart = scrubbing
                        },
                        onSelectStepIndex = { stepIdx ->
                            val targetDate = summary.evolution.getOrNull(stepIdx)?.date ?: return@EvolutionChart
                            val matchIdx = allGrades.indexOfFirst { it.date == targetDate }
                                .takeIf { it >= 0 }
                                ?: allGrades.indexOfFirst { it.date <= targetDate }
                            if (matchIdx >= 0) {
                                val target = allGrades[matchIdx]
                                jumpToGrade(matchIdx, target.id, instant = isScrubbingChart)
                            }
                        },
                    )
                }
            }
        }

        // Liste unique compacte de notes : marge basse dynamique = (hauteur carte - 86 dp)
        // pour que même la toute dernière évaluation puisse remonter à offset=0 et se déplier !
        val snapBehavior = rememberSnapFlingBehavior(lazyListState = listState, snapPosition = SnapPosition.Start)
        NotEdCard(
            themeId = themeId,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val dynamicBottomInset = (maxHeight - 80.dp).coerceAtLeast(180.dp)
                LazyColumn(
                    state = listState,
                    flingBehavior = snapBehavior,
                    contentPadding = PaddingValues(bottom = dynamicBottomInset),
                ) {
                itemsIndexed(allGrades, key = { _, g -> g.id }) { index, grade ->
                    val prevPeriod = if (index > 0) allGrades[index - 1].periodCode else null
                    if (isAnnual && index > 0 && grade.periodCode != prevPeriod && grade.periodShortLabel.isNotBlank()) {
                        PeriodDivider(
                            label = grade.periodShortLabel,
                            themeId = themeId,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                    val isSelected = grade.id == activeGradeId
                    val subjectColor = vm.subjectColor(grade.subjectCode, grade.subjectName).color
                    val subjectIcon = vm.subjectIcon(grade.subjectCode, grade.subjectName)
                    CompactGradeSheetRow(
                        grade = grade,
                        themeId = themeId,
                        subjectIcon = subjectIcon,
                        subjectColor = subjectColor,
                        isSelected = isSelected,
                        onClick = {
                            if (isSelected) {
                                onTapSelectedGrade(grade)
                            } else {
                                jumpToGrade(index, grade.id, instant = false)
                            }
                        },
                    )
                }
                }
            }
        }
    }
}

@Composable
private fun SubjectNotesPane(
    subject: ComputedSubject,
    isAnnual: Boolean,
    showNonSignificant: Boolean,
    themeId: NotEdThemeId,
    vm: MainViewModel,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val subjectColor = vm.subjectColor(subject.code, subject.name).color
    val subjectIcon = vm.subjectIcon(subject.code, subject.name)
    val grades = remember(subject, showNonSignificant) {
        subject.grades
            .filter { showNonSignificant || !isHiddenNonCounted(it) }
            .sortedWith(compareByDescending<ComputedGrade> { it.date }.thenByDescending { it.id })
    }
    val evoPoints = remember(subject) { AverageCalculator.computeSubjectEvolution(subject) }
    val countedChrono = remember(subject) {
        subject.grades
            .filter { it.isSignificant && !it.isExcludedStatus && it.valueOn20 != null }
            .sortedWith(compareBy<ComputedGrade> { it.date }.thenBy { it.id })
    }
    val gradeDots = remember(countedChrono) {
        countedChrono.mapIndexed { idx, g ->
            val v = g.valueOn20 ?: 0.0
            EvolutionGradeDot(
                id = g.id,
                index = idx,
                valueOn20 = v,
                coefficient = g.coefficient,
                label = NumberFormatters.french(v, if (abs(g.outOf - 20.0) < 0.001) 2 else 1),
                date = g.date,
            )
        }
    }
    val boundaries = remember(countedChrono, isAnnual) {
        if (!isAnnual) emptyList()
        else buildList {
            for (i in 1 until countedChrono.size) {
                if (countedChrono[i].periodCode != countedChrono[i - 1].periodCode && countedChrono[i].periodShortLabel.isNotBlank()) {
                    add(EvolutionPeriodBoundary(x = i - 0.5f, label = countedChrono[i].periodShortLabel))
                }
            }
        }
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var activeGradeId by remember(subject.code) {
        mutableStateOf(grades.firstOrNull()?.id)
    }
    var suppressScrollSync by remember { mutableStateOf(false) }
    var isScrubbingChart by remember { mutableStateOf(false) }
    var scrollJob by remember { mutableStateOf<Job?>(null) }

    fun jumpToGrade(index: Int, gradeId: String, instant: Boolean) {
        if (index < 0 || index >= grades.size) return
        scrollJob?.cancel()
        scrollJob = scope.launch {
            suppressScrollSync = true
            try {
                if (instant) {
                    listState.scrollToItem(index, 0)
                } else {
                    val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
                    if (info != null) {
                        if (info.offset != 0) {
                            listState.animateScrollBy(
                                value = info.offset.toFloat(),
                                animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
                            )
                        }
                    } else {
                        listState.scrollToItem(index, 0)
                    }
                }
                activeGradeId = gradeId
            } finally {
                suppressScrollSync = false
            }
        }
    }

    LaunchedEffect(listState, grades) {
        snapshotFlow {
            val visible = listState.layoutInfo.visibleItemsInfo
            if (visible.isEmpty()) return@snapshotFlow null
            val first = visible.first()
            val nearTop = kotlin.math.abs(first.offset) <= 12
            if (!listState.isScrollInProgress || nearTop) {
                val targetIdx = if (first.size > 0 && -first.offset > first.size * 0.5f && visible.size > 1) {
                    visible[1].index
                } else {
                    first.index
                }
                Triple(targetIdx, first.offset, !listState.isScrollInProgress)
            } else {
                null
            }
        }
            .distinctUntilChanged()
            .filter { it != null && !suppressScrollSync && !isScrubbingChart }
            .collect { triple ->
                val (targetIdx, offset, stopped) = triple!!
                grades.getOrNull(targetIdx)?.let { g ->
                    if (stopped && offset != 0) {
                        suppressScrollSync = true
                        try {
                            listState.scrollToItem(targetIdx, 0)
                        } finally {
                            suppressScrollSync = false
                        }
                    }
                    if (g.id != activeGradeId) activeGradeId = g.id
                }
            }
    }

    val shortTitle = subject.code.ifBlank { subject.name }.uppercase()
    val coefText = NumberFormatters.coef(subject.coefficient)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Barre héro matière (`SUBJ (coef)` dans la pastille)
        NotEdCard(
            themeId = themeId,
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .padding(horizontal = 16.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                subject.average?.let { avg ->
                    CompactWeatherGradeBar(
                        value = avg,
                        outOf = 20.0,
                        classAverage = subject.classAverage,
                        classMin = subject.classMin,
                        classMax = subject.classMax,
                        barColor = subjectColor,
                        themeId = themeId,
                        isAverage = true,
                        isHero = true,
                        showClassLabels = true,
                    ) {
                        SubjectPillBadge(
                            label = "$shortTitle ($coefText)",
                            icon = subjectIcon,
                            color = subjectColor,
                            pillMode = SubjectPillDisplayMode.ICON_AND_TEXT,
                            themeId = themeId,
                            isSelected = false,
                            compact = true,
                        )
                    }
                } ?: Text("—", style = themeId.numberStyle(size = 18.sp, weight = FontWeight.Bold, color = p.muted))
            }
        }

        // Courbe d'évolution matière avec points individuels
        if (evoPoints.size >= 2) {
            NotEdCard(
                themeId = themeId,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    EvolutionChart(
                        points = evoPoints,
                        themeId = themeId,
                        height = 104.dp,
                        gradeDots = gradeDots,
                        periodBoundaries = boundaries,
                        selectedGradeId = activeGradeId,
                        highlightColor = subjectColor,
                        onScrubStateChanged = { scrubbing ->
                            isScrubbingChart = scrubbing
                        },
                        onSelectGradeId = { hitId ->
                            val matchIdx = grades.indexOfFirst { it.id == hitId }
                            if (matchIdx >= 0) {
                                jumpToGrade(matchIdx, hitId, instant = isScrubbingChart)
                            }
                        },
                    )
                }
            }
        }

        // Liste unique compacte des évaluations de la matière : même marge basse dynamique
        // que la vue MOY pour que même la toute dernière évaluation remonte à offset=0 et se déplie !
        val subjectSnapBehavior = rememberSnapFlingBehavior(lazyListState = listState, snapPosition = SnapPosition.Start)
        NotEdCard(
            themeId = themeId,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val dynamicBottomInset = (maxHeight - 80.dp).coerceAtLeast(180.dp)
                LazyColumn(
                    state = listState,
                    flingBehavior = subjectSnapBehavior,
                    contentPadding = PaddingValues(bottom = dynamicBottomInset),
                ) {
                    itemsIndexed(grades, key = { _, g -> g.id }) { index, grade ->
                        val prevPeriod = if (index > 0) grades[index - 1].periodCode else null
                        if (isAnnual && index > 0 && grade.periodCode != prevPeriod && grade.periodShortLabel.isNotBlank()) {
                            PeriodDivider(
                                label = grade.periodShortLabel,
                                themeId = themeId,
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )
                        }
                        val isSelected = grade.id == activeGradeId
                        CompactGradeSheetRow(
                            grade = grade,
                            themeId = themeId,
                            subjectIcon = subjectIcon,
                            subjectColor = subjectColor,
                            isSelected = isSelected,
                            onClick = {
                                if (!isSelected) {
                                    jumpToGrade(index, grade.id, instant = false)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Portage fidèle de `SubjectPillBadge` (même rendu pour le ruban du haut et pour le début de chaque barre).
 */
@Composable
fun SubjectPillBadge(
    label: String,
    icon: SubjectIconChoice,
    color: Color,
    pillMode: SubjectPillDisplayMode,
    themeId: NotEdThemeId,
    isSelected: Boolean = false,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val fontSize = if (compact) 10.5.sp else 12.5.sp
    val iconSize = if (compact) (if (pillMode == SubjectPillDisplayMode.ICON) 12.dp else 10.dp) else (if (pillMode == SubjectPillDisplayMode.ICON) 15.dp else 12.dp)
    val hPad = if (compact) (if (pillMode == SubjectPillDisplayMode.ICON) 7.dp else 8.dp) else (if (pillMode == SubjectPillDisplayMode.ICON) 11.dp else 12.dp)
    val vPad = if (compact) 3.dp else 7.dp

    val fg = when {
        p.isHighlighter && isSelected -> color.highlighterActiveForeground
        p.isHighlighter -> if (p.isDark) Color.White else color.highlighterPastelForeground
        isSelected -> Color.White
        p.isDark -> Color.White.copy(alpha = 0.92f)
        else -> color
    }

    NotEdPillSurface(
        themeId = themeId,
        color = if (p.isHighlighter) color else (if (isSelected) color else color.copy(alpha = if (p.isDark) 0.24f else 0.14f)),
        isActive = isSelected,
        strokeColor = if (p.isHighlighter) null else color.copy(alpha = if (isSelected) 1f else 0.35f),
        strokeWidth = if (isSelected) 1.5.dp else 1.dp,
        paperBacking = if (compact && p.isHighlighter) p.solidCardFill else null,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = hPad, vertical = vPad),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp),
        ) {
            if (pillMode != SubjectPillDisplayMode.TEXT) {
                SubjectIconGlyph(icon = icon, tint = fg, size = iconSize)
            }
            if (pillMode != SubjectPillDisplayMode.ICON) {
                Text(
                    text = label,
                    style = themeId.uiStyle(
                        size = fontSize,
                        weight = if (isSelected && p.isHighlighter) FontWeight.Bold else FontWeight.SemiBold,
                        color = fg,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Portage fidèle de `CompactGradeSheetRow` (Variante C) :
 * - Repliée : barre compacte + pastille matière à gauche
 * - Sélectionnée : s'ouvre avec bordure gauche 4 dp, fond teinté, titre + coef + date au-dessus, et `min / moy / max` dessous !
 */
@Composable
private fun CompactGradeSheetRow(
    grade: ComputedGrade,
    themeId: NotEdThemeId,
    subjectIcon: SubjectIconChoice,
    subjectColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val isNonCounted = isHiddenNonCounted(grade)
    val showsNoBar = grade.isExcludedStatus || grade.valueOn20 == null
    val rawCode = grade.subjectCode.trim()
    val pillLabel = if (rawCode.isEmpty()) grade.subjectName.take(4).uppercase() else rawCode.uppercase()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                if (isSelected) {
                    drawRect(subjectColor.copy(alpha = if (p.isDark) 0.20f else 0.11f))
                    drawRect(subjectColor, size = androidx.compose.ui.geometry.Size(4.dp.toPx(), size.height))
                    drawLine(subjectColor.copy(alpha = 0.32f), Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
                    drawLine(subjectColor.copy(alpha = 0.32f), Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
                }
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = if (isSelected) 10.dp else 6.dp)
            .alpha(if (isNonCounted && !isSelected) 0.78f else 1f),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (isSelected) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = grade.title.ifBlank { "Évaluation" },
                        style = themeId.uiStyle(size = 13.sp, weight = FontWeight.Bold, color = p.text),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        text = NumberFormatters.coef(grade.coefficient),
                        style = themeId.uiStyle(size = 10.sp, weight = FontWeight.SemiBold, color = p.muted),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(p.barTrack)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                if (isNonCounted && !showsNoBar) {
                    NonCountedBadge(themeId = themeId)
                }
                Text(
                    text = NumberFormatters.shortDate(grade.date),
                    style = themeId.uiStyle(size = 11.5.sp, color = p.muted),
                )
            }
        }

        if (showsNoBar) {
            Row(
                modifier = Modifier.fillMaxWidth().height(28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SubjectPillBadge(
                    label = pillLabel,
                    icon = subjectIcon,
                    color = subjectColor,
                    pillMode = SubjectPillDisplayMode.ICON_AND_TEXT,
                    themeId = themeId,
                    compact = true,
                )
                Text(
                    text = grade.rawValue.ifBlank { "—" },
                    style = themeId.uiStyle(size = 11.5.sp, weight = FontWeight.Bold, color = p.muted),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(p.barTrack)
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                )
                Spacer(modifier = Modifier.weight(1f))
                if (isSelected) {
                    Text(
                        text = if (grade.isExcludedStatus) "Hors moyenne" else "Non comptée",
                        style = themeId.uiStyle(size = 11.sp, color = p.muted),
                    )
                }
            }
        } else {
            val rawVal = grade.rawValue.replace(",", ".").replace(" ", "").toDoubleOrNull() ?: grade.valueOn20 ?: 0.0
            val outOf = if (grade.outOf > 0.0) grade.outOf else 20.0
            val clsRaw = grade.classAverageOn20?.let { (it / 20.0) * outOf }
            val minRaw = grade.classMinOn20?.let { (it / 20.0) * outOf }
            val maxRaw = grade.classMaxOn20?.let { (it / 20.0) * outOf }

            CompactWeatherGradeBar(
                value = rawVal,
                outOf = outOf,
                classAverage = clsRaw,
                classMin = minRaw,
                classMax = maxRaw,
                barColor = subjectColor,
                themeId = themeId,
                isAverage = false,
                isHero = false,
                showClassLabels = isSelected,
            ) {
                SubjectPillBadge(
                    label = pillLabel,
                    icon = subjectIcon,
                    color = subjectColor,
                    pillMode = SubjectPillDisplayMode.ICON_AND_TEXT,
                    themeId = themeId,
                    compact = true,
                )
            }
        }
    }
}

/** Sheet partagée Vue d’ensemble & Radar (LazyColumn + liste mémorisée pour une ouverture fluide). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadarOverviewSheet(
    summary: PeriodSummary,
    themeId: NotEdThemeId,
    vm: MainViewModel,
    onSelectSubject: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val subjectsWithAvg = remember(summary) {
        vm.sortedSubjects(summary.subjects).filter { it.average != null }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = p.solidCardFill,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "title") {
                Text("Vue d’ensemble & Radar", style = themeId.uiStyle(size = 18.sp, weight = FontWeight.Bold, color = p.text))
            }
            summary.generalAverage?.let { genAvg ->
                item(key = "moy_gen") {
                    CompactWeatherGradeBar(
                        value = genAvg,
                        outOf = 20.0,
                        classAverage = summary.classGeneralAverage,
                        classMin = summary.classGeneralMin,
                        classMax = summary.classGeneralMax,
                        barColor = p.accent,
                        themeId = themeId,
                        isAverage = true,
                        isHero = true,
                        showClassLabels = true,
                    ) {
                        NotEdPillSurface(
                            themeId = themeId,
                            color = if (p.isHighlighter) p.accent else p.solidCardFill,
                            isActive = false,
                            strokeColor = if (p.isHighlighter) null else p.accent.copy(alpha = 0.55f),
                            strokeWidth = 1.2.dp,
                            paperBacking = p.solidCardFill,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GridView,
                                    contentDescription = null,
                                    tint = if (p.isHighlighter) p.accent.highlighterPastelForeground else if (p.isDark) Color.White else p.accent,
                                    modifier = Modifier.size(11.dp),
                                )
                                Text(
                                    text = "MOY-GEN",
                                    style = themeId.uiStyle(
                                        size = 11.sp,
                                        weight = FontWeight.SemiBold,
                                        color = if (p.isHighlighter) p.accent.highlighterPastelForeground else if (p.isDark) Color.White else p.accent,
                                    ),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
            item(key = "radar") {
                RadarChart(
                    summary = summary,
                    themeId = themeId,
                    showCenterAverage = false,
                    chartHeight = 205.dp,
                )
            }
            item(key = "divider") {
                HorizontalDivider(color = p.cardBorder)
            }
            items(subjectsWithAvg, key = { it.code }) { subject ->
                val color = vm.subjectColor(subject.code, subject.name).color
                val icon = vm.subjectIcon(subject.code, subject.name)
                Box(modifier = Modifier.fillMaxWidth().clickable { onSelectSubject(subject.code) }.padding(vertical = 2.dp)) {
                    CompactWeatherGradeBar(
                        value = subject.average!!,
                        outOf = 20.0,
                        classAverage = subject.classAverage,
                        classMin = subject.classMin,
                        classMax = subject.classMax,
                        barColor = color,
                        themeId = themeId,
                        isAverage = true,
                        isHero = false,
                        showClassLabels = false,
                    ) {
                        SubjectPillBadge(
                            label = subject.code.ifBlank { subject.name.take(4) }.uppercase(),
                            icon = icon,
                            color = color,
                            pillMode = SubjectPillDisplayMode.ICON_AND_TEXT,
                            themeId = themeId,
                            compact = true,
                        )
                    }
                }
            }
        }
    }
}

private fun isHiddenNonCounted(grade: ComputedGrade): Boolean {
    val isCounted = grade.isSignificant && !grade.isExcludedStatus && grade.valueOn20 != null
    val code = grade.rawValue.trim().uppercase()
    val isOfficialStatus = code in setOf("ABS", "AB", "DISP", "DI", "EX", "NE", "N.NOT", "NN", "NR", "EA", "ND")
    return !isCounted && !isOfficialStatus
}

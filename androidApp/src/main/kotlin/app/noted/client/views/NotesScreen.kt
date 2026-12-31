package app.noted.client.views

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Clé spéciale représentant le détail de la moyenne générale (toutes les notes). */
const val NOTES_GENERAL_DETAIL_KEY = "__MOY_GEN__"

/**
 * UX v3 de l'onglet **Notes** (pattern **List–Detail**) :
 * - Téléphone (`!isWideScreen`) : vue d'ensemble (Radar allégé + héro `MOY-GEN` fixes en haut,
 *   liste des matières compacte sans séparateurs scrollable en dessous) ;
 *   un clic ouvre la vue détail en conservant la toolbar du haut ET le menu du bas.
 * - Tablette / écran large (`isWideScreen`) : **2 colonnes** côte à côte.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreenContent(
    state: MainUiState,
    vm: MainViewModel,
    selectedDetailKey: String?,
    onSelectDetailKey: (String?) -> Unit,
    isWideScreen: Boolean,
    onZoomGrade: (ComputedGrade) -> Unit = {},
) {
    val themeId = state.activeTheme
    val p = themeId.palette(isSystemInDarkTheme())
    val summary = state.periodSummary
    val subjects = remember(summary, state.subjectOrder) { vm.sortedSubjects(summary?.subjects.orEmpty()) }
    val isAnnual = state.selectedPeriodCode == AverageCalculator.ANNUAL_PERIOD_CODE

    if (summary == null) {
        PullToRefreshBox(
            isRefreshing = state.isLoadingNotes,
            onRefresh = vm::refreshNotes,
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center,
            ) {
                if (state.isLoadingNotes) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(color = p.accent)
                        Text("Téléchargement des notes…", style = themeId.uiStyle(size = 13.5.sp, color = p.muted))
                    }
                } else {
                    Text("Aucune note disponible pour cette période.", style = themeId.uiStyle(size = 14.sp, color = p.muted))
                }
            }
        }
        return
    }

    if (isWideScreen) {
        val activeKey = selectedDetailKey?.takeIf { key ->
            key == NOTES_GENERAL_DETAIL_KEY || subjects.any { it.code == key }
        } ?: NOTES_GENERAL_DETAIL_KEY
        val activeSubject = if (activeKey == NOTES_GENERAL_DETAIL_KEY) null else subjects.firstOrNull { it.code == activeKey }
        var showScrubHint by remember(activeKey) { mutableStateOf(true) }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            NotesOverviewPane(
                summary = summary,
                subjects = subjects,
                themeId = themeId,
                vm = vm,
                selectedDetailKey = activeKey,
                onOpenDetail = onSelectDetailKey,
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight(),
                contentHorizontalPadding = 0.dp,
            )

            key(state.selectedPeriodCode, activeKey) {
                NotesDetailPane(
                    summary = summary,
                    subject = activeSubject,
                    isAnnual = isAnnual,
                    showNonSignificant = state.showNonSignificant,
                    showScrubHint = showScrubHint,
                    onScrubHintDismissed = { showScrubHint = false },
                    themeId = themeId,
                    vm = vm,
                    showBackHeader = false,
                    onBack = {},
                    onZoomGrade = onZoomGrade,
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight(),
                    horizontalPadding = 0.dp,
                )
            }
        }
    } else if (selectedDetailKey != null) {
        val activeSubject = if (selectedDetailKey == NOTES_GENERAL_DETAIL_KEY) null else subjects.firstOrNull { it.code == selectedDetailKey }
        var showScrubHint by remember(selectedDetailKey) { mutableStateOf(true) }
        BackHandler(onBack = { onSelectDetailKey(null) })

        // La toolbar du haut ET la barre flottante du bas restent visibles.
        key(state.selectedPeriodCode, selectedDetailKey) {
            NotesDetailPane(
                summary = summary,
                subject = activeSubject,
                isAnnual = isAnnual,
                showNonSignificant = state.showNonSignificant,
                showScrubHint = showScrubHint,
                onScrubHintDismissed = { showScrubHint = false },
                themeId = themeId,
                vm = vm,
                showBackHeader = true,
                onBack = { onSelectDetailKey(null) },
                onZoomGrade = onZoomGrade,
                modifier = Modifier.fillMaxSize(),
                horizontalPadding = 16.dp,
            )
        }
    } else {
        PullToRefreshBox(
            isRefreshing = state.isLoadingNotes,
            onRefresh = vm::refreshNotes,
            modifier = Modifier.fillMaxSize(),
        ) {
            NotesOverviewPane(
                summary = summary,
                subjects = subjects,
                themeId = themeId,
                vm = vm,
                selectedDetailKey = null,
                onOpenDetail = onSelectDetailKey,
                modifier = Modifier.fillMaxSize(),
                contentHorizontalPadding = 16.dp,
            )
        }
    }
}

/**
 * Vue d'ensemble **Notes** :
 * 1) Radar allégé fixe en haut
 * 2) Carte héro **`MOY-GEN`** fixe juste en dessous
 * 3) Liste des **matières** scrollable dessous, compacte sans séparateurs
 */
@Composable
private fun NotesOverviewPane(
    summary: PeriodSummary,
    subjects: List<ComputedSubject>,
    themeId: NotEdThemeId,
    vm: MainViewModel,
    selectedDetailKey: String?,
    onOpenDetail: (String) -> Unit,
    modifier: Modifier = Modifier,
    contentHorizontalPadding: androidx.compose.ui.unit.Dp = 16.dp,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val subjectsWithAvg = remember(subjects) { subjects.filter { it.average != null } }
    val cardShape = RoundedCornerShape(p.cornerRadius)

    Column(
        modifier = modifier
            .padding(horizontal = contentHorizontalPadding)
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 1. Radar allégé (fixe en haut)
        NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                RadarChart(
                    summary = summary,
                    themeId = themeId,
                    showCenterAverage = false,
                    chartHeight = 195.dp,
                )
            }
        }

        // 2. Carte héro Moyenne générale (fixe sous le radar)
        summary.generalAverage?.let { genAvg ->
            val isSelected = selectedDetailKey == NOTES_GENERAL_DETAIL_KEY
            NotEdCard(
                themeId = themeId,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .border(
                        width = if (isSelected) 2.dp else 1.4.dp,
                        color = p.accent.copy(alpha = if (isSelected) 0.9f else 0.50f),
                        shape = cardShape,
                    )
                    .clickable { onOpenDetail(NOTES_GENERAL_DETAIL_KEY) },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isSelected) p.accentSoft else p.accentSoft.copy(alpha = if (p.isDark) 0.22f else 0.14f))
                        .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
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
                            MoyGenPill(themeId = themeId)
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Voir toutes les notes",
                        tint = p.accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // 3. Liste des matières compacte (sans séparateurs), seule zone scrollable
        if (subjectsWithAvg.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .navigationBarsPadding()
                    .padding(bottom = 94.dp)
                    .clip(cardShape)
                    .background(p.cardFill)
                    .border(1.dp, p.cardBorder, cardShape),
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                items(subjectsWithAvg, key = { it.code }) { subject ->
                    val isSelected = selectedDetailKey == subject.code
                    val color = vm.subjectColor(subject.code, subject.name).color
                    val icon = vm.subjectIcon(subject.code, subject.name)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isSelected) p.accentSoft else Color.Transparent)
                            .clickable { onOpenDetail(subject.code) }
                            .padding(start = 12.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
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
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Voir ${subject.name}",
                            tint = if (isSelected) p.accent else p.muted,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Vue détail **UX v3** (disposition inspirée d'iOS) :
 * 1) En-tête compact avec flèche retour (téléphone)
 * 2) Encart héro en haut (`MOY-GEN` ou `SUBJ (coef)` avec `min / moy / max`)
 * 3) Courbe dynamique avec légende au milieu (synchronisée avec la note sélectionnée)
 * 4) Liste compacte des évaluations (plus récentes en **haut**, date + barre compacte, séparateurs T2/T1 en Année).
 *    Cliquer sur une évaluation ouvre l'overlay zoomé flouté centré (comme sur l'Accueil).
 */
@Composable
private fun NotesDetailPane(
    summary: PeriodSummary,
    subject: ComputedSubject?,
    isAnnual: Boolean,
    showNonSignificant: Boolean,
    showScrubHint: Boolean,
    onScrubHintDismissed: () -> Unit,
    themeId: NotEdThemeId,
    vm: MainViewModel,
    showBackHeader: Boolean,
    onBack: () -> Unit,
    onZoomGrade: (ComputedGrade) -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: androidx.compose.ui.unit.Dp = 16.dp,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val isGeneral = subject == null

    val grades = remember(summary, subject, showNonSignificant) {
        val raw = if (subject == null) AverageCalculator.allChronologicalGrades(summary) else subject.grades
        raw.filter { showNonSignificant || !isHiddenNonCounted(it) }
            .sortedWith(compareByDescending<ComputedGrade> { it.date }.thenByDescending { it.id })
    }

    val evoPoints = remember(summary, subject) {
        if (subject == null) summary.evolution else AverageCalculator.computeSubjectEvolution(subject)
    }

    val countedChrono = remember(subject) {
        subject?.grades.orEmpty()
            .filter { it.isSignificant && !it.isExcludedStatus && it.valueOn20 != null }
            .sortedWith(compareBy<ComputedGrade> { it.date }.thenBy { it.id })
    }

    val gradeDots = remember(countedChrono, isGeneral) {
        if (isGeneral) emptyList()
        else countedChrono.mapIndexed { idx, g ->
            val v = g.valueOn20 ?: 0.0
            EvolutionGradeDot(
                id = g.id,
                index = idx,
                valueOn20 = v,
                coefficient = g.coefficient,
                label = NumberFormatters.french(v, 1),
                date = g.date,
            )
        }
    }

    val boundaries = remember(countedChrono, isAnnual, isGeneral) {
        if (isGeneral || !isAnnual) emptyList()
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
    var activeGradeId by remember { mutableStateOf(grades.firstOrNull()?.id) }
    var isScrubbingChart by remember { mutableStateOf(false) }
    var scrollJob by remember { mutableStateOf<Job?>(null) }

    fun jumpToGrade(index: Int, gradeId: String, instant: Boolean) {
        if (index < 0 || index >= grades.size) return
        scrollJob?.cancel()
        scrollJob = scope.launch {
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
        }
    }

    // UX v3 standard : le scroll de la liste est libre (ne modifie plus la courbe).
    // La synchronisation reste active dans le sens Courbe -> Liste et au clic sur une note.

    val activeGradeModel = remember(grades, activeGradeId) {
        grades.firstOrNull { it.id == activeGradeId }
    }
    val activeStepIndex = remember(evoPoints, activeGradeModel, isGeneral) {
        if (!isGeneral || evoPoints.isEmpty()) null
        else {
            val targetDate = activeGradeModel?.date
            if (targetDate == null) evoPoints.lastIndex
            else evoPoints.indexOfFirst { it.date == targetDate }
                .takeIf { it >= 0 }
                ?: evoPoints.indexOfLast { it.date <= targetDate }.coerceAtLeast(0)
        }
    }
    val activeGradeMarker = remember(activeGradeModel, activeStepIndex, isGeneral) {
        if (!isGeneral) return@remember null
        val step = activeStepIndex ?: return@remember null
        val g = activeGradeModel ?: return@remember null
        val v20 = g.valueOn20 ?: return@remember null
        val code = g.subjectCode.ifBlank { g.subjectName.take(4) }.uppercase()
        val formatted = NumberFormatters.french(v20, 1)
        EvolutionActiveGrade(stepIndex = step, valueOn20 = v20, label = "$code · $formatted")
    }
    val highlightColor = remember(subject, activeGradeModel) {
        if (subject != null) vm.subjectColor(subject.code, subject.name).color
        else activeGradeModel?.let { vm.subjectColor(it.subjectCode, it.subjectName).color }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 1. En-tête compact avec flèche retour (la période est déjà visible dans la toolbar du haut)
        if (showBackHeader) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Retour",
                        tint = p.text,
                    )
                }
                Text(
                    text = if (subject == null) "Moyenne générale" else subject.name,
                    style = themeId.uiStyle(size = 17.sp, weight = FontWeight.Bold, color = p.text),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 2. Barre héro fixée en haut (`MOY-GEN` ou `SUBJ (coef)` avec `min / moy / max`)
        NotEdCard(
            themeId = themeId,
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .padding(horizontal = horizontalPadding),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (subject == null) {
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
                            MoyGenPill(themeId = themeId)
                        }
                    } ?: Text("—", style = themeId.numberStyle(size = 18.sp, weight = FontWeight.Bold, color = p.muted))
                } else {
                    val s = subject
                    val sColor = vm.subjectColor(s.code, s.name).color
                    val sIcon = vm.subjectIcon(s.code, s.name)
                    val shortTitle = s.code.ifBlank { s.name }.uppercase()
                    val coefText = NumberFormatters.coef(s.coefficient)
                    s.average?.let { avg ->
                        CompactWeatherGradeBar(
                            value = avg,
                            outOf = 20.0,
                            classAverage = s.classAverage,
                            classMin = s.classMin,
                            classMax = s.classMax,
                            barColor = sColor,
                            themeId = themeId,
                            isAverage = true,
                            isHero = true,
                            showClassLabels = true,
                        ) {
                            SubjectPillBadge(
                                label = "$shortTitle ($coefText)",
                                icon = sIcon,
                                color = sColor,
                                pillMode = SubjectPillDisplayMode.ICON_AND_TEXT,
                                themeId = themeId,
                                compact = true,
                            )
                        }
                    } ?: Text("—", style = themeId.numberStyle(size = 18.sp, weight = FontWeight.Bold, color = p.muted))
                }
            }
        }

        // 3. Courbe dynamique avec légende (au milieu, hauteur généreuse pour clarté & précision)
        if (evoPoints.size >= 2) {
            NotEdCard(
                themeId = themeId,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding),
            ) {
                Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    EvolutionChart(
                        points = evoPoints,
                        themeId = themeId,
                        height = 192.dp,
                        gradeDots = gradeDots,
                        periodBoundaries = boundaries,
                        activeStepIndex = activeStepIndex,
                        activeGrade = activeGradeMarker,
                        selectedGradeId = if (isGeneral) null else activeGradeId,
                        highlightColor = highlightColor,
                        showScrubHint = showScrubHint,
                        showLegend = true,
                        onScrubHintDismissed = onScrubHintDismissed,
                        onScrubStateChanged = { scrubbing ->
                            isScrubbingChart = scrubbing
                        },
                        onSelectStepIndex = if (isGeneral) { stepIdx ->
                            val targetDate = evoPoints.getOrNull(stepIdx)?.date ?: return@EvolutionChart
                            val matchIdx = grades.indexOfFirst { it.date == targetDate }
                                .takeIf { it >= 0 }
                                ?: grades.indexOfFirst { it.date <= targetDate }
                            if (matchIdx >= 0) {
                                jumpToGrade(matchIdx, grades[matchIdx].id, instant = isScrubbingChart)
                            }
                        } else null,
                        onSelectGradeId = if (!isGeneral) { hitId ->
                            val matchIdx = grades.indexOfFirst { it.id == hitId }
                            if (matchIdx >= 0) {
                                jumpToGrade(matchIdx, hitId, instant = isScrubbingChart)
                            }
                        } else null,
                    )
                }
            }
        }

        // 4. Liste compacte des évaluations (plus récentes en haut, date + progressbar compacte, séparateurs T2/T1 en Année)
        val cardShape = RoundedCornerShape(p.cornerRadius)
        if (grades.isEmpty()) {
            NotEdCard(
                themeId = themeId,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = horizontalPadding),
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Aucune évaluation sur cette période.", style = themeId.uiStyle(size = 13.5.sp, color = p.muted))
                }
            }
        } else {
            LazyColumn(
                state = listState,
                reverseLayout = false,
                contentPadding = PaddingValues(vertical = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = horizontalPadding)
                    .navigationBarsPadding()
                    .padding(bottom = 94.dp)
                    .clip(cardShape)
                    .background(p.cardFill)
                    .border(1.dp, p.cardBorder, cardShape),
            ) {
                itemsIndexed(grades, key = { _, g -> g.id }) { index, grade ->
                    val isSelected = grade.id == activeGradeId
                    val gColor = vm.subjectColor(grade.subjectCode, grade.subjectName).color
                    val gIcon = vm.subjectIcon(grade.subjectCode, grade.subjectName)
                    val showsNoBar = grade.isExcludedStatus || grade.valueOn20 == null
                    val rawCode = grade.subjectCode.trim()
                    val pillLabel = if (rawCode.isEmpty()) grade.subjectName.take(4).uppercase() else rawCode.uppercase()
                    val showPeriodHeader = isAnnual &&
                        index > 0 &&
                        grade.periodShortLabel.isNotBlank() &&
                        grade.periodCode != grades[index - 1].periodCode

                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (showPeriodHeader) {
                            PeriodDivider(
                                label = grade.periodShortLabel,
                                themeId = themeId,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isSelected) gColor.copy(alpha = if (p.isDark) 0.22f else 0.12f) else Color.Transparent)
                                .clickable {
                                    activeGradeId = grade.id
                                    onZoomGrade(grade)
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = NumberFormatters.shortDate(grade.date),
                                style = themeId.uiStyle(
                                    size = 11.5.sp,
                                    weight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) p.text else p.muted,
                                ),
                                modifier = Modifier.width(42.dp),
                                maxLines = 1,
                            )

                            if (showsNoBar) {
                                Row(
                                    modifier = Modifier.weight(1f).height(26.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    SubjectPillBadge(
                                        label = pillLabel,
                                        icon = gIcon,
                                        color = gColor,
                                        pillMode = SubjectPillDisplayMode.ICON_AND_TEXT,
                                        themeId = themeId,
                                        compact = true,
                                    )
                                    Text(
                                        text = grade.rawValue.ifBlank { "—" },
                                        style = themeId.uiStyle(size = 11.sp, weight = FontWeight.Bold, color = p.muted),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(p.barTrack)
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            } else {
                                val rawVal = grade.rawValue.replace(",", ".").replace(" ", "").toDoubleOrNull() ?: grade.valueOn20 ?: 0.0
                                val outOf = if (grade.outOf > 0.0) grade.outOf else 20.0
                                val clsRaw = grade.classAverageOn20?.let { (it / 20.0) * outOf }
                                val minRaw = grade.classMinOn20?.let { (it / 20.0) * outOf }
                                val maxRaw = grade.classMaxOn20?.let { (it / 20.0) * outOf }
                                Box(modifier = Modifier.weight(1f)) {
                                    CompactWeatherGradeBar(
                                        value = rawVal,
                                        outOf = outOf,
                                        classAverage = clsRaw,
                                        classMin = minRaw,
                                        classMax = maxRaw,
                                        barColor = gColor,
                                        themeId = themeId,
                                        isAverage = false,
                                        isHero = false,
                                        showClassLabels = false,
                                    ) {
                                        SubjectPillBadge(
                                            label = pillLabel,
                                            icon = gIcon,
                                            color = gColor,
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
            }
        }
    }
}

@Composable
internal fun MoyGenPill(themeId: NotEdThemeId) {
    val p = themeId.palette(isSystemInDarkTheme())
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
                tint = if (p.isHighlighter) p.accent.highlighterPastelForeground else if (p.isDark) Color.White else p.accent,
                modifier = Modifier.size(10.dp),
            )
            Text(
                text = "MOY-GEN",
                style = themeId.uiStyle(
                    size = 10.5.sp,
                    weight = FontWeight.SemiBold,
                    color = if (p.isHighlighter) p.accent.highlighterPastelForeground else if (p.isDark) Color.White else p.accent,
                ),
                maxLines = 1,
            )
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
internal fun CompactGradeSheetRow(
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
                Text(
                    text = grade.title.ifBlank { "Évaluation" },
                    style = themeId.uiStyle(size = 13.sp, weight = FontWeight.Bold, color = p.text),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isNonCounted && !showsNoBar) {
                    NonCountedBadge(themeId = themeId)
                }
                Text(
                    text = "Coef. ${NumberFormatters.coef(grade.coefficient)}",
                    style = themeId.uiStyle(size = 10.5.sp, weight = FontWeight.SemiBold, color = p.muted),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(p.barTrack)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    maxLines = 1,
                )
            }
        }

        if (showsNoBar) {
            Row(
                modifier = Modifier.fillMaxWidth().height(28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = NumberFormatters.shortDate(grade.date),
                    style = themeId.uiStyle(size = 11.5.sp, weight = FontWeight.Medium, color = p.muted),
                    modifier = Modifier.width(42.dp),
                    maxLines = 1,
                )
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = NumberFormatters.shortDate(grade.date),
                    style = themeId.uiStyle(size = 11.5.sp, weight = FontWeight.Medium, color = p.muted),
                    modifier = Modifier
                        .width(42.dp)
                        .padding(top = 6.dp),
                    maxLines = 1,
                )
                Box(modifier = Modifier.weight(1f)) {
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
    }
}

/** Sheet partagée Vue d’ensemble & Radar (utilisée depuis l’overlay de l’Accueil). */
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
                        MoyGenPill(themeId = themeId)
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

internal fun isHiddenNonCounted(grade: ComputedGrade): Boolean {
    val isCounted = grade.isSignificant && !grade.isExcludedStatus && grade.valueOn20 != null
    val code = grade.rawValue.trim().uppercase()
    val isOfficialStatus = code in setOf("ABS", "AB", "DISP", "DI", "EX", "NE", "N.NOT", "NN", "NR", "EA", "ND")
    return !isCounted && !isOfficialStatus
}

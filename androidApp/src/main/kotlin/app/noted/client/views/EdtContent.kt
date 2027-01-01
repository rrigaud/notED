package app.noted.client.views

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noted.client.EdtWeekParityMode
import app.noted.client.MainUiState
import app.noted.client.MainViewModel
import app.noted.client.theme.HighlighterEvalInk
import app.noted.client.theme.HighlighterEvalYellow
import app.noted.client.theme.NotEdCard
import app.noted.client.theme.NotEdThemeId
import app.noted.client.theme.SubjectPillDisplayMode
import app.noted.client.theme.highlighterActiveForeground
import app.noted.client.theme.highlighterPastelForeground
import app.noted.client.theme.highlighterPillBackground
import app.noted.shared.domain.EvaluationKeywordDetector
import app.noted.shared.model.HomeworkPayload
import app.noted.shared.model.TimetableSlot
import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale
import kotlinx.coroutines.launch

private val EdtOrange = Color(0xFFF59E0B)
private val EdtHomeworkBlue = Color(0xFF1E3A8A)
private val EdtGenericLabels = setOf("EVENEMENT", "CONGE", "CONGES", "FERIE", "VACANCE", "VACANCES", "COURS", "AUTRE")
internal const val EDT_WEEKS_BEFORE = 16
internal const val EDT_TOTAL_WEEKS = 36
internal const val EDT_TOTAL_DAYS = EDT_TOTAL_WEEKS * 5

@Composable
fun rememberEdtInitialPage(): Int = remember {
    val today = LocalDate.now()
    val initialDayIndex = (today.dayOfWeek.value - 1).coerceIn(0, 4)
    EDT_WEEKS_BEFORE * 5 + initialDayIndex
}

/**
 * Contrôle compact intégré dans la première ligne d'en-tête (`↺` à gauche + sélecteur semaine).
 */
@Composable
fun EdtHeaderWeekControl(
    pagerState: androidx.compose.foundation.pager.PagerState,
    initialPage: Int,
    state: MainUiState,
    themeId: NotEdThemeId,
    modifier: Modifier = Modifier,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    val todayMonday = remember { today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
    val baseMonday = remember { todayMonday.minusWeeks(EDT_WEEKS_BEFORE.toLong()) }
    val currentWeekIndex = pagerState.currentPage / 5
    val selectedDayIndex = pagerState.currentPage % 5
    val selectedMonday = baseMonday.plusWeeks(currentWeekIndex.toLong())
    val friday = selectedMonday.plusDays(4)
    val weekNum = selectedMonday.get(WeekFields.ISO.weekOfWeekBasedYear())
    val subtitleLabel = when (state.edtWeekParityMode) {
        EdtWeekParityMode.NUMBER -> "Sem. $weekNum"
        EdtWeekParityMode.A_ODD -> if (weekNum % 2 == 1) "Sem. A" else "Sem. B"
        EdtWeekParityMode.A_EVEN -> if (weekNum % 2 == 0) "Sem. A" else "Sem. B"
    }
    val rangeLabel = "${selectedMonday.dayOfMonth}–${friday.dayOfMonth} ${friday.format(DateTimeFormatter.ofPattern("MMM", Locale.FRANCE))}"
    val isAwayFromToday = pagerState.currentPage != initialPage

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        IconButton(
            onClick = { scope.launch { pagerState.animateScrollToPage(initialPage) } },
            enabled = isAwayFromToday,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (isAwayFromToday) p.accentSoft else (if (p.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.04f)))
                .border(
                    width = if (isAwayFromToday) 1.1.dp else 0.9.dp,
                    color = if (isAwayFromToday) p.accent.copy(alpha = 0.45f) else p.cardBorder,
                    shape = CircleShape,
                )
                .alpha(if (isAwayFromToday) 1f else 0.45f),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Undo,
                contentDescription = "Revenir à aujourd’hui",
                tint = if (isAwayFromToday) (if (p.isHighlighter) p.text else p.accent) else p.muted,
                modifier = Modifier.size(16.dp),
            )
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .height(38.dp)
                .clip(CircleShape)
                .background(p.cardFill)
                .border(BorderStroke(1.dp, p.cardBorder), CircleShape)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    val targetWeek = (currentWeekIndex - 1).coerceAtLeast(0)
                    scope.launch { pagerState.animateScrollToPage(targetWeek * 5 + selectedDayIndex) }
                },
                enabled = currentWeekIndex > 0,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (p.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.05f)),
            ) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Semaine précédente", tint = p.text, modifier = Modifier.size(16.dp))
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(rangeLabel, style = themeId.uiStyle(size = 12.sp, weight = FontWeight.Bold, color = p.text), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitleLabel, style = themeId.uiStyle(size = 9.5.sp, weight = FontWeight.SemiBold, color = p.muted), maxLines = 1)
            }
            IconButton(
                onClick = {
                    val targetWeek = (currentWeekIndex + 1).coerceAtMost(EDT_TOTAL_WEEKS - 1)
                    scope.launch { pagerState.animateScrollToPage(targetWeek * 5 + selectedDayIndex) }
                },
                enabled = currentWeekIndex < EDT_TOTAL_WEEKS - 1,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (p.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.05f)),
            ) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "Semaine suivante", tint = p.text, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/**
 * Portage fidèle ligne à ligne de `EdtView.swift` (`EdtCourseRow` + `EdtDateHelper`) :
 * - Barre semaine native `‹ | 4–8 jan. · Sem. A/B/N° | ›` + bouton rond fixe `↺`
 * - Bandeau `Lun..Ven` avec point orange (`éval.`) et point rouge (`annulé/modifié`)
 * - Pagination horizontale fluide (`HorizontalPager`) jour par jour
 * - Cartes groupées Matin / Après-midi avec séparateur pause déjeuner et pauses inline `10..30 min`
 * - Lignes `EdtCourseRow` exactes : barre 3 dp, `SubjectPillBadge` compact, badges (`Annulé`, `! Éval.`, `Devoir`, `Modifié`), événements/congés, salle préfixée à droite
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EdtContent(
    state: MainUiState,
    vm: MainViewModel,
    pagerState: androidx.compose.foundation.pager.PagerState,
    onLoadWeek: (mondayIso: String, fridayIso: String) -> Unit,
    onRefreshWeek: (mondayIso: String, fridayIso: String) -> Unit = onLoadWeek,
) {
    val themeId = state.activeTheme
    val p = themeId.palette(isSystemInDarkTheme())
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    val todayMonday = remember { today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
    val baseMonday = remember { todayMonday.minusWeeks(EDT_WEEKS_BEFORE.toLong()) }

    val currentWeekIndex = pagerState.currentPage / 5
    val selectedDayIndex = pagerState.currentPage % 5
    val selectedMonday = baseMonday.plusWeeks(currentWeekIndex.toLong())
    var lastLoadedMonday by remember { mutableStateOf(todayMonday) }

    // Navigation directe vers un jour précis (ex. clic depuis le widget « Changements d'EDT » de l'Accueil)
    LaunchedEffect(state.pendingEdtDateIso) {
        val targetIso = state.pendingEdtDateIso ?: return@LaunchedEffect
        val targetDate = runCatching { LocalDate.parse(targetIso) }.getOrNull()
        if (targetDate != null) {
            val targetMonday = targetDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val weekOffset = ChronoUnit.WEEKS.between(baseMonday, targetMonday).toInt()
            val dayOffset = (targetDate.dayOfWeek.value - 1).coerceIn(0, 4)
            val targetPage = (weekOffset * 5 + dayOffset).coerceIn(0, EDT_TOTAL_DAYS - 1)
            pagerState.scrollToPage(targetPage)
        }
        vm.consumePendingEdtDate()
    }

    // Recharge la semaine au changement ET précharge discrètement les semaines voisines (Ven <-> Lun instantané !)
    // Marque le jour affiché en file d'attente « vu » et valide les jours précédents au changement de jour.
    LaunchedEffect(selectedMonday, selectedDayIndex) {
        val currentIso = selectedMonday.plusDays(selectedDayIndex.toLong()).toString()
        vm.flushEdtDaySeen(excludeDateIso = currentIso)
        vm.queueEdtDaySeen(currentIso)
        if (selectedMonday != lastLoadedMonday) {
            lastLoadedMonday = selectedMonday
            onLoadWeek(selectedMonday.toString(), selectedMonday.plusDays(4).toString())
        }
        if (selectedDayIndex >= 3) {
            val nextMon = selectedMonday.plusWeeks(1)
            vm.prefetchTimetableWeek(nextMon.toString(), nextMon.plusDays(4).toString())
        } else if (selectedDayIndex <= 1) {
            val prevMon = selectedMonday.minusWeeks(1)
            vm.prefetchTimetableWeek(prevMon.toString(), prevMon.plusDays(4).toString())
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Sélecteur Lun..Ven avec icônes centrées (chapeau rouge éval., calendrier orange changements + New)
        val dayNames = listOf("Lun", "Mar", "Mer", "Jeu", "Ven")
        val allWeekSlots = state.timetableByWeek[selectedMonday.toString()]?.slots
            ?: state.timetablePayload?.slots.orEmpty()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            dayNames.forEachIndexed { idx, name ->
                val dayDate = selectedMonday.plusDays(idx.toLong())
                val iso = dayDate.toString()
                val selected = idx == selectedDayIndex
                val isTodayCell = dayDate == today
                val daySlots = allWeekSlots.filter { it.startDate.startsWith(iso) }
                val hasChange = daySlots.any { it.isCancelled || it.isModified } || vm.isEdtDayHasUnseenChange(iso)
                val hasUnseenChange = vm.isEdtDayHasUnseenChange(iso)
                val hasEval = dayHasEvaluation(iso, state.homeworkPayload)

                val dayLabelColor = when {
                    p.isHighlighter && selected -> p.accent.highlighterActiveForeground.copy(alpha = 0.88f)
                    p.isHighlighter -> p.accent.highlighterPastelForeground
                    selected -> if (p.accent.luminance() > 0.55f) Color(0xFF0A132A) else Color.White
                    else -> p.muted
                }
                val numColor = when {
                    p.isHighlighter && selected -> p.accent.highlighterActiveForeground
                    p.isHighlighter -> p.text
                    selected -> if (p.accent.luminance() > 0.55f) Color(0xFF0A132A) else Color.White
                    else -> p.text
                }
                val evalIconColor = when {
                    p.isHighlighter && selected -> HighlighterEvalInk
                    selected -> Color(0xFFFECACA)
                    else -> Color(0xFFDC2626)
                }
                val changeIconColor = when {
                    p.isHighlighter && selected -> HighlighterEvalInk
                    selected -> Color(0xFFFDE68A)
                    else -> EdtOrange
                }

                Box(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (p.isHighlighter) {
                                    Modifier.highlighterPillBackground(
                                        color = p.accent,
                                        isActive = selected,
                                        isDark = p.isDark,
                                        rotationDeg = if (selected) -1.1f else -0.6f,
                                        underlineThickness = 2.8.dp,
                                    )
                                } else {
                                    Modifier
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(if (selected) p.accent else p.cardFill)
                                        .border(
                                            width = if (isTodayCell && !selected) 1.4.dp else 0.9.dp,
                                            color = if (selected) p.accent else if (isTodayCell) p.accent.copy(alpha = 0.75f) else p.cardBorder,
                                            shape = RoundedCornerShape(11.dp),
                                        )
                                },
                            )
                            .clickable { scope.launch { pagerState.animateScrollToPage(currentWeekIndex * 5 + idx) } }
                            .padding(vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(name, style = themeId.uiStyle(size = 10.sp, weight = FontWeight.SemiBold, color = dayLabelColor))
                        Text("${dayDate.dayOfMonth}", style = themeId.numberStyle(size = 13.5.sp, weight = FontWeight.Bold, color = numColor))
                        Row(
                            modifier = Modifier.height(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (hasEval) {
                                Icon(
                                    imageVector = Icons.Rounded.School,
                                    contentDescription = "Évaluation",
                                    tint = evalIconColor,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                            if (hasChange) {
                                Icon(
                                    imageVector = Icons.Rounded.EventBusy,
                                    contentDescription = "Changement d'EDT",
                                    tint = changeIconColor,
                                    modifier = Modifier.size(12.5.dp),
                                )
                            }
                        }
                    }

                    if (hasUnseenChange) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 3.dp, y = (-5).dp)
                                .clip(CircleShape)
                                .background(EdtOrange)
                                .padding(horizontal = 4.5.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = "New",
                                style = themeId.uiStyle(size = 8.sp, weight = FontWeight.Bold, color = Color.White),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // Pager horizontal fluide multi-semaines (Ven -> Lun suivant, Lun -> Ven précédent), aligné en haut
        PullToRefreshBox(
            isRefreshing = state.isLoadingTimetable,
            onRefresh = {
                onRefreshWeek(selectedMonday.toString(), selectedMonday.plusDays(4).toString())
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            HorizontalPager(
                state = pagerState,
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxSize(),
            ) { pageIdx ->
                val pageWeek = pageIdx / 5
                val pageDay = pageIdx % 5
                val pageMonday = baseMonday.plusWeeks(pageWeek.toLong())
                val pageDate = pageMonday.plusDays(pageDay.toLong())
                val pageHasCachedWeek = state.timetableByWeek.containsKey(pageMonday.toString())
                val pageWeekSlots = state.timetableByWeek[pageMonday.toString()]?.slots
                    ?: if (pageMonday == selectedMonday) allWeekSlots else emptyList()
                val daySlots = pageWeekSlots
                    .filter { it.startDate.startsWith(pageDate.toString()) }
                    .sortedBy { it.startDate }

                EdtDayPage(
                    slots = daySlots,
                    isLoading = state.isLoadingTimetable && !pageHasCachedWeek,
                    homeworkPayload = state.homeworkPayload,
                    vm = vm,
                    themeId = themeId,
                )
            }
        }
    }
}

@Composable
private fun EdtDayPage(
    slots: List<TimetableSlot>,
    isLoading: Boolean,
    homeworkPayload: HomeworkPayload?,
    vm: MainViewModel,
    themeId: NotEdThemeId,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    if (isLoading && slots.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp, color = p.accent)
                    Text("Chargement de l’emploi du temps…", style = themeId.uiStyle(size = 13.sp, weight = FontWeight.Medium, color = p.muted))
                }
            }
        }
        return
    }
    if (slots.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = p.muted.copy(alpha = 0.7f), modifier = Modifier.size(28.dp))
                    Text("Aucun cours ce jour-là.", style = themeId.uiStyle(size = 13.5.sp, weight = FontWeight.Medium, color = p.muted))
                }
            }
        }
        return
    }

    val blocks = splitIntoSessionBlocks(slots)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        blocks.forEachIndexed { blockIdx, (blockSlots, gapBefore) ->
            if (blockIdx > 0 && gapBefore != null) {
                item(key = "lunch_$blockIdx") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        EdtDashedSeparator(color = p.cardBorder, modifier = Modifier.weight(1f))
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(p.cardFill)
                                .border(0.8.dp, p.cardBorder, CircleShape)
                                .padding(horizontal = 10.dp, vertical = 3.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (gapBefore >= 60) Icons.Rounded.Restaurant else Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = p.muted,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = formatBreakLabel(gapBefore, isLong = true),
                                style = themeId.uiStyle(size = 11.sp, weight = FontWeight.SemiBold, color = p.muted),
                            )
                        }
                        EdtDashedSeparator(color = p.cardBorder, modifier = Modifier.weight(1f))
                    }
                }
            }

            item(key = "block_$blockIdx") {
                NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        blockSlots.forEachIndexed { idx, slot ->
                            if (idx > 0) {
                                val prevEnd = minutesOf(blockSlots[idx - 1].endDate)
                                val currStart = minutesOf(slot.startDate)
                                val gap = currStart - prevEnd
                                if (gap >= 10) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 52.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        EdtDashedSeparator(color = p.muted.copy(alpha = 0.35f), modifier = Modifier.weight(1f))
                                        Text(
                                            text = formatBreakLabel(gap, isLong = false),
                                            style = themeId.uiStyle(size = 10.sp, weight = FontWeight.SemiBold, color = p.muted),
                                        )
                                        EdtDashedSeparator(color = p.muted.copy(alpha = 0.35f), modifier = Modifier.weight(1f))
                                    }
                                } else {
                                    HorizontalDivider(
                                        color = p.cardBorder.copy(alpha = 0.55f),
                                        modifier = Modifier.padding(start = 52.dp),
                                    )
                                }
                            }
                            EdtCourseRow(
                                slot = slot,
                                hwInfo = homeworkIndicatorForSlot(slot, homeworkPayload),
                                vm = vm,
                                themeId = themeId,
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(104.dp)) }
    }
}

@Composable
private fun EdtCourseRow(
    slot: TimetableSlot,
    hwInfo: Pair<Boolean, Boolean>,
    vm: MainViewModel,
    themeId: NotEdThemeId,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val upperType = slot.typeCours.uppercase()
    val isPermanent = upperType.contains("PERMANENCE")
    val isHolidayOrEvent = upperType.contains("CONGE") ||
        upperType.contains("FERIE") ||
        upperType.contains("VACANCE") ||
        upperType.contains("EVENEMENT") ||
        upperType.contains("SORTIE") ||
        upperType.contains("REUNION") ||
        upperType.contains("CONSEIL") ||
        (slot.subjectCode.isBlank() && slot.teacherName.isBlank() && slot.room.isBlank())

    val displayName = resolveDisplayName(slot, isHolidayOrEvent)
    val subjectColor = when {
        slot.isCancelled -> p.accent
        isPermanent || isHolidayOrEvent -> p.muted
        else -> vm.subjectColor(slot.subjectCode, displayName).color
    }
    val subjectIcon = vm.subjectIcon(slot.subjectCode, displayName)
    val startTime = slot.startDate.drop(11).take(5)
    val endTime = slot.endDate.drop(11).take(5)
    val formattedRoom = formatRoom(slot.room)
    val (hasHomework, hasEval) = hwInfo

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (slot.isCancelled) 0.62f else 1f)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Column(modifier = Modifier.width(44.dp), horizontalAlignment = Alignment.End) {
            Text(
                text = startTime,
                style = themeId.numberStyle(size = 11.5.sp, weight = FontWeight.Bold, color = if (slot.isCancelled) p.muted else p.text),
                maxLines = 1,
            )
            Text(
                text = endTime,
                style = themeId.numberStyle(size = 10.sp, weight = FontWeight.Medium, color = p.muted),
                maxLines = 1,
            )
        }

        Box(
            modifier = Modifier
                .width(3.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (isHolidayOrEvent) EdtOrange.copy(alpha = 0.75f) else subjectColor),
        )

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (isHolidayOrEvent) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = if (upperType.contains("CONGE") || upperType.contains("VACANCE")) Icons.Rounded.WbSunny else Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = EdtOrange,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = displayName,
                        style = themeId.uiStyle(size = 13.sp, weight = FontWeight.Bold, color = p.text),
                        maxLines = 2,
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (isPermanent) {
                        Text(
                            text = displayName,
                            style = themeId.uiStyle(size = 12.5.sp, weight = FontWeight.SemiBold, color = p.muted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        SubjectPillBadge(
                            label = displayName,
                            icon = subjectIcon,
                            color = subjectColor,
                            pillMode = SubjectPillDisplayMode.ICON_AND_TEXT,
                            themeId = themeId,
                            compact = true,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }

                    if (slot.isCancelled) {
                        EdtBadge("Annulé", bg = if (p.isHighlighter) Color(0xCCDC2626) else p.accent, fg = Color.White, themeId = themeId)
                    } else {
                        if (hasEval) {
                            EdtBadge(
                                text = "Éval.",
                                bg = if (p.isHighlighter) HighlighterEvalYellow.copy(alpha = 0.95f) else p.accent.copy(alpha = if (p.isDark) 0.25f else 0.13f),
                                fg = if (p.isHighlighter) HighlighterEvalInk else p.accent,
                                border = if (p.isHighlighter) null else p.accent.copy(alpha = 0.45f),
                                icon = Icons.Rounded.School,
                                themeId = themeId,
                            )
                        } else if (hasHomework) {
                            EdtBadge(
                                text = "Devoir",
                                bg = EdtHomeworkBlue.copy(alpha = if (p.isDark) 0.25f else 0.10f),
                                fg = EdtHomeworkBlue,
                                themeId = themeId,
                            )
                        }
                        if (slot.isModified) {
                            EdtBadge(
                                text = "Modifié",
                                bg = if (p.isHighlighter) Color(0xC7F9A8D4) else EdtOrange.copy(alpha = if (p.isDark) 0.25f else 0.15f),
                                fg = if (p.isHighlighter) Color(0xFF831843) else EdtOrange,
                                border = if (p.isHighlighter) null else EdtOrange.copy(alpha = 0.45f),
                                themeId = themeId,
                            )
                        }
                    }
                }

                if (slot.teacherName.isNotBlank()) {
                    Text(
                        text = slot.teacherName,
                        style = themeId.uiStyle(size = 11.sp, color = p.muted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (formattedRoom.isNotEmpty()) {
            Text(
                text = formattedRoom,
                style = themeId.uiStyle(
                    size = 11.5.sp,
                    weight = FontWeight.Bold,
                    color = when {
                        slot.isCancelled -> p.muted
                        slot.isModified -> EdtOrange
                        else -> p.text
                    },
                ).copy(textDecoration = if (slot.isCancelled) TextDecoration.LineThrough else TextDecoration.None),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun EdtBadge(
    text: String,
    bg: Color,
    fg: Color,
    themeId: NotEdThemeId,
    border: Color? = null,
    icon: ImageVector? = null,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .then(
                if (p.isHighlighter) {
                    Modifier.highlighterPillBackground(color = bg, isActive = false, rotationDeg = -1.0f)
                } else {
                    Modifier
                        .clip(CircleShape)
                        .background(bg)
                        .then(if (border != null) Modifier.border(0.8.dp, border, CircleShape) else Modifier)
                },
            )
            .padding(horizontal = if (p.isHighlighter) 6.5.dp else 5.5.dp, vertical = if (p.isHighlighter) 2.dp else 1.5.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(10.5.dp),
            )
        }
        Text(
            text = text,
            style = themeId.uiStyle(size = 9.5.sp, weight = FontWeight.Bold, color = fg),
            maxLines = 1,
        )
    }
}

@Composable
private fun EdtDashedSeparator(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.height(1.dp)) {
        drawLine(
            color = color,
            start = Offset(0f, 0f),
            end = Offset(size.width, 0f),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.5.dp.toPx(), 3.dp.toPx())),
        )
    }
}

private fun splitIntoSessionBlocks(slots: List<TimetableSlot>): List<Pair<List<TimetableSlot>, Int?>> {
    if (slots.isEmpty()) return emptyList()
    val hasAllDay = slots.any { slot ->
        val upper = slot.typeCours.uppercase()
        upper.contains("CONGE") || upper.contains("VACANCE") || upper.contains("FERIE") ||
            (minutesOf(slot.endDate) - minutesOf(slot.startDate)) >= 360
    }
    if (hasAllDay) return listOf(slots to null)

    val result = mutableListOf<Pair<List<TimetableSlot>, Int?>>()
    var current = mutableListOf(slots.first())
    var gapBeforeCurrent: Int? = null
    for (i in 1 until slots.size) {
        val gap = minutesOf(slots[i].startDate) - minutesOf(slots[i - 1].endDate)
        if (gap >= 30) {
            result += current to gapBeforeCurrent
            current = mutableListOf(slots[i])
            gapBeforeCurrent = gap
        } else {
            current += slots[i]
        }
    }
    result += current to gapBeforeCurrent
    return result
}

private fun formatBreakLabel(minutes: Int, isLong: Boolean): String {
    val prefix = if (isLong) "Pause" else "Récré"
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h > 0 && m > 0 -> "$prefix · ${h}h${m.toString().padStart(2, '0')}"
        h > 0 -> "$prefix · ${h}h"
        else -> "$prefix · $m min"
    }
}

private fun formatRoom(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val lower = Normalizer.normalize(trimmed.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    val alreadyPrefixed = listOf(
        "salle", "s.", "s ", "labo", "gym", "cdi", "amphi",
        "atelier", "piscine", "stade", "cour", "foyer", "ext",
    ).any { lower.startsWith(it) }
    return if (alreadyPrefixed) trimmed else "Salle $trimmed"
}

private fun resolveDisplayName(slot: TimetableSlot, isHolidayOrEvent: Boolean): String {
    val candidates = listOf(slot.text, slot.subjectName, slot.typeCours)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    val meaningful = candidates.firstOrNull { candidate ->
        val norm = Normalizer.normalize(candidate.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .uppercase()
        norm !in EdtGenericLabels
    }
    return meaningful ?: if (isHolidayOrEvent) "Événement" else (candidates.firstOrNull() ?: "Cours")
}

private fun homeworkIndicatorForSlot(slot: TimetableSlot, payload: HomeworkPayload?): Pair<Boolean, Boolean> {
    val dayIso = slot.startDate.take(10)
    val day = payload?.days?.firstOrNull { it.date == dayIso } ?: return false to false
    val matching = day.entries.filter { entry ->
        entry.hasHomework && slot.subjectCode.isNotBlank() && entry.subjectCode.equals(slot.subjectCode, ignoreCase = true)
    }
    val hasHw = matching.isNotEmpty()
    val hasEval = matching.any { it.isEvaluation || EvaluationKeywordDetector.findMatches(it.homeworkText).isNotEmpty() }
    return hasHw to hasEval
}

private fun dayHasEvaluation(iso: String, payload: HomeworkPayload?): Boolean {
    val day = payload?.days?.firstOrNull { it.date == iso } ?: return false
    return day.entries.any { it.hasHomework && (it.isEvaluation || EvaluationKeywordDetector.findMatches(it.homeworkText).isNotEmpty()) }
}

private fun minutesOf(isoDateTime: String): Int {
    val parts = isoDateTime.drop(11).take(5).split(":")
    if (parts.size != 2) return 0
    return (parts[0].toIntOrNull() ?: 0) * 60 + (parts[1].toIntOrNull() ?: 0)
}

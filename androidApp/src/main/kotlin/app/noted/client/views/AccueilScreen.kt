package app.noted.client.views

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noted.client.MainUiState
import app.noted.client.MainViewModel
import app.noted.client.components.CompactWeatherGradeBar
import app.noted.client.components.EvolutionChart
import app.noted.client.components.EvolutionGradeDot
import app.noted.client.components.WidgetRefreshOverlay
import app.noted.client.theme.HighlighterEvalInk
import app.noted.client.theme.HighlighterEvalYellow
import app.noted.client.theme.NotEdCard
import app.noted.client.theme.NotEdPillSurface
import app.noted.client.theme.NotEdThemeId
import app.noted.client.theme.NumberFormatters
import app.noted.client.theme.SubjectIconCatalog
import app.noted.client.theme.SubjectPillDisplayMode
import app.noted.shared.domain.EvaluationKeywordDetector
import app.noted.shared.domain.calculator.AverageCalculator
import app.noted.shared.model.ComputedGrade
import app.noted.shared.model.EvolutionPoint
import app.noted.shared.model.HomeworkEntry
import app.noted.shared.model.MailMessage
import app.noted.shared.model.PeriodSummary
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DoneGreen = Color(0xFF16A34A)
private val TimelineBlue = Color(0xFF1E3A8A)

private sealed interface HomeworkBucket {
    data class SingleDay(val date: String, val entries: List<HomeworkEntry>) : HomeworkBucket
    data class Future(val entries: List<HomeworkEntry>) : HomeworkBucket
}

/**
 * Portage fidèle de `AccueilView.swift` :
 * - Widget Devoirs restants (Variante E1 : encart héros gauche + 4 jours + pointillés + cercle Suite)
 * - Widget Moyenne et notes (`MOY-GEN` via `CompactWeatherGradeBar(isHero = true)` + 3 dernières notes)
 * - Widget Messages (3 derniers messages compacts)
 * - Overlays natifs au clic (détail d'un jour de devoirs, radar + toutes les matières, message)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccueilDashboardContent(
    state: MainUiState,
    vm: MainViewModel,
    onOpenSubjectInNotes: (String) -> Unit,
    onOpenNotesOverview: () -> Unit,
    onOpenAllNotesAnnual: () -> Unit,
    onOpenSimulator: () -> Unit,
    onOpenAttachment: (fileId: Long, fileType: String, fileName: String) -> Unit = { _, _, _ -> },
) {
    val themeId = state.activeTheme
    val p = themeId.palette(isSystemInDarkTheme())
    var expandedBucket by remember { mutableStateOf<HomeworkBucket?>(null) }
    var openedMessage by remember { mutableStateOf<MailMessage?>(null) }
    var openedGrade by remember { mutableStateOf<ComputedGrade?>(null) }

    val upcomingDays = remember(state.homeworkPayload) {
        state.homeworkPayload?.days.orEmpty()
            .mapNotNull { day ->
                val list = day.entries.filter { it.hasHomework }
                if (list.isEmpty()) null else day.date to list
            }
            .sortedBy { it.first }
    }

    // L'accueil reste toujours figé sur la période en cours (indépendant du sélecteur de Notes).
    val summary = state.homePeriodSummary
    val recentMessages = state.messagesPayload?.messages.orEmpty().take(2)
    val doneOverrides = state.localDoneOverrides
    val isRefreshingHome = state.isLoadingHomework || state.isLoadingMessages || state.isLoadingNotes
    val cardCorner = themeId.palette(isSystemInDarkTheme()).cornerRadius

    // Mise en page fixe sans scroll de page + pull-to-refresh natif + spinners par widget (exactement comme iOS).
    val pullState = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshingHome,
        onRefresh = vm::refreshAll,
        state = pullState,
        // Sur l'Accueil, chaque widget affiche déjà son propre overlay spinner (pas de double spinner).
        indicator = {},
        modifier = Modifier.fillMaxSize(),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val viewportH = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(viewportH)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(top = 4.dp, bottom = 94.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 1. Widget Devoirs restants (Variante E1 exacte d'iOS)
                Box(modifier = Modifier.fillMaxWidth()) {
                    HomeworkTimelineWidget(
                        upcomingDays = upcomingDays,
                        themeId = themeId,
                        doneOverrides = doneOverrides,
                        onTapBucket = { expandedBucket = it },
                    )
                    WidgetRefreshOverlay(
                        isLoading = state.isLoadingHomework,
                        loadingLabel = "Mise à jour des devoirs…",
                        errorMessage = if (upcomingDays.isEmpty()) state.homeworkError else null,
                        cornerRadius = cardCorner,
                        themeId = themeId,
                        onRetry = vm::refreshHomework,
                        modifier = Modifier.matchParentSize(),
                    )
                }

                // 2. Widget Messages (2 derniers messages compacts)
                Box(modifier = Modifier.fillMaxWidth()) {
                    MessagesWidget(
                        messages = recentMessages,
                        vm = vm,
                        themeId = themeId,
                        onTapMessage = { openedMessage = it },
                    )
                    WidgetRefreshOverlay(
                        isLoading = state.isLoadingMessages,
                        loadingLabel = "Mise à jour des messages…",
                        errorMessage = if (recentMessages.isEmpty()) state.messagesError else null,
                        cornerRadius = cardCorner,
                        themeId = themeId,
                        onRetry = vm::refreshMessages,
                        modifier = Modifier.matchParentSize(),
                    )
                }

                // 3. Widget Moyenne et notes (occupe tout l'espace restant jusqu'au menu principal)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    SummaryAndGradesWidget(
                        summary = summary,
                        showNonSignificant = state.showNonSignificant,
                        subjectColorOverrides = state.subjectColorOverrides,
                        vm = vm,
                        themeId = themeId,
                        onExpandSummary = onOpenNotesOverview,
                        onOpenAllNotesAnnual = onOpenAllNotesAnnual,
                        onOpenSimulator = onOpenSimulator,
                        onTapGrade = { openedGrade = it },
                        modifier = Modifier.fillMaxSize(),
                    )
                    WidgetRefreshOverlay(
                        isLoading = state.isLoadingNotes,
                        loadingLabel = "Mise à jour des notes…",
                        errorMessage = if (summary == null) state.notesError else null,
                        cornerRadius = cardCorner,
                        themeId = themeId,
                        onRetry = vm::refreshNotes,
                        modifier = Modifier.matchParentSize(),
                    )
                }
            }
        }
    }

    expandedBucket?.let { bucket ->
        HomeworkBucketOverlaySheet(
            bucket = bucket,
            vm = vm,
            themeId = themeId,
            doneOverrides = doneOverrides,
            onToggle = vm::toggleHomeworkDone,
            onOpenDocument = onOpenAttachment,
            onDismiss = { expandedBucket = null },
        )
    }

    openedMessage?.let { msg ->
        MessageDetailSheet(
            message = msg,
            vm = vm,
            themeId = themeId,
            loadDetail = { vm.loadMessageDetail(msg) },
            onOpenAttachment = onOpenAttachment,
            onDismiss = { openedMessage = null },
        )
    }

    openedGrade?.let { grade ->
        val subject = summary?.subjects?.firstOrNull {
            it.code == grade.subjectCode || (grade.subjectCode.isBlank() && it.name == grade.subjectName)
        }
        GradeQuickDetailSheet(
            grade = grade,
            subject = subject,
            vm = vm,
            themeId = themeId,
            onDismiss = { openedGrade = null },
        )
    }
}

@Composable
private fun HomeworkTimelineWidget(
    upcomingDays: List<Pair<String, List<HomeworkEntry>>>,
    themeId: NotEdThemeId,
    doneOverrides: Map<String, Boolean>,
    onTapBucket: (HomeworkBucket) -> Unit,
) {
    val isDone: (HomeworkEntry) -> Boolean = { entry -> doneOverrides[entry.id] ?: entry.isDone }
    val p = themeId.palette(isSystemInDarkTheme())
    val heroDay = upcomingDays.firstOrNull()
    val nextDays = upcomingDays.drop(1).take(4)
    val futureEntries = upcomingDays.drop(5).flatMap { it.second }

    NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = null,
                    tint = p.text,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Devoirs restants",
                    style = themeId.uiStyle(size = 14.sp, weight = FontWeight.Bold, color = p.text),
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "Cliquez sur les cercles",
                    style = themeId.uiStyle(size = 11.sp, weight = FontWeight.Medium, color = p.muted),
                    maxLines = 1,
                )
            }

            HorizontalDivider(color = p.cardBorder.copy(alpha = 0.65f))

            if (heroDay != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    HeroHomeworkBox(
                        date = heroDay.first,
                        entries = heroDay.second,
                        themeId = themeId,
                        isDone = isDone,
                        onClick = { onTapBucket(HomeworkBucket.SingleDay(heroDay.first, heroDay.second)) },
                    )

                    if (nextDays.isNotEmpty() || futureEntries.isNotEmpty()) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.Top,
                        ) {
                            nextDays.forEachIndexed { idx, (date, entries) ->
                                TimelineDayColumn(
                                    label = formatDayNumber(date),
                                    entries = entries,
                                    isLast = idx == nextDays.lastIndex,
                                    themeId = themeId,
                                    isDone = isDone,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onTapBucket(HomeworkBucket.SingleDay(date, entries)) },
                                )
                            }
                            FutureInlineCircleColumn(
                                entries = futureEntries,
                                hasLeftLine = nextDays.isNotEmpty(),
                                themeId = themeId,
                                isDone = isDone,
                                onClick = { onTapBucket(HomeworkBucket.Future(futureEntries)) },
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = DoneGreen, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Aucun devoir à venir pour le moment.", style = themeId.uiStyle(size = 13.sp, color = p.muted))
                }
            }
        }
    }
}

@Composable
private fun HeroHomeworkBox(
    date: String,
    entries: List<HomeworkEntry>,
    themeId: NotEdThemeId,
    isDone: (HomeworkEntry) -> Boolean,
    onClick: () -> Unit,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val evalCount = countEvals(entries)
    val evalColor = if (p.isHighlighter) p.text else p.accent
    val boxTint = if (evalCount > 0) evalColor else TimelineBlue
    val shape = RoundedCornerShape(12.dp)

    Column(
        modifier = Modifier
            .width(74.dp)
            .clip(shape)
            .background(boxTint.copy(alpha = if (p.isDark) 0.16f else 0.06f))
            .border(BorderStroke(1.dp, boxTint.copy(alpha = if (p.isDark) 0.40f else 0.20f)), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = formatShortDayMonth(date),
            style = themeId.uiStyle(size = 10.5.sp, weight = FontWeight.Bold, color = boxTint),
            maxLines = 1,
        )
        HomeworkProgressRing(
            entries = entries,
            size = 40.dp,
            strokeWidth = 4.2.dp,
            fontSize = 15.sp,
            themeId = themeId,
            isDone = isDone,
        )
        if (evalCount > 0) {
            EvalTinyBadge(evalCount = evalCount, themeId = themeId, solid = true)
        } else {
            Text(
                text = "Prochain",
                style = themeId.uiStyle(size = 8.5.sp, weight = FontWeight.Medium, color = p.muted),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TimelineDayColumn(
    label: String,
    entries: List<HomeworkEntry>,
    isLast: Boolean,
    themeId: NotEdThemeId,
    isDone: (HomeworkEntry) -> Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val remaining = entries.count { !isDone(it) }
    val evalCount = countEvals(entries)
    val evalColor = if (p.isHighlighter) p.text else p.accent
    val dotColor = when {
        evalCount > 0 -> evalColor
        remaining == 0 -> DoneGreen
        p.isHighlighter -> p.text
        else -> TimelineBlue
    }
    val dotSize = if (evalCount > 0) 11.dp else 8.dp
    val trackColor = p.muted.copy(alpha = if (p.isDark) 0.45f else 0.35f)
    val stemColor = if (evalCount > 0) evalColor.copy(alpha = 0.6f) else if (remaining == 0) DoneGreen.copy(alpha = 0.5f) else trackColor

    Column(
        modifier = modifier
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Centre de la ligne horizontale = 34 + 6.5 = 40.5 dp (aligné au sub-pixel avec FutureInlineCircleColumn)
        Column(
            modifier = Modifier
                .height(34.dp)
                .padding(bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Bottom,
        ) {
            if (evalCount > 0) {
                EvalTinyBadge(evalCount = evalCount, themeId = themeId, solid = true)
                Spacer(modifier = Modifier.height(2.dp))
            }
            Text(
                text = label,
                style = themeId.uiStyle(size = 9.5.sp, weight = FontWeight.Bold, color = p.text),
                maxLines = 1,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(13.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(2.dp)) {
                val mid = size.width / 2f
                drawLine(trackColor, Offset(0f, size.height / 2f), Offset(mid, size.height / 2f), strokeWidth = 2.dp.toPx())
                drawLine(
                    color = trackColor,
                    start = Offset(mid, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = if (isLast) PathEffect.dashPathEffect(floatArrayOf(3.5.dp.toPx(), 3.dp.toPx())) else null,
                )
            }
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(dotColor)
                    .border(1.5.dp, p.solidCardFill, CircleShape),
            )
        }

        Box(
            modifier = Modifier
                .width(if (evalCount > 0) 2.dp else 1.5.dp)
                .height(9.dp)
                .background(stemColor),
        )

        HomeworkProgressRing(
            entries = entries,
            size = 32.dp,
            strokeWidth = 3.5.dp,
            fontSize = 12.5.sp,
            themeId = themeId,
            isDone = isDone,
        )
    }
}

@Composable
private fun FutureInlineCircleColumn(
    entries: List<HomeworkEntry>,
    hasLeftLine: Boolean,
    themeId: NotEdThemeId,
    isDone: (HomeworkEntry) -> Boolean,
    onClick: () -> Unit,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val trackColor = p.muted.copy(alpha = if (p.isDark) 0.45f else 0.35f)
    val evalCount = countEvals(entries)

    val dashWidth = if (hasLeftLine) 6.dp else 4.dp
    Column(
        modifier = Modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 24.5 dp + rayon cercle 16 dp = 40.5 dp : alignement exact avec la ligne des pointillés !
        Box(
            modifier = Modifier
                .height(24.5.dp)
                .padding(start = dashWidth, bottom = 3.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Text("Suite", style = themeId.uiStyle(size = 9.5.sp, weight = FontWeight.SemiBold, color = p.muted))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(
                modifier = Modifier
                    .width(dashWidth)
                    .height(2.dp),
            ) {
                drawLine(
                    color = trackColor,
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.5.dp.toPx(), 3.dp.toPx())),
                )
            }
            if (entries.isEmpty()) {
                Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(32.dp)) {
                        drawCircle(
                            color = trackColor,
                            style = Stroke(
                                width = 2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.5.dp.toPx(), 3.dp.toPx())),
                            ),
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = p.muted.copy(alpha = 0.65f),
                        modifier = Modifier.size(13.dp),
                    )
                }
            } else {
                HomeworkProgressRing(
                    entries = entries,
                    size = 32.dp,
                    strokeWidth = 3.5.dp,
                    fontSize = 12.5.sp,
                    themeId = themeId,
                    isDone = isDone,
                )
            }
        }
        if (evalCount > 0) {
            Spacer(modifier = Modifier.height(4.dp))
            Box(modifier = Modifier.padding(start = dashWidth)) {
                EvalTinyBadge(evalCount = evalCount, themeId = themeId, solid = false)
            }
        }
    }
}

@Composable
private fun HomeworkProgressRing(
    entries: List<HomeworkEntry>,
    size: Dp,
    strokeWidth: Dp,
    fontSize: TextUnit,
    themeId: NotEdThemeId,
    isDone: (HomeworkEntry) -> Boolean,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val total = entries.size
    val done = entries.count { isDone(it) }
    val remaining = (total - done).coerceAtLeast(0)
    val progress = if (total == 0) 1f else done.toFloat() / total.toFloat()
    val evalCount = countEvals(entries)
    val evalColor = if (p.isHighlighter) p.text else p.accent
    val ringColor = DoneGreen

    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            drawCircle(color = p.barTrack, style = Stroke(width = strokeWidth.toPx()))
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                style = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round),
            )
        }
        if (remaining == 0) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = DoneGreen, modifier = Modifier.size(size * 0.45f))
        } else {
            Text(
                text = "$remaining",
                style = themeId.numberStyle(
                    size = fontSize,
                    weight = FontWeight.Bold,
                    color = if (evalCount > 0) evalColor else p.text,
                ),
            )
        }
    }
}

@Composable
private fun EvalTinyBadge(evalCount: Int, themeId: NotEdThemeId, solid: Boolean) {
    val p = themeId.palette(isSystemInDarkTheme())
    NotEdPillSurface(
        themeId = themeId,
        color = when {
            p.isHighlighter -> HighlighterEvalYellow
            solid -> p.accent
            else -> p.accent.copy(alpha = if (p.isDark) 0.24f else 0.12f)
        },
        isActive = p.isHighlighter,
        strokeColor = if (!p.isHighlighter && !solid) p.accent.copy(alpha = 0.45f) else null,
        strokeWidth = 0.8.dp,
    ) {
        Text(
            text = "$evalCount éval.",
            style = themeId.uiStyle(
                size = 8.5.sp,
                weight = FontWeight.Bold,
                color = when {
                    p.isHighlighter -> HighlighterEvalInk
                    solid -> Color.White
                    else -> p.accent
                },
            ),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
        )
    }
}

@Composable
private fun SummaryAndGradesWidget(
    summary: PeriodSummary?,
    showNonSignificant: Boolean,
    subjectColorOverrides: Map<String, String>,
    vm: MainViewModel,
    themeId: NotEdThemeId,
    onExpandSummary: () -> Unit,
    onOpenAllNotesAnnual: () -> Unit,
    onOpenSimulator: () -> Unit,
    onTapGrade: (ComputedGrade) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val allGrades = remember(summary, showNonSignificant) {
        if (summary == null) emptyList()
        else AverageCalculator.allChronologicalGrades(summary)
            .filter { showNonSignificant || !isHiddenNonCounted(it) }
            .sortedWith(compareByDescending<ComputedGrade> { it.date }.thenByDescending { it.id })
    }
    val (evoPoints, gradeDots) = remember(summary, subjectColorOverrides) {
        if (summary == null) {
            emptyList<EvolutionPoint>() to emptyList<EvolutionGradeDot>()
        } else {
            buildGeneralGradeSeries(summary, vm)
        }
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var activeGradeId by remember(summary?.periodCode) { mutableStateOf(allGrades.firstOrNull()?.id) }
    var suppressScrollSync by remember { mutableStateOf(false) }
    var isScrubbingChart by remember { mutableStateOf(false) }
    var scrollJob by remember { mutableStateOf<Job?>(null) }
    var showChartHint by remember(summary?.periodCode) { mutableStateOf(true) }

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
                activeGradeId = gradeId
            } finally {
                suppressScrollSync = false
            }
        }
    }

    LaunchedEffect(listState, allGrades) {
        snapshotFlow {
            val visible = listState.layoutInfo.visibleItemsInfo
            if (visible.isEmpty()) return@snapshotFlow null
            val first = visible.first()
            val nearAnchor = abs(first.offset) <= 12
            if (!listState.isScrollInProgress || nearAnchor) {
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
    val activeHighlight = activeGradeModel?.let { vm.subjectColor(it.subjectCode, it.subjectName).color }

    NotEdCard(themeId = themeId, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.BarChart, contentDescription = null, tint = p.text, modifier = Modifier.size(16.dp))
                val periodBadge = summary?.shortLabel?.takeIf { it.isNotBlank() }
                Text(
                    text = if (periodBadge != null) "Moyenne et notes ($periodBadge)" else "Moyenne et notes",
                    style = themeId.uiStyle(size = 14.sp, weight = FontWeight.Bold, color = p.text),
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "Cliquez sur les évaluations",
                    style = themeId.uiStyle(size = 11.sp, weight = FontWeight.Medium, color = p.muted),
                )
            }

            HorizontalDivider(color = p.cardBorder.copy(alpha = 0.65f))

            if (summary?.generalAverage != null) {
                Box(modifier = Modifier.clickable(onClick = onExpandSummary)) {
                    CompactWeatherGradeBar(
                        value = summary.generalAverage!!,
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
            } else {
                Text("Aucune note sur cette période.", style = themeId.uiStyle(size = 13.sp, color = p.muted))
            }

            // Titre `Évaluations (N)` à gauche + boutons `Voir plus…` (Année / MOY-GEN) et `± Et si…` à droite
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Évaluations (${allGrades.size})",
                    style = themeId.uiStyle(size = 12.sp, weight = FontWeight.Bold, color = p.muted),
                    maxLines = 1,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = onOpenAllNotesAnnual,
                        modifier = Modifier.height(30.dp),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 0.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = p.solidCardFill,
                            contentColor = p.text,
                        ),
                        elevation = ButtonDefaults.filledTonalButtonElevation(
                            defaultElevation = 2.dp,
                            pressedElevation = 1.dp,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = null,
                            tint = p.text,
                            modifier = Modifier.size(12.5.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Voir plus…",
                            style = themeId.uiStyle(size = 11.5.sp, weight = FontWeight.SemiBold, color = p.text),
                            maxLines = 1,
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenSimulator,
                        modifier = Modifier.height(30.dp),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 0.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = p.solidCardFill,
                            contentColor = p.text,
                        ),
                        elevation = ButtonDefaults.filledTonalButtonElevation(
                            defaultElevation = 2.dp,
                            pressedElevation = 1.dp,
                        ),
                    ) {
                        Text(
                            text = "± Et si…",
                            style = themeId.uiStyle(size = 11.5.sp, weight = FontWeight.SemiBold, color = p.text),
                            maxLines = 1,
                        )
                    }
                }
            }

            // Exactement l'espace de 3 évaluations compactes (sans dépliage : date à gauche, chevron `>` à droite)
            if (allGrades.isNotEmpty()) {
                val snapBehavior = rememberSnapFlingBehavior(lazyListState = listState, snapPosition = SnapPosition.Start)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(114.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, p.cardBorder.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                ) {
                    val dynamicTopInset = (maxHeight - 38.dp).coerceAtLeast(60.dp)
                    LazyColumn(
                        state = listState,
                        reverseLayout = true,
                        flingBehavior = snapBehavior,
                        contentPadding = PaddingValues(top = dynamicTopInset),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(allGrades, key = { _, g -> g.id }) { _, grade ->
                            val isSelected = grade.id == activeGradeId
                            val gColor = vm.subjectColor(grade.subjectCode, grade.subjectName).color
                            val gIcon = vm.subjectIcon(grade.subjectCode, grade.subjectName)
                            val showsNoBar = grade.isExcludedStatus || grade.valueOn20 == null
                            val rawCode = grade.subjectCode.trim()
                            val pillLabel = if (rawCode.isEmpty()) grade.subjectName.take(4).uppercase() else rawCode.uppercase()

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .background(if (isSelected) gColor.copy(alpha = if (p.isDark) 0.22f else 0.12f) else Color.Transparent)
                                    .clickable {
                                        activeGradeId = grade.id
                                        onTapGrade(grade)
                                    }
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = NumberFormatters.shortDate(grade.date),
                                    style = themeId.uiStyle(
                                        size = 11.sp,
                                        weight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) p.text else p.muted,
                                    ),
                                    modifier = Modifier.width(42.dp),
                                    maxLines = 1,
                                )

                                if (showsNoBar) {
                                    Row(
                                        modifier = Modifier.weight(1f),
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

                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Voir le détail",
                                    tint = if (isSelected) gColor else p.muted,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Courbe interactive tout en bas (sans légende) remplissant tout l'espace restant au-dessus du menu
            if (evoPoints.size >= 2) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    val chartH = maxHeight.coerceAtLeast(108.dp)
                    EvolutionChart(
                        points = evoPoints,
                        themeId = themeId,
                        height = chartH,
                        gradeDots = gradeDots,
                        selectedGradeId = activeGradeId,
                        highlightColor = activeHighlight,
                        showScrubHint = showChartHint,
                        repeatScrubHint = true,
                        showLegend = false,
                        onScrubHintDismissed = { showChartHint = false },
                        onScrubStateChanged = { scrubbing ->
                            isScrubbingChart = scrubbing
                        },
                        onSelectGradeId = { hitId ->
                            val matchIdx = allGrades.indexOfFirst { it.id == hitId }
                            if (matchIdx >= 0) {
                                jumpToGrade(matchIdx, hitId, instant = isScrubbingChart)
                            }
                        },
                    )
                }
            }
        }
    }
}

/**
 * Construit 1 point d'évolution de moyenne générale et 1 point individuel coloré par matière
 * pour chaque note comptée de la période (alignement 1:1 exact sur l'axe X).
 */
private fun buildGeneralGradeSeries(
    summary: PeriodSummary,
    vm: MainViewModel,
): Pair<List<EvolutionPoint>, List<EvolutionGradeDot>> {
    val coefBySubject = summary.subjects.associate {
        val key = it.code.ifBlank { it.name }
        key to (it.coefficient.takeIf { c -> c > 0.0 } ?: 1.0)
    }
    val countedChrono = AverageCalculator.allChronologicalGrades(summary)
        .filter { it.isSignificant && !it.isExcludedStatus && it.valueOn20 != null }
        .sortedWith(compareBy<ComputedGrade> { it.date }.thenBy { it.id })

    val bySubject = mutableMapOf<String, MutableList<ComputedGrade>>()
    val evoPoints = mutableListOf<EvolutionPoint>()
    val dots = mutableListOf<EvolutionGradeDot>()

    countedChrono.forEach { grade ->
        val sKey = grade.subjectCode.ifBlank { grade.subjectName }
        bySubject.getOrPut(sKey) { mutableListOf() }.add(grade)

        var genNum = 0.0
        var genDen = 0.0
        var clsNum = 0.0
        var clsDen = 0.0

        bySubject.forEach { (k, list) ->
            val subjectCoef = coefBySubject[k] ?: 1.0
            var sNum = 0.0
            var sDen = 0.0
            var cNum = 0.0
            var cDen = 0.0
            list.forEach { g ->
                val c = g.coefficient
                if (c <= 0.0) return@forEach
                g.valueOn20?.let { v ->
                    sNum += v * c
                    sDen += c
                }
                g.classAverageOn20?.let { v ->
                    cNum += v * c
                    cDen += c
                }
            }
            if (sDen > 0.0) {
                genNum += (sNum / sDen) * subjectCoef
                genDen += subjectCoef
            }
            if (cDen > 0.0) {
                clsNum += (cNum / cDen) * subjectCoef
                clsDen += subjectCoef
            }
        }

        val genAvg = if (genDen > 0.0) genNum / genDen else return@forEach
        val clsAvg = if (clsDen > 0.0) clsNum / clsDen else null
        val v20 = grade.valueOn20 ?: return@forEach
        val idx = evoPoints.size
        evoPoints += EvolutionPoint(
            date = grade.date,
            label = grade.title,
            average = genAvg,
            classAverage = clsAvg,
        )
        dots += EvolutionGradeDot(
            id = grade.id,
            index = idx,
            valueOn20 = v20,
            coefficient = grade.coefficient,
            label = NumberFormatters.french(v20, 1),
            date = grade.date,
            color = vm.subjectColor(grade.subjectCode, grade.subjectName).color,
        )
    }

    return evoPoints to dots
}

@Composable
private fun MessagesWidget(
    messages: List<MailMessage>,
    vm: MainViewModel,
    themeId: NotEdThemeId,
    onTapMessage: (MailMessage) -> Unit,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Email, contentDescription = null, tint = p.text, modifier = Modifier.size(16.dp))
                Text(
                    text = "Messages",
                    style = themeId.uiStyle(size = 14.sp, weight = FontWeight.Bold, color = p.text),
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "Cliquez sur les messages",
                    style = themeId.uiStyle(size = 11.sp, weight = FontWeight.Medium, color = p.muted),
                )
            }

            HorizontalDivider(color = p.cardBorder.copy(alpha = 0.65f))

            if (messages.isEmpty()) {
                Text(
                    text = "Aucun message reçu pour le moment.",
                    style = themeId.uiStyle(size = 13.sp, color = p.muted),
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    messages.forEach { msg ->
                        val isUnread = !msg.isRead
                        val resolved = vm.resolveSubject(msg.senderName)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onTapMessage(msg) },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = NumberFormatters.shortDate(msg.date.take(10)),
                                style = themeId.uiStyle(
                                    size = 11.5.sp,
                                    weight = if (isUnread) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isUnread) p.text else p.muted,
                                ),
                                modifier = Modifier.width(44.dp),
                                maxLines = 1,
                            )
                            if (resolved != null) {
                                val shortLabel = resolved.first.ifBlank { resolved.second }.uppercase()
                                SubjectPillBadge(
                                    label = shortLabel,
                                    icon = vm.subjectIcon(resolved.first, resolved.second),
                                    color = vm.subjectColor(resolved.first, resolved.second).color,
                                    pillMode = SubjectPillDisplayMode.ICON_AND_TEXT,
                                    themeId = themeId,
                                    isSelected = false,
                                    compact = true,
                                )
                            } else {
                                OtherSenderBadge(
                                    label = shortOtherSenderLabel(msg),
                                    color = p.muted,
                                    themeId = themeId,
                                    isSelected = false,
                                    compact = true,
                                )
                            }
                            Text(
                                text = msg.subject.ifBlank { "(Sans objet)" },
                                style = themeId.uiStyle(
                                    size = 13.sp,
                                    weight = if (isUnread) FontWeight.Bold else FontWeight.Normal,
                                    color = p.text,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }


        }
    }
}

/**
 * Fenêtre rapide d'une évaluation ouverte depuis l'Accueil :
 * - En haut : moyenne de la matière en barre héro (`min / moy / max`)
 * - En bas : barre dépliée de l'évaluation (`titre + coef + date + min / moy / max`)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GradeQuickDetailSheet(
    grade: ComputedGrade,
    subject: app.noted.shared.model.ComputedSubject?,
    vm: MainViewModel,
    themeId: NotEdThemeId,
    onDismiss: () -> Unit,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val sColor = vm.subjectColor(grade.subjectCode, grade.subjectName).color
    val sIcon = vm.subjectIcon(grade.subjectCode, grade.subjectName)
    val shortCode = grade.subjectCode.ifBlank { grade.subjectName.take(4) }.uppercase()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = p.solidCardFill,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (subject?.average != null) {
                val coefText = NumberFormatters.coef(subject.coefficient)
                Text(
                    text = subject.name,
                    style = themeId.uiStyle(size = 17.sp, weight = FontWeight.Bold, color = p.text),
                )
                CompactWeatherGradeBar(
                    value = subject.average!!,
                    outOf = 20.0,
                    classAverage = subject.classAverage,
                    classMin = subject.classMin,
                    classMax = subject.classMax,
                    barColor = sColor,
                    themeId = themeId,
                    isAverage = true,
                    isHero = true,
                    showClassLabels = true,
                ) {
                    SubjectPillBadge(
                        label = "$shortCode ($coefText)",
                        icon = sIcon,
                        color = sColor,
                        pillMode = SubjectPillDisplayMode.ICON_AND_TEXT,
                        themeId = themeId,
                        compact = true,
                    )
                }
                HorizontalDivider(color = p.cardBorder)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, sColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
            ) {
                CompactGradeSheetRow(
                    grade = grade,
                    themeId = themeId,
                    subjectIcon = sIcon,
                    subjectColor = sColor,
                    isSelected = true,
                    onClick = onDismiss,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeworkBucketOverlaySheet(
    bucket: HomeworkBucket,
    vm: MainViewModel,
    themeId: NotEdThemeId,
    doneOverrides: Map<String, Boolean>,
    onToggle: (HomeworkEntry) -> Unit,
    onOpenDocument: (Long, String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val isDone: (HomeworkEntry) -> Boolean = { entry -> doneOverrides[entry.id] ?: entry.isDone }
    val p = themeId.palette(isSystemInDarkTheme())
    val (title, entries) = when (bucket) {
        is HomeworkBucket.SingleDay -> formatFullDay(bucket.date) to bucket.entries
        is HomeworkBucket.Future -> "Prochains devoirs" to bucket.entries
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = p.solidCardFill,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = themeId.uiStyle(size = 18.sp, weight = FontWeight.Bold, color = p.text))
            entries.forEach { entry ->
                HomeworkEntryCard(
                    entry = entry,
                    mode = "homework",
                    isDone = isDone(entry),
                    vm = vm,
                    themeId = themeId,
                    linkedHomeworks = emptyList(),
                    onToggleDone = { onToggle(entry) },
                    onOpenDocument = onOpenDocument,
                    onTapLinkedHomework = {},
                )
            }
        }
    }
}

/** Compte toutes les évaluations annoncées (même si les révisions sont cochées « Fait »). */
private fun countEvals(entries: List<HomeworkEntry>): Int =
    entries.count { entry ->
        entry.isEvaluation || EvaluationKeywordDetector.findMatches(entry.homeworkText).isNotEmpty()
    }

private fun formatShortDayMonth(iso: String): String = runCatching {
    val d = LocalDate.parse(iso)
    d.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRANCE)).replace(".", "")
}.getOrDefault(NumberFormatters.shortDate(iso))

private fun formatDayNumber(iso: String): String = runCatching {
    val d = LocalDate.parse(iso)
    d.format(DateTimeFormatter.ofPattern("EEE d", Locale.FRANCE)).replace(".", "")
}.getOrDefault(iso.takeLast(2))

private fun formatFullDay(iso: String): String = runCatching {
    val d = LocalDate.parse(iso)
    d.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE)).replaceFirstChar { it.uppercase() }
}.getOrDefault(iso)

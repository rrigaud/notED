package app.noted.client.views

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noted.client.MainUiState
import app.noted.client.MainViewModel
import app.noted.client.components.CompactWeatherGradeBar
import app.noted.client.components.WidgetRefreshOverlay
import app.noted.client.theme.HighlighterEvalInk
import app.noted.client.theme.HighlighterEvalYellow
import app.noted.client.theme.NotEdCard
import app.noted.client.theme.NotEdPillSurface
import app.noted.client.theme.NotEdThemeId
import app.noted.client.theme.NumberFormatters
import app.noted.client.theme.SubjectPillDisplayMode
import app.noted.shared.domain.EvaluationKeywordDetector
import app.noted.shared.domain.calculator.AverageCalculator
import app.noted.shared.model.ComputedGrade
import app.noted.shared.model.HomeworkEntry
import app.noted.shared.model.MailMessage
import app.noted.shared.model.PeriodSummary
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
 * Tableau de bord Accueil (UX v3) :
 * - Widget Devoirs restants (Variante E1 : encart héros gauche + 4 jours + pointillés + cercle suite)
 * - Widget Messages (3 derniers messages compacts)
 * - Widget Moyenne et notes (`MOY-GEN` + séparation `Dernières notes` avec `± Et si…` + 3 dernières notes + `⤢ Voir plus…` en bas à droite)
 * - Au clic sur une note : overlay zoomé centré avec flou temps réel derrière (géré au niveau racine)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccueilDashboardContent(
    state: MainUiState,
    vm: MainViewModel,
    onOpenNotesOverview: () -> Unit,
    onOpenAllNotesAnnual: () -> Unit,
    onOpenSimulator: () -> Unit,
    onOpenPackPro: () -> Unit = {},
    onShowExpiredOverlay: () -> Unit = onOpenPackPro,
    onZoomGrade: (ComputedGrade) -> Unit,
    onOpenAttachment: (fileId: Long, fileType: String, fileName: String) -> Unit = { _, _, _ -> },
) {
    val themeId = state.activeTheme
    var expandedBucket by remember { mutableStateOf<HomeworkBucket?>(null) }
    var openedMessage by remember { mutableStateOf<MailMessage?>(null) }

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
    val recentMessages = state.messagesPayload?.messages.orEmpty().take(3)
    val doneOverrides = state.localDoneOverrides
    val isRefreshingHome = state.isLoadingHomework || state.isLoadingMessages || state.isLoadingNotes
    val cardCorner = themeId.palette(isSystemInDarkTheme()).cornerRadius

    // Pull-to-refresh natif progressif en haut + spinners par widget (comme sur les autres onglets).
    val pullState = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshingHome,
        onRefresh = vm::refreshAll,
        state = pullState,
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
                val isProLocked = !state.proAccess.isUnlocked

                // 1. Widget Devoirs restants (aperçu live conservé même à J+31, clic -> carte J+31)
                Box(modifier = Modifier.fillMaxWidth()) {
                    HomeworkTimelineWidget(
                        upcomingDays = upcomingDays,
                        themeId = themeId,
                        doneOverrides = doneOverrides,
                        isProLocked = isProLocked,
                        onTapBucket = { expandedBucket = it },
                        onTapLocked = onShowExpiredOverlay,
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

                // 2. Widget Messages (aperçu live conservé même à J+31, clic -> carte J+31)
                Box(modifier = Modifier.fillMaxWidth()) {
                    MessagesWidget(
                        messages = recentMessages,
                        locallyReadIds = state.locallyReadMessageIds,
                        vm = vm,
                        themeId = themeId,
                        isProLocked = isProLocked,
                        onTapMessage = { openedMessage = it },
                        onTapLocked = onShowExpiredOverlay,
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

                // 3. Widget Moyenne et notes (occupe tout l'espace libre sans jamais tronquer une progressbar)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    SummaryAndGradesWidget(
                        summary = summary,
                        showNonSignificant = state.showNonSignificant,
                        vm = vm,
                        themeId = themeId,
                        onExpandSummary = onOpenNotesOverview,
                        onOpenAllNotesAnnual = onOpenAllNotesAnnual,
                        onOpenSimulator = onOpenSimulator,
                        onTapGrade = onZoomGrade,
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
}

@Composable
private fun WidgetProLockPill(themeId: NotEdThemeId) {
    val p = themeId.palette(isSystemInDarkTheme())
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(p.accentSoft)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = p.accent,
            modifier = Modifier.size(10.dp),
        )
        Text(
            text = "Pack PRO",
            style = themeId.uiStyle(size = 10.sp, weight = FontWeight.Bold, color = p.accent),
            maxLines = 1,
        )
    }
}

@Composable
private fun HomeworkTimelineWidget(
    upcomingDays: List<Pair<String, List<HomeworkEntry>>>,
    themeId: NotEdThemeId,
    doneOverrides: Map<String, Boolean>,
    isProLocked: Boolean = false,
    onTapBucket: (HomeworkBucket) -> Unit,
    onTapLocked: () -> Unit = {},
) {
    val isDone: (HomeworkEntry) -> Boolean = { entry -> doneOverrides[entry.id] ?: entry.isDone }
    val p = themeId.palette(isSystemInDarkTheme())
    val heroDay = upcomingDays.firstOrNull()
    val nextDays = upcomingDays.drop(1).take(4)
    val futureEntries = upcomingDays.drop(5).flatMap { it.second }

    NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                if (isProLocked) {
                    WidgetProLockPill(themeId = themeId)
                } else {
                    Text(
                        text = "Clique sur les cercles",
                        style = themeId.uiStyle(size = 11.sp, weight = FontWeight.Medium, color = p.muted),
                        maxLines = 1,
                    )
                }
            }

            HorizontalDivider(color = p.cardBorder.copy(alpha = 0.65f))

            if (heroDay != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (isProLocked) 0.78f else 1f),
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
        if (isProLocked) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = onTapLocked,
                    ),
            )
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
        // Le badge d'évaluation est placé au-dessus du cercle (comme sur les autres jours), sans le libellé « Suite ».
        Box(
            modifier = Modifier
                .height(24.5.dp)
                .padding(start = dashWidth, bottom = 3.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            if (evalCount > 0) {
                EvalTinyBadge(evalCount = evalCount, themeId = themeId, solid = false)
            }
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

    NotEdCard(themeId = themeId, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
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
                    text = "Clique sur les barres",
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

            // Séparation `Dernières notes` + trait pleine largeur
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Dernières notes",
                    style = themeId.uiStyle(size = 11.5.sp, weight = FontWeight.Bold, color = p.muted),
                    maxLines = 1,
                )
                HorizontalDivider(
                    color = p.cardBorder.copy(alpha = 0.75f),
                    modifier = Modifier.weight(1f),
                )
            }

            // Liste adaptative : affiche exactement le nombre de barres entières qui rentrent dans l'espace libre
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                val rowH = 34.dp
                val gapH = 4.dp
                val fitCount = ((maxHeight + gapH) / (rowH + gapH)).toInt().coerceAtLeast(0)
                val visibleGrades = allGrades.take(fitCount)

                if (visibleGrades.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(gapH)) {
                        visibleGrades.forEach { grade ->
                            val gColor = vm.subjectColor(grade.subjectCode, grade.subjectName).color
                            val gIcon = vm.subjectIcon(grade.subjectCode, grade.subjectName)
                            val showsNoBar = grade.isExcludedStatus || grade.valueOn20 == null
                            val rawCode = grade.subjectCode.trim()
                            val pillLabel = if (rawCode.isEmpty()) grade.subjectName.take(4).uppercase() else rawCode.uppercase()

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(rowH)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onTapGrade(grade) },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = NumberFormatters.shortDate(grade.date),
                                    style = themeId.uiStyle(
                                        size = 11.5.sp,
                                        weight = FontWeight.Medium,
                                        color = p.muted,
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

            // Boutons `⤢ Voir plus…` et `± Et si…` en bas à droite
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = onOpenAllNotesAnnual,
                    modifier = Modifier.height(28.dp),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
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
                        modifier = Modifier.size(11.5.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Voir plus…",
                        style = themeId.uiStyle(size = 11.sp, weight = FontWeight.SemiBold, color = p.text),
                        maxLines = 1,
                    )
                }
                FilledTonalButton(
                    onClick = onOpenSimulator,
                    modifier = Modifier.height(28.dp),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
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
                        style = themeId.uiStyle(size = 11.sp, weight = FontWeight.SemiBold, color = p.text),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun MessagesWidget(
    messages: List<MailMessage>,
    locallyReadIds: Set<Long>,
    vm: MainViewModel,
    themeId: NotEdThemeId,
    isProLocked: Boolean = false,
    onTapMessage: (MailMessage) -> Unit,
    onTapLocked: () -> Unit = {},
) {
    val p = themeId.palette(isSystemInDarkTheme())
    NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                if (isProLocked) {
                    WidgetProLockPill(themeId = themeId)
                } else {
                    Text(
                        text = "Clique sur les messages",
                        style = themeId.uiStyle(size = 11.sp, weight = FontWeight.Medium, color = p.muted),
                    )
                }
            }

            HorizontalDivider(color = p.cardBorder.copy(alpha = 0.65f))

            if (messages.isEmpty()) {
                Text(
                    text = "Aucun message reçu pour le moment.",
                    style = themeId.uiStyle(size = 13.sp, color = p.muted),
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                Column(
                    modifier = Modifier.alpha(if (isProLocked) 0.78f else 1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    messages.forEach { msg ->
                        val isUnread = !msg.isRead && msg.id !in locallyReadIds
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
        if (isProLocked) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = onTapLocked,
                    ),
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

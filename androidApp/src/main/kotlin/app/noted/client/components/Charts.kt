package app.noted.client.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import app.noted.client.theme.NotEdThemeId
import app.noted.client.theme.NumberFormatters
import app.noted.shared.domain.calculator.AverageCalculator
import app.noted.shared.model.ComputedSubject
import app.noted.shared.model.EvolutionPoint
import app.noted.shared.model.PeriodBarEntry
import app.noted.shared.model.PeriodSummary
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Portage fidèle de `RadarChartView.swift` (graphique radar 5/10/15/20 + classe + élève + disque central).
 */
@Composable
fun RadarChart(
    summary: PeriodSummary,
    themeId: NotEdThemeId,
    isSimplified: Boolean = false,
    showCenterAverage: Boolean = true,
    chartHeight: Dp = 224.dp,
    modifier: Modifier = Modifier,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val items = summary.subjects.filter { it.average != null }.take(14)
    if (items.size < 3) {
        Box(modifier = modifier.fillMaxWidth().height(chartHeight), contentAlignment = Alignment.Center) {
            Text(
                text = "Graphique radar disponible dès 3 matières.",
                style = themeId.uiStyle(size = 13.sp, color = p.muted),
            )
        }
        return
    }

    val radarLabelPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(chartHeight),
        contentAlignment = Alignment.Center,
    ) {
        val hasCenter = !isSimplified && showCenterAverage
        val minDim = minOf(maxWidth, maxHeight)
        val ringDiameter = if (hasCenter) minDim * 0.32f else 0.dp

        Canvas(modifier = Modifier.fillMaxSize()) {
            val dim = minOf(size.width, size.height)
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = dim * if (isSimplified) 0.47f else if (hasCenter) 0.36f else 0.38f
            val minR = if (hasCenter) dim * 0.16f else 0f
            val count = items.size

            fun pt(radius: Float, index: Int): Offset {
                val angle = (2.0 * PI * index) / count - PI / 2.0
                return Offset(
                    x = center.x + (cos(angle) * radius).toFloat(),
                    y = center.y + (sin(angle) * radius).toFloat(),
                )
            }

            // Grille allégée : uniquement le 10 en pointillés et le contour externe 20
            listOf(10.0, 20.0).forEach { step ->
                val r = minR + (step / 20.0).toFloat() * (maxR - minR)
                val poly = Path().apply {
                    for (i in 0 until count) {
                        val pos = pt(r, i)
                        if (i == 0) moveTo(pos.x, pos.y) else lineTo(pos.x, pos.y)
                    }
                    close()
                }
                val isHalf = step == 10.0
                drawPath(
                    path = poly,
                    color = p.cardBorder.copy(alpha = if (isHalf) 1f else 0.65f),
                    style = Stroke(
                        width = (if (isSimplified) (if (isHalf) 0.9.dp else 0.6.dp) else (if (isHalf) 1.2.dp else 0.8.dp)).toPx(),
                        pathEffect = if (isHalf) PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())) else null,
                    ),
                )
            }

            // Axes
            for (i in 0 until count) {
                drawLine(
                    color = p.cardBorder.copy(alpha = 0.65f),
                    start = pt(minR, i),
                    end = pt(maxR, i),
                    strokeWidth = (if (isSimplified) 0.6.dp else 0.8.dp).toPx(),
                )
            }

            // Contour classe
            var hasClass = false
            val classPath = Path().apply {
                items.forEachIndexed { i, item ->
                    val clsVal = item.classAverage
                    if (clsVal != null) hasClass = true
                    val r = minR + ((clsVal ?: 0.0).coerceIn(0.0, 20.0) / 20.0).toFloat() * (maxR - minR)
                    val pos = pt(r, i)
                    if (i == 0) moveTo(pos.x, pos.y) else lineTo(pos.x, pos.y)
                }
                close()
            }
            if (hasClass) {
                drawPath(
                    path = classPath,
                    color = p.classStroke.copy(alpha = 0.85f),
                    style = Stroke(width = (if (isSimplified) 1.3.dp else 1.7.dp).toPx(), join = StrokeJoin.Round),
                )
            }

            // Polygone élève
            val studentPath = Path().apply {
                items.forEachIndexed { i, item ->
                    val v = (item.average ?: 0.0).coerceIn(0.0, 20.0)
                    val r = minR + (v / 20.0).toFloat() * (maxR - minR)
                    val pos = pt(r, i)
                    if (i == 0) moveTo(pos.x, pos.y) else lineTo(pos.x, pos.y)
                }
                close()
            }
            drawPath(studentPath, color = p.accentSoft)
            drawPath(
                path = studentPath,
                color = p.accent,
                style = Stroke(width = (if (isSimplified) 1.7.dp else 2.2.dp).toPx(), join = StrokeJoin.Round),
            )

            // Points
            val dotR = (if (isSimplified) 2.dp else 3.dp).toPx()
            items.forEachIndexed { i, item ->
                val v = (item.average ?: 0.0).coerceIn(0.0, 20.0)
                val r = minR + (v / 20.0).toFloat() * (maxR - minR)
                drawCircle(color = p.accent, radius = dotR, center = pt(r, i))
            }

            // Labels courts
            if (!isSimplified) {
                radarLabelPaint.color = p.muted.toArgb()
                radarLabelPaint.textSize = 11.sp.toPx()
                items.forEachIndexed { i, item ->
                    val lp = pt(maxR + 20.dp.toPx(), i)
                    drawContext.canvas.nativeCanvas.drawText(
                        shortRadarLabel(item),
                        lp.x,
                        lp.y + radarLabelPaint.textSize * 0.35f,
                        radarLabelPaint,
                    )
                }
            }
        }

        if (hasCenter) {
            Box(
                modifier = Modifier
                    .size(ringDiameter)
                    .clip(CircleShape)
                    .background(p.solidCardFill)
                    .border(1.dp, p.cardBorder, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = summary.generalAverage?.let { NumberFormatters.french2(it) } ?: "—",
                    style = themeId.numberStyle(size = 18.sp, weight = FontWeight.Bold, color = p.text),
                    maxLines = 1,
                )
            }
        }
    }
}

private fun shortRadarLabel(subject: ComputedSubject): String {
    val code = subject.code.trim()
    return if (code.length in 2..5) code.uppercase() else subject.name.take(4).uppercase()
}

/**
 * Portage fidèle de `PeriodHistogramView.swift` (`T1 | T2 | T3 · Année`).
 */
@Composable
fun PeriodHistogram(
    entries: List<PeriodBarEntry>,
    selectedPeriodCode: String,
    themeId: NotEdThemeId,
    modifier: Modifier = Modifier,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val annualCode = AverageCalculator.ANNUAL_PERIOD_CODE
    val periodEntries = entries.filter { it.periodCode != annualCode }
    val annualEntry = entries.firstOrNull { it.periodCode == annualCode }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        periodEntries.forEach { entry ->
            HistogramBar(
                entry = entry,
                isCurrent = entry.periodCode == selectedPeriodCode,
                themeId = themeId,
                modifier = Modifier.weight(1f),
            )
        }
        if (annualEntry != null) {
            Box(
                modifier = Modifier
                    .padding(bottom = 16.dp)
                    .width(1.dp)
                    .height(54.dp)
                    .background(p.cardBorder),
            )
            HistogramBar(
                entry = annualEntry,
                isCurrent = selectedPeriodCode == annualCode,
                themeId = themeId,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun HistogramBar(
    entry: PeriodBarEntry,
    isCurrent: Boolean,
    themeId: NotEdThemeId,
    modifier: Modifier = Modifier,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val barHeight = (entry.average.coerceIn(0.0, 20.0) / 20.0 * 58.0).coerceAtLeast(14.0).dp

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = NumberFormatters.french2(entry.average),
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (isCurrent) p.accent else p.text,
            maxLines = 1,
        )
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(barHeight)
                .clip(RoundedCornerShape(6.dp))
                .background(if (isCurrent) p.accent else p.barTrack),
        )
        Text(
            text = entry.shortLabel,
            style = themeId.uiStyle(
                size = 11.sp,
                weight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                color = if (isCurrent) p.accent else p.muted,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

data class EvolutionGradeDot(
    val id: String,
    val index: Int,
    val valueOn20: Double,
    val coefficient: Double,
    val label: String,
    val date: String = "",
    val color: Color? = null,
)

data class EvolutionActiveGrade(
    val stepIndex: Int,
    val valueOn20: Double,
    val label: String,
)

data class EvolutionPeriodBoundary(
    val x: Float,
    val label: String,
)

/**
 * Portage fidèle de `EvolutionChartView.swift` :
 * - Aire dégradée + courbe élève + moyenne de classe pointillée
 * - Ligne verticale de timeline magnétisée + capsule poignée en haut + pastille date au pied
 * - En mode `MOY` : point réel `activeGrade` à sa hauteur /20 avec pastille `CODE · 17,5`
 * - En mode matière : points individuels non reliés + légende (`Moyenne · Notes obtenues · Classe`)
 * - Scrubbing horizontal tactile fluide (tap ou drag) sans bloquer le scroll vertical
 */
@Composable
fun EvolutionChart(
    points: List<EvolutionPoint>,
    themeId: NotEdThemeId,
    height: Dp = 104.dp,
    gradeDots: List<EvolutionGradeDot> = emptyList(),
    periodBoundaries: List<EvolutionPeriodBoundary> = emptyList(),
    activeStepIndex: Int? = null,
    activeGrade: EvolutionActiveGrade? = null,
    selectedGradeId: String? = null,
    highlightColor: Color? = null,
    showScrubHint: Boolean = false,
    repeatScrubHint: Boolean = false,
    showLegend: Boolean = true,
    onScrubHintDismissed: (() -> Unit)? = null,
    onSelectStepIndex: ((Int) -> Unit)? = null,
    onSelectGradeId: ((String) -> Unit)? = null,
    onScrubStateChanged: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val highlight = highlightColor ?: themeId.selectionHighlightColor

    if (points.size < 2 && gradeDots.size < 2) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(48.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = "Courbe disponible dès 2 notes.",
                style = themeId.uiStyle(size = 12.sp, color = p.muted),
            )
        }
        return
    }

    val allValues = buildList {
        points.forEach {
            add(it.average)
            it.classAverage?.let(::add)
        }
        gradeDots.forEach { add(it.valueOn20) }
        activeGrade?.let { add(it.valueOn20) }
    }
    val minY = floor((allValues.minOrNull() ?: 0.0) - 1.5).coerceAtLeast(0.0)
    val maxY = ceil((allValues.maxOrNull() ?: 20.0) + 1.8).coerceAtMost(20.0)
    val spanY = (maxY - minY).coerceAtLeast(1.0)
    val count = if (gradeDots.isNotEmpty()) gradeDots.size else points.size
    val timelineIdx = if (gradeDots.isNotEmpty()) {
        gradeDots.firstOrNull { it.id == selectedGradeId }?.index
    } else {
        activeGrade?.stepIndex ?: activeStepIndex
    }
    val timelineDateLabel = run {
        val raw = if (gradeDots.isNotEmpty()) {
            gradeDots.firstOrNull { it.id == selectedGradeId }?.date
        } else {
            timelineIdx?.takeIf { it in points.indices }?.let { points[it].date }
        }
        if (raw.isNullOrBlank()) null else NumberFormatters.shortDate(raw).takeIf { it != raw }
    }

    val latestOnStep by rememberUpdatedState(onSelectStepIndex)
    val latestOnGrade by rememberUpdatedState(onSelectGradeId)
    val latestOnScrub by rememberUpdatedState(onScrubStateChanged)
    val latestOnHintDismissed by rememberUpdatedState(onScrubHintDismissed)
    val latestDots by rememberUpdatedState(gradeDots)
    val latestPoints by rememberUpdatedState(points)

    val hintProgress = remember { Animatable(0.76f) }
    val hintAlpha = remember { Animatable(0f) }
    LaunchedEffect(showScrubHint, repeatScrubHint) {
        if (!showScrubHint) {
            hintAlpha.snapTo(0f)
            return@LaunchedEffect
        }
        delay(450L)
        while (true) {
            hintProgress.snapTo(0.76f)
            hintAlpha.animateTo(1f, animationSpec = tween(durationMillis = 320))
            hintProgress.animateTo(0.24f, animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing))
            hintProgress.animateTo(0.76f, animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing))
            delay(220L)
            hintAlpha.animateTo(0f, animationSpec = tween(durationMillis = 420))
            if (!repeatScrubHint) break
            delay(3000L)
        }
    }

    val axisPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.RIGHT
        }
    }
    val boundaryPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    val badgePaint = remember {
        Paint().apply {
            isAntiAlias = true
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    val notePaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(height)) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(count) {
                        detectTapGestures { offset ->
                            latestOnHintDismissed?.invoke()
                            val padL = 26.dp.toPx()
                            val padR = 12.dp.toPx()
                            val plotW = (size.width - padL - padR).coerceAtLeast(1f)
                            val ratio = ((offset.x - padL) / plotW).coerceIn(0f, 1f)
                            val hit = (ratio * (count - 1).coerceAtLeast(1)).roundToInt().coerceIn(0, count - 1)
                            val dots = latestDots
                            if (dots.isNotEmpty() && latestOnGrade != null) {
                                latestOnGrade?.invoke(dots[hit.coerceIn(0, dots.lastIndex)].id)
                            } else {
                                latestOnStep?.invoke(hit.coerceIn(0, (latestPoints.size - 1).coerceAtLeast(0)))
                            }
                        }
                    }
                    .pointerInput(count) {
                        var lastHit = -1
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                latestOnHintDismissed?.invoke()
                                latestOnScrub?.invoke(true)
                                lastHit = -1
                                val padL = 26.dp.toPx()
                                val padR = 12.dp.toPx()
                                val plotW = (size.width - padL - padR).coerceAtLeast(1f)
                                val ratio = ((offset.x - padL) / plotW).coerceIn(0f, 1f)
                                val hit = (ratio * (count - 1).coerceAtLeast(1)).roundToInt().coerceIn(0, count - 1)
                                lastHit = hit
                                val dots = latestDots
                                if (dots.isNotEmpty() && latestOnGrade != null) {
                                    latestOnGrade?.invoke(dots[hit.coerceIn(0, dots.lastIndex)].id)
                                } else {
                                    latestOnStep?.invoke(hit.coerceIn(0, (latestPoints.size - 1).coerceAtLeast(0)))
                                }
                            },
                            onDragEnd = {
                                lastHit = -1
                                latestOnScrub?.invoke(false)
                            },
                            onDragCancel = {
                                lastHit = -1
                                latestOnScrub?.invoke(false)
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val padL = 26.dp.toPx()
                                val padR = 12.dp.toPx()
                                val plotW = (size.width - padL - padR).coerceAtLeast(1f)
                                val ratio = ((change.position.x - padL) / plotW).coerceIn(0f, 1f)
                                val hit = (ratio * (count - 1).coerceAtLeast(1)).roundToInt().coerceIn(0, count - 1)
                                if (hit == lastHit) return@detectHorizontalDragGestures
                                lastHit = hit
                                val dots = latestDots
                                if (dots.isNotEmpty() && latestOnGrade != null) {
                                    latestOnGrade?.invoke(dots[hit.coerceIn(0, dots.lastIndex)].id)
                                } else {
                                    latestOnStep?.invoke(hit.coerceIn(0, (latestPoints.size - 1).coerceAtLeast(0)))
                                }
                            },
                        )
                    },
            ) {
            val padL = 26.dp.toPx()
            val padR = 12.dp.toPx()
            val padT = 14.dp.toPx()
            val padB = 18.dp.toPx()
            val plotW = (size.width - padL - padR).coerceAtLeast(1f)
            val plotH = (size.height - padT - padB).coerceAtLeast(1f)

            fun xAt(index: Float): Float =
                if (count <= 1) padL + plotW / 2f else padL + (index / (count - 1)) * plotW

            fun yAt(v: Double): Float =
                padT + ((maxY - v) / spanY).toFloat().coerceIn(0f, 1f) * plotH

            // Grille horizontale + labels Y
            axisPaint.color = p.muted.toArgb()
            axisPaint.textSize = 9.5.sp.toPx()
            listOf(minY, (minY + maxY) / 2.0, maxY).forEach { tick ->
                val y = yAt(tick)
                drawLine(
                    color = p.cardBorder.copy(alpha = 0.7f),
                    start = Offset(padL, y),
                    end = Offset(padL + plotW, y),
                    strokeWidth = 0.8.dp.toPx(),
                )
                drawContext.canvas.nativeCanvas.drawText(
                    NumberFormatters.french(tick, maxDecimals = 0),
                    padL - 5.dp.toPx(),
                    y + 3.dp.toPx(),
                    axisPaint,
                )
            }

            // Séparateurs inter-périodes (vue Année)
            boundaryPaint.color = p.muted.toArgb()
            boundaryPaint.textSize = 9.sp.toPx()
            periodBoundaries.forEach { b ->
                val bx = xAt(b.x)
                drawLine(
                    color = p.muted.copy(alpha = 0.55f),
                    start = Offset(bx, padT),
                    end = Offset(bx, padT + plotH),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                )
                drawContext.canvas.nativeCanvas.drawText(b.label, bx, padT - 4.dp.toPx(), boundaryPaint)
            }

            // Courbe moyenne de classe (pointillée)
            if (points.count { it.classAverage != null } >= 2) {
                val clsPath = Path()
                var started = false
                points.forEachIndexed { idx, pt ->
                    val cls = pt.classAverage ?: return@forEachIndexed
                    val x = xAt(idx.toFloat())
                    val y = yAt(cls)
                    if (!started) {
                        clsPath.moveTo(x, y)
                        started = true
                    } else {
                        clsPath.lineTo(x, y)
                    }
                }
                drawPath(
                    path = clsPath,
                    color = p.classStroke.copy(alpha = 0.65f),
                    style = Stroke(
                        width = 1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
                    ),
                )
            }

            // Aire + courbe élève
            if (points.size >= 2) {
                val linePath = Path()
                val fillPath = Path()
                points.forEachIndexed { idx, pt ->
                    val x = xAt(idx.toFloat())
                    val y = yAt(pt.average)
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, padT + plotH)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(xAt(points.lastIndex.toFloat()), padT + plotH)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(p.accentSoft, Color.Transparent),
                        startY = padT,
                        endY = padT + plotH,
                    ),
                )
                drawPath(
                    path = linePath,
                    color = p.accent,
                    style = Stroke(width = 2.3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            // Ligne verticale magnétisée + capsule poignée + pastille date au pied
            timelineIdx?.takeIf { it in 0 until count }?.let { idx ->
                val tx = xAt(idx.toFloat())
                drawLine(
                    color = highlight.copy(alpha = 0.60f),
                    start = Offset(tx, padT - 2.dp.toPx()),
                    end = Offset(tx, padT + plotH),
                    strokeWidth = 1.5.dp.toPx(),
                )
                val capW = 22.dp.toPx()
                val capH = 10.dp.toPx()
                val capTop = padT - capH - 0.5.dp.toPx()
                val capLeft = (tx - capW / 2f).coerceIn(padL, size.width - padR - capW)
                val capCenterX = capLeft + capW / 2f
                val capCenterY = capTop + capH / 2f
                drawRoundRect(
                    color = highlight,
                    topLeft = Offset(capLeft, capTop),
                    size = androidx.compose.ui.geometry.Size(capW, capH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(capH / 2f),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.85f),
                    topLeft = Offset(capLeft, capTop),
                    size = androidx.compose.ui.geometry.Size(capW, capH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(capH / 2f),
                    style = Stroke(width = 1.dp.toPx()),
                )
                // Micro-flèches ‹ › à l'intérieur de la poignée slider
                val arrowDx = 5.dp.toPx()
                val arrowWing = 2.dp.toPx()
                val arrowStroke = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val leftChev = Path().apply {
                    moveTo(capCenterX - arrowDx + arrowWing, capCenterY - arrowWing)
                    lineTo(capCenterX - arrowDx, capCenterY)
                    lineTo(capCenterX - arrowDx + arrowWing, capCenterY + arrowWing)
                }
                val rightChev = Path().apply {
                    moveTo(capCenterX + arrowDx - arrowWing, capCenterY - arrowWing)
                    lineTo(capCenterX + arrowDx, capCenterY)
                    lineTo(capCenterX + arrowDx - arrowWing, capCenterY + arrowWing)
                }
                drawPath(leftChev, color = Color.White, style = arrowStroke)
                drawPath(rightChev, color = Color.White, style = arrowStroke)

                timelineDateLabel?.let { dateText ->
                    badgePaint.color = highlight.toArgb()
                    badgePaint.textSize = 9.sp.toPx()
                    val tw = badgePaint.measureText(dateText)
                    val pw = tw + 10.dp.toPx()
                    val ph = 14.dp.toPx()
                    val px = (tx - pw / 2f).coerceIn(padL, size.width - padR - pw)
                    val py = padT + plotH + 2.dp.toPx()
                    drawRoundRect(
                        color = p.solidCardFill.copy(alpha = 0.96f),
                        topLeft = Offset(px, py),
                        size = androidx.compose.ui.geometry.Size(pw, ph),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(ph / 2f),
                    )
                    drawRoundRect(
                        color = highlight.copy(alpha = 0.55f),
                        topLeft = Offset(px, py),
                        size = androidx.compose.ui.geometry.Size(pw, ph),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(ph / 2f),
                        style = Stroke(width = 0.9.dp.toPx()),
                    )
                    drawContext.canvas.nativeCanvas.drawText(
                        dateText,
                        px + pw / 2f - tw / 2f,
                        py + ph - 4.dp.toPx(),
                        badgePaint,
                    )
                }
            }

            // Curseur dynamique mode MOY : note réelle hors de la courbe
            if (gradeDots.isEmpty() && activeGrade != null && activeGrade.stepIndex in 0 until count) {
                val ax = xAt(activeGrade.stepIndex.toFloat())
                val ay = yAt(activeGrade.valueOn20)
                drawCircle(color = highlight.copy(alpha = 0.24f), radius = 11.dp.toPx(), center = Offset(ax, ay))
                drawCircle(color = highlight, radius = 5.5.dp.toPx(), center = Offset(ax, ay))
                drawCircle(color = Color.White, radius = 5.5.dp.toPx(), center = Offset(ax, ay), style = Stroke(width = 2.dp.toPx()))

                badgePaint.color = highlight.toArgb()
                badgePaint.textSize = 9.5.sp.toPx()
                val tw = badgePaint.measureText(activeGrade.label)
                val pw = tw + 12.dp.toPx()
                val ph = 15.dp.toPx()
                val px = (ax - pw / 2f).coerceIn(padL, size.width - padR - pw)
                val nearTop = activeGrade.valueOn20 > maxY - 2.6
                val py = if (nearTop) ay + 9.dp.toPx() else (ay - 9.dp.toPx() - ph).coerceAtLeast(2f)
                drawRoundRect(
                    color = p.solidCardFill.copy(alpha = 0.96f),
                    topLeft = Offset(px, py),
                    size = androidx.compose.ui.geometry.Size(pw, ph),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(ph / 2f),
                )
                drawRoundRect(
                    color = highlight.copy(alpha = 0.55f),
                    topLeft = Offset(px, py),
                    size = androidx.compose.ui.geometry.Size(pw, ph),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(ph / 2f),
                    style = Stroke(width = 0.9.dp.toPx()),
                )
                drawContext.canvas.nativeCanvas.drawText(
                    activeGrade.label,
                    px + pw / 2f - tw / 2f,
                    py + ph - 4.2.dp.toPx(),
                    badgePaint,
                )
            }

            // Points individuels non reliés (mode matière / accueil)
            if (gradeDots.isNotEmpty()) {
                notePaint.textSize = 9.5.sp.toPx()
                val labelH = 11.5.dp.toPx()
                val xGap = 2.5.dp.toPx()
                val edgePad = 2.dp.toPx()
                val dotCount = gradeDots.size

                // Pré-calcul des positions et boîtes 2D pour afficher toutes les notes
                // tant qu'aucune paire ne se chevauche (comme `canShowAllGradeLabels` sur iOS).
                val boxLeft = FloatArray(dotCount)
                val boxRight = FloatArray(dotCount)
                val boxTop = FloatArray(dotCount)
                val boxBottom = FloatArray(dotCount)
                val labelX = FloatArray(dotCount)
                val labelY = FloatArray(dotCount)

                for (i in 0 until dotCount) {
                    val dot = gradeDots[i]
                    val dx = xAt(dot.index.toFloat())
                    val dy = yAt(dot.valueOn20)
                    val baseR = (3.4 + dot.coefficient * 0.7).coerceIn(3.5, 5.5).dp.toPx()
                    val halfTw = notePaint.measureText(dot.label) * 0.5f
                    val nearTop = dot.valueOn20 > maxY - 2.4
                    val ly = if (nearTop) dy + baseR + 11.dp.toPx() else dy - baseR - 4.dp.toPx()
                    val clampedX = dx.coerceIn(padL + halfTw + edgePad, size.width - padR - halfTw - edgePad)
                    labelX[i] = clampedX
                    labelY[i] = ly
                    boxLeft[i] = clampedX - halfTw - xGap * 0.5f
                    boxRight[i] = clampedX + halfTw + xGap * 0.5f
                    boxTop[i] = ly - labelH
                    boxBottom[i] = ly
                }

                var showAllLabels = true
                outer@ for (i in 0 until dotCount) {
                    for (j in i + 1 until dotCount) {
                        if (boxLeft[i] < boxRight[j] &&
                            boxRight[i] > boxLeft[j] &&
                            boxTop[i] < boxBottom[j] &&
                            boxBottom[i] > boxTop[j]
                        ) {
                            showAllLabels = false
                            break@outer
                        }
                    }
                }

                for (i in 0 until dotCount) {
                    val dot = gradeDots[i]
                    val dx = xAt(dot.index.toFloat())
                    val dy = yAt(dot.valueOn20)
                    val isSelected = dot.id == selectedGradeId
                    val dotColor = dot.color ?: p.accent
                    val baseR = (3.4 + dot.coefficient * 0.7).coerceIn(3.5, 5.5).dp.toPx()
                    val r = if (isSelected) baseR + 1.8.dp.toPx() else baseR
                    if (isSelected) {
                        drawCircle(color = highlight.copy(alpha = 0.24f), radius = r + 5.dp.toPx(), center = Offset(dx, dy))
                    }
                    drawCircle(color = if (isSelected) highlight else p.solidCardFill, radius = r, center = Offset(dx, dy))
                    drawCircle(
                        color = if (isSelected) Color.White else dotColor,
                        radius = r,
                        center = Offset(dx, dy),
                        style = Stroke(width = if (isSelected) 2.dp.toPx() else 1.8.dp.toPx()),
                    )
                    if (isSelected || showAllLabels) {
                        notePaint.color = (if (isSelected) highlight else dotColor).toArgb()
                        val nearTop = dot.valueOn20 > maxY - 2.4
                        val ly = if (nearTop) dy + r + 11.dp.toPx() else dy - r - 4.dp.toPx()
                        val halfTw = notePaint.measureText(dot.label) * 0.5f
                        val isRightEdge = dot.index == gradeDots.lastIndex
                        val rawX = if (isRightEdge && timelineIdx == dot.index) dx - halfTw - 6.dp.toPx() else labelX[i]
                        val clampedX = rawX.coerceIn(padL + halfTw + edgePad, size.width - padR - halfTw - edgePad)
                        drawContext.canvas.nativeCanvas.drawText(dot.label, clampedX, ly, notePaint)
                    }
                }
            }
            }

            // Animation fantôme de glissement à la 1re ouverture uniquement
            if (showScrubHint && hintAlpha.value > 0.01f) {
                val plotStart = 26.dp
                val plotSpan = (maxWidth - 38.dp).coerceAtLeast(1.dp)
                val xDp = plotStart + plotSpan * hintProgress.value - 18.dp
                val yDp = height * 0.56f
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(xDp.roundToPx(), yDp.roundToPx())
                        }
                        .size(36.dp)
                        .alpha(hintAlpha.value)
                        .clip(CircleShape)
                        .background(highlight.copy(alpha = 0.18f))
                        .border(1.2.dp, highlight.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = highlight,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        if (showLegend) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendLine(p.accent, "Moyenne", p.muted)
                if (gradeDots.isNotEmpty()) {
                    LegendCircle(p.accent, "Notes obtenues (${gradeDots.size})", p.muted)
                }
                LegendDashed(p.classStroke, "Classe", p.muted)
            }
        }
    }
}

@Composable
private fun LegendLine(color: Color, label: String, textColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.width(12.dp).height(2.2.dp).background(color))
        Text(label, fontSize = 10.sp, color = textColor)
    }
}

@Composable
private fun LegendCircle(color: Color, label: String, textColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).border(1.6.dp, color, CircleShape))
        Text(label, fontSize = 10.sp, color = textColor)
    }
}

@Composable
private fun LegendDashed(color: Color, label: String, textColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.width(4.dp).height(1.4.dp).background(color.copy(alpha = 0.65f)))
        Box(modifier = Modifier.width(4.dp).height(1.4.dp).background(color.copy(alpha = 0.65f)))
        Text(label, fontSize = 10.sp, color = textColor)
    }
}

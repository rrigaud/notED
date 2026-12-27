package app.noted.client.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noted.client.theme.NotEdThemeId
import app.noted.client.theme.NumberFormatters
import app.noted.client.theme.buildHandDrawnLoopPath
import app.noted.client.theme.buildHighlighterStrokePath
import app.noted.client.theme.highlighterActiveForeground
import app.noted.client.theme.highlighterPillBackground
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Portage fidèle de `CompactWeatherGradeBar.swift` (Variante C validée sur iOS) :
 * - Track pleine largeur `0 -> outOf`
 * - Segment doux `[classMin -> classMax]`
 * - Trait vertical pour `classAverage`
 * - Pastille matière (ou `MOY-GEN`) opaque à gauche
 * - Note élève (boucle main levée sur `notED`, coup de Stabilo sur `Surligneur`, capsule sinon)
 * - Ligne optionnelle `min / moy / max` anti-chevauchement
 */
@Composable
fun CompactWeatherGradeBar(
    value: Double,
    outOf: Double,
    classAverage: Double?,
    classMin: Double?,
    classMax: Double?,
    barColor: Color,
    themeId: NotEdThemeId,
    isAverage: Boolean = false,
    isHero: Boolean = false,
    showClassLabels: Boolean = false,
    modifier: Modifier = Modifier,
    leadingPill: @Composable () -> Unit,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val density = LocalDensity.current
    val safeOutOf = if (outOf > 0.0) outOf else 20.0
    val formattedValue = if (isAverage) NumberFormatters.french2(value) else NumberFormatters.french(value, maxDecimals = 2)
    val trackHeight = if (isHero) 14.dp else 11.dp
    val rowHeight = if (isHero) 32.dp else 28.dp
    var measuredPillWidthPx by remember { mutableFloatStateOf(with(density) { 58.dp.toPx() }) }
    var measuredBubbleWidthPx by remember { mutableFloatStateOf(with(density) { 42.dp.toPx() }) }

    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight),
            contentAlignment = Alignment.CenterStart,
        ) {
            val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(80f)
            val trackHeightPx = with(density) { trackHeight.toPx() }
            fun xFor(v: Double): Float = (v / safeOutOf).toFloat().coerceIn(0f, 1f) * widthPx

            val minX = classMin?.let(::xFor)
            val maxX = classMax?.let(::xFor)
            val moyX = classAverage?.let(::xFor)
            val rawValX = xFor(value)
            val bubbleHalf = (measuredBubbleWidthPx * 0.5f).coerceAtLeast(with(density) { 17.dp.toPx() })
            val minSafeX = measuredPillWidthPx + bubbleHalf + with(density) { 4.dp.toPx() }
            val maxSafeX = (widthPx - bubbleHalf - with(density) { 1.dp.toPx() }).coerceAtLeast(minSafeX)
            val valCenterX = rawValX.coerceIn(minSafeX, maxSafeX)

            // Track de fond 0 -> outOf
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(p.barTrack),
            )

            // Segment classe [min -> max]
            if (minX != null && maxX != null) {
                val start = minOf(minX, maxX)
                val end = maxOf(minX, maxX)
                val segW = with(density) { (end - start).coerceAtLeast(trackHeightPx).toDp() }
                Box(
                    modifier = Modifier
                        .offset { IntOffset(start.roundToInt(), 0) }
                        .width(segW)
                        .height(trackHeight)
                        .clip(CircleShape)
                        .background(barColor.copy(alpha = if (p.isDark) 0.38f else 0.30f)),
                )
            } else if (minX != null) {
                val segW = with(density) { (widthPx - minX).coerceAtLeast(trackHeightPx).toDp() }
                Box(
                    modifier = Modifier
                        .offset { IntOffset(minX.roundToInt(), 0) }
                        .width(segW)
                        .height(trackHeight)
                        .clip(CircleShape)
                        .background(barColor.copy(alpha = if (p.isDark) 0.32f else 0.24f)),
                )
            }

            // Trait vertical moyenne de classe
            if (moyX != null) {
                val tickW = 2.2.dp
                val tickWPx = with(density) { tickW.toPx() }
                val clampedX = moyX.coerceIn(tickWPx, widthPx - tickWPx)
                Box(
                    modifier = Modifier
                        .offset { IntOffset((clampedX - tickWPx / 2f).roundToInt(), 0) }
                        .width(tickW)
                        .height(trackHeight + 8.dp)
                        .clip(RoundedCornerShape(1.1.dp))
                        .background(p.classStroke.copy(alpha = if (p.isDark) 0.95f else 0.85f)),
                )
            }

            // Pastille matière (fond 100 % opaque assorti à la carte)
            Box(
                modifier = Modifier
                    .onSizeChanged {
                        if (it.width > 10 && abs(it.width - measuredPillWidthPx) > 1f) {
                            measuredPillWidthPx = it.width.toFloat()
                        }
                    }
                    .then(
                        if (p.isHighlighter) {
                            Modifier
                                .rotate(-1f)
                                .drawBehind {
                                    val padX = 2.dp.toPx()
                                    val padY = 1.5.dp.toPx()
                                    val path = buildHighlighterStrokePath(size.width + padX * 2, size.height + padY * 2)
                                    path.translate(Offset(-padX, -padY))
                                    drawPath(path, p.solidCardFill)
                                }
                        } else {
                            Modifier.clip(CircleShape).background(p.solidCardFill)
                        },
                    ),
            ) {
                leadingPill()
            }

            // Bulle / note de l'élève
            val fontSize = if (isHero) 13.5.sp else 11.5.sp
            Box(
                modifier = Modifier
                    .offset { IntOffset((valCenterX - measuredBubbleWidthPx / 2f).roundToInt(), 0) }
                    .onSizeChanged {
                        if (it.width > 0 && abs(it.width - measuredBubbleWidthPx) > 1f) {
                            measuredBubbleWidthPx = it.width.toFloat()
                        }
                    },
            ) {
                when {
                    p.isHandDrawn -> {
                        Text(
                            text = formattedValue,
                            style = themeId.numberStyle(size = fontSize, weight = FontWeight.Bold, color = p.text),
                            maxLines = 1,
                            modifier = Modifier
                                .rotate(-2f)
                                .drawBehind {
                                    val padX = 1.5.dp.toPx()
                                    val padY = 1.5.dp.toPx()
                                    val path = buildHandDrawnLoopPath(size.width + padX * 2, size.height + padY * 2)
                                    path.translate(Offset(-padX, -padY))
                                    drawPath(path, p.solidCardFill)
                                    drawPath(
                                        path = path,
                                        color = barColor,
                                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                                    )
                                }
                                .padding(horizontal = if (isHero) 8.dp else 6.5.dp, vertical = 1.5.dp),
                        )
                    }
                    p.isHighlighter -> {
                        Box(
                            modifier = Modifier
                                .highlighterPillBackground(
                                    color = barColor,
                                    isActive = true,
                                    isDark = p.isDark,
                                    rotationDeg = -1.8f,
                                    underlineThickness = if (isHero) 2.4.dp else 2.dp,
                                    paperBacking = p.solidCardFill,
                                )
                                .padding(horizontal = if (isHero) 8.5.dp else 7.dp, vertical = if (isHero) 2.5.dp else 2.dp),
                        ) {
                            Text(
                                text = formattedValue,
                                style = themeId.numberStyle(
                                    size = fontSize,
                                    weight = FontWeight.Bold,
                                    color = barColor.highlighterActiveForeground,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                    else -> {
                        Box(
                            modifier = Modifier
                                .shadow(2.dp, CircleShape)
                                .clip(CircleShape)
                                .background(barColor)
                                .border(2.dp, p.solidCardFill, CircleShape)
                                .padding(horizontal = if (isHero) 8.5.dp else 7.dp, vertical = if (isHero) 2.5.dp else 2.dp),
                        ) {
                            Text(
                                text = formattedValue,
                                style = themeId.numberStyle(
                                    size = fontSize,
                                    weight = FontWeight.Bold,
                                    color = if (barColor.luminance() > 0.52f) Color(0xFF0A132A) else Color.White,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        if (showClassLabels && (classMin != null || classAverage != null || classMax != null)) {
            Spacer(modifier = Modifier.height(3.dp))
            ClassLabelsRow(
                classMin = classMin,
                classAverage = classAverage,
                classMax = classMax,
                safeOutOf = safeOutOf,
                isHero = isHero,
                moyColor = p.classStroke,
                mutedColor = p.muted,
            )
        }
    }
}

private data class ClassLabelItem(
    val value: Double,
    val isMoy: Boolean,
    var displayX: Float,
    val estWidth: Float,
)

@Composable
private fun ClassLabelsRow(
    classMin: Double?,
    classAverage: Double?,
    classMax: Double?,
    safeOutOf: Double,
    isHero: Boolean,
    moyColor: Color,
    mutedColor: Color,
) {
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(14.dp),
    ) {
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(80f)
        fun xFor(v: Double): Float = (v / safeOutOf).toFloat().coerceIn(0f, 1f) * widthPx

        val items = mutableListOf<ClassLabelItem>()
        classMin?.let { lo ->
            val txt = NumberFormatters.french(lo, maxDecimals = 1)
            items += ClassLabelItem(lo, false, xFor(lo), with(density) { (txt.length * 6.2f + 4f).dp.toPx() })
        }
        classAverage?.let { cls ->
            val txt = NumberFormatters.french(cls, maxDecimals = 1)
            items += ClassLabelItem(cls, true, xFor(cls), with(density) { (txt.length * 6.5f + 4f).dp.toPx() })
        }
        classMax?.let { hi ->
            val txt = NumberFormatters.french(hi, maxDecimals = 1)
            items += ClassLabelItem(hi, false, xFor(hi), with(density) { (txt.length * 6.2f + 4f).dp.toPx() })
        }
        items.sortBy { it.displayX }
        val spacing = with(density) { 5.dp.toPx() }
        repeat(6) {
            for (i in 0 until (items.size - 1)) {
                val minDist = (items[i].estWidth + items[i + 1].estWidth) * 0.5f + spacing
                val dist = items[i + 1].displayX - items[i].displayX
                if (dist < minDist) {
                    val overlap = minDist - dist
                    when {
                        items[i].isMoy -> {
                            items[i].displayX -= overlap * 0.25f
                            items[i + 1].displayX += overlap * 0.75f
                        }
                        items[i + 1].isMoy -> {
                            items[i].displayX -= overlap * 0.75f
                            items[i + 1].displayX += overlap * 0.25f
                        }
                        else -> {
                            items[i].displayX -= overlap * 0.5f
                            items[i + 1].displayX += overlap * 0.5f
                        }
                    }
                }
            }
            for (item in items) {
                val half = item.estWidth * 0.5f
                item.displayX = item.displayX.coerceIn(half, (widthPx - half).coerceAtLeast(half))
            }
        }

        items.forEach { item ->
            Text(
                text = NumberFormatters.french(item.value, maxDecimals = 1),
                fontSize = if (isHero) 10.5.sp else 10.sp,
                fontWeight = if (item.isMoy) FontWeight.Bold else FontWeight.SemiBold,
                color = if (item.isMoy) moyColor else mutedColor,
                maxLines = 1,
                modifier = Modifier.offset {
                    IntOffset((item.displayX - item.estWidth * 0.5f).roundToInt(), 0)
                },
            )
        }
    }
}

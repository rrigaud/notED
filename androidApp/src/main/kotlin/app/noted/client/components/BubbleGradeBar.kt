package app.noted.client.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noted.client.theme.NotEdThemeId
import app.noted.client.theme.NumberFormatters
import app.noted.client.theme.buildHandDrawnLoopPath
import app.noted.client.theme.highlighterActiveForeground
import app.noted.client.theme.highlighterPillBackground
import kotlin.math.abs
import kotlin.math.roundToInt

enum class BubbleBarSize { COMPACT, NORMAL, HERO }

/**
 * Portage fidèle de `BubbleGradeBar.swift` (Proposition B validée sur iOS) :
 * - Barre alignée pile entre le centre de 0 et le centre de `outOf`
 * - Disques `min`, `moy` et `max` anti-chevauchement
 * - Bulle de note centrée exactement au-dessus de sa valeur
 */
@Composable
fun BubbleGradeBar(
    value: Double,
    outOf: Double,
    classAverage: Double?,
    classMin: Double?,
    classMax: Double?,
    size: BubbleBarSize,
    isAverage: Boolean,
    themeId: NotEdThemeId,
    accentOverride: Color? = null,
    modifier: Modifier = Modifier,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val density = LocalDensity.current
    val safeOutOf = if (outOf > 0.0) outOf else 20.0
    val barAccent = accentOverride ?: p.accent
    val formattedValue = if (isAverage || size == BubbleBarSize.HERO) {
        NumberFormatters.french2(value)
    } else {
        NumberFormatters.french(value, maxDecimals = 2)
    }

    val barHeight = when (size) {
        BubbleBarSize.COMPACT -> 8.dp
        BubbleBarSize.NORMAL -> 10.dp
        BubbleBarSize.HERO -> 13.dp
    }
    val discSize = when (size) {
        BubbleBarSize.COMPACT -> 22.dp
        BubbleBarSize.NORMAL -> 24.dp
        BubbleBarSize.HERO -> 29.dp
    }
    val moyDiscSize = when (size) {
        BubbleBarSize.COMPACT -> 26.dp
        BubbleBarSize.NORMAL -> 28.dp
        BubbleBarSize.HERO -> 34.dp
    }
    val trackPad = when (size) {
        BubbleBarSize.COMPACT -> 18.dp
        BubbleBarSize.NORMAL -> 20.dp
        BubbleBarSize.HERO -> 26.dp
    }
    val discFontSize = when (size) {
        BubbleBarSize.COMPACT -> 8.5.sp
        BubbleBarSize.NORMAL -> 9.5.sp
        BubbleBarSize.HERO -> 11.sp
    }
    val valueFontSize = when (size) {
        BubbleBarSize.COMPACT -> 12.sp
        BubbleBarSize.NORMAL -> 13.sp
        BubbleBarSize.HERO -> 19.sp
    }
    val topPadding = when (size) {
        BubbleBarSize.COMPACT -> 31.dp
        BubbleBarSize.NORMAL -> 34.dp
        BubbleBarSize.HERO -> 46.dp
    }
    val moyDiscBg = when {
        p.isDark -> Color.White.copy(alpha = 0.94f)
        themeId == NotEdThemeId.PAPER -> Color(0xFF1E3A8A)
        else -> p.classStroke
    }
    val moyDiscFg = if (p.isDark) Color(0xFF111827) else Color.White

    var bubbleW by remember { mutableFloatStateOf(with(density) { 46.dp.toPx() }) }
    var bubbleH by remember { mutableFloatStateOf(with(density) { 26.dp.toPx() }) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(topPadding + moyDiscSize + 2.dp),
    ) {
        val totalW = with(density) { maxWidth.toPx() }
        val trackPadPx = with(density) { trackPad.toPx() }
        val usableW = (totalW - trackPadPx * 2).coerceAtLeast(with(density) { 40.dp.toPx() })
        val barHPx = with(density) { barHeight.toPx() }
        val rowCenterYPx = with(density) { (topPadding + moyDiscSize / 2).toPx() }
        fun xFor(v: Double): Float = trackPadPx + usableW * (v / safeOutOf).toFloat().coerceIn(0f, 1f)

        val bubbleX = xFor(value)
        val fillW = (bubbleX - trackPadPx).coerceAtLeast(0f)
        val discs = resolveDiscLayouts(
            minValue = classMin,
            moyValue = classAverage,
            maxValue = classMax,
            xFor = ::xFor,
            boundsWidth = totalW,
            discSizePx = with(density) { discSize.toPx() },
            moyDiscSizePx = with(density) { moyDiscSize.toPx() },
            spacingPx = with(density) { 1.5.dp.toPx() },
        )

        // Bulle + triangle pointeur
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (bubbleX - bubbleW / 2f).roundToInt(),
                        y = (with(density) { (if (size == BubbleBarSize.HERO) 21.dp else 15.dp).toPx() } - bubbleH / 2f).roundToInt(),
                    )
                }
                .onSizeChanged {
                    if (it.width > 0) bubbleW = it.width.toFloat()
                    if (it.height > 0) bubbleH = it.height.toFloat()
                },
        ) {
            Box(
                modifier = Modifier
                    .then(
                        when {
                            p.isHighlighter -> Modifier.highlighterPillBackground(
                                color = barAccent,
                                isActive = true,
                                isDark = p.isDark,
                                rotationDeg = -1.6f,
                                underlineThickness = if (size == BubbleBarSize.HERO) 2.5.dp else 2.dp,
                                paperBacking = p.solidCardFill,
                            )
                            p.isHandDrawn -> Modifier
                                .rotate(-2f)
                                .drawBehind {
                                    val pad = 2.dp.toPx()
                                    val path = buildHandDrawnLoopPath(this.size.width + pad * 2, this.size.height + pad * 2)
                                    path.translate(Offset(-pad, -pad))
                                    drawPath(
                                        path = path,
                                        color = barAccent,
                                        style = Stroke(
                                            width = (if (size == BubbleBarSize.HERO) 2.4.dp else 2.dp).toPx(),
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round,
                                        ),
                                    )
                                }
                            else -> Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(p.solidCardFill)
                                .border(1.8.dp, barAccent, RoundedCornerShape(8.dp))
                        },
                    )
                    .padding(
                        horizontal = if (size == BubbleBarSize.HERO) 12.dp else if (p.isHandDrawn) 8.dp else 7.dp,
                        vertical = if (size == BubbleBarSize.HERO) 4.dp else 2.dp,
                    ),
            ) {
                Text(
                    text = formattedValue,
                    style = themeId.numberStyle(
                        size = valueFontSize,
                        weight = FontWeight.Bold,
                        color = if (p.isHighlighter) barAccent.highlighterActiveForeground else p.text,
                    ),
                    maxLines = 1,
                )
            }
            Canvas(modifier = Modifier.size(width = 8.dp, height = 5.dp)) {
                val path = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(this@Canvas.size.width, 0f)
                    lineTo(this@Canvas.size.width / 2f, this@Canvas.size.height)
                    close()
                }
                drawPath(path, barAccent)
            }
        }

        // Track de fond 0 -> outOf
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = trackPadPx.roundToInt(),
                        y = (rowCenterYPx - barHPx / 2f).roundToInt(),
                    )
                }
                .width(with(density) { usableW.toDp() })
                .height(barHeight)
                .clip(CircleShape)
                .background(p.barTrack),
        )

        // Remplissage élève
        if (fillW > 0f) {
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = trackPadPx.roundToInt(),
                            y = (rowCenterYPx - barHPx / 2f).roundToInt(),
                        )
                    }
                    .width(with(density) { fillW.coerceAtLeast(barHPx).toDp() })
                    .height(barHeight)
                    .clip(CircleShape)
                    .background(barAccent),
            )
        }

        // Repères si disque décalé
        discs.forEach { disc ->
            if (abs(disc.displayX - disc.trueX) > with(density) { 4.dp.toPx() }) {
                val markW = 1.5.dp
                val markH = barHeight + 4.dp
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (disc.trueX - with(density) { markW.toPx() } / 2f).roundToInt(),
                                y = (rowCenterYPx - with(density) { markH.toPx() } / 2f).roundToInt(),
                            )
                        }
                        .width(markW)
                        .height(markH)
                        .clip(RoundedCornerShape(0.75.dp))
                        .background(p.classStroke.copy(alpha = if (disc.isMoy) 0.65f else 0.40f)),
                )
            }
        }

        // Disques min / max / moy
        discs.forEach { disc ->
            val dDp: Dp = with(density) { disc.sizePx.toDp() }
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (disc.displayX - disc.sizePx / 2f).roundToInt(),
                            y = (rowCenterYPx - disc.sizePx / 2f).roundToInt(),
                        )
                    }
                    .size(dDp)
                    .clip(CircleShape)
                    .background(if (disc.isMoy) moyDiscBg else p.solidCardFill)
                    .then(
                        if (disc.isMoy) Modifier
                        else Modifier.border(1.8.dp, p.classStroke.copy(alpha = 0.45f), CircleShape),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = NumberFormatters.french(disc.value, maxDecimals = 1),
                    fontSize = discFontSize,
                    fontWeight = if (disc.isMoy) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (disc.isMoy) moyDiscFg else p.text,
                    maxLines = 1,
                )
            }
        }
    }
}

private data class DiscLayout(
    val order: Int,
    val isMoy: Boolean,
    val value: Double,
    val trueX: Float,
    var displayX: Float,
    val sizePx: Float,
)

private fun resolveDiscLayouts(
    minValue: Double?,
    moyValue: Double?,
    maxValue: Double?,
    xFor: (Double) -> Float,
    boundsWidth: Float,
    discSizePx: Float,
    moyDiscSizePx: Float,
    spacingPx: Float,
): List<DiscLayout> {
    val items = mutableListOf<DiscLayout>()
    minValue?.let { items += DiscLayout(0, false, it, xFor(it), xFor(it), discSizePx) }
    moyValue?.let { items += DiscLayout(1, true, it, xFor(it), xFor(it), moyDiscSizePx) }
    maxValue?.let { items += DiscLayout(2, false, it, xFor(it), xFor(it), discSizePx) }
    if (items.size < 2) return items

    items.sortWith(compareBy<DiscLayout> { it.trueX }.thenBy { it.order })

    repeat(8) {
        for (i in 0 until items.lastIndex) {
            val minDist = (items[i].sizePx + items[i + 1].sizePx) * 0.5f + spacingPx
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
            val half = item.sizePx * 0.5f
            item.displayX = item.displayX.coerceIn(half, (boundsWidth - half).coerceAtLeast(half))
        }
    }

    for (i in 1..items.lastIndex) {
        val minDist = (items[i - 1].sizePx + items[i].sizePx) * 0.5f + spacingPx
        if (items[i].displayX - items[i - 1].displayX < minDist) {
            items[i].displayX = items[i - 1].displayX + minDist
        }
    }
    val lastHalf = items.last().sizePx * 0.5f
    if (items.last().displayX > boundsWidth - lastHalf) {
        items.last().displayX = boundsWidth - lastHalf
        for (i in items.lastIndex - 1 downTo 0) {
            val minDist = (items[i].sizePx + items[i + 1].sizePx) * 0.5f + spacingPx
            if (items[i + 1].displayX - items[i].displayX < minDist) {
                items[i].displayX = (items[i + 1].displayX - minDist).coerceAtLeast(items[i].sizePx * 0.5f)
            }
        }
    }

    return items.sortedWith(compareBy<DiscLayout> { if (it.isMoy) 1 else 0 }.thenBy { it.displayX })
}

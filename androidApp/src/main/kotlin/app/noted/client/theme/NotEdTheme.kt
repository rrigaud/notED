package app.noted.client.theme

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noted.client.R
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

val KalamFontFamily = FontFamily(
    Font(R.font.kalam_regular, FontWeight.Normal),
    Font(R.font.kalam_regular, FontWeight.Light),
    Font(R.font.kalam_bold, FontWeight.SemiBold),
    Font(R.font.kalam_bold, FontWeight.Bold),
)

val MaliFontFamily = FontFamily(
    Font(R.font.mali_regular, FontWeight.Normal),
    Font(R.font.mali_regular, FontWeight.Light),
    Font(R.font.mali_bold, FontWeight.SemiBold),
    Font(R.font.mali_bold, FontWeight.Bold),
)

/**
 * Les 8 thèmes finaux de **notED** sur Android.
 */
enum class NotEdThemeId(val rawValue: String, val displayName: String) {
    PAPER("paper", "notED"),
    HIGHLIGHTER_GREEN("highlighterGreen", "Surligneur"),
    NEON_BLUE("neonBlue", "Néon Bleu"),
    NEON("neon", "Néon Rose"),
    LIGHT("light", "iOS (Clair)"),
    DARK("dark", "iOS (Sombre)"),
    SHADOW("shadow", "Shadow"),
    ANDROID_NATIVE("androidNative", "Natif (Android)");

    /** Retourne `null` pour `Natif (Android)` afin de suivre le thème système. */
    val forcedDark: Boolean?
        get() = when (this) {
            ANDROID_NATIVE -> null
            LIGHT, PAPER, HIGHLIGHTER_GREEN -> false
            DARK, SHADOW, NEON, NEON_BLUE -> true
        }

    fun isDark(systemDark: Boolean): Boolean = forcedDark ?: systemDark

    val isPro: Boolean
        get() = when (this) {
            PAPER, LIGHT, DARK, ANDROID_NATIVE -> false
            SHADOW, HIGHLIGHTER_GREEN, NEON_BLUE, NEON -> true
        }

    val selectionHighlightColor: Color
        get() = when (this) {
            NEON -> Color(0xFF22D3EE)
            NEON_BLUE -> Color(0xFFFABF24)
            DARK, SHADOW -> Color(0xFF38BDF8)
            else -> Color(0xFF2563EB)
        }

    val swatchColors: List<Color>
        get() = when (this) {
            PAPER -> listOf(Color(0xFFFFFEF7), Color(0xFF93C5FD), Color(0xFFDC2626))
            HIGHLIGHTER_GREEN -> listOf(Color.White, Color(0xFF86EFAC), Color(0xFF22C55E))
            NEON_BLUE -> listOf(Color(0xFF050A1F), Color(0xFF22D3EE))
            NEON -> listOf(Color(0xFF0A0514), Color(0xFFFF2E93))
            LIGHT -> listOf(Color.White, Color(0xFFF1F1F5))
            DARK -> listOf(Color(0xFF1C1C1F), Color(0xFF2E2E33))
            SHADOW -> listOf(Color(0xFF09090B), Color(0xFF1E293B), Color(0x99F87171))
            ANDROID_NATIVE -> listOf(Color(0xFFD0BCFF), Color(0xFF6750A4), Color(0xFF381E72))
        }

    fun palette(systemDark: Boolean): ThemePalette {
        val dark = isDark(systemDark)
        return when (this) {
            ANDROID_NATIVE -> ThemePalette(
                accent = if (dark) Color(0xFFD0BCFF) else Color(0xFF6750A4),
                onAccent = if (dark) Color(0xFF381E72) else Color.White,
                accentSoft = if (dark) Color(0xFF4F378B) else Color(0xFFEADDFF),
                classStroke = if (dark) Color(0xFFE6E1E5) else Color(0xFF1C1B1F),
                text = if (dark) Color(0xFFE6E1E5) else Color(0xFF1C1B1F),
                muted = if (dark) Color(0xFFCAC4D0) else Color(0xFF49454F),
                cardFill = if (dark) Color(0xFF211F26) else Color(0xFFF3EDF7),
                cardBorder = if (dark) Color(0xFF49454F) else Color(0xFFCAC4D0),
                solidCardFill = if (dark) Color(0xFF211F26) else Color(0xFFF3EDF7),
                barTrack = if (dark) Color(0xFF36343B) else Color(0xFFE7E0EC),
                cornerRadius = 16.dp,
                isHandDrawn = false,
                isNeon = false,
                isHighlighter = false,
                isDark = dark,
            )
            LIGHT, DARK -> ThemePalette(
                accent = Color(0xFFDC2626),
                onAccent = Color.White,
                accentSoft = Color(0x21DC2626),
                classStroke = if (dark) Color(0xFFF3F4F6) else Color(0xFF111827),
                text = if (dark) Color(0xFFF8FAFC) else Color(0xFF111827),
                muted = if (dark) Color(0xFF9CA3AF) else Color(0xFF6B7280),
                cardFill = if (dark) Color(0xEB1C1C1E) else Color(0xEBFFFFFF),
                cardBorder = if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f),
                solidCardFill = if (dark) Color(0xFF1C1C1E) else Color.White,
                barTrack = if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f),
                cornerRadius = 20.dp,
                isHandDrawn = false,
                isNeon = false,
                isHighlighter = false,
                isDark = dark,
            )
            SHADOW -> ThemePalette(
                accent = Color(0xFFF87171),
                onAccent = Color(0xFF0F0F14),
                accentSoft = Color(0x2EF87171),
                classStroke = Color(0xFFE6E6E6),
                text = Color(0xFFF7F7F7),
                muted = Color(0xFF94A3B8),
                cardFill = Color(0xC21E293B),
                cardBorder = Color.White.copy(alpha = 0.10f),
                solidCardFill = Color(0xFF1E293B),
                barTrack = Color.White.copy(alpha = 0.12f),
                cornerRadius = 20.dp,
                isHandDrawn = false,
                isNeon = false,
                isHighlighter = false,
                isDark = true,
            )
            PAPER -> ThemePalette(
                accent = Color(0xFFC81A1A),
                onAccent = Color.White,
                accentSoft = Color(0x1FC81A1A),
                classStroke = Color(0xFF1E3A8A),
                text = Color(0xFF1E293B),
                muted = Color(0xFF475569),
                cardFill = Color(0xF2FFFDF0),
                cardBorder = Color(0x471E3A8A),
                solidCardFill = Color(0xFFFFFDF0),
                barTrack = Color(0x241E3A8A),
                cornerRadius = 12.dp,
                isHandDrawn = true,
                isNeon = false,
                isHighlighter = false,
                isDark = false,
            )
            NEON -> ThemePalette(
                accent = Color(0xFFFF2E93),
                onAccent = Color.White,
                accentSoft = Color(0x38FF2E93),
                classStroke = Color(0xFF22D3EE),
                text = Color(0xFFF0FDFA),
                muted = Color(0xFFFBBFE0),
                cardFill = Color(0xEB0F0F22),
                cardBorder = Color(0x73FF2E93),
                solidCardFill = Color(0xFF0F0F22),
                barTrack = Color(0x2EFF2E93),
                cornerRadius = 16.dp,
                isHandDrawn = false,
                isNeon = true,
                isHighlighter = false,
                isDark = true,
            )
            NEON_BLUE -> ThemePalette(
                accent = Color(0xFF22D3EE),
                onAccent = Color(0xFF050D1A),
                accentSoft = Color(0x3322D3EE),
                classStroke = Color(0xFF818CF8),
                text = Color(0xFFF0FDFF),
                muted = Color(0xFFA5F3FC),
                cardFill = Color(0xEB0A132A),
                cardBorder = Color(0x7A22D3EE),
                solidCardFill = Color(0xFF0A132A),
                barTrack = Color(0x2E22D3EE),
                cornerRadius = 16.dp,
                isHandDrawn = false,
                isNeon = true,
                isHighlighter = false,
                isDark = true,
            )
            HIGHLIGHTER_GREEN -> ThemePalette(
                accent = Color(0xFF22C55E),
                onAccent = Color(0xFF052E16),
                accentSoft = Color(0x6B4ADE80),
                classStroke = Color(0xFF14532D),
                text = Color(0xFF14261B),
                muted = Color(0xFF385744),
                cardFill = Color(0xFFFFFEFC),
                cardBorder = Color(0x24142819),
                solidCardFill = Color(0xFFFFFEFC),
                barTrack = Color(0x1A142819),
                cornerRadius = 14.dp,
                isHandDrawn = false,
                isNeon = false,
                isHighlighter = true,
                isDark = false,
            )
        }
    }

    val fontFamily: FontFamily
        get() = when (this) {
            PAPER -> KalamFontFamily
            HIGHLIGHTER_GREEN -> MaliFontFamily
            NEON, NEON_BLUE -> FontFamily.Monospace
            else -> FontFamily.Default
        }

    fun uiStyle(size: TextUnit, weight: FontWeight = FontWeight.Normal, color: Color = Color.Unspecified): TextStyle =
        TextStyle(
            fontFamily = when (this) {
                PAPER -> KalamFontFamily
                HIGHLIGHTER_GREEN -> MaliFontFamily
                else -> FontFamily.Default
            },
            fontSize = size,
            fontWeight = weight,
            color = color,
        )

    fun numberStyle(size: TextUnit, weight: FontWeight = FontWeight.Bold, color: Color = Color.Unspecified): TextStyle =
        TextStyle(
            fontFamily = when (this) {
                PAPER -> KalamFontFamily
                HIGHLIGHTER_GREEN -> MaliFontFamily
                NEON, NEON_BLUE -> FontFamily.Monospace
                else -> FontFamily.Default
            },
            fontSize = if (this == PAPER) (size.value * 1.06f).sp else size,
            fontWeight = weight,
            color = color,
        )

    companion object {
        fun fromRaw(raw: String?): NotEdThemeId =
            entries.firstOrNull { it.rawValue == raw } ?: PAPER
    }
}

data class ThemePalette(
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val classStroke: Color,
    val text: Color,
    val muted: Color,
    val cardFill: Color,
    val cardBorder: Color,
    val solidCardFill: Color,
    val barTrack: Color,
    val cornerRadius: Dp,
    val isHandDrawn: Boolean,
    val isNeon: Boolean,
    val isHighlighter: Boolean,
    val isDark: Boolean,
)

val HighlighterEvalYellow = Color(0xFFFEF08A)
val HighlighterEvalInk = Color(0xFF991B1B)

/** Assombrit une couleur tout en gardant sa teinte pour le soulignement feutre (variante C). */
fun Color.highlighterDarkened(factor: Float = 0.56f): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(this.toArgb(), hsv)
    hsv[1] = (hsv[1] * 1.12f).coerceIn(0f, 1f)
    hsv[2] = (hsv[2] * factor).coerceIn(0.18f, 1f)
    return Color(android.graphics.Color.HSVToColor((this.alpha * 255).toInt(), hsv))
}

/** Couleur de texte à fort contraste sur un coup de surligneur actif. */
val Color.highlighterActiveForeground: Color
    get() = if (this.luminance() > 0.36f) highlighterDarkened(0.30f) else Color.White

/** Couleur de texte lisible sur un voile pastel inactif sur papier clair. */
val Color.highlighterPastelForeground: Color
    get() = highlighterDarkened(0.62f)

/** Construit le chemin `HandDrawnLoop` identique à SwiftUI (variante C2). */
fun buildHandDrawnLoopPath(w: Float, h: Float): Path = Path().apply {
    moveTo(w * 0.78f, h * 0.25f)
    cubicTo(w * 0.46f, -h * 0.06f, w * 0.05f, h * 0.14f, w * 0.05f, h * 0.54f)
    cubicTo(w * 0.05f, h * 0.90f, w * 0.44f, h * 1.02f, w * 0.79f, h * 0.79f)
    cubicTo(w * 0.96f, h * 0.68f, w * 0.98f, h * 0.30f, w * 0.81f, h * 0.11f)
}

/** Construit le coup de surligneur biseauté identique à SwiftUI (`HighlighterStroke`). */
fun buildHighlighterStrokePath(w: Float, h: Float): Path = Path().apply {
    moveTo(w * 0.035f, h * 0.08f)
    quadraticTo(w * 0.52f, 0f, w * 0.99f, h * 0.03f)
    lineTo(w * 0.96f, h * 0.94f)
    quadraticTo(w * 0.48f, h, w * 0.005f, h * 0.97f)
    close()
}

@Composable
fun NotEdTheme(
    themeId: NotEdThemeId,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val p = themeId.palette(systemDark)
    val colors = when {
        themeId == NotEdThemeId.ANDROID_NATIVE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        p.isDark -> darkColorScheme(
            primary = p.accent,
            onPrimary = p.onAccent,
            primaryContainer = p.accentSoft,
            onPrimaryContainer = p.accent,
            background = Color.Transparent,
            onBackground = p.text,
            surface = p.solidCardFill,
            onSurface = p.text,
            surfaceVariant = p.barTrack,
            onSurfaceVariant = p.muted,
            surfaceContainerLowest = p.solidCardFill,
            surfaceContainerLow = p.solidCardFill,
            surfaceContainer = p.solidCardFill,
            surfaceContainerHigh = p.solidCardFill,
            surfaceContainerHighest = p.barTrack,
            outline = p.cardBorder,
            outlineVariant = p.cardBorder,
        )
        else -> lightColorScheme(
            primary = p.accent,
            onPrimary = p.onAccent,
            primaryContainer = p.accentSoft,
            onPrimaryContainer = p.accent,
            background = Color.Transparent,
            onBackground = p.text,
            surface = p.solidCardFill,
            onSurface = p.text,
            surfaceVariant = p.barTrack,
            onSurfaceVariant = p.muted,
            surfaceContainerLowest = p.solidCardFill,
            surfaceContainerLow = p.solidCardFill,
            surfaceContainer = p.solidCardFill,
            surfaceContainerHigh = p.solidCardFill,
            surfaceContainerHighest = p.barTrack,
            outline = p.cardBorder,
            outlineVariant = p.cardBorder,
        )
    }

    val baseFamily = when (themeId) {
        NotEdThemeId.PAPER -> KalamFontFamily
        NotEdThemeId.HIGHLIGHTER_GREEN -> MaliFontFamily
        else -> FontFamily.Default
    }

    MaterialTheme(
        colorScheme = colors,
        typography = Typography(
            bodyLarge = TextStyle(fontFamily = baseFamily, fontSize = 15.sp, color = p.text),
            bodyMedium = TextStyle(fontFamily = baseFamily, fontSize = 14.sp, color = p.text),
            bodySmall = TextStyle(fontFamily = baseFamily, fontSize = 12.sp, color = p.muted),
            titleLarge = TextStyle(fontFamily = baseFamily, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = p.text),
            titleMedium = TextStyle(fontFamily = baseFamily, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = p.text),
            labelLarge = TextStyle(fontFamily = baseFamily, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            labelMedium = TextStyle(fontFamily = baseFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
        ),
        content = content,
    )
}

/** Fond plein écran fidèle à chacun des 8 thèmes iOS (quadrillage cahier, lignes vertes, néon, shadow…). */
@Composable
fun ThemeBackground(themeId: NotEdThemeId, modifier: Modifier = Modifier) {
    val systemDark = isSystemInDarkTheme()
    val isDark = themeId.isDark(systemDark)

    Box(modifier = modifier.fillMaxSize()) {
        when (themeId) {
            NotEdThemeId.ANDROID_NATIVE -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                )
            }
            NotEdThemeId.LIGHT, NotEdThemeId.DARK -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (isDark) Color(0xFF000000) else Color(0xFFF2F2F7)),
                )
            }
            NotEdThemeId.SHADOW -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF09090B), Color(0xFF111827)),
                            ),
                        ),
                )
            }
            NotEdThemeId.PAPER -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(Color(0xFFFFFEF7))
                    val step = 22.dp.toPx()
                    val gridColor = Color(0x240055FF)
                    var y = 0f
                    while (y < size.height) {
                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 0.8.dp.toPx())
                        y += step
                    }
                    var x = 0f
                    while (x < size.width) {
                        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 0.8.dp.toPx())
                        x += step
                    }
                    val marginX = 34.dp.toPx()
                    drawLine(
                        color = Color(0x59FF0000),
                        start = Offset(marginX, 0f),
                        end = Offset(marginX, size.height),
                        strokeWidth = 1.4.dp.toPx(),
                    )
                }
            }
            NotEdThemeId.NEON -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(Color(0xFF08040F))
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x47FF2E93), Color.Transparent),
                            center = Offset(0f, 0f),
                            radius = 360.dp.toPx(),
                        ),
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x2EBF26E6), Color.Transparent),
                            center = Offset(size.width, size.height),
                            radius = 360.dp.toPx(),
                        ),
                    )
                }
            }
            NotEdThemeId.NEON_BLUE -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(Color(0xFF040918))
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x4722D3EE), Color.Transparent),
                            center = Offset(0f, 0f),
                            radius = 360.dp.toPx(),
                        ),
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x3D3B82F6), Color.Transparent),
                            center = Offset(size.width, size.height),
                            radius = 360.dp.toPx(),
                        ),
                    )
                }
            }
            NotEdThemeId.HIGHLIGHTER_GREEN -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(Color(0xFFFEFEFA))
                    val step = 22.dp.toPx()
                    val lineColor = Color(0x14166534)
                    var y = step
                    while (y < size.height) {
                        drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                        y += step
                    }
                }
            }
        }
    }
}

/** Carte notED avec bordure et ombre portées sur la forme de fond uniquement. */
@Composable
fun NotEdCard(
    themeId: NotEdThemeId,
    modifier: Modifier = Modifier,
    isNonCounted: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val shape = RoundedCornerShape(p.cornerRadius)

    Box(
        modifier = modifier
            .then(
                if (isNonCounted) Modifier
                else Modifier.shadow(
                    elevation = if (p.isNeon) 6.dp else 2.dp,
                    shape = shape,
                    ambientColor = if (p.isNeon) p.accent.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.08f),
                    spotColor = if (p.isNeon) p.accent.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.08f),
                ),
            )
            .clip(shape)
            .background(p.cardFill)
            .then(
                if (isNonCounted) {
                    Modifier.drawWithContent {
                        drawRect(p.muted.copy(alpha = 0.08f))
                        val spacing = 12.dp.toPx()
                        val total = size.width + size.height
                        var x = -size.height
                        while (x <= total) {
                            drawLine(
                                color = p.muted.copy(alpha = 0.11f),
                                start = Offset(x, size.height),
                                end = Offset(x + size.height, 0f),
                                strokeWidth = 1.2.dp.toPx(),
                            )
                            x += spacing
                        }
                        drawContent()
                        drawRoundRect(
                            color = p.muted.copy(alpha = 0.50f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(p.cornerRadius.toPx()),
                            style = Stroke(
                                width = 1.2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
                            ),
                        )
                    }
                } else {
                    Modifier.border(BorderStroke(1.dp, p.cardBorder), shape)
                },
            ),
        content = content,
    )
}

/** Fond coup de surligneur biseauté — Variante C identique à iOS. */
fun Modifier.highlighterPillBackground(
    color: Color,
    isActive: Boolean = false,
    isDark: Boolean = false,
    rotationDeg: Float = -1f,
    underlineThickness: Dp = 2.6.dp,
    paperBacking: Color? = null,
): Modifier = this
    .rotate(rotationDeg)
    .drawBehind {
        if (paperBacking != null) {
            val padX = 2.5.dp.toPx()
            val padY = 2.dp.toPx()
            val path = buildHighlighterStrokePath(size.width + padX * 2, size.height + padY * 2)
            path.translate(Offset(-padX, -padY))
            drawPath(path, paperBacking)
        }
        val fillAlpha = if (isActive) (if (isDark) 0.92f else 0.88f) else (if (isDark) 0.28f else 0.22f)
        drawPath(buildHighlighterStrokePath(size.width, size.height), color.copy(alpha = fillAlpha))
        if (isActive) {
            val h = underlineThickness.toPx()
            val inset = 1.5.dp.toPx()
            drawRoundRect(
                color = color.highlighterDarkened(0.54f),
                topLeft = Offset(inset, size.height - h + 0.8.dp.toPx()),
                size = Size((size.width - inset * 2).coerceAtLeast(1f), h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2f),
            )
        }
    }

/** Pastille adaptable : coup de Stabilo biseauté sur `Surligneur`, capsule sinon. */
@Composable
fun NotEdPillSurface(
    themeId: NotEdThemeId,
    color: Color,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    strokeColor: Color? = null,
    strokeWidth: Dp = 1.dp,
    paperBacking: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    if (p.isHighlighter) {
        Box(
            modifier = modifier.highlighterPillBackground(
                color = color,
                isActive = isActive,
                isDark = p.isDark,
                paperBacking = paperBacking,
            ),
            contentAlignment = Alignment.Center,
            content = content,
        )
    } else {
        Box(
            modifier = modifier
                .clip(CircleShape)
                .background(color)
                .then(
                    if (strokeColor != null) Modifier.border(BorderStroke(strokeWidth, strokeColor), CircleShape)
                    else Modifier,
                ),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}

/** Logo `notED` fidèle aux 8 thèmes (rond rouge sur `notED`, trait vert sur `Surligneur`, lueur néon…). */
@Composable
fun NotEdLogo(
    themeId: NotEdThemeId,
    size: TextUnit,
    modifier: Modifier = Modifier,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val horizontalPad = when {
        p.isHighlighter -> (size.value * 0.14f).dp
        p.isHandDrawn -> (size.value * 0.10f).dp
        else -> 0.dp
    }
    val verticalPad = when {
        p.isHighlighter -> (size.value * 0.02f).dp
        p.isHandDrawn -> (size.value * 0.04f).dp
        else -> 0.dp
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (p.isHighlighter) 2.dp else 0.dp),
    ) {
        Text(
            text = "not",
            style = themeId.uiStyle(size = size, weight = FontWeight.Light, color = p.text.copy(alpha = 0.80f)),
        )
        Box(
            modifier = Modifier
                .then(
                    if (p.isHighlighter) {
                        Modifier.highlighterPillBackground(
                            color = p.accentSoft,
                            isActive = false,
                            isDark = p.isDark,
                            rotationDeg = -1.8f,
                        )
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = horizontalPad, vertical = verticalPad)
                .then(
                    if (themeId == NotEdThemeId.PAPER) {
                        Modifier
                            .rotate(-2f)
                            .drawWithContent {
                                drawContent()
                                val padX = (size.value * 0.10f).dp.toPx()
                                val padY = (size.value * 0.12f).dp.toPx()
                                val path = buildHandDrawnLoopPath(this.size.width + padX * 2, this.size.height + padY * 2)
                                path.translate(Offset(-padX, -padY))
                                drawPath(
                                    path = path,
                                    color = p.accent,
                                    style = Stroke(
                                        width = maxOf(1.5f, size.value * 0.055f).dp.toPx(),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round,
                                    ),
                                )
                            }
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "ED",
                style = themeId.numberStyle(
                    size = size,
                    weight = FontWeight.Bold,
                    color = if (p.isHighlighter) p.text else p.accent,
                ).let {
                    if (p.isNeon) {
                        it.copy(
                            shadow = androidx.compose.ui.graphics.Shadow(
                                color = p.accent.copy(alpha = 0.65f),
                                blurRadius = size.value * 0.6f,
                            ),
                        )
                    } else {
                        it
                    }
                },
            )
        }
    }
}

@Composable
fun NotEdSectionTitle(title: String, themeId: NotEdThemeId, modifier: Modifier = Modifier) {
    val p = themeId.palette(isSystemInDarkTheme())
    Text(
        text = title,
        style = themeId.uiStyle(size = 13.sp, weight = FontWeight.SemiBold, color = p.muted),
        modifier = modifier.padding(horizontal = 4.dp),
    )
}

@Composable
fun NonCountedBadge(themeId: NotEdThemeId) {
    val p = themeId.palette(isSystemInDarkTheme())
    Box(
        modifier = Modifier
            .then(
                if (p.isHighlighter) {
                    Modifier.highlighterPillBackground(color = p.barTrack, isActive = false, rotationDeg = -0.8f)
                } else {
                    Modifier.clip(CircleShape).background(p.barTrack)
                },
            )
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = "Non comptée",
            style = themeId.uiStyle(size = 10.sp, weight = FontWeight.SemiBold, color = p.muted),
        )
    }
}

@Composable
fun PeriodDivider(label: String, themeId: NotEdThemeId, modifier: Modifier = Modifier) {
    val p = themeId.palette(isSystemInDarkTheme())
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DashedLine(color = p.cardBorder, modifier = Modifier.weight(1f))
        Text(
            text = label,
            style = themeId.uiStyle(size = 11.sp, weight = FontWeight.Bold, color = p.muted),
            modifier = Modifier
                .drawBehind {
                    drawRoundRect(
                        color = p.cardBorder,
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2f),
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())),
                        ),
                    )
                }
                .padding(horizontal = 10.dp, vertical = 3.dp),
        )
        DashedLine(color = p.cardBorder, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun DashedLine(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.height(1.dp)) {
        drawLine(
            color = color,
            start = Offset(0f, 0f),
            end = Offset(size.width, 0f),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
        )
    }
}

object NumberFormatters {
    private val frSymbols = DecimalFormatSymbols(Locale.FRANCE)

    private fun makeFormatter(minDecimals: Int, maxDecimals: Int): DecimalFormat =
        DecimalFormat().apply {
            decimalFormatSymbols = frSymbols
            isGroupingUsed = false
            roundingMode = RoundingMode.HALF_UP
            minimumFractionDigits = minDecimals
            maximumFractionDigits = maxDecimals
        }

    fun french(value: Double, maxDecimals: Int = 1): String =
        makeFormatter(0, maxDecimals).format(value)

    fun french2(value: Double): String =
        makeFormatter(2, 2).format(value)

    fun signedGap(value: Double): String {
        val prefix = if (value >= 0.0) "+" else ""
        return "$prefix${french2(value)}"
    }

    fun coef(value: Double): String =
        makeFormatter(0, 2).format(value)

    fun shortDate(isoDate: String): String {
        val parts = isoDate.split("-")
        if (parts.size != 3) return isoDate
        val month = parts[1].toIntOrNull() ?: return isoDate
        val day = parts[2].toIntOrNull() ?: return isoDate
        if (month !in 1..12) return isoDate
        val months = listOf("janv.", "févr.", "mars", "avr.", "mai", "juin", "juil.", "août", "sept.", "oct.", "nov.", "déc.")
        return "$day ${months[month - 1]}"
    }
}

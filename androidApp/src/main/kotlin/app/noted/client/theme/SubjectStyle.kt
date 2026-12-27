package app.noted.client.theme

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChangeHistory
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.Normalizer
import java.util.Locale

enum class SubjectPillDisplayMode(val rawValue: String, val shortLabel: String) {
    ICON("Icône", "Icône"),
    TEXT("Texte", "Texte"),
    ICON_AND_TEXT("Icône + Texte", "Les 2");

    companion object {
        fun fromRaw(raw: String?): SubjectPillDisplayMode =
            entries.firstOrNull { it.rawValue == raw } ?: ICON_AND_TEXT
    }
}

sealed interface SubjectIconChoice {
    data class Symbol(val key: String) : SubjectIconChoice
    data class Emoji(val value: String) : SubjectIconChoice

    val storageValue: String
        get() = when (this) {
            is Symbol -> "sym:$key"
            is Emoji -> "emo:$value"
        }

    companion object {
        fun fromStorage(raw: String): SubjectIconChoice? = when {
            raw.startsWith("sym:") -> {
                val key = raw.removePrefix("sym:")
                if (SubjectIconCatalog.vectorFor(key) != null) Symbol(key) else null
            }
            raw.startsWith("emo:") -> raw.removePrefix("emo:").takeIf { it.isNotEmpty() }?.let(::Emoji)
            else -> null
        }
    }
}

data class SubjectSymbolEntry(
    val key: String,
    val vector: ImageVector,
    val label: String,
)

data class SubjectPaletteColor(
    val id: String,
    val name: String,
    val color: Color,
) {
    fun softFill(isDark: Boolean): Color = color.copy(alpha = if (isDark) 0.30f else 0.14f)
    fun softStroke(isDark: Boolean): Color = color.copy(alpha = if (isDark) 0.62f else 0.38f)
    fun softForeground(isDark: Boolean): Color = if (isDark) Color.White else color
}

object SubjectIconCatalog {
    /** Exact 32 clés logiques partagées avec iOS (`SubjectStyle.swift`). */
    val symbols: List<SubjectSymbolEntry> = listOf(
        SubjectSymbolEntry("generic", Icons.Rounded.Book, "Générique"),
        SubjectSymbolEntry("math", Icons.Rounded.ChangeHistory, "Maths"),
        SubjectSymbolEntry("french", Icons.AutoMirrored.Rounded.MenuBook, "Français"),
        SubjectSymbolEntry("history", Icons.Rounded.Public, "Hist-Géo"),
        SubjectSymbolEntry("emc", Icons.Rounded.Balance, "EMC"),
        SubjectSymbolEntry("languages", Icons.Rounded.Forum, "Langues"),
        SubjectSymbolEntry("svt", Icons.Rounded.Park, "SVT"),
        SubjectSymbolEntry("physics", Icons.Rounded.Science, "Physique"),
        SubjectSymbolEntry("tech", Icons.Rounded.Settings, "Techno"),
        SubjectSymbolEntry("cs", Icons.Rounded.Code, "NSI / Info"),
        SubjectSymbolEntry("sport", Icons.AutoMirrored.Rounded.DirectionsRun, "EPS"),
        SubjectSymbolEntry("art", Icons.Rounded.Palette, "Arts"),
        SubjectSymbolEntry("music", Icons.Rounded.MusicNote, "Musique"),
        SubjectSymbolEntry("latin", Icons.Rounded.AccountBalance, "Latin / LCA"),
        SubjectSymbolEntry("philo", Icons.Rounded.Psychology, "Philo"),
        SubjectSymbolEntry("ses", Icons.AutoMirrored.Rounded.ShowChart, "SES / Éco"),
        SubjectSymbolEntry("law", Icons.Rounded.Gavel, "Droit"),
        SubjectSymbolEntry("cdi", Icons.AutoMirrored.Rounded.LibraryBooks, "CDI"),
        SubjectSymbolEntry("eloquence", Icons.Rounded.TheaterComedy, "Éloquence"),
        SubjectSymbolEntry("mic", Icons.Rounded.Mic, "Oral"),
        SubjectSymbolEntry("ulis", Icons.Rounded.FavoriteBorder, "ULIS / AP"),
        SubjectSymbolEntry("orientation", Icons.Rounded.Explore, "Orientation"),
        SubjectSymbolEntry("schoollife", Icons.Rounded.Checklist, "Vie scolaire"),
        SubjectSymbolEntry("business", Icons.Rounded.Work, "Gestion"),
        SubjectSymbolEntry("engineering", Icons.Rounded.Memory, "Ingénierie"),
        SubjectSymbolEntry("workshop", Icons.Rounded.Build, "Atelier"),
        SubjectSymbolEntry("cooking", Icons.Rounded.Restaurant, "Cuisine"),
        SubjectSymbolEntry("health", Icons.Rounded.MedicalServices, "Santé"),
        SubjectSymbolEntry("cinema", Icons.Rounded.Movie, "Cinéma"),
        SubjectSymbolEntry("photo", Icons.Rounded.CameraAlt, "Photo"),
        SubjectSymbolEntry("eco", Icons.Rounded.WaterDrop, "Écologie"),
        SubjectSymbolEntry("star", Icons.Rounded.Star, "Option"),
    )

    val emojis: List<String> = listOf(
        "📘", "📐", "📖", "🌍", "⚖️", "💬", "🌿", "🧪",
        "⚙️", "💻", "🏃", "🎨", "🎵", "🏛️", "🧠", "📈",
        "🔨", "📚", "🎭", "🎤", "🤝", "🧭", "✅", "💼",
        "🤖", "🛠️", "🍳", "🩺", "🎬", "📷", "💧", "⭐",
    )

    private val vectorByKey = symbols.associate { it.key to it.vector }

    fun vectorFor(key: String): ImageVector? = vectorByKey[key]

    /** 20 couleurs calibrées strictement identiques à `SubjectStyle.swift`. */
    val palette: List<SubjectPaletteColor> = listOf(
        SubjectPaletteColor("carmin", "Carmin", Color(0xFFDC2626)),
        SubjectPaletteColor("framboise", "Framboise", Color(0xFFDB2777)),
        SubjectPaletteColor("prune", "Prune", Color(0xFFA21CAF)),
        SubjectPaletteColor("violet", "Violet", Color(0xFF7C3AED)),
        SubjectPaletteColor("indigo", "Indigo", Color(0xFF4F46E5)),
        SubjectPaletteColor("roi", "Roi", Color(0xFF2563EB)),
        SubjectPaletteColor("azur", "Azur", Color(0xFF0284C7)),
        SubjectPaletteColor("lagon", "Lagon", Color(0xFF0891B2)),
        SubjectPaletteColor("turquoise", "Turquoise", Color(0xFF0D9488)),
        SubjectPaletteColor("emeraude", "Émeraude", Color(0xFF059669)),
        SubjectPaletteColor("prairie", "Prairie", Color(0xFF16A34A)),
        SubjectPaletteColor("olive", "Olive", Color(0xFF4D7C0F)),
        SubjectPaletteColor("ambre", "Ambre", Color(0xFFA16207)),
        SubjectPaletteColor("mandarine", "Mandarine", Color(0xFFEA580C)),
        SubjectPaletteColor("corail", "Corail", Color(0xFFE11D48)),
        SubjectPaletteColor("cuivre", "Cuivre", Color(0xFFB45309)),
        SubjectPaletteColor("cacao", "Cacao", Color(0xFF92400E)),
        SubjectPaletteColor("ardoise", "Ardoise", Color(0xFF475569)),
        SubjectPaletteColor("acier", "Acier", Color(0xFF64748B)),
        SubjectPaletteColor("bordeaux", "Bordeaux", Color(0xFF9F1239)),
    )

    private val colorById = palette.associateBy { it.id }

    fun color(id: String): SubjectPaletteColor? = colorById[id]

    private fun normalized(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.FRANCE)
            .trim()

    fun defaultIcon(code: String, name: String): SubjectIconChoice {
        val haystack = "${normalized(code)} ${normalized(name)}"
        val rules = listOf(
            listOf("math") to "math",
            listOf("fran", "lettre", "litter") to "french",
            listOf("hist", "geo") to "history",
            listOf("emc", "civ", "moral") to "emc",
            listOf("angl", "esp", "alle", "ital", "portug", "chin", "arab", "japon", "russe", "lv1", "lv2", "lva", "lvb", "lang") to "languages",
            listOf("svt", "biolog", "vie et de la terre") to "svt",
            listOf("eps", "sport", "educ. phys", "education physique") to "sport",
            listOf("phys", "chim") to "physics",
            listOf("techno", "tech") to "tech",
            listOf("nsi", "snt", "info", "numer") to "cs",
            listOf("art", "plast", "dessin") to "art",
            listOf("mus", "chant", "choral") to "music",
            listOf("latin", "grec", "lca", "antiqu") to "latin",
            listOf("philo") to "philo",
            listOf("ses", "econo", "soc") to "ses",
            listOf("droit", "dgemc", "jurid") to "law",
            listOf("cdi", "docum") to "cdi",
            listOf("eloq", "theat", "drama") to "eloquence",
            listOf("oral", "parole") to "mic",
            listOf("ulis", "soutien", "accomp", "a.p", "ap ") to "ulis",
            listOf("orient", "avenir", "parcours") to "orientation",
            listOf("vie scol", "comport", "assid") to "schoollife",
            listOf("gest", "stmg", "manag", "compta", "admin") to "business",
            listOf("ingen", "si ") to "engineering",
            listOf("atel", "mecan", "menuis", "electr") to "workshop",
            listOf("cuis", "hotel", "restaur") to "cooking",
            listOf("sant", "assp", "medec") to "health",
            listOf("cine", "audiov") to "cinema",
            listOf("photo") to "photo",
            listOf("ecol", "environ") to "eco",
        )
        for ((keywords, key) in rules) {
            if (keywords.any { haystack.contains(it) }) return SubjectIconChoice.Symbol(key)
        }
        return SubjectIconChoice.Symbol("generic")
    }

    fun defaultColor(code: String, name: String): SubjectPaletteColor {
        val haystack = "${normalized(code)} ${normalized(name)}"
        val mapping = listOf(
            listOf("math") to "roi",
            listOf("fran", "lettre") to "carmin",
            listOf("hist", "geo") to "mandarine",
            listOf("emc", "civ") to "cuivre",
            listOf("angl") to "azur",
            listOf("esp") to "corail",
            listOf("alle") to "ambre",
            listOf("ital") to "emeraude",
            listOf("svt", "biolog") to "prairie",
            listOf("eps", "sport", "educ. phys", "education physique") to "turquoise",
            listOf("phys", "chim") to "violet",
            listOf("techno", "tech") to "ardoise",
            listOf("nsi", "snt", "info") to "lagon",
            listOf("art", "plast") to "framboise",
            listOf("mus", "chant") to "prune",
            listOf("latin", "grec", "lca") to "bordeaux",
            listOf("philo") to "indigo",
            listOf("ses", "econo") to "olive",
            listOf("cdi", "docum") to "cacao",
            listOf("eloq", "theat") to "prune",
            listOf("ulis") to "emeraude",
            listOf("orient") to "turquoise",
        )
        for ((keywords, colorId) in mapping) {
            if (keywords.any { haystack.contains(it) }) {
                color(colorId)?.let { return it }
            }
        }
        val key = code.ifEmpty { name }
        val sum = key.fold(0) { acc, ch -> ((acc * 31) + ch.code) and 0x7FFF }
        return palette[sum % palette.size]
    }
}

@Composable
fun SubjectIconGlyph(
    icon: SubjectIconChoice,
    tint: Color,
    size: Dp = 13.dp,
    modifier: Modifier = Modifier,
) {
    when (icon) {
        is SubjectIconChoice.Symbol -> {
            Icon(
                imageVector = SubjectIconCatalog.vectorFor(icon.key) ?: Icons.Rounded.Book,
                contentDescription = null,
                tint = tint,
                modifier = modifier.size(size),
            )
        }
        is SubjectIconChoice.Emoji -> {
            Text(text = icon.value, fontSize = size.value.sp, modifier = modifier)
        }
    }
}

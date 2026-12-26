package app.noted.shared.model

import app.noted.shared.domain.Base64Codec
import kotlinx.serialization.Serializable

@Serializable
data class HomeworkSummaryItem(
    val idDevoir: Long = 0L,
    val matiere: String = "",
    val codeMatiere: String = "",
    val aFaire: Boolean = false,
    val effectue: Boolean = false,
    val interrogation: Boolean = false,
    val donneLe: String = "",
    val documentsAFaire: Boolean = false,
    val rendreEnLigne: Boolean = false,
)

@Serializable
data class HomeworkDocument(
    val id: Long = 0L,
    val libelle: String = "",
    val type: String = "",
    val taille: Long = 0L,
)

@Serializable
data class HomeworkEntry(
    val id: String,
    val date: String,
    val subjectCode: String,
    val subjectName: String,
    val teacherName: String = "",
    val homeworkId: Long? = null,
    val assignedDate: String = "",
    val homeworkText: String = "",
    val isDone: Boolean = false,
    val isEvaluation: Boolean = false,
    val turnInOnline: Boolean = false,
    val homeworkDocuments: List<HomeworkDocument> = emptyList(),
    val sessionText: String = "",
    val sessionDocuments: List<HomeworkDocument> = emptyList(),
    val hasHomework: Boolean = false,
    val hasSessionContent: Boolean = false,
)

@Serializable
data class HomeworkDay(
    val date: String,
    val entries: List<HomeworkEntry> = emptyList(),
)

@Serializable
data class HomeworkPayload(
    val days: List<HomeworkDay> = emptyList(),
    val availableDates: List<String> = emptyList(),
    val rawDetailKeys: List<String> = emptyList(),
)

/**
 * Décode le contenu Base64 HTML renvoyé par `cahierdetexte/{date}.awp` en texte brut lisible.
 */
object HtmlTextCleaner {
    private val blockBreakRegex = Regex("""(?i)<br\s*/?>|</p>|</div>|</tr>|</h[1-6]>""")
    private val listItemRegex = Regex("""(?i)<li[^>]*>""")
    private val listEndRegex = Regex("""(?i)</li>""")
    private val anyTagRegex = Regex("""<[^>]+>""")
    private val numericDecRegex = Regex("""&#(\d+);""")
    private val numericHexRegex = Regex("""&#[xX]([0-9a-fA-F]+);""")
    private val multiSpaceRegex = Regex("""[ \t\u00A0]+""")
    private val multiNewlineRegex = Regex("""\n{3,}""")

    fun decodeBase64Html(encoded: String): String {
        val trimmed = encoded.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith("<")) {
            return htmlToPlainText(trimmed)
        }
        val decoded = runCatching { Base64Codec.decodeUtf8(trimmed) }
            .getOrElse { return htmlToPlainText(trimmed) }
        return htmlToPlainText(decoded)
    }

    fun htmlToPlainText(html: String): String {
        if (html.isBlank()) return ""
        var text = html
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(listItemRegex, "\n• ")
            .replace(listEndRegex, "")
            .replace(blockBreakRegex, "\n")
            .replace(anyTagRegex, "")

        text = decodeHtmlEntities(text)
        return text
            .lines()
            .joinToString("\n") { it.replace(multiSpaceRegex, " ").trim() }
            .replace(multiNewlineRegex, "\n\n")
            .trim()
    }

    private fun decodeHtmlEntities(input: String): String {
        var result = input
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&rsquo;", "’")
            .replace("&lsquo;", "‘")
            .replace("&ldquo;", "« ")
            .replace("&rdquo;", " »")
            .replace("&laquo;", "«")
            .replace("&raquo;", "»")
            .replace("&ndash;", "–")
            .replace("&mdash;", "—")
            .replace("&hellip;", "…")
            .replace("&eacute;", "é")
            .replace("&egrave;", "è")
            .replace("&ecirc;", "ê")
            .replace("&euml;", "ë")
            .replace("&agrave;", "à")
            .replace("&acirc;", "â")
            .replace("&ccedil;", "ç")
            .replace("&icirc;", "î")
            .replace("&iuml;", "ï")
            .replace("&ocirc;", "ô")
            .replace("&ugrave;", "ù")
            .replace("&ucirc;", "û")
            .replace("&uuml;", "ü")
            .replace("&oelig;", "œ")
            .replace("&Eacute;", "É")
            .replace("&Egrave;", "È")
            .replace("&Agrave;", "À")
            .replace("&Ccedil;", "Ç")

        result = numericDecRegex.replace(result) { match ->
            match.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: match.value
        }
        result = numericHexRegex.replace(result) { match ->
            match.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: match.value
        }
        return result
    }
}

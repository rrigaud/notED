package app.noted.shared.api

object EcoleDirecteEndpoints {
    const val BASE_URL = "https://api.ecoledirecte.com/v3"

    /**
     * Paramètre de version attendu par l'API EcoleDirecte.
     * En cas de code retour 517, mettre à jour cette valeur.
     */
    const val DEFAULT_API_VERSION = "4.96.3"

    const val DEFAULT_USER_AGENT =
        "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) " +
            "AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1"

    fun gtkUrl(apiVersion: String = DEFAULT_API_VERSION): String =
        "$BASE_URL/login.awp?gtk=1&v=$apiVersion"

    fun loginUrl(apiVersion: String = DEFAULT_API_VERSION): String =
        "$BASE_URL/login.awp?v=$apiVersion"

    const val DOUBLE_AUTH_GET_URL = "$BASE_URL/connexion/doubleauth.awp?verbe=get"
    const val DOUBLE_AUTH_POST_URL = "$BASE_URL/connexion/doubleauth.awp?verbe=post"

    fun notesUrl(studentId: Long): String =
        "$BASE_URL/eleves/$studentId/notes.awp?verbe=get"

    fun homeworkUrl(studentId: Long): String =
        "$BASE_URL/Eleves/$studentId/cahierdetexte.awp?verbe=get"

    fun homeworkDayUrl(studentId: Long, isoDate: String): String =
        "$BASE_URL/Eleves/$studentId/cahierdetexte/$isoDate.awp?verbe=get"

    fun timetableUrl(studentId: Long): String =
        "$BASE_URL/E/$studentId/emploidutemps.awp?verbe=get"

    fun messagesUrl(
        accountId: Long,
        isFamilyAccount: Boolean,
        folderType: String = "received",
        folderId: Long = 0L,
        itemsPerPage: Int = 100,
    ): String {
        val segment = if (isFamilyAccount) "familles" else "eleves"
        return "$BASE_URL/$segment/$accountId/messages.awp" +
            "?force=false&typeRecuperation=$folderType&idClasseur=$folderId" +
            "&orderBy=date&order=desc&query=&onlyRead=&page=0&itemsPerPage=$itemsPerPage&getAll=0&verbe=get"
    }

    fun messageDetailUrl(
        accountId: Long,
        isFamilyAccount: Boolean,
        messageId: Long,
        mode: String = "destinataire",
    ): String {
        val segment = if (isFamilyAccount) "familles" else "eleves"
        return "$BASE_URL/$segment/$accountId/messages/$messageId.awp?verbe=get&mode=$mode"
    }

    const val DOWNLOAD_URL = "$BASE_URL/telechargement.awp?verbe=get"
}

package app.noted.shared.api

import app.noted.shared.NotEdConfig
import app.noted.shared.domain.Base64Codec
import app.noted.shared.domain.DiagnosticLogBuffer
import app.noted.shared.domain.isDebugBuild
import app.noted.shared.model.AccountDto
import app.noted.shared.model.DoubleAuthAnswerRequest
import app.noted.shared.model.DoubleAuthAnswerResponse
import app.noted.shared.model.DoubleAuthChallenge
import app.noted.shared.model.DoubleAuthFactor
import app.noted.shared.model.DoubleAuthQuestionDto
import app.noted.shared.model.HomeworkDay
import app.noted.shared.model.HomeworkDocument
import app.noted.shared.model.HomeworkEntry
import app.noted.shared.model.HomeworkSummaryItem
import app.noted.shared.model.HtmlTextCleaner
import app.noted.shared.model.LoginData
import app.noted.shared.model.LoginRequest
import app.noted.shared.model.LoginResult
import app.noted.shared.model.MailMessage
import app.noted.shared.model.MessageAttachment
import app.noted.shared.model.MessageDetail
import app.noted.shared.model.MessageFolder
import app.noted.shared.model.MessagesPayload
import app.noted.shared.model.NotesPayloadDto
import app.noted.shared.model.NotesRequest
import app.noted.shared.model.RawApiEnvelope
import app.noted.shared.model.StudentSummary
import app.noted.shared.model.TimetablePayload
import app.noted.shared.model.TimetableSlot
import app.noted.shared.model.TrustedDeviceTokens
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.Parameters
import io.ktor.http.contentType
import io.ktor.http.formUrlEncode
import io.ktor.http.setCookie
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.longOrNull

class EcoleDirecteApiException(
    val code: Int,
    override val message: String,
) : Exception(message)

/**
 * Client réseau pour l'API EcoleDirecte v3.
 *
 * - Flux préalable `gtk=1` -> cookie `GTK` -> header `X-GTK` (insensible à la casse).
 * - Gestion de `2FA-Token` et du QCM Base64 (code retour `250`).
 * - Décodage via [RawApiEnvelope] pour ne JAMAIS planter lorsque EcoleDirecte
 *   renvoie `"data": []` sur un code `505`, `517` ou `250`.
 */
class EcoleDirecteApi(
    private val httpClient: HttpClient = createPlatformHttpClient(),
    private val json: Json = NotEdConfig.json,
    private val userAgent: String = EcoleDirecteEndpoints.DEFAULT_USER_AGENT,
    private val apiVersion: String = EcoleDirecteEndpoints.DEFAULT_API_VERSION,
) {
    private var gtkToken: String? = null
    private var cookieHeader: String? = null
    private var twoFaToken: String? = null

    /**
     * Récupère le jeton GTK requis par EcoleDirecte avant un `login.awp`.
     */
    suspend fun fetchGtkCookie(): String? {
        val response = httpClient.get(EcoleDirecteEndpoints.gtkUrl(apiVersion)) {
            header(HttpHeaders.UserAgent, userAgent)
            header(HttpHeaders.Accept, "application/json, text/plain, */*")
            header(HttpHeaders.Origin, "https://www.ecoledirecte.com")
            header(HttpHeaders.Referrer, "https://www.ecoledirecte.com/")
        }

        // 1. Extraction robuste depuis les headers Set-Cookie bruts
        // (sur Darwin/NSURLSession, plusieurs Set-Cookie sont souvent concaténés par ", ")
        val rawSetCookies = response.headers.getAll(HttpHeaders.SetCookie).orEmpty()
        val cookieMap = linkedMapOf<String, String>()
        val pairRegex = Regex("""(?:^|,\s*)([A-Za-z0-9_.\-]+)=([^;\s,]+)""")
        val ignoredAttributes = setOf("path", "domain", "expires", "max-age", "samesite", "version", "comment")

        for (raw in rawSetCookies) {
            for (match in pairRegex.findAll(raw)) {
                val name = match.groupValues[1].trim()
                val value = match.groupValues[2].trim()
                if (name.lowercase() !in ignoredAttributes && value.isNotBlank()) {
                    cookieMap[name] = value
                    if (name.equals("GTK", ignoreCase = true)) {
                        gtkToken = value
                    }
                }
            }
        }

        // 2. Fallback via Ktor setCookie()
        if (gtkToken.isNullOrBlank()) {
            val cookies = response.setCookie()
            for (cookie in cookies) {
                if (cookie.value.isNotBlank()) {
                    cookieMap[cookie.name] = cookie.value
                    if (cookie.name.equals("GTK", ignoreCase = true)) {
                        gtkToken = cookie.value
                    }
                }
            }
        }

        if (cookieMap.isNotEmpty()) {
            cookieHeader = cookieMap.entries.joinToString("; ") { "${it.key}=${it.value}" }
        }
        logApi("GTK fetch HTTP=${response.status.value} hasGtk=${!gtkToken.isNullOrBlank()} gtkLen=${gtkToken?.length ?: 0} cookies=${cookieMap.size}")
        return gtkToken
    }

    /**
     * Authentifie l'utilisateur et déclenche automatiquement la récupération du QCM si code `250`.
     * Ne propage jamais d'exception de parsing ou HTTP non gérée vers Swift.
     */
    suspend fun login(
        identifier: String,
        password: String,
        uuid: String = "",
        trustedTokens: TrustedDeviceTokens? = null,
    ): LoginResult {
        try {
            if (gtkToken.isNullOrBlank()) {
                runCatching { fetchGtkCookie() }
            }

            val payload = LoginRequest(
                identifiant = identifier,
                motdepasse = password,
                isReLogin = false,
                uuid = uuid,
                fa = trustedTokens?.let { listOf(DoubleAuthFactor(cn = it.cn, cv = it.cv)) },
            )

            val response = postFormResponse(
                url = EcoleDirecteEndpoints.loginUrl(apiVersion),
                dataJson = json.encodeToString(LoginRequest.serializer(), payload),
                includeGtk = true,
            )

            response.headers["2FA-Token"]?.takeIf { it.isNotBlank() }?.let { twoFaToken = it }
            val rawBody = response.bodyAsText()
            if (rawBody.isBlank()) {
                return LoginResult.Failure(
                    code = response.status.value,
                    message = "Réponse vide d'EcoleDirecte (HTTP ${response.status.value}).",
                )
            }

            val envelope = runCatching {
                json.decodeFromString(RawApiEnvelope.serializer(), rawBody)
            }.getOrElse {
                return LoginResult.Failure(
                    code = response.status.value,
                    message = "Réponse inattendue d'EcoleDirecte (HTTP ${response.status.value}).",
                )
            }

            logApi("login HTTP=${response.status.value} code=${envelope.code} hasGtk=${!gtkToken.isNullOrBlank()} msg='${sanitizeLogMessage(envelope.message)}'")

            return when (envelope.code) {
                200 -> {
                    val dataObj = envelope.data as? JsonObject
                        ?: return LoginResult.Failure(200, "Format de compte inattendu dans la réponse.")
                    val loginData = json.decodeFromJsonElement(LoginData.serializer(), dataObj)
                    val accounts = loginData.accounts
                    val primary = accounts.firstOrNull()
                        ?: return LoginResult.Failure(200, "Aucun compte trouvé dans la réponse.")
                    val students = extractStudents(accounts)
                    val accountName = listOf(primary.prenom, primary.nom)
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                        .ifBlank { primary.identifiant }
                    LoginResult.Authenticated(
                        token = envelope.token.ifBlank { response.headers["X-Token"].orEmpty() },
                        accountId = primary.id,
                        accountType = primary.typeCompte,
                        accountName = accountName,
                        students = students,
                    )
                }

                250 -> {
                    val tempToken = envelope.token.ifBlank {
                        response.headers["2FA-Token"] ?: response.headers["X-Token"].orEmpty()
                    }
                    val challenge = fetchDoubleAuthChallenge(tempToken)
                    LoginResult.RequiresDoubleAuth(
                        sessionToken = tempToken,
                        challenge = challenge,
                    )
                }

                else -> LoginResult.Failure(
                    code = envelope.code,
                    message = mapErrorMessage(envelope.code, envelope.message),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: EcoleDirecteApiException) {
            return LoginResult.Failure(e.code, e.message)
        } catch (e: Exception) {
            return LoginResult.Failure(
                code = -1,
                message = "Erreur réseau ou de connexion : ${e.message ?: e::class.simpleName ?: "inconnue"}.",
            )
        }
    }

    /**
     * Récupère et décode en UTF-8 la question QCM et ses propositions (`doubleauth.awp?verbe=get`).
     */
    suspend fun fetchDoubleAuthChallenge(token: String): DoubleAuthChallenge {
        val response = postFormResponse(
            url = EcoleDirecteEndpoints.DOUBLE_AUTH_GET_URL,
            dataJson = "{}",
            token = token,
            includeGtk = true,
            includeTwoFa = true,
        )
        val rawBody = response.bodyAsText()
        val envelope = json.decodeFromString(RawApiEnvelope.serializer(), rawBody)
        val dataObj = envelope.data as? JsonObject
        if (envelope.code != 200 || dataObj == null) {
            throw EcoleDirecteApiException(
                code = envelope.code,
                message = mapErrorMessage(envelope.code, envelope.message),
            )
        }
        val dto = json.decodeFromJsonElement(DoubleAuthQuestionDto.serializer(), dataObj)
        logApi("2FA GET HTTP=${response.status.value} code=${envelope.code} propositions=${dto.propositions.size}")
        return DoubleAuthChallenge(
            question = Base64Codec.decodeUtf8(dto.question),
            propositions = dto.propositions.map { Base64Codec.decodeUtf8(it) },
            rawPropositions = dto.propositions,
        )
    }

    /**
     * Envoie la réponse choisie (Base64 exact si fourni, sinon encodée en UTF-8)
     * pour obtenir les jetons de confiance `cn` et `cv`.
     */
    suspend fun submitDoubleAuthAnswer(
        token: String,
        selectedProposition: String,
        isAlreadyBase64: Boolean = false,
    ): TrustedDeviceTokens {
        val choix = if (isAlreadyBase64) selectedProposition else Base64Codec.encodeUtf8(selectedProposition)
        val request = DoubleAuthAnswerRequest(choix = choix)
        val response = postFormResponse(
            url = EcoleDirecteEndpoints.DOUBLE_AUTH_POST_URL,
            dataJson = json.encodeToString(DoubleAuthAnswerRequest.serializer(), request),
            token = token,
            includeGtk = true,
            includeTwoFa = true,
        )
        val rawBody = response.bodyAsText()
        val envelope = json.decodeFromString(RawApiEnvelope.serializer(), rawBody)
        val dataObj = envelope.data as? JsonObject
        val data = dataObj?.let {
            runCatching { json.decodeFromJsonElement(DoubleAuthAnswerResponse.serializer(), it) }.getOrNull()
        }
        logApi("2FA POST HTTP=${response.status.value} code=${envelope.code} hasCn=${!data?.cn.isNullOrBlank()} hasCv=${!data?.cv.isNullOrBlank()} msg='${sanitizeLogMessage(envelope.message)}'")
        if (envelope.code != 200 || data == null || data.cn.isBlank() || data.cv.isBlank()) {
            throw EcoleDirecteApiException(
                code = envelope.code,
                message = mapErrorMessage(envelope.code, envelope.message),
            )
        }
        return TrustedDeviceTokens(cn = data.cn, cv = data.cv)
    }

    /**
     * Récupère les notes brutes (JSON) et désérialisées pour un élève donné.
     */
    suspend fun fetchNotes(
        token: String,
        studentId: Long,
        schoolYear: String = "",
    ): Pair<String, NotesPayloadDto> {
        val request = NotesRequest(anneeScolaire = schoolYear)
        val response = postFormResponse(
            url = EcoleDirecteEndpoints.notesUrl(studentId),
            dataJson = json.encodeToString(NotesRequest.serializer(), request),
            token = token,
            includeGtk = false,
        )
        val rawBody = response.bodyAsText()
        val envelope = json.decodeFromString(RawApiEnvelope.serializer(), rawBody)
        val dataObj = envelope.data as? JsonObject
        if (envelope.code != 200 || dataObj == null) {
            throw EcoleDirecteApiException(
                code = envelope.code,
                message = mapErrorMessage(envelope.code, envelope.message),
            )
        }
        val payload = json.decodeFromJsonElement(NotesPayloadDto.serializer(), dataObj)
        return rawBody to payload
    }

    /**
     * 1er appel Cahier de textes : liste des dates et résumés des devoirs (`cahierdetexte.awp?verbe=get`).
     */
    suspend fun fetchHomeworkOverview(
        token: String,
        studentId: Long,
    ): Map<String, List<HomeworkSummaryItem>> {
        val response = postFormResponse(
            url = EcoleDirecteEndpoints.homeworkUrl(studentId),
            dataJson = "{}",
            token = token,
            includeGtk = false,
        )
        val rawBody = response.bodyAsText()
        val envelope = json.decodeFromString(RawApiEnvelope.serializer(), rawBody)
        if (envelope.code != 200) {
            throw EcoleDirecteApiException(
                code = envelope.code,
                message = mapErrorMessage(envelope.code, envelope.message),
            )
        }
        val dataObj = envelope.data as? JsonObject ?: return emptyMap()
        val result = linkedMapOf<String, List<HomeworkSummaryItem>>()
        for ((date, element) in dataObj) {
            val array = element as? JsonArray ?: continue
            val items = array.mapNotNull { itemEl ->
                val obj = itemEl as? JsonObject ?: return@mapNotNull null
                HomeworkSummaryItem(
                    idDevoir = obj.long("idDevoir") ?: 0L,
                    matiere = obj.string("matiere"),
                    codeMatiere = obj.string("codeMatiere"),
                    aFaire = obj.boolean("aFaire") ?: false,
                    effectue = obj.boolean("effectue") ?: false,
                    interrogation = obj.boolean("interrogation") ?: false,
                    donneLe = obj.string("donneLe"),
                    documentsAFaire = obj.boolean("documentsAFaire") ?: false,
                    rendreEnLigne = obj.boolean("rendreEnLigne") ?: false,
                )
            }
            result[date] = items
        }
        logApi("homework overview HTTP=${response.status.value} code=${envelope.code} dates=${result.size}")
        return result
    }

    /**
     * 2e appel Cahier de textes : détail complet d'une journée (`cahierdetexte/{YYYY-MM-DD}.awp?verbe=get`).
     * Renvoie le `HomeworkDay` décodé et les noms de clés brutes observés (sans contenu personnel).
     */
    suspend fun fetchHomeworkDay(
        token: String,
        studentId: Long,
        isoDate: String,
    ): Pair<HomeworkDay, Set<String>> {
        val response = postFormResponse(
            url = EcoleDirecteEndpoints.homeworkDayUrl(studentId, isoDate),
            dataJson = "{}",
            token = token,
            includeGtk = false,
        )
        val rawBody = response.bodyAsText()
        val envelope = json.decodeFromString(RawApiEnvelope.serializer(), rawBody)
        if (envelope.code != 200) {
            throw EcoleDirecteApiException(
                code = envelope.code,
                message = mapErrorMessage(envelope.code, envelope.message),
            )
        }
        val dataObj = envelope.data as? JsonObject ?: return HomeworkDay(date = isoDate) to emptySet()
        val observedKeys = linkedSetOf<String>()
        observedKeys.addAll(dataObj.keys.map { "data.$it" })

        val matieres = (dataObj["matieres"] as? JsonArray).orEmpty()
        val entries = mutableListOf<HomeworkEntry>()

        for ((index, el) in matieres.withIndex()) {
            val matObj = el as? JsonObject ?: continue
            observedKeys.addAll(matObj.keys.map { "matiere.$it" })

            val code = matObj.string("codeMatiere").ifBlank { matObj.string("entityCode") }
            val name = matObj.string("matiere").ifBlank { matObj.string("entityLibelle") }
            val teacher = matObj.string("nomProf")

            val aFaireObj = matObj["aFaire"] as? JsonObject
            if (aFaireObj != null) {
                observedKeys.addAll(aFaireObj.keys.map { "aFaire.$it" })
            }
            // Selon les établissements, `contenuDeSeance` se trouve dans `aFaire` ou directement dans `matiere`
            val sessionObj = (aFaireObj?.get("contenuDeSeance") as? JsonObject)
                ?: (matObj["contenuDeSeance"] as? JsonObject)
            if (sessionObj != null) {
                observedKeys.addAll(sessionObj.keys.map { "contenuDeSeance.$it" })
            }

            val hwRawContent = aFaireObj?.string("contenu").orEmpty()
            val hwText = HtmlTextCleaner.decodeBase64Html(hwRawContent)
            val hwDocs = parseHomeworkDocuments(aFaireObj?.get("documents") as? JsonArray)

            val sessionRawContent = sessionObj?.string("contenu").orEmpty()
            val sessionText = HtmlTextCleaner.decodeBase64Html(sessionRawContent)
            val sessionDocs = parseHomeworkDocuments(sessionObj?.get("documents") as? JsonArray)

            val hwId = aFaireObj?.long("idDevoir")
            val isEval = matObj.boolean("interrogation")
                ?: aFaireObj?.boolean("interrogation")
                ?: false
            val hasHw = hwText.isNotBlank() || hwDocs.isNotEmpty()
            val hasSession = sessionText.isNotBlank() || sessionDocs.isNotEmpty()
            if (!hasHw && !hasSession) continue

            val entryId = "${isoDate}_${hwId ?: "${code}_$index"}"
            entries += HomeworkEntry(
                id = entryId,
                date = isoDate,
                subjectCode = code,
                subjectName = name,
                teacherName = teacher,
                homeworkId = hwId,
                assignedDate = aFaireObj?.string("donneLe").orEmpty(),
                homeworkText = hwText,
                isDone = aFaireObj?.boolean("effectue") ?: false,
                isEvaluation = isEval,
                turnInOnline = aFaireObj?.boolean("rendreEnLigne") ?: false,
                homeworkDocuments = hwDocs,
                sessionText = sessionText,
                sessionDocuments = sessionDocs,
                hasHomework = hasHw,
                hasSessionContent = hasSession,
            )
        }

        logApi("homework day=$isoDate HTTP=${response.status.value} code=${envelope.code} matieres=${matieres.size} entries=${entries.size} keys=${observedKeys.sorted()}")
        return HomeworkDay(date = isoDate, entries = entries) to observedKeys
    }

    /**
     * Tente de marquer un devoir comme fait / non fait sur EcoleDirecte (`cahierdetexte.awp?verbe=put`).
     * Renvoie `true` si accepté (code 200), `false` si refusé (ex. compte Parent en lecture seule).
     */
    suspend fun setHomeworkDone(
        token: String,
        studentId: Long,
        homeworkId: Long,
        isDone: Boolean,
    ): Boolean {
        val url = EcoleDirecteEndpoints.homeworkUrl(studentId).replace("verbe=get", "verbe=put")
        val body = if (isDone) {
            """{"idDevoirsEffectues":[$homeworkId],"idDevoirsNonEffectues":[]}"""
        } else {
            """{"idDevoirsEffectues":[],"idDevoirsNonEffectues":[$homeworkId]}"""
        }
        val response = postFormResponse(
            url = url,
            dataJson = body,
            token = token,
            includeGtk = false,
        )
        val rawBody = response.bodyAsText()
        val envelope = runCatching {
            json.decodeFromString(RawApiEnvelope.serializer(), rawBody)
        }.getOrNull()
        logApi("homework PUT done=$isDone HTTP=${response.status.value} code=${envelope?.code}")
        return envelope?.code == 200
    }

    /**
     * Récupère l'emploi du temps sur une plage de dates (`E/{studentId}/emploidutemps.awp?verbe=get`).
     * Ne journalise que des métadonnées anonymisées (HTTP, code, compteur, noms de clés).
     */
    suspend fun fetchTimetable(
        token: String,
        studentId: Long,
        dateDebut: String,
        dateFin: String,
    ): TimetablePayload {
        val body = """{"dateDebut":"$dateDebut","dateFin":"$dateFin","avecTrous":false}"""
        val response = postFormResponse(
            url = EcoleDirecteEndpoints.timetableUrl(studentId),
            dataJson = body,
            token = token,
            includeGtk = false,
        )
        val rawBody = response.bodyAsText()
        val envelope = json.decodeFromString(RawApiEnvelope.serializer(), rawBody)
        if (envelope.code != 200) {
            logApi("timetable FAILED range=$dateDebut..$dateFin HTTP=${response.status.value} code=${envelope.code} msg='${sanitizeLogMessage(envelope.message)}'")
            throw EcoleDirecteApiException(
                code = envelope.code,
                message = mapErrorMessage(envelope.code, envelope.message),
            )
        }

        val arr = envelope.data as? JsonArray ?: run {
            logApi("timetable EMPTY range=$dateDebut..$dateFin HTTP=${response.status.value} code=${envelope.code}")
            return TimetablePayload(dateDebut = dateDebut, dateFin = dateFin)
        }

        val observedKeys = linkedSetOf<String>()
        val slots = arr.mapIndexedNotNull { idx, el ->
            val obj = el as? JsonObject ?: return@mapIndexedNotNull null
            observedKeys.addAll(obj.keys.map { "slot.$it" })

            val start = obj.string("start_date")
            val end = obj.string("end_date")
            if (start.isBlank()) return@mapIndexedNotNull null

            val rawId = obj.long("id")
            val code = obj.string("codeMatiere").trim()
            val rawMatiere = obj.string("matiere").trim()
            val rawText = obj.string("text").trim()
            val name = rawMatiere.ifBlank { rawText }
            val slotId = rawId?.let { "${it}_$start" } ?: "${start}_${code}_$idx"

            TimetableSlot(
                id = slotId,
                subjectCode = code,
                subjectName = name,
                teacherName = obj.string("prof").trim(),
                room = obj.string("salle").trim(),
                startDate = start.trim(),
                endDate = end.trim(),
                isCancelled = obj.boolean("isAnnule") ?: false,
                isModified = obj.boolean("isModifie") ?: false,
                isExempt = obj.boolean("dispense") ?: false,
                typeCours = obj.string("typeCours").trim().ifBlank { "COURS" },
                colorHex = obj.string("color").trim(),
                text = rawText,
            )
        }.sortedBy { it.startDate }

        logApi("timetable range=$dateDebut..$dateFin HTTP=${response.status.value} code=${envelope.code} count=${slots.size} keys=${observedKeys.sorted()}")

        return TimetablePayload(
            dateDebut = dateDebut,
            dateFin = dateFin,
            slots = slots,
            rawDetailKeys = observedKeys.sorted(),
        )
    }

    /**
     * Récupère la messagerie (boîte de réception, envoyés, brouillons, archivés ou classeur perso).
     * Ne journalise que des métadonnées anonymisées (HTTP, code, compteurs, noms de clés).
     */
    suspend fun fetchMessages(
        token: String,
        accountId: Long,
        isFamilyAccount: Boolean,
        folderType: String = "received",
        folderId: Long = 0L,
        itemsPerPage: Int = 100,
    ): MessagesPayload {
        val response = postFormResponse(
            url = EcoleDirecteEndpoints.messagesUrl(
                accountId = accountId,
                isFamilyAccount = isFamilyAccount,
                folderType = folderType,
                folderId = folderId,
                itemsPerPage = itemsPerPage,
            ),
            dataJson = """{"anneeMessages":""}""",
            token = token,
            includeGtk = false,
        )
        val rawBody = response.bodyAsText()
        val envelope = json.decodeFromString(RawApiEnvelope.serializer(), rawBody)
        if (envelope.code != 200) {
            throw EcoleDirecteApiException(
                code = envelope.code,
                message = mapErrorMessage(envelope.code, envelope.message),
            )
        }
        val dataObj = envelope.data as? JsonObject ?: return MessagesPayload(
            folderType = folderType,
            folderId = folderId,
        )

        val observedKeys = linkedSetOf<String>()
        observedKeys.addAll(dataObj.keys.map { "data.$it" })

        val folders = parseMessageFolders(dataObj["classeurs"] as? JsonArray, observedKeys)

        val messagesObj = dataObj["messages"] as? JsonObject
        if (messagesObj != null) {
            observedKeys.addAll(messagesObj.keys.map { "messages.$it" })
        }

        val targetArray = when {
            messagesObj == null -> null
            folderId > 0L -> (messagesObj[folderType] as? JsonArray)
                ?.takeIf { it.isNotEmpty() }
                ?: (messagesObj["received"] as? JsonArray)
                ?: (messagesObj["all"] as? JsonArray)
            else -> (messagesObj[folderType] as? JsonArray)
        }

        val parsedMessages = targetArray?.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            observedKeys.addAll(obj.keys.map { "msg.$it" })

            val fromObj = obj["from"] as? JsonObject
            if (fromObj != null) {
                observedKeys.addAll(fromObj.keys.map { "from.$it" })
            }
            val toArr = obj["to"] as? JsonArray
            val firstToObj = toArr?.firstOrNull() as? JsonObject
            if (firstToObj != null) {
                observedKeys.addAll(firstToObj.keys.map { "to.$it" })
            }

            val filesArr = obj["files"] as? JsonArray
            val attachments = filesArr?.mapNotNull { fEl ->
                val fObj = fEl as? JsonObject ?: return@mapNotNull null
                observedKeys.addAll(fObj.keys.map { "file.$it" })
                MessageAttachment(
                    id = fObj.long("id") ?: 0L,
                    libelle = fObj.string("libelle").ifBlank { fObj.string("name") },
                    type = fObj.string("type"),
                    taille = fObj.long("taille") ?: 0L,
                )
            }.orEmpty()

            val contactObj = if (folderType == "sent" && firstToObj != null) firstToObj else fromObj
            val senderName = if (folderType == "sent" && toArr != null && toArr.size > 1) {
                val names = toArr.mapNotNull { (it as? JsonObject)?.let(::buildSenderName)?.takeIf(String::isNotBlank) }
                if (names.isNotEmpty()) names.joinToString(", ") else buildSenderName(contactObj)
            } else {
                buildSenderName(contactObj)
            }
            val msgId = obj.long("id") ?: return@mapNotNull null
            val inlineContent = HtmlTextCleaner.decodeBase64Html(obj.string("content"))

            MailMessage(
                id = msgId,
                subject = obj.string("subject").ifBlank { "(Sans objet)" },
                date = obj.string("date"),
                isRead = obj.boolean("read") ?: true,
                isAnswered = obj.boolean("answered") ?: false,
                isTransferred = obj.boolean("transferred") ?: false,
                senderName = senderName,
                senderRole = contactObj?.string("role").orEmpty(),
                senderFunction = contactObj?.string("fonctionPersonnel").orEmpty(),
                senderId = contactObj?.long("id") ?: 0L,
                folderType = folderType,
                folderId = obj.long("idClasseur") ?: folderId,
                contentText = inlineContent,
                attachments = attachments,
            )
        }.orEmpty()

        val paginationObj = dataObj["pagination"] as? JsonObject
        if (paginationObj != null) {
            observedKeys.addAll(paginationObj.keys.map { "pagination.$it" })
        }
        val unreadCount = paginationObj?.long("messagesRecusNotReadCount")?.toInt()
            ?: parsedMessages.count { !it.isRead }
        val receivedCount = paginationObj?.long("messagesRecusCount")?.toInt()
        val sentCount = paginationObj?.long("messagesEnvoyesCount")?.toInt()
        val draftCount = paginationObj?.long("messagesDraftCount")?.toInt()
        val archivedCount = paginationObj?.long("messagesArchivesCount")?.toInt()

        val maxInlineRawLen = targetArray?.maxOfOrNull { el ->
            (el as? JsonObject)?.string("content")?.length ?: 0
        } ?: 0
        logApi("messages type=$folderType classeur=$folderId family=$isFamilyAccount HTTP=${response.status.value} code=${envelope.code} count=${parsedMessages.size} folders=${folders.size} unread=$unreadCount maxInlineRawLen=$maxInlineRawLen keys=${observedKeys.sorted()}")

        return MessagesPayload(
            folderType = folderType,
            folderId = folderId,
            messages = parsedMessages,
            folders = folders,
            unreadCount = unreadCount,
            receivedCount = receivedCount,
            sentCount = sentCount,
            draftCount = draftCount,
            archivedCount = archivedCount,
            rawDetailKeys = observedKeys.sorted(),
        )
    }

    /**
     * Récupère le contenu détaillé d'un message (`messages/{id}.awp?verbe=get&mode=destinataire|expediteur`).
     * Ne journalise que des métadonnées anonymisées (HTTP, code, taille texte, noms de clés).
     */
    suspend fun fetchMessageDetail(
        token: String,
        accountId: Long,
        isFamilyAccount: Boolean,
        messageId: Long,
        isSentFolder: Boolean = false,
    ): MessageDetail {
        val mode = if (isSentFolder) "expediteur" else "destinataire"
        val response = postFormResponse(
            url = EcoleDirecteEndpoints.messageDetailUrl(
                accountId = accountId,
                isFamilyAccount = isFamilyAccount,
                messageId = messageId,
                mode = mode,
            ),
            dataJson = """{"anneeMessages":""}""",
            token = token,
            includeGtk = false,
        )
        val rawBody = response.bodyAsText()
        val envelope = json.decodeFromString(RawApiEnvelope.serializer(), rawBody)
        if (envelope.code != 200) {
            logApi("message detail FAILED mode=$mode HTTP=${response.status.value} code=${envelope.code} msg='${sanitizeLogMessage(envelope.message)}'")
            throw EcoleDirecteApiException(
                code = envelope.code,
                message = mapErrorMessage(envelope.code, envelope.message),
            )
        }
        val dataObj = envelope.data as? JsonObject ?: run {
            logApi("message detail EMPTY-DATA mode=$mode HTTP=${response.status.value} code=${envelope.code}")
            return MessageDetail(id = messageId)
        }
        val observedKeys = linkedSetOf<String>()
        observedKeys.addAll(dataObj.keys.map { "data.$it" })

        val nestedMsgObj = dataObj["message"] as? JsonObject
        if (nestedMsgObj != null) {
            observedKeys.addAll(nestedMsgObj.keys.map { "message.$it" })
        }

        val rawContent = dataObj.string("content")
            .ifBlank { nestedMsgObj?.string("content").orEmpty() }
        val decodedText = HtmlTextCleaner.decodeBase64Html(rawContent)

        val filesArr = (dataObj["files"] as? JsonArray)
            ?: (nestedMsgObj?.get("files") as? JsonArray)
        val attachments = filesArr?.mapNotNull { fEl ->
            val fObj = fEl as? JsonObject ?: return@mapNotNull null
            observedKeys.addAll(fObj.keys.map { "file.$it" })
            MessageAttachment(
                id = fObj.long("id") ?: 0L,
                libelle = fObj.string("libelle").ifBlank { fObj.string("name") },
                type = fObj.string("type"),
                taille = fObj.long("taille") ?: 0L,
            )
        }.orEmpty()

        val startsWithHtml = rawContent.trimStart().startsWith("<")
        val hasNewline = rawContent.contains('\n') || rawContent.contains('\r')
        logApi("message detail mode=$mode HTTP=${response.status.value} code=${envelope.code} rawLen=${rawContent.length} decodedLen=${decodedText.length} html=$startsWithHtml nl=$hasNewline files=${attachments.size} keys=${observedKeys.sorted()}")

        return MessageDetail(
            id = messageId,
            contentText = decodedText,
            isRead = dataObj.boolean("read") ?: true,
            attachments = attachments,
        )
    }

    /**
     * Télécharge les octets d'une pièce jointe (Messages `PIECE_JOINTE` ou Cahier de textes `FICHIER_CDT`).
     * Renvoie `null` si EcoleDirecte refuse ou renvoie une erreur JSON au lieu d'un fichier binaire.
     */
    suspend fun downloadAttachment(
        token: String,
        fileId: Long,
        fileType: String,
        anneeMessages: String = "",
    ): ByteArray? {
        val formBody = Parameters.build {
            append("token", token)
            append("fichierId", fileId.toString())
            append("leTypeDeFichier", fileType)
            if (anneeMessages.isNotBlank()) {
                append("anneeMessages", anneeMessages)
            }
        }.formUrlEncode()

        val response = httpClient.post(EcoleDirecteEndpoints.DOWNLOAD_URL) {
            header(HttpHeaders.UserAgent, userAgent)
            header(HttpHeaders.Accept, "*/*")
            header(HttpHeaders.Origin, "https://www.ecoledirecte.com")
            header(HttpHeaders.Referrer, "https://www.ecoledirecte.com/")
            header("X-Token", token)
            contentType(ContentType.Application.FormUrlEncoded)
            setBody(formBody)
        }

        val bytes = response.readRawBytes()
        val ctype = response.headers[HttpHeaders.ContentType].orEmpty()
        val looksLikeJson = ctype.contains("application/json", ignoreCase = true) ||
            (bytes.isNotEmpty() && bytes.first() == '{'.code.toByte())
        val looksLikeHtml = ctype.contains("text/html", ignoreCase = true)

        logApi("download type=$fileType HTTP=${response.status.value} ctype='$ctype' bytes=${bytes.size} json=$looksLikeJson html=$looksLikeHtml")

        if (response.status.value !in 200..299 || bytes.isEmpty() || looksLikeJson || looksLikeHtml) {
            return null
        }
        return bytes
    }

    private fun parseMessageFolders(
        array: JsonArray?,
        observedKeys: MutableSet<String>,
    ): List<MessageFolder> {
        if (array == null) return emptyList()
        return array.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            observedKeys.addAll(obj.keys.map { "classeur.$it" })
            val id = obj.long("id") ?: return@mapNotNull null
            val name = obj.string("libelle").trim()
            if (name.isEmpty()) return@mapNotNull null
            MessageFolder(id = id, name = name, type = "custom")
        }
    }

    private fun buildSenderName(fromObj: JsonObject?): String {
        if (fromObj == null) return ""
        val explicit = fromObj.string("name").trim()
        if (explicit.isNotEmpty()) return explicit
        return listOf(
            fromObj.string("civilite"),
            fromObj.string("prenom"),
            fromObj.string("particule"),
            fromObj.string("nom"),
        ).filter { it.isNotBlank() }.joinToString(" ").trim()
    }

    private fun parseHomeworkDocuments(array: JsonArray?): List<HomeworkDocument> {
        if (array == null) return emptyList()
        return array.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            HomeworkDocument(
                id = obj.long("id") ?: 0L,
                libelle = obj.string("libelle"),
                type = obj.string("type"),
                taille = obj.long("taille") ?: 0L,
            )
        }
    }

    private fun JsonObject.string(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun JsonObject.boolean(key: String): Boolean? =
        (this[key] as? JsonPrimitive)?.booleanOrNull

    private fun JsonObject.long(key: String): Long? =
        (this[key] as? JsonPrimitive)?.longOrNull

    /**
     * Extrait la liste normalisée des élèves pour un compte Élève (`"E"`) ou Famille (`"1"`, `"2"`).
     */
    internal fun extractStudents(accounts: List<AccountDto>): List<StudentSummary> {
        val result = mutableListOf<StudentSummary>()
        for (account in accounts) {
            when (account.typeCompte) {
                "E" -> result += StudentSummary(
                    id = account.id,
                    firstName = account.prenom,
                    lastName = account.nom,
                    className = account.profile?.classe?.libelle.orEmpty(),
                    classCode = account.profile?.classe?.code.orEmpty(),
                    schoolName = account.nomEtablissement,
                )

                "1", "2" -> {
                    val children = account.profile?.eleves.orEmpty()
                    for (child in children) {
                        result += StudentSummary(
                            id = child.id,
                            firstName = child.prenom,
                            lastName = child.nom,
                            className = child.classe?.libelle.orEmpty(),
                            classCode = child.classe?.code.orEmpty(),
                            schoolName = child.nomEtablissement.ifBlank { account.nomEtablissement },
                        )
                    }
                }
            }
        }
        return result
    }

    private suspend fun postFormResponse(
        url: String,
        dataJson: String,
        token: String? = null,
        includeGtk: Boolean = false,
        includeTwoFa: Boolean = false,
    ): HttpResponse {
        val formBody = Parameters.build {
            append("data", dataJson)
        }.formUrlEncode()

        return httpClient.post(url) {
            header(HttpHeaders.UserAgent, userAgent)
            header(HttpHeaders.Accept, "application/json, text/plain, */*")
            header(HttpHeaders.Origin, "https://www.ecoledirecte.com")
            header(HttpHeaders.Referrer, "https://www.ecoledirecte.com/")
            contentType(ContentType.Application.FormUrlEncoded)
            if (!token.isNullOrBlank()) {
                header("X-Token", token)
            }
            if (includeTwoFa) {
                twoFaToken?.let { header("2FA-Token", it) }
            }
            if (includeGtk) {
                gtkToken?.let { header("X-Gtk", it) }
                // Envoyer TOUS les cookies extraits (GTK + cookie HttpOnly compagnon)
                cookieHeader?.let { header(HttpHeaders.Cookie, it) }
            }
            setBody(formBody)
        }
    }

    private fun sanitizeLogMessage(raw: String): String =
        raw
            .replace(Regex("""[^\s@]+@[^\s@]+\.[^\s@]+"""), "***@***")
            .replace(Regex("""\b\d{5,}\b"""), "***")
            .trim()
            .take(100)

    private fun logApi(message: String) {
        if (isDebugBuild()) {
            println("[notED API] $message")
        }
        DiagnosticLogBuffer.record(message)
    }

    private fun mapErrorMessage(code: Int, serverMessage: String): String =
        when (code) {
            505 -> serverMessage.takeIf { it.isNotBlank() }?.let { "$it (code 505)" }
                ?: "Identifiant ou mot de passe incorrect (code 505)."
            517 -> "Version de l'API EcoleDirecte obsolète (code 517). Une mise à jour est nécessaire."
            520, 525 -> "Session expirée (code $code). Veuillez vous reconnecter."
            else -> serverMessage.ifBlank { "Erreur EcoleDirecte (code $code)." }
        }
}

package app.noted.shared.repository

import app.noted.shared.api.EcoleDirecteApi
import app.noted.shared.api.EcoleDirecteApiException
import app.noted.shared.demo.DemoProfileProvider
import app.noted.shared.domain.Anonymizer
import app.noted.shared.model.DoubleAuthChallenge
import app.noted.shared.model.HomeworkDay
import app.noted.shared.model.HomeworkPayload
import app.noted.shared.model.LoginResult
import app.noted.shared.model.MessageDetail
import app.noted.shared.model.MessagesPayload
import app.noted.shared.model.StoredSession
import app.noted.shared.model.StudentSummary
import app.noted.shared.model.TimetablePayload
import app.noted.shared.model.TrustedDeviceTokens
import app.noted.shared.storage.CachedNotesEntry
import app.noted.shared.storage.OfflineNotesCache
import app.noted.shared.storage.SecureStorage
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Résultat d'une tentative de synchronisation des notes (avec reconnexion silencieuse si jeton expiré).
 */
sealed interface FetchNotesOutcome {
    data class Success(val entry: CachedNotesEntry) : FetchNotesOutcome
    data class RequiresDoubleAuth(val challenge: DoubleAuthChallenge) : FetchNotesOutcome
    data class Failure(val message: String, val requiresLogin: Boolean = false) : FetchNotesOutcome
}

sealed interface FetchHomeworkOutcome {
    data class Success(val payload: HomeworkPayload) : FetchHomeworkOutcome
    data class RequiresDoubleAuth(val challenge: DoubleAuthChallenge) : FetchHomeworkOutcome
    data class Failure(val message: String, val requiresLogin: Boolean = false) : FetchHomeworkOutcome
}

sealed interface FetchMessagesOutcome {
    data class Success(val payload: MessagesPayload) : FetchMessagesOutcome
    data class RequiresDoubleAuth(val challenge: DoubleAuthChallenge) : FetchMessagesOutcome
    data class Failure(val message: String, val requiresLogin: Boolean = false) : FetchMessagesOutcome
}

sealed interface FetchTimetableOutcome {
    data class Success(val payload: TimetablePayload) : FetchTimetableOutcome
    data class RequiresDoubleAuth(val challenge: DoubleAuthChallenge) : FetchTimetableOutcome
    data class Failure(val message: String, val requiresLogin: Boolean = false) : FetchTimetableOutcome
}

/**
 * Façade principale consommée par SwiftUI (`/iosApp`) et plus tard Jetpack Compose (`/androidApp`).
 */
class NotEdRepository(
    private val api: EcoleDirecteApi,
    private val secureStorage: SecureStorage,
    private val offlineCache: OfflineNotesCache,
) {
    private var currentToken: String? = secureStorage.getAuthToken()
    private var pendingIdentifier: String? = null
    private var pendingPassword: String? = null
    private var pendingDoubleAuthToken: String? = null

    fun getStoredSession(): StoredSession? = secureStorage.getSession()

    fun hasSavedSession(): Boolean =
        secureStorage.getSession() != null &&
            (!secureStorage.getAuthToken().isNullOrBlank() || !secureStorage.getPassword().isNullOrBlank())

    fun saveSelectedStudentId(studentId: Long) {
        secureStorage.updateSelectedStudentId(studentId)
    }

    @Throws(Exception::class)
    suspend fun login(identifier: String, password: String): LoginResult {
        pendingIdentifier = identifier
        pendingPassword = password
        val trustedTokens = secureStorage.getTrustedDeviceTokens(identifier)
        val deviceUuid = secureStorage.getDeviceUuid().orEmpty()

        val result = api.login(
            identifier = identifier,
            password = password,
            uuid = deviceUuid,
            trustedTokens = trustedTokens,
        )

        when (result) {
            is LoginResult.Authenticated -> {
                currentToken = result.token
                secureStorage.saveAuthToken(result.token)
                secureStorage.saveCredentials(identifier, password)
                val previousSelected = secureStorage.getSession()?.selectedStudentId
                val preservedSelected = previousSelected?.takeIf { prev ->
                    result.students.any { it.id == prev }
                } ?: result.students.firstOrNull()?.id
                secureStorage.saveSession(
                    StoredSession(
                        accountId = result.accountId,
                        accountType = result.accountType,
                        accountName = result.accountName,
                        students = result.students,
                        selectedStudentId = preservedSelected,
                    ),
                )
            }

            is LoginResult.RequiresDoubleAuth -> {
                pendingDoubleAuthToken = result.sessionToken
            }

            is LoginResult.Failure -> Unit
        }
        return result
    }

    @Throws(Exception::class)
    suspend fun confirmDoubleAuthAndLogin(selectedProposition: String): LoginResult {
        val tempToken = pendingDoubleAuthToken
            ?: return LoginResult.Failure(0, "Aucune vérification QCM en cours.")
        val identifier = pendingIdentifier ?: secureStorage.getIdentifier()
            ?: return LoginResult.Failure(0, "Identifiant manquant.")
        val password = pendingPassword ?: secureStorage.getPassword()
            ?: return LoginResult.Failure(0, "Mot de passe manquant.")

        val tokens: TrustedDeviceTokens = api.submitDoubleAuthAnswer(
            token = tempToken,
            selectedProposition = selectedProposition,
            isAlreadyBase64 = true,
        )
        secureStorage.saveTrustedDeviceTokens(identifier, tokens)
        pendingDoubleAuthToken = null
        return login(identifier, password)
    }

    @Throws(Exception::class)
    suspend fun fetchNotes(
        studentId: Long,
        nowEpochMillis: Long,
    ): CachedNotesEntry {
        val token = currentToken ?: secureStorage.getAuthToken()
            ?: return offlineCache.load(studentId)
                ?: throw IllegalStateException("Aucune session active ni cache hors ligne disponible.")

        val (rawJson, payload) = api.fetchNotes(token = token, studentId = studentId)
        offlineCache.save(studentId = studentId, rawJson = rawJson, syncedAtEpochMillis = nowEpochMillis)
        return CachedNotesEntry(
            rawJson = rawJson,
            payload = payload,
            syncedAtEpochMillis = nowEpochMillis,
        )
    }

    /**
     * Rafraîchit les notes et tente une reconnexion silencieuse automatique avec le Keychain
     * si le jeton EcoleDirecte a expiré (codes 520 / 525 / HTTP 401).
     */
    @Throws(Exception::class)
    suspend fun refreshNotesWithAutoReLogin(
        studentId: Long,
        nowEpochMillis: Long,
    ): FetchNotesOutcome {
        val token = currentToken ?: secureStorage.getAuthToken()
        if (!token.isNullOrBlank()) {
            try {
                val (rawJson, payload) = api.fetchNotes(token = token, studentId = studentId)
                offlineCache.save(studentId = studentId, rawJson = rawJson, syncedAtEpochMillis = nowEpochMillis)
                return FetchNotesOutcome.Success(
                    CachedNotesEntry(
                        rawJson = rawJson,
                        payload = payload,
                        syncedAtEpochMillis = nowEpochMillis,
                    ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: EcoleDirecteApiException) {
                if (e.code != 520 && e.code != 525 && e.code != 401) {
                    return FetchNotesOutcome.Failure(e.message, requiresLogin = false)
                }
            } catch (e: Exception) {
                return FetchNotesOutcome.Failure(
                    e.message ?: "Erreur réseau lors du chargement des notes.",
                    requiresLogin = false,
                )
            }
        }

        // Jeton absent ou expiré : reconnexion silencieuse via les identifiants du Keychain
        val savedId = secureStorage.getIdentifier()
        val savedPassword = secureStorage.getPassword()
        if (savedId.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return FetchNotesOutcome.Failure("Session expirée. Veuillez vous reconnecter.", requiresLogin = true)
        }

        return when (val loginResult = login(savedId, savedPassword)) {
            is LoginResult.Authenticated -> {
                try {
                    val (rawJson, payload) = api.fetchNotes(token = loginResult.token, studentId = studentId)
                    offlineCache.save(studentId = studentId, rawJson = rawJson, syncedAtEpochMillis = nowEpochMillis)
                    FetchNotesOutcome.Success(
                        CachedNotesEntry(
                            rawJson = rawJson,
                            payload = payload,
                            syncedAtEpochMillis = nowEpochMillis,
                        ),
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    FetchNotesOutcome.Failure(
                        e.message ?: "Erreur lors du chargement des notes après reconnexion.",
                        requiresLogin = false,
                    )
                }
            }

            is LoginResult.RequiresDoubleAuth -> FetchNotesOutcome.RequiresDoubleAuth(loginResult.challenge)

            is LoginResult.Failure -> FetchNotesOutcome.Failure(
                message = loginResult.message,
                requiresLogin = loginResult.code == 505,
            )
        }
    }

    fun loadCachedNotes(studentId: Long): CachedNotesEntry? =
        offlineCache.load(studentId)

    fun loadDemoNotes(nowEpochMillis: Long): CachedNotesEntry =
        loadDemoNotesForStudent(studentId = DemoProfileProvider.demoStudent.id, nowEpochMillis = nowEpochMillis)

    fun loadDemoNotesForStudent(studentId: Long, nowEpochMillis: Long): CachedNotesEntry {
        val todayIso = DemoProfileProvider.epochMillisToIso(nowEpochMillis)
        return CachedNotesEntry(
            rawJson = DemoProfileProvider.createRawEnvelopeJsonForStudent(studentId = studentId, todayIso = todayIso),
            payload = DemoProfileProvider.createNotesPayloadForStudent(studentId = studentId, todayIso = todayIso),
            syncedAtEpochMillis = nowEpochMillis,
        )
    }

    fun loadDemoHomework(todayIso: String): HomeworkPayload =
        loadDemoHomeworkForStudent(studentId = DemoProfileProvider.demoStudent.id, todayIso = todayIso)

    fun loadDemoHomeworkForStudent(studentId: Long, todayIso: String): HomeworkPayload =
        DemoProfileProvider.createHomeworkPayloadForStudent(studentId = studentId, todayIso = todayIso)

    fun loadDemoMessages(folderType: String = "received", folderId: Long = 0L, todayIso: String): MessagesPayload =
        loadDemoMessagesForStudent(studentId = DemoProfileProvider.demoStudent.id, folderType = folderType, folderId = folderId, todayIso = todayIso)

    fun loadDemoMessagesForStudent(studentId: Long, folderType: String = "received", folderId: Long = 0L, todayIso: String): MessagesPayload =
        DemoProfileProvider.createMessagesPayloadForStudent(studentId = studentId, folderType = folderType, folderId = folderId, todayIso = todayIso)

    fun loadDemoTimetable(mondayIso: String, fridayIso: String): TimetablePayload =
        loadDemoTimetableForStudent(studentId = DemoProfileProvider.demoStudent.id, mondayIso = mondayIso, fridayIso = fridayIso)

    fun loadDemoTimetableForStudent(studentId: Long, mondayIso: String, fridayIso: String): TimetablePayload =
        DemoProfileProvider.createTimetablePayloadForStudent(studentId = studentId, mondayIso = mondayIso, fridayIso = fridayIso)

    /**
     * Charge l'emploi du temps sur une plage de dates (`dateDebut` → `dateFin`)
     * avec reconnexion silencieuse automatique si le jeton EcoleDirecte a expiré.
     */
    @Throws(Exception::class)
    suspend fun refreshTimetableWithAutoReLogin(
        studentId: Long,
        dateDebut: String,
        dateFin: String,
    ): FetchTimetableOutcome {
        val token = currentToken ?: secureStorage.getAuthToken()
        if (!token.isNullOrBlank()) {
            try {
                val payload = api.fetchTimetable(
                    token = token,
                    studentId = studentId,
                    dateDebut = dateDebut,
                    dateFin = dateFin,
                )
                return FetchTimetableOutcome.Success(payload)
            } catch (e: CancellationException) {
                throw e
            } catch (e: EcoleDirecteApiException) {
                if (e.code != 520 && e.code != 525 && e.code != 401) {
                    return FetchTimetableOutcome.Failure(e.message, requiresLogin = false)
                }
            } catch (e: Exception) {
                return FetchTimetableOutcome.Failure(
                    e.message ?: "Erreur réseau lors du chargement de l'emploi du temps.",
                    requiresLogin = false,
                )
            }
        }

        val savedId = secureStorage.getIdentifier()
        val savedPassword = secureStorage.getPassword()
        if (savedId.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return FetchTimetableOutcome.Failure("Session expirée. Veuillez vous reconnecter.", requiresLogin = true)
        }

        return when (val loginResult = login(savedId, savedPassword)) {
            is LoginResult.Authenticated -> {
                try {
                    val payload = api.fetchTimetable(
                        token = loginResult.token,
                        studentId = studentId,
                        dateDebut = dateDebut,
                        dateFin = dateFin,
                    )
                    FetchTimetableOutcome.Success(payload)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    FetchTimetableOutcome.Failure(
                        e.message ?: "Erreur lors du chargement de l'emploi du temps.",
                        requiresLogin = false,
                    )
                }
            }

            is LoginResult.RequiresDoubleAuth -> FetchTimetableOutcome.RequiresDoubleAuth(loginResult.challenge)

            is LoginResult.Failure -> FetchTimetableOutcome.Failure(
                message = loginResult.message,
                requiresLogin = loginResult.code == 505,
            )
        }
    }

    /**
     * Télécharge une pièce jointe (`PIECE_JOINTE` pour la messagerie, `FICHIER_CDT` pour le cahier de textes).
     * Renvoie `null` si indisponible ou refusé par EcoleDirecte.
     */
    @Throws(Exception::class)
    suspend fun downloadAttachment(
        fileId: Long,
        fileType: String,
    ): ByteArray? {
        val token = currentToken ?: secureStorage.getAuthToken() ?: return null
        return runCatching {
            api.downloadAttachment(
                token = token,
                fileId = fileId,
                fileType = fileType,
            )
        }.getOrNull()
    }

    /**
     * Charge le corps complet d'un message (`messages/{id}.awp?verbe=get&mode=destinataire|expediteur`).
     * Sur EcoleDirecte, cet appel marque aussi le message comme lu.
     */
    @Throws(Exception::class)
    suspend fun fetchMessageDetail(
        fallbackStudentId: Long,
        messageId: Long,
        isSentFolder: Boolean = false,
    ): MessageDetail? {
        val session = secureStorage.getSession()
        val isFamily = session?.isFamilyAccount == true
        val storedAccountId = session?.accountId ?: 0L
        val resolvedAccountId = if (storedAccountId > 0L) storedAccountId else if (!isFamily) fallbackStudentId else 0L
        val token = currentToken ?: secureStorage.getAuthToken()
        if (token.isNullOrBlank() || resolvedAccountId <= 0L) return null
        return api.fetchMessageDetail(
            token = token,
            accountId = resolvedAccountId,
            isFamilyAccount = isFamily,
            messageId = messageId,
            isSentFolder = isSentFolder,
        )
    }

    /**
     * Charge les messages d'un dossier (`received`, `sent`, `draft`, `archived` ou classeur perso)
     * avec reconnexion silencieuse automatique si le jeton a expiré ou si `accountId` manque.
     */
    @Throws(Exception::class)
    suspend fun refreshMessagesWithAutoReLogin(
        fallbackStudentId: Long,
        folderType: String = "received",
        folderId: Long = 0L,
    ): FetchMessagesOutcome {
        val session = secureStorage.getSession()
        val isFamily = session?.isFamilyAccount == true
        val storedAccountId = session?.accountId ?: 0L
        val resolvedAccountId = if (storedAccountId > 0L) storedAccountId else if (!isFamily) fallbackStudentId else 0L

        val token = currentToken ?: secureStorage.getAuthToken()
        if (!token.isNullOrBlank() && resolvedAccountId > 0L) {
            try {
                val payload = api.fetchMessages(
                    token = token,
                    accountId = resolvedAccountId,
                    isFamilyAccount = isFamily,
                    folderType = folderType,
                    folderId = folderId,
                )
                return FetchMessagesOutcome.Success(payload)
            } catch (e: CancellationException) {
                throw e
            } catch (e: EcoleDirecteApiException) {
                if (e.code != 520 && e.code != 525 && e.code != 401) {
                    return FetchMessagesOutcome.Failure(e.message, requiresLogin = false)
                }
            } catch (e: Exception) {
                return FetchMessagesOutcome.Failure(
                    e.message ?: "Erreur réseau lors du chargement des messages.",
                    requiresLogin = false,
                )
            }
        }

        val savedId = secureStorage.getIdentifier()
        val savedPassword = secureStorage.getPassword()
        if (savedId.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return FetchMessagesOutcome.Failure("Session expirée. Veuillez vous reconnecter.", requiresLogin = true)
        }

        return when (val loginResult = login(savedId, savedPassword)) {
            is LoginResult.Authenticated -> {
                try {
                    val accountId = if (loginResult.accountId > 0L) loginResult.accountId else fallbackStudentId
                    val family = loginResult.accountType == "1" || loginResult.accountType == "2"
                    val payload = api.fetchMessages(
                        token = loginResult.token,
                        accountId = accountId,
                        isFamilyAccount = family,
                        folderType = folderType,
                        folderId = folderId,
                    )
                    FetchMessagesOutcome.Success(payload)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    FetchMessagesOutcome.Failure(
                        e.message ?: "Erreur lors du chargement des messages.",
                        requiresLogin = false,
                    )
                }
            }

            is LoginResult.RequiresDoubleAuth -> FetchMessagesOutcome.RequiresDoubleAuth(loginResult.challenge)

            is LoginResult.Failure -> FetchMessagesOutcome.Failure(
                message = loginResult.message,
                requiresLogin = loginResult.code == 505,
            )
        }
    }

    /**
     * Synchronise l'état Fait / Non fait d'un devoir avec EcoleDirecte si la session est active.
     */
    suspend fun setHomeworkDone(
        studentId: Long,
        homeworkId: Long,
        isDone: Boolean,
    ): Boolean {
        val token = currentToken ?: secureStorage.getAuthToken() ?: return false
        return runCatching {
            api.setHomeworkDone(
                token = token,
                studentId = studentId,
                homeworkId = homeworkId,
                isDone = isDone,
            )
        }.getOrDefault(false)
    }

    /**
     * Charge le cahier de textes (vue globale + détail des jours les plus pertinents)
     * avec reconnexion silencieuse automatique si le jeton EcoleDirecte a expiré.
     */
    @Throws(Exception::class)
    suspend fun refreshHomeworkWithAutoReLogin(
        studentId: Long,
        maxDaysToFetch: Int = 14,
    ): FetchHomeworkOutcome {
        val token = currentToken ?: secureStorage.getAuthToken()
        if (!token.isNullOrBlank()) {
            try {
                val payload = loadHomeworkDetails(token = token, studentId = studentId, maxDaysToFetch = maxDaysToFetch)
                return FetchHomeworkOutcome.Success(payload)
            } catch (e: CancellationException) {
                throw e
            } catch (e: EcoleDirecteApiException) {
                if (e.code != 520 && e.code != 525 && e.code != 401) {
                    return FetchHomeworkOutcome.Failure(e.message, requiresLogin = false)
                }
            } catch (e: Exception) {
                return FetchHomeworkOutcome.Failure(
                    e.message ?: "Erreur réseau lors du chargement du cahier de textes.",
                    requiresLogin = false,
                )
            }
        }

        val savedId = secureStorage.getIdentifier()
        val savedPassword = secureStorage.getPassword()
        if (savedId.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return FetchHomeworkOutcome.Failure("Session expirée. Veuillez vous reconnecter.", requiresLogin = true)
        }

        return when (val loginResult = login(savedId, savedPassword)) {
            is LoginResult.Authenticated -> {
                try {
                    val payload = loadHomeworkDetails(token = loginResult.token, studentId = studentId, maxDaysToFetch = maxDaysToFetch)
                    FetchHomeworkOutcome.Success(payload)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    FetchHomeworkOutcome.Failure(
                        e.message ?: "Erreur lors du chargement du cahier de textes.",
                        requiresLogin = false,
                    )
                }
            }

            is LoginResult.RequiresDoubleAuth -> FetchHomeworkOutcome.RequiresDoubleAuth(loginResult.challenge)

            is LoginResult.Failure -> FetchHomeworkOutcome.Failure(
                message = loginResult.message,
                requiresLogin = loginResult.code == 505,
            )
        }
    }

    /**
     * Charge en parallèle une liste explicite de dates (`YYYY-MM-DD`) pour explorer les séances passées.
     */
    @Throws(Exception::class)
    suspend fun fetchHomeworkDays(
        studentId: Long,
        isoDates: List<String>,
    ): List<HomeworkDay> {
        val token = currentToken ?: secureStorage.getAuthToken() ?: return emptyList()
        if (isoDates.isEmpty()) return emptyList()
        return coroutineScope {
            isoDates.map { date ->
                async {
                    runCatching {
                        api.fetchHomeworkDay(token = token, studentId = studentId, isoDate = date).first
                    }.getOrElse { err ->
                        if (err is CancellationException) throw err
                        null
                    }
                }
            }.awaitAll().filterNotNull().filter { it.entries.isNotEmpty() }.sortedBy { it.date }
        }
    }

    private suspend fun loadHomeworkDetails(
        token: String,
        studentId: Long,
        maxDaysToFetch: Int,
    ): HomeworkPayload {
        val overview = api.fetchHomeworkOverview(token = token, studentId = studentId)
        val allDates = overview.keys.sorted()
        // Prend les dates les plus récentes / à venir pour rester rapide et respectueux du serveur
        val datesToFetch = if (allDates.size > maxDaysToFetch) {
            allDates.takeLast(maxDaysToFetch)
        } else {
            allDates
        }

        val results = coroutineScope {
            datesToFetch.map { date ->
                async {
                    runCatching {
                        api.fetchHomeworkDay(token = token, studentId = studentId, isoDate = date)
                    }.getOrElse { err ->
                        if (err is CancellationException) throw err
                        null
                    }
                }
            }.awaitAll()
        }

        val days = mutableListOf<HomeworkDay>()
        val allKeys = linkedSetOf<String>()
        for (pair in results) {
            if (pair == null) continue
            allKeys.addAll(pair.second)
            if (pair.first.entries.isNotEmpty()) {
                days += pair.first
            }
        }
        return HomeworkPayload(
            days = days.sortedBy { it.date },
            availableDates = allDates,
            rawDetailKeys = allKeys.sorted(),
        )
    }

    fun exportAnonymizedNotesJson(
        student: StudentSummary,
        rawJson: String? = null,
    ): String {
        val source = rawJson
            ?: offlineCache.load(student.id)?.rawJson
            ?: DemoProfileProvider.createRawEnvelopeJson()
        return Anonymizer.anonymizeNotesJson(
            rawJson = source,
            studentIdToMask = student.id,
            knownNames = listOf(student.firstName, student.lastName),
        )
    }

    fun logout() {
        currentToken = null
        pendingDoubleAuthToken = null
        pendingPassword = null
        secureStorage.clearSession()
    }
}

package app.noted.client

import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.noted.client.components.SyncFeedback
import app.noted.client.theme.NotEdThemeId
import app.noted.client.theme.SubjectIconCatalog
import app.noted.client.theme.SubjectIconChoice
import app.noted.client.theme.SubjectPaletteColor
import app.noted.client.theme.SubjectPillDisplayMode
import app.noted.shared.api.EcoleDirecteApi
import app.noted.shared.domain.DiagnosticLogBuffer
import app.noted.shared.domain.calculator.AverageCalculator
import app.noted.shared.model.ComputedSubject
import app.noted.shared.model.DoubleAuthChallenge
import app.noted.shared.model.HomeworkDay
import app.noted.shared.model.HomeworkEntry
import app.noted.shared.model.HomeworkPayload
import app.noted.shared.model.LoginResult
import app.noted.shared.model.MailMessage
import app.noted.shared.model.MessageDetail
import app.noted.shared.model.MessagesPayload
import app.noted.shared.model.NotesPayloadDto
import app.noted.shared.model.PeriodDto
import app.noted.shared.model.PeriodSummary
import app.noted.shared.model.StudentSummary
import app.noted.shared.model.TimetablePayload
import app.noted.shared.repository.FetchHomeworkOutcome
import app.noted.shared.repository.FetchMessagesOutcome
import app.noted.shared.repository.FetchNotesOutcome
import app.noted.shared.repository.FetchTimetableOutcome
import app.noted.shared.repository.NotEdRepository
import app.noted.shared.storage.OfflineNotesCache
import app.noted.shared.storage.SecureStorage
import app.noted.shared.storage.createPlatformSecureSettings
import com.russhwolf.settings.Settings
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class AppTab(val label: String) {
    HOME("Accueil"),
    HOMEWORK("Devoirs"),
    MESSAGES("Messages"),
    NOTES("Notes"),
}

enum class EdtWeekParityMode(val rawValue: String, val label: String) {
    NUMBER("number", "Numéro"),
    A_ODD("aOdd", "A = Impair"),
    A_EVEN("aEven", "A = Pair");

    companion object {
        fun fromRaw(raw: String?): EdtWeekParityMode =
            entries.firstOrNull { it.rawValue == raw } ?: A_ODD
    }
}

data class MainUiState(
    val activeTheme: NotEdThemeId = NotEdThemeId.PAPER,
    val showNonSignificant: Boolean = true,
    val subjectPillMode: SubjectPillDisplayMode = SubjectPillDisplayMode.ICON_AND_TEXT,
    val edtWeekParityMode: EdtWeekParityMode = EdtWeekParityMode.A_ODD,
    val subjectOrder: List<String> = emptyList(),
    val subjectIconOverrides: Map<String, String> = emptyMap(),
    val subjectColorOverrides: Map<String, String> = emptyMap(),
    val hiddenPeriodCodes: Set<String> = emptySet(),
    val activeTab: AppTab = AppTab.HOME,
    val isSettingsOpen: Boolean = false,
    val isAuthenticated: Boolean = false,
    val isDemoMode: Boolean = false,
    val isBusy: Boolean = false,
    val isLoadingNotes: Boolean = false,
    val isLoadingHomework: Boolean = false,
    val isLoadingContent: Boolean = false,
    val isLoadingMessages: Boolean = false,
    val isLoadingTimetable: Boolean = false,
    val notesError: String? = null,
    val homeworkError: String? = null,
    val messagesError: String? = null,
    val timetableError: String? = null,
    val notesSyncFeedback: SyncFeedback? = null,
    val homeworkSyncFeedback: SyncFeedback? = null,
    val messagesSyncFeedback: SyncFeedback? = null,
    val timetableSyncFeedback: SyncFeedback? = null,
    val errorMessage: String? = null,
    val activeChallenge: DoubleAuthChallenge? = null,
    val students: List<StudentSummary> = emptyList(),
    val selectedStudent: StudentSummary? = null,
    val notesPayload: NotesPayloadDto? = null,
    val periods: List<PeriodDto> = emptyList(),
    val selectedPeriodCode: String? = null,
    val periodSummary: PeriodSummary? = null,
    val currentPeriodCodeForHome: String? = null,
    val homePeriodSummary: PeriodSummary? = null,
    val homeworkPayload: HomeworkPayload? = null,
    val pastContentDays: List<HomeworkDay> = emptyList(),
    val messagesPayload: MessagesPayload? = null,
    val selectedMessageFolderType: String = "received",
    val selectedMessageFolderId: Long = 0L,
    val messageDetailsCache: Map<Long, MessageDetail> = emptyMap(),
    val locallyReadMessageIds: Set<Long> = emptySet(),
    val timetablePayload: TimetablePayload? = null,
    val timetableByWeek: Map<String, TimetablePayload> = emptyMap(),
    val localDoneOverrides: Map<String, Boolean> = emptyMap(),
)

class MainViewModel : ViewModel() {

    private val api = EcoleDirecteApi()
    private val secureStorage = SecureStorage(createPlatformSecureSettings("app.noted.client"))
    private val prefs = Settings()
    private val offlineCache = OfflineNotesCache(prefs)
    private val repository = NotEdRepository(
        api = api,
        secureStorage = secureStorage,
        offlineCache = offlineCache,
    )

    private val isoFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val clockFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private var oldestContentCursor: LocalDate = LocalDate.now().minusDays(1)
    private val inFlightTimetableWeeks = mutableSetOf<String>()
    private var notesFeedbackJob: Job? = null
    private var homeworkFeedbackJob: Job? = null
    private var messagesFeedbackJob: Job? = null
    private var timetableFeedbackJob: Job? = null

    private fun currentTimeLabel(): String = LocalTime.now().format(clockFormatter)

    private fun showNotesFeedback(feedback: SyncFeedback) {
        notesFeedbackJob?.cancel()
        _uiState.update { it.copy(notesSyncFeedback = feedback) }
        notesFeedbackJob = viewModelScope.launch {
            delay(2400L)
            _uiState.update { it.copy(notesSyncFeedback = null) }
        }
    }

    private fun showHomeworkFeedback(feedback: SyncFeedback, autoHide: Boolean = true) {
        homeworkFeedbackJob?.cancel()
        _uiState.update { it.copy(homeworkSyncFeedback = feedback) }
        if (autoHide) {
            homeworkFeedbackJob = viewModelScope.launch {
                delay(2400L)
                _uiState.update { it.copy(homeworkSyncFeedback = null) }
            }
        }
    }

    private fun showMessagesFeedback(feedback: SyncFeedback) {
        messagesFeedbackJob?.cancel()
        _uiState.update { it.copy(messagesSyncFeedback = feedback) }
        messagesFeedbackJob = viewModelScope.launch {
            delay(2400L)
            _uiState.update { it.copy(messagesSyncFeedback = null) }
        }
    }

    private fun showTimetableFeedback(feedback: SyncFeedback) {
        timetableFeedbackJob?.cancel()
        _uiState.update { it.copy(timetableSyncFeedback = feedback) }
        timetableFeedbackJob = viewModelScope.launch {
            delay(2400L)
            _uiState.update { it.copy(timetableSyncFeedback = null) }
        }
    }

    private val _uiState = MutableStateFlow(
        MainUiState(
            activeTheme = NotEdThemeId.fromRaw(prefs.getStringOrNull(KEY_THEME)),
            showNonSignificant = prefs.getBoolean(KEY_SHOW_NON_SIG, true),
            subjectPillMode = SubjectPillDisplayMode.fromRaw(prefs.getStringOrNull(KEY_PILL_MODE)),
            edtWeekParityMode = EdtWeekParityMode.fromRaw(prefs.getStringOrNull(KEY_EDT_PARITY)),
            subjectOrder = loadStringList(KEY_SUBJECT_ORDER),
            subjectIconOverrides = loadStringMap(KEY_SUBJECT_ICONS),
            subjectColorOverrides = loadStringMap(KEY_SUBJECT_COLORS),
            hiddenPeriodCodes = loadStringList(KEY_HIDDEN_PERIODS).toSet(),
        ),
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        restoreSessionIfPossible()
    }

    // --- Préférences ---

    fun selectTheme(themeId: NotEdThemeId) {
        prefs.putString(KEY_THEME, themeId.rawValue)
        _uiState.update { it.copy(activeTheme = themeId) }
    }

    fun setShowNonSignificant(show: Boolean) {
        prefs.putBoolean(KEY_SHOW_NON_SIG, show)
        _uiState.update { it.copy(showNonSignificant = show) }
    }

    fun setSubjectPillMode(mode: SubjectPillDisplayMode) {
        prefs.putString(KEY_PILL_MODE, mode.rawValue)
        _uiState.update { it.copy(subjectPillMode = mode) }
    }

    fun setEdtWeekParityMode(mode: EdtWeekParityMode) {
        prefs.putString(KEY_EDT_PARITY, mode.rawValue)
        _uiState.update { it.copy(edtWeekParityMode = mode) }
    }

    fun togglePeriodVisibility(code: String) {
        val current = _uiState.value.hiddenPeriodCodes
        val next = if (code in current) current - code else current + code
        saveStringList(KEY_HIDDEN_PERIODS, next.toList())
        _uiState.update { it.copy(hiddenPeriodCodes = next) }
        val payload = _uiState.value.notesPayload ?: return
        applyNotes(payload)
    }

    fun visiblePeriods(payload: NotesPayloadDto? = _uiState.value.notesPayload, hidden: Set<String> = _uiState.value.hiddenPeriodCodes): List<PeriodDto> {
        if (payload == null) return emptyList()
        val all = AverageCalculator.selectablePeriods(payload)
        return all.filter { it.codePeriode !in hidden }.ifEmpty { all }
    }

    fun subjectIcon(code: String, name: String): SubjectIconChoice {
        val override = _uiState.value.subjectIconOverrides[code]
        if (override != null) {
            SubjectIconChoice.fromStorage(override)?.let { return it }
        }
        return SubjectIconCatalog.defaultIcon(code, name)
    }

    fun subjectColor(code: String, name: String): SubjectPaletteColor {
        val override = _uiState.value.subjectColorOverrides[code]
        if (override != null) {
            SubjectIconCatalog.color(override)?.let { return it }
        }
        return SubjectIconCatalog.defaultColor(code, name)
    }

    fun sortedSubjects(subjects: List<ComputedSubject> = _uiState.value.periodSummary?.subjects.orEmpty()): List<ComputedSubject> {
        val order = _uiState.value.subjectOrder
        if (order.isEmpty()) return subjects
        val indexByCode = order.withIndex().associate { it.value to it.index }
        return subjects.sortedWith(compareBy({ indexByCode[it.code] ?: Int.MAX_VALUE }, { it.name }))
    }

    fun moveSubject(code: String, delta: Int) {
        val currentCodes = sortedSubjects().map { it.code }.toMutableList()
        val idx = currentCodes.indexOf(code)
        val target = idx + delta
        if (idx < 0 || target !in currentCodes.indices) return
        val item = currentCodes.removeAt(idx)
        currentCodes.add(target, item)
        saveStringList(KEY_SUBJECT_ORDER, currentCodes)
        _uiState.update { it.copy(subjectOrder = currentCodes) }
    }

    fun sortSubjectsAlphabetically() {
        val codes = sortedSubjects().sortedBy { it.name.lowercase() }.map { it.code }
        saveStringList(KEY_SUBJECT_ORDER, codes)
        _uiState.update { it.copy(subjectOrder = codes) }
    }

    fun sortSubjectsByCoefficientDescending() {
        val codes = sortedSubjects()
            .sortedWith(compareByDescending<ComputedSubject> { it.coefficient }.thenBy { it.name.lowercase() })
            .map { it.code }
        saveStringList(KEY_SUBJECT_ORDER, codes)
        _uiState.update { it.copy(subjectOrder = codes) }
    }

    fun resolveSubject(rawSenderName: String): Pair<String, String>? {
        val targetTokens = normalizedPersonTokens(rawSenderName)
        if (targetTokens.isEmpty()) return null
        val state = _uiState.value

        state.notesPayload?.periodes.orEmpty().forEach { period ->
            period.ensembleMatieres?.disciplines.orEmpty().forEach { discipline ->
                discipline.professeurs.forEach { teacher ->
                    if (personTokensMatch(targetTokens, normalizedPersonTokens(teacher.nom))) {
                        val code = discipline.codeMatiere.ifBlank { discipline.discipline }
                        val name = discipline.discipline.ifBlank { code }
                        return code to name
                    }
                }
            }
        }
        val allDays = state.homeworkPayload?.days.orEmpty() + state.pastContentDays
        allDays.forEach { day ->
            day.entries.forEach { entry ->
                if (entry.teacherName.isNotBlank() && personTokensMatch(targetTokens, normalizedPersonTokens(entry.teacherName))) {
                    val code = entry.subjectCode.ifBlank { entry.subjectName }
                    val name = entry.subjectName.ifBlank { code }
                    return code to name
                }
            }
        }
        state.timetablePayload?.slots.orEmpty().forEach { slot ->
            if (slot.teacherName.isNotBlank() && personTokensMatch(targetTokens, normalizedPersonTokens(slot.teacherName))) {
                val code = slot.subjectCode.ifBlank { slot.subjectName }
                val name = slot.subjectName.ifBlank { code }
                if (code.isNotBlank()) return code to name
            }
        }
        return null
    }

    private fun normalizedPersonTokens(raw: String): Set<String> {
        val normalized = java.text.Normalizer.normalize(raw.lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z\\s-]"), " ")
        val ignored = setOf("m", "mr", "mme", "mlle", "monsieur", "madame", "prof", "professeur", "de", "la", "le", "du", "des")
        return normalized.split(Regex("[\\s-]+"))
            .map { it.trim() }
            .filter { it.length >= 2 && it !in ignored }
            .toSet()
    }

    private fun personTokensMatch(a: Set<String>, b: Set<String>): Boolean {
        if (a.isEmpty() || b.isEmpty()) return false
        val overlap = a.intersect(b).size
        return overlap >= minOf(2, a.size, b.size) && overlap >= 1
    }

    fun setSubjectIcon(code: String, choice: SubjectIconChoice) {
        val next = _uiState.value.subjectIconOverrides + (code to choice.storageValue)
        saveStringMap(KEY_SUBJECT_ICONS, next)
        _uiState.update { it.copy(subjectIconOverrides = next) }
    }

    fun setSubjectColor(code: String, colorId: String) {
        val next = _uiState.value.subjectColorOverrides + (code to colorId)
        saveStringMap(KEY_SUBJECT_COLORS, next)
        _uiState.update { it.copy(subjectColorOverrides = next) }
    }

    fun resetSubjectStyle(code: String) {
        val nextIcons = _uiState.value.subjectIconOverrides - code
        val nextColors = _uiState.value.subjectColorOverrides - code
        saveStringMap(KEY_SUBJECT_ICONS, nextIcons)
        saveStringMap(KEY_SUBJECT_COLORS, nextColors)
        _uiState.update { it.copy(subjectIconOverrides = nextIcons, subjectColorOverrides = nextColors) }
    }

    // --- Navigation ---

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun setSettingsOpen(open: Boolean) {
        _uiState.update { it.copy(isSettingsOpen = open) }
    }

    fun selectStudent(student: StudentSummary) {
        if (!_uiState.value.isDemoMode) {
            repository.saveSelectedStudentId(student.id)
        }
        inFlightTimetableWeeks.clear()
        _uiState.update {
            it.copy(
                selectedStudent = student,
                selectedPeriodCode = null,
                periodSummary = null,
                currentPeriodCodeForHome = null,
                homePeriodSummary = null,
                homeworkPayload = null,
                messagesPayload = null,
                timetablePayload = null,
                notesError = null,
                homeworkError = null,
                messagesError = null,
                timetableError = null,
                notesSyncFeedback = null,
                homeworkSyncFeedback = null,
                messagesSyncFeedback = null,
                timetableSyncFeedback = null,
                pastContentDays = emptyList(),
                timetableByWeek = emptyMap(),
            )
        }
        oldestContentCursor = LocalDate.now().minusDays(1)
        refreshAll()
    }

    // --- Auth ---

    private fun restoreSessionIfPossible() {
        val session = repository.getStoredSession() ?: return
        val students = session.students
        val selected = students.firstOrNull { it.id == session.selectedStudentId } ?: students.firstOrNull() ?: return
        val cached = repository.loadCachedNotes(selected.id)
        _uiState.update {
            it.copy(
                isAuthenticated = true,
                isDemoMode = false,
                students = students,
                selectedStudent = selected,
            )
        }
        if (cached != null) applyNotes(cached.payload)
        refreshAll()
    }

    fun login(identifier: String, password: String) {
        val trimmedId = identifier.trim()
        if (trimmedId.isEmpty() || password.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Renseigne ton identifiant et ton mot de passe.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            val result = runCatching { repository.login(trimmedId, password) }
                .getOrElse { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message ?: "Erreur réseau.") }
                    return@launch
                }
            handleLoginResult(result)
        }
    }

    fun submitDoubleAuth(proposition: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            val result = runCatching { repository.confirmDoubleAuthAndLogin(proposition) }
                .getOrElse { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message ?: "Erreur réseau.") }
                    return@launch
                }
            handleLoginResult(result)
        }
    }

    fun dismissDoubleAuth() {
        _uiState.update { it.copy(activeChallenge = null, isBusy = false) }
    }

    private fun handleLoginResult(result: LoginResult) {
        when (result) {
            is LoginResult.Authenticated -> {
                val student = result.students.firstOrNull()
                if (student == null) {
                    _uiState.update { it.copy(isBusy = false, errorMessage = "Aucun élève trouvé sur ce compte.") }
                    return
                }
                _uiState.update {
                    it.copy(
                        isAuthenticated = true,
                        isDemoMode = false,
                        isBusy = false,
                        errorMessage = null,
                        activeChallenge = null,
                        students = result.students,
                        selectedStudent = student,
                        activeTab = AppTab.HOME,
                    )
                }
                refreshAll()
            }
            is LoginResult.RequiresDoubleAuth -> {
                _uiState.update {
                    it.copy(isBusy = false, activeChallenge = result.challenge, errorMessage = null)
                }
            }
            is LoginResult.Failure -> {
                _uiState.update {
                    it.copy(isBusy = false, activeChallenge = null, errorMessage = result.message)
                }
            }
        }
    }

    fun startDemo() {
        val nowMillis = System.currentTimeMillis()
        val today = LocalDate.now()
        val todayIso = today.format(isoFormatter)
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val friday = monday.plusDays(4)

        val demoNotes = repository.loadDemoNotes(nowMillis)
        val demoHomework = repository.loadDemoHomework(todayIso)
        val demoMessages = repository.loadDemoMessages(folderType = "received", todayIso = todayIso)
        val mondayIso = monday.format(isoFormatter)
        val fridayIso = friday.format(isoFormatter)
        val demoTimetable = repository.loadDemoTimetable(
            mondayIso = mondayIso,
            fridayIso = fridayIso,
        )
        val prevMon = monday.minusWeeks(1)
        val nextMon = monday.plusWeeks(1)
        val demoWeeks = mapOf(
            prevMon.format(isoFormatter) to repository.loadDemoTimetable(prevMon.format(isoFormatter), prevMon.plusDays(4).format(isoFormatter)),
            mondayIso to demoTimetable,
            nextMon.format(isoFormatter) to repository.loadDemoTimetable(nextMon.format(isoFormatter), nextMon.plusDays(4).format(isoFormatter)),
        )
        val demoStudent = StudentSummary(
            id = 999999L,
            firstName = "Camille",
            lastName = "Dupont",
            className = "3ème B",
            classCode = "3B",
            schoolName = "Collège Jean Moulin (Démo)",
        )
        val contentDays = demoHomework.days.mapNotNull { day ->
            val items = day.entries.filter { it.hasSessionContent }
            if (items.isEmpty()) null else HomeworkDay(day.date, items)
        }

        _uiState.update {
            it.copy(
                isAuthenticated = true,
                isDemoMode = true,
                isBusy = false,
                errorMessage = null,
                activeChallenge = null,
                students = listOf(demoStudent),
                selectedStudent = demoStudent,
                homeworkPayload = demoHomework,
                pastContentDays = contentDays,
                messagesPayload = demoMessages,
                selectedMessageFolderType = "received",
                selectedMessageFolderId = 0L,
                messageDetailsCache = emptyMap(),
                locallyReadMessageIds = emptySet(),
                timetablePayload = demoTimetable,
                timetableByWeek = demoWeeks,
                localDoneOverrides = emptyMap(),
                activeTab = AppTab.HOME,
            )
        }
        applyNotes(demoNotes.payload)
    }

    fun refreshAll() {
        val state = _uiState.value
        val student = state.selectedStudent ?: return
        if (state.isDemoMode) {
            viewModelScope.launch {
                _uiState.update {
                    it.copy(
                        isLoadingNotes = true,
                        isLoadingHomework = true,
                        isLoadingMessages = true,
                        isLoadingTimetable = true,
                        notesError = null,
                        homeworkError = null,
                        messagesError = null,
                        timetableError = null,
                    )
                }
                delay(350L)
                _uiState.update {
                    it.copy(
                        isLoadingNotes = false,
                        isLoadingHomework = false,
                        isLoadingMessages = false,
                        isLoadingTimetable = false,
                    )
                }
                val t = currentTimeLabel()
                showNotesFeedback(SyncFeedback.Refreshed(t))
                showHomeworkFeedback(SyncFeedback.Refreshed(t))
                showMessagesFeedback(SyncFeedback.Refreshed(t))
                showTimetableFeedback(SyncFeedback.Refreshed(t))
            }
            return
        }
        val today = LocalDate.now()
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).format(isoFormatter)
        val friday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusDays(4).format(isoFormatter)

        refreshNotes()
        refreshHomework()
        refreshMessages()
        loadTimetableWeek(monday, friday, showFeedback = false)
    }

    fun refreshNotes() {
        val state = _uiState.value
        val student = state.selectedStudent ?: return
        if (state.isLoadingNotes) return
        if (state.isDemoMode) {
            viewModelScope.launch {
                _uiState.update { it.copy(isLoadingNotes = true, notesError = null) }
                delay(350L)
                _uiState.update { it.copy(isLoadingNotes = false) }
                showNotesFeedback(SyncFeedback.Refreshed(currentTimeLabel()))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingNotes = true, notesError = null) }
            when (val notesOutcome = runCatching {
                repository.refreshNotesWithAutoReLogin(student.id, System.currentTimeMillis())
            }.getOrNull()) {
                is FetchNotesOutcome.Success -> {
                    applyNotes(notesOutcome.entry.payload)
                    _uiState.update { it.copy(isLoadingNotes = false, notesError = null) }
                    showNotesFeedback(SyncFeedback.Refreshed(currentTimeLabel()))
                }
                is FetchNotesOutcome.RequiresDoubleAuth -> {
                    _uiState.update { it.copy(isLoadingNotes = false, activeChallenge = notesOutcome.challenge) }
                }
                is FetchNotesOutcome.Failure -> {
                    _uiState.update { it.copy(isLoadingNotes = false, notesError = notesOutcome.message) }
                    showNotesFeedback(SyncFeedback.RefreshFailed)
                }
                null -> {
                    _uiState.update { it.copy(isLoadingNotes = false, notesError = "Connexion impossible") }
                    showNotesFeedback(SyncFeedback.RefreshFailed)
                }
            }
        }
    }

    fun refreshHomework() {
        val state = _uiState.value
        val student = state.selectedStudent ?: return
        if (state.isLoadingHomework) return
        if (state.isDemoMode) {
            viewModelScope.launch {
                _uiState.update { it.copy(isLoadingHomework = true, homeworkError = null) }
                delay(350L)
                _uiState.update { it.copy(isLoadingHomework = false) }
                showHomeworkFeedback(SyncFeedback.Refreshed(currentTimeLabel()))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingHomework = true, homeworkError = null) }
            when (val hwOutcome = runCatching {
                repository.refreshHomeworkWithAutoReLogin(student.id)
            }.getOrNull()) {
                is FetchHomeworkOutcome.Success -> {
                    _uiState.update { it.copy(homeworkPayload = hwOutcome.payload, isLoadingHomework = false, homeworkError = null) }
                    showHomeworkFeedback(SyncFeedback.Refreshed(currentTimeLabel()))
                }
                is FetchHomeworkOutcome.RequiresDoubleAuth -> {
                    _uiState.update { it.copy(isLoadingHomework = false, activeChallenge = hwOutcome.challenge) }
                }
                is FetchHomeworkOutcome.Failure -> {
                    _uiState.update { it.copy(isLoadingHomework = false, homeworkError = hwOutcome.message) }
                    showHomeworkFeedback(SyncFeedback.RefreshFailed)
                }
                null -> {
                    _uiState.update { it.copy(isLoadingHomework = false, homeworkError = "Connexion impossible") }
                    showHomeworkFeedback(SyncFeedback.RefreshFailed)
                }
            }
        }
    }

    fun refreshMessages() {
        val state = _uiState.value
        val student = state.selectedStudent ?: return
        if (state.isLoadingMessages) return
        if (state.isDemoMode) {
            viewModelScope.launch {
                _uiState.update { it.copy(isLoadingMessages = true, messagesError = null) }
                delay(350L)
                _uiState.update { it.copy(isLoadingMessages = false) }
                showMessagesFeedback(SyncFeedback.Refreshed(currentTimeLabel()))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMessages = true, messagesError = null) }
            when (val msgOutcome = runCatching {
                repository.refreshMessagesWithAutoReLogin(
                    fallbackStudentId = student.id,
                    folderType = state.selectedMessageFolderType,
                    folderId = state.selectedMessageFolderId,
                )
            }.getOrNull()) {
                is FetchMessagesOutcome.Success -> {
                    _uiState.update { it.copy(messagesPayload = msgOutcome.payload, isLoadingMessages = false, messagesError = null) }
                    showMessagesFeedback(SyncFeedback.Refreshed(currentTimeLabel()))
                }
                is FetchMessagesOutcome.RequiresDoubleAuth -> {
                    _uiState.update { it.copy(isLoadingMessages = false, activeChallenge = msgOutcome.challenge) }
                }
                is FetchMessagesOutcome.Failure -> {
                    _uiState.update { it.copy(isLoadingMessages = false, messagesError = msgOutcome.message) }
                    showMessagesFeedback(SyncFeedback.RefreshFailed)
                }
                null -> {
                    _uiState.update { it.copy(isLoadingMessages = false, messagesError = "Connexion impossible") }
                    showMessagesFeedback(SyncFeedback.RefreshFailed)
                }
            }
        }
    }

    fun selectPeriod(periodCode: String) {
        val payload = _uiState.value.notesPayload ?: return
        val included = visiblePeriods(payload).map { it.codePeriode }.toSet()
        val summary = AverageCalculator.computePeriod(
            payload = payload,
            periodCode = periodCode,
            includedPeriodCodes = included,
        )
        _uiState.update { it.copy(selectedPeriodCode = periodCode, periodSummary = summary) }
    }

    fun loadTimetableWeek(mondayIso: String, fridayIso: String, showFeedback: Boolean = false) {
        val state = _uiState.value
        val student = state.selectedStudent ?: return
        if (state.isDemoMode) {
            if (showFeedback) {
                viewModelScope.launch {
                    _uiState.update { it.copy(isLoadingTimetable = true, timetableError = null) }
                    delay(350L)
                    val cached = state.timetableByWeek[mondayIso] ?: repository.loadDemoTimetable(mondayIso, fridayIso)
                    _uiState.update {
                        it.copy(
                            timetablePayload = cached,
                            timetableByWeek = it.timetableByWeek + (mondayIso to cached),
                            isLoadingTimetable = false,
                        )
                    }
                    showTimetableFeedback(SyncFeedback.Refreshed(currentTimeLabel()))
                }
            } else {
                val cached = state.timetableByWeek[mondayIso] ?: repository.loadDemoTimetable(mondayIso, fridayIso)
                _uiState.update {
                    it.copy(
                        timetablePayload = cached,
                        timetableByWeek = it.timetableByWeek + (mondayIso to cached),
                    )
                }
            }
            return
        }
        state.timetableByWeek[mondayIso]?.let { cached ->
            _uiState.update { it.copy(timetablePayload = cached) }
        }
        if (!inFlightTimetableWeeks.add(mondayIso)) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingTimetable = true, timetableError = null) }
            try {
                when (val outcome = runCatching {
                    repository.refreshTimetableWithAutoReLogin(student.id, mondayIso, fridayIso)
                }.getOrNull()) {
                    is FetchTimetableOutcome.Success -> {
                        _uiState.update {
                            it.copy(
                                timetablePayload = outcome.payload,
                                timetableByWeek = it.timetableByWeek + (mondayIso to outcome.payload),
                                timetableError = null,
                            )
                        }
                        if (showFeedback) showTimetableFeedback(SyncFeedback.Refreshed(currentTimeLabel()))
                    }
                    is FetchTimetableOutcome.RequiresDoubleAuth -> {
                        _uiState.update { it.copy(activeChallenge = outcome.challenge) }
                    }
                    is FetchTimetableOutcome.Failure -> {
                        _uiState.update { it.copy(timetableError = outcome.message) }
                        if (showFeedback) showTimetableFeedback(SyncFeedback.RefreshFailed)
                    }
                    null -> {
                        _uiState.update { it.copy(timetableError = "Connexion impossible") }
                        if (showFeedback) showTimetableFeedback(SyncFeedback.RefreshFailed)
                    }
                }
            } finally {
                inFlightTimetableWeeks.remove(mondayIso)
                _uiState.update { it.copy(isLoadingTimetable = inFlightTimetableWeeks.isNotEmpty()) }
            }
        }
    }

    /** Précharge discrètement une semaine voisine (ex. dès jeudi pour Ven -> Lun instantané). */
    fun prefetchTimetableWeek(mondayIso: String, fridayIso: String) {
        val state = _uiState.value
        if (state.timetableByWeek.containsKey(mondayIso)) return
        val student = state.selectedStudent ?: return
        if (state.isDemoMode) {
            val demo = repository.loadDemoTimetable(mondayIso, fridayIso)
            _uiState.update { it.copy(timetableByWeek = it.timetableByWeek + (mondayIso to demo)) }
            return
        }
        if (!inFlightTimetableWeeks.add(mondayIso)) return
        viewModelScope.launch {
            try {
                val outcome = runCatching {
                    repository.refreshTimetableWithAutoReLogin(student.id, mondayIso, fridayIso)
                }.getOrNull()
                if (outcome is FetchTimetableOutcome.Success) {
                    _uiState.update { it.copy(timetableByWeek = it.timetableByWeek + (mondayIso to outcome.payload)) }
                }
            } finally {
                inFlightTimetableWeeks.remove(mondayIso)
            }
        }
    }

    // --- Devoirs & Contenu ---

    fun isHomeworkDone(entry: HomeworkEntry): Boolean =
        _uiState.value.localDoneOverrides[entry.id] ?: entry.isDone

    fun toggleHomeworkDone(entry: HomeworkEntry) {
        val nextDone = !isHomeworkDone(entry)
        _uiState.update {
            it.copy(localDoneOverrides = it.localDoneOverrides + (entry.id to nextDone))
        }
        val student = _uiState.value.selectedStudent ?: return
        val homeworkId = entry.homeworkId
        if (_uiState.value.isDemoMode || homeworkId == null) {
            showHomeworkFeedback(SyncFeedback.SavedLocalOnly)
            return
        }

        showHomeworkFeedback(SyncFeedback.Sending, autoHide = false)
        viewModelScope.launch {
            val result = runCatching {
                repository.setHomeworkDone(
                    studentId = student.id,
                    homeworkId = homeworkId,
                    isDone = nextDone,
                )
            }
            if (result.getOrNull() == true) {
                showHomeworkFeedback(SyncFeedback.SavedRemote)
            } else {
                showHomeworkFeedback(SyncFeedback.SavedLocalOnly)
            }
        }
    }

    fun loadMoreContentDays() {
        val state = _uiState.value
        if (state.isDemoMode || state.isLoadingContent) return
        val student = state.selectedStudent ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingContent = true) }
            val existing = state.pastContentDays.associateBy { it.date }.toMutableMap()
            var cursor = oldestContentCursor
            var found = 0
            repeat(5) {
                if (found >= 3) return@repeat
                val batch = mutableListOf<String>()
                repeat(4) {
                    batch += cursor.format(isoFormatter)
                    cursor = cursor.minusDays(1)
                }
                val days = runCatching { repository.fetchHomeworkDays(student.id, batch) }.getOrNull().orEmpty()
                days.forEach { day ->
                    val contentOnly = day.entries.filter { it.hasSessionContent }
                    if (contentOnly.isNotEmpty()) {
                        existing[day.date] = HomeworkDay(day.date, contentOnly)
                        found++
                    }
                }
            }
            oldestContentCursor = cursor
            _uiState.update {
                it.copy(
                    isLoadingContent = false,
                    pastContentDays = existing.values.sortedByDescending { d -> d.date },
                )
            }
        }
    }

    // --- Messagerie ---

    fun selectMessageFolder(folderType: String, folderId: Long = 0L) {
        val state = _uiState.value
        _uiState.update {
            it.copy(selectedMessageFolderType = folderType, selectedMessageFolderId = folderId)
        }
        if (state.isDemoMode) {
            val todayIso = LocalDate.now().format(isoFormatter)
            _uiState.update {
                it.copy(
                    messagesPayload = repository.loadDemoMessages(folderType, folderId, todayIso),
                )
            }
            return
        }
        val student = state.selectedStudent ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMessages = true) }
            when (val outcome = runCatching {
                repository.refreshMessagesWithAutoReLogin(student.id, folderType, folderId)
            }.getOrNull()) {
                is FetchMessagesOutcome.Success -> _uiState.update { it.copy(messagesPayload = outcome.payload) }
                else -> Unit
            }
            _uiState.update { it.copy(isLoadingMessages = false) }
        }
    }

    fun isMessageRead(msg: MailMessage): Boolean =
        msg.isRead || msg.id in _uiState.value.locallyReadMessageIds

    fun markMessageReadLocally(msg: MailMessage) {
        _uiState.update { it.copy(locallyReadMessageIds = it.locallyReadMessageIds + msg.id) }
    }

    suspend fun loadMessageDetail(msg: MailMessage): MessageDetail? {
        markMessageReadLocally(msg)
        _uiState.value.messageDetailsCache[msg.id]?.let { return it }
        if (_uiState.value.isDemoMode) {
            val detail = MessageDetail(id = msg.id, contentText = msg.contentText, isRead = true, attachments = msg.attachments)
            _uiState.update { it.copy(messageDetailsCache = it.messageDetailsCache + (msg.id to detail)) }
            return detail
        }
        val student = _uiState.value.selectedStudent ?: return null
        val fetched = runCatching {
            repository.fetchMessageDetail(
                fallbackStudentId = student.id,
                messageId = msg.id,
                isSentFolder = _uiState.value.selectedMessageFolderType == "sent",
            )
        }.getOrNull()
        if (fetched != null) {
            _uiState.update { it.copy(messageDetailsCache = it.messageDetailsCache + (msg.id to fetched)) }
        }
        return fetched
    }

    suspend fun downloadAttachmentToCache(context: Context, fileId: Long, fileType: String, fileName: String): File? {
        if (_uiState.value.isDemoMode) return null
        val bytes = runCatching {
            repository.downloadAttachment(fileId = fileId, fileType = fileType)
        }.getOrNull() ?: return null
        return withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "attachments").apply { mkdirs() }
            val safe = fileName.replace(Regex("[/:\\\\?%*|\"<>]"), "_").ifBlank { "document_$fileId" }
            val out = File(dir, safe)
            out.writeBytes(bytes)
            out
        }
    }

    // --- Rapport d'incident anonymisé (Google Form identique à iOS) ---

    fun buildBugReportJson(context: String, userNote: String = "", errorMessage: String? = null): String {
        val state = _uiState.value
        val events = DiagnosticLogBuffer.snapshot()
        return JSONObject().apply {
            put("app", "notED")
            put("platform", "Android")
            put("appVersion", "1.0 (1)")
            put("osVersion", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            put("device", "${Build.MANUFACTURER} ${Build.MODEL}")
            put("accountType", if (state.isDemoMode) "demo" else "eleve")
            put("context", context)
            put("timestamp", Instant.now().toString())
            put("recentEvents", JSONArray(events))
            userNote.trim().takeIf { it.isNotEmpty() }?.let { put("userNote", it.take(400)) }
            errorMessage?.takeIf { it.isNotEmpty() }?.let { put("errorMessage", it.take(300)) }
        }.toString(2)
    }

    suspend fun sendBugReport(context: String, jsonReport: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val formUrl = "https://docs.google.com/forms/d/e/1FAIpQLSenK8Ia58LQRm2PV_AiECx-rpiIlSV1zcqE2Wo9Bc-NhU74lA/formResponse"
            val versionSummary = "Android ${Build.VERSION.RELEASE} · v1.0 (1)"
            val params = listOf(
                "entry.2119693144" to "notED",
                "entry.389620985" to versionSummary,
                "entry.1030968637" to context,
                "entry.88451241" to jsonReport,
            ).joinToString("&") { (k, v) ->
                "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
            }
            val conn = (URL(formUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
            }
            conn.outputStream.use { it.write(params.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            conn.disconnect()
            if (code !in 200..399) error("HTTP $code")
        }
    }

    // --- Compteurs ---

    fun pendingHomeworkCount(): Int =
        _uiState.value.homeworkPayload?.days.orEmpty()
            .flatMap { it.entries }
            .count { it.hasHomework && !isHomeworkDone(it) }

    fun unreadMessagesCount(): Int {
        val state = _uiState.value
        val payload = state.messagesPayload ?: return 0
        if (state.selectedMessageFolderType == "received") {
            return payload.messages.count { !isMessageRead(it) }
        }
        return payload.unreadCount
    }

    fun diagnosticSnapshot(): String {
        val events = DiagnosticLogBuffer.snapshot()
        return if (events.isEmpty()) "Aucun événement réseau enregistré." else events.joinToString("\n")
    }

    fun logout() {
        if (!_uiState.value.isDemoMode) {
            repository.logout()
        }
        _uiState.update {
            MainUiState(
                activeTheme = it.activeTheme,
                showNonSignificant = it.showNonSignificant,
                subjectPillMode = it.subjectPillMode,
                edtWeekParityMode = it.edtWeekParityMode,
                subjectOrder = it.subjectOrder,
                subjectIconOverrides = it.subjectIconOverrides,
                subjectColorOverrides = it.subjectColorOverrides,
                hiddenPeriodCodes = it.hiddenPeriodCodes,
            )
        }
    }

    private fun detectActivePeriodCode(visible: List<PeriodDto>): String? {
        val today = LocalDate.now().format(isoFormatter)
        return visible
            .mapNotNull { period ->
                val start = period.dateDebut.trim().take(10)
                val end = period.dateFin.trim().take(10)
                if (start.length == 10 && end.length == 10 && start <= today && today <= end) {
                    period.codePeriode to start
                } else {
                    null
                }
            }
            .maxByOrNull { it.second }
            ?.first
    }

    private fun applyNotes(payload: NotesPayloadDto) {
        val allPeriods = AverageCalculator.selectablePeriods(payload)
        val visible = visiblePeriods(payload, _uiState.value.hiddenPeriodCodes)
        val included = visible.map { it.codePeriode }.toSet()
        val comparison = AverageCalculator.computePeriodComparison(
            payload = payload,
            includedPeriodCodes = included.ifEmpty { null },
        )
        val homeCode = detectActivePeriodCode(visible)
            ?: comparison.lastOrNull()?.periodCode
            ?: visible.firstOrNull()?.codePeriode
            ?: AverageCalculator.ANNUAL_PERIOD_CODE
        val homeSummary = AverageCalculator.computePeriod(
            payload = payload,
            periodCode = homeCode,
            includedPeriodCodes = included,
        )

        val currentCode = _uiState.value.selectedPeriodCode
        val chosenCode = when {
            currentCode == AverageCalculator.ANNUAL_PERIOD_CODE && visible.size >= 2 -> currentCode
            visible.any { it.codePeriode == currentCode } -> currentCode!!
            else -> homeCode
        }
        val summary = if (chosenCode == homeCode) {
            homeSummary
        } else {
            AverageCalculator.computePeriod(
                payload = payload,
                periodCode = chosenCode,
                includedPeriodCodes = included,
            )
        }
        _uiState.update {
            it.copy(
                notesPayload = payload,
                periods = allPeriods,
                selectedPeriodCode = chosenCode,
                periodSummary = summary,
                currentPeriodCodeForHome = homeCode,
                homePeriodSummary = homeSummary,
            )
        }
    }

    private fun loadStringList(key: String): List<String> {
        val raw = prefs.getStringOrNull(key) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.getString(it) }
        }.getOrDefault(emptyList())
    }

    private fun saveStringList(key: String, list: List<String>) {
        prefs.putString(key, JSONArray(list).toString())
    }

    private fun loadStringMap(key: String): Map<String, String> {
        val raw = prefs.getStringOrNull(key) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { k -> put(k, obj.getString(k)) }
            }
        }.getOrDefault(emptyMap())
    }

    private fun saveStringMap(key: String, map: Map<String, String>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs.putString(key, obj.toString())
    }

    private companion object {
        const val KEY_THEME = "noted.android.theme"
        const val KEY_SHOW_NON_SIG = "noted.android.show_non_sig"
        const val KEY_PILL_MODE = "noted.android.pill_mode"
        const val KEY_EDT_PARITY = "noted.android.edt_parity"
        const val KEY_SUBJECT_ORDER = "noted.android.subject_order"
        const val KEY_SUBJECT_ICONS = "noted.android.subject_icons"
        const val KEY_SUBJECT_COLORS = "noted.android.subject_colors"
        const val KEY_HIDDEN_PERIODS = "noted.android.hidden_periods"
    }
}

package app.noted.client

import android.app.Activity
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
import app.noted.shared.demo.DemoProfileProvider
import app.noted.shared.domain.entitlement.ProAccessSnapshot
import app.noted.shared.domain.entitlement.ProAccessState
import app.noted.shared.domain.entitlement.WelcomeBonusManager
import app.noted.shared.repository.FetchTimetableOutcome
import app.noted.shared.repository.NotEdRepository
import app.noted.shared.storage.OfflineDataCache
import app.noted.shared.storage.OfflineNotesCache
import app.noted.shared.storage.SecureStorage
import app.noted.shared.storage.TimetableChange
import app.noted.shared.storage.TimetableSnapshotStore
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
    EDT("EdT"),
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
            entries.firstOrNull { it.rawValue == raw } ?: NUMBER
    }
}

data class MainUiState(
    val activeTheme: NotEdThemeId = NotEdThemeId.PAPER,
    val showNonSignificant: Boolean = true,
    val subjectPillMode: SubjectPillDisplayMode = SubjectPillDisplayMode.ICON_AND_TEXT,
    val edtWeekParityMode: EdtWeekParityMode = EdtWeekParityMode.NUMBER,
    val subjectOrder: List<String> = emptyList(),
    val subjectIconOverrides: Map<String, String> = emptyMap(),
    val subjectColorOverrides: Map<String, String> = emptyMap(),
    val hiddenPeriodCodes: Set<String> = emptySet(),
    val activeTab: AppTab = AppTab.HOME,
    val isSettingsOpen: Boolean = false,
    val openSettingsOnPro: Boolean = false,
    val showWelcomeOverlay: Boolean = false,
    val showWelcomeExpiredOverlay: Boolean = false,
    val welcomeReminderDaysRemaining: Int? = null,
    val isPurchasedPro: Boolean = false,
    val billingDisplayPrice: String = WelcomeBonusManager.DEFAULT_PRICE_LABEL,
    val isBillingPurchasing: Boolean = false,
    val isBillingRestoring: Boolean = false,
    val isBillingPending: Boolean = false,
    val billingStatusMessage: String? = null,
    val proAccess: ProAccessSnapshot = ProAccessSnapshot(ProAccessState.WELCOME_ACTIVE, 30, null),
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
    val accountName: String = "",
    val accountType: String = "",
    val students: List<StudentSummary> = emptyList(),
    val selectedStudent: StudentSummary? = null,
    val notesPayload: NotesPayloadDto? = null,
    val rawNotesJson: String? = null,
    val lastSyncedAtMillis: Long? = null,
    val exportedAnonymizedJson: String? = null,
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
    val upcomingTimetableChanges: List<TimetableChange> = emptyList(),
    val unseenEdtChangeKeys: Set<String> = emptySet(),
    val seenHomeworkIds: Set<String> = emptySet(),
    val pendingEdtDateIso: String? = null,
    val localDoneOverrides: Map<String, Boolean> = emptyMap(),
)

class MainViewModel : ViewModel() {

    private val api = EcoleDirecteApi()
    private val secureStorage = SecureStorage(createPlatformSecureSettings("app.noted.client"))
    private val prefs = Settings()
    private val offlineCache = OfflineNotesCache(prefs)
    private val offlineDataCache = OfflineDataCache(prefs)
    private val timetableSnapshotStore = TimetableSnapshotStore(prefs)
    private val welcomeBonusManager = WelcomeBonusManager(createPlatformSecureSettings("app.noted.client.pro"))
    private var playBillingManager: PlayBillingManager? = null
    private var billingCollectJob: Job? = null
    private var debugSimulatedPurchase = false
    private val timetableDiffsByWeek = mutableMapOf<String, List<TimetableChange>>()
    private val seenEdtChangeKeys = mutableSetOf<String>()
    private val pendingSeenEdtDates = mutableSetOf<String>()
    private val seenHomeworkIds = mutableSetOf<String>()
    private val repository = NotEdRepository(
        api = api,
        secureStorage = secureStorage,
        offlineCache = offlineCache,
    )

    private val isoFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val clockFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private var oldestContentCursor: LocalDate = LocalDate.now().minusDays(1)
    private val inFlightTimetableWeeks = mutableSetOf<String>()
    private val spinnerTimetableWeeks = mutableSetOf<String>()
    private var bgEdtPrefetchJob: Job? = null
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
        if (themeId.isPro && !_uiState.value.proAccess.isUnlocked) {
            openPackProSettings()
            return
        }
        prefs.putString(KEY_THEME, themeId.rawValue)
        _uiState.update { it.copy(activeTheme = themeId) }
    }

    fun openPackProSettings() {
        _uiState.update { it.copy(openSettingsOnPro = true, isSettingsOpen = true) }
    }

    fun consumeOpenSettingsOnPro() {
        _uiState.update { it.copy(openSettingsOnPro = false) }
    }

    fun dismissWelcomeOverlay() {
        welcomeBonusManager.markWelcomeOverlayShown()
        _uiState.update { it.copy(showWelcomeOverlay = false) }
    }

    fun dismissWelcomeExpiredOverlay() {
        welcomeBonusManager.markExpiredOverlayShown()
        _uiState.update { it.copy(showWelcomeExpiredOverlay = false) }
    }

    fun openPackProFromExpired() {
        dismissWelcomeExpiredOverlay()
        openPackProSettings()
    }

    fun openExpiredOverlay() {
        _uiState.update { it.copy(showWelcomeExpiredOverlay = true) }
    }

    fun dismissWelcomeReminder() {
        _uiState.value.welcomeReminderDaysRemaining?.let { days ->
            welcomeBonusManager.markReminderShown(days)
        }
        _uiState.update { it.copy(welcomeReminderDaysRemaining = null) }
    }

    fun openPackProFromReminder() {
        dismissWelcomeReminder()
        openPackProSettings()
    }

    private fun refreshProAccess(isDemo: Boolean = _uiState.value.isDemoMode, isPurchased: Boolean = effectiveIsPurchased()) {
        val snap = welcomeBonusManager.evaluate(System.currentTimeMillis(), isPurchasedPro = isPurchased, isDemoMode = isDemo)
        _uiState.update { state ->
            val nextTheme = if (!snap.isUnlocked && state.activeTheme.isPro) {
                prefs.putString(KEY_THEME, NotEdThemeId.PAPER.rawValue)
                NotEdThemeId.PAPER
            } else {
                state.activeTheme
            }
            state.copy(proAccess = snap, isPurchasedPro = isPurchased, activeTheme = nextTheme)
        }
    }

    private fun effectiveIsPurchased(): Boolean {
        val realPurchased = playBillingManager?.state?.value?.isPurchased == true
        return realPurchased || (BuildConfig.DEBUG && debugSimulatedPurchase)
    }

    fun ensureBillingInitialized(context: Context) {
        if (playBillingManager != null) {
            playBillingManager?.refreshPurchases()
            return
        }
        val manager = PlayBillingManager(context.applicationContext)
        playBillingManager = manager
        billingCollectJob = viewModelScope.launch {
            manager.state.collect { billing ->
                val purchased = billing.isPurchased || (BuildConfig.DEBUG && debugSimulatedPurchase)
                _uiState.update { state ->
                    val snap = welcomeBonusManager.evaluate(
                        System.currentTimeMillis(),
                        isPurchasedPro = purchased,
                        isDemoMode = state.isDemoMode,
                    )
                    val nextTheme = if (!snap.isUnlocked && state.activeTheme.isPro) {
                        prefs.putString(KEY_THEME, NotEdThemeId.PAPER.rawValue)
                        NotEdThemeId.PAPER
                    } else {
                        state.activeTheme
                    }
                    state.copy(
                        isPurchasedPro = purchased,
                        proAccess = snap,
                        activeTheme = nextTheme,
                        billingDisplayPrice = billing.displayPrice,
                        isBillingPurchasing = billing.isPurchasing,
                        isBillingRestoring = billing.isRestoring,
                        isBillingPending = billing.isPending,
                        billingStatusMessage = billing.statusMessage,
                    )
                }
            }
        }
    }

    fun refreshBillingPurchases() {
        playBillingManager?.refreshPurchases()
    }

    fun purchasePro(activity: Activity) {
        val manager = playBillingManager ?: run {
            ensureBillingInitialized(activity)
            playBillingManager
        }
        manager?.purchasePro(activity)
    }

    fun restorePurchases() {
        playBillingManager?.restorePurchases()
    }

    fun clearBillingStatusMessage() {
        playBillingManager?.clearStatusMessage()
    }

    override fun onCleared() {
        billingCollectJob?.cancel()
        playBillingManager?.close()
        super.onCleared()
    }

    fun debugSimulateWelcomeEnded() {
        if (!BuildConfig.DEBUG) return
        welcomeBonusManager.debugSimulateExpired(System.currentTimeMillis())
        refreshProAccess()
        _uiState.update { state ->
            state.copy(
                isSettingsOpen = false,
                showWelcomeOverlay = false,
                welcomeReminderDaysRemaining = null,
                showWelcomeExpiredOverlay = state.isAuthenticated && !state.isDemoMode,
            )
        }
    }

    fun debugSimulateThreeDaysLeft() {
        if (!BuildConfig.DEBUG) return
        welcomeBonusManager.debugSimulateDaysRemaining(3L, System.currentTimeMillis())
        refreshProAccess()
        _uiState.update { state ->
            state.copy(
                isSettingsOpen = false,
                showWelcomeOverlay = false,
                showWelcomeExpiredOverlay = false,
                welcomeReminderDaysRemaining = if (state.isAuthenticated && !state.isDemoMode) 3 else null,
            )
        }
    }

    fun debugResetWelcomeToDayZero() {
        if (!BuildConfig.DEBUG) return
        debugSimulatedPurchase = false
        welcomeBonusManager.debugResetToDayZero(System.currentTimeMillis())
        refreshProAccess()
        _uiState.update { state ->
            state.copy(
                isSettingsOpen = false,
                welcomeReminderDaysRemaining = null,
                showWelcomeExpiredOverlay = false,
                showWelcomeOverlay = state.isAuthenticated && !state.isDemoMode,
            )
        }
    }

    fun debugSetSimulatedPurchase(purchased: Boolean) {
        if (!BuildConfig.DEBUG) return
        debugSimulatedPurchase = purchased
        refreshProAccess()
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
        val payload = _uiState.value.notesPayload
        val next = if (code in current) {
            current - code
        } else {
            // Empêche de masquer la dernière période visible.
            val allCount = payload?.let { AverageCalculator.selectablePeriods(it).size } ?: Int.MAX_VALUE
            val remaining = allCount - (current + code).size
            if (remaining < 1) return
            current + code
        }
        saveStringList(KEY_HIDDEN_PERIODS, next.toList())
        _uiState.update { it.copy(hiddenPeriodCodes = next) }
        if (payload != null) applyNotes(payload)
    }

    fun prepareAnonymizedExport() {
        val state = _uiState.value
        val student = state.selectedStudent ?: return
        val json = repository.exportAnonymizedNotesJson(student, state.rawNotesJson)
        _uiState.update { it.copy(exportedAnonymizedJson = json) }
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
        if (order.isEmpty()) {
            return subjects.sortedWith(
                compareByDescending<ComputedSubject> { it.coefficient }
                    .thenBy { it.name.lowercase() },
            )
        }
        val indexByCode = order.withIndex().associate { it.value to it.index }
        return subjects.sortedWith(compareBy({ indexByCode[it.code] ?: Int.MAX_VALUE }, { it.name.lowercase() }))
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

    private fun seenHwPrefKey(studentId: Long) = "noted.seen.hw.$studentId"
    private fun seenEdtPrefKey(studentId: Long) = "noted.seen.edt.$studentId"

    private fun loadStringSet(key: String): Set<String>? {
        val raw = prefs.getStringOrNull(key) ?: return null
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) add(arr.optString(i))
            }
        }.getOrNull()
    }

    private fun saveStringSet(key: String, values: Set<String>) {
        val arr = JSONArray()
        values.forEach { arr.put(it) }
        prefs.putString(key, arr.toString())
    }

    private fun loadSeenState(studentId: Long) {
        seenHomeworkIds.clear()
        seenEdtChangeKeys.clear()
        pendingSeenEdtDates.clear()
        loadStringSet(seenHwPrefKey(studentId))?.let { seenHomeworkIds.addAll(it) }
        loadStringSet(seenEdtPrefKey(studentId))?.let { seenEdtChangeKeys.addAll(it) }
    }

    private fun computeUnseenEdtKeys(
        weeks: Map<String, TimetablePayload>,
        diffs: Map<String, List<TimetableChange>> = timetableDiffsByWeek,
    ): Set<String> {
        val allFuture = TimetableSnapshotStore.buildUpcomingChanges(
            weekPayloads = weeks,
            diffsByWeek = diffs,
            todayIso = LocalDate.now().format(isoFormatter),
            limit = Int.MAX_VALUE,
        )
        return allFuture
            .map { it.matchKey.ifBlank { it.id } }
            .filterNot { it in seenEdtChangeKeys }
            .toSet()
    }

    private fun recordHomeworkSnapshot(studentId: Long, payload: HomeworkPayload, isDemo: Boolean) {
        val allHwIds = payload.days.flatMap { it.entries }.filter { it.hasHomework }.map { it.id }.toSet()
        if (!isDemo && prefs.getStringOrNull(seenHwPrefKey(studentId)) == null && allHwIds.isNotEmpty()) {
            // Premier chargement réel : initialise le snapshot sans spammer tous les anciens devoirs en « New ».
            seenHomeworkIds.addAll(allHwIds)
            saveStringSet(seenHwPrefKey(studentId), seenHomeworkIds)
        }
    }

    fun markAllHomeworkSeen() {
        val state = _uiState.value
        val student = state.selectedStudent ?: return
        val allHwIds = state.homeworkPayload?.days.orEmpty()
            .flatMap { it.entries }
            .filter { it.hasHomework }
            .map { it.id }
        if (allHwIds.isEmpty()) return
        if (seenHomeworkIds.addAll(allHwIds)) {
            if (!state.isDemoMode) {
                saveStringSet(seenHwPrefKey(student.id), seenHomeworkIds)
            }
            _uiState.update { it.copy(seenHomeworkIds = seenHomeworkIds.toSet()) }
        }
    }

    fun queueEdtDaySeen(dateIso: String) {
        pendingSeenEdtDates.add(dateIso.take(10))
    }

    fun flushEdtDaySeen(excludeDateIso: String? = null) {
        val state = _uiState.value
        val student = state.selectedStudent ?: return
        val toFlush = pendingSeenEdtDates.filter { excludeDateIso == null || it != excludeDateIso }.toSet()
        if (toFlush.isEmpty()) return
        pendingSeenEdtDates.removeAll(toFlush)

        val allFuture = TimetableSnapshotStore.buildUpcomingChanges(
            weekPayloads = state.timetableByWeek,
            diffsByWeek = timetableDiffsByWeek,
            todayIso = LocalDate.now().format(isoFormatter),
            limit = Int.MAX_VALUE,
        )
        val keysOnDates = allFuture
            .filter { it.date in toFlush }
            .map { it.matchKey.ifBlank { it.id } }
        if (keysOnDates.isEmpty()) return
        if (seenEdtChangeKeys.addAll(keysOnDates)) {
            if (!state.isDemoMode) {
                saveStringSet(seenEdtPrefKey(student.id), seenEdtChangeKeys)
            }
            _uiState.update { it.copy(unseenEdtChangeKeys = computeUnseenEdtKeys(it.timetableByWeek)) }
        }
    }

    fun isEdtDayHasUnseenChange(dateIso: String): Boolean {
        val state = _uiState.value
        if (state.unseenEdtChangeKeys.isEmpty()) return false
        val weekMon = runCatching {
            LocalDate.parse(dateIso.take(10)).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).format(isoFormatter)
        }.getOrNull() ?: return false
        val payload = state.timetableByWeek[weekMon] ?: return false
        val changesOnWeek = TimetableSnapshotStore.buildUpcomingChanges(
            weekPayloads = mapOf(weekMon to payload),
            diffsByWeek = timetableDiffsByWeek.filterKeys { it == weekMon },
            todayIso = LocalDate.now().format(isoFormatter),
            limit = Int.MAX_VALUE,
        )
        return changesOnWeek.any { it.date == dateIso.take(10) && it.matchKey.ifBlank { it.id } in state.unseenEdtChangeKeys }
    }

    fun selectTab(tab: AppTab) {
        val previous = _uiState.value.activeTab
        if (previous == AppTab.HOMEWORK && tab != AppTab.HOMEWORK) {
            markAllHomeworkSeen()
        }
        if (previous == AppTab.EDT && tab != AppTab.EDT) {
            flushEdtDaySeen()
        }
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun openEdtOnDate(dateIso: String) {
        _uiState.update {
            it.copy(
                activeTab = AppTab.EDT,
                pendingEdtDateIso = dateIso.take(10),
            )
        }
    }

    fun consumePendingEdtDate() {
        _uiState.update { it.copy(pendingEdtDateIso = null) }
    }

    private fun recomputeUpcomingChanges(
        weeks: Map<String, TimetablePayload>,
        diffs: Map<String, List<TimetableChange>> = timetableDiffsByWeek,
    ): List<TimetableChange> = TimetableSnapshotStore.buildUpcomingChanges(
        weekPayloads = weeks,
        diffsByWeek = diffs,
        todayIso = LocalDate.now().format(isoFormatter),
        limit = 3,
    )

    private fun seedCachedTimetableWeeks(studentId: Long): Pair<Map<String, TimetablePayload>, List<TimetableChange>> {
        val thisMon = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val cachedWeeks = mutableMapOf<String, TimetablePayload>()
        timetableDiffsByWeek.clear()
        // Restitue immédiatement la semaine courante + les 4 suivantes depuis le cache local.
        for (offset in 0L..4L) {
            val mon = thisMon.plusWeeks(offset)
            val key = mon.format(isoFormatter)
            timetableSnapshotStore.loadSnapshot(studentId, key)?.let { cachedWeeks[key] = it }
            val diffs = timetableSnapshotStore.loadDiffs(studentId, key)
            if (diffs.isNotEmpty()) timetableDiffsByWeek[key] = diffs
        }
        return cachedWeeks to recomputeUpcomingChanges(cachedWeeks)
    }

    fun setSettingsOpen(open: Boolean) {
        _uiState.update { it.copy(isSettingsOpen = open) }
    }

    fun selectStudent(student: StudentSummary) {
        if (student.id == _uiState.value.selectedStudent?.id) return
        if (_uiState.value.isDemoMode) {
            applyDemoStudent(student)
            return
        }
        repository.saveSelectedStudentId(student.id)
        inFlightTimetableWeeks.clear()
        val cachedNotes = repository.loadCachedNotes(student.id)
        val cachedHw = offlineDataCache.loadHomework(student.id)
        val cachedMsg = offlineDataCache.loadMessages(student.id)
        loadSeenState(student.id)
        timetableDiffsByWeek.clear()
        val (cachedWeeks, cachedChanges) = seedCachedTimetableWeeks(student.id)
        val todayMonKey = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).format(isoFormatter)
        val cachedContentDays = cachedHw?.days?.mapNotNull { day ->
            val items = day.entries.filter { it.hasSessionContent }
            if (items.isEmpty()) null else HomeworkDay(day.date, items)
        }.orEmpty()
        _uiState.update {
            it.copy(
                selectedStudent = student,
                selectedPeriodCode = null,
                periodSummary = null,
                currentPeriodCodeForHome = null,
                homePeriodSummary = null,
                notesPayload = cachedNotes?.payload,
                rawNotesJson = cachedNotes?.rawJson,
                lastSyncedAtMillis = cachedNotes?.syncedAtEpochMillis?.takeIf { ts -> ts > 0L },
                exportedAnonymizedJson = null,
                homeworkPayload = cachedHw,
                pastContentDays = cachedContentDays,
                messagesPayload = cachedMsg,
                selectedMessageFolderType = "received",
                selectedMessageFolderId = 0L,
                messageDetailsCache = emptyMap(),
                locallyReadMessageIds = emptySet(),
                timetablePayload = cachedWeeks[todayMonKey],
                timetableByWeek = cachedWeeks,
                upcomingTimetableChanges = cachedChanges,
                unseenEdtChangeKeys = computeUnseenEdtKeys(cachedWeeks),
                seenHomeworkIds = seenHomeworkIds.toSet(),
                notesError = null,
                homeworkError = null,
                messagesError = null,
                timetableError = null,
                notesSyncFeedback = null,
                homeworkSyncFeedback = null,
                messagesSyncFeedback = null,
                timetableSyncFeedback = null,
                pendingEdtDateIso = null,
            )
        }
        if (cachedNotes != null) applyNotes(cachedNotes.payload)
        oldestContentCursor = LocalDate.now().minusDays(1)
        refreshAll()
    }

    // --- Auth ---

    private fun restoreSessionIfPossible() {
        val session = repository.getStoredSession() ?: return
        val students = session.students
        val selected = students.firstOrNull { it.id == session.selectedStudentId } ?: students.firstOrNull() ?: return
        welcomeBonusManager.recordFirstRealLoginIfNeeded(System.currentTimeMillis())
        val cached = repository.loadCachedNotes(selected.id)
        val cachedHw = offlineDataCache.loadHomework(selected.id)
        val cachedMsg = offlineDataCache.loadMessages(selected.id)
        val cachedContentDays = cachedHw?.days?.mapNotNull { day ->
            val items = day.entries.filter { it.hasSessionContent }
            if (items.isEmpty()) null else HomeworkDay(day.date, items)
        }.orEmpty()
        loadSeenState(selected.id)
        val (cachedWeeks, cachedChanges) = seedCachedTimetableWeeks(selected.id)
        val todayMonKey = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).format(isoFormatter)
        _uiState.update {
            it.copy(
                isAuthenticated = true,
                isDemoMode = false,
                accountName = session.accountName,
                accountType = session.accountType,
                students = students,
                selectedStudent = selected,
                rawNotesJson = cached?.rawJson,
                lastSyncedAtMillis = cached?.syncedAtEpochMillis?.takeIf { ts -> ts > 0L },
                homeworkPayload = cachedHw,
                pastContentDays = cachedContentDays,
                messagesPayload = cachedMsg,
                timetablePayload = cachedWeeks[todayMonKey],
                timetableByWeek = cachedWeeks,
                upcomingTimetableChanges = cachedChanges,
                unseenEdtChangeKeys = computeUnseenEdtKeys(cachedWeeks),
                seenHomeworkIds = seenHomeworkIds.toSet(),
            )
        }
        if (cached != null) applyNotes(cached.payload)
        refreshProAccess(isDemo = false)
        val nowMs = System.currentTimeMillis()
        if (welcomeBonusManager.shouldShowWelcomeOverlay(
                nowEpochMillis = nowMs,
                isPurchasedPro = _uiState.value.isPurchasedPro,
                isDemoMode = false,
            )
        ) {
            _uiState.update { it.copy(showWelcomeOverlay = true, showWelcomeExpiredOverlay = false, welcomeReminderDaysRemaining = null) }
        } else if (welcomeBonusManager.shouldShowExpiredOverlay(
                nowEpochMillis = nowMs,
                isPurchasedPro = _uiState.value.isPurchasedPro,
                isDemoMode = false,
            )
        ) {
            _uiState.update { it.copy(showWelcomeExpiredOverlay = true, welcomeReminderDaysRemaining = null) }
        } else {
            val reminderDays = welcomeBonusManager.pendingReminderDaysRemaining(
                nowEpochMillis = nowMs,
                isPurchasedPro = _uiState.value.isPurchasedPro,
                isDemoMode = false,
            )
            if (reminderDays != null) {
                _uiState.update { it.copy(welcomeReminderDaysRemaining = reminderDays) }
            }
        }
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
                val session = repository.getStoredSession()
                welcomeBonusManager.recordFirstRealLoginIfNeeded(System.currentTimeMillis())
                _uiState.update {
                    it.copy(
                        isAuthenticated = true,
                        isDemoMode = false,
                        isBusy = false,
                        errorMessage = null,
                        activeChallenge = null,
                        accountName = session?.accountName.orEmpty(),
                        accountType = session?.accountType.orEmpty(),
                        students = result.students,
                        selectedStudent = student,
                        activeTab = AppTab.HOME,
                    )
                }
                refreshProAccess(isDemo = false)
                if (welcomeBonusManager.shouldShowWelcomeOverlay(
                        nowEpochMillis = System.currentTimeMillis(),
                        isPurchasedPro = _uiState.value.isPurchasedPro,
                        isDemoMode = false,
                    )
                ) {
                    _uiState.update { it.copy(showWelcomeOverlay = true) }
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
        val siblings = DemoProfileProvider.demoSiblings
        val primary = DemoProfileProvider.demoStudent
        _uiState.update {
            it.copy(
                isAuthenticated = true,
                isDemoMode = true,
                isBusy = false,
                errorMessage = null,
                activeChallenge = null,
                accountName = "Famille Démo",
                accountType = "1",
                students = siblings,
                activeTab = AppTab.HOME,
            )
        }
        applyDemoStudent(primary)
        refreshProAccess(isDemo = true)
    }

    private fun applyDemoStudent(student: StudentSummary) {
        val nowMillis = System.currentTimeMillis()
        val today = LocalDate.now()
        val todayIso = today.format(isoFormatter)
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val friday = monday.plusDays(4)

        val demoNotes = repository.loadDemoNotesForStudent(student.id, nowMillis)
        val demoHomework = repository.loadDemoHomeworkForStudent(student.id, todayIso)
        val demoMessages = repository.loadDemoMessagesForStudent(student.id, folderType = "received", folderId = 0L, todayIso = todayIso)
        val mondayIso = monday.format(isoFormatter)
        val fridayIso = friday.format(isoFormatter)
        val demoTimetable = repository.loadDemoTimetableForStudent(student.id, mondayIso, fridayIso)
        val prevMon = monday.minusWeeks(1)
        val nextMon = monday.plusWeeks(1)
        val nextMon2 = monday.plusWeeks(2)
        val demoWeeks = mapOf(
            prevMon.format(isoFormatter) to repository.loadDemoTimetableForStudent(student.id, prevMon.format(isoFormatter), prevMon.plusDays(4).format(isoFormatter)),
            mondayIso to demoTimetable,
            nextMon.format(isoFormatter) to repository.loadDemoTimetableForStudent(student.id, nextMon.format(isoFormatter), nextMon.plusDays(4).format(isoFormatter)),
            nextMon2.format(isoFormatter) to repository.loadDemoTimetableForStudent(student.id, nextMon2.format(isoFormatter), nextMon2.plusDays(4).format(isoFormatter)),
        )
        timetableDiffsByWeek.clear()
        seenEdtChangeKeys.clear()
        pendingSeenEdtDates.clear()
        seenHomeworkIds.clear()
        val allDemoHwIds = demoHomework.days.flatMap { it.entries }.filter { it.hasHomework }.map { it.id }
        seenHomeworkIds.addAll(allDemoHwIds.drop(2))
        val demoUpcomingChanges = recomputeUpcomingChanges(demoWeeks, emptyMap())
        val demoUnseenEdtKeys = computeUnseenEdtKeys(demoWeeks, emptyMap())
        val contentDays = demoHomework.days.mapNotNull { day ->
            val items = day.entries.filter { it.hasSessionContent }
            if (items.isEmpty()) null else HomeworkDay(day.date, items)
        }

        _uiState.update {
            it.copy(
                selectedStudent = student,
                selectedPeriodCode = null,
                rawNotesJson = demoNotes.rawJson,
                lastSyncedAtMillis = nowMillis,
                exportedAnonymizedJson = null,
                homeworkPayload = demoHomework,
                pastContentDays = contentDays,
                messagesPayload = demoMessages,
                selectedMessageFolderType = "received",
                selectedMessageFolderId = 0L,
                messageDetailsCache = emptyMap(),
                locallyReadMessageIds = emptySet(),
                timetablePayload = demoTimetable,
                timetableByWeek = demoWeeks,
                upcomingTimetableChanges = demoUpcomingChanges,
                unseenEdtChangeKeys = demoUnseenEdtKeys,
                seenHomeworkIds = seenHomeworkIds.toSet(),
                pendingEdtDateIso = null,
                localDoneOverrides = emptyMap(),
                notesError = null,
                homeworkError = null,
                messagesError = null,
                timetableError = null,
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
        val mondayDate = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val monday = mondayDate.format(isoFormatter)
        val friday = mondayDate.plusDays(4).format(isoFormatter)
        val nextMondayDate = mondayDate.plusWeeks(1)

        // Priorité à l'UI : Notes, Devoirs, Messages et semaine courante partent immédiatement.
        refreshNotes()
        refreshHomework()
        refreshMessages()
        loadTimetableWeek(monday, friday, showFeedback = false)

        // Les 4 prochaines semaines d'EDT partent ensuite en 1 seul appel silencieux (zéro spinner).
        bgEdtPrefetchJob?.cancel()
        bgEdtPrefetchJob = viewModelScope.launch {
            delay(650L)
            prefetchUpcomingWeeksSilently(student.id, nextMondayDate, weeksCount = 4)
        }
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
                    _uiState.update {
                        it.copy(
                            rawNotesJson = notesOutcome.entry.rawJson,
                            lastSyncedAtMillis = notesOutcome.entry.syncedAtEpochMillis,
                            isLoadingNotes = false,
                            notesError = null,
                        )
                    }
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
                    offlineDataCache.saveHomework(student.id, hwOutcome.payload)
                    recordHomeworkSnapshot(student.id, hwOutcome.payload, isDemo = false)
                    _uiState.update {
                        it.copy(
                            homeworkPayload = hwOutcome.payload,
                            seenHomeworkIds = seenHomeworkIds.toSet(),
                            isLoadingHomework = false,
                            homeworkError = null,
                        )
                    }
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
                    offlineDataCache.saveMessages(student.id, msgOutcome.payload)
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
                    val cached = state.timetableByWeek[mondayIso] ?: repository.loadDemoTimetableForStudent(student.id, mondayIso, fridayIso)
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
                val cached = state.timetableByWeek[mondayIso] ?: repository.loadDemoTimetableForStudent(student.id, mondayIso, fridayIso)
                _uiState.update {
                    it.copy(
                        timetablePayload = cached,
                        timetableByWeek = it.timetableByWeek + (mondayIso to cached),
                    )
                }
            }
            return
        }
        val cached = state.timetableByWeek[mondayIso]
        if (cached != null) {
            _uiState.update { it.copy(timetablePayload = cached) }
        }
        if (!inFlightTimetableWeeks.add(mondayIso)) return
        val showSpinner = showFeedback || cached == null
        if (showSpinner) spinnerTimetableWeeks.add(mondayIso)
        viewModelScope.launch {
            if (showSpinner) {
                _uiState.update { it.copy(isLoadingTimetable = true, timetableError = null) }
            }
            try {
                when (val outcome = runCatching {
                    repository.refreshTimetableWithAutoReLogin(student.id, mondayIso, fridayIso)
                }.getOrNull()) {
                    is FetchTimetableOutcome.Success -> {
                        val diffs = timetableSnapshotStore.recordAndDiff(student.id, mondayIso, outcome.payload)
                        timetableDiffsByWeek[mondayIso] = diffs
                        _uiState.update {
                            val updatedWeeks = it.timetableByWeek + (mondayIso to outcome.payload)
                            it.copy(
                                timetablePayload = outcome.payload,
                                timetableByWeek = updatedWeeks,
                                upcomingTimetableChanges = recomputeUpcomingChanges(updatedWeeks),
                                unseenEdtChangeKeys = computeUnseenEdtKeys(updatedWeeks),
                                timetableError = null,
                            )
                        }
                        if (showFeedback) showTimetableFeedback(SyncFeedback.Refreshed(currentTimeLabel()))
                    }
                    is FetchTimetableOutcome.RequiresDoubleAuth -> {
                        _uiState.update { it.copy(activeChallenge = outcome.challenge) }
                    }
                    is FetchTimetableOutcome.Failure -> {
                        if (showSpinner) _uiState.update { it.copy(timetableError = outcome.message) }
                        if (showFeedback) showTimetableFeedback(SyncFeedback.RefreshFailed)
                    }
                    null -> {
                        if (showSpinner) _uiState.update { it.copy(timetableError = "Connexion impossible") }
                        if (showFeedback) showTimetableFeedback(SyncFeedback.RefreshFailed)
                    }
                }
            } finally {
                inFlightTimetableWeeks.remove(mondayIso)
                spinnerTimetableWeeks.remove(mondayIso)
                _uiState.update { it.copy(isLoadingTimetable = spinnerTimetableWeeks.isNotEmpty()) }
            }
        }
    }

    /**
     * Précharge silencieusement les N prochaines semaines d'EDT en **1 seul appel réseau**
     * (zéro spinner affiché à l'utilisateur) et met à jour les snapshots / badges non vus.
     */
    private suspend fun prefetchUpcomingWeeksSilently(
        studentId: Long,
        startMondayDate: LocalDate,
        weeksCount: Int = 4,
    ) {
        val state = _uiState.value
        if (state.isDemoMode || state.selectedStudent?.id != studentId) return
        val rangeStart = startMondayDate.format(isoFormatter)
        val rangeEnd = startMondayDate.plusWeeks((weeksCount - 1).toLong()).plusDays(4).format(isoFormatter)
        val outcome = runCatching {
            repository.refreshTimetableWithAutoReLogin(studentId, rangeStart, rangeEnd)
        }.getOrNull()
        if (outcome !is FetchTimetableOutcome.Success) return
        if (_uiState.value.selectedStudent?.id != studentId) return

        val slotsByMonday = outcome.payload.slots.groupBy { slot ->
            runCatching {
                LocalDate.parse(slot.startDate.take(10))
                    .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    .format(isoFormatter)
            }.getOrNull() ?: rangeStart
        }

        val addedWeeks = mutableMapOf<String, TimetablePayload>()
        for (i in 0 until weeksCount) {
            val mon = startMondayDate.plusWeeks(i.toLong())
            val monIso = mon.format(isoFormatter)
            val friIso = mon.plusDays(4).format(isoFormatter)
            val wkPayload = TimetablePayload(
                dateDebut = monIso,
                dateFin = friIso,
                slots = slotsByMonday[monIso].orEmpty().sortedBy { it.startDate },
            )
            val diffs = timetableSnapshotStore.recordAndDiff(studentId, monIso, wkPayload)
            timetableDiffsByWeek[monIso] = diffs
            addedWeeks[monIso] = wkPayload
        }

        _uiState.update {
            val updatedWeeks = it.timetableByWeek + addedWeeks
            it.copy(
                timetableByWeek = updatedWeeks,
                upcomingTimetableChanges = recomputeUpcomingChanges(updatedWeeks),
                unseenEdtChangeKeys = computeUnseenEdtKeys(updatedWeeks),
            )
        }
    }

    /** Précharge discrètement une semaine voisine (ex. dès jeudi pour Ven -> Lun instantané et détection des changements). */
    fun prefetchTimetableWeek(mondayIso: String, fridayIso: String, forceRefresh: Boolean = false) {
        val state = _uiState.value
        if (!forceRefresh && state.timetableByWeek.containsKey(mondayIso)) return
        val student = state.selectedStudent ?: return
        if (state.isDemoMode) {
            if (state.timetableByWeek.containsKey(mondayIso)) return
            val demo = repository.loadDemoTimetableForStudent(student.id, mondayIso, fridayIso)
            _uiState.update {
                val updatedWeeks = it.timetableByWeek + (mondayIso to demo)
                it.copy(
                    timetableByWeek = updatedWeeks,
                    upcomingTimetableChanges = recomputeUpcomingChanges(updatedWeeks, emptyMap()),
                    unseenEdtChangeKeys = computeUnseenEdtKeys(updatedWeeks, emptyMap()),
                )
            }
            return
        }
        if (!inFlightTimetableWeeks.add(mondayIso)) return
        viewModelScope.launch {
            try {
                val outcome = runCatching {
                    repository.refreshTimetableWithAutoReLogin(student.id, mondayIso, fridayIso)
                }.getOrNull()
                if (outcome is FetchTimetableOutcome.Success) {
                    val diffs = timetableSnapshotStore.recordAndDiff(student.id, mondayIso, outcome.payload)
                    timetableDiffsByWeek[mondayIso] = diffs
                    _uiState.update {
                        val updatedWeeks = it.timetableByWeek + (mondayIso to outcome.payload)
                        it.copy(
                            timetableByWeek = updatedWeeks,
                            upcomingTimetableChanges = recomputeUpcomingChanges(updatedWeeks),
                            unseenEdtChangeKeys = computeUnseenEdtKeys(updatedWeeks),
                        )
                    }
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
        val student = _uiState.value.selectedStudent
        if (student != null && seenHomeworkIds.add(entry.id) && !_uiState.value.isDemoMode) {
            saveStringSet(seenHwPrefKey(student.id), seenHomeworkIds)
        }
        _uiState.update {
            it.copy(
                localDoneOverrides = it.localDoneOverrides + (entry.id to nextDone),
                seenHomeworkIds = seenHomeworkIds.toSet(),
            )
        }
        if (student == null) return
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
            val studentId = state.selectedStudent?.id ?: DemoProfileProvider.demoStudent.id
            _uiState.update {
                it.copy(
                    messagesPayload = repository.loadDemoMessagesForStudent(studentId, folderType, folderId, todayIso),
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
        _uiState.update { state ->
            val updatedMessages = state.messagesPayload?.let { payload ->
                val list = payload.messages.map { item ->
                    if (item.id == msg.id && !item.isRead) item.copy(isRead = true) else item
                }
                payload.copy(
                    messages = list,
                    unreadCount = list.count { !it.isRead && it.id !in (state.locallyReadMessageIds + msg.id) },
                )
            }
            state.copy(
                locallyReadMessageIds = state.locallyReadMessageIds + msg.id,
                messagesPayload = updatedMessages ?: state.messagesPayload,
            )
        }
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

    fun buildBugReportJson(
        context: String,
        category: String = "bug",
        userNote: String = "",
        errorMessage: String? = null,
    ): String {
        val state = _uiState.value
        val resolvedContext = "${context}_$category"
        return JSONObject().apply {
            put("app", "notED")
            put("platform", "Android")
            put("appVersion", "1.0 (1)")
            put("osVersion", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            put("device", "${Build.MANUFACTURER} ${Build.MODEL}")
            put("accountType", if (state.isDemoMode) "demo" else "eleve")
            put("category", category)
            put("context", resolvedContext)
            put("timestamp", Instant.now().toString())
            if (category == "bug") {
                put("recentEvents", JSONArray(DiagnosticLogBuffer.snapshot()))
                errorMessage?.takeIf { it.isNotEmpty() }?.let { put("errorMessage", it.take(300)) }
            }
            userNote.trim().takeIf { it.isNotEmpty() }?.let { put("userNote", it.take(1000)) }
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

    fun unseenHomeworkCount(): Int {
        val state = _uiState.value
        return state.homeworkPayload?.days.orEmpty()
            .flatMap { it.entries }
            .count { it.hasHomework && it.id !in state.seenHomeworkIds }
    }

    fun unseenEdtChangesCount(): Int = _uiState.value.unseenEdtChangeKeys.size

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
                isPurchasedPro = it.isPurchasedPro,
                billingDisplayPrice = it.billingDisplayPrice,
                isBillingPurchasing = it.isBillingPurchasing,
                isBillingRestoring = it.isBillingRestoring,
                isBillingPending = it.isBillingPending,
                billingStatusMessage = it.billingStatusMessage,
                proAccess = welcomeBonusManager.evaluate(System.currentTimeMillis(), isPurchasedPro = it.isPurchasedPro, isDemoMode = false),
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

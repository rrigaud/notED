import Foundation
import SwiftUI
import Combine
import NotEdShared

enum HomeworkSyncFeedback: Equatable {
    case sending
    case savedRemote
    case savedLocalOnly
    case refreshed(String)
    case refreshFailed
}

enum NotesSyncFeedback: Equatable {
    case refreshed(String)
    case refreshFailed
}

enum MessagesSyncFeedback: Equatable {
    case refreshed(String)
    case refreshFailed
}

enum TimetableSyncFeedback: Equatable {
    case refreshed(String)
    case refreshFailed
}

enum EdtWeekParityMode: String, CaseIterable, Identifiable {
    case none = "Numéro"
    case oddIsA = "A = Impair"
    case evenIsA = "A = Pair"
    var id: String { rawValue }
}

struct TimetableSlotSnapshot: Codable, Equatable {
    let room: String
    let teacherName: String
    let isCancelled: Bool
}

struct TimetableSlotDiff: Codable, Equatable {
    let previousRoom: String?
    let previousTeacher: String?
    let newlyCancelled: Bool

    var hasAnyDiff: Bool {
        previousRoom != nil || previousTeacher != nil || newlyCancelled
    }
}

struct InlineSyncFeedback: Equatable {
    enum Kind: Equatable {
        case sending
        case savedRemote
        case savedLocalOnly
        case refreshed(String)
        case refreshFailed
    }
    let kind: Kind
}

struct MessageFolderSelection: Hashable, Identifiable {
    let type: String
    let folderId: Int64
    let label: String
    let systemImage: String

    var id: String { "\(type):\(folderId)" }

    static let inbox = MessageFolderSelection(type: "received", folderId: 0, label: "Boîte de réception", systemImage: "tray.fill")
    static let sent = MessageFolderSelection(type: "sent", folderId: 0, label: "Envoyés", systemImage: "paperplane.fill")
    static let draft = MessageFolderSelection(type: "draft", folderId: 0, label: "Brouillons", systemImage: "doc.fill")
    static let archived = MessageFolderSelection(type: "archived", folderId: 0, label: "Archivés", systemImage: "archivebox.fill")
    static let builtInFolders: [MessageFolderSelection] = [.inbox, .sent, .draft, .archived]
}

enum AppTab: Hashable {
    case home
    case edt
    case homework
    case messages
    case notes
}

let notesGeneralDetailKey = "__MOY_GEN__"

struct PeriodOption: Identifiable, Equatable {
    let code: String
    let shortLabel: String
    let fullLabel: String
    var id: String { code }
}

@MainActor
final class AppState: ObservableObject {
    // Session & navigation
    @Published var isAuthenticated = false
    @Published var isDemoMode = false
    @Published var activeTab: AppTab = .home {
        didSet {
            guard oldValue != activeTab else { return }
            if oldValue == .homework && activeTab != .homework {
                markAllCurrentHomeworkSeen()
            }
            if oldValue == .edt && activeTab != .edt {
                flushEdtDaySeen()
            }
            if activeTab == .notes {
                markAllCurrentGradesSeen()
            }
        }
    }
    @Published var isSettingsPresented = false
    @Published var openSettingsOnProPage = false
    @Published var isWelcomeBonusPresented = false
    @Published var isWelcomeExpiredPresented = false
    @Published var welcomeReminderDaysRemaining: Int? = nil
    @Published private(set) var proAccessRevision: Int = 0
    @Published var isLoading = false
    @Published var errorMessage: String?
    @Published var notesSyncFeedback: NotesSyncFeedback?
    private var notesFeedbackTask: Task<Void, Never>?

    // Overlay global d'aperçu zoomé flouté d'une évaluation (Accueil + Notes)
    @Published var zoomedGrade: ComputedGrade?

    // Navigation directe depuis Accueil -> Notes (sur une matière/note ou mode MOY)
    @Published var pendingNotesSubjectCode: String?
    @Published var pendingNotesGradeId: String?
    @Published var pendingResetNotesToGeneral = false

    // Synthèse figée sur la période en cours (pour la page Accueil, indépendante de Notes)
    @Published var currentPeriodCodeForHome: String = ""
    @Published var homePeriodSummary: PeriodSummary?
    @Published var homeRecentGrades: [ComputedGrade] = []

    var homeInlineSyncFeedback: InlineSyncFeedback? {
        if let hw = homeworkSyncFeedback {
            switch hw {
            case .sending: return InlineSyncFeedback(kind: .sending)
            case .savedRemote: return InlineSyncFeedback(kind: .savedRemote)
            case .savedLocalOnly: return InlineSyncFeedback(kind: .savedLocalOnly)
            case .refreshed(let t): return InlineSyncFeedback(kind: .refreshed(t))
            case .refreshFailed: return InlineSyncFeedback(kind: .refreshFailed)
            }
        }
        if let n = notesSyncFeedback {
            switch n {
            case .refreshed(let t): return InlineSyncFeedback(kind: .refreshed(t))
            case .refreshFailed: return InlineSyncFeedback(kind: .refreshFailed)
            }
        }
        if let m = messagesSyncFeedback {
            switch m {
            case .refreshed(let t): return InlineSyncFeedback(kind: .refreshed(t))
            case .refreshFailed: return InlineSyncFeedback(kind: .refreshFailed)
            }
        }
        return nil
    }

    var edtInlineSyncFeedback: InlineSyncFeedback? {
        guard let t = timetableSyncFeedback else { return nil }
        switch t {
        case .refreshed(let time): return InlineSyncFeedback(kind: .refreshed(time))
        case .refreshFailed: return InlineSyncFeedback(kind: .refreshFailed)
        }
    }

    func openNotesOverviewCurrentPeriod() {
        if !currentPeriodCodeForHome.isEmpty {
            selectedPeriodCode = currentPeriodCodeForHome
        }
        pendingNotesSubjectCode = nil
        pendingNotesGradeId = nil
        pendingResetNotesToGeneral = true
        activeTab = .notes
    }

    func openNotesGeneral() {
        openNotesOverviewCurrentPeriod()
    }

    func openAllNotesAnnual() {
        selectedPeriodCode = AverageCalculator.shared.ANNUAL_PERIOD_CODE
        pendingResetNotesToGeneral = false
        pendingNotesSubjectCode = notesGeneralDetailKey
        pendingNotesGradeId = ""
        activeTab = .notes
    }

    func openSubjectInNotes(subjectCode: String) {
        if !currentPeriodCodeForHome.isEmpty {
            selectedPeriodCode = currentPeriodCodeForHome
        }
        pendingNotesSubjectCode = subjectCode
        pendingNotesGradeId = ""
        activeTab = .notes
    }

    func openGradeInNotes(subjectCode: String, gradeId: String) {
        if !currentPeriodCodeForHome.isEmpty {
            selectedPeriodCode = currentPeriodCodeForHome
        }
        pendingNotesSubjectCode = subjectCode
        pendingNotesGradeId = gradeId
        activeTab = .notes
    }

    // Cahier de textes (Contenu & Devoirs)
    @Published var homeworkPayload: HomeworkPayload?
    @Published var pastContentDays: [HomeworkDay] = []
    @Published var isLoadingHomework = false
    @Published var isLoadingOlderContent = false
    @Published var hasAutoLoadedPastContent = false
    @Published var homeworkError: String?
    @Published var homeworkLastSyncedAt: Date?
    @Published var homeworkSyncFeedback: HomeworkSyncFeedback?
    @Published var localHomeworkDoneOverrides: [String: Bool] = [:]
    private var syncedHomeworkDone: [String: Bool] = [:]
    private var homeworkFeedbackTask: Task<Void, Never>?
    private var oldestContentCursor: Date?

    // Messagerie (lecture seule)
    @Published var messagesPayload: MessagesPayload?
    @Published private(set) var homeRecentMessages: [MailMessage] = []
    @Published var knownMessageFolders: [MessageFolder] = []
    @Published var knownMessageFolderCounts: [String: Int] = [:]
    @Published var unreadMessagesServerCount: Int = 0
    @Published var selectedMessageFolder: MessageFolderSelection = .inbox
    @Published var messageDetailsCache: [Int64: MessageDetail] = [:]
    @Published var locallyReadMessageIds: Set<Int64> = []
    private var locallyReadUnreadIds: Set<Int64> = []

    // Emploi du temps (cache hebdomadaire + détection locale des changements + badges non vus)
    @Published var timetableByWeek: [String: [TimetableSlot]] = [:]
    @Published var timetableDiffsBySlotId: [String: TimetableSlotDiff] = [:]
    @Published var loadingTimetableWeeks: Set<String> = []
    @Published var timetableError: String?
    @Published var timetableSyncFeedback: TimetableSyncFeedback?
    @Published private(set) var unseenEdtChangeKeys: Set<String> = []
    private var timetableFeedbackTask: Task<Void, Never>?
    private var bgEdtPrefetchTask: Task<Void, Never>?
    private var timetableBaseline: [String: TimetableSlotSnapshot] = [:]
    private var seenEdtChangeKeys: Set<String> = []
    private var pendingSeenEdtDates: Set<String> = []

    // Badges « nouveautés » calculés localement (aucun faux positif au premier lancement réel)
    @Published private(set) var unseenGradesCount: Int = 0
    @Published private(set) var unseenHomeworkCount: Int = 0
    @Published private(set) var seenHomeworkIds: Set<String> = []

    var unseenEdtChangesCount: Int {
        unseenEdtChangeKeys.count
    }

    var unreadMessagesCount: Int {
        max(0, unreadMessagesServerCount - locallyReadUnreadIds.count)
    }
    @Published var isLoadingMessages = false
    @Published var messagesError: String?
    @Published var messagesLastSyncedAt: Date?
    @Published var messagesSyncFeedback: MessagesSyncFeedback?
    private var messagesFeedbackTask: Task<Void, Never>?

    // Double authentification QCM (code 250)
    @Published var activeChallenge: DoubleAuthChallenge?

    // Comptes / élèves (gratuit pour toute la fratrie)
    @Published var accountName: String = ""
    @Published var accountType: String = ""
    @Published var students: [StudentSummary] = []
    @Published var selectedStudent: StudentSummary?

    var isFamilyAccount: Bool {
        accountType == "1" || accountType == "2"
    }

    // Notes & périodes dynamiques (trimestres T1/T2/T3 ou semestres S1/S2 + Année)
    @Published var notesPayload: NotesPayloadDto?
    @Published var rawNotesJson: String?
    @Published var lastSyncedAt: Date?
    @Published var allPeriodOptions: [PeriodOption] = []
    @Published var hiddenPeriodCodes: Set<String> = []
    @Published var selectedPeriodCode: String = AverageCalculator.shared.ANNUAL_PERIOD_CODE {
        didSet {
            guard oldValue != selectedPeriodCode, !isApplyingNotesEntry else { return }
            recomputePeriodSummary()
        }
    }
    @Published var showNonSignificant = true {
        didSet {
            UserDefaults.standard.set(showNonSignificant, forKey: showNonSignificantDefaultsKey)
            recomputeFilteredGrades()
        }
    }
    @Published var subjectPillMode: SubjectPillDisplayMode = .iconAndText {
        didSet {
            UserDefaults.standard.set(subjectPillMode.rawValue, forKey: subjectPillModeDefaultsKey)
        }
    }
    @Published var edtWeekParityMode: EdtWeekParityMode = .none {
        didSet {
            UserDefaults.standard.set(edtWeekParityMode.rawValue, forKey: edtWeekParityModeDefaultsKey)
        }
    }
    @Published var customSubjectOrder: [String] = []
    @Published var subjectIconOverrides: [String: String] = [:]
    @Published var subjectColorOverrides: [String: String] = [:]

    // Cache des données calculées (évite de rappeler Kotlin/Native pendant le scroll 120 Hz)
    @Published private(set) var currentSummary: PeriodSummary?
    @Published private(set) var periodComparisonBars: [PeriodBarEntry] = []
    @Published private(set) var shouldShowPeriodHistogram: Bool = false
    @Published private(set) var sortedSubjects: [ComputedSubject] = []
    @Published private(set) var chronologicalGrades: [ComputedGrade] = []
    @Published private(set) var annualPeriodBoundaries: [EvolutionPeriodBoundary] = []
    private var evolutionStepIndexByDate: [String: Int] = [:]
    private var allPeriodGradesChrono: [ComputedGrade] = []
    private var isApplyingNotesEntry = false

    /// Périodes effectivement affichées dans le sélecteur global en haut des pages.
    var periodOptions: [PeriodOption] {
        let visible = allPeriodOptions.filter { !hiddenPeriodCodes.contains($0.code) }
        return visible.isEmpty ? allPeriodOptions : visible
    }

    func isPeriodVisible(_ code: String) -> Bool {
        !hiddenPeriodCodes.contains(code) || periodOptions.count == 1 && periodOptions.first?.code == code
    }

    func setPeriodVisible(_ code: String, visible: Bool) {
        if visible {
            hiddenPeriodCodes.remove(code)
        } else {
            // Garder au moins une période visible pour que le sélecteur ne soit jamais vide
            let remaining = allPeriodOptions.filter { $0.code != code && !hiddenPeriodCodes.contains($0.code) }
            guard !remaining.isEmpty else { return }
            hiddenPeriodCodes.insert(code)
        }
        UserDefaults.standard.set(Array(hiddenPeriodCodes), forKey: hiddenPeriodsDefaultsKey)

        let visibleOptions = periodOptions
        if !visibleOptions.contains(where: { $0.code == selectedPeriodCode }),
           let fallback = visibleOptions.last?.code ?? visibleOptions.first?.code {
            isApplyingNotesEntry = true
            selectedPeriodCode = fallback
            isApplyingNotesEntry = false
        }
        recomputeAllDerivedData()
    }

    // Simulateur « Et si… »
    @Published var simSubjectCode: String = ""
    @Published var simOutOf: Double = 20.0
    @Published var simValue: Double = 16.0
    @Published var simCoefficient: Double = 2.0

    // Objectif
    @Published var goalScope: GoalScope = .subject
    @Published var goalSubjectCode: String = ""
    @Published var goalTarget: Double = 15.0
    @Published var goalCoefficient: Double = 2.0

    // Thème & aperçu live 20 s
    @Published var activeTheme: NotEdThemeID = .paper
    @Published var previewSecondsRemaining: Int?
    private var savedThemeBeforePreview: NotEdThemeID = .paper
    private var previewTask: Task<Void, Never>?

    // Export diagnostic JSON anonymisé
    @Published var exportedAnonymizedJson: String?

    private let repository: NotEdRepository
    private let offlineDataCache: OfflineDataCache
    private let welcomeBonusManager: WelcomeBonusManager
    private let themeDefaultsKey = "noted.selectedTheme"
    private let showNonSignificantDefaultsKey = "noted.showNonSignificant"
    private let subjectPillModeDefaultsKey = "noted.subjectPillMode"
    private let edtWeekParityModeDefaultsKey = "noted.edtWeekParityMode"
    private let subjectOrderDefaultsKey = "noted.subjectOrder"
    private let subjectIconsDefaultsKey = "noted.subjectIcons"
    private let subjectColorsDefaultsKey = "noted.subjectColors"
    private let hiddenPeriodsDefaultsKey = "noted.hiddenPeriodCodes"
    private var hasAutoSelectedPeriod = false

    init() {
        let secureSettings = SecureStorage_iosKt.createPlatformSecureSettings(serviceName: NotEdConfig.shared.BUNDLE_ID)
        let secureStorage = SecureStorage(settings: secureSettings, json: NotEdConfig.shared.json)
        let cacheSettings = SecureStorage_iosKt.createPlatformSecureSettings(serviceName: "\(NotEdConfig.shared.BUNDLE_ID).cache")
        let offlineCache = OfflineNotesCache(settings: cacheSettings, json: NotEdConfig.shared.json)
        self.offlineDataCache = OfflineDataCache(settings: cacheSettings, json: NotEdConfig.shared.json)
        let proSettings = SecureStorage_iosKt.createPlatformSecureSettings(serviceName: "\(NotEdConfig.shared.BUNDLE_ID).pro")
        self.welcomeBonusManager = WelcomeBonusManager(settings: proSettings)
        let api = EcoleDirecteApi(
            httpClient: HttpClientFactory_iosKt.createPlatformHttpClient(),
            json: NotEdConfig.shared.json,
            userAgent: EcoleDirecteEndpoints.shared.DEFAULT_USER_AGENT,
            apiVersion: EcoleDirecteEndpoints.shared.DEFAULT_API_VERSION
        )
        self.repository = NotEdRepository(api: api, secureStorage: secureStorage, offlineCache: offlineCache)

        if let stored = UserDefaults.standard.string(forKey: themeDefaultsKey),
           let parsed = NotEdThemeID(rawValue: stored) {
            self.activeTheme = parsed
            self.savedThemeBeforePreview = parsed
        }
        if let storedShowNonSig = UserDefaults.standard.object(forKey: showNonSignificantDefaultsKey) as? Bool {
            self.showNonSignificant = storedShowNonSig
        } else {
            self.showNonSignificant = true
        }
        if let storedMode = UserDefaults.standard.string(forKey: subjectPillModeDefaultsKey),
           let parsedMode = SubjectPillDisplayMode(rawValue: storedMode) {
            self.subjectPillMode = parsedMode
        }
        if let storedParity = UserDefaults.standard.string(forKey: edtWeekParityModeDefaultsKey),
           let parsedParity = EdtWeekParityMode(rawValue: storedParity) {
            self.edtWeekParityMode = parsedParity
        }
        if let storedOrder = UserDefaults.standard.stringArray(forKey: subjectOrderDefaultsKey) {
            self.customSubjectOrder = storedOrder
        }
        if let storedIcons = UserDefaults.standard.dictionary(forKey: subjectIconsDefaultsKey) as? [String: String] {
            self.subjectIconOverrides = storedIcons
        }
        if let storedColors = UserDefaults.standard.dictionary(forKey: subjectColorsDefaultsKey) as? [String: String] {
            self.subjectColorOverrides = storedColors
        }
        if let savedHidden = UserDefaults.standard.stringArray(forKey: hiddenPeriodsDefaultsKey) {
            self.hiddenPeriodCodes = Set(savedHidden)
        }

        restoreSessionIfAvailable()
    }

    private func restoreSessionIfAvailable() {
        guard repository.hasSavedSession(),
              let session = repository.getStoredSession(),
              !session.students.isEmpty else {
            return
        }

        accountName = session.accountName
        accountType = session.accountType
        students = session.students
        _ = welcomeBonusManager.recordFirstRealLoginIfNeeded(nowEpochMillis: Int64(Date().timeIntervalSince1970 * 1000))
        if let savedId = session.selectedStudentId?.int64Value,
           let matched = session.students.first(where: { $0.id == savedId }) {
            selectedStudent = matched
        } else {
            selectedStudent = session.students.first
        }

        if let student = selectedStudent {
            loadHomeworkDoneOverrides(for: student.id)
            loadSeenState(for: student.id)
            loadCachedTimetableWeeks(for: student.id)
            if let cached = repository.loadCachedNotes(studentId: student.id) {
                applyNotesEntry(cached)
            }
            if let cachedHw = offlineDataCache.loadHomework(studentId: student.id) {
                homeworkPayload = cachedHw
                let remaining = cachedHw.days.flatMap { $0.entries }.filter { $0.hasHomework && !seenHomeworkIds.contains($0.id) }
                unseenHomeworkCount = remaining.count
            }
            if let cachedMsg = offlineDataCache.loadMessages(studentId: student.id) {
                messagesPayload = cachedMsg
                homeRecentMessages = Array(cachedMsg.messages.prefix(3))
                if !cachedMsg.folders.isEmpty {
                    knownMessageFolders = cachedMsg.folders
                }
                recordMessageFolderCounts(from: cachedMsg)
            }
        }

        isAuthenticated = true

        Task { [weak self] in
            await self?.refreshNotes()
        }
        Task { [weak self] in
            await self?.refreshHomework()
        }
        Task { [weak self] in
            await self?.refreshMessages(folder: .inbox)
        }
        scheduleBackgroundEdtLoad()
    }

    // MARK: - Connexion & QCM

    func login(identifier: String, password: String) async {
        errorMessage = nil
        isLoading = true
        defer { isLoading = false }

        do {
            let result = try await repository.login(identifier: identifier.trimmingCharacters(in: .whitespacesAndNewlines), password: password)
            await handleLoginResult(result)
        } catch {
            errorMessage = "Impossible de joindre EcoleDirecte : \(error.localizedDescription)"
        }
    }

    func submitDoubleAuth(proposition: String) async {
        errorMessage = nil
        isLoading = true
        defer { isLoading = false }

        do {
            let result = try await repository.confirmDoubleAuthAndLogin(selectedProposition: proposition)
            activeChallenge = nil
            await handleLoginResult(result)
        } catch {
            errorMessage = "Vérification impossible : \(error.localizedDescription)"
        }
    }

    func cancelDoubleAuth() {
        activeChallenge = nil
    }

    private func handleLoginResult(_ result: LoginResult) async {
        switch onEnum(of: result) {
        case .authenticated(let auth):
            isDemoMode = false
            accountName = auth.accountName
            accountType = auth.accountType
            students = auth.students
            selectedStudent = auth.students.first
            _ = welcomeBonusManager.recordFirstRealLoginIfNeeded(nowEpochMillis: Int64(Date().timeIntervalSince1970 * 1000))
            proAccessRevision += 1
            if let student = selectedStudent {
                loadHomeworkDoneOverrides(for: student.id)
                loadSeenState(for: student.id)
                loadCachedTimetableWeeks(for: student.id)
            }
            isAuthenticated = true
            isLoading = false
            Task { [weak self] in
                await self?.refreshNotes()
            }
            Task { [weak self] in
                await self?.refreshHomework()
            }
            Task { [weak self] in
                await self?.refreshMessages(folder: .inbox)
            }
            scheduleBackgroundEdtLoad()
        case .requiresDoubleAuth(let challengeState):
            activeChallenge = challengeState.challenge
        case .failure(let failure):
            errorMessage = failure.message
        }
    }

    func enterDemoMode() {
        errorMessage = nil
        isDemoMode = true
        hasAutoSelectedPeriod = false
        accountName = "Famille Démo"
        accountType = "1"
        students = DemoProfileProvider.shared.demoSiblings
        let primary = DemoProfileProvider.shared.demoStudent
        applyDemoStudent(primary)
        isAuthenticated = true
        activeTab = .home
    }

    private func applyDemoStudent(_ student: StudentSummary) {
        selectedStudent = student
        hasAutoSelectedPeriod = false
        let entry = repository.loadDemoNotesForStudent(studentId: student.id, nowEpochMillis: Int64(Date().timeIntervalSince1970 * 1000))
        applyNotesEntry(entry)
        let todayIso = Self.isoTodayString
        let demoHw = repository.loadDemoHomeworkForStudent(studentId: student.id, todayIso: todayIso)
        homeworkPayload = demoHw
        pastContentDays = []
        homeworkError = nil
        homeworkLastSyncedAt = Date()
        localHomeworkDoneOverrides = [:]
        syncedHomeworkDone = [:]
        // En mode démo, laisse 2 devoirs non vus pour visualiser le badge menu + pastille « New ».
        let allDemoHwIds = demoHw.days.flatMap { $0.entries }.filter { $0.hasHomework }.map(\.id)
        seenHomeworkIds = Set(allDemoHwIds.dropFirst(2))
        unseenHomeworkCount = min(2, allDemoHwIds.count)

        // Précharge la semaine courante + les 2 suivantes pour montrer les badges « EDT » non vus.
        var demoWeeks: [String: [TimetableSlot]] = [:]
        let cal = Calendar(identifier: .iso8601)
        let startOfToday = cal.startOfDay(for: Date())
        let weekday = cal.component(.weekday, from: startOfToday)
        let thisMon = cal.date(byAdding: .day, value: -((weekday + 5) % 7), to: startOfToday) ?? startOfToday
        for offset in -1...2 {
            guard let mon = cal.date(byAdding: .weekOfYear, value: offset, to: thisMon),
                  let fri = cal.date(byAdding: .day, value: 4, to: mon) else { continue }
            let monIso = Self.isoDateFormatter.string(from: mon)
            let friIso = Self.isoDateFormatter.string(from: fri)
            demoWeeks[monIso] = repository.loadDemoTimetableForStudent(studentId: student.id, mondayIso: monIso, fridayIso: friIso).slots
        }
        timetableByWeek = demoWeeks
        timetableDiffsBySlotId = [:]
        seenEdtChangeKeys = []
        pendingSeenEdtDates = []
        recomputeUnseenEdtChangeKeys()
        timetableError = nil
        timetableSyncFeedback = nil
        let demoMail = repository.loadDemoMessagesForStudent(studentId: student.id, folderType: "received", folderId: 0, todayIso: todayIso)
        messagesPayload = demoMail
        knownMessageFolders = demoMail.folders
        homeRecentMessages = Array(demoMail.messages.prefix(3))
        recordMessageFolderCounts(from: demoMail)
        selectedMessageFolder = .inbox
        messageDetailsCache = [:]
        locallyReadMessageIds = []
        messagesError = nil
        messagesLastSyncedAt = Date()
        zoomedGrade = nil
    }

    func selectStudent(_ student: StudentSummary) {
        guard student.id != selectedStudent?.id else { return }
        if isDemoMode {
            applyDemoStudent(student)
            return
        }
        selectedStudent = student
        hasAutoSelectedPeriod = false
        homeworkPayload = nil
        pastContentDays = []
        homeworkError = nil
        homeworkLastSyncedAt = nil
        homeworkSyncFeedback = nil
        syncedHomeworkDone = [:]
        oldestContentCursor = nil
        hasAutoLoadedPastContent = false
        messagesPayload = nil
        homeRecentMessages = []
        knownMessageFolders = []
        knownMessageFolderCounts = [:]
        unreadMessagesServerCount = 0
        locallyReadUnreadIds = []
        unseenGradesCount = 0
        unseenHomeworkCount = 0
        selectedMessageFolder = .inbox
        bgEdtPrefetchTask?.cancel()
        bgEdtPrefetchTask = nil
        timetableByWeek = [:]
        timetableDiffsBySlotId = [:]
        loadingTimetableWeeks = []
        timetableError = nil
        timetableSyncFeedback = nil
        timetableBaseline = [:]
        pendingSeenEdtDates = []
        unseenEdtChangeKeys = []
        seenHomeworkIds = []
        zoomedGrade = nil
        messageDetailsCache = [:]
        locallyReadMessageIds = []
        messagesError = nil
        messagesLastSyncedAt = nil
        messagesSyncFeedback = nil
        loadHomeworkDoneOverrides(for: student.id)
        loadSeenState(for: student.id)
        repository.saveSelectedStudentId(studentId: student.id)
        loadCachedTimetableWeeks(for: student.id)
        recomputeUnseenEdtChangeKeys()
        if let cached = repository.loadCachedNotes(studentId: student.id) {
            applyNotesEntry(cached)
        }
        if let cachedHw = offlineDataCache.loadHomework(studentId: student.id) {
            homeworkPayload = cachedHw
            let remaining = cachedHw.days.flatMap { $0.entries }.filter { $0.hasHomework && !seenHomeworkIds.contains($0.id) }
            unseenHomeworkCount = remaining.count
        }
        if let cachedMsg = offlineDataCache.loadMessages(studentId: student.id) {
            messagesPayload = cachedMsg
            homeRecentMessages = Array(cachedMsg.messages.prefix(3))
            if !cachedMsg.folders.isEmpty {
                knownMessageFolders = cachedMsg.folders
            }
            recordMessageFolderCounts(from: cachedMsg)
        }
        Task { await refreshNotes() }
        Task { await refreshHomework() }
        Task { await refreshMessages(folder: .inbox) }
        scheduleBackgroundEdtLoad()
    }

    private static var isoTodayString: String {
        isoDateFormatter.string(from: Date())
    }

    private static let syncTimeFormatter: DateFormatter = {
        let df = DateFormatter()
        df.locale = Locale(identifier: "fr_FR")
        df.dateFormat = "HH'h'mm"
        return df
    }()

    func refreshHomework() async {
        guard let student = selectedStudent else { return }
        if isDemoMode {
            homeworkPayload = repository.loadDemoHomeworkForStudent(studentId: student.id, todayIso: Self.isoTodayString)
            homeworkError = nil
            let now = Date()
            homeworkLastSyncedAt = now
            showHomeworkFeedback(.refreshed(Self.syncTimeFormatter.string(from: now)))
            return
        }
        guard !isLoadingHomework else { return }

        let hadExistingPayload = homeworkPayload != nil
        isLoadingHomework = true
        defer { isLoadingHomework = false }

        do {
            // Exécute la requête dans une Task détachée pour éviter que SwiftUI `.refreshable`
            // n'annule le téléchargement Ktor si le geste de tirage est relâché rapidement.
            let outcome = try await Task { [repository] in
                try await repository.refreshHomeworkWithAutoReLogin(
                    studentId: student.id,
                    maxDaysToFetch: 14
                )
            }.value

            switch onEnum(of: outcome) {
            case .success(let ok):
                homeworkError = nil
                homeworkPayload = ok.payload
                offlineDataCache.saveHomework(studentId: student.id, payload: ok.payload)
                updateUnseenHomeworkBadge(with: ok.payload)
                let now = Date()
                homeworkLastSyncedAt = now
                syncedHomeworkDone = [:]
                if hadExistingPayload {
                    showHomeworkFeedback(.refreshed(Self.syncTimeFormatter.string(from: now)))
                }
            case .requiresDoubleAuth(let challengeState):
                activeChallenge = challengeState.challenge
            case .failure(let fail):
                #if DEBUG
                print("[notED] refreshHomework failure (requiresLogin=\(fail.requiresLogin)): \(fail.message)")
                #endif
                if fail.requiresLogin {
                    logout(clearError: false)
                    errorMessage = fail.message
                } else {
                    homeworkError = fail.message
                    if hadExistingPayload {
                        showHomeworkFeedback(.refreshFailed)
                    }
                }
            }
        } catch is CancellationError {
            #if DEBUG
            print("[notED] refreshHomework cancelled (ignored)")
            #endif
        } catch {
            let nsErr = error as NSError
            if nsErr.domain == NSURLErrorDomain && nsErr.code == NSURLErrorCancelled {
                #if DEBUG
                print("[notED] refreshHomework URL cancelled (ignored)")
                #endif
                return
            }
            if Task.isCancelled {
                #if DEBUG
                print("[notED] refreshHomework task cancelled (ignored)")
                #endif
                return
            }
            #if DEBUG
            print("[notED] refreshHomework error: \(error.localizedDescription)")
            #endif
            homeworkError = "Erreur de chargement : \(error.localizedDescription)"
            if hadExistingPayload {
                showHomeworkFeedback(.refreshFailed)
            }
        }
    }

    private static let isoDateFormatter: DateFormatter = {
        let df = DateFormatter()
        df.locale = Locale(identifier: "en_US_POSIX")
        df.dateFormat = "yyyy-MM-dd"
        return df
    }()

    /// Cherche en parallèle vers le passé jusqu'à trouver 7 vrais jours avec contenu de séance
    /// (stockés séparément dans `pastContentDays` pour ne JAMAIS polluer l'onglet Devoirs ni l'Accueil).
    func loadMoreContent(targetDays: Int = 7) async {
        guard let student = selectedStudent, !isDemoMode, !isLoadingOlderContent else { return }
        hasAutoLoadedPastContent = true
        isLoadingOlderContent = true
        defer { isLoadingOlderContent = false }

        let cal = Calendar.current
        var cursor = oldestContentCursor ?? cal.startOfDay(for: Date())
        var existingByDate: [String: HomeworkDay] = [:]
        for day in pastContentDays {
            existingByDate[day.date] = day
        }
        let overviewDates = Set((homeworkPayload?.days ?? []).map(\.date))

        var foundContentDays = 0
        var batchesScanned = 0
        let maxBatches = 8

        while foundContentDays < targetDays && batchesScanned < maxBatches {
            var batchDates: [String] = []
            var steps = 0
            while batchDates.count < 5 && steps < 10 {
                guard let prev = cal.date(byAdding: .day, value: -1, to: cursor) else { break }
                cursor = prev
                steps += 1
                let weekday = cal.component(.weekday, from: prev)
                if weekday != 1 && weekday != 7 {
                    let iso = Self.isoDateFormatter.string(from: prev)
                    if existingByDate[iso] == nil && !overviewDates.contains(iso) {
                        batchDates.append(iso)
                    }
                }
            }
            batchesScanned += 1
            guard !batchDates.isEmpty else { continue }

            do {
                let fetched = try await repository.fetchHomeworkDays(studentId: student.id, isoDates: batchDates)
                for day in fetched {
                    // Ne conserve que les entrées ayant un contenu de séance
                    let contentOnly = day.entries.filter { $0.hasSessionContent }
                    if !contentOnly.isEmpty {
                        existingByDate[day.date] = HomeworkDay(date: day.date, entries: contentOnly)
                        foundContentDays += 1
                    }
                }
            } catch {
                #if DEBUG
                print("[notED] loadMoreContent error: \(error.localizedDescription)")
                #endif
                break
            }
        }

        oldestContentCursor = cursor
        pastContentDays = existingByDate.values.sorted { $0.date < $1.date }
    }

    func isHomeworkDone(_ entry: HomeworkEntry) -> Bool {
        if let local = localHomeworkDoneOverrides[entry.id] {
            return local
        }
        if let synced = syncedHomeworkDone[entry.id] {
            return synced
        }
        return entry.isDone
    }

    func toggleHomeworkDone(_ entry: HomeworkEntry) {
        let newValue = !isHomeworkDone(entry)
        localHomeworkDoneOverrides[entry.id] = newValue
        markHomeworkItemSeen(entry.id)
        if let studentId = selectedStudent?.id {
            saveHomeworkDoneOverrides(for: studentId)
            if isDemoMode {
                syncedHomeworkDone[entry.id] = newValue
                localHomeworkDoneOverrides.removeValue(forKey: entry.id)
                saveHomeworkDoneOverrides(for: studentId)
                showHomeworkFeedback(.savedRemote)
                return
            }
            if let hwId = entry.homeworkId?.int64Value {
                homeworkFeedbackTask?.cancel()
                homeworkSyncFeedback = .sending
                Task { @MainActor in
                    let ok = (try? await repository.setHomeworkDone(
                        studentId: studentId,
                        homeworkId: hwId,
                        isDone: newValue
                    ))?.boolValue ?? false
                    if ok {
                        syncedHomeworkDone[entry.id] = newValue
                        localHomeworkDoneOverrides.removeValue(forKey: entry.id)
                        saveHomeworkDoneOverrides(for: studentId)
                        homeworkLastSyncedAt = Date()
                        showHomeworkFeedback(.savedRemote)
                    } else {
                        showHomeworkFeedback(.savedLocalOnly)
                    }
                }
            } else {
                showHomeworkFeedback(.savedLocalOnly)
            }
        }
    }

    private func showHomeworkFeedback(_ feedback: HomeworkSyncFeedback) {
        homeworkFeedbackTask?.cancel()
        homeworkSyncFeedback = feedback
        homeworkFeedbackTask = Task { @MainActor in
            try? await Task.sleep(nanoseconds: 3_000_000_000)
            guard !Task.isCancelled else { return }
            homeworkSyncFeedback = nil
        }
    }

    private func homeworkOverridesKey(for studentId: Int64) -> String {
        "noted.homeworkDone.\(studentId)"
    }

    private func loadHomeworkDoneOverrides(for studentId: Int64) {
        if let saved = UserDefaults.standard.dictionary(forKey: homeworkOverridesKey(for: studentId)) as? [String: Bool] {
            localHomeworkDoneOverrides = saved
        } else {
            localHomeworkDoneOverrides = [:]
        }
    }

    private func saveHomeworkDoneOverrides(for studentId: Int64) {
        UserDefaults.standard.set(localHomeworkDoneOverrides, forKey: homeworkOverridesKey(for: studentId))
    }

    func refreshNotes() async {
        guard let student = selectedStudent else { return }
        if isDemoMode {
            let entry = repository.loadDemoNotesForStudent(studentId: student.id, nowEpochMillis: Int64(Date().timeIntervalSince1970 * 1000))
            applyNotesEntry(entry)
            showNotesFeedback(.refreshed(Self.syncTimeFormatter.string(from: Date())))
            return
        }
        guard !isLoading else { return }

        let hadExistingPayload = notesPayload != nil
        isLoading = true
        defer { isLoading = false }

        do {
            let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
            let outcome = try await Task { [repository] in
                try await repository.refreshNotesWithAutoReLogin(
                    studentId: student.id,
                    nowEpochMillis: nowMs
                )
            }.value
            switch onEnum(of: outcome) {
            case .success(let ok):
                errorMessage = nil
                if let session = repository.getStoredSession() {
                    accountName = session.accountName
                    accountType = session.accountType
                    students = session.students
                }
                applyNotesEntry(ok.entry)
                if hadExistingPayload {
                    showNotesFeedback(.refreshed(Self.syncTimeFormatter.string(from: Date())))
                }
            case .requiresDoubleAuth(let challengeState):
                activeChallenge = challengeState.challenge
            case .failure(let fail):
                #if DEBUG
                print("[notED] refreshNotes failure (requiresLogin=\(fail.requiresLogin)): \(fail.message)")
                #endif
                if fail.requiresLogin {
                    logout(clearError: false)
                    errorMessage = fail.message
                } else if let cached = repository.loadCachedNotes(studentId: student.id), notesPayload == nil {
                    applyNotesEntry(cached)
                    errorMessage = "Hors ligne : affichage des dernières notes enregistrées."
                } else {
                    errorMessage = fail.message
                    if hadExistingPayload {
                        showNotesFeedback(.refreshFailed)
                    }
                }
            }
        } catch is CancellationError {
            #if DEBUG
            print("[notED] refreshNotes cancelled (ignored)")
            #endif
        } catch {
            let nsErr = error as NSError
            if (nsErr.domain == NSURLErrorDomain && nsErr.code == NSURLErrorCancelled) || Task.isCancelled {
                #if DEBUG
                print("[notED] refreshNotes URL/task cancelled (ignored)")
                #endif
                return
            }
            #if DEBUG
            print("[notED] refreshNotes error: \(error.localizedDescription)")
            #endif
            if let cached = repository.loadCachedNotes(studentId: student.id), notesPayload == nil {
                applyNotesEntry(cached)
                errorMessage = "Hors ligne : affichage des dernières notes enregistrées."
            } else {
                errorMessage = "Erreur de chargement : \(error.localizedDescription)"
                if hadExistingPayload {
                    showNotesFeedback(.refreshFailed)
                }
            }
        }
    }

    private func showNotesFeedback(_ feedback: NotesSyncFeedback) {
        notesFeedbackTask?.cancel()
        notesSyncFeedback = feedback
        notesFeedbackTask = Task { @MainActor in
            try? await Task.sleep(nanoseconds: 3_000_000_000)
            guard !Task.isCancelled else { return }
            notesSyncFeedback = nil
        }
    }

    func refreshMessages(folder: MessageFolderSelection? = nil) async {
        guard let student = selectedStudent else { return }
        let targetFolder = folder ?? selectedMessageFolder
        let isSwitchingFolder = targetFolder != selectedMessageFolder
        selectedMessageFolder = targetFolder

        if isDemoMode {
            let demo = repository.loadDemoMessagesForStudent(studentId: student.id, folderType: targetFolder.type, folderId: targetFolder.folderId, todayIso: Self.isoTodayString)
            messagesPayload = demo
            if !demo.folders.isEmpty {
                knownMessageFolders = demo.folders
            }
            if targetFolder.type == "received" && targetFolder.folderId == 0 {
                homeRecentMessages = Array(demo.messages.prefix(3))
            }
            recordMessageFolderCounts(from: demo)
            messagesError = nil
            let now = Date()
            messagesLastSyncedAt = now
            showMessagesFeedback(.refreshed(Self.syncTimeFormatter.string(from: now)))
            return
        }
        guard !isLoadingMessages else { return }

        let hadExistingPayload = messagesPayload != nil && !isSwitchingFolder
        isLoadingMessages = true
        defer { isLoadingMessages = false }

        do {
            let outcome = try await Task { [repository] in
                try await repository.refreshMessagesWithAutoReLogin(
                    fallbackStudentId: student.id,
                    folderType: targetFolder.type,
                    folderId: targetFolder.folderId
                )
            }.value

            switch onEnum(of: outcome) {
            case .success(let ok):
                messagesError = nil
                messagesPayload = ok.payload
                if targetFolder.type == "received" && targetFolder.folderId == 0 {
                    offlineDataCache.saveMessages(studentId: student.id, payload: ok.payload)
                }
                if !ok.payload.folders.isEmpty {
                    knownMessageFolders = ok.payload.folders
                }
                if targetFolder.type == "received" && targetFolder.folderId == 0 {
                    homeRecentMessages = Array(ok.payload.messages.prefix(3))
                }
                recordMessageFolderCounts(from: ok.payload)
                let now = Date()
                messagesLastSyncedAt = now
                if hadExistingPayload {
                    showMessagesFeedback(.refreshed(Self.syncTimeFormatter.string(from: now)))
                }
            case .requiresDoubleAuth(let challengeState):
                activeChallenge = challengeState.challenge
            case .failure(let fail):
                #if DEBUG
                print("[notED] refreshMessages failure (requiresLogin=\(fail.requiresLogin)): \(fail.message)")
                #endif
                if fail.requiresLogin {
                    logout(clearError: false)
                    errorMessage = fail.message
                } else {
                    messagesError = fail.message
                    if hadExistingPayload {
                        showMessagesFeedback(.refreshFailed)
                    }
                }
            }
        } catch is CancellationError {
            #if DEBUG
            print("[notED] refreshMessages cancelled (ignored)")
            #endif
        } catch {
            let nsErr = error as NSError
            if nsErr.domain == NSURLErrorDomain && nsErr.code == NSURLErrorCancelled {
                #if DEBUG
                print("[notED] refreshMessages URL cancelled (ignored)")
                #endif
                return
            }
            if Task.isCancelled {
                #if DEBUG
                print("[notED] refreshMessages task cancelled (ignored)")
                #endif
                return
            }
            #if DEBUG
            print("[notED] refreshMessages error: \(error.localizedDescription)")
            #endif
            messagesError = "Erreur de chargement : \(error.localizedDescription)"
            if hadExistingPayload {
                showMessagesFeedback(.refreshFailed)
            }
        }
    }

    func loadMessageDetail(for message: MailMessage) async -> MessageDetail? {
        if let cached = messageDetailsCache[message.id] {
            markMessageReadLocally(message)
            return cached
        }
        if !message.contentText.isEmpty {
            let detail = MessageDetail(
                id: message.id,
                contentText: message.contentText,
                isRead: true,
                attachments: message.attachments
            )
            messageDetailsCache[message.id] = detail
            markMessageReadLocally(message)
            return detail
        }
        guard let student = selectedStudent, !isDemoMode else { return nil }
        do {
            let isSent = message.folderType == "sent"
            let fetched = try await Task { [repository] in
                try await repository.fetchMessageDetail(
                    fallbackStudentId: student.id,
                    messageId: message.id,
                    isSentFolder: isSent
                )
            }.value
            if let fetched {
                if !fetched.contentText.isEmpty {
                    messageDetailsCache[message.id] = fetched
                }
                markMessageReadLocally(message)
                return fetched
            }
        } catch {
            #if DEBUG
            print("[notED] loadMessageDetail error: \(error.localizedDescription)")
            #endif
        }
        return nil
    }

    func isMessageRead(_ message: MailMessage) -> Bool {
        message.isRead || locallyReadMessageIds.contains(message.id)
    }

    private func recordMessageFolderCounts(from payload: MessagesPayload) {
        if let v = payload.receivedCount?.intValue { knownMessageFolderCounts["received"] = v }
        if let v = payload.sentCount?.intValue { knownMessageFolderCounts["sent"] = v }
        if let v = payload.draftCount?.intValue { knownMessageFolderCounts["draft"] = v }
        if let v = payload.archivedCount?.intValue { knownMessageFolderCounts["archived"] = v }
        if payload.folderType == "received" && payload.folderId == 0 {
            unreadMessagesServerCount = Int(payload.unreadCount)
            locallyReadUnreadIds = []
        }
    }

    func markMessageReadLocally(_ message: MailMessage) {
        locallyReadMessageIds.insert(message.id)
        if !message.isRead && message.folderType == "received" {
            locallyReadUnreadIds.insert(message.id)
        }
        // Met à jour directement `messagesPayload` et `homeRecentMessages` pour un rendu lu instantané partout.
        func asRead(_ item: MailMessage) -> MailMessage {
            guard item.id == message.id, !item.isRead else { return item }
            return MailMessage(
                id: item.id,
                subject: item.subject,
                date: item.date,
                isRead: true,
                isAnswered: item.isAnswered,
                isTransferred: item.isTransferred,
                senderName: item.senderName,
                senderRole: item.senderRole,
                senderFunction: item.senderFunction,
                senderId: item.senderId,
                folderType: item.folderType,
                folderId: item.folderId,
                contentText: item.contentText,
                attachments: item.attachments
            )
        }
        if let payload = messagesPayload {
            let updatedList = payload.messages.map(asRead)
            messagesPayload = MessagesPayload(
                folderType: payload.folderType,
                folderId: payload.folderId,
                messages: updatedList,
                folders: payload.folders,
                unreadCount: Int32(updatedList.filter { !$0.isRead && !locallyReadMessageIds.contains($0.id) }.count),
                receivedCount: payload.receivedCount,
                sentCount: payload.sentCount,
                draftCount: payload.draftCount,
                archivedCount: payload.archivedCount,
                rawDetailKeys: payload.rawDetailKeys
            )
            if payload.folderType == "received" && payload.folderId == 0 {
                homeRecentMessages = Array(updatedList.prefix(3))
            } else {
                homeRecentMessages = homeRecentMessages.map(asRead)
            }
        } else {
            homeRecentMessages = homeRecentMessages.map(asRead)
        }
    }

    // MARK: - Badges nouveautés (Devoirs & EDT)

    private func seenGradeIdsKey(for studentId: Int64) -> String {
        "noted.seenGradeIds.\(studentId)"
    }

    private func seenHomeworkIdsKey(for studentId: Int64) -> String {
        "noted.seenHomeworkIds.\(studentId)"
    }

    private func seenEdtChangeKeysKey(for studentId: Int64) -> String {
        "noted.seenEdtChangeKeys.\(studentId)"
    }

    private func loadSeenState(for studentId: Int64) {
        if let hw = UserDefaults.standard.stringArray(forKey: seenHomeworkIdsKey(for: studentId)) {
            seenHomeworkIds = Set(hw)
        } else {
            seenHomeworkIds = []
        }
        if let edt = UserDefaults.standard.stringArray(forKey: seenEdtChangeKeysKey(for: studentId)) {
            seenEdtChangeKeys = Set(edt)
        } else {
            seenEdtChangeKeys = []
        }
        pendingSeenEdtDates = []
    }

    func isHomeworkNew(_ entry: HomeworkEntry) -> Bool {
        entry.hasHomework && !seenHomeworkIds.contains(entry.id)
    }

    private func markHomeworkItemSeen(_ id: String) {
        guard seenHomeworkIds.insert(id).inserted else { return }
        if let student = selectedStudent, !isDemoMode {
            UserDefaults.standard.set(Array(seenHomeworkIds), forKey: seenHomeworkIdsKey(for: student.id))
        }
        if let payload = homeworkPayload {
            unseenHomeworkCount = currentHomeworkIds(from: payload).subtracting(seenHomeworkIds).count
        }
    }

    private func currentGradeIds(from payload: NotesPayloadDto) -> Set<String> {
        Set(payload.notes.map { "\($0.id)" })
    }

    private func currentHomeworkIds(from payload: HomeworkPayload) -> Set<String> {
        var ids: Set<String> = []
        for day in payload.days {
            for entry in day.entries where entry.hasHomework {
                ids.insert(entry.id)
            }
        }
        return ids
    }

    private func updateUnseenGradesBadge(with payload: NotesPayloadDto) {
        guard let student = selectedStudent, !isDemoMode else {
            unseenGradesCount = 0
            return
        }
        let allIds = currentGradeIds(from: payload)
        let key = seenGradeIdsKey(for: student.id)
        guard let stored = UserDefaults.standard.stringArray(forKey: key) else {
            // 1er lancement pour cet élève : on initialise sans faux positif.
            UserDefaults.standard.set(Array(allIds), forKey: key)
            unseenGradesCount = 0
            return
        }
        let seen = Set(stored)
        if activeTab == .notes {
            UserDefaults.standard.set(Array(seen.union(allIds)), forKey: key)
            unseenGradesCount = 0
        } else {
            unseenGradesCount = allIds.subtracting(seen).count
        }
    }

    func markAllCurrentGradesSeen() {
        guard let student = selectedStudent, !isDemoMode, let payload = notesPayload else {
            unseenGradesCount = 0
            return
        }
        let key = seenGradeIdsKey(for: student.id)
        let seen = Set(UserDefaults.standard.stringArray(forKey: key) ?? [])
        let merged = seen.union(currentGradeIds(from: payload))
        UserDefaults.standard.set(Array(merged), forKey: key)
        unseenGradesCount = 0
    }

    private func updateUnseenHomeworkBadge(with payload: HomeworkPayload) {
        guard let student = selectedStudent, !isDemoMode else {
            unseenHomeworkCount = 0
            return
        }
        let allIds = currentHomeworkIds(from: payload)
        let key = seenHomeworkIdsKey(for: student.id)
        guard let stored = UserDefaults.standard.stringArray(forKey: key) else {
            // 1er lancement réel : on initialise sans faux positif.
            seenHomeworkIds = allIds
            UserDefaults.standard.set(Array(allIds), forKey: key)
            unseenHomeworkCount = 0
            return
        }
        seenHomeworkIds = Set(stored)
        unseenHomeworkCount = allIds.subtracting(seenHomeworkIds).count
    }

    func markAllCurrentHomeworkSeen() {
        guard let payload = homeworkPayload else {
            unseenHomeworkCount = 0
            return
        }
        let allIds = currentHomeworkIds(from: payload)
        seenHomeworkIds.formUnion(allIds)
        if let student = selectedStudent, !isDemoMode {
            UserDefaults.standard.set(Array(seenHomeworkIds), forKey: seenHomeworkIdsKey(for: student.id))
        }
        unseenHomeworkCount = 0
    }

    /// Télécharge une pièce jointe (`PIECE_JOINTE` ou `FICHIER_CDT`) vers un fichier temporaire
    /// prêt pour QuickLook. Renvoie `nil` en mode démo ou si EcoleDirecte refuse le téléchargement.
    func downloadAttachmentToTempFile(
        fileId: Int64,
        fileType: String,
        fileName: String
    ) async -> URL? {
        guard !isDemoMode, fileId > 0 else { return nil }
        let normalizedType = fileType.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !normalizedType.isEmpty else { return nil }

        do {
            let kotlinBytes = try await Task { [repository] in
                try await repository.downloadAttachment(fileId: fileId, fileType: normalizedType)
            }.value
            guard let kotlinBytes, kotlinBytes.size > 0 else { return nil }

            let count = Int(kotlinBytes.size)
            var data = Data(count: count)
            data.withUnsafeMutableBytes { rawBuffer in
                guard let base = rawBuffer.baseAddress?.assumingMemoryBound(to: Int8.self) else { return }
                for i in 0..<count {
                    base[i] = kotlinBytes.get(index: Int32(i))
                }
            }

            let safeName = Self.sanitizedTempFilename(raw: fileName, fileId: fileId, bytes: data)
            let url = FileManager.default.temporaryDirectory.appendingPathComponent(safeName)
            try data.write(to: url, options: .atomic)
            return url
        } catch {
            #if DEBUG
            print("[notED] downloadAttachment error: \(error.localizedDescription)")
            #endif
            return nil
        }
    }

    private static func sanitizedTempFilename(raw: String, fileId: Int64, bytes: Data) -> String {
        let invalid = CharacterSet(charactersIn: "/:\\?%*|\"<>")
        let cleaned = raw
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .components(separatedBy: invalid)
            .joined(separator: "_")
        var name = cleaned.isEmpty ? "document_\(fileId)" : cleaned
        if (name as NSString).pathExtension.isEmpty {
            let ext = sniffedFileExtension(from: bytes)
            name += ext
        }
        return name
    }

    private static func sniffedFileExtension(from data: Data) -> String {
        let prefix = Array(data.prefix(4))
        if prefix.count >= 4 && prefix == [0x25, 0x50, 0x44, 0x46] { return ".pdf" } // %PDF
        if prefix.count >= 4 && prefix == [0x89, 0x50, 0x4E, 0x47] { return ".png" } // PNG
        if prefix.count >= 3 && prefix.prefix(3) == [0xFF, 0xD8, 0xFF] { return ".jpg" } // JPEG
        if prefix.count >= 2 && prefix.prefix(2) == [0x50, 0x4B] { return ".zip" } // ZIP / Office
        return ".pdf"
    }

    private func showMessagesFeedback(_ feedback: MessagesSyncFeedback) {
        messagesFeedbackTask?.cancel()
        messagesSyncFeedback = feedback
        messagesFeedbackTask = Task { @MainActor in
            try? await Task.sleep(nanoseconds: 3_000_000_000)
            guard !Task.isCancelled else { return }
            messagesSyncFeedback = nil
        }
    }

    // MARK: - Emploi du temps (EDT + préchargement silencieux 4 semaines + badges non vus)

    private func timetableBaselineKey(for studentId: Int64) -> String {
        "noted.edtBaseline.\(studentId)"
    }

    private func timetableDiffsKey(for studentId: Int64) -> String {
        "noted.edtDiffs.\(studentId)"
    }

    private func timetableWeekCacheKey(for studentId: Int64, mondayIso: String) -> String {
        "noted.edtWeek.\(studentId).\(mondayIso)"
    }

    private func loadTimetableBaselineIfNeeded(for studentId: Int64) {
        if timetableBaseline.isEmpty,
           let data = UserDefaults.standard.data(forKey: timetableBaselineKey(for: studentId)),
           let decoded = try? JSONDecoder().decode([String: TimetableSlotSnapshot].self, from: data) {
            timetableBaseline = decoded
        }
        if timetableDiffsBySlotId.isEmpty,
           let data = UserDefaults.standard.data(forKey: timetableDiffsKey(for: studentId)),
           let decoded = try? JSONDecoder().decode([String: TimetableSlotDiff].self, from: data) {
            timetableDiffsBySlotId = decoded
        }
    }

    private func persistTimetableBaseline(for studentId: Int64) {
        if let data = try? JSONEncoder().encode(timetableBaseline) {
            UserDefaults.standard.set(data, forKey: timetableBaselineKey(for: studentId))
        }
        if let data = try? JSONEncoder().encode(timetableDiffsBySlotId) {
            UserDefaults.standard.set(data, forKey: timetableDiffsKey(for: studentId))
        }
    }

    private func saveCachedTimetableWeek(studentId: Int64, mondayIso: String, slots: [TimetableSlot]) {
        struct CachedSlot: Codable {
            let id: String
            let subjectCode: String
            let subjectName: String
            let teacherName: String
            let room: String
            let startDate: String
            let endDate: String
            let isCancelled: Bool
            let isModified: Bool
            let isExempt: Bool
            let typeCours: String
            let colorHex: String
            let text: String
        }
        let encoded = slots.map {
            CachedSlot(
                id: $0.id, subjectCode: $0.subjectCode, subjectName: $0.subjectName,
                teacherName: $0.teacherName, room: $0.room, startDate: $0.startDate,
                endDate: $0.endDate, isCancelled: $0.isCancelled, isModified: $0.isModified,
                isExempt: $0.isExempt, typeCours: $0.typeCours, colorHex: $0.colorHex, text: $0.text
            )
        }
        if let data = try? JSONEncoder().encode(encoded) {
            UserDefaults.standard.set(data, forKey: timetableWeekCacheKey(for: studentId, mondayIso: mondayIso))
        }
    }

    private func loadCachedTimetableWeeks(for studentId: Int64) {
        loadTimetableBaselineIfNeeded(for: studentId)
        struct CachedSlot: Codable {
            let id: String
            let subjectCode: String
            let subjectName: String
            let teacherName: String
            let room: String
            let startDate: String
            let endDate: String
            let isCancelled: Bool
            let isModified: Bool
            let isExempt: Bool
            let typeCours: String
            let colorHex: String
            let text: String
        }
        var cal = Calendar(identifier: .iso8601)
        cal.firstWeekday = 2
        let start = cal.startOfDay(for: Date())
        let wd = cal.component(.weekday, from: start)
        let thisMon = cal.date(byAdding: .day, value: -((wd + 5) % 7), to: start) ?? start

        var loaded: [String: [TimetableSlot]] = [:]
        for offset in 0...4 {
            guard let mon = cal.date(byAdding: .weekOfYear, value: offset, to: thisMon) else { continue }
            let monIso = Self.isoDateFormatter.string(from: mon)
            if let data = UserDefaults.standard.data(forKey: timetableWeekCacheKey(for: studentId, mondayIso: monIso)),
               let decoded = try? JSONDecoder().decode([CachedSlot].self, from: data) {
                loaded[monIso] = decoded.map {
                    TimetableSlot(
                        id: $0.id, subjectCode: $0.subjectCode, subjectName: $0.subjectName,
                        teacherName: $0.teacherName, room: $0.room, startDate: $0.startDate,
                        endDate: $0.endDate, isCancelled: $0.isCancelled, isModified: $0.isModified,
                        isExempt: $0.isExempt, typeCours: $0.typeCours, colorHex: $0.colorHex, text: $0.text
                    )
                }
            }
        }
        if !loaded.isEmpty {
            timetableByWeek = loaded
            recomputeUnseenEdtChangeKeys()
        }
    }

    private func edtChangeKey(for slot: TimetableSlot) -> String {
        let day = String(slot.startDate.prefix(10))
        return "\(day)|\(slot.id)"
    }

    private func recomputeUnseenEdtChangeKeys() {
        let todayIso = Self.isoTodayString
        var keys: Set<String> = []
        for slots in timetableByWeek.values {
            for slot in slots {
                let day = String(slot.startDate.prefix(10))
                guard day.count == 10, day >= todayIso else { continue }
                let hasChange = slot.isCancelled || slot.isModified || (timetableDiffsBySlotId[slot.id]?.hasAnyDiff == true)
                guard hasChange else { continue }
                let key = edtChangeKey(for: slot)
                if !seenEdtChangeKeys.contains(key) {
                    keys.insert(key)
                }
            }
        }
        unseenEdtChangeKeys = keys
    }

    func isEdtDayHasUnseenChange(_ dateIso: String) -> Bool {
        let prefix = "\(String(dateIso.prefix(10)))|"
        return unseenEdtChangeKeys.contains { $0.hasPrefix(prefix) }
    }

    func queueEdtDaySeen(_ dateIso: String) {
        pendingSeenEdtDates.insert(String(dateIso.prefix(10)))
    }

    func flushEdtDaySeen(excluding excludedDateIso: String? = nil) {
        let toFlush = pendingSeenEdtDates.filter { excludedDateIso == nil || $0 != excludedDateIso }
        guard !toFlush.isEmpty else { return }
        pendingSeenEdtDates.subtract(toFlush)

        var didAdd = false
        for key in unseenEdtChangeKeys {
            let day = String(key.prefix(10))
            if toFlush.contains(day) && seenEdtChangeKeys.insert(key).inserted {
                didAdd = true
            }
        }
        if didAdd {
            if let student = selectedStudent, !isDemoMode {
                UserDefaults.standard.set(Array(seenEdtChangeKeys), forKey: seenEdtChangeKeysKey(for: student.id))
            }
            recomputeUnseenEdtChangeKeys()
        }
    }

    func scheduleBackgroundEdtLoad() {
        guard let student = selectedStudent, !isDemoMode else { return }
        bgEdtPrefetchTask?.cancel()
        bgEdtPrefetchTask = Task { [weak self] in
            guard let self else { return }
            var cal = Calendar(identifier: .iso8601)
            cal.firstWeekday = 2
            let today = cal.startOfDay(for: Date())
            let wd = cal.component(.weekday, from: today)
            let thisMon = cal.date(byAdding: .day, value: -((wd + 5) % 7), to: today) ?? today
            let thisFri = cal.date(byAdding: .day, value: 4, to: thisMon) ?? thisMon
            await self.refreshTimetable(
                mondayIso: Self.isoDateFormatter.string(from: thisMon),
                sundayIso: Self.isoDateFormatter.string(from: thisFri),
                showToast: false,
                silentIfCached: true
            )
            // Laisse les requêtes prioritaires (Notes, Devoirs, Messages) respirer puis charge 4 semaines en 1 seul appel silencieux.
            try? await Task.sleep(nanoseconds: 650_000_000)
            guard !Task.isCancelled, self.selectedStudent?.id == student.id else { return }
            await self.prefetchUpcomingWeeksSilently(studentId: student.id, fromMonday: thisMon, weeksCount: 4)
        }
    }

    private func prefetchUpcomingWeeksSilently(studentId: Int64, fromMonday: Date, weeksCount: Int) async {
        var cal = Calendar(identifier: .iso8601)
        cal.firstWeekday = 2
        guard let startMon = cal.date(byAdding: .weekOfYear, value: 1, to: fromMonday),
              let endFri = cal.date(byAdding: .day, value: (weeksCount - 1) * 7 + 4, to: startMon) else {
            return
        }
        let rangeStart = Self.isoDateFormatter.string(from: startMon)
        let rangeEnd = Self.isoDateFormatter.string(from: endFri)
        guard let outcome = try? await Task.detached(priority: .utility, operation: { [repository] in
            try await repository.refreshTimetableWithAutoReLogin(
                studentId: studentId,
                dateDebut: rangeStart,
                dateFin: rangeEnd
            )
        }).value else { return }
        guard case .success(let ok) = onEnum(of: outcome),
              selectedStudent?.id == studentId else { return }

        loadTimetableBaselineIfNeeded(for: studentId)
        computeTimetableDiffs(for: ok.payload.slots, studentId: studentId)

        var byWeek: [String: [TimetableSlot]] = [:]
        for slot in ok.payload.slots {
            let dayStr = String(slot.startDate.prefix(10))
            guard let date = Self.isoDateFormatter.date(from: dayStr) else { continue }
            let wd = cal.component(.weekday, from: date)
            let mon = cal.date(byAdding: .day, value: -((wd + 5) % 7), to: date) ?? date
            let monIso = Self.isoDateFormatter.string(from: mon)
            byWeek[monIso, default: []].append(slot)
        }

        for i in 0..<weeksCount {
            guard let mon = cal.date(byAdding: .weekOfYear, value: i, to: startMon) else { continue }
            let monIso = Self.isoDateFormatter.string(from: mon)
            let weekSlots = (byWeek[monIso] ?? []).sorted { $0.startDate < $1.startDate }
            timetableByWeek[monIso] = weekSlots
            saveCachedTimetableWeek(studentId: studentId, mondayIso: monIso, slots: weekSlots)
        }
        recomputeUnseenEdtChangeKeys()
    }

    func refreshTimetable(
        mondayIso: String,
        sundayIso: String,
        showToast: Bool = false,
        silentIfCached: Bool = false
    ) async {
        guard let student = selectedStudent else { return }
        if isDemoMode {
            let demo = repository.loadDemoTimetableForStudent(studentId: student.id, mondayIso: mondayIso, fridayIso: sundayIso)
            timetableByWeek[mondayIso] = demo.slots
            recomputeUnseenEdtChangeKeys()
            timetableError = nil
            if showToast {
                showTimetableFeedback(.refreshed(Self.syncTimeFormatter.string(from: Date())))
            }
            return
        }
        guard !loadingTimetableWeeks.contains(mondayIso) else { return }

        loadTimetableBaselineIfNeeded(for: student.id)
        let hadWeek = timetableByWeek[mondayIso] != nil
        let showSpinner = showToast || !(silentIfCached && hadWeek)
        if showSpinner {
            loadingTimetableWeeks.insert(mondayIso)
        }
        defer {
            if showSpinner {
                loadingTimetableWeeks.remove(mondayIso)
            }
        }

        do {
            let outcome = try await Task { [repository] in
                try await repository.refreshTimetableWithAutoReLogin(
                    studentId: student.id,
                    dateDebut: mondayIso,
                    dateFin: sundayIso
                )
            }.value

            switch onEnum(of: outcome) {
            case .success(let ok):
                timetableError = nil
                let slots = ok.payload.slots
                computeTimetableDiffs(for: slots, studentId: student.id)
                timetableByWeek[mondayIso] = slots
                saveCachedTimetableWeek(studentId: student.id, mondayIso: mondayIso, slots: slots)
                recomputeUnseenEdtChangeKeys()
                if showToast {
                    showTimetableFeedback(.refreshed(Self.syncTimeFormatter.string(from: Date())))
                }
            case .requiresDoubleAuth(let challengeState):
                activeChallenge = challengeState.challenge
            case .failure(let fail):
                #if DEBUG
                print("[notED] refreshTimetable failure (requiresLogin=\(fail.requiresLogin)): \(fail.message)")
                #endif
                if fail.requiresLogin {
                    logout(clearError: false)
                    errorMessage = fail.message
                } else {
                    if showSpinner { timetableError = fail.message }
                    if showToast {
                        showTimetableFeedback(.refreshFailed)
                    }
                }
            }
        } catch is CancellationError {
            #if DEBUG
            print("[notED] refreshTimetable cancelled (ignored)")
            #endif
        } catch {
            let nsErr = error as NSError
            if nsErr.domain == NSURLErrorDomain && nsErr.code == NSURLErrorCancelled {
                return
            }
            if Task.isCancelled { return }
            #if DEBUG
            print("[notED] refreshTimetable error: \(error.localizedDescription)")
            #endif
            if showSpinner {
                timetableError = "Erreur de chargement : \(error.localizedDescription)"
            }
            if showToast {
                showTimetableFeedback(.refreshFailed)
            }
        }
    }

    private func computeTimetableDiffs(for slots: [TimetableSlot], studentId: Int64) {
        var didChange = false
        for slot in slots {
            let current = TimetableSlotSnapshot(
                room: slot.room,
                teacherName: slot.teacherName,
                isCancelled: slot.isCancelled
            )
            if let previous = timetableBaseline[slot.id] {
                let roomDiff = (previous.room != current.room && !previous.room.isEmpty) ? previous.room : nil
                let teacherDiff = (previous.teacherName != current.teacherName && !previous.teacherName.isEmpty) ? previous.teacherName : nil
                let newlyCancelled = (!previous.isCancelled && current.isCancelled)
                if roomDiff != nil || teacherDiff != nil || newlyCancelled {
                    timetableDiffsBySlotId[slot.id] = TimetableSlotDiff(
                        previousRoom: roomDiff,
                        previousTeacher: teacherDiff,
                        newlyCancelled: newlyCancelled
                    )
                    timetableBaseline[slot.id] = current
                    didChange = true
                }
            } else {
                timetableBaseline[slot.id] = current
                didChange = true
            }
        }
        if didChange {
            persistTimetableBaseline(for: studentId)
        }
    }

    private func showTimetableFeedback(_ feedback: TimetableSyncFeedback) {
        timetableFeedbackTask?.cancel()
        timetableSyncFeedback = feedback
        timetableFeedbackTask = Task { @MainActor in
            try? await Task.sleep(nanoseconds: 3_000_000_000)
            guard !Task.isCancelled else { return }
            timetableSyncFeedback = nil
        }
    }

    /// Associe un nom d'expéditeur (ex. `Mme Martin`) à la matière correspondante
    /// via les professeurs présents dans les notes (`DisciplineDto.professeurs`) et le cahier de textes (`nomProf`).
    func resolveSubject(forSenderName rawName: String) -> (code: String, name: String)? {
        let targetTokens = Self.normalizedPersonTokens(rawName)
        guard !targetTokens.isEmpty else { return nil }

        // 1. Correspondance via les notes (professeurs par discipline)
        if let periods = notesPayload?.periodes {
            for period in periods {
                guard let disciplines = period.ensembleMatieres?.disciplines else { continue }
                for discipline in disciplines {
                    for teacher in discipline.professeurs {
                        if Self.personTokensMatch(targetTokens, Self.normalizedPersonTokens(teacher.nom)) {
                            let code = discipline.codeMatiere.isEmpty ? discipline.discipline : discipline.codeMatiere
                            let name = discipline.discipline.isEmpty ? code : discipline.discipline
                            return (code: code, name: name)
                        }
                    }
                }
            }
        }

        // 2. Correspondance via le cahier de textes (`nomProf`)
        let allDays = (homeworkPayload?.days ?? []) + pastContentDays
        for day in allDays {
            for entry in day.entries where !entry.teacherName.isEmpty {
                if Self.personTokensMatch(targetTokens, Self.normalizedPersonTokens(entry.teacherName)) {
                    let code = entry.subjectCode.isEmpty ? entry.subjectName : entry.subjectCode
                    let name = entry.subjectName.isEmpty ? code : entry.subjectName
                    return (code: code, name: name)
                }
            }
        }

        return nil
    }

    private static let civilityTokens: Set<String> = [
        "m", "mr", "mme", "mlle", "mrs", "ms", "dr", "prof", "monsieur", "madame", "mademoiselle"
    ]

    private static func normalizedPersonTokens(_ raw: String) -> Set<String> {
        let folded = raw
            .folding(options: [.diacriticInsensitive, .caseInsensitive], locale: Locale(identifier: "fr_FR"))
            .replacingOccurrences(of: ".", with: " ")
            .replacingOccurrences(of: ",", with: " ")
            .replacingOccurrences(of: "'", with: " ")
            .replacingOccurrences(of: "’", with: " ")
        let parts = folded
            .split(whereSeparator: { !$0.isLetter && !$0.isNumber })
            .map(String.init)
            .filter { $0.count > 1 && !civilityTokens.contains($0) }
        return Set(parts)
    }

    private static func personTokensMatch(_ lhs: Set<String>, _ rhs: Set<String>) -> Bool {
        guard !lhs.isEmpty, !rhs.isEmpty else { return false }
        if lhs == rhs { return true }
        // Si tous les tokens du nom le plus court apparaissent dans le plus long (ex: "Martin" dans "Camille Martin")
        let smaller = lhs.count <= rhs.count ? lhs : rhs
        let larger = lhs.count <= rhs.count ? rhs : lhs
        return !smaller.isEmpty && smaller.isSubset(of: larger)
    }

    func logout(clearError: Bool = true) {
        stopThemePreview(revert: false)
        repository.logout()
        isAuthenticated = false
        isDemoMode = false
        accountName = ""
        accountType = ""
        students = []
        selectedStudent = nil
        notesPayload = nil
        rawNotesJson = nil
        notesSyncFeedback = nil
        notesFeedbackTask?.cancel()
        lastSyncedAt = nil
        allPeriodOptions = []
        hasAutoSelectedPeriod = false
        activeChallenge = nil
        isSettingsPresented = false
        currentSummary = nil
        periodComparisonBars = []
        shouldShowPeriodHistogram = false
        sortedSubjects = []
        chronologicalGrades = []
        annualPeriodBoundaries = []
        evolutionStepIndexByDate = [:]
        allPeriodGradesChrono = []
        homeworkPayload = nil
        pastContentDays = []
        homeworkError = nil
        homeworkLastSyncedAt = nil
        homeworkSyncFeedback = nil
        homeworkFeedbackTask?.cancel()
        isLoadingHomework = false
        isLoadingOlderContent = false
        hasAutoLoadedPastContent = false
        oldestContentCursor = nil
        localHomeworkDoneOverrides = [:]
        syncedHomeworkDone = [:]
        messagesPayload = nil
        homeRecentMessages = []
        knownMessageFolders = []
        knownMessageFolderCounts = [:]
        unreadMessagesServerCount = 0
        locallyReadUnreadIds = []
        unseenGradesCount = 0
        unseenHomeworkCount = 0
        selectedMessageFolder = .inbox
        bgEdtPrefetchTask?.cancel()
        bgEdtPrefetchTask = nil
        timetableByWeek = [:]
        timetableDiffsBySlotId = [:]
        loadingTimetableWeeks = []
        timetableError = nil
        timetableSyncFeedback = nil
        timetableBaseline = [:]
        seenEdtChangeKeys = []
        pendingSeenEdtDates = []
        unseenEdtChangeKeys = []
        seenHomeworkIds = []
        zoomedGrade = nil
        messageDetailsCache = [:]
        locallyReadMessageIds = []
        messagesError = nil
        messagesLastSyncedAt = nil
        messagesSyncFeedback = nil
        messagesFeedbackTask?.cancel()
        isLoadingMessages = false
        pendingNotesSubjectCode = nil
        pendingNotesGradeId = nil
        pendingResetNotesToGeneral = false
        currentPeriodCodeForHome = ""
        homePeriodSummary = nil
        homeRecentGrades = []
        activeTab = .home
        if clearError {
            errorMessage = nil
        }
    }

    private func applyNotesEntry(_ entry: CachedNotesEntry) {
        isApplyingNotesEntry = true
        defer { isApplyingNotesEntry = false }

        notesPayload = entry.payload
        rawNotesJson = entry.rawJson
        lastSyncedAt = Date(timeIntervalSince1970: Double(entry.syncedAtEpochMillis) / 1000.0)
        updateUnseenGradesBadge(with: entry.payload)

        let periods = AverageCalculator.shared.selectablePeriods(payload: entry.payload)
        var options = periods.map {
            let short = AverageCalculator.shared.shortPeriodLabel(periodLabel: $0.periode, periodCode: $0.codePeriode)
            let full = $0.periode.trimmingCharacters(in: .whitespacesAndNewlines)
            return PeriodOption(
                code: $0.codePeriode,
                shortLabel: short,
                fullLabel: full.isEmpty ? short : full
            )
        }
        options.append(PeriodOption(
            code: AverageCalculator.shared.ANNUAL_PERIOD_CODE,
            shortLabel: "Année",
            fullLabel: "Année complète"
        ))
        allPeriodOptions = options

        let visibleOptions = periodOptions
        let activeByDate = detectActivePeriodCode(payload: entry.payload, visibleOptions: visibleOptions)
        let included = activeRealPeriodCodes
        let comparison = AverageCalculator.shared.computePeriodComparison(
            payload: entry.payload,
            includedPeriodCodes: included.isEmpty ? nil : included
        )
            .filter { bar in visibleOptions.contains(where: { $0.code == bar.periodCode }) }
        let resolvedHomeCode = activeByDate
            ?? comparison.last?.periodCode
            ?? visibleOptions.first?.code
            ?? AverageCalculator.shared.ANNUAL_PERIOD_CODE
        currentPeriodCodeForHome = resolvedHomeCode

        let homeSummary = AverageCalculator.shared.computePeriod(
            payload: entry.payload,
            periodCode: resolvedHomeCode,
            simulatedGrades: [],
            includedPeriodCodes: included.isEmpty ? nil : included
        )
        homePeriodSummary = homeSummary
        homeRecentGrades = Array(
            AverageCalculator.shared.allChronologicalGrades(summary: homeSummary)
                .filter { $0.isCountedInAverage && $0.valueOn20 != nil }
                .prefix(10)
        )

        if !hasAutoSelectedPeriod || !visibleOptions.contains(where: { $0.code == selectedPeriodCode }) {
            selectedPeriodCode = resolvedHomeCode
            hasAutoSelectedPeriod = true
        }

        recomputeAllDerivedData()

        if let firstSubject = currentSummary?.subjects.first {
            if simSubjectCode.isEmpty { simSubjectCode = firstSubject.code }
            if goalSubjectCode.isEmpty { goalSubjectCode = firstSubject.code }
        }
    }

    /// Détermine la période en cours en comparant la date du jour aux `dateDebut` / `dateFin` EcoleDirecte.
    private func detectActivePeriodCode(payload: NotesPayloadDto, visibleOptions: [PeriodOption]) -> String? {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM-dd"
        let today = formatter.string(from: Date())

        let visibleCodes = Set(visibleOptions.map(\.code))
        let matches = AverageCalculator.shared.selectablePeriods(payload: payload).compactMap { period -> (code: String, start: String)? in
            guard visibleCodes.contains(period.codePeriode) else { return nil }
            let start = String(period.dateDebut.trimmingCharacters(in: .whitespacesAndNewlines).prefix(10))
            let end = String(period.dateFin.trimmingCharacters(in: .whitespacesAndNewlines).prefix(10))
            guard start.count == 10, end.count == 10 else { return nil }
            guard start <= today && today <= end else { return nil }
            return (period.codePeriode, start)
        }

        return matches.max(by: { $0.start < $1.start })?.code
    }

    // MARK: - Données calculées (mises en cache)

    /// Codes des périodes réelles (hors `Année`) actuellement activées dans Réglages → Périodes.
    private var activeRealPeriodCodes: Set<String> {
        let codes = periodOptions
            .map(\.code)
            .filter { $0 != AverageCalculator.shared.ANNUAL_PERIOD_CODE }
        return Set(codes)
    }

    private func recomputeAllDerivedData() {
        recomputePeriodComparison()
        recomputePeriodSummary()
    }

    private func recomputePeriodComparison() {
        guard let payload = notesPayload else {
            periodComparisonBars = []
            shouldShowPeriodHistogram = false
            return
        }
        let included = activeRealPeriodCodes
        var bars = AverageCalculator.shared.computePeriodComparison(
            payload: payload,
            includedPeriodCodes: included.isEmpty ? nil : included
        )
        if bars.count >= 2 {
            let annual = AverageCalculator.shared.computeAnnualSummary(
                payload: payload,
                simulatedGrades: [],
                includedPeriodCodes: included.isEmpty ? nil : included
            )
            if let annualAvg = annual.generalAverage {
                bars.append(
                    PeriodBarEntry(
                        periodCode: AverageCalculator.shared.ANNUAL_PERIOD_CODE,
                        shortLabel: "Année",
                        average: annualAvg.doubleValue,
                        classAverage: annual.classGeneralAverage
                    )
                )
            }
        }
        periodComparisonBars = bars
        updateHistogramVisibility()
    }

    private func updateHistogramVisibility() {
        guard let firstCode = periodOptions.first?.code else {
            shouldShowPeriodHistogram = false
            return
        }
        let realBarsCount = periodComparisonBars.filter { $0.periodCode != AverageCalculator.shared.ANNUAL_PERIOD_CODE }.count
        shouldShowPeriodHistogram = selectedPeriodCode != firstCode && realBarsCount >= 2
    }

    private func recomputePeriodSummary() {
        guard let payload = notesPayload else {
            currentSummary = nil
            sortedSubjects = []
            allPeriodGradesChrono = []
            chronologicalGrades = []
            annualPeriodBoundaries = []
            evolutionStepIndexByDate = [:]
            shouldShowPeriodHistogram = false
            return
        }
        let included = activeRealPeriodCodes
        let summary = AverageCalculator.shared.computePeriod(
            payload: payload,
            periodCode: selectedPeriodCode,
            simulatedGrades: [],
            includedPeriodCodes: included.isEmpty ? nil : included
        )
        currentSummary = summary
        allPeriodGradesChrono = AverageCalculator.shared.allChronologicalGrades(summary: summary)
        recomputeFilteredGrades()
        recomputeSortedSubjects()
        recomputeEvolutionLookups(summary: summary)
        updateHistogramVisibility()
    }

    private func recomputeFilteredGrades() {
        chronologicalGrades = allPeriodGradesChrono.filter { showNonSignificant || !$0.isHiddenNonCounted }
    }

    private func recomputeSortedSubjects() {
        let subjects = currentSummary?.subjects ?? []
        if customSubjectOrder.isEmpty {
            sortedSubjects = subjects.sorted { lhs, rhs in
                if lhs.coefficient != rhs.coefficient {
                    return lhs.coefficient > rhs.coefficient
                }
                return lhs.name.localizedCaseInsensitiveCompare(rhs.name) == .orderedAscending
            }
            return
        }

        let indexByCode = Dictionary(uniqueKeysWithValues: customSubjectOrder.enumerated().map { ($1, $0) })
        sortedSubjects = subjects.sorted { lhs, rhs in
            let li = indexByCode[lhs.code] ?? Int.max
            let ri = indexByCode[rhs.code] ?? Int.max
            if li != ri {
                return li < ri
            }
            return lhs.name.localizedCaseInsensitiveCompare(rhs.name) == .orderedAscending
        }
    }

    private func recomputeEvolutionLookups(summary: PeriodSummary) {
        var stepByDate: [String: Int] = [:]
        for (idx, pt) in summary.evolution.enumerated() {
            if stepByDate[pt.date] == nil {
                stepByDate[pt.date] = idx
            }
        }
        evolutionStepIndexByDate = stepByDate

        guard selectedPeriodCode == AverageCalculator.shared.ANNUAL_PERIOD_CODE else {
            annualPeriodBoundaries = []
            return
        }

        var periodByDate: [String: (code: String, label: String)] = [:]
        let counted = summary.subjects.flatMap { $0.grades }
            .filter { $0.isCountedInAverage }
            .sorted { ($0.date, $0.id) < ($1.date, $1.id) }
        for g in counted {
            periodByDate[g.date] = (g.periodCode, g.periodShortLabel)
        }

        var boundaries: [EvolutionPeriodBoundary] = []
        var prevCode: String?
        for (idx, pt) in summary.evolution.enumerated() {
            guard let info = periodByDate[pt.date], !info.code.isEmpty else { continue }
            if let prev = prevCode, info.code != prev, !info.label.isEmpty {
                boundaries.append(EvolutionPeriodBoundary(x: Double(idx) - 0.5, label: info.label))
            }
            prevCode = info.code
        }
        annualPeriodBoundaries = boundaries
    }

    /// Recherche O(1) de l'index de courbe pour une date donnée (avec repli sur la date précédente).
    func stepIndex(forDate date: String) -> Int? {
        if let exact = evolutionStepIndexByDate[date] {
            return exact
        }
        guard let evo = currentSummary?.evolution, !evo.isEmpty else { return nil }
        return evo.lastIndex(where: { $0.date <= date }) ?? 0
    }

    func moveSubject(code: String, direction: Int) {
        var order = sortedSubjects.map(\.code)
        guard let idx = order.firstIndex(of: code) else { return }
        let target = idx + direction
        guard target >= 0 && target < order.count else { return }
        order.swapAt(idx, target)
        customSubjectOrder = order
        UserDefaults.standard.set(order, forKey: subjectOrderDefaultsKey)
        recomputeSortedSubjects()
    }

    func sortSubjectsAlphabetically() {
        let order = (currentSummary?.subjects ?? [])
            .sorted { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
            .map(\.code)
        customSubjectOrder = order
        UserDefaults.standard.set(order, forKey: subjectOrderDefaultsKey)
        recomputeSortedSubjects()
    }

    func sortSubjectsByCoefficientDescending() {
        let order = (currentSummary?.subjects ?? [])
            .sorted { lhs, rhs in
                if lhs.coefficient != rhs.coefficient {
                    return lhs.coefficient > rhs.coefficient
                }
                return lhs.name.localizedCaseInsensitiveCompare(rhs.name) == .orderedAscending
            }
            .map(\.code)
        customSubjectOrder = order
        UserDefaults.standard.set(order, forKey: subjectOrderDefaultsKey)
        recomputeSortedSubjects()
    }

    func subjectIcon(for subject: ComputedSubject) -> SubjectIconChoice {
        subjectIcon(forCode: subject.code, name: subject.name)
    }

    func subjectIcon(forCode code: String, name: String) -> SubjectIconChoice {
        if let raw = subjectIconOverrides[code],
           let stored = SubjectIconChoice.fromStorage(raw) {
            return stored
        }
        return SubjectIconCatalog.defaultIcon(code: code, name: name)
    }

    func setSubjectIcon(code: String, icon: SubjectIconChoice) {
        subjectIconOverrides[code] = icon.storageValue
        UserDefaults.standard.set(subjectIconOverrides, forKey: subjectIconsDefaultsKey)
    }

    func subjectColor(for subject: ComputedSubject) -> SubjectPaletteColor {
        subjectColor(forCode: subject.code, name: subject.name)
    }

    func subjectColor(forCode code: String, name: String) -> SubjectPaletteColor {
        if let colorId = subjectColorOverrides[code],
           let stored = SubjectIconCatalog.color(id: colorId) {
            return stored
        }
        return SubjectIconCatalog.defaultColor(code: code, name: name)
    }

    /// Couleur d'accent de la matière appliquée aux barres de progression.
    func barAccentOverride(forSubjectCode code: String, name: String) -> Color? {
        subjectColor(forCode: code, name: name).color
    }

    func setSubjectColor(code: String, colorId: String) {
        subjectColorOverrides[code] = colorId
        UserDefaults.standard.set(subjectColorOverrides, forKey: subjectColorsDefaultsKey)
    }

    func resetSubjectStyle(code: String) {
        subjectIconOverrides.removeValue(forKey: code)
        subjectColorOverrides.removeValue(forKey: code)
        UserDefaults.standard.set(subjectIconOverrides, forKey: subjectIconsDefaultsKey)
        UserDefaults.standard.set(subjectColorOverrides, forKey: subjectColorsDefaultsKey)
    }

    var simulationComparison: SimulationComparison? {
        guard let payload = notesPayload, !simSubjectCode.isEmpty else { return nil }
        let sim = SimulatedGrade(
            id: "preview",
            subjectCode: simSubjectCode,
            subSubjectCode: "",
            title: "Note simulée",
            value: simValue,
            outOf: simOutOf,
            coefficient: simCoefficient
        )
        let included = activeRealPeriodCodes
        return AverageCalculator.shared.compareWithSimulation(
            payload: payload,
            periodCode: selectedPeriodCode,
            simulatedGrades: [sim],
            includedPeriodCodes: included.isEmpty ? nil : included
        )
    }

    var goalResult: TargetGradeResult? {
        guard let summary = currentSummary else { return nil }
        switch goalScope {
        case .subject:
            guard let subject = summary.subjects.first(where: { $0.code == goalSubjectCode }) else { return nil }
            return TargetGradeCalculator.shared.calculateRequiredGrade(
                subject: subject,
                targetAverageOn20: goalTarget,
                nextCoefficient: goalCoefficient,
                outOf: 20.0
            )
        case .general:
            return TargetGradeCalculator.shared.calculateRequiredGradeForGeneralAverage(
                periodSummary: summary,
                subjectCode: goalSubjectCode,
                targetGeneralAverageOn20: goalTarget,
                nextCoefficient: goalCoefficient,
                outOf: 20.0
            )
        }
    }

    // MARK: - Thèmes & preview live 20 s

    func selectTheme(_ theme: NotEdThemeID, isProUnlocked: Bool) {
        if !theme.isPro || isProUnlocked {
            stopThemePreview(revert: false)
            activeTheme = theme
            savedThemeBeforePreview = theme
            UserDefaults.standard.set(theme.rawValue, forKey: themeDefaultsKey)
            return
        }

        if previewTask == nil {
            savedThemeBeforePreview = activeTheme
        }
        activeTheme = theme
        previewSecondsRemaining = 20
        previewTask?.cancel()
        previewTask = Task { [weak self] in
            for remaining in stride(from: 19, through: 0, by: -1) {
                try? await Task.sleep(nanoseconds: 1_000_000_000)
                if Task.isCancelled { return }
                await MainActor.run {
                    if remaining > 0 {
                        self?.previewSecondsRemaining = remaining
                    } else {
                        self?.stopThemePreview(revert: true)
                    }
                }
            }
        }
    }

    func commitPreviewedThemeAsPermanent() {
        stopThemePreview(revert: false)
        savedThemeBeforePreview = activeTheme
        UserDefaults.standard.set(activeTheme.rawValue, forKey: themeDefaultsKey)
    }

    func enforceThemeEntitlement(isProUnlocked: Bool) {
        if !isProUnlocked && activeTheme.isPro && previewTask == nil {
            activeTheme = .paper
            savedThemeBeforePreview = .paper
            UserDefaults.standard.set(NotEdThemeID.paper.rawValue, forKey: themeDefaultsKey)
        }
    }

    // MARK: - Pack PRO & accès de bienvenue 30 jours

    func proAccess(storeKit: StoreKitManager) -> ProAccessSnapshot {
        _ = proAccessRevision
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
        return welcomeBonusManager.evaluate(
            nowEpochMillis: nowMs,
            isPurchasedPro: storeKit.isPurchasedPro,
            isDemoMode: isDemoMode
        )
    }

    func effectiveIsProUnlocked(storeKit: StoreKitManager) -> Bool {
        if !StoreKitManager.paywallEnabled { return true }
        return proAccess(storeKit: storeKit).isUnlocked
    }

    func openPackProSettings() {
        openSettingsOnProPage = true
        isSettingsPresented = true
    }

    func presentWelcomeExpiredOverlay() {
        isWelcomeExpiredPresented = true
    }

    func checkAndPresentWelcomeOverlayIfNeeded(storeKit: StoreKitManager) {
        guard isAuthenticated, !isDemoMode, activeChallenge == nil else { return }
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
        if welcomeBonusManager.shouldShowWelcomeOverlay(
            nowEpochMillis: nowMs,
            isPurchasedPro: storeKit.isPurchasedPro,
            isDemoMode: isDemoMode
        ) {
            welcomeReminderDaysRemaining = nil
            isWelcomeExpiredPresented = false
            isWelcomeBonusPresented = true
        } else if welcomeBonusManager.shouldShowExpiredOverlay(
            nowEpochMillis: nowMs,
            isPurchasedPro: storeKit.isPurchasedPro,
            isDemoMode: isDemoMode
        ) {
            welcomeReminderDaysRemaining = nil
            isWelcomeBonusPresented = false
            isWelcomeExpiredPresented = true
        } else if let remaining = welcomeBonusManager.pendingReminderDaysRemaining(
            nowEpochMillis: nowMs,
            isPurchasedPro: storeKit.isPurchasedPro,
            isDemoMode: isDemoMode
        )?.intValue {
            welcomeReminderDaysRemaining = remaining
        }
    }

    func dismissWelcomeBonusOverlay() {
        welcomeBonusManager.markWelcomeOverlayShown()
        isWelcomeBonusPresented = false
    }

    func dismissWelcomeExpiredOverlay() {
        welcomeBonusManager.markExpiredOverlayShown()
        isWelcomeExpiredPresented = false
    }

    func openPackProFromExpired() {
        dismissWelcomeExpiredOverlay()
        openPackProSettings()
    }

    func dismissWelcomeReminder() {
        if let days = welcomeReminderDaysRemaining {
            welcomeBonusManager.markReminderShown(daysRemaining: Int32(days))
        }
        welcomeReminderDaysRemaining = nil
    }

    func openPackProFromReminder() {
        dismissWelcomeReminder()
        openPackProSettings()
    }

    #if DEBUG
    func debugSimulateWelcomeEnded() {
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
        welcomeBonusManager.debugSimulateExpired(nowEpochMillis: nowMs)
        welcomeReminderDaysRemaining = nil
        isWelcomeBonusPresented = false
        proAccessRevision += 1
        isSettingsPresented = false
        if isAuthenticated && !isDemoMode {
            isWelcomeExpiredPresented = true
        }
    }

    func debugSimulateThreeDaysLeft() {
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
        welcomeBonusManager.debugSimulateDaysRemaining(daysRemaining: 3, nowEpochMillis: nowMs)
        proAccessRevision += 1
        isSettingsPresented = false
        if isAuthenticated && !isDemoMode {
            isWelcomeBonusPresented = false
            isWelcomeExpiredPresented = false
            welcomeReminderDaysRemaining = 3
        }
    }

    func debugResetWelcomeToDayZero() {
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
        welcomeBonusManager.debugResetToDayZero(nowEpochMillis: nowMs)
        welcomeReminderDaysRemaining = nil
        isWelcomeExpiredPresented = false
        proAccessRevision += 1
        isSettingsPresented = false
        if isAuthenticated && !isDemoMode {
            isWelcomeBonusPresented = true
        }
    }
    #endif

    private func stopThemePreview(revert: Bool) {
        previewTask?.cancel()
        previewTask = nil
        previewSecondsRemaining = nil
        if revert {
            activeTheme = savedThemeBeforePreview
        }
    }

    // MARK: - Diagnostic JSON anonymisé

    func prepareAnonymizedExport() {
        guard let student = selectedStudent else { return }
        exportedAnonymizedJson = repository.exportAnonymizedNotesJson(student: student, rawJson: rawNotesJson)
    }
}

enum GoalScope: String, CaseIterable {
    case subject = "Matière"
    case general = "Générale"
}

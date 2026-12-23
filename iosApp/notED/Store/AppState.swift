import Foundation
import SwiftUI
import Combine
import NotEdShared

enum AppTab: Hashable {
    case bilan
    case subjects
    case simulator
    case settings
}

struct PeriodOption: Identifiable, Equatable {
    let code: String
    let shortLabel: String
    var id: String { code }
}

@MainActor
final class AppState: ObservableObject {
    // Session & navigation
    @Published var isAuthenticated = false
    @Published var isDemoMode = false
    @Published var activeTab: AppTab = .bilan
    @Published var isLoading = false
    @Published var errorMessage: String?

    // Double authentification QCM (code 250)
    @Published var activeChallenge: DoubleAuthChallenge?

    // Comptes / élèves (gratuit pour toute la fratrie)
    @Published var students: [StudentSummary] = []
    @Published var selectedStudent: StudentSummary?

    // Notes & périodes dynamiques (trimestres T1/T2/T3 ou semestres S1/S2 + Année)
    @Published var notesPayload: NotesPayloadDto?
    @Published var rawNotesJson: String?
    @Published var lastSyncedAt: Date?
    @Published var periodOptions: [PeriodOption] = []
    @Published var selectedPeriodCode: String = AverageCalculator.shared.ANNUAL_PERIOD_CODE
    @Published var showNonSignificant = false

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
    @Published var activeTheme: NotEdThemeID = .native
    @Published var previewSecondsRemaining: Int?
    private var savedThemeBeforePreview: NotEdThemeID = .native
    private var previewTask: Task<Void, Never>?

    // Export diagnostic JSON anonymisé
    @Published var exportedAnonymizedJson: String?

    private let repository: NotEdRepository
    private let themeDefaultsKey = "noted.selectedTheme"

    init() {
        let secureSettings = SecureStorage_iosKt.createPlatformSecureSettings(serviceName: NotEdConfig.shared.BUNDLE_ID)
        let secureStorage = SecureStorage(settings: secureSettings, json: NotEdConfig.shared.json)
        let cacheSettings = SecureStorage_iosKt.createPlatformSecureSettings(serviceName: "\(NotEdConfig.shared.BUNDLE_ID).cache")
        let offlineCache = OfflineNotesCache(settings: cacheSettings, json: NotEdConfig.shared.json)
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
            students = auth.students
            selectedStudent = auth.students.first
            isAuthenticated = true
            await refreshNotes()
        case .requiresDoubleAuth(let challengeState):
            activeChallenge = challengeState.challenge
        case .failure(let failure):
            errorMessage = failure.message
        }
    }

    func enterDemoMode() {
        errorMessage = nil
        isDemoMode = true
        students = DemoProfileProvider.shared.demoSiblings
        selectedStudent = DemoProfileProvider.shared.demoStudent
        let entry = repository.loadDemoNotes(nowEpochMillis: Int64(Date().timeIntervalSince1970 * 1000))
        applyNotesEntry(entry)
        isAuthenticated = true
        activeTab = .bilan
    }

    func selectStudent(_ student: StudentSummary) {
        guard student.id != selectedStudent?.id else { return }
        selectedStudent = student
        if isDemoMode {
            let entry = repository.loadDemoNotes(nowEpochMillis: Int64(Date().timeIntervalSince1970 * 1000))
            applyNotesEntry(entry)
        } else {
            if let cached = repository.loadCachedNotes(studentId: student.id) {
                applyNotesEntry(cached)
            }
            Task { await refreshNotes() }
        }
    }

    func refreshNotes() async {
        guard let student = selectedStudent else { return }
        if isDemoMode {
            let entry = repository.loadDemoNotes(nowEpochMillis: Int64(Date().timeIntervalSince1970 * 1000))
            applyNotesEntry(entry)
            return
        }

        isLoading = true
        defer { isLoading = false }

        do {
            let entry = try await repository.fetchNotes(
                studentId: student.id,
                nowEpochMillis: Int64(Date().timeIntervalSince1970 * 1000)
            )
            applyNotesEntry(entry)
        } catch {
            if let cached = repository.loadCachedNotes(studentId: student.id) {
                applyNotesEntry(cached)
                errorMessage = "Hors ligne : affichage des dernières notes enregistrées."
            } else {
                errorMessage = "Erreur de chargement : \(error.localizedDescription)"
            }
        }
    }

    func logout() {
        stopThemePreview(revert: false)
        repository.logout()
        isAuthenticated = false
        isDemoMode = false
        students = []
        selectedStudent = nil
        notesPayload = nil
        rawNotesJson = nil
        lastSyncedAt = nil
        activeChallenge = nil
        activeTab = .bilan
    }

    private func applyNotesEntry(_ entry: CachedNotesEntry) {
        notesPayload = entry.payload
        rawNotesJson = entry.rawJson
        lastSyncedAt = Date(timeIntervalSince1970: Double(entry.syncedAtEpochMillis) / 1000.0)

        let periods = AverageCalculator.shared.selectablePeriods(payload: entry.payload)
        var options = periods.map {
            PeriodOption(
                code: $0.codePeriode,
                shortLabel: AverageCalculator.shared.shortPeriodLabel(periodLabel: $0.periode, periodCode: $0.codePeriode)
            )
        }
        options.append(PeriodOption(code: AverageCalculator.shared.ANNUAL_PERIOD_CODE, shortLabel: "Année"))
        periodOptions = options

        if !options.contains(where: { $0.code == selectedPeriodCode }) {
            // Sélectionner la dernière période ayant des notes (sinon la première)
            let comparison = AverageCalculator.shared.computePeriodComparison(payload: entry.payload)
            selectedPeriodCode = comparison.last?.periodCode ?? options.first?.code ?? AverageCalculator.shared.ANNUAL_PERIOD_CODE
        }

        if let firstSubject = currentSummary?.subjects.first {
            if simSubjectCode.isEmpty { simSubjectCode = firstSubject.code }
            if goalSubjectCode.isEmpty { goalSubjectCode = firstSubject.code }
        }
    }

    // MARK: - Données calculées

    var currentSummary: PeriodSummary? {
        guard let payload = notesPayload else { return nil }
        return AverageCalculator.shared.computePeriod(
            payload: payload,
            periodCode: selectedPeriodCode,
            simulatedGrades: []
        )
    }

    var periodComparisonBars: [PeriodBarEntry] {
        guard let payload = notesPayload else { return [] }
        return AverageCalculator.shared.computePeriodComparison(payload: payload)
    }

    var shouldShowPeriodHistogram: Bool {
        guard let firstCode = periodOptions.first?.code else { return false }
        return selectedPeriodCode != firstCode && periodComparisonBars.count >= 2
    }

    var chronologicalGrades: [ComputedGrade] {
        guard let summary = currentSummary else { return [] }
        return AverageCalculator.shared.allChronologicalGrades(summary: summary)
            .filter { showNonSignificant || $0.isSignificant }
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
        return AverageCalculator.shared.compareWithSimulation(
            payload: payload,
            periodCode: selectedPeriodCode,
            simulatedGrades: [sim]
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
            activeTheme = .native
            savedThemeBeforePreview = .native
            UserDefaults.standard.set(NotEdThemeID.native.rawValue, forKey: themeDefaultsKey)
        }
    }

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

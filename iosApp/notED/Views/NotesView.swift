import SwiftUI
import NotEdShared

/// Vue **Notes** (UX v3 — List–Detail harmonisé avec Android) :
/// - Vue d'ensemble : Radar allégé (10 pointillé + 20) et carte héro `MOY-GEN` fixes en haut,
///   liste des matières compacte sans séparateurs scrollable en dessous.
/// - Téléphone (`!isWide`) : clic ouvre la vue détail en conservant la toolbar du haut ET la barre d'onglets du bas.
/// - iPad / Mac (`isWide`) : 2 colonnes côte à côte (liste à gauche, détail ouvert à droite).
/// - Détail : encart héro en haut, courbe dynamique avec légende au milieu,
///   liste compacte des évaluations (plus récentes en haut, date + barre compacte, séparateurs entre périodes uniquement).
///   Scroll libre de la liste ; courbe -> liste synchronisée ; clic sur une évaluation -> zoom flouté centré.
struct NotesView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.colorScheme) private var colorScheme

    /// `nil` = vue d'ensemble (sur téléphone) · `notesGeneralDetailKey` = détail `MOY-GEN` · sinon code matière.
    @State private var selectedDetailKey: String?
    @State private var availableWidth: CGFloat = 390

    private var isWide: Bool {
        availableWidth >= 700
    }

    var body: some View {
        let theme = appState.activeTheme
        let p = theme.palette
        let isDark = (theme.preferredColorScheme ?? colorScheme) == .dark
        let subjects = appState.sortedSubjects
        let isAnnual = appState.selectedPeriodCode == AverageCalculator.shared.ANNUAL_PERIOD_CODE

        NavigationStack {
            VStack(spacing: 0) {
                SharedHeaderView(appState: appState, showPeriodBar: true)

                if let summary = appState.currentSummary {
                    if isWide {
                        let activeKey: String = {
                            if let selectedDetailKey,
                               selectedDetailKey == notesGeneralDetailKey || subjects.contains(where: { $0.code == selectedDetailKey }) {
                                return selectedDetailKey
                            }
                            return notesGeneralDetailKey
                        }()
                        let activeSubject = activeKey == notesGeneralDetailKey ? nil : subjects.first(where: { $0.code == activeKey })

                        HStack(alignment: .top, spacing: 14) {
                            NotesOverviewPane(
                                summary: summary,
                                subjects: subjects,
                                theme: theme,
                                isDark: isDark,
                                selectedDetailKey: activeKey,
                                onOpenDetail: { key in
                                    withAnimation(.snappy(duration: 0.2)) {
                                        selectedDetailKey = key
                                    }
                                },
                                horizontalPadding: 0
                            )
                            .frame(maxWidth: .infinity, maxHeight: .infinity)

                            NotesDetailPane(
                                summary: summary,
                                subject: activeSubject,
                                isAnnual: isAnnual,
                                showNonSignificant: appState.showNonSignificant,
                                theme: theme,
                                isDark: isDark,
                                showBackHeader: false,
                                onBack: {},
                                horizontalPadding: 0
                            )
                            .id("\(appState.selectedPeriodCode)_\(activeKey)_\(appState.showNonSignificant)")
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                        }
                        .padding(.horizontal, 16)
                    } else if let activeKey = selectedDetailKey {
                        let activeSubject = activeKey == notesGeneralDetailKey ? nil : subjects.first(where: { $0.code == activeKey })
                        NotesDetailPane(
                            summary: summary,
                            subject: activeSubject,
                            isAnnual: isAnnual,
                            showNonSignificant: appState.showNonSignificant,
                            theme: theme,
                            isDark: isDark,
                            showBackHeader: true,
                            onBack: {
                                withAnimation(.snappy(duration: 0.2)) {
                                    selectedDetailKey = nil
                                }
                            },
                            horizontalPadding: 16
                        )
                        .id("\(appState.selectedPeriodCode)_\(activeKey)_\(appState.showNonSignificant)")
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                    } else {
                        NotesOverviewPane(
                            summary: summary,
                            subjects: subjects,
                            theme: theme,
                            isDark: isDark,
                            selectedDetailKey: nil,
                            onOpenDetail: { key in
                                withAnimation(.snappy(duration: 0.2)) {
                                    selectedDetailKey = key
                                }
                            },
                            horizontalPadding: 16
                        )
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                    }
                } else if appState.isLoading {
                    Spacer()
                    ProgressView("Chargement des notes…")
                    Spacer()
                } else {
                    Spacer()
                    Text("Aucune note disponible pour cette période.")
                        .foregroundStyle(p.muted)
                    Spacer()
                }
            }
            .background {
                ThemeBackgroundView(theme: theme)
            }
            .onGeometryChange(for: CGFloat.self) { proxy in
                proxy.size.width
            } action: { newWidth in
                if abs(newWidth - availableWidth) > 1 {
                    availableWidth = newWidth
                }
            }
            .onChange(of: appState.selectedStudent?.id) { _, _ in
                selectedDetailKey = nil
            }
            .onAppear {
                applyPendingNotesNavigation()
            }
            .onChange(of: appState.pendingNotesSubjectCode) { _, _ in
                applyPendingNotesNavigation()
            }
            .onChange(of: appState.pendingNotesGradeId) { _, _ in
                applyPendingNotesNavigation()
            }
            .onChange(of: appState.pendingResetNotesToGeneral) { _, _ in
                applyPendingNotesNavigation()
            }
            .toolbar(.hidden, for: .navigationBar)
        }
    }

    private func applyPendingNotesNavigation() {
        if appState.pendingResetNotesToGeneral {
            appState.pendingResetNotesToGeneral = false
            selectedDetailKey = nil
            return
        }
        if let target = appState.pendingNotesSubjectCode {
            appState.pendingNotesSubjectCode = nil
            appState.pendingNotesGradeId = nil
            selectedDetailKey = target
        }
    }
}

// MARK: - Vue d'ensemble (Radar + MOY-GEN fixes en haut, matières compactes sans séparateurs en dessous)

private struct NotesOverviewPane: View {
    @EnvironmentObject private var appState: AppState

    let summary: PeriodSummary
    let subjects: [ComputedSubject]
    let theme: NotEdThemeID
    let isDark: Bool
    let selectedDetailKey: String?
    let onOpenDetail: (String) -> Void
    let horizontalPadding: CGFloat

    var body: some View {
        let p = theme.palette
        let subjectsWithAvg = subjects.filter { $0.average != nil }

        VStack(spacing: 10) {
            // 1. Radar allégé (fixe en haut)
            RadarChartView(summary: summary, theme: theme, showCenterAverage: false, chartHeight: 195)
                .equatable()
                .padding(.horizontal, 8)
                .padding(.vertical, 8)
                .notEdCard(theme: theme)

            // 2. Carte héro Moyenne générale (fixe sous le radar)
            if let genAvg = summary.generalAverage?.doubleValue {
                let isSelected = selectedDetailKey == notesGeneralDetailKey
                Button {
                    onOpenDetail(notesGeneralDetailKey)
                } label: {
                    HStack(spacing: 6) {
                        CompactWeatherGradeBar(
                            value: genAvg,
                            outOf: 20,
                            classAverage: summary.classGeneralAverage?.doubleValue,
                            classMin: summary.classGeneralMin?.doubleValue,
                            classMax: summary.classGeneralMax?.doubleValue,
                            barColor: p.accent,
                            theme: theme,
                            isDark: isDark,
                            isAverage: true,
                            isHero: true,
                            showClassLabels: true
                        ) {
                            HStack(spacing: 4) {
                                Image(systemName: "square.grid.2x2")
                                    .font(.system(size: 10, weight: .semibold))
                                Text("MOY-GEN")
                                    .font(theme.uiFont(size: 11, weight: .semibold))
                                    .lineLimit(1)
                            }
                            .foregroundStyle(p.isHighlighter ? p.accent.highlighterPastelForeground : (isDark ? .white.opacity(0.92) : p.accent))
                            .padding(.horizontal, 8)
                            .padding(.vertical, 4)
                            .modifier(
                                NotEdPillSurfaceModifier(
                                    theme: theme,
                                    color: p.isHighlighter ? p.accent : p.cardFill,
                                    isActive: false,
                                    isDark: isDark,
                                    strokeColor: p.accent.opacity(0.55),
                                    strokeWidth: 1.2,
                                    paperBacking: p.cardFill
                                )
                            )
                            .fixedSize(horizontal: true, vertical: false)
                        }
                        Image(systemName: "chevron.right")
                            .font(.system(size: 13, weight: .bold))
                            .foregroundStyle(p.accent)
                    }
                    .padding(.leading, 12)
                    .padding(.trailing, 10)
                    .padding(.vertical, 10)
                    .background(
                        isSelected ? p.accentSoft : p.accentSoft.opacity(isDark ? 0.22 : 0.14),
                        in: RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                    )
                    .notEdCard(theme: theme)
                    .overlay(
                        RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                            .stroke(p.accent.opacity(isSelected ? 0.90 : 0.50), lineWidth: isSelected ? 2 : 1.3)
                    )
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
            }

            // 3. Liste des matières compacte sans séparateurs (seule zone scrollable)
            if !subjectsWithAvg.isEmpty {
                ZStack(alignment: .top) {
                    ScrollView {
                        LazyVStack(spacing: 0) {
                            ForEach(subjectsWithAvg, id: \.code) { subject in
                                let isSelected = selectedDetailKey == subject.code
                                let avg = subject.average?.doubleValue ?? 0
                                let color = appState.subjectColor(for: subject).color
                                let icon = appState.subjectIcon(for: subject)
                                let rawCode = subject.code.trimmingCharacters(in: .whitespacesAndNewlines)
                                let pillLabel = rawCode.isEmpty ? String(subject.name.prefix(4)).uppercased() : rawCode.uppercased()

                                Button {
                                    onOpenDetail(subject.code)
                                } label: {
                                    HStack(spacing: 6) {
                                        CompactWeatherGradeBar(
                                            value: avg,
                                            outOf: 20,
                                            classAverage: subject.classAverage?.doubleValue,
                                            classMin: subject.classMin?.doubleValue,
                                            classMax: subject.classMax?.doubleValue,
                                            barColor: color,
                                            theme: theme,
                                            isDark: isDark,
                                            isAverage: true,
                                            isHero: false,
                                            showClassLabels: false
                                        ) {
                                            SubjectPillBadge(
                                                label: pillLabel,
                                                icon: icon,
                                                color: color,
                                                pillMode: .iconAndText,
                                                theme: theme,
                                                isSelected: false,
                                                isDark: isDark,
                                                compact: true
                                            )
                                        }
                                        Image(systemName: "chevron.right")
                                            .font(.system(size: 11.5, weight: .bold))
                                            .foregroundStyle(isSelected ? p.accent : p.muted)
                                    }
                                    .padding(.leading, 12)
                                    .padding(.trailing, 10)
                                    .padding(.vertical, 5)
                                    .background(isSelected ? p.accentSoft : .clear)
                                    .contentShape(Rectangle())
                                }
                                .buttonStyle(.plain)
                            }
                        }
                        .padding(.vertical, 4)
                    }
                    .refreshable {
                        await appState.refreshNotes()
                    }
                    .background(RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous).fill(p.cardFill))
                    .clipShape(RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous))
                    .overlay(RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous).stroke(p.cardBorder, lineWidth: 1))

                    NotesSyncToastView(appState: appState, theme: theme)
                        .padding(.top, 8)
                        .zIndex(20)
                }
                .padding(.bottom, 10)
            }
        }
        .padding(.horizontal, horizontalPadding)
        .padding(.top, 4)
    }
}

// MARK: - Vue détail UX v3 (Héro en haut -> Courbe avec légende -> Liste compacte plus récente en haut)

private struct NotesDetailPane: View {
    @EnvironmentObject private var appState: AppState

    let summary: PeriodSummary
    let subject: ComputedSubject?
    let isAnnual: Bool
    let showNonSignificant: Bool
    let theme: NotEdThemeID
    let isDark: Bool
    let showBackHeader: Bool
    let onBack: () -> Void
    let horizontalPadding: CGFloat

    private let grades: [ComputedGrade]
    private let evolutionPoints: [EvolutionPoint]
    private let gradePoints: [EvolutionGradePoint]
    private let periodBoundaries: [EvolutionPeriodBoundary]

    @State private var activeGradeId: String?

    init(
        summary: PeriodSummary,
        subject: ComputedSubject?,
        isAnnual: Bool,
        showNonSignificant: Bool,
        theme: NotEdThemeID,
        isDark: Bool,
        showBackHeader: Bool,
        onBack: @escaping () -> Void,
        horizontalPadding: CGFloat
    ) {
        self.summary = summary
        self.subject = subject
        self.isAnnual = isAnnual
        self.showNonSignificant = showNonSignificant
        self.theme = theme
        self.isDark = isDark
        self.showBackHeader = showBackHeader
        self.onBack = onBack
        self.horizontalPadding = horizontalPadding

        let rawGrades: [ComputedGrade]
        if let subject {
            rawGrades = subject.grades
            self.evolutionPoints = AverageCalculator.shared.computeSubjectEvolution(subject: subject)
        } else {
            rawGrades = AverageCalculator.shared.allChronologicalGrades(summary: summary)
            self.evolutionPoints = summary.evolution
        }

        self.grades = rawGrades
            .filter { showNonSignificant || !$0.isHiddenNonCounted }
            .sorted { ($0.date, $0.id) > ($1.date, $1.id) }

        if let subject {
            let countedChrono = subject.grades
                .filter { $0.isCountedInAverage }
                .sorted { ($0.date, $0.id) < ($1.date, $1.id) }
            self.gradePoints = countedChrono.enumerated().compactMap { idx, g in
                guard let v = g.valueOn20?.doubleValue else { return nil }
                return EvolutionGradePoint(
                    id: g.id,
                    index: idx,
                    valueOn20: v,
                    coefficient: g.coefficient,
                    label: NumberFormatters.french(v, maxDecimals: 1),
                    date: g.date
                )
            }
            if isAnnual {
                var bounds: [EvolutionPeriodBoundary] = []
                for idx in 1..<countedChrono.count {
                    let prev = countedChrono[idx - 1]
                    let curr = countedChrono[idx]
                    if curr.periodCode != prev.periodCode && !curr.periodShortLabel.isEmpty {
                        bounds.append(EvolutionPeriodBoundary(x: Double(idx) - 0.5, label: curr.periodShortLabel))
                    }
                }
                self.periodBoundaries = bounds
            } else {
                self.periodBoundaries = []
            }
        } else {
            self.gradePoints = []
            self.periodBoundaries = []
        }
    }

    var body: some View {
        let p = theme.palette
        let isGeneral = subject == nil
        let activeGradeModel = grades.first(where: { $0.id == activeGradeId })
        let highlightColor: Color? = {
            if let subject {
                return appState.subjectColor(for: subject).color
            }
            return activeGradeModel.map { appState.subjectColor(forCode: $0.subjectCode, name: $0.subjectName).color }
        }()
        let activeStepIndex: Int? = {
            guard isGeneral, !evolutionPoints.isEmpty else { return nil }
            guard let targetDate = activeGradeModel?.date else { return evolutionPoints.count - 1 }
            return evolutionPoints.firstIndex(where: { $0.date == targetDate })
                ?? evolutionPoints.lastIndex(where: { $0.date <= targetDate })
                ?? 0
        }()
        let activeGradeMarker: EvolutionActiveGrade? = {
            guard isGeneral, let step = activeStepIndex, let g = activeGradeModel, let v20 = g.valueOn20?.doubleValue else {
                return nil
            }
            let rawCode = g.subjectCode.trimmingCharacters(in: .whitespacesAndNewlines)
            let code = rawCode.isEmpty ? String(g.subjectName.prefix(4)).uppercased() : rawCode.uppercased()
            return EvolutionActiveGrade(stepIndex: step, valueOn20: v20, label: "\(code) · \(NumberFormatters.french(v20, maxDecimals: 1))")
        }()

        ScrollViewReader { scrollProxy in
            VStack(spacing: 10) {
                // 1. En-tête compact avec flèche retour (téléphone)
                if showBackHeader {
                    HStack(spacing: 6) {
                        Button(action: onBack) {
                            Image(systemName: "chevron.left")
                                .font(.system(size: 16, weight: .bold))
                                .foregroundStyle(p.text)
                                .frame(width: 34, height: 34)
                                .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)

                        Text(subject?.name ?? "Moyenne générale")
                            .font(theme.uiFont(size: 17, weight: .bold))
                            .foregroundStyle(p.text)
                            .lineLimit(1)
                        Spacer()
                    }
                    .padding(.horizontal, max(0, horizontalPadding - 6))
                }

                // 2. Barre héro fixée en haut (`MOY-GEN` ou `SUBJ (coef)`)
                heroBarCard(theme: theme)
                    .padding(.horizontal, horizontalPadding)

                // 3. Courbe dynamique avec légende au milieu (modèle standard : Courbe -> Liste)
                if evolutionPoints.count >= 2 {
                    EvolutionChartView(
                        points: evolutionPoints,
                        theme: theme,
                        height: 184,
                        gradePoints: gradePoints,
                        periodBoundaries: isGeneral ? appState.annualPeriodBoundaries : periodBoundaries,
                        showAllGradeLabels: !isGeneral,
                        showStaticAveragePoints: false,
                        activeStepIndex: activeStepIndex,
                        activeGrade: activeGradeMarker,
                        selectedGradeId: isGeneral ? nil : activeGradeId,
                        onSelectGrade: isGeneral ? nil : { hitId in
                            activeGradeId = hitId
                            withAnimation(.snappy(duration: 0.2)) {
                                scrollProxy.scrollTo(hitId, anchor: .top)
                            }
                        },
                        onSelectStepIndex: isGeneral ? { stepIdx in
                            guard stepIdx >= 0 && stepIdx < evolutionPoints.count else { return }
                            let targetDate = evolutionPoints[stepIdx].date
                            if let match = grades.first(where: { $0.date == targetDate }) ?? grades.first(where: { $0.date <= targetDate }) {
                                activeGradeId = match.id
                                withAnimation(.snappy(duration: 0.2)) {
                                    scrollProxy.scrollTo(match.id, anchor: .top)
                                }
                            }
                        } : nil,
                        highlightOverride: highlightColor
                    )
                    .padding(.horizontal, 12)
                    .padding(.vertical, 10)
                    .notEdCard(theme: theme)
                    .padding(.horizontal, horizontalPadding)
                }

                // 4. Liste compacte des évaluations (plus récentes en haut, scroll libre, clic -> zoom flouté)
                if grades.isEmpty {
                    VStack {
                        Spacer()
                        Text("Aucune évaluation sur cette période.")
                            .font(theme.uiFont(size: 13.5))
                            .foregroundStyle(p.muted)
                        Spacer()
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .notEdCard(theme: theme)
                    .padding(.horizontal, horizontalPadding)
                    .padding(.bottom, 10)
                } else {
                    ScrollView {
                        LazyVStack(spacing: 0) {
                            ForEach(Array(grades.enumerated()), id: \.element.id) { index, grade in
                                let showPeriodDivider = isAnnual
                                    && index > 0
                                    && !grade.periodShortLabel.isEmpty
                                    && grade.periodCode != grades[index - 1].periodCode

                                if showPeriodDivider {
                                    PeriodDividerView(label: grade.periodShortLabel, theme: theme)
                                        .padding(.horizontal, 12)
                                }

                                let isSelected = grade.id == activeGradeId
                                let gColor = appState.subjectColor(forCode: grade.subjectCode, name: grade.subjectName).color
                                let gIcon = appState.subjectIcon(forCode: grade.subjectCode, name: grade.subjectName)
                                let rawCode = grade.subjectCode.trimmingCharacters(in: .whitespacesAndNewlines)
                                let pillLabel = rawCode.isEmpty ? String(grade.subjectName.prefix(4)).uppercased() : rawCode.uppercased()
                                let showsNoBar = grade.isExcludedStatus || grade.valueOn20 == nil

                                Button {
                                    activeGradeId = grade.id
                                    withAnimation(.spring(response: 0.28, dampingFraction: 0.86)) {
                                        appState.zoomedGrade = grade
                                    }
                                } label: {
                                    HStack(alignment: .center, spacing: 8) {
                                        Text(NumberFormatters.shortDate(grade.date))
                                            .font(theme.uiFont(size: 11.5, weight: isSelected ? .bold : .medium))
                                            .foregroundStyle(isSelected ? p.text : p.muted)
                                            .frame(width: 44, alignment: .leading)
                                            .lineLimit(1)

                                        if showsNoBar {
                                            HStack(spacing: 6) {
                                                SubjectPillBadge(
                                                    label: pillLabel,
                                                    icon: gIcon,
                                                    color: gColor,
                                                    pillMode: .iconAndText,
                                                    theme: theme,
                                                    isSelected: false,
                                                    isDark: isDark,
                                                    compact: true
                                                )
                                                Text(grade.rawValue.isEmpty ? "—" : grade.rawValue)
                                                    .font(theme.uiFont(size: 11, weight: .bold))
                                                    .foregroundStyle(p.muted)
                                                    .padding(.horizontal, 8)
                                                    .padding(.vertical, 2)
                                                    .background(Capsule().fill(p.barTrack))
                                                Spacer()
                                            }
                                            .frame(height: 26)
                                        } else {
                                            let rawVal = grade.fastRawValue
                                            let outOf = grade.outOf > 0 ? grade.outOf : 20
                                            let clsRaw = grade.classAverageOn20.map { ($0.doubleValue / 20.0) * outOf }
                                            let minRaw = grade.classMinOn20.map { ($0.doubleValue / 20.0) * outOf }
                                            let maxRaw = grade.classMaxOn20.map { ($0.doubleValue / 20.0) * outOf }
                                            CompactWeatherGradeBar(
                                                value: rawVal,
                                                outOf: outOf,
                                                classAverage: clsRaw,
                                                classMin: minRaw,
                                                classMax: maxRaw,
                                                barColor: gColor,
                                                theme: theme,
                                                isDark: isDark,
                                                isAverage: false,
                                                isHero: false,
                                                showClassLabels: false
                                            ) {
                                                SubjectPillBadge(
                                                    label: pillLabel,
                                                    icon: gIcon,
                                                    color: gColor,
                                                    pillMode: .iconAndText,
                                                    theme: theme,
                                                    isSelected: false,
                                                    isDark: isDark,
                                                    compact: true
                                                )
                                            }
                                        }
                                    }
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 5)
                                    .background(isSelected ? gColor.opacity(isDark ? 0.22 : 0.12) : .clear)
                                    .contentShape(Rectangle())
                                }
                                .buttonStyle(.plain)
                                .id(grade.id)
                            }
                        }
                        .padding(.vertical, 4)
                    }
                    .refreshable {
                        await appState.refreshNotes()
                    }
                    .background(RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous).fill(p.cardFill))
                    .clipShape(RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous))
                    .overlay(RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous).stroke(p.cardBorder, lineWidth: 1))
                    .padding(.horizontal, horizontalPadding)
                    .padding(.bottom, 10)
                }
            }
            .onAppear {
                if activeGradeId == nil {
                    activeGradeId = grades.first?.id
                }
            }
        }
    }

    private func heroBarCard(theme: NotEdThemeID) -> some View {
        let p = theme.palette
        return Group {
            if let subject {
                let icon = appState.subjectIcon(for: subject)
                let color = appState.subjectColor(for: subject).color
                let rawCode = subject.code.trimmingCharacters(in: .whitespacesAndNewlines)
                let shortTitle = rawCode.isEmpty ? subject.name : rawCode.uppercased()
                let coefText = NumberFormatters.coef(subject.coefficient)

                if let avg = subject.average?.doubleValue {
                    CompactWeatherGradeBar(
                        value: avg,
                        outOf: 20,
                        classAverage: subject.classAverage?.doubleValue,
                        classMin: subject.classMin?.doubleValue,
                        classMax: subject.classMax?.doubleValue,
                        barColor: color,
                        theme: theme,
                        isDark: isDark,
                        isAverage: true,
                        isHero: true,
                        showClassLabels: true
                    ) {
                        SubjectPillBadge(
                            label: "\(shortTitle) (\(coefText))",
                            icon: icon,
                            color: color,
                            pillMode: .iconAndText,
                            theme: theme,
                            isSelected: false,
                            isDark: isDark,
                            compact: true
                        )
                    }
                } else {
                    Text("—")
                        .font(theme.numberFont(size: 18, weight: .bold))
                        .foregroundStyle(p.muted)
                }
            } else if let genAvg = summary.generalAverage?.doubleValue {
                CompactWeatherGradeBar(
                    value: genAvg,
                    outOf: 20,
                    classAverage: summary.classGeneralAverage?.doubleValue,
                    classMin: summary.classGeneralMin?.doubleValue,
                    classMax: summary.classGeneralMax?.doubleValue,
                    barColor: p.accent,
                    theme: theme,
                    isDark: isDark,
                    isAverage: true,
                    isHero: true,
                    showClassLabels: true
                ) {
                    HStack(spacing: 4) {
                        Image(systemName: "square.grid.2x2")
                            .font(.system(size: 10, weight: .semibold))
                        Text("MOY-GEN")
                            .font(theme.uiFont(size: 11, weight: .semibold))
                            .lineLimit(1)
                    }
                    .foregroundStyle(p.isHighlighter ? p.accent.highlighterPastelForeground : (isDark ? .white.opacity(0.92) : p.accent))
                    .padding(.horizontal, 8)
                    .padding(.vertical, 4)
                    .modifier(
                        NotEdPillSurfaceModifier(
                            theme: theme,
                            color: p.isHighlighter ? p.accent : p.cardFill,
                            isActive: false,
                            isDark: isDark,
                            strokeColor: p.accent.opacity(0.55),
                            strokeWidth: 1.2,
                            paperBacking: p.cardFill
                        )
                    )
                    .fixedSize(horizontal: true, vertical: false)
                }
            } else {
                Text("—")
                    .font(theme.numberFont(size: 18, weight: .bold))
                    .foregroundStyle(p.muted)
            }
        }
        .padding(.horizontal, 12)
        .frame(maxWidth: .infinity)
        .frame(height: 68)
        .notEdCard(theme: theme)
    }
}

// MARK: - Helpers partagés (réutilisés par AccueilView, DevoirsView, MessagesView, RootView)

struct NativeMoyButtonModifier: ViewModifier {
    let isActive: Bool
    let accent: Color
    var theme: NotEdThemeID = .native

    func body(content: Content) -> some View {
        if theme.palette.isHighlighter {
            let isDark = theme.preferredColorScheme == .dark
            content
                .buttonStyle(.plain)
                .foregroundStyle(isActive ? accent.highlighterActiveForeground : accent.highlighterPastelForeground)
                .padding(.horizontal, 12)
                .padding(.vertical, 7)
                .background {
                    HighlighterPillBackground(
                        color: accent,
                        isActive: isActive,
                        isDark: isDark,
                        rotation: -1.0,
                        underlineThickness: 2.8
                    )
                }
                .scaleEffect(isActive ? 1.03 : 1.0)
        } else if #available(iOS 26.0, *) {
            if isActive {
                content
                    .buttonStyle(.glassProminent)
                    .tint(accent)
            } else {
                content
                    .buttonStyle(.glass)
                    .tint(.primary)
            }
        } else {
            if isActive {
                content
                    .buttonStyle(.borderedProminent)
                    .buttonBorderShape(.capsule)
                    .tint(accent)
            } else {
                content
                    .buttonStyle(.bordered)
                    .buttonBorderShape(.capsule)
                    .tint(.primary)
            }
        }
    }
}

func radarCardContent(
    summary: PeriodSummary,
    theme: NotEdThemeID,
    chartHeight: CGFloat = 224,
    showLegend: Bool = false,
    showCenterAverage: Bool = true
) -> some View {
    let p = theme.palette
    return VStack(spacing: 10) {
        RadarChartView(summary: summary, theme: theme, showCenterAverage: showCenterAverage, chartHeight: chartHeight)
            .equatable()

        if showLegend {
            HStack(spacing: 18) {
                HStack(spacing: 6) {
                    RoundedRectangle(cornerRadius: 2)
                        .fill(p.accentSoft)
                        .overlay(RoundedRectangle(cornerRadius: 2).stroke(p.accent, lineWidth: 1.8))
                        .frame(width: 14, height: 10)
                    Text(summary.generalAverage.map { "Élève · \(NumberFormatters.french2($0.doubleValue))" } ?? "Élève")
                        .font(theme.uiFont(size: 12, weight: .semibold))
                        .foregroundStyle(p.text)
                }
                HStack(spacing: 6) {
                    Capsule()
                        .fill(p.classStroke.opacity(0.9))
                        .frame(width: 14, height: 2.5)
                    Text(summary.classGeneralAverage.map { "Classe · \(NumberFormatters.french($0.doubleValue))" } ?? "Classe")
                        .font(theme.uiFont(size: 12, weight: .medium))
                        .foregroundStyle(p.muted)
                }
            }
            .padding(.bottom, 2)
        }
    }
}

// MARK: - Pastille matière (sélecteur & encarts d'évaluation)

struct SubjectPillBadge: View {
    let label: String
    let icon: SubjectIconChoice
    let color: Color
    let pillMode: SubjectPillDisplayMode
    let theme: NotEdThemeID
    var isSelected: Bool = false
    var isDark: Bool = false
    var compact: Bool = false
    var allowTruncation: Bool = false

    var body: some View {
        let fontSize: CGFloat = compact ? 11 : 13
        let iconSize: CGFloat = compact
            ? (pillMode == .icon ? 12 : 10)
            : (pillMode == .icon ? 15 : 12)
        let hPad: CGFloat = compact
            ? (pillMode == .icon ? 7 : 8)
            : (pillMode == .icon ? 11 : 12)
        let vPad: CGFloat = compact ? 3.5 : 7

        let isHl = theme.palette.isHighlighter
        let fgColor: Color = {
            if isHl {
                if isSelected {
                    return color.highlighterActiveForeground
                }
                return isDark ? .white.opacity(0.92) : color.highlighterPastelForeground
            }
            return isSelected ? .white : (isDark ? .white.opacity(0.92) : color)
        }()

        HStack(spacing: compact ? 4 : 5) {
            if pillMode == .icon || pillMode == .iconAndText {
                SubjectIconGlyph(icon: icon, size: iconSize)
            }
            if pillMode == .text || pillMode == .iconAndText {
                Text(label)
                    .font(theme.uiFont(size: fontSize, weight: isSelected && isHl ? .bold : .semibold))
                    .lineLimit(1)
                    .truncationMode(.tail)
            }
        }
        .foregroundStyle(fgColor)
        .padding(.horizontal, hPad)
        .padding(.vertical, vPad)
        .background {
            if isHl {
                HighlighterPillBackground(
                    color: color,
                    isActive: isSelected,
                    isDark: isDark,
                    rotation: compact ? -0.9 : -1.1,
                    underlineThickness: compact ? 2.2 : 2.8
                )
            } else {
                Capsule().fill(isSelected ? color : color.opacity(isDark ? 0.22 : 0.14))
            }
        }
        .overlay {
            if !isHl {
                Capsule().stroke(color.opacity(isSelected ? 1.0 : 0.35), lineWidth: isSelected ? 1.5 : 1)
            }
        }
        .scaleEffect(isHl && isSelected && !compact ? 1.03 : 1.0)
        .fixedSize(horizontal: !allowTruncation, vertical: false)
    }
}

struct CoefBadge: View {
    let value: Double
    let theme: NotEdThemeID

    var body: some View {
        let p = theme.palette
        Text(NumberFormatters.coef(value))
            .font(theme.uiFont(size: 10.5, weight: .semibold))
            .foregroundStyle(p.muted)
            .padding(.horizontal, 6)
            .padding(.vertical, 2)
            .background {
                if p.isHighlighter {
                    HighlighterStroke()
                        .fill(p.barTrack.opacity(1.25))
                        .rotationEffect(.degrees(-0.8))
                } else {
                    Capsule().fill(p.barTrack)
                }
            }
            .fixedSize()
    }
}

// MARK: - Ligne d'évaluation détaillée (utilisée dans l'overlay zoomé flouté : titre + Coef. X en haut, date devant la barre)

struct CompactGradeSheetRow: View {
    let grade: ComputedGrade
    let theme: NotEdThemeID
    let subjectIcon: SubjectIconChoice
    let subjectColor: Color
    let pillMode: SubjectPillDisplayMode
    let barAccentOverride: Color?
    var isSelected: Bool = false
    var isDark: Bool = false

    var body: some View {
        let p = theme.palette
        let rowColor = barAccentOverride ?? subjectColor
        let isNonCounted = grade.isHiddenNonCounted
        let showsNoBar = grade.isExcludedStatus || grade.valueOn20 == nil
        let rawCode = grade.subjectCode.trimmingCharacters(in: .whitespacesAndNewlines)
        let pillLabel = rawCode.isEmpty ? grade.subjectName : rawCode

        let leadingPill = {
            SubjectPillBadge(
                label: pillLabel,
                icon: subjectIcon,
                color: subjectColor,
                pillMode: pillMode,
                theme: theme,
                isSelected: false,
                isDark: isDark,
                compact: true
            )
        }

        VStack(alignment: .leading, spacing: 6) {
            if isSelected {
                HStack(alignment: .center, spacing: 8) {
                    Text(grade.title.isEmpty ? "Évaluation" : grade.title)
                        .font(theme.uiFont(size: 13, weight: .bold))
                        .foregroundStyle(p.text)
                        .lineLimit(1)
                        .frame(maxWidth: .infinity, alignment: .leading)

                    if isNonCounted && !showsNoBar {
                        NonCountedBadge(theme: theme)
                    }

                    Text("Coef. \(NumberFormatters.coef(grade.coefficient))")
                        .font(theme.uiFont(size: 10.5, weight: .semibold))
                        .foregroundStyle(p.muted)
                        .padding(.horizontal, 7)
                        .padding(.vertical, 2)
                        .background(Capsule().fill(p.barTrack))
                        .fixedSize()
                }
            }

            if showsNoBar {
                let trimmed = grade.rawValue.trimmingCharacters(in: .whitespacesAndNewlines)
                let isSpecialStatus = grade.isOfficialSpecialStatus
                HStack(spacing: 8) {
                    Text(NumberFormatters.shortDate(grade.date))
                        .font(theme.uiFont(size: 11.5, weight: .medium))
                        .foregroundStyle(p.muted)
                        .frame(width: 44, alignment: .leading)
                        .lineLimit(1)
                    leadingPill()
                    Text(isSpecialStatus ? grade.officialStatusLabel : (trimmed.isEmpty ? "—" : trimmed))
                        .font(theme.uiFont(size: 11.5, weight: .bold))
                        .foregroundStyle(isSpecialStatus ? p.accent : p.muted)
                        .padding(.horizontal, 9)
                        .padding(.vertical, 3)
                        .background(Capsule().fill(isSpecialStatus ? p.accentSoft : p.barTrack))
                    Spacer()
                    if isSelected {
                        Text(isSpecialStatus ? "Hors moyenne" : "Non comptée")
                            .font(theme.uiFont(size: 11))
                            .foregroundStyle(p.muted)
                    }
                }
                .frame(height: 28)
            } else {
                let rawVal = grade.fastRawValue
                let outOf = grade.outOf > 0 ? grade.outOf : 20
                let clsRaw = grade.classAverageOn20.map { ($0.doubleValue / 20.0) * outOf }
                let minRaw = grade.classMinOn20.map { ($0.doubleValue / 20.0) * outOf }
                let maxRaw = grade.classMaxOn20.map { ($0.doubleValue / 20.0) * outOf }

                HStack(alignment: .top, spacing: 8) {
                    Text(NumberFormatters.shortDate(grade.date))
                        .font(theme.uiFont(size: 11.5, weight: .medium))
                        .foregroundStyle(p.muted)
                        .frame(width: 44, alignment: .leading)
                        .padding(.top, 6)
                        .lineLimit(1)

                    CompactWeatherGradeBar(
                        value: rawVal,
                        outOf: outOf,
                        classAverage: clsRaw,
                        classMin: minRaw,
                        classMax: maxRaw,
                        barColor: rowColor,
                        theme: theme,
                        isDark: isDark,
                        isAverage: false,
                        isHero: false,
                        showClassLabels: isSelected,
                        leadingPill: leadingPill
                    )
                }
            }
        }
        .padding(.horizontal, 12)
        .padding(.vertical, isSelected ? 10 : 6)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background {
            ZStack {
                if isNonCounted {
                    DiagonalHatchPattern(color: p.muted.opacity(isDark ? 0.14 : 0.10))
                }
                if isSelected {
                    rowColor.opacity(isDark ? 0.20 : 0.11)
                }
            }
        }
        .overlay(alignment: .leading) {
            if isSelected {
                Rectangle()
                    .fill(rowColor)
                    .frame(width: 4)
            }
        }
        .overlay(alignment: .top) {
            if isSelected {
                Rectangle()
                    .fill(rowColor.opacity(0.32))
                    .frame(height: 1)
            }
        }
        .overlay(alignment: .bottom) {
            if isSelected {
                Rectangle()
                    .fill(rowColor.opacity(0.32))
                    .frame(height: 1)
            }
        }
        .opacity(isNonCounted && !isSelected ? 0.78 : 1.0)
        .contentShape(Rectangle())
    }
}

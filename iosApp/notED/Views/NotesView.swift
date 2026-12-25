import SwiftUI
import NotEdShared

private struct NotesGradeTopKey: PreferenceKey {
    static var defaultValue: [String: CGFloat] = [:]
    static func reduce(value: inout [String: CGFloat], nextValue: () -> [String: CGFloat]) {
        value.merge(nextValue(), uniquingKeysWith: { _, new in new })
    }
}

private enum NotesExpandedCard: String, Identifiable {
    case radar
    case generalBar
    var id: String { rawValue }
}

/// Vue unifiée « Notes » (fusion Bilan + Matières) :
/// - En-tête sur 1 seule ligne (`SharedHeaderView`)
/// - Ruban de pastilles avec le bouton Liquid Glass `MOY` / `Moyenne Générale` figé à gauche
/// - Mode `MOY` (`selectedSubjectCode == nil`) : radar + barre `MOY-GEN` + courbe dynamique + toutes les notes
/// - Mode matière (`selectedSubjectCode != nil`) : barre matière (même design `MOY-GEN`) + courbe avec notes + évaluations
struct NotesView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.colorScheme) private var colorScheme

    /// `nil` = mode `MOY` (moyenne générale, sélectionné par défaut).
    @State private var selectedSubjectCode: String?
    @State private var pendingGradeId: String?
    @State private var expandedCard: NotesExpandedCard?
    @State private var availableWidth: CGFloat = 390

    private var isWide: Bool {
        availableWidth >= 600
    }

    var body: some View {
        let theme = appState.activeTheme
        let p = theme.palette
        let isDark = (theme.preferredColorScheme ?? colorScheme) == .dark
        let subjects = appState.sortedSubjects
        let activeSubject = selectedSubjectCode.flatMap { code in
            subjects.first(where: { $0.code == code })
        }

        NavigationStack {
            ZStack {
                VStack(spacing: 0) {
                    SharedHeaderView(appState: appState, showPeriodBar: true)

                    if let summary = appState.currentSummary {
                        if !subjects.isEmpty {
                            selectorBar(subjects: subjects, activeSubjectCode: activeSubject?.code, theme: theme)
                        }

                        if let subject = activeSubject {
                            SubjectNotesPane(
                                subject: subject,
                                isAnnual: appState.selectedPeriodCode == AverageCalculator.shared.ANNUAL_PERIOD_CODE,
                                showNonSignificant: appState.showNonSignificant,
                                isWide: isWide,
                                pendingGradeId: $pendingGradeId
                            )
                            .id("\(subject.code)_\(appState.selectedPeriodCode)_\(appState.showNonSignificant)")
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                        } else {
                            GeneralNotesPane(
                                summary: summary,
                                isWide: isWide,
                                onTapGrade: { grade in
                                    pendingGradeId = grade.id
                                    withAnimation(.snappy(duration: 0.2)) {
                                        selectedSubjectCode = grade.subjectCode
                                    }
                                },
                                onExpandCard: { card in
                                    withAnimation(.spring(response: 0.34, dampingFraction: 0.82)) {
                                        expandedCard = card
                                    }
                                }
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

                if let expanded = expandedCard, let summary = appState.currentSummary {
                    expandedOverlay(expanded: expanded, summary: summary, theme: theme, isDark: isDark)
                }
            }
            .onGeometryChange(for: CGFloat.self) { proxy in
                proxy.size.width
            } action: { newWidth in
                if abs(newWidth - availableWidth) > 1 {
                    availableWidth = newWidth
                }
            }
            .onChange(of: appState.selectedPeriodCode) { _, _ in
                expandedCard = nil
            }
            .onChange(of: appState.selectedStudent?.id) { _, _ in
                expandedCard = nil
                selectedSubjectCode = nil
                pendingGradeId = nil
            }
            .onDisappear {
                expandedCard = nil
            }
            .onAppear {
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
            selectedSubjectCode = nil
            pendingGradeId = nil
            return
        }
        if let subj = appState.pendingNotesSubjectCode,
           let gId = appState.pendingNotesGradeId {
            appState.pendingNotesSubjectCode = nil
            appState.pendingNotesGradeId = nil
            pendingGradeId = gId.isEmpty ? nil : gId
            selectedSubjectCode = subj
        }
    }

    private func selectorBar(subjects: [ComputedSubject], activeSubjectCode: String?, theme: NotEdThemeID) -> some View {
        let isGeneralActive = activeSubjectCode == nil
        let isDark = (theme.preferredColorScheme ?? colorScheme) == .dark
        let pillMode = appState.subjectPillMode

        return HStack(spacing: 8) {
            Button {
                withAnimation(.snappy(duration: 0.2)) {
                    selectedSubjectCode = nil
                }
            } label: {
                HStack(spacing: 5) {
                    Image(systemName: "square.grid.2x2")
                        .font(.system(size: 12, weight: .semibold))
                    Text(isWide ? "Moyenne Générale" : "MOY")
                        .font(theme.uiFont(size: 13, weight: .bold))
                        .lineLimit(1)
                }
            }
            .fixedSize(horizontal: true, vertical: false)
            .modifier(NativeMoyButtonModifier(isActive: isGeneralActive, accent: theme.palette.accent))

            ScrollViewReader { proxy in
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(subjects, id: \.code) { subject in
                            let isSelected = subject.code == activeSubjectCode
                            let color = appState.subjectColor(for: subject)
                            let icon = appState.subjectIcon(for: subject)
                            let pillLabel = (isWide || subject.code.isEmpty) ? subject.name : subject.code

                            Button {
                                withAnimation(.snappy(duration: 0.2)) {
                                    selectedSubjectCode = subject.code
                                }
                            } label: {
                                SubjectPillBadge(
                                    label: pillLabel,
                                    icon: icon,
                                    color: color.color,
                                    pillMode: pillMode,
                                    theme: theme,
                                    isSelected: isSelected,
                                    isDark: isDark,
                                    compact: false
                                )
                            }
                            .buttonStyle(.plain)
                            .id(subject.code)
                        }
                    }
                    .padding(.vertical, 2)
                }
                .onChange(of: activeSubjectCode) { _, code in
                    if let code {
                        withAnimation(.snappy(duration: 0.25)) {
                            proxy.scrollTo(code, anchor: .center)
                        }
                    }
                }
            }
        }
        .padding(.horizontal, 16)
        .padding(.bottom, 10)
    }

    private func expandedOverlay(
        expanded: NotesExpandedCard,
        summary: PeriodSummary,
        theme: NotEdThemeID,
        isDark: Bool
    ) -> some View {
        let p = theme.palette
        let subjectsWithAvg = appState.sortedSubjects.filter { $0.average != nil }

        return ZStack {
            Rectangle()
                .fill(.ultraThinMaterial)
                .overlay(Color.black.opacity(isDark ? 0.28 : 0.14))
                .ignoresSafeArea()
                .contentShape(Rectangle())
                .onTapGesture {
                    withAnimation(.spring(response: 0.3, dampingFraction: 0.86)) {
                        expandedCard = nil
                    }
                }

            Group {
                switch expanded {
                case .radar:
                    VStack(spacing: 10) {
                        radarCardContent(summary: summary, theme: theme, chartHeight: 205, showLegend: true)
                            .contentShape(Rectangle())
                            .onTapGesture {
                                withAnimation(.spring(response: 0.3, dampingFraction: 0.86)) {
                                    expandedCard = nil
                                }
                            }

                        if !subjectsWithAvg.isEmpty {
                            Divider().overlay(p.cardBorder)

                            ScrollView(showsIndicators: false) {
                                VStack(spacing: 8) {
                                    ForEach(subjectsWithAvg, id: \.code) { subject in
                                        let avg = subject.average?.doubleValue ?? 0
                                        let icon = appState.subjectIcon(for: subject)
                                        let subjectColor = appState.subjectColor(for: subject).color
                                        let barColor = appState.barAccentOverride(forSubjectCode: subject.code, name: subject.name) ?? subjectColor
                                        let rawCode = subject.code.trimmingCharacters(in: .whitespacesAndNewlines)
                                        let pillLabel = rawCode.isEmpty ? subject.name : rawCode

                                        Button {
                                            withAnimation(.spring(response: 0.28, dampingFraction: 0.86)) {
                                                expandedCard = nil
                                                selectedSubjectCode = subject.code
                                            }
                                        } label: {
                                            CompactWeatherGradeBar(
                                                value: avg,
                                                outOf: 20,
                                                classAverage: subject.classAverage?.doubleValue,
                                                classMin: subject.classMin?.doubleValue,
                                                classMax: subject.classMax?.doubleValue,
                                                barColor: barColor,
                                                theme: theme,
                                                isDark: isDark,
                                                isAverage: true,
                                                isHero: false,
                                                showClassLabels: false
                                            ) {
                                                SubjectPillBadge(
                                                    label: pillLabel,
                                                    icon: icon,
                                                    color: subjectColor,
                                                    pillMode: appState.subjectPillMode,
                                                    theme: theme,
                                                    isSelected: false,
                                                    isDark: isDark,
                                                    compact: true
                                                )
                                            }
                                        }
                                        .buttonStyle(.plain)
                                    }
                                }
                                .padding(.vertical, 2)
                            }
                            .frame(maxHeight: 420)
                        }
                    }
                    .padding(14)
                    .notEdCard(theme: theme)
                case .generalBar:
                    moyGenBarCard(summary: summary, theme: theme, isDark: isDark, height: 82, horizontalPadding: 14)
                        .onTapGesture {
                            withAnimation(.spring(response: 0.3, dampingFraction: 0.86)) {
                                expandedCard = nil
                            }
                        }
                }
            }
            .shadow(color: .black.opacity(isDark ? 0.35 : 0.18), radius: 24, y: 10)
            .padding(.horizontal, 18)
            .padding(.vertical, 16)
            .transition(.scale(scale: 0.78).combined(with: .opacity))
        }
        .transition(.opacity)
        .zIndex(10)
    }
}

private struct NativeMoyButtonModifier: ViewModifier {
    let isActive: Bool
    let accent: Color

    func body(content: Content) -> some View {
        if #available(iOS 26.0, *) {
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

// MARK: - Cartes partagées (Radar & Barre MOY-GEN)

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
                    if let avg = summary.generalAverage?.doubleValue {
                        Text("Élève · \(NumberFormatters.french2(avg))")
                            .font(theme.uiFont(size: 12, weight: .semibold))
                            .foregroundStyle(p.text)
                    } else {
                        Text("Élève")
                            .font(theme.uiFont(size: 12, weight: .semibold))
                            .foregroundStyle(p.text)
                    }
                }

                HStack(spacing: 6) {
                    Capsule()
                        .fill(p.classStroke.opacity(0.9))
                        .frame(width: 14, height: 2.5)
                    if let clsAvg = summary.classGeneralAverage?.doubleValue {
                        Text("Classe · \(NumberFormatters.french(clsAvg))")
                            .font(theme.uiFont(size: 12, weight: .medium))
                            .foregroundStyle(p.muted)
                    } else {
                        Text("Classe")
                            .font(theme.uiFont(size: 12, weight: .medium))
                            .foregroundStyle(p.muted)
                    }
                }
            }
            .padding(.bottom, 2)
        }
    }
}

private func radarCard(
    summary: PeriodSummary,
    theme: NotEdThemeID,
    chartHeight: CGFloat = 224,
    showLegend: Bool = false
) -> some View {
    radarCardContent(summary: summary, theme: theme, chartHeight: chartHeight, showLegend: showLegend)
        .padding(14)
        .notEdCard(theme: theme)
}

func moyGenBarCard(
    summary: PeriodSummary,
    theme: NotEdThemeID,
    isDark: Bool = false,
    height: CGFloat = 68,
    horizontalPadding: CGFloat = 10
) -> some View {
    let p = theme.palette
    return Group {
        if let genAvg = summary.generalAverage?.doubleValue {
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
                .foregroundStyle(isDark ? .white.opacity(0.92) : p.accent)
                .padding(.horizontal, 8)
                .padding(.vertical, 4)
                .background(Capsule().fill(p.cardFill))
                .overlay(Capsule().stroke(p.accent.opacity(0.55), lineWidth: 1.2))
                .fixedSize(horizontal: true, vertical: false)
            }
        } else {
            Text("—")
                .font(theme.numberFont(size: 18, weight: .bold))
                .foregroundStyle(p.muted)
        }
    }
    .padding(.horizontal, horizontalPadding)
    .frame(maxWidth: .infinity)
    .frame(height: height)
    .notEdCard(theme: theme)
}

// MARK: - Mode MOY (toutes les matières confondues)

private struct GeneralNotesPane: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.colorScheme) private var colorScheme

    let summary: PeriodSummary
    let isWide: Bool
    let onTapGrade: (ComputedGrade) -> Void
    let onExpandCard: (NotesExpandedCard) -> Void

    @State private var activeGradeId: String?
    @State private var chartActiveGradeId: String?
    @State private var suppressScrollSync = false
    @State private var unlockTask: Task<Void, Never>?
    @State private var chartDebounceTask: Task<Void, Never>?

    var body: some View {
        let theme = appState.activeTheme
        let allGrades = appState.chronologicalGrades
        let chartTargetId = chartActiveGradeId ?? activeGradeId
        let activeStepIndex = resolveActiveStepIndex(grades: allGrades, activeGradeId: chartTargetId)
        let activeGrade = resolveActiveGrade(grades: allGrades, activeGradeId: chartTargetId, stepIndex: activeStepIndex)
        let activeGradeModel = allGrades.first(where: { $0.id == chartTargetId })
        let activeHighlightOverride = activeGradeModel.flatMap {
            appState.barAccentOverride(forSubjectCode: $0.subjectCode, name: $0.subjectName)
        }

        ScrollViewReader { scrollProxy in
            Group {
                if isWide {
                    HStack(alignment: .top, spacing: 8) {
                        ScrollView(showsIndicators: false) {
                            VStack(spacing: 12) {
                                radarCard(summary: summary, theme: theme)
                                moyGenBarCard(summary: summary, theme: theme, isDark: (theme.preferredColorScheme ?? colorScheme) == .dark, height: 68, horizontalPadding: 14)

                                if summary.evolution.count >= 2 || appState.shouldShowPeriodHistogram {
                                    VStack(spacing: 8) {
                                        if summary.evolution.count >= 2 {
                                            EvolutionChartView(
                                                points: summary.evolution,
                                                theme: theme,
                                                height: 112,
                                                periodBoundaries: appState.annualPeriodBoundaries,
                                                showStaticAveragePoints: false,
                                                activeStepIndex: activeStepIndex,
                                                activeGrade: activeGrade,
                                                onSelectStepIndex: { stepIdx in
                                                    scrollToDate(stepIndex: stepIdx, grades: allGrades, proxy: scrollProxy)
                                                },
                                                highlightOverride: activeHighlightOverride
                                            )
                                        }
                                        if appState.shouldShowPeriodHistogram {
                                            if summary.evolution.count >= 2 {
                                                Divider().overlay(theme.palette.cardBorder)
                                            }
                                            PeriodHistogramView(
                                                entries: appState.periodComparisonBars,
                                                selectedPeriodCode: appState.selectedPeriodCode,
                                                theme: theme
                                            )
                                        }
                                    }
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 10)
                                    .notEdCard(theme: theme)
                                }
                            }
                            .padding(.leading, 16)
                            .padding(.top, 6)
                            .padding(.bottom, 24)
                        }
                        .frame(maxWidth: .infinity)

                        ZStack(alignment: .top) {
                            ScrollView {
                                VStack(spacing: 0) {
                                    gradesListContent(allGrades: allGrades, theme: theme, proxy: scrollProxy)
                                }
                                .background(
                                    RoundedRectangle(cornerRadius: theme.palette.cornerRadius, style: .continuous)
                                        .fill(theme.palette.cardFill)
                                )
                                .clipShape(RoundedRectangle(cornerRadius: theme.palette.cornerRadius, style: .continuous))
                                .overlay(
                                    RoundedRectangle(cornerRadius: theme.palette.cornerRadius, style: .continuous)
                                        .stroke(theme.palette.cardBorder, lineWidth: 1)
                                )
                                .padding(.leading, 8)
                                .padding(.trailing, 16)
                                .padding(.top, 6)
                                .padding(.bottom, 220)
                            }
                            .coordinateSpace(name: "notesScroll")
                            .onPreferenceChange(NotesGradeTopKey.self) { positions in
                                updateActiveFromScroll(positions: positions, targetY: 16)
                            }
                            .refreshable {
                                await appState.refreshNotes()
                            }

                            NotesSyncToastView(appState: appState, theme: theme)
                                .padding(.top, 8)
                                .zIndex(20)
                        }
                        .frame(maxWidth: .infinity)
                    }
                } else {
                    VStack(spacing: 10) {
                        HStack(spacing: 10) {
                            Button {
                                onExpandCard(.radar)
                            } label: {
                                RadarChartView(summary: summary, theme: theme, isSimplified: true, chartHeight: nil)
                                    .equatable()
                                    .padding(4)
                                    .frame(width: 68, height: 68)
                                    .notEdCard(theme: theme)
                            }
                            .buttonStyle(.plain)

                            Button {
                                onExpandCard(.generalBar)
                            } label: {
                                moyGenBarCard(summary: summary, theme: theme, isDark: (theme.preferredColorScheme ?? colorScheme) == .dark, height: 68, horizontalPadding: 10)
                            }
                            .buttonStyle(.plain)
                        }
                        .padding(.horizontal, 16)

                        if summary.evolution.count >= 2 {
                            EvolutionChartView(
                                points: summary.evolution,
                                theme: theme,
                                height: 98,
                                periodBoundaries: appState.annualPeriodBoundaries,
                                showStaticAveragePoints: false,
                                activeStepIndex: activeStepIndex,
                                activeGrade: activeGrade,
                                onSelectStepIndex: { stepIdx in
                                    scrollToDate(stepIndex: stepIdx, grades: allGrades, proxy: scrollProxy)
                                },
                                highlightOverride: activeHighlightOverride
                            )
                            .padding(.horizontal, 14)
                            .padding(.vertical, 10)
                            .notEdCard(theme: theme)
                            .padding(.horizontal, 16)
                        }

                        ZStack(alignment: .top) {
                            ScrollView {
                                VStack(spacing: 0) {
                                    gradesListContent(allGrades: allGrades, theme: theme, proxy: scrollProxy)
                                }
                                .background(
                                    RoundedRectangle(cornerRadius: theme.palette.cornerRadius, style: .continuous)
                                        .fill(theme.palette.cardFill)
                                )
                                .clipShape(RoundedRectangle(cornerRadius: theme.palette.cornerRadius, style: .continuous))
                                .overlay(
                                    RoundedRectangle(cornerRadius: theme.palette.cornerRadius, style: .continuous)
                                        .stroke(theme.palette.cardBorder, lineWidth: 1)
                                )
                                .padding(.horizontal, 16)
                                .padding(.top, 6)
                                .padding(.bottom, 220)
                            }
                            .coordinateSpace(name: "notesScroll")
                            .onPreferenceChange(NotesGradeTopKey.self) { positions in
                                updateActiveFromScroll(positions: positions, targetY: 16)
                            }
                            .refreshable {
                                await appState.refreshNotes()
                            }

                            NotesSyncToastView(appState: appState, theme: theme)
                                .padding(.top, 8)
                                .zIndex(20)
                        }
                    }
                }
            }
            .onAppear {
                initializeActiveGrade(grades: allGrades)
            }
            .onChange(of: appState.selectedPeriodCode) { _, _ in
                initializeActiveGrade(grades: appState.chronologicalGrades)
            }
        }
    }

    @ViewBuilder
    private func gradesListContent(allGrades: [ComputedGrade], theme: NotEdThemeID, proxy: ScrollViewProxy) -> some View {
        let isAnnual = appState.selectedPeriodCode == AverageCalculator.shared.ANNUAL_PERIOD_CODE
        let isDark = (theme.preferredColorScheme ?? colorScheme) == .dark

        ForEach(Array(allGrades.enumerated()), id: \.element.id) { index, grade in
            let previousPeriod = index > 0 ? allGrades[index - 1].periodCode : nil
            if isAnnual && index > 0 && grade.periodCode != previousPeriod && !grade.periodShortLabel.isEmpty {
                PeriodDividerView(label: grade.periodShortLabel, theme: theme)
                    .padding(.horizontal, 12)
            }
            let isSelected = grade.id == activeGradeId
            Button {
                if isSelected {
                    onTapGrade(grade)
                } else {
                    suppressScrollSync = true
                    unlockTask?.cancel()
                    chartDebounceTask?.cancel()
                    withAnimation(.snappy(duration: 0.22)) {
                        activeGradeId = grade.id
                        chartActiveGradeId = grade.id
                        proxy.scrollTo(grade.id, anchor: .top)
                    }
                    unlockTask = Task { @MainActor in
                        try? await Task.sleep(nanoseconds: 380_000_000)
                        suppressScrollSync = false
                    }
                }
            } label: {
                CompactGradeSheetRow(
                    grade: grade,
                    theme: theme,
                    subjectIcon: appState.subjectIcon(forCode: grade.subjectCode, name: grade.subjectName),
                    subjectColor: appState.subjectColor(forCode: grade.subjectCode, name: grade.subjectName).color,
                    pillMode: appState.subjectPillMode,
                    barAccentOverride: appState.barAccentOverride(forSubjectCode: grade.subjectCode, name: grade.subjectName),
                    isSelected: isSelected,
                    isDark: isDark
                )
            }
            .buttonStyle(.plain)
            .id(grade.id)
            .background(
                GeometryReader { geo in
                    Color.clear.preference(
                        key: NotesGradeTopKey.self,
                        value: [grade.id: geo.frame(in: .named("notesScroll")).minY]
                    )
                }
            )
        }
    }

    private func initializeActiveGrade(grades: [ComputedGrade]) {
        let firstId = grades.first?.id
        activeGradeId = firstId
        chartActiveGradeId = firstId
    }

    private func updateActiveFromScroll(positions: [String: CGFloat], targetY: CGFloat) {
        guard !suppressScrollSync, !positions.isEmpty else { return }
        if let closest = positions.min(by: { abs($0.value - targetY) < abs($1.value - targetY) }),
           closest.key != activeGradeId {
            let newId = closest.key
            activeGradeId = newId

            chartDebounceTask?.cancel()
            chartDebounceTask = Task { @MainActor in
                try? await Task.sleep(nanoseconds: 55_000_000)
                guard !Task.isCancelled else { return }
                chartActiveGradeId = newId
            }
        }
    }

    private func resolveActiveGrade(
        grades: [ComputedGrade],
        activeGradeId: String?,
        stepIndex: Int?
    ) -> EvolutionActiveGrade? {
        guard let step = stepIndex,
              let activeId = activeGradeId,
              let grade = grades.first(where: { $0.id == activeId }),
              let valueOn20 = grade.valueOn20?.doubleValue else {
            return nil
        }
        let rawCode = grade.subjectCode.trimmingCharacters(in: .whitespacesAndNewlines)
        let shortCode = rawCode.isEmpty ? String(grade.subjectName.prefix(4)).uppercased() : rawCode.uppercased()
        let isNativeOutOf20 = abs(grade.outOf - 20.0) < 0.001
        let formatted = NumberFormatters.french(valueOn20, maxDecimals: isNativeOutOf20 ? 2 : 1)
        return EvolutionActiveGrade(
            stepIndex: step,
            valueOn20: valueOn20,
            label: "\(shortCode) · \(formatted)"
        )
    }

    private func resolveActiveStepIndex(
        grades: [ComputedGrade],
        activeGradeId: String?
    ) -> Int? {
        guard !summary.evolution.isEmpty else { return nil }
        guard let activeId = activeGradeId,
              let grade = grades.first(where: { $0.id == activeId }) else {
            return summary.evolution.count - 1
        }
        return appState.stepIndex(forDate: grade.date)
    }

    private func scrollToDate(
        stepIndex: Int,
        grades: [ComputedGrade],
        proxy: ScrollViewProxy
    ) {
        guard stepIndex >= 0 && stepIndex < summary.evolution.count else { return }
        let targetDate = summary.evolution[stepIndex].date
        guard let match = grades.first(where: { $0.date == targetDate })
            ?? grades.first(where: { $0.date <= targetDate }) else {
            return
        }
        suppressScrollSync = true
        unlockTask?.cancel()
        chartDebounceTask?.cancel()
        activeGradeId = match.id
        chartActiveGradeId = match.id
        withAnimation(.snappy(duration: 0.16)) {
            proxy.scrollTo(match.id, anchor: .top)
        }
        unlockTask = Task { @MainActor in
            try? await Task.sleep(nanoseconds: 380_000_000)
            suppressScrollSync = false
        }
    }
}

// MARK: - Mode Matière

private struct SubjectNotesPane: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.colorScheme) private var colorScheme

    let subject: ComputedSubject
    let isAnnual: Bool
    let isWide: Bool
    @Binding var pendingGradeId: String?

    private let grades: [ComputedGrade]
    private let evolutionPoints: [EvolutionPoint]
    private let gradePoints: [EvolutionGradePoint]
    private let periodBoundaries: [EvolutionPeriodBoundary]

    @State private var activeGradeId: String?
    @State private var suppressScrollSync = false
    @State private var unlockTask: Task<Void, Never>?

    init(
        subject: ComputedSubject,
        isAnnual: Bool,
        showNonSignificant: Bool,
        isWide: Bool,
        pendingGradeId: Binding<String?>
    ) {
        self.subject = subject
        self.isAnnual = isAnnual
        self.isWide = isWide
        self._pendingGradeId = pendingGradeId

        self.grades = subject.grades
            .filter { showNonSignificant || !$0.isHiddenNonCounted }
            .sorted { ($0.date, $0.id) > ($1.date, $1.id) }
        self.evolutionPoints = AverageCalculator.shared.computeSubjectEvolution(subject: subject)

        let countedChrono = subject.grades
            .filter { $0.isCountedInAverage }
            .sorted { ($0.date, $0.id) < ($1.date, $1.id) }
        self.gradePoints = countedChrono.enumerated().compactMap { idx, g in
            guard let v = g.valueOn20?.doubleValue else { return nil }
            let isNativeOutOf20 = abs(g.outOf - 20.0) < 0.001
            return EvolutionGradePoint(
                id: g.id,
                index: idx,
                valueOn20: v,
                coefficient: g.coefficient,
                label: NumberFormatters.french(v, maxDecimals: isNativeOutOf20 ? 2 : 1),
                date: g.date
            )
        }
        if isAnnual {
            var boundaries: [EvolutionPeriodBoundary] = []
            for idx in 1..<countedChrono.count {
                let prev = countedChrono[idx - 1]
                let curr = countedChrono[idx]
                if curr.periodCode != prev.periodCode && !curr.periodShortLabel.isEmpty {
                    boundaries.append(EvolutionPeriodBoundary(x: Double(idx) - 0.5, label: curr.periodShortLabel))
                }
            }
            self.periodBoundaries = boundaries
        } else {
            self.periodBoundaries = []
        }
    }

    var body: some View {
        let theme = appState.activeTheme
        let isDark = (theme.preferredColorScheme ?? colorScheme) == .dark
        let accentOverride = appState.barAccentOverride(forSubjectCode: subject.code, name: subject.name)

        ScrollViewReader { scrollProxy in
            Group {
                if isWide {
                    HStack(alignment: .top, spacing: 8) {
                        ScrollView(showsIndicators: false) {
                            VStack(spacing: 12) {
                                subjectHeroBarCard(theme: theme, accentOverride: accentOverride, horizontalPadding: 14)

                                if evolutionPoints.count >= 2 {
                                    EvolutionChartView(
                                        points: evolutionPoints,
                                        theme: theme,
                                        height: 150,
                                        gradePoints: gradePoints,
                                        periodBoundaries: periodBoundaries,
                                        showAllGradeLabels: true,
                                        selectedGradeId: activeGradeId,
                                        onSelectGrade: { hitId in
                                            selectAndScroll(id: hitId, proxy: scrollProxy)
                                        },
                                        highlightOverride: accentOverride
                                    )
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 10)
                                    .notEdCard(theme: theme)
                                }
                            }
                            .padding(.leading, 16)
                            .padding(.top, 6)
                            .padding(.bottom, 24)
                        }
                        .frame(maxWidth: .infinity)

                        ZStack(alignment: .top) {
                            ScrollView {
                                VStack(spacing: 0) {
                                    subjectGradesList(theme: theme, accentOverride: accentOverride, isDark: isDark, proxy: scrollProxy)
                                }
                                .background(
                                    RoundedRectangle(cornerRadius: theme.palette.cornerRadius, style: .continuous)
                                        .fill(theme.palette.cardFill)
                                )
                                .clipShape(RoundedRectangle(cornerRadius: theme.palette.cornerRadius, style: .continuous))
                                .overlay(
                                    RoundedRectangle(cornerRadius: theme.palette.cornerRadius, style: .continuous)
                                        .stroke(theme.palette.cardBorder, lineWidth: 1)
                                )
                                .padding(.leading, 8)
                                .padding(.trailing, 16)
                                .padding(.top, 6)
                                .padding(.bottom, 220)
                            }
                            .coordinateSpace(name: "subjectNotesScroll")
                            .onPreferenceChange(NotesGradeTopKey.self) { positions in
                                updateActiveFromScroll(positions: positions, targetY: 16)
                            }
                            .refreshable {
                                await appState.refreshNotes()
                            }

                            NotesSyncToastView(appState: appState, theme: theme)
                                .padding(.top, 8)
                                .zIndex(20)
                        }
                        .frame(maxWidth: .infinity)
                    }
                } else {
                    VStack(spacing: 10) {
                        subjectHeroBarCard(theme: theme, accentOverride: accentOverride, horizontalPadding: 10)
                            .padding(.horizontal, 16)

                        if evolutionPoints.count >= 2 {
                            EvolutionChartView(
                                points: evolutionPoints,
                                theme: theme,
                                height: 98,
                                gradePoints: gradePoints,
                                periodBoundaries: periodBoundaries,
                                showAllGradeLabels: true,
                                selectedGradeId: activeGradeId,
                                onSelectGrade: { hitId in
                                    selectAndScroll(id: hitId, proxy: scrollProxy)
                                },
                                highlightOverride: accentOverride
                            )
                            .padding(.horizontal, 14)
                            .padding(.vertical, 10)
                            .notEdCard(theme: theme)
                            .padding(.horizontal, 16)
                        }

                        ZStack(alignment: .top) {
                            ScrollView {
                                VStack(spacing: 0) {
                                    subjectGradesList(theme: theme, accentOverride: accentOverride, isDark: isDark, proxy: scrollProxy)
                                }
                                .background(
                                    RoundedRectangle(cornerRadius: theme.palette.cornerRadius, style: .continuous)
                                        .fill(theme.palette.cardFill)
                                )
                                .clipShape(RoundedRectangle(cornerRadius: theme.palette.cornerRadius, style: .continuous))
                                .overlay(
                                    RoundedRectangle(cornerRadius: theme.palette.cornerRadius, style: .continuous)
                                        .stroke(theme.palette.cardBorder, lineWidth: 1)
                                )
                                .padding(.horizontal, 16)
                                .padding(.top, 6)
                                .padding(.bottom, 220)
                            }
                            .coordinateSpace(name: "subjectNotesScroll")
                            .onPreferenceChange(NotesGradeTopKey.self) { positions in
                                updateActiveFromScroll(positions: positions, targetY: 16)
                            }
                            .refreshable {
                                await appState.refreshNotes()
                            }

                            NotesSyncToastView(appState: appState, theme: theme)
                                .padding(.top, 8)
                                .zIndex(20)
                        }
                    }
                }
            }
            .onAppear {
                if let target = pendingGradeId, grades.contains(where: { $0.id == target }) {
                    pendingGradeId = nil
                    selectAndScroll(id: target, proxy: scrollProxy)
                } else if activeGradeId == nil {
                    activeGradeId = grades.first(where: { $0.isCountedInAverage })?.id ?? grades.first?.id
                }
            }
            .onChange(of: pendingGradeId) { _, target in
                guard let target, grades.contains(where: { $0.id == target }) else { return }
                pendingGradeId = nil
                selectAndScroll(id: target, proxy: scrollProxy)
            }
        }
    }

    private func subjectHeroBarCard(
        theme: NotEdThemeID,
        accentOverride: Color?,
        horizontalPadding: CGFloat
    ) -> some View {
        let p = theme.palette
        let isDark = (theme.preferredColorScheme ?? colorScheme) == .dark
        let icon = appState.subjectIcon(for: subject)
        let subjectColor = appState.subjectColor(for: subject)
        let rawCode = subject.code.trimmingCharacters(in: .whitespacesAndNewlines)
        let shortTitle = rawCode.isEmpty ? subject.name : rawCode
        let coefText = NumberFormatters.coef(subject.coefficient)
        let barColor = accentOverride ?? subjectColor.color

        return Group {
            if let avg = subject.average?.doubleValue {
                CompactWeatherGradeBar(
                    value: avg,
                    outOf: 20,
                    classAverage: subject.classAverage?.doubleValue,
                    classMin: subject.classMin?.doubleValue,
                    classMax: subject.classMax?.doubleValue,
                    barColor: barColor,
                    theme: theme,
                    isDark: isDark,
                    isAverage: true,
                    isHero: true,
                    showClassLabels: true
                ) {
                    // Nom court + (coeff) directement dans la pastille au début de la barre
                    SubjectPillBadge(
                        label: "\(shortTitle) (\(coefText))",
                        icon: icon,
                        color: subjectColor.color,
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
        }
        .padding(.horizontal, horizontalPadding)
        .frame(maxWidth: .infinity)
        .frame(height: 68)
        .notEdCard(theme: theme)
    }

    @ViewBuilder
    private func subjectGradesList(
        theme: NotEdThemeID,
        accentOverride: Color?,
        isDark: Bool,
        proxy: ScrollViewProxy
    ) -> some View {
        let icon = appState.subjectIcon(for: subject)
        let color = appState.subjectColor(for: subject).color

        ForEach(Array(grades.enumerated()), id: \.element.id) { index, grade in
            let previousPeriod = index > 0 ? grades[index - 1].periodCode : nil
            if isAnnual && index > 0 && grade.periodCode != previousPeriod && !grade.periodShortLabel.isEmpty {
                PeriodDividerView(label: grade.periodShortLabel, theme: theme)
                    .padding(.horizontal, 12)
            }
            CompactGradeSheetRow(
                grade: grade,
                theme: theme,
                subjectIcon: icon,
                subjectColor: color,
                pillMode: appState.subjectPillMode,
                barAccentOverride: accentOverride,
                isSelected: grade.id == activeGradeId,
                isDark: isDark
            )
            .id(grade.id)
            .background(
                GeometryReader { geo in
                    Color.clear.preference(
                        key: NotesGradeTopKey.self,
                        value: [grade.id: geo.frame(in: .named("subjectNotesScroll")).minY]
                    )
                }
            )
            .contentShape(Rectangle())
            .onTapGesture {
                selectAndScroll(id: grade.id, proxy: proxy)
            }
        }
    }

    private func updateActiveFromScroll(positions: [String: CGFloat], targetY: CGFloat) {
        guard !suppressScrollSync, !positions.isEmpty else { return }
        if let closest = positions.min(by: { abs($0.value - targetY) < abs($1.value - targetY) }),
           closest.key != activeGradeId {
            activeGradeId = closest.key
        }
    }

    private func selectAndScroll(id: String, proxy: ScrollViewProxy) {
        suppressScrollSync = true
        unlockTask?.cancel()
        activeGradeId = id
        withAnimation(.snappy(duration: 0.25)) {
            proxy.scrollTo(id, anchor: .top)
        }
        unlockTask = Task { @MainActor in
            try? await Task.sleep(nanoseconds: 420_000_000)
            suppressScrollSync = false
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

        HStack(spacing: compact ? 4 : 5) {
            if pillMode == .icon || pillMode == .iconAndText {
                SubjectIconGlyph(icon: icon, size: iconSize)
            }
            if pillMode == .text || pillMode == .iconAndText {
                Text(label)
                    .font(theme.uiFont(size: fontSize, weight: .semibold))
                    .lineLimit(1)
                    .truncationMode(.tail)
            }
        }
        .foregroundStyle(isSelected ? .white : (isDark ? .white.opacity(0.92) : color))
        .padding(.horizontal, hPad)
        .padding(.vertical, vPad)
        .background(
            Capsule().fill(isSelected ? color : color.opacity(isDark ? 0.22 : 0.14))
        )
        .overlay(
            Capsule().stroke(color.opacity(isSelected ? 1.0 : 0.35), lineWidth: isSelected ? 1.5 : 1)
        )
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
            .background(Capsule().fill(p.barTrack))
            .fixedSize()
    }
}

// MARK: - Ligne d'évaluation compacte « Météo » (Variante C : unique encart sans séparateurs)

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
                // Ligne de détail AU-DESSUS de la barre quand la note est sélectionnée
                HStack(alignment: .center, spacing: 6) {
                    Text(grade.title)
                        .font(theme.uiFont(size: 13, weight: .bold))
                        .foregroundStyle(p.text)
                        .lineLimit(1)

                    CoefBadge(value: grade.coefficient, theme: theme)

                    Spacer(minLength: 4)

                    if isNonCounted && !showsNoBar {
                        NonCountedBadge(theme: theme)
                    }

                    Text(NumberFormatters.shortDate(grade.date))
                        .font(theme.uiFont(size: 11.5))
                        .foregroundStyle(p.muted)
                        .fixedSize()
                }
            }

            if showsNoBar {
                let trimmed = grade.rawValue.trimmingCharacters(in: .whitespacesAndNewlines)
                let isSpecialStatus = grade.isOfficialSpecialStatus
                HStack(spacing: 8) {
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
        .animation(.snappy(duration: 0.2), value: isSelected)
    }
}

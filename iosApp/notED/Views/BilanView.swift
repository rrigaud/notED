import SwiftUI
import NotEdShared

private struct BilanGradeTopKey: PreferenceKey {
    static var defaultValue: [String: CGFloat] = [:]
    static func reduce(value: inout [String: CGFloat], nextValue: () -> [String: CGFloat]) {
        value.merge(nextValue(), uniquingKeysWith: { _, new in new })
    }
}

private enum BilanExpandedCard: String, Identifiable {
    case radar
    case generalBar
    var id: String { rawValue }
}

struct BilanView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.horizontalSizeClass) private var sizeClass
    @Environment(\.colorScheme) private var colorScheme

    @State private var activeGradeId: String?
    @State private var chartActiveGradeId: String?
    @State private var expandedCard: BilanExpandedCard?
    @State private var suppressScrollSync = false
    @State private var unlockTask: Task<Void, Never>?
    @State private var chartDebounceTask: Task<Void, Never>?

    var body: some View {
        let theme = appState.activeTheme
        let p = theme.palette
        let isWide = sizeClass == .regular
        let isDark = (theme.preferredColorScheme ?? colorScheme) == .dark

        NavigationStack {
            ZStack {
                VStack(spacing: 0) {
                    SharedHeaderView(appState: appState, showPeriodBar: true)

                if let summary = appState.currentSummary {
                    let allGrades = appState.chronologicalGrades
                    let chartTargetId = chartActiveGradeId ?? activeGradeId
                    let activeStepIndex = resolveActiveStepIndex(
                        summary: summary,
                        grades: allGrades,
                        activeGradeId: chartTargetId
                    )
                    let activeGrade = resolveActiveGrade(
                        grades: allGrades,
                        activeGradeId: chartTargetId,
                        stepIndex: activeStepIndex
                    )

                    let activeGradeModel = allGrades.first(where: { $0.id == chartTargetId })
                    let activeHighlightOverride = activeGradeModel.flatMap {
                        appState.barAccentOverride(forSubjectCode: $0.subjectCode, name: $0.subjectName)
                    }

                    if isWide {
                        // Écran large (iPad / pliable ouvert) : colonne gauche fixe + notes scrollables à droite
                        ScrollViewReader { scrollProxy in
                            HStack(alignment: .top, spacing: 8) {
                                VStack(spacing: 12) {
                                    radarCard(summary: summary, theme: theme)
                                    statsAndCurveCard(
                                        summary: summary,
                                        theme: theme,
                                        curveHeight: 112,
                                        includeHistogram: true,
                                        activeStepIndex: activeStepIndex,
                                        activeGrade: activeGrade,
                                        highlightOverride: activeHighlightOverride
                                    ) { stepIdx in
                                        scrollToDate(stepIndex: stepIdx, summary: summary, grades: allGrades, proxy: scrollProxy)
                                    }
                                    Spacer(minLength: 0)
                                }
                                .frame(maxWidth: .infinity)
                                .padding(.leading, 16)
                                .padding(.bottom, 16)

                                ScrollView {
                                    LazyVStack(alignment: .leading, spacing: 10) {
                                        gradesListContent(allGrades: allGrades, theme: theme)
                                        Color.clear.frame(height: 260)
                                    }
                                    .padding(.leading, 8)
                                    .padding(.trailing, 16)
                                    .padding(.top, 6)
                                    .padding(.bottom, 24)
                                }
                                .coordinateSpace(name: "bilanScroll")
                                .onPreferenceChange(BilanGradeTopKey.self) { positions in
                                    updateActiveFromScroll(positions: positions, targetY: 16)
                                }
                                .refreshable {
                                    await appState.refreshNotes()
                                }
                                .frame(maxWidth: .infinity)
                            }
                            .onAppear {
                                initializeActiveGrade(grades: allGrades)
                            }
                            .onChange(of: appState.selectedPeriodCode) { _, _ in
                                initializeActiveGrade(grades: appState.chronologicalGrades)
                            }
                        }
                    } else {
                        // Écran fin (iPhone portrait) : ligne fixe (Radar carré + Barre), courbe fixe, notes scrollables dessous
                        ScrollViewReader { scrollProxy in
                            VStack(spacing: 10) {
                                HStack(spacing: 10) {
                                    Button {
                                        withAnimation(.spring(response: 0.34, dampingFraction: 0.82)) {
                                            expandedCard = .radar
                                        }
                                    } label: {
                                        RadarChartView(summary: summary, theme: theme, isSimplified: true, chartHeight: nil)
                                            .equatable()
                                            .padding(6)
                                            .frame(width: 96, height: 96)
                                            .notEdCard(theme: theme)
                                    }
                                    .buttonStyle(.plain)

                                    Button {
                                        withAnimation(.spring(response: 0.34, dampingFraction: 0.82)) {
                                            expandedCard = .generalBar
                                        }
                                    } label: {
                                        generalBarContent(summary: summary, theme: theme)
                                            .padding(.horizontal, 8)
                                            .frame(maxWidth: .infinity)
                                            .frame(height: 96)
                                            .notEdCard(theme: theme)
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
                                            scrollToDate(stepIndex: stepIdx, summary: summary, grades: allGrades, proxy: scrollProxy)
                                        },
                                        highlightOverride: activeHighlightOverride
                                    )
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 10)
                                    .notEdCard(theme: theme)
                                    .padding(.horizontal, 16)
                                }

                                ScrollView {
                                    LazyVStack(alignment: .leading, spacing: 10) {
                                        gradesListContent(allGrades: allGrades, theme: theme)
                                        Color.clear.frame(height: 220)
                                    }
                                    .padding(.horizontal, 16)
                                    .padding(.top, 6)
                                    .padding(.bottom, 24)
                                }
                                .clipped()
                                .coordinateSpace(name: "bilanScroll")
                                .onPreferenceChange(BilanGradeTopKey.self) { positions in
                                    updateActiveFromScroll(positions: positions, targetY: 16)
                                }
                                .refreshable {
                                    await appState.refreshNotes()
                                }
                            }
                            .onAppear {
                                initializeActiveGrade(grades: allGrades)
                            }
                            .onChange(of: appState.selectedPeriodCode) { _, _ in
                                expandedCard = nil
                                initializeActiveGrade(grades: appState.chronologicalGrades)
                            }
                        }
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
                    ZStack {
                        Rectangle()
                            .fill(.ultraThinMaterial)
                            .overlay(Color.black.opacity(isDark ? 0.28 : 0.14))
                            .ignoresSafeArea()

                        Group {
                            switch expanded {
                            case .radar:
                                radarCard(summary: summary, theme: theme, chartHeight: 270, showLegend: true)
                            case .generalBar:
                                generalBarContent(summary: summary, theme: theme)
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 18)
                                    .frame(maxWidth: .infinity)
                                    .notEdCard(theme: theme)
                            }
                        }
                        .shadow(color: .black.opacity(isDark ? 0.35 : 0.18), radius: 24, y: 10)
                        .padding(.horizontal, 18)
                        .transition(.scale(scale: 0.78).combined(with: .opacity))
                    }
                    .contentShape(Rectangle())
                    .onTapGesture {
                        withAnimation(.spring(response: 0.3, dampingFraction: 0.86)) {
                            expandedCard = nil
                        }
                    }
                    .transition(.opacity)
                    .zIndex(10)
                }
            }
            .toolbar(.hidden, for: .navigationBar)
            .onDisappear {
                expandedCard = nil
            }
        }
    }

    private func radarCard(
        summary: PeriodSummary,
        theme: NotEdThemeID,
        chartHeight: CGFloat = 224,
        showLegend: Bool = false
    ) -> some View {
        let p = theme.palette
        return VStack(spacing: 10) {
            RadarChartView(summary: summary, theme: theme, chartHeight: chartHeight)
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
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundStyle(p.text)
                        } else {
                            Text("Élève")
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundStyle(p.text)
                        }
                    }

                    HStack(spacing: 6) {
                        Capsule()
                            .fill(p.classStroke.opacity(0.9))
                            .frame(width: 14, height: 2.5)
                        if let clsAvg = summary.classGeneralAverage?.doubleValue {
                            Text("Classe · \(NumberFormatters.french(clsAvg))")
                                .font(.system(size: 12, weight: .medium))
                                .foregroundStyle(p.muted)
                        } else {
                            Text("Classe")
                                .font(.system(size: 12, weight: .medium))
                                .foregroundStyle(p.muted)
                        }
                    }
                }
                .padding(.bottom, 2)
            }
        }
        .padding(14)
        .notEdCard(theme: theme)
    }

    @ViewBuilder
    private func generalBarContent(summary: PeriodSummary, theme: NotEdThemeID) -> some View {
        if let genAvg = summary.generalAverage?.doubleValue {
            BubbleGradeBar(
                value: genAvg,
                outOf: 20,
                classAverage: summary.classGeneralAverage?.doubleValue,
                classMin: summary.classGeneralMin?.doubleValue,
                classMax: summary.classGeneralMax?.doubleValue,
                size: .hero,
                isAverage: true,
                theme: theme
            )
        } else {
            Text("—")
                .font(theme.numberFont(size: 20, weight: .bold))
                .foregroundStyle(theme.palette.muted)
        }
    }

    private func statsAndCurveCard(
        summary: PeriodSummary,
        theme: NotEdThemeID,
        curveHeight: CGFloat,
        includeHistogram: Bool,
        activeStepIndex: Int?,
        activeGrade: EvolutionActiveGrade?,
        highlightOverride: Color?,
        onSelectStepIndex: @escaping (Int) -> Void
    ) -> some View {
        let p = theme.palette

        return VStack(spacing: 6) {
            if let genAvg = summary.generalAverage?.doubleValue {
                BubbleGradeBar(
                    value: genAvg,
                    outOf: 20,
                    classAverage: summary.classGeneralAverage?.doubleValue,
                    classMin: summary.classGeneralMin?.doubleValue,
                    classMax: summary.classGeneralMax?.doubleValue,
                    size: .hero,
                    isAverage: true,
                    theme: theme
                )
            }

            if summary.evolution.count >= 2 {
                EvolutionChartView(
                    points: summary.evolution,
                    theme: theme,
                    height: curveHeight,
                    periodBoundaries: appState.annualPeriodBoundaries,
                    showStaticAveragePoints: false,
                    activeStepIndex: activeStepIndex,
                    activeGrade: activeGrade,
                    onSelectStepIndex: onSelectStepIndex,
                    highlightOverride: highlightOverride
                )
            }

            if includeHistogram && appState.shouldShowPeriodHistogram {
                Divider().overlay(p.cardBorder)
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

    @ViewBuilder
    private func gradesListContent(allGrades: [ComputedGrade], theme: NotEdThemeID) -> some View {
        let isAnnual = appState.selectedPeriodCode == AverageCalculator.shared.ANNUAL_PERIOD_CODE
        let isDark = (theme.preferredColorScheme ?? colorScheme) == .dark

        ForEach(Array(allGrades.enumerated()), id: \.element.id) { index, grade in
            let previousPeriod = index > 0 ? allGrades[index - 1].periodCode : nil
            if isAnnual && index > 0 && grade.periodCode != previousPeriod && !grade.periodShortLabel.isEmpty {
                PeriodDividerView(label: grade.periodShortLabel, theme: theme)
            }
            Button {
                appState.openGradeInSubjects(subjectCode: grade.subjectCode, gradeId: grade.id)
            } label: {
                TwoLineGradeCard(
                    grade: grade,
                    theme: theme,
                    subjectIcon: appState.subjectIcon(forCode: grade.subjectCode, name: grade.subjectName),
                    subjectColor: appState.subjectColor(forCode: grade.subjectCode, name: grade.subjectName).color,
                    barAccentOverride: appState.barAccentOverride(forSubjectCode: grade.subjectCode, name: grade.subjectName),
                    isHighlighted: grade.id == activeGradeId,
                    isDark: isDark
                )
            }
            .buttonStyle(.plain)
            .id(grade.id)
            .background(
                GeometryReader { geo in
                    Color.clear.preference(
                        key: BilanGradeTopKey.self,
                        value: [grade.id: geo.frame(in: .named("bilanScroll")).minY]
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

            // Anti-rebond (55 ms) pour la courbe : évite d'empiler 15 animations de zoom Y lors d'un flick rapide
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
        let formatted = NumberFormatters.french(valueOn20, maxDecimals: 2)
        return EvolutionActiveGrade(
            stepIndex: step,
            valueOn20: valueOn20,
            label: "\(shortCode) · \(formatted)"
        )
    }

    private func resolveActiveStepIndex(
        summary: PeriodSummary,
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
        summary: PeriodSummary,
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

struct TwoLineGradeCard: View {
    let grade: ComputedGrade
    let theme: NotEdThemeID
    let subjectIcon: SubjectIconChoice
    let subjectColor: Color
    let barAccentOverride: Color?
    var isHighlighted: Bool = false
    var isDark: Bool = false

    var body: some View {
        let p = theme.palette
        let highlight = barAccentOverride ?? theme.selectionHighlightColor
        let isNonCounted = grade.isHiddenNonCounted
        let showsNoBar = grade.isExcludedStatus || grade.valueOn20 == nil
        VStack(alignment: .leading, spacing: 4) {
            // Ligne 1 : Icône + Matière (coef X) à gauche · badge éventuel + date à droite
            HStack(alignment: .center, spacing: 6) {
                SubjectIconGlyph(icon: subjectIcon, size: 11)
                    .foregroundStyle(.white)
                    .frame(width: 22, height: 22)
                    .background(Circle().fill(subjectColor))
                (Text(grade.subjectName).fontWeight(.semibold).foregroundStyle(p.text)
                 + Text(" (coef \(NumberFormatters.coef(grade.subjectCoefficient)))").foregroundStyle(p.muted))
                    .font(theme.uiFont(size: 13))
                    .lineLimit(1)
                Spacer(minLength: 4)
                if isNonCounted && !showsNoBar {
                    NonCountedBadge(theme: theme)
                }
                Text(NumberFormatters.shortDate(grade.date))
                    .font(.system(size: 12))
                    .foregroundStyle(p.muted)
            }

            // Ligne 2 : Nom de l'évaluation (coef X)
            (Text(grade.title).fontWeight(.medium).foregroundStyle(p.text)
             + Text(" (coef \(NumberFormatters.coef(grade.coefficient)))").foregroundStyle(p.muted))
                .font(theme.uiFont(size: 12))
                .lineLimit(1)

            gradeVisual
        }
        .padding(12)
        .notEdGradeCard(theme: theme, isNonCounted: isNonCounted)
        .overlay(
            RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                .fill(isHighlighted ? highlight.opacity(isDark ? 0.22 : 0.13) : .clear)
                .allowsHitTesting(false)
        )
        .overlay(
            RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                .stroke(isHighlighted ? highlight : .clear, lineWidth: 2.5)
                .allowsHitTesting(false)
        )
        .shadow(
            color: isHighlighted ? highlight.opacity(isDark ? 0.34 : 0.24) : .clear,
            radius: isHighlighted ? 7 : 0,
            y: 2
        )
        .animation(.snappy(duration: 0.18), value: isHighlighted)
    }

    @ViewBuilder
    private var gradeVisual: some View {
        let p = theme.palette
        if grade.isExcludedStatus || grade.valueOn20 == nil {
            let trimmed = grade.rawValue.trimmingCharacters(in: .whitespacesAndNewlines)
            let isSpecialStatus = grade.isOfficialSpecialStatus
            HStack {
                Text(isSpecialStatus ? grade.officialStatusLabel : (trimmed.isEmpty ? "—" : trimmed))
                    .font(.caption.bold())
                    .foregroundStyle(isSpecialStatus ? p.accent : p.muted)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(Capsule().fill(isSpecialStatus ? p.accentSoft : p.barTrack))
                Spacer()
                Text(isSpecialStatus ? "Hors moyenne" : "Non comptée")
                    .font(.caption2)
                    .foregroundStyle(p.muted)
            }
            .padding(.top, 4)
        } else {
            let rawVal = grade.fastRawValue
            let outOf = grade.outOf > 0 ? grade.outOf : 20
            let clsRaw = grade.classAverageOn20.map { ($0.doubleValue / 20.0) * outOf }
            let minRaw = grade.classMinOn20.map { ($0.doubleValue / 20.0) * outOf }
            let maxRaw = grade.classMaxOn20.map { ($0.doubleValue / 20.0) * outOf }

            BubbleGradeBar(
                value: rawVal,
                outOf: outOf,
                classAverage: clsRaw,
                classMin: minRaw,
                classMax: maxRaw,
                size: .compact,
                isAverage: false,
                theme: theme,
                accentOverride: barAccentOverride
            )
        }
    }
}

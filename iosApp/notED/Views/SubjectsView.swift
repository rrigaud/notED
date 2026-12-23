import SwiftUI
import NotEdShared

private struct GradeCardTopKey: PreferenceKey {
    static var defaultValue: [String: CGFloat] = [:]
    static func reduce(value: inout [String: CGFloat], nextValue: () -> [String: CGFloat]) {
        value.merge(nextValue(), uniquingKeysWith: { _, new in new })
    }
}

struct SubjectsView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.horizontalSizeClass) private var sizeClass
    @Environment(\.colorScheme) private var colorScheme
    @State private var selectedCode: String?
    @State private var availableWidth: CGFloat = 390

    var body: some View {
        let theme = appState.activeTheme
        let subjects = appState.sortedSubjects
        let activeSubject = subjects.first(where: { $0.code == selectedCode }) ?? subjects.first
        let periodLabel = appState.currentSummary?.shortLabel ?? ""

        NavigationStack {
            VStack(spacing: 0) {
                SharedHeaderView(appState: appState, showPeriodBar: true)

                if sizeClass == .regular {
                    HStack(alignment: .top, spacing: 0) {
                        subjectsList(subjects: subjects)
                            .frame(minWidth: 300, idealWidth: 350, maxWidth: 400)

                        Divider()
                            .overlay(theme.palette.cardBorder)

                        if let subject = activeSubject {
                            SubjectDetailView(
                                subject: subject,
                                periodShortLabel: periodLabel,
                                isAnnual: appState.selectedPeriodCode == AverageCalculator.shared.ANNUAL_PERIOD_CODE,
                                showNonSignificant: appState.showNonSignificant,
                                embedBackground: false
                            )
                            .id("\(subject.code)_\(appState.selectedPeriodCode)_\(appState.showNonSignificant)")
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                        } else {
                            Text("Sélectionne une matière")
                                .foregroundStyle(theme.palette.muted)
                                .frame(maxWidth: .infinity, maxHeight: .infinity)
                        }
                    }
                } else {
                    // Proposition B : sélecteur horizontal de matières + détail sticky direct
                    VStack(spacing: 0) {
                        if !subjects.isEmpty {
                            subjectPillsBar(subjects: subjects, activeCode: activeSubject?.code, theme: theme)
                        }

                        if let subject = activeSubject {
                            SubjectDetailView(
                                subject: subject,
                                periodShortLabel: periodLabel,
                                isAnnual: appState.selectedPeriodCode == AverageCalculator.shared.ANNUAL_PERIOD_CODE,
                                showNonSignificant: appState.showNonSignificant,
                                embedBackground: false
                            )
                            .id("\(subject.code)_\(appState.selectedPeriodCode)_\(appState.showNonSignificant)")
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                        } else {
                            Spacer()
                            Text("Aucune matière pour cette période.")
                                .foregroundStyle(theme.palette.muted)
                            Spacer()
                        }
                    }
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
            .toolbar(.hidden, for: .navigationBar)
            .onAppear {
                applyPendingFocus()
            }
            .onChange(of: appState.focusedSubjectCode) { _, _ in
                applyPendingFocus()
            }
        }
    }

    private func applyPendingFocus() {
        if let code = appState.focusedSubjectCode {
            selectedCode = code
            appState.focusedSubjectCode = nil
        }
    }

    private func subjectPillsBar(subjects: [ComputedSubject], activeCode: String?, theme: NotEdThemeID) -> some View {
        let useFullName = availableWidth >= 600
        let isDark = (theme.preferredColorScheme ?? colorScheme) == .dark
        let pillMode = appState.subjectPillMode
        return ScrollViewReader { proxy in
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(subjects, id: \.code) { subject in
                        let isSelected = subject.code == activeCode
                        let color = appState.subjectColor(for: subject)
                        let icon = appState.subjectIcon(for: subject)
                        let pillLabel = (useFullName || subject.code.isEmpty) ? subject.name : subject.code

                        Button {
                            withAnimation(.snappy(duration: 0.2)) {
                                selectedCode = subject.code
                            }
                        } label: {
                            HStack(spacing: 5) {
                                if pillMode == .icon || pillMode == .iconAndText {
                                    SubjectIconGlyph(icon: icon, size: pillMode == .icon ? 15 : 12)
                                }
                                if pillMode == .text || pillMode == .iconAndText {
                                    Text(pillLabel)
                                        .font(.system(size: 13, weight: .semibold))
                                        .lineLimit(1)
                                }
                            }
                            .foregroundStyle(isSelected ? Color.white : color.softForeground(isDark: isDark))
                            .padding(.horizontal, pillMode == .icon ? 11 : 12)
                            .padding(.vertical, 7)
                            .background(
                                Capsule().fill(isSelected ? color.color : color.softFill(isDark: isDark))
                            )
                            .overlay(
                                Capsule().stroke(
                                    isSelected ? color.color : color.softStroke(isDark: isDark),
                                    lineWidth: isSelected ? 1.5 : 1
                                )
                            )
                        }
                        .buttonStyle(.plain)
                        .id(subject.code)
                    }
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 10)
            }
            .onAppear {
                if let code = activeCode {
                    proxy.scrollTo(code, anchor: .center)
                }
            }
            .onChange(of: activeCode) { _, newCode in
                if let code = newCode {
                    withAnimation(.snappy(duration: 0.22)) {
                        proxy.scrollTo(code, anchor: .center)
                    }
                }
            }
        }
    }

    private func subjectsList(subjects: [ComputedSubject]) -> some View {
        let theme = appState.activeTheme
        let p = theme.palette
        let isDark = (theme.preferredColorScheme ?? colorScheme) == .dark
        let activeCode = (subjects.first(where: { $0.code == selectedCode }) ?? subjects.first)?.code

        return ScrollView {
            LazyVStack(spacing: 10) {
                ForEach(subjects, id: \.code) { subject in
                    let isSelected = activeCode == subject.code
                    let subjectColor = appState.subjectColor(for: subject).color
                    Button {
                        withAnimation(.snappy(duration: 0.18)) {
                            selectedCode = subject.code
                        }
                    } label: {
                        subjectRowCard(subject: subject, theme: theme)
                            .overlay(
                                RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                                    .fill(isSelected ? subjectColor.opacity(isDark ? 0.22 : 0.13) : .clear)
                                    .allowsHitTesting(false)
                            )
                            .overlay(
                                RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                                    .stroke(isSelected ? subjectColor : .clear, lineWidth: 2.5)
                                    .allowsHitTesting(false)
                            )
                            .shadow(
                                color: isSelected ? subjectColor.opacity(isDark ? 0.34 : 0.24) : .clear,
                                radius: isSelected ? 7 : 0,
                                y: 2
                            )
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .padding(.bottom, 24)
        }
    }

    private func subjectRowCard(subject: ComputedSubject, theme: NotEdThemeID) -> some View {
        let p = theme.palette
        let visibleGrades = subject.grades.filter { appState.showNonSignificant || !$0.isHiddenNonCounted }
        let icon = appState.subjectIcon(for: subject)
        let color = appState.subjectColor(for: subject)
        return VStack(alignment: .leading, spacing: 2) {
            HStack(alignment: .center, spacing: 6) {
                SubjectIconGlyph(icon: icon, size: 11)
                    .foregroundStyle(.white)
                    .frame(width: 22, height: 22)
                    .background(Circle().fill(color.color))
                (Text(subject.name).fontWeight(.semibold).foregroundStyle(p.text)
                 + Text(" (coef \(NumberFormatters.coef(subject.coefficient)))").foregroundStyle(p.muted))
                    .font(theme.uiFont(size: 13))
                    .lineLimit(1)
                Spacer(minLength: 8)
                Text("\(visibleGrades.count) note\(visibleGrades.count > 1 ? "s" : "")")
                    .font(.system(size: 12))
                    .foregroundStyle(p.muted)
            }

            if let avg = subject.average?.doubleValue {
                BubbleGradeBar(
                    value: avg,
                    outOf: 20,
                    classAverage: subject.classAverage?.doubleValue,
                    classMin: subject.classMin?.doubleValue,
                    classMax: subject.classMax?.doubleValue,
                    size: .compact,
                    isAverage: true,
                    theme: theme,
                    accentOverride: appState.barAccentOverride(forSubjectCode: subject.code, name: subject.name)
                )
            }
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 10)
        .notEdCard(theme: theme)
    }
}

struct SubjectDetailView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.colorScheme) private var colorScheme
    let subject: ComputedSubject
    let periodShortLabel: String
    let isAnnual: Bool
    let embedBackground: Bool

    // Données précalculées une seule fois par matière/période (0 appel Kotlin pendant le scroll 120 Hz)
    private let grades: [ComputedGrade]
    private let evolutionPoints: [EvolutionPoint]
    private let gradePoints: [EvolutionGradePoint]
    private let periodBoundaries: [EvolutionPeriodBoundary]

    @State private var activeGradeId: String?
    @State private var suppressScrollSync = false
    @State private var unlockTask: Task<Void, Never>?

    init(
        subject: ComputedSubject,
        periodShortLabel: String,
        isAnnual: Bool,
        showNonSignificant: Bool,
        embedBackground: Bool = true
    ) {
        self.subject = subject
        self.periodShortLabel = periodShortLabel
        self.isAnnual = isAnnual
        self.embedBackground = embedBackground

        self.grades = subject.grades
            .filter { showNonSignificant || !$0.isHiddenNonCounted }
            .sorted { ($0.date, $0.id) > ($1.date, $1.id) }
        self.evolutionPoints = AverageCalculator.shared.computeSubjectEvolution(subject: subject)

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
                label: NumberFormatters.french(v, maxDecimals: 2),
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
        let p = theme.palette

        ScrollViewReader { scrollProxy in
            VStack(spacing: 0) {
                // Encart du haut FIGÉ (sticky) : grande barre + courbe interactive bidirectionnelle
                VStack(alignment: .leading, spacing: 8) {
                    let icon = appState.subjectIcon(for: subject)
                    let subjectColor = appState.subjectColor(for: subject)
                    HStack(alignment: .center, spacing: 8) {
                        SubjectIconGlyph(icon: icon, size: 13)
                            .foregroundStyle(.white)
                            .frame(width: 28, height: 28)
                            .background(Circle().fill(subjectColor.color))
                        (Text(subject.name).fontWeight(.bold).foregroundStyle(p.text)
                         + Text(" (coef \(NumberFormatters.coef(subject.coefficient)))")
                            .font(theme.uiFont(size: 13))
                            .foregroundStyle(p.muted))
                            .font(theme.uiFont(size: 17, weight: .bold))
                            .lineLimit(1)
                        Spacer(minLength: 8)
                        Text(periodShortLabel)
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(p.muted)
                    }

                    if let avg = subject.average?.doubleValue {
                        BubbleGradeBar(
                            value: avg,
                            outOf: 20,
                            classAverage: subject.classAverage?.doubleValue,
                            classMin: subject.classMin?.doubleValue,
                            classMax: subject.classMax?.doubleValue,
                            size: .hero,
                            isAverage: true,
                            theme: theme,
                            accentOverride: appState.barAccentOverride(forSubjectCode: subject.code, name: subject.name)
                        )
                    }

                    if evolutionPoints.count >= 2 {
                        EvolutionChartView(
                            points: evolutionPoints,
                            theme: theme,
                            height: 112,
                            gradePoints: gradePoints,
                            periodBoundaries: periodBoundaries,
                            showAllGradeLabels: !isAnnual,
                            selectedGradeId: activeGradeId,
                            onSelectGrade: { hitId in
                                selectAndScroll(id: hitId, proxy: scrollProxy)
                            },
                            highlightOverride: appState.barAccentOverride(forSubjectCode: subject.code, name: subject.name)
                        )
                    }
                }
                .padding(14)
                .notEdCard(theme: theme)
                .padding(.horizontal, 16)
                .padding(.top, 2)
                .padding(.bottom, 10)

                // Liste d'évaluations scrollable indépendamment (synchronisée avec la courbe)
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 10) {
                        ForEach(Array(grades.enumerated()), id: \.element.id) { index, grade in
                            let previousPeriod = index > 0 ? grades[index - 1].periodCode : nil
                            if isAnnual && index > 0 && grade.periodCode != previousPeriod && !grade.periodShortLabel.isEmpty {
                                PeriodDividerView(label: grade.periodShortLabel, theme: theme)
                            }
                            evaluationCard(
                                grade: grade,
                                isHighlighted: grade.id == activeGradeId,
                                theme: theme
                            )
                            .id(grade.id)
                            .background(
                                GeometryReader { geo in
                                    Color.clear.preference(
                                        key: GradeCardTopKey.self,
                                        value: [grade.id: geo.frame(in: .named("evalScroll")).minY]
                                    )
                                }
                            )
                            .contentShape(Rectangle())
                            .onTapGesture {
                                selectAndScroll(id: grade.id, proxy: scrollProxy)
                            }
                        }

                        // Marge basse permettant de remonter les dernières évaluations sous la courbe
                        Color.clear.frame(height: 220)
                    }
                    .padding(.horizontal, 16)
                    .padding(.top, 4)
                    .padding(.bottom, 24)
                }
                .coordinateSpace(name: "evalScroll")
                .onPreferenceChange(GradeCardTopKey.self) { positions in
                    guard !suppressScrollSync, !positions.isEmpty else { return }
                    let targetY: CGFloat = 14
                    if let closest = positions.min(by: { abs($0.value - targetY) < abs($1.value - targetY) }),
                       closest.key != activeGradeId {
                        activeGradeId = closest.key
                    }
                }
            }
            .background {
                if embedBackground {
                    ThemeBackgroundView(theme: theme)
                }
            }
            .onAppear {
                if let pendingId = appState.focusedGradeId, grades.contains(where: { $0.id == pendingId }) {
                    appState.focusedGradeId = nil
                    Task { @MainActor in
                        try? await Task.sleep(nanoseconds: 80_000_000)
                        selectAndScroll(id: pendingId, proxy: scrollProxy)
                    }
                } else if activeGradeId == nil {
                    activeGradeId = grades.first?.id
                }
            }
            .onChange(of: appState.focusedGradeId) { _, pendingId in
                guard let id = pendingId, grades.contains(where: { $0.id == id }) else { return }
                appState.focusedGradeId = nil
                selectAndScroll(id: id, proxy: scrollProxy)
            }
        }
        .navigationBarTitleDisplayMode(.inline)
    }

    private func selectAndScroll(id: String, proxy: ScrollViewProxy) {
        suppressScrollSync = true
        unlockTask?.cancel()
        withAnimation(.snappy(duration: 0.18)) {
            activeGradeId = id
            proxy.scrollTo(id, anchor: .top)
        }
        unlockTask = Task { @MainActor in
            try? await Task.sleep(nanoseconds: 380_000_000)
            suppressScrollSync = false
        }
    }

    private func evaluationCard(grade: ComputedGrade, isHighlighted: Bool, theme: NotEdThemeID) -> some View {
        let p = theme.palette
        let isDark = (theme.preferredColorScheme ?? colorScheme) == .dark
        let highlight = appState.barAccentOverride(forSubjectCode: grade.subjectCode, name: grade.subjectName) ?? theme.selectionHighlightColor
        let isSpecialStatus = grade.isOfficialSpecialStatus
        let isNonCounted = grade.isHiddenNonCounted
        let showsNoBar = grade.isExcludedStatus || grade.valueOn20 == nil
        let icon = appState.subjectIcon(forCode: grade.subjectCode, name: grade.subjectName)
        let subjectColor = appState.subjectColor(forCode: grade.subjectCode, name: grade.subjectName).color
        return VStack(alignment: .leading, spacing: 2) {
            HStack(alignment: .center, spacing: 6) {
                SubjectIconGlyph(icon: icon, size: 11)
                    .foregroundStyle(.white)
                    .frame(width: 22, height: 22)
                    .background(Circle().fill(subjectColor))
                (Text(grade.title).fontWeight(.semibold).foregroundStyle(p.text)
                 + Text(" (coef \(NumberFormatters.coef(grade.coefficient)))").foregroundStyle(p.muted))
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

            if showsNoBar {
                let trimmed = grade.rawValue.trimmingCharacters(in: .whitespacesAndNewlines)
                HStack {
                    Text(isSpecialStatus ? grade.officialStatusLabel : (trimmed.isEmpty ? "—" : trimmed))
                        .font(.caption.bold())
                        .foregroundStyle(isSpecialStatus ? p.accent : p.muted)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 4)
                        .background(Capsule().fill(isSpecialStatus ? p.accentSoft : p.barTrack))
                    Spacer()
                    Text(isSpecialStatus ? "Hors moyenne" : "Non comptée").font(.caption2).foregroundStyle(p.muted)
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
                    accentOverride: appState.barAccentOverride(forSubjectCode: grade.subjectCode, name: grade.subjectName)
                )
            }
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 10)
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
}

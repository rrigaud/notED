import SwiftUI
import NotEdShared

private enum AccueilHomeworkBucket: Identifiable {
    case nextDay
    case week
    case total

    var id: String {
        switch self {
        case .nextDay: return "nextDay"
        case .week: return "week"
        case .total: return "total"
        }
    }
}

/// Page d'accueil façon tableau de bord (widgets isolés & indépendants) :
/// - Encart Devoirs : 3 colonnes séparées verticalement avec anneaux verts + nb d'évaluations
/// - Encart Moyenne & Radar : vue d'ensemble + bandeau défilant des 10 dernières notes
struct AccueilView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.colorScheme) private var colorScheme

    @State private var expandedBucket: AccueilHomeworkBucket?
    @State private var isSummaryExpanded = false
    @State private var selectedDocumentName: String?
    @State private var availableWidth: CGFloat = 390
    @State private var hapticTick = 0

    private static let doneGreen = Color(red: 0.086, green: 0.639, blue: 0.290)

    private static let isoParser: DateFormatter = {
        let df = DateFormatter()
        df.locale = Locale(identifier: "en_US_POSIX")
        df.dateFormat = "yyyy-MM-dd"
        return df
    }()

    private static let shortDayFormatter: DateFormatter = {
        let df = DateFormatter()
        df.locale = Locale(identifier: "fr_FR")
        df.dateFormat = "EEE d MMM"
        return df
    }()

    private static let fullDayFormatter: DateFormatter = {
        let df = DateFormatter()
        df.locale = Locale(identifier: "fr_FR")
        df.dateFormat = "EEEE d MMMM"
        return df
    }()

    private var isWide: Bool {
        availableWidth >= 600
    }

    var body: some View {
        let theme = appState.activeTheme
        let isDark = (theme.preferredColorScheme ?? colorScheme) == .dark

        let allHomework = collectHomeworkEntries()
        let nextDayEntries = filterNextDay(allHomework)
        let weekEntries = filterSevenDaysFromFirstCourse(allHomework)
        let nextDayTitle = nextDayLabel(from: nextDayEntries)

        NavigationStack {
            ZStack {
                VStack(spacing: 0) {
                    SharedHeaderView(appState: appState, showPeriodBar: false)

                    ScrollView {
                        Group {
                            if isWide {
                                HStack(alignment: .top, spacing: 14) {
                                    homeworkWidgetCard(
                                        nextDayTitle: nextDayTitle,
                                        nextDayEntries: nextDayEntries,
                                        weekEntries: weekEntries,
                                        totalEntries: allHomework,
                                        theme: theme
                                    )
                                    .frame(maxWidth: .infinity)

                                    summaryWidgetCard(theme: theme, isDark: isDark)
                                        .frame(maxWidth: .infinity)
                                }
                            } else {
                                VStack(spacing: 14) {
                                    homeworkWidgetCard(
                                        nextDayTitle: nextDayTitle,
                                        nextDayEntries: nextDayEntries,
                                        weekEntries: weekEntries,
                                        totalEntries: allHomework,
                                        theme: theme
                                    )

                                    summaryWidgetCard(theme: theme, isDark: isDark)
                                }
                            }
                        }
                        .padding(.horizontal, 16)
                        .padding(.top, 6)
                        .padding(.bottom, 120)
                    }
                    .refreshable {
                        async let notesRefresh: Void = appState.refreshNotes()
                        async let hwRefresh: Void = appState.refreshHomework()
                        _ = await (notesRefresh, hwRefresh)
                    }
                }
                .background {
                    ThemeBackgroundView(theme: theme)
                }

                // Overlay flouté affichant les devoirs du bloc sélectionné (cochables en direct !)
                if let bucket = expandedBucket {
                    let info = overlayInfo(
                        for: bucket,
                        nextDayEntries: nextDayEntries,
                        weekEntries: weekEntries,
                        allHomework: allHomework
                    )
                    homeworkOverlay(
                        title: info.title,
                        entries: info.entries,
                        theme: theme,
                        isDark: isDark
                    )
                }

                // Overlay flouté : MOY-GEN + Radar + moyennes de toutes les matières
                if isSummaryExpanded, let summary = appState.homePeriodSummary {
                    summaryOverviewOverlay(summary: summary, theme: theme, isDark: isDark)
                }

                // Toast discret en haut au centre (synchro des coches depuis l'overlay)
                VStack {
                    HomeworkSyncToastView(appState: appState, theme: theme)
                        .padding(.top, 8)
                    Spacer()
                }
                .zIndex(30)
                .allowsHitTesting(false)
            }
            .onGeometryChange(for: CGFloat.self) { proxy in
                proxy.size.width
            } action: { newWidth in
                if abs(newWidth - availableWidth) > 1 {
                    availableWidth = newWidth
                }
            }
            .alert(
                "Document sur EcoleDirecte",
                isPresented: Binding(
                    get: { selectedDocumentName != nil },
                    set: { if !$0 { selectedDocumentName = nil } }
                )
            ) {
                Button("Compris", role: .cancel) {
                    selectedDocumentName = nil
                }
            } message: {
                Text("Pour consulter ou télécharger \(selectedDocumentName ?? "ce document"), ouvre l’application officielle EcoleDirecte.")
            }
            .sensoryFeedback(.impact(weight: .light), trigger: hapticTick)
            .toolbar(.hidden, for: .navigationBar)
            .task {
                if appState.homeworkPayload == nil && !appState.isLoadingHomework {
                    await appState.refreshHomework()
                }
            }
        }
    }

    // MARK: - Widget Devoirs (isolé : spinner / erreur / 3 colonnes + évals)

    private func homeworkWidgetCard(
        nextDayTitle: String,
        nextDayEntries: [HomeworkEntry],
        weekEntries: [HomeworkEntry],
        totalEntries: [HomeworkEntry],
        theme: NotEdThemeID
    ) -> some View {
        let p = theme.palette

        return ZStack(alignment: .topLeading) {
            VStack(alignment: .leading, spacing: 10) {
                HStack(alignment: .top, spacing: 0) {
                    homeworkRingColumn(
                        title: nextDayTitle,
                        entries: nextDayEntries,
                        theme: theme
                    ) {
                        withAnimation(.spring(response: 0.32, dampingFraction: 0.84)) {
                            expandedBucket = .nextDay
                        }
                    }

                    Rectangle()
                        .fill(p.cardBorder)
                        .frame(width: 1, height: 112)

                    homeworkRingColumn(
                        title: "7 jours",
                        entries: weekEntries,
                        theme: theme
                    ) {
                        withAnimation(.spring(response: 0.32, dampingFraction: 0.84)) {
                            expandedBucket = .week
                        }
                    }

                    Rectangle()
                        .fill(p.cardBorder)
                        .frame(width: 1, height: 112)

                    homeworkRingColumn(
                        title: "Total",
                        entries: totalEntries,
                        theme: theme
                    ) {
                        withAnimation(.spring(response: 0.32, dampingFraction: 0.84)) {
                            expandedBucket = .total
                        }
                    }
                }
                .padding(.top, 10)
            }
            .padding(14)
            .padding(.top, 6)
            .notEdCard(theme: theme)
            .modifier(WidgetRefreshOverlay(
                isLoading: appState.isLoadingHomework,
                loadingLabel: "Mise à jour des devoirs…",
                errorMessage: appState.homeworkError,
                cornerRadius: p.cornerRadius,
                theme: theme,
                onRetry: { Task { await appState.refreshHomework() } }
            ))
            .padding(.top, 14)

            FloatingWidgetIconBadge(
                systemImage: "text.book.closed.fill",
                theme: theme
            )
            .padding(.leading, 12)
        }
    }

    private func homeworkRingColumn(
        title: String,
        entries: [HomeworkEntry],
        theme: NotEdThemeID,
        action: @escaping () -> Void
    ) -> some View {
        let p = theme.palette
        let total = entries.count
        let done = entries.filter { appState.isHomeworkDone($0) }.count
        let remaining = max(0, total - done)
        let progress: Double = total == 0 ? 1.0 : Double(done) / Double(total)
        let evalCount = entries.filter { entry in
            !appState.isHomeworkDone(entry)
                && (entry.isEvaluation || !EvaluationKeywordDetector.shared.findMatches(text: entry.homeworkText).isEmpty)
        }.count

        return Button(action: action) {
            VStack(spacing: 8) {
                Text(title)
                    .font(theme.uiFont(size: 12, weight: .semibold))
                    .foregroundStyle(p.muted)
                    .lineLimit(1)
                    .minimumScaleFactor(0.85)

                ZStack {
                    Circle()
                        .stroke(p.barTrack, lineWidth: 6.5)

                    Circle()
                        .trim(from: 0, to: CGFloat(progress))
                        .stroke(
                            Self.doneGreen,
                            style: StrokeStyle(lineWidth: 6.5, lineCap: .round)
                        )
                        .rotationEffect(.degrees(-90))
                        .animation(.snappy(duration: 0.3), value: progress)

                    if remaining == 0 {
                        Image(systemName: "checkmark")
                            .font(.system(size: 21, weight: .bold))
                            .foregroundStyle(Self.doneGreen)
                    } else {
                        Text("\(remaining)")
                            .font(theme.numberFont(size: 20, weight: .bold))
                            .foregroundStyle(p.text)
                    }
                }
                .frame(width: 58, height: 58)

                Group {
                    if evalCount > 0 {
                        Text("\(evalCount) éval.")
                            .font(theme.uiFont(size: 11.5, weight: .bold))
                            .lineLimit(1)
                            .foregroundStyle(p.accent)
                            .padding(.horizontal, 9)
                            .padding(.vertical, 3.5)
                            .background(Capsule().fill(p.accentSoft))
                            .overlay(Capsule().stroke(p.accent.opacity(0.32), lineWidth: 0.9))
                    } else {
                        Color.clear
                    }
                }
                .frame(height: 24)
            }
            .frame(maxWidth: .infinity)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    // MARK: - Widget Notes (MOY-GEN + bouton agrandir + 5 dernières notes compactes)

    @ViewBuilder
    private func summaryWidgetCard(theme: NotEdThemeID, isDark: Bool) -> some View {
        let p = theme.palette
        ZStack(alignment: .topLeading) {
            if let summary = appState.homePeriodSummary {
                let recentGrades = Array(appState.homeRecentGrades.prefix(5))

                VStack(alignment: .leading, spacing: 12) {
                    // Ligne 1 : MOY-GEN compact hybride + gros bouton pour ouvrir radar & matières
                    HStack(alignment: .center, spacing: 10) {
                        Button {
                            withAnimation(.spring(response: 0.32, dampingFraction: 0.84)) {
                                isSummaryExpanded = true
                            }
                        } label: {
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
                                    .frame(maxWidth: .infinity, minHeight: 44)
                            }
                        }
                        .buttonStyle(.plain)

                        Button {
                            withAnimation(.spring(response: 0.32, dampingFraction: 0.84)) {
                                isSummaryExpanded = true
                            }
                        } label: {
                            Image(systemName: "arrow.up.left.and.arrow.down.right")
                                .font(.system(size: 16, weight: .bold))
                                .foregroundStyle(p.accent)
                                .frame(width: 42, height: 42)
                                .background(Circle().fill(p.accentSoft))
                                .overlay(Circle().stroke(p.accent.opacity(0.32), lineWidth: 1))
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel("Voir le radar et toutes les matières")
                    }
                    .padding(.top, 10)

                    // Séparateur avec titre « Dernières notes »
                    if !recentGrades.isEmpty {
                        HStack(spacing: 8) {
                            Text("Dernières notes")
                                .font(theme.uiFont(size: 12, weight: .bold))
                                .foregroundStyle(p.muted)
                                .fixedSize()

                            Rectangle()
                                .fill(p.cardBorder)
                                .frame(height: 1)
                        }
                        .padding(.top, 2)

                        VStack(spacing: 8) {
                            ForEach(recentGrades, id: \.id) { grade in
                                let icon = appState.subjectIcon(forCode: grade.subjectCode, name: grade.subjectName)
                                let subjectColor = appState.subjectColor(forCode: grade.subjectCode, name: grade.subjectName).color
                                let barColor = appState.barAccentOverride(forSubjectCode: grade.subjectCode, name: grade.subjectName) ?? subjectColor
                                let rawCode = grade.subjectCode.trimmingCharacters(in: .whitespacesAndNewlines)
                                let pillLabel = rawCode.isEmpty ? grade.subjectName : rawCode
                                let rawVal = grade.fastRawValue
                                let outOf = grade.outOf > 0 ? grade.outOf : 20
                                let clsRaw = grade.classAverageOn20.map { ($0.doubleValue / 20.0) * outOf }
                                let minRaw = grade.classMinOn20.map { ($0.doubleValue / 20.0) * outOf }
                                let maxRaw = grade.classMaxOn20.map { ($0.doubleValue / 20.0) * outOf }

                                Button {
                                    appState.openGradeInNotes(subjectCode: grade.subjectCode, gradeId: grade.id)
                                } label: {
                                    HStack(alignment: .center, spacing: 8) {
                                        Text(NumberFormatters.shortDate(grade.date))
                                            .font(theme.uiFont(size: 11.5))
                                            .foregroundStyle(p.muted)
                                            .frame(width: 44, alignment: .leading)
                                            .lineLimit(1)

                                        CompactWeatherGradeBar(
                                            value: rawVal,
                                            outOf: outOf,
                                            classAverage: clsRaw,
                                            classMin: minRaw,
                                            classMax: maxRaw,
                                            barColor: barColor,
                                            theme: theme,
                                            isDark: isDark,
                                            isAverage: false,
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
                                    .contentShape(Rectangle())
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }
                .padding(14)
                .padding(.top, 6)
                .notEdCard(theme: theme)
                .modifier(WidgetRefreshOverlay(
                    isLoading: appState.isLoading,
                    loadingLabel: "Mise à jour des notes…",
                    errorMessage: appState.errorMessage,
                    cornerRadius: p.cornerRadius,
                    theme: theme,
                    onRetry: { Task { await appState.refreshNotes() } }
                ))
                .padding(.top, 14)
            } else {
                VStack(alignment: .leading, spacing: 12) {
                    if appState.isLoading {
                        HStack(spacing: 10) {
                            ProgressView()
                            Text("Téléchargement des notes…")
                                .font(theme.uiFont(size: 13))
                                .foregroundStyle(p.muted)
                        }
                        .frame(maxWidth: .infinity, minHeight: 120)
                    } else {
                        VStack(spacing: 8) {
                            Text(appState.errorMessage ?? "Notes indisponibles pour le moment.")
                                .font(theme.uiFont(size: 12))
                                .foregroundStyle(p.muted)
                                .multilineTextAlignment(.center)
                            Button {
                                Task { await appState.refreshNotes() }
                            } label: {
                                Text("Réessayer")
                                    .font(theme.uiFont(size: 12, weight: .semibold))
                                    .foregroundStyle(p.accent)
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 5)
                                    .background(Capsule().fill(p.accentSoft))
                            }
                            .buttonStyle(.plain)
                        }
                        .frame(maxWidth: .infinity, minHeight: 120)
                    }
                }
                .padding(14)
                .padding(.top, 12)
                .notEdCard(theme: theme)
                .padding(.top, 14)
            }

            FloatingWidgetIconBadge(
                systemImage: "chart.bar.fill",
                theme: theme
            )
            .padding(.leading, 12)
        }
    }

    private func summaryOverviewOverlay(
        summary: PeriodSummary,
        theme: NotEdThemeID,
        isDark: Bool
    ) -> some View {
        let p = theme.palette
        let subjectsWithAvg = summary.subjects
            .filter { $0.average != nil }
            .sorted { lhs, rhs in
                if lhs.coefficient != rhs.coefficient { return lhs.coefficient > rhs.coefficient }
                return lhs.name.localizedCaseInsensitiveCompare(rhs.name) == .orderedAscending
            }

        return ZStack {
            Rectangle()
                .fill(.ultraThinMaterial)
                .overlay(Color.black.opacity(isDark ? 0.30 : 0.16))
                .ignoresSafeArea()
                .contentShape(Rectangle())
                .onTapGesture {
                    withAnimation(.spring(response: 0.3, dampingFraction: 0.86)) {
                        isSummaryExpanded = false
                    }
                }

            VStack(spacing: 10) {
                // En haut : barre MOY-GEN complète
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
                    .contentShape(Rectangle())
                    .onTapGesture {
                        withAnimation(.spring(response: 0.3, dampingFraction: 0.86)) {
                            isSummaryExpanded = false
                        }
                    }
                }

                // Radar complet pleine échelle (sans centre ni légende, la barre MOY-GEN est déjà au-dessus)
                radarCardContent(
                    summary: summary,
                    theme: theme,
                    chartHeight: 205,
                    showLegend: false,
                    showCenterAverage: false
                )
                    .contentShape(Rectangle())
                    .onTapGesture {
                        withAnimation(.spring(response: 0.3, dampingFraction: 0.86)) {
                            isSummaryExpanded = false
                        }
                    }

                // Toutes les moyennes des matières en mode compact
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
                                    isSummaryExpanded = false
                                    appState.openSubjectInNotes(subjectCode: subject.code)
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
                    .frame(maxHeight: 370)
                }
            }
            .padding(14)
            .notEdCard(theme: theme)
            .shadow(color: .black.opacity(isDark ? 0.35 : 0.20), radius: 24, y: 10)
            .padding(.horizontal, 18)
            .padding(.vertical, 16)
            .transition(.scale(scale: 0.85).combined(with: .opacity))
        }
        .transition(.opacity)
        .zIndex(15)
    }

    // MARK: - Overlay flouté Devoirs

    private func homeworkOverlay(
        title: String,
        entries: [HomeworkEntry],
        theme: NotEdThemeID,
        isDark: Bool
    ) -> some View {
        let p = theme.palette
        let grouped = Dictionary(grouping: entries, by: \.date)
        let sortedDates = grouped.keys.sorted()

        return ZStack {
            Rectangle()
                .fill(.ultraThinMaterial)
                .overlay(Color.black.opacity(isDark ? 0.30 : 0.16))
                .ignoresSafeArea()
                .onTapGesture {
                    withAnimation(.spring(response: 0.28, dampingFraction: 0.86)) {
                        expandedBucket = nil
                    }
                }

            VStack(spacing: 0) {
                HStack {
                    Text(title)
                        .font(theme.uiFont(size: 16, weight: .bold))
                        .foregroundStyle(p.text)
                    Spacer()
                    Button {
                        withAnimation(.spring(response: 0.28, dampingFraction: 0.86)) {
                            expandedBucket = nil
                        }
                    } label: {
                        Image(systemName: "xmark.circle.fill")
                            .font(.system(size: 22))
                            .foregroundStyle(p.muted.opacity(0.8))
                    }
                    .buttonStyle(.plain)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)

                Divider().overlay(p.cardBorder)

                if sortedDates.isEmpty {
                    VStack(spacing: 8) {
                        Image(systemName: "checkmark.circle.fill")
                            .font(.system(size: 32))
                            .foregroundStyle(Self.doneGreen)
                        Text("Aucun devoir pour cette période.")
                            .font(theme.uiFont(size: 14))
                            .foregroundStyle(p.muted)
                    }
                    .padding(32)
                } else {
                    ScrollView {
                        VStack(alignment: .leading, spacing: 14) {
                            ForEach(sortedDates, id: \.self) { date in
                                VStack(alignment: .leading, spacing: 8) {
                                    if sortedDates.count > 1 {
                                        Text(formattedFullDay(date))
                                            .font(theme.uiFont(size: 14, weight: .bold))
                                            .foregroundStyle(p.muted)
                                            .padding(.horizontal, 2)
                                    }

                                    ForEach(grouped[date] ?? [], id: \.id) { entry in
                                        HomeworkEntryCard(
                                            entry: entry,
                                            mode: .homework,
                                            isDone: appState.isHomeworkDone(entry),
                                            theme: theme,
                                            subjectIcon: appState.subjectIcon(forCode: entry.subjectCode, name: entry.subjectName),
                                            subjectColor: appState.subjectColor(forCode: entry.subjectCode, name: entry.subjectName).color,
                                            isDark: isDark,
                                            onToggleDone: {
                                                hapticTick += 1
                                                withAnimation(.snappy(duration: 0.22)) {
                                                    appState.toggleHomeworkDone(entry)
                                                }
                                            },
                                            onTapDocument: { doc in
                                                let name = doc.libelle.trimmingCharacters(in: .whitespacesAndNewlines)
                                                selectedDocumentName = name.isEmpty ? "ce document" : "« \(name) »"
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        .padding(14)
                    }
                    .frame(maxHeight: 460)
                }
            }
            .background(
                RoundedRectangle(cornerRadius: p.cornerRadius + 4, style: .continuous)
                    .fill(p.cardFill)
            )
            .overlay(
                RoundedRectangle(cornerRadius: p.cornerRadius + 4, style: .continuous)
                    .stroke(p.cardBorder, lineWidth: 1)
            )
            .shadow(color: .black.opacity(isDark ? 0.35 : 0.20), radius: 24, y: 10)
            .padding(.horizontal, 16)
            .transition(.scale(scale: 0.85).combined(with: .opacity))
        }
        .transition(.opacity)
        .zIndex(10)
    }

    // MARK: - Groupement temporel des devoirs (7 jours à compter du prochain jour de cours !)

    private func collectHomeworkEntries() -> [HomeworkEntry] {
        guard let payload = appState.homeworkPayload else { return [] }
        return payload.days
            .sorted { $0.date < $1.date }
            .flatMap { day in day.entries.filter { $0.hasHomework } }
    }

    private func firstUpcomingDate(from all: [HomeworkEntry]) -> Date? {
        let cal = Calendar.current
        let today = cal.startOfDay(for: Date())
        let upcoming = all.compactMap { entry -> Date? in
            guard let d = Self.isoParser.date(from: entry.date) else { return nil }
            let day = cal.startOfDay(for: d)
            return day >= today ? day : nil
        }
        return upcoming.min()
    }

    private func filterNextDay(_ all: [HomeworkEntry]) -> [HomeworkEntry] {
        guard let first = firstUpcomingDate(from: all) else { return [] }
        let cal = Calendar.current
        return all.filter { entry in
            guard let d = Self.isoParser.date(from: entry.date) else { return false }
            return cal.isDate(d, inSameDayAs: first)
        }
    }

    /// 7 jours inclus à compter du prochain jour de cours (`firstDay ... firstDay + 6 jours`).
    private func filterSevenDaysFromFirstCourse(_ all: [HomeworkEntry]) -> [HomeworkEntry] {
        let cal = Calendar.current
        guard let first = firstUpcomingDate(from: all),
              let limit = cal.date(byAdding: .day, value: 6, to: first) else {
            return []
        }
        return all.filter { entry in
            guard let d = Self.isoParser.date(from: entry.date) else { return false }
            let day = cal.startOfDay(for: d)
            return day >= first && day <= limit
        }
    }

    private func nextDayLabel(from entries: [HomeworkEntry]) -> String {
        guard let iso = entries.first?.date,
              let date = Self.isoParser.date(from: iso) else {
            return "Prochain jour"
        }
        let cal = Calendar.current
        if cal.isDateInToday(date) { return "Aujourd’hui" }
        if cal.isDateInTomorrow(date) { return "Demain" }
        let formatted = Self.shortDayFormatter.string(from: date)
        return formatted.prefix(1).uppercased() + formatted.dropFirst()
    }

    private func overlayInfo(
        for bucket: AccueilHomeworkBucket,
        nextDayEntries: [HomeworkEntry],
        weekEntries: [HomeworkEntry],
        allHomework: [HomeworkEntry]
    ) -> (title: String, entries: [HomeworkEntry]) {
        switch bucket {
        case .nextDay:
            return (nextDayFullTitle(from: nextDayEntries), nextDayEntries)
        case .week:
            return ("Devoirs · 7 jours", weekEntries)
        case .total:
            return ("Tous les devoirs", allHomework)
        }
    }

    private func nextDayFullTitle(from entries: [HomeworkEntry]) -> String {
        guard let iso = entries.first?.date else { return "Prochain jour" }
        return formattedFullDay(iso)
    }

    private func formattedFullDay(_ isoDate: String) -> String {
        guard let date = Self.isoParser.date(from: isoDate) else { return isoDate }
        let cal = Calendar.current
        if cal.isDateInToday(date) { return "Aujourd’hui" }
        if cal.isDateInTomorrow(date) { return "Demain" }
        if cal.isDateInYesterday(date) { return "Hier" }
        let formatted = Self.fullDayFormatter.string(from: date)
        return formatted.prefix(1).uppercased() + formatted.dropFirst()
    }
}

private struct FloatingWidgetIconBadge: View {
    let systemImage: String
    let theme: NotEdThemeID

    var body: some View {
        let p = theme.palette
        let glyph = Image(systemName: systemImage)
            .font(.system(size: 19, weight: .semibold))
            .foregroundStyle(p.text)
            .frame(width: 42, height: 42)

        Group {
            if #available(iOS 26.0, *) {
                glyph.glassEffect(.regular, in: Circle())
            } else {
                glyph
                    .background(.ultraThinMaterial, in: Circle())
                    .overlay(Circle().stroke(p.cardBorder, lineWidth: 1))
            }
        }
        .shadow(color: .black.opacity(0.12), radius: 8, y: 3)
        .allowsHitTesting(false)
    }
}

private struct WidgetRefreshOverlay: ViewModifier {
    let isLoading: Bool
    let loadingLabel: String
    let errorMessage: String?
    let cornerRadius: CGFloat
    let theme: NotEdThemeID
    let onRetry: () -> Void

    func body(content: Content) -> some View {
        let p = theme.palette
        content
            .overlay {
                if isLoading {
                    ZStack {
                        RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                            .fill(.ultraThinMaterial)
                        VStack(spacing: 8) {
                            ProgressView()
                            Text(loadingLabel)
                                .font(theme.uiFont(size: 12.5, weight: .semibold))
                                .foregroundStyle(p.text)
                        }
                        .padding(12)
                    }
                    .transition(.opacity)
                } else if let errorMessage {
                    ZStack {
                        RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                            .fill(.ultraThinMaterial)
                        VStack(spacing: 8) {
                            Image(systemName: "wifi.slash")
                                .font(.system(size: 18, weight: .semibold))
                                .foregroundStyle(Color.orange)
                            Text(errorMessage)
                                .font(theme.uiFont(size: 12, weight: .medium))
                                .foregroundStyle(p.text)
                                .multilineTextAlignment(.center)
                                .lineLimit(2)
                            Button(action: onRetry) {
                                Text("Réessayer")
                                    .font(theme.uiFont(size: 12, weight: .semibold))
                                    .foregroundStyle(p.accent)
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 5)
                                    .background(Capsule().fill(p.accentSoft))
                            }
                            .buttonStyle(.plain)
                        }
                        .padding(14)
                    }
                    .transition(.opacity)
                }
            }
            .animation(.easeInOut(duration: 0.2), value: isLoading)
            .animation(.easeInOut(duration: 0.2), value: errorMessage)
    }
}

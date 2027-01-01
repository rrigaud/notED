import SwiftUI
import NotEdShared

private enum AccueilHomeworkBucket: Identifiable {
    case singleDay(date: String, entries: [HomeworkEntry])
    case future(entries: [HomeworkEntry])

    var id: String {
        switch self {
        case .singleDay(let date, _): return "day-\(date)"
        case .future: return "future"
        }
    }
}

/// Page d'accueil façon tableau de bord (UX v3) :
/// - En-tête : logo `notED` + pilule de synchro compacte centrée + menu élève
/// - 1. Devoirs restants (Variante E1, badges éval. conservés même si coché, sans libellé « Suite »)
/// - 2. Messages (3 derniers messages compacts, statut lu instantané)
/// - 3. Moyenne et notes (période courante) : MOY-GEN + liste adaptative sans coupure + « Voir plus… » et « Et si… »
struct AccueilView: View {
    @EnvironmentObject private var appState: AppState
    @EnvironmentObject private var storeKit: StoreKitManager
    @Environment(\.colorScheme) private var colorScheme

    @State private var expandedBucket: AccueilHomeworkBucket?
    @State private var isSimulatorPresented = false
    @State private var openedMessage: MailMessage?
    @State private var openedMessageDetail: MessageDetail?
    @State private var isLoadingMessageDetail = false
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

    private static let compactDayNumberFormatter: DateFormatter = {
        let df = DateFormatter()
        df.locale = Locale(identifier: "fr_FR")
        df.dateFormat = "EEE d"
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
        let upcomingDays = groupedUpcomingDays()

        NavigationStack {
            ZStack {
                VStack(spacing: 0) {
                    SharedHeaderView(
                        appState: appState,
                        showPeriodBar: false,
                        inlineSyncFeedback: appState.homeInlineSyncFeedback
                    )

                    GeometryReader { geo in
                        ScrollView {
                            Group {
                                if isWide {
                                    HStack(alignment: .top, spacing: 14) {
                                        VStack(spacing: 12) {
                                            homeworkWidgetCard(
                                                upcomingDays: upcomingDays,
                                                theme: theme,
                                                isDark: isDark
                                            )
                                            messagesWidgetCard(theme: theme, isDark: isDark)
                                        }
                                        .frame(maxWidth: .infinity)

                                        summaryWidgetCard(theme: theme, isDark: isDark, expandToFill: true)
                                            .frame(maxWidth: .infinity, minHeight: max(320, geo.size.height - 24))
                                    }
                                    .padding(.horizontal, 16)
                                    .padding(.top, 4)
                                    .padding(.bottom, 20)
                                } else {
                                    VStack(spacing: 10) {
                                        homeworkWidgetCard(
                                            upcomingDays: upcomingDays,
                                            theme: theme,
                                            isDark: isDark
                                        )

                                        messagesWidgetCard(theme: theme, isDark: isDark)

                                        summaryWidgetCard(theme: theme, isDark: isDark, expandToFill: true)
                                            .frame(maxHeight: .infinity)
                                    }
                                    .frame(minHeight: geo.size.height - 16)
                                    .padding(.horizontal, 16)
                                    .padding(.top, 4)
                                    .padding(.bottom, 12)
                                }
                            }
                        }
                        .refreshable {
                            async let notesRefresh: Void = appState.refreshNotes()
                            async let hwRefresh: Void = appState.refreshHomework()
                            async let msgRefresh: Void = appState.refreshMessages(folder: .inbox)
                            _ = await (notesRefresh, hwRefresh, msgRefresh)
                        }
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
                .background {
                    ThemeBackgroundView(theme: theme)
                }
            }
            .onGeometryChange(for: CGFloat.self) { proxy in
                proxy.size.width
            } action: { newWidth in
                if abs(newWidth - availableWidth) > 1 {
                    availableWidth = newWidth
                }
            }
            .sheet(item: $expandedBucket) { bucket in
                let info = overlayInfo(for: bucket)
                HomeworkDaySheetView(
                    title: info.title,
                    entries: info.entries,
                    appState: appState,
                    theme: theme,
                    isDark: isDark,
                    formattedFullDay: { formattedFullDay($0) },
                    onToggleDone: { entry in
                        hapticTick += 1
                        withAnimation(.snappy(duration: 0.22)) {
                            appState.toggleHomeworkDone(entry)
                        }
                    },
                    onClose: {
                        expandedBucket = nil
                    }
                )
                .preferredColorScheme(theme.preferredColorScheme)
                .modifier(OptionalThemeFontModifier(font: theme.uiBaseFont))
            }
            .sheet(isPresented: Binding(
                get: { openedMessage != nil },
                set: { if !$0 { openedMessage = nil } }
            )) {
                if let message = openedMessage {
                    MessageDetailSheetView(
                        message: message,
                        detail: openedMessageDetail,
                        isLoadingDetail: isLoadingMessageDetail,
                        appState: appState,
                        theme: theme,
                        isDark: isDark,
                        onClose: {
                            openedMessage = nil
                        }
                    )
                    .preferredColorScheme(theme.preferredColorScheme)
                    .modifier(OptionalThemeFontModifier(font: theme.uiBaseFont))
                }
            }
            .sheet(isPresented: $isSimulatorPresented) {
                SimulatorView()
                    .environmentObject(appState)
                    .environmentObject(storeKit)
                    .preferredColorScheme(appState.activeTheme.preferredColorScheme)
                    .modifier(OptionalThemeFontModifier(font: appState.activeTheme.uiBaseFont))
                    .presentationDragIndicator(.visible)
            }
            .sensoryFeedback(.impact(weight: .light), trigger: hapticTick)
            .toolbar(.hidden, for: .navigationBar)
            .task {
                if appState.homeworkPayload == nil && !appState.isLoadingHomework {
                    await appState.refreshHomework()
                }
                if appState.homeRecentMessages.isEmpty && !appState.isLoadingMessages {
                    await appState.refreshMessages(folder: .inbox)
                }
            }
        }
    }

    // MARK: - Widget Devoirs (Variante E1 : héros gauche + 4 jours + pointillés + Suite, zéro scroll)

    private func homeworkWidgetCard(
        upcomingDays: [(date: String, entries: [HomeworkEntry])],
        theme: NotEdThemeID,
        isDark: Bool
    ) -> some View {
        let p = theme.palette
        let heroDay = upcomingDays.first
        let nextDays = Array(upcomingDays.dropFirst().prefix(4))
        let futureEntries = upcomingDays.dropFirst(5).flatMap(\.entries)

        return VStack(alignment: .leading, spacing: 11) {
            // En-tête classique : icône + « Devoirs restants… » à gauche · « Cliquez sur les cercles » à droite
            HStack(alignment: .center, spacing: 6) {
                Image(systemName: "text.book.closed.fill")
                    .font(.system(size: 13.5, weight: .semibold))
                    .foregroundStyle(p.text)
                Text("Devoirs restants")
                    .font(theme.uiFont(size: 14, weight: .bold))
                    .foregroundStyle(p.text)
                Spacer(minLength: 6)
                Text("Cliquez sur les cercles")
                    .font(theme.uiFont(size: 11, weight: .medium))
                    .foregroundStyle(p.muted)
                    .lineLimit(1)
            }

            Divider().overlay(p.cardBorder.opacity(0.65))

            if let heroDay {
                HStack(alignment: .center, spacing: 4) {
                    heroHomeworkBox(
                        date: heroDay.date,
                        entries: heroDay.entries,
                        theme: theme,
                        isDark: isDark
                    )

                    if !nextDays.isEmpty || !futureEntries.isEmpty {
                        HStack(alignment: .top, spacing: 0) {
                            ForEach(Array(nextDays.enumerated()), id: \.element.date) { index, day in
                                let isFirst = index == 0
                                let isLast = index == nextDays.count - 1

                                timelineDayColumn(
                                    label: shortDayNumberLabel(day.date),
                                    entries: day.entries,
                                    isFirst: isFirst,
                                    leftDashed: false,
                                    rightDashed: isLast,
                                    hideRightLine: false,
                                    theme: theme,
                                    isDark: isDark
                                ) {
                                    withAnimation(.spring(response: 0.32, dampingFraction: 0.84)) {
                                        expandedBucket = .singleDay(date: day.date, entries: day.entries)
                                    }
                                }
                            }

                            futureInlineCircleColumn(
                                entries: futureEntries,
                                hasLeftLine: !nextDays.isEmpty,
                                theme: theme,
                                isDark: isDark
                            ) {
                                withAnimation(.spring(response: 0.32, dampingFraction: 0.84)) {
                                    expandedBucket = .future(entries: futureEntries)
                                }
                            }
                        }
                        .frame(maxWidth: .infinity)
                    }
                }
            } else {
                HStack(spacing: 8) {
                    Image(systemName: "checkmark.circle.fill")
                        .font(.system(size: 18))
                        .foregroundStyle(Self.doneGreen)
                    Text("Aucun devoir à venir pour le moment.")
                        .font(theme.uiFont(size: 13))
                        .foregroundStyle(p.muted)
                }
                .frame(maxWidth: .infinity, alignment: .center)
                .padding(.vertical, 16)
            }
        }
        .padding(13)
        .notEdCard(theme: theme)
        .modifier(WidgetRefreshOverlay(
            isLoading: appState.isLoadingHomework,
            loadingLabel: "Mise à jour des devoirs…",
            errorMessage: appState.homeworkError,
            cornerRadius: p.cornerRadius,
            theme: theme,
            onRetry: { Task { await appState.refreshHomework() } }
        ))
    }

    private func heroHomeworkBox(
        date: String,
        entries: [HomeworkEntry],
        theme: NotEdThemeID,
        isDark: Bool
    ) -> some View {
        let p = theme.palette
        let evalCount = pendingEvaluationCount(in: entries)
        let evalColor: Color = p.isHighlighter ? p.text : p.accent
        let boxTint = evalCount > 0 ? evalColor : Color(red: 0.118, green: 0.227, blue: 0.541)

        return Button {
            withAnimation(.spring(response: 0.32, dampingFraction: 0.84)) {
                expandedBucket = .singleDay(date: date, entries: entries)
            }
        } label: {
            VStack(spacing: 4) {
                Text(shortDayMonthLabel(date))
                    .font(theme.uiFont(size: 10.5, weight: .bold))
                    .foregroundStyle(evalCount > 0 ? evalColor : boxTint)
                    .lineLimit(1)
                    .minimumScaleFactor(0.85)

                homeworkProgressRing(
                    entries: entries,
                    size: 40,
                    lineWidth: 4.2,
                    fontSize: 15,
                    theme: theme
                )

                if evalCount > 0 {
                    Text("\(evalCount) éval.")
                        .font(theme.uiFont(size: 8.5, weight: .bold))
                        .foregroundStyle(p.isHighlighter ? Color.highlighterEvalInk : .white)
                        .padding(.horizontal, p.isHighlighter ? 5.5 : 5)
                        .padding(.vertical, 1.5)
                        .background {
                            if p.isHighlighter {
                                HighlighterStroke()
                                    .fill(Color.highlighterEvalYellow.opacity(0.95))
                                    .rotationEffect(.degrees(-1.2))
                            } else {
                                Capsule().fill(p.accent)
                            }
                        }
                        .lineLimit(1)
                } else {
                    Text("Prochain cours")
                        .font(theme.uiFont(size: 8.5, weight: .medium))
                        .foregroundStyle(p.muted)
                        .lineLimit(1)
                }
            }
            .padding(.horizontal, 6)
            .padding(.vertical, 7)
            .frame(width: 72)
            .background(
                RoundedRectangle(cornerRadius: 12, style: .continuous)
                    .fill(boxTint.opacity(isDark ? 0.16 : 0.06))
            )
            .overlay(
                RoundedRectangle(cornerRadius: 12, style: .continuous)
                    .stroke(boxTint.opacity(isDark ? 0.40 : 0.20), lineWidth: 1)
            )
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    private func timelineDayColumn(
        label: String,
        entries: [HomeworkEntry],
        isFirst: Bool,
        leftDashed: Bool,
        rightDashed: Bool,
        hideRightLine: Bool,
        theme: NotEdThemeID,
        isDark: Bool,
        action: @escaping () -> Void
    ) -> some View {
        let p = theme.palette
        let total = entries.count
        let done = entries.filter { appState.isHomeworkDone($0) }.count
        let remaining = max(0, total - done)
        let allDone = remaining == 0
        let evalCount = pendingEvaluationCount(in: entries)
        let evalColor: Color = p.isHighlighter ? p.text : p.accent
        let blue = Color(red: 0.118, green: 0.227, blue: 0.541)
        let dotColor: Color = evalCount > 0 ? evalColor : (allDone ? Self.doneGreen : (p.isHighlighter ? p.text : blue))
        let dotSize: CGFloat = evalCount > 0 ? 11 : 8
        let trackColor = p.muted.opacity(isDark ? 0.45 : 0.35)
        let stemColor: Color = evalCount > 0 ? evalColor.opacity(0.6) : (allDone ? Self.doneGreen.opacity(0.5) : trackColor)

        return Button(action: action) {
            VStack(spacing: 0) {
                // Zone haute fixe : pastille « 1 éval. » éventuelle + date
                VStack(spacing: 2) {
                    Spacer(minLength: 0)
                    if evalCount > 0 {
                        Text("\(evalCount) éval.")
                            .font(theme.uiFont(size: 8.5, weight: .bold))
                            .foregroundStyle(p.isHighlighter ? Color.highlighterEvalInk : .white)
                            .padding(.horizontal, p.isHighlighter ? 5.5 : 4.5)
                            .padding(.vertical, 1)
                            .background {
                                if p.isHighlighter {
                                    HighlighterStroke()
                                        .fill(Color.highlighterEvalYellow.opacity(0.95))
                                        .rotationEffect(.degrees(-1.2))
                                } else {
                                    Capsule().fill(p.accent)
                                }
                            }
                            .lineLimit(1)
                    }
                    Text(label)
                        .font(theme.uiFont(size: 9.5, weight: .bold))
                        .foregroundStyle(p.text)
                        .lineLimit(1)
                        .minimumScaleFactor(0.78)
                }
                .frame(height: 34)
                .padding(.bottom, 5)

                // Ligne horizontale (centre à Y = 45.5 pt) + nœud central
                ZStack {
                    HStack(spacing: 0) {
                        timelineSegment(
                            color: trackColor,
                            dashed: leftDashed,
                            hidden: false
                        )
                        .padding(.leading, isFirst ? -4 : 0)

                        timelineSegment(
                            color: trackColor,
                            dashed: rightDashed,
                            hidden: hideRightLine
                        )
                    }

                    Circle()
                        .fill(dotColor)
                        .frame(width: dotSize, height: dotSize)
                        .overlay(Circle().stroke(p.cardFill, lineWidth: 1.5))
                        .background(
                            Circle()
                                .fill(evalCount > 0 ? evalColor.opacity(p.isHighlighter ? 0.15 : 0.22) : .clear)
                                .frame(width: dotSize + 5, height: dotSize + 5)
                        )
                }
                .frame(height: 13)

                // Tige verticale
                Rectangle()
                    .fill(stemColor)
                    .frame(width: evalCount > 0 ? 2 : 1.5, height: 9)

                // Cercle progressbar
                homeworkProgressRing(
                    entries: entries,
                    size: 32,
                    lineWidth: 3.5,
                    fontSize: 12.5,
                    theme: theme
                )
            }
            .frame(maxWidth: .infinity)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    /// Cercle de la suite posé directement dans le prolongement des pointillés (sans libellé « Suite »),
    /// avec le badge d'évaluation au-dessus comme les autres jours, centré sur Y = 45.5 pt.
    private func futureInlineCircleColumn(
        entries: [HomeworkEntry],
        hasLeftLine: Bool,
        theme: NotEdThemeID,
        isDark: Bool,
        action: @escaping () -> Void
    ) -> some View {
        let p = theme.palette
        let evalCount = pendingEvaluationCount(in: entries)
        let trackColor = p.muted.opacity(isDark ? 0.45 : 0.35)
        let isEmpty = entries.isEmpty

        return Button(action: action) {
            VStack(spacing: 0) {
                VStack(spacing: 0) {
                    Spacer(minLength: 0)
                    if evalCount > 0 {
                        Text("\(evalCount) éval.")
                            .font(theme.uiFont(size: 8.5, weight: .bold))
                            .foregroundStyle(p.isHighlighter ? Color.highlighterEvalInk : p.accent)
                            .padding(.horizontal, p.isHighlighter ? 5.5 : 4.5)
                            .padding(.vertical, 1)
                            .background {
                                if p.isHighlighter {
                                    HighlighterStroke()
                                        .fill(Color.highlighterEvalYellow.opacity(0.95))
                                        .rotationEffect(.degrees(-1.2))
                                } else {
                                    Capsule().fill(p.accent.opacity(isDark ? 0.24 : 0.12))
                                }
                            }
                            .overlay {
                                if !p.isHighlighter {
                                    Capsule().stroke(p.accent.opacity(0.45), lineWidth: 0.8)
                                }
                            }
                            .lineLimit(1)
                            .padding(.leading, hasLeftLine ? 6 : 4)
                            .padding(.bottom, 3)
                    }
                }
                .frame(height: 29.5)

                HStack(spacing: 0) {
                    timelineSegment(
                        color: trackColor,
                        dashed: true,
                        hidden: false
                    )
                    .frame(width: hasLeftLine ? 6 : 4, height: 2)

                    if isEmpty {
                        ZStack {
                            Circle()
                                .stroke(trackColor, style: StrokeStyle(lineWidth: 2, dash: [3.5, 3]))
                            Image(systemName: "checkmark")
                                .font(.system(size: 11, weight: .bold))
                                .foregroundStyle(p.muted.opacity(0.65))
                        }
                        .frame(width: 32, height: 32)
                    } else {
                        homeworkProgressRing(
                            entries: entries,
                            size: 32,
                            lineWidth: 3.5,
                            fontSize: 12.5,
                            theme: theme
                        )
                    }
                }
            }
            .fixedSize(horizontal: true, vertical: false)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    private func timelineSegment(color: Color, dashed: Bool, hidden: Bool) -> some View {
        Rectangle()
            .fill(.clear)
            .frame(maxWidth: .infinity, maxHeight: 2)
            .overlay {
                if !hidden {
                    GeometryReader { geo in
                        Path { path in
                            path.move(to: CGPoint(x: 0, y: geo.size.height / 2))
                            path.addLine(to: CGPoint(x: geo.size.width, y: geo.size.height / 2))
                        }
                        .stroke(
                            color,
                            style: dashed
                                ? StrokeStyle(lineWidth: 2, dash: [3.5, 3])
                                : StrokeStyle(lineWidth: 2)
                        )
                    }
                }
            }
    }

    private func homeworkProgressRing(
        entries: [HomeworkEntry],
        size: CGFloat,
        lineWidth: CGFloat,
        fontSize: CGFloat,
        theme: NotEdThemeID
    ) -> some View {
        let p = theme.palette
        let total = entries.count
        let done = entries.filter { appState.isHomeworkDone($0) }.count
        let remaining = max(0, total - done)
        let progress: Double = total == 0 ? 1.0 : Double(done) / Double(total)
        let evalCount = pendingEvaluationCount(in: entries)
        let evalColor: Color = p.isHighlighter ? p.text : p.accent
        let ringColor: Color = Self.doneGreen

        return ZStack {
            Circle()
                .stroke(p.barTrack, lineWidth: lineWidth)

            Circle()
                .trim(from: 0, to: CGFloat(progress))
                .stroke(
                    ringColor,
                    style: StrokeStyle(lineWidth: lineWidth, lineCap: .round)
                )
                .rotationEffect(.degrees(-90))
                .animation(.snappy(duration: 0.3), value: progress)

            if remaining == 0 {
                Image(systemName: "checkmark")
                    .font(.system(size: fontSize, weight: .bold))
                    .foregroundStyle(Self.doneGreen)
            } else {
                Text("\(remaining)")
                    .font(theme.numberFont(size: fontSize, weight: .bold))
                    .foregroundStyle(evalCount > 0 ? evalColor : p.text)
            }
        }
        .frame(width: size, height: size)
    }

    private func pendingEvaluationCount(in entries: [HomeworkEntry]) -> Int {
        // Conserve le badge d'évaluation même si les révisions sont cochées « Fait ».
        entries.filter { entry in
            entry.isEvaluation || !EvaluationKeywordDetector.shared.findMatches(text: entry.homeworkText).isEmpty
        }.count
    }

    // MARK: - Widget Notes (MOY-GEN + liste adaptative sans coupure + « Voir plus… » et « ± Et si… »)

    @ViewBuilder
    private func summaryWidgetCard(theme: NotEdThemeID, isDark: Bool, expandToFill: Bool = false) -> some View {
        let p = theme.palette
        let periodShort = appState.homePeriodSummary?.shortLabel ?? ""
        let headerTitle = periodShort.isEmpty ? "Moyenne et notes" : "Moyenne et notes (\(periodShort))"

        if let summary = appState.homePeriodSummary {
            let allRecentGrades = appState.homeRecentGrades.filter {
                appState.showNonSignificant || !$0.isHiddenNonCounted
            }

            VStack(alignment: .leading, spacing: 8) {
                HStack(alignment: .center, spacing: 6) {
                    Image(systemName: "chart.bar.fill")
                        .font(.system(size: 13.5, weight: .semibold))
                        .foregroundStyle(p.text)
                    Text(headerTitle)
                        .font(theme.uiFont(size: 14, weight: .bold))
                        .foregroundStyle(p.text)
                        .lineLimit(1)
                    Spacer(minLength: 6)
                    Text("Cliquez sur les barres")
                        .font(theme.uiFont(size: 11, weight: .medium))
                        .foregroundStyle(p.muted)
                        .lineLimit(1)
                }

                Divider().overlay(p.cardBorder.opacity(0.65))

                // Ligne 1 : MOY-GEN pleine largeur (ouvre la vue d'ensemble Notes sur la période courante)
                Button {
                    appState.openNotesOverviewCurrentPeriod()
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
                            .frame(maxWidth: .infinity, minHeight: 44)
                    }
                }
                .buttonStyle(.plain)
                .contentShape(Rectangle())
                .accessibilityLabel("Voir la page Notes")

                // Séparateur pleine largeur « Dernières notes »
                HStack(spacing: 8) {
                    Text("Dernières notes")
                        .font(theme.uiFont(size: 11.5, weight: .bold))
                        .foregroundStyle(p.muted)
                        .fixedSize()
                    Rectangle()
                        .fill(p.cardBorder)
                        .frame(height: 1)
                }

                // Liste adaptative : affiche exactement le nombre de barres entières qui rentrent dans l'espace libre
                Group {
                    if expandToFill {
                        GeometryReader { listGeo in
                            let rowH: CGFloat = 34
                            let gapH: CGFloat = 4
                            let fitCount = max(0, Int((listGeo.size.height + gapH) / (rowH + gapH)))
                            let visibleGrades = Array(allRecentGrades.prefix(fitCount))
                            recentGradesStack(visibleGrades, rowH: rowH, gapH: gapH, theme: theme, isDark: isDark)
                        }
                        .frame(maxWidth: .infinity, minHeight: 110, maxHeight: .infinity)
                    } else {
                        recentGradesStack(Array(allRecentGrades.prefix(3)), rowH: 34, gapH: 4, theme: theme, isDark: isDark)
                    }
                }

                // Boutons « Voir plus… » et « ± Et si… » en bas à droite
                HStack(spacing: 8) {
                    Spacer()
                    Button {
                        appState.openAllNotesAnnual()
                    } label: {
                        HStack(spacing: 4) {
                            Image(systemName: "arrow.up.left.and.arrow.down.right")
                                .font(.system(size: 11, weight: .semibold))
                            Text("Voir plus…")
                                .font(theme.uiFont(size: 11.5, weight: .semibold))
                                .lineLimit(1)
                        }
                    }
                    .tint(.primary)
                    .modifier(AccueilGlassButtonModifier())

                    Button {
                        isSimulatorPresented = true
                    } label: {
                        HStack(spacing: 4) {
                            Image(systemName: "plus.forwardslash.minus")
                                .font(.system(size: 11, weight: .semibold))
                            Text("Et si…")
                                .font(theme.uiFont(size: 11.5, weight: .semibold))
                                .lineLimit(1)
                        }
                    }
                    .tint(.primary)
                    .modifier(AccueilGlassButtonModifier())
                }
            }
            .padding(12)
            .notEdCard(theme: theme)
            .modifier(WidgetRefreshOverlay(
                isLoading: appState.isLoading,
                loadingLabel: "Mise à jour des notes…",
                errorMessage: appState.errorMessage,
                cornerRadius: p.cornerRadius,
                theme: theme,
                onRetry: { Task { await appState.refreshNotes() } }
            ))
        } else {
            VStack(alignment: .leading, spacing: 9) {
                HStack(alignment: .center, spacing: 6) {
                    Image(systemName: "chart.bar.fill")
                        .font(.system(size: 13.5, weight: .semibold))
                        .foregroundStyle(p.text)
                    Text(headerTitle)
                        .font(theme.uiFont(size: 14, weight: .bold))
                        .foregroundStyle(p.text)
                    Spacer(minLength: 6)
                    Text("Cliquez sur les barres")
                        .font(theme.uiFont(size: 11, weight: .medium))
                        .foregroundStyle(p.muted)
                        .lineLimit(1)
                }
                Divider().overlay(p.cardBorder.opacity(0.65))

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
            .padding(12)
            .notEdCard(theme: theme)
        }
    }

    private func recentGradesStack(
        _ grades: [ComputedGrade],
        rowH: CGFloat,
        gapH: CGFloat,
        theme: NotEdThemeID,
        isDark: Bool
    ) -> some View {
        let p = theme.palette
        return VStack(spacing: gapH) {
            ForEach(grades, id: \.id) { grade in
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
                    withAnimation(.spring(response: 0.28, dampingFraction: 0.86)) {
                        appState.zoomedGrade = grade
                    }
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
                                pillMode: .iconAndText,
                                theme: theme,
                                isSelected: false,
                                isDark: isDark,
                                compact: true
                            )
                        }
                    }
                    .frame(height: rowH)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
            }
        }
    }

    // MARK: - Widget Messages (3 derniers messages reçus en compact)

    private func messagesWidgetCard(theme: NotEdThemeID, isDark: Bool) -> some View {
        let p = theme.palette
        let effectivePro = appState.effectiveIsProUnlocked(storeKit: storeKit)
        let recent = Array(appState.homeRecentMessages.prefix(3))

        return VStack(alignment: .leading, spacing: 11) {
            HStack(alignment: .center, spacing: 6) {
                Image(systemName: "envelope.fill")
                    .font(.system(size: 13.5, weight: .semibold))
                    .foregroundStyle(p.text)
                Text("Messages")
                    .font(theme.uiFont(size: 14, weight: .bold))
                    .foregroundStyle(p.text)
                Spacer(minLength: 6)
                if effectivePro {
                    Text("Cliquez sur les messages")
                        .font(theme.uiFont(size: 11, weight: .medium))
                        .foregroundStyle(p.muted)
                        .lineLimit(1)
                } else {
                    Text("Pack PRO")
                        .font(theme.uiFont(size: 10.5, weight: .bold))
                        .foregroundStyle(p.accent)
                        .padding(.horizontal, 7)
                        .padding(.vertical, 2)
                        .background(Capsule().fill(p.accentSoft))
                }
            }

            Divider().overlay(p.cardBorder.opacity(0.65))

            if !effectivePro {
                Button {
                    appState.openPackProSettings()
                } label: {
                    HStack(spacing: 10) {
                        Image(systemName: "lock.fill")
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundStyle(p.accent)
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Bonus de bienvenue de 30 jours terminé")
                                .font(theme.uiFont(size: 12.5, weight: .semibold))
                                .foregroundStyle(p.text)
                            Text("Débloque les Messages, l'EDT et les thèmes créatifs · \(storeKit.displayPrice)")
                                .font(theme.uiFont(size: 11))
                                .foregroundStyle(p.muted)
                                .lineLimit(2)
                        }
                        Spacer()
                        Image(systemName: "chevron.right")
                            .font(.system(size: 12, weight: .bold))
                            .foregroundStyle(p.accent)
                    }
                    .padding(.vertical, 4)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
            } else if recent.isEmpty {
                if appState.isLoadingMessages {
                    HStack(spacing: 10) {
                        ProgressView()
                        Text("Téléchargement des messages…")
                            .font(theme.uiFont(size: 13))
                            .foregroundStyle(p.muted)
                    }
                    .frame(maxWidth: .infinity, minHeight: 54)
                } else {
                    Text(appState.messagesError ?? "Aucun message reçu pour le moment.")
                        .font(theme.uiFont(size: 13))
                        .foregroundStyle(p.muted)
                        .frame(maxWidth: .infinity, alignment: .center)
                        .padding(.vertical, 12)
                }
            } else {
                VStack(spacing: 9) {
                    ForEach(recent, id: \.id) { message in
                        let isUnread = !appState.isMessageRead(message)
                        let resolved = appState.resolveSubject(forSenderName: message.senderName)
                        let dateShort = NumberFormatters.shortDate(String(message.date.prefix(10)))

                        Button {
                            openMessage(message)
                        } label: {
                            HStack(alignment: .center, spacing: 8) {
                                Text(dateShort)
                                    .font(theme.uiFont(size: 11.5, weight: isUnread ? .bold : .regular))
                                    .foregroundStyle(isUnread ? p.text : p.muted)
                                    .frame(width: 44, alignment: .leading)
                                    .lineLimit(1)

                                if let resolved {
                                    let icon = appState.subjectIcon(forCode: resolved.code, name: resolved.name)
                                    let color = appState.subjectColor(forCode: resolved.code, name: resolved.name).color
                                    let shortLabel = resolved.code.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                                        ? resolved.name
                                        : resolved.code
                                    SubjectPillBadge(
                                        label: shortLabel,
                                        icon: icon,
                                        color: color,
                                        pillMode: .iconAndText,
                                        theme: theme,
                                        isSelected: false,
                                        isDark: isDark,
                                        compact: true
                                    )
                                } else {
                                    OtherSenderBadge(
                                        label: MessagesView.shortOtherSenderLabel(for: message),
                                        color: p.muted,
                                        pillMode: .iconAndText,
                                        theme: theme,
                                        isSelected: false,
                                        isDark: isDark,
                                        compact: true
                                    )
                                }

                                Text(message.subject)
                                    .font(theme.uiFont(size: 13, weight: isUnread ? .bold : .regular))
                                    .foregroundStyle(p.text)
                                    .lineLimit(1)
                                    .truncationMode(.tail)
                                    .frame(maxWidth: .infinity, alignment: .leading)
                            }
                            .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
        }
        .padding(13)
        .notEdCard(theme: theme)
        .modifier(WidgetRefreshOverlay(
            isLoading: appState.isLoadingMessages && !recent.isEmpty,
            loadingLabel: "Mise à jour des messages…",
            errorMessage: appState.messagesError,
            cornerRadius: p.cornerRadius,
            theme: theme,
            onRetry: { Task { await appState.refreshMessages(folder: .inbox) } }
        ))
    }

    private func openMessage(_ message: MailMessage) {
        appState.markMessageReadLocally(message)
        openedMessageDetail = appState.messageDetailsCache[message.id]
        isLoadingMessageDetail = openedMessageDetail == nil && message.contentText.isEmpty
        openedMessage = message
        Task {
            let detail = await appState.loadMessageDetail(for: message)
            await MainActor.run {
                if openedMessage?.id == message.id {
                    openedMessageDetail = detail
                    isLoadingMessageDetail = false
                }
            }
        }
    }

    // MARK: - Groupement temporel par journée (prochain cours + 4 dates suivantes + Suite)

    private func groupedUpcomingDays() -> [(date: String, entries: [HomeworkEntry])] {
        guard let payload = appState.homeworkPayload else { return [] }
        let cal = Calendar.current
        let today = cal.startOfDay(for: Date())
        let entries = payload.days
            .flatMap { day in day.entries.filter { $0.hasHomework } }
            .filter { entry in
                guard let d = Self.isoParser.date(from: entry.date) else { return false }
                return cal.startOfDay(for: d) >= today
            }
        let grouped = Dictionary(grouping: entries, by: \.date)
        return grouped.keys.sorted().map { date in
            (date: date, entries: grouped[date] ?? [])
        }
    }

    private func shortDayMonthLabel(_ isoDate: String) -> String {
        guard let date = Self.isoParser.date(from: isoDate) else { return isoDate }
        let formatted = Self.shortDayFormatter.string(from: date)
        return formatted.prefix(1).uppercased() + formatted.dropFirst()
    }

    private func shortDayNumberLabel(_ isoDate: String) -> String {
        guard let date = Self.isoParser.date(from: isoDate) else { return isoDate }
        let formatted = Self.compactDayNumberFormatter.string(from: date)
        return formatted.prefix(1).uppercased() + formatted.dropFirst()
    }

    private func overlayInfo(for bucket: AccueilHomeworkBucket) -> (title: String, entries: [HomeworkEntry]) {
        switch bucket {
        case .singleDay(let date, let entries):
            return (formattedFullDay(date), entries)
        case .future(let entries):
            return ("Devoirs à venir (suite)", entries)
        }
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

struct SummaryOverviewOverlayView: View {
    let summary: PeriodSummary
    @ObservedObject var appState: AppState
    let theme: NotEdThemeID
    let isDark: Bool
    let onClose: () -> Void
    let onSelectSubject: (String) -> Void

    var body: some View {
        let p = theme.palette
        let subjectsWithAvg = summary.subjects
            .filter { $0.average != nil }
            .sorted { lhs, rhs in
                if lhs.coefficient != rhs.coefficient { return lhs.coefficient > rhs.coefficient }
                return lhs.name.localizedCaseInsensitiveCompare(rhs.name) == .orderedAscending
            }

        ZStack {
            Rectangle()
                .fill(.ultraThinMaterial)
                .overlay(Color.black.opacity(isDark ? 0.30 : 0.16))
                .ignoresSafeArea()
                .contentShape(Rectangle())
                .onTapGesture(perform: onClose)

            VStack(spacing: 10) {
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
                    .contentShape(Rectangle())
                    .onTapGesture(perform: onClose)
                }

                radarCardContent(
                    summary: summary,
                    theme: theme,
                    chartHeight: 205,
                    showLegend: false,
                    showCenterAverage: false
                )
                .contentShape(Rectangle())
                .onTapGesture(perform: onClose)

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
                                    onSelectSubject(subject.code)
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
                                            pillMode: .iconAndText,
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
}

private struct AccueilGlassButtonModifier: ViewModifier {
    func body(content: Content) -> some View {
        if #available(iOS 26.0, *) {
            content.buttonStyle(.glass)
        } else {
            content
                .buttonStyle(.bordered)
                .buttonBorderShape(.capsule)
        }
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

                            ReportProblemButton(context: "accueil_widget_error", errorMessage: errorMessage)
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

/// Bottom sheet native iOS pour le détail d'un jour de devoirs (hauteur ajustée au contenu + palier `.large`).
private struct HomeworkDaySheetView: View {
    private static let doneGreen = Color(red: 0.086, green: 0.639, blue: 0.290)

    let title: String
    let entries: [HomeworkEntry]
    @ObservedObject var appState: AppState
    let theme: NotEdThemeID
    let isDark: Bool
    let formattedFullDay: (String) -> String
    let onToggleDone: (HomeworkEntry) -> Void
    let onClose: () -> Void

    @State private var measuredHeaderHeight: CGFloat = 56
    @State private var measuredContentHeight: CGFloat = 0
    @State private var selectedDocumentName: String?

    private var fittedDetentHeight: CGFloat {
        let fallbackBody: CGFloat = entries.isEmpty ? 150 : CGFloat(min(entries.count, 3)) * 136 + 28
        let bodyHeight = measuredContentHeight > 0 ? measuredContentHeight : fallbackBody
        let total = measuredHeaderHeight + 1 + bodyHeight
        return min(540, max(220, total))
    }

    var body: some View {
        let p = theme.palette
        let grouped = Dictionary(grouping: entries, by: \.date)
        let sortedDates = grouped.keys.sorted()

        VStack(spacing: 0) {
            HStack {
                Text(title)
                    .font(theme.uiFont(size: 16.5, weight: .bold))
                    .foregroundStyle(p.text)
                Spacer()
                Button(action: onClose) {
                    Image(systemName: "xmark.circle.fill")
                        .font(.system(size: 22))
                        .foregroundStyle(p.muted.opacity(0.8))
                }
                .buttonStyle(.plain)
            }
            .padding(.horizontal, 16)
            .padding(.top, 18)
            .padding(.bottom, 12)
            .onGeometryChange(for: CGFloat.self) { proxy in
                proxy.size.height
            } action: { newHeight in
                if abs(newHeight - measuredHeaderHeight) > 2 {
                    measuredHeaderHeight = newHeight
                }
            }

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
                .frame(maxWidth: .infinity)
                .padding(.vertical, 36)
                .onGeometryChange(for: CGFloat.self) { proxy in
                    proxy.size.height
                } action: { newHeight in
                    if abs(newHeight - measuredContentHeight) > 4 {
                        measuredContentHeight = newHeight
                    }
                }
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
                                            onToggleDone(entry)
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
                    .onGeometryChange(for: CGFloat.self) { proxy in
                        proxy.size.height
                    } action: { newHeight in
                        if abs(newHeight - measuredContentHeight) > 6 {
                            measuredContentHeight = newHeight
                        }
                    }
                }
            }
        }
        .background(p.cardFill)
        .presentationDetents([.height(fittedDetentHeight), .large])
        .presentationDragIndicator(.visible)
        .presentationCornerRadius(24)
        .presentationBackground(p.cardFill)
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
    }
}

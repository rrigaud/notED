import SwiftUI
import NotEdShared

enum DevoirsMode: String, CaseIterable, Identifiable {
    case content = "Contenu"
    case homework = "Devoirs"
    var id: String { rawValue }
}

/// Page Cahier de textes (« Contenu » des séances et « Devoirs » à faire).
struct DevoirsView: View {
    @EnvironmentObject private var appState: AppState
    @EnvironmentObject private var storeKit: StoreKitManager
    @Environment(\.colorScheme) private var colorScheme

    @State private var mode: DevoirsMode = .homework
    /// `nil` = `TOUS` (aucun filtre matière).
    @State private var selectedSubjectCode: String?
    @State private var availableWidth: CGFloat = 390
    @State private var selectedDocumentName: String?
    @State private var previewFile: PreviewableFile?
    @State private var isDownloadingDocument = false
    @State private var previewedHomework: HomeworkEntry?
    @State private var hapticTick = 0

    private static let todayIsoFormatter: DateFormatter = {
        let df = DateFormatter()
        df.locale = Locale(identifier: "en_US_POSIX")
        df.dateFormat = "yyyy-MM-dd"
        return df
    }()

    private var isWide: Bool {
        availableWidth >= 600
    }

    private static let timeFormatter: DateFormatter = {
        let df = DateFormatter()
        df.locale = Locale(identifier: "fr_FR")
        df.dateFormat = "HH:mm"
        return df
    }()

    var body: some View {
        let theme = appState.activeTheme
        let p = theme.palette
        let isDark = (theme.preferredColorScheme ?? colorScheme) == .dark
        let effectivePro = appState.effectiveIsProUnlocked(storeKit: storeKit)

        let modePicker = AnyView(
            Picker("Mode", selection: $mode) {
                ForEach(DevoirsMode.allCases) { item in
                    Text(item.rawValue).tag(item)
                }
            }
            .pickerStyle(.segmented)
            .labelsHidden()
        )

        NavigationStack {
            ZStack {
                VStack(spacing: 0) {
                SharedHeaderView(
                    appState: appState,
                    showPeriodBar: false,
                    customSegmentPicker: effectivePro ? modePicker : nil
                )

                if !effectivePro {
                    ProLockedFeatureView(
                        icon: "text.book.closed.fill",
                        title: "Devoirs",
                        description: "Retrouve tous tes devoirs, les contenus de séance, le suivi fait/non fait et les badges « New » avec le Pack PRO.",
                        theme: theme,
                        priceLabel: storeKit.displayPrice,
                        isPurchasing: storeKit.isPurchasing,
                        onUnlock: { appState.openPackProSettings() },
                        onRestore: { Task { await storeKit.restorePurchases() } }
                    )
                } else {
                if let payload = appState.homeworkPayload {
                    let filterSubjects = availableSubjects(from: payload, mode: mode)
                    if !filterSubjects.isEmpty {
                        subjectFilterBar(subjects: filterSubjects, theme: theme, isDark: isDark)
                    }
                }

                ZStack(alignment: .top) {
                    if let payload = appState.homeworkPayload {
                        // Deux sous-pages indépendantes gardées en mémoire pour préserver leur position de scroll séparément.
                        ZStack {
                            modeScrollPage(for: .homework, payload: payload, theme: theme, isDark: isDark)
                                .opacity(mode == .homework ? 1 : 0)
                                .allowsHitTesting(mode == .homework)
                                .accessibilityHidden(mode != .homework)
                                .zIndex(mode == .homework ? 1 : 0)

                            modeScrollPage(for: .content, payload: payload, theme: theme, isDark: isDark)
                                .opacity(mode == .content ? 1 : 0)
                                .allowsHitTesting(mode == .content)
                                .accessibilityHidden(mode != .content)
                                .zIndex(mode == .content ? 1 : 0)
                        }
                        .id(appState.selectedStudent?.id)
                        .sensoryFeedback(.impact(weight: .light), trigger: hapticTick)
                    } else if appState.isLoadingHomework {
                        VStack {
                            Spacer()
                            ProgressView("Chargement du cahier de textes…")
                                .font(theme.uiFont(size: 14))
                            Spacer()
                        }
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                    } else {
                        ScrollView {
                            VStack(spacing: 12) {
                                Spacer(minLength: 90)
                                Image(systemName: "text.book.closed")
                                    .font(.system(size: 36, weight: .light))
                                    .foregroundStyle(p.muted.opacity(0.7))
                                Text(appState.homeworkError ?? "Tire vers le bas pour charger le cahier de textes.")
                                    .font(theme.uiFont(size: 14))
                                    .foregroundStyle(p.muted)
                                    .multilineTextAlignment(.center)
                                Button {
                                    Task { await appState.refreshHomework() }
                                } label: {
                                    Text("Charger")
                                        .font(theme.uiFont(size: 13, weight: .semibold))
                                        .foregroundStyle(p.onAccent)
                                        .padding(.horizontal, 18)
                                        .padding(.vertical, 8)
                                        .background(Capsule().fill(p.accent))
                                }
                                .buttonStyle(.plain)

                                if let err = appState.homeworkError {
                                    ReportProblemButton(context: "homework_error", errorMessage: err)
                                }
                            }
                            .frame(maxWidth: .infinity)
                            .padding(.horizontal, 24)
                        }
                        .refreshable {
                            await appState.refreshHomework()
                        }
                    }

                    HomeworkSyncToastView(appState: appState, theme: theme)
                        .padding(.top, 8)
                        .zIndex(30)

                    if isDownloadingDocument {
                        HStack(spacing: 8) {
                            ProgressView().controlSize(.mini)
                            Text("Téléchargement…")
                                .font(theme.uiFont(size: 12, weight: .semibold))
                                .foregroundStyle(p.text)
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 8)
                        .modifier(NativeSyncPillSurface(borderColor: p.cardBorder))
                        .shadow(color: .black.opacity(0.14), radius: 10, y: 4)
                        .allowsHitTesting(false)
                        .padding(.top, 8)
                        .zIndex(35)
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
                }
                .background {
                    ThemeBackgroundView(theme: theme)
                }

                // Fenêtre floutée affichant un devoir lié depuis l'onglet Contenu (avec bouton Fait / Non fait)
                if let hw = previewedHomework {
                    linkedHomeworkOverlay(homework: hw, theme: theme, isDark: isDark)
                }
            }
            .onGeometryChange(for: CGFloat.self) { proxy in
                proxy.size.width
            } action: { newWidth in
                if abs(newWidth - availableWidth) > 1 {
                    availableWidth = newWidth
                }
            }
            .onChange(of: mode) { _, newMode in
                if let code = selectedSubjectCode,
                   let payload = appState.homeworkPayload,
                   !availableSubjects(from: payload, mode: newMode).contains(where: { $0.code == code }) {
                    selectedSubjectCode = nil
                }
                if newMode == .content && !appState.isDemoMode && !appState.hasAutoLoadedPastContent {
                    Task { await appState.loadMoreContent(targetDays: 7) }
                }
            }
            .onChange(of: appState.selectedStudent?.id) { _, _ in
                selectedSubjectCode = nil
                previewedHomework = nil
            }
            .toolbar(.hidden, for: .navigationBar)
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
            .sheet(item: $previewFile) { item in
                QuickLookPreviewSheet(url: item.url)
                    .ignoresSafeArea()
            }
            .task {
                if appState.homeworkPayload == nil && !appState.isLoadingHomework {
                    await appState.refreshHomework()
                }
                if !appState.isDemoMode && !appState.hasAutoLoadedPastContent {
                    Task { await appState.loadMoreContent(targetDays: 7) }
                }
            }
        }
    }

    @ViewBuilder
    private func modeScrollPage(
        for pageMode: DevoirsMode,
        payload: HomeworkPayload,
        theme: NotEdThemeID,
        isDark: Bool
    ) -> some View {
        let p = theme.palette
        let groupedDays = filteredDays(from: payload, mode: pageMode, subjectCode: selectedSubjectCode)

        if groupedDays.isEmpty {
            ScrollView {
                VStack(spacing: 10) {
                    Spacer(minLength: 90)
                    Image(systemName: pageMode == .homework ? "checkmark.circle" : "text.book.closed")
                        .font(.system(size: 36, weight: .light))
                        .foregroundStyle(p.muted.opacity(0.7))
                    Text(pageMode == .homework
                         ? "Aucun devoir à afficher pour le moment."
                         : "Aucun contenu de séance disponible.")
                        .font(theme.uiFont(size: 14))
                        .foregroundStyle(p.muted)
                        .multilineTextAlignment(.center)
                }
                .frame(maxWidth: .infinity)
                .padding(.horizontal, 24)
            }
            .refreshable {
                await appState.refreshHomework()
            }
        } else {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 18) {
                    let todayIso = Self.todayIsoFormatter.string(from: Date())
                    ForEach(Array(groupedDays.enumerated()), id: \.element.date) { index, day in
                        if pageMode == .content && index > 0 && groupedDays[index - 1].date > todayIso && day.date <= todayIso {
                            TodayDividerView(theme: theme)
                        }

                        VStack(alignment: .leading, spacing: 10) {
                            Text(formattedDayHeader(day.date))
                                .font(theme.uiFont(size: 17, weight: .bold))
                                .foregroundStyle(p.text)
                                .padding(.horizontal, 4)

                            ForEach(day.entries, id: \.id) { entry in
                                let isDone = appState.isHomeworkDone(entry)
                                let linked = pageMode == .content ? linkedHomework(for: entry, in: payload) : []
                                HomeworkEntryCard(
                                    entry: entry,
                                    mode: pageMode,
                                    isDone: isDone,
                                    isNew: pageMode == .homework && appState.isHomeworkNew(entry),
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
                                        openHomeworkDocument(doc)
                                    },
                                    linkedHomeworks: linked,
                                    isLinkedDone: { hw in appState.isHomeworkDone(hw) },
                                    onTapLinkedHomework: { hw in
                                        withAnimation(.spring(response: 0.3, dampingFraction: 0.85)) {
                                            previewedHomework = hw
                                        }
                                    }
                                )
                            }
                        }
                    }

                    if pageMode == .content && !appState.isDemoMode {
                        Button {
                            Task { await appState.loadMoreContent(targetDays: 7) }
                        } label: {
                            HStack(spacing: 8) {
                                if appState.isLoadingOlderContent {
                                    ProgressView().controlSize(.small)
                                } else {
                                    Image(systemName: "clock.arrow.circlepath")
                                        .font(.system(size: 13, weight: .semibold))
                                }
                                Text(appState.isLoadingOlderContent
                                     ? "Recherche des séances précédentes…"
                                     : "Charger plus de contenu")
                                    .font(theme.uiFont(size: 13, weight: .semibold))
                            }
                            .foregroundStyle(p.text)
                            .padding(.horizontal, 16)
                            .padding(.vertical, 6)
                        }
                        .tint(.primary)
                        .modifier(NativeGlassCapsuleButtonModifier())
                        .frame(maxWidth: .infinity)
                        .disabled(appState.isLoadingOlderContent)
                    }

                    Color.clear.frame(height: 120)
                }
                .padding(.horizontal, 16)
                .padding(.top, 6)
                .padding(.bottom, 24)
            }
            .refreshable {
                await appState.refreshHomework()
            }
        }
    }

    private func openHomeworkDocument(_ doc: HomeworkDocument) {
        guard !isDownloadingDocument else { return }
        let fileType = doc.type.isEmpty ? "FICHIER_CDT" : doc.type
        let rawName = doc.libelle.trimmingCharacters(in: .whitespacesAndNewlines)
        isDownloadingDocument = true
        Task {
            let url = await appState.downloadAttachmentToTempFile(
                fileId: doc.id,
                fileType: fileType,
                fileName: rawName
            )
            await MainActor.run {
                isDownloadingDocument = false
                if let url {
                    previewFile = PreviewableFile(url: url)
                } else {
                    selectedDocumentName = rawName.isEmpty ? "ce document" : "« \(rawName) »"
                }
            }
        }
    }

    private func linkedHomework(for entry: HomeworkEntry, in payload: HomeworkPayload) -> [HomeworkEntry] {
        var seen: Set<String> = []
        var matches: [HomeworkEntry] = []
        for day in payload.days {
            for candidate in day.entries where candidate.hasHomework {
                let sameSubject = candidate.subjectCode == entry.subjectCode
                let assignedHere = !candidate.assignedDate.isEmpty && candidate.assignedDate == entry.date
                let sameRecord = candidate.id == entry.id
                if (sameRecord || (sameSubject && assignedHere)) && seen.insert(candidate.id).inserted {
                    matches.append(candidate)
                }
            }
        }
        return matches.sorted { $0.date < $1.date }
    }

    private func linkedHomeworkOverlay(
        homework: HomeworkEntry,
        theme: NotEdThemeID,
        isDark: Bool
    ) -> some View {
        let p = theme.palette
        return ZStack {
            Rectangle()
                .fill(.ultraThinMaterial)
                .overlay(Color.black.opacity(isDark ? 0.30 : 0.16))
                .ignoresSafeArea()
                .onTapGesture {
                    withAnimation(.spring(response: 0.28, dampingFraction: 0.86)) {
                        previewedHomework = nil
                    }
                }

            VStack(spacing: 10) {
                HStack {
                    Text("Pour le \(formattedDayHeader(homework.date))")
                        .font(theme.uiFont(size: 15, weight: .bold))
                        .foregroundStyle(p.text)
                    Spacer()
                    Button {
                        withAnimation(.spring(response: 0.28, dampingFraction: 0.86)) {
                            previewedHomework = nil
                        }
                    } label: {
                        Image(systemName: "xmark.circle.fill")
                            .font(.system(size: 22))
                            .foregroundStyle(p.muted.opacity(0.8))
                    }
                    .buttonStyle(.plain)
                }

                HomeworkEntryCard(
                    entry: homework,
                    mode: .homework,
                    isDone: appState.isHomeworkDone(homework),
                    theme: theme,
                    subjectIcon: appState.subjectIcon(forCode: homework.subjectCode, name: homework.subjectName),
                    subjectColor: appState.subjectColor(forCode: homework.subjectCode, name: homework.subjectName).color,
                    isDark: isDark,
                    onToggleDone: {
                        hapticTick += 1
                        withAnimation(.snappy(duration: 0.22)) {
                            appState.toggleHomeworkDone(homework)
                        }
                    },
                    onTapDocument: { doc in
                        openHomeworkDocument(doc)
                    }
                )
            }
            .padding(14)
            .background(RoundedRectangle(cornerRadius: p.cornerRadius + 4, style: .continuous).fill(p.cardFill))
            .overlay(RoundedRectangle(cornerRadius: p.cornerRadius + 4, style: .continuous).stroke(p.cardBorder, lineWidth: 1))
            .shadow(color: .black.opacity(isDark ? 0.35 : 0.20), radius: 24, y: 10)
            .padding(.horizontal, 16)
            .transition(.scale(scale: 0.85).combined(with: .opacity))
        }
        .transition(.opacity)
        .zIndex(20)
    }

    private func subjectFilterBar(
        subjects: [(code: String, name: String)],
        theme: NotEdThemeID,
        isDark: Bool
    ) -> some View {
        let isAllActive = selectedSubjectCode == nil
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
                    Text("TOUS")
                        .font(theme.uiFont(size: 13, weight: .bold))
                        .lineLimit(1)
                }
            }
            .fixedSize(horizontal: true, vertical: false)
            .modifier(NativeMoyButtonModifier(isActive: isAllActive, accent: theme.palette.accent, theme: theme))

            ScrollViewReader { proxy in
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(subjects, id: \.code) { subject in
                            let isSelected = subject.code == selectedSubjectCode
                            let color = appState.subjectColor(forCode: subject.code, name: subject.name)
                            let icon = appState.subjectIcon(forCode: subject.code, name: subject.name)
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
                .onChange(of: selectedSubjectCode) { _, code in
                    if let code {
                        withAnimation(.snappy(duration: 0.25)) {
                            proxy.scrollTo(code, anchor: .center)
                        }
                    }
                }
            }
        }
        .padding(.horizontal, 16)
        .padding(.bottom, 8)
    }

    private func sourceDays(from payload: HomeworkPayload, mode: DevoirsMode) -> [HomeworkDay] {
        guard mode == .content else {
            return payload.days
        }
        var byDate: [String: HomeworkDay] = [:]
        for day in appState.pastContentDays {
            byDate[day.date] = day
        }
        for day in payload.days {
            if let existing = byDate[day.date] {
                var merged = existing.entries
                let ids = Set(merged.map(\.id))
                for entry in day.entries where !ids.contains(entry.id) {
                    merged.append(entry)
                }
                byDate[day.date] = HomeworkDay(date: day.date, entries: merged)
            } else {
                byDate[day.date] = day
            }
        }
        return byDate.values.sorted { $0.date < $1.date }
    }

    private func availableSubjects(from payload: HomeworkPayload, mode: DevoirsMode) -> [(code: String, name: String)] {
        var seen: Set<String> = []
        var items: [(code: String, name: String)] = []
        for day in sourceDays(from: payload, mode: mode) {
            for entry in day.entries where (mode == .homework ? entry.hasHomework : entry.hasSessionContent) {
                let key = entry.subjectCode.isEmpty ? entry.subjectName : entry.subjectCode
                if seen.insert(key).inserted {
                    items.append((code: key, name: entry.subjectName.isEmpty ? key : entry.subjectName))
                }
            }
        }
        return items.sorted { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
    }

    private func filteredDays(
        from payload: HomeworkPayload,
        mode: DevoirsMode,
        subjectCode: String?
    ) -> [(date: String, entries: [HomeworkEntry])] {
        let mapped = sourceDays(from: payload, mode: mode).compactMap { day -> (date: String, entries: [HomeworkEntry])? in
            let filtered = day.entries.filter { entry in
                let matchesMode = mode == .homework ? entry.hasHomework : entry.hasSessionContent
                guard matchesMode else { return false }
                guard let subjectCode else { return true }
                let key = entry.subjectCode.isEmpty ? entry.subjectName : entry.subjectCode
                return key == subjectCode
            }
            return filtered.isEmpty ? nil : (date: day.date, entries: filtered)
        }
        // Devoirs : dates chronologiques (les plus proches d'abord) ; Contenu : plus récent en haut
        return mode == .homework ? mapped.sorted { $0.date < $1.date } : mapped.sorted { $0.date > $1.date }
    }

    private static let isoParser: DateFormatter = {
        let df = DateFormatter()
        df.locale = Locale(identifier: "en_US_POSIX")
        df.dateFormat = "yyyy-MM-dd"
        return df
    }()

    private static let frDayFormatter: DateFormatter = {
        let df = DateFormatter()
        df.locale = Locale(identifier: "fr_FR")
        df.dateFormat = "EEEE d MMMM"
        return df
    }()

    private func formattedDayHeader(_ isoDate: String) -> String {
        guard let date = Self.isoParser.date(from: isoDate) else { return isoDate }
        let cal = Calendar.current
        if cal.isDateInToday(date) { return "Aujourd’hui" }
        if cal.isDateInTomorrow(date) { return "Demain" }
        if cal.isDateInYesterday(date) { return "Hier" }
        let formatted = Self.frDayFormatter.string(from: date)
        return formatted.prefix(1).uppercased() + formatted.dropFirst()
    }
}

struct HomeworkEntryCard: View {
    let entry: HomeworkEntry
    let mode: DevoirsMode
    let isDone: Bool
    var isNew: Bool = false
    let theme: NotEdThemeID
    let subjectIcon: SubjectIconChoice
    let subjectColor: Color
    let isDark: Bool
    let onToggleDone: () -> Void
    let onTapDocument: (HomeworkDocument) -> Void
    var linkedHomeworks: [HomeworkEntry] = []
    var isLinkedDone: (HomeworkEntry) -> Bool = { $0.isDone }
    var onTapLinkedHomework: ((HomeworkEntry) -> Void)? = nil

    private static let doneGreen = Color(red: 0.086, green: 0.639, blue: 0.290)

    private static let shortDueParser: DateFormatter = {
        let df = DateFormatter()
        df.locale = Locale(identifier: "en_US_POSIX")
        df.dateFormat = "yyyy-MM-dd"
        return df
    }()

    private static let shortDueFormatter: DateFormatter = {
        let df = DateFormatter()
        df.locale = Locale(identifier: "fr_FR")
        df.dateFormat = "EEE d MMM"
        return df
    }()

    private func compactDueLabel(_ iso: String) -> String {
        guard let date = Self.shortDueParser.date(from: iso) else { return iso }
        let s = Self.shortDueFormatter.string(from: date)
        return s.prefix(1).uppercased() + s.dropFirst()
    }

    var body: some View {
        let p = theme.palette
        let text = mode == .homework ? entry.homeworkText : entry.sessionText
        let docs = mode == .homework ? entry.homeworkDocuments : entry.sessionDocuments
        let showDoneStyle = mode == .homework && isDone
        let evalMatches: [EvaluationTextMatch] = mode == .homework
            ? EvaluationKeywordDetector.shared.findMatches(text: text)
            : []
        let isEval = mode == .homework && (entry.isEvaluation || !evalMatches.isEmpty)

        VStack(alignment: .leading, spacing: 8) {
            // Ligne 1 pleine largeur : pastille matière (+ icône évaluation éventuelle) · « Donné le … » collé à droite
            HStack(alignment: .center, spacing: 6) {
                SubjectPillBadge(
                    label: entry.subjectName.isEmpty ? entry.subjectCode : entry.subjectName,
                    icon: subjectIcon,
                    color: subjectColor,
                    pillMode: .iconAndText,
                    theme: theme,
                    isSelected: false,
                    isDark: isDark,
                    compact: true,
                    allowTruncation: true
                )
                .opacity(showDoneStyle ? 0.65 : 1.0)

                if isNew && !showDoneStyle {
                    Text("New")
                        .font(theme.uiFont(size: 9.5, weight: .bold))
                        .foregroundStyle(.white)
                        .padding(.horizontal, 6)
                        .padding(.vertical, 2)
                        .background(Capsule().fill(Color.orange))
                        .fixedSize()
                }

                if isEval {
                    HStack(spacing: 3) {
                        Image(systemName: "graduationcap.fill")
                            .font(.system(size: 12.5, weight: .semibold))
                        Text("Évaluation")
                            .font(theme.uiFont(size: 11, weight: .bold))
                            .lineLimit(1)
                    }
                    .foregroundStyle(p.isHighlighter ? Color.highlighterEvalInk : subjectColor)
                    .padding(.horizontal, p.isHighlighter ? 7 : 0)
                    .padding(.vertical, p.isHighlighter ? 2.5 : 0)
                    .background {
                        if p.isHighlighter {
                            HighlighterStroke()
                                .fill(Color.highlighterEvalYellow.opacity(0.92))
                                .rotationEffect(.degrees(-1.1))
                        }
                    }
                    .opacity(showDoneStyle ? 0.55 : 1.0)
                    .fixedSize()
                }

                Spacer(minLength: 6)

                if mode == .homework && !entry.assignedDate.isEmpty {
                    Text("Donné le \(NumberFormatters.shortDate(entry.assignedDate))")
                        .font(theme.uiFont(size: 11.5))
                        .foregroundStyle(p.muted)
                        .lineLimit(1)
                        .fixedSize()
                } else if mode == .content && !entry.teacherName.isEmpty {
                    Text(entry.teacherName)
                        .font(theme.uiFont(size: 11.5))
                        .foregroundStyle(p.muted)
                        .lineLimit(1)
                }
            }

            // Ligne 2 : contenu + pièces jointes à gauche · check « Fait ? » centré sur la hauteur restante à droite
            HStack(alignment: .center, spacing: 12) {
                VStack(alignment: .leading, spacing: 8) {
                    if !text.isEmpty {
                        Text(highlightedText(text: text, matches: evalMatches, theme: theme, accentColor: subjectColor, isDark: isDark, showDoneStyle: showDoneStyle))
                            .font(theme.uiFont(size: 13.5))
                            .foregroundStyle(showDoneStyle ? p.muted : p.text)
                            .fixedSize(horizontal: false, vertical: true)
                    }

                    if !docs.isEmpty {
                        VStack(alignment: .leading, spacing: 6) {
                            ForEach(docs, id: \.id) { doc in
                                Button {
                                    onTapDocument(doc)
                                } label: {
                                    HStack(spacing: 6) {
                                        Image(systemName: "paperclip")
                                            .font(.system(size: 11, weight: .semibold))
                                        Text(doc.libelle.isEmpty ? "Pièce jointe" : doc.libelle)
                                            .font(theme.uiFont(size: 11.5, weight: .medium))
                                            .lineLimit(1)
                                    }
                                    .foregroundStyle(p.muted)
                                    .padding(.horizontal, 9)
                                    .padding(.vertical, 5)
                                    .background {
                                        if p.isHighlighter {
                                            HighlighterStroke()
                                                .fill(p.barTrack.opacity(1.1))
                                                .rotationEffect(.degrees(-0.7))
                                        }
                                    }
                                    .overlay {
                                        if !p.isHighlighter {
                                            Capsule().stroke(p.cardBorder, lineWidth: 0.9)
                                        }
                                    }
                                }
                                .buttonStyle(.plain)
                                .opacity(showDoneStyle ? 0.65 : 1.0)
                            }
                        }
                    }

                    // Pastilles de devoirs liés (en bas à droite sur l'onglet Contenu)
                    if mode == .content && !linkedHomeworks.isEmpty {
                        HStack(spacing: 6) {
                            Spacer(minLength: 0)
                            ForEach(linkedHomeworks, id: \.id) { hw in
                                let hwDone = isLinkedDone(hw)
                                Button {
                                    onTapLinkedHomework?(hw)
                                } label: {
                                    HStack(spacing: 4) {
                                        Image(systemName: hwDone ? "checkmark.circle.fill" : "text.book.closed.fill")
                                            .font(.system(size: 10.5, weight: .semibold))
                                        Text(compactDueLabel(hw.date))
                                            .font(theme.uiFont(size: 11, weight: .semibold))
                                            .lineLimit(1)
                                    }
                                    .foregroundStyle(p.isHighlighter ? (hwDone ? Self.doneGreen : subjectColor).highlighterPastelForeground : (hwDone ? Self.doneGreen : subjectColor))
                                    .padding(.horizontal, 9)
                                    .padding(.vertical, 4.5)
                                    .background {
                                        if p.isHighlighter {
                                            HighlighterPillBackground(
                                                color: hwDone ? Self.doneGreen : subjectColor,
                                                isActive: false,
                                                isDark: isDark,
                                                rotation: -0.9
                                            )
                                        } else {
                                            Capsule().fill((hwDone ? Self.doneGreen : subjectColor).opacity(isDark ? 0.22 : 0.13))
                                        }
                                    }
                                    .overlay {
                                        if !p.isHighlighter {
                                            Capsule().stroke((hwDone ? Self.doneGreen : subjectColor).opacity(0.45), lineWidth: 1)
                                        }
                                    }
                                }
                                .buttonStyle(.plain)
                            }
                        }
                        .padding(.top, 2)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)

                // Style B2 : gros rond avec coche fantôme + micro-libellé « Fait ? » / « Fait »
                if mode == .homework {
                    Button(action: onToggleDone) {
                        VStack(spacing: 4) {
                            ZStack {
                                if p.isHighlighter {
                                    RoundedRectangle(cornerRadius: 8, style: .continuous)
                                        .fill(isDone ? p.accent.opacity(0.75) : p.cardFill)
                                        .frame(width: 36, height: 36)
                                        .rotationEffect(.degrees(-1.8))
                                    RoundedRectangle(cornerRadius: 8, style: .continuous)
                                        .stroke(isDone ? p.accent.highlighterDarkened(factor: 0.56) : p.classStroke.opacity(0.45), lineWidth: 2)
                                        .frame(width: 36, height: 36)
                                        .rotationEffect(.degrees(-1.8))
                                    Image(systemName: "checkmark")
                                        .font(.system(size: 16, weight: .bold))
                                        .foregroundStyle(isDone ? p.onAccent : p.classStroke.opacity(0.32))
                                } else {
                                    Circle()
                                        .fill(isDone ? Self.doneGreen : p.cardFill)
                                        .frame(width: 40, height: 40)
                                    Circle()
                                        .stroke(isDone ? Self.doneGreen : p.muted.opacity(0.42), lineWidth: 2)
                                        .frame(width: 40, height: 40)
                                    Image(systemName: "checkmark")
                                        .font(.system(size: 17, weight: .bold))
                                        .foregroundStyle(isDone ? Color.white : p.muted.opacity(0.35))
                                }
                            }

                            Text(isDone ? "Fait" : "Fait ?")
                                .font(theme.uiFont(size: 10.5, weight: .semibold))
                                .foregroundStyle(isDone ? Self.doneGreen : p.muted)
                        }
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                }
            }
        }
        .padding(13)
        .frame(maxWidth: .infinity, alignment: .leading)
        .notEdGradeCard(theme: theme, isNonCounted: showDoneStyle)
        .overlay(
            RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                .fill(isEval && !showDoneStyle ? subjectColor.opacity(isDark ? 0.16 : 0.09) : .clear)
                .allowsHitTesting(false)
        )
        .overlay(
            RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                .stroke(
                    showDoneStyle
                        ? .clear
                        : subjectColor.opacity(isEval ? (isDark ? 0.90 : 0.80) : (isDark ? 0.50 : 0.42)),
                    lineWidth: isEval ? 2.2 : 1.1
                )
                .allowsHitTesting(false)
        )
        .opacity(showDoneStyle ? 0.82 : 1.0)
        .animation(.snappy(duration: 0.2), value: showDoneStyle)
    }

    private func highlightedText(
        text: String,
        matches: [EvaluationTextMatch],
        theme: NotEdThemeID,
        accentColor: Color,
        isDark: Bool,
        showDoneStyle: Bool
    ) -> AttributedString {
        var attributed = AttributedString(text)
        guard !showDoneStyle, !matches.isEmpty else { return attributed }

        let nsText = text as NSString
        for match in matches {
            let start = Int(match.startIndex)
            let length = Int(match.endIndex - match.startIndex)
            guard start >= 0, length > 0, start + length <= nsText.length else { continue }
            let nsRange = NSRange(location: start, length: length)
            guard let stringRange = Range(nsRange, in: text),
                  let attrRange = Range(stringRange, in: attributed) else { continue }
            let isHl = theme.palette.isHighlighter
            attributed[attrRange].foregroundColor = isHl ? Color.highlighterEvalInk : accentColor
            attributed[attrRange].backgroundColor = isHl
                ? Color.highlighterEvalYellow.opacity(0.85)
                : accentColor.opacity(isDark ? 0.28 : 0.16)
            attributed[attrRange].font = theme.uiFont(size: 13.5, weight: .bold)
        }
        return attributed
    }
}

struct NotesSyncToastView: View {
    @ObservedObject var appState: AppState
    let theme: NotEdThemeID

    var body: some View {
        let p = theme.palette
        let green = Color(red: 0.086, green: 0.639, blue: 0.290)
        let orange = Color.orange

        Group {
            if let feedback = appState.notesSyncFeedback {
                HStack(spacing: 6) {
                    switch feedback {
                    case .refreshed(let time):
                        Image(systemName: "checkmark.circle.fill")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(green)
                        Text("À jour - \(time)")
                            .foregroundStyle(green)
                            .monospacedDigit()
                    case .refreshFailed:
                        Image(systemName: "wifi.slash")
                            .font(.system(size: 11.5, weight: .semibold))
                            .foregroundStyle(orange)
                        Text("Hors ligne")
                            .foregroundStyle(orange)
                    }
                }
                .font(theme.uiFont(size: 12, weight: .semibold))
                .lineLimit(1)
                .padding(.horizontal, 14)
                .padding(.vertical, 8)
                .modifier(NativeSyncPillSurface(borderColor: p.cardBorder))
                .shadow(color: .black.opacity(0.14), radius: 10, y: 4)
                .allowsHitTesting(false)
                .transition(.move(edge: .top).combined(with: .opacity))
            }
        }
        .animation(.snappy(duration: 0.22), value: appState.notesSyncFeedback)
    }
}

struct HomeworkSyncToastView: View {
    @ObservedObject var appState: AppState
    let theme: NotEdThemeID

    var body: some View {
        let p = theme.palette
        let green = Color(red: 0.086, green: 0.639, blue: 0.290)
        let orange = Color.orange

        Group {
            if let feedback = appState.homeworkSyncFeedback {
                HStack(spacing: 6) {
                    switch feedback {
                    case .sending:
                        ProgressView().controlSize(.mini)
                        Text("Envoi…")
                            .foregroundStyle(p.text)
                    case .savedRemote:
                        Image(systemName: "checkmark.icloud.fill")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(green)
                        Text("Enregistré sur ED")
                            .foregroundStyle(green)
                    case .savedLocalOnly:
                        Image(systemName: "exclamationmark.icloud.fill")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(orange)
                        Text("Local uniquement")
                            .foregroundStyle(orange)
                    case .refreshed(let time):
                        Image(systemName: "checkmark.circle.fill")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(green)
                        Text("À jour - \(time)")
                            .foregroundStyle(green)
                            .monospacedDigit()
                    case .refreshFailed:
                        Image(systemName: "wifi.slash")
                            .font(.system(size: 11.5, weight: .semibold))
                            .foregroundStyle(orange)
                        Text("Hors ligne")
                            .foregroundStyle(orange)
                    }
                }
                .font(theme.uiFont(size: 12, weight: .semibold))
                .lineLimit(1)
                .padding(.horizontal, 14)
                .padding(.vertical, 8)
                .modifier(NativeSyncPillSurface(borderColor: p.cardBorder))
                .shadow(color: .black.opacity(0.14), radius: 10, y: 4)
                .allowsHitTesting(false)
                .transition(.move(edge: .top).combined(with: .opacity))
            }
        }
        .animation(.snappy(duration: 0.22), value: appState.homeworkSyncFeedback)
    }
}

private struct TodayDividerView: View {
    let theme: NotEdThemeID
    private let red = Color(red: 0.85, green: 0.15, blue: 0.15)

    var body: some View {
        HStack(spacing: 8) {
            dashedLine
            Text("Aujourd’hui")
                .font(theme.uiFont(size: 11.5, weight: .bold))
                .foregroundStyle(red)
                .padding(.horizontal, 10)
                .padding(.vertical, 3)
                .overlay(Capsule().stroke(red.opacity(0.75), style: StrokeStyle(lineWidth: 1, dash: [3, 3])))
            dashedLine
        }
        .padding(.vertical, 2)
    }

    private var dashedLine: some View {
        Rectangle()
            .fill(.clear)
            .frame(height: 1)
            .overlay(
                Path { path in
                    path.move(to: .zero)
                    path.addLine(to: CGPoint(x: 400, y: 0))
                }
                .stroke(red.opacity(0.6), style: StrokeStyle(lineWidth: 1, dash: [4, 4]))
            )
            .clipped()
    }
}

private struct NativeGlassCapsuleButtonModifier: ViewModifier {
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

private struct NativeSyncPillSurface: ViewModifier {
    let borderColor: Color

    func body(content: Content) -> some View {
        if #available(iOS 26.0, *) {
            content.glassEffect(.regular, in: Capsule())
        } else {
            content
                .background(.ultraThinMaterial, in: Capsule())
                .overlay(Capsule().stroke(borderColor, lineWidth: 0.8))
        }
    }
}

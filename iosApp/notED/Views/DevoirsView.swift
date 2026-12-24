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
    @Environment(\.colorScheme) private var colorScheme

    @State private var mode: DevoirsMode = .homework
    @State private var selectedDocumentName: String?
    @State private var hapticTick = 0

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
            VStack(spacing: 0) {
                SharedHeaderView(
                    appState: appState,
                    showPeriodBar: false,
                    customSegmentPicker: modePicker
                )

                ZStack(alignment: .top) {
                    if let payload = appState.homeworkPayload {
                        let groupedDays = filteredDays(from: payload, mode: mode)
                        if groupedDays.isEmpty {
                            ScrollView {
                                VStack(spacing: 10) {
                                    Spacer(minLength: 90)
                                    Image(systemName: mode == .homework ? "checkmark.circle" : "text.book.closed")
                                        .font(.system(size: 36, weight: .light))
                                        .foregroundStyle(p.muted.opacity(0.7))
                                    Text(mode == .homework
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
                                    ForEach(groupedDays, id: \.date) { day in
                                        VStack(alignment: .leading, spacing: 10) {
                                            Text(formattedDayHeader(day.date))
                                                .font(theme.uiFont(size: 17, weight: .bold))
                                                .foregroundStyle(p.text)
                                                .padding(.horizontal, 4)

                                            ForEach(day.entries, id: \.id) { entry in
                                                let isDone = appState.isHomeworkDone(entry)
                                                HomeworkEntryCard(
                                                    entry: entry,
                                                    mode: mode,
                                                    isDone: isDone,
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

                                    Color.clear.frame(height: 120)
                                }
                                .padding(.horizontal, 16)
                                .padding(.top, 6)
                                .padding(.bottom, 24)
                            }
                            .sensoryFeedback(.impact(weight: .light), trigger: hapticTick)
                            .refreshable {
                                await appState.refreshHomework()
                            }
                        }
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
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
            .background {
                ThemeBackgroundView(theme: theme)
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
            .task {
                if appState.homeworkPayload == nil && !appState.isLoadingHomework {
                    await appState.refreshHomework()
                }
            }
        }
    }

    private func filteredDays(from payload: HomeworkPayload, mode: DevoirsMode) -> [(date: String, entries: [HomeworkEntry])] {
        let mapped = payload.days.compactMap { day -> (date: String, entries: [HomeworkEntry])? in
            let filtered = day.entries.filter { entry in
                mode == .homework ? entry.hasHomework : entry.hasSessionContent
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
    let theme: NotEdThemeID
    let subjectIcon: SubjectIconChoice
    let subjectColor: Color
    let isDark: Bool
    let onToggleDone: () -> Void
    let onTapDocument: (HomeworkDocument) -> Void

    private static let doneGreen = Color(red: 0.086, green: 0.639, blue: 0.290)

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

                if isEval {
                    HStack(spacing: 3) {
                        Image(systemName: "exclamationmark.circle.fill")
                            .font(.system(size: 13, weight: .semibold))
                        Text("Évaluation")
                            .font(theme.uiFont(size: 11, weight: .bold))
                            .lineLimit(1)
                    }
                    .foregroundStyle(subjectColor)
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
                                    .overlay(Capsule().stroke(p.cardBorder, lineWidth: 0.9))
                                }
                                .buttonStyle(.plain)
                                .opacity(showDoneStyle ? 0.65 : 1.0)
                            }
                        }
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)

                // Style B2 : gros rond avec coche fantôme + micro-libellé « Fait ? » / « Fait »
                if mode == .homework {
                    Button(action: onToggleDone) {
                        VStack(spacing: 4) {
                            ZStack {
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
            attributed[attrRange].foregroundColor = accentColor
            attributed[attrRange].backgroundColor = accentColor.opacity(isDark ? 0.28 : 0.16)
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

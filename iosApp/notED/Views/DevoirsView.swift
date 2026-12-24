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
                            LazyVStack(alignment: .leading, spacing: 14) {
                                if let err = appState.homeworkError {
                                    Text(err)
                                        .font(theme.uiFont(size: 12))
                                        .foregroundStyle(p.accent)
                                        .padding(10)
                                        .frame(maxWidth: .infinity, alignment: .leading)
                                        .notEdCard(theme: theme)
                                }

                                ForEach(groupedDays, id: \.date) { day in
                                    VStack(alignment: .leading, spacing: 8) {
                                        Text(formattedDayHeader(day.date))
                                            .font(theme.uiFont(size: 13, weight: .bold))
                                            .foregroundStyle(p.muted)
                                            .padding(.horizontal, 4)

                                        ForEach(day.entries, id: \.id) { entry in
                                            HomeworkEntryCard(
                                                entry: entry,
                                                mode: mode,
                                                theme: theme,
                                                subjectIcon: appState.subjectIcon(forCode: entry.subjectCode, name: entry.subjectName),
                                                subjectColor: appState.subjectColor(forCode: entry.subjectCode, name: entry.subjectName).color,
                                                pillMode: appState.subjectPillMode,
                                                isDark: isDark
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
                        .refreshable {
                            await appState.refreshHomework()
                        }
                    }
                } else if appState.isLoadingHomework {
                    Spacer()
                    ProgressView("Chargement du cahier de textes…")
                        .font(theme.uiFont(size: 14))
                    Spacer()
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
            }
            .background {
                ThemeBackgroundView(theme: theme)
            }
            .toolbar(.hidden, for: .navigationBar)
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
        df.dateFormat = "EEEE d MMM"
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

private struct HomeworkEntryCard: View {
    let entry: HomeworkEntry
    let mode: DevoirsMode
    let theme: NotEdThemeID
    let subjectIcon: SubjectIconChoice
    let subjectColor: Color
    let pillMode: SubjectPillDisplayMode
    let isDark: Bool

    var body: some View {
        let p = theme.palette
        let rawCode = entry.subjectCode.trimmingCharacters(in: .whitespacesAndNewlines)
        let pillLabel = rawCode.isEmpty ? entry.subjectName : rawCode
        let text = mode == .homework ? entry.homeworkText : entry.sessionText
        let docs = mode == .homework ? entry.homeworkDocuments : entry.sessionDocuments

        VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .center, spacing: 6) {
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

                if mode == .homework {
                    if entry.isEvaluation {
                        Text("Évaluation")
                            .font(theme.uiFont(size: 10.5, weight: .bold))
                            .foregroundStyle(p.accent)
                            .padding(.horizontal, 7)
                            .padding(.vertical, 2.5)
                            .background(Capsule().fill(p.accentSoft))
                            .fixedSize()
                    }
                    if entry.isDone {
                        Image(systemName: "checkmark.circle.fill")
                            .font(.system(size: 13))
                            .foregroundStyle(Color.green)
                    }
                } else if !entry.teacherName.isEmpty {
                    Text(entry.teacherName)
                        .font(theme.uiFont(size: 12))
                        .foregroundStyle(p.muted)
                        .lineLimit(1)
                }

                Spacer(minLength: 4)

                if mode == .homework && !entry.assignedDate.isEmpty {
                    Text("Donné \(NumberFormatters.shortDate(entry.assignedDate))")
                        .font(theme.uiFont(size: 11))
                        .foregroundStyle(p.muted)
                        .fixedSize()
                }
            }

            if !text.isEmpty {
                Text(text)
                    .font(theme.uiFont(size: 13.5))
                    .foregroundStyle(entry.isDone && mode == .homework ? p.muted : p.text)
                    .fixedSize(horizontal: false, vertical: true)
            }

            if !docs.isEmpty {
                HStack(spacing: 6) {
                    Image(systemName: "paperclip")
                        .font(.system(size: 11, weight: .semibold))
                    Text(docs.count == 1 ? docs[0].libelle.ifEmpty("1 pièce jointe") : "\(docs.count) pièces jointes")
                        .font(theme.uiFont(size: 11.5, weight: .medium))
                        .lineLimit(1)
                }
                .foregroundStyle(p.muted)
                .padding(.horizontal, 8)
                .padding(.vertical, 4)
                .background(Capsule().fill(p.barTrack))
            }
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .notEdCard(theme: theme)
    }
}

private extension String {
    func ifEmpty(_ fallback: String) -> String {
        trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? fallback : self
    }
}

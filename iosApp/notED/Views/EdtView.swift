import SwiftUI
import NotEdShared

struct EdtWeekOption: Identifiable, Equatable {
    let offsetFromCurrent: Int
    let monday: Date
    let mondayIso: String
    let sundayIso: String
    let isoWeekNumber: Int
    let label: String
    let rangeLabel: String
    /// Jours lundi → samedi (`count == 6`).
    let dayDates: [Date]

    var id: Int { offsetFromCurrent }

    func subtitleLabel(parityMode: EdtWeekParityMode) -> String {
        switch parityMode {
        case .evenIsA:
            return isoWeekNumber % 2 == 0 ? "Sem. A" : "Sem. B"
        case .oddIsA:
            return isoWeekNumber % 2 == 0 ? "Sem. B" : "Sem. A"
        case .none:
            return label
        }
    }
}

private struct EdtPagedDay: Identifiable, Equatable {
    let iso: String
    let date: Date
    let weekOffset: Int
    let mondayIso: String
    let sundayIso: String
    var id: String { iso }
}

private struct EdtSessionBlock {
    let slots: [TimetableSlot]
    let gapMinutesBefore: Int?
}

/// Vue Emploi du temps (sous-page d'Accueil via `Accueil | EDT`) :
/// - En-tête fixe : date complète + raccourci « ↺ Auj. »
/// - Carrousel C1 Liquid Glass 3 semaines (swipe avec snap au centre + clic latéral)
/// - Bandeau jours Lun–Ven (+ Sam si cours) avec points orange (éval.) et rouge (modif./annulé)
/// - Pagination horizontale 100 % native (`TabView(.page)`) jour par jour avec suivi fluide au doigt,
///   chaque jour ayant son propre scroll vertical, pull-to-refresh et découpage Matin / Après-midi.
struct EdtView: View {
    @ObservedObject var appState: AppState
    let theme: NotEdThemeID
    let isDark: Bool

    @State private var weeks: [EdtWeekOption] = EdtDateHelper.buildWeeks()
    @State private var selectedWeekOffset: Int? = 0
    @State private var selectedDayIso: String = EdtDateHelper.isoString(from: EdtDateHelper.initialSelectedDay())
    /// Évite toute boucle entre la mise à jour du carrousel semaine et celle du pager de jours.
    @State private var isSyncingWeekAndDay = false

    private var currentWeekOffset: Int {
        selectedWeekOffset ?? 0
    }

    private var activeWeek: EdtWeekOption {
        weeks.first(where: { $0.offsetFromCurrent == currentWeekOffset })
            ?? weeks.first(where: { $0.offsetFromCurrent == 0 })
            ?? weeks[0]
    }

    private var allPagedDays: [EdtPagedDay] {
        var result: [EdtPagedDay] = []
        result.reserveCapacity(weeks.count * 5)
        for week in weeks {
            let slots = appState.timetableByWeek[week.mondayIso] ?? []
            let hasSat = EdtDateHelper.hasSaturdaySlots(slots)
            let count = hasSat ? 6 : 5
            for date in week.dayDates.prefix(count) {
                result.append(EdtPagedDay(
                    iso: EdtDateHelper.isoString(from: date),
                    date: date,
                    weekOffset: week.offsetFromCurrent,
                    mondayIso: week.mondayIso,
                    sundayIso: week.sundayIso
                ))
            }
        }
        return result
    }

    var body: some View {
        let p = theme.palette
        let week = activeWeek
        let weekSlots = appState.timetableByWeek[week.mondayIso] ?? []
        let hasSaturday = EdtDateHelper.hasSaturdaySlots(weekSlots)
        let displayedDays = hasSaturday ? week.dayDates : Array(week.dayDates.prefix(5))
        let homeDayIso = EdtDateHelper.isoString(from: EdtDateHelper.initialSelectedDay())

        let isAwayFromToday = currentWeekOffset != 0 || selectedDayIso != homeDayIso

        VStack(spacing: 0) {
            SharedHeaderView(
                appState: appState,
                showPeriodBar: false,
                customSegmentPicker: AnyView(headerWeekControl(isAwayFromToday: isAwayFromToday, theme: theme, isDark: isDark))
            )

            // Sélecteur rapide Lun–Ven (+ Sam si cours)
            dayPickerStrip(days: displayedDays, weekSlots: weekSlots, theme: theme)
                .padding(.horizontal, 16)
                .padding(.bottom, 6)

            // Pager horizontal natif UIKit (suivi 1:1 sous le doigt, 120 Hz, sans saccade)
            ZStack(alignment: .top) {
                TabView(selection: $selectedDayIso) {
                    ForEach(allPagedDays) { pagedDay in
                        EdtDayPageView(
                            pagedDay: pagedDay,
                            appState: appState,
                            theme: theme,
                            isDark: isDark,
                            onRetry: {
                                Task { await loadWeek(offset: pagedDay.weekOffset, showToast: true) }
                            },
                            onRefresh: {
                                await loadWeek(offset: pagedDay.weekOffset, showToast: true)
                            }
                        )
                        .tag(pagedDay.iso)
                    }
                }
                .tabViewStyle(.page(indexDisplayMode: .never))

                EdtSyncToastView(appState: appState, theme: theme)
                    .padding(.top, 8)
                    .zIndex(20)
            }
        }
        .onChange(of: selectedDayIso) { _, newIso in
            appState.flushEdtDaySeen(excluding: newIso)
            appState.queueEdtDaySeen(newIso)
            guard !isSyncingWeekAndDay else { return }
            guard let target = weeks.first(where: { w in
                w.dayDates.contains { EdtDateHelper.isoString(from: $0) == newIso }
            }) else { return }

            if target.offsetFromCurrent != currentWeekOffset {
                isSyncingWeekAndDay = true
                withAnimation(.spring(response: 0.32, dampingFraction: 0.86)) {
                    selectedWeekOffset = target.offsetFromCurrent
                }
                isSyncingWeekAndDay = false
            }
            if appState.timetableByWeek[target.mondayIso] == nil {
                Task { await loadWeek(target, showToast: false) }
            }
            // Précharge discrètement la semaine suivante si on approche de vendredi
            if let dayIdx = target.dayDates.firstIndex(where: { EdtDateHelper.isoString(from: $0) == newIso }),
               dayIdx >= 3,
               let nextWeek = weeks.first(where: { $0.offsetFromCurrent == target.offsetFromCurrent + 1 }),
               appState.timetableByWeek[nextWeek.mondayIso] == nil {
                Task { await loadWeek(nextWeek, showToast: false) }
            }
        }
        .onChange(of: selectedWeekOffset) { _, newOffset in
            guard !isSyncingWeekAndDay,
                  let newOffset,
                  let targetWeek = weeks.first(where: { $0.offsetFromCurrent == newOffset }) else { return }

            if !targetWeek.dayDates.contains(where: { EdtDateHelper.isoString(from: $0) == selectedDayIso }) {
                isSyncingWeekAndDay = true
                if let firstDay = targetWeek.dayDates.first {
                    selectedDayIso = EdtDateHelper.isoString(from: firstDay)
                }
                isSyncingWeekAndDay = false
            }
            if appState.timetableByWeek[targetWeek.mondayIso] == nil {
                Task { await loadWeek(targetWeek, showToast: false) }
            }
        }
        .onChange(of: appState.selectedStudent?.id) { _, _ in
            Task { await loadWeek(activeWeek, showToast: false) }
        }
        .task {
            appState.queueEdtDaySeen(selectedDayIso)
            if appState.timetableByWeek[activeWeek.mondayIso] == nil {
                await loadWeek(activeWeek, showToast: false)
            }
        }
    }

    // MARK: - Navigation semaine compacte intégrée dans la toolbar (`↺  ‹ 4–8 jan. · Sem. A ›`)

    private func headerWeekControl(isAwayFromToday: Bool, theme: NotEdThemeID, isDark: Bool) -> some View {
        let p = theme.palette
        return HStack(spacing: 6) {
            Button {
                jumpToToday()
            } label: {
                Image(systemName: "arrow.uturn.left")
                    .font(.system(size: 12.5, weight: .bold))
                    .foregroundStyle(isAwayFromToday ? (p.isHighlighter ? p.text : p.accent) : p.muted.opacity(0.45))
                    .frame(width: 34, height: 34)
                    .background(
                        Circle()
                            .fill(
                                isAwayFromToday
                                    ? p.accentSoft
                                    : (isDark ? Color.white.opacity(0.08) : Color.black.opacity(0.04))
                            )
                    )
                    .overlay(
                        Circle()
                            .stroke(
                                isAwayFromToday ? p.accent.opacity(0.45) : p.cardBorder,
                                lineWidth: isAwayFromToday ? 1.1 : 0.9
                            )
                    )
                    .contentShape(Circle())
            }
            .buttonStyle(.plain)
            .disabled(!isAwayFromToday)
            .accessibilityLabel("Revenir à aujourd’hui")
            .animation(.easeOut(duration: 0.16), value: isAwayFromToday)
            .fixedSize()

            weekCarousel(theme: theme, isDark: isDark)
        }
    }

    private func weekCarousel(theme: NotEdThemeID, isDark: Bool) -> some View {
        let p = theme.palette
        let currentOffset = currentWeekOffset
        let minOffset = weeks.first?.offsetFromCurrent ?? -8
        let maxOffset = weeks.last?.offsetFromCurrent ?? 12
        let canGoPrev = currentOffset > minOffset
        let canGoNext = currentOffset < maxOffset
        let week = activeWeek
        let isCurrent = week.offsetFromCurrent == 0

        return HStack(spacing: 4) {
            Button {
                guard canGoPrev else { return }
                withAnimation(.snappy(duration: 0.22)) {
                    selectedWeekOffset = currentOffset - 1
                }
            } label: {
                Image(systemName: "chevron.left")
                    .font(.system(size: 11.5, weight: .bold))
                    .foregroundStyle(canGoPrev ? p.text : p.muted.opacity(0.35))
                    .frame(width: 26, height: 26)
                    .background(
                        Circle()
                            .fill(isDark ? Color.white.opacity(0.10) : Color.black.opacity(0.05))
                    )
                    .contentShape(Circle())
            }
            .buttonStyle(.plain)
            .disabled(!canGoPrev)
            .accessibilityLabel("Semaine précédente")

            VStack(spacing: 0) {
                Text(week.rangeLabel)
                    .font(theme.uiFont(size: 12, weight: .bold))
                    .foregroundStyle(
                        isCurrent && !p.isHighlighter
                            ? (isDark ? Color.white : Color(red: 0.118, green: 0.227, blue: 0.541))
                            : p.text
                    )
                    .monospacedDigit()
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)

                Text(week.subtitleLabel(parityMode: appState.edtWeekParityMode))
                    .font(theme.uiFont(size: 9.5, weight: .semibold))
                    .foregroundStyle(p.muted)
                    .lineLimit(1)
            }
            .frame(maxWidth: .infinity)
            .contentTransition(.numericText())

            Button {
                guard canGoNext else { return }
                withAnimation(.snappy(duration: 0.22)) {
                    selectedWeekOffset = currentOffset + 1
                }
            } label: {
                Image(systemName: "chevron.right")
                    .font(.system(size: 11.5, weight: .bold))
                    .foregroundStyle(canGoNext ? p.text : p.muted.opacity(0.35))
                    .frame(width: 26, height: 26)
                    .background(
                        Circle()
                            .fill(isDark ? Color.white.opacity(0.10) : Color.black.opacity(0.05))
                    )
                    .contentShape(Circle())
            }
            .buttonStyle(.plain)
            .disabled(!canGoNext)
            .accessibilityLabel("Semaine suivante")
        }
        .padding(.horizontal, 4)
        .frame(maxWidth: .infinity)
        .frame(height: 36)
        .modifier(EdtGlassCarouselSurface(borderColor: p.cardBorder))
    }

    // MARK: - Sélecteur rapide Lun–Ven (+ Sam si cours)

    private func dayPickerStrip(
        days: [Date],
        weekSlots: [TimetableSlot],
        theme: NotEdThemeID
    ) -> some View {
        let p = theme.palette
        let todayIso = EdtDateHelper.isoString(from: Date())

        return HStack(spacing: 5) {
            ForEach(days, id: \.self) { day in
                let iso = EdtDateHelper.isoString(from: day)
                let isSelected = iso == selectedDayIso
                let isToday = iso == todayIso
                let slotsForDay = weekSlots.filter { $0.startDate.hasPrefix(iso) }
                let hasUnseenChange = appState.isEdtDayHasUnseenChange(iso)
                let hasChange = hasUnseenChange || slotsForDay.contains {
                    $0.isCancelled || $0.isModified || (appState.timetableDiffsBySlotId[$0.id]?.hasAnyDiff == true)
                }
                let hasEval = EdtDateHelper.dayHasEvaluation(iso: iso, homeworkPayload: appState.homeworkPayload)

                let evalColor: Color = p.isHighlighter && isSelected
                    ? Color.highlighterEvalInk
                    : (isSelected ? Color(red: 0.996, green: 0.792, blue: 0.792) : Color(red: 0.863, green: 0.149, blue: 0.149))
                let changeColor: Color = p.isHighlighter && isSelected
                    ? Color.highlighterEvalInk
                    : (isSelected ? Color(red: 0.992, green: 0.902, blue: 0.541) : Color.orange)

                Button {
                    withAnimation(.spring(response: 0.28, dampingFraction: 0.88)) {
                        selectedDayIso = iso
                    }
                } label: {
                    ZStack(alignment: .topTrailing) {
                        VStack(spacing: 2) {
                            Text(EdtDateHelper.shortWeekday(day))
                                .font(theme.uiFont(size: 10, weight: isSelected && p.isHighlighter ? .bold : .semibold))
                                .foregroundStyle(
                                    p.isHighlighter
                                        ? (isSelected ? p.accent.highlighterActiveForeground.opacity(0.88) : p.accent.highlighterPastelForeground)
                                        : (isSelected ? .white.opacity(0.88) : p.muted)
                                )

                            Text(EdtDateHelper.dayNumber(day))
                                .font(theme.numberFont(size: 13.5, weight: .bold))
                                .foregroundStyle(
                                    p.isHighlighter
                                        ? (isSelected ? p.accent.highlighterActiveForeground : p.text)
                                        : (isSelected ? .white : p.text)
                                )

                            HStack(spacing: 4) {
                                if hasEval {
                                    Image(systemName: "graduationcap.fill")
                                        .font(.system(size: 11, weight: .bold))
                                        .foregroundStyle(evalColor)
                                }
                                if hasChange {
                                    Image(systemName: "calendar.badge.exclamationmark")
                                        .font(.system(size: 11, weight: .bold))
                                        .foregroundStyle(changeColor)
                                }
                            }
                            .frame(height: 14)
                        }
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 5)
                        .background {
                            if p.isHighlighter {
                                HighlighterPillBackground(
                                    color: p.accent,
                                    isActive: isSelected,
                                    isDark: theme.preferredColorScheme == .dark,
                                    rotation: isSelected ? -1.1 : -0.6,
                                    underlineThickness: 2.8
                                )
                            } else {
                                RoundedRectangle(cornerRadius: 11, style: .continuous)
                                    .fill(isSelected ? p.accent : p.cardFill)
                            }
                        }
                        .overlay {
                            if !p.isHighlighter {
                                RoundedRectangle(cornerRadius: 11, style: .continuous)
                                    .stroke(
                                        isSelected ? p.accent : (isToday ? p.accent.opacity(0.75) : p.cardBorder),
                                        lineWidth: isToday && !isSelected ? 1.4 : 0.9
                                    )
                            } else if isToday && !isSelected {
                                HighlighterStroke()
                                    .stroke(p.accent.highlighterDarkened(factor: 0.58).opacity(0.75), lineWidth: 1.2)
                                    .rotationEffect(.degrees(-0.6))
                            }
                        }

                        if hasUnseenChange {
                            Text("New")
                                .font(theme.uiFont(size: 8.5, weight: .bold))
                                .foregroundStyle(.white)
                                .padding(.horizontal, 5)
                                .padding(.vertical, 1.5)
                                .background(Capsule().fill(Color.orange))
                                .offset(x: 4, y: -6)
                        }
                    }
                    .scaleEffect(p.isHighlighter && isSelected ? 1.03 : 1.0)
                }
                .buttonStyle(.plain)
            }
        }
    }

    // MARK: - Actions

    private func loadWeek(_ week: EdtWeekOption, showToast: Bool) async {
        await appState.refreshTimetable(
            mondayIso: week.mondayIso,
            sundayIso: week.sundayIso,
            showToast: showToast,
            silentIfCached: !showToast
        )
    }

    private func loadWeek(offset: Int, showToast: Bool) async {
        guard let week = weeks.first(where: { $0.offsetFromCurrent == offset }) else { return }
        await loadWeek(week, showToast: showToast)
    }

    private func jumpToToday() {
        let todayIso = EdtDateHelper.isoString(from: EdtDateHelper.initialSelectedDay())
        isSyncingWeekAndDay = true
        withAnimation(.spring(response: 0.32, dampingFraction: 0.86)) {
            selectedWeekOffset = 0
            selectedDayIso = todayIso
        }
        isSyncingWeekAndDay = false
        if appState.timetableByWeek[activeWeek.mondayIso] == nil {
            Task { await loadWeek(activeWeek, showToast: false) }
        }
    }
}

// MARK: - Page individuelle d'une journée (ScrollView vertical indépendant)

private struct EdtDayPageView: View {
    let pagedDay: EdtPagedDay
    @ObservedObject var appState: AppState
    let theme: NotEdThemeID
    let isDark: Bool
    let onRetry: () -> Void
    let onRefresh: () async -> Void

    var body: some View {
        let p = theme.palette
        let weekSlots = appState.timetableByWeek[pagedDay.mondayIso] ?? []
        let daySlots = weekSlots.filter { $0.startDate.hasPrefix(pagedDay.iso) }
        let isLoadingWeek = appState.loadingTimetableWeeks.contains(pagedDay.mondayIso)

        ScrollView {
            VStack(spacing: 10) {
                if isLoadingWeek && weekSlots.isEmpty {
                    VStack(spacing: 10) {
                        ProgressView()
                        Text("Chargement de l’emploi du temps…")
                            .font(theme.uiFont(size: 13))
                            .foregroundStyle(p.muted)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 42)
                    .notEdCard(theme: theme)
                } else if let error = appState.timetableError, weekSlots.isEmpty {
                    VStack(spacing: 10) {
                        Image(systemName: "wifi.slash")
                            .font(.system(size: 24))
                            .foregroundStyle(Color.orange)
                        Text(error)
                            .font(theme.uiFont(size: 13))
                            .foregroundStyle(p.muted)
                            .multilineTextAlignment(.center)
                        Button(action: onRetry) {
                            Text("Réessayer")
                                .font(theme.uiFont(size: 12.5, weight: .semibold))
                                .foregroundStyle(p.accent)
                                .padding(.horizontal, 14)
                                .padding(.vertical, 6)
                                .background(Capsule().fill(p.accentSoft))
                        }
                        .buttonStyle(.plain)

                        ReportProblemButton(context: "edt_error", errorMessage: error)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 32)
                    .padding(.horizontal, 16)
                    .notEdCard(theme: theme)
                } else if daySlots.isEmpty {
                    VStack(spacing: 8) {
                        Image(systemName: "sun.max")
                            .font(.system(size: 28, weight: .light))
                            .foregroundStyle(p.muted.opacity(0.75))
                        Text("Aucun cours ce jour-là.")
                            .font(theme.uiFont(size: 13.5, weight: .medium))
                            .foregroundStyle(p.muted)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 38)
                    .notEdCard(theme: theme)
                } else {
                    let blocks = EdtDateHelper.splitIntoSessionBlocks(daySlots)
                    ForEach(Array(blocks.enumerated()), id: \.offset) { blockIdx, block in
                        if blockIdx > 0, let gap = block.gapMinutesBefore {
                            HStack(spacing: 8) {
                                EdtDashedLine(color: p.cardBorder)
                                HStack(spacing: 4) {
                                    Image(systemName: gap >= 60 ? "fork.knife" : "clock")
                                        .font(.system(size: 10, weight: .semibold))
                                    Text(EdtDateHelper.formattedBreakLabel(minutes: gap, isLong: true))
                                        .font(theme.uiFont(size: 11, weight: .semibold))
                                }
                                .foregroundStyle(p.muted)
                                .padding(.horizontal, 10)
                                .padding(.vertical, 3.5)
                                .background(Capsule().fill(p.cardFill.opacity(0.9)))
                                .overlay(Capsule().stroke(p.cardBorder, lineWidth: 0.8))
                                EdtDashedLine(color: p.cardBorder)
                            }
                            .padding(.vertical, 2)
                        }

                        VStack(spacing: 0) {
                            ForEach(Array(block.slots.enumerated()), id: \.element.id) { idx, slot in
                                if idx > 0 {
                                    let prevEnd = block.slots[..<idx].compactMap { EdtDateHelper.minutesOfDay(from: $0.endDate) }.max()
                                    let currStart = EdtDateHelper.minutesOfDay(from: slot.startDate)
                                    let gap = (prevEnd != nil && currStart != nil) ? (currStart! - prevEnd!) : 0

                                    if gap >= 10 {
                                        HStack(spacing: 6) {
                                            EdtDashedLine(color: p.muted.opacity(0.32))
                                            Text(EdtDateHelper.formattedBreakLabel(minutes: gap, isLong: false))
                                                .font(theme.uiFont(size: 10, weight: .semibold))
                                                .foregroundStyle(p.muted)
                                                .fixedSize()
                                            EdtDashedLine(color: p.muted.opacity(0.32))
                                        }
                                        .padding(.leading, 52)
                                        .padding(.vertical, 7)
                                    } else {
                                        Divider()
                                            .overlay(p.cardBorder.opacity(0.55))
                                            .padding(.leading, 52)
                                    }
                                }
                                EdtCourseRow(
                                    slot: slot,
                                    diff: appState.timetableDiffsBySlotId[slot.id],
                                    homeworkInfo: EdtDateHelper.homeworkIndicator(for: slot, homeworkPayload: appState.homeworkPayload),
                                    appState: appState,
                                    theme: theme,
                                    isDark: isDark
                                )
                            }
                        }
                        .padding(.horizontal, 12)
                        .padding(.vertical, 6)
                        .notEdCard(theme: theme)
                    }
                }

                Color.clear.frame(height: 120)
            }
            .padding(.horizontal, 16)
            .padding(.top, 2)
        }
        .refreshable {
            await onRefresh()
        }
    }
}

// MARK: - Ligne de cours / événement

private struct EdtCourseRow: View {
    let slot: TimetableSlot
    let diff: TimetableSlotDiff?
    let homeworkInfo: (hasHomework: Bool, hasEval: Bool)
    @ObservedObject var appState: AppState
    let theme: NotEdThemeID
    let isDark: Bool

    var body: some View {
        let p = theme.palette
        let upperType = slot.typeCours.uppercased()
        let isPermanent = upperType.contains("PERMANENCE")
        let isHolidayOrEvent = upperType.contains("CONGE")
            || upperType.contains("FERIE")
            || upperType.contains("VACANCE")
            || upperType.contains("EVENEMENT")
            || upperType.contains("SORTIE")
            || upperType.contains("REUNION")
            || upperType.contains("CONSEIL")
            || (slot.subjectCode.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                && slot.teacherName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                && slot.room.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)

        let displayName = EdtDateHelper.resolveDisplayName(for: slot, isHolidayOrEvent: isHolidayOrEvent)
        let subjectColor: Color = slot.isCancelled
            ? p.accent
            : ((isPermanent || isHolidayOrEvent) ? p.muted : appState.subjectColor(forCode: slot.subjectCode, name: displayName).color)
        let subjectIcon = appState.subjectIcon(forCode: slot.subjectCode, name: displayName)
        let startTime = EdtDateHelper.hhmm(from: slot.startDate)
        let endTime = EdtDateHelper.hhmm(from: slot.endDate)
        let roomChanged = slot.isModified || diff?.previousRoom != nil
        let formattedRoom = EdtDateHelper.formattedRoom(slot.room)
        let formattedPrevRoom = diff?.previousRoom.map(EdtDateHelper.formattedRoom)

        HStack(alignment: .center, spacing: 9) {
            VStack(alignment: .trailing, spacing: 1) {
                Text(startTime)
                    .font(theme.numberFont(size: 11.5, weight: .bold))
                    .foregroundStyle(slot.isCancelled ? p.muted : p.text)
                    .lineLimit(1)
                    .fixedSize()
                Text(endTime)
                    .font(theme.numberFont(size: 10, weight: .medium))
                    .foregroundStyle(p.muted)
                    .lineLimit(1)
                    .fixedSize()
            }
            .frame(width: 44, alignment: .trailing)

            RoundedRectangle(cornerRadius: 2, style: .continuous)
                .fill(isHolidayOrEvent ? Color.orange.opacity(0.75) : subjectColor)
                .frame(width: 3, height: 34)

            VStack(alignment: .leading, spacing: 3) {
                if isHolidayOrEvent {
                    HStack(spacing: 6) {
                        Image(systemName: upperType.contains("CONGE") || upperType.contains("VACANCE") ? "sun.max.fill" : "calendar.badge.exclamationmark")
                            .font(.system(size: 12.5, weight: .semibold))
                            .foregroundStyle(Color.orange)
                        Text(displayName)
                            .font(theme.uiFont(size: 13, weight: .bold))
                            .foregroundStyle(p.text)
                            .lineLimit(2)
                    }
                } else {
                    HStack(spacing: 5) {
                        if isPermanent {
                            Text(displayName)
                                .font(theme.uiFont(size: 12.5, weight: .semibold))
                                .foregroundStyle(p.muted)
                                .lineLimit(1)
                        } else {
                            SubjectPillBadge(
                                label: displayName,
                                icon: subjectIcon,
                                color: subjectColor,
                                pillMode: .iconAndText,
                                theme: theme,
                                isSelected: false,
                                isDark: isDark,
                                compact: true,
                                allowTruncation: true
                            )
                        }

                        if slot.isCancelled {
                            badge("Annulé", bg: p.isHighlighter ? Color.red.opacity(0.80) : p.accent, fg: .white)
                        } else {
                            if homeworkInfo.hasEval {
                                badge(
                                    "Éval.",
                                    bg: p.isHighlighter ? Color.highlighterEvalYellow.opacity(0.95) : p.accent.opacity(isDark ? 0.25 : 0.13),
                                    fg: p.isHighlighter ? Color.highlighterEvalInk : p.accent,
                                    border: p.isHighlighter ? .clear : p.accent.opacity(0.45),
                                    systemImage: "graduationcap.fill"
                                )
                            } else if homeworkInfo.hasHomework {
                                badge("Devoir", bg: Color(red: 0.118, green: 0.227, blue: 0.541).opacity(isDark ? 0.25 : 0.10), fg: Color(red: 0.118, green: 0.227, blue: 0.541))
                            }

                            if roomChanged {
                                badge(
                                    "Modifié",
                                    bg: p.isHighlighter ? Color(red: 0.976, green: 0.659, blue: 0.831).opacity(0.78) : Color.orange.opacity(isDark ? 0.25 : 0.15),
                                    fg: p.isHighlighter ? Color(red: 0.514, green: 0.094, blue: 0.263) : Color.orange,
                                    border: p.isHighlighter ? .clear : Color.orange.opacity(0.45)
                                )
                            }
                        }
                    }

                    if let prevRoom = formattedPrevRoom {
                        Text("\(slot.teacherName.isEmpty ? "" : "\(slot.teacherName) · ")\(prevRoom) → \(formattedRoom)")
                            .font(theme.uiFont(size: 11))
                            .foregroundStyle(Color.orange)
                            .lineLimit(1)
                    } else if !slot.teacherName.isEmpty {
                        Text(slot.teacherName)
                            .font(theme.uiFont(size: 11))
                            .foregroundStyle(p.muted)
                            .lineLimit(1)
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)

            if !formattedRoom.isEmpty {
                Text(formattedRoom)
                    .font(theme.uiFont(size: 11.5, weight: .bold))
                    .foregroundStyle(slot.isCancelled ? p.muted : (roomChanged ? Color.orange : p.text))
                    .strikethrough(slot.isCancelled)
                    .lineLimit(1)
                    .fixedSize()
            }
        }
        .padding(.vertical, 8)
        .opacity(slot.isCancelled ? 0.62 : 1.0)
    }

    private func badge(_ text: String, bg: Color, fg: Color, border: Color = .clear, systemImage: String? = nil) -> some View {
        let isHl = theme.palette.isHighlighter
        return HStack(spacing: 3) {
            if let systemImage {
                Image(systemName: systemImage)
                    .font(.system(size: 9.5, weight: .bold))
            }
            Text(text)
                .font(theme.uiFont(size: 9.5, weight: .bold))
                .lineLimit(1)
        }
        .foregroundStyle(fg)
        .padding(.horizontal, isHl ? 6.5 : 5.5)
        .padding(.vertical, isHl ? 2 : 1.5)
        .background {
            if isHl {
                HighlighterStroke()
                    .fill(bg)
                    .rotationEffect(.degrees(-1.0))
            } else {
                Capsule().fill(bg)
            }
        }
        .overlay {
            if !isHl {
                Capsule().stroke(border, lineWidth: 0.8)
            }
        }
        .fixedSize()
    }
}

// MARK: - Helpers purs (dates, pauses, salles, liens devoirs)

private enum EdtDateHelper {
    private static let genericEventLabels: Set<String> = [
        "EVENEMENT", "CONGE", "CONGES", "FERIE", "VACANCE", "VACANCES", "COURS", "AUTRE"
    ]

    private static let isoFormatter: DateFormatter = {
        let df = DateFormatter()
        df.locale = Locale(identifier: "en_US_POSIX")
        df.dateFormat = "yyyy-MM-dd"
        return df
    }()

    private static let shortMonthFormatter: DateFormatter = {
        let df = DateFormatter()
        df.locale = Locale(identifier: "fr_FR")
        df.dateFormat = "d MMM"
        return df
    }()

    private static let dayNumFormatter: DateFormatter = {
        let df = DateFormatter()
        df.locale = Locale(identifier: "fr_FR")
        df.dateFormat = "d"
        return df
    }()

    private static let weekdayShortFormatter: DateFormatter = {
        let df = DateFormatter()
        df.locale = Locale(identifier: "fr_FR")
        df.dateFormat = "EEE"
        return df
    }()

    private static let fullDayFormatter: DateFormatter = {
        let df = DateFormatter()
        df.locale = Locale(identifier: "fr_FR")
        df.dateFormat = "EEEE d MMMM"
        return df
    }()

    static func isoString(from date: Date) -> String {
        isoFormatter.string(from: date)
    }

    static func dayNumber(_ date: Date) -> String {
        dayNumFormatter.string(from: date)
    }

    static func shortWeekday(_ date: Date) -> String {
        let raw = weekdayShortFormatter.string(from: date).replacingOccurrences(of: ".", with: "")
        return raw.prefix(1).uppercased() + raw.dropFirst()
    }

    static func fullDayLabel(_ iso: String) -> String {
        guard let date = isoFormatter.date(from: iso) else { return iso }
        let cal = Calendar.current
        if cal.isDateInToday(date) { return "Aujourd’hui" }
        if cal.isDateInTomorrow(date) { return "Demain" }
        if cal.isDateInYesterday(date) { return "Hier" }
        let s = fullDayFormatter.string(from: date)
        return s.prefix(1).uppercased() + s.dropFirst()
    }

    static func initialSelectedDay() -> Date {
        let cal = Calendar.current
        let today = cal.startOfDay(for: Date())
        let wd = cal.component(.weekday, from: today)
        if wd == 1 { return cal.date(byAdding: .day, value: 1, to: today) ?? today }
        if wd == 7 { return cal.date(byAdding: .day, value: 2, to: today) ?? today }
        return today
    }

    static func mondayOfWeek(containing date: Date) -> Date {
        var cal = Calendar(identifier: .iso8601)
        cal.firstWeekday = 2
        let start = cal.startOfDay(for: date)
        let weekday = cal.component(.weekday, from: start)
        let daysFromMonday = (weekday + 5) % 7
        return cal.date(byAdding: .day, value: -daysFromMonday, to: start) ?? start
    }

    static func buildWeeks() -> [EdtWeekOption] {
        let cal = Calendar(identifier: .iso8601)
        let baseMonday = mondayOfWeek(containing: initialSelectedDay())

        return (-8...12).compactMap { offset in
            guard let monday = cal.date(byAdding: .day, value: offset * 7, to: baseMonday),
                  let friday = cal.date(byAdding: .day, value: 4, to: monday),
                  let sunday = cal.date(byAdding: .day, value: 6, to: monday) else {
                return nil
            }
            let days = (0...5).compactMap { cal.date(byAdding: .day, value: $0, to: monday) }
            let isoWeekNum = cal.component(.weekOfYear, from: monday)
            let label = "Sem. \(isoWeekNum)"
            let monDay = cal.component(.day, from: monday)
            let friText = shortMonthFormatter.string(from: friday)
            let monMonth = cal.component(.month, from: monday)
            let friMonth = cal.component(.month, from: friday)
            let rangeLabel = monMonth == friMonth
                ? "\(monDay)–\(friText)"
                : "\(shortMonthFormatter.string(from: monday))–\(friText)"

            return EdtWeekOption(
                offsetFromCurrent: offset,
                monday: monday,
                mondayIso: isoString(from: monday),
                sundayIso: isoString(from: sunday),
                isoWeekNumber: isoWeekNum,
                label: label,
                rangeLabel: rangeLabel,
                dayDates: days
            )
        }
    }

    static func hasSaturdaySlots(_ slots: [TimetableSlot]) -> Bool {
        slots.contains { slot in
            let iso = String(slot.startDate.prefix(10))
            guard let d = isoFormatter.date(from: iso) else { return false }
            return Calendar.current.component(.weekday, from: d) == 7
        }
    }

    static func splitIntoSessionBlocks(_ slots: [TimetableSlot]) -> [EdtSessionBlock] {
        guard !slots.isEmpty else { return [] }
        let sorted = slots.sorted { $0.startDate < $1.startDate }

        let hasAllDayEvent = sorted.contains { slot in
            let upper = slot.typeCours.uppercased()
            if upper.contains("CONGE") || upper.contains("VACANCE") || upper.contains("FERIE") {
                return true
            }
            if let s = minutesOfDay(from: slot.startDate), let e = minutesOfDay(from: slot.endDate) {
                return (e - s) >= 360
            }
            return false
        }
        if hasAllDayEvent {
            return [EdtSessionBlock(slots: sorted, gapMinutesBefore: nil)]
        }

        var rawBlocks: [[TimetableSlot]] = []
        var current: [TimetableSlot] = []
        var maxEndSoFar: Int? = nil

        for slot in sorted {
            let start = minutesOfDay(from: slot.startDate)
            let end = minutesOfDay(from: slot.endDate)
            if let prevMaxEnd = maxEndSoFar, let currStart = start, (currStart - prevMaxEnd) >= 30, !current.isEmpty {
                rawBlocks.append(current)
                current = [slot]
                maxEndSoFar = end
            } else {
                current.append(slot)
                if let end {
                    maxEndSoFar = max(maxEndSoFar ?? end, end)
                }
            }
        }
        if !current.isEmpty {
            rawBlocks.append(current)
        }

        return rawBlocks.enumerated().map { idx, blockSlots in
            guard idx > 0 else { return EdtSessionBlock(slots: blockSlots, gapMinutesBefore: nil) }
            let prevEnd = rawBlocks[idx - 1].compactMap { minutesOfDay(from: $0.endDate) }.max()
            let nextStart = blockSlots.compactMap { minutesOfDay(from: $0.startDate) }.min()
            let gap = (prevEnd != nil && nextStart != nil) ? (nextStart! - prevEnd!) : nil
            return EdtSessionBlock(slots: blockSlots, gapMinutesBefore: gap)
        }
    }

    static func minutesOfDay(from raw: String) -> Int? {
        let parts = raw.split(separator: " ")
        guard parts.count >= 2 else { return nil }
        let timeParts = parts[1].split(separator: ":")
        guard timeParts.count >= 2,
              let h = Int(timeParts[0]),
              let m = Int(timeParts[1]) else { return nil }
        return h * 60 + m
    }

    static func formattedBreakLabel(minutes: Int, isLong: Bool) -> String {
        let prefix = isLong ? "Pause" : "Récré"
        if minutes >= 60 {
            let h = minutes / 60
            let rem = minutes % 60
            return rem == 0 ? "\(prefix) · \(h)h" : "\(prefix) · \(h)h\(String(format: "%02d", rem))"
        }
        return "\(prefix) · \(minutes) min"
    }

    static func hhmm(from raw: String) -> String {
        let parts = raw.split(separator: " ")
        guard parts.count >= 2 else { return "" }
        return String(parts[1].prefix(5))
    }

    static func formattedRoom(_ raw: String) -> String {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return "" }
        let lower = trimmed.folding(options: [.diacriticInsensitive, .caseInsensitive], locale: Locale(identifier: "fr_FR"))
        let alreadyPrefixed = lower.hasPrefix("salle")
            || lower.hasPrefix("s.")
            || lower.hasPrefix("s ")
            || lower.hasPrefix("labo")
            || lower.hasPrefix("gym")
            || lower.hasPrefix("cdi")
            || lower.hasPrefix("amphi")
            || lower.hasPrefix("atelier")
            || lower.hasPrefix("piscine")
            || lower.hasPrefix("stade")
            || lower.hasPrefix("cour")
            || lower.hasPrefix("foyer")
            || lower.hasPrefix("ext")
        return alreadyPrefixed ? trimmed : "Salle \(trimmed)"
    }

    static func resolveDisplayName(for slot: TimetableSlot, isHolidayOrEvent: Bool) -> String {
        let candidates = [slot.text, slot.subjectName, slot.typeCours]
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
        let meaningful = candidates.first { candidate in
            let norm = candidate
                .folding(options: [.diacriticInsensitive, .caseInsensitive], locale: Locale(identifier: "fr_FR"))
                .uppercased()
            return !genericEventLabels.contains(norm)
        }
        return meaningful ?? (isHolidayOrEvent ? "Événement" : (candidates.first ?? "Cours"))
    }

    static func homeworkIndicator(for slot: TimetableSlot, homeworkPayload: HomeworkPayload?) -> (hasHomework: Bool, hasEval: Bool) {
        let dayIso = String(slot.startDate.prefix(10))
        guard let day = homeworkPayload?.days.first(where: { $0.date == dayIso }) else {
            return (false, false)
        }
        let matching = day.entries.filter { entry in
            entry.hasHomework && !slot.subjectCode.isEmpty && entry.subjectCode.caseInsensitiveCompare(slot.subjectCode) == .orderedSame
        }
        let hasHw = !matching.isEmpty
        let hasEval = matching.contains {
            $0.isEvaluation || !EvaluationKeywordDetector.shared.findMatches(text: $0.homeworkText).isEmpty
        }
        return (hasHw, hasEval)
    }

    static func dayHasEvaluation(iso: String, homeworkPayload: HomeworkPayload?) -> Bool {
        guard let day = homeworkPayload?.days.first(where: { $0.date == iso }) else { return false }
        return day.entries.contains {
            $0.hasHomework && ($0.isEvaluation || !EvaluationKeywordDetector.shared.findMatches(text: $0.homeworkText).isEmpty)
        }
    }
}

// MARK: - Composants visuels auxiliaires

private struct EdtDashedLine: View {
    let color: Color

    var body: some View {
        Rectangle()
            .fill(.clear)
            .frame(maxWidth: .infinity, maxHeight: 1)
            .overlay {
                GeometryReader { geo in
                    Path { path in
                        path.move(to: CGPoint(x: 0, y: geo.size.height / 2))
                        path.addLine(to: CGPoint(x: geo.size.width, y: geo.size.height / 2))
                    }
                    .stroke(color, style: StrokeStyle(lineWidth: 1, dash: [3.5, 3]))
                }
            }
    }
}

private struct EdtSyncToastView: View {
    @ObservedObject var appState: AppState
    let theme: NotEdThemeID

    var body: some View {
        let p = theme.palette
        let green = Color(red: 0.086, green: 0.639, blue: 0.290)

        Group {
            if let feedback = appState.timetableSyncFeedback {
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
                            .foregroundStyle(Color.orange)
                        Text("Hors ligne")
                            .foregroundStyle(Color.orange)
                    }
                }
                .font(theme.uiFont(size: 12, weight: .semibold))
                .lineLimit(1)
                .padding(.horizontal, 14)
                .padding(.vertical, 8)
                .background(.ultraThinMaterial, in: Capsule())
                .overlay(Capsule().stroke(p.cardBorder, lineWidth: 0.8))
                .shadow(color: .black.opacity(0.14), radius: 10, y: 4)
                .allowsHitTesting(false)
                .transition(.move(edge: .top).combined(with: .opacity))
            }
        }
        .animation(.snappy(duration: 0.22), value: appState.timetableSyncFeedback)
    }
}

private struct EdtGlassCarouselSurface: ViewModifier {
    let borderColor: Color

    func body(content: Content) -> some View {
        if #available(iOS 26.0, *) {
            content.glassEffect(.regular, in: Capsule())
        } else {
            content
                .background(.ultraThinMaterial, in: Capsule())
                .overlay(Capsule().stroke(borderColor, lineWidth: 0.9))
        }
    }
}

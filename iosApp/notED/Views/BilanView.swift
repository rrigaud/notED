import SwiftUI
import NotEdShared

struct BilanView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.horizontalSizeClass) private var sizeClass

    var body: some View {
        let theme = appState.activeTheme
        let p = theme.palette

        NavigationStack {
            VStack(spacing: 0) {
                SharedHeaderView(appState: appState, showPeriodBar: true)

                ScrollView {
                    if let summary = appState.currentSummary {
                        let isWide = sizeClass == .regular

                        Group {
                            if isWide {
                                HStack(alignment: .top, spacing: 16) {
                                    mainSummaryCard(summary: summary, theme: theme)
                                    latestGradesSection(theme: theme)
                                }
                            } else {
                                VStack(spacing: 16) {
                                    mainSummaryCard(summary: summary, theme: theme)
                                    latestGradesSection(theme: theme)
                                }
                            }
                        }
                        .padding(.horizontal, 16)
                        .padding(.bottom, 24)
                    } else if appState.isLoading {
                        ProgressView("Chargement des notes…")
                            .padding(.top, 60)
                    } else {
                        Text("Aucune note disponible pour cette période.")
                            .foregroundStyle(p.muted)
                            .padding(.top, 60)
                    }
                }
                .refreshable {
                    await appState.refreshNotes()
                }
            }
            .background {
                ThemeBackgroundView(theme: theme)
            }
            .toolbar(.hidden, for: .navigationBar)
        }
    }

    private func mainSummaryCard(summary: PeriodSummary, theme: NotEdThemeID) -> some View {
        let p = theme.palette
        return VStack(spacing: 8) {
            RadarChartView(summary: summary, theme: theme)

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
                EvolutionChartView(points: summary.evolution, theme: theme, height: 122)
            }

            if appState.shouldShowPeriodHistogram {
                Divider().overlay(p.cardBorder)
                PeriodHistogramView(
                    entries: appState.periodComparisonBars,
                    selectedPeriodCode: appState.selectedPeriodCode,
                    theme: theme
                )
            }
        }
        .padding(14)
        .notEdCard(theme: theme)
    }

    private func latestGradesSection(theme: NotEdThemeID) -> some View {
        let allGrades = appState.chronologicalGrades
        let isAnnual = appState.selectedPeriodCode == AverageCalculator.shared.ANNUAL_PERIOD_CODE

        return VStack(alignment: .leading, spacing: 10) {
            NotEdSectionTitle(title: "Notes", theme: theme)

            LazyVStack(spacing: 10) {
                ForEach(Array(allGrades.enumerated()), id: \.element.id) { index, grade in
                    let previousPeriod = index > 0 ? allGrades[index - 1].periodCode : nil
                    if isAnnual && grade.periodCode != previousPeriod && !grade.periodShortLabel.isEmpty {
                        PeriodDividerView(label: grade.periodShortLabel, theme: theme)
                    }
                    Button {
                        appState.openGradeInSubjects(subjectCode: grade.subjectCode, gradeId: grade.id)
                    } label: {
                        TwoLineGradeCard(grade: grade, theme: theme)
                    }
                    .buttonStyle(.plain)
                }
            }
        }
    }
}

struct TwoLineGradeCard: View {
    let grade: ComputedGrade
    let theme: NotEdThemeID

    var body: some View {
        let p = theme.palette
        let isNonCounted = grade.isHiddenNonCounted
        let showsNoBar = grade.isExcludedStatus || grade.valueOn20 == nil
        VStack(alignment: .leading, spacing: 4) {
            // Ligne 1 : Matière (coef X) à gauche · badge éventuel + date à droite
            HStack(alignment: .firstTextBaseline, spacing: 6) {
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
            let rawVal = GradeParser.shared.parseNumber(raw: grade.rawValue)?.doubleValue ?? (grade.valueOn20?.doubleValue ?? 0)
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
                size: .normal,
                isAverage: false,
                theme: theme
            )
        }
    }
}

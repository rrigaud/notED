import SwiftUI
import NotEdShared

struct BilanView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.horizontalSizeClass) private var sizeClass

    var body: some View {
        let theme = appState.activeTheme
        let p = theme.palette

        NavigationStack {
            ZStack {
                ThemeBackgroundView(theme: theme)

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
            }
            .toolbar(.hidden, for: .navigationBar)
        }
    }

    private func mainSummaryCard(summary: PeriodSummary, theme: NotEdThemeID) -> some View {
        let p = theme.palette
        return VStack(spacing: 10) {
            RadarChartView(summary: summary, theme: theme)

            if summary.evolution.count >= 2 {
                Divider().overlay(p.cardBorder)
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
        let p = theme.palette
        let allGrades = appState.chronologicalGrades
        let latestThree = Array(allGrades.prefix(3))

        return VStack(alignment: .leading, spacing: 10) {
            NotEdSectionTitle(title: "Dernières notes", theme: theme)

            ForEach(latestThree, id: \.id) { grade in
                TwoLineGradeCard(grade: grade, theme: theme)
            }

            if !allGrades.isEmpty {
                NavigationLink {
                    AllGradesView()
                } label: {
                    HStack(spacing: 6) {
                        Text("Voir toutes les notes (\(allGrades.count))")
                            .font(.system(size: 13, weight: .semibold))
                        Image(systemName: "arrow.right")
                            .font(.system(size: 12, weight: .semibold))
                    }
                    .foregroundStyle(p.accent)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 12)
                    .notEdCard(theme: theme)
                }
                .buttonStyle(.plain)
            }
        }
    }
}

struct TwoLineGradeCard: View {
    let grade: ComputedGrade
    let theme: NotEdThemeID

    var body: some View {
        let p = theme.palette
        VStack(alignment: .leading, spacing: 4) {
            // Ligne 1 : Matière (coef X) à gauche · date à droite
            HStack(alignment: .firstTextBaseline) {
                (Text(grade.subjectName).fontWeight(.semibold).foregroundStyle(p.text)
                 + Text(" (coef \(NumberFormatters.coef(grade.subjectCoefficient)))").foregroundStyle(p.muted))
                    .font(theme.uiFont(size: 13))
                    .lineLimit(1)
                Spacer(minLength: 8)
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
        .notEdCard(theme: theme)
    }

    @ViewBuilder
    private var gradeVisual: some View {
        let p = theme.palette
        if grade.isExcludedStatus {
            HStack {
                Text(grade.rawValue)
                    .font(.caption.bold())
                    .foregroundStyle(p.muted)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 4)
                    .background(Capsule().fill(p.barTrack))
                Spacer()
                Text("Non comptée")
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

struct AllGradesView: View {
    @EnvironmentObject private var appState: AppState

    var body: some View {
        let theme = appState.activeTheme
        let p = theme.palette
        let grades = appState.chronologicalGrades
        let isAnnual = appState.selectedPeriodCode == AverageCalculator.shared.ANNUAL_PERIOD_CODE

        ZStack {
            ThemeBackgroundView(theme: theme)

            ScrollView {
                LazyVStack(spacing: 10) {
                    ForEach(Array(grades.enumerated()), id: \.element.id) { index, grade in
                        let previousPeriod = index > 0 ? grades[index - 1].periodCode : nil
                        if isAnnual && grade.periodCode != previousPeriod && !grade.periodShortLabel.isEmpty {
                            PeriodDividerView(label: grade.periodShortLabel, theme: theme)
                        }
                        TwoLineGradeCard(grade: grade, theme: theme)
                    }
                }
                .padding(16)
            }
        }
        .navigationTitle("Toutes les notes")
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(.automatic, for: .navigationBar)
        .foregroundStyle(p.text)
    }
}

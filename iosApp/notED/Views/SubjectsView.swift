import SwiftUI
import NotEdShared

struct SubjectsView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.horizontalSizeClass) private var sizeClass
    @State private var selectedCode: String?

    var body: some View {
        let theme = appState.activeTheme

        if sizeClass == .regular {
            NavigationSplitView {
                ZStack {
                    ThemeBackgroundView(theme: theme)
                    VStack(spacing: 0) {
                        SharedHeaderView(appState: appState, showPeriodBar: true)
                        subjectsList(pushNavigation: false)
                    }
                }
                .toolbar(.hidden, for: .navigationBar)
            } detail: {
                if let summary = appState.currentSummary,
                   let subject = summary.subjects.first(where: { $0.code == selectedCode }) ?? summary.subjects.first {
                    SubjectDetailView(subject: subject, periodShortLabel: summary.shortLabel)
                } else {
                    Text("Sélectionne une matière")
                        .foregroundStyle(.secondary)
                }
            }
        } else {
            NavigationStack {
                ZStack {
                    ThemeBackgroundView(theme: theme)
                    VStack(spacing: 0) {
                        SharedHeaderView(appState: appState, showPeriodBar: true)
                        subjectsList(pushNavigation: true)
                    }
                }
                .toolbar(.hidden, for: .navigationBar)
            }
        }
    }

    private func subjectsList(pushNavigation: Bool) -> some View {
        let theme = appState.activeTheme
        let p = theme.palette
        let subjects = appState.currentSummary?.subjects ?? []
        let periodLabel = appState.currentSummary?.shortLabel ?? ""

        return ScrollView {
            LazyVStack(spacing: 10) {
                ForEach(subjects, id: \.code) { subject in
                    let card = subjectRowCard(subject: subject, theme: theme)
                    if pushNavigation {
                        NavigationLink {
                            SubjectDetailView(subject: subject, periodShortLabel: periodLabel)
                        } label: {
                            card
                        }
                        .buttonStyle(.plain)
                    } else {
                        Button {
                            selectedCode = subject.code
                        } label: {
                            card
                                .overlay(
                                    RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                                        .stroke(selectedCode == subject.code ? p.accent : .clear, lineWidth: 2)
                                )
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.bottom, 24)
        }
    }

    private func subjectRowCard(subject: ComputedSubject, theme: NotEdThemeID) -> some View {
        let p = theme.palette
        let visibleGrades = subject.grades.filter { appState.showNonSignificant || $0.isSignificant }
        return VStack(alignment: .leading, spacing: 2) {
            HStack(alignment: .firstTextBaseline) {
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
                    theme: theme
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
    let subject: ComputedSubject
    let periodShortLabel: String

    var body: some View {
        let theme = appState.activeTheme
        let p = theme.palette
        let isAnnual = appState.selectedPeriodCode == AverageCalculator.shared.ANNUAL_PERIOD_CODE
        let grades = subject.grades
            .filter { appState.showNonSignificant || $0.isSignificant }
            .sorted { ($0.date, $0.id) > ($1.date, $1.id) }
        let evolutionPoints = AverageCalculator.shared.computeSubjectEvolution(subject: subject)

        ZStack {
            ThemeBackgroundView(theme: theme)

            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    // Encart bilan : grande barre bulle BD + courbe de la matière
                    VStack(alignment: .leading, spacing: 8) {
                        HStack(alignment: .firstTextBaseline) {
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
                                theme: theme
                            )
                        }

                        if evolutionPoints.count >= 2 {
                            Divider().overlay(p.cardBorder)
                            NotEdSectionTitle(title: "Évolution de la moyenne", theme: theme)
                            EvolutionChartView(points: evolutionPoints, theme: theme, height: 118)
                        }
                    }
                    .padding(14)
                    .notEdCard(theme: theme)

                    // Évaluations
                    NotEdSectionTitle(title: "Évaluations", theme: theme)

                    ForEach(Array(grades.enumerated()), id: \.element.id) { index, grade in
                        let previousPeriod = index > 0 ? grades[index - 1].periodCode : nil
                        if isAnnual && grade.periodCode != previousPeriod && !grade.periodShortLabel.isEmpty {
                            PeriodDividerView(label: grade.periodShortLabel, theme: theme)
                        }
                        evaluationCard(grade: grade, theme: theme)
                    }
                }
                .padding(16)
                .padding(.bottom, 24)
            }
        }
        .navigationBarTitleDisplayMode(.inline)
    }

    private func evaluationCard(grade: ComputedGrade, theme: NotEdThemeID) -> some View {
        let p = theme.palette
        return VStack(alignment: .leading, spacing: 2) {
            HStack(alignment: .firstTextBaseline) {
                (Text(grade.title).fontWeight(.semibold).foregroundStyle(p.text)
                 + Text(" (coef \(NumberFormatters.coef(grade.coefficient)))").foregroundStyle(p.muted))
                    .font(theme.uiFont(size: 13))
                    .lineLimit(1)
                Spacer(minLength: 8)
                Text(NumberFormatters.shortDate(grade.date))
                    .font(.system(size: 12))
                    .foregroundStyle(p.muted)
            }

            if grade.isExcludedStatus {
                HStack {
                    Text(grade.rawValue)
                        .font(.caption.bold())
                        .foregroundStyle(p.muted)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 4)
                        .background(Capsule().fill(p.barTrack))
                    Spacer()
                    Text("Non comptée").font(.caption2).foregroundStyle(p.muted)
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
        .padding(.horizontal, 12)
        .padding(.vertical, 10)
        .notEdCard(theme: theme)
    }
}

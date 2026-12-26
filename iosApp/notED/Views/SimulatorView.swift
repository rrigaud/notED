import SwiftUI
import NotEdShared

private enum SimMode: String, CaseIterable {
    case simulate = "Simuler"
    case goal = "Atteindre"
}

struct SimulatorView: View {
    private static let coefficientSteps: [Double] = [0.25, 0.5, 0.75, 1.0, 2.0, 3.0, 4.0]

    @EnvironmentObject private var appState: AppState
    @EnvironmentObject private var storeKit: StoreKitManager
    @Environment(\.horizontalSizeClass) private var sizeClass
    @State private var mode: SimMode = .simulate

    var body: some View {
        let theme = appState.activeTheme
        let p = theme.palette
        let isLocked = !storeKit.isProUnlocked
        let isWide = sizeClass == .regular

        NavigationStack {
            VStack(spacing: 0) {
                SharedHeaderView(appState: appState, showPeriodBar: true)

                ScrollView {
                    VStack(spacing: 14) {
                        if isWide {
                            HStack(alignment: .top, spacing: 16) {
                                simulateCard(theme: theme, isLocked: isLocked)
                                goalCard(theme: theme, isLocked: isLocked)
                            }
                        } else {
                            // Sélecteur natif 2 modes
                            Picker("Mode", selection: $mode) {
                                ForEach(SimMode.allCases, id: \.self) { m in
                                    Text(m.rawValue).tag(m)
                                }
                            }
                            .pickerStyle(.segmented)
                            .labelsHidden()

                            Group {
                                if mode == .simulate {
                                    simulateCard(theme: theme, isLocked: isLocked)
                                } else {
                                    goalCard(theme: theme, isLocked: isLocked)
                                }
                            }
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.bottom, 24)
                }

                if isLocked {
                    VStack(spacing: 0) {
                        Divider().overlay(p.cardBorder)
                        ProFloatingBanner(
                            theme: theme,
                            priceLabel: storeKit.product?.displayPrice ?? "0,99 €",
                            isPending: storeKit.entitlementState == .pending,
                            isPurchasing: storeKit.isPurchasing
                        ) {
                            Task { await storeKit.purchasePro() }
                        }
                        .padding(.horizontal, 16)
                        .padding(.vertical, 10)
                    }
                }
            }
            .background {
                ThemeBackgroundView(theme: theme)
            }
            .toolbar(.hidden, for: .navigationBar)
        }
    }

    private func simulateCard(theme: NotEdThemeID, isLocked: Bool) -> some View {
        let p = theme.palette
        let subjects = appState.currentSummary?.subjects ?? []
        let comparison = appState.simulationComparison
        let simSubject = comparison?.simulated.subjects.first(where: { $0.code == appState.simSubjectCode })
        let subDelta = comparison?.subjectDeltas[appState.simSubjectCode]?.doubleValue ?? 0
        let genDelta = comparison?.generalAverageDelta?.doubleValue ?? 0

        return VStack(alignment: .leading, spacing: 14) {
            HStack {
                Text("SIMULER UNE NOTE")
                    .font(theme.uiFont(size: 12, weight: .semibold))
                    .foregroundStyle(p.muted)
                Spacer()
                if isLocked {
                    Text("PRO")
                        .font(theme.uiFont(size: 10, weight: .bold))
                        .foregroundStyle(p.accent)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(Capsule().fill(p.accentSoft))
                }
            }

            HStack(spacing: 10) {
                resultTile(
                    title: simSubject?.name ?? "Matière",
                    value: simSubject?.average?.doubleValue,
                    delta: subDelta,
                    highlighted: true,
                    theme: theme
                )
                resultTile(
                    title: "Générale",
                    value: comparison?.simulated.generalAverage?.doubleValue,
                    delta: genDelta,
                    highlighted: false,
                    theme: theme
                )
            }

            VStack(spacing: 12) {
                HStack {
                    Text("Matière")
                        .font(theme.uiFont(size: 15, weight: .regular))
                        .foregroundStyle(p.text)
                    Spacer()
                    Picker("Matière", selection: $appState.simSubjectCode) {
                        ForEach(subjects, id: \.code) { s in
                            Text(s.name).tag(s.code)
                        }
                    }
                    .tint(p.accent)
                }

                HStack {
                    Text("Barème")
                        .font(theme.uiFont(size: 15, weight: .regular))
                        .foregroundStyle(p.text)
                    Spacer()
                    Picker("Barème", selection: Binding(
                        get: { appState.simOutOf },
                        set: { scale in
                            let scaled = (appState.simValue / appState.simOutOf) * scale
                            let snapped = (scaled * 2.0).rounded() / 2.0
                            appState.simValue = min(scale, max(0, snapped))
                            appState.simOutOf = scale
                        }
                    )) {
                        Text("/ 5").tag(5.0)
                        Text("/ 10").tag(10.0)
                        Text("/ 20").tag(20.0)
                    }
                    .pickerStyle(.segmented)
                    .labelsHidden()
                    .frame(width: 165)
                }

                VStack(spacing: 4) {
                    HStack {
                        Text("Note imaginée")
                            .font(theme.uiFont(size: 15, weight: .regular))
                            .foregroundStyle(p.text)
                        Spacer()
                        Text("\(NumberFormatters.french(appState.simValue))/\(Int(appState.simOutOf))")
                            .font(theme.numberFont(size: 15, weight: .bold))
                            .foregroundStyle(p.text)
                    }
                    Slider(value: $appState.simValue, in: 0...appState.simOutOf, step: 0.5)
                        .tint(p.accent)
                }

                VStack(spacing: 4) {
                    HStack {
                        Text("Coefficient")
                            .font(theme.uiFont(size: 15, weight: .regular))
                            .foregroundStyle(p.text)
                        Spacer()
                        Text(NumberFormatters.coef(appState.simCoefficient))
                            .font(theme.numberFont(size: 15, weight: .bold))
                            .foregroundStyle(p.text)
                    }
                    Slider(
                        value: coefficientIndexBinding(for: $appState.simCoefficient),
                        in: 0...Double(Self.coefficientSteps.count - 1),
                        step: 1
                    )
                        .tint(p.accent)
                }
            }
        }
        .padding(14)
        .notEdCard(theme: theme)
        .opacity(isLocked ? 0.65 : 1)
        .allowsHitTesting(!isLocked)
    }

    private func goalCard(theme: NotEdThemeID, isLocked: Bool) -> some View {
        let p = theme.palette
        let subjects = appState.currentSummary?.subjects ?? []
        let result = appState.goalResult
        let selectedSubjectName = subjects.first(where: { $0.code == appState.goalSubjectCode })?.name ?? "Matière"

        return VStack(alignment: .leading, spacing: 14) {
            HStack {
                Text("CALCULATEUR D'OBJECTIF")
                    .font(theme.uiFont(size: 12, weight: .semibold))
                    .foregroundStyle(p.muted)
                Spacer()
                if isLocked {
                    Text("PRO")
                        .font(theme.uiFont(size: 10, weight: .bold))
                        .foregroundStyle(p.accent)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(Capsule().fill(p.accentSoft))
                }
            }

            Picker("Portée", selection: $appState.goalScope) {
                ForEach(GoalScope.allCases, id: \.self) { scope in
                    Text(scope.rawValue).tag(scope)
                }
            }
            .pickerStyle(.segmented)
            .labelsHidden()

            VStack(spacing: 4) {
                Text(appState.goalScope == .subject
                     ? "Objectif \(NumberFormatters.french2(appState.goalTarget)) en \(selectedSubjectName)"
                     : "Objectif \(NumberFormatters.french2(appState.goalTarget)) de générale via \(selectedSubjectName)")
                    .font(theme.uiFont(size: 12, weight: .regular))
                    .foregroundStyle(p.muted)
                Text(result?.message ?? "—")
                    .font(theme.numberFont(size: 17, weight: .bold))
                    .foregroundStyle(
                        (result?.isAchievable ?? true)
                            ? p.text
                            : (p.isHighlighter ? Color(red: 0.784, green: 0.100, blue: 0.100) : p.accent)
                    )
                    .multilineTextAlignment(.center)
            }
            .frame(maxWidth: .infinity)
            .padding(14)
            .background(RoundedRectangle(cornerRadius: 14).fill(p.accentSoft))

            VStack(spacing: 12) {
                HStack {
                    Text(appState.goalScope == .subject ? "Matière" : "Matière à booster")
                        .font(theme.uiFont(size: 15, weight: .regular))
                        .foregroundStyle(p.text)
                    Spacer()
                    Picker("Matière", selection: $appState.goalSubjectCode) {
                        ForEach(subjects, id: \.code) { s in
                            Text(s.name).tag(s.code)
                        }
                    }
                    .tint(p.accent)
                }

                VStack(spacing: 4) {
                    HStack {
                        Text("Moyenne cible")
                            .font(theme.uiFont(size: 15, weight: .regular))
                            .foregroundStyle(p.text)
                        Spacer()
                        Text(NumberFormatters.french2(appState.goalTarget))
                            .font(theme.numberFont(size: 15, weight: .bold))
                            .foregroundStyle(p.text)
                    }
                    Slider(value: $appState.goalTarget, in: 8...20, step: 0.25)
                        .tint(p.accent)
                }

                VStack(spacing: 4) {
                    HStack {
                        Text("Coefficient du devoir")
                            .font(theme.uiFont(size: 15, weight: .regular))
                            .foregroundStyle(p.text)
                        Spacer()
                        Text(NumberFormatters.coef(appState.goalCoefficient))
                            .font(theme.numberFont(size: 15, weight: .bold))
                            .foregroundStyle(p.text)
                    }
                    Slider(
                        value: coefficientIndexBinding(for: $appState.goalCoefficient),
                        in: 0...Double(Self.coefficientSteps.count - 1),
                        step: 1
                    )
                        .tint(p.accent)
                }
            }
        }
        .padding(14)
        .notEdCard(theme: theme)
        .opacity(isLocked ? 0.65 : 1)
        .allowsHitTesting(!isLocked)
    }

    private func coefficientIndexBinding(for binding: Binding<Double>) -> Binding<Double> {
        Binding<Double>(
            get: {
                let current = binding.wrappedValue
                let closestIndex = Self.coefficientSteps.enumerated().min(by: {
                    abs($0.element - current) < abs($1.element - current)
                })?.offset ?? 0
                return Double(closestIndex)
            },
            set: { newIndex in
                let idx = min(max(Int(newIndex.rounded()), 0), Self.coefficientSteps.count - 1)
                binding.wrappedValue = Self.coefficientSteps[idx]
            }
        )
    }

    private func resultTile(title: String, value: Double?, delta: Double, highlighted: Bool, theme: NotEdThemeID) -> some View {
        let p = theme.palette
        let positiveColor = Color(red: 0.086, green: 0.639, blue: 0.290)
        let negativeColor = p.isHighlighter ? Color(red: 0.784, green: 0.100, blue: 0.100) : p.accent
        return VStack(alignment: .leading, spacing: 3) {
            Text(title)
                .font(theme.uiFont(size: 12, weight: .regular))
                .foregroundStyle(p.muted)
                .lineLimit(1)
            Text(value.map { NumberFormatters.french2($0) } ?? "—")
                .font(theme.numberFont(size: 22, weight: .bold))
                .foregroundStyle(p.text)
            Text("\(delta >= 0 ? "+" : "")\(NumberFormatters.french2(delta)) pt")
                .font(theme.numberFont(size: 12, weight: .bold))
                .foregroundStyle(delta >= 0 ? positiveColor : negativeColor)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(12)
        .background(
            RoundedRectangle(cornerRadius: 14)
                .fill(highlighted ? p.accentSoft : p.barTrack.opacity(0.6))
        )
    }
}

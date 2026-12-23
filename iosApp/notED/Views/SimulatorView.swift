import SwiftUI
import NotEdShared

private enum SimMode: String, CaseIterable {
    case simulate = "Simuler une note"
    case goal = "Atteindre un objectif"
}

struct SimulatorView: View {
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
                            // Sélecteur 2 modes (toujours navigable même en gratuit pour découvrir !)
                            HStack(spacing: 2) {
                                ForEach(SimMode.allCases, id: \.self) { m in
                                    let active = mode == m
                                    Button {
                                        withAnimation(.snappy(duration: 0.2)) { mode = m }
                                    } label: {
                                        Text(m.rawValue)
                                            .font(.system(size: 13, weight: .semibold))
                                            .foregroundStyle(active ? p.onAccent : p.muted)
                                            .frame(maxWidth: .infinity)
                                            .padding(.vertical, 7)
                                            .background { if active { Capsule().fill(p.accent) } }
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                            .padding(3)
                            .background(Capsule().fill(p.cardFill))
                            .overlay(Capsule().stroke(p.cardBorder, lineWidth: 1))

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
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(p.muted)
                Spacer()
                if isLocked {
                    Text("PRO")
                        .font(.system(size: 10, weight: .bold))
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
                    Text("Matière").font(.subheadline)
                    Spacer()
                    Picker("Matière", selection: $appState.simSubjectCode) {
                        ForEach(subjects, id: \.code) { s in
                            Text(s.name).tag(s.code)
                        }
                    }
                    .tint(p.accent)
                }

                HStack {
                    Text("Barème").font(.subheadline)
                    Spacer()
                    HStack(spacing: 6) {
                        ForEach([10.0, 20.0], id: \.self) { scale in
                            let selected = appState.simOutOf == scale
                            Button {
                                appState.simValue = min(scale, (appState.simValue / appState.simOutOf) * scale)
                                appState.simOutOf = scale
                            } label: {
                                Text("/\(Int(scale))")
                                    .font(.caption.bold())
                                    .foregroundStyle(selected ? p.onAccent : p.text)
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 5)
                                    .background(Capsule().fill(selected ? p.accent : p.barTrack))
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }

                VStack(spacing: 4) {
                    HStack {
                        Text("Note imaginée").font(.subheadline)
                        Spacer()
                        Text("\(NumberFormatters.french(appState.simValue))/\(Int(appState.simOutOf))")
                            .font(.system(.subheadline, design: .monospaced).bold())
                    }
                    Slider(value: $appState.simValue, in: 0...appState.simOutOf, step: 0.5)
                        .tint(p.accent)
                }

                VStack(spacing: 4) {
                    HStack {
                        Text("Coefficient").font(.subheadline)
                        Spacer()
                        Text(NumberFormatters.coef(appState.simCoefficient))
                            .font(.system(.subheadline, design: .monospaced).bold())
                    }
                    Slider(value: $appState.simCoefficient, in: 0.5...4.0, step: 0.5)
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
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(p.muted)
                Spacer()
                if isLocked {
                    Text("PRO")
                        .font(.system(size: 10, weight: .bold))
                        .foregroundStyle(p.accent)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(Capsule().fill(p.accentSoft))
                }
            }

            HStack(spacing: 2) {
                ForEach(GoalScope.allCases, id: \.self) { scope in
                    let active = appState.goalScope == scope
                    Button {
                        appState.goalScope = scope
                    } label: {
                        Text(scope.rawValue)
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(active ? p.onAccent : p.muted)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 6)
                            .background { if active { Capsule().fill(p.accent) } }
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(3)
            .background(Capsule().fill(p.barTrack))

            VStack(spacing: 4) {
                Text(appState.goalScope == .subject
                     ? "Objectif \(NumberFormatters.french2(appState.goalTarget)) en \(selectedSubjectName)"
                     : "Objectif \(NumberFormatters.french2(appState.goalTarget)) de générale via \(selectedSubjectName)")
                    .font(.caption)
                    .foregroundStyle(p.muted)
                Text(result?.message ?? "—")
                    .font(theme.numberFont(size: 17, weight: .bold))
                    .foregroundStyle((result?.isAchievable ?? true) ? p.text : p.accent)
                    .multilineTextAlignment(.center)
            }
            .frame(maxWidth: .infinity)
            .padding(14)
            .background(RoundedRectangle(cornerRadius: 14).fill(p.accentSoft))

            VStack(spacing: 12) {
                HStack {
                    Text(appState.goalScope == .subject ? "Matière" : "Matière à booster")
                        .font(.subheadline)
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
                        Text("Moyenne cible").font(.subheadline)
                        Spacer()
                        Text(NumberFormatters.french2(appState.goalTarget))
                            .font(.system(.subheadline, design: .monospaced).bold())
                    }
                    Slider(value: $appState.goalTarget, in: 8...20, step: 0.25)
                        .tint(p.accent)
                }

                VStack(spacing: 4) {
                    HStack {
                        Text("Coefficient du devoir").font(.subheadline)
                        Spacer()
                        Text(NumberFormatters.coef(appState.goalCoefficient))
                            .font(.system(.subheadline, design: .monospaced).bold())
                    }
                    Slider(value: $appState.goalCoefficient, in: 0.5...4.0, step: 0.5)
                        .tint(p.accent)
                }
            }
        }
        .padding(14)
        .notEdCard(theme: theme)
        .opacity(isLocked ? 0.65 : 1)
        .allowsHitTesting(!isLocked)
    }

    private func resultTile(title: String, value: Double?, delta: Double, highlighted: Bool, theme: NotEdThemeID) -> some View {
        let p = theme.palette
        return VStack(alignment: .leading, spacing: 3) {
            Text(title)
                .font(.caption)
                .foregroundStyle(p.muted)
                .lineLimit(1)
            Text(value.map { NumberFormatters.french2($0) } ?? "—")
                .font(theme.numberFont(size: 22, weight: .bold))
                .foregroundStyle(p.text)
            Text("\(delta >= 0 ? "+" : "")\(NumberFormatters.french2(delta)) pt")
                .font(.caption.bold())
                .foregroundStyle(delta >= 0 ? Color.green : p.accent)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(12)
        .background(
            RoundedRectangle(cornerRadius: 14)
                .fill(highlighted ? p.accentSoft : p.barTrack.opacity(0.6))
        )
    }
}

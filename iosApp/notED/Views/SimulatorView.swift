import SwiftUI
import NotEdShared

private enum SimModeV3: String, CaseIterable, Identifiable {
    case have = "Si j'ai…"
    case want = "Si je veux…"
    var id: String { rawValue }
}

/// Page « Et si… » (UX v3 — Proposition A identique à Android) :
/// - Haut : Matière, Barème (`/ 5`, `/ 10`, `/ 20`), Coefficient (`0,2 · 0,25 · 0,5 · 1 · 2`, défaut `1`)
/// - Sélecteur : `Si j'ai…` | `Si je veux…`
/// - Gauche : Note de la matière (nom complet) · Flèche `→` / `←` · Droite : Moyenne matière (haut) / Moyenne générale (bas)
/// - Vert pour déjà fait & atteignable, rouge pour hors barème / impossible.
struct SimulatorView: View {
    private static let coefOptions: [Double] = [0.2, 0.25, 0.5, 1.0, 2.0]
    private static let simGreen = Color(red: 0.086, green: 0.639, blue: 0.290)
    private static let simRed = Color(red: 0.863, green: 0.149, blue: 0.149)

    @EnvironmentObject private var appState: AppState
    @EnvironmentObject private var storeKit: StoreKitManager
    @Environment(\.colorScheme) private var colorScheme
    @State private var mode: SimModeV3 = .have
    @State private var selectedCoef: Double = 1.0

    var body: some View {
        let theme = appState.activeTheme
        let p = theme.palette
        let isDark = (theme.preferredColorScheme ?? colorScheme) == .dark
        let isLocked = !appState.effectiveIsProUnlocked(storeKit: storeKit)
        let subjects = appState.sortedSubjects
        let activeSubjectCode = mode == .have ? appState.simSubjectCode : appState.goalSubjectCode
        let selectedSubject = subjects.first(where: { $0.code == activeSubjectCode }) ?? subjects.first
        let subjectLabel = selectedSubject?.name.isEmpty == false ? selectedSubject!.name : "Matière"

        NavigationStack {
            VStack(spacing: 0) {
                ScrollView {
                    VStack(alignment: .leading, spacing: 12) {
                        Text("Et si…")
                            .font(theme.uiFont(size: 22, weight: .bold))
                            .foregroundStyle(p.text)
                            .padding(.top, 8)
                            .padding(.horizontal, 2)

                        if subjects.isEmpty {
                            Text("Aucune matière disponible pour simuler.")
                                .font(theme.uiFont(size: 14))
                                .foregroundStyle(p.muted)
                        } else {
                            // 1. Encart Matière / Barème / Coefficient
                            simHelpBubble(
                                text: "Choisis la matière, le barème et le coefficient.",
                                theme: theme
                            )
                            VStack(spacing: 10) {
                                HStack {
                                    Text("Matière")
                                        .font(theme.uiFont(size: 13.5, weight: .semibold))
                                        .foregroundStyle(p.text)
                                    Spacer()
                                    Picker("Matière", selection: Binding(
                                        get: { selectedSubject?.code ?? "" },
                                        set: { code in
                                            appState.simSubjectCode = code
                                            appState.goalSubjectCode = code
                                        }
                                    )) {
                                        ForEach(subjects, id: \.code) { s in
                                            Text(s.name).tag(s.code)
                                        }
                                    }
                                    .tint(p.accent)
                                }

                                HStack {
                                    Text("Barème")
                                        .font(theme.uiFont(size: 13.5, weight: .semibold))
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
                                    .frame(width: 175)
                                }

                                VStack(alignment: .leading, spacing: 6) {
                                    Text("Coefficient")
                                        .font(theme.uiFont(size: 13.5, weight: .semibold))
                                        .foregroundStyle(p.text)
                                    Picker("Coefficient", selection: $selectedCoef) {
                                        ForEach(Self.coefOptions, id: \.self) { c in
                                            Text(NumberFormatters.coef(c)).tag(c)
                                        }
                                    }
                                    .pickerStyle(.segmented)
                                    .labelsHidden()
                                    .onChange(of: selectedCoef) { _, newCoef in
                                        appState.simCoefficient = newCoef
                                        appState.goalCoefficient = newCoef
                                    }
                                }
                            }
                            .padding(12)
                            .notEdCard(theme: theme)

                            // 2. Mode : « Si j'ai… » / « Si je veux… »
                            simHelpBubble(
                                text: mode == .have
                                    ? "Indique ta note imaginée à gauche pour voir les nouvelles moyennes à droite."
                                    : "Indique la moyenne visée à droite pour voir la note à obtenir à gauche.",
                                theme: theme
                            )
                            Picker("Mode", selection: $mode) {
                                ForEach(SimModeV3.allCases) { m in
                                    Text(m.rawValue).tag(m)
                                }
                            }
                            .pickerStyle(.segmented)
                            .labelsHidden()
                            .onChange(of: mode) { _, newMode in
                                if newMode == .want {
                                    let baseAvg = appState.goalScope == .general
                                        ? appState.currentSummary?.generalAverage?.doubleValue
                                        : selectedSubject?.average?.doubleValue
                                    if let baseAvg {
                                        appState.goalTarget = min(20, max(0, (baseAvg * 10.0).rounded() / 10.0))
                                    }
                                }
                            }

                            // 3. Deux encarts côte à côte reliés par une flèche directionnelle
                            let isHave = mode == .have
                            HStack(alignment: .center, spacing: 6) {
                                leftCard(
                                    subjectLabel: subjectLabel,
                                    isHave: isHave,
                                    theme: theme,
                                    isDark: isDark
                                )
                                .frame(maxWidth: .infinity, maxHeight: .infinity)

                                Image(systemName: isHave ? "arrow.right" : "arrow.left")
                                    .font(.system(size: 12, weight: .bold))
                                    .foregroundStyle(p.accent)
                                    .frame(width: 24, height: 24)
                                    .background(Circle().fill(p.cardFill))
                                    .overlay(Circle().stroke(p.cardBorder, lineWidth: 1))

                                rightCard(
                                    subjectLabel: subjectLabel,
                                    selectedSubject: selectedSubject,
                                    isHave: isHave,
                                    theme: theme,
                                    isDark: isDark
                                )
                                .frame(maxWidth: .infinity, maxHeight: .infinity)
                            }
                            .fixedSize(horizontal: false, vertical: true)

                            // 4. Bandeau de synthèse
                            summaryBanner(
                                subjectLabel: subjectLabel,
                                isHave: isHave,
                                theme: theme
                            )
                        }
                    }
                    .padding(.horizontal, 14)
                    .padding(.bottom, 24)
                    .opacity(isLocked ? 0.65 : 1)
                    .allowsHitTesting(!isLocked)
                }

                if isLocked {
                    VStack(spacing: 4) {
                        Divider().overlay(p.cardBorder)
                        ProFloatingBanner(
                            theme: theme,
                            priceLabel: storeKit.displayPrice,
                            isPending: storeKit.entitlementState == .pending,
                            isPurchasing: storeKit.isPurchasing
                        ) {
                            Task { await storeKit.purchasePro() }
                        }
                        .padding(.horizontal, 16)
                        .padding(.top, 10)
                        if let msg = storeKit.statusMessage {
                            Text(msg)
                                .font(theme.uiFont(size: 11.5))
                                .foregroundStyle(p.muted)
                                .multilineTextAlignment(.center)
                                .padding(.horizontal, 16)
                        }
                    }
                    .padding(.bottom, 10)
                }
            }
            .background {
                ThemeBackgroundView(theme: theme)
            }
            .onAppear {
                selectedCoef = 1.0
                appState.simCoefficient = 1.0
                appState.goalCoefficient = 1.0
                if let first = subjects.first {
                    if appState.simSubjectCode.isEmpty { appState.simSubjectCode = first.code }
                    if appState.goalSubjectCode.isEmpty { appState.goalSubjectCode = first.code }
                }
            }
            .toolbar(.hidden, for: .navigationBar)
        }
    }

    private func simHelpBubble(text: String, theme: NotEdThemeID) -> some View {
        let p = theme.palette
        return HStack(spacing: 7) {
            Image(systemName: "info.circle.fill")
                .font(.system(size: 13.5, weight: .semibold))
                .foregroundStyle(p.accent)
            Text(text)
                .font(theme.uiFont(size: 11.5, weight: .medium))
                .foregroundStyle(p.text)
                .fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 7)
        .background(
            RoundedRectangle(cornerRadius: 10, style: .continuous)
                .fill(p.accentSoft.opacity(0.75))
        )
    }

    private func leftCard(
        subjectLabel: String,
        isHave: Bool,
        theme: NotEdThemeID,
        isDark: Bool
    ) -> some View {
        let p = theme.palette
        let res = computedGoalResult()
        let statusColor: Color = {
            guard let res else { return p.muted }
            return (res.isAlreadyGuaranteed || res.isAchievable) ? Self.simGreen : Self.simRed
        }()

        return VStack(alignment: .leading, spacing: 8) {
            if isHave {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Note imaginée")
                        .font(theme.uiFont(size: 11.5, weight: .semibold))
                        .foregroundStyle(p.muted)
                        .lineLimit(1)
                    HStack(alignment: .lastTextBaseline, spacing: 2) {
                        Text(NumberFormatters.french(appState.simValue, maxDecimals: 1))
                            .font(theme.numberFont(size: 24, weight: .bold))
                            .foregroundStyle(p.text)
                        Text("/\(Int(appState.simOutOf))")
                            .font(theme.numberFont(size: 12, weight: .medium))
                            .foregroundStyle(p.muted)
                    }
                }
                Spacer(minLength: 0)
                Slider(value: $appState.simValue, in: 0...appState.simOutOf, step: 0.5)
                    .tint(p.accent)
            } else {
                VStack(alignment: .leading, spacing: 3) {
                    Text("Note à obtenir")
                        .font(theme.uiFont(size: 11.5, weight: .semibold))
                        .foregroundStyle(p.muted)
                        .lineLimit(1)

                    if let res {
                        if res.isAlreadyGuaranteed {
                            Text("Déjà fait")
                                .font(theme.uiFont(size: 20, weight: .bold))
                                .foregroundStyle(Self.simGreen)
                        } else {
                            HStack(alignment: .lastTextBaseline, spacing: 2) {
                                Text(NumberFormatters.french(res.requiredGrade, maxDecimals: 1))
                                    .font(theme.numberFont(size: 24, weight: .bold))
                                    .foregroundStyle(statusColor)
                                Text("/\(NumberFormatters.french(res.outOf, maxDecimals: 0))")
                                    .font(theme.numberFont(size: 12, weight: .medium))
                                    .foregroundStyle(p.muted)
                            }
                        }
                    } else {
                        Text("—")
                            .font(theme.numberFont(size: 24, weight: .bold))
                            .foregroundStyle(p.muted)
                    }
                }
                Spacer(minLength: 0)
                if let res {
                    let badgeLabel = res.isAlreadyGuaranteed ? "Même avec 0" : (res.isAchievable ? "Atteignable" : "Hors barème")
                    Text(badgeLabel)
                        .font(theme.uiFont(size: 10.5, weight: .bold))
                        .foregroundStyle(statusColor)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(Capsule().fill(statusColor.opacity(0.14)))
                        .lineLimit(1)
                }
            }
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 10)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .background(
            RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                .fill(isHave ? p.accentSoft.opacity(isDark ? 0.45 : 0.55) : p.cardFill)
        )
        .overlay(
            RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                .stroke(isHave ? p.accent.opacity(0.75) : p.cardBorder, lineWidth: isHave ? 1.5 : 1)
        )
    }

    private func rightCard(
        subjectLabel: String,
        selectedSubject: ComputedSubject?,
        isHave: Bool,
        theme: NotEdThemeID,
        isDark: Bool
    ) -> some View {
        let p = theme.palette
        let comparison = appState.simulationComparison
        let simSub = comparison?.simulated.subjects.first(where: { $0.code == appState.simSubjectCode })
        let subDelta = comparison?.subjectDeltas[appState.simSubjectCode]?.doubleValue ?? 0
        let genDelta = comparison?.generalAverageDelta?.doubleValue ?? 0

        return VStack(alignment: .leading, spacing: 6) {
            if isHave {
                avgDeltaBlock(
                    label: "Moy. \(subjectLabel)",
                    value: simSub?.average?.doubleValue,
                    delta: subDelta,
                    theme: theme
                )
                Divider().overlay(p.cardBorder.opacity(0.75))
                avgDeltaBlock(
                    label: "Moy. générale",
                    value: comparison?.simulated.generalAverage?.doubleValue,
                    delta: genDelta,
                    theme: theme
                )
            } else {
                let isSubj = appState.goalScope == .subject
                goalSliderBlock(
                    label: "Moy. \(subjectLabel)",
                    value: isSubj ? appState.goalTarget : (selectedSubject?.average?.doubleValue ?? appState.goalTarget),
                    isActive: isSubj,
                    theme: theme,
                    onSelect: {
                        appState.goalScope = .subject
                        if let avg = selectedSubject?.average?.doubleValue {
                            appState.goalTarget = min(20, max(0, (avg * 10.0).rounded() / 10.0))
                        }
                    }
                )
                Divider().overlay(p.cardBorder.opacity(0.75))
                goalSliderBlock(
                    label: "Moy. générale",
                    value: !isSubj ? appState.goalTarget : (appState.currentSummary?.generalAverage?.doubleValue ?? appState.goalTarget),
                    isActive: !isSubj,
                    theme: theme,
                    onSelect: {
                        appState.goalScope = .general
                        if let avg = appState.currentSummary?.generalAverage?.doubleValue {
                            appState.goalTarget = min(20, max(0, (avg * 10.0).rounded() / 10.0))
                        }
                    }
                )
            }
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 9)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
        .background(
            RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                .fill(!isHave ? p.accentSoft.opacity(isDark ? 0.45 : 0.55) : p.cardFill)
        )
        .overlay(
            RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                .stroke(!isHave ? p.accent.opacity(0.75) : p.cardBorder, lineWidth: !isHave ? 1.5 : 1)
        )
    }

    private func avgDeltaBlock(label: String, value: Double?, delta: Double, theme: NotEdThemeID) -> some View {
        let p = theme.palette
        let deltaColor: Color = delta > 0.004 ? Self.simGreen : (delta < -0.004 ? Self.simRed : p.muted)
        return VStack(alignment: .leading, spacing: 2) {
            Text(label)
                .font(theme.uiFont(size: 11, weight: .semibold))
                .foregroundStyle(p.muted)
                .lineLimit(1)
            HStack(alignment: .lastTextBaseline) {
                Text(value.map { NumberFormatters.french2($0) } ?? "—")
                    .font(theme.numberFont(size: 18, weight: .bold))
                    .foregroundStyle(p.text)
                Spacer()
                Text(NumberFormatters.signedGap(delta))
                    .font(theme.numberFont(size: 11.5, weight: .bold))
                    .foregroundStyle(deltaColor)
            }
        }
    }

    private func goalSliderBlock(
        label: String,
        value: Double,
        isActive: Bool,
        theme: NotEdThemeID,
        onSelect: @escaping () -> Void
    ) -> some View {
        let p = theme.palette
        return VStack(alignment: .leading, spacing: 2) {
            HStack {
                Text("\(isActive ? "●" : "○") \(label)")
                    .font(theme.uiFont(size: 11, weight: .semibold))
                    .foregroundStyle(isActive ? p.accent : p.muted)
                    .lineLimit(1)
                Spacer(minLength: 4)
                Text(NumberFormatters.french(value, maxDecimals: 1))
                    .font(theme.numberFont(size: 15.5, weight: .bold))
                    .foregroundStyle(p.text)
            }
            .contentShape(Rectangle())
            .onTapGesture(perform: onSelect)

            if isActive {
                Slider(value: $appState.goalTarget, in: 0...20, step: 0.1)
                    .tint(p.accent)
            }
        }
        .opacity(isActive ? 1.0 : 0.65)
    }

    @ViewBuilder
    private func summaryBanner(subjectLabel: String, isHave: Bool, theme: NotEdThemeID) -> some View {
        let p = theme.palette
        if isHave, let comparison = appState.simulationComparison {
            let subAvg = comparison.simulated.subjects.first(where: { $0.code == appState.simSubjectCode })?.average?.doubleValue
            let genDelta = comparison.generalAverageDelta?.doubleValue ?? 0
            let deltaColor: Color = genDelta > 0.004 ? Self.simGreen : (genDelta < -0.004 ? Self.simRed : p.muted)

            HStack(spacing: 8) {
                Text("Avec \(NumberFormatters.french(appState.simValue, maxDecimals: 1))/\(Int(appState.simOutOf)) (coef \(NumberFormatters.coef(selectedCoef))), \(subjectLabel) passe à \(subAvg.map { NumberFormatters.french2($0) } ?? "—").")
                    .font(theme.uiFont(size: 12, weight: .medium))
                    .foregroundStyle(p.text)
                    .frame(maxWidth: .infinity, alignment: .leading)
                Text("\(NumberFormatters.signedGap(genDelta)) gén.")
                    .font(theme.numberFont(size: 12, weight: .bold))
                    .foregroundStyle(deltaColor)
                    .fixedSize()
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 10)
            .notEdCard(theme: theme)
        } else if !isHave, let res = computedGoalResult() {
            let color: Color = (res.isAlreadyGuaranteed || res.isAchievable) ? Self.simGreen : Self.simRed
            Text(res.message)
                .font(theme.uiFont(size: 12, weight: .semibold))
                .foregroundStyle(color)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, 12)
                .padding(.vertical, 10)
                .notEdCard(theme: theme)
        }
    }

    private func computedGoalResult() -> TargetGradeResult? {
        guard let summary = appState.currentSummary else { return nil }
        switch appState.goalScope {
        case .subject:
            guard let subject = summary.subjects.first(where: { $0.code == appState.goalSubjectCode }) else { return nil }
            return TargetGradeCalculator.shared.calculateRequiredGrade(
                subject: subject,
                targetAverageOn20: appState.goalTarget,
                nextCoefficient: selectedCoef,
                outOf: appState.simOutOf
            )
        case .general:
            return TargetGradeCalculator.shared.calculateRequiredGradeForGeneralAverage(
                periodSummary: summary,
                subjectCode: appState.goalSubjectCode,
                targetGeneralAverageOn20: appState.goalTarget,
                nextCoefficient: selectedCoef,
                outOf: appState.simOutOf
            )
        }
    }
}

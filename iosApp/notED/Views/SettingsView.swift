import SwiftUI
import NotEdShared

struct SettingsView: View {
    @EnvironmentObject private var appState: AppState
    @EnvironmentObject private var storeKit: StoreKitManager
    @Environment(\.dismiss) private var dismiss
    @State private var openProDestination = false
    var isModal: Bool = false

    private var visiblePeriodsSummary: String {
        let labels = appState.allPeriodOptions
            .filter { appState.isPeriodVisible($0.code) }
            .map { $0.shortLabel.isEmpty ? $0.fullLabel : $0.shortLabel }
        return labels.isEmpty ? "Aucune" : labels.joined(separator: ", ")
    }

    var body: some View {
        let theme = appState.activeTheme
        let p = theme.palette

        NavigationStack {
            VStack(spacing: 0) {
                if isModal {
                    HStack {
                        Text("Réglages")
                            .font(theme.uiFont(size: 20, weight: .bold))
                            .foregroundStyle(p.text)
                        Spacer()
                        Button("OK") {
                            dismiss()
                        }
                        .font(theme.uiFont(size: 14, weight: .bold))
                        .foregroundStyle(p.onAccent)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 7)
                        .background(Capsule().fill(p.accent))
                    }
                    .padding(.horizontal, 16)
                    .padding(.top, 18)
                    .padding(.bottom, 12)
                } else {
                    SharedHeaderView(appState: appState, showPeriodBar: false)
                }

                ScrollView {
                    VStack(spacing: 14) {
                        navigationMenuCard(theme: theme)

                        proMenuCard(theme: theme)
                    }
                    .frame(maxWidth: 680)
                    .frame(maxWidth: .infinity)
                    .padding(.horizontal, 16)
                    .padding(.top, 4)
                    .padding(.bottom, 24)
                }
            }
            .background {
                ThemeBackgroundView(theme: theme)
            }
            .navigationDestination(isPresented: $openProDestination) {
                SettingsProSubpage()
                    .environmentObject(appState)
                    .environmentObject(storeKit)
            }
            .onAppear {
                if appState.openSettingsOnProPage {
                    appState.openSettingsOnProPage = false
                    openProDestination = true
                }
            }
            .onChange(of: appState.openSettingsOnProPage) { _, shouldOpen in
                if shouldOpen {
                    appState.openSettingsOnProPage = false
                    openProDestination = true
                }
            }
            .toolbar(.hidden, for: .navigationBar)
        }
        .tint(p.accent)
    }

    private func navigationMenuCard(theme: NotEdThemeID) -> some View {
        let p = theme.palette
        let subjectsCount = appState.sortedSubjects.count

        return VStack(spacing: 0) {
            NavigationLink {
                SettingsThemeSubpage()
                    .environmentObject(appState)
                    .environmentObject(storeKit)
            } label: {
                settingsNavRow(
                    icon: "paintpalette.fill",
                    title: "Thème",
                    subtitle: theme.displayName,
                    theme: theme
                ) {
                    Circle()
                        .fill(theme.swatchGradient)
                        .frame(width: 22, height: 22)
                        .overlay(Circle().stroke(Color.primary.opacity(0.14), lineWidth: 1))
                }
            }
            .buttonStyle(.plain)

            Divider().overlay(p.cardBorder).padding(.leading, 54)

            NavigationLink {
                SettingsDisplaySubpage()
                    .environmentObject(appState)
            } label: {
                settingsNavRow(
                    icon: "slider.horizontal.3",
                    title: "Affichage",
                    subtitle: "Notes non comptées, pastilles, A/B",
                    theme: theme
                ) { EmptyView() }
            }
            .buttonStyle(.plain)

            if subjectsCount > 0 {
                Divider().overlay(p.cardBorder).padding(.leading, 54)

                NavigationLink {
                    SettingsSubjectsSubpage()
                        .environmentObject(appState)
                } label: {
                    settingsNavRow(
                        icon: "books.vertical.fill",
                        title: "Matières",
                        subtitle: "\(subjectsCount) matières · Ordre, icônes et couleurs",
                        theme: theme
                    ) { EmptyView() }
                }
                .buttonStyle(.plain)
            }

            if !appState.allPeriodOptions.isEmpty {
                Divider().overlay(p.cardBorder).padding(.leading, 54)

                NavigationLink {
                    SettingsPeriodsSubpage()
                        .environmentObject(appState)
                } label: {
                    settingsNavRow(
                        icon: "calendar",
                        title: "Périodes",
                        subtitle: visiblePeriodsSummary,
                        theme: theme
                    ) { EmptyView() }
                }
                .buttonStyle(.plain)
            }

            Divider().overlay(p.cardBorder).padding(.leading, 54)

            NavigationLink {
                SettingsAdvancedSubpage()
                    .environmentObject(appState)
                    .environmentObject(storeKit)
            } label: {
                settingsNavRow(
                    icon: "gearshape.fill",
                    title: "Réglages avancés",
                    subtitle: "Compte, export et déconnexion",
                    theme: theme
                ) { EmptyView() }
            }
            .buttonStyle(.plain)

            Divider().overlay(p.cardBorder).padding(.leading, 54)

            NavigationLink {
                BugReportSheetView(context: "ios_settings", isEmbedded: true)
                    .environmentObject(appState)
            } label: {
                settingsNavRow(
                    icon: "bubble.left.and.exclamationmark.bubble.right.fill",
                    title: "Bug ou idée d'amélioration",
                    subtitle: "Envoi rapide et 100 % anonyme",
                    theme: theme
                ) { EmptyView() }
            }
            .buttonStyle(.plain)
        }
        .notEdCard(theme: theme)
    }

    private func settingsNavRow<Trailing: View>(
        icon: String,
        title: String,
        subtitle: String,
        theme: NotEdThemeID,
        @ViewBuilder trailing: () -> Trailing
    ) -> some View {
        let p = theme.palette
        return HStack(spacing: 12) {
            Image(systemName: icon)
                .font(.system(size: 14, weight: .semibold))
                .foregroundStyle(p.text)
                .frame(width: 30, height: 30)
                .background(
                    RoundedRectangle(cornerRadius: 8, style: .continuous)
                        .fill(p.barTrack.opacity(0.9))
                )

            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(theme.uiFont(size: 15, weight: .semibold))
                    .foregroundStyle(p.text)
                Text(subtitle)
                    .font(theme.uiFont(size: 12))
                    .foregroundStyle(p.muted)
                    .lineLimit(1)
            }

            Spacer(minLength: 6)

            trailing()

            Image(systemName: "chevron.right")
                .font(.system(size: 12, weight: .bold))
                .foregroundStyle(p.muted.opacity(0.75))
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 12)
        .contentShape(Rectangle())
    }

    private func proMenuCard(theme: NotEdThemeID) -> some View {
        let p = theme.palette
        let access = appState.proAccess(storeKit: storeKit)
        let price = storeKit.displayPrice
        let subtitle: String
        let badge: String
        switch access.state {
        case .purchased:
            subtitle = "Actif · Débloqué à vie"
            badge = "Actif"
        case .demo:
            subtitle = "Mode Démo · Tout débloqué"
            badge = "Démo"
        case .welcomeActive:
            let d = Int(access.daysRemaining)
            subtitle = d == 1 ? "Accès offert · 1 jour restant" : "Accès offert · \(d) jours restants"
            badge = "J-\(d)"
        case .expired:
            subtitle = "Période offerte terminée · Débloquer à vie"
            badge = price
        @unknown default:
            subtitle = "Débloquer à vie · \(price)"
            badge = price
        }

        return NavigationLink {
            SettingsProSubpage()
                .environmentObject(appState)
                .environmentObject(storeKit)
        } label: {
            settingsNavRow(
                icon: "star.fill",
                title: "Pack PRO",
                subtitle: subtitle,
                theme: theme
            ) {
                Text(badge)
                    .font(theme.uiFont(size: 11, weight: .bold))
                    .foregroundStyle(p.accent)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 3)
                    .background(Capsule().fill(p.accentSoft))
            }
        }
        .buttonStyle(.plain)
        .notEdCard(theme: theme)
        .overlay(
            RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                .stroke(p.accent.opacity(access.isUnlocked ? 0.55 : 0.35), lineWidth: 1.2)
        )
    }
}

// MARK: - Sous-page Affichage

private struct SettingsDisplaySubpage: View {
    @EnvironmentObject private var appState: AppState

    var body: some View {
        let theme = appState.activeTheme
        let p = theme.palette

        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                Toggle("Afficher les notes non comptées", isOn: $appState.showNonSignificant)
                    .font(theme.uiFont(size: 15))
                    .foregroundStyle(p.text)
                    .tint(p.accent)

                Divider().overlay(p.cardBorder)

                VStack(alignment: .leading, spacing: 8) {
                    Text("Affichage du filtre des Matières")
                        .font(theme.uiFont(size: 15))
                        .foregroundStyle(p.text)
                    Picker("Affichage du filtre des Matières", selection: $appState.subjectPillMode) {
                        ForEach(SubjectPillDisplayMode.allCases) { mode in
                            Text(mode.rawValue).tag(mode)
                        }
                    }
                    .pickerStyle(.segmented)
                    .labelsHidden()
                }

                Divider().overlay(p.cardBorder)

                VStack(alignment: .leading, spacing: 8) {
                    Text("Semaines A / B (emploi du temps)")
                        .font(theme.uiFont(size: 15))
                        .foregroundStyle(p.text)
                    Picker("Semaines A / B", selection: $appState.edtWeekParityMode) {
                        ForEach(EdtWeekParityMode.allCases) { mode in
                            Text(mode.rawValue).tag(mode)
                        }
                    }
                    .pickerStyle(.segmented)
                    .labelsHidden()
                }
            }
            .padding(14)
            .notEdCard(theme: theme)
            .frame(maxWidth: 680)
            .frame(maxWidth: .infinity)
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
        }
        .background { ThemeBackgroundView(theme: theme) }
        .navigationTitle("Affichage")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar(.visible, for: .navigationBar)
    }
}

// MARK: - Sous-page Pack PRO

private struct SettingsProSubpage: View {
    @EnvironmentObject private var appState: AppState
    @EnvironmentObject private var storeKit: StoreKitManager

    var body: some View {
        let theme = appState.activeTheme
        let p = theme.palette
        let access = appState.proAccess(storeKit: storeKit)
        let isPurchased = storeKit.isPurchasedPro
        let price = storeKit.displayPrice
        let headline: String
        let badge: String
        let description: String

        switch access.state {
        case .purchased:
            headline = "★ Pack PRO actif"
            badge = "À vie"
            description = "Merci ! L'EDT, les Messages, le simulateur « Et si… » et tous les thèmes créatifs sont débloqués à vie sur ton compte Apple."
        case .demo:
            headline = "★ Pack PRO (Mode Démo)"
            badge = "Démo"
            description = "En mode Démo, tout est débloqué pour tester. Sur un vrai compte, le Pack PRO est offert pendant 30 jours puis disponible à vie en paiement unique."
        case .welcomeActive:
            let d = Int(access.daysRemaining)
            headline = "★ Pack PRO offert (bienvenue)"
            badge = d == 1 ? "1 jour restant" : "\(d) jours restants"
            description = "Profite gratuitement de toute l'app pendant 30 jours à compter de ta première vraie connexion. Ensuite, tu pourras débloquer le Pack PRO à vie."
        case .expired:
            headline = "★ Pack PRO"
            badge = "\(price) · À vie"
            description = "Ta période de bienvenue offerte de 30 jours est terminée. Tes Notes et Devoirs restent gratuits à vie — débloque le Pack PRO en un paiement unique (sans abonnement)."
        @unknown default:
            headline = "★ Pack PRO"
            badge = "\(price) · À vie"
            description = "Débloque le Pack PRO en un paiement unique (sans abonnement)."
        }

        return ScrollView {
            VStack(spacing: 14) {
                VStack(alignment: .leading, spacing: 12) {
                    HStack(alignment: .center, spacing: 8) {
                        Text(headline)
                            .font(theme.uiFont(size: 17, weight: .bold))
                            .foregroundStyle(p.text)
                        Spacer()
                        Text(badge)
                            .font(theme.uiFont(size: 11, weight: .bold))
                            .foregroundStyle(p.accent)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 3)
                            .background(Capsule().fill(p.accentSoft))
                    }

                    Text(description)
                        .font(theme.uiFont(size: 13.5))
                        .foregroundStyle(p.muted)

                    Divider().overlay(p.cardBorder)

                    VStack(alignment: .leading, spacing: 6) {
                        Text("INCLUS DANS LE PACK PRO")
                            .font(theme.uiFont(size: 11, weight: .bold))
                            .foregroundStyle(p.accent)
                        proBullet("Emploi du temps, parité A / B & alertes « New »", theme: theme)
                        proBullet("Messages reçus, envoyés, dossiers & filtres", theme: theme)
                        proBullet("Simulateur & objectifs « Et si… »", theme: theme)
                        proBullet("4 thèmes créatifs (Surligneur, Shadow, Néon Bleu & Rose)", theme: theme)
                    }

                    Divider().overlay(p.cardBorder)

                    VStack(alignment: .leading, spacing: 6) {
                        Text("GRATUIT À VIE")
                            .font(theme.uiFont(size: 11, weight: .bold))
                            .foregroundStyle(p.muted)
                        proBullet("Notes, moyennes, courbes d'évolution & radar", theme: theme)
                        proBullet("Devoirs, contenus de séance & badges « New »", theme: theme)
                        proBullet("Thèmes notED & iOS (Auto / Clair / Sombre)", theme: theme)
                    }

                    if !isPurchased && StoreKitManager.paywallEnabled {
                        Button {
                            Task { await storeKit.purchasePro() }
                        } label: {
                            HStack(spacing: 8) {
                                if storeKit.isPurchasing {
                                    ProgressView().controlSize(.small).tint(p.onAccent)
                                }
                                Text("Débloquer le Pack PRO · \(price)")
                                    .font(theme.uiFont(size: 14.5, weight: .bold))
                            }
                            .foregroundStyle(p.onAccent)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 12)
                            .background(Capsule().fill(p.accent))
                        }
                        .buttonStyle(.plain)
                        .disabled(storeKit.isPurchasing)
                        .padding(.top, 4)
                    }

                    Divider().overlay(p.cardBorder)

                    HStack {
                        Text("Restaurer sur un nouvel appareil")
                            .font(theme.uiFont(size: 13))
                            .foregroundStyle(p.muted)
                        Spacer()
                        Button("Restaurer") {
                            Task { await storeKit.restorePurchases() }
                        }
                        .font(theme.uiFont(size: 13, weight: .bold))
                        .foregroundStyle(p.accent)
                    }

                    if let msg = storeKit.statusMessage {
                        Text(msg)
                            .font(theme.uiFont(size: 12))
                            .foregroundStyle(p.muted)
                    }
                }
                .padding(14)
                .notEdCard(theme: theme)
                .overlay(
                    RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                        .stroke(p.accent.opacity(access.isUnlocked ? 0.55 : 0.35), lineWidth: 1.2)
                )

                #if DEBUG
                VStack(alignment: .leading, spacing: 10) {
                    Text("DEBUG · SIMULATION BONUS 30 JOURS")
                        .font(theme.uiFont(size: 11, weight: .bold))
                        .foregroundStyle(p.muted)

                    Toggle("Simuler l'achat Pack PRO", isOn: $storeKit.debugSimulatedPurchase)
                        .font(theme.uiFont(size: 13.5, weight: .medium))
                        .foregroundStyle(p.text)
                        .tint(p.accent)

                    Button {
                        appState.debugSimulateThreeDaysLeft()
                    } label: {
                        Text("Simuler J-3 (rappel)")
                            .font(theme.uiFont(size: 13.5, weight: .semibold))
                            .foregroundStyle(p.accent)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 10)
                            .background(Capsule().fill(p.accentSoft))
                    }
                    .buttonStyle(.plain)

                    Button {
                        appState.debugSimulateWelcomeEnded()
                    } label: {
                        Text("Simuler J+31 (fin du mois offert)")
                            .font(theme.uiFont(size: 13.5, weight: .semibold))
                            .foregroundStyle(.white)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 10)
                            .background(Capsule().fill(Color.orange))
                    }
                    .buttonStyle(.plain)

                    Button {
                        storeKit.debugSimulatedPurchase = false
                        appState.debugResetWelcomeToDayZero()
                    } label: {
                        Text("Réinitialiser à J0 (nouvel utilisateur)")
                            .font(theme.uiFont(size: 13.5, weight: .semibold))
                            .foregroundStyle(p.text)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 10)
                            .background(Capsule().fill(p.barTrack))
                    }
                    .buttonStyle(.plain)
                }
                .padding(14)
                .notEdCard(theme: theme)
                #endif
            }
            .frame(maxWidth: 680)
            .frame(maxWidth: .infinity)
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
        }
        .background { ThemeBackgroundView(theme: theme) }
        .navigationTitle("Pack PRO")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar(.visible, for: .navigationBar)
    }

    private func proBullet(_ text: String, theme: NotEdThemeID) -> some View {
        let p = theme.palette
        return HStack(alignment: .top, spacing: 8) {
            Image(systemName: "checkmark.circle.fill")
                .font(.system(size: 12.5))
                .foregroundStyle(p.accent)
                .padding(.top, 2)
            Text(text)
                .font(theme.uiFont(size: 13))
                .foregroundStyle(p.text)
        }
    }
}

// MARK: - Sous-page Thème

private struct SettingsThemeSubpage: View {
    @EnvironmentObject private var appState: AppState
    @EnvironmentObject private var storeKit: StoreKitManager

    var body: some View {
        let theme = appState.activeTheme
        let p = theme.palette
        let effectivePro = appState.effectiveIsProUnlocked(storeKit: storeKit)

        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    NotEdSectionTitle(title: "CHOIX DU THÈME", theme: theme)
                    Spacer()
                    if !effectivePro {
                        Text("Aperçu 20s gratuit")
                            .font(theme.uiFont(size: 11))
                            .foregroundStyle(p.muted)
                    }
                }

                LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 10) {
                    ForEach(NotEdThemeID.allCases) { item in
                        let isSelected = appState.activeTheme == item
                        Button {
                            appState.selectTheme(item, isProUnlocked: effectivePro)
                        } label: {
                            VStack(alignment: .leading, spacing: 6) {
                                RoundedRectangle(cornerRadius: 10, style: .continuous)
                                    .fill(item.swatchGradient)
                                    .frame(height: 48)
                                    .overlay(
                                        RoundedRectangle(cornerRadius: 10, style: .continuous)
                                            .stroke(Color.primary.opacity(0.08), lineWidth: 1)
                                    )
                                HStack {
                                    Text(item.displayName)
                                        .font(theme.uiFont(size: 13, weight: .semibold))
                                        .foregroundStyle(p.text)
                                        .lineLimit(1)
                                    Spacer()
                                    if item.isPro && !effectivePro {
                                        Text("★")
                                            .font(theme.uiFont(size: 12))
                                            .foregroundStyle(p.accent)
                                    } else if isSelected {
                                        Image(systemName: "checkmark")
                                            .font(.caption.bold())
                                            .foregroundStyle(p.accent)
                                    }
                                }
                            }
                            .padding(8)
                            .background(
                                RoundedRectangle(cornerRadius: 14, style: .continuous)
                                    .fill(p.barTrack.opacity(0.35))
                            )
                            .overlay(
                                RoundedRectangle(cornerRadius: 14, style: .continuous)
                                    .stroke(isSelected ? p.accent : p.cardBorder, lineWidth: isSelected ? 2 : 1)
                            )
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .padding(14)
            .notEdCard(theme: theme)
            .frame(maxWidth: 680)
            .frame(maxWidth: .infinity)
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
        }
        .background { ThemeBackgroundView(theme: theme) }
        .navigationTitle("Thème")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar(.visible, for: .navigationBar)
    }
}

// MARK: - Sous-page Matières

private struct SettingsSubjectsSubpage: View {
    @EnvironmentObject private var appState: AppState
    @State private var stylePickerSubject: ComputedSubject?

    var body: some View {
        let theme = appState.activeTheme
        let p = theme.palette
        let subjects = appState.sortedSubjects

        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                Text("Touche une matière ou le crayon pour changer son icône ou sa couleur.")
                    .font(theme.uiFont(size: 12.5))
                    .foregroundStyle(p.muted)
                    .padding(.horizontal, 4)

                HStack(spacing: 8) {
                    Button {
                        withAnimation(.snappy(duration: 0.2)) {
                            appState.sortSubjectsAlphabetically()
                        }
                    } label: {
                        Text("Trier A-Z")
                            .font(theme.uiFont(size: 12.5, weight: .semibold))
                            .foregroundStyle(p.text)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 8)
                            .background(Capsule().fill(p.cardFill))
                            .overlay(Capsule().stroke(p.cardBorder, lineWidth: 1))
                    }
                    .buttonStyle(.plain)

                    Button {
                        withAnimation(.snappy(duration: 0.2)) {
                            appState.sortSubjectsByCoefficientDescending()
                        }
                    } label: {
                        Text("Trier par coefficient")
                            .font(theme.uiFont(size: 12.5, weight: .semibold))
                            .foregroundStyle(p.text)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 8)
                            .background(Capsule().fill(p.cardFill))
                            .overlay(Capsule().stroke(p.cardBorder, lineWidth: 1))
                    }
                    .buttonStyle(.plain)
                }

                VStack(spacing: 0) {
                    ForEach(Array(subjects.enumerated()), id: \.element.code) { index, subject in
                        if index > 0 {
                            Divider().overlay(p.cardBorder)
                        }
                        let icon = appState.subjectIcon(for: subject)
                        let subjectColor = appState.subjectColor(for: subject)

                        HStack(spacing: 10) {
                            // Toute la zone [icône + nom] ouvre le sélecteur de personnalisation
                            Button {
                                stylePickerSubject = subject
                            } label: {
                                HStack(spacing: 10) {
                                    SubjectIconGlyph(icon: icon, size: 14)
                                        .foregroundStyle(.white)
                                        .frame(width: 34, height: 34)
                                        .background(Circle().fill(subjectColor.color))
                                        .overlay(
                                            Circle()
                                                .stroke(Color.primary.opacity(0.12), lineWidth: 1)
                                        )

                                    VStack(alignment: .leading, spacing: 1) {
                                        Text(subject.name)
                                            .font(theme.uiFont(size: 14.5, weight: .medium))
                                            .foregroundStyle(p.text)
                                            .lineLimit(1)
                                        Text("coef \(NumberFormatters.coef(subject.coefficient))")
                                            .font(theme.uiFont(size: 11.5))
                                            .foregroundStyle(p.muted)
                                    }

                                    Spacer(minLength: 4)
                                }
                                .contentShape(Rectangle())
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel("Personnaliser \(subject.name)")

                            // Bouton crayon explicite pour modifier icône & couleur
                            Button {
                                stylePickerSubject = subject
                            } label: {
                                Image(systemName: "pencil")
                                    .font(.system(size: 12, weight: .bold))
                                    .foregroundStyle(p.text)
                                    .frame(width: 28, height: 28)
                                    .background(Circle().fill(p.barTrack.opacity(0.75)))
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel("Modifier \(subject.name)")

                            HStack(spacing: 4) {
                                Button {
                                    withAnimation(.snappy(duration: 0.2)) {
                                        appState.moveSubject(code: subject.code, direction: -1)
                                    }
                                } label: {
                                    Image(systemName: "arrow.up")
                                        .font(.system(size: 12, weight: .bold))
                                        .foregroundStyle(index == 0 ? p.muted.opacity(0.35) : p.text)
                                        .frame(width: 28, height: 28)
                                        .background(Circle().fill(p.barTrack.opacity(0.6)))
                                }
                                .buttonStyle(.plain)
                                .disabled(index == 0)

                                Button {
                                    withAnimation(.snappy(duration: 0.2)) {
                                        appState.moveSubject(code: subject.code, direction: 1)
                                    }
                                } label: {
                                    Image(systemName: "arrow.down")
                                        .font(.system(size: 12, weight: .bold))
                                        .foregroundStyle(index == subjects.count - 1 ? p.muted.opacity(0.35) : p.text)
                                        .frame(width: 28, height: 28)
                                        .background(Circle().fill(p.barTrack.opacity(0.6)))
                                }
                                .buttonStyle(.plain)
                                .disabled(index == subjects.count - 1)
                            }
                        }
                        .padding(.horizontal, 12)
                        .padding(.vertical, 10)
                    }
                }
                .notEdCard(theme: theme)
            }
            .frame(maxWidth: 680)
            .frame(maxWidth: .infinity)
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
        }
        .background { ThemeBackgroundView(theme: theme) }
        .navigationTitle("Matières")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar(.visible, for: .navigationBar)
        .sheet(item: Binding(
            get: { stylePickerSubject.map(IdentifiableSubjectBox.init) },
            set: { stylePickerSubject = $0?.subject }
        )) { box in
            SubjectStylePickerSheet(
                appState: appState,
                subject: box.subject,
                theme: theme
            ) {
                stylePickerSubject = nil
            }
            .presentationDetents([.fraction(0.68), .large])
            .presentationDragIndicator(.visible)
        }
    }
}

// MARK: - Sous-page Périodes

private struct SettingsPeriodsSubpage: View {
    @EnvironmentObject private var appState: AppState

    var body: some View {
        let theme = appState.activeTheme
        let p = theme.palette
        let visibleCount = appState.periodOptions.count

        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                ForEach(Array(appState.allPeriodOptions.enumerated()), id: \.element.id) { index, option in
                    if index > 0 {
                        Divider().overlay(p.cardBorder)
                    }
                    let isOn = appState.isPeriodVisible(option.code)
                    let isLastVisible = isOn && visibleCount <= 1
                    Toggle(isOn: Binding(
                        get: { isOn },
                        set: { appState.setPeriodVisible(option.code, visible: $0) }
                    )) {
                        (Text(option.fullLabel).foregroundStyle(p.text)
                         + (option.shortLabel != option.fullLabel && option.code != AverageCalculator.shared.ANNUAL_PERIOD_CODE
                            ? Text(" (\(option.shortLabel))").foregroundStyle(p.muted)
                            : Text("")))
                            .font(theme.uiFont(size: 15))
                            .lineLimit(1)
                    }
                    .tint(p.accent)
                    .disabled(isLastVisible)
                }
            }
            .padding(14)
            .notEdCard(theme: theme)
            .frame(maxWidth: 680)
            .frame(maxWidth: .infinity)
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
        }
        .background { ThemeBackgroundView(theme: theme) }
        .navigationTitle("Périodes (Afficher/cacher)")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar(.visible, for: .navigationBar)
    }
}

// MARK: - Sous-page Réglages avancés

private struct SettingsAdvancedSubpage: View {
    @EnvironmentObject private var appState: AppState
    @EnvironmentObject private var storeKit: StoreKitManager

    var body: some View {
        let theme = appState.activeTheme
        let p = theme.palette

        ScrollView {
            VStack(spacing: 14) {
                VStack(alignment: .leading, spacing: 10) {
                    Text("COMPTE & CONNEXION")
                        .font(theme.uiFont(size: 12, weight: .semibold))
                        .foregroundStyle(p.muted)
                    HStack(alignment: .center, spacing: 8) {
                        Text("Compte connecté")
                        Spacer()
                        Text(appState.accountName.isEmpty ? (appState.selectedStudent?.fullName ?? "—") : appState.accountName)
                            .fontWeight(.semibold)
                            .multilineTextAlignment(.trailing)
                        Text(appState.isFamilyAccount ? "Parent" : "Élève")
                            .font(theme.uiFont(size: 10, weight: .semibold))
                            .foregroundStyle(p.accent)
                            .padding(.horizontal, 7)
                            .padding(.vertical, 2)
                            .background(Capsule().fill(p.accentSoft))
                    }
                    .font(theme.uiFont(size: 13.5))
                    if appState.isFamilyAccount && !appState.students.isEmpty {
                        Divider().overlay(p.cardBorder)
                        HStack(alignment: .top, spacing: 8) {
                            Text(appState.students.count > 1 ? "Élèves" : "Élève")
                            Spacer()
                            Text(appState.students.map(\.fullName).joined(separator: ", "))
                                .fontWeight(.semibold)
                                .multilineTextAlignment(.trailing)
                        }
                        .font(theme.uiFont(size: 13.5))
                    }
                    Divider().overlay(p.cardBorder)
                    HStack {
                        Text("Identifiants & jetons QCM")
                        Spacer()
                        Text("Keychain chiffré")
                            .foregroundStyle(p.muted)
                    }
                    .font(theme.uiFont(size: 13.5))
                    Divider().overlay(p.cardBorder)
                    if let synced = appState.lastSyncedAt {
                        HStack {
                            Text("Dernière synchro")
                            Spacer()
                            Text(synced, style: .time)
                                .foregroundStyle(p.muted)
                        }
                        .font(theme.uiFont(size: 13.5))
                        Divider().overlay(p.cardBorder)
                    }
                    Button("Se déconnecter") {
                        appState.logout()
                    }
                    .font(theme.uiFont(size: 13.5, weight: .semibold))
                    .foregroundStyle(p.accent)
                    if !storeKit.isProUnlocked {
                        Divider().overlay(p.cardBorder)
                        Button("Restaurer mon Pack Pro (déjà acheté)") {
                            Task { await storeKit.restorePurchases() }
                        }
                        .font(theme.uiFont(size: 13.5))
                        .foregroundStyle(p.text)
                    }
                    if let msg = storeKit.statusMessage {
                        Text(msg)
                            .font(theme.uiFont(size: 12))
                            .foregroundStyle(p.muted)
                    }
                }
                .padding(14)
                .notEdCard(theme: theme)

                VStack(alignment: .leading, spacing: 10) {
                    Text("IMPORT / EXPORT")
                        .font(theme.uiFont(size: 12, weight: .semibold))
                        .foregroundStyle(p.muted)
                    Button("Exporter le JSON brut anonymisé") {
                        appState.prepareAnonymizedExport()
                    }
                    .font(theme.uiFont(size: 13.5))
                    .foregroundStyle(p.accent)

                    if let json = appState.exportedAnonymizedJson {
                        ShareLink(item: json) {
                            Label("Partager le JSON anonymisé", systemImage: "square.and.arrow.up")
                                .font(theme.uiFont(size: 13.5, weight: .semibold))
                                .foregroundStyle(p.accent)
                        }
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(14)
                .notEdCard(theme: theme)
            }
            .frame(maxWidth: 680)
            .frame(maxWidth: .infinity)
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
        }
        .background { ThemeBackgroundView(theme: theme) }
        .navigationTitle("Réglages avancés")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar(.visible, for: .navigationBar)
    }
}

private struct IdentifiableSubjectBox: Identifiable {
    let subject: ComputedSubject
    var id: String { subject.code }
}

private struct SubjectStylePickerSheet: View {
    private enum PickerTab: String, CaseIterable {
        case symbols = "Icône"
        case emojis = "Emoji"
    }

    @ObservedObject var appState: AppState
    let subject: ComputedSubject
    let theme: NotEdThemeID
    let onDone: () -> Void

    @State private var tab: PickerTab = .symbols

    var body: some View {
        let p = theme.palette
        let selectedIcon = appState.subjectIcon(for: subject)
        let selectedColor = appState.subjectColor(for: subject)

        VStack(spacing: 14) {
            // En-tête : aperçu en direct + nom + bouton OK
            HStack(spacing: 12) {
                SubjectIconGlyph(icon: selectedIcon, size: 22)
                    .foregroundStyle(.white)
                    .frame(width: 48, height: 48)
                    .background(Circle().fill(selectedColor.color))
                    .shadow(color: selectedColor.color.opacity(0.32), radius: 6, y: 2)
                    .animation(.snappy(duration: 0.18), value: selectedColor.id)

                Text(subject.name)
                    .font(theme.uiFont(size: 16, weight: .bold))
                    .foregroundStyle(p.text)
                    .lineLimit(2)

                Spacer(minLength: 4)

                Button("OK", action: onDone)
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(p.onAccent)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 7)
                    .background(Capsule().fill(p.accent))
            }
            .padding(.horizontal, 16)
            .padding(.top, 18)

            // Palette de 20 couleurs (2 lignes de 10, toutes visibles sans scroller)
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 6), count: 10), spacing: 8) {
                ForEach(SubjectIconCatalog.palette) { item in
                    let isSelected = item.id == selectedColor.id
                    Button {
                        withAnimation(.snappy(duration: 0.16)) {
                            appState.setSubjectColor(code: subject.code, colorId: item.id)
                        }
                    } label: {
                        Circle()
                            .fill(item.color)
                            .frame(width: 26, height: 26)
                            .overlay {
                                if isSelected {
                                    Image(systemName: "checkmark")
                                        .font(.system(size: 11, weight: .bold))
                                        .foregroundStyle(.white)
                                }
                            }
                            .overlay(
                                Circle().stroke(isSelected ? p.text : Color.primary.opacity(0.10), lineWidth: isSelected ? 2 : 1)
                            )
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(item.name)
                }
            }
            .padding(.horizontal, 16)

            Divider().overlay(p.cardBorder)
                .padding(.horizontal, 16)

            // Sélecteur natif Icône | Emoji
            Picker("Type", selection: $tab) {
                ForEach(PickerTab.allCases, id: \.self) { t in
                    Text(t.rawValue).tag(t)
                }
            }
            .pickerStyle(.segmented)
            .labelsHidden()
            .padding(.horizontal, 16)

            // Grille d'icônes ou d'emojis (mise à jour immédiate sans fermer la feuille)
            ScrollView {
                if tab == .symbols {
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 10), count: 4), spacing: 12) {
                        ForEach(SubjectIconCatalog.symbols) { entry in
                            let choice = SubjectIconChoice.symbol(entry.key)
                            let isCurrent = selectedIcon == choice
                            Button {
                                withAnimation(.snappy(duration: 0.16)) {
                                    appState.setSubjectIcon(code: subject.code, icon: choice)
                                }
                            } label: {
                                VStack(spacing: 5) {
                                    SubjectIconGlyph(icon: choice, size: 18)
                                        .foregroundStyle(isCurrent ? .white : p.text)
                                        .frame(width: 44, height: 44)
                                        .background(
                                            Circle().fill(isCurrent ? selectedColor.color : p.barTrack.opacity(0.65))
                                        )
                                    Text(entry.label)
                                        .font(.system(size: 10))
                                        .foregroundStyle(p.muted)
                                        .lineLimit(1)
                                }
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.bottom, 24)
                } else {
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 10), count: 6), spacing: 12) {
                        ForEach(SubjectIconCatalog.emojis, id: \.self) { emoji in
                            let choice = SubjectIconChoice.emoji(emoji)
                            let isCurrent = selectedIcon == choice
                            Button {
                                withAnimation(.snappy(duration: 0.16)) {
                                    appState.setSubjectIcon(code: subject.code, icon: choice)
                                }
                            } label: {
                                Text(emoji)
                                    .font(.system(size: 24))
                                    .frame(width: 44, height: 44)
                                    .background(
                                        Circle().fill(isCurrent ? selectedColor.color.opacity(0.28) : p.barTrack.opacity(0.45))
                                    )
                                    .overlay(
                                        Circle().stroke(isCurrent ? selectedColor.color : .clear, lineWidth: 2)
                                    )
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.bottom, 12)
                }
            }

            Button {
                withAnimation(.snappy(duration: 0.16)) {
                    appState.resetSubjectStyle(code: subject.code)
                }
            } label: {
                Text("Réinitialiser par défaut")
                    .font(theme.uiFont(size: 13.5, weight: .semibold))
                    .foregroundStyle(p.muted)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 10)
                    .background(Capsule().fill(p.cardFill))
                    .overlay(Capsule().stroke(p.cardBorder, lineWidth: 1))
            }
            .buttonStyle(.plain)
            .padding(.horizontal, 16)
            .padding(.bottom, 18)
        }
        .onAppear {
            if case .emoji = appState.subjectIcon(for: subject) {
                tab = .emojis
            }
        }
    }
}

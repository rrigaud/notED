import SwiftUI
import NotEdShared

struct RootView: View {
    @EnvironmentObject private var appState: AppState
    @EnvironmentObject private var storeKit: StoreKitManager
    @Environment(\.colorScheme) private var colorScheme

    private var isCurrentDark: Bool {
        (appState.activeTheme.preferredColorScheme ?? colorScheme) == .dark
    }

    var body: some View {
        ZStack {
            if appState.isAuthenticated {
                mainInterface
                    .transition(.opacity)
            } else {
                LoginView()
                    .transition(.opacity)
            }
        }
        .preferredColorScheme(appState.activeTheme.preferredColorScheme)
        .modifier(OptionalThemeFontModifier(font: appState.activeTheme.uiBaseFont))
        .animation(.easeInOut(duration: 0.25), value: appState.isAuthenticated)
        .onAppear {
            applyWindowColorScheme(appState.activeTheme.preferredColorScheme)
        }
        .onChange(of: appState.activeTheme) { _, newTheme in
            applyWindowColorScheme(newTheme.preferredColorScheme)
        }
        .onChange(of: storeKit.isPurchasedPro) { _, _ in
            let unlocked = appState.effectiveIsProUnlocked(storeKit: storeKit)
            if storeKit.isPurchasedPro {
                appState.commitPreviewedThemeAsPermanent()
            } else {
                appState.enforceThemeEntitlement(isProUnlocked: unlocked)
            }
        }
        .onChange(of: appState.proAccessRevision) { _, _ in
            appState.enforceThemeEntitlement(isProUnlocked: appState.effectiveIsProUnlocked(storeKit: storeKit))
        }
        .onChange(of: appState.isDemoMode) { _, _ in
            appState.enforceThemeEntitlement(isProUnlocked: appState.effectiveIsProUnlocked(storeKit: storeKit))
        }
        .onAppear {
            appState.enforceThemeEntitlement(isProUnlocked: appState.effectiveIsProUnlocked(storeKit: storeKit))
            appState.checkAndPresentWelcomeOverlayIfNeeded(storeKit: storeKit)
        }
        .onChange(of: appState.isAuthenticated) { _, authed in
            if authed {
                appState.checkAndPresentWelcomeOverlayIfNeeded(storeKit: storeKit)
            }
        }
        .onChange(of: appState.activeChallenge == nil) { _, noChallenge in
            if noChallenge {
                appState.checkAndPresentWelcomeOverlayIfNeeded(storeKit: storeKit)
            }
        }
    }

    /// Force explicitement `overrideUserInterfaceStyle` sur la fenêtre et les feuilles modales
    /// présentées afin que le retour vers `iOS (Auto)` (`nil` -> `.unspecified`) mette à jour
    /// instantanément les fonds et couleurs système sans devoir fermer les Réglages.
    private func applyWindowColorScheme(_ scheme: ColorScheme?) {
        let style: UIUserInterfaceStyle
        switch scheme {
        case .light: style = .light
        case .dark: style = .dark
        case nil: style = .unspecified
        @unknown default: style = .unspecified
        }
        func apply(to vc: UIViewController?) {
            guard let vc else { return }
            vc.overrideUserInterfaceStyle = style
            for child in vc.children {
                apply(to: child)
            }
            if let presented = vc.presentedViewController {
                apply(to: presented)
            }
        }
        for scene in UIApplication.shared.connectedScenes {
            guard let windowScene = scene as? UIWindowScene else { continue }
            for window in windowScene.windows {
                window.overrideUserInterfaceStyle = style
                apply(to: window.rootViewController)
            }
        }
    }

    private var mainInterface: some View {
        let p = appState.activeTheme.palette
        let effectivePro = appState.effectiveIsProUnlocked(storeKit: storeKit)
        let tabBinding = Binding<AppTab>(
            get: { appState.activeTab },
            set: { newTab in
                if newTab == .notes {
                    appState.openNotesOverviewCurrentPeriod()
                } else {
                    appState.activeTab = newTab
                }
            }
        )
        return ZStack {
            TabView(selection: tabBinding) {
                AccueilView()
                    .tabItem {
                        Label("Accueil", systemImage: "square.grid.2x2.fill")
                    }
                    .tag(AppTab.home)

                NavigationStack {
                    VStack(spacing: 0) {
                        if effectivePro {
                            EdtView(
                                appState: appState,
                                theme: appState.activeTheme,
                                isDark: isCurrentDark
                            )
                        } else {
                            SharedHeaderView(
                                appState: appState,
                                showPeriodBar: false
                            )
                            ProLockedFeatureView(
                                icon: "calendar.badge.exclamationmark",
                                title: "Emploi du temps",
                                description: "Retrouve ton emploi du temps, la parité A / B et les badges « New » de changements de cours avec le Pack PRO.",
                                theme: appState.activeTheme,
                                priceLabel: storeKit.displayPrice,
                                isPurchasing: storeKit.isPurchasing,
                                onUnlock: { appState.openPackProSettings() },
                                onRestore: { Task { await storeKit.restorePurchases() } }
                            )
                        }
                    }
                    .background {
                        ThemeBackgroundView(theme: appState.activeTheme)
                    }
                    .toolbar(.hidden, for: .navigationBar)
                }
                .tabItem {
                    Label("EDT", systemImage: "calendar")
                }
                .badge(effectivePro ? appState.unseenEdtChangesCount : 0)
                .tag(AppTab.edt)

                DevoirsView()
                    .tabItem {
                        Label("Devoirs", systemImage: "text.book.closed.fill")
                    }
                    .badge(appState.unseenHomeworkCount)
                    .tag(AppTab.homework)

                MessagesView()
                    .tabItem {
                        Label("Messages", systemImage: "envelope.fill")
                    }
                    .badge(effectivePro ? appState.unreadMessagesCount : 0)
                    .tag(AppTab.messages)

                NotesView()
                    .tabItem {
                        Label("Notes", systemImage: "chart.bar.fill")
                    }
                    .tag(AppTab.notes)
            }
            .tint(p.accent)

            // Aperçu zoomé centré avec flou temps réel derrière (détail d'une évaluation depuis Accueil ou Notes)
            if let grade = appState.zoomedGrade {
                GradeZoomOverlayView(
                    grade: grade,
                    appState: appState,
                    theme: appState.activeTheme,
                    isDark: isCurrentDark,
                    onClose: {
                        withAnimation(.spring(response: 0.24, dampingFraction: 0.88)) {
                            appState.zoomedGrade = nil
                        }
                    }
                )
            }

            // Carte de bienvenue (1re vraie connexion uniquement, jamais en mode Démo)
            if appState.isWelcomeBonusPresented {
                WelcomeBonusOverlayView(
                    theme: appState.activeTheme,
                    isDark: isCurrentDark,
                    priceLabel: storeKit.displayPrice,
                    onDismiss: {
                        withAnimation(.spring(response: 0.26, dampingFraction: 0.88)) {
                            appState.dismissWelcomeBonusOverlay()
                        }
                    }
                )
            } else if appState.isWelcomeExpiredPresented {
                WelcomeExpiredOverlayView(
                    theme: appState.activeTheme,
                    isDark: isCurrentDark,
                    priceLabel: storeKit.displayPrice,
                    onContinueFree: {
                        withAnimation(.spring(response: 0.24, dampingFraction: 0.88)) {
                            appState.dismissWelcomeExpiredOverlay()
                        }
                    },
                    onUnlock: {
                        withAnimation(.spring(response: 0.24, dampingFraction: 0.88)) {
                            appState.openPackProFromExpired()
                        }
                    }
                )
            } else if let remaining = appState.welcomeReminderDaysRemaining {
                WelcomeReminderOverlayView(
                    daysRemaining: remaining,
                    theme: appState.activeTheme,
                    isDark: isCurrentDark,
                    priceLabel: storeKit.displayPrice,
                    onLater: {
                        withAnimation(.spring(response: 0.24, dampingFraction: 0.88)) {
                            appState.dismissWelcomeReminder()
                        }
                    },
                    onViewPro: {
                        withAnimation(.spring(response: 0.24, dampingFraction: 0.88)) {
                            appState.openPackProFromReminder()
                        }
                    }
                )
            }
        }
        .sheet(isPresented: $appState.isSettingsPresented) {
            SettingsView(isModal: true)
                .environmentObject(appState)
                .environmentObject(storeKit)
                .preferredColorScheme(appState.activeTheme.preferredColorScheme)
                .modifier(OptionalThemeFontModifier(font: appState.activeTheme.uiBaseFont))
                .presentationDragIndicator(.visible)
        }
        .overlay(alignment: .top) {
            // Pilule de décompte de la preview live de thème (20 s)
            if let remaining = appState.previewSecondsRemaining, !effectivePro {
                HStack(spacing: 10) {
                    Text("Aperçu · \(remaining)s")
                        .font(.system(size: 12, weight: .semibold, design: .monospaced))
                        .foregroundStyle(p.text)
                    Button {
                        appState.openPackProSettings()
                    } label: {
                        Text("Garder · \(storeKit.displayPrice)")
                            .font(.system(size: 11, weight: .bold))
                            .foregroundStyle(p.onAccent)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 5)
                            .background(Capsule().fill(p.accent))
                    }
                }
                .padding(.leading, 14)
                .padding(.trailing, 6)
                .padding(.vertical, 6)
                .background(Capsule().fill(p.cardFill))
                .overlay(Capsule().stroke(p.accent, lineWidth: 1.5))
                .shadow(color: .black.opacity(0.15), radius: 10, y: 4)
                .padding(.top, 10)
                .transition(.move(edge: .top).combined(with: .opacity))
            }
        }
            .sheet(isPresented: Binding(
            get: { appState.activeChallenge != nil },
            set: { if !$0 { appState.cancelDoubleAuth() } }
        )) {
            if let challenge = appState.activeChallenge {
                DoubleAuthSheet(challenge: challenge, theme: appState.activeTheme) { chosen in
                    Task { await appState.submitDoubleAuth(proposition: chosen) }
                }
                .presentationDetents([.fraction(0.82), .large])
                .presentationDragIndicator(.visible)
            }
        }
    }
}

/// Overlay zoomé centré avec flou temps réel derrière (exactement comme Android UX v3) :
/// - Ligne 1 : titre de l'évaluation + pastille `Coef. X` tout à droite
/// - Ligne 2 : date devant la barre + progressbar compacte + `min / moy / max` dessous
private struct GradeZoomOverlayView: View {
    let grade: ComputedGrade
    @ObservedObject var appState: AppState
    let theme: NotEdThemeID
    let isDark: Bool
    let onClose: () -> Void

    var body: some View {
        let p = theme.palette
        let subjectColor = appState.subjectColor(forCode: grade.subjectCode, name: grade.subjectName).color
        let subjectIcon = appState.subjectIcon(forCode: grade.subjectCode, name: grade.subjectName)

        ZStack {
            Rectangle()
                .fill(.ultraThinMaterial)
                .overlay(Color.black.opacity(isDark ? 0.36 : 0.16))
                .ignoresSafeArea()
                .onTapGesture(perform: onClose)

            CompactGradeSheetRow(
                grade: grade,
                theme: theme,
                subjectIcon: subjectIcon,
                subjectColor: subjectColor,
                pillMode: .iconAndText,
                barAccentOverride: subjectColor,
                isSelected: true,
                isDark: isDark
            )
            .background(p.cardFill)
            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .stroke(subjectColor.opacity(0.40), lineWidth: 1)
            )
            .shadow(color: .black.opacity(isDark ? 0.35 : 0.22), radius: 22, y: 8)
            .padding(.horizontal, 16)
            .frame(maxWidth: 520)
            .onTapGesture(perform: onClose)
            .transition(.scale(scale: 0.88).combined(with: .opacity))
        }
        .transition(.opacity)
        .zIndex(80)
    }
}

struct ProFloatingBanner: View {
    let theme: NotEdThemeID
    let priceLabel: String
    let isPending: Bool
    let isPurchasing: Bool
    let onPurchase: () -> Void

    var body: some View {
        let p = theme.palette
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 3) {
                HStack(spacing: 6) {
                    Text("★ Pack Pro · \(priceLabel)")
                        .font(.system(size: 13, weight: .bold))
                        .foregroundStyle(p.text)
                    Text("Achat unique")
                        .font(.system(size: 10, weight: .semibold))
                        .foregroundStyle(p.accent)
                        .padding(.horizontal, 6)
                        .padding(.vertical, 2)
                        .background(Capsule().fill(p.accentSoft))
                }
                Text(isPending
                     ? "En attente d'autorisation parentale…"
                     : "« Et si… » · Objectifs · Thèmes & aperçus")
                    .font(.system(size: 11))
                    .foregroundStyle(p.muted)
                    .lineLimit(2)
            }

            Spacer(minLength: 0)

            Button(action: onPurchase) {
                if isPurchasing {
                    ProgressView()
                        .tint(.white)
                        .frame(width: 68, height: 32)
                } else {
                    Text(isPending ? "En attente" : "Activer")
                        .font(.system(size: 13, weight: .bold))
                        .foregroundStyle(p.onAccent)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 8)
                }
            }
            .background(Capsule().fill(p.accent))
            .disabled(isPurchasing || isPending)
        }
        .padding(12)
        .notEdCard(theme: theme)
        .overlay(
            RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                .stroke(p.accent.opacity(0.65), lineWidth: 1.2)
        )
    }
}

/// Vue de verrouillage propre pour les fonctionnalités Pack PRO expirées (EDT, Messages).
struct ProLockedFeatureView: View {
    let icon: String
    let title: String
    let description: String
    let theme: NotEdThemeID
    let priceLabel: String
    let isPurchasing: Bool
    let onUnlock: () -> Void
    let onRestore: () -> Void

    var body: some View {
        let p = theme.palette
        VStack {
            Spacer()
            VStack(spacing: 14) {
                Image(systemName: icon)
                    .font(.system(size: 30, weight: .semibold))
                    .foregroundStyle(p.accent)
                    .frame(width: 60, height: 60)
                    .background(Circle().fill(p.accentSoft))

                Text("\(title) · Pack PRO")
                    .font(theme.uiFont(size: 19, weight: .bold))
                    .foregroundStyle(p.text)
                    .multilineTextAlignment(.center)

                Text(description)
                    .font(theme.uiFont(size: 13.5))
                    .foregroundStyle(p.muted)
                    .multilineTextAlignment(.center)

                Text("Tes Notes et Devoirs restent gratuits à vie.")
                    .font(theme.uiFont(size: 12, weight: .semibold))
                    .foregroundStyle(p.text.opacity(0.85))
                    .padding(.horizontal, 12)
                    .padding(.vertical, 5)
                    .background(Capsule().fill(p.barTrack))

                Button(action: onUnlock) {
                    HStack(spacing: 8) {
                        if isPurchasing {
                            ProgressView().controlSize(.small).tint(p.onAccent)
                        }
                        Text("Débloquer le Pack PRO · \(priceLabel)")
                            .font(theme.uiFont(size: 14, weight: .bold))
                    }
                    .foregroundStyle(p.onAccent)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 12)
                    .background(Capsule().fill(p.accent))
                }
                .buttonStyle(.plain)
                .disabled(isPurchasing)

                Button("Restaurer mes achats", action: onRestore)
                    .font(theme.uiFont(size: 12.5, weight: .semibold))
                    .foregroundStyle(p.muted)
                    .buttonStyle(.plain)
            }
            .padding(20)
            .notEdCard(theme: theme)
            .frame(maxWidth: 460)
            .padding(.horizontal, 20)
            Spacer()
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}

/// Bloc visuel partagé distinguant clairement ce qui reste **Gratuit à vie** et ce qui fait partie du **Pack PRO**.
private struct ProTierComparisonView: View {
    let theme: NotEdThemeID
    let priceLabel: String

    private static let freeGreen = Color(red: 0.086, green: 0.639, blue: 0.290)

    var body: some View {
        let p = theme.palette
        VStack(alignment: .leading, spacing: 10) {
            VStack(alignment: .leading, spacing: 6) {
                Text("GRATUIT À VIE")
                    .font(theme.uiFont(size: 10.5, weight: .bold))
                    .foregroundStyle(Self.freeGreen)
                comparisonRow(icon: "chart.bar.fill", text: "Notes, moyennes, courbes & radar", tint: Self.freeGreen, badge: "Gratuit", theme: theme)
                comparisonRow(icon: "text.book.closed.fill", text: "Devoirs, contenus & badges « New »", tint: Self.freeGreen, badge: "Gratuit", theme: theme)
                comparisonRow(icon: "circle.lefthalf.filled", text: "Thèmes notED & iOS (Auto / Clair / Sombre)", tint: Self.freeGreen, badge: "Gratuit", theme: theme)
            }

            Divider().overlay(p.cardBorder)

            VStack(alignment: .leading, spacing: 6) {
                Text("PACK PRO · \(priceLabel) À VIE")
                    .font(theme.uiFont(size: 10.5, weight: .bold))
                    .foregroundStyle(p.accent)
                comparisonRow(icon: "calendar.badge.exclamationmark", text: "Emploi du temps, parité A / B & alertes « New »", tint: p.accent, badge: "PRO", theme: theme)
                comparisonRow(icon: "envelope.fill", text: "Messages filtrés par matière", tint: p.accent, badge: "PRO", theme: theme)
                comparisonRow(icon: "plus.forwardslash.minus", text: "Simulateur & objectifs « Et si… »", tint: p.accent, badge: "PRO", theme: theme)
                comparisonRow(icon: "paintpalette.fill", text: "4 thèmes (Surligneur, Shadow, Néon Bleu & Rose)", tint: p.accent, badge: "PRO", theme: theme)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func comparisonRow(icon: String, text: String, tint: Color, badge: String, theme: NotEdThemeID) -> some View {
        let p = theme.palette
        return HStack(alignment: .center, spacing: 9) {
            Image(systemName: icon)
                .font(.system(size: 12, weight: .semibold))
                .foregroundStyle(tint)
                .frame(width: 24, height: 24)
                .background(Circle().fill(tint.opacity(0.14)))
            Text(text)
                .font(theme.uiFont(size: 12.5, weight: .medium))
                .foregroundStyle(p.text)
                .frame(maxWidth: .infinity, alignment: .leading)
                .lineLimit(2)
            Text(badge)
                .font(theme.uiFont(size: 9.5, weight: .bold))
                .foregroundStyle(tint)
                .padding(.horizontal, 7)
                .padding(.vertical, 2)
                .background(Capsule().fill(tint.opacity(0.14)))
                .fixedSize()
        }
    }
}

/// Carte de bienvenue affichée une seule fois à la première vraie connexion (sur fond flouté).
private struct WelcomeBonusOverlayView: View {
    let theme: NotEdThemeID
    let isDark: Bool
    let priceLabel: String
    let onDismiss: () -> Void

    var body: some View {
        let p = theme.palette
        ZStack {
            Rectangle()
                .fill(.ultraThinMaterial)
                .overlay(Color.black.opacity(isDark ? 0.36 : 0.16))
                .ignoresSafeArea()
                .onTapGesture(perform: onDismiss)

            VStack(spacing: 14) {
                Image(systemName: "star.fill")
                    .font(.system(size: 26, weight: .bold))
                    .foregroundStyle(p.accent)
                    .frame(width: 56, height: 56)
                    .background(Circle().fill(p.accentSoft))

                VStack(spacing: 4) {
                    Text("Bienvenue sur notED !")
                        .font(theme.uiFont(size: 20, weight: .bold))
                        .foregroundStyle(p.text)
                        .multilineTextAlignment(.center)

                    Text("Pendant 30 jours, le Pack PRO t'est offert")
                        .font(theme.uiFont(size: 14, weight: .semibold))
                        .foregroundStyle(p.accent)
                        .multilineTextAlignment(.center)

                    Text("Sans carte bancaire · sans abonnement")
                        .font(theme.uiFont(size: 11.5))
                        .foregroundStyle(p.muted)
                }

                ProTierComparisonView(theme: theme, priceLabel: priceLabel)

                Button(action: onDismiss) {
                    Text("C'est parti !")
                        .font(theme.uiFont(size: 15, weight: .bold))
                        .foregroundStyle(p.onAccent)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                        .background(Capsule().fill(p.accent))
                }
                .buttonStyle(.plain)
            }
            .padding(20)
            .notEdCard(theme: theme)
            .overlay(
                RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                    .stroke(p.accent.opacity(0.45), lineWidth: 1.2)
            )
            .frame(maxWidth: 420)
            .padding(.horizontal, 18)
            .transition(.scale(scale: 0.9).combined(with: .opacity))
        }
        .transition(.opacity)
        .zIndex(70)
    }
}

/// Rappel compact affiché aux paliers J-7, J-3 et J-1 avant la fin du bonus de bienvenue.
private struct WelcomeReminderOverlayView: View {
    let daysRemaining: Int
    let theme: NotEdThemeID
    let isDark: Bool
    let priceLabel: String
    let onLater: () -> Void
    let onViewPro: () -> Void

    var body: some View {
        let p = theme.palette
        let title = daysRemaining <= 1
            ? "Dernier jour de Pack PRO offert"
            : "Plus que \(daysRemaining) jours de Pack PRO offert"

        ZStack {
            Rectangle()
                .fill(.ultraThinMaterial)
                .overlay(Color.black.opacity(isDark ? 0.34 : 0.14))
                .ignoresSafeArea()
                .onTapGesture(perform: onLater)

            VStack(spacing: 14) {
                Image(systemName: "star.fill")
                    .font(.system(size: 24, weight: .bold))
                    .foregroundStyle(p.accent)
                    .frame(width: 50, height: 50)
                    .background(Circle().fill(p.accentSoft))

                VStack(spacing: 4) {
                    Text(title)
                        .font(theme.uiFont(size: 18.5, weight: .bold))
                        .foregroundStyle(p.text)
                        .multilineTextAlignment(.center)

                    Text("Paiement unique, sans abonnement")
                        .font(theme.uiFont(size: 12))
                        .foregroundStyle(p.muted)
                }

                ProTierComparisonView(theme: theme, priceLabel: priceLabel)

                HStack(spacing: 10) {
                    Button(action: onLater) {
                        Text("Plus tard")
                            .font(theme.uiFont(size: 14, weight: .semibold))
                            .foregroundStyle(p.text)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 11)
                            .background(Capsule().fill(p.barTrack))
                    }
                    .buttonStyle(.plain)

                    Button(action: onViewPro) {
                        Text("Voir le Pack PRO")
                            .font(theme.uiFont(size: 14, weight: .bold))
                            .foregroundStyle(p.onAccent)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 11)
                            .background(Capsule().fill(p.accent))
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(20)
            .notEdCard(theme: theme)
            .overlay(
                RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                    .stroke(p.accent.opacity(0.45), lineWidth: 1.2)
            )
            .frame(maxWidth: 420)
            .padding(.horizontal, 18)
            .transition(.scale(scale: 0.92).combined(with: .opacity))
        }
        .transition(.opacity)
        .zIndex(70)
    }
}

/// Carte affichée une seule fois lorsque la période offerte de 30 jours vient de se terminer.
private struct WelcomeExpiredOverlayView: View {
    let theme: NotEdThemeID
    let isDark: Bool
    let priceLabel: String
    let onContinueFree: () -> Void
    let onUnlock: () -> Void

    var body: some View {
        let p = theme.palette
        ZStack {
            Rectangle()
                .fill(.ultraThinMaterial)
                .overlay(Color.black.opacity(isDark ? 0.36 : 0.16))
                .ignoresSafeArea()
                .onTapGesture(perform: onContinueFree)

            VStack(spacing: 14) {
                Image(systemName: "sparkles")
                    .font(.system(size: 24, weight: .bold))
                    .foregroundStyle(p.accent)
                    .frame(width: 52, height: 52)
                    .background(Circle().fill(p.accentSoft))

                VStack(spacing: 4) {
                    Text("Ta période offerte est terminée")
                        .font(theme.uiFont(size: 19, weight: .bold))
                        .foregroundStyle(p.text)
                        .multilineTextAlignment(.center)

                    Text("Merci d'avoir essayé notED ! Voici ce que tu conserves :")
                        .font(theme.uiFont(size: 12.5))
                        .foregroundStyle(p.muted)
                        .multilineTextAlignment(.center)
                }

                ProTierComparisonView(theme: theme, priceLabel: priceLabel)

                HStack(spacing: 10) {
                    Button(action: onContinueFree) {
                        Text("Continuer gratuit")
                            .font(theme.uiFont(size: 13.5, weight: .semibold))
                            .foregroundStyle(p.text)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 11)
                            .background(Capsule().fill(p.barTrack))
                    }
                    .buttonStyle(.plain)

                    Button(action: onUnlock) {
                        Text("Débloquer · \(priceLabel)")
                            .font(theme.uiFont(size: 13.5, weight: .bold))
                            .foregroundStyle(p.onAccent)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 11)
                            .background(Capsule().fill(p.accent))
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(20)
            .notEdCard(theme: theme)
            .overlay(
                RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                    .stroke(p.accent.opacity(0.45), lineWidth: 1.2)
            )
            .frame(maxWidth: 420)
            .padding(.horizontal, 18)
            .transition(.scale(scale: 0.92).combined(with: .opacity))
        }
        .transition(.opacity)
        .zIndex(70)
    }
}

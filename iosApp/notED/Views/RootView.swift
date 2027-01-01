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
        .onChange(of: storeKit.isProUnlocked) { _, unlocked in
            if unlocked {
                appState.commitPreviewedThemeAsPermanent()
            } else {
                appState.enforceThemeEntitlement(isProUnlocked: false)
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
                        SharedHeaderView(
                            appState: appState,
                            showPeriodBar: false,
                            inlineSyncFeedback: appState.edtInlineSyncFeedback
                        )
                        EdtView(
                            appState: appState,
                            theme: appState.activeTheme,
                            isDark: isCurrentDark
                        )
                    }
                    .background {
                        ThemeBackgroundView(theme: appState.activeTheme)
                    }
                    .toolbar(.hidden, for: .navigationBar)
                }
                .tabItem {
                    Label("EDT", systemImage: "calendar")
                }
                .badge(appState.unseenEdtChangesCount)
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
                    .badge(appState.unreadMessagesCount)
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
            if let remaining = appState.previewSecondsRemaining, !storeKit.isProUnlocked {
                HStack(spacing: 10) {
                    Text("Aperçu · \(remaining)s")
                        .font(.system(size: 12, weight: .semibold, design: .monospaced))
                        .foregroundStyle(p.text)
                    Button {
                        Task { await storeKit.purchasePro() }
                    } label: {
                        Text("Garder · \(storeKit.product?.displayPrice ?? "0,99 €")")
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

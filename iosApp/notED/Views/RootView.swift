import SwiftUI

struct RootView: View {
    @EnvironmentObject private var appState: AppState
    @EnvironmentObject private var storeKit: StoreKitManager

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

    /// Force explicitement `overrideUserInterfaceStyle` sur la fenêtre afin que
    /// le retour vers `Natif (Auto)` (`nil` -> `.unspecified`) fonctionne instantanément
    /// sur iPhone, iPad, simulateur et Mac.
    private func applyWindowColorScheme(_ scheme: ColorScheme?) {
        let style: UIUserInterfaceStyle
        switch scheme {
        case .light: style = .light
        case .dark: style = .dark
        case nil: style = .unspecified
        @unknown default: style = .unspecified
        }
        for scene in UIApplication.shared.connectedScenes {
            guard let windowScene = scene as? UIWindowScene else { continue }
            for window in windowScene.windows {
                window.overrideUserInterfaceStyle = style
            }
        }
    }

    private var mainInterface: some View {
        let p = appState.activeTheme.palette
        return TabView(selection: $appState.activeTab) {
            AccueilView()
                .tabItem {
                    Label("Accueil", systemImage: "square.grid.2x2.fill")
                }
                .tag(AppTab.home)

            DevoirsView()
                .tabItem {
                    Label("Devoirs", systemImage: "text.book.closed.fill")
                }
                .badge(appState.unseenHomeworkCount)
                .tag(AppTab.homework)

            NotesView()
                .tabItem {
                    Label("Notes", systemImage: "chart.bar.fill")
                }
                .badge(appState.unseenGradesCount)
                .tag(AppTab.notes)

            MessagesView()
                .tabItem {
                    Label("Messages", systemImage: "envelope.fill")
                }
                .badge(appState.unreadMessagesCount)
                .tag(AppTab.messages)

            SimulatorView()
                .tabItem {
                    Label("Et si…", systemImage: "plus.forwardslash.minus")
                }
                .tag(AppTab.simulator)
        }
        .tint(p.accent)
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

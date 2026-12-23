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
        .onChange(of: storeKit.isProUnlocked) { _, unlocked in
            if unlocked {
                appState.commitPreviewedThemeAsPermanent()
            } else {
                appState.enforceThemeEntitlement(isProUnlocked: false)
            }
        }
    }

    private var mainInterface: some View {
        let p = appState.activeTheme.palette
        return ZStack(alignment: .bottom) {
            TabView(selection: $appState.activeTab) {
                BilanView()
                    .tabItem {
                        Label("Bilan", systemImage: "diamond.fill")
                    }
                    .tag(AppTab.bilan)

                SubjectsView()
                    .tabItem {
                        Label("Matières", systemImage: "list.bullet")
                    }
                    .tag(AppTab.subjects)

                SimulatorView()
                    .tabItem {
                        Label("Et si…", systemImage: "plus.forwardslash.minus")
                    }
                    .tag(AppTab.simulator)

                SettingsView()
                    .tabItem {
                        Label("Réglages", systemImage: "gearshape")
                    }
                    .tag(AppTab.settings)
            }
            .tint(p.accent)

            // Bandeau flottant Pack Pro (visible dans Et si… et Réglages tant que Pro n'est pas actif)
            if !storeKit.isProUnlocked && (appState.activeTab == .simulator || appState.activeTab == .settings) {
                ProFloatingBanner(
                    theme: appState.activeTheme,
                    priceLabel: storeKit.product?.displayPrice ?? "0,99 €",
                    isPending: storeKit.entitlementState == .pending,
                    isPurchasing: storeKit.isPurchasing
                ) {
                    Task { await storeKit.purchasePro() }
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 64)
                .transition(.move(edge: .bottom).combined(with: .opacity))
            }

            // Pilule de décompte de la preview live de thème (20 s)
            if let remaining = appState.previewSecondsRemaining, !storeKit.isProUnlocked {
                VStack {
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
                    Spacer()
                }
                .transition(.move(edge: .top).combined(with: .opacity))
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

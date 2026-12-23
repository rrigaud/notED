import SwiftUI

struct SettingsView: View {
    @EnvironmentObject private var appState: AppState
    @EnvironmentObject private var storeKit: StoreKitManager
    @Environment(\.horizontalSizeClass) private var sizeClass
    @State private var showAdvanced = false

    var body: some View {
        let theme = appState.activeTheme
        let isWide = sizeClass == .regular

        NavigationStack {
            ZStack {
                ThemeBackgroundView(theme: theme)

                VStack(spacing: 0) {
                    SharedHeaderView(appState: appState, showPeriodBar: false)

                    ScrollView {
                        Group {
                            if isWide {
                                HStack(alignment: .top, spacing: 16) {
                                    VStack(spacing: 14) {
                                        themeCard(theme: theme)
                                        if storeKit.isProUnlocked {
                                            activeProCard(theme: theme)
                                        }
                                    }
                                    VStack(spacing: 14) {
                                        advancedSection(theme: theme)
                                    }
                                }
                            } else {
                                VStack(spacing: 14) {
                                    themeCard(theme: theme)
                                    if storeKit.isProUnlocked {
                                        activeProCard(theme: theme)
                                    }
                                    advancedSection(theme: theme)
                                }
                            }
                        }
                        .padding(.horizontal, 16)
                        .padding(.bottom, storeKit.isProUnlocked ? 24 : 140)
                    }
                }
            }
            .toolbar(.hidden, for: .navigationBar)
        }
    }

    private func themeCard(theme: NotEdThemeID) -> some View {
        let p = theme.palette
        return VStack(alignment: .leading, spacing: 12) {
            HStack {
                NotEdSectionTitle(title: "THÈME", theme: theme)
                Spacer()
                if !storeKit.isProUnlocked {
                    Text("Aperçu 20s gratuit")
                        .font(.caption2)
                        .foregroundStyle(p.muted)
                }
            }

            LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 10) {
                ForEach(NotEdThemeID.allCases) { item in
                    let isSelected = appState.activeTheme == item
                    Button {
                        appState.selectTheme(item, isProUnlocked: storeKit.isProUnlocked)
                    } label: {
                        VStack(alignment: .leading, spacing: 6) {
                            RoundedRectangle(cornerRadius: 10, style: .continuous)
                                .fill(item.swatchGradient)
                                .frame(height: 44)
                                .overlay(
                                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                                        .stroke(Color.primary.opacity(0.08), lineWidth: 1)
                                )
                            HStack {
                                Text(item.displayName)
                                    .font(.system(size: 12, weight: .semibold))
                                    .foregroundStyle(p.text)
                                    .lineLimit(1)
                                Spacer()
                                if item.isPro && !storeKit.isProUnlocked {
                                    Text("★")
                                        .font(.caption)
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
    }

    private func activeProCard(theme: NotEdThemeID) -> some View {
        let p = theme.palette
        return VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("★ Pack Pro actif")
                    .font(.subheadline.bold())
                    .foregroundStyle(p.text)
                Spacer()
                Text("\(storeKit.product?.displayPrice ?? "0,99 €") · À vie")
                    .font(.caption2.bold())
                    .foregroundStyle(p.accent)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 3)
                    .background(Capsule().fill(p.accentSoft))
            }
            Text("Simulateur, objectifs et thèmes créatifs débloqués sur ton compte Apple.")
                .font(.caption)
                .foregroundStyle(p.muted)
            Divider().overlay(p.cardBorder)
            HStack {
                Text("Restaurer sur un nouvel appareil")
                    .font(.caption)
                    .foregroundStyle(p.muted)
                Spacer()
                Button("Restaurer") {
                    Task { await storeKit.restorePurchases() }
                }
                .font(.caption.bold())
                .foregroundStyle(p.accent)
            }
        }
        .padding(14)
        .notEdCard(theme: theme)
        .overlay(
            RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                .stroke(p.accent.opacity(0.6), lineWidth: 1.2)
        )
    }

    private func advancedSection(theme: NotEdThemeID) -> some View {
        let p = theme.palette
        return VStack(spacing: 12) {
            Button {
                withAnimation(.snappy(duration: 0.22)) {
                    showAdvanced.toggle()
                }
            } label: {
                HStack {
                    Text("Réglages avancés")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(p.text)
                    Spacer()
                    Image(systemName: showAdvanced ? "chevron.up" : "chevron.down")
                        .font(.caption.bold())
                        .foregroundStyle(p.muted)
                }
                .padding(14)
                .notEdCard(theme: theme)
            }
            .buttonStyle(.plain)

            if showAdvanced {
                VStack(alignment: .leading, spacing: 10) {
                    Text("COMPTE & CONNEXION")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(p.muted)
                    HStack {
                        Text("Compte connecté")
                        Spacer()
                        Text(appState.selectedStudent?.fullName ?? "—")
                            .fontWeight(.semibold)
                    }
                    .font(.footnote)
                    Divider().overlay(p.cardBorder)
                    HStack {
                        Text("Identifiants & jetons QCM")
                        Spacer()
                        Text("Keychain chiffré")
                            .foregroundStyle(p.muted)
                    }
                    .font(.footnote)
                    Divider().overlay(p.cardBorder)
                    if let synced = appState.lastSyncedAt {
                        HStack {
                            Text("Dernière synchro")
                            Spacer()
                            Text(synced, style: .time)
                                .foregroundStyle(p.muted)
                        }
                        .font(.footnote)
                        Divider().overlay(p.cardBorder)
                    }
                    Button("Se déconnecter") {
                        appState.logout()
                    }
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(p.accent)
                }
                .padding(14)
                .notEdCard(theme: theme)

                VStack(alignment: .leading, spacing: 10) {
                    Text("AFFICHAGE & DIAGNOSTIC")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(p.muted)
                    Toggle("Afficher les notes non comptées", isOn: $appState.showNonSignificant)
                        .font(.footnote)
                        .tint(p.accent)
                    Divider().overlay(p.cardBorder)
                    Button("Restaurer les achats") {
                        Task { await storeKit.restorePurchases() }
                    }
                    .font(.footnote)
                    .foregroundStyle(p.text)
                    Divider().overlay(p.cardBorder)
                    Button("Exporter le JSON brut anonymisé") {
                        appState.prepareAnonymizedExport()
                    }
                    .font(.footnote)
                    .foregroundStyle(p.accent)

                    if let json = appState.exportedAnonymizedJson {
                        ShareLink(item: json) {
                            Label("Partager le JSON anonymisé", systemImage: "square.and.arrow.up")
                                .font(.footnote.weight(.semibold))
                                .foregroundStyle(p.accent)
                        }
                    }

                    if let msg = storeKit.statusMessage {
                        Text(msg)
                            .font(.caption)
                            .foregroundStyle(p.muted)
                    }
                }
                .padding(14)
                .notEdCard(theme: theme)
            }
        }
    }
}

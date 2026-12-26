import SwiftUI
import NotEdShared

struct SettingsView: View {
    @EnvironmentObject private var appState: AppState
    @EnvironmentObject private var storeKit: StoreKitManager
    @Environment(\.horizontalSizeClass) private var sizeClass
    @Environment(\.dismiss) private var dismiss
    var isModal: Bool = false
    @State private var showAdvanced = false
    @State private var isBugReportPresented = false
    @State private var stylePickerSubject: ComputedSubject?

    var body: some View {
        let theme = appState.activeTheme
        let isWide = sizeClass == .regular

        NavigationStack {
            VStack(spacing: 0) {
                if isModal {
                    HStack {
                        Text("Réglages")
                            .font(theme.uiFont(size: 20, weight: .bold))
                            .foregroundStyle(theme.palette.text)
                        Spacer()
                        Button("OK") {
                            dismiss()
                        }
                        .font(.system(size: 14, weight: .bold))
                        .foregroundStyle(theme.palette.onAccent)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 7)
                        .background(Capsule().fill(theme.palette.accent))
                    }
                    .padding(.horizontal, 16)
                    .padding(.top, 18)
                    .padding(.bottom, 12)
                } else {
                    SharedHeaderView(appState: appState, showPeriodBar: false)
                }

                ScrollView {
                    Group {
                        if isWide {
                            HStack(alignment: .top, spacing: 16) {
                                VStack(spacing: 14) {
                                    if !appState.allPeriodOptions.isEmpty {
                                        periodsCard(theme: theme)
                                    }
                                    if !appState.sortedSubjects.isEmpty {
                                        subjectsCard(theme: theme)
                                    }
                                }
                                VStack(spacing: 14) {
                                    displayCard(theme: theme)
                                    themeCard(theme: theme)
                                    advancedSection(theme: theme)
                                    if storeKit.isProUnlocked {
                                        activeProCard(theme: theme)
                                    }
                                    bugReportCard(theme: theme)
                                }
                            }
                        } else {
                            VStack(spacing: 14) {
                                if !appState.allPeriodOptions.isEmpty {
                                    periodsCard(theme: theme)
                                }
                                if !appState.sortedSubjects.isEmpty {
                                    subjectsCard(theme: theme)
                                }
                                displayCard(theme: theme)
                                themeCard(theme: theme)
                                advancedSection(theme: theme)
                                if storeKit.isProUnlocked {
                                    activeProCard(theme: theme)
                                }
                                bugReportCard(theme: theme)
                            }
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.bottom, 24)
                }

                if !storeKit.isProUnlocked {
                    VStack(spacing: 0) {
                        Divider().overlay(theme.palette.cardBorder)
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
            .sheet(isPresented: $isBugReportPresented) {
                BugReportSheetView(context: "settings")
                    .environmentObject(appState)
            }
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

    private func displayCard(theme: NotEdThemeID) -> some View {
        let p = theme.palette
        return VStack(alignment: .leading, spacing: 10) {
            NotEdSectionTitle(title: "AFFICHAGE", theme: theme)
            Toggle("Afficher les notes non comptées", isOn: $appState.showNonSignificant)
                .font(.subheadline)
                .tint(p.accent)
            Divider().overlay(p.cardBorder)
            VStack(alignment: .leading, spacing: 8) {
                Text("Affichage du filtre des Matières")
                    .font(.subheadline)
                    .foregroundStyle(p.text)
                HStack(spacing: 2) {
                    ForEach(SubjectPillDisplayMode.allCases) { mode in
                        let isSelected = appState.subjectPillMode == mode
                        Button {
                            withAnimation(.snappy(duration: 0.18)) {
                                appState.subjectPillMode = mode
                            }
                        } label: {
                            Text(mode.rawValue)
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundStyle(isSelected ? p.onAccent : p.muted)
                                .lineLimit(1)
                                .minimumScaleFactor(0.85)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 6)
                                .background { if isSelected { Capsule().fill(p.accent) } }
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(3)
                .background(Capsule().fill(p.barTrack))
            }
            Divider().overlay(p.cardBorder)
            VStack(alignment: .leading, spacing: 8) {
                Text("Couleur des barres de progression")
                    .font(.subheadline)
                    .foregroundStyle(p.text)
                HStack(spacing: 2) {
                    ForEach(ProgressBarColorMode.allCases) { mode in
                        let isSelected = appState.progressBarColorMode == mode
                        Button {
                            withAnimation(.snappy(duration: 0.18)) {
                                appState.progressBarColorMode = mode
                            }
                        } label: {
                            Text(mode.rawValue)
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundStyle(isSelected ? p.onAccent : p.muted)
                                .lineLimit(1)
                                .minimumScaleFactor(0.85)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 6)
                                .background { if isSelected { Capsule().fill(p.accent) } }
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(3)
                .background(Capsule().fill(p.barTrack))
            }
            Divider().overlay(p.cardBorder)
            VStack(alignment: .leading, spacing: 8) {
                Text("Semaines A / B (emploi du temps)")
                    .font(.subheadline)
                    .foregroundStyle(p.text)
                HStack(spacing: 2) {
                    ForEach(EdtWeekParityMode.allCases) { mode in
                        let isSelected = appState.edtWeekParityMode == mode
                        Button {
                            withAnimation(.snappy(duration: 0.18)) {
                                appState.edtWeekParityMode = mode
                            }
                        } label: {
                            Text(mode.rawValue)
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundStyle(isSelected ? p.onAccent : p.muted)
                                .lineLimit(1)
                                .minimumScaleFactor(0.85)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 6)
                                .background { if isSelected { Capsule().fill(p.accent) } }
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(3)
                .background(Capsule().fill(p.barTrack))
            }
        }
        .padding(14)
        .notEdCard(theme: theme)
    }

    private func subjectsCard(theme: NotEdThemeID) -> some View {
        let p = theme.palette
        let subjects = appState.sortedSubjects
        return VStack(alignment: .leading, spacing: 10) {
            NotEdSectionTitle(title: "MATIÈRES", theme: theme)

            HStack(spacing: 8) {
                Button {
                    withAnimation(.snappy(duration: 0.2)) {
                        appState.sortSubjectsAlphabetically()
                    }
                } label: {
                    Text("Trier A-Z")
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundStyle(p.text)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 7)
                        .background(Capsule().fill(p.barTrack.opacity(0.65)))
                        .overlay(Capsule().stroke(p.cardBorder, lineWidth: 1))
                }
                .buttonStyle(.plain)

                Button {
                    withAnimation(.snappy(duration: 0.2)) {
                        appState.sortSubjectsByCoefficientDescending()
                    }
                } label: {
                    Text("Trier par coefficient")
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundStyle(p.text)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 7)
                        .background(Capsule().fill(p.barTrack.opacity(0.65)))
                        .overlay(Capsule().stroke(p.cardBorder, lineWidth: 1))
                }
                .buttonStyle(.plain)
            }

            ForEach(Array(subjects.enumerated()), id: \.element.code) { index, subject in
                if index > 0 {
                    Divider().overlay(p.cardBorder)
                }
                let icon = appState.subjectIcon(for: subject)
                let subjectColor = appState.subjectColor(for: subject)

                HStack(spacing: 10) {
                    // Pastille unique : couleur + icône (ouvre le sélecteur combiné en direct)
                    Button {
                        stylePickerSubject = subject
                    } label: {
                        SubjectIconGlyph(icon: icon, size: 14)
                            .foregroundStyle(.white)
                            .frame(width: 34, height: 34)
                            .background(Circle().fill(subjectColor.color))
                            .overlay(
                                Circle()
                                    .stroke(Color.primary.opacity(0.12), lineWidth: 1)
                            )
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Personnaliser l'icône et la couleur de \(subject.name)")

                    VStack(alignment: .leading, spacing: 1) {
                        Text(subject.name)
                            .font(.subheadline)
                            .foregroundStyle(p.text)
                            .lineLimit(1)
                        Text("coef \(NumberFormatters.coef(subject.coefficient))")
                            .font(.system(size: 11))
                            .foregroundStyle(p.muted)
                    }

                    Spacer(minLength: 4)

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
            }
        }
        .padding(14)
        .notEdCard(theme: theme)
    }

    private func periodsCard(theme: NotEdThemeID) -> some View {
        let p = theme.palette
        let visibleCount = appState.periodOptions.count
        return VStack(alignment: .leading, spacing: 10) {
            NotEdSectionTitle(title: "PÉRIODES", theme: theme)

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
                        .font(.subheadline)
                        .lineLimit(1)
                }
                .tint(p.accent)
                .disabled(isLastVisible)
            }
        }
        .padding(14)
        .notEdCard(theme: theme)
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

    private func bugReportCard(theme: NotEdThemeID) -> some View {
        let p = theme.palette
        return Button {
            isBugReportPresented = true
        } label: {
            HStack(spacing: 10) {
                Image(systemName: "exclamationmark.bubble")
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundStyle(p.muted)
                VStack(alignment: .leading, spacing: 2) {
                    Text("Signaler un problème")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(p.text)
                    Text("Envoi rapide en 1 clic, 100 % anonymisé")
                        .font(.caption)
                        .foregroundStyle(p.muted)
                }
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.caption.bold())
                    .foregroundStyle(p.muted)
            }
            .padding(14)
            .notEdCard(theme: theme)
        }
        .buttonStyle(.plain)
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
                #if DEBUG
                VStack(alignment: .leading, spacing: 8) {
                    Text("DÉVELOPPEMENT (DEBUG UNIQUEMENT)")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(p.muted)
                    Toggle(isOn: $storeKit.debugForceProEnabled) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Activation du Pack PRO")
                                .font(.footnote.weight(.semibold))
                                .foregroundStyle(p.text)
                            Text("Visible uniquement en build Debug (absent de l’App Store).")
                                .font(.caption2)
                                .foregroundStyle(p.muted)
                        }
                    }
                    .tint(p.accent)
                }
                .padding(14)
                .notEdCard(theme: theme)
                #endif

                VStack(alignment: .leading, spacing: 10) {
                    Text("COMPTE & CONNEXION")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(p.muted)
                    HStack(alignment: .center, spacing: 8) {
                        Text("Compte connecté")
                        Spacer()
                        Text(appState.accountName.isEmpty ? (appState.selectedStudent?.fullName ?? "—") : appState.accountName)
                            .fontWeight(.semibold)
                            .multilineTextAlignment(.trailing)
                        Text(appState.isFamilyAccount ? "Parent" : "Élève")
                            .font(.system(size: 10, weight: .semibold))
                            .foregroundStyle(p.accent)
                            .padding(.horizontal, 7)
                            .padding(.vertical, 2)
                            .background(Capsule().fill(p.accentSoft))
                    }
                    .font(.footnote)
                    if appState.isFamilyAccount && !appState.students.isEmpty {
                        Divider().overlay(p.cardBorder)
                        HStack(alignment: .top, spacing: 8) {
                            Text(appState.students.count > 1 ? "Élèves" : "Élève")
                            Spacer()
                            Text(appState.students.map(\.fullName).joined(separator: ", "))
                                .fontWeight(.semibold)
                                .multilineTextAlignment(.trailing)
                        }
                        .font(.footnote)
                    }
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
                    if !storeKit.isProUnlocked {
                        Divider().overlay(p.cardBorder)
                        Button("Restaurer mon Pack Pro (déjà acheté)") {
                            Task { await storeKit.restorePurchases() }
                        }
                        .font(.footnote)
                        .foregroundStyle(p.text)
                    }
                    if let msg = storeKit.statusMessage {
                        Text(msg)
                            .font(.caption)
                            .foregroundStyle(p.muted)
                    }
                }
                .padding(14)
                .notEdCard(theme: theme)

                VStack(alignment: .leading, spacing: 10) {
                    Text("IMPORT / EXPORT")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(p.muted)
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
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(14)
                .notEdCard(theme: theme)
            }
        }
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

            // Sélecteur Icône | Emoji
            HStack(spacing: 2) {
                ForEach(PickerTab.allCases, id: \.self) { t in
                    let active = tab == t
                    Button {
                        withAnimation(.snappy(duration: 0.18)) { tab = t }
                    } label: {
                        Text(t.rawValue)
                            .font(.system(size: 13, weight: .semibold))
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
                    .padding(.bottom, 24)
                }
            }
        }
        .onAppear {
            if case .emoji = appState.subjectIcon(for: subject) {
                tab = .emojis
            }
        }
    }
}

import SwiftUI
import NotEdShared

struct LoginView: View {
    private enum Field: Hashable {
        case identifier
        case securePassword
        case visiblePassword
    }

    @EnvironmentObject private var appState: AppState
    @State private var identifier = ""
    @State private var password = ""
    @State private var showPassword = false
    @FocusState private var focusedField: Field?

    var body: some View {
        let theme = appState.activeTheme
        let p = theme.palette

        ZStack {
            ThemeBackgroundView(theme: theme)

            ScrollView {
                VStack(spacing: 24) {
                    Spacer(minLength: 36)

                    // Logo notED + 5 atouts clés
                    VStack(spacing: 14) {
                        NotEdLogoView(theme: theme, size: 44)

                        VStack(alignment: .leading, spacing: 9) {
                            HStack(alignment: .center, spacing: 10) {
                                Text("19")
                                    .font(theme.numberFont(size: 12, weight: .bold))
                                    .foregroundStyle(p.accent)
                                    .padding(.horizontal, 5)
                                    .padding(.vertical, 2)
                                    .overlay {
                                        HandDrawnLoop()
                                            .stroke(p.accent, style: StrokeStyle(lineWidth: 1.6, lineCap: .round, lineJoin: .round))
                                            .padding(.horizontal, -2)
                                            .padding(.vertical, -2)
                                    }
                                    .rotationEffect(.degrees(-2.5))
                                    .frame(width: 28, height: 24)
                                Text("Tes notes et moyennes, en un coup d’œil.")
                                    .fixedSize(horizontal: false, vertical: true)
                            }

                            HStack(alignment: .center, spacing: 10) {
                                Image(systemName: "chart.line.uptrend.xyaxis")
                                    .font(.system(size: 16, weight: .semibold))
                                    .foregroundStyle(p.accent)
                                    .frame(width: 28, height: 24)
                                Text("Graphiques intuitifs et dynamiques.")
                                    .fixedSize(horizontal: false, vertical: true)
                            }

                            HStack(alignment: .center, spacing: 10) {
                                Image(systemName: "text.book.closed")
                                    .font(.system(size: 16, weight: .semibold))
                                    .foregroundStyle(p.accent)
                                    .frame(width: 28, height: 24)
                                (Text("Devoirs suivis et ")
                                 + Text("contrôles repérés").foregroundStyle(p.accent).fontWeight(.bold)
                                 + Text("."))
                                    .fixedSize(horizontal: false, vertical: true)
                            }

                            HStack(alignment: .center, spacing: 10) {
                                Image(systemName: "calendar")
                                    .font(.system(size: 16, weight: .semibold))
                                    .foregroundStyle(p.accent)
                                    .frame(width: 28, height: 24)
                                Text("Emploi du temps et messages réunis.")
                                    .fixedSize(horizontal: false, vertical: true)
                            }

                            HStack(alignment: .center, spacing: 10) {
                                Image(systemName: "paintpalette")
                                    .font(.system(size: 16, weight: .semibold))
                                    .foregroundStyle(p.accent)
                                    .frame(width: 28, height: 24)
                                Text("Personnalisation (thèmes, icônes, couleurs).")
                                    .fixedSize(horizontal: false, vertical: true)
                            }
                        }
                        .font(theme.uiFont(size: 13.5))
                        .foregroundStyle(p.muted)
                    }

                    // Formulaire sobre
                    VStack(spacing: 12) {
                        VStack(alignment: .leading, spacing: 4) {
                            Text("Identifiant EcoleDirecte")
                                .font(theme.uiFont(size: 12))
                                .foregroundStyle(p.muted)
                            TextField("prenom.nom", text: $identifier)
                                .textContentType(.username)
                                .textInputAutocapitalization(.never)
                                .autocorrectionDisabled()
                                .submitLabel(.next)
                                .focused($focusedField, equals: .identifier)
                                .onSubmit {
                                    focusedField = showPassword ? .visiblePassword : .securePassword
                                }
                                .font(theme.uiFont(size: 16))
                        }
                        .padding(14)
                        .notEdCard(theme: theme)

                        VStack(alignment: .leading, spacing: 4) {
                            Text("Mot de passe")
                                .font(theme.uiFont(size: 12))
                                .foregroundStyle(p.muted)
                            HStack(spacing: 8) {
                                ZStack(alignment: .leading) {
                                    // Les deux champs restent montés pour éviter la destruction du UITextField
                                    // (qui déclenchait l'invite « Enregistrer le mot de passe » prématurément).
                                    SecureField("••••••••", text: $password)
                                        .textContentType(.password)
                                        .textInputAutocapitalization(.never)
                                        .autocorrectionDisabled()
                                        .submitLabel(.go)
                                        .focused($focusedField, equals: .securePassword)
                                        .onSubmit {
                                            if !identifier.trimmingCharacters(in: .whitespaces).isEmpty && !password.isEmpty {
                                                Task { await appState.login(identifier: identifier, password: password) }
                                            }
                                        }
                                        .opacity(showPassword ? 0 : 1)
                                        .allowsHitTesting(!showPassword)
                                        .accessibilityHidden(showPassword)

                                    TextField("••••••••", text: $password)
                                        .textContentType(.none)
                                        .textInputAutocapitalization(.never)
                                        .autocorrectionDisabled()
                                        .submitLabel(.go)
                                        .focused($focusedField, equals: .visiblePassword)
                                        .onSubmit {
                                            if !identifier.trimmingCharacters(in: .whitespaces).isEmpty && !password.isEmpty {
                                                Task { await appState.login(identifier: identifier, password: password) }
                                            }
                                        }
                                        .opacity(showPassword ? 1 : 0)
                                        .allowsHitTesting(showPassword)
                                        .accessibilityHidden(!showPassword)
                                }
                                .font(theme.uiFont(size: 16))

                                Button {
                                    let wasFocused = focusedField == .securePassword || focusedField == .visiblePassword
                                    showPassword.toggle()
                                    if wasFocused {
                                        focusedField = showPassword ? .visiblePassword : .securePassword
                                    }
                                } label: {
                                    Image(systemName: showPassword ? "eye.slash" : "eye")
                                        .font(.system(size: 16, weight: .medium))
                                        .foregroundStyle(p.muted)
                                        .frame(width: 32, height: 32)
                                        .contentShape(Rectangle())
                                }
                                .buttonStyle(.plain)
                                .accessibilityLabel(showPassword ? "Masquer le mot de passe" : "Afficher le mot de passe")
                            }
                        }
                        .padding(14)
                        .notEdCard(theme: theme)
                    }

                    if let error = appState.errorMessage {
                        Text(error)
                            .font(.footnote)
                            .foregroundStyle(p.accent)
                            .multilineTextAlignment(.center)
                            .padding(.horizontal, 8)
                    }

                    Button {
                        Task { await appState.login(identifier: identifier, password: password) }
                    } label: {
                        Group {
                            if appState.isLoading {
                                ProgressView().tint(.white)
                            } else {
                                Text("Se connecter")
                                    .font(theme.uiFont(size: 16, weight: .bold))
                            }
                        }
                        .foregroundStyle(p.onAccent)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 15)
                        .background(Capsule().fill(p.accent))
                    }
                    .disabled(identifier.trimmingCharacters(in: .whitespaces).isEmpty || password.isEmpty || appState.isLoading)
                    .opacity((identifier.isEmpty || password.isEmpty) ? 0.55 : 1)

                    // 3 vignettes de confiance (visuelles et rassurantes)
                    HStack(spacing: 8) {
                        trustVignette(
                            icon: "slash.circle",
                            title: "Sans pub",
                            subtitle: "Jamais",
                            tint: Color(red: 0.863, green: 0.149, blue: 0.149),
                            theme: theme
                        )

                        trustVignette(
                            icon: "lock.shield",
                            title: "100 % local",
                            subtitle: "Keychain iOS",
                            tint: Color(red: 0.086, green: 0.639, blue: 0.290),
                            theme: theme
                        )

                        if let repoURL = URL(string: "https://github.com/rrigaud/notED") {
                            Link(destination: repoURL) {
                                trustVignette(
                                    icon: "chevron.left.forwardslash.chevron.right",
                                    title: "Open source",
                                    subtitle: "Licence MIT",
                                    tint: Color(red: 0.118, green: 0.227, blue: 0.541),
                                    theme: theme
                                )
                            }
                            .buttonStyle(.plain)
                        }
                    }

                    Divider()
                        .padding(.horizontal, 24)

                    // Mode Démo (validation App Store + découverte)
                    Button {
                        appState.enterDemoMode()
                    } label: {
                        Text("Tester avec un profil exemple →")
                            .font(theme.uiFont(size: 14, weight: .semibold))
                            .foregroundStyle(p.accent)
                    }

                    Spacer(minLength: 24)
                }
                .padding(.horizontal, 24)
                .frame(maxWidth: 440)
            }
        }
        .sheet(isPresented: Binding(
            get: { appState.activeChallenge != nil },
            set: { if !$0 { appState.cancelDoubleAuth() } }
        )) {
            if let challenge = appState.activeChallenge {
                DoubleAuthSheet(challenge: challenge, theme: theme) { chosen in
                    Task { await appState.submitDoubleAuth(proposition: chosen) }
                }
                .presentationDetents([.fraction(0.82), .large])
                .presentationDragIndicator(.visible)
            }
        }
    }
    private func trustVignette(
        icon: String,
        title: String,
        subtitle: String,
        tint: Color,
        theme: NotEdThemeID
    ) -> some View {
        let p = theme.palette
        let isDark = theme.preferredColorScheme == .dark
        let iconTint = isDark ? tint.opacity(0.95) : tint

        return VStack(spacing: 4) {
            Image(systemName: icon)
                .font(.system(size: 13, weight: .bold))
                .foregroundStyle(isDark ? .white : iconTint)
                .frame(width: 28, height: 28)
                .background(Circle().fill(iconTint.opacity(isDark ? 0.30 : 0.13)))

            Text(title)
                .font(theme.uiFont(size: 11, weight: .bold))
                .foregroundStyle(p.text)
                .lineLimit(1)
                .minimumScaleFactor(0.85)

            Text(subtitle)
                .font(theme.uiFont(size: 9.5))
                .foregroundStyle(p.muted)
                .lineLimit(1)
                .minimumScaleFactor(0.85)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 9)
        .padding(.horizontal, 4)
        .background(
            RoundedRectangle(cornerRadius: min(14, p.cornerRadius), style: .continuous)
                .fill(p.cardFill)
        )
        .overlay(
            RoundedRectangle(cornerRadius: min(14, p.cornerRadius), style: .continuous)
                .stroke(p.cardBorder, lineWidth: 1)
        )
    }
}

struct DoubleAuthSheet: View {
    let challenge: DoubleAuthChallenge
    let theme: NotEdThemeID
    let onSubmit: (String) -> Void

    @State private var selectedIndex: Int?

    var body: some View {
        let p = theme.palette
        VStack(spacing: 0) {
            ScrollView {
                VStack(spacing: 16) {
                    VStack(spacing: 8) {
                        Circle()
                            .fill(p.accent)
                            .frame(width: 44, height: 44)
                            .overlay(Text("?").font(.title2.bold()).foregroundStyle(p.onAccent))

                        Text("Petite vérification EcoleDirecte")
                            .font(theme.uiFont(size: 17, weight: .bold))
                            .multilineTextAlignment(.center)
                        Text(challenge.question)
                            .font(theme.uiFont(size: 15))
                            .foregroundStyle(.secondary)
                            .multilineTextAlignment(.center)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .padding(.top, 20)

                    LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 10) {
                        ForEach(Array(challenge.propositions.enumerated()), id: \.offset) { index, prop in
                            let isSelected = selectedIndex == index
                            Button {
                                selectedIndex = index
                            } label: {
                                Text(prop)
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundStyle(isSelected ? p.accent : p.text)
                                    .multilineTextAlignment(.center)
                                    .frame(maxWidth: .infinity, minHeight: 44)
                                    .padding(.vertical, 8)
                                    .padding(.horizontal, 8)
                                    .background(
                                        RoundedRectangle(cornerRadius: 14, style: .continuous)
                                            .fill(isSelected ? p.accentSoft : p.cardFill)
                                    )
                                    .overlay(
                                        RoundedRectangle(cornerRadius: 14, style: .continuous)
                                            .stroke(isSelected ? p.accent : p.cardBorder, lineWidth: isSelected ? 2 : 1)
                                    )
                            }
                            .buttonStyle(.plain)
                        }
                    }

                    Text("Demandé une seule fois : cet appareil sera ensuite mémorisé.")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .multilineTextAlignment(.center)
                        .padding(.bottom, 8)
                }
                .padding(.horizontal, 20)
            }

            // Bouton Valider toujours visible en bas du sheet
            VStack(spacing: 0) {
                Divider()
                Button {
                    if let idx = selectedIndex {
                        let rawOrDecoded = idx < challenge.rawPropositions.count
                            ? challenge.rawPropositions[idx]
                            : challenge.propositions[idx]
                        onSubmit(rawOrDecoded)
                    }
                } label: {
                    Text("Valider")
                        .font(theme.uiFont(size: 16, weight: .bold))
                        .foregroundStyle(p.onAccent)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 14)
                        .background(Capsule().fill(p.accent))
                }
                .disabled(selectedIndex == nil)
                .opacity(selectedIndex == nil ? 0.5 : 1)
                .padding(.horizontal, 20)
                .padding(.vertical, 12)
            }
        }
    }
}

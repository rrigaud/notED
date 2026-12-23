import SwiftUI
import NotEdShared

struct LoginView: View {
    @EnvironmentObject private var appState: AppState
    @State private var identifier = ""
    @State private var password = ""
    @State private var showPassword = false

    var body: some View {
        let theme = appState.activeTheme
        let p = theme.palette

        ZStack {
            ThemeBackgroundView(theme: theme)

            ScrollView {
                VStack(spacing: 24) {
                    Spacer(minLength: 36)

                    // Logo notED
                    VStack(spacing: 8) {
                        NotEdLogoView(theme: theme, size: 44)
                        Text("Tes notes et moyennes EcoleDirecte, en un coup d’œil.")
                            .font(theme.uiFont(size: 15))
                            .foregroundStyle(p.muted)
                            .multilineTextAlignment(.center)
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
                                .font(theme.uiFont(size: 16))
                        }
                        .padding(14)
                        .notEdCard(theme: theme)

                        VStack(alignment: .leading, spacing: 4) {
                            Text("Mot de passe")
                                .font(theme.uiFont(size: 12))
                                .foregroundStyle(p.muted)
                            HStack {
                                Group {
                                    if showPassword {
                                        TextField("••••••••", text: $password)
                                    } else {
                                        SecureField("••••••••", text: $password)
                                    }
                                }
                                .font(theme.uiFont(size: 16))
                                .textContentType(.password)
                                .textInputAutocapitalization(.never)
                                .autocorrectionDisabled()

                                Button {
                                    showPassword.toggle()
                                } label: {
                                    Text(showPassword ? "Masquer" : "Voir")
                                        .font(theme.uiFont(size: 12, weight: .semibold))
                                        .foregroundStyle(p.muted)
                                }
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

                    // Mention confidentialité rassurante
                    HStack(spacing: 6) {
                        Image(systemName: "lock.fill")
                            .font(.caption)
                        Text("Stocké uniquement sur ton téléphone.")
                            .font(theme.uiFont(size: 12))
                    }
                    .foregroundStyle(p.muted)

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
                .presentationDetents([.medium])
            }
        }
    }
}

private struct DoubleAuthSheet: View {
    let challenge: DoubleAuthChallenge
    let theme: NotEdThemeID
    let onSubmit: (String) -> Void

    @State private var selectedProposition: String?

    var body: some View {
        let p = theme.palette
        VStack(spacing: 18) {
            VStack(spacing: 8) {
                Circle()
                    .fill(p.accent)
                    .frame(width: 44, height: 44)
                    .overlay(Text("?").font(.title2.bold()).foregroundStyle(p.onAccent))

                Text("Petite vérification EcoleDirecte")
                    .font(theme.uiFont(size: 17, weight: .bold))
                Text(challenge.question)
                    .font(theme.uiFont(size: 15))
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
            }
            .padding(.top, 12)

            LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 10) {
                ForEach(challenge.propositions, id: \.self) { prop in
                    let isSelected = selectedProposition == prop
                    Button {
                        selectedProposition = prop
                    } label: {
                        Text(prop)
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(isSelected ? p.accent : p.text)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 14)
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

            Button {
                if let choice = selectedProposition {
                    onSubmit(choice)
                }
            } label: {
                Text("Valider")
                    .font(.headline)
                    .foregroundStyle(p.onAccent)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 14)
                    .background(Capsule().fill(p.accent))
            }
            .disabled(selectedProposition == nil)
            .opacity(selectedProposition == nil ? 0.5 : 1)

            Text("Demandé une seule fois : cet appareil sera ensuite mémorisé.")
                .font(.caption)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)

            Spacer()
        }
        .padding(.horizontal, 20)
    }
}

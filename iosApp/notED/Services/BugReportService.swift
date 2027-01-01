import SwiftUI
import NotEdShared

/// Configuration du Google Form de rapport d'incident anonymisé.
/// Il suffit de coller l'URL `formResponse` et les 4 identifiants `entry.XXXXX` ci-dessous.
enum BugReportConfig {
    static let formResponseURL = "https://docs.google.com/forms/d/e/1FAIpQLSenK8Ia58LQRm2PV_AiECx-rpiIlSV1zcqE2Wo9Bc-NhU74lA/formResponse"

    static let entryApp = "entry.2119693144"
    static let entryVersion = "entry.389620985"
    static let entryContext = "entry.1030968637"
    static let entryReportJson = "entry.88451241"

    static var isConfigured: Bool {
        !formResponseURL.isEmpty && !entryReportJson.isEmpty
    }
}

enum BugReportCategory: String, CaseIterable, Identifiable {
    case bug = "bug"
    case idea = "idea"

    var id: String { rawValue }

    var label: String {
        switch self {
        case .bug: return "Bug"
        case .idea: return "Idée d'amélioration"
        }
    }
}

enum BugReportBuilder {
    static func effectiveContext(baseContext: String, category: BugReportCategory) -> String {
        "\(baseContext)_\(category.rawValue)"
    }

    static func buildJson(
        context: String,
        category: BugReportCategory = .bug,
        accountTypeLabel: String,
        userNote: String = "",
        errorMessage: String? = nil
    ) -> String {
        let appVersion = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "?"
        let buildNumber = Bundle.main.infoDictionary?["CFBundleVersion"] as? String ?? "?"
        let osVersion = UIDevice.current.systemVersion
        let deviceKind = UIDevice.current.userInterfaceIdiom == .pad ? "iPad" : "iPhone"
        let trimmedNote = userNote.trimmingCharacters(in: .whitespacesAndNewlines)

        let isoFormatter = ISO8601DateFormatter()
        isoFormatter.formatOptions = [.withInternetDateTime]

        let resolvedContext = effectiveContext(baseContext: context, category: category)
        var payload: [String: Any] = [
            "app": "notED",
            "platform": "iOS",
            "appVersion": "\(appVersion) (\(buildNumber))",
            "osVersion": osVersion,
            "device": deviceKind,
            "accountType": accountTypeLabel,
            "category": category.rawValue,
            "context": resolvedContext,
            "timestamp": isoFormatter.string(from: Date())
        ]
        if category == .bug {
            payload["recentEvents"] = DiagnosticLogBuffer.shared.snapshot()
            if let errorMessage, !errorMessage.isEmpty {
                payload["errorMessage"] = String(errorMessage.prefix(300))
            }
        }
        if !trimmedNote.isEmpty {
            payload["userNote"] = String(trimmedNote.prefix(1000))
        }

        guard let data = try? JSONSerialization.data(withJSONObject: payload, options: [.prettyPrinted, .sortedKeys]),
              let string = String(data: data, encoding: .utf8) else {
            return "{}"
        }
        return string
    }
}

enum BugReportSubmitState: Equatable {
    case idle
    case sending
    case sent
    case failed(String)
}

enum BugReportSender {
    static func send(context: String, jsonReport: String) async -> BugReportSubmitState {
        guard BugReportConfig.isConfigured,
              let url = URL(string: BugReportConfig.formResponseURL) else {
            return .failed("Adresse du formulaire Google non configurée.")
        }

        let appVersion = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "?"
        let buildNumber = Bundle.main.infoDictionary?["CFBundleVersion"] as? String ?? "?"
        let osVersion = await MainActor.run { UIDevice.current.systemVersion }
        let versionSummary = "iOS \(osVersion) · v\(appVersion) (\(buildNumber))"

        var items: [URLQueryItem] = []
        if !BugReportConfig.entryApp.isEmpty {
            items.append(URLQueryItem(name: BugReportConfig.entryApp, value: "notED"))
        }
        if !BugReportConfig.entryVersion.isEmpty {
            items.append(URLQueryItem(name: BugReportConfig.entryVersion, value: versionSummary))
        }
        if !BugReportConfig.entryContext.isEmpty {
            items.append(URLQueryItem(name: BugReportConfig.entryContext, value: context))
        }
        items.append(URLQueryItem(name: BugReportConfig.entryReportJson, value: jsonReport))

        var components = URLComponents()
        components.queryItems = items
        let bodyString = components.percentEncodedQuery ?? ""

        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.timeoutInterval = 15
        request.setValue("application/x-www-form-urlencoded; charset=utf-8", forHTTPHeaderField: "Content-Type")
        request.httpBody = bodyString.data(using: .utf8)

        do {
            let (_, response) = try await URLSession.shared.data(for: request)
            if let http = response as? HTTPURLResponse, (200...399).contains(http.statusCode) {
                return .sent
            }
            return .failed("L’envoi a échoué. Réessaie dans un instant.")
        } catch {
            return .failed("Connexion impossible pour envoyer le rapport.")
        }
    }
}

/// Fenêtre modale simple et transparente d'envoi d'un rapport d'incident anonymisé en 1 clic.
struct BugReportSheetView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.dismiss) private var dismiss

    let context: String
    var errorMessage: String? = nil
    var isEmbedded: Bool = false

    @State private var category: BugReportCategory = .bug
    @State private var userNote = ""
    @State private var showPreview = false
    @State private var submitState: BugReportSubmitState = .idle

    private var showsCategoryPicker: Bool {
        errorMessage == nil
    }

    private var resolvedContext: String {
        BugReportBuilder.effectiveContext(baseContext: context, category: category)
    }

    private var accountTypeLabel: String {
        if appState.isDemoMode { return "demo" }
        return appState.isFamilyAccount ? "parent" : "eleve"
    }

    private var canSubmit: Bool {
        if submitState == .sending { return false }
        let hasNote = !userNote.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        if category == .idea { return hasNote }
        return hasNote || (errorMessage?.isEmpty == false)
    }

    private var reportJson: String {
        BugReportBuilder.buildJson(
            context: context,
            category: category,
            accountTypeLabel: accountTypeLabel,
            userNote: userNote,
            errorMessage: errorMessage
        )
    }

    var body: some View {
        let theme = appState.activeTheme
        let pageTitle = showsCategoryPicker ? "Bug ou idée" : "Signaler un problème"

        if isEmbedded {
            formScrollContent(theme: theme)
                .background {
                    ThemeBackgroundView(theme: theme)
                }
                .navigationTitle(pageTitle)
                .navigationBarTitleDisplayMode(.inline)
                .toolbar(.visible, for: .navigationBar)
        } else {
            NavigationStack {
                formScrollContent(theme: theme)
                    .background {
                        ThemeBackgroundView(theme: theme)
                    }
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button("Fermer") { dismiss() }
                        }
                    }
            }
            .preferredColorScheme(theme.preferredColorScheme)
            .modifier(OptionalThemeFontModifier(font: theme.uiBaseFont))
            .presentationDragIndicator(.visible)
        }
    }

    private func formScrollContent(theme: NotEdThemeID) -> some View {
        let p = theme.palette
        let green = Color(red: 0.086, green: 0.639, blue: 0.290)
        let isIdea = category == .idea

        return ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    VStack(alignment: .leading, spacing: 6) {
                        Label(
                            isIdea ? "Proposer une amélioration" : "Signaler un bug",
                            systemImage: isIdea ? "lightbulb.fill" : "exclamationmark.bubble.fill"
                        )
                        .font(theme.uiFont(size: 16, weight: .bold))
                        .foregroundStyle(p.text)

                        Text(
                            isIdea
                                ? "Partage une idée pour améliorer notED. Envoi 100 % anonyme : aucun nom, aucune note, aucun devoir, aucun message et aucun journal technique."
                                : "Décris le souci rencontré. Envoie uniquement des informations techniques anonymisées : aucun nom, aucune note, aucun devoir, aucun message et aucun mot de passe."
                        )
                        .font(theme.uiFont(size: 13))
                        .foregroundStyle(p.muted)
                        .fixedSize(horizontal: false, vertical: true)
                    }

                    if showsCategoryPicker && submitState != .sent {
                        Picker("Type", selection: $category) {
                            ForEach(BugReportCategory.allCases) { item in
                                Text(item.label).tag(item)
                            }
                        }
                        .pickerStyle(.segmented)
                        .onChange(of: category) { _, _ in
                            if case .failed = submitState {
                                submitState = .idle
                            }
                        }
                    }

                    VStack(alignment: .leading, spacing: 6) {
                        Text(
                            isIdea
                                ? "Ton idée"
                                : (errorMessage == nil ? "Décris le bug" : "Détail (facultatif)")
                        )
                        .font(theme.uiFont(size: 12, weight: .semibold))
                        .foregroundStyle(p.muted)

                        TextField(
                            isIdea
                                ? "Ex. : ce serait pratique de pouvoir…"
                                : "Ex. : la page Devoirs affiche une erreur…",
                            text: $userNote,
                            axis: .vertical
                        )
                        .lineLimit(3...6)
                        .font(theme.uiFont(size: 13.5))
                        .padding(11)
                        .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(p.cardFill))
                        .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).stroke(p.cardBorder, lineWidth: 1))

                        Text("Formulaire anonyme : nous ne pourrons pas te répondre individuellement. Merci de ne saisir aucune donnée personnelle.")
                            .font(theme.uiFont(size: 11))
                            .foregroundStyle(p.muted)
                    }

                    // Aperçu transparent avant envoi
                    VStack(alignment: .leading, spacing: 8) {
                        Button {
                            withAnimation(.snappy(duration: 0.2)) {
                                showPreview.toggle()
                            }
                        } label: {
                            HStack(spacing: 6) {
                                Image(systemName: showPreview ? "chevron.down" : "chevron.right")
                                    .font(.system(size: 11, weight: .bold))
                                Text("Voir exactement ce qui sera envoyé")
                                    .font(theme.uiFont(size: 12.5, weight: .semibold))
                            }
                            .foregroundStyle(p.accent)
                        }
                        .buttonStyle(.plain)

                        if showPreview {
                            ScrollView(.horizontal, showsIndicators: true) {
                                Text(reportJson)
                                    .font(.system(size: 10.5, design: .monospaced))
                                    .foregroundStyle(p.text)
                                    .textSelection(.enabled)
                                    .padding(10)
                            }
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(RoundedRectangle(cornerRadius: 10, style: .continuous).fill(p.cardFill))
                            .overlay(RoundedRectangle(cornerRadius: 10, style: .continuous).stroke(p.cardBorder, lineWidth: 0.9))
                        }
                    }

                    switch submitState {
                    case .sent:
                        HStack(spacing: 8) {
                            Image(systemName: "checkmark.circle.fill")
                                .foregroundStyle(green)
                            Text(isIdea ? "Merci ! Ton idée a bien été envoyée." : "Merci ! Ton signalement anonymisé a bien été envoyé.")
                                .font(theme.uiFont(size: 13.5, weight: .semibold))
                                .foregroundStyle(green)
                        }
                        .frame(maxWidth: .infinity, alignment: .center)
                        .padding(.vertical, 12)
                        .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(green.opacity(0.12)))

                    case .failed(let msg):
                        Text(msg)
                            .font(theme.uiFont(size: 12.5, weight: .medium))
                            .foregroundStyle(Color.orange)
                            .multilineTextAlignment(.center)
                            .frame(maxWidth: .infinity)
                    default:
                        EmptyView()
                    }

                    if submitState != .sent {
                        Button {
                            guard canSubmit else { return }
                            submitState = .sending
                            let ctx = resolvedContext
                            let json = reportJson
                            Task {
                                let result = await BugReportSender.send(context: ctx, jsonReport: json)
                                await MainActor.run {
                                    submitState = result
                                }
                            }
                        } label: {
                            HStack(spacing: 8) {
                                if submitState == .sending {
                                    ProgressView().controlSize(.small).tint(p.onAccent)
                                } else {
                                    Image(systemName: "paperplane.fill")
                                        .font(.system(size: 13, weight: .semibold))
                                }
                                Text(
                                    submitState == .sending
                                        ? "Envoi…"
                                        : (isIdea ? "Envoyer l'idée" : "Envoyer le signalement")
                                )
                                .font(theme.uiFont(size: 14, weight: .bold))
                            }
                            .foregroundStyle(p.onAccent)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 12)
                            .background(Capsule().fill(canSubmit ? p.accent : p.accent.opacity(0.4)))
                        }
                        .buttonStyle(.plain)
                        .disabled(!canSubmit)
                    } else {
                        Button {
                            dismiss()
                        } label: {
                            Text(isEmbedded ? "Retour aux réglages" : "Fermer")
                                .font(theme.uiFont(size: 14, weight: .semibold))
                                .foregroundStyle(p.text)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 11)
                                .background(Capsule().fill(p.cardFill))
                                .overlay(Capsule().stroke(p.cardBorder, lineWidth: 1))
                        }
                        .buttonStyle(.plain)
                    }

                    if !BugReportConfig.isConfigured {
                        ShareLink(item: reportJson) {
                            Label("Partager le JSON manuellement", systemImage: "square.and.arrow.up")
                                .font(theme.uiFont(size: 12.5, weight: .semibold))
                                .foregroundStyle(p.muted)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 8)
                        }
                    }
                }
                .padding(16)
            }
    }
}

/// Bouton discret autonome « Signaler ce problème » à placer à côté de « Réessayer » sur les écrans d'erreur.
struct ReportProblemButton: View {
    @EnvironmentObject private var appState: AppState
    let context: String
    var errorMessage: String? = nil
    var isEmbedded: Bool = false

    @State private var isPresented = false

    var body: some View {
        let theme = appState.activeTheme
        let p = theme.palette
        Button {
            isPresented = true
        } label: {
            Text("Signaler ce problème")
                .font(theme.uiFont(size: 12, weight: .semibold))
                .foregroundStyle(p.muted)
                .padding(.horizontal, 12)
                .padding(.vertical, 5)
                .overlay(Capsule().stroke(p.cardBorder, lineWidth: 0.9))
        }
        .buttonStyle(.plain)
        .sheet(isPresented: $isPresented) {
            BugReportSheetView(context: context, errorMessage: errorMessage)
                .environmentObject(appState)
        }
    }
}

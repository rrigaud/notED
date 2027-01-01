import SwiftUI
import NotEdShared

/// Page Messagerie en lecture seule : dossiers (réception, envoyés, brouillons, archivés, classeurs perso),
/// filtre par matière / Autre, et liste des messages avec pastille matière + expéditeur + date + PJ.
struct MessagesView: View {
    @EnvironmentObject private var appState: AppState
    @EnvironmentObject private var storeKit: StoreKitManager
    @Environment(\.colorScheme) private var colorScheme

    /// `nil` = `TOUS` · `"__OTHER__"` = `Autre` · sinon code matière.
    @State private var selectedFilterKey: String?
    @State private var availableWidth: CGFloat = 390
    @State private var selectedAttachmentName: String?
    @State private var previewFile: PreviewableFile?
    @State private var isDownloadingAttachment = false
    @State private var openedMessage: MailMessage?
    @State private var openedMessageDetail: MessageDetail?
    @State private var isLoadingDetail = false

    private static let otherFilterKey = "__OTHER__"

    private var isWide: Bool {
        availableWidth >= 600
    }

    var body: some View {
        let theme = appState.activeTheme
        let p = theme.palette
        let isDark = (theme.preferredColorScheme ?? colorScheme) == .dark
        let effectivePro = appState.effectiveIsProUnlocked(storeKit: storeKit)

        let folderPicker = AnyView(folderMenu(theme: theme))

        NavigationStack {
            ZStack {
            VStack(spacing: 0) {
                SharedHeaderView(
                    appState: appState,
                    showPeriodBar: false,
                    customSegmentPicker: effectivePro ? folderPicker : nil
                )

                if !effectivePro {
                    ProLockedFeatureView(
                        icon: "envelope.badge.fill",
                        title: "Messages",
                        description: "Consulte tous les messages de l'établissement et des professeurs, filtrés par matière, avec le Pack PRO.",
                        theme: theme,
                        priceLabel: storeKit.displayPrice,
                        isPurchasing: storeKit.isPurchasing,
                        onUnlock: { appState.openPackProSettings() },
                        onRestore: { Task { await storeKit.restorePurchases() } }
                    )
                } else {
                if let payload = appState.messagesPayload, !payload.messages.isEmpty {
                    let filterItems = buildFilterItems(from: payload.messages)
                    if !filterItems.subjects.isEmpty || filterItems.hasOther {
                        filterBar(
                            subjects: filterItems.subjects,
                            hasOther: filterItems.hasOther,
                            theme: theme,
                            isDark: isDark
                        )
                    }
                }

                ZStack(alignment: .top) {
                    if let payload = appState.messagesPayload {
                        let visibleMessages = filteredMessages(from: payload.messages)
                        if visibleMessages.isEmpty {
                            ScrollView {
                                VStack(spacing: 10) {
                                    Spacer(minLength: 90)
                                    Image(systemName: appState.selectedMessageFolder.systemImage)
                                        .font(.system(size: 36, weight: .light))
                                        .foregroundStyle(p.muted.opacity(0.7))
                                    Text(emptyMessageText)
                                        .font(theme.uiFont(size: 14))
                                        .foregroundStyle(p.muted)
                                        .multilineTextAlignment(.center)
                                }
                                .frame(maxWidth: .infinity)
                                .padding(.horizontal, 24)
                            }
                            .refreshable {
                                await appState.refreshMessages()
                            }
                        } else {
                            ScrollView {
                                LazyVStack(spacing: 12) {
                                    ForEach(visibleMessages, id: \.id) { message in
                                        let resolved = appState.resolveSubject(forSenderName: message.senderName)
                                        MessageCardView(
                                            message: message,
                                            isRead: appState.isMessageRead(message),
                                            resolvedSubject: resolved,
                                            subjectIcon: resolved.map { appState.subjectIcon(forCode: $0.code, name: $0.name) },
                                            subjectColor: resolved.map { appState.subjectColor(forCode: $0.code, name: $0.name).color },
                                            theme: theme,
                                            isDark: isDark,
                                            formattedDate: Self.compactDateLabel(message.date),
                                            onTapCard: {
                                                openMessage(message)
                                            },
                                            onTapAttachments: {
                                                if message.attachments.count == 1, let first = message.attachments.first {
                                                    openAttachment(first)
                                                } else {
                                                    openMessage(message)
                                                }
                                            }
                                        )
                                    }

                                    Color.clear.frame(height: 120)
                                }
                                .padding(.horizontal, 16)
                                .padding(.top, 6)
                                .padding(.bottom, 24)
                            }
                            .refreshable {
                                await appState.refreshMessages()
                            }
                        }
                    } else if appState.isLoadingMessages {
                        VStack {
                            Spacer()
                            ProgressView("Chargement des messages…")
                                .font(theme.uiFont(size: 14))
                            Spacer()
                        }
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                    } else {
                        ScrollView {
                            VStack(spacing: 12) {
                                Spacer(minLength: 90)
                                Image(systemName: "envelope")
                                    .font(.system(size: 36, weight: .light))
                                    .foregroundStyle(p.muted.opacity(0.7))
                                Text(appState.messagesError ?? "Tire vers le bas pour charger la messagerie.")
                                    .font(theme.uiFont(size: 14))
                                    .foregroundStyle(p.muted)
                                    .multilineTextAlignment(.center)
                                Button {
                                    Task { await appState.refreshMessages() }
                                } label: {
                                    Text("Charger")
                                        .font(theme.uiFont(size: 13, weight: .semibold))
                                        .foregroundStyle(p.onAccent)
                                        .padding(.horizontal, 18)
                                        .padding(.vertical, 8)
                                        .background(Capsule().fill(p.accent))
                                }
                                .buttonStyle(.plain)

                                if let err = appState.messagesError {
                                    ReportProblemButton(context: "messages_error", errorMessage: err)
                                }
                            }
                            .frame(maxWidth: .infinity)
                            .padding(.horizontal, 24)
                        }
                        .refreshable {
                            await appState.refreshMessages()
                        }
                    }

                    MessagesSyncToastView(appState: appState, theme: theme)
                        .padding(.top, 8)
                        .zIndex(30)

                    if isDownloadingAttachment {
                        downloadingBanner(theme: theme)
                            .padding(.top, 8)
                            .zIndex(35)
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
            }
            .background {
                ThemeBackgroundView(theme: theme)
            }
            }
            .onGeometryChange(for: CGFloat.self) { proxy in
                proxy.size.width
            } action: { newWidth in
                if abs(newWidth - availableWidth) > 1 {
                    availableWidth = newWidth
                }
            }
            .onChange(of: appState.selectedStudent?.id) { _, _ in
                selectedFilterKey = nil
                openedMessage = nil
                openedMessageDetail = nil
            }
            .toolbar(.hidden, for: .navigationBar)
            .sheet(isPresented: Binding(
                get: { openedMessage != nil },
                set: { if !$0 { openedMessage = nil } }
            )) {
                if let message = openedMessage {
                    MessageDetailSheetView(
                        message: message,
                        detail: openedMessageDetail,
                        isLoadingDetail: isLoadingDetail,
                        appState: appState,
                        theme: theme,
                        isDark: isDark,
                        onClose: {
                            openedMessage = nil
                        }
                    )
                    .preferredColorScheme(theme.preferredColorScheme)
                    .modifier(OptionalThemeFontModifier(font: theme.uiBaseFont))
                }
            }
            .alert(
                "Pièce jointe sur EcoleDirecte",
                isPresented: Binding(
                    get: { selectedAttachmentName != nil },
                    set: { if !$0 { selectedAttachmentName = nil } }
                )
            ) {
                Button("Compris", role: .cancel) {
                    selectedAttachmentName = nil
                }
            } message: {
                Text("Pour consulter ou télécharger \(selectedAttachmentName ?? "ce document"), ouvre l’application officielle EcoleDirecte.")
            }
            .sheet(item: $previewFile) { item in
                QuickLookPreviewSheet(url: item.url)
                    .ignoresSafeArea()
            }
            .task {
                if appState.messagesPayload == nil && !appState.isLoadingMessages {
                    await appState.refreshMessages()
                }
            }
        }
    }

    private func openMessage(_ message: MailMessage) {
        appState.markMessageReadLocally(message)
        openedMessageDetail = appState.messageDetailsCache[message.id]
        isLoadingDetail = openedMessageDetail == nil && message.contentText.isEmpty
        openedMessage = message
        Task {
            let detail = await appState.loadMessageDetail(for: message)
            await MainActor.run {
                if openedMessage?.id == message.id {
                    openedMessageDetail = detail
                    isLoadingDetail = false
                }
            }
        }
    }

    private func openAttachment(_ attachment: MessageAttachment) {
        guard !isDownloadingAttachment else { return }
        let fileType = attachment.type.isEmpty ? "PIECE_JOINTE" : attachment.type
        let rawName = attachment.libelle.trimmingCharacters(in: .whitespacesAndNewlines)
        isDownloadingAttachment = true
        Task {
            let url = await appState.downloadAttachmentToTempFile(
                fileId: attachment.id,
                fileType: fileType,
                fileName: rawName
            )
            await MainActor.run {
                isDownloadingAttachment = false
                if let url {
                    previewFile = PreviewableFile(url: url)
                } else {
                    selectedAttachmentName = rawName.isEmpty ? "cette pièce jointe" : "« \(rawName) »"
                }
            }
        }
    }

    private func downloadingBanner(theme: NotEdThemeID) -> some View {
        let p = theme.palette
        return HStack(spacing: 8) {
            ProgressView().controlSize(.mini)
            Text("Téléchargement…")
                .font(theme.uiFont(size: 12, weight: .semibold))
                .foregroundStyle(p.text)
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 8)
        .modifier(MessagesSyncPillSurface(borderColor: p.cardBorder))
        .shadow(color: .black.opacity(0.14), radius: 10, y: 4)
        .allowsHitTesting(false)
    }

    private var emptyMessageText: String {
        if selectedFilterKey != nil {
            return "Aucun message pour ce filtre."
        }
        return "Aucun message dans « \(appState.selectedMessageFolder.label) »."
    }

    private func folderMenu(theme: NotEdThemeID) -> some View {
        let current = appState.selectedMessageFolder
        let customFolders = appState.knownMessageFolders.map {
            MessageFolderSelection(
                type: "received",
                folderId: $0.id,
                label: $0.name,
                systemImage: "folder.fill"
            )
        }

        return Menu {
            ForEach(MessageFolderSelection.builtInFolders) { folder in
                let displayTitle: String = {
                    if let count = appState.knownMessageFolderCounts[folder.type] {
                        return "\(folder.label) (\(count))"
                    }
                    return folder.label
                }()
                Button {
                    selectedFilterKey = nil
                    Task { await appState.refreshMessages(folder: folder) }
                } label: {
                    Label {
                        Text(displayTitle)
                    } icon: {
                        Image(systemName: folder.id == current.id ? "checkmark" : folder.systemImage)
                    }
                }
            }

            if !customFolders.isEmpty {
                Divider()
                ForEach(customFolders) { folder in
                    Button {
                        selectedFilterKey = nil
                        Task { await appState.refreshMessages(folder: folder) }
                    } label: {
                        Label {
                            Text(folder.label)
                        } icon: {
                            Image(systemName: folder.id == current.id ? "checkmark" : folder.systemImage)
                        }
                    }
                }
            }
        } label: {
            HStack(spacing: 6) {
                Image(systemName: current.systemImage)
                    .font(.system(size: 12, weight: .semibold))
                Text(current.label)
                    .font(.system(size: 13, weight: .semibold))
                    .lineLimit(1)
                Image(systemName: "chevron.down")
                    .font(.system(size: 10, weight: .bold))
                    .foregroundStyle(.secondary)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .tint(.primary)
        .modifier(MessagesGlassMenuModifier())
    }

    private func buildFilterItems(from messages: [MailMessage]) -> (subjects: [(code: String, name: String)], hasOther: Bool) {
        var seen: Set<String> = []
        var subjects: [(code: String, name: String)] = []
        var hasOther = false

        for msg in messages {
            if let resolved = appState.resolveSubject(forSenderName: msg.senderName) {
                if seen.insert(resolved.code).inserted {
                    subjects.append(resolved)
                }
            } else {
                hasOther = true
            }
        }
        subjects.sort { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
        return (subjects, hasOther)
    }

    private func filteredMessages(from messages: [MailMessage]) -> [MailMessage] {
        guard let filter = selectedFilterKey else { return messages }
        return messages.filter { msg in
            let resolved = appState.resolveSubject(forSenderName: msg.senderName)
            if filter == Self.otherFilterKey {
                return resolved == nil
            }
            return resolved?.code == filter
        }
    }

    private func filterBar(
        subjects: [(code: String, name: String)],
        hasOther: Bool,
        theme: NotEdThemeID,
        isDark: Bool
    ) -> some View {
        let isAllActive = selectedFilterKey == nil
        let pillMode = appState.subjectPillMode

        return HStack(spacing: 8) {
            Button {
                withAnimation(.snappy(duration: 0.2)) {
                    selectedFilterKey = nil
                }
            } label: {
                HStack(spacing: 5) {
                    Image(systemName: "square.grid.2x2")
                        .font(.system(size: 12, weight: .semibold))
                    Text("TOUS")
                        .font(theme.uiFont(size: 13, weight: .bold))
                        .lineLimit(1)
                }
            }
            .fixedSize(horizontal: true, vertical: false)
            .modifier(NativeMoyButtonModifier(isActive: isAllActive, accent: theme.palette.accent, theme: theme))

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    if hasOther {
                        let isSelected = selectedFilterKey == Self.otherFilterKey
                        Button {
                            withAnimation(.snappy(duration: 0.2)) {
                                selectedFilterKey = Self.otherFilterKey
                            }
                        } label: {
                            OtherSenderBadge(
                                color: theme.palette.muted,
                                pillMode: pillMode,
                                theme: theme,
                                isSelected: isSelected,
                                isDark: isDark,
                                compact: false
                            )
                        }
                        .buttonStyle(.plain)
                    }

                    ForEach(subjects, id: \.code) { subject in
                        let isSelected = selectedFilterKey == subject.code
                        let color = appState.subjectColor(forCode: subject.code, name: subject.name)
                        let icon = appState.subjectIcon(forCode: subject.code, name: subject.name)
                        let pillLabel = (isWide || subject.code.isEmpty) ? subject.name : subject.code

                        Button {
                            withAnimation(.snappy(duration: 0.2)) {
                                selectedFilterKey = subject.code
                            }
                        } label: {
                            SubjectPillBadge(
                                label: pillLabel,
                                icon: icon,
                                color: color.color,
                                pillMode: pillMode,
                                theme: theme,
                                isSelected: isSelected,
                                isDark: isDark,
                                compact: false
                            )
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.vertical, 2)
            }
        }
        .padding(.horizontal, 16)
        .padding(.bottom, 8)
    }

    private static let dateParsers: [DateFormatter] = {
        let formats = ["yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-MM-dd"]
        return formats.map { fmt in
            let df = DateFormatter()
            df.locale = Locale(identifier: "en_US_POSIX")
            df.dateFormat = fmt
            return df
        }
    }()

    private static let compactDateFormatter: DateFormatter = {
        let df = DateFormatter()
        df.locale = Locale(identifier: "fr_FR")
        df.dateFormat = "EEE d MMM"
        return df
    }()

    static func compactDateLabel(_ raw: String) -> String {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return "" }
        for parser in dateParsers {
            if let date = parser.date(from: trimmed) {
                let s = compactDateFormatter.string(from: date)
                return s.prefix(1).uppercased() + s.dropFirst()
            }
        }
        return String(trimmed.prefix(10))
    }

    static func otherSenderLabel(for message: MailMessage) -> String {
        let fn = message.senderFunction.trimmingCharacters(in: .whitespacesAndNewlines)
        if !fn.isEmpty {
            return fn
        }
        switch message.senderRole.trimmingCharacters(in: .whitespacesAndNewlines).uppercased() {
        case "P": return "Professeur"
        case "A": return "Établissement"
        case "E": return "Élève"
        case "1", "2": return "Famille"
        default: return "Autre"
        }
    }

    static func shortOtherSenderLabel(for message: MailMessage) -> String {
        let full = otherSenderLabel(for: message)
        let lower = full.folding(options: [.diacriticInsensitive, .caseInsensitive], locale: Locale(identifier: "fr_FR"))
        if lower.contains("vie scolaire") { return "Vie scol." }
        if lower.contains("direction") || lower.contains("chef d") || lower.contains("principal") || lower.contains("directeur") || lower.contains("proviseur") { return "Dir." }
        if lower.contains("secretar") { return "Secr." }
        if lower.contains("infirm") { return "Infirm." }
        if lower.contains("intend") || lower.contains("comptab") || lower.contains("gestion") { return "Intend." }
        if lower.contains("documental") || lower == "cdi" { return "CDI" }
        if lower.contains("professeur") { return "Prof." }
        if lower.contains("etablissement") { return "Établ." }
        if full.count <= 9 { return full }
        return String(full.prefix(8)) + "…"
    }
}

struct MessageDetailSheetView: View {
    let message: MailMessage
    let detail: MessageDetail?
    let isLoadingDetail: Bool
    @ObservedObject var appState: AppState
    let theme: NotEdThemeID
    let isDark: Bool
    let onClose: () -> Void

    @State private var previewFile: PreviewableFile?
    @State private var isDownloadingAttachment = false
    @State private var failedAttachmentName: String?

    var body: some View {
        let p = theme.palette
        let resolved = appState.resolveSubject(forSenderName: message.senderName)
        let subjectIcon = resolved.map { appState.subjectIcon(forCode: $0.code, name: $0.name) }
        let subjectColor = resolved.map { appState.subjectColor(forCode: $0.code, name: $0.name).color }
        let bodyText = detail?.contentText.isEmpty == false ? detail!.contentText : message.contentText
        let attachments = detail?.attachments.isEmpty == false ? detail!.attachments : message.attachments

        VStack(spacing: 0) {
            HStack(alignment: .center, spacing: 8) {
                HStack(spacing: 6) {
                    if let resolved, let subjectIcon, let subjectColor {
                        SubjectPillBadge(
                            label: resolved.name,
                            icon: subjectIcon,
                            color: subjectColor,
                            pillMode: .iconAndText,
                            theme: theme,
                            isSelected: false,
                            isDark: isDark,
                            compact: true,
                            allowTruncation: true
                        )
                    } else {
                        OtherSenderBadge(
                            label: MessagesView.otherSenderLabel(for: message),
                            color: p.muted,
                            pillMode: .iconAndText,
                            theme: theme,
                            isSelected: false,
                            isDark: isDark,
                            compact: true
                        )
                    }

                    if !message.senderName.isEmpty {
                        Text(message.senderName)
                            .font(theme.uiFont(size: 12.5, weight: .semibold))
                            .foregroundStyle(p.muted)
                            .lineLimit(1)
                    }
                }

                Spacer(minLength: 4)

                Button(action: onClose) {
                    Image(systemName: "xmark.circle.fill")
                        .font(.system(size: 22))
                        .foregroundStyle(p.muted.opacity(0.8))
                }
                .buttonStyle(.plain)
            }
            .padding(.horizontal, 16)
            .padding(.top, 16)
            .padding(.bottom, 12)

            Divider().overlay(p.cardBorder)

            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    HStack(alignment: .firstTextBaseline, spacing: 10) {
                        Text(message.subject)
                            .font(theme.uiFont(size: 16.5, weight: .bold))
                            .foregroundStyle(p.text)
                            .fixedSize(horizontal: false, vertical: true)
                            .frame(maxWidth: .infinity, alignment: .leading)

                        let dateLabel = MessagesView.compactDateLabel(message.date)
                        if !dateLabel.isEmpty {
                            Text(dateLabel)
                                .font(theme.uiFont(size: 11.5, weight: .medium))
                                .foregroundStyle(p.muted)
                                .lineLimit(1)
                                .fixedSize()
                        }
                    }

                    Divider()

                    if !attachments.isEmpty {
                        VStack(alignment: .trailing, spacing: 6) {
                            ForEach(attachments, id: \.id) { doc in
                                Button {
                                    openAttachment(doc)
                                } label: {
                                    HStack(spacing: 6) {
                                        if isDownloadingAttachment {
                                            ProgressView().controlSize(.mini)
                                        } else {
                                            Image(systemName: "paperclip")
                                                .font(.system(size: 11, weight: .semibold))
                                        }
                                        Text(doc.libelle.isEmpty ? "Pièce jointe" : doc.libelle)
                                            .font(theme.uiFont(size: 12, weight: .medium))
                                            .lineLimit(1)
                                    }
                                    .foregroundStyle(p.muted)
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 6)
                                    .overlay(Capsule().stroke(p.cardBorder, lineWidth: 0.9))
                                }
                                .buttonStyle(.plain)
                                .disabled(isDownloadingAttachment)
                            }
                        }
                        .frame(maxWidth: .infinity, alignment: .trailing)

                        Divider()
                    }

                    if isLoadingDetail {
                        HStack(spacing: 8) {
                            ProgressView().controlSize(.small)
                            Text("Chargement du message…")
                                .font(theme.uiFont(size: 13))
                                .foregroundStyle(p.muted)
                        }
                        .frame(maxWidth: .infinity, alignment: .center)
                        .padding(.vertical, 28)
                    } else if bodyText.isEmpty {
                        Text("Aucun contenu texte disponible pour ce message.")
                            .font(theme.uiFont(size: 13.5))
                            .foregroundStyle(p.muted)
                            .padding(.vertical, 12)
                    } else {
                        MessageBodyView(text: bodyText, theme: theme, isDark: isDark)
                    }
                }
                .padding(16)
                .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
        .background(p.cardFill)
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .presentationCornerRadius(24)
        .presentationBackground(p.cardFill)
        .sheet(item: $previewFile) { item in
            QuickLookPreviewSheet(url: item.url)
                .ignoresSafeArea()
        }
        .alert(
            "Pièce jointe sur EcoleDirecte",
            isPresented: Binding(
                get: { failedAttachmentName != nil },
                set: { if !$0 { failedAttachmentName = nil } }
            )
        ) {
            Button("Compris", role: .cancel) {
                failedAttachmentName = nil
            }
        } message: {
            Text("Pour consulter ou télécharger \(failedAttachmentName ?? "ce document"), ouvre l’application officielle EcoleDirecte.")
        }
    }

    private func openAttachment(_ doc: MessageAttachment) {
        guard !isDownloadingAttachment else { return }
        let rawName = doc.libelle.trimmingCharacters(in: .whitespacesAndNewlines)
        isDownloadingAttachment = true
        Task {
            let url = await appState.downloadAttachmentToTempFile(
                fileId: doc.id,
                fileType: doc.type.isEmpty ? "PIECE_JOINTE" : doc.type,
                fileName: rawName
            )
            await MainActor.run {
                isDownloadingAttachment = false
                if let url {
                    previewFile = PreviewableFile(url: url)
                } else {
                    failedAttachmentName = rawName.isEmpty ? "ce document" : "« \(rawName) »"
                }
            }
        }
    }
}

private struct MessageCardView: View {
    let message: MailMessage
    let isRead: Bool
    let resolvedSubject: (code: String, name: String)?
    let subjectIcon: SubjectIconChoice?
    let subjectColor: Color?
    let theme: NotEdThemeID
    let isDark: Bool
    let formattedDate: String
    let onTapCard: () -> Void
    let onTapAttachments: () -> Void

    var body: some View {
        let p = theme.palette
        let isUnread = !isRead

        VStack(alignment: .leading, spacing: 8) {
            // Ligne 1 : pastille matière (ou Autre) + nom du correspondant · date compacte à droite
            HStack(alignment: .center, spacing: 8) {
                HStack(spacing: 6) {
                    if isUnread {
                        Circle()
                            .fill(p.accent)
                            .frame(width: 7, height: 7)
                    }

                    if let resolvedSubject, let subjectIcon, let subjectColor {
                        SubjectPillBadge(
                            label: resolvedSubject.name,
                            icon: subjectIcon,
                            color: subjectColor,
                            pillMode: .iconAndText,
                            theme: theme,
                            isSelected: false,
                            isDark: isDark,
                            compact: true,
                            allowTruncation: true
                        )
                    } else {
                        OtherSenderBadge(
                            label: MessagesView.otherSenderLabel(for: message),
                            color: p.muted,
                            pillMode: .iconAndText,
                            theme: theme,
                            isSelected: false,
                            isDark: isDark,
                            compact: true
                        )
                    }

                    if !message.senderName.isEmpty {
                        Text(message.senderName)
                            .font(theme.uiFont(size: 12, weight: isUnread ? .semibold : .regular))
                            .foregroundStyle(isUnread ? p.text : p.muted)
                            .lineLimit(1)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)

                if !formattedDate.isEmpty {
                    Text(formattedDate)
                        .font(theme.uiFont(size: 11.5, weight: isUnread ? .semibold : .regular))
                        .foregroundStyle(isUnread ? p.text : p.muted)
                        .lineLimit(1)
                        .fixedSize()
                }
            }

            // Ligne 2 : titre du message (+ pastille PJ flottante en bas à droite)
            ZStack(alignment: .bottomTrailing) {
                Text(message.subject)
                    .font(theme.uiFont(size: 14, weight: isUnread ? .bold : .regular))
                    .foregroundStyle(p.text)
                    .fixedSize(horizontal: false, vertical: true)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.bottom, message.attachments.isEmpty ? 0 : 28)

                if !message.attachments.isEmpty {
                    Button(action: onTapAttachments) {
                        HStack(spacing: 4) {
                            Image(systemName: "paperclip")
                                .font(.system(size: 10.5, weight: .semibold))
                            Text(attachmentBadgeText)
                                .font(theme.uiFont(size: 11, weight: .medium))
                                .lineLimit(1)
                        }
                        .foregroundStyle(p.muted)
                        .padding(.horizontal, 9)
                        .padding(.vertical, 4)
                        .background {
                            if p.isHighlighter {
                                HighlighterStroke()
                                    .fill(p.barTrack.opacity(1.1))
                                    .rotationEffect(.degrees(-0.8))
                            } else {
                                Capsule().fill(p.cardFill)
                            }
                        }
                        .overlay {
                            if !p.isHighlighter {
                                Capsule().stroke(p.cardBorder, lineWidth: 0.9)
                            }
                        }
                    }
                    .buttonStyle(.plain)
                }
            }
        }
        .padding(13)
        .frame(maxWidth: .infinity, alignment: .leading)
        .contentShape(Rectangle())
        .onTapGesture(perform: onTapCard)
        .notEdCard(theme: theme)
        .overlay(
            RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                .stroke(isUnread ? p.accent.opacity(isDark ? 0.55 : 0.40) : .clear, lineWidth: 1.2)
                .allowsHitTesting(false)
        )
    }

    private var attachmentBadgeText: String {
        let count = message.attachments.count
        return count == 1 ? "1 pièce jointe" : "\(count) pièces jointes"
    }
}

struct OtherSenderBadge: View {
    var label: String = "Autre"
    let color: Color
    let pillMode: SubjectPillDisplayMode
    let theme: NotEdThemeID
    var isSelected: Bool = false
    var isDark: Bool = false
    var compact: Bool = false

    var body: some View {
        let fontSize: CGFloat = compact ? 11 : 13
        let iconSize: CGFloat = compact
            ? (pillMode == .icon ? 12 : 10)
            : (pillMode == .icon ? 15 : 12)
        let hPad: CGFloat = compact
            ? (pillMode == .icon ? 7 : 8)
            : (pillMode == .icon ? 11 : 12)
        let vPad: CGFloat = compact ? 3.5 : 7

        let isHl = theme.palette.isHighlighter
        let fgColor: Color = {
            if isHl {
                if isSelected {
                    return color.highlighterActiveForeground
                }
                return isDark ? .white.opacity(0.92) : color.highlighterPastelForeground
            }
            return isSelected ? .white : (isDark ? .white.opacity(0.92) : color)
        }()

        HStack(spacing: compact ? 4 : 5) {
            if pillMode == .icon || pillMode == .iconAndText {
                Image(systemName: "person.fill")
                    .font(.system(size: iconSize, weight: .semibold))
            }
            if pillMode == .text || pillMode == .iconAndText {
                Text(label)
                    .font(theme.uiFont(size: fontSize, weight: isSelected && isHl ? .bold : .semibold))
                    .lineLimit(1)
            }
        }
        .foregroundStyle(fgColor)
        .padding(.horizontal, hPad)
        .padding(.vertical, vPad)
        .background {
            if isHl {
                HighlighterPillBackground(
                    color: color,
                    isActive: isSelected,
                    isDark: isDark,
                    rotation: compact ? -0.9 : -1.1,
                    underlineThickness: compact ? 2.2 : 2.8
                )
            } else {
                Capsule()
                    .fill(isSelected ? color : color.opacity(isDark ? 0.28 : 0.14))
            }
        }
        .overlay {
            if !isHl {
                Capsule()
                    .stroke(color.opacity(isSelected ? 0.95 : (isDark ? 0.58 : 0.36)), lineWidth: isSelected ? 1.4 : 0.9)
            }
        }
        .scaleEffect(isHl && isSelected && !compact ? 1.03 : 1.0)
    }
}

private struct MessageBodySegment: Identifiable {
    enum Kind {
        case text(String)
        case quote(level: Int, text: String)
        case divider(label: String, icon: String)
    }
    let id: Int
    let kind: Kind
}

/// Affiche le corps d'un message en mettant en forme l'historique des réponses / transferts
/// (barre verticale à gauche façon Apple Mail / Gmail + séparateur discret « Message transféré / précédent »).
private struct MessageBodyView: View {
    let text: String
    let theme: NotEdThemeID
    let isDark: Bool

    var body: some View {
        let p = theme.palette
        let segments = Self.parseSegments(from: text)

        VStack(alignment: .leading, spacing: 10) {
            ForEach(segments) { segment in
                switch segment.kind {
                case .text(let content):
                    Text(content)
                        .font(theme.uiFont(size: 14))
                        .foregroundStyle(p.text)
                        .textSelection(.enabled)
                        .fixedSize(horizontal: false, vertical: true)
                        .frame(maxWidth: .infinity, alignment: .leading)

                case .divider(let label, let icon):
                    HStack(spacing: 8) {
                        Rectangle()
                            .fill(p.cardBorder)
                            .frame(height: 1)

                        HStack(spacing: 4) {
                            Image(systemName: icon)
                                .font(.system(size: 10, weight: .semibold))
                            Text(label)
                                .font(theme.uiFont(size: 11, weight: .semibold))
                                .lineLimit(1)
                        }
                        .foregroundStyle(p.muted)
                        .padding(.horizontal, 9)
                        .padding(.vertical, 3)
                        .background(Capsule().fill(p.muted.opacity(isDark ? 0.18 : 0.10)))

                        Rectangle()
                            .fill(p.cardBorder)
                            .frame(height: 1)
                    }
                    .padding(.top, 4)

                case .quote(let level, let content):
                    let clampedLevel = max(1, min(level, 3))
                    HStack(alignment: .top, spacing: 8) {
                        HStack(spacing: 4) {
                            ForEach(0..<clampedLevel, id: \.self) { barIdx in
                                RoundedRectangle(cornerRadius: 2, style: .continuous)
                                    .fill(barIdx == 0 ? p.accent.opacity(isDark ? 0.55 : 0.45) : p.muted.opacity(0.42))
                                    .frame(width: 2.5)
                            }
                        }

                        Text(content)
                            .font(theme.uiFont(size: 13))
                            .foregroundStyle(p.muted)
                            .textSelection(.enabled)
                            .fixedSize(horizontal: false, vertical: true)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private static let edDateLineRegex: NSRegularExpression? = try? NSRegularExpression(
        pattern: #"^\(\s*le\s+[^)\n]*?\d{4}\s+(?:a|à)\s+\d{1,2}[:h]\d{2}(?::\d{2})?\s*\)\s*:?$"#,
        options: [.caseInsensitive]
    )

    private static let edSingleLineRegex: NSRegularExpression? = try? NSRegularExpression(
        pattern: #"^de\s+[^\n(]{2,120}\s*\(\s*le\s+[^)\n]*?\d{4}\s+(?:a|à)\s+\d{1,2}[:h]\d{2}(?::\d{2})?\s*\)\s*:?$"#,
        options: [.caseInsensitive]
    )

    private static func parseSegments(from raw: String) -> [MessageBodySegment] {
        let lines = raw.components(separatedBy: "\n")
        var segments: [MessageBodySegment] = []
        var buffer: [String] = []
        var currentQuoteLevel: Int? = nil
        var cascadeDepth = 0
        var nextId = 0

        func flush() {
            let joined = buffer
                .joined(separator: "\n")
                .trimmingCharacters(in: .whitespacesAndNewlines)
            buffer.removeAll()
            guard !joined.isEmpty else { return }
            if let lvl = currentQuoteLevel {
                segments.append(MessageBodySegment(id: nextId, kind: .quote(level: lvl, text: joined)))
            } else {
                segments.append(MessageBodySegment(id: nextId, kind: .text(joined)))
            }
            nextId += 1
        }

        for (index, line) in lines.enumerated() {
            let trimmed = line.trimmingCharacters(in: .whitespaces)

            // 1. Séparateur explicite de message transféré / d'origine
            if let div = detectSeparatorHeader(trimmed) {
                flush()
                cascadeDepth += 1
                segments.append(MessageBodySegment(id: nextId, kind: .divider(label: div.label, icon: div.icon)))
                nextId += 1
                currentQuoteLevel = cascadeDepth
                continue
            }

            // 2. Format réel EcoleDirecte (2 lignes ou 1 ligne) :
            //    « De M. Martin DUPONT »
            //    « (le jeudi 17 décembre 2026 à 17:52) »
            if isEcoleDirecteReplyStart(lines: lines, at: index) {
                flush()
                cascadeDepth += 1
                segments.append(MessageBodySegment(id: nextId, kind: .divider(label: "Message précédent", icon: "arrow.turn.up.left")))
                nextId += 1
                currentQuoteLevel = cascadeDepth
                buffer.append(trimmed)
                continue
            }

            // 3. En-tête de réponse classique (« Le 12/12/2026 à 14:30, ... a écrit : » / « On ... wrote: »)
            if isReplyAttributionLine(trimmed) {
                flush()
                cascadeDepth += 1
                segments.append(MessageBodySegment(id: nextId, kind: .divider(label: "Message précédent", icon: "arrow.turn.up.left")))
                nextId += 1
                currentQuoteLevel = cascadeDepth
                buffer.append(trimmed)
                continue
            }

            // 4. Bloc Outlook (« De : ... » suivi de « Envoyé : » ou « Date : »)
            if isMailHeaderBlockStart(lines: lines, at: index) {
                flush()
                cascadeDepth += 1
                segments.append(MessageBodySegment(id: nextId, kind: .divider(label: "Message précédent", icon: "arrow.turn.up.left")))
                nextId += 1
                currentQuoteLevel = cascadeDepth
                buffer.append(trimmed)
                continue
            }

            // 5. Lignes préfixées par « > » (niveaux de citation imbriqués)
            let quoteInfo = stripQuotePrefix(trimmed)
            if quoteInfo.level > 0 {
                let effectiveLevel = cascadeDepth + quoteInfo.level
                if currentQuoteLevel != effectiveLevel {
                    flush()
                    currentQuoteLevel = effectiveLevel
                }
                buffer.append(quoteInfo.text)
                continue
            }

            // 6. Ligne normale (reste au niveau de citation courant si on est dans un historique)
            if cascadeDepth == 0 && currentQuoteLevel != nil {
                flush()
                currentQuoteLevel = nil
            } else if cascadeDepth > 0 && currentQuoteLevel != cascadeDepth {
                flush()
                currentQuoteLevel = cascadeDepth
            }
            buffer.append(line)
        }

        flush()
        return segments.isEmpty ? [MessageBodySegment(id: 0, kind: .text(raw))] : segments
    }

    private static func isEcoleDirecteReplyStart(lines: [String], at index: Int) -> Bool {
        let current = lines[index].trimmingCharacters(in: .whitespaces)
        guard !current.isEmpty else { return false }

        // Cas 1 ligne : « De M. Martin DUPONT (le jeudi 17 décembre 2026 à 17:52) »
        if let regex = edSingleLineRegex {
            let range = NSRange(current.startIndex..., in: current)
            if regex.firstMatch(in: current, range: range) != nil {
                return true
            }
        }

        // Cas 2 lignes : « De M. Martin DUPONT » puis « (le jeudi 17 décembre 2026 à 17:52) »
        let folded = current.folding(options: [.diacriticInsensitive, .caseInsensitive], locale: Locale(identifier: "fr_FR"))
        guard (folded.hasPrefix("de ") || folded.hasPrefix("de:")), current.count >= 4, current.count <= 140 else {
            return false
        }

        // Cherche la prochaine ligne non vide (tolère 1 ligne vide éventuelle)
        var nextIdx = index + 1
        var skipped = 0
        while nextIdx < lines.count && skipped <= 1 {
            let candidate = lines[nextIdx].trimmingCharacters(in: .whitespaces)
            if !candidate.isEmpty {
                guard let regex = edDateLineRegex else { return false }
                let range = NSRange(candidate.startIndex..., in: candidate)
                return regex.firstMatch(in: candidate, range: range) != nil
            }
            nextIdx += 1
            skipped += 1
        }
        return false
    }

    private static func detectSeparatorHeader(_ line: String) -> (label: String, icon: String)? {
        let lower = line
            .folding(options: [.diacriticInsensitive, .caseInsensitive], locale: Locale(identifier: "fr_FR"))
            .trimmingCharacters(in: CharacterSet(charactersIn: "-=_* \t"))
        if lower.contains("message transfere") || lower.contains("forwarded message") {
            return ("Message transféré", "arrowshape.turn.up.right.fill")
        }
        if lower.contains("message d'origine") || lower.contains("message d’origine") || lower.contains("original message") || lower == "message precedent" {
            return ("Message précédent", "arrow.turn.up.left")
        }
        return nil
    }

    private static func isReplyAttributionLine(_ line: String) -> Bool {
        let lower = line.folding(options: [.diacriticInsensitive, .caseInsensitive], locale: Locale(identifier: "fr_FR"))
        if lower.hasPrefix("le ") && lower.contains("a ecrit") && lower.hasSuffix(":") {
            return true
        }
        if lower.hasPrefix("on ") && lower.contains("wrote:") {
            return true
        }
        return false
    }

    private static func isMailHeaderBlockStart(lines: [String], at index: Int) -> Bool {
        let current = lines[index].trimmingCharacters(in: .whitespaces)
            .folding(options: [.diacriticInsensitive, .caseInsensitive], locale: Locale(identifier: "fr_FR"))
        guard current.hasPrefix("de :") || current.hasPrefix("de:") || current.hasPrefix("from:") else {
            return false
        }
        let end = min(lines.count, index + 4)
        for next in (index + 1)..<end {
            let candidate = lines[next].trimmingCharacters(in: .whitespaces)
                .folding(options: [.diacriticInsensitive, .caseInsensitive], locale: Locale(identifier: "fr_FR"))
            if candidate.hasPrefix("envoye :") || candidate.hasPrefix("envoye:")
                || candidate.hasPrefix("date :") || candidate.hasPrefix("date:")
                || candidate.hasPrefix("sent:")
                || candidate.hasPrefix("objet :") || candidate.hasPrefix("objet:")
                || candidate.hasPrefix("subject:") {
                return true
            }
        }
        return false
    }

    private static func stripQuotePrefix(_ line: String) -> (level: Int, text: String) {
        var level = 0
        var idx = line.startIndex
        while idx < line.endIndex {
            let ch = line[idx]
            if ch == ">" {
                level += 1
                idx = line.index(after: idx)
            } else if ch == " " || ch == "\t" {
                idx = line.index(after: idx)
            } else {
                break
            }
        }
        if level == 0 { return (0, line) }
        return (level, String(line[idx...]).trimmingCharacters(in: .whitespaces))
    }
}

private struct MessagesSyncToastView: View {
    @ObservedObject var appState: AppState
    let theme: NotEdThemeID

    var body: some View {
        let p = theme.palette
        let green = Color(red: 0.086, green: 0.639, blue: 0.290)
        let orange = Color.orange

        Group {
            if let feedback = appState.messagesSyncFeedback {
                HStack(spacing: 6) {
                    switch feedback {
                    case .refreshed(let time):
                        Image(systemName: "checkmark.circle.fill")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(green)
                        Text("À jour - \(time)")
                            .foregroundStyle(green)
                            .monospacedDigit()
                    case .refreshFailed:
                        Image(systemName: "wifi.slash")
                            .font(.system(size: 11.5, weight: .semibold))
                            .foregroundStyle(orange)
                        Text("Hors ligne")
                            .foregroundStyle(orange)
                    }
                }
                .font(theme.uiFont(size: 12, weight: .semibold))
                .lineLimit(1)
                .padding(.horizontal, 14)
                .padding(.vertical, 8)
                .modifier(MessagesSyncPillSurface(borderColor: p.cardBorder))
                .shadow(color: .black.opacity(0.14), radius: 10, y: 4)
                .allowsHitTesting(false)
                .transition(.move(edge: .top).combined(with: .opacity))
            }
        }
        .animation(.snappy(duration: 0.22), value: appState.messagesSyncFeedback)
    }
}

private struct MessagesGlassMenuModifier: ViewModifier {
    func body(content: Content) -> some View {
        if #available(iOS 26.0, *) {
            content.buttonStyle(.glass)
        } else {
            content
                .buttonStyle(.bordered)
                .buttonBorderShape(.capsule)
        }
    }
}

private struct MessagesSyncPillSurface: ViewModifier {
    let borderColor: Color

    func body(content: Content) -> some View {
        if #available(iOS 26.0, *) {
            content.glassEffect(.regular, in: Capsule())
        } else {
            content
                .background(.ultraThinMaterial, in: Capsule())
                .overlay(Capsule().stroke(borderColor, lineWidth: 0.8))
        }
    }
}

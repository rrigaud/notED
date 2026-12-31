import SwiftUI
import NotEdShared

/// En-tête global persistant et adaptatif sur 1 seule ligne :
/// - Étroit (< 600 pt, ex. iPhone portrait) : picker de périodes + menu élève compact (prénom seul, sans logo).
/// - Large (≥ 600 pt, ex. iPad, iPhone paysage, pliable ouvert) : logo + picker centré + menu élève (prénom · classe).
struct SharedHeaderView: View {
    @ObservedObject var appState: AppState
    let showPeriodBar: Bool
    var customSegmentPicker: AnyView? = nil
    var inlineSyncFeedback: InlineSyncFeedback? = nil

    @Environment(\.horizontalSizeClass) private var sizeClass
    @State private var availableWidth: CGFloat = 390
    @State private var topSafeArea: CGFloat = 80

    private var useWideLayout: Bool {
        availableWidth >= 600
    }

    /// Sur certains iPadOS (18 / 26), la barre d'onglets flottante en haut n'est pas toujours
    /// répercutée dans `safeAreaInsets.top` lorsque la barre de navigation est masquée.
    /// On ajoute alors le dégagement manquant (0 si le système réserve déjà l'espace).
    private var iPadFloatingTabClearance: CGFloat {
        guard UIDevice.current.userInterfaceIdiom == .pad, sizeClass == .regular else { return 0 }
        return max(0, 76 - topSafeArea)
    }

    var body: some View {
        let hasCenterControl = customSegmentPicker != nil || (showPeriodBar && !appState.periodOptions.isEmpty)
        Group {
            if useWideLayout {
                ZStack {
                    if let customSegmentPicker {
                        customSegmentPicker
                            .frame(maxWidth: 320)
                    } else if showPeriodBar && !appState.periodOptions.isEmpty {
                        periodBar
                            .frame(maxWidth: 320)
                    } else if let inlineSyncFeedback {
                        InlineSyncPillView(feedback: inlineSyncFeedback, theme: appState.activeTheme)
                            .transition(.scale(scale: 0.92).combined(with: .opacity))
                    }

                    HStack {
                        NotEdLogoView(theme: appState.activeTheme, size: 22)
                        Spacer()
                        studentMenu(includeClass: true)
                    }
                }
            } else if hasCenterControl {
                HStack(spacing: 10) {
                    if let customSegmentPicker {
                        customSegmentPicker
                            .frame(maxWidth: .infinity)
                    } else {
                        periodBar
                            .frame(maxWidth: .infinity)
                    }
                    studentMenu(includeClass: false)
                }
            } else {
                HStack(spacing: 8) {
                    NotEdLogoView(theme: appState.activeTheme, size: 22)
                    Spacer(minLength: 4)
                    if let inlineSyncFeedback {
                        InlineSyncPillView(feedback: inlineSyncFeedback, theme: appState.activeTheme)
                            .transition(.scale(scale: 0.92).combined(with: .opacity))
                    }
                    Spacer(minLength: 4)
                    studentMenu(includeClass: false)
                }
            }
        }
        .padding(.horizontal, 16)
        .padding(.top, 6 + iPadFloatingTabClearance)
        .padding(.bottom, 10)
        .onGeometryChange(for: CGFloat.self) { proxy in
            proxy.size.width
        } action: { newWidth in
            if abs(newWidth - availableWidth) > 1 {
                availableWidth = newWidth
            }
        }
        .onGeometryChange(for: CGFloat.self) { proxy in
            proxy.safeAreaInsets.top
        } action: { newTop in
            if abs(newTop - topSafeArea) > 1 {
                topSafeArea = newTop
            }
        }
        .animation(.easeOut(duration: 0.2), value: inlineSyncFeedback)
    }

    @ViewBuilder
    private func studentMenu(includeClass: Bool) -> some View {
        if let student = appState.selectedStudent {
            Menu {
                ForEach(appState.students, id: \.id) { child in
                    let label = shortClassLabel(for: child)
                    let title = label.isEmpty ? child.fullName : "\(child.fullName) · \(label)"
                    Button {
                        appState.selectStudent(child)
                    } label: {
                        Label(
                            title,
                            systemImage: child.id == student.id ? "person.fill" : "person"
                        )
                    }
                }

                Divider()

                Button {
                    appState.isSettingsPresented = true
                } label: {
                    Label("Réglages", systemImage: "gearshape")
                }

                Button(role: .destructive) {
                    appState.logout()
                } label: {
                    Label("Se déconnecter", systemImage: "rectangle.portrait.and.arrow.right")
                }
            } label: {
                HStack(spacing: 5) {
                    Image(systemName: "person.fill")
                        .font(.system(size: 12, weight: .semibold))
                    Text(studentChipTitle(student, includeClass: includeClass))
                        .font(.system(size: 13, weight: .semibold))
                        .lineLimit(1)
                    Image(systemName: "chevron.down")
                        .font(.system(size: 10, weight: .bold))
                        .foregroundStyle(.secondary)
                }
            }
            .fixedSize(horizontal: true, vertical: false)
            .tint(.primary)
            .modifier(NativeGlassMenuModifier())
        }
    }

    private var periodBar: some View {
        Picker("Période", selection: $appState.selectedPeriodCode) {
            ForEach(appState.periodOptions) { option in
                Text(option.shortLabel).tag(option.code)
            }
        }
        .pickerStyle(.segmented)
        .labelsHidden()
    }

    private func studentChipTitle(_ student: StudentSummary, includeClass: Bool) -> String {
        guard includeClass else { return student.firstName }
        let shortClass = shortClassLabel(for: student)
        return shortClass.isEmpty ? student.firstName : "\(student.firstName) · \(shortClass)"
    }

    private func shortClassLabel(for student: StudentSummary) -> String {
        let code = student.classCode.trimmingCharacters(in: .whitespacesAndNewlines)
        if !code.isEmpty {
            return code
        }
        return student.className
            .replacingOccurrences(of: "Sixième", with: "6e")
            .replacingOccurrences(of: "Cinquième", with: "5e")
            .replacingOccurrences(of: "Quatrième", with: "4e")
            .replacingOccurrences(of: "Troisième", with: "3e")
            .replacingOccurrences(of: "Seconde", with: "2nde")
            .replacingOccurrences(of: "Première", with: "1re")
            .replacingOccurrences(of: "Terminale", with: "Tle")
            .replacingOccurrences(of: "ème", with: "e")
            .replacingOccurrences(of: "ère", with: "re")
            .trimmingCharacters(in: .whitespacesAndNewlines)
    }
}

struct PeriodDividerView: View {
    let label: String
    let theme: NotEdThemeID

    var body: some View {
        let p = theme.palette
        HStack(spacing: 8) {
            Rectangle()
                .fill(.clear)
                .frame(height: 1)
                .overlay(
                    Path { path in
                        path.move(to: .zero)
                        path.addLine(to: CGPoint(x: 400, y: 0))
                    }
                    .stroke(p.cardBorder, style: StrokeStyle(lineWidth: 1, dash: [4, 4]))
                )
                .clipped()

            Text(label)
                .font(.system(size: 11, weight: .bold))
                .foregroundStyle(p.muted)
                .padding(.horizontal, 10)
                .padding(.vertical, 3)
                .overlay(
                    Capsule()
                        .stroke(p.cardBorder, style: StrokeStyle(lineWidth: 1, dash: [3, 3]))
                )

            Rectangle()
                .fill(.clear)
                .frame(height: 1)
                .overlay(
                    Path { path in
                        path.move(to: .zero)
                        path.addLine(to: CGPoint(x: 400, y: 0))
                    }
                    .stroke(p.cardBorder, style: StrokeStyle(lineWidth: 1, dash: [4, 4]))
                )
                .clipped()
        }
        .padding(.vertical, 4)
    }
}

private struct InlineSyncPillView: View {
    let feedback: InlineSyncFeedback
    let theme: NotEdThemeID

    private static let syncGreen = Color(red: 0.086, green: 0.639, blue: 0.290)
    private static let syncOrange = Color(red: 0.976, green: 0.451, blue: 0.086)

    var body: some View {
        let p = theme.palette
        HStack(spacing: 5) {
            switch feedback.kind {
            case .sending:
                ProgressView()
                    .controlSize(.mini)
                Text("Envoi…")
                    .font(theme.uiFont(size: 11, weight: .semibold))
                    .foregroundStyle(p.text)
            case .savedRemote:
                Image(systemName: "checkmark.icloud.fill")
                    .font(.system(size: 11.5, weight: .semibold))
                    .foregroundStyle(Self.syncGreen)
                Text("Enregistré")
                    .font(theme.uiFont(size: 11, weight: .semibold))
                    .foregroundStyle(Self.syncGreen)
            case .savedLocalOnly:
                Image(systemName: "icloud.slash")
                    .font(.system(size: 11.5, weight: .semibold))
                    .foregroundStyle(Self.syncOrange)
                Text("Local")
                    .font(theme.uiFont(size: 11, weight: .semibold))
                    .foregroundStyle(Self.syncOrange)
            case .refreshed(let time):
                Image(systemName: "checkmark.circle.fill")
                    .font(.system(size: 11.5, weight: .semibold))
                    .foregroundStyle(Self.syncGreen)
                Text("À jour · \(time)")
                    .font(theme.uiFont(size: 11, weight: .semibold))
                    .foregroundStyle(Self.syncGreen)
            case .refreshFailed:
                Image(systemName: "wifi.slash")
                    .font(.system(size: 11, weight: .semibold))
                    .foregroundStyle(Self.syncOrange)
                Text("Hors ligne")
                    .font(theme.uiFont(size: 11, weight: .semibold))
                    .foregroundStyle(Self.syncOrange)
            }
        }
        .lineLimit(1)
        .padding(.horizontal, 10)
        .padding(.vertical, 5)
        .background(Capsule().fill(p.cardFill.opacity(0.96)))
        .overlay(Capsule().stroke(p.cardBorder, lineWidth: 0.9))
    }
}

private struct NativeGlassMenuModifier: ViewModifier {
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

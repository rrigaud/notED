import SwiftUI
import NotEdShared

/// En-tête global persistant et adaptatif selon la largeur réelle disponible :
/// - Étroit (< 600 pt, ex. iPhone portrait / Split View fin) : 2 fines lignes.
/// - Large (≥ 600 pt, ex. iPad, iPhone paysage, pliable ouvert) : 1 ligne centrée.
struct SharedHeaderView: View {
    @ObservedObject var appState: AppState
    let showPeriodBar: Bool

    @Environment(\.horizontalSizeClass) private var sizeClass
    @State private var availableWidth: CGFloat = 390
    @State private var topSafeArea: CGFloat = 80

    private var useSingleRow: Bool {
        availableWidth >= 600
    }

    /// Sur certains iPadOS (18 / 26), la barre d'onglets flottante en haut n'est pas toujours
    /// répercutée dans `safeAreaInsets.top` lorsque la barre de navigation est masquée.
    /// On ajoute alors le dégagement manquant (0 si le système réserve déjà l'espace).
    private var iPadFloatingTabClearance: CGFloat {
        guard sizeClass == .regular else { return 0 }
        return max(0, 76 - topSafeArea)
    }

    var body: some View {
        Group {
            if useSingleRow {
                ZStack {
                    if showPeriodBar && !appState.periodOptions.isEmpty {
                        periodBar
                            .frame(maxWidth: 320)
                    }

                    HStack {
                        NotEdLogoView(theme: appState.activeTheme, size: 22)
                        Spacer()
                        studentMenu
                    }
                }
            } else {
                VStack(spacing: 8) {
                    HStack {
                        NotEdLogoView(theme: appState.activeTheme, size: 22)
                        Spacer()
                        studentMenu
                    }

                    if showPeriodBar && !appState.periodOptions.isEmpty {
                        periodBar
                    }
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
    }

    @ViewBuilder
    private var studentMenu: some View {
        let p = appState.activeTheme.palette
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
                        .symbolRenderingMode(.monochrome)
                        .foregroundStyle(p.text)
                    }
                    .tint(p.text)
                }

                Divider()

                Button {
                    appState.isSettingsPresented = true
                } label: {
                    Label("Réglages", systemImage: "gearshape")
                        .symbolRenderingMode(.monochrome)
                        .foregroundStyle(p.text)
                }
                .tint(p.text)

                Button(role: .destructive) {
                    appState.logout()
                } label: {
                    Label("Se déconnecter", systemImage: "rectangle.portrait.and.arrow.right")
                }
            } label: {
                HStack(spacing: 5) {
                    Image(systemName: "person.fill")
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundStyle(p.muted)
                    Text(studentChipTitle(student))
                        .font(.system(size: 13, weight: .semibold))
                        .lineLimit(1)
                    Image(systemName: "chevron.down")
                        .font(.system(size: 10, weight: .bold))
                        .opacity(0.6)
                }
                .foregroundStyle(p.text)
                .padding(.horizontal, 11)
                .padding(.vertical, 6)
                .background(Capsule().fill(p.cardFill))
                .overlay(Capsule().stroke(p.cardBorder, lineWidth: 1))
            }
        }
    }

    private var periodBar: some View {
        let p = appState.activeTheme.palette
        return HStack(spacing: 2) {
            ForEach(appState.periodOptions) { option in
                let isSelected = option.code == appState.selectedPeriodCode
                Button {
                    withAnimation(.snappy(duration: 0.2)) {
                        appState.selectedPeriodCode = option.code
                    }
                } label: {
                    Text(option.shortLabel)
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(isSelected ? p.onAccent : p.muted)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 6)
                        .background {
                            if isSelected {
                                Capsule().fill(p.accent)
                            }
                        }
                }
                .buttonStyle(.plain)
            }
        }
        .padding(3)
        .background(Capsule().fill(p.cardFill))
        .overlay(Capsule().stroke(p.cardBorder, lineWidth: 1))
    }

    private func studentChipTitle(_ student: StudentSummary) -> String {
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

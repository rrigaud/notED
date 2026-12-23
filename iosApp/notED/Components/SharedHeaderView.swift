import SwiftUI
import NotEdShared

/// En-tête global persistant sur 2 fines lignes :
/// Ligne 1 : logo notED + sélecteur d'élève (gratuit pour toute la fratrie)
/// Ligne 2 : sélecteur de période dynamique (T1/T2/T3/Année ou S1/S2/Année)
struct SharedHeaderView: View {
    @ObservedObject var appState: AppState
    let showPeriodBar: Bool

    var body: some View {
        let p = appState.activeTheme.palette
        VStack(spacing: 8) {
            HStack {
                NotEdLogoView(theme: appState.activeTheme, size: 22)

                Spacer()

                if let student = appState.selectedStudent {
                    Menu {
                        ForEach(appState.students, id: \.id) { child in
                            Button {
                                appState.selectStudent(child)
                            } label: {
                                HStack {
                                    Text(child.className.isEmpty ? child.fullName : "\(child.fullName) · \(child.className)")
                                    if child.id == student.id {
                                        Image(systemName: "checkmark")
                                    }
                                }
                            }
                        }
                    } label: {
                        HStack(spacing: 4) {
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

            if showPeriodBar && !appState.periodOptions.isEmpty {
                HStack(spacing: 2) {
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
        }
        .padding(.horizontal, 16)
        .padding(.top, 6)
        .padding(.bottom, 10)
    }

    private func studentChipTitle(_ student: StudentSummary) -> String {
        let shortClass = student.className
            .replacingOccurrences(of: "ème", with: "e")
            .replacingOccurrences(of: "ère", with: "re")
        return shortClass.isEmpty ? student.firstName : "\(student.firstName) · \(shortClass)"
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

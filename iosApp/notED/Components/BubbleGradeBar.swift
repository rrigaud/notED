import SwiftUI

enum BubbleBarSize {
    case compact
    case normal
    case hero
}

/// Composant signature (proposition B validée) :
/// - Barre qui démarre PILE au centre de 0 et s'arrête PILE au centre de 20 (zéro dépassement).
/// - Disques parfaits `min`, `moy` et `max` dépassant légèrement de la barre.
/// - Bulle de note centrée exactement au-dessus de sa valeur (sans suffixe `/20` ni `/10`).
struct BubbleGradeBar: View {
    let value: Double
    let outOf: Double
    let classAverage: Double?
    let classMin: Double?
    let classMax: Double?
    let size: BubbleBarSize
    let isAverage: Bool
    let theme: NotEdThemeID
    var accentOverride: Color? = nil

    private var safeOutOf: Double { outOf > 0 ? outOf : 20 }

    private var barHeight: CGFloat {
        switch size {
        case .compact: return 8
        case .normal: return 10
        case .hero: return 13
        }
    }

    private var discSize: CGFloat {
        switch size {
        case .compact: return 22
        case .normal: return 24
        case .hero: return 29
        }
    }

    private var moyDiscSize: CGFloat {
        switch size {
        case .compact: return 26
        case .normal: return 28
        case .hero: return 34
        }
    }

    private var trackPad: CGFloat {
        switch size {
        case .compact: return 18
        case .normal: return 20
        case .hero: return 26
        }
    }

    private var discFontSize: CGFloat {
        switch size {
        case .compact: return 8.5
        case .normal: return 9.5
        case .hero: return 11
        }
    }

    private var valueFontSize: CGFloat {
        switch size {
        case .compact: return 12
        case .normal: return 13
        case .hero: return 19
        }
    }

    private var topPadding: CGFloat {
        switch size {
        case .compact: return 31
        case .normal: return 34
        case .hero: return 46
        }
    }

    private var moyDiscForeground: Color {
        switch theme {
        case .dark, .shadow, .neon, .neonBlue, .chalkboard:
            return Color(red: 0.067, green: 0.094, blue: 0.153)
        default:
            return .white
        }
    }

    private var moyDiscBackground: Color {
        switch theme {
        case .dark, .shadow, .neon, .neonBlue, .chalkboard:
            return Color.white.opacity(0.94)
        case .paper:
            return Color(red: 0.118, green: 0.227, blue: 0.541)
        default:
            return theme.palette.classStroke
        }
    }

    var body: some View {
        let p = theme.palette
        let barAccent = accentOverride ?? p.accent
        let barAccentSoft = accentOverride.map { $0.opacity(0.32) } ?? p.accentSoft
        let formattedValue = isAverage || size == .hero
            ? NumberFormatters.french2(value)
            : NumberFormatters.french(value, maxDecimals: 2)

        GeometryReader { geo in
            let usableWidth = max(40, geo.size.width - trackPad * 2)
            let rowCenterY = topPadding + moyDiscSize / 2

            // Fonction unique : la barre, les disques min/moy/max et la bulle sont TOUS alignés au pixel près !
            let xFor: (Double) -> CGFloat = { v in
                let r = CGFloat(min(1, max(0, v / safeOutOf)))
                return trackPad + usableWidth * r
            }

            let bubbleX = xFor(value)
            let fillWidth = max(0, bubbleX - trackPad)
            let minX = classMin.map(xFor)
            let clsX = classAverage.map(xFor)
            let maxX = classMax.map(xFor)

            ZStack(alignment: .topLeading) {
                // Bulle BD / entourée C2 au-dessus de la note exacte
                VStack(spacing: 0) {
                    Text(formattedValue)
                        .font(theme.numberFont(size: valueFontSize, weight: .bold))
                        .foregroundStyle(p.text)
                        .padding(.horizontal, size == .hero ? 12 : (p.isHandDrawn ? 8 : 7))
                        .padding(.vertical, size == .hero ? 4 : (p.isHandDrawn ? 2 : 2))
                        .background {
                            if p.isHighlighter {
                                HighlighterStroke()
                                    .fill(barAccentSoft)
                                    .rotationEffect(.degrees(-1.6))
                            } else if p.isHandDrawn {
                                Color.clear
                            } else {
                                RoundedRectangle(cornerRadius: p.isRetro ? 4 : 8, style: .continuous)
                                    .fill(p.cardFill)
                            }
                        }
                        .overlay {
                            if p.isHandDrawn {
                                HandDrawnLoop()
                                    .stroke(barAccent, style: StrokeStyle(lineWidth: size == .hero ? 2.4 : 2.0, lineCap: .round, lineJoin: .round))
                                    .padding(.horizontal, -2)
                                    .padding(.vertical, -2)
                            } else if !p.isHighlighter {
                                RoundedRectangle(cornerRadius: p.isRetro ? 4 : 8, style: .continuous)
                                    .stroke(barAccent, lineWidth: 1.8)
                            }
                        }
                        .rotationEffect(.degrees(p.isHandDrawn ? -2.0 : (p.isHighlighter ? -1.0 : 0)))

                    BubblePointer()
                        .fill(barAccent)
                        .frame(width: 8, height: 5)
                }
                .position(x: bubbleX, y: size == .hero ? 21 : 15)

                // Barre de fond : s'arrête PILE au centre de 0 et de 20 (zéro queue dépassante)
                Capsule()
                    .fill(p.barTrack)
                    .frame(width: usableWidth, height: barHeight)
                    .position(x: trackPad + usableWidth / 2, y: rowCenterY)

                // Remplissage élève jusqu'au centre exact de la bulle
                if fillWidth > 0 {
                    Capsule()
                        .fill(barAccent)
                        .frame(width: max(barHeight, fillWidth), height: barHeight)
                        .offset(x: trackPad, y: rowCenterY - barHeight / 2)
                }

                // Disque MIN
                if let lo = classMin, let x = minX,
                   clsX.map({ abs($0 - x) >= (discSize + moyDiscSize) * 0.52 }) ?? true {
                    Circle()
                        .fill(p.cardFill)
                        .overlay(Circle().stroke(p.classStroke.opacity(0.45), lineWidth: 1.8))
                        .frame(width: discSize, height: discSize)
                        .overlay(
                            Text(NumberFormatters.french(lo))
                                .font(.system(size: discFontSize, weight: .semibold, design: .rounded))
                                .foregroundStyle(p.text)
                                .minimumScaleFactor(0.7)
                                .lineLimit(1)
                        )
                        .position(x: x, y: rowCenterY)
                }

                // Disque MAX
                if let hi = classMax, let x = maxX,
                   clsX.map({ abs($0 - x) >= (discSize + moyDiscSize) * 0.52 }) ?? true,
                   minX.map({ abs($0 - x) >= discSize + 2 }) ?? true {
                    Circle()
                        .fill(p.cardFill)
                        .overlay(Circle().stroke(p.classStroke.opacity(0.45), lineWidth: 1.8))
                        .frame(width: discSize, height: discSize)
                        .overlay(
                            Text(NumberFormatters.french(hi))
                                .font(.system(size: discFontSize, weight: .semibold, design: .rounded))
                                .foregroundStyle(p.text)
                                .minimumScaleFactor(0.7)
                                .lineLimit(1)
                        )
                        .position(x: x, y: rowCenterY)
                }

                // Disque MOY (mis en avant, prioritaire)
                if let cls = classAverage, let x = clsX {
                    Circle()
                        .fill(moyDiscBackground)
                        .frame(width: moyDiscSize, height: moyDiscSize)
                        .overlay(
                            Text(NumberFormatters.french(cls))
                                .font(.system(size: discFontSize, weight: .bold, design: .rounded))
                                .foregroundStyle(moyDiscForeground)
                                .minimumScaleFactor(0.7)
                                .lineLimit(1)
                        )
                        .position(x: x, y: rowCenterY)
                }
            }
        }
        .frame(height: topPadding + moyDiscSize + 2)
    }
}

private struct BubblePointer: Shape {
    func path(in rect: CGRect) -> Path {
        var path = Path()
        path.move(to: CGPoint(x: rect.minX, y: rect.minY))
        path.addLine(to: CGPoint(x: rect.maxX, y: rect.minY))
        path.addLine(to: CGPoint(x: rect.midX, y: rect.maxY))
        path.closeSubpath()
        return path
    }
}

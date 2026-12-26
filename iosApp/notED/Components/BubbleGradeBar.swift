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
        case .dark, .shadow, .neon, .neonBlue:
            return Color(red: 0.067, green: 0.094, blue: 0.153)
        default:
            return .white
        }
    }

    private var moyDiscBackground: Color {
        switch theme {
        case .dark, .shadow, .neon, .neonBlue:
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
            let laidOutDiscs = resolveDiscLayouts(
                minValue: classMin,
                moyValue: classAverage,
                maxValue: classMax,
                xFor: xFor,
                boundsWidth: geo.size.width
            )

            ZStack(alignment: .topLeading) {
                // Bulle BD / entourée C2 au-dessus de la note exacte
                VStack(spacing: 0) {
                    Text(formattedValue)
                        .font(theme.numberFont(size: valueFontSize, weight: .bold))
                        .foregroundStyle(p.isHighlighter ? barAccent.highlighterActiveForeground : p.text)
                        .padding(.horizontal, size == .hero ? 12 : (p.isHandDrawn ? 8 : 7))
                        .padding(.vertical, size == .hero ? 4 : (p.isHandDrawn ? 2 : 2))
                        .background {
                            if p.isHighlighter {
                                HighlighterPillBackground(
                                    color: barAccent,
                                    isActive: true,
                                    isDark: theme.preferredColorScheme == .dark,
                                    rotation: -1.6,
                                    underlineThickness: size == .hero ? 2.5 : 2.0,
                                    paperBacking: p.cardFill
                                )
                            } else if p.isHandDrawn {
                                Color.clear
                            } else {
                                RoundedRectangle(cornerRadius: 8, style: .continuous)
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
                                RoundedRectangle(cornerRadius: 8, style: .continuous)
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

                // Repères discrets sur la barre lorsqu'un disque a dû être légèrement décalé pour éviter tout chevauchement
                ForEach(laidOutDiscs) { disc in
                    if abs(disc.displayX - disc.trueX) > 4 {
                        RoundedRectangle(cornerRadius: 0.75)
                            .fill(disc.kind == .moy ? p.classStroke.opacity(0.65) : p.classStroke.opacity(0.4))
                            .frame(width: 1.5, height: barHeight + 4)
                            .position(x: disc.trueX, y: rowCenterY)
                    }
                }

                // Disques MIN, MAX puis MOY (toujours tous affichés, sans chevauchement)
                ForEach(laidOutDiscs) { disc in
                    if disc.kind == .moy {
                        Circle()
                            .fill(moyDiscBackground)
                            .frame(width: disc.size, height: disc.size)
                            .overlay(
                                Text(NumberFormatters.french(disc.value))
                                    .font(.system(size: discFontSize, weight: .bold, design: .rounded))
                                    .foregroundStyle(moyDiscForeground)
                                    .minimumScaleFactor(0.7)
                                    .lineLimit(1)
                            )
                            .position(x: disc.displayX, y: rowCenterY)
                    } else {
                        Circle()
                            .fill(p.cardFill)
                            .overlay(Circle().stroke(p.classStroke.opacity(0.45), lineWidth: 1.8))
                            .frame(width: disc.size, height: disc.size)
                            .overlay(
                                Text(NumberFormatters.french(disc.value))
                                    .font(.system(size: discFontSize, weight: .semibold, design: .rounded))
                                    .foregroundStyle(p.text)
                                    .minimumScaleFactor(0.7)
                                    .lineLimit(1)
                            )
                            .position(x: disc.displayX, y: rowCenterY)
                    }
                }
            }
        }
        .frame(height: topPadding + moyDiscSize + 2)
    }

    private enum DiscKind {
        case min
        case moy
        case max
    }

    private struct DiscLayout: Identifiable {
        let id: String
        let kind: DiscKind
        let value: Double
        let trueX: CGFloat
        var displayX: CGFloat
        let size: CGFloat
    }

    /// Calcule les positions horizontales de `min`, `moy` et `max` en garantissant
    /// qu'aucun disque n'est masqué ni ne chevauche son voisin (décalage minimal).
    private func resolveDiscLayouts(
        minValue: Double?,
        moyValue: Double?,
        maxValue: Double?,
        xFor: (Double) -> CGFloat,
        boundsWidth: CGFloat
    ) -> [DiscLayout] {
        var items: [DiscLayout] = []
        if let lo = minValue {
            let x = xFor(lo)
            items.append(DiscLayout(id: "min", kind: .min, value: lo, trueX: x, displayX: x, size: discSize))
        }
        if let cls = moyValue {
            let x = xFor(cls)
            items.append(DiscLayout(id: "moy", kind: .moy, value: cls, trueX: x, displayX: x, size: moyDiscSize))
        }
        if let hi = maxValue {
            let x = xFor(hi)
            items.append(DiscLayout(id: "max", kind: .max, value: hi, trueX: x, displayX: x, size: discSize))
        }
        guard items.count >= 2 else {
            return items
        }

        items.sort { lhs, rhs in
            if abs(lhs.trueX - rhs.trueX) > 0.01 { return lhs.trueX < rhs.trueX }
            let order: (DiscKind) -> Int = { kind in
                switch kind {
                case .min: return 0
                case .moy: return 1
                case .max: return 2
                }
            }
            return order(lhs.kind) < order(rhs.kind)
        }

        let spacing: CGFloat = 1.5
        for _ in 0..<8 {
            for i in 0..<(items.count - 1) {
                let minDist = (items[i].size + items[i + 1].size) * 0.5 + spacing
                let currentDist = items[i + 1].displayX - items[i].displayX
                if currentDist < minDist {
                    let overlap = minDist - currentDist
                    if items[i].kind == .moy {
                        items[i].displayX -= overlap * 0.25
                        items[i + 1].displayX += overlap * 0.75
                    } else if items[i + 1].kind == .moy {
                        items[i].displayX -= overlap * 0.75
                        items[i + 1].displayX += overlap * 0.25
                    } else {
                        items[i].displayX -= overlap * 0.5
                        items[i + 1].displayX += overlap * 0.5
                    }
                }
            }
            for i in items.indices {
                let half = items[i].size * 0.5
                items[i].displayX = min(max(items[i].displayX, half), boundsWidth - half)
            }
        }

        // Passe finale garantie sans chevauchement (gauche -> droite puis droite -> gauche si bord droit atteint)
        for i in 1..<items.count {
            let minDist = (items[i - 1].size + items[i].size) * 0.5 + spacing
            if items[i].displayX - items[i - 1].displayX < minDist {
                items[i].displayX = items[i - 1].displayX + minDist
            }
        }
        let lastHalf = items[items.count - 1].size * 0.5
        if items[items.count - 1].displayX > boundsWidth - lastHalf {
            items[items.count - 1].displayX = boundsWidth - lastHalf
            if items.count >= 2 {
                for i in stride(from: items.count - 2, through: 0, by: -1) {
                    let minDist = (items[i].size + items[i + 1].size) * 0.5 + spacing
                    if items[i + 1].displayX - items[i].displayX < minDist {
                        items[i].displayX = max(items[i].size * 0.5, items[i + 1].displayX - minDist)
                    }
                }
            }
        }

        // Dessiner `moy` en dernier pour le garder visuellement au premier plan
        return items.sorted { lhs, rhs in
            if lhs.kind == .moy && rhs.kind != .moy { return false }
            if lhs.kind != .moy && rhs.kind == .moy { return true }
            return lhs.displayX < rhs.displayX
        }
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

import SwiftUI
import NotEdShared

/// Barre de progression ultra-compacte façon « Apple Météo » (Variante C validée) :
/// - Barre de fond pleine largeur (`0 → outOf`)
/// - Segment doux coloré entre `min` et `max`
/// - Trait vertical pour la moyenne de classe
/// - Pastille (matière ou `MOY-GEN`) superposée tout à gauche
/// - Note de l'élève à sa position exacte (décalée légèrement si trop proche du bord ou de la pastille)
/// - Ligne optionnelle `min / moy / max` alignée dessous (sans chevauchement)
struct CompactWeatherGradeBar<LeadingPill: View>: View {
    let value: Double
    let outOf: Double
    let classAverage: Double?
    let classMin: Double?
    let classMax: Double?
    let barColor: Color
    let theme: NotEdThemeID
    let isDark: Bool
    var isAverage: Bool = false
    var isHero: Bool = false
    var showClassLabels: Bool = false
    @ViewBuilder let leadingPill: () -> LeadingPill

    @State private var measuredPillWidth: CGFloat = 58

    private var safeOutOf: Double { outOf > 0 ? outOf : 20 }

    private var formattedValue: String {
        isAverage
            ? NumberFormatters.french2(value)
            : NumberFormatters.french(value, maxDecimals: 2)
    }

    private var trackHeight: CGFloat { isHero ? 14 : 11 }
    private var rowHeight: CGFloat { isHero ? 32 : 28 }

    private var solidCardFill: Color {
        switch theme {
        case .paper: return Color(red: 1.0, green: 0.992, blue: 0.941)
        case .highlighterGreen: return Color(red: 1.0, green: 1.0, blue: 0.988)
        default: return theme.palette.cardFill
        }
    }

    var body: some View {
        let p = theme.palette

        VStack(spacing: 3) {
            GeometryReader { geo in
                let width = max(80, geo.size.width)
                let xFor: (Double) -> CGFloat = { v in
                    let r = CGFloat(min(1, max(0, v / safeOutOf)))
                    return r * width
                }

                let minX = classMin.map(xFor)
                let maxX = classMax.map(xFor)
                let moyX = classAverage.map(xFor)
                let rawValX = xFor(value)
                let estBubbleHalf = max(17, CGFloat(formattedValue.count) * (isHero ? 4.4 : 3.9) + 6)
                let minSafeValX = measuredPillWidth + estBubbleHalf + 4
                let maxSafeValX = max(minSafeValX, width - estBubbleHalf - 1)
                let valX = min(max(rawValX, minSafeValX), maxSafeValX)

                ZStack(alignment: .leading) {
                    // Track de fond 0 -> outOf
                    Capsule()
                        .fill(p.barTrack)
                        .frame(width: width, height: trackHeight)

                    // Segment classe [min -> max] adouci
                    if let loX = minX, let hiX = maxX {
                        let start = min(loX, hiX)
                        let end = max(loX, hiX)
                        Capsule()
                            .fill(barColor.opacity(isDark ? 0.38 : 0.30))
                            .frame(width: max(trackHeight, end - start), height: trackHeight)
                            .offset(x: start)
                    } else if let loX = minX {
                        Capsule()
                            .fill(barColor.opacity(isDark ? 0.32 : 0.24))
                            .frame(width: max(trackHeight, width - loX), height: trackHeight)
                            .offset(x: loX)
                    }

                    // Trait vertical moyenne de classe
                    if let clsX = moyX {
                        RoundedRectangle(cornerRadius: 1.1)
                            .fill(p.classStroke.opacity(isDark ? 0.95 : 0.85))
                            .frame(width: 2.2, height: trackHeight + 8)
                            .position(x: min(max(clsX, 2), width - 2), y: rowHeight / 2)
                    }

                    // Pastille matière (ou MOY-GEN) par-dessus tout à gauche (fond 100 % opaque assorti à l'encart)
                    leadingPill()
                        .background {
                            if p.isHighlighter {
                                HighlighterStroke()
                                    .fill(solidCardFill)
                                    .padding(.horizontal, -2)
                                    .padding(.vertical, -1.5)
                                    .rotationEffect(.degrees(-1.0))
                            } else {
                                Capsule().fill(solidCardFill)
                            }
                        }
                        .onGeometryChange(for: CGFloat.self) { proxy in
                            proxy.size.width
                        } action: { newWidth in
                            if newWidth > 10 && abs(newWidth - measuredPillWidth) > 1 {
                                measuredPillWidth = newWidth
                            }
                        }

                    // Note de l'élève positionnée sur la barre
                    gradeBubble(p: p)
                        .position(x: valX, y: rowHeight / 2)
                }
                .frame(width: width, height: rowHeight)
            }
            .frame(height: rowHeight)

            if showClassLabels {
                classLabelsRow(p: p)
            }
        }
    }

    @ViewBuilder
    private func gradeBubble(p: ThemePalette) -> some View {
        let fontSize: CGFloat = isHero ? 13.5 : 11.5
        if p.isHandDrawn {
            Text(formattedValue)
                .font(theme.numberFont(size: fontSize, weight: .bold))
                .foregroundStyle(p.text)
                .padding(.horizontal, isHero ? 8 : 6.5)
                .padding(.vertical, 1.5)
                .background(
                    HandDrawnLoop()
                        .fill(solidCardFill)
                        .padding(.horizontal, -1.5)
                        .padding(.vertical, -1.5)
                )
                .overlay(
                    HandDrawnLoop()
                        .stroke(barColor, style: StrokeStyle(lineWidth: 2.0, lineCap: .round, lineJoin: .round))
                        .padding(.horizontal, -1.5)
                        .padding(.vertical, -1.5)
                )
                .rotationEffect(.degrees(-2.0))
                .fixedSize()
        } else if p.isHighlighter {
            Text(formattedValue)
                .font(theme.numberFont(size: fontSize, weight: .bold))
                .foregroundStyle(barColor.highlighterActiveForeground)
                .padding(.horizontal, isHero ? 8.5 : 7)
                .padding(.vertical, isHero ? 2.5 : 2)
                .background {
                    HighlighterPillBackground(
                        color: barColor,
                        isActive: true,
                        isDark: isDark,
                        rotation: -1.8,
                        underlineThickness: isHero ? 2.4 : 2.0,
                        paperBacking: solidCardFill
                    )
                }
                .fixedSize()
        } else {
            Text(formattedValue)
                .font(theme.numberFont(size: fontSize, weight: .bold))
                .foregroundStyle(.white)
                .padding(.horizontal, isHero ? 8.5 : 7)
                .padding(.vertical, isHero ? 2.5 : 2)
                .background(Capsule().fill(barColor))
                .overlay(Capsule().stroke(p.cardFill, lineWidth: 2))
                .shadow(color: .black.opacity(0.12), radius: 2.5, y: 1)
                .fixedSize()
        }
    }

    @ViewBuilder
    private func classLabelsRow(p: ThemePalette) -> some View {
        if classMin != nil || classAverage != nil || classMax != nil {
            GeometryReader { geo in
                let width = max(80, geo.size.width)
                let xFor: (Double) -> CGFloat = { v in
                    let r = CGFloat(min(1, max(0, v / safeOutOf)))
                    return r * width
                }
                let labels = resolveClassLabelPositions(xFor: xFor, boundsWidth: width)

                ZStack(alignment: .topLeading) {
                    ForEach(labels) { item in
                        Text(NumberFormatters.french(item.value, maxDecimals: 1))
                            .font(.system(size: isHero ? 10.5 : 10, weight: item.isMoy ? .bold : .semibold, design: .rounded))
                            .foregroundStyle(item.isMoy ? p.classStroke : p.muted)
                            .monospacedDigit()
                            .fixedSize()
                            .position(x: item.displayX, y: 7)
                    }
                }
            }
            .frame(height: 14)
        }
    }

    private struct ClassLabelItem: Identifiable {
        let id: String
        let value: Double
        let isMoy: Bool
        var displayX: CGFloat
        let estWidth: CGFloat
    }

    private func resolveClassLabelPositions(xFor: (Double) -> CGFloat, boundsWidth: CGFloat) -> [ClassLabelItem] {
        var items: [ClassLabelItem] = []
        if let lo = classMin {
            let txt = NumberFormatters.french(lo, maxDecimals: 1)
            items.append(ClassLabelItem(id: "min", value: lo, isMoy: false, displayX: xFor(lo), estWidth: CGFloat(txt.count) * 6.2 + 4))
        }
        if let cls = classAverage {
            let txt = NumberFormatters.french(cls, maxDecimals: 1)
            items.append(ClassLabelItem(id: "moy", value: cls, isMoy: true, displayX: xFor(cls), estWidth: CGFloat(txt.count) * 6.5 + 4))
        }
        if let hi = classMax {
            let txt = NumberFormatters.french(hi, maxDecimals: 1)
            items.append(ClassLabelItem(id: "max", value: hi, isMoy: false, displayX: xFor(hi), estWidth: CGFloat(txt.count) * 6.2 + 4))
        }

        items.sort { $0.displayX < $1.displayX }
        let spacing: CGFloat = 5
        for _ in 0..<6 {
            for i in 0..<max(0, items.count - 1) {
                let minDist = (items[i].estWidth + items[i + 1].estWidth) * 0.5 + spacing
                let dist = items[i + 1].displayX - items[i].displayX
                if dist < minDist {
                    let overlap = minDist - dist
                    if items[i].isMoy {
                        items[i].displayX -= overlap * 0.25
                        items[i + 1].displayX += overlap * 0.75
                    } else if items[i + 1].isMoy {
                        items[i].displayX -= overlap * 0.75
                        items[i + 1].displayX += overlap * 0.25
                    } else {
                        items[i].displayX -= overlap * 0.5
                        items[i + 1].displayX += overlap * 0.5
                    }
                }
            }
            for i in items.indices {
                let half = items[i].estWidth * 0.5
                items[i].displayX = min(max(items[i].displayX, half), boundsWidth - half)
            }
        }
        return items
    }
}

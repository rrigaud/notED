import SwiftUI

enum BubbleBarSize {
    case compact
    case normal
    case hero
}

/// Composant signature : bulle BD pointant vers la note obtenue + droite graduée (min → moy → max).
struct BubbleGradeBar: View {
    let value: Double
    let outOf: Double
    let classAverage: Double?
    let classMin: Double?
    let classMax: Double?
    let size: BubbleBarSize
    let isAverage: Bool
    let theme: NotEdThemeID

    private var safeOutOf: Double { outOf > 0 ? outOf : 20 }
    private var ratio: CGFloat { CGFloat(min(1, max(0, value / safeOutOf))) }

    private var topPadding: CGFloat {
        switch size {
        case .compact: return 27
        case .normal: return 31
        case .hero: return 42
        }
    }

    private var barHeight: CGFloat {
        switch size {
        case .compact: return 7
        case .normal: return 9
        case .hero: return 13
        }
    }

    private var valueFontSize: CGFloat {
        switch size {
        case .compact: return 12
        case .normal: return 13
        case .hero: return 19
        }
    }

    var body: some View {
        let p = theme.palette
        let showScaleSuffix = !isAverage && safeOutOf != 20.0
        let formattedValue = isAverage || size == .hero
            ? NumberFormatters.french2(value)
            : NumberFormatters.french(value, maxDecimals: 1)

        GeometryReader { geo in
            let w = geo.size.width
            let barY = topPadding
            let rawX = w * ratio
            let bubbleX = min(max(rawX, 28), max(28, w - 28))

            let minRatio = classMin.map { CGFloat(min(1, max(0, $0 / safeOutOf))) }
            let maxRatio = classMax.map { CGFloat(min(1, max(0, $0 / safeOutOf))) }
            let clsRatio = classAverage.map { CGFloat(min(1, max(0, $0 / safeOutOf))) }

            ZStack(alignment: .topLeading) {
                // Bulle BD
                VStack(spacing: 0) {
                    HStack(alignment: .firstTextBaseline, spacing: 1) {
                        Text(formattedValue)
                            .font(theme.numberFont(size: valueFontSize, weight: .bold))
                            .foregroundStyle(p.text)
                        if showScaleSuffix {
                            Text("/\(NumberFormatters.french(safeOutOf, maxDecimals: 0))")
                                .font(.system(size: 10))
                                .foregroundStyle(p.muted)
                        }
                    }
                    .padding(.horizontal, size == .hero ? 12 : (p.isHandDrawn ? 8 : 7))
                    .padding(.vertical, size == .hero ? 6 : (p.isHandDrawn ? 4 : 2))
                    .background {
                        if p.isHighlighter {
                            HighlighterStroke()
                                .fill(p.accentSoft)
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
                                .stroke(p.accent, style: StrokeStyle(lineWidth: size == .hero ? 2.4 : 2.0, lineCap: .round, lineJoin: .round))
                                .padding(.horizontal, -2)
                                .padding(.vertical, -3)
                        } else if !p.isHighlighter {
                            RoundedRectangle(cornerRadius: p.isRetro ? 4 : 8, style: .continuous)
                                .stroke(p.accent, lineWidth: 1.8)
                        }
                    }
                    .rotationEffect(.degrees(p.isHandDrawn ? -2.0 : (p.isHighlighter ? -1.0 : 0)))

                    BubblePointer()
                        .fill(p.accent)
                        .frame(width: 9, height: 5)
                }
                .position(x: bubbleX, y: size == .hero ? 20 : 13)

                // Droite graduée
                ZStack(alignment: .leading) {
                    Capsule().fill(p.barTrack).frame(height: barHeight)

                    // Étendue min → max de la classe
                    if let lo = minRatio, let hi = maxRatio, hi >= lo {
                        Capsule()
                            .fill(p.muted.opacity(0.28))
                            .frame(width: max(4, w * (hi - lo)), height: barHeight)
                            .offset(x: w * lo)
                    }

                    // Barre élève
                    Capsule()
                        .fill(p.accent)
                        .frame(width: max(barHeight, rawX), height: barHeight)

                    // Petits tirets de graduation (0, 5, 10, 15, 20)
                    ForEach(1..<4, id: \.self) { step in
                        let tickX = w * CGFloat(step) / 4.0
                        Rectangle()
                            .fill(p.text.opacity(step == 2 ? 0.35 : 0.18))
                            .frame(width: 1, height: step == 2 ? barHeight + 4 : barHeight)
                            .position(x: tickX, y: barHeight / 2)
                    }

                    // Repère moyenne de classe
                    if let c = clsRatio {
                        Rectangle()
                            .fill(p.classStroke)
                            .frame(width: 2, height: barHeight + 6)
                            .position(x: w * c, y: barHeight / 2)
                    }
                }
                .frame(height: barHeight)
                .offset(y: barY)

                // Étiquettes min / moy / max discrètes en dessous (anti-chevauchement simple)
                let minLabelX = minRatio.map { min(max(w * $0, 14), w - 14) }
                let clsLabelX = clsRatio.map { min(max(w * $0, 26), w - 26) }
                let maxLabelX = maxRatio.map { min(max(w * $0, 14), w - 14) }

                if let lo = classMin, let x = minLabelX,
                   clsLabelX.map({ abs($0 - x) > 34 }) ?? true {
                    Text(NumberFormatters.french(lo))
                        .font(.system(size: 10, design: .monospaced))
                        .foregroundStyle(p.muted)
                        .position(x: x, y: barY + barHeight + 11)
                }

                if let cls = classAverage, let x = clsLabelX {
                    Text("moy \(NumberFormatters.french(cls))")
                        .font(.system(size: 10, weight: .semibold, design: .monospaced))
                        .foregroundStyle(p.text)
                        .position(x: x, y: barY + barHeight + 11)
                }

                if let hi = classMax, let x = maxLabelX,
                   clsLabelX.map({ abs($0 - x) > 34 }) ?? true {
                    Text(NumberFormatters.french(hi))
                        .font(.system(size: 10, design: .monospaced))
                        .foregroundStyle(p.muted)
                        .position(x: x, y: barY + barHeight + 11)
                }
            }
        }
        .frame(height: topPadding + barHeight + 19)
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

import SwiftUI
import NotEdShared

struct RadarChartView: View, Equatable {
    let summary: PeriodSummary
    let theme: NotEdThemeID
    var isSimplified: Bool = false
    var showCenterAverage: Bool = true
    var chartHeight: CGFloat? = 224

    static func == (lhs: RadarChartView, rhs: RadarChartView) -> Bool {
        lhs.theme == rhs.theme
            && lhs.isSimplified == rhs.isSimplified
            && lhs.showCenterAverage == rhs.showCenterAverage
            && lhs.chartHeight == rhs.chartHeight
            && lhs.summary.periodCode == rhs.summary.periodCode
            && lhs.summary.generalAverage?.doubleValue == rhs.summary.generalAverage?.doubleValue
            && lhs.summary.classGeneralAverage?.doubleValue == rhs.summary.classGeneralAverage?.doubleValue
            && lhs.summary.subjects.count == rhs.summary.subjects.count
    }

    private var subjects: [ComputedSubject] {
        Array(summary.subjects.filter { $0.average != nil }.prefix(14))
    }

    var body: some View {
        let p = theme.palette
        GeometryReader { geo in
            let size = min(geo.size.width, geo.size.height)
            let center = CGPoint(x: geo.size.width / 2, y: geo.size.height / 2)
            let hasCenter = !isSimplified && showCenterAverage
            let maxR = size * (isSimplified ? 0.47 : (hasCenter ? 0.36 : 0.38))
            let minR: CGFloat = hasCenter ? size * 0.16 : 0

            ZStack {
                Canvas { context, _ in
                    let items = subjects
                    guard items.count >= 3 else { return }
                    let count = items.count

                    // Grille 5 / 10 / 15 / 20 démarrant au bord de l'anneau central
                    for step in [5.0, 10.0, 15.0, 20.0] {
                        let r = minR + (step / 20.0) * (maxR - minR)
                        var poly = Path()
                        for i in 0..<count {
                            let pt = point(center: center, radius: r, index: i, count: count)
                            if i == 0 { poly.move(to: pt) } else { poly.addLine(to: pt) }
                        }
                        poly.closeSubpath()
                        let isHalf = step == 10.0
                        context.stroke(
                            poly,
                            with: .color(p.cardBorder.opacity(isHalf ? 1.0 : 0.65)),
                            style: StrokeStyle(lineWidth: isSimplified ? (isHalf ? 0.9 : 0.6) : (isHalf ? 1.2 : 0.8), dash: isHalf ? [3, 3] : [])
                        )
                    }

                    // Axes
                    for i in 0..<count {
                        let p0 = point(center: center, radius: minR, index: i, count: count)
                        let p1 = point(center: center, radius: maxR, index: i, count: count)
                        var axis = Path()
                        axis.move(to: p0)
                        axis.addLine(to: p1)
                        context.stroke(axis, with: .color(p.cardBorder.opacity(0.65)), lineWidth: isSimplified ? 0.6 : 0.8)
                    }

                    // Contour moyenne de classe
                    var classPath = Path()
                    var hasClass = false
                    for (i, item) in items.enumerated() {
                        let val = item.classAverage?.doubleValue ?? 0.0
                        if item.classAverage != nil { hasClass = true }
                        let r = minR + (min(20.0, max(0.0, val)) / 20.0) * (maxR - minR)
                        let pt = point(center: center, radius: r, index: i, count: count)
                        if i == 0 { classPath.move(to: pt) } else { classPath.addLine(to: pt) }
                    }
                    classPath.closeSubpath()
                    if hasClass {
                        context.stroke(classPath, with: .color(p.classStroke.opacity(0.85)), lineWidth: isSimplified ? 1.3 : 1.7)
                    }

                    // Polygone élève
                    var studentPath = Path()
                    for (i, item) in items.enumerated() {
                        let val = item.average?.doubleValue ?? 0.0
                        let r = minR + (min(20.0, max(0.0, val)) / 20.0) * (maxR - minR)
                        let pt = point(center: center, radius: r, index: i, count: count)
                        if i == 0 { studentPath.move(to: pt) } else { studentPath.addLine(to: pt) }
                    }
                    studentPath.closeSubpath()
                    context.fill(studentPath, with: .color(p.accentSoft))
                    context.stroke(studentPath, with: .color(p.accent), style: StrokeStyle(lineWidth: isSimplified ? 1.7 : 2.2, lineJoin: .round))

                    let dotRadius: CGFloat = isSimplified ? 2.0 : 3.0
                    for (i, item) in items.enumerated() {
                        let val = item.average?.doubleValue ?? 0.0
                        let r = minR + (min(20.0, max(0.0, val)) / 20.0) * (maxR - minR)
                        let pt = point(center: center, radius: r, index: i, count: count)
                        let dot = CGRect(x: pt.x - dotRadius, y: pt.y - dotRadius, width: dotRadius * 2, height: dotRadius * 2)
                        context.fill(Path(ellipseIn: dot), with: .color(p.accent))
                    }

                    // Labels courts autour du radar (masqués en mode simplifié)
                    if !isSimplified {
                        for (i, item) in items.enumerated() {
                            let labelPt = point(center: center, radius: maxR + 20, index: i, count: count)
                            let label = Text(shortLabel(for: item))
                                .font(.system(size: 11, weight: .medium))
                                .foregroundColor(p.muted)
                            context.draw(context.resolve(label), at: labelPt, anchor: .center)
                        }
                    }
                }

                // Disque central dédié à la moyenne générale (masqué en mode simplifié ou si déjà affiché au-dessus)
                if hasCenter {
                    Circle()
                        .fill(p.cardFill)
                        .overlay(Circle().stroke(p.cardBorder, lineWidth: 1))
                        .frame(width: minR * 2, height: minR * 2)
                        .overlay {
                            Text(summary.generalAverage.map { NumberFormatters.french2($0.doubleValue) } ?? "—")
                                .font(theme.numberFont(size: 20, weight: .bold))
                                .foregroundStyle(p.text)
                                .lineLimit(1)
                                .minimumScaleFactor(0.55)
                                .padding(.horizontal, 4)
                        }
                }
            }
        }
        .frame(height: chartHeight)
    }

    private func point(center: CGPoint, radius: CGFloat, index: Int, count: Int) -> CGPoint {
        let angle = (2.0 * .pi * Double(index)) / Double(count) - .pi / 2.0
        return CGPoint(
            x: center.x + CGFloat(cos(angle)) * radius,
            y: center.y + CGFloat(sin(angle)) * radius
        )
    }

    private func shortLabel(for subject: ComputedSubject) -> String {
        let code = subject.code.trimmingCharacters(in: .whitespacesAndNewlines)
        if code.count >= 2 && code.count <= 5 {
            return code.uppercased()
        }
        return String(subject.name.prefix(4)).uppercased()
    }
}

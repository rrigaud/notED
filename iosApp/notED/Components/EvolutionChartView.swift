import SwiftUI
import Charts
import NotEdShared

/// Point individuel superposé sur la courbe de moyenne (détail d'une matière).
struct EvolutionGradePoint: Identifiable {
    let id: String
    let index: Int
    let valueOn20: Double
    let coefficient: Double
    let label: String
}

struct EvolutionChartView: View {
    let points: [EvolutionPoint]
    let theme: NotEdThemeID
    var height: CGFloat = 132
    var gradePoints: [EvolutionGradePoint] = []
    var showAllGradeLabels: Bool = false
    var selectedGradeId: String? = nil
    var onSelectGrade: ((String) -> Void)? = nil

    private var domain: ClosedRange<Double> {
        var allValues = points.flatMap { point -> [Double] in
            var arr = [point.average]
            if let cls = point.classAverage?.doubleValue { arr.append(cls) }
            return arr
        }
        allValues.append(contentsOf: gradePoints.map(\.valueOn20))
        guard let lo = allValues.min(), let hi = allValues.max() else {
            return 0...20
        }
        return max(0, floor(lo - 1.5))...min(20, ceil(hi + 1.8))
    }

    var body: some View {
        let p = theme.palette
        let highlight = theme.selectionHighlightColor

        if points.count < 2 {
            HStack {
                Text("Courbe disponible dès 2 notes.")
                    .font(.caption)
                    .foregroundStyle(p.muted)
                Spacer()
            }
            .padding(.vertical, 8)
        } else {
            VStack(alignment: .leading, spacing: 6) {
                Chart {
                    ForEach(Array(points.enumerated()), id: \.offset) { idx, pt in
                        AreaMark(
                            x: .value("Étape", idx),
                            yStart: .value("Min", domain.lowerBound),
                            yEnd: .value("Élève", pt.average)
                        )
                        .foregroundStyle(p.accentSoft)
                        .interpolationMethod(.monotone)

                        LineMark(
                            x: .value("Étape", idx),
                            y: .value("Élève", pt.average),
                            series: .value("Série", "Élève")
                        )
                        .foregroundStyle(p.accent)
                        .lineStyle(StrokeStyle(lineWidth: 2.3))
                        .interpolationMethod(.monotone)

                        if gradePoints.isEmpty {
                            PointMark(
                                x: .value("Étape", idx),
                                y: .value("Élève", pt.average)
                            )
                            .foregroundStyle(p.accent)
                            .symbolSize(24)
                        }

                        if let cls = pt.classAverage?.doubleValue {
                            LineMark(
                                x: .value("Étape", idx),
                                y: .value("Classe", cls),
                                series: .value("Série", "Classe")
                            )
                            .foregroundStyle(p.classStroke.opacity(0.65))
                            .lineStyle(StrokeStyle(lineWidth: 1.4, dash: [4, 4]))
                            .interpolationMethod(.monotone)
                        }
                    }

                    // Points individuels non reliés (notes réelles ramenées sur /20)
                    ForEach(gradePoints) { gp in
                        let isSelected = gp.id == selectedGradeId
                        let baseDiameter = min(11.0, max(7.0, 6.2 + gp.coefficient * 1.4))
                        let diameter = isSelected ? baseDiameter + 3.5 : baseDiameter
                        let nearTop = gp.valueOn20 > domain.upperBound - 2.2
                        let showLabel = isSelected || showAllGradeLabels

                        PointMark(
                            x: .value("Étape", gp.index),
                            y: .value("Note", gp.valueOn20)
                        )
                        .symbol {
                            ZStack {
                                if isSelected {
                                    Circle()
                                        .fill(highlight.opacity(0.24))
                                        .frame(width: diameter + 10, height: diameter + 10)
                                }
                                Circle()
                                    .fill(isSelected ? highlight : p.cardFill)
                                    .overlay(
                                        Circle()
                                            .stroke(isSelected ? Color.white : p.accent, lineWidth: isSelected ? 2.2 : 1.9)
                                    )
                                    .frame(width: diameter, height: diameter)
                            }
                            .animation(.snappy(duration: 0.2), value: isSelected)
                        }
                        .annotation(position: nearTop ? .bottom : .top, spacing: isSelected ? 5 : 3) {
                            if showLabel {
                                Text(gp.label)
                                    .font(.system(size: isSelected ? 11 : 9.5, weight: .bold, design: .rounded))
                                    .foregroundStyle(isSelected ? highlight : p.accent)
                                    .padding(.horizontal, isSelected ? 4 : 0)
                                    .padding(.vertical, isSelected ? 1 : 0)
                                    .background {
                                        if isSelected {
                                            Capsule().fill(p.cardFill.opacity(0.92))
                                        }
                                    }
                                    .animation(.snappy(duration: 0.2), value: isSelected)
                            }
                        }
                    }
                }
                .chartYScale(domain: domain)
                .chartXAxis(.hidden)
                .chartYAxis {
                    AxisMarks(position: .leading, values: .automatic(desiredCount: 3)) { value in
                        AxisGridLine().foregroundStyle(p.cardBorder)
                        AxisValueLabel {
                            if let v = value.as(Double.self) {
                                Text(NumberFormatters.french(v, maxDecimals: 0))
                                    .font(.system(size: 10))
                                    .foregroundStyle(p.muted)
                            }
                        }
                    }
                }
                .chartOverlay { proxy in
                    if !gradePoints.isEmpty, onSelectGrade != nil {
                        GeometryReader { geo in
                            Color.clear
                                .contentShape(Rectangle())
                                .gesture(
                                    SpatialTapGesture().onEnded { value in
                                        handleTap(at: value.location, proxy: proxy, geo: geo)
                                    }
                                )
                        }
                    }
                }
                .frame(height: height)

                if !gradePoints.isEmpty {
                    HStack(spacing: 12) {
                        HStack(spacing: 4) {
                            Rectangle()
                                .fill(p.accent)
                                .frame(width: 12, height: 2.3)
                            Text("Moyenne")
                        }
                        HStack(spacing: 4) {
                            Circle()
                                .fill(p.cardFill)
                                .overlay(Circle().stroke(p.accent, lineWidth: 1.6))
                                .frame(width: 8, height: 8)
                            Text("Note obtenue")
                        }
                        HStack(spacing: 4) {
                            HStack(spacing: 2) {
                                Rectangle().fill(p.classStroke.opacity(0.65)).frame(width: 4, height: 1.4)
                                Rectangle().fill(p.classStroke.opacity(0.65)).frame(width: 4, height: 1.4)
                            }
                            Text("Classe")
                        }
                    }
                    .font(.system(size: 10))
                    .foregroundStyle(p.muted)
                }
            }
        }
    }

    private func handleTap(at location: CGPoint, proxy: ChartProxy, geo: GeometryProxy) {
        guard let plotFrame = proxy.plotFrame else { return }
        let frame = geo[plotFrame]
        let plotLocation = CGPoint(x: location.x - frame.origin.x, y: location.y - frame.origin.y)

        var best: (id: String, dist: CGFloat)?
        for gp in gradePoints {
            guard let pt = proxy.position(for: (x: gp.index, y: gp.valueOn20)) else { continue }
            let dx = abs(pt.x - plotLocation.x)
            let dy = abs(pt.y - plotLocation.y)
            let dist = hypot(dx, dy)
            if dx <= 28 && dist <= 44 {
                if best == nil || dist < best!.dist {
                    best = (gp.id, dist)
                }
            }
        }

        if let hit = best {
            onSelectGrade?(hit.id)
        }
    }
}

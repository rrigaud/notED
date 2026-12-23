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

/// Note active affichée à sa hauteur réelle `/20` hors de la courbe générale (Bilan ↔ scroll).
struct EvolutionActiveGrade: Equatable {
    let stepIndex: Int
    let valueOn20: Double
    let label: String
}

/// Ligne verticale pointillée marquant le passage d'une période à une autre (vue Année).
struct EvolutionPeriodBoundary: Identifiable {
    let x: Double
    let label: String
    var id: String { "\(label)_\(x)" }
}

struct EvolutionChartView: View {
    let points: [EvolutionPoint]
    let theme: NotEdThemeID
    var height: CGFloat = 132
    var gradePoints: [EvolutionGradePoint] = []
    var periodBoundaries: [EvolutionPeriodBoundary] = []
    var showAllGradeLabels: Bool = false
    var showStaticAveragePoints: Bool = true
    var activeStepIndex: Int? = nil
    var activeGrade: EvolutionActiveGrade? = nil
    var selectedGradeId: String? = nil
    var onSelectGrade: ((String) -> Void)? = nil
    var onSelectStepIndex: ((Int) -> Void)? = nil

    private var domain: ClosedRange<Double> {
        var allValues = points.flatMap { point -> [Double] in
            var arr = [point.average]
            if let cls = point.classAverage?.doubleValue { arr.append(cls) }
            return arr
        }
        allValues.append(contentsOf: gradePoints.map(\.valueOn20))
        if let activeVal = activeGrade?.valueOn20 {
            allValues.append(activeVal)
        }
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
                    // Séparateurs pointillés entre périodes (T1 | T2 | T3 ou S1 | S2)
                    ForEach(periodBoundaries) { boundary in
                        RuleMark(x: .value("Étape", boundary.x))
                            .foregroundStyle(p.muted.opacity(0.55))
                            .lineStyle(StrokeStyle(lineWidth: 1.1, dash: [4, 3]))
                            .annotation(position: .top, alignment: .center, spacing: 2) {
                                Text(boundary.label)
                                    .font(.system(size: 9.5, weight: .bold))
                                    .foregroundStyle(p.muted)
                                    .padding(.horizontal, 4)
                                    .padding(.vertical, 1)
                                    .background(Capsule().fill(p.cardFill.opacity(0.92)))
                            }
                    }

                    ForEach(Array(points.enumerated()), id: \.offset) { idx, pt in
                        let xPos = Double(idx)
                        AreaMark(
                            x: .value("Étape", xPos),
                            yStart: .value("Min", domain.lowerBound),
                            yEnd: .value("Élève", pt.average)
                        )
                        .foregroundStyle(p.accentSoft)
                        .interpolationMethod(.monotone)

                        LineMark(
                            x: .value("Étape", xPos),
                            y: .value("Élève", pt.average),
                            series: .value("Série", "Élève")
                        )
                        .foregroundStyle(p.accent)
                        .lineStyle(StrokeStyle(lineWidth: 2.3))
                        .interpolationMethod(.monotone)

                        if gradePoints.isEmpty && showStaticAveragePoints {
                            PointMark(
                                x: .value("Étape", xPos),
                                y: .value("Élève", pt.average)
                            )
                            .foregroundStyle(p.accent)
                            .symbolSize(24)
                        }

                        if let cls = pt.classAverage?.doubleValue {
                            LineMark(
                                x: .value("Étape", xPos),
                                y: .value("Classe", cls),
                                series: .value("Série", "Classe")
                            )
                            .foregroundStyle(p.classStroke.opacity(0.65))
                            .lineStyle(StrokeStyle(lineWidth: 1.4, dash: [4, 4]))
                            .interpolationMethod(.monotone)
                        }
                    }

                    // Curseur dynamique sur Bilan : note réelle hors de la courbe (avec dézoom/rezoom auto)
                    if gradePoints.isEmpty,
                       let active = activeGrade,
                       active.stepIndex >= 0, active.stepIndex < points.count {
                        let xPos = Double(active.stepIndex)
                        let curveAvg = points[active.stepIndex].average
                        let nearTop = active.valueOn20 > domain.upperBound - 2.4
                        let pillAlign: Alignment = active.stepIndex == 0
                            ? .leading
                            : (active.stepIndex == points.count - 1 ? .trailing : .center)

                        // Fin trait vertical reliant la moyenne générale à la note réelle
                        LineMark(
                            x: .value("Étape", xPos),
                            y: .value("Élève", curveAvg),
                            series: .value("Série", "Connecteur")
                        )
                        .foregroundStyle(highlight.opacity(0.45))
                        .lineStyle(StrokeStyle(lineWidth: 1.3, dash: [3, 3]))

                        LineMark(
                            x: .value("Étape", xPos),
                            y: .value("Élève", active.valueOn20),
                            series: .value("Série", "Connecteur")
                        )
                        .foregroundStyle(highlight.opacity(0.45))
                        .lineStyle(StrokeStyle(lineWidth: 1.3, dash: [3, 3]))

                        // Petit repère discret sur la courbe de moyenne à cette date
                        PointMark(
                            x: .value("Étape", xPos),
                            y: .value("Élève", curveAvg)
                        )
                        .symbol {
                            Circle()
                                .fill(p.cardFill)
                                .overlay(Circle().stroke(highlight, lineWidth: 1.6))
                                .frame(width: 7, height: 7)
                        }

                        // Point principal à la hauteur exacte de la note obtenue
                        PointMark(
                            x: .value("Étape", xPos),
                            y: .value("Note", active.valueOn20)
                        )
                        .symbol {
                            ZStack {
                                Circle()
                                    .fill(highlight.opacity(0.24))
                                    .frame(width: 22, height: 22)
                                Circle()
                                    .fill(highlight)
                                    .overlay(Circle().stroke(Color.white, lineWidth: 2.2))
                                    .frame(width: 11, height: 11)
                            }
                            .animation(.snappy(duration: 0.2), value: active)
                        }
                        .annotation(position: nearTop ? .bottom : .top, alignment: pillAlign, spacing: 5) {
                            Text(active.label)
                                .font(.system(size: 10, weight: .bold, design: .rounded))
                                .foregroundStyle(highlight)
                                .padding(.horizontal, 6)
                                .padding(.vertical, 2)
                                .background(Capsule().fill(p.cardFill.opacity(0.95)))
                                .overlay(Capsule().stroke(highlight.opacity(0.50), lineWidth: 0.9))
                                .animation(.snappy(duration: 0.2), value: active)
                        }
                    } else if gradePoints.isEmpty,
                              let activeIdx = activeStepIndex,
                              activeIdx >= 0, activeIdx < points.count {
                        let activePt = points[activeIdx]
                        let nearTop = activePt.average > domain.upperBound - 2.2
                        let dateShort = NumberFormatters.shortDate(activePt.date)
                        let pillText = dateShort == activePt.date
                            ? NumberFormatters.french2(activePt.average)
                            : "\(dateShort) · \(NumberFormatters.french2(activePt.average))"

                        PointMark(
                            x: .value("Étape", Double(activeIdx)),
                            y: .value("Élève", activePt.average)
                        )
                        .symbol {
                            ZStack {
                                Circle()
                                    .fill(highlight.opacity(0.24))
                                    .frame(width: 20, height: 20)
                                Circle()
                                    .fill(highlight)
                                    .overlay(Circle().stroke(Color.white, lineWidth: 2.2))
                                    .frame(width: 11, height: 11)
                            }
                            .animation(.snappy(duration: 0.2), value: activeIdx)
                        }
                        .annotation(position: nearTop ? .bottom : .top, spacing: 5) {
                            Text(pillText)
                                .font(.system(size: 10, weight: .bold, design: .rounded))
                                .foregroundStyle(highlight)
                                .padding(.horizontal, 5)
                                .padding(.vertical, 1.5)
                                .background(Capsule().fill(p.cardFill.opacity(0.94)))
                                .overlay(Capsule().stroke(highlight.opacity(0.45), lineWidth: 0.8))
                                .animation(.snappy(duration: 0.2), value: activeIdx)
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
                            x: .value("Étape", Double(gp.index)),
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
                .animation(.easeInOut(duration: 0.28), value: domain.lowerBound)
                .animation(.easeInOut(duration: 0.28), value: domain.upperBound)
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
                    if (!gradePoints.isEmpty && onSelectGrade != nil) || (gradePoints.isEmpty && onSelectStepIndex != nil) {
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

        if !gradePoints.isEmpty {
            var best: (id: String, dist: CGFloat)?
            for gp in gradePoints {
                guard let pt = proxy.position(for: (x: Double(gp.index), y: gp.valueOn20)) else { continue }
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
        } else if let onSelectStepIndex {
            var best: (idx: Int, dist: CGFloat)?
            for (idx, point) in points.enumerated() {
                guard let pt = proxy.position(for: (x: Double(idx), y: point.average)) else { continue }
                let dx = abs(pt.x - plotLocation.x)
                if dx <= 32 {
                    if best == nil || dx < best!.dist {
                        best = (idx, dx)
                    }
                }
            }
            if let hit = best {
                onSelectStepIndex(hit.idx)
            }
        }
    }
}

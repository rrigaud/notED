import SwiftUI
import Charts
import NotEdShared

struct EvolutionChartView: View {
    let points: [EvolutionPoint]
    let theme: NotEdThemeID
    var height: CGFloat = 132

    private var domain: ClosedRange<Double> {
        let allValues = points.flatMap { point -> [Double] in
            var arr = [point.average]
            if let cls = point.classAverage?.doubleValue { arr.append(cls) }
            return arr
        }
        guard let lo = allValues.min(), let hi = allValues.max() else {
            return 0...20
        }
        return max(0, floor(lo - 1.5))...min(20, ceil(hi + 1.5))
    }

    var body: some View {
        let p = theme.palette
        if points.count < 2 {
            HStack {
                Text("Courbe disponible dès 2 notes.")
                    .font(.caption)
                    .foregroundStyle(p.muted)
                Spacer()
            }
            .padding(.vertical, 8)
        } else {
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

                    PointMark(
                        x: .value("Étape", idx),
                        y: .value("Élève", pt.average)
                    )
                    .foregroundStyle(p.accent)
                    .symbolSize(24)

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
            .frame(height: height)
        }
    }
}

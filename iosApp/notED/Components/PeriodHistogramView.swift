import SwiftUI
import NotEdShared

/// Histogramme compact affiché dès la 2e période (`T1 | T2 · Année`), sans titre redondant.
struct PeriodHistogramView: View {
    let entries: [PeriodBarEntry]
    let selectedPeriodCode: String
    let theme: NotEdThemeID

    var body: some View {
        let p = theme.palette
        let annualCode = AverageCalculator.shared.ANNUAL_PERIOD_CODE
        let periodEntries = entries.filter { $0.periodCode != annualCode }
        let annualEntry = entries.first(where: { $0.periodCode == annualCode })

        HStack(alignment: .bottom, spacing: 12) {
            ForEach(periodEntries, id: \.periodCode) { entry in
                barColumn(entry: entry, isCurrent: entry.periodCode == selectedPeriodCode, theme: theme)
            }

            if let annual = annualEntry {
                Rectangle()
                    .fill(p.cardBorder)
                    .frame(width: 1, height: 54)
                    .padding(.bottom, 16)

                barColumn(entry: annual, isCurrent: selectedPeriodCode == annualCode, theme: theme)
            }
        }
        .padding(.top, 8)
    }

    private func barColumn(entry: PeriodBarEntry, isCurrent: Bool, theme: NotEdThemeID) -> some View {
        let p = theme.palette
        let height = max(14, CGFloat(min(20, max(0, entry.average)) / 20.0) * 58)

        return VStack(spacing: 4) {
            Text(NumberFormatters.french2(entry.average))
                .font(.system(size: 11, weight: .bold, design: .monospaced))
                .foregroundStyle(isCurrent ? p.accent : p.text)
                .minimumScaleFactor(0.8)
                .lineLimit(1)
            RoundedRectangle(cornerRadius: 6, style: .continuous)
                .fill(isCurrent ? p.accent : p.barTrack)
                .frame(width: 42, height: height)
            Text(entry.shortLabel)
                .font(.system(size: 11, weight: isCurrent ? .bold : .semibold))
                .foregroundStyle(isCurrent ? p.accent : p.muted)
                .minimumScaleFactor(0.8)
                .lineLimit(1)
        }
        .frame(maxWidth: .infinity)
    }
}

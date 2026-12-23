import SwiftUI
import NotEdShared

/// Histogramme compact affiché dès la 2e période (`T1/T2`, `T1/T2/T3` ou `S1/S2`), sans titre redondant.
struct PeriodHistogramView: View {
    let entries: [PeriodBarEntry]
    let selectedPeriodCode: String
    let theme: NotEdThemeID

    var body: some View {
        let p = theme.palette
        HStack(alignment: .bottom, spacing: 18) {
            ForEach(entries, id: \.periodCode) { entry in
                let isCurrent = entry.periodCode == selectedPeriodCode
                let height = max(14, CGFloat(min(20, max(0, entry.average)) / 20.0) * 58)

                VStack(spacing: 4) {
                    Text(NumberFormatters.french2(entry.average))
                        .font(.system(size: 11, weight: .bold, design: .monospaced))
                        .foregroundStyle(isCurrent ? p.accent : p.text)
                    RoundedRectangle(cornerRadius: 6, style: .continuous)
                        .fill(isCurrent ? p.accent : p.barTrack)
                        .frame(width: 42, height: height)
                    Text(entry.shortLabel)
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundStyle(p.muted)
                }
                .frame(maxWidth: .infinity)
            }
        }
        .padding(.top, 8)
    }
}

import SwiftUI
import NotEdShared

extension NotEdThemeID {
    /// Couleur contrastée utilisée pour mettre en avant la note active (courbe ↔ liste).
    var selectionHighlightColor: Color {
        switch self {
        case .neon:
            return Color(red: 0.133, green: 0.827, blue: 0.933) // Cyan électrique sur Néon Rose
        case .neonBlue:
            return Color(red: 0.980, green: 0.750, blue: 0.140) // Ambre lumineux sur Néon Bleu
        case .dark, .shadow:
            return Color(red: 0.220, green: 0.741, blue: 0.973) // Bleu ciel lumineux sur fond sombre
        default:
            return Color(red: 0.145, green: 0.388, blue: 0.922) // Bleu stylo élève (notED, Clair, Natif, Surligneur)
        }
    }
}

extension ComputedGrade {
    /// Une note est réellement comptée si elle est significative, non exclue et numérique.
    var isCountedInAverage: Bool {
        isSignificant && !isExcludedStatus && valueOn20 != nil
    }

    /// Statuts scolaires officiels (Absent, Dispensé, Non noté…) : toujours affichés car importants pour le suivi.
    var isOfficialSpecialStatus: Bool {
        let code = rawValue.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        switch code {
        case "ABS", "AB", "DISP", "DI", "EX", "NE", "N.NOT", "NN", "NR", "EA", "ND":
            return true
        default:
            return false
        }
    }

    /// Libellé lisible d'un statut scolaire spécial.
    var officialStatusLabel: String {
        let code = rawValue.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        switch code {
        case "ABS", "AB": return "Absent"
        case "DISP", "DI", "EX": return "Dispensé"
        case "N.NOT", "NN": return "Non noté"
        case "NE": return "Non évalué"
        case "NR": return "Non rendu"
        case "EA": return "En attente"
        case "ND": return "Non disponible"
        default: return rawValue.trimmingCharacters(in: .whitespacesAndNewlines)
        }
    }

    /// Vrai si la note doit être masquée lorsque « Afficher les notes non comptées » est désactivé.
    /// Les vrais statuts officiels (Absent, Dispensé, Non noté…) restent toujours visibles.
    var isHiddenNonCounted: Bool {
        !isCountedInAverage && !isOfficialSpecialStatus
    }

    /// Parseur Swift pur rapide (évite les allers-retours Kotlin `GradeParser` dans le scroll 120 Hz).
    var fastRawValue: Double {
        let cleaned = rawValue
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: "\u{00A0}", with: "")
            .replacingOccurrences(of: " ", with: "")
            .replacingOccurrences(of: ",", with: ".")
        if let parsed = Double(cleaned), parsed.isFinite {
            return parsed
        }
        return valueOn20?.doubleValue ?? 0
    }
}

enum NotEdThemeID: String, CaseIterable, Identifiable {
    case paper
    case highlighterGreen
    case neonBlue
    case neon
    case native
    case light
    case dark
    case shadow

    var id: String { rawValue }

    var displayName: String {
        switch self {
        case .paper: return "notED"
        case .highlighterGreen: return "Surligneur"
        case .native: return "iOS (Auto)"
        case .light: return "iOS (Clair)"
        case .dark: return "iOS (Sombre)"
        case .shadow: return "Shadow"
        case .neonBlue: return "Néon Bleu"
        case .neon: return "Néon Rose"
        }
    }

    var isPro: Bool {
        switch self {
        case .paper, .native, .light, .dark: return false
        case .shadow, .highlighterGreen, .neonBlue, .neon: return true
        }
    }

    var preferredColorScheme: ColorScheme? {
        switch self {
        case .native: return nil
        case .light, .paper, .highlighterGreen: return .light
        case .dark, .shadow, .neon, .neonBlue: return .dark
        }
    }

    var swatchGradient: LinearGradient {
        switch self {
        case .paper:
            return LinearGradient(colors: [Color(red: 1.0, green: 0.996, blue: 0.969), Color(red: 0.576, green: 0.773, blue: 0.992), Color(red: 0.863, green: 0.149, blue: 0.149)], startPoint: .topLeading, endPoint: .bottomTrailing)
        case .highlighterGreen:
            return LinearGradient(colors: [Color.white, Color(red: 0.525, green: 0.937, blue: 0.675), Color(red: 0.133, green: 0.773, blue: 0.369)], startPoint: .topLeading, endPoint: .bottomTrailing)
        case .neonBlue:
            return LinearGradient(colors: [Color(red: 0.02, green: 0.04, blue: 0.12), Color(red: 0.13, green: 0.83, blue: 0.93)], startPoint: .topLeading, endPoint: .bottomTrailing)
        case .neon:
            return LinearGradient(colors: [Color(red: 0.04, green: 0.02, blue: 0.08), Color(red: 1.0, green: 0.18, blue: 0.58)], startPoint: .topLeading, endPoint: .bottomTrailing)
        case .native:
            return LinearGradient(colors: [Color(red: 0.937, green: 0.965, blue: 1.0), Color(red: 0.118, green: 0.161, blue: 0.231)], startPoint: .topLeading, endPoint: .bottomTrailing)
        case .light:
            return LinearGradient(colors: [Color.white, Color(red: 0.945, green: 0.945, blue: 0.960)], startPoint: .topLeading, endPoint: .bottomTrailing)
        case .dark:
            return LinearGradient(colors: [Color(red: 0.11, green: 0.11, blue: 0.12), Color(red: 0.18, green: 0.18, blue: 0.20)], startPoint: .topLeading, endPoint: .bottomTrailing)
        case .shadow:
            return LinearGradient(colors: [Color(red: 0.035, green: 0.035, blue: 0.043), Color(red: 0.118, green: 0.161, blue: 0.231), Color(red: 0.973, green: 0.443, blue: 0.443).opacity(0.60)], startPoint: .topLeading, endPoint: .bottomTrailing)
        }
    }

    var palette: ThemePalette {
        switch self {
        case .native, .light, .dark:
            return ThemePalette(
                accent: Color(red: 0.863, green: 0.149, blue: 0.149),
                onAccent: .white,
                accentSoft: Color(red: 0.863, green: 0.149, blue: 0.149).opacity(0.13),
                classStroke: Color.primary,
                text: Color.primary,
                muted: Color.secondary,
                cardFill: Color(.secondarySystemGroupedBackground).opacity(0.92),
                cardBorder: Color.primary.opacity(0.08),
                barTrack: Color.primary.opacity(0.10),
                cornerRadius: 20,
                isHandDrawn: false,
                isNeon: false,
                isHighlighter: false
            )
        case .shadow:
            return ThemePalette(
                accent: Color(red: 0.973, green: 0.443, blue: 0.443),
                onAccent: Color(red: 0.06, green: 0.06, blue: 0.08),
                accentSoft: Color(red: 0.973, green: 0.443, blue: 0.443).opacity(0.18),
                classStroke: Color(white: 0.90),
                text: Color(white: 0.97),
                muted: Color(red: 0.58, green: 0.64, blue: 0.72),
                cardFill: Color(red: 0.118, green: 0.161, blue: 0.231).opacity(0.76),
                cardBorder: Color.white.opacity(0.10),
                barTrack: Color.white.opacity(0.12),
                cornerRadius: 20,
                isHandDrawn: false,
                isNeon: false,
                isHighlighter: false
            )
        case .paper:
            return ThemePalette(
                accent: Color(red: 0.784, green: 0.100, blue: 0.100),
                onAccent: .white,
                accentSoft: Color(red: 0.784, green: 0.100, blue: 0.100).opacity(0.12),
                classStroke: Color(red: 0.118, green: 0.227, blue: 0.541),
                text: Color(red: 0.118, green: 0.161, blue: 0.231),
                muted: Color(red: 0.278, green: 0.333, blue: 0.412),
                cardFill: Color(red: 1.0, green: 0.992, blue: 0.941).opacity(0.95),
                cardBorder: Color(red: 0.118, green: 0.227, blue: 0.541).opacity(0.28),
                barTrack: Color(red: 0.118, green: 0.227, blue: 0.541).opacity(0.14),
                cornerRadius: 12,
                isHandDrawn: true,
                isNeon: false,
                isHighlighter: false
            )
        case .neon:
            return ThemePalette(
                accent: Color(red: 1.0, green: 0.180, blue: 0.576),
                onAccent: .white,
                accentSoft: Color(red: 1.0, green: 0.180, blue: 0.576).opacity(0.22),
                classStroke: Color(red: 0.133, green: 0.827, blue: 0.933),
                text: Color(red: 0.941, green: 0.992, blue: 0.980),
                muted: Color(red: 0.984, green: 0.749, blue: 0.878),
                cardFill: Color(red: 0.059, green: 0.059, blue: 0.133).opacity(0.92),
                cardBorder: Color(red: 1.0, green: 0.180, blue: 0.576).opacity(0.45),
                barTrack: Color(red: 1.0, green: 0.180, blue: 0.576).opacity(0.18),
                cornerRadius: 16,
                isHandDrawn: false,
                isNeon: true,
                isHighlighter: false
            )
        case .neonBlue:
            return ThemePalette(
                accent: Color(red: 0.133, green: 0.827, blue: 0.933),
                onAccent: Color(red: 0.02, green: 0.05, blue: 0.10),
                accentSoft: Color(red: 0.133, green: 0.827, blue: 0.933).opacity(0.20),
                classStroke: Color(red: 0.506, green: 0.549, blue: 0.973),
                text: Color(red: 0.941, green: 0.992, blue: 1.0),
                muted: Color(red: 0.647, green: 0.953, blue: 0.988),
                cardFill: Color(red: 0.039, green: 0.075, blue: 0.165).opacity(0.92),
                cardBorder: Color(red: 0.133, green: 0.827, blue: 0.933).opacity(0.48),
                barTrack: Color(red: 0.133, green: 0.827, blue: 0.933).opacity(0.18),
                cornerRadius: 16,
                isHandDrawn: false,
                isNeon: true,
                isHighlighter: false
            )
        case .highlighterGreen:
            return ThemePalette(
                accent: Color(red: 0.133, green: 0.773, blue: 0.369), // Vert Stabilo vif (#22C55E)
                onAccent: Color(red: 0.020, green: 0.180, blue: 0.086), // Vert encre profond (#052E16)
                accentSoft: Color(red: 0.290, green: 0.871, blue: 0.502).opacity(0.42),
                classStroke: Color(red: 0.078, green: 0.325, blue: 0.176), // #14532D
                text: Color(red: 0.078, green: 0.149, blue: 0.106), // #14261B
                muted: Color(red: 0.220, green: 0.340, blue: 0.265),
                cardFill: Color(red: 1.0, green: 1.0, blue: 0.988), // Papier quasi-blanc opaque
                cardBorder: Color(red: 0.078, green: 0.157, blue: 0.098).opacity(0.14),
                barTrack: Color(red: 0.078, green: 0.157, blue: 0.098).opacity(0.10),
                cornerRadius: 14,
                isHandDrawn: false,
                isNeon: false,
                isHighlighter: true
            )
        }
    }

    /// Police des notes & moyennes (expressive / manuscrite sur notED et Surligneur).
    func numberFont(size: CGFloat, weight: Font.Weight = .bold) -> Font {
        switch self {
        case .paper:
            return .custom("Noteworthy-Bold", size: size * 1.06)
        case .highlighterGreen:
            return .custom("ChalkboardSE-Bold", size: size)
        case .neon, .neonBlue:
            return .system(size: size, weight: weight, design: .monospaced)
        case .native, .light, .dark, .shadow:
            return .system(size: size, weight: weight, design: .rounded)
        }
    }

    /// Police générale de l'interface.
    var uiBaseFont: Font? {
        switch self {
        case .highlighterGreen:
            return .custom("ChalkboardSE-Regular", size: 14)
        case .paper:
            return .custom("Noteworthy-Light", size: 15)
        default:
            return nil
        }
    }

    func uiFont(size: CGFloat, weight: Font.Weight = .regular) -> Font {
        switch self {
        case .highlighterGreen:
            return weight == .bold || weight == .semibold
                ? .custom("ChalkboardSE-Bold", size: size)
                : .custom("ChalkboardSE-Regular", size: size)
        case .paper:
            return weight == .bold || weight == .semibold
                ? .custom("Noteworthy-Bold", size: size)
                : .custom("Noteworthy-Light", size: size)
        default:
            return .system(size: size, weight: weight)
        }
    }
}

struct OptionalThemeFontModifier: ViewModifier {
    let font: Font?

    func body(content: Content) -> some View {
        // Toujours la même structure de vue pour éviter que SwiftUI ne recrée
        // le NavigationStack / la sous-page Thème lors d'un changement de police.
        content.environment(\.font, font)
    }
}

struct ThemePalette {
    let accent: Color
    let onAccent: Color
    let accentSoft: Color
    let classStroke: Color
    let text: Color
    let muted: Color
    let cardFill: Color
    let cardBorder: Color
    let barTrack: Color
    let cornerRadius: CGFloat
    let isHandDrawn: Bool
    let isNeon: Bool
    let isHighlighter: Bool
}

/// Geste rapide de prof validé (variante C2) : ellipse fluide en un seul coup,
/// qui rate légèrement le point de départ en haut à droite sans se refermer.
struct HandDrawnLoop: Shape {
    func path(in rect: CGRect) -> Path {
        let w = rect.width
        let h = rect.height
        var path = Path()
        path.move(to: CGPoint(x: w * 0.78, y: h * 0.25))
        path.addCurve(
            to: CGPoint(x: w * 0.05, y: h * 0.54),
            control1: CGPoint(x: w * 0.46, y: -h * 0.06),
            control2: CGPoint(x: w * 0.05, y: h * 0.14)
        )
        path.addCurve(
            to: CGPoint(x: w * 0.79, y: h * 0.79),
            control1: CGPoint(x: w * 0.05, y: h * 0.90),
            control2: CGPoint(x: w * 0.44, y: h * 1.02)
        )
        path.addCurve(
            to: CGPoint(x: w * 0.81, y: h * 0.11),
            control1: CGPoint(x: w * 0.96, y: h * 0.68),
            control2: CGPoint(x: w * 0.98, y: h * 0.30)
        )
        return path
    }
}

/// Coup de surligneur biseauté à main levée (Stabilo jaune/vert).
struct HighlighterStroke: Shape {
    func path(in rect: CGRect) -> Path {
        let w = rect.width
        let h = rect.height
        var path = Path()
        path.move(to: CGPoint(x: w * 0.035, y: h * 0.08))
        path.addQuadCurve(
            to: CGPoint(x: w * 0.99, y: h * 0.03),
            control: CGPoint(x: w * 0.52, y: 0)
        )
        path.addLine(to: CGPoint(x: w * 0.96, y: h * 0.94))
        path.addQuadCurve(
            to: CGPoint(x: w * 0.005, y: h * 0.97),
            control: CGPoint(x: w * 0.48, y: h)
        )
        path.closeSubpath()
        return path
    }
}

extension Color {
    /// Assombrit une couleur tout en gardant sa teinte pour le soulignement feutre (variante C).
    func highlighterDarkened(factor: CGFloat = 0.56) -> Color {
        let ui = UIColor(self)
        var h: CGFloat = 0, s: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        if ui.getHue(&h, saturation: &s, brightness: &b, alpha: &a) {
            return Color(UIColor(hue: h, saturation: min(1.0, s * 1.12), brightness: max(0.18, b * factor), alpha: a))
        }
        return self
    }

    /// Couleur de texte à fort contraste sur un coup de surligneur actif.
    var highlighterActiveForeground: Color {
        let ui = UIColor(self)
        var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        if ui.getRed(&r, green: &g, blue: &b, alpha: &a) {
            let luminance = 0.2126 * r + 0.7152 * g + 0.0722 * b
            if luminance > 0.50 {
                return highlighterDarkened(factor: 0.30)
            }
        }
        return .white
    }

    /// Couleur de texte lisible sur un voile pastel inactif sur papier clair.
    var highlighterPastelForeground: Color {
        highlighterDarkened(factor: 0.62)
    }

    static let highlighterEvalYellow = Color(red: 0.996, green: 0.941, blue: 0.541) // #FEF08A
    static let highlighterEvalInk = Color(red: 0.600, green: 0.106, blue: 0.106) // #991B1B
}

/// Fond coup de surligneur biseauté — Variante C :
/// - inactif : voile pastel lisible (garde le repère couleur)
/// - actif : surlignage saturé + trait épais teinté (version foncée de la même couleur) en dessous
struct HighlighterPillBackground: View {
    let color: Color
    var isActive: Bool = false
    var isDark: Bool = false
    var rotation: Double = -1.0
    var underlineThickness: CGFloat = 2.8
    var paperBacking: Color? = nil

    var body: some View {
        let fillOpacity: Double = isActive ? (isDark ? 0.92 : 0.88) : (isDark ? 0.28 : 0.22)

        ZStack(alignment: .bottom) {
            if let backing = paperBacking {
                HighlighterStroke()
                    .fill(backing)
                    .padding(.horizontal, -2.5)
                    .padding(.vertical, -2)
            }

            HighlighterStroke()
                .fill(color.opacity(fillOpacity))

            if isActive {
                Capsule()
                    .fill(color.highlighterDarkened(factor: 0.54))
                    .frame(height: underlineThickness)
                    .padding(.horizontal, 1.5)
                    .offset(y: 0.8)
            }
        }
        .rotationEffect(.degrees(rotation))
    }
}

/// Surface de bouton liquide glass / capsule, remplacée par un coup de Stabilo (variante C) sur les thèmes Surligneur.
struct NotEdPillSurfaceModifier: ViewModifier {
    let theme: NotEdThemeID
    let color: Color
    var isActive: Bool = false
    var isDark: Bool = false
    var strokeColor: Color? = nil
    var strokeWidth: CGFloat = 1.0
    var paperBacking: Color? = nil

    func body(content: Content) -> some View {
        if theme.palette.isHighlighter {
            content
                .background {
                    HighlighterPillBackground(
                        color: color,
                        isActive: isActive,
                        isDark: isDark,
                        paperBacking: paperBacking
                    )
                }
        } else {
            content
                .background(Capsule().fill(color))
                .overlay(
                    Capsule().stroke(strokeColor ?? .clear, lineWidth: strokeColor == nil ? 0 : strokeWidth)
                )
        }
    }
}

struct ThemeBackgroundView: View {
    let theme: NotEdThemeID

    var body: some View {
        ZStack {
            switch theme {
            case .native, .light, .dark:
                Color(.systemGroupedBackground)
                    .ignoresSafeArea()
            case .shadow:
                LinearGradient(
                    colors: [Color(red: 0.035, green: 0.035, blue: 0.043), Color(red: 0.067, green: 0.094, blue: 0.153)],
                    startPoint: .top,
                    endPoint: .bottom
                )
                .ignoresSafeArea()
            case .paper:
                Canvas { context, size in
                    context.fill(Path(CGRect(origin: .zero, size: size)), with: .color(Color(red: 1.0, green: 0.996, blue: 0.969)))
                    let step: CGFloat = 22
                    var grid = Path()
                    var y: CGFloat = 0
                    while y < size.height {
                        grid.move(to: CGPoint(x: 0, y: y))
                        grid.addLine(to: CGPoint(x: size.width, y: y))
                        y += step
                    }
                    var x: CGFloat = 0
                    while x < size.width {
                        grid.move(to: CGPoint(x: x, y: 0))
                        grid.addLine(to: CGPoint(x: x, y: size.height))
                        x += step
                    }
                    context.stroke(grid, with: .color(Color.blue.opacity(0.14)), lineWidth: 0.8)

                    var margin = Path()
                    margin.move(to: CGPoint(x: 34, y: 0))
                    margin.addLine(to: CGPoint(x: 34, y: size.height))
                    context.stroke(margin, with: .color(Color.red.opacity(0.35)), lineWidth: 1.4)
                }
                .ignoresSafeArea()
            case .neon:
                ZStack {
                    Color(red: 0.03, green: 0.015, blue: 0.06)
                    RadialGradient(
                        colors: [Color(red: 1.0, green: 0.18, blue: 0.58).opacity(0.28), .clear],
                        center: .topLeading,
                        startRadius: 10,
                        endRadius: 360
                    )
                    RadialGradient(
                        colors: [Color(red: 0.75, green: 0.15, blue: 0.90).opacity(0.18), .clear],
                        center: .bottomTrailing,
                        startRadius: 10,
                        endRadius: 360
                    )
                }
                .ignoresSafeArea()
            case .neonBlue:
                ZStack {
                    Color(red: 0.015, green: 0.035, blue: 0.095)
                    RadialGradient(
                        colors: [Color(red: 0.133, green: 0.827, blue: 0.933).opacity(0.28), .clear],
                        center: .topLeading,
                        startRadius: 10,
                        endRadius: 360
                    )
                    RadialGradient(
                        colors: [Color(red: 0.23, green: 0.51, blue: 0.96).opacity(0.24), .clear],
                        center: .bottomTrailing,
                        startRadius: 10,
                        endRadius: 360
                    )
                }
                .ignoresSafeArea()
            case .highlighterGreen:
                Canvas { context, size in
                    context.fill(Path(CGRect(origin: .zero, size: size)), with: .color(Color(red: 0.996, green: 0.996, blue: 0.980))) // #FEFEFA
                    let step: CGFloat = 22
                    var lines = Path()
                    var y: CGFloat = step
                    while y < size.height {
                        lines.move(to: CGPoint(x: 0, y: y))
                        lines.addLine(to: CGPoint(x: size.width, y: y))
                        y += step
                    }
                    context.stroke(lines, with: .color(Color(red: 0.086, green: 0.396, blue: 0.204).opacity(0.08)), lineWidth: 1.0)
                }
                .ignoresSafeArea()
            }
        }
    }
}

/// Ombre appliquée UNIQUEMENT sur la forme de fond (jamais sur le texte intérieur !).
struct NotEdCardModifier: ViewModifier {
    let theme: NotEdThemeID

    func body(content: Content) -> some View {
        let p = theme.palette
        content
            .background(
                RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                    .fill(p.cardFill)
                    .shadow(
                        color: p.isNeon ? p.accent.opacity(0.22) : Color.black.opacity(0.05),
                        radius: p.isNeon ? 10 : 8,
                        x: 0,
                        y: 3
                    )
            )
            .overlay(
                RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                    .stroke(p.cardBorder, lineWidth: 1)
            )
    }
}

/// Titre de section sobre (identique au thème notED).
struct NotEdSectionTitle: View {
    let title: String
    let theme: NotEdThemeID

    var body: some View {
        let p = theme.palette
        Text(title)
            .font(theme.uiFont(size: 13, weight: .semibold))
            .foregroundStyle(p.muted)
            .padding(.horizontal, 4)
    }
}

/// Logo notED adaptable selon le thème actif (utilisé sur Connexion et dans l'en-tête global).
struct NotEdLogoView: View {
    let theme: NotEdThemeID
    let size: CGFloat

    var body: some View {
        let p = theme.palette
        HStack(spacing: p.isHighlighter ? 2 : 0) {
            Text("not")
                .font(theme.uiFont(size: size, weight: .light))
                .foregroundStyle(p.text.opacity(0.80))

            Text("ED")
                .font(theme.numberFont(size: size, weight: .bold))
                .foregroundStyle(p.isHighlighter ? p.text : p.accent)
                .padding(.horizontal, p.isHighlighter ? size * 0.14 : (p.isHandDrawn ? size * 0.10 : 0))
                .padding(.vertical, p.isHighlighter ? size * 0.02 : (p.isHandDrawn ? size * 0.04 : 0))
                .background {
                    if p.isHighlighter {
                        HighlighterStroke()
                            .fill(p.accentSoft)
                            .rotationEffect(.degrees(-1.8))
                    }
                }
                .overlay {
                    if theme == .paper {
                        HandDrawnLoop()
                            .stroke(
                                p.accent,
                                style: StrokeStyle(lineWidth: max(1.5, size * 0.055), lineCap: .round, lineJoin: .round)
                            )
                            .padding(.horizontal, -size * 0.10)
                            .padding(.vertical, -size * 0.12)
                            .rotationEffect(.degrees(-2.0))
                    }
                }
                .shadow(
                    color: p.isNeon ? p.accent.opacity(0.65) : .clear,
                    radius: p.isNeon ? size * 0.25 : 0
                )
        }
    }
}

/// Hachures diagonales discrètes pour distinguer visuellement les notes non comptées.
struct DiagonalHatchPattern: View {
    let color: Color
    var spacing: CGFloat = 12
    var lineWidth: CGFloat = 1.2

    var body: some View {
        Canvas { context, size in
            var path = Path()
            let total = size.width + size.height
            var x: CGFloat = -size.height
            while x <= total {
                path.move(to: CGPoint(x: x, y: size.height))
                path.addLine(to: CGPoint(x: x + size.height, y: 0))
                x += spacing
            }
            context.stroke(path, with: .color(color), lineWidth: lineWidth)
        }
        .allowsHitTesting(false)
    }
}

/// Carte d'évaluation : style normal ou grisé + hachuré + bordure pointillée si non comptée.
struct NotEdGradeCardModifier: ViewModifier {
    let theme: NotEdThemeID
    let isNonCounted: Bool

    func body(content: Content) -> some View {
        let p = theme.palette
        if isNonCounted {
            content
                .opacity(0.68)
                .background {
                    ZStack {
                        RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                            .fill(p.cardFill)
                        RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                            .fill(p.muted.opacity(0.08))
                        DiagonalHatchPattern(color: p.muted.opacity(0.11))
                    }
                    .clipShape(RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous))
                }
                .overlay(
                    RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                        .stroke(
                            p.muted.opacity(0.50),
                            style: StrokeStyle(lineWidth: 1.2, dash: [5, 4])
                        )
                )
        } else {
            content.modifier(NotEdCardModifier(theme: theme))
        }
    }
}

/// Petit badge discret « Non comptée » pour les notes numériques exclues de la moyenne.
struct NonCountedBadge: View {
    let theme: NotEdThemeID

    var body: some View {
        let p = theme.palette
        Text("Non comptée")
            .font(theme.uiFont(size: 10, weight: .semibold))
            .foregroundStyle(p.muted)
            .padding(.horizontal, 6)
            .padding(.vertical, 2)
            .background {
                if p.isHighlighter {
                    HighlighterStroke()
                        .fill(p.barTrack.opacity(1.2))
                        .rotationEffect(.degrees(-0.8))
                } else {
                    Capsule().fill(p.barTrack)
                }
            }
    }
}

extension View {
    func notEdCard(theme: NotEdThemeID) -> some View {
        modifier(NotEdCardModifier(theme: theme))
    }

    func notEdGradeCard(theme: NotEdThemeID, isNonCounted: Bool) -> some View {
        modifier(NotEdGradeCardModifier(theme: theme, isNonCounted: isNonCounted))
    }
}

enum NumberFormatters {
    private static let frLocale = Locale(identifier: "fr_FR")

    private static func makeFormatter(minDecimals: Int, maxDecimals: Int) -> NumberFormatter {
        let f = NumberFormatter()
        f.locale = frLocale
        f.numberStyle = .decimal
        f.usesGroupingSeparator = false
        f.roundingMode = .halfUp
        f.minimumFractionDigits = minDecimals
        f.maximumFractionDigits = maxDecimals
        return f
    }

    private static let intFormatter = makeFormatter(minDecimals: 0, maxDecimals: 0)
    private static let tenthFormatter = makeFormatter(minDecimals: 0, maxDecimals: 1)
    private static let hundredthTrimFormatter = makeFormatter(minDecimals: 0, maxDecimals: 2)
    private static let hundredthFixedFormatter = makeFormatter(minDecimals: 2, maxDecimals: 2)

    /// Formate un nombre en français avec arrondi standard (`halfUp`, jamais d'arrondi au pair).
    static func french(_ value: Double, maxDecimals: Int = 1) -> String {
        let formatter: NumberFormatter
        switch maxDecimals {
        case 0: formatter = intFormatter
        case 1: formatter = tenthFormatter
        default: formatter = hundredthTrimFormatter
        }
        return formatter.string(from: NSNumber(value: value)) ?? "\(value)"
    }

    /// Formate une moyenne à exactement 2 décimales (ex. `15,00`, `14,67`).
    static func french2(_ value: Double) -> String {
        hundredthFixedFormatter.string(from: NSNumber(value: value)) ?? String(format: "%.2f", value).replacingOccurrences(of: ".", with: ",")
    }

    static func signedGap(_ value: Double) -> String {
        let prefix = value >= 0 ? "+" : ""
        return "\(prefix)\(french2(value))"
    }

    /// Coefficient exact (jusqu'à 2 décimales sans zéros inutiles : `1`, `0,5`, `0,25`, `0,75`).
    static func coef(_ value: Double) -> String {
        hundredthTrimFormatter.string(from: NSNumber(value: value)) ?? "\(value)"
    }

    static func shortDate(_ isoDate: String) -> String {
        let parts = isoDate.split(separator: "-")
        guard parts.count == 3,
              let month = Int(parts[1]),
              let day = Int(parts[2]),
              month >= 1, month <= 12 else {
            return isoDate
        }
        let months = ["janv.", "févr.", "mars", "avr.", "mai", "juin", "juil.", "août", "sept.", "oct.", "nov.", "déc."]
        return "\(day) \(months[month - 1])"
    }
}

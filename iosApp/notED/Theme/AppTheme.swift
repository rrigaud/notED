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
        case .dark, .shadow, .chalkboard:
            return Color(red: 0.220, green: 0.741, blue: 0.973) // Bleu ciel lumineux sur fond sombre / tableau noir
        case .retro:
            return Color(red: 0.086, green: 0.227, blue: 0.106) // Vert encre Game Boy sur Rétro
        case .cardboard:
            return Color(red: 0.118, green: 0.227, blue: 0.541) // Bleu encre profond sur Carton kraft
        default:
            return Color(red: 0.145, green: 0.388, blue: 0.922) // Bleu stylo élève (Évaluation, Clair, Natif, Surligneurs)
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
    case native
    case dark
    case light
    case shadow
    case lightCustom
    case neon
    case neonBlue
    case highlighterYellow
    case highlighterGreen
    case highlighterPink
    case chalkboard
    case cardboard
    case retro

    var id: String { rawValue }

    var displayName: String {
        switch self {
        case .paper: return "Évaluation"
        case .native: return "Natif (Auto)"
        case .dark: return "Natif (Sombre)"
        case .light: return "Natif (Clair)"
        case .neon: return "Néon Rose"
        case .neonBlue: return "Néon Bleu"
        case .highlighterYellow: return "Surligneur Jaune"
        case .highlighterGreen: return "Surligneur Vert"
        case .highlighterPink: return "Surligneur Rose"
        case .chalkboard: return "Tableau noir"
        case .cardboard: return "Carton kraft"
        case .retro: return "Rétro"
        case .shadow: return "Shadow"
        case .lightCustom: return "Light"
        }
    }

    var isPro: Bool {
        switch self {
        case .paper, .native, .light, .dark, .shadow, .lightCustom: return false
        case .neon, .neonBlue, .highlighterYellow, .highlighterGreen, .highlighterPink, .chalkboard, .cardboard, .retro: return true
        }
    }

    var preferredColorScheme: ColorScheme? {
        switch self {
        case .native: return nil
        case .light, .lightCustom, .paper, .highlighterYellow, .highlighterGreen, .highlighterPink, .cardboard, .retro: return .light
        case .dark, .shadow, .neon, .neonBlue, .chalkboard: return .dark
        }
    }

    var palette: ThemePalette {
        switch self {
        case .native, .light, .dark:
            // Vrai thème système Apple (Auto / Clair forcé / Sombre forcé)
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
                isCardboard: false,
                isNeon: false,
                isRetro: false,
                isHighlighter: false
            )
        case .lightCustom:
            // Déclinaison claire et lumineuse autour du corail de Shadow
            return ThemePalette(
                accent: Color(red: 0.955, green: 0.405, blue: 0.405),
                onAccent: .white,
                accentSoft: Color(red: 0.973, green: 0.443, blue: 0.443).opacity(0.16),
                classStroke: Color(red: 0.200, green: 0.255, blue: 0.333),
                text: Color(red: 0.122, green: 0.161, blue: 0.216),
                muted: Color(red: 0.420, green: 0.475, blue: 0.555),
                cardFill: Color.white.opacity(0.94),
                cardBorder: Color(red: 0.973, green: 0.443, blue: 0.443).opacity(0.18),
                barTrack: Color(red: 0.955, green: 0.405, blue: 0.405).opacity(0.12),
                cornerRadius: 20,
                isHandDrawn: false,
                isCardboard: false,
                isNeon: false,
                isRetro: false,
                isHighlighter: false
            )
        case .shadow:
            // Ancien thème Sombre personnalisé conservé sous le nom « Shadow »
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
                isCardboard: false,
                isNeon: false,
                isRetro: false,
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
                isCardboard: false,
                isNeon: false,
                isRetro: false,
                isHighlighter: false
            )
        case .cardboard:
            return ThemePalette(
                accent: Color(red: 0.706, green: 0.137, blue: 0.094),
                onAccent: .white,
                accentSoft: Color(red: 0.706, green: 0.137, blue: 0.094).opacity(0.14),
                classStroke: Color(red: 0.184, green: 0.122, blue: 0.071),
                text: Color(red: 0.184, green: 0.122, blue: 0.071),
                muted: Color(red: 0.420, green: 0.298, blue: 0.188),
                cardFill: Color(red: 0.965, green: 0.925, blue: 0.851),
                cardBorder: Color(red: 0.361, green: 0.239, blue: 0.133).opacity(0.32),
                barTrack: Color(red: 0.361, green: 0.239, blue: 0.133).opacity(0.18),
                cornerRadius: 14,
                isHandDrawn: false,
                isCardboard: true,
                isNeon: false,
                isRetro: false,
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
                isCardboard: false,
                isNeon: true,
                isRetro: false,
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
                isCardboard: false,
                isNeon: true,
                isRetro: false,
                isHighlighter: false
            )
        case .chalkboard:
            return ThemePalette(
                accent: Color(red: 0.992, green: 0.878, blue: 0.278),
                onAccent: Color(red: 0.09, green: 0.20, blue: 0.15),
                accentSoft: Color(red: 0.992, green: 0.878, blue: 0.278).opacity(0.20),
                classStroke: Color(red: 0.96, green: 0.96, blue: 0.93),
                text: Color(red: 0.97, green: 0.97, blue: 0.93),
                muted: Color(red: 0.78, green: 0.85, blue: 0.80),
                cardFill: Color(red: 0.098, green: 0.212, blue: 0.157).opacity(0.90),
                cardBorder: Color.white.opacity(0.28),
                barTrack: Color.white.opacity(0.16),
                cornerRadius: 12,
                isHandDrawn: true,
                isCardboard: false,
                isNeon: false,
                isRetro: false,
                isHighlighter: false
            )
        case .retro:
            return ThemePalette(
                accent: Color(red: 0.059, green: 0.220, blue: 0.059),
                onAccent: Color(red: 0.847, green: 0.910, blue: 0.706),
                accentSoft: Color(red: 0.188, green: 0.384, blue: 0.188).opacity(0.20),
                classStroke: Color(red: 0.188, green: 0.384, blue: 0.188),
                text: Color(red: 0.059, green: 0.220, blue: 0.059),
                muted: Color(red: 0.220, green: 0.365, blue: 0.200),
                cardFill: Color(red: 0.863, green: 0.922, blue: 0.733), // Opaque pour zéro ombre derrière le texte !
                cardBorder: Color(red: 0.059, green: 0.220, blue: 0.059),
                barTrack: Color(red: 0.188, green: 0.384, blue: 0.188).opacity(0.22),
                cornerRadius: 6,
                isHandDrawn: false,
                isCardboard: false,
                isNeon: false,
                isRetro: true,
                isHighlighter: false
            )
        case .highlighterYellow:
            return ThemePalette(
                accent: Color(red: 0.992, green: 0.878, blue: 0.120), // Jaune fluo Stabilo
                onAccent: Color(red: 0.07, green: 0.07, blue: 0.09),
                accentSoft: Color(red: 0.996, green: 0.941, blue: 0.350).opacity(0.68),
                classStroke: Color(red: 0.07, green: 0.07, blue: 0.09),
                text: Color(red: 0.07, green: 0.07, blue: 0.09),
                muted: Color(red: 0.30, green: 0.30, blue: 0.34),
                cardFill: Color.white,
                cardBorder: Color(red: 0.07, green: 0.07, blue: 0.09).opacity(0.20),
                barTrack: Color(red: 0.07, green: 0.07, blue: 0.09).opacity(0.10),
                cornerRadius: 16,
                isHandDrawn: false,
                isCardboard: false,
                isNeon: false,
                isRetro: false,
                isHighlighter: true
            )
        case .highlighterGreen:
            return ThemePalette(
                accent: Color(red: 0.220, green: 0.900, blue: 0.380), // Vert fluo Stabilo
                onAccent: Color(red: 0.03, green: 0.18, blue: 0.08),
                accentSoft: Color(red: 0.450, green: 0.960, blue: 0.560).opacity(0.55),
                classStroke: Color(red: 0.06, green: 0.14, blue: 0.08),
                text: Color(red: 0.06, green: 0.14, blue: 0.08),
                muted: Color(red: 0.24, green: 0.36, blue: 0.28),
                cardFill: Color.white,
                cardBorder: Color(red: 0.06, green: 0.14, blue: 0.08).opacity(0.18),
                barTrack: Color(red: 0.06, green: 0.14, blue: 0.08).opacity(0.10),
                cornerRadius: 16,
                isHandDrawn: false,
                isCardboard: false,
                isNeon: false,
                isRetro: false,
                isHighlighter: true
            )
        case .highlighterPink:
            return ThemePalette(
                accent: Color(red: 0.965, green: 0.320, blue: 0.640), // Rose fluo Stabilo
                onAccent: Color(red: 0.22, green: 0.03, blue: 0.12),
                accentSoft: Color(red: 0.996, green: 0.620, blue: 0.810).opacity(0.58),
                classStroke: Color(red: 0.14, green: 0.06, blue: 0.10),
                text: Color(red: 0.14, green: 0.06, blue: 0.10),
                muted: Color(red: 0.38, green: 0.24, blue: 0.31),
                cardFill: Color.white,
                cardBorder: Color(red: 0.14, green: 0.06, blue: 0.10).opacity(0.18),
                barTrack: Color(red: 0.14, green: 0.06, blue: 0.10).opacity(0.10),
                cornerRadius: 16,
                isHandDrawn: false,
                isCardboard: false,
                isNeon: false,
                isRetro: false,
                isHighlighter: true
            )
        }
    }

    var swatchGradient: LinearGradient {
        switch self {
        case .native:
            return LinearGradient(colors: [Color(red: 0.937, green: 0.965, blue: 1.0), Color(red: 0.118, green: 0.161, blue: 0.231)], startPoint: .topLeading, endPoint: .bottomTrailing)
        case .light:
            return LinearGradient(colors: [Color.white, Color(red: 0.945, green: 0.945, blue: 0.960)], startPoint: .topLeading, endPoint: .bottomTrailing)
        case .dark:
            return LinearGradient(colors: [Color(red: 0.11, green: 0.11, blue: 0.12), Color(red: 0.18, green: 0.18, blue: 0.20)], startPoint: .topLeading, endPoint: .bottomTrailing)
        case .shadow:
            return LinearGradient(colors: [Color(red: 0.035, green: 0.035, blue: 0.043), Color(red: 0.118, green: 0.161, blue: 0.231), Color(red: 0.973, green: 0.443, blue: 0.443).opacity(0.60)], startPoint: .topLeading, endPoint: .bottomTrailing)
        case .lightCustom:
            return LinearGradient(colors: [Color.white, Color(red: 0.996, green: 0.910, blue: 0.905), Color(red: 0.973, green: 0.443, blue: 0.443)], startPoint: .topLeading, endPoint: .bottomTrailing)
        case .paper:
            return LinearGradient(colors: [Color(red: 1.0, green: 0.996, blue: 0.969), Color(red: 0.576, green: 0.773, blue: 0.992), Color(red: 0.863, green: 0.149, blue: 0.149)], startPoint: .topLeading, endPoint: .bottomTrailing)
        case .cardboard:
            return LinearGradient(colors: [Color(red: 0.843, green: 0.737, blue: 0.592), Color(red: 0.522, green: 0.302, blue: 0.055)], startPoint: .topLeading, endPoint: .bottomTrailing)
        case .neon:
            return LinearGradient(colors: [Color(red: 0.04, green: 0.02, blue: 0.08), Color(red: 1.0, green: 0.18, blue: 0.58)], startPoint: .topLeading, endPoint: .bottomTrailing)
        case .neonBlue:
            return LinearGradient(colors: [Color(red: 0.02, green: 0.04, blue: 0.12), Color(red: 0.13, green: 0.83, blue: 0.93)], startPoint: .topLeading, endPoint: .bottomTrailing)
        case .chalkboard:
            return LinearGradient(colors: [Color(red: 0.102, green: 0.227, blue: 0.169), Color(red: 0.06, green: 0.14, blue: 0.10), Color(red: 0.992, green: 0.878, blue: 0.278).opacity(0.65)], startPoint: .topLeading, endPoint: .bottomTrailing)
        case .retro:
            return LinearGradient(colors: [Color(red: 0.75, green: 0.84, blue: 0.52), Color(red: 0.19, green: 0.38, blue: 0.19)], startPoint: .topLeading, endPoint: .bottomTrailing)
        case .highlighterYellow:
            return LinearGradient(colors: [Color.white, Color(red: 0.996, green: 0.941, blue: 0.541), Color(red: 0.980, green: 0.800, blue: 0.082)], startPoint: .topLeading, endPoint: .bottomTrailing)
        case .highlighterGreen:
            return LinearGradient(colors: [Color.white, Color(red: 0.525, green: 0.937, blue: 0.675), Color(red: 0.133, green: 0.773, blue: 0.369)], startPoint: .topLeading, endPoint: .bottomTrailing)
        case .highlighterPink:
            return LinearGradient(colors: [Color.white, Color(red: 0.996, green: 0.680, blue: 0.840), Color(red: 0.965, green: 0.320, blue: 0.640)], startPoint: .topLeading, endPoint: .bottomTrailing)
        }
    }

    /// Police des notes & moyennes (plus expressive / manuscrite sur Évaluation, Tableau noir, Surligneurs).
    func numberFont(size: CGFloat, weight: Font.Weight = .bold) -> Font {
        switch self {
        case .paper:
            return .custom("Noteworthy-Bold", size: size * 1.06)
        case .chalkboard:
            return .custom("Chalkduster", size: size * 0.94)
        case .highlighterYellow, .highlighterGreen, .highlighterPink:
            return .custom("Noteworthy-Bold", size: size * 1.06)
        case .cardboard:
            return .custom("Rockwell-Bold", size: size)
        case .neon, .neonBlue, .retro:
            return .system(size: size, weight: weight, design: .monospaced)
        case .native, .light, .dark, .shadow, .lightCustom:
            return .system(size: size, weight: weight, design: .rounded)
        }
    }

    /// Police générale de l'interface (manuscrite lisible sur Évaluation, Tableau noir, Surligneurs).
    var uiBaseFont: Font? {
        switch self {
        case .paper, .highlighterYellow, .highlighterGreen, .highlighterPink:
            return .custom("Noteworthy-Light", size: 15)
        case .chalkboard:
            return .custom("ChalkboardSE-Regular", size: 14)
        case .retro:
            return .system(size: 14, weight: .regular, design: .monospaced)
        default:
            return nil
        }
    }

    func uiFont(size: CGFloat, weight: Font.Weight = .regular) -> Font {
        switch self {
        case .paper, .highlighterYellow, .highlighterGreen, .highlighterPink:
            return weight == .bold || weight == .semibold
                ? .custom("Noteworthy-Bold", size: size)
                : .custom("Noteworthy-Light", size: size)
        case .chalkboard:
            return weight == .bold || weight == .semibold
                ? .custom("ChalkboardSE-Bold", size: size)
                : .custom("ChalkboardSE-Regular", size: size)
        case .retro:
            return .system(size: size, weight: weight, design: .monospaced)
        default:
            return .system(size: size, weight: weight)
        }
    }
}

struct OptionalThemeFontModifier: ViewModifier {
    let font: Font?

    func body(content: Content) -> some View {
        if let font {
            content.environment(\.font, font)
        } else {
            content
        }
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
    let isCardboard: Bool
    let isNeon: Bool
    let isRetro: Bool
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
        path.move(to: CGPoint(x: 2, y: h * 0.22))
        path.addQuadCurve(
            to: CGPoint(x: w - 1, y: h * 0.14),
            control: CGPoint(x: w * 0.5, y: h * 0.05)
        )
        path.addLine(to: CGPoint(x: w - 5, y: h * 0.88))
        path.addQuadCurve(
            to: CGPoint(x: 0, y: h * 0.94),
            control: CGPoint(x: w * 0.48, y: h * 1.00)
        )
        path.closeSubpath()
        return path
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
            case .lightCustom:
                LinearGradient(
                    colors: [
                        Color(red: 1.0, green: 0.985, blue: 0.980),
                        Color(red: 0.992, green: 0.955, blue: 0.950),
                        Color(red: 0.955, green: 0.972, blue: 0.998),
                    ],
                    startPoint: .topLeading,
                    endPoint: .bottomTrailing
                )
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
            case .cardboard:
                LinearGradient(
                    colors: [Color(red: 0.843, green: 0.737, blue: 0.592), Color(red: 0.784, green: 0.659, blue: 0.498)],
                    startPoint: .top,
                    endPoint: .bottom
                )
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
            case .chalkboard:
                LinearGradient(
                    colors: [Color(red: 0.118, green: 0.255, blue: 0.188), Color(red: 0.075, green: 0.165, blue: 0.122)],
                    startPoint: .topLeading,
                    endPoint: .bottomTrailing
                )
                .overlay(
                    RadialGradient(
                        colors: [Color.white.opacity(0.06), .clear],
                        center: .center,
                        startRadius: 10,
                        endRadius: 340
                    )
                )
                .ignoresSafeArea()
            case .retro:
                Canvas { context, size in
                    context.fill(Path(CGRect(origin: .zero, size: size)), with: .color(Color(red: 0.757, green: 0.835, blue: 0.569)))
                    var scan = Path()
                    var y: CGFloat = 0
                    while y < size.height {
                        scan.move(to: CGPoint(x: 0, y: y))
                        scan.addLine(to: CGPoint(x: size.width, y: y))
                        y += 4
                    }
                    context.stroke(scan, with: .color(Color(red: 0.059, green: 0.220, blue: 0.059).opacity(0.05)), lineWidth: 1)
                }
                .ignoresSafeArea()
            case .highlighterYellow:
                ZStack {
                    Color(red: 1.0, green: 0.996, blue: 0.965)
                    LinearGradient(
                        colors: [Color(red: 0.996, green: 0.941, blue: 0.541).opacity(0.42), .clear],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    )
                }
                .ignoresSafeArea()
            case .highlighterGreen:
                ZStack {
                    Color(red: 0.972, green: 1.0, blue: 0.980)
                    LinearGradient(
                        colors: [Color(red: 0.525, green: 0.937, blue: 0.675).opacity(0.40), .clear],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    )
                }
                .ignoresSafeArea()
            case .highlighterPink:
                ZStack {
                    Color(red: 1.0, green: 0.975, blue: 0.990)
                    LinearGradient(
                        colors: [Color(red: 0.996, green: 0.620, blue: 0.810).opacity(0.38), .clear],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    )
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
                        color: p.isNeon
                            ? p.accent.opacity(0.22)
                            : (p.isRetro ? p.cardBorder.opacity(0.85) : Color.black.opacity(p.isCardboard ? 0.16 : 0.05)),
                        radius: p.isNeon ? 10 : (p.isCardboard || p.isRetro ? 0 : 8),
                        x: p.isRetro ? 3 : 0,
                        y: p.isCardboard || p.isRetro ? 3 : 3
                    )
            )
            .overlay(
                RoundedRectangle(cornerRadius: p.cornerRadius, style: .continuous)
                    .stroke(p.cardBorder, lineWidth: p.isRetro ? 2 : 1)
            )
    }
}

/// Met en valeur un titre de section avec un coup de surligneur biseauté sur les thèmes Surligneur.
struct NotEdSectionTitle: View {
    let title: String
    let theme: NotEdThemeID

    var body: some View {
        let p = theme.palette
        Text(title)
            .font(theme.uiFont(size: 13, weight: .semibold))
            .foregroundStyle(p.isHighlighter ? p.text : p.muted)
            .padding(.horizontal, p.isHighlighter ? 7 : 4)
            .padding(.vertical, p.isHighlighter ? 2 : 0)
            .background {
                if p.isHighlighter {
                    HighlighterStroke()
                        .fill(p.accentSoft)
                        .rotationEffect(.degrees(-0.8))
                }
            }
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
private struct DiagonalHatchPattern: View {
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
            .font(.system(size: 10, weight: .semibold))
            .foregroundStyle(p.muted)
            .padding(.horizontal, 6)
            .padding(.vertical, 2)
            .background(Capsule().fill(p.barTrack))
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

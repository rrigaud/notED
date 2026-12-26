import SwiftUI
import NotEdShared

enum ProgressBarColorMode: String, CaseIterable, Identifiable {
    case theme = "Thème sélectionné"
    case subject = "Couleur matière"

    var id: String { rawValue }
}

enum SubjectPillDisplayMode: String, CaseIterable, Identifiable {
    case icon = "Icône"
    case text = "Texte"
    case iconAndText = "Icône + Texte"

    var id: String { rawValue }

    var shortLabel: String {
        switch self {
        case .icon: return "Icône"
        case .text: return "Texte"
        case .iconAndText: return "Les 2"
        }
    }
}

enum SubjectIconChoice: Equatable, Hashable {
    /// Clé logique multiplateforme (SF Symbols sur iOS, Material Symbols sur Android).
    case symbol(String)
    case emoji(String)

    var storageValue: String {
        switch self {
        case .symbol(let key): return "sym:\(key)"
        case .emoji(let value): return "emo:\(value)"
        }
    }

    static func fromStorage(_ raw: String) -> SubjectIconChoice? {
        if raw.hasPrefix("sym:") {
            let key = String(raw.dropFirst(4))
            return SubjectIconCatalog.sfSymbolName(for: key) != nil ? .symbol(key) : nil
        }
        if raw.hasPrefix("emo:") {
            let emoji = String(raw.dropFirst(4))
            return emoji.isEmpty ? nil : .emoji(emoji)
        }
        return nil
    }
}

struct SubjectSymbolEntry: Identifiable, Hashable {
    let key: String
    let sfName: String
    let label: String
    var id: String { key }
}

struct SubjectPaletteColor: Identifiable, Hashable {
    let id: String
    let name: String
    let red: Double
    let green: Double
    let blue: Double

    var color: Color {
        Color(red: red, green: green, blue: blue)
    }

    func softFill(isDark: Bool) -> Color {
        color.opacity(isDark ? 0.30 : 0.14)
    }

    func softStroke(isDark: Bool) -> Color {
        color.opacity(isDark ? 0.62 : 0.38)
    }

    func softForeground(isDark: Bool) -> Color {
        isDark ? .white : color
    }
}

enum SubjectIconCatalog {
    /// Set natif concis (32 clés logiques) couvrant matières classiques et exotiques.
    static let symbols: [SubjectSymbolEntry] = [
        .init(key: "generic", sfName: "book.closed", label: "Générique"),
        .init(key: "math", sfName: "triangle", label: "Maths"),
        .init(key: "french", sfName: "text.book.closed", label: "Français"),
        .init(key: "history", sfName: "globe.europe.africa", label: "Hist-Géo"),
        .init(key: "emc", sfName: "scale.3d", label: "EMC"),
        .init(key: "languages", sfName: "bubble.left.and.bubble.right", label: "Langues"),
        .init(key: "svt", sfName: "leaf", label: "SVT"),
        .init(key: "physics", sfName: "flask", label: "Physique"),
        .init(key: "tech", sfName: "gearshape.2", label: "Techno"),
        .init(key: "cs", sfName: "chevron.left.forwardslash.chevron.right", label: "NSI / Info"),
        .init(key: "sport", sfName: "figure.run", label: "EPS"),
        .init(key: "art", sfName: "paintpalette", label: "Arts"),
        .init(key: "music", sfName: "music.note", label: "Musique"),
        .init(key: "latin", sfName: "building.columns", label: "Latin / LCA"),
        .init(key: "philo", sfName: "brain.head.profile", label: "Philo"),
        .init(key: "ses", sfName: "chart.line.uptrend.xyaxis", label: "SES / Éco"),
        .init(key: "law", sfName: "hammer", label: "Droit"),
        .init(key: "cdi", sfName: "books.vertical", label: "CDI"),
        .init(key: "eloquence", sfName: "theatermasks", label: "Éloquence"),
        .init(key: "mic", sfName: "mic", label: "Oral"),
        .init(key: "ulis", sfName: "heart.text.square", label: "ULIS / AP"),
        .init(key: "orientation", sfName: "compass.drawing", label: "Orientation"),
        .init(key: "schoollife", sfName: "checklist", label: "Vie scolaire"),
        .init(key: "business", sfName: "briefcase", label: "Gestion"),
        .init(key: "engineering", sfName: "cpu", label: "Ingénierie"),
        .init(key: "workshop", sfName: "wrench.and.screwdriver", label: "Atelier"),
        .init(key: "cooking", sfName: "fork.knife", label: "Cuisine"),
        .init(key: "health", sfName: "cross.case", label: "Santé"),
        .init(key: "cinema", sfName: "film", label: "Cinéma"),
        .init(key: "photo", sfName: "camera", label: "Photo"),
        .init(key: "eco", sfName: "drop", label: "Écologie"),
        .init(key: "star", sfName: "star", label: "Option"),
    ]

    static let emojis: [String] = [
        "📘", "📐", "📖", "🌍", "⚖️", "💬", "🌿", "🧪",
        "⚙️", "💻", "🏃", "🎨", "🎵", "🏛️", "🧠", "📈",
        "🔨", "📚", "🎭", "🎤", "🤝", "🧭", "✅", "💼",
        "🤖", "🛠️", "🍳", "🩺", "🎬", "📷", "💧", "⭐",
    ]

    private static let sfByKey: [String: String] = Dictionary(
        uniqueKeysWithValues: symbols.map { ($0.key, $0.sfName) }
    )

    static func sfSymbolName(for key: String) -> String? {
        sfByKey[key]
    }

    /// 20 couleurs calibrées pour rester lisibles sur thèmes clairs comme sombres.
    static let palette: [SubjectPaletteColor] = [
        .init(id: "carmin", name: "Carmin", red: 0.863, green: 0.149, blue: 0.149),
        .init(id: "framboise", name: "Framboise", red: 0.859, green: 0.153, blue: 0.467),
        .init(id: "prune", name: "Prune", red: 0.635, green: 0.110, blue: 0.686),
        .init(id: "violet", name: "Violet", red: 0.486, green: 0.227, blue: 0.929),
        .init(id: "indigo", name: "Indigo", red: 0.310, green: 0.275, blue: 0.898),
        .init(id: "roi", name: "Roi", red: 0.145, green: 0.388, blue: 0.922),
        .init(id: "azur", name: "Azur", red: 0.008, green: 0.518, blue: 0.780),
        .init(id: "lagon", name: "Lagon", red: 0.031, green: 0.569, blue: 0.698),
        .init(id: "turquoise", name: "Turquoise", red: 0.051, green: 0.580, blue: 0.533),
        .init(id: "emeraude", name: "Émeraude", red: 0.020, green: 0.588, blue: 0.412),
        .init(id: "prairie", name: "Prairie", red: 0.086, green: 0.639, blue: 0.290),
        .init(id: "olive", name: "Olive", red: 0.302, green: 0.486, blue: 0.059),
        .init(id: "ambre", name: "Ambre", red: 0.631, green: 0.384, blue: 0.027),
        .init(id: "mandarine", name: "Mandarine", red: 0.918, green: 0.345, blue: 0.047),
        .init(id: "corail", name: "Corail", red: 0.882, green: 0.114, blue: 0.282),
        .init(id: "cuivre", name: "Cuivre", red: 0.706, green: 0.325, blue: 0.035),
        .init(id: "cacao", name: "Cacao", red: 0.573, green: 0.251, blue: 0.055),
        .init(id: "ardoise", name: "Ardoise", red: 0.278, green: 0.333, blue: 0.412),
        .init(id: "acier", name: "Acier", red: 0.392, green: 0.455, blue: 0.545),
        .init(id: "bordeaux", name: "Bordeaux", red: 0.624, green: 0.071, blue: 0.224),
    ]

    private static let colorById: [String: SubjectPaletteColor] = Dictionary(
        uniqueKeysWithValues: palette.map { ($0.id, $0) }
    )

    static func color(id: String) -> SubjectPaletteColor? {
        colorById[id]
    }

    private static func normalized(_ text: String) -> String {
        text.folding(options: [.diacriticInsensitive, .caseInsensitive], locale: Locale(identifier: "fr_FR"))
            .lowercased()
            .trimmingCharacters(in: .whitespacesAndNewlines)
    }

    /// Pré-assigne une icône cohérente lorsque la discipline est reconnue (sinon `generic`).
    static func defaultIcon(code: String, name: String) -> SubjectIconChoice {
        let haystack = "\(normalized(code)) \(normalized(name))"
        let rules: [(keywords: [String], key: String)] = [
            (["math"], "math"),
            (["fran", "lettre", "litter"], "french"),
            (["hist", "geo"], "history"),
            (["emc", "civ", "moral"], "emc"),
            (["angl", "esp", "alle", "ital", "portug", "chin", "arab", "japon", "russe", "lv1", "lv2", "lva", "lvb", "lang"], "languages"),
            (["svt", "biolog", "vie et de la terre"], "svt"),
            (["phys", "chim"], "physics"),
            (["techno", "tech"], "tech"),
            (["nsi", "snt", "info", "numer"], "cs"),
            (["eps", "sport", "educ. phys"], "sport"),
            (["art", "plast", "dessin"], "art"),
            (["mus", "chant", "choral"], "music"),
            (["latin", "grec", "lca", "antiqu"], "latin"),
            (["philo"], "philo"),
            (["ses", "econo", "soc"], "ses"),
            (["droit", "dgemc", "jurid"], "law"),
            (["cdi", "docum"], "cdi"),
            (["eloq", "theat", "drama"], "eloquence"),
            (["oral", "parole"], "mic"),
            (["ulis", "soutien", "accomp", "a.p", "ap "], "ulis"),
            (["orient", "avenir", "parcours"], "orientation"),
            (["vie scol", "comport", "assid"], "schoollife"),
            (["gest", "stmg", "manag", "compta", "admin"], "business"),
            (["ingen", "si "], "engineering"),
            (["atel", "mecan", "menuis", "electr"], "workshop"),
            (["cuis", "hotel", "restaur"], "cooking"),
            (["sant", "assp", "medec"], "health"),
            (["cine", "audiov"], "cinema"),
            (["photo"], "photo"),
            (["ecol", "environ"], "eco"),
        ]

        for rule in rules {
            if rule.keywords.contains(where: { haystack.contains($0) }) {
                return .symbol(rule.key)
            }
        }
        return .symbol("generic")
    }

    /// Assigne par défaut une couleur harmonieuse et stable à chaque discipline.
    static func defaultColor(code: String, name: String) -> SubjectPaletteColor {
        let haystack = "\(normalized(code)) \(normalized(name))"
        let mapping: [(keywords: [String], colorId: String)] = [
            (["math"], "roi"),
            (["fran", "lettre"], "carmin"),
            (["hist", "geo"], "mandarine"),
            (["emc", "civ"], "cuivre"),
            (["angl"], "azur"),
            (["esp"], "corail"),
            (["alle"], "ambre"),
            (["ital"], "emeraude"),
            (["svt", "biolog"], "prairie"),
            (["phys", "chim"], "violet"),
            (["techno", "tech"], "ardoise"),
            (["nsi", "snt", "info"], "lagon"),
            (["eps", "sport"], "turquoise"),
            (["art", "plast"], "framboise"),
            (["mus", "chant"], "prune"),
            (["latin", "grec", "lca"], "bordeaux"),
            (["philo"], "indigo"),
            (["ses", "econo"], "olive"),
            (["cdi", "docum"], "cacao"),
            (["eloq", "theat"], "prune"),
            (["ulis"], "emeraude"),
            (["orient"], "turquoise"),
        ]

        for entry in mapping {
            if entry.keywords.contains(where: { haystack.contains($0) }),
               let match = color(id: entry.colorId) {
                return match
            }
        }

        // Hash déterministe stable d'un lancement à l'autre pour les matières inconnues
        let key = code.isEmpty ? name : code
        let sum = key.unicodeScalars.reduce(0) { ($0 &* 31 &+ Int($1.value)) & 0x7FFF }
        return palette[sum % palette.count]
    }
}

/// Vue compacte affichant soit une icône native (SF Symbol), soit un Emoji.
struct SubjectIconGlyph: View {
    let icon: SubjectIconChoice
    var size: CGFloat = 13

    var body: some View {
        switch icon {
        case .symbol(let key):
            Image(systemName: SubjectIconCatalog.sfSymbolName(for: key) ?? "book.closed")
                .font(.system(size: size, weight: .semibold))
        case .emoji(let value):
            Text(value)
                .font(.system(size: size))
        }
    }
}

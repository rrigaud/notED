#!/usr/bin/env python3
"""
Générateur de mockups haute résolution pour notED (App Store Connect, GitHub Pages, README).
Utilise Google Chrome headless — zéro dépendance externe requise.

Usage :
    python3 tools/generate_mockups.py
"""
import os
import shutil
import subprocess
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RAW_DIR = ROOT / "assets" / "screenshots-raw"
APP_STORE_DIR = ROOT / "assets" / "app-store-screenshots"
DOCS_SHOTS_DIR = ROOT / "docs" / "screenshots"
CHROME = "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"

# Tailles officielles App Store Connect
IPHONE_W, IPHONE_H = 1320, 2868   # iPhone 6.9"
IPAD_W, IPAD_H = 2064, 2752       # iPad 13"
MAC_W, MAC_H = 1920, 1280         # Web / Showcase Mac

BASE_CSS = r"""
* { box-sizing: border-box; margin: 0; padding: 0; }
html, body {
  width: __W__px; height: __H__px; overflow: hidden;
  font-family: -apple-system, BlinkMacSystemFont, "SF Pro Display", "SF Pro Text", sans-serif;
  position: relative;
}
.bg-noted {
  background-color: #FFFDF7;
  background-image:
    linear-gradient(to right, transparent 96px, rgba(220,38,38,0.22) 96px, rgba(220,38,38,0.22) 100px, transparent 100px),
    repeating-linear-gradient(to bottom, transparent 0, transparent 62px, rgba(59,130,246,0.11) 62px, rgba(59,130,246,0.11) 65px),
    repeating-linear-gradient(to right, transparent 0, transparent 62px, rgba(59,130,246,0.11) 62px, rgba(59,130,246,0.11) 65px);
  color: #1E293B;
}
.bg-surligneur {
  background-color: #FEFEFA;
  background-image:
    repeating-linear-gradient(to bottom, transparent 0, transparent 62px, rgba(22,101,52,0.10) 62px, rgba(22,101,52,0.10) 65px);
  color: #14261B;
}
.bg-neonbleu {
  background:
    radial-gradient(circle at 18% 12%, rgba(34,211,238,0.28), transparent 45%),
    radial-gradient(circle at 86% 88%, rgba(59,130,246,0.26), transparent 50%),
    #040918;
  color: #F0FDFF;
}
.bg-native-light {
  background: linear-gradient(180deg, #F8FAFC 0%, #EDF2F7 100%);
  color: #0F172A;
}
.badge-row.cyan {
  background: rgba(10,19,42,0.86);
  border-color: rgba(34,211,238,0.55);
  color: #A5F3FC;
}
.badge-row.cyan .badge-dot { background: #22D3EE; box-shadow: 0 0 14px rgba(34,211,238,0.85); }
.headline.neon {
  font-family: -apple-system, BlinkMacSystemFont, "SF Pro Display", sans-serif;
  color: #F0FDFF;
  letter-spacing: -1.5px;
}
.subline.light { color: rgba(207,250,254,0.82); }
.accent-cyan {
  display: inline-block; color: #22D3EE;
  text-shadow: 0 0 28px rgba(34,211,238,0.55);
}
.badge-row.apple {
  background: rgba(255,255,255,0.92);
  border-color: rgba(15,23,42,0.14);
  color: #0F172A;
}
.headline.sf {
  font-family: -apple-system, BlinkMacSystemFont, "SF Pro Display", sans-serif;
  color: #0F172A;
  letter-spacing: -1.5px;
}
.accent-red-clean {
  display: inline-block; color: #DC2626;
}
.canvas {
  width: 100%; height: 100%;
  display: flex; flex-direction: column; align-items: center;
  position: relative;
}
.badge-row {
  display: inline-flex; align-items: center; gap: 12px;
  padding: 12px 26px; border-radius: 999px;
  background: rgba(255,253,240,0.92);
  border: 2.5px solid rgba(30,58,138,0.22);
  font-size: 28px; font-weight: 700; color: #1E3A8A;
  letter-spacing: 0.4px;
  box-shadow: 0 8px 20px rgba(15,23,42,0.06);
}
.badge-dot { width: 14px; height: 14px; border-radius: 50%; background: #C81A1A; }
.badge-row.green { border-color: rgba(22,163,74,0.35); color: #14532D; }
.badge-row.green .badge-dot { background: #22C55E; }

.headline {
  font-family: "Noteworthy", "Bradley Hand", cursive;
  font-weight: 700;
  text-align: center;
  line-height: 1.18;
  color: #1E293B;
  letter-spacing: -0.5px;
}
.headline.chalk {
  font-family: "Chalkboard SE", cursive;
  color: #14261B;
}
.subline {
  text-align: center;
  color: #475569;
  font-weight: 500;
  line-height: 1.35;
}
.accent-loop {
  display: inline-block; position: relative; color: #C81A1A;
  padding: 0 22px;
}
.accent-loop::after {
  content: ""; position: absolute; inset: -10px -10px -14px -10px;
  border: 6px solid #C81A1A;
  border-radius: 52% 48% 55% 45% / 44% 58% 42% 56%;
  transform: rotate(-1.6deg);
  pointer-events: none;
}
.accent-under {
  display: inline-block; position: relative; color: #C81A1A;
}
.accent-under::after {
  content: ""; position: absolute; left: -6px; right: -6px; bottom: 4px; height: 12px;
  background: rgba(200,26,26,0.22); border-radius: 8px;
  transform: rotate(-1.2deg);
  z-index: -1;
}
.accent-hl {
  display: inline-block; position: relative; color: #052E16; padding: 0 14px;
}
.accent-hl::before {
  content: ""; position: absolute; inset: 4px -4px 0 -4px;
  background: rgba(74,222,128,0.82);
  clip-path: polygon(3% 8%, 99% 0%, 96% 92%, 0% 98%);
  transform: rotate(-1.4deg);
  z-index: -1;
}

/* iPhone frame (realistic titanium bezel + soft studio shadow) */
.iphone-frame {
  position: relative;
  border-radius: 118px;
  padding: 24px;
  background: linear-gradient(145deg, #27272A 0%, #09090B 50%, #1F2937 100%);
  box-shadow:
    0 60px 120px rgba(15,23,42,0.28),
    0 20px 40px rgba(15,23,42,0.16),
    inset 0 0 0 4px rgba(255,255,255,0.16);
}
.iphone-screen {
  border-radius: 96px;
  overflow: hidden;
  display: block;
  width: 100%; height: 100%;
  object-fit: cover;
  background: #000;
}

/* iPad frame */
.ipad-frame {
  position: relative;
  border-radius: 76px;
  padding: 36px;
  background: linear-gradient(145deg, #27272A 0%, #09090B 50%, #1F2937 100%);
  box-shadow:
    0 60px 130px rgba(15,23,42,0.26),
    0 20px 44px rgba(15,23,42,0.16),
    inset 0 0 0 4px rgba(255,255,255,0.14);
}
.ipad-screen {
  border-radius: 44px;
  overflow: hidden;
  display: block;
  width: 100%; height: 100%;
  object-fit: cover;
  background: #000;
}
.mac-raw-shot {
  display: block;
  max-width: 100%;
  max-height: 100%;
  object-fit: contain;
}

.footer-brand {
  position: absolute; bottom: 38px; left: 50%; transform: translateX(-50%);
  font-family: "Noteworthy", cursive; font-size: 40px; font-weight: 700;
  color: rgba(30,41,59,0.55); letter-spacing: 0.5px;
}
.footer-brand span { color: #C81A1A; }
"""


def file_uri(path: Path) -> str:
    return path.resolve().as_uri()


def render_html(html: str, width: int, height: int, out_path: Path, tmp_dir: Path) -> None:
    out_path.parent.mkdir(parents=True, exist_ok=True)
    html_file = tmp_dir / (out_path.stem + ".html")
    html_file.write_text(html, encoding="utf-8")
    cmd = [
        CHROME,
        "--headless=new",
        "--disable-gpu",
        "--hide-scrollbars",
        "--force-device-scale-factor=1",
        "--allow-file-access-from-files",
        f"--window-size={width},{height}",
        f"--screenshot={out_path}",
        file_uri(html_file),
    ]
    subprocess.run(cmd, check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    print(f"  ✓ {out_path.relative_to(ROOT)} ({width}×{height})")


def make_iphone_single(
    raw_name: str,
    badge: str,
    headline_html: str,
    subline: str,
    bg_class: str = "bg-noted",
    headline_class: str = "",
    badge_class: str = "",
    subline_class: str = "",
) -> str:
    img = file_uri(RAW_DIR / "iphone" / raw_name)
    css = BASE_CSS.replace("__W__", str(IPHONE_W)).replace("__H__", str(IPHONE_H))
    return f"""<!DOCTYPE html>
<html lang="fr"><head><meta charset="UTF-8"><style>{css}</style></head>
<body class="{bg_class}">
  <div class="canvas" style="padding: 120px 64px 0;">
    <div class="badge-row {badge_class}"><span class="badge-dot"></span>{badge}</div>
    <h1 class="headline {headline_class}" style="font-size: 98px; margin-top: 42px;">{headline_html}</h1>
    <p class="subline {subline_class}" style="font-size: 38px; margin-top: 26px; max-width: 1080px;">{subline}</p>
    <div class="iphone-frame" style="width: 1012px; height: 2148px; margin-top: 70px;">
      <img class="iphone-screen" src="{img}" alt="" />
    </div>
  </div>
</body></html>"""


def make_iphone_fan() -> str:
    left_img = file_uri(RAW_DIR / "iphone" / "accueil-surligneur.png")
    mid_img = file_uri(RAW_DIR / "iphone" / "notes-neonbleu.png")
    right_img = file_uri(RAW_DIR / "iphone" / "accueil-shadow.png")
    css = BASE_CSS.replace("__W__", str(IPHONE_W)).replace("__H__", str(IPHONE_H))
    return f"""<!DOCTYPE html>
<html lang="fr"><head><meta charset="UTF-8"><style>{css}</style></head>
<body class="bg-noted">
  <div class="canvas" style="padding: 120px 48px 0;">
    <div class="badge-row"><span class="badge-dot"></span>Personnalisation</div>
    <h1 class="headline" style="font-size: 98px; margin-top: 42px;"><span class="accent-loop">8 thèmes</span> soignés<br>à ton image.</h1>
    <p class="subline" style="font-size: 38px; margin-top: 28px; max-width: 1080px;">notED, Surligneur, Néon Bleu, Néon Rose, Natif (Auto / Clair / Sombre) et Shadow.</p>

    <div style="position: relative; width: 1240px; height: 2060px; margin-top: 90px;">
      <!-- Gauche : Surligneur -->
      <div class="iphone-frame" style="position:absolute; left:-40px; top:200px; width:720px; height:1528px; transform:rotate(-8.5deg); border-radius:90px; padding:18px;">
        <img class="iphone-screen" style="border-radius:74px;" src="{left_img}" alt="" />
      </div>
      <!-- Droite : Shadow -->
      <div class="iphone-frame" style="position:absolute; right:-40px; top:200px; width:720px; height:1528px; transform:rotate(8.5deg); border-radius:90px; padding:18px;">
        <img class="iphone-screen" style="border-radius:74px;" src="{right_img}" alt="" />
      </div>
      <!-- Centre : Néon Bleu -->
      <div class="iphone-frame" style="position:absolute; left:50%; transform:translateX(-50%); top:40px; width:830px; height:1762px; z-index:5; border-radius:100px; padding:22px;">
        <img class="iphone-screen" style="border-radius:80px;" src="{mid_img}" alt="" />
      </div>
    </div>
  </div>
</body></html>"""


def make_ipad_single(
    raw_name: str,
    badge: str,
    headline_html: str,
    subline: str,
) -> str:
    img = file_uri(RAW_DIR / "ipad" / raw_name)
    css = BASE_CSS.replace("__W__", str(IPAD_W)).replace("__H__", str(IPAD_H))
    return f"""<!DOCTYPE html>
<html lang="fr"><head><meta charset="UTF-8"><style>{css}</style></head>
<body class="bg-noted">
  <div class="canvas" style="padding: 108px 90px 0;">
    <div class="badge-row" style="font-size:32px; padding:14px 30px;"><span class="badge-dot"></span>{badge}</div>
    <h1 class="headline" style="font-size: 112px; margin-top: 40px;">{headline_html}</h1>
    <p class="subline" style="font-size: 42px; margin-top: 24px; max-width: 1580px;">{subline}</p>
    <div class="ipad-frame" style="width: 1470px; height: 2090px; margin-top: 52px;">
      <img class="ipad-screen" src="{img}" alt="" />
    </div>
  </div>
</body></html>"""


def make_mac_slide() -> str:
    img = file_uri(RAW_DIR / "mac" / "notes-natif-sombre.png")
    css = BASE_CSS.replace("__W__", str(MAC_W)).replace("__H__", str(MAC_H))
    return f"""<!DOCTYPE html>
<html lang="fr"><head><meta charset="UTF-8"><style>{css}</style></head>
<body class="bg-noted">
  <div style="width:100%; height:100%; display:flex; align-items:center; justify-content:space-between; padding: 64px 96px 64px 140px; gap: 56px;">
    <div style="flex: 1; max-width: 720px; display:flex; flex-direction:column; align-items:flex-start; gap: 28px;">
      <div class="badge-row" style="font-size:24px; padding:10px 22px;"><span class="badge-dot"></span>Mac · Apple Silicon</div>
      <h1 class="headline" style="font-size: 86px; text-align:left;">Aussi fluide sur <span class="accent-loop">Mac</span>.</h1>
      <p class="subline" style="font-size: 32px; text-align:left;">Retrouve tes notes, tes devoirs, ton emploi du temps et tes messages sur grand écran, en mode clair comme sombre.</p>
      <div style="display:flex; gap:14px; flex-wrap:wrap; margin-top:6px;">
        <span style="padding:10px 20px; border-radius:999px; background:rgba(22,163,74,0.12); color:#14532D; font-weight:700; font-size:22px;">✓ Zéro pub</span>
        <span style="padding:10px 20px; border-radius:999px; background:rgba(30,58,138,0.10); color:#1E3A8A; font-weight:700; font-size:22px;">✓ 100 % local</span>
      </div>
    </div>
    <!-- Capture Mac native (contour et ombre d'origine conservés tels quels !) -->
    <div style="flex: 0 0 auto; height: 1120px; display:flex; align-items:center; justify-content:center;">
      <img class="mac-raw-shot" src="{img}" alt="" />
    </div>
  </div>
</body></html>"""


def resize_png(src: Path, dst: Path, max_width: int) -> None:
    dst.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy2(src, dst)
    subprocess.run(
        ["sips", "--resampleWidth", str(max_width), str(dst)],
        check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
    )
    print(f"  ↳ web: {dst.relative_to(ROOT)} (w={max_width}px)")


def main() -> None:
    if not Path(CHROME).exists():
        raise SystemExit(f"Google Chrome introuvable : {CHROME}")

    iphone_out = APP_STORE_DIR / "iphone"
    ipad_out = APP_STORE_DIR / "ipad"
    mac_out = APP_STORE_DIR / "mac"
    iphone_out.mkdir(parents=True, exist_ok=True)
    ipad_out.mkdir(parents=True, exist_ok=True)
    mac_out.mkdir(parents=True, exist_ok=True)
    DOCS_SHOTS_DIR.mkdir(parents=True, exist_ok=True)

    with tempfile.TemporaryDirectory() as td:
        tmp = Path(td)

        print("Génération des mockups iPhone (1320×2868)…")
        iphone_slides = [
            (
                "01-accueil-noted.png",
                make_iphone_single(
                    "accueil-noted.png",
                    "notED · EcoleDirecte",
                    'Tout ton quotidien,<br>en un <span class="accent-loop">coup d’œil</span>.',
                    "Devoirs restants, moyennes, notes récentes et messages réunis.",
                ),
            ),
            (
                "02-devoirs-noted.png",
                make_iphone_single(
                    "devoirs-noted.png",
                    "Devoirs & Contenu",
                    'Devoirs suivis &<br><span class="accent-under">contrôles repérés</span>.',
                    "Coche Fait / Non fait synchronisée et contenu de cours séparé.",
                ),
            ),
            (
                "03-notes-noted.png",
                make_iphone_single(
                    "notes-noted.png",
                    "Notes & Moyennes",
                    'Des moyennes<br>ultra <span class="accent-loop">lisibles</span>.',
                    "Chaque note située face à la classe (min, moyenne, max).",
                ),
            ),
            (
                "04-graphiques-noted.png",
                make_iphone_single(
                    "accueil-graphiques-noted.png",
                    "Statistiques",
                    'Des graphiques<br><span class="accent-under">intuitifs</span> &amp; vivants.',
                    "Courbe d’évolution interactive et radar détaillé par matière.",
                ),
            ),
            (
                "05-simulation-noted.png",
                make_iphone_single(
                    "notes-simulation-noted.png",
                    "Simulateur",
                    '<span class="accent-loop">Et si…</span> ta prochaine<br>note changeait tout ?',
                    "Simule / 5, / 10 ou / 20 et calcule la note à atteindre.",
                ),
            ),
            (
                "06-edt-noted.png",
                make_iphone_single(
                    "edt-noted.png",
                    "Emploi du temps",
                    'Toujours à jour,<br>en <span class="accent-under">Sem. A / B</span>.',
                    "Glissement jour par jour, salles propres et cours modifiés.",
                ),
            ),
            (
                "07-messages-noted.png",
                make_iphone_single(
                    "messages-noted.png",
                    "Messagerie",
                    'Messages clairs &amp;<br><span class="accent-under">pièces jointes</span>.',
                    "Dossiers, fils de réponses en cascade et aperçu QuickLook.",
                ),
            ),
            (
                "08-reglages-matieres.png",
                make_iphone_single(
                    "reglages-matieres-natif-clair.png",
                    "Sur mesure",
                    'Matières, couleurs &amp;<br><span class="accent-under">icônes au choix</span>.',
                    "32 icônes natives, emojis, 20 couleurs et ordre libre.",
                ),
            ),
            (
                "09-neonbleu-notes.png",
                make_iphone_single(
                    "notes-neonbleu.png",
                    "Thème Néon Bleu",
                    'Ambiance <span class="accent-cyan">Néon Bleu</span><br>sur fond sombre.',
                    "Contrastes lumineux et lecture reposante le soir.",
                    bg_class="bg-neonbleu",
                    headline_class="neon",
                    badge_class="cyan",
                    subline_class="light",
                ),
            ),
            (
                "10-surligneur-notes.png",
                make_iphone_single(
                    "notes-surligneur.png",
                    "Thème Surligneur",
                    'Style <span class="accent-hl">Stabilo</span>,<br>papier ligné fin.',
                    "Coups de surligneur biseautés et police manuscrite.",
                    bg_class="bg-surligneur",
                    headline_class="chalk",
                    badge_class="green",
                ),
            ),
        ]
        for fname, html in iphone_slides:
            render_html(html, IPHONE_W, IPHONE_H, iphone_out / fname, tmp)

        # Extras réservés au site vitrine (non comptés dans les 10 slots App Store)
        web_only_iphone = [
            ("themes-multi.png", make_iphone_fan()),
            (
                "natif-clair-accueil.png",
                make_iphone_single(
                    "accueil-natif-clair.png",
                    "Thème Natif (Clair)",
                    '<span class="accent-red-clean">Natif</span>, épuré<br>&amp; familier.',
                    "Tout le confort Liquid Glass d’iOS, sans fioritures.",
                    bg_class="bg-native-light",
                    headline_class="sf",
                    badge_class="apple",
                ),
            ),
        ]
        for fname, html in web_only_iphone:
            render_html(html, IPHONE_W, IPHONE_H, tmp / fname, tmp)

        print("Génération des mockups iPad (2064×2752)…")
        ipad_slides = [
            (
                "01-ipad-accueil-noted.png",
                make_ipad_single(
                    "accueil-noted.png",
                    "iPad · Accueil",
                    'Tout EcoleDirecte<br>sur <span class="accent-loop">grand écran</span>.',
                    "Tableau de bord aéré pensé pour le confort des élèves et des parents.",
                ),
            ),
            (
                "02-ipad-notes-noted.png",
                make_ipad_single(
                    "notes-noted.png",
                    "iPad · Notes",
                    'Courbe, radar &amp; notes<br><span class="accent-under">côte à côte</span>.',
                    "Affichage 2 colonnes adaptatif pour tout comprendre en un regard.",
                ),
            ),
            (
                "03-ipad-devoirs-noted.png",
                make_ipad_single(
                    "devoirs-noted.png",
                    "iPad · Devoirs",
                    'Devoirs &amp; <span class="accent-under">contrôles</span><br>sans rien rater.',
                    "Filtrage rapide par matière et onglet Contenu indépendant.",
                ),
            ),
            (
                "04-ipad-edt-noted.png",
                make_ipad_single(
                    "accueil-edt-noted.png",
                    "iPad · Emploi du temps",
                    'Une semaine claire,<br>en <span class="accent-loop">Sem. A / B</span>.',
                    "Navigation instantanée et détection des cours annulés ou modifiés.",
                ),
            ),
            (
                "05-ipad-messages-noted.png",
                make_ipad_single(
                    "messages-noted.png",
                    "iPad · Messages",
                    'Messagerie lisible &amp;<br><span class="accent-under">dossiers rangés</span>.',
                    "Compteurs par dossier, non-lus en évidence et pièces jointes natives.",
                ),
            ),
            (
                "06-ipad-accueil-message.png",
                make_ipad_single(
                    "accueil-message-noted.png",
                    "iPad · Lecture rapide",
                    'Lis tes messages<br>en <span class="accent-under">un instant</span>.',
                    "Fenêtre épurée avec pièces jointes en haut et historique structuré.",
                ),
            ),
        ]
        for fname, html in ipad_slides:
            render_html(html, IPAD_W, IPAD_H, ipad_out / fname, tmp)

        print("Génération du mockup Mac (1920×1280)…")
        render_html(make_mac_slide(), MAC_W, MAC_H, mac_out / "mac-notes-sombre.png", tmp)

        print("Export des versions web optimisées vers docs/screenshots/…")
        web_exports = [
            (iphone_out / "01-accueil-noted.png", DOCS_SHOTS_DIR / "iphone-accueil.png", 660),
            (iphone_out / "03-notes-noted.png", DOCS_SHOTS_DIR / "iphone-notes.png", 660),
            (iphone_out / "02-devoirs-noted.png", DOCS_SHOTS_DIR / "iphone-devoirs.png", 660),
            (iphone_out / "06-edt-noted.png", DOCS_SHOTS_DIR / "iphone-edt.png", 660),
            (iphone_out / "07-messages-noted.png", DOCS_SHOTS_DIR / "iphone-messages.png", 660),
            (iphone_out / "05-simulation-noted.png", DOCS_SHOTS_DIR / "iphone-simulation.png", 660),
            (tmp / "themes-multi.png", DOCS_SHOTS_DIR / "iphone-themes.png", 660),
            (iphone_out / "08-reglages-matieres.png", DOCS_SHOTS_DIR / "iphone-reglages.png", 660),
            (iphone_out / "10-surligneur-notes.png", DOCS_SHOTS_DIR / "iphone-surligneur.png", 660),
            (iphone_out / "09-neonbleu-notes.png", DOCS_SHOTS_DIR / "iphone-neonbleu.png", 660),
            (tmp / "natif-clair-accueil.png", DOCS_SHOTS_DIR / "iphone-natif-clair.png", 660),
            (ipad_out / "01-ipad-accueil-noted.png", DOCS_SHOTS_DIR / "ipad-accueil.png", 900),
            (ipad_out / "02-ipad-notes-noted.png", DOCS_SHOTS_DIR / "ipad-notes.png", 900),
            (ipad_out / "03-ipad-devoirs-noted.png", DOCS_SHOTS_DIR / "ipad-devoirs.png", 900),
            (ipad_out / "04-ipad-edt-noted.png", DOCS_SHOTS_DIR / "ipad-edt.png", 900),
            (mac_out / "mac-notes-sombre.png", DOCS_SHOTS_DIR / "mac-notes.png", 1200),
        ]
        for src, dst, w in web_exports:
            resize_png(src, dst, w)

    print("\nTerminé ! Mockups prêts dans assets/app-store-screenshots/ et docs/screenshots/.")


if __name__ == "__main__":
    main()

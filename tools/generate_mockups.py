#!/usr/bin/env python3
"""
Générateur de mockups haute résolution pour notED :
- App Store Connect (iPhone 6.9" 1320×2868, iPad 13" 2064×2752, Mac 1920×1280)
- Google Play Store (Téléphone 1080×1920 exact 9:16 + Feature Graphic 1024×500, sans alpha)
- Versions web optimisées dans docs/screenshots/

Utilise Google Chrome headless — zéro dépendance externe requise.

Usage :
    python3 tools/generate_mockups.py
"""
import shutil
import subprocess
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RAW_DIR = ROOT / "assets" / "screenshots-raw"
APP_STORE_DIR = ROOT / "assets" / "app-store-screenshots"
PLAY_STORE_DIR = ROOT / "assets" / "play-store-screenshots"
DOCS_SHOTS_DIR = ROOT / "docs" / "screenshots"
CHROME = "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"

# Tailles officielles stores
IPHONE_W, IPHONE_H = 1320, 2868       # App Store iPhone 6.9"
IPAD_W, IPAD_H = 2064, 2752           # App Store iPad 13"
MAC_W, MAC_H = 1920, 1280             # Web / Showcase Mac
PLAY_W, PLAY_H = 1080, 1920           # Google Play Store 9:16 (max 8 slots)
FEATURE_W, FEATURE_H = 1024, 500      # Google Play Feature Graphic
DUO_W, DUO_H = 2853, 2007             # App Store iPhone Duo (inner landscape)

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
.bg-neonrose {
  background:
    radial-gradient(circle at 20% 14%, rgba(244,114,182,0.30), transparent 45%),
    radial-gradient(circle at 82% 86%, rgba(168,85,247,0.26), transparent 50%),
    #120516;
  color: #FDF2F8;
}
.bg-native-light {
  background: linear-gradient(180deg, #F8FAFC 0%, #EDF2F7 100%);
  color: #0F172A;
}
.bg-shadow {
  background:
    radial-gradient(circle at 18% 12%, rgba(148,163,184,0.22), transparent 45%),
    radial-gradient(circle at 86% 88%, rgba(71,85,105,0.24), transparent 50%),
    #0F172A;
  color: #F1F5F9;
}
.badge-row.shadow {
  background: rgba(30,41,59,0.88);
  border-color: rgba(148,163,184,0.45);
  color: #E2E8F0;
}
.badge-row.shadow .badge-dot { background: #94A3B8; }
.headline.shadow { font-family: -apple-system, BlinkMacSystemFont, "SF Pro Display", sans-serif; color: #F8FAFC; letter-spacing: -1.5px; }
.subline.shadow { color: rgba(203,213,225,0.85); }
.duo-frame {
  position: relative;
  border-radius: 76px;
  padding: 26px;
  background: linear-gradient(145deg, #27272A 0%, #09090B 50%, #1F2937 100%);
  box-shadow:
    0 60px 130px rgba(15,23,42,0.32),
    0 20px 44px rgba(15,23,42,0.18),
    inset 0 0 0 4px rgba(255,255,255,0.16);
}
.duo-screen {
  border-radius: 52px; overflow: hidden; display: block;
  width: 100%; height: 100%; object-fit: cover; background: #000;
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
.badge-row.cyan {
  background: rgba(10,19,42,0.86);
  border-color: rgba(34,211,238,0.55);
  color: #A5F3FC;
}
.badge-row.cyan .badge-dot { background: #22D3EE; box-shadow: 0 0 14px rgba(34,211,238,0.85); }
.badge-row.pink {
  background: rgba(34,10,40,0.86);
  border-color: rgba(244,114,182,0.6);
  color: #FBCFE8;
}
.badge-row.pink .badge-dot { background: #F472B6; box-shadow: 0 0 14px rgba(244,114,182,0.85); }
.badge-row.apple {
  background: rgba(255,255,255,0.92);
  border-color: rgba(15,23,42,0.14);
  color: #0F172A;
}

.headline {
  font-family: "Noteworthy", "Bradley Hand", cursive;
  font-weight: 700;
  text-align: center;
  line-height: 1.18;
  color: #1E293B;
  letter-spacing: -0.5px;
}
.headline.chalk { font-family: "Chalkboard SE", cursive; color: #14261B; }
.headline.neon { font-family: -apple-system, BlinkMacSystemFont, "SF Pro Display", sans-serif; color: #F0FDFF; letter-spacing: -1.5px; }
.headline.pink { font-family: -apple-system, BlinkMacSystemFont, "SF Pro Display", sans-serif; color: #FDF2F8; letter-spacing: -1.5px; }
.headline.sf { font-family: -apple-system, BlinkMacSystemFont, "SF Pro Display", sans-serif; color: #0F172A; letter-spacing: -1.5px; }

.subline {
  text-align: center;
  color: #475569;
  font-weight: 500;
  line-height: 1.35;
}
.subline.light { color: rgba(207,250,254,0.82); }
.subline.pinklight { color: rgba(251,207,232,0.84); }

.accent-loop { display: inline-block; position: relative; color: #C81A1A; padding: 0 22px; }
.accent-loop::after {
  content: ""; position: absolute; inset: -10px -10px -14px -10px;
  border: 6px solid #C81A1A;
  border-radius: 52% 48% 55% 45% / 44% 58% 42% 56%;
  transform: rotate(-1.6deg); pointer-events: none;
}
.accent-under { display: inline-block; position: relative; color: #C81A1A; }
.accent-under::after {
  content: ""; position: absolute; left: -6px; right: -6px; bottom: 4px; height: 12px;
  background: rgba(200,26,26,0.22); border-radius: 8px; transform: rotate(-1.2deg); z-index: -1;
}
.accent-hl { display: inline-block; position: relative; color: #052E16; padding: 0 14px; }
.accent-hl::before {
  content: ""; position: absolute; inset: 4px -4px 0 -4px;
  background: rgba(74,222,128,0.82);
  clip-path: polygon(3% 8%, 99% 0%, 96% 92%, 0% 98%);
  transform: rotate(-1.4deg); z-index: -1;
}
.accent-cyan { display: inline-block; color: #22D3EE; text-shadow: 0 0 28px rgba(34,211,238,0.55); }
.accent-pink { display: inline-block; color: #F472B6; text-shadow: 0 0 28px rgba(244,114,182,0.55); }
.accent-red-clean { display: inline-block; color: #DC2626; }

.canvas {
  width: 100%; height: 100%;
  display: flex; flex-direction: column; align-items: center;
  position: relative;
}

/* iPhone / Android frame */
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
  border-radius: 96px; overflow: hidden; display: block;
  width: 100%; height: 100%; object-fit: cover; object-position: top; background: #000;
}
.android-frame {
  position: relative;
  border-radius: 76px;
  padding: 18px;
  background: linear-gradient(145deg, #27272A 0%, #09090B 50%, #1F2937 100%);
  box-shadow:
    0 42px 86px rgba(15,23,42,0.28),
    0 14px 28px rgba(15,23,42,0.16),
    inset 0 0 0 3px rgba(255,255,255,0.16);
}
.android-screen {
  border-radius: 58px; overflow: hidden; display: block;
  width: 100%; height: 100%; object-fit: cover; object-position: top; background: #000;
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
  border-radius: 44px; overflow: hidden; display: block;
  width: 100%; height: 100%; object-fit: cover; background: #000;
}
.mac-raw-shot {
  display: block; max-width: 100%; max-height: 100%; object-fit: contain;
}
"""


def file_uri(path: Path) -> str:
    return path.resolve().as_uri()


def render_html(html: str, width: int, height: int, out_path: Path, tmp_dir: Path, strip_alpha: bool = False) -> None:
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
    if strip_alpha:
        # Google Play exige des PNG 24 bits sans canal alpha (convertit via sips BMP->PNG ou RGB)
        tmp_bmp = tmp_dir / (out_path.stem + ".bmp")
        subprocess.run(["sips", "-s", "format", "bmp", str(out_path), "--out", str(tmp_bmp)], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        subprocess.run(["sips", "-s", "format", "png", str(tmp_bmp), "--out", str(out_path)], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    label = out_path.relative_to(ROOT) if str(out_path).startswith(str(ROOT)) else out_path.name
    print(f"  ✓ {label} ({width}×{height})")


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
    left_img = file_uri(RAW_DIR / "iphone" / "notes-matiere-noted.png")
    mid_img = file_uri(RAW_DIR / "iphone" / "notes-matiere-neonbleu.png")
    right_img = file_uri(RAW_DIR / "iphone" / "notes-matiere-surligneur.png")
    css = BASE_CSS.replace("__W__", str(IPHONE_W)).replace("__H__", str(IPHONE_H))
    return f"""<!DOCTYPE html>
<html lang="fr"><head><meta charset="UTF-8"><style>{css}</style></head>
<body class="bg-noted">
  <div class="canvas" style="padding: 120px 48px 0;">
    <div class="badge-row"><span class="badge-dot"></span>Personnalisation</div>
    <h1 class="headline" style="font-size: 98px; margin-top: 42px;"><span class="accent-loop">8 thèmes</span> soignés<br>à ton image.</h1>
    <p class="subline" style="font-size: 38px; margin-top: 28px; max-width: 1080px;">notED, iOS (Auto / Clair / Sombre), Surligneur, Shadow, Néon Bleu &amp; Néon Rose.</p>
    <div style="position: relative; width: 1240px; height: 2060px; margin-top: 90px;">
      <div class="iphone-frame" style="position:absolute; left:-40px; top:200px; width:720px; height:1528px; transform:rotate(-8.5deg); border-radius:90px; padding:18px;">
        <img class="iphone-screen" style="border-radius:74px;" src="{left_img}" alt="" />
      </div>
      <div class="iphone-frame" style="position:absolute; right:-40px; top:200px; width:720px; height:1528px; transform:rotate(8.5deg); border-radius:90px; padding:18px;">
        <img class="iphone-screen" style="border-radius:74px;" src="{right_img}" alt="" />
      </div>
      <div class="iphone-frame" style="position:absolute; left:50%; transform:translateX(-50%); top:40px; width:830px; height:1762px; z-index:5; border-radius:100px; padding:22px;">
        <img class="iphone-screen" style="border-radius:80px;" src="{mid_img}" alt="" />
      </div>
    </div>
  </div>
</body></html>"""


def make_android_single(
    raw_name: str,
    badge: str,
    headline_html: str,
    subline: str,
    bg_class: str = "bg-noted",
    headline_class: str = "",
    badge_class: str = "",
    subline_class: str = "",
) -> str:
    img = file_uri(RAW_DIR / "android" / raw_name)
    css = BASE_CSS.replace("__W__", str(PLAY_W)).replace("__H__", str(PLAY_H))
    return f"""<!DOCTYPE html>
<html lang="fr"><head><meta charset="UTF-8"><style>{css}</style></head>
<body class="{bg_class}">
  <div class="canvas" style="padding: 68px 48px 0;">
    <div class="badge-row {badge_class}" style="font-size:21px; padding:9px 20px;"><span class="badge-dot" style="width:11px;height:11px;"></span>{badge}</div>
    <h1 class="headline {headline_class}" style="font-size: 66px; margin-top: 26px;">{headline_html}</h1>
    <p class="subline {subline_class}" style="font-size: 25px; margin-top: 16px; max-width: 880px;">{subline}</p>
    <div class="android-frame" style="width: 650px; height: 1410px; margin-top: 42px;">
      <img class="android-screen" src="{img}" alt="" />
    </div>
  </div>
</body></html>"""


def make_play_feature_graphic() -> str:
    left_img = file_uri(RAW_DIR / "android" / "accueil-noted.png")
    right_img = file_uri(RAW_DIR / "android" / "notes-matiere-neonbleu.png")
    logo_img = file_uri(ROOT / "iosApp" / "notED" / "Assets.xcassets" / "AppIcon.appiconset" / "AppIcon.png")
    css = BASE_CSS.replace("__W__", str(FEATURE_W)).replace("__H__", str(FEATURE_H))
    return f"""<!DOCTYPE html>
<html lang="fr"><head><meta charset="UTF-8"><style>{css}</style></head>
<body class="bg-noted">
  <div style="width:100%; height:100%; display:flex; align-items:center; justify-content:space-between; padding: 0 58px 0 64px; position:relative; overflow:hidden;">
    <div style="max-width: 520px; display:flex; flex-direction:column; align-items:flex-start; gap: 16px; z-index:2;">
      <div style="display:flex; align-items:center; gap: 16px;">
        <img src="{logo_img}" style="width:74px; height:74px; border-radius:18px; box-shadow: 0 10px 24px rgba(15,23,42,0.14);" alt="" />
        <div style="font-size:56px; font-weight:800; letter-spacing:-2px; color:#1E293B;">not<span style="color:#DC2626;">ED</span></div>
      </div>
      <div class="headline" style="font-size:36px; text-align:left; line-height:1.18;">EcoleDirecte, enfin <span class="accent-under">clair</span><br>&amp; sans publicité.</div>
      <div style="display:flex; gap:10px; flex-wrap:wrap; margin-top:4px;">
        <span style="padding:7px 14px; border-radius:999px; background:rgba(22,163,74,0.13); color:#14532D; font-weight:700; font-size:15px;">✓ Notes &amp; EdT gratuits</span>
        <span style="padding:7px 14px; border-radius:999px; background:rgba(30,58,138,0.10); color:#1E3A8A; font-weight:700; font-size:15px;">✓ 8 thèmes</span>
        <span style="padding:7px 14px; border-radius:999px; background:rgba(220,38,38,0.10); color:#991B1B; font-weight:700; font-size:15px;">✓ Zéro pub</span>
      </div>
    </div>
    <div style="position:relative; width:380px; height:500px; flex:0 0 auto;">
      <div class="android-frame" style="position:absolute; right:-16px; top:70px; width:220px; height:470px; border-radius:30px; padding:7px; transform:rotate(8deg);">
        <img class="android-screen" style="border-radius:24px;" src="{right_img}" alt="" />
      </div>
      <div class="android-frame" style="position:absolute; left:0; top:38px; width:240px; height:510px; border-radius:32px; padding:8px; transform:rotate(-6deg); z-index:3;">
        <img class="android-screen" style="border-radius:25px;" src="{left_img}" alt="" />
      </div>
    </div>
  </div>
</body></html>"""


def make_ipad_single(
    raw_name: str,
    badge: str,
    headline_html: str,
    subline: str,
    bg_class: str = "bg-noted",
    headline_class: str = "",
    badge_class: str = "",
    subline_class: str = "",
) -> str:
    img = file_uri(RAW_DIR / "ipad" / raw_name)
    css = BASE_CSS.replace("__W__", str(IPAD_W)).replace("__H__", str(IPAD_H))
    return f"""<!DOCTYPE html>
<html lang="fr"><head><meta charset="UTF-8"><style>{css}</style></head>
<body class="{bg_class}">
  <div class="canvas" style="padding: 108px 90px 0;">
    <div class="badge-row {badge_class}" style="font-size:32px; padding:14px 30px;"><span class="badge-dot"></span>{badge}</div>
    <h1 class="headline {headline_class}" style="font-size: 112px; margin-top: 40px;">{headline_html}</h1>
    <p class="subline {subline_class}" style="font-size: 42px; margin-top: 24px; max-width: 1580px;">{subline}</p>
    <div class="ipad-frame" style="width: 1470px; height: 2090px; margin-top: 52px;">
      <img class="ipad-screen" src="{img}" alt="" />
    </div>
  </div>
</body></html>"""


def make_duo_single(
    raw_name: str,
    badge: str,
    headline_html: str,
    subline: str,
    bg_class: str = "bg-noted",
    headline_class: str = "",
    badge_class: str = "",
    subline_class: str = "",
) -> str:
    img = file_uri(RAW_DIR / "iphone-duo" / raw_name)
    css = BASE_CSS.replace("__W__", str(DUO_W)).replace("__H__", str(DUO_H))
    return f"""<!DOCTYPE html>
<html lang="fr"><head><meta charset="UTF-8"><style>{css}</style></head>
<body class="{bg_class}">
  <div class="canvas" style="padding: 68px 90px 0;">
    <div style="display:flex; align-items:center; justify-content:space-between; width: 2140px; gap: 40px;">
      <div style="display:flex; flex-direction:column; align-items:flex-start; gap: 14px;">
        <div class="badge-row {badge_class}" style="font-size:26px; padding:10px 24px;"><span class="badge-dot"></span>{badge}</div>
        <h1 class="headline {headline_class}" style="font-size: 86px; text-align:left; line-height:1.12;">{headline_html}</h1>
      </div>
      <p class="subline {subline_class}" style="font-size: 34px; text-align:right; max-width: 760px;">{subline}</p>
    </div>
    <div class="duo-frame" style="width: 2140px; height: 1506px; margin-top: 46px;">
      <img class="duo-screen" src="{img}" alt="" />
    </div>
  </div>
</body></html>"""


def make_mac_slide() -> str:
    img = file_uri(RAW_DIR / "mac" / "notes-shadow.png")
    css = BASE_CSS.replace("__W__", str(MAC_W)).replace("__H__", str(MAC_H))
    return f"""<!DOCTYPE html>
<html lang="fr"><head><meta charset="UTF-8"><style>{css}</style></head>
<body class="bg-noted">
  <div style="width:100%; height:100%; display:flex; align-items:center; justify-content:space-between; padding: 64px 96px 64px 140px; gap: 56px;">
    <div style="flex: 1; max-width: 720px; display:flex; flex-direction:column; align-items:flex-start; gap: 28px;">
      <div class="badge-row" style="font-size:24px; padding:10px 22px;"><span class="badge-dot"></span>Mac · Apple Silicon</div>
      <h1 class="headline" style="font-size: 86px; text-align:left;">Aussi fluide sur <span class="accent-loop">Mac</span>.</h1>
      <p class="subline" style="font-size: 32px; text-align:left;">Retrouve tes notes, ton EdT, tes devoirs et tes messages sur grand écran, dans le thème de ton choix.</p>
      <div style="display:flex; gap:14px; flex-wrap:wrap; margin-top:6px;">
        <span style="padding:10px 20px; border-radius:999px; background:rgba(22,163,74,0.12); color:#14532D; font-weight:700; font-size:22px;">✓ Zéro pub</span>
        <span style="padding:10px 20px; border-radius:999px; background:rgba(30,58,138,0.10); color:#1E3A8A; font-weight:700; font-size:22px;">✓ 100 % local</span>
      </div>
    </div>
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


def clean_dir(path: Path) -> None:
    if path.exists():
        for p in path.glob("*.png"):
            p.unlink()
    path.mkdir(parents=True, exist_ok=True)


def main() -> None:
    if not Path(CHROME).exists():
        raise SystemExit(f"Google Chrome introuvable : {CHROME}")

    iphone_out = APP_STORE_DIR / "iphone"
    ipad_out = APP_STORE_DIR / "ipad"
    mac_out = APP_STORE_DIR / "mac"
    clean_dir(iphone_out)
    clean_dir(ipad_out)
    clean_dir(mac_out)
    clean_dir(PLAY_STORE_DIR)
    DOCS_SHOTS_DIR.mkdir(parents=True, exist_ok=True)

    with tempfile.TemporaryDirectory() as td:
        tmp = Path(td)

        print("Génération des mockups iPhone App Store (10 slots · 1320×2868)…")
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
                    "Devoirs &amp; Contenu",
                    'Devoirs suivis &amp;<br><span class="accent-under">contrôles repérés</span>.',
                    "Badges New, coche Fait / Non fait et contenu de cours séparé.",
                ),
            ),
            (
                "03-notes-moyennes-noted.png",
                make_iphone_single(
                    "notes-moyennes-noted.png",
                    "Notes &amp; Moyennes",
                    'Radar &amp; moyennes<br>ultra <span class="accent-loop">lisibles</span>.',
                    "Chaque matière située face à la classe (min, moyenne, max).",
                ),
            ),
            (
                "04-notes-matiere-noted.png",
                make_iphone_single(
                    "notes-matiere-noted.png",
                    "Courbe dynamique",
                    'Des graphiques<br><span class="accent-under">intuitifs</span> &amp; vivants.',
                    "Courbe d’évolution interactive synchronisée avec tes évaluations.",
                ),
            ),
            (
                "05-simulation-noted.png",
                make_iphone_single(
                    "accueil-etsi-noted.png",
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
                    "Glissement jour par jour, salles propres et alertes New.",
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
                "08-reglages-iosclair.png",
                make_iphone_single(
                    "reglages-iosclair.png",
                    "Sur mesure",
                    'Simple, clair &amp;<br><span class="accent-red-clean">personnalisable</span>.',
                    "Thèmes, matières, périodes et formulaire Bug ou idée anonyme.",
                    bg_class="bg-native-light",
                    headline_class="sf",
                    badge_class="apple",
                ),
            ),
            (
                "09-neonbleu-notes.png",
                make_iphone_single(
                    "notes-matiere-neonbleu.png",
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
                    "notes-matiere-surligneur.png",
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

        # Capture brute Pack PRO pour la validation App Store Connect de `noted_pro_lifetime`
        shutil.copy2(RAW_DIR / "iphone" / "packpro-iosclair.png", APP_STORE_DIR / "pack-pro-validation.png")
        print(f"  ✓ {(APP_STORE_DIR / 'pack-pro-validation.png').relative_to(ROOT)} (capture validation IAP)")

        # Extras web
        web_only_iphone = [
            ("themes-multi.png", make_iphone_fan()),
            (
                "packpro-iosclair.png",
                make_iphone_single(
                    "packpro-iosclair.png",
                    "Pack PRO · 3,99 € à vie",
                    '30 jours <span class="accent-red-clean">offerts</span>,<br>sans abonnement.',
                    "Notes &amp; EdT gratuits à vie · Paiement unique sans CB requise.",
                    bg_class="bg-native-light",
                    headline_class="sf",
                    badge_class="apple",
                ),
            ),
        ]
        for fname, html in web_only_iphone:
            render_html(html, IPHONE_W, IPHONE_H, tmp / fname, tmp)

        print("Génération des mockups iPad App Store (6 slots · 2064×2752)…")
        ipad_slides = [
            (
                "01-ipad-accueil-noted.png",
                make_ipad_single(
                    "accueil-noted.png",
                    "iPad · Accueil",
                    'Tout EcoleDirecte<br>sur <span class="accent-loop">grand écran</span>.',
                    "Tableau de bord aéré pensé pour les élèves et les parents.",
                ),
            ),
            (
                "02-ipad-notes-surligneur.png",
                make_ipad_single(
                    "notes-surligneur.png",
                    "iPad · Notes (Surligneur)",
                    'Courbe, radar &amp; notes<br><span class="accent-hl">côte à côte</span>.',
                    "Affichage 2 colonnes adaptatif dans ton thème préféré.",
                    bg_class="bg-surligneur",
                    headline_class="chalk",
                    badge_class="green",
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
                    "edt-noted.png",
                    "iPad · EdT",
                    'Une semaine claire,<br>en <span class="accent-loop">Sem. A / B</span>.',
                    "Navigation instantanée et détection des cours annulés ou modifiés.",
                ),
            ),
            (
                "05-ipad-messages-iosclair.png",
                make_ipad_single(
                    "messages-iosclair.png",
                    "iPad · Messages",
                    'Messagerie lisible &amp;<br><span class="accent-red-clean">dossiers rangés</span>.',
                    "Compteurs par dossier, non-lus en évidence et pièces jointes natives.",
                    bg_class="bg-native-light",
                    headline_class="sf",
                    badge_class="apple",
                ),
            ),
            (
                "06-ipad-accueil-message-neonbleu.png",
                make_ipad_single(
                    "accueil-message-neonbleu.png",
                    "iPad · Lecture rapide",
                    'Lis tes messages<br>en <span class="accent-cyan">un instant</span>.',
                    "Fenêtre épurée et contrastes soignés en thème Néon Bleu.",
                    bg_class="bg-neonbleu",
                    headline_class="neon",
                    badge_class="cyan",
                    subline_class="light",
                ),
            ),
        ]
        for fname, html in ipad_slides:
            render_html(html, IPAD_W, IPAD_H, ipad_out / fname, tmp)

        print("Génération des mockups Mac (1920×1280)…")
        render_html(make_mac_slide(), MAC_W, MAC_H, mac_out / "mac-notes-shadow.png", tmp)

        print("Génération des mockups iPhone Duo (8 slots · 2853×2007)…")
        duo_out = APP_STORE_DIR / "iphone-duo"
        clean_dir(duo_out)
        duo_slides = [
            (
                "01-duo-accueil-noted.png",
                make_duo_single(
                    "accueil-deplie-noted.png",
                    "iPhone Duo · Accueil",
                    'Tout ton quotidien, <span class="accent-loop">déplié</span>.',
                    "Tableau de bord pensé pour le double écran intérieur.",
                ),
            ),
            (
                "02-duo-notes-matiere-noted.png",
                make_duo_single(
                    "notes-matiere-deplie-noted.png",
                    "iPhone Duo · Notes",
                    'Radar, courbe &amp; notes <span class="accent-under">côte à côte</span>.',
                    "Navigation instantanée entre tes matières et leurs évaluations.",
                ),
            ),
            (
                "03-duo-notes-moyennes-noted.png",
                make_duo_single(
                    "notes-moyennes-deplie-noted.png",
                    "iPhone Duo · Moyennes",
                    'Vue d’ensemble <span class="accent-loop">ultra claire</span>.',
                    "Chaque matière située face à la classe (min, moyenne, max).",
                ),
            ),
            (
                "04-duo-devoirs-noted.png",
                make_duo_single(
                    "devoirs-deplie-noted.png",
                    "iPhone Duo · Devoirs",
                    'Devoirs &amp; <span class="accent-under">contrôles repérés</span>.',
                    "Badges New, coche Fait / Non fait et contenu de cours séparé.",
                ),
            ),
            (
                "05-duo-notes-surligneur.png",
                make_duo_single(
                    "notes-matiere-deplie-surligneur.png",
                    "iPhone Duo · Surligneur",
                    'Style <span class="accent-hl">Stabilo</span> sur grand écran.',
                    "Coups de surligneur biseautés et papier ligné fin.",
                    bg_class="bg-surligneur",
                    headline_class="chalk",
                    badge_class="green",
                ),
            ),
            (
                "06-duo-notes-neonbleu.png",
                make_duo_single(
                    "notes-matiere-deplie-neonbleu.png",
                    "iPhone Duo · Néon Bleu",
                    'Ambiance <span class="accent-cyan">Néon Bleu</span>.',
                    "Contrastes lumineux et lecture reposante le soir.",
                    bg_class="bg-neonbleu",
                    headline_class="neon",
                    badge_class="cyan",
                    subline_class="light",
                ),
            ),
            (
                "07-duo-notes-shadow.png",
                make_duo_single(
                    "notes-matiere-deplie-shadow.png",
                    "iPhone Duo · Shadow",
                    'Élégance <span class="accent-cyan" style="color:#CBD5E1;text-shadow:none;">Shadow</span>.',
                    "Profondeur subtile et contrastes apaisés pour la lecture.",
                    bg_class="bg-shadow",
                    headline_class="shadow",
                    badge_class="shadow",
                    subline_class="shadow",
                ),
            ),
            (
                "08-duo-notes-iosclair.png",
                make_duo_single(
                    "notes-matiere-deplie-iosclair.png",
                    "iPhone Duo · iOS (Clair)",
                    '<span class="accent-red-clean">Natif</span>, épuré &amp; familier.',
                    "Tout le confort Liquid Glass sur grand écran déplié.",
                    bg_class="bg-native-light",
                    headline_class="sf",
                    badge_class="apple",
                ),
            ),
        ]
        for fname, html in duo_slides:
            render_html(html, DUO_W, DUO_H, duo_out / fname, tmp, strip_alpha=True)

        print("Génération des mockups Android Google Play (8 slots · 1080×1920 9:16 + Feature Graphic 1024×500)…")
        android_slides = [
            (
                "01-android-accueil-noted.png",
                make_android_single(
                    "accueil-noted.png",
                    "notED · Android",
                    'Tout ton quotidien,<br>en un <span class="accent-loop">coup d’œil</span>.',
                    "Devoirs, moyennes, dernières notes et messages réunis.",
                ),
            ),
            (
                "02-android-notes-moyennes.png",
                make_android_single(
                    "notes-moyennes-noted.png",
                    "Notes &amp; Moyennes",
                    'Radar &amp; moyennes<br>ultra <span class="accent-loop">lisibles</span>.',
                    "Chaque matière située face à la classe (min, moy., max).",
                ),
            ),
            (
                "03-android-notes-matiere.png",
                make_android_single(
                    "notes-matiere-noted.png",
                    "Courbe dynamique",
                    'Des graphiques<br><span class="accent-under">intuitifs</span> &amp; vivants.',
                    "Courbe interactive synchronisée avec tes évaluations.",
                ),
            ),
            (
                "04-android-devoirs-noted.png",
                make_android_single(
                    "devoirs-noted.png",
                    "Devoirs &amp; Contenu",
                    'Devoirs suivis &amp;<br><span class="accent-under">contrôles repérés</span>.',
                    "Badges New, Fait / Non fait et contenu de cours séparé.",
                ),
            ),
            (
                "05-android-edt-noted.png",
                make_android_single(
                    "edt-noted.png",
                    "Emploi du temps",
                    'Toujours à jour,<br>en <span class="accent-under">Sem. A / B</span>.',
                    "Navigation fluide, salles propres et alertes New.",
                ),
            ),
            (
                "06-android-etsi-noted.png",
                make_android_single(
                    "accueil-etsi-noted.png",
                    "Simulateur",
                    '<span class="accent-loop">Et si…</span> ta note<br>changeait tout ?',
                    "Simule / 5, / 10 ou / 20 et calcule l’objectif.",
                ),
            ),
            (
                "07-android-messages-neonrose.png",
                make_android_single(
                    "messages-neonrose.png",
                    "Thème Néon Rose",
                    'Messages clairs,<br>style <span class="accent-pink">Néon Rose</span>.',
                    "Dossiers, fils de réponses et pièces jointes natives.",
                    bg_class="bg-neonrose",
                    headline_class="pink",
                    badge_class="pink",
                    subline_class="pinklight",
                ),
            ),
            (
                "08-android-notes-surligneur.png",
                make_android_single(
                    "notes-matiere-surligneur.png",
                    "Thème Surligneur",
                    'Style <span class="accent-hl">Stabilo</span>,<br>papier ligné fin.',
                    "8 thèmes soignés, du cahier classique au mode sombre.",
                    bg_class="bg-surligneur",
                    headline_class="chalk",
                    badge_class="green",
                ),
            ),
        ]
        for fname, html in android_slides:
            render_html(html, PLAY_W, PLAY_H, PLAY_STORE_DIR / fname, tmp, strip_alpha=True)

        render_html(make_play_feature_graphic(), FEATURE_W, FEATURE_H, PLAY_STORE_DIR / "feature-graphic-1024x500.png", tmp, strip_alpha=True)

        print("Export des versions web optimisées vers docs/screenshots/…")
        clean_dir(DOCS_SHOTS_DIR)
        web_exports = [
            (iphone_out / "01-accueil-noted.png", DOCS_SHOTS_DIR / "iphone-accueil.png", 660),
            (iphone_out / "02-devoirs-noted.png", DOCS_SHOTS_DIR / "iphone-devoirs.png", 660),
            (iphone_out / "03-notes-moyennes-noted.png", DOCS_SHOTS_DIR / "iphone-notes.png", 660),
            (iphone_out / "04-notes-matiere-noted.png", DOCS_SHOTS_DIR / "iphone-graphiques.png", 660),
            (iphone_out / "05-simulation-noted.png", DOCS_SHOTS_DIR / "iphone-simulation.png", 660),
            (iphone_out / "06-edt-noted.png", DOCS_SHOTS_DIR / "iphone-edt.png", 660),
            (iphone_out / "07-messages-noted.png", DOCS_SHOTS_DIR / "iphone-messages.png", 660),
            (iphone_out / "08-reglages-iosclair.png", DOCS_SHOTS_DIR / "iphone-reglages.png", 660),
            (iphone_out / "09-neonbleu-notes.png", DOCS_SHOTS_DIR / "iphone-neonbleu.png", 660),
            (iphone_out / "10-surligneur-notes.png", DOCS_SHOTS_DIR / "iphone-surligneur.png", 660),
            (tmp / "themes-multi.png", DOCS_SHOTS_DIR / "iphone-themes.png", 660),
            (tmp / "packpro-iosclair.png", DOCS_SHOTS_DIR / "iphone-packpro.png", 660),
            (ipad_out / "01-ipad-accueil-noted.png", DOCS_SHOTS_DIR / "ipad-accueil.png", 900),
            (ipad_out / "02-ipad-notes-surligneur.png", DOCS_SHOTS_DIR / "ipad-notes.png", 900),
            (ipad_out / "03-ipad-devoirs-noted.png", DOCS_SHOTS_DIR / "ipad-devoirs.png", 900),
            (ipad_out / "04-ipad-edt-noted.png", DOCS_SHOTS_DIR / "ipad-edt.png", 900),
            (mac_out / "mac-notes-shadow.png", DOCS_SHOTS_DIR / "mac-notes.png", 1200),
        ]
        for src, dst, w in web_exports:
            resize_png(src, dst, w)

    print("\nTerminé ! Mockups prêts dans assets/app-store-screenshots/, assets/play-store-screenshots/ et docs/screenshots/.")


if __name__ == "__main__":
    main()

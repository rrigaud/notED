#!/usr/bin/env python3
"""
Génère les mockups TRANSPARENTS (cadre seul, sans fond ni texte incrusté)
pour le site vitrine GitHub Pages (`docs/screenshots/frames/`) et le README.

Usage :
    python3 tools/generate_web_frames.py
"""
import shutil
import subprocess
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RAW = ROOT / "assets" / "screenshots-raw"
OUT = ROOT / "docs" / "screenshots" / "frames"
CHROME = "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"

FRAME_CSS = """
* { box-sizing: border-box; margin: 0; padding: 0; }
html, body {
  width: __W__px; height: __H__px;
  background: transparent;
  overflow: hidden;
  display: flex; align-items: center; justify-content: center;
}
.iphone {
  width: __IW__px; height: __IH__px;
  border-radius: 92px; padding: 18px;
  background: linear-gradient(145deg, #2C2C30 0%, #09090B 50%, #1F2937 100%);
  box-shadow: inset 0 0 0 3px rgba(255,255,255,0.18);
}
.iphone img {
  width: 100%; height: 100%;
  border-radius: 76px; display: block; object-fit: cover; object-position: top;
  background: #000;
}
.android {
  width: __IW__px; height: __IH__px;
  border-radius: 68px; padding: 16px;
  background: linear-gradient(145deg, #2C2C30 0%, #09090B 50%, #1F2937 100%);
  box-shadow: inset 0 0 0 3px rgba(255,255,255,0.18);
}
.android img {
  width: 100%; height: 100%;
  border-radius: 54px; display: block; object-fit: cover; object-position: top;
  background: #000;
}
.ipad {
  width: __IW__px; height: __IH__px;
  border-radius: 56px; padding: 26px;
  background: linear-gradient(145deg, #2C2C30 0%, #09090B 50%, #1F2937 100%);
  box-shadow: inset 0 0 0 3px rgba(255,255,255,0.16);
}
.ipad img {
  width: 100%; height: 100%;
  border-radius: 32px; display: block; object-fit: cover;
  background: #000;
}
.duo {
  width: __IW__px; height: __IH__px;
  border-radius: 52px; padding: 18px;
  background: linear-gradient(145deg, #2C2C30 0%, #09090B 50%, #1F2937 100%);
  box-shadow: inset 0 0 0 3px rgba(255,255,255,0.16);
}
.duo img {
  width: 100%; height: 100%;
  border-radius: 36px; display: block; object-fit: cover;
  background: #000;
}
"""


def render_frame(src: Path, dst: Path, kind: str, tmp: Path) -> None:
    if kind in ("iphone", "android"):
        w, h, iw, ih = 660, 1400, 650, 1384
    elif kind == "iphone-duo":
        w, h, iw, ih = 1280, 912, 1264, 896
    else:
        w, h, iw, ih = 960, 1380, 944, 1364

    css = (
        FRAME_CSS.replace("__W__", str(w))
        .replace("__H__", str(h))
        .replace("__IW__", str(iw))
        .replace("__IH__", str(ih))
    )
    html = f"""<!DOCTYPE html><html><head><meta charset="UTF-8"><style>{css}</style></head>
<body><div class="{'duo' if kind == 'iphone-duo' else kind}"><img src="{src.resolve().as_uri()}" alt="" /></div></body></html>"""
    html_file = tmp / (dst.stem + ".html")
    html_file.write_text(html, encoding="utf-8")

    subprocess.run(
        [
            CHROME,
            "--headless=new",
            "--disable-gpu",
            "--hide-scrollbars",
            "--default-background-color=00000000",
            "--force-device-scale-factor=1",
            "--allow-file-access-from-files",
            f"--window-size={w},{h}",
            f"--screenshot={dst}",
            html_file.resolve().as_uri(),
        ],
        check=True,
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
    )
    print(f"  ✓ {dst.relative_to(ROOT)} ({w}×{h}, transparent)")


def main() -> None:
    if OUT.exists():
        for p in OUT.glob("*.png"):
            p.unlink()
    OUT.mkdir(parents=True, exist_ok=True)

    items = [
        # Héros + Éventail 3 thèmes Notes (demande explicite)
        ("iphone", "accueil-noted.png", "iphone-accueil-noted.png"),
        ("iphone", "notes-matiere-noted.png", "iphone-notes-noted.png"),
        ("iphone", "notes-matiere-neonbleu.png", "iphone-notes-neonbleu.png"),
        ("iphone", "notes-matiere-surligneur.png", "iphone-notes-surligneur.png"),
        # Fonctionnalités principales
        ("iphone", "notes-moyennes-noted.png", "iphone-graphiques-noted.png"),
        ("iphone", "devoirs-noted.png", "iphone-devoirs-noted.png"),
        ("iphone", "edt-noted.png", "iphone-edt-noted.png"),
        ("iphone", "messages-noted.png", "iphone-messages-noted.png"),
        ("iphone", "accueil-etsi-noted.png", "iphone-simulation-noted.png"),
        ("iphone", "reglages-iosclair.png", "iphone-reglages.png"),
        # Nouveautés mises en avant
        ("iphone", "accueil-multicompte-shadow.png", "iphone-multicompte-shadow.png"),
        ("iphone", "messages-neonrose.png", "iphone-messages-neonrose.png"),
        ("iphone", "packpro-iosclair.png", "iphone-packpro.png"),
        ("iphone", "connexion-noted.png", "iphone-connexion-noted.png"),
        # iPad, iPhone Duo & Android
        ("ipad", "notes-surligneur.png", "ipad-notes-noted.png"),
        ("ipad", "edt-noted.png", "ipad-edt-noted.png"),
        ("iphone-duo", "notes-matiere-deplie-noted.png", "iphone-duo-notes-noted.png"),
        ("android", "accueil-noted.png", "android-accueil-noted.png"),
    ]
    with tempfile.TemporaryDirectory() as td:
        tmp = Path(td)
        for kind, raw_name, out_name in items:
            render_frame(RAW / kind / raw_name, OUT / out_name, kind, tmp)

    # Mac : déjà encadré avec son ombre native macOS !
    mac_dst = OUT / "mac-notes-shadow.png"
    shutil.copy2(RAW / "mac" / "notes-shadow.png", mac_dst)
    print(f"  ✓ {mac_dst.relative_to(ROOT)} (capture native copiée telle quelle)")


if __name__ == "__main__":
    main()

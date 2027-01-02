#!/usr/bin/env python3
"""
Die Geister des Geisterdorfs (3.3.11): die fünf Bewohner von Nebelgrund, wie sie einst waren – gemalt wie die Dorfbewohner
(tools/generate_villagers.py), dann bleich wie Nebel: alle Farben in ein kaltes Blauweiß (hell bleibt hell, dunkel wird tiefes
Blau), die Augen hohl mit einem hellen Funken, von den Knien abwärts (und am Saum des Gewands) verblassend. Das Modell zeichnet sie
ohnehin halb durchsichtig und leuchtend (client/renderer/GhostRenderer.java).

  * der Schultheiß – gekleidet wie ein reicher Händler (Mütze mit Feder, Geldbeutel), mit Bart
  * die Bäckerin – hohe Mütze, Schürze, Sommersprossen
  * der Schmied – Lederschürze, Vollbart
  * das Kind – ein Bauernkind mit Gugel (das Modell zeichnet es kleiner)
  * der Pfarrer – langes Gewand, grauer Bart

Schreibt textures/entity/ghost/village_ghost_<rolle>.png (128x64).

Aufruf (aus dem Projektordner):
    python3 tools/ghost_textures.py            # schreibt die fünf Texturen
    python3 tools/ghost_textures.py --preview  # zusätzlich eine Vorschau (Vorder- und Rückansicht)
"""
from __future__ import annotations

import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import generate_soldiers as gs  # noqa: E402
import generate_villagers as gv  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures" / "entity" / "ghost"
SCRATCH = Path("/tmp/claude-0/-home-claude/50786bb5-6cc3-5907-a25e-13bee43305bb/scratchpad")

DEEP = (52, 78, 118)      # die dunkelsten Stellen: tiefes Nachtblau
PALE = (232, 244, 255)    # die hellsten: Nebelweiß
SPARK = (210, 255, 255)   # der Funke in den Augen
HOLLOW = (24, 34, 58)     # die Augenhöhlen

# die fünf Geister: (Name, Maler, Gesicht, Frau?)
ROLES = [
    ("mayor", gv.merchant, ("tan", "black", "brown", "beard"), False),
    ("baker", gv.baker, ("light", "red", "green", "freckles"), True),
    ("smith", gv.armorer, ("medium", "black", "brown", "fullbeard"), False),
    ("child", gv.peasant, ("light", "blond", "blue", "plain", 1), False),
    ("priest", gv.scribe, ("light", "gray", "gray", "beard"), False),
]

# die Lappen des Gewands (vorn und hinten) im Bild der Bürger
gs.PARTS.update({"flap_front": (64, 42, 9, 7, 1), "flap_back": (64, 52, 9, 7, 1)})


def lerp(a: tuple, b: tuple, t: float) -> tuple:
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def ghostly(img: Image.Image) -> Image.Image:
    """Alle Farben nach ihrer Helligkeit in kaltes Blauweiß; die Durchsicht bleibt."""
    out = img.copy()
    px = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            lum = (0.3 * r + 0.59 * g + 0.11 * b) / 255.0
            t = min(1.0, 0.18 + 0.95 * lum ** 0.8)
            px[x, y] = (*lerp(DEEP, PALE, t), a)
    return out


def eyes(img: Image.Image):
    """Die Augen (Zeile 4 des Gesichts): außen hohl, innen ein heller Funke."""
    px = img.load()
    x0, y0, _, _ = gs.face_rect("head", "front")
    for dx, c in ((1, HOLLOW), (2, SPARK), (5, SPARK), (6, HOLLOW)):
        px[x0 + dx, y0 + 4] = (*c, 255)


def fade(img: Image.Image, part: str, start: int, faces=("right", "front", "left", "back"), floor: float = 0.12):
    """Von Zeile {start} an nach unten verblassend (bis {floor}); die Unterseite ganz durchsichtig."""
    px = img.load()
    for face in faces:
        x0, y0, w, h = gs.face_rect(part, face)
        for y in range(start, h):
            k = max(floor, 1.0 - (y - start + 1) / (h - start + 1) * (1.0 - floor))
            for x in range(w):
                r, g, b, a = px[x0 + x, y0 + y]
                px[x0 + x, y0 + y] = (r, g, b, round(a * k))
    bx, by, bw, bh = gs.face_rect(part, "bottom")
    for y in range(bh):
        for x in range(bw):
            r, g, b, _ = px[bx + x, by + y]
            px[bx + x, by + y] = (r, g, b, 0)


def ghost(painter, look, feminine: bool) -> Image.Image:
    img = ghostly(painter(look, feminine).img)
    eyes(img)
    for leg in ("rleg", "lleg", "rpants", "lpants"):
        fade(img, leg, 3)
    for flap in ("flap_front", "flap_back"):
        fade(img, flap, 2, faces=("front", "back", "right", "left"), floor=0.2)
    return img


def all_ghosts() -> dict[str, Image.Image]:
    return {name: ghost(painter, look, feminine) for name, painter, look, feminine in ROLES}


def main():
    ghosts = all_ghosts()
    TEX.mkdir(parents=True, exist_ok=True)
    for name, img in ghosts.items():
        img.save(TEX / f"village_ghost_{name}.png")
    print(f"{len(ghosts)} Geister-Texturen geschrieben")
    if "--preview" in sys.argv:
        scale = 8
        sheet = Image.new("RGBA", (len(ghosts) * 36 * scale, 34 * scale), (28, 34, 52, 255))
        for i, img in enumerate(ghosts.values()):
            for j, back in enumerate((False, True)):
                v = gs.front_view(img, back).resize((16 * scale, 32 * scale), Image.NEAREST)
                sheet.alpha_composite(v, (i * 36 * scale + j * 17 * scale, 4))
        sheet.save(SCRATCH / "ghost_preview.png")
        print("Vorschau:", SCRATCH / "ghost_preview.png")


if __name__ == "__main__":
    main()

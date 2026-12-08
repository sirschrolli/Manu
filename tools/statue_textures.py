#!/usr/bin/env python3
"""
Die Steinbilder in der Zisterne des Basilisken (3.4.0): Leute, die seinem Blick begegnet sind – gemalt wie die Dorfbewohner
(tools/generate_villagers.py), dann zu Stein: alle Farben nach ihrer Helligkeit in Steingrau (hell bleibt hell, dunkel wird zur Fuge),
ein feines Korn wie gehauener Stein, Risse über Kopf, Rumpf und Glieder, hier und da gelbgrüne Flechten; die Augen leer.

  * der Wanderer mit der Kiepe
  * der Jäger mit Federhut und Köcher
  * der Gelehrte im langen Gewand
  * die Archäologin mit Tropenhelm und Tasche
  * die Schäferin mit dem Filzhut

Schreibt textures/entity/statue/stone_statue_<name>.png (128x64; welche Teile des Modells jeder trägt, steht in
client/renderer/StatueRenderer.java).

Aufruf (aus dem Projektordner):
    python3 tools/statue_textures.py            # schreibt die fünf Texturen
    python3 tools/statue_textures.py --preview  # zusätzlich eine Vorschau (Vorder- und Rückansicht)
"""
from __future__ import annotations

import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import generate_soldiers as gs  # noqa: E402
import generate_villagers as gv  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures" / "entity" / "statue"
SCRATCH = Path("/tmp/claude-0/-home-claude/50786bb5-6cc3-5907-a25e-13bee43305bb/scratchpad")

DARK = (40, 40, 38)        # die Fugen und tiefen Falten
LIGHT = (200, 198, 188)    # die hellsten Flächen
LICHEN = [(132, 138, 76), (158, 160, 92), (112, 118, 66)]

# die Steinbilder: (Name, Maler, Gesicht, Frau?)
LOOKS = [
    ("wanderer", gv.traveler, ("tan", "gray", "brown", "fullbeard"), False),
    ("hunter", gv.fletcher, ("light", "brown", "green", "mustache"), False),
    ("scholar", gv.scribe, ("light", "gray", "gray", "beard"), False),
    ("archaeologist", gv.archaeologist, ("light", "chestnut", "green", "woman"), True),
    ("shepherd", gv.shepherd, ("tan", "chestnut", "hazel", "woman"), True),
]

# die Lappen des Gewands (vorn und hinten) im Bild der Bürger
gs.PARTS.update({"flap_front": (64, 42, 9, 7, 1), "flap_back": (64, 52, 9, 7, 1)})

# wo Risse laufen dürfen: (Teil, Fläche, Zahl)
CRACKS = [("head", "front", 1), ("head", "left", 1), ("body", "front", 2), ("body", "back", 2), ("rarm", "front", 1),
          ("larm", "front", 1), ("rleg", "front", 1), ("lleg", "back", 1), ("jacket", "front", 1), ("hat", "right", 1)]


def lerp(a: tuple, b: tuple, t: float) -> tuple:
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def stony(img: Image.Image, seed: str) -> Image.Image:
    """Alle Farben nach ihrer Helligkeit in Steingrau, mit feinem Korn; die Durchsicht bleibt."""
    out = img.copy()
    px = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            lum = (0.3 * r + 0.59 * g + 0.11 * b) / 255.0
            t = 0.1 + 0.92 * lum ** 0.78 + (gs.h01(seed, x, y, "korn") - 0.5) * 0.08
            px[x, y] = (*lerp(DARK, LIGHT, max(0.0, min(1.0, t))), a)
    return out


def blank_eyes(img: Image.Image):
    """Die Augen (Zeile 4 des Gesichts) werden leerer Stein wie das Gesicht ringsum."""
    px = img.load()
    x0, y0, _, _ = gs.face_rect("head", "front")
    ref = px[x0 + 3, y0 + 5]
    for dx in (1, 2, 5, 6):
        r, g, b, a = ref
        px[x0 + dx, y0 + 4] = (min(255, r + 10), min(255, g + 10), min(255, b + 9), 255)


def cracks(img: Image.Image, seed: str):
    """Feine dunkle Risse, die über eine Fläche laufen (mit Haken nach links und rechts)."""
    px = img.load()
    for part, face, count in CRACKS:
        x0, y0, w, h = gs.face_rect(part, face)
        for k in range(count):
            x = x0 + int(gs.h01(seed, part, face, k, "x") * w)
            y = y0
            length = 3 + int(gs.h01(seed, part, face, k, "len") * (h - 2))
            for step in range(length):
                if not (x0 <= x < x0 + w and y0 <= y < y0 + h):
                    break
                r, g, b, a = px[x, y]
                if a > 0:
                    px[x, y] = (round(r * 0.55), round(g * 0.55), round(b * 0.55), a)
                turn = gs.h01(seed, part, face, k, step, "turn")
                if turn < 0.25:
                    x -= 1
                elif turn > 0.75:
                    x += 1
                y += 1


def lichen(img: Image.Image, seed: str):
    """Hier und da gelbgrüne Flechten (vor allem oben auf Kopf und Schultern)."""
    px = img.load()
    for part, face, chance in (("head", "top", 0.22), ("hat", "top", 0.2), ("body", "top", 0.3), ("rarm", "top", 0.35),
                               ("larm", "top", 0.35), ("body", "back", 0.05), ("head", "back", 0.08)):
        x0, y0, w, h = gs.face_rect(part, face)
        for y in range(h):
            for x in range(w):
                r, g, b, a = px[x0 + x, y0 + y]
                if a == 0 or gs.h01(seed, part, face, x, y, "flechte") > chance:
                    continue
                c = LICHEN[int(gs.h01(seed, x, y, "farbe") * len(LICHEN))]
                px[x0 + x, y0 + y] = (*lerp((r, g, b), c, 0.7), a)


def statue(name: str, painter, look, feminine: bool) -> Image.Image:
    img = stony(painter(look, feminine).img, name)
    blank_eyes(img)
    cracks(img, name)
    lichen(img, name)
    return img


def all_statues() -> dict[str, Image.Image]:
    return {name: statue(name, painter, look, feminine) for name, painter, look, feminine in LOOKS}


def main():
    statues = all_statues()
    TEX.mkdir(parents=True, exist_ok=True)
    for name, img in statues.items():
        img.save(TEX / f"stone_statue_{name}.png")
    print(f"{len(statues)} Steinbild-Texturen geschrieben")
    if "--preview" in sys.argv:
        scale = 8
        sheet = Image.new("RGBA", (len(statues) * 36 * scale, 34 * scale), (40, 44, 40, 255))
        for i, img in enumerate(statues.values()):
            for j, back in enumerate((False, True)):
                v = gs.front_view(img, back).resize((16 * scale, 32 * scale), Image.NEAREST)
                sheet.alpha_composite(v, (i * 36 * scale + j * 17 * scale, 4))
        sheet.save(SCRATCH / "statue_preview.png")
        print("Vorschau:", SCRATCH / "statue_preview.png")


if __name__ == "__main__":
    main()

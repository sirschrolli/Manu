#!/usr/bin/env python3
"""
Grafiken des Talentbaums (seit 3.6.2), im dunkelgoldenen Stil des Charakterfensters:

  gui/sprites/hero/tree/node_round_<zustand>   runde Fassung eines Knotens (28 x 28): locked (dunkles Eisen), open (Silber),
                                               full (Gold mit Glanz) – innen ein dunkles Feld für das Bild
  gui/sprites/hero/tree/node_crest_<zustand>   dieselben als achteckiges Wappen für die Meisterschaften
  gui/sprites/hero/tree/ring_round|ring_crest  nur der Ring in Grau (wird in der Farbe des Asts getönt: Punkte darin)
  gui/sprites/hero/tree/lock                   ein kleines Vorhängeschloss (7 x 9) für verschlossene Knoten

Aufruf:  python3 tools/talent_textures.py [vorschau.png]      Vorschau aller Bilder (achtfach)
         python3 tools/talent_textures.py --install          schreibt die Grafiken in die Mod (wie generate_textures.py)
"""
from __future__ import annotations

import math
import sys
from pathlib import Path
from typing import Callable

from PIL import Image

Color = tuple[int, int, int, int]
CLEAR: Color = (0, 0, 0, 0)
SIZE = 28


def hexc(value: str, alpha: int = 255) -> Color:
    value = value.lstrip("#")
    return int(value[0:2], 16), int(value[2:4], 16), int(value[4:6], 16), alpha


def mix(a: Color, b: Color, t: float) -> Color:
    t = max(0.0, min(1.0, t))
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(4))  # type: ignore[return-value]


def ramp3(colors: tuple[Color, Color, Color], t: float) -> Color:
    """Dunkel – Mitte – Hell; t von 0 (Schatten) bis 1 (Licht)."""
    dk, mid, hi = colors
    return mix(dk, mid, t * 2.0) if t < 0.5 else mix(mid, hi, (t - 0.5) * 2.0)


INK = hexc("0B0910")

# Ringe: (Schatten, Mitte, Licht)
IRON = (hexc("1E1A28"), hexc("3E3850"), hexc("6A6380"))
SILVER = (hexc("4A4560"), hexc("A7A2BC"), hexc("F2F0FA"))
GOLD = (hexc("7A5216"), hexc("E2B24A"), hexc("FFF0B0"))
GREY = (hexc("6A6A6A"), hexc("BDBDBD"), hexc("FFFFFF"))

# das Feld innen: oben etwas heller
FIELD_LOCKED = (hexc("0D0B13"), hexc("15121F"))
FIELD_OPEN = (hexc("2A2340"), hexc("15121F"))
FIELD_FULL = (hexc("3A2A1C"), hexc("1A1320"))


# =============================================================================================
# Formen
# =============================================================================================

def round_dist(x: float, y: float) -> float:
    """Abstand von der Mitte (Kreis)."""
    c = (SIZE - 1) / 2
    return math.hypot(x - c, y - c)


def crest_dist(x: float, y: float) -> float:
    """Abstand von der Mitte für ein Achteck (flache Seiten oben, unten, links, rechts)."""
    c = (SIZE - 1) / 2
    dx, dy = abs(x - c), abs(y - c)
    # Achteck: max aus Quadrat und um 45° gedrehtem Quadrat
    return max(dx, dy, (dx + dy) / math.sqrt(2) * 1.0824)


def node(shape: str, state: str, ring_only: bool = False) -> Image.Image:
    """
    Eine Fassung: ganz außen eine dunkle Kante, dann der Ring (von oben links beleuchtet, mit einer Fase), innen das dunkle Feld.
    {@code ring_only}: nur der Ring, grau (zum Tönen).
    """
    img = Image.new("RGBA", (SIZE, SIZE), CLEAR)
    px = img.load()
    dist = round_dist if shape == "round" else crest_dist
    r_out = SIZE / 2 - 0.5
    r_ink = r_out - 0.9
    r_in = r_ink - 3.2
    if ring_only:
        ring, field = GREY, None
    elif state == "locked":
        ring, field = IRON, FIELD_LOCKED
    elif state == "full":
        ring, field = GOLD, FIELD_FULL
    else:
        ring, field = SILVER, FIELD_OPEN
    c = (SIZE - 1) / 2
    for y in range(SIZE):
        for x in range(SIZE):
            d = dist(x, y)
            dx, dy = x - c, y - c
            if d > r_out:
                continue
            if d > r_ink:
                if not ring_only:
                    px[x, y] = INK
                continue
            if d > r_in:
                # der Ring: Licht von oben links, die äußere Hälfte heller als die innere (Fase)
                lit = 0.5 + 0.5 * (-dx - dy) / max(0.5, math.hypot(dx, dy)) * 0.8
                bevel = (d - r_in) / (r_ink - r_in)
                t = lit * 0.75 + bevel * 0.25
                if bevel < 0.3:
                    t = 1.0 - t  # die innere Kante liegt im Gegenlicht
                    t *= 0.7
                px[x, y] = ramp3(ring, t)
                continue
            if ring_only:
                continue
            # die dunkle Rinne zwischen Ring und Feld
            if d > r_in - 1.0:
                px[x, y] = INK
                continue
            top, bottom = field
            px[x, y] = mix(top, bottom, (y - (c - r_in)) / (2 * r_in))
    if not ring_only:
        # Glanzpunkte auf dem Ring
        hx, hy = round(c - (r_in + 1.6) * 0.62), round(c - (r_in + 1.6) * 0.62)
        glint = (255, 255, 255, 255) if state != "locked" else hexc("8A8299")
        px[hx, hy] = glint
        if state == "full":
            px[hx + 1, hy] = mix(glint, GOLD[2], 0.5)
            px[hx, hy + 1] = mix(glint, GOLD[2], 0.5)
            # vier kleine Nieten auf dem goldenen Ring (oben, unten, links, rechts)
            for (nx, ny) in ((c, c - r_in - 1.6), (c, c + r_in + 1.6), (c - r_in - 1.6, c), (c + r_in + 1.6, c)):
                ix, iy = round(nx), round(ny)
                if 0 <= ix < SIZE and 0 <= iy < SIZE:
                    px[ix, iy] = hexc("FFFBE6")
        elif state == "open" and shape == "crest":
            # das Wappen der Meisterschaft: ein Hauch Gold an den Ecken
            for (nx, ny) in ((c - r_in - 1.2, c - r_in - 1.2), (c + r_in + 1.2, c - r_in - 1.2)):
                ix, iy = round(nx + (1 if nx < c else -1)), round(ny + 1)
                if 0 <= ix < SIZE and 0 <= iy < SIZE and px[ix, iy][3] > 0:
                    px[ix, iy] = GOLD[1]
    return img


def lock() -> Image.Image:
    """Ein kleines Vorhängeschloss: Bügel aus Eisen, Körper aus dunklem Gold mit Schlüsselloch."""
    img = Image.new("RGBA", (7, 9), CLEAR)
    px = img.load()
    shackle = [".ooo.", "o...o", "o...o"]
    for y, row in enumerate(shackle):
        for x, ch in enumerate(row):
            if ch == "o":
                px[x + 1, y] = hexc("B8B2C8") if y == 0 or x == 0 else hexc("6E6880")
    for y in range(3, 9):
        for x in range(7):
            edge = x in (0, 6) or y in (3, 8)
            if edge:
                px[x, y] = INK
            else:
                t = (x + (y - 3)) / 9
                px[x, y] = mix(hexc("F2C65A"), hexc("8A5E1C"), t)
    px[3, 5] = INK
    px[3, 6] = INK
    return img


# =============================================================================================

def build(put: Callable[[str, Image.Image], None]) -> None:
    for shape in ("round", "crest"):
        for state in ("locked", "open", "full"):
            put(f"gui/sprites/hero/tree/node_{shape}_{state}", node(shape, state))
        put(f"gui/sprites/hero/tree/ring_{shape}", node(shape, "lit", ring_only=True))
    put("gui/sprites/hero/tree/lock", lock())


def preview(images: dict[str, Image.Image], target: Path) -> None:
    z = 8
    keys = sorted(images)
    sheet = Image.new("RGBA", (len(keys) * (SIZE * z + 12) + 12, SIZE * z + 24), (40, 36, 52, 255))
    for i, key in enumerate(keys):
        img = images[key]
        big = img.resize((img.width * z, img.height * z), Image.NEAREST)
        sheet.alpha_composite(big, (12 + i * (SIZE * z + 12), 12))
    sheet.save(target)


if __name__ == "__main__":
    images: dict[str, Image.Image] = {}
    build(lambda key, img: images.__setitem__(key, img))
    if "--install" in sys.argv:
        root = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures"
        for key, img in images.items():
            target = root / f"{key}.png"
            target.parent.mkdir(parents=True, exist_ok=True)
            img.save(target)
        print(len(images), "Grafiken des Talentbaums geschrieben")
    else:
        out = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("talent_preview.png")
        preview(images, out)
        print("Vorschau:", out)

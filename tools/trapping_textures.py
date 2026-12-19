#!/usr/bin/env python3
"""
Der Fallensteller (3.7.6): die Bilder der Schlinge und der Kastenfalle, des Fangs, der Fuchsfelle und der Fellteppiche.

  Schlinge          eine Schlaufe aus gedrehter Schnur (durchsichtig in der Mitte) und die Schnur selbst; als Gegenstand Pflock und Schlaufe
  Kastenfalle       das Drahtgitter (durchsichtig zwischen den Drähten), dunkles Eisen für Griff und Stange; die Köder: Karotte mit
                    Kraut, Beeren auf einem Blatt
  Fang              Fell (oben) und helles Fell (Bauch, Kinn, Schwanzspitze) für Feldhase, Schneehase, Wüstenhase, Rotfuchs, Silberfuchs,
                    Polarfuchs und Wüstenfuchs; dazu Schwarz für Nase und Augen und Rosa für das Innere der Ohren
  Fuchsfelle        vier ausgebreitete Felle von oben (Kopf oben, die Läufe zu den Ecken, der Schwanz unten), außen durchsichtig –
                    als Gegenstand und als Fellteppich

Aufruf (aus dem Projektordner):
    python3 tools/trapping_textures.py [VORSCHAU.png]     eine Vorschau (zehnfach, die Bilder nebeneinander)
    python3 tools/trapping_textures.py --install          schreibt die Grafiken in die Mod (wie generate_textures.py)
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path
from typing import Callable

from PIL import Image

CLEAR = (0, 0, 0, 0)

# ---------------------------------------------------------------------------------------------------------------- Fell des Fangs

# je Tier: Fell (Grundton, Licht, Schatten) und helles Fell (Grundton, Schatten); beim Silberfuchs silberne Spitzen im dunklen Fell
PREY = {
    "field_hare": {"fur": ((128, 100, 72), (156, 128, 96), (92, 70, 50)), "light": ((226, 214, 194), (196, 182, 160))},
    "snow_hare": {"fur": ((236, 236, 232), (250, 250, 248), (206, 208, 210)), "light": ((250, 250, 250), (222, 224, 226))},
    "desert_hare": {"fur": ((198, 162, 102), (222, 190, 130), (160, 124, 74)), "light": ((238, 224, 190), (214, 196, 160))},
    "red_fox": {"fur": ((206, 104, 38), (232, 136, 62), (164, 76, 26)), "light": ((242, 236, 224), (214, 204, 190))},
    "silver_fox": {"fur": ((52, 52, 58), (84, 84, 92), (34, 34, 40)), "light": ((228, 228, 232), (196, 196, 204)),
                   "tips": (198, 200, 210)},
    "arctic_fox": {"fur": ((234, 238, 242), (250, 251, 252), (204, 210, 218)), "light": ((251, 251, 252), (226, 228, 234))},
    "desert_fox": {"fur": ((222, 186, 128), (240, 210, 156), (186, 150, 96)), "light": ((246, 236, 212), (222, 208, 180))},
}


def fur(base: tuple, light: tuple, shade: tuple, seed: int, tips: tuple | None = None) -> Image.Image:
    """Fell: kurze Haarsträhnen (senkrecht, leicht versetzt) in drei Tönen, dazwischen feines Rauschen."""
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16), base + (255,))
    for x in range(16):
        for y in range(16):
            n = rnd.uniform(-0.06, 0.06)
            img.putpixel((x, y), tuple(max(0, min(255, round(c * (1 + n)))) for c in base) + (255,))
    for _ in range(26):
        x, y = rnd.randrange(16), rnd.randrange(16)
        color = light if rnd.random() < 0.5 else shade
        for dy in range(rnd.choice((2, 3))):
            img.putpixel((x, (y + dy) % 16), color + (255,))
    if tips:
        for _ in range(22):
            img.putpixel((rnd.randrange(16), rnd.randrange(16)), tips + (255,))
    return img


def plain(color: tuple, spread: float, seed: int) -> Image.Image:
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16), CLEAR)
    for x in range(16):
        for y in range(16):
            n = rnd.uniform(-spread, spread)
            img.putpixel((x, y), tuple(max(0, min(255, round(c * (1 + n)))) for c in color) + (255,))
    return img


# ---------------------------------------------------------------------------------------------------------------- Kastenfalle


def mesh() -> Image.Image:
    """Das Drahtgitter: alle vier Pixel ein Draht (waagrecht und senkrecht), an den Kreuzungen dunkler, oben links ein Glanz."""
    img = Image.new("RGBA", (16, 16), CLEAR)
    wire, glint, knot = (88, 90, 96, 255), (122, 126, 134, 255), (58, 60, 66, 255)
    for i in range(16):
        for line in (0, 4, 8, 12):
            img.putpixel((line, i), wire)
            img.putpixel((i, line), wire)
    for a in (0, 4, 8, 12):
        for b in (0, 4, 8, 12):
            img.putpixel((a, b), knot)
            img.putpixel((a + 1, b), glint)      # Glanz rechts neben jeder Kreuzung …
            img.putpixel((a, b + 1), glint)      # … und darunter
    return img


def iron() -> Image.Image:
    img = plain((70, 72, 78), 0.08, 11)
    for x in range(16):
        img.putpixel((x, 0), (110, 112, 120, 255))
        img.putpixel((x, 15), (44, 46, 50, 255))
    return img


def carrot() -> Image.Image:
    img = plain((232, 124, 30), 0.06, 21)
    for y in (3, 8, 12):
        for x in range(16):
            if (x + y) % 5 != 0:
                img.putpixel((x, y), (196, 96, 22, 255))
    return img


def greens() -> Image.Image:
    img = plain((84, 150, 52), 0.10, 22)
    for i in range(16):
        img.putpixel((i, i), (120, 186, 76, 255))
    return img


def berry() -> Image.Image:
    img = plain((198, 30, 44), 0.08, 23)
    for x, y in ((1, 1), (2, 1), (1, 2), (9, 3), (10, 3), (9, 4), (5, 9), (6, 9), (5, 10), (12, 12), (13, 12), (12, 13)):
        img.putpixel((x, y), (255, 150, 150, 255))
    return img


# ---------------------------------------------------------------------------------------------------------------- Schlinge


def cord() -> Image.Image:
    """Gedrehte Schnur: schräge Streifen in hellem und dunklem Hanf."""
    img = Image.new("RGBA", (16, 16), CLEAR)
    for x in range(16):
        for y in range(16):
            img.putpixel((x, y), (214, 196, 156, 255) if (x + y) % 4 < 2 else (172, 152, 112, 255))
    return img


def loop() -> Image.Image:
    """Die Schlaufe: ein Ring aus Schnur (zwei Pixel breit), innen und außen durchsichtig, oben der Knoten."""
    img = Image.new("RGBA", (16, 16), CLEAR)
    for x in range(16):
        for y in range(16):
            r = math.hypot(x - 7.5, y - 7.5)
            if 5.6 <= r <= 7.6:
                img.putpixel((x, y), (214, 196, 156, 255) if (x + y) % 4 < 2 else (168, 148, 108, 255))
    for x, y in ((6, 0), (7, 0), (8, 0), (9, 0), (7, 1), (8, 1), (6, 1), (9, 1)):
        img.putpixel((x, y), (140, 120, 84, 255))
    return img


SNARE_ICON = [
    "................",
    "...WW...........",
    "...sScccccc.....",
    "...sS.....c.....",
    "...sS...cCcCc...",
    "...sS..cC...Cc..",
    "...sS..c.....c..",
    "...sS..c.....C..",
    "...sS..Cc...cC..",
    "...sS...CcCcC...",
    "...sS...........",
    "...sS...........",
    "...sS...........",
    "...sS...........",
    "....S...........",
    "................",
]
SNARE_PALETTE = {"W": (220, 200, 160, 255), "s": (156, 116, 72, 255), "S": (104, 74, 44, 255), "c": (222, 204, 162, 255),
                 "C": (160, 138, 98, 255)}


# ---------------------------------------------------------------------------------------------------------------- Fuchsfelle

# Die Farben eines Fells: O Rand (dunkler Ton), F Fell, f Fell (Licht), s Fell (Schatten), L helles Fell, l helles Fell (Schatten),
# D dunkel (Läufe, Ohrspitzen), E die Augenlöcher, N die Nase
PELTS = {
    "fox": {"F": (206, 104, 38), "f": (232, 140, 66), "s": (160, 74, 26), "O": (118, 52, 20), "L": (242, 236, 224),
            "l": (208, 198, 182), "D": (52, 36, 28), "E": (40, 26, 20), "N": (30, 20, 16)},
    "silver_fox": {"F": (56, 56, 62), "f": (150, 152, 162), "s": (36, 36, 42), "O": (24, 24, 28), "L": (226, 226, 232),
                   "l": (186, 186, 196), "D": (22, 22, 26), "E": (12, 12, 14), "N": (10, 10, 12)},
    "arctic_fox": {"F": (234, 238, 242), "f": (252, 252, 253), "s": (200, 206, 216), "O": (160, 168, 180), "L": (252, 252, 252),
                   "l": (222, 226, 232), "D": (176, 182, 192), "E": (60, 62, 70), "N": (40, 40, 46)},
    "desert_fox": {"F": (222, 186, 128), "f": (242, 214, 162), "s": (182, 146, 92), "O": (138, 104, 62), "L": (246, 236, 212),
                   "l": (220, 204, 176), "D": (150, 112, 70), "E": (60, 42, 26), "N": (44, 30, 18)},
}

# das ausgebreitete Fell von oben (als Gegenstand und als Teppich): Kopf mit Ohren oben, vorne die Läufe nach außen, der Rücken mit
# dunklerem Strich, hinten die Läufe, unten der Schwanz mit heller Spitze
RUG = [
    "....OD....DO....",
    "....OsO..OsO....",
    "....OFfOOfFO....",
    "....OFFFFFFO....",
    "....OEFffFEO....",
    ".....OFLLFO.....",
    "OD...OLNNLO...DO",
    "OsDO.OFLLFO.ODsO",
    ".OsFOFFFFFFOFsO.",
    "..OFFFfFFfFFFO..",
    "...OFFFssFFFO...",
    "...OFfFssFfFO...",
    "..OOFFFssFFFOO..",
    "OsDFO.OFFO.OFDsO",
    "OD....OFFO....DO",
    "......OLLO......",
]


LEATHER = {"base": (132, 88, 54), "rim": (94, 60, 36), "stitch": (206, 172, 120)}


def rug(palette: dict) -> Image.Image:
    """Der Teppich: das ausgebreitete Fell auf einem Stück Leder mit gerundeten Ecken (dunkler Rand, helle Stiche)."""
    img = Image.new("RGBA", (16, 16), CLEAR)
    rnd = random.Random(41)
    for x in range(16):
        for y in range(16):
            v = abs((x - 7.5) / 7.9) ** 3 + abs((y - 7.5) / 7.9) ** 3
            if v > 1.0:
                continue
            if v > 0.78:
                color = LEATHER["rim"]
            elif 0.5 < v < 0.62 and (x + y) % 2 == 0:
                color = LEATHER["stitch"]
            else:
                n = rnd.uniform(-0.05, 0.05)
                color = tuple(max(0, min(255, round(c * (1 + n)))) for c in LEATHER["base"])
            img.putpixel((x, y), color + (255,))
    img.alpha_composite(art(RUG, palette))
    return img


def art(rows: list[str], palette: dict) -> Image.Image:
    img = Image.new("RGBA", (len(rows[0]), len(rows)), CLEAR)
    for y, row in enumerate(rows):
        assert len(row) == len(rows[0]), (y, row)
        for x, ch in enumerate(row):
            if ch != ".":
                color = palette[ch]
                img.putpixel((x, y), color if len(color) == 4 else color + (255,))
    return img


def build(put: Callable[[str, Image.Image], None]) -> None:
    for seed, (name, colors) in enumerate(PREY.items()):
        put(f"block/prey_{name}_fur", fur(*colors["fur"], seed=100 + seed, tips=colors.get("tips")))
        put(f"block/prey_{name}_light", fur(colors["light"][0], colors["light"][0], colors["light"][1], seed=200 + seed))
    put("block/prey_dark", plain((32, 26, 24), 0.15, 31))
    put("block/prey_pink", plain((220, 160, 156), 0.06, 32))
    put("block/trap_mesh", mesh())
    put("block/trap_iron", iron())
    put("block/trap_carrot", carrot())
    put("block/trap_greens", greens())
    put("block/trap_berry", berry())
    put("block/snare_cord", cord())
    put("block/snare_loop", loop())
    put("item/snare", art(SNARE_ICON, SNARE_PALETTE))
    for name, palette in PELTS.items():
        put(f"block/{name}_rug", rug(palette))
        put(f"item/{name}_pelt", art(RUG, palette))


if __name__ == "__main__":
    images: dict[str, Image.Image] = {}
    build(lambda key, img: images.__setitem__(key, img))
    if "--install" in sys.argv:
        root = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures"
        for key, img in images.items():
            target = root / f"{key}.png"
            target.parent.mkdir(parents=True, exist_ok=True)
            img.save(target)
        print(len(images), "Grafiken des Fallenstellers geschrieben")
    elif len(sys.argv) > 1:
        zoom = 10
        keys = list(images)
        per_row = 8
        rows = (len(keys) + per_row - 1) // per_row
        sheet = Image.new("RGBA", (per_row * (16 * zoom + 12) + 12, rows * (16 * zoom + 12) + 12), (139, 139, 139, 255))
        for i, key in enumerate(keys):
            big = images[key].resize((16 * zoom, 16 * zoom), Image.NEAREST)
            sheet.alpha_composite(big, (12 + (i % per_row) * (16 * zoom + 12), 12 + (i // per_row) * (16 * zoom + 12)))
        sheet.save(sys.argv[1])

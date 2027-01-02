#!/usr/bin/env python3
"""
Der Pfeilmacher (3.7.5): die vier Pfeile als Gegenstand (16 x 16, schräg wie die Pfeile von Minecraft: Spitze oben rechts, Federn
unten links) und im Flug (32 x 32 wie die Pfeile von Minecraft: oben die Seite, darunter das Kreuz von hinten), dazu das Zeichen der
Blutung (18 x 18, ein Blutstropfen).

  Stahlpfeil       ein schlanker Bolzen aus Stahl (die Spitze gegen Rüstung), dunkle Rabenfedern
  Silberpfeil      eine blanke, blattförmige Silberspitze, weiße Schwanenfedern
  Widerhakenpfeil  eine breite Eisenspitze mit Widerhaken, rote Federn
  Brandpfeil       eine kleine Eisenspitze, dahinter ein Bündel Werg in Pech mit Glut und einer Flamme, graue Federn

Aufruf (aus dem Projektordner):
    python3 tools/fletching_textures.py [VORSCHAU.png]     eine Vorschau (zwölffach, die Bilder nebeneinander)
    python3 tools/fletching_textures.py --install          schreibt die Grafiken in die Mod (wie generate_textures.py)
"""
from __future__ import annotations

import sys
from pathlib import Path
from typing import Callable

from PIL import Image

CLEAR = (0, 0, 0, 0)
WOOD = {"s": (168, 128, 82, 255), "S": (110, 78, 46, 255)}

# Die Farben je Pfeil: T Glanz der Spitze, H Spitze, K Schatten der Spitze; f, F, E die Federn (hell bis dunkel); beim Brandpfeil dazu
# P, p das Werg in Pech, o die Glut, y, Y die Flamme.
COLORS = {
    "steel_arrow": {"T": (214, 226, 238, 255), "H": (128, 144, 162, 255), "K": (62, 72, 88, 255),
                    "f": (96, 96, 110, 255), "F": (60, 60, 72, 255), "E": (34, 34, 44, 255)},
    "silver_arrow": {"T": (255, 255, 255, 255), "H": (200, 214, 232, 255), "K": (120, 136, 166, 255),
                     "f": (250, 250, 250, 255), "F": (212, 216, 226, 255), "E": (160, 166, 180, 255)},
    "barbed_arrow": {"T": (200, 200, 200, 255), "H": (138, 138, 140, 255), "K": (74, 74, 80, 255),
                     "f": (206, 70, 56, 255), "F": (150, 40, 36, 255), "E": (98, 24, 24, 255)},
    "fire_arrow": {"T": (190, 190, 190, 255), "H": (124, 124, 126, 255), "K": (70, 70, 74, 255),
                   "P": (58, 38, 24, 255), "p": (106, 70, 38, 255), "o": (255, 132, 36, 255), "y": (255, 226, 96, 255),
                   "Y": (255, 172, 40, 255),
                   "f": (196, 186, 164, 255), "F": (150, 140, 120, 255), "E": (100, 92, 78, 255)},
}

# Die Federn und der Schaft (unten links) – bei allen gleich, nur die Farben der Federn wechseln.
FLETCH = [
    "....f.sS........",
    "...fFsS.........",
    "..fFsEF.........",
    ".fFsEF..........",
    "..sEF...........",
    ".S.F............",
    "................",
]
SHAFT = [
    ".........sS.....",
    "........sS......",
    ".......sS.......",
]

ICONS = {
    # der Bolzen: lang und schmal
    "steel_arrow": [
        "................",
        "..............T.",
        ".............TH.",
        "............THK.",
        "...........THK..",
        "..........KHK...",
    ] + SHAFT + FLETCH,
    # das Blatt: in der Mitte am breitesten, vorn spitz
    "silver_arrow": [
        "................",
        "..............T.",
        "............TTH.",
        "...........THHK.",
        "...........HKK..",
        "..........KK....",
    ] + SHAFT + FLETCH,
    # die breite Spitze, deren hintere Ecken als Haken zurückstehen
    "barbed_arrow": [
        "................",
        "..............T.",
        "............TTK.",
        "..........KTHK..",
        ".........K.HK...",
        "..........K.K...",
        ".........sSK....",
        "........sS......",
        ".......sS.......",
    ] + FLETCH,
    # die kleine Spitze, dahinter das Wergbündel mit Glut, darüber die Flamme
    "fire_arrow": [
        "................",
        ".........y......",
        "........yYy..TH.",
        ".........YoyTHK.",
        "..........oPpK..",
        ".........pPoP...",
        ".........sPp....",
        "........sS......",
        ".......sS.......",
    ] + FLETCH,
}

# Im Flug, von der Seite (16 x 4: Federn links, Spitze rechts; der Schaft in den Zeilen 1 und 2).
SIDE_FLETCH = [
    "fFfFf...........",
    "EFF.............",
    "EEF.............",
    "FEFEF...........",
]
SIDES = {
    "steel_arrow": [
        "................",
        "...sssssssssKHTT",
        "...SSSSSSSSSKKKH",
        "................",
    ],
    "silver_arrow": [
        ".............H..",
        "...sssssssssKTTT",
        "...SSSSSSSSSKHHH",
        ".............K..",
    ],
    "barbed_arrow": [
        "...........KHH..",
        "...sssssssssKTTT",
        "...SSSSSSSSSKHHH",
        "...........KKK..",
    ],
    "fire_arrow": [
        "..........pPp...",
        "...ssssssspoPHTT",
        "...SSSSSSSPPoKKH",
        "..........PpP...",
    ],
}
# von hinten: die Federn über Kreuz, in der Mitte die Kerbe
BACK = [
    "f...f",
    ".F.F.",
    "..S..",
    ".F.F.",
    "E...E",
]

BLEEDING = """
..................
.........oo.......
........ohco......
........ohco......
.......ohbbco.....
.......ohbbbo.....
......ohbbbbco....
......obbbbbbo....
.....ohbbbbbbco...
.....obbbbbbbbo...
.....obbbbbbbao...
.....obbbbbbaao...
.....oabbbbbaao...
......oabbbaao....
.......oaaaao.....
........oooo......
..................
..................
"""
BLEEDING_COLORS = {"o": (58, 6, 8, 255), "a": (120, 14, 16, 255), "b": (176, 26, 26, 255), "c": (224, 74, 66, 255),
                   "h": (255, 196, 186, 255)}


def art(rows: list[str], palette: dict) -> Image.Image:
    img = Image.new("RGBA", (len(rows[0]), len(rows)), CLEAR)
    for y, row in enumerate(rows):
        assert len(row) == len(rows[0]), (y, row)
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), palette[ch])
    return img


def icon(name: str) -> Image.Image:
    rows = ICONS[name]
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), name
    return art(rows, {**WOOD, **COLORS[name]})


def flight(name: str) -> Image.Image:
    """Das Bild im Flug: die Seite zweimal nebeneinander (Vorder- und Rückseite derselben Fläche – die Spitzen treffen sich in der Mitte, sonst
    flöge der Pfeil von einer Seite gesehen mit den Federn voran), das Kreuz von hinten zweimal darunter."""
    palette = {**WOOD, **COLORS[name]}
    side = art(SIDES[name], palette)
    side.alpha_composite(art(SIDE_FLETCH, palette))
    back = art(BACK, palette)
    img = Image.new("RGBA", (32, 32), CLEAR)
    img.alpha_composite(side, (0, 0))
    img.alpha_composite(side.transpose(Image.Transpose.FLIP_LEFT_RIGHT), (16, 0))
    img.alpha_composite(back, (0, 5))
    img.alpha_composite(back, (5, 5))
    return img


def bleeding() -> Image.Image:
    rows = BLEEDING[1:].rstrip("\n").split("\n")
    assert len(rows) == 18 and all(len(r) == 18 for r in rows), [len(r) for r in rows]
    return art(rows, BLEEDING_COLORS)


def build(put: Callable[[str, Image.Image], None]) -> None:
    for name in ICONS:
        put(f"item/{name}", icon(name))
        put(f"entity/projectiles/{name}", flight(name))
    put("mob_effect/bleeding", bleeding())


if __name__ == "__main__":
    images: dict[str, Image.Image] = {}
    build(lambda key, img: images.__setitem__(key, img))
    if "--install" in sys.argv:
        root = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures"
        for key, img in images.items():
            target = root / f"{key}.png"
            target.parent.mkdir(parents=True, exist_ok=True)
            img.save(target)
        print(len(images), "Grafiken des Pfeilmachers geschrieben")
    elif len(sys.argv) > 1:
        zoom = 12
        keys = list(images)
        sheet = Image.new("RGBA", (len(keys) * (32 * zoom // 2 + 12) + 12, 32 * zoom // 2 + 24), (139, 139, 139, 255))
        x = 12
        for key in keys:
            img = images[key]
            scale = zoom if img.width <= 18 else zoom // 2
            big = img.resize((img.width * scale, img.height * scale), Image.NEAREST)
            sheet.alpha_composite(big, (x, 12))
            x += 32 * zoom // 2 + 12
        sheet.save(sys.argv[1])

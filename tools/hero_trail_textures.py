#!/usr/bin/env python3
"""
Bilder des neuen Heldenwegs (2.0, Taste K): Stufenkarten (Grund und einfärbbarer Rahmen), kleine Symbole für Talent- und
Handwerkspunkte, Heldenkraft, Schloss und Haken, die Marke mit dem Kopf des Helden und das Band der Ränge.

Aufruf (aus dem Projektordner):  python3 tools/hero_trail_textures.py [vorschau.png]
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "src/main/resources/assets/kingdomsatwar/textures/gui/sprites/hero/trail"


def hexc(s: str, a: int = 255) -> tuple[int, int, int, int]:
    s = s.lstrip("#")
    return int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a


def lerp(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(4))


OUTLINE = hexc("#07060b")


def card_face(w: int = 28, h: int = 52) -> Image.Image:
    """Grund einer Stufenkarte: dunkles Violett, oben ein Feld für die Zahl, unten eines für die kleinen Symbole."""
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    top, bottom = hexc("#2b2442"), hexc("#141020")
    for y in range(h):
        for x in range(w):
            if x in (0, w - 1) or y in (0, h - 1):
                # abgerundete Ecken: die äußersten Eckpixel bleiben frei
                if (x, y) in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)):
                    continue
                img.putpixel((x, y), OUTLINE)
                continue
            col = lerp(top, bottom, y / (h - 1))
            if y in (12,):
                col = hexc("#3b3256")                         # Trennlinie unter der Zahl
            elif y < 12:
                col = lerp(hexc("#1d182d"), hexc("#231c36"), y / 12)
            elif y >= h - 13:
                col = lerp(hexc("#18132a"), hexc("#100c1a"), (y - (h - 13)) / 12)
                if y == h - 13:
                    col = hexc("#2a2340")
            if x == 1 or y == 1:
                col = lerp(col, hexc("#4a4068"), 0.55)        # Licht von oben links
            elif x == w - 2 or y == h - 2:
                col = lerp(col, hexc("#05040a"), 0.5)
            img.putpixel((x, y), col)
    return img


def card_frame(w: int = 28, h: int = 52) -> Image.Image:
    """Der Rahmen einer Karte (weiß, wird je Zustand und Rang eingefärbt): ein Ring innen, oben ein Glanz, Nieten."""
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    for y in range(1, h - 1):
        for x in range(1, w - 1):
            ring = x in (1, w - 2) or y in (1, h - 2)
            if ring and (x, y) not in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
                a = 255 if (x == 1 or y == 1) else 170
                img.putpixel((x, y), (255, 255, 255, a))
    for x in range(3, w - 3):
        img.putpixel((x, 2), (255, 255, 255, 70))
    for (x, y) in ((2, 2), (w - 3, 2), (2, h - 3), (w - 3, h - 3)):
        img.putpixel((x, y), (255, 255, 255, 230))
    return img


def _art(rows: list[str], colors: dict) -> Image.Image:
    img = Image.new("RGBA", (len(rows[0]), len(rows)), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in colors:
                img.putpixel((x, y), colors[ch])
    return img


COLORS = {
    "o": OUTLINE, "g": hexc("#b5832c"), "G": hexc("#f2c14e"), "Y": hexc("#ffe7a0"), "W": hexc("#ffffff"),
    "s": hexc("#5a6070"), "S": hexc("#a8aebc"), "L": hexc("#e2e6ee"), "w": hexc("#7a4a24"), "b": hexc("#a8703c"),
    "e": hexc("#3e9a3a"), "E": hexc("#8fe07a"), "k": hexc("#3a3452"), "K": hexc("#6e6880"), "x": hexc("#ffffff", 255),
}

TALENT = [
    ".....oo.....",
    "....oYGo....",
    "....oYGo....",
    "...oYYGgo...",
    "ooooYYGggooo",
    "oYYYYWGggggo",
    "oggGGGGGGggo",
    "ooooGGggoooo",
    "...oGggggo..",
    "...oGgoogo..",
    "..oGgo..ogo.",
    "..ooo....oo.",
]
CRAFT = [
    "............",
    "...ooooooooo",
    "oooLLLLLLLSo",
    ".ooSSSSSSSso",
    "....ossssoo.",
    ".....osso...",
    ".....osso...",
    "....osssso..",
    "...oSSSSSSo.",
    "..oSssssssSo",
    "..oooooooooo",
    "............",
]
MIGHT = [
    "....x....",
    "...xxx...",
    "..xx.xx..",
    ".xx...xx.",
    "....x....",
    "...xxx...",
    "..xx.xx..",
    ".xx...xx.",
    ".........",
]
LOCK = [
    "..ooo..",
    ".oK.Ko.",
    ".oK.Ko.",
    "ooooooo",
    "oKKKKKo",
    "oKKoKKo",
    "oKKoKKo",
    "oKKKKKo",
    "ooooooo",
]
CHECK = [
    "......oo",
    ".....oEo",
    "oo..oEeo",
    "oEooEeo.",
    "oeEEeo..",
    ".oeeo...",
    "..oo....",
]
MARKER = [
    "oooooooooooooooooooooo",
    "oYYYYYYYYYYYYYYYYYYYGo",
    "oYGGGGGGGGGGGGGGGGGGgo",
    "oYG................ggo",
    "oYG................ggo",
    "oYG................ggo",
    "oYG................ggo",
    "oYG................ggo",
    "oYG................ggo",
    "oYG................ggo",
    "oYG................ggo",
    "oYG................ggo",
    "oYG................ggo",
    "oYG................ggo",
    "oYG................ggo",
    "oYG................ggo",
    "oYG................ggo",
    "oYG................ggo",
    "oYG................ggo",
    "oGgggggggggggggggggggo",
    "oooooooooGGGgooooooooo",
    ".........oGGgo........",
    "..........oGo.........",
    "...........o..........",
]


def ribbon(w: int = 32, h: int = 12) -> Image.Image:
    """Das Band eines Rangs (weiß, wird in der Farbe des Rangs gezeichnet): oben hell, unten dunkler, mit Kontur."""
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    for y in range(h):
        for x in range(w):
            if y in (0, h - 1) or x in (0, w - 1):
                img.putpixel((x, y), (20, 16, 28, 230))
                continue
            t = y / (h - 1)
            v = round(255 - 90 * t)
            a = 200
            if y == 1:
                v, a = 255, 230
            img.putpixel((x, y), (v, v, v, a))
    return img


def nine_slice(path: Path, w: int, h: int, border) -> None:
    meta = {"gui": {"scaling": {"type": "nine_slice", "width": w, "height": h, "border": border}}}
    path.with_name(path.name + ".mcmeta").write_text(json.dumps(meta, indent=4) + "\n", encoding="utf-8")


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    images = {
        "card_face": card_face(), "card_frame": card_frame(), "ribbon": ribbon(),
        "talent": _art(TALENT, COLORS), "craft": _art(CRAFT, COLORS), "might": _art(MIGHT, COLORS),
        "lock": _art(LOCK, COLORS), "check": _art(CHECK, COLORS), "marker": _art(MARKER, COLORS),
    }
    for name, img in images.items():
        path = OUT / f"{name}.png"
        img.save(path)
    nine_slice(OUT / "card_face.png", 28, 52, {"left": 3, "top": 13, "right": 3, "bottom": 13})
    nine_slice(OUT / "card_frame.png", 28, 52, 3)
    nine_slice(OUT / "ribbon.png", 32, 12, {"left": 2, "top": 2, "right": 2, "bottom": 2})
    if len(sys.argv) > 1:
        zoom = 8
        sheet = Image.new("RGBA", (len(images) * (32 * zoom + 8), 56 * zoom), (40, 40, 48, 255))
        for i, img in enumerate(images.values()):
            big = img.resize((img.width * zoom, img.height * zoom), Image.NEAREST)
            sheet.alpha_composite(big, (i * (32 * zoom + 8), 0))
        sheet.save(sys.argv[1])
    print(f"{len(images)} Bilder geschrieben")


if __name__ == "__main__":
    main()

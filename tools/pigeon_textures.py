#!/usr/bin/env python3
"""
Texturen der Brieftaube (3.4.9), alles selbst gezeichnet:

- der Briefbogen der Taubenpost (Fenster, 256×256, genutzt 232×196): cremefarbenes Briefpapier mit feinen Fasern und einem leicht
  ausgefransten Rand; oben links eine Briefmarke mit gezähntem Rand und einer fliegenden Taube, halb überstempelt; oben rechts ein
  rotes Wachssiegel mit eingeprägter Feder; unten links eine Schreibfeder.

Aufruf (aus dem Projektordner):  python3 tools/pigeon_textures.py [--preview DATEI]
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/kingdomsatwar/textures"

W, H = 232, 196

# die Taube auf der Marke (14×10): # dunkel, + hell
DOVE = [
    "..............",
    "##............",
    ".###......##..",
    "..####...####.",
    "...####+####..",
    "....#######...",
    ".....#####+#..",
    "......###.##..",
    ".......#......",
    "..............",
]


def _paper(rnd: random.Random) -> Image.Image:
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    px = img.load()

    def edge(n: int, base: float) -> list[float]:
        vals, v = [], base
        for _ in range(n):
            v += rnd.uniform(-0.5, 0.5)
            v = max(base - 1.2, min(base + 1.2, v))
            vals.append(v)
        return vals

    top, bottom = edge(W, 1.5), edge(W, 1.5)
    left, right = edge(H, 1.5), edge(H, 1.5)
    fiber = [rnd.uniform(-1, 1) for _ in range(H)]
    stains = [(rnd.uniform(30, W - 30), rnd.uniform(40, H - 30), rnd.uniform(14, 30), rnd.uniform(0.02, 0.045)) for _ in range(5)]
    for y in range(H):
        for x in range(W):
            d = min(x - left[y], W - 1 - x - right[y], y - top[x], H - 1 - y - bottom[x])
            if d < 0:
                continue
            # cremeweiß, zum Rand hin etwas wärmer und dunkler
            t = min(1.0, d / 18.0)
            r = 0xdc + (0xf4 - 0xdc) * t
            g = 0xcc + (0xea - 0xcc) * t
            b = 0xa4 + (0xcc - 0xa4) * t
            n = rnd.uniform(-3, 3) + fiber[y] * 2 + math.sin(x * 0.9 + y * 0.11) * 0.8
            for sx, sy, sr, sa in stains:
                dd = math.hypot(x - sx, y - sy)
                if dd < sr:
                    k = (1 - dd / sr) * sa * 255
                    r, g, b = r - k * 0.6, g - k * 0.8, b - k * 1.1
            r, g, b = r + n, g + n, b + n * 0.8
            if d < 1.2:
                r, g, b = r - 38, g - 46, b - 44                    # der dünne Rand
            px[x, y] = (int(max(0, min(255, r))), int(max(0, min(255, g))), int(max(0, min(255, b))), 255)
    return img


def _stamp(img: Image.Image, x0: int, y0: int) -> None:
    """Eine Briefmarke (22×26) mit gezähntem weißem Rand, darin eine fliegende Taube auf blauem Grund."""
    draw = ImageDraw.Draw(img)
    w, h = 22, 26
    draw.rectangle((x0, y0, x0 + w - 1, y0 + h - 1), fill=(0xf8, 0xf4, 0xe8, 255))
    # die Zähnung: kleine Kerben ringsum
    for i in range(1, w - 1, 3):
        img.putpixel((x0 + i, y0), (0, 0, 0, 0))
        img.putpixel((x0 + i, y0 + h - 1), (0, 0, 0, 0))
    for j in range(1, h - 1, 3):
        img.putpixel((x0, y0 + j), (0, 0, 0, 0))
        img.putpixel((x0 + w - 1, y0 + j), (0, 0, 0, 0))
    # das Bild: Himmel, nach unten heller
    for y in range(y0 + 3, y0 + h - 3):
        k = (y - y0 - 3) / (h - 6)
        col = (int(0x4a + 0x40 * k), int(0x6e + 0x3a * k), int(0x9a + 0x30 * k), 255)
        draw.line([(x0 + 3, y), (x0 + w - 4, y)], fill=col)
    for j, row in enumerate(DOVE):
        for i, c in enumerate(row):
            if c == "#":
                img.putpixel((x0 + 4 + i, y0 + 7 + j), (0xf2, 0xf0, 0xe8, 255))
            elif c == "+":
                img.putpixel((x0 + 4 + i, y0 + 7 + j), (0xc8, 0xcc, 0xd4, 255))
    # der Wert unten
    draw.line([(x0 + 4, y0 + h - 6), (x0 + 8, y0 + h - 6)], fill=(0xf2, 0xd8, 0x7a, 255))


def _postmark(img: Image.Image, cx: int, cy: int) -> None:
    """Der Poststempel: ein Ring und drei Wellenlinien in blasser Tinte, halb über der Marke."""
    ink = (0x5a, 0x52, 0x60, 150)
    over = Image.new("RGBA", img.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(over)
    draw.ellipse((cx - 10, cy - 10, cx + 10, cy + 10), outline=ink)
    draw.ellipse((cx - 7, cy - 7, cx + 7, cy + 7), outline=(0x5a, 0x52, 0x60, 90))
    for k in range(3):
        pts = [(cx + 11 + i, cy - 4 + k * 4 + math.sin(i * 0.55) * 1.4) for i in range(0, 22)]
        draw.line(pts, fill=ink)
    img.alpha_composite(over)


def _seal(img: Image.Image, sx: int, sy: int) -> None:
    """Das Wachssiegel: rot, unregelmäßig gerundet, mit eingeprägter Feder."""
    draw = ImageDraw.Draw(img)
    for r, col in ((12, (0x6e, 0x12, 0x0e, 255)), (11, (0xa8, 0x22, 0x1a, 255)), (9, (0xbd, 0x2c, 0x22, 255))):
        draw.ellipse((sx - r, sy - r, sx + r, sy + r), fill=col)
    # ein paar Wachstropfen am Rand
    for a, rr in ((0.6, 2.5), (2.4, 2.0), (4.1, 2.8)):
        x, y = sx + math.cos(a) * 11.5, sy + math.sin(a) * 11.5
        draw.ellipse((x - rr, y - rr, x + rr, y + rr), fill=(0xa8, 0x22, 0x1a, 255))
    # die Feder: ein schräger Kiel mit Fahne
    dark = (0x7a, 0x16, 0x10, 255)
    light = (0xd8, 0x55, 0x48, 255)
    for i in range(-6, 7):
        x, y = sx + i * 0.7, sy - i * 0.7
        draw.point((round(x), round(y)), fill=dark)
        if -5 <= i <= 4:
            span = 2.6 - abs(i + 0.5) * 0.3
            for s in range(1, max(1, int(span)) + 1):
                draw.point((round(x + s * 0.7), round(y + s * 0.7)), fill=dark if s < span - 0.5 else light)
    draw.arc((sx - 10, sy - 10, sx + 10, sy + 10), 200, 290, fill=light)


def _quill(img: Image.Image, x0: int, y0: int) -> None:
    """Eine Schreibfeder schräg in der Ecke, blass wie ein Wasserzeichen."""
    over = Image.new("RGBA", img.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(over)
    for i in range(0, 22):
        x, y = x0 + i, y0 + 18 - i * 0.82
        draw.point((round(x), round(y)), fill=(0x6a, 0x4c, 0x2c, 140))
        if 6 <= i <= 21:
            span = min(3.5, (i - 5) * 0.45) * (1.0 if i < 19 else 0.6)
            for s in range(1, int(span) + 1):
                draw.point((round(x - s * 0.6), round(y - s * 0.75)), fill=(0x8c, 0x70, 0x4c, 90))
                draw.point((round(x + s * 0.75), round(y + s * 0.6)), fill=(0x8c, 0x70, 0x4c, 70))
    # die Spitze mit einem Tintenklecks
    draw.ellipse((x0 - 2, y0 + 17, x0 + 1, y0 + 20), fill=(0x3a, 0x2a, 0x1a, 160))
    img.alpha_composite(over)


def pigeon_letter() -> Image.Image:
    rnd = random.Random(3490)
    img = _paper(rnd)
    _stamp(img, 9, 6)
    _postmark(img, 28, 26)
    _seal(img, W - 24, 21)
    _quill(img, 8, 170)
    return img


def main() -> None:
    out = {"gui/pigeon_letter": pigeon_letter()}
    for key, img in out.items():
        path = TEX / (key + ".png")
        path.parent.mkdir(parents=True, exist_ok=True)
        img.save(path)
        print(key, img.size)
    if "--preview" in sys.argv:
        target = sys.argv[sys.argv.index("--preview") + 1]
        gui = out["gui/pigeon_letter"].resize((768, 768), Image.NEAREST)
        sheet = Image.new("RGBA", (768, 768), (40, 40, 44, 255))
        sheet.alpha_composite(gui)
        sheet.save(target)


if __name__ == "__main__":
    main()

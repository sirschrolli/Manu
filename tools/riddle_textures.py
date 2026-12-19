#!/usr/bin/env python3
"""
Texturen der Rätsel-Schatzsuche (2.6.0), alles selbst gezeichnet:

- die Rätselkarte (Gegenstand): ein Blatt Pergament zwischen zwei Rollen, drei Zeilen Tinte, unten das rote Wachssiegel mit
  zwei Bändchen;
- der Rätselstein (Block): grauer Stein, auf den Seiten eine eingemeißelte Spirale, oben ein gemeißelter Stern;
- das Blatt der Karte (Fenster, 256×256, genutzt 240×212): vergilbtes Pergament mit Fasern und Flecken, an den Rändern angesengt
  und ausgefranst, oben links eine Windrose (Mitte 40/40), oben rechts das Wachssiegel.

Aufruf (aus dem Projektordner):  python3 tools/riddle_textures.py [--preview DATEI]
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parent))
import item_style as st  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/kingdomsatwar/textures"

PAPER = st.ramp("#e2cc98", dark=0.36, light=0.97, cool=40, hue_dark=20, chroma_dark=1.5, warm=95)
INK = st.ramp("#6a4826", dark=0.22, light=0.75)
SEAL = st.ramp("#b8261d", dark=0.2, light=0.86, chroma_light=0.7)
RIBBON = st.ramp("#8c1e17", dark=0.18, light=0.7)

# A = Pergament (Ziffern), C = Tinte (h–n), D = Siegel (o–u), G = Bändchen (O–U)
MAP = [
    "................",
    "..234444444432..",
    "..356666666653..",
    "..123333333321..",
    "...4555555554...",
    "...4jjjj5jjj4...",
    "...4555555554...",
    "...4jj5jjjjj4...",
    "...4555555554...",
    "...4jjjjj5jj4...",
    "...4555qr5554...",
    "...455rsts554...",
    "..2344rsts4432..",
    "..35666rs66653..",
    "..123333333321..",
    ".......OP.......",
]


def riddle_map() -> Image.Image:
    assert all(len(row) == 16 for row in MAP) and len(MAP) == 16
    spr = st.Spr.art("\n".join(MAP)).outline(prefer=("A", "D", "G", "C"))
    return spr.image({"A": PAPER, "C": INK, "D": SEAL, "G": RIBBON})


# =============================================================================================
# Der Rätselstein
# =============================================================================================

STONE = [(0x5a, 0x5a, 0x5c), (0x68, 0x68, 0x6a), (0x74, 0x74, 0x76), (0x7f, 0x7f, 0x80), (0x8a, 0x8a, 0x8b), (0x98, 0x98, 0x99)]


def _stone(seed: int) -> Image.Image:
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            v = rnd.random()
            i = 3 if v < 0.55 else 2 if v < 0.72 else 4 if v < 0.88 else 1 if v < 0.95 else 5
            img.putpixel((x, y), STONE[i] + (255,))
    # ein Hauch Rahmen: die Kanten etwas dunkler (wie behauen)
    for i in range(16):
        for x, y in ((i, 0), (i, 15), (0, i), (15, i)):
            r, g, b, a = img.getpixel((x, y))
            img.putpixel((x, y), (r - 10, g - 10, b - 9, 255))
    return img


def _carve(img: Image.Image, pts: list[tuple[int, int]]) -> None:
    """Eine Rille: der Grund dunkel, die Kante darunter/rechts hell (Licht von oben links)."""
    groove = set(pts)
    for x, y in pts:
        img.putpixel((x, y), (0x44, 0x43, 0x46, 255))
    for x, y in pts:
        for dx, dy in ((1, 0), (0, 1)):
            q = (x + dx, y + dy)
            if q not in groove and 0 <= q[0] < 16 and 0 <= q[1] < 16:
                img.putpixel(q, (0xa6, 0xa5, 0xa6, 255))
        for dx, dy in ((-1, 0), (0, -1)):
            q = (x + dx, y + dy)
            if q not in groove and 0 <= q[0] < 16 and 0 <= q[1] < 16:
                r, g, b, a = img.getpixel(q)
                img.putpixel(q, (max(0, r - 14), max(0, g - 14), max(0, b - 13), 255))


def _spiral() -> list[tuple[int, int]]:
    """Eine eckige Spirale von der Mitte nach außen (wie mit dem Meißel)."""
    pts: list[tuple[int, int]] = []
    x, y = 7, 7
    pts.append((x, y))
    steps = [(1, 0, 1), (0, 1, 1), (-1, 0, 2), (0, -1, 2), (1, 0, 3), (0, 1, 3), (-1, 0, 4), (0, -1, 4), (1, 0, 5), (0, 1, 5),
             (-1, 0, 6), (0, -1, 6), (1, 0, 7)]
    for dx, dy, n in steps:
        for _ in range(n):
            x += dx
            y += dy
            if 2 <= x <= 13 and 2 <= y <= 13:
                pts.append((x, y))
    # nur jede zweite Windung als Rille (sonst wäre es eine Fläche): die Spirale mit Abstand 2
    out = []
    x, y = 7, 7
    out.append((x, y))
    for dx, dy, n in [(1, 0, 2), (0, 1, 2), (-1, 0, 4), (0, -1, 4), (1, 0, 6), (0, 1, 6), (-1, 0, 8), (0, -1, 8), (1, 0, 9)]:
        for _ in range(n):
            x += dx
            y += dy
            if 2 <= x <= 13 and 2 <= y <= 13:
                out.append((x, y))
    return out


def riddle_stone_side() -> Image.Image:
    img = _stone(260)
    _carve(img, _spiral())
    return img


def riddle_stone_top() -> Image.Image:
    img = _stone(261)
    # ein achtstrahliger Stern: die vier Hauptrichtungen lang, die Zwischenrichtungen kurz
    pts = {(7, 7), (8, 7), (7, 8), (8, 8)}
    for i in range(2, 7):
        pts |= {(7, 7 - i + 1), (8, 8 + i - 1), (7 - i + 1, 8), (8 + i - 1, 7)}
    for i in range(1, 4):
        pts |= {(7 - i, 7 - i), (8 + i, 8 + i), (7 - i, 8 + i), (8 + i, 7 - i)}
    _carve(img, sorted(pts))
    return img


# =============================================================================================
# Das Blatt der Karte
# =============================================================================================

W, H = 240, 212


def riddle_gui() -> Image.Image:
    rnd = random.Random(2060)
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    px = img.load()
    # ausgefranster Rand: je Seite eine unruhige Linie
    def edge(n: int, base: float) -> list[float]:
        vals, v = [], base
        for _ in range(n):
            v += rnd.uniform(-0.9, 0.9)
            v = max(base - 2.5, min(base + 2.5, v))
            vals.append(v)
        return vals
    top, bottom = edge(W, 3.0), edge(W, 3.0)
    left, right = edge(H, 3.0), edge(H, 3.0)
    # Fasern (waagrechte Streifen) und große, weiche Flecken
    fiber = [rnd.uniform(-1, 1) for _ in range(H)]
    stains = [(rnd.uniform(20, W - 20), rnd.uniform(20, H - 20), rnd.uniform(10, 34), rnd.uniform(0.03, 0.08)) for _ in range(9)]
    for y in range(H):
        for x in range(W):
            d = min(x - left[y], W - 1 - x - right[y], y - top[x], H - 1 - y - bottom[x])
            if d < 0:
                continue
            # Grundton, nach innen heller
            t = min(1.0, d / 26.0)
            r = 0xc4 + (0xea - 0xc4) * t
            g = 0xa3 + (0xd9 - 0xa3) * t
            b = 0x6c + (0xae - 0x6c) * t
            n = rnd.uniform(-5, 5) + fiber[y] * 3 + math.sin(x * 0.7 + y * 0.13) * 1.2
            for sx, sy, sr, sa in stains:
                dd = math.hypot(x - sx, y - sy)
                if dd < sr:
                    k = (1 - dd / sr) * sa * 255
                    r, g, b = r - k * 0.7, g - k * 0.9, b - k * 1.2
            r, g, b = r + n, g + n, b + n * 0.8
            # angesengter Saum
            if d < 2.2:
                f = 1 - d / 2.2
                r, g, b = r - 70 * f, g - 85 * f, b - 75 * f
            px[x, y] = (int(max(0, min(255, r))), int(max(0, min(255, g))), int(max(0, min(255, b))), 255)
    draw = ImageDraw.Draw(img)
    ink = (0x6b, 0x4c, 0x2c, 255)
    faint = (0x8c, 0x70, 0x4c, 255)
    # die Windrose oben links (Mitte 40/40, die großen Strahlen 17 lang – so rechnet auch RiddleScreen): ein feiner Ring mit
    # sechzehn Strichen, vier große Strahlen (halb Tinte, halb blass), vier kleine dazwischen, in der Mitte ein Knopf
    cx, cy = 40, 40
    draw.ellipse((cx - 14, cy - 14, cx + 14, cy + 14), outline=faint)
    for k in range(16):
        a = math.radians(k * 22.5)
        r0, r1 = (12.5, 14) if k % 2 else (11.5, 14)
        draw.line([(cx + math.sin(a) * r0, cy - math.cos(a) * r0), (cx + math.sin(a) * r1, cy - math.cos(a) * r1)], fill=faint)
    for k in (1, 3, 5, 7, 0, 2, 4, 6):
        a = math.radians(k * 45)
        main = k % 2 == 0
        length = 17 if main else 10
        w = 3.5 if main else 2.2
        tip = (cx + math.sin(a) * length, cy - math.cos(a) * length)
        side = math.radians(k * 45 + 90)
        p1 = (cx + math.sin(side) * w, cy - math.cos(side) * w)
        p2 = (cx - math.sin(side) * w, cy + math.cos(side) * w)
        draw.polygon([tip, p1, (cx, cy)], fill=ink if main else faint)
        draw.polygon([tip, p2, (cx, cy)], fill=faint if main else (0xa8, 0x8c, 0x62, 255))
    draw.ellipse((cx - 2.5, cy - 2.5, cx + 2.5, cy + 2.5), fill=(0xd9, 0xc4, 0x93, 255), outline=ink)
    # das Wachssiegel oben rechts, mit zwei Bändchen
    sx, sy = W - 30, 24
    draw.polygon([(sx - 4, sy + 6), (sx - 9, sy + 22), (sx - 5, sy + 20), (sx - 2, sy + 24), (sx, sy + 8)], fill=(0x86, 0x1c, 0x16, 255))
    draw.polygon([(sx + 3, sy + 6), (sx + 8, sy + 23), (sx + 4, sy + 21), (sx + 2, sy + 25), (sx, sy + 8)], fill=(0x9e, 0x22, 0x1a, 255))
    for r, col in ((11, (0x6e, 0x12, 0x0e, 255)), (10, (0xa8, 0x22, 0x1a, 255)), (8, (0xbd, 0x2c, 0x22, 255))):
        draw.ellipse((sx - r, sy - r, sx + r, sy + r), fill=col)
    # eingeprägt: eine kleine Spirale wie auf dem Rätselstein
    for i in range(30):
        a = i * 0.55
        rr = 1 + i * 0.2
        draw.point((sx + math.cos(a) * rr, sy + math.sin(a) * rr), fill=(0x78, 0x14, 0x10, 255))
    draw.arc((sx - 9, sy - 9, sx + 9, sy + 9), 200, 290, fill=(0xd8, 0x55, 0x48, 255))
    return img


def main() -> None:
    out = {
        "item/riddle_map": riddle_map(),
        "block/riddle_stone_side": riddle_stone_side(),
        "block/riddle_stone_top": riddle_stone_top(),
        "gui/riddle_map": riddle_gui(),
    }
    for key, img in out.items():
        path = TEX / (key + ".png")
        path.parent.mkdir(parents=True, exist_ok=True)
        img.save(path)
        print(key, img.size)
    if "--preview" in sys.argv:
        target = sys.argv[sys.argv.index("--preview") + 1]
        sheet = Image.new("RGBA", (16 * 12 * 3 + 40 + 256 * 2, 512), (40, 40, 44, 255))
        for i, key in enumerate(("item/riddle_map", "block/riddle_stone_side", "block/riddle_stone_top")):
            sheet.paste(out[key].resize((192, 192), Image.NEAREST), (10 + i * 200, 10), out[key].resize((192, 192), Image.NEAREST))
        gui = out["gui/riddle_map"].resize((512, 512), Image.NEAREST)
        sheet.paste(gui, (16 * 12 * 3 + 40, 0), gui)
        sheet.save(target)


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""
Die Kochstellen der großen Küche (1.0 Beta 9), selbst gezeichnet (16 × 16):

- kitchen_stove_side: die Ziegel des Küchenherds (warmrot, jeder Stein ein wenig anders, helle Fugen);
- kitchen_stove_front / _lit: vorn die gusseiserne Feuertür mit Nieten und Luftschlitzen, darüber eine Messingstange für das
  Geschirrtuch; brennt das Feuer, glühen die Schlitze;
- kitchen_stove_top: die gusseiserne Herdplatte mit zwei Kochringen und einem erhabenen Rand;
- kitchen_iron: Gusseisen für Pfanne und Griffe;
- bake_oven_clay: die Kuppel des Backofens aus Lehmziegeln (sandig, gerundet, unregelmäßig);
- bake_oven_front / _lit: die Stirnwand mit dem gewölbten Feuermaul (darin durchsichtig – dahinter liegt die Glut);
- bake_oven_embers / _lit: die Glut im Ofen (kalt: dunkle Asche mit ein paar Funken; brennend: helle Flammen);
- cutting_board: das Schneidebrett aus Ahorn mit Jahresringen und Messerspuren.

Aufruf (aus dem Projektordner):  python3 tools/write_textures.py kitchen_textures
Vorschau:                        python3 tools/kitchen_textures.py VORSCHAU.png
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path
from typing import Callable

from PIL import Image

RGBA = tuple[int, int, int, int]
CLEAR = (0, 0, 0, 0)


def hexc(value: str) -> RGBA:
    value = value.lstrip("#")
    return int(value[0:2], 16), int(value[2:4], 16), int(value[4:6], 16), 255


def shade(c: RGBA, f: float, jitter: int = 0, rnd: random.Random | None = None) -> RGBA:
    j = rnd.randint(-jitter, jitter) if rnd and jitter else 0
    return tuple(max(0, min(255, round(v * f) + j)) for v in c[:3]) + (c[3],)  # type: ignore[return-value]


def mix(a: RGBA, b: RGBA, t: float) -> RGBA:
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(4))  # type: ignore[return-value]


BRICK = [hexc("#7a2e20"), hexc("#923a28"), hexc("#a8472f"), hexc("#b85a3a"), hexc("#c66c48")]
MORTAR = hexc("#c8b8a0")
MORTAR_DARK = hexc("#a8987e")
IRON = [hexc("#16161b"), hexc("#222329"), hexc("#2e3037"), hexc("#3c3f48"), hexc("#4f535e"), hexc("#686d7a")]
BRASS = [hexc("#6a4a18"), hexc("#9a7428"), hexc("#c89c3c"), hexc("#ecc868"), hexc("#fff0b0")]
EMBER = [hexc("#5a1206"), hexc("#a8280c"), hexc("#e05a14"), hexc("#ff9a2a"), hexc("#ffd860"), hexc("#fff6c0")]
CLAY = [hexc("#6e4024"), hexc("#86522e"), hexc("#9e6638"), hexc("#b57c48"), hexc("#c8925a"), hexc("#d8a870")]
CLAY_MORTAR = hexc("#5a3a26")
ASH = [hexc("#18120e"), hexc("#241a14"), hexc("#30241c"), hexc("#3e3026")]
MAPLE = [hexc("#9a6a3a"), hexc("#b5824c"), hexc("#c8975e"), hexc("#d8aa70"), hexc("#e6be86")]


def brick_wall(seed: int, palette=BRICK, mortar=MORTAR, rows: int = 4, width: int = 8) -> Image.Image:
    """Ziegel in Reihen von {@code rows} Pixeln (die letzte ist Fuge), versetzt; jeder Stein in eigener Helligkeit."""
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16))
    tone = {}
    for y in range(16):
        row = y // rows
        offset = (width // 2) * (row % 2)
        for x in range(16):
            gx = (x + offset) % 16
            stone = (row, gx // width)
            if stone not in tone:
                tone[stone] = rnd.choice((1, 2, 2, 3, 3))
            if y % rows == rows - 1 or gx % width == width - 1:
                img.putpixel((x, y), shade(mortar, 1.0 if (x + y) % 3 else 0.92, 3, rnd))
                continue
            lvl = tone[stone]
            ly = y % rows
            if ly == 0:
                lvl = min(4, lvl + 1)       # oben im Licht
            if gx % width == 0:
                lvl = min(4, lvl + 1)
            if rnd.random() < 0.12:
                lvl = max(0, lvl - 1)       # Narben
            img.putpixel((x, y), shade(palette[lvl], 1.0, 4, rnd))
    return img


def iron(seed: int, base: int = 2) -> Image.Image:
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            lvl = base + (1 if rnd.random() < 0.18 else 0) - (1 if rnd.random() < 0.12 else 0)
            img.putpixel((x, y), shade(IRON[max(0, min(5, lvl))], 1.0, 3, rnd))
    return img


def stove_side() -> Image.Image:
    img = brick_wall(9101)
    # unten ein dunkler Sockel
    rnd = random.Random(9102)
    for x in range(16):
        img.putpixel((x, 15), shade(BRICK[0], 0.85, 3, rnd))
    return img


def stove_front(lit: bool) -> Image.Image:
    img = brick_wall(9103)
    rnd = random.Random(9104)
    # die Messingstange für das Geschirrtuch, an zwei Haltern
    for x in range(1, 15):
        img.putpixel((x, 2), BRASS[3] if x < 8 else BRASS[2])
        img.putpixel((x, 3), BRASS[1])
    for x in (1, 14):
        img.putpixel((x, 1), BRASS[2])
        img.putpixel((x, 4), BRASS[0])
    # die Feuertür: x 4..11, y 6..13
    for y in range(6, 14):
        for x in range(4, 12):
            edge = x in (4, 11) or y in (6, 13)
            if edge:
                c = IRON[4] if (x == 4 or y == 6) else IRON[1]
            else:
                c = IRON[3] if (x + y) % 5 else IRON[2]
            img.putpixel((x, y), shade(c, 1.0, 2, rnd))
    for x, y in ((5, 7), (10, 7), (5, 12), (10, 12)):
        img.putpixel((x, y), IRON[5])            # Nieten
    # Luftschlitze
    for y in (9, 11):
        for x in range(6, 10):
            if lit:
                img.putpixel((x, y), EMBER[4] if 7 <= x <= 8 else EMBER[3])
            else:
                img.putpixel((x, y), IRON[0])
    if lit:
        for x in range(6, 10):
            img.putpixel((x, 10), shade(EMBER[1], 1.0))
    # der Griff aus Messing
    img.putpixel((10, 9), BRASS[3])
    img.putpixel((10, 10), BRASS[1])
    # unten der dunkle Sockel
    for x in range(16):
        img.putpixel((x, 15), shade(BRICK[0], 0.85, 3, rnd))
    return img


def stove_top() -> Image.Image:
    img = iron(9105, base=2)
    # erhabener Rand
    for i in range(16):
        img.putpixel((i, 0), IRON[4])
        img.putpixel((0, i), IRON[4])
        img.putpixel((i, 15), IRON[1])
        img.putpixel((15, i), IRON[1])
    # zwei Kochringe
    for cx, cy, r in ((5.0, 10.5, 3.4), (11.0, 5.0, 3.4)):
        for y in range(16):
            for x in range(16):
                d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
                lit = (x + 0.5 - cx) + (y + 0.5 - cy) < 0
                if abs(d - r) < 0.6:
                    img.putpixel((x, y), IRON[5] if lit else IRON[3])
                elif d < r - 0.6:
                    img.putpixel((x, y), IRON[1] if abs(d - r * 0.5) < 0.5 else IRON[2])
                if abs(d - (r + 1.0)) < 0.5 and not lit:
                    img.putpixel((x, y), IRON[0])
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        img.putpixel((x, y), IRON[5])
    return img


def clay(seed: int = 9106) -> Image.Image:
    """Lehmziegel: kurze, gerundete Steine in unregelmäßigen Reihen, dunkle Fugen."""
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16))
    heights = [4, 3, 4, 5]
    y0 = 0
    for r, h in enumerate(heights):
        x0 = rnd.randint(0, 4)
        widths = []
        total = 0
        while total < 16:
            w = rnd.choice((5, 6, 7))
            widths.append(w)
            total += w
        x = x0
        for w in widths:
            tone = rnd.choice((2, 2, 3, 3, 4))
            for dy in range(h):
                for dx in range(w):
                    px = (x + dx) % 16
                    py = y0 + dy
                    if py >= 16:
                        continue
                    if dy == h - 1 or dx == w - 1:
                        img.putpixel((px, py), shade(CLAY_MORTAR, 1.0, 4, rnd))
                        continue
                    lvl = tone + (1 if dy == 0 else 0) - (1 if dy == h - 2 else 0)
                    if (dx == 0 or dx == w - 2) and (dy == 0 or dy == h - 2):
                        lvl -= 1            # gerundete Ecken
                    if rnd.random() < 0.15:
                        lvl -= 1
                    img.putpixel((px, py), shade(CLAY[max(0, min(5, lvl))], 1.0, 5, rnd))
            x += w
        y0 += h
    return img


PLASTER = [hexc("#7e5a3c"), hexc("#98714c"), hexc("#ae855c"), hexc("#c09a6e"), hexc("#d0ad82"), hexc("#dcbf96")]


def plaster(seed: int = 9112) -> Image.Image:
    """Lehmputz: hell und warm, weich gefleckt, mit Steinchen, Strohfasern und ein paar feinen Rissen – keine Fugen (sonst sähe
    die Kuppel aus wie Holz)."""
    rnd = random.Random(seed)
    # weiche Flecken: grobes Rauschen, auf 16 × 16 verwischt
    coarse = [[rnd.random() for _ in range(5)] for _ in range(5)]

    def blot(x: float, y: float) -> float:
        gx, gy = x / 4.0, y / 4.0
        x0, y0 = int(gx) % 4, int(gy) % 4
        fx, fy = gx - int(gx), gy - int(gy)
        fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
        a = coarse[y0][x0] * (1 - fx) + coarse[y0][x0 + 1] * fx
        b = coarse[y0 + 1][x0] * (1 - fx) + coarse[y0 + 1][x0 + 1] * fx
        return a * (1 - fy) + b * fy

    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            v = blot(x, y)
            lvl = 4 if v > 0.68 else 3 if v > 0.36 else 2
            if rnd.random() < 0.10:
                lvl += rnd.choice((-1, 1))
            img.putpixel((x, y), shade(PLASTER[max(0, min(5, lvl))], 1.0, 4, rnd))
    # Steinchen (dunkel, mit hellem Glanzpunkt) und Strohfasern (hell, schräg)
    for _ in range(5):
        x, y = rnd.randrange(16), rnd.randrange(16)
        img.putpixel((x, y), shade(PLASTER[1], 1.0, 3, rnd))
        img.putpixel(((x + 1) % 16, y), shade(PLASTER[0], 1.0, 3, rnd))
    for _ in range(3):
        x, y = rnd.randrange(16), rnd.randrange(16)
        for i in range(3):
            img.putpixel(((x + i) % 16, (y + i // 2) % 16), PLASTER[5])
    # zwei feine Risse
    for x0, y0, steps in ((2, 3, 5), (11, 10, 4)):
        x, y = x0, y0
        for _ in range(steps):
            img.putpixel((x % 16, y % 16), shade(PLASTER[0], 0.95))
            x += rnd.choice((0, 1, 1))
            y += 1
    return img


def arch(x: int, y: int) -> bool:
    """Das Feuermaul der Stirnwand (in Texturkoordinaten): unten offen, oben ein runder Bogen."""
    if not 5 <= x <= 10 or y > 12:
        return False
    if y >= 8:
        return True
    return math.hypot(x + 0.5 - 8.0, y + 0.5 - 8.4) <= 3.1


def oven_front(lit: bool) -> Image.Image:
    """Die Stirn: Lehmputz, um das Feuermaul ein Bogen aus Ziegeln (zwei Steine tief, Fugen strahlenförmig), darunter eine
    Schwelle aus Stein; über dem Maul Ruß. Brennt das Feuer, liegt sein Schein auf den Steinen."""
    img = plaster(9107)
    rnd = random.Random(9108)
    cx, cy = 8.0, 8.4
    for y in range(16):
        for x in range(16):
            if arch(x, y):
                img.putpixel((x, y), CLEAR)
                continue
            near = min((math.hypot(x - ax, y - ay) for ax in range(5, 11) for ay in range(3, 13) if arch(ax, ay)), default=99.0)
            if near <= 2.3 and y <= 12:
                # Ziegel im Bogen: die Fuge folgt dem Winkel um die Mitte des Bogens
                angle = math.atan2(y + 0.5 - cy, x + 0.5 - cx)
                seam = (angle * 9.0 / math.pi) % 2.0 < 0.38 and y < 9
                ring = near > 1.3
                if seam:
                    c = MORTAR_DARK
                else:
                    c = BRICK[2 if ring else 3] if (int(angle * 9.0 / math.pi) % 2) else BRICK[1 if ring else 2]
                if lit:
                    c = mix(c, EMBER[3], 0.38 if not ring else 0.18)
                elif not ring and y < 9:
                    c = mix(c, ASH[1], 0.45)        # vom Rauch geschwärzt
                img.putpixel((x, y), shade(c, 1.0, 3, rnd))
            elif not lit and 2 <= y <= 4 and 4 <= x <= 11 and rnd.random() < 0.5:
                img.putpixel((x, y), shade(mix(PLASTER[2], ASH[2], 0.4), 1.0, 3, rnd))
    return img


def embers(lit: bool) -> Image.Image:
    """Hinter dem Feuermaul: kalt Asche mit vereinzelten Funken, brennend lodernde Flammen über heller Glut."""
    rnd = random.Random(9109 + lit)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            if not lit:
                c = ASH[3] if y > 11 else ASH[1] if y > 7 else ASH[0]
                if y > 11 and rnd.random() < 0.08:
                    c = EMBER[1]
                img.putpixel((x, y), shade(c, 1.0, 3, rnd))
                continue
            # Flammen: von unten nach oben heller zu dunkler, zungenförmig
            flame = 15 - y - 4 * (0.5 + 0.5 * math.sin(x * 1.3 + 0.7)) - rnd.random() * 2
            if y >= 13:
                c = EMBER[5] if rnd.random() < 0.3 else EMBER[4]
            elif flame > 6:
                c = EMBER[4]
            elif flame > 3:
                c = EMBER[3]
            elif flame > 0:
                c = EMBER[2]
            else:
                c = mix(ASH[1], EMBER[1], 0.5)
            img.putpixel((x, y), c)
    return img


def cutting_board() -> Image.Image:
    """Ahorn mit Jahresringen (sanfte Bögen) und ein paar feinen Messerspuren."""
    rnd = random.Random(9110)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            ring = math.sin((y * 0.9 + 0.35 * math.sin(x * 0.5)) * 1.4)
            lvl = 3 if ring > 0.55 else 2 if ring > -0.4 else 1 if ring > -0.85 else 2
            if x in (0, 15) or y in (0, 15):
                lvl = 1
            img.putpixel((x, y), shade(MAPLE[lvl], 1.0, 3, rnd))
    for x0, y0, length in ((3, 4, 6), (8, 9, 5), (5, 12, 4)):
        for i in range(length):
            img.putpixel((x0 + i, y0 - i // 3), MAPLE[4])
    return img


def build(put: Callable[[str, Image.Image], None]) -> None:
    put("block/kitchen_stove_side", stove_side())
    put("block/kitchen_stove_front", stove_front(False))
    put("block/kitchen_stove_front_lit", stove_front(True))
    put("block/kitchen_stove_top", stove_top())
    put("block/kitchen_iron", iron(9111, base=2))
    put("block/bake_oven_clay", plaster())
    put("block/bake_oven_front", oven_front(False))
    put("block/bake_oven_front_lit", oven_front(True))
    put("block/bake_oven_embers", embers(False))
    put("block/bake_oven_embers_lit", embers(True))
    put("block/cutting_board", cutting_board())


if __name__ == "__main__":
    images: dict[str, Image.Image] = {}
    build(lambda key, img: images.__setitem__(key.split("/")[-1], img))
    zoom = 10
    cols = 6
    sheet = Image.new("RGBA", (cols * (16 * zoom + 8) + 8, ((len(images) + cols - 1) // cols) * (16 * zoom + 8) + 8), (120, 120, 120, 255))
    for i, img in enumerate(images.values()):
        big = img.resize((16 * zoom, 16 * zoom), Image.NEAREST)
        sheet.alpha_composite(big, (8 + (i % cols) * (16 * zoom + 8), 8 + (i // cols) * (16 * zoom + 8)))
    sheet.save(sys.argv[1] if len(sys.argv) > 1 else "kitchen_textures.png")

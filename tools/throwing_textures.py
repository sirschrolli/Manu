#!/usr/bin/env python3
"""Wurfwaffen (2.5.0): Wurfmesser, Wurfbeil (Franziska), Wurfspeer und Bola – die Bilder im Inventar (in der Hand werden sie
plastisch, siehe tools/relief_models.py). Den Wurfspeer hält man wie die Speere von Minecraft: lang, nach einem eigenen Bild in
doppelter Auflösung (32 x 32, die Spitze links oben).

Aufruf: python3 tools/throwing_textures.py [--preview DATEI]
"""
import math
import os
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX = os.path.join(ROOT, "src/main/resources/assets/kingdomsatwar/textures")


def hexc(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


STEEL = [hexc("#eef2f6"), hexc("#c3cad3"), hexc("#98a1ad"), hexc("#6d7682"), hexc("#454c57")]
WOOD = [hexc("#c9945a"), hexc("#a8743f"), hexc("#7d5329"), hexc("#553718")]
LEATHER = [hexc("#9a5a34"), hexc("#7a4224"), hexc("#552c16"), hexc("#3a1d0e")]
IRON = [hexc("#b9b9b9"), hexc("#8c8c8c"), hexc("#5e5e5e"), hexc("#3c3c3c")]
CORD = [hexc("#d9c49a"), hexc("#b39b6c"), hexc("#7e6a44")]
OUTLINE = hexc("#26221e")


def blank(size=16):
    return Image.new("RGBA", (size, size))


def put(img, x, y, c):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), c)


def diag(x0, y0, length):
    """Die Pixel einer Diagonale von links unten nach rechts oben (x steigt, y fällt)."""
    return [(x0 + i, y0 - i) for i in range(length)]


def outline(img, color=OUTLINE):
    """Ein dunkler Rand um alles, was schon gemalt ist (nur nach außen, in die Lücken)."""
    px = img.load()
    w, h = img.size
    filled = {(x, y) for y in range(h) for x in range(w) if px[x, y][3] > 0}
    for (x, y) in list(filled):
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nx, ny = x + dx, y + dy
            if 0 <= nx < w and 0 <= ny < h and (nx, ny) not in filled:
                px[nx, ny] = color


# -----------------------------------------------------------------------------
# Wurfmesser: eine schlanke Klinge ohne Parierstange, der Griff mit Leder umwickelt, am Ende ein Ring
# -----------------------------------------------------------------------------

def knife():
    img = blank()
    # die Klinge: zwei Pixel breit, oben die Schneide hell, unten der Rücken dunkler, die Spitze fein
    for i, (x, y) in enumerate(diag(7, 8, 6)):
        put(img, x, y, STEEL[0] if i > 3 else STEEL[1])
        put(img, x, y + 1, STEEL[2] if i < 5 else STEEL[3])
    put(img, 13, 2, STEEL[0])
    put(img, 13, 3, STEEL[2])
    put(img, 14, 1, STEEL[1])
    # der Übergang: ein Band aus Eisen
    put(img, 6, 9, IRON[2])
    put(img, 6, 10, IRON[3])
    put(img, 7, 9, IRON[1])
    # der Griff: Leder, in Windungen
    for i, (x, y) in enumerate(diag(3, 12, 3)):
        put(img, x, y, LEATHER[1] if i % 2 == 0 else LEATHER[0])
        put(img, x, y + 1, LEATHER[2])
    # der Ring am Ende
    for (x, y), c in {(1, 13): IRON[1], (2, 13): IRON[0], (1, 14): IRON[2], (2, 15): IRON[3], (3, 14): IRON[2]}.items():
        put(img, x, y, c)
    img.putpixel((2, 14), (0, 0, 0, 0))
    outline(img)
    return img


# -----------------------------------------------------------------------------
# Wurfbeil (Franziska): ein kurzer Stiel, oben ein geschwungener Kopf mit breiter, heller Schneide
# -----------------------------------------------------------------------------

def axe():
    img = blank()
    # der Stiel: von links unten bis unter den Kopf
    for i, (x, y) in enumerate(diag(2, 13, 10)):
        put(img, x, y, WOOD[0] if i % 3 else WOOD[1])
        put(img, x, y + 1, WOOD[2])
    # der Kopf: am oberen Ende des Stiels, nach links oben: am Hals schmal, zur Schneide hin breit, die Schneide gebogen
    px, py = 11.0, 4.5
    n = (-1.0 / math.sqrt(2.0), -1.0 / math.sqrt(2.0))
    h = (1.0 / math.sqrt(2.0), -1.0 / math.sqrt(2.0))
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - px, y + 0.5 - py
            u = dx * n[0] + dy * n[1]
            v = dx * h[0] + dy * h[1]
            width = 0.9 + 0.5 * max(0.0, u)
            edge = 5.6 - 0.12 * v * v
            if -0.6 <= u <= edge and abs(v + 0.15 * u) <= width:
                if u > edge - 1.3:
                    c = STEEL[0]
                elif u > edge - 2.6:
                    c = STEEL[1] if v < 0.4 else STEEL[2]
                else:
                    c = STEEL[2] if v < 0.0 else STEEL[3]
                put(img, x, y, c)
    # der Stiel ragt oben ein Stück durch den Kopf
    put(img, 12, 3, WOOD[1])
    put(img, 13, 2, WOOD[2])
    outline(img)
    return img


# -----------------------------------------------------------------------------
# Wurfspeer: ein langer Schaft aus Esche, oben eine blattförmige Spitze, in der Mitte eine Lederwicklung zum Greifen
# -----------------------------------------------------------------------------

def javelin():
    img = blank()
    for i, (x, y) in enumerate(diag(1, 15, 11)):
        put(img, x, y, WOOD[0] if i % 4 else WOOD[1])
    # die Wicklung in der Mitte
    for (x, y) in diag(5, 11, 3):
        put(img, x, y, LEATHER[1])
    put(img, 6, 10, LEATHER[0])
    # die Spitze: blattförmig, mit Grat
    tip = {(11, 4): STEEL[2], (12, 3): STEEL[1], (13, 2): STEEL[0], (14, 1): STEEL[0], (12, 4): STEEL[3], (11, 3): STEEL[1],
           (13, 3): STEEL[2], (12, 2): STEEL[0], (15, 0): STEEL[1], (13, 1): STEEL[1], (14, 2): STEEL[2]}
    for (x, y), c in tip.items():
        put(img, x, y, c)
    put(img, 10, 5, IRON[2])
    outline(img)
    return img


def javelin_in_hand():
    """Der Wurfspeer in der Hand (32 x 32): die Spitze links oben, der Schaft schräg nach rechts unten, die Wicklung dort, wo die
    Speere von Minecraft ihren Griff haben (so sitzt er in deren Haltung richtig in der Faust).

    Entlang der Diagonale zählt s = x + y (2: die Spitze, 60: das Ende), quer dazu d = x - y (der Schaft liegt bei d = 0 und 1:
    ein Pixel je Schrägreihe, wie bei Minecraft)."""
    img = blank(32)

    def half(s):
        """Halbe Breite (in d) an der Stelle s – die Spitze blattförmig, dann die Tülle, der Schaft, am Ende ein Schuh."""
        if s <= 3:
            return 0.5
        if s <= 13:
            return 0.5 + min(2.0, (s - 3) * 0.45)
        if s <= 16:
            return 1.5
        if s <= 19:
            return 1.5 if s % 2 else 0.5
        if s >= 57:
            return 1.5 if s % 2 == 0 else 0.5
        return 0.5

    for s in range(2, 61):
        hw = half(s)
        for x in range(32):
            y = s - x
            if not 0 <= y < 32:
                continue
            d = x - y
            off = d - 0.5
            if abs(off) > hw:
                continue
            lit = off > 0
            edge = abs(off) > hw - 1.0
            if s <= 16:
                # die Spitze: hell geschliffene Schneiden, dunkler Grat
                if s <= 3:
                    c = STEEL[0]
                elif edge:
                    c = STEEL[0] if lit else STEEL[2]
                else:
                    c = STEEL[1] if lit else STEEL[3]
            elif s <= 19:
                c = IRON[1] if lit else IRON[2]
            elif s >= 57:
                c = IRON[1] if lit else IRON[3]
            elif 33 <= s <= 45:
                # die Lederwicklung: Windungen
                c = LEATHER[0] if (s // 2) % 2 == 0 else LEATHER[1]
                if not lit:
                    c = LEATHER[2] if (s // 2) % 2 == 0 else LEATHER[3]
            else:
                c = WOOD[0] if lit else (WOOD[2] if s % 9 == 0 else WOOD[1])
            put(img, x, y, c)
    outline(img)
    return img


# -----------------------------------------------------------------------------
# Bola: drei mit Leder umschlagene Gewichte an Schnüren, die sich in einem Knoten treffen
# -----------------------------------------------------------------------------

def bola():
    img = blank()
    knot = (7, 6)
    weights = [(3, 12), (12, 11), (8, 2)]
    for (wx, wy) in weights:
        steps = max(abs(wx - knot[0]), abs(wy - knot[1]))
        for s in range(steps + 1):
            t = s / steps
            x = round(knot[0] + (wx - knot[0]) * t)
            y = round(knot[1] + (wy - knot[1]) * t)
            put(img, x, y, CORD[1] if s % 2 else CORD[0])
    for (wx, wy) in weights:
        for dy in range(-1, 2):
            for dx in range(-1, 2):
                if abs(dx) + abs(dy) <= 1 or (dx, dy) == (1, 1):
                    shade = 0 if dx + dy < 0 else 1 if dx + dy == 0 else 2
                    put(img, wx + dx, wy + dy, LEATHER[shade])
        put(img, wx - 1, wy - 1, LEATHER[0])
        put(img, wx, wy - 1, IRON[0])
    put(img, knot[0], knot[1], CORD[2])
    put(img, knot[0] + 1, knot[1], CORD[2])
    outline(img)
    return img


def main():
    out = {
        "item/throwing_knife.png": knife(),
        "item/throwing_axe.png": axe(),
        "item/javelin.png": javelin(),
        "item/javelin_in_hand.png": javelin_in_hand(),
        "item/bola.png": bola(),
    }
    if "--preview" in sys.argv:
        path = sys.argv[sys.argv.index("--preview") + 1]
        scale = 10
        size = 32 * scale
        sheet = Image.new("RGBA", ((size + 12) * len(out) + 12, size + 12), (54, 58, 66, 255))
        for i, img in enumerate(out.values()):
            sheet.alpha_composite(img.resize((size, size), Image.NEAREST), (6 + i * (size + 12), 6))
        sheet.save(path)
        print("Vorschau:", path)
        return
    for name, img in out.items():
        path = os.path.join(TEX, name)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        img.save(path)
        print("geschrieben:", os.path.relpath(path, ROOT))


if __name__ == "__main__":
    main()

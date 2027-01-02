#!/usr/bin/env python3
"""Dorffeste (2.4.3): die Leckereien der vier Feste (Maibowle, Stockbrot, Liebesapfel, gebrannte Mandeln) und das Bild der
Wimpelketten über dem Dorfplatz (ein weißer Wimpel und ein Stück Schnur – die Farbe gibt erst der Festplatz).

Aufruf: python3 tools/festival_textures.py [--preview DATEI]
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


def shape(test):
    """Die Pixel (x, y) eines 16er-Bilds, deren Mitte die Form trifft."""
    return {(x, y) for y in range(16) for x in range(16) if test(x + 0.5, y + 0.5)}


def edge(pixels):
    """Die Randpixel einer Form (mindestens ein Nachbar liegt außerhalb)."""
    return {(x, y) for (x, y) in pixels if any((x + dx, y + dy) not in pixels for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))}


# -----------------------------------------------------------------------------
# Maibowle: eine bauchige Karaffe, hellgrün-gelb gefüllt, mit Erdbeeren und einem Waldmeisterzweig im Hals
# -----------------------------------------------------------------------------

def maibowle():
    img = Image.new("RGBA", (16, 16))
    p = img.load()
    outline = hexc("#4f5a4a")
    glass = hexc("#cfd8c4")
    shine = hexc("#f4f8f0")
    drink = [hexc("#e2ef8a"), hexc("#cfe26a"), hexc("#b4cc4e"), hexc("#93ae36")]
    red, dark_red, seed = hexc("#e0303a"), hexc("#a81c2a"), hexc("#ffd6c8")
    leaf, leaf_dark, stem = hexc("#6fbf3e"), hexc("#3f7f24"), hexc("#4f8f2c")

    body = shape(lambda x, y: ((x - 8.0) / 5.7) ** 2 + ((y - 10.3) / 4.9) ** 2 <= 1.0)
    neck = shape(lambda x, y: 6.0 <= x <= 10.0 and 3.0 <= y <= 7.0)
    rim = {(x, 3) for x in range(5, 11)}
    glass_px = body | neck | rim
    for (x, y) in glass_px:
        p[x, y] = glass
    level = 8
    for (x, y) in body:
        if y >= level:
            t = (x - 2.5) / 11.0
            shade = 0 if t < 0.3 else 1 if t < 0.6 else 2
            if y >= 13:
                shade = min(3, shade + 1)
            p[x, y] = drink[shade]
    # die Oberfläche: ein hellerer Streif
    for x in range(3, 13):
        if (x, level) in body:
            p[x, level] = drink[0]
    # Glanz links auf dem Glas
    for (x, y) in ((4, 9), (4, 10), (4, 11), (5, 7), (5, 8)):
        if (x, y) in body:
            p[x, y] = shine
    for (x, y) in edge(glass_px):
        p[x, y] = outline
    # Erdbeeren: zwei Hälften schwimmen oben, eine ist untergegangen
    for (x, y), c in {(6, 8): red, (7, 8): red, (6, 9): dark_red, (7, 9): red, (10, 9): red, (11, 9): dark_red, (10, 10): dark_red,
                      (8, 12): red, (9, 12): dark_red}.items():
        p[x, y] = c
    p[6, 9] = seed
    p[10, 9] = seed
    # der Waldmeisterzweig: der Stiel im Hals, oben ein Quirl aus Blättern
    for y in range(4, 8):
        p[8, y] = stem
    for (x, y), c in {(6, 1): leaf, (7, 1): leaf_dark, (9, 1): leaf_dark, (10, 1): leaf, (5, 2): leaf_dark, (6, 2): leaf, (7, 2): leaf,
                      (8, 2): stem, (9, 2): leaf, (10, 2): leaf, (11, 2): leaf_dark, (8, 0): leaf, (7, 3): leaf, (9, 3): leaf_dark,
                      (8, 3): stem}.items():
        p[x, y] = c
    return img


# -----------------------------------------------------------------------------
# Stockbrot: Teig, um einen Haselstecken gewickelt und über dem Feuer gebacken – hell und knusprig gebräunt
# -----------------------------------------------------------------------------

def stockbrot():
    img = Image.new("RGBA", (16, 16))
    p = img.load()
    wood, wood_dark, wood_light = hexc("#8b6a3c"), hexc("#5a4024"), hexc("#b08a52")
    dough = [hexc("#f6d690"), hexc("#e4b062"), hexc("#c98a3c"), hexc("#9a5c22")]
    outline = hexc("#4a2a10")
    # der Stecken: von links unten (1, 15) nach rechts oben (15, 1)
    ax, ay = 1.0, 15.0
    ux, uy = 1.0 / math.sqrt(2.0), -1.0 / math.sqrt(2.0)
    length = 14.0 * math.sqrt(2.0)

    def frame(x, y):
        dx, dy = x - ax, y - ay
        return (dx * ux + dy * uy) / length, dx * uy - dy * ux

    stick = {(x, y) for y in range(16) for x in range(16)
             if 0.0 <= frame(x + 0.5, y + 0.5)[0] <= 1.0 and abs(frame(x + 0.5, y + 0.5)[1]) <= 0.75}
    for (x, y) in stick:
        p[x, y] = wood_light if frame(x + 0.5, y + 0.5)[1] < 0 else wood
    for (x, y) in edge(stick):
        p[x, y] = wood_dark
    # der Teig: dick um den oberen Teil gewickelt, in schrägen Windungen, hinten (rechts unten) dunkler gebacken
    bread = set()
    for y in range(16):
        for x in range(16):
            t, d = frame(x + 0.5, y + 0.5)
            if 0.34 <= t <= 0.9 and abs(d) <= 2.6 - max(0.0, (t - 0.8) * 14.0) - max(0.0, (0.42 - t) * 14.0):
                bread.add((x, y))
    for (x, y) in bread:
        t, d = frame(x + 0.5, y + 0.5)
        band = (t * length + d * 0.9) % 3.0
        shade = 0 if band < 1.2 else 1 if band < 2.2 else 2
        if d > 1.2:
            shade = min(3, shade + 1)
        p[x, y] = dough[shade]
    for (x, y) in edge(bread):
        t, d = frame(x + 0.5, y + 0.5)
        p[x, y] = outline if d > 0 else dough[2]
    return img


# -----------------------------------------------------------------------------
# Liebesapfel: ein Apfel in rotem, glänzendem Zuckerguss, auf einem Holzstäbchen
# -----------------------------------------------------------------------------

def liebesapfel():
    img = Image.new("RGBA", (16, 16))
    p = img.load()
    wood, wood_dark = hexc("#d8b47a"), hexc("#9a7444")
    reds = [hexc("#ff8a8a"), hexc("#f0303c"), hexc("#c8102e"), hexc("#8e0a20"), hexc("#5c0614")]
    white = hexc("#fff2f2")
    apple = shape(lambda x, y: ((x - 8.0) / 5.6) ** 2 + ((y - 10.0) / 5.1) ** 2 <= 1.0 and not (abs(x - 8.0) < 1.2 and y < 5.6))
    for (x, y) in apple:
        # Licht von links oben
        lx, ly = (x + 0.5 - 6.0) / 6.0, (y + 0.5 - 7.5) / 6.0
        d = math.sqrt(lx * lx + ly * ly)
        shade = 1 if d < 0.45 else 2 if d < 0.95 else 3
        p[x, y] = reds[shade]
    for (x, y) in edge(apple):
        p[x, y] = reds[4] if x >= 7 or y >= 11 else reds[3]
    # der Glanz des Zuckergusses
    for (x, y), c in {(5, 7): white, (5, 8): reds[0], (6, 6): reds[0], (4, 9): reds[0], (10, 7): reds[0]}.items():
        p[x, y] = c
    # unten ist der Guss zu einem Rand zusammengelaufen
    for x in range(5, 11):
        if (x, 15) in apple or (x, 14) in apple:
            p[x, 15 if (x, 15) in apple else 14] = reds[4]
    # das Stäbchen
    for y in range(0, 6):
        p[8, y] = wood
        p[9, y] = wood_dark if y < 5 else reds[3]
    p[8, 5] = reds[2]
    return img


# -----------------------------------------------------------------------------
# Gebrannte Mandeln: eine Spitztüte aus rot-weiß gestreiftem Papier, oben voller glänzender, karamellisierter Mandeln
# -----------------------------------------------------------------------------

def mandeln():
    img = Image.new("RGBA", (16, 16))
    p = img.load()
    paper, paper_dark, stripe, stripe_dark = hexc("#f8f1e2"), hexc("#d9ccb2"), hexc("#d8343a"), hexc("#a41f28")
    outline = hexc("#5a3428")
    nut = [hexc("#dc9244"), hexc("#a8581e"), hexc("#743812"), hexc("#4a220a")]
    sugar = hexc("#f8e2b8")
    # die Tüte: oben offen (Zeile 6), unten spitz; Streifen laufen zur Spitze
    tip = (8.0, 15.8)
    cone = shape(lambda x, y: 6.0 <= y <= 15.6 and abs(x - 8.0) <= 5.4 * (15.8 - y) / 9.8 + 0.25)
    for (x, y) in cone:
        angle = math.atan2(x + 0.5 - tip[0], tip[1] - (y + 0.5))
        band = int(math.floor(angle / 0.17)) % 2
        right = x >= 8
        p[x, y] = (stripe_dark if right else stripe) if band else (paper_dark if right else paper)
    for (x, y) in edge(cone):
        p[x, y] = outline
    # der umgeschlagene Rand
    for x in range(2, 15):
        if (x, 6) in cone:
            p[x, 6] = paper if x < 8 else paper_dark
        if (x, 7) in cone and (x, 7) not in edge(cone):
            p[x, 7] = paper_dark
    # die Mandeln: glänzend karamellisiert, oben aus der Tüte gehäuft
    almonds = [(4.6, 5.0), (7.6, 4.8), (10.8, 5.0), (6.0, 2.9), (9.4, 2.8), (7.8, 1.0)]
    for (cx, cy) in almonds:
        px = shape(lambda x, y, cx=cx, cy=cy: ((x - cx) / 1.75) ** 2 + ((y - cy) / 1.2) ** 2 <= 1.0)
        for (x, y) in px:
            p[x, y] = nut[1] if x + 0.5 < cx + 0.4 else nut[2]
        for (x, y) in edge(px):
            if y + 0.5 > cy or x + 0.5 > cx + 0.9:
                p[x, y] = nut[3]
        hx, hy = int(cx - 0.6), int(cy - 0.4)
        p[hx, hy] = nut[0]
    for (x, y) in ((4, 4), (8, 4), (11, 4), (6, 2), (9, 2), (7, 0)):
        p[x, y] = sugar
    return img


# -----------------------------------------------------------------------------
# Die Wimpelkette: ein weißer Wimpel (unten spitz, oben ein Saum mit Naht) und ein Stück Schnur
# -----------------------------------------------------------------------------

def garland():
    img = Image.new("RGBA", (32, 32))
    p = img.load()
    for y in range(16):
        half = 8.0 * (1.0 - (y + 0.5) / 16.3)
        for x in range(16):
            if abs(x + 0.5 - 8.0) <= half:
                v = 246 - y * 2
                p[x, y] = (v, v, v, 255)
    # der Rand etwas dunkler (Stoff)
    for y in range(16):
        for x in range(16):
            if p[x, y][3] and any(not (0 <= x + dx < 16) or p[x + dx, y][3] == 0 for dx in (-1, 1)):
                v = p[x, y][0] - 26
                p[x, y] = (v, v, v, 255)
    # der Saum oben und die Naht darunter
    for x in range(16):
        p[x, 0] = (232, 232, 232, 255)
        p[x, 1] = (214, 214, 214, 255)
        if x % 2 == 0 and p[x, 2][3]:
            p[x, 2] = (200, 200, 200, 255)
    # die Schnur: ein weißes Feld (gefärbt wird sie beim Zeichnen)
    for y in range(0, 4):
        for x in range(16, 24):
            p[x, y] = (255, 255, 255, 255)
    return img


def main():
    out = {
        "item/may_punch.png": maibowle(),
        "item/stick_bread.png": stockbrot(),
        "item/candy_apple.png": liebesapfel(),
        "item/candied_almonds.png": mandeln(),
        "entity/festival/garland.png": garland(),
    }
    preview = None
    if "--preview" in sys.argv:
        preview = sys.argv[sys.argv.index("--preview") + 1]
    if preview:
        scale = 10
        names = [n for n in out if n.startswith("item/")]
        sheet = Image.new("RGBA", ((16 * scale + 12) * len(names) + 16 * scale * 2 + 24, 16 * scale + 12), (54, 58, 66, 255))
        for i, n in enumerate(names):
            sheet.alpha_composite(out[n].resize((16 * scale, 16 * scale), Image.NEAREST), (6 + i * (16 * scale + 12), 6))
        # der Wimpel in zwei Festfarben
        pennant = out["entity/festival/garland.png"].crop((0, 0, 16, 16))
        for j, tint in enumerate(((216, 52, 44), (143, 211, 244))):
            t = Image.new("RGBA", (16, 16))
            for y in range(16):
                for x in range(16):
                    r, g, b, a = pennant.getpixel((x, y))
                    t.putpixel((x, y), (r * tint[0] // 255, g * tint[1] // 255, b * tint[2] // 255, a))
            sheet.alpha_composite(t.resize((16 * scale, 16 * scale), Image.NEAREST), (6 + len(names) * (16 * scale + 12) + j * (16 * scale + 6), 6))
        sheet.save(preview)
        print("Vorschau:", preview)
        return
    for name, img in out.items():
        path = os.path.join(TEX, name)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        img.save(path)
        print("geschrieben:", os.path.relpath(path, ROOT))


if __name__ == "__main__":
    main()

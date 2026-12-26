#!/usr/bin/env python3
"""Rossharnische (2.5.1): Kettenharnisch, Stahlharnisch und Mithrilharnisch – die Bilder am Pferd (im Schnitt des Rossharnischs
von Minecraft, 64 x 64), die Gegenstandsbilder (mit einer Schabracken-Ebene, die die Farbe des Färbens annimmt) und die Schabracke
selbst (Tuch zum Einfärben, Saum und Lilien in Gold).

Schnitt des Pferdes (Würfel wie AbstractEquineModel, Flächen wie ModelPart.Cube; „oben“ im Spiel ist die DOWN-Fläche):
  Rumpf    (0,32) 10x10x22: Rücken [22,32)x[32,54], Seiten [0,22) und [32,54) x [54,64), Brust [22,32), Kruppe [54,64)
  Hals     (0,35) 4x12x7:   Seiten [0,7) und [11,18) x [42,54), Kehle [7,11), Mähnenseite [18,22)
  Kopf     (0,13) 6x5x7:    Stirn oben [7,13)x[13,20], Seiten [0,7) und [13,20) x [20,25) (Augen bei 4,21 und 15,21), vorn [7,13)
  Maul     (0,25) 4x5x5:    Nasenrücken [5,9)x[25,30]

Aufruf: python3 tools/barding_textures.py [--preview DATEI]
"""
import os
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX = os.path.join(ROOT, "src/main/resources/assets/kingdomsatwar/textures")


def hexc(h, a=255):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (a,)


STEEL = [hexc(c) for c in ("#f0f6fa", "#ccd4da", "#a9b2bc", "#828b96", "#5c6572", "#39424f", "#1a222f")]
MITHRIL = [hexc(c) for c in ("#f9fcff", "#e0edf9", "#cddcee", "#9cadbf", "#6e8192", "#435767", "#1b313f")]
CHAIN = [hexc(c) for c in ("#d4d8dc", "#a7adb3", "#7b828a", "#50575f", "#2c3136")]
LEATHER = [hexc(c) for c in ("#a4663b", "#84492a", "#5e321b", "#3d200f")]
BRASS = [hexc(c) for c in ("#f6dd94", "#d6a84a", "#9a7128")]
GOLD = [hexc(c) for c in ("#fff1b0", "#f0cc5c", "#c9952e", "#8c6418")]
CLEAR = (0, 0, 0, 0)


def put(img, x, y, c):
    if c is not None and 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), c)


# -----------------------------------------------------------------------------
# Muster
# -----------------------------------------------------------------------------

def plate(img, x0, y0, w, h, pal, seams=(), rivets=True, ridge=None, rivet_pal=None):
    """Eine Platte: oben ein heller Rand, unten ein dunkler, dazwischen von hell nach dunkel; Nähte (senkrecht) mit Nieten."""
    rp = rivet_pal or pal
    for y in range(h):
        for x in range(w):
            t = y / max(1, h - 1)
            c = pal[1] if t < 0.35 else pal[2] if t < 0.75 else pal[3]
            # ein schräger Glanz
            if (x + y) % 9 == 0 and 0 < y < h - 2:
                c = pal[0] if t < 0.5 else pal[1]
            if y == 0:
                c = pal[0]
            elif y == h - 1:
                c = pal[5]
            elif y == h - 2:
                c = pal[4]
            if x in seams:
                c = pal[4] if 0 < y < h - 1 else c
            if ridge is not None and x == ridge and 0 < y < h - 2:
                c = pal[0]
            if ridge is not None and x == ridge + 1 and 0 < y < h - 2:
                c = pal[3]
            put(img, x0 + x, y0 + y, c)
    if rivets:
        for sx in (1,) + tuple(s + 1 for s in seams) + (w - 2,):
            for sy in (1, h - 3):
                if 0 <= sx < w and 0 < sy < h - 1:
                    put(img, x0 + sx, y0 + sy, rp[0])


def lames(img, x0, y0, w, h, pal, band=3):
    """Waagerechte Schuppenbänder (der Halsschutz): jedes Band oben hell, unten im Schatten des nächsten."""
    for y in range(h):
        k = y % band
        for x in range(w):
            if k == 0:
                c = pal[0] if x % 3 else pal[1]
            elif k == band - 1:
                c = pal[4]
            else:
                c = pal[2] if (x + y) % 5 else pal[1]
            put(img, x0 + x, y0 + y, c)
        # Nieten am Rand jedes Bandes
        if k == 1:
            put(img, x0, y0 + y, pal[0])
            put(img, x0 + w - 1, y0 + y, pal[0])


def mail(img, x0, y0, w, h, pal=CHAIN, top_light=True):
    """Kettengeflecht: versetzte Ringe (2 x 2), oben heller."""
    for y in range(h):
        for x in range(w):
            ox = (x + (y // 2) % 2) % 2
            oy = y % 2
            shade = (0, 1, 1, 3)[oy * 2 + ox]
            if top_light and y > h * 0.6:
                shade = min(4, shade + 1)
            put(img, x0 + x, y0 + y, pal[shade])


def leather(img, x0, y0, w, h, studs=None, pal=LEATHER):
    for y in range(h):
        for x in range(w):
            c = pal[1] if (x * 3 + y * 5) % 7 else pal[2]
            if y == 0:
                c = pal[0]
            elif y == h - 1:
                c = pal[3]
            put(img, x0 + x, y0 + y, c)
    if studs:
        for (sx, sy) in studs:
            put(img, x0 + sx, y0 + sy, studs_pal[0])


studs_pal = STEEL


def clear(img, x0, y0, w, h):
    for y in range(h):
        for x in range(w):
            put(img, x0 + x, y0 + y, CLEAR)


def eye_holes(img, pal):
    """Augenlöcher in den Wangenplatten (Augen des Pferdes bei 4,21 und 15,21), mit einem Wulst darum."""
    for (ex, ey) in ((4, 21), (15, 21)):
        for dx in (-1, 0, 1):
            for dy in (-1, 0):
                put(img, ex + dx, ey + dy, CLEAR)
        for dx in (-2, 2):
            put(img, ex + dx, ey, pal[4])
            put(img, ex + dx, ey - 1, pal[0])


def filigree(img, x0, y0, w, h, pal=GOLD):
    """Goldene Ranken: ein Rahmen einen Pixel innerhalb des Randes, in den Ecken eingerollt."""
    for x in range(1, w - 1):
        if x % 4 != 0:
            put(img, x0 + x, y0 + 1, pal[1])
            put(img, x0 + x, y0 + h - 3, pal[2])
    for y in range(2, h - 3):
        if y % 3 != 0:
            put(img, x0 + 1, y0 + y, pal[1])
            put(img, x0 + w - 2, y0 + y, pal[2])


def lily(img, cx, cy, pal=GOLD):
    """Eine kleine Lilie (5 x 6): Mitte, zwei Blätter, Band, Fuß."""
    pattern = [
        "..h..",
        ".hbh.",
        "hhbhh",
        "h.b.h",
        "ddddd",
        ".d.d.",
    ]
    for y, row in enumerate(pattern):
        for x, ch in enumerate(row):
            c = {"h": pal[0], "b": pal[1], "d": pal[2]}.get(ch)
            put(img, cx - 2 + x, cy + y, c)


# -----------------------------------------------------------------------------
# Rossharnische am Pferd
# -----------------------------------------------------------------------------

def head_plates(img, pal, crest=None):
    """Kopfplatte (Stirn, Stirn vorn, Nasenrücken) und Wangenplatten mit Augenlöchern."""
    plate(img, 7, 13, 6, 7, pal, ridge=2, rivets=False)
    plate(img, 7, 20, 6, 5, pal, ridge=2, rivets=False)
    plate(img, 5, 25, 4, 5, pal, ridge=1, rivets=False)
    for x0 in (0, 13):
        for y in range(20, 23):
            for x in range(7):
                c = pal[1] if y == 20 else pal[2] if y == 21 else pal[4]
                put(img, x0 + x, y, c)
    eye_holes(img, pal)
    if crest:
        crest(img)


def body_plates(img, pal, seams=(7, 14), filigree_pal=None, rivet_pal=None):
    # Seiten (Flankenschutz), Brust, Kruppe
    for x0 in (0, 32):
        plate(img, x0, 54, 22, 10, pal, seams=seams, rivet_pal=rivet_pal)
        if filigree_pal:
            filigree(img, x0, 54, 22, 10, filigree_pal)
    plate(img, 22, 54, 10, 10, pal, ridge=4, rivet_pal=rivet_pal)
    plate(img, 54, 54, 10, 10, pal, rivet_pal=rivet_pal)
    if filigree_pal:
        filigree(img, 22, 54, 10, 10, filigree_pal)
        filigree(img, 54, 54, 10, 10, filigree_pal)
    # die Kerbe für den Schweif oben in der Kruppe
    clear(img, 57, 54, 4, 2)
    # Rücken: vorn über dem Widerrist und hinten über der Kruppe, in der Mitte frei für den Sattel
    plate(img, 22, 32, 10, 5, pal, rivets=False)
    plate(img, 22, 46, 10, 8, pal, rivets=False)


def neck_lames(img, pal):
    lames(img, 0, 42, 7, 12, pal)
    lames(img, 11, 42, 7, 12, pal)
    lames(img, 18, 42, 4, 12, pal)


def steel_barding():
    img = Image.new("RGBA", (64, 64))
    head_plates(img, STEEL)
    neck_lames(img, STEEL)
    body_plates(img, STEEL, rivet_pal=BRASS)
    # Messingbuckel mitten auf der Brust
    for (x, y, c) in ((26, 58, BRASS[0]), (27, 58, BRASS[1]), (26, 59, BRASS[1]), (27, 59, BRASS[2])):
        put(img, x, y, c)
    return img


def mithril_barding():
    img = Image.new("RGBA", (64, 64))

    def crest(im):
        # ein goldener Grat über die Stirn bis zur Nase
        for y in range(13, 20):
            put(im, 9, y, GOLD[1])
            put(im, 10, y, GOLD[2])
        for y in range(25, 29):
            put(im, 6, y, GOLD[1])
            put(im, 7, y, GOLD[2])
        lily(im, 10, 20, GOLD)

    head_plates(img, MITHRIL, crest=crest)
    neck_lames(img, MITHRIL)
    body_plates(img, MITHRIL, seams=(11,), filigree_pal=GOLD, rivet_pal=GOLD)
    lily(img, 11, 56, GOLD)
    lily(img, 43, 56, GOLD)
    lily(img, 27, 56, GOLD)
    return img


def chain_barding():
    img = Image.new("RGBA", (64, 64))
    # Kopf: eine lederne Stirnplatte mit Stahlnieten
    leather(img, 7, 13, 6, 7, studs=((1, 1), (4, 1), (1, 4), (4, 4), (2, 6), (3, 6)))
    leather(img, 7, 20, 6, 5, studs=((1, 1), (4, 1), (2, 3), (3, 3)))
    leather(img, 5, 25, 4, 5, studs=((1, 1), (2, 3)))
    for x0 in (0, 13):
        for y in range(20, 22):
            for x in range(7):
                put(img, x0 + x, y, LEATHER[1] if y == 20 else LEATHER[2])
    eye_holes(img, [LEATHER[0], LEATHER[0], LEATHER[1], LEATHER[2], LEATHER[3], LEATHER[3]])
    # Hals: Kettenhemd
    mail(img, 0, 42, 7, 12)
    mail(img, 11, 42, 7, 12)
    mail(img, 18, 42, 4, 12)
    # Rumpf: Kettengeflecht mit ledernen Säumen
    for (x0, w) in ((0, 22), (32, 22), (22, 10), (54, 10)):
        mail(img, x0, 54, w, 10)
        for x in range(w):
            put(img, x0 + x, 54, LEATHER[0])
            put(img, x0 + x, 63, LEATHER[2])
    clear(img, 57, 54, 4, 2)
    mail(img, 22, 32, 10, 5)
    mail(img, 22, 46, 10, 8)
    for x in range(10):
        put(img, 22 + x, 36, LEATHER[1])
        put(img, 22 + x, 46, LEATHER[1])
    return img


# -----------------------------------------------------------------------------
# Gegenstandsbilder (16 x 16): ein Rossharnisch von der Seite, nach rechts schauend
# -----------------------------------------------------------------------------

ICON = [
    "................",
    "...........oo...",
    "..........ohho..",
    ".........ohllbo.",
    ".........obeebbo",
    ".........olbbmdo",
    "........ohbmodo.",
    ".......olsso.o..",
    ".oooooooblbo....",
    "ohhhhhhhlhhbo...",
    "olbrbsblbsrbo...",
    "obbbbsbbbsbmo...",
    "omddddddddddo...",
    ".oooooooooooo...",
    "................",
    "................",
]
# die Schabracke darüber (wird beim Färben eingefärbt): Tuch über dem Rumpf, unten gezackt
CAPARISON_ICON = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    ".lllllllllll....",
    ".lmmllllmmlll...",
    ".lmmllllmmlll...",
    ".llmmllllmmll...",
    ".lllllllllll....",
    ".l.l.l.l.l.l....",
    "................",
]


def icon(pal, eye=None, rivet=None, outline=None, line=None):
    """Ein Plattenharnisch: Stirnplatte mit Augenloch, Halsschienen, Flankenplatten mit Nähten und Nieten (line: der helle Rand
    oben auf den Platten, z. B. Gold beim Mithril)."""
    img = Image.new("RGBA", (16, 16))
    for y, row in enumerate(ICON):
        for x, ch in enumerate(row):
            c = {
                "o": outline or pal[6],
                "h": line or pal[0] if y == 9 else pal[0],
                "l": pal[1],
                "b": pal[2],
                "m": pal[3],
                "s": pal[4],
                "d": pal[4],
                "e": eye or pal[6],
                "r": rivet or pal[0],
            }.get(ch)
            put(img, x, y, c)
    return img


def chain_icon():
    img = Image.new("RGBA", (16, 16))
    for y, row in enumerate(ICON):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            if ch == "o":
                c = CHAIN[4]
            elif y <= 6 and x >= 9:
                # die lederne Stirnplatte (mit Stahlnieten)
                c = {"h": LEATHER[0], "l": LEATHER[0], "b": LEATHER[1], "m": LEATHER[2], "d": LEATHER[2], "e": LEATHER[3]}.get(ch, LEATHER[1])
                if (x, y) in ((11, 3), (13, 5)):
                    c = STEEL[0]
            else:
                ox = (x + (y // 2) % 2) % 2
                c = CHAIN[(0, 1, 1, 3)[(y % 2) * 2 + ox]] if ch != "d" else CHAIN[3]
            put(img, x, y, c)
    return img


def caparison_icon():
    img = Image.new("RGBA", (16, 16))
    for y, row in enumerate(CAPARISON_ICON):
        for x, ch in enumerate(row):
            c = {"l": (236, 236, 236, 255), "m": (200, 200, 200, 255)}.get(ch)
            put(img, x, y, c)
    return img


# -----------------------------------------------------------------------------
# Die Schabracke (128 x 64): zum Einfärben (hell, mit Falten) und der goldene Saum mit den Lilien
# -----------------------------------------------------------------------------
# Würfel (siehe CaparisonModel): Seitenbahn (0,0) 1x16x23, Brustbahn (0,40) 11x13x1, Kruppenbahn (48,0) 11x15x1

def cloth_face(base, trim, x0, y0, w, h, emblem=None):
    """Eine Tuchfläche: Falten (senkrecht), unten gezackt; der Saum und das Wappenzeichen in Gold auf der zweiten Ebene."""
    for y in range(h):
        for x in range(w):
            fold = x % 5
            v = 236 if fold in (0, 1) else 222 if fold == 2 else 206 if fold == 3 else 226
            if y == 0:
                v = 246
            put(base, x0 + x, y0 + y, (v, v, v, 255))
        # unten gezackt: abwechselnd ein Zahn und eine Lücke (zwei Zeilen)
    for x in range(w):
        if (x // 2) % 2 == 1:
            put(base, x0 + x, y0 + h - 1, CLEAR)
            if x % 2 == 1:
                put(base, x0 + x, y0 + h - 2, CLEAR)
    # der Saum: ein goldenes Band über den Zacken, eine feine Linie oben
    for x in range(w):
        put(trim, x0 + x, y0 + h - 3, GOLD[1])
        put(trim, x0 + x, y0 + h - 4, GOLD[0] if x % 2 else GOLD[2])
        put(trim, x0 + x, y0, GOLD[2])
    if emblem:
        emblem(trim, x0, y0, w, h)


def side_emblem(trim, x0, y0, w, h):
    """Zwei Lilien je Seite: vor und hinter dem Sattel (in der Mitte hängt der Steigbügel)."""
    lily(trim, x0 + 5, y0 + 3, GOLD)
    lily(trim, x0 + w - 6, y0 + 3, GOLD)


def caparison():
    base = Image.new("RGBA", (128, 64))
    trim = Image.new("RGBA", (128, 64))
    # Seitenbahn: die großen Flächen (WEST, EAST) mit Lilie, die schmalen Kanten schlicht
    cloth_face(base, trim, 0, 23, 23, 16, side_emblem)
    cloth_face(base, trim, 24, 23, 23, 16, side_emblem)
    for (x0, w) in ((23, 1), (47, 1)):
        cloth_face(base, trim, x0, 23, w, 16)
    for y in range(23):
        put(base, 23, y, (230, 230, 230, 255))
        put(base, 24, y, (210, 210, 210, 255))
    # Brustbahn 11x13x1 bei (0,40): NORTH [1,12)x[41,54), SOUTH [13,24)x[41,54)
    cloth_face(base, trim, 1, 41, 11, 13, lambda t, x0, y0, w, h: lily(t, x0 + w // 2, y0 + 2, GOLD))
    cloth_face(base, trim, 13, 41, 11, 13)
    for (x0, w) in ((0, 1), (12, 1)):
        cloth_face(base, trim, x0, 41, w, 13)
    for x in range(1, 23):
        put(base, x, 40, (226, 226, 226, 255))
    # Kruppenbahn 11x15x1 bei (48,0): NORTH [49,60)x[1,16), SOUTH [61,72)x[1,16)
    cloth_face(base, trim, 49, 1, 11, 15)
    cloth_face(base, trim, 61, 1, 11, 15, lambda t, x0, y0, w, h: lily(t, x0 + w // 2, y0 + 3, GOLD))
    for (x0, w) in ((48, 1), (60, 1)):
        cloth_face(base, trim, x0, 1, w, 15)
    for x in range(49, 71):
        put(base, x, 0, (226, 226, 226, 255))
    return base, trim


def main():
    out = {
        "entity/equipment/horse_body/chain_barding.png": chain_barding(),
        "entity/equipment/horse_body/steel_barding.png": steel_barding(),
        "entity/equipment/horse_body/mithril_barding.png": mithril_barding(),
        "item/chain_barding.png": chain_icon(),
        "item/steel_barding.png": icon(STEEL, rivet=BRASS[0]),
        "item/mithril_barding.png": icon(MITHRIL, rivet=GOLD[0], eye=hexc("#1b313f"), line=GOLD[1]),
        "item/barding_caparison.png": caparison_icon(),
    }
    base, trim = caparison()
    out["entity/caparison/caparison.png"] = base
    out["entity/caparison/caparison_trim.png"] = trim
    if "--preview" in sys.argv:
        path = sys.argv[sys.argv.index("--preview") + 1]
        s = 6
        tiles = [img.resize((img.width * s, img.height * s), Image.NEAREST) for img in out.values()]
        width = sum(t.width + 12 for t in tiles) + 12
        height = max(t.height for t in tiles) + 24
        sheet = Image.new("RGBA", (width, height), (60, 80, 62, 255))
        x = 12
        for t in tiles:
            sheet.alpha_composite(t, (x, 12))
            x += t.width + 12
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

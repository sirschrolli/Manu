#!/usr/bin/env python3
"""
Bilder zu Manuel dem Dungeon Master (3.2.8), alles selbst gezeichnet:

  * Manuels Würfel (Gegenstand, 16 x 16): ein violetter Zwanzigseiter von vorn – oben die hellen Flächen, vorn das große Dreieck mit
    goldenen Kanten, unten die dunklen Flächen, ein Glanzpunkt oben links;
  * Manuels Spieltisch (Fenster, 512 x 256): die Tischplatte (316 x 200) – ein Rahmen aus dunklem Holz mit Goldeinlage und goldenen
    Eckbeschlägen (je ein Zwanzigseiter), darin violetter Samt mit einem schwachen Rautenmuster; oben ein Band für die Überschrift,
    unten ein dunkler Streifen für den Hinweis. Dazu die Karten der Stufen (Pergament, und für die höchste Stufe eine dunkle Karte mit
    violett glühendem Rand), die Würfelzeichen (violett, golden, ein Sechser) und das Band „gewählt“.

Lage im Fenster-Bild (muss zu DungeonMasterScreen.java passen):
    Tisch (0, 0) 316 x 212 · Pergamentkarte (320, 0) 72 x 128 · dunkle Karte (396, 0) 72 x 128 ·
    Würfel violett (320, 132) · golden (336, 132) · Sechser (352, 132), je 13 x 13 · Band (320, 148) 56 x 11

Aufruf (aus dem Projektordner):  python3 tools/dungeon_master_textures.py [--preview DATEI]
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import accessory_textures as acc  # noqa: E402
import item_style as st  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/kingdomsatwar/textures"

CLEAR = (0, 0, 0, 0)
OUTLINE = (12, 8, 16, 255)

DIE = st.ramp("#9a5ae6", dark=0.2, light=0.97, cool=280, warm=315)
GOLD = acc.METAL["gold"]


def hexc(s: str, a: int = 255):
    s = s.lstrip("#")
    return int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a


def mix(a, b, t: float):
    t = max(0.0, min(1.0, t))
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3)) + (255,)


def hash01(*a) -> float:
    h = 2166136261
    for v in a:
        h = ((h ^ (int(v) & 0xFFFFFFFF)) * 16777619) & 0xFFFFFFFF
    h ^= h >> 13
    h = (h * 1274126177) & 0xFFFFFFFF
    return (h & 0xFFFF) / 0xFFFF


def smooth(x: float, y: float, cell: float, seed: int) -> float:
    """Weiches Rauschen (0..1) aus einem Gitter fester Zufallswerte."""
    gx, gy = x / cell, y / cell
    x0, y0 = math.floor(gx), math.floor(gy)
    fx, fy = gx - x0, gy - y0
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    a, b = hash01(x0, y0, seed), hash01(x0 + 1, y0, seed)
    c, d = hash01(x0, y0 + 1, seed), hash01(x0 + 1, y0 + 1, seed)
    return (a + (b - a) * fx) * (1 - fy) + (c + (d - c) * fx) * fy


# =============================================================================================
# Manuels Würfel (Gegenstand)
# =============================================================================================

def _hexagon(cx: float, cy: float, r: float) -> set[tuple[int, int]]:
    """Ein Sechseck mit der Spitze oben (so sieht ein Zwanzigseiter von vorn aus)."""
    pts = [(cx + r * math.cos(math.radians(a)), cy + r * math.sin(math.radians(a))) for a in (-90, -30, 30, 90, 150, 210)]
    return st.polygon(pts)


def item_die() -> Image.Image:
    c = acc.Canvas()
    cx, cy, r = 7.5, 7.5, 7.3
    mask = _hexagon(cx, cy, r)
    # das große Dreieck vorn (Spitze oben), seine Ecken zeigen zu den Ecken des Sechsecks
    apex, left, right = (7.5, 3.0), (2.4, 11.4), (12.6, 11.4)
    upper_left_y = cy - r * 0.5

    def in_tri(px: float, py: float) -> bool:
        if py < apex[1] or py > left[1]:
            return False
        half = (py - apex[1]) / (left[1] - apex[1]) * (right[0] - left[0]) / 2.0
        return abs(px - cx) <= half

    levels = {}
    for (x, y) in mask:
        px, py = x + 0.5, y + 0.5
        if in_tri(px, py):
            v = 4.4 - (px - left[0]) / (right[0] - left[0]) * 1.3 + (0.4 if py < 7 else 0.0)   # vorn, nach rechts dunkler
        elif py < apex[1] + (upper_left_y - apex[1]) * min(1.0, abs(px - cx) / (cx - 1.2)) + 0.6:
            v = 5.2 if px < cx else 4.2                             # die beiden Flächen oben (links im Licht)
        elif py > left[1]:
            v = 1.8 if px < cx else 0.9                             # die Flächen unten
        else:
            v = 3.4 if px < cx else 1.9                             # die Seiten
        levels[(x, y)] = round(v)
    c.paint(mask, DIE, "die", levels)
    # die goldenen Kanten des Dreiecks
    for (x, y) in st.line(7, 3, 2, 11):
        c.put(x, y, GOLD, "gold", 5)
    for (x, y) in st.line(8, 3, 13, 11):
        c.put(x, y, GOLD, "gold", 4)
    for x in range(3, 13):
        c.put(x, 11, GOLD, "gold", 3)
    # die Zahl in der Mitte (hell leuchtend) und ein Glanzpunkt oben links
    for (x, y) in ((7, 7), (8, 8), (7, 9)):
        c.put(x, y, DIE, "die", 6)
    c.put(4, 4, DIE, "die", 6)
    return c.image()


# =============================================================================================
# Manuels Spieltisch (Fenster)
# =============================================================================================

PANEL_W, PANEL_H = 316, 212
CARD_W, CARD_H = 72, 128

WOOD = [hexc(h) for h in ("#1c1008", "#2e1c0e", "#432a16", "#5a3a20", "#74502e", "#8e6a40")]
GOLDS = [hexc(h) for h in ("#5a3a0a", "#8a5e14", "#c8922c", "#e8b84a", "#ffd86a", "#fff2b8")]
VELVET = [hexc(h) for h in ("#0e0818", "#170e26", "#211436", "#2c1c46", "#3a2658", "#4a346c")]
PAPER = [hexc(h) for h in ("#8a6e44", "#b0926a", "#cdb185", "#e0c99c", "#ecdab0", "#f6ead0")]
INK = hexc("#5a3e22")
DARK = [hexc(h) for h in ("#0a0612", "#130b20", "#1c1230", "#26183e", "#30204c")]
GLOW = [hexc(h) for h in ("#4a1e8a", "#7a3ac8", "#b07cff", "#e8d4ff")]


def put(img, x, y, col):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), col)


def d20_icon(fill, light, edge, dark) -> Image.Image:
    """Ein Zwanzigseiter (13 x 13): Sechseck mit dunkler Kontur, oben helle Flächen, vorn das Dreieck mit hellen Kanten."""
    img = Image.new("RGBA", (13, 13), CLEAR)
    cx, cy, r = 6.5, 6.5, 6.2
    for y in range(13):
        for x in range(13):
            px, py = x + 0.5 - cx, y + 0.5 - cy
            inside = abs(px) <= r * 0.87 and abs(px) * 0.577 + abs(py) <= r
            if not inside:
                continue
            border = abs(px) > r * 0.87 - 1.0 or abs(px) * 0.577 + abs(py) > r - 1.0
            tri_top, tri_bottom = -r * 0.5, r * 0.45
            in_tri = tri_top <= py <= tri_bottom and abs(px) <= (py - tri_top) * 0.75 + 0.2
            tri_edge = in_tri and (abs(px) > (py - tri_top) * 0.75 - 0.9 or py > tri_bottom - 1.0)
            if border:
                col = OUTLINE
            elif tri_edge:
                col = edge
            elif in_tri:
                col = mix(light, fill, (py - tri_top) / (tri_bottom - tri_top) * 0.6)
            elif py < 0:
                col = light if px < 0 else fill
            else:
                col = fill if px < 0 else dark
            img.putpixel((x, y), col)
    return img


def d6_icon() -> Image.Image:
    """Ein Sechser (13 x 13) aus Bein, schräg von oben: die Fünf vorn."""
    img = Image.new("RGBA", (13, 13), CLEAR)
    bone = [hexc(h) for h in ("#6a6458", "#a8a294", "#d8d2c4", "#f4f0e6")]
    for y in range(1, 12):
        for x in range(1, 12):
            corner = (x in (1, 11)) and (y in (1, 11))
            if corner:
                continue
            edge = x in (1, 11) or y in (1, 11)
            col = OUTLINE if edge else (bone[3] if x + y < 9 else bone[2] if x + y < 16 else bone[1])
            img.putpixel((x, y), col)
    for (x, y) in ((3, 3), (8, 3), (5, 5), (6, 5), (5, 6), (6, 6), (3, 8), (8, 8)):
        img.putpixel((x, y), OUTLINE if (x, y) not in ((5, 5), (6, 5), (5, 6), (6, 6)) else hexc("#b8261d"))
    return img


def ribbon() -> Image.Image:
    """Das Band „gewählt“ (56 x 11): golden, die Enden eingekerbt."""
    img = Image.new("RGBA", (56, 11), CLEAR)
    for y in range(11):
        for x in range(56):
            notch = min(x, 55 - x)
            if notch < 3 and abs(y - 5) < 3 - notch:
                continue                                    # die Kerbe an den Enden
            if y in (0, 10) or x in (0, 55):
                col = OUTLINE
            elif y == 1:
                col = GOLDS[5]
            elif y == 9:
                col = GOLDS[1]
            else:
                col = GOLDS[3] if (x // 2 + y) % 7 else GOLDS[4]
            img.putpixel((x, y), col)
    return img


def card(dark: bool) -> Image.Image:
    """Eine Karte der Stufen (72 x 118): Pergament mit angesengten Rändern – oder (höchste Stufe) dunkel mit violett glühendem Rand."""
    img = Image.new("RGBA", (CARD_W, CARD_H), CLEAR)
    for y in range(CARD_H):
        for x in range(CARD_W):
            # runde Ecken
            cxd = min(x, CARD_W - 1 - x)
            cyd = min(y, CARD_H - 1 - y)
            if cxd + cyd < 2:
                continue
            edge = min(cxd, cyd)
            n = smooth(x, y, 5.0, 31 if dark else 37) * 0.6 + hash01(x, y, 41) * 0.4
            if dark:
                if edge == 0:
                    col = OUTLINE
                elif edge == 1:
                    col = GLOW[2] if (x + y) % 9 else GLOW[3]
                elif edge == 2:
                    col = GLOW[0]
                else:
                    v = 0.35 + 0.35 * n - 0.25 * max(0.0, 1.0 - edge / 10.0)
                    col = DARK[max(0, min(4, int(v * 5)))]
                    if 3 <= y < 28 and 3 <= x < CARD_W - 3:
                        col = mix(col, GLOW[0], 0.25)           # das Kopffeld, leicht violett
                    # ein großer, schwacher Zwanzigseiter als Wasserzeichen
                    px, py = x - CARD_W / 2 + 0.5, y - 84
                    r = 18
                    if abs(px) <= r * 0.87 and abs(px) * 0.577 + abs(py) <= r:
                        if abs(px) > r * 0.87 - 1.0 or abs(px) * 0.577 + abs(py) > r - 1.0:
                            col = mix(col, GLOW[1], 0.35)
                        elif -r * 0.5 <= py <= r * 0.45 and abs(abs(px) - (py + r * 0.5) * 0.75) < 0.6:
                            col = mix(col, GLOW[1], 0.3)
            else:
                if edge == 0:
                    col = OUTLINE
                else:
                    v = 0.55 + 0.35 * n - 0.45 * max(0.0, 1.0 - edge / 7.0)     # zum Rand hin angesengt
                    col = PAPER[max(0, min(5, int(v * 6)))]
                    if 3 <= y < 28 and 3 <= x < CARD_W - 3:
                        col = mix(col, PAPER[1], 0.18)          # das Kopffeld etwas dunkler
                    if edge == 3 and 3 < y < CARD_H - 4 and 3 < x < CARD_W - 4:
                        col = mix(col, INK, 0.55)                # der feine Tintenrahmen
                    if y == 28 and 6 <= x < CARD_W - 6:
                        col = mix(col, INK, 0.45)                # die Linie unter dem Kopf
            img.putpixel((x, y), col)
    return img


def table() -> Image.Image:
    """Die Tischplatte (316 x 200)."""
    img = Image.new("RGBA", (PANEL_W, PANEL_H), CLEAR)
    frame = 7
    for y in range(PANEL_H):
        for x in range(PANEL_W):
            edge = min(x, y, PANEL_W - 1 - x, PANEL_H - 1 - y)
            if edge == 0:
                col = OUTLINE
            elif edge < frame:
                # Holz: die Maserung längs der Leiste, oben/links heller, unten/rechts dunkler
                horizontal = min(y, PANEL_H - 1 - y) <= min(x, PANEL_W - 1 - x)
                u, v = (x, y) if horizontal else (y, x)
                grain = 0.5 + 0.5 * math.sin(u * 0.35 + 3.0 * smooth(u, v * 4, 9.0, 3) + v * 1.3)
                lit = 0.6 if (y < PANEL_H / 2 and horizontal and y < frame) or (not horizontal and x < frame) else 0.35
                val = 0.25 + 0.35 * grain * 0.8 + lit * 0.5 - (0.12 if edge == frame - 1 else 0.0)
                if edge == 1:
                    val += 0.12
                col = WOOD[max(0, min(5, int(val * 6)))]
            elif edge == frame:
                col = GOLDS[4] if (x + y) % 6 else GOLDS[5]          # die Goldeinlage
            elif edge == frame + 1:
                col = GOLDS[1]
            else:
                # Samt: weiches Rauschen, ein schwaches Rautenmuster aus Dreiecken, zum Rand hin dunkler
                n = smooth(x, y, 7.0, 11) * 0.7 + hash01(x, y, 13) * 0.3
                tri = ((x // 12) + (y // 10)) % 2
                diag = abs(((x % 12) - 6) / 6.0) * 10 - (y % 10)
                pattern = 0.06 if (tri and diag < 0) or (not tri and diag >= 0) else 0.0
                vignette = min(1.0, (edge - frame) / 26.0)
                val = 0.2 + 0.35 * n + pattern + 0.35 * vignette
                col = VELVET[max(0, min(5, int(val * 6)))]
            img.putpixel((x, y), col)

    # das Band für die Überschrift (oben in der Mitte) mit eingeschlagenen Enden
    bx0, bx1, by0, by1 = 78, PANEL_W - 78, 4, 22
    for y in range(by0, by1 + 1):
        for x in range(bx0 - 8, bx1 + 9):
            inner = bx0 <= x <= bx1
            if not inner:
                # die Enden: dunkler, mit einer Kerbe
                notch = (x < bx0 and x - (bx0 - 8) < 4 - abs(y - (by0 + by1) / 2) * 0.5) or \
                        (x > bx1 and (bx1 + 8) - x < 4 - abs(y - (by0 + by1) / 2) * 0.5)
                if notch or y < by0 + 3 or y > by1 - 1:
                    continue
                col = OUTLINE if y in (by0 + 3, by1 - 1) or x in (bx0 - 8, bx1 + 8) else mix(VELVET[1], GOLDS[0], 0.3)
            elif y in (by0, by1):
                col = OUTLINE
            elif y in (by0 + 1, by1 - 1):
                col = GOLDS[3] if y == by0 + 1 else GOLDS[1]
            else:
                col = mix(VELVET[3], VELVET[1], (y - by0) / (by1 - by0))
                if x in (bx0, bx1):
                    col = GOLDS[2]
            put(img, x, y, col)

    # der Streifen für den Hinweis (unten)
    for y in range(PANEL_H - 31, PANEL_H - frame - 2):
        for x in range(frame + 2, PANEL_W - frame - 2):
            base = img.getpixel((x, y))
            img.putpixel((x, y), mix(base, VELVET[0], 0.45))
    for x in range(frame + 6, PANEL_W - frame - 6):
        put(img, x, PANEL_H - 32, GOLDS[2] if x % 4 else GOLDS[4])

    # goldene Eckbeschläge mit je einem Zwanzigseiter
    die = d20_icon(GLOW[1], GLOW[2], GOLDS[5], GLOW[0])
    for (cx, cy) in ((0, 0), (PANEL_W - 15, 0), (0, PANEL_H - 15), (PANEL_W - 15, PANEL_H - 15)):
        for y in range(15):
            for x in range(15):
                ex = x if cx == 0 else 14 - x
                ey = y if cy == 0 else 14 - y
                if ex + ey > 17:
                    continue
                if ex == 0 or ey == 0 or ex + ey == 17:
                    col = OUTLINE
                else:
                    col = GOLDS[4] if ex + ey < 7 else GOLDS[3] if ex + ey < 12 else GOLDS[2]
                put(img, cx + x, cy + y, col)
        img.alpha_composite(die.resize((9, 9), Image.NEAREST), (cx + (2 if cx == 0 else 4), cy + (2 if cy == 0 else 4)))
    return img


def gui() -> Image.Image:
    img = Image.new("RGBA", (512, 256), CLEAR)
    img.alpha_composite(table(), (0, 0))
    img.alpha_composite(card(False), (320, 0))
    img.alpha_composite(card(True), (396, 0))
    img.alpha_composite(d20_icon(GLOW[1], GLOW[2], GOLDS[4], GLOW[0]), (320, 132))
    img.alpha_composite(d20_icon(GOLDS[3], GOLDS[5], hexc("#ffffff"), GOLDS[1]), (336, 132))
    img.alpha_composite(d6_icon(), (352, 132))
    img.alpha_composite(ribbon(), (320, 148))
    return img


def main() -> None:
    images = {"item/master_die": item_die(), "gui/dungeon_master": gui()}
    if "--preview" in sys.argv:
        target = sys.argv[sys.argv.index("--preview") + 1]
        g = images["gui/dungeon_master"]
        sheet = Image.new("RGBA", (g.width * 2 + 140, g.height * 2), (40, 44, 50, 255))
        sheet.alpha_composite(g.resize((g.width * 2, g.height * 2), Image.NEAREST), (0, 0))
        sheet.alpha_composite(images["item/master_die"].resize((128, 128), Image.NEAREST), (g.width * 2 + 6, 6))
        sheet.save(target)
        return
    for key, img in images.items():
        path = TEX / f"{key}.png"
        path.parent.mkdir(parents=True, exist_ok=True)
        img.save(path)
        print("geschrieben:", path.relative_to(ROOT))


if __name__ == "__main__":
    main()

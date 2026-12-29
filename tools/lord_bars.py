#!/usr/bin/env python3
"""
Bossleisten der kleineren Herrscher (seit 2.0): je Kampfart ein eigener Rahmen – Turnierschranke und Langschwerter für den Ritter,
Palisade und Streitäxte für den Haudegen, Rapier und Rosen für den Fechter, Unterholz mit Füchsen, Falchion und Armbrust für den Fuchs.
Aufbau wie in ruler_bars.py. Die Farben stehen nicht im Bild: Das Spiel setzt die des Reichs ein (LordBars.java), malt sein echtes Wappen
in den Schild, setzt die Krone des Rangs auf das Medaillon und zeichnet den Kopf dieses einen Herrschers hinein.

Je Kampfart drei Bilder (256 x 256):
  a: Tonleiter 1 (Nummer), Stelle darin, Gewicht, Deckung     b: Tonleiter 2, Stelle, Gewicht, 255     c: was immer gleich ist (Farbe)
  Farbe = c + Gewicht 1 · Tonleiter 1 + Gewicht 2 · Tonleiter 2. Beim Wappen (Tonleiter 1 = 63): a.g = u, b.r = v, b.g = Ton.

Dazu kommen zwei Felder, die es nur hier gibt:
  (116, 130) 51 x 45  der Wappenschild in dreifacher Auflösung (gezeichnet auf 17 x 15)
  (176, 128) 19 x 60  sechs Kronen untereinander: Baron, Graf, Markgraf, Fürst, Herzog, König

Aufruf: python3 tools/lord_bars.py             schreibt textures/gui/boss_bar/lord_<art>_{a,b,c}.png
        python3 tools/lord_bars.py bild.png    nur eine Vorschau (mit erfundenen Reichen)
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))

import bossbar_textures as bb  # noqa: E402
import ruler_bars as rb  # noqa: E402
from bossbar_textures import BAR_H, BAR_W, BAR_X, BAR_Y, EMB_X, FRAME_H, FRAME_W, OUTLINE, _outline, hash01, put  # noqa: E402
from entitygen.rulers import lords  # noqa: E402
from pixelart import CLEAR, mix  # noqa: E402
from pixelart import hexc as real_hexc  # noqa: E402
from ruler_bars import BACK_H, BACK_W, BCX, BCY, MID, POISE_GAP, POISE_H, POISE_W, POISE_Y, TIP_H, TIP_W, _art  # noqa: E402

OUT = rb.OUT
STYLES = ("knight", "brute", "fencer", "fox")
RANKS = ("barony", "county", "march", "principality", "duchy", "kingdom")
#: zu den Tonleitern der Figuren kommen zwei: die kräftigste Farbe des Reichs (für die Füllung) und eine dunkle für die Gründe
KEYS = tuple(lords.KEYS) + ("bar", "deep")

COMMON = dict(acc="bar:0.62", glow="bar:0.96", deep="deep:0.05", f0="deep:0.12", f1="bar:0.36", f2="bar:0.68", f3="bar:1.0",
              gold="trim:0.62", gold_dark="trim:0.22", gold_light="trim:0.94", steel="steel:0.62", steel_dark="steel:0.24", steel_light="steel:0.96",
              blade="blade:0.55", blade_dark="blade:0.16", blade_light="blade:0.98",
              wood="wood:0.52", wood_dark="wood:0.2", wood_light="wood:0.78", leather="leather:0.46", leather_dark="leather:0.16", leather_light="leather:0.76",
              field="field:0.5", field_light="field:0.72", field_dark="field:0.24", charge="charge:0.62", charge_light="charge:0.86", charge_dark="charge:0.34",
              fur="fur:0.6", fur_light="fur:0.86", fur_dark="fur:0.3", gem="gem:0.55", gem_light="gem:0.95", linen="linen:0.6", linen_dark="linen:0.25",
              leaf="#3f7a3c", leaf_light="#74ad58", leaf_dark="#234a26")
PALETTES = {
    "knight": dict(COMMON, m0="steel:0.05", m1="steel:0.42", m2="steel:0.86"),
    "brute": dict(COMMON, m0="mail:0.06", m1="mail:0.42", m2="mail:0.84"),
    "fencer": dict(COMMON, m0="trim:0.03", m1="trim:0.38", m2="trim:0.82"),
    "fox": dict(COMMON, m0="leather:0.04", m1="leather:0.42", m2="leather:0.8"),
}
BANNER = dict(trim="trim:0.66", trim_dark="trim:0.26", fabric="deep:0.16")

#: die Tonleiter, die im laufenden Durchgang zählt (alle anderen sind schwarz)
_pass: str | None = None


def hexc(value, alpha: int = 255):
    """Farben sind hier Stellen von Tonleitern („trim:0.6“): Im Durchgang ihrer Tonleiter tragen sie Gewicht (rot) und Stelle (grün)."""
    if isinstance(value, str) and ":" in value:
        key, at = value.split(":")
        return (255, round(float(at) * 255), 0, alpha) if key == _pass else (0, 0, 0, alpha)
    return real_hexc(value, alpha)


def colors(name: str) -> dict:
    return {k: hexc(v) for k, v in PALETTES[name].items()}


# =============================================================================================
# Verzierungen auf der Oberkante
# =============================================================================================

TOP = BAR_Y - 3
FLAGS = (BAR_X + 36, BAR_X + 145)


def _layer(w: int = FRAME_W, h: int = FRAME_H):
    img = Image.new("RGBA", (w, h), CLEAR)
    return img, img.load()


def deco_knight(img: Image.Image, g: dict) -> None:
    """Eine Turnierschranke mit Tuch in den Farben des Reichs, darauf zwei Lanzen mit Wimpeln."""
    layer, lp = _layer()
    for x in range(BAR_X, BAR_X + BAR_W):
        if abs(x - MID) < 8:
            continue
        k = (x - BAR_X) % 26
        panel = ((x - BAR_X) // 13) % 2
        for y in range(TOP - 5, TOP):                                              # das Tuch, in Falten
            fold = 0.5 + 0.5 * math.sin((x - BAR_X) * 0.97)
            a, b = ("field_light", "field_dark") if panel == 0 else ("charge_light", "charge_dark")
            col = mix(g[a], g[b], 0.15 + 0.55 * fold + (0.18 if y > TOP - 3 else 0.0))
            put(lp, layer, x, y, g["gold_light"] if y == TOP - 1 and x % 2 else g["gold"] if y == TOP - 1 else col)
        put(lp, layer, x, TOP - 7, g["wood_light"])                                # der Balken
        put(lp, layer, x, TOP - 6, g["wood"] if x % 9 else g["wood_dark"])
        if k in (0, 1, 2):                                                         # die Pfosten
            for y in range(TOP - 9, TOP):
                put(lp, layer, x, y, g["gold_light"] if y == TOP - 9 else g["wood_light"] if k == 0 else g["wood"] if k == 1 else g["wood_dark"])
    _outline(layer, OUTLINE)
    img.alpha_composite(layer)
    for n, px in enumerate(FLAGS):
        flag, fp = _layer()
        for y in range(0, TOP):
            put(fp, flag, px, y, g["blade_light"] if y < 3 else g["wood_light"] if y % 4 < 2 else g["charge"])
            put(fp, flag, px + 1, y, g["blade_dark"] if y < 3 else g["wood"] if y % 4 < 2 else g["charge_dark"])
        for k in range(1, 23):                                                     # der Wimpel: zwei Zipfel, im Wind
            wave = 1.3 * math.sin(k * 0.45 + n) * k / 14
            for j in range(8):
                notch = k > 13 and abs(j - 3.5) < (k - 13) * 0.42
                if notch or k > 22 - (0 if j in (0, 1, 6, 7) else 2):
                    continue
                fold = 0.5 + 0.5 * math.sin(k * 0.45 + n + 0.7)
                a, b = ("charge_light", "charge_dark") if j in (3, 4) else ("field_light", "field_dark")
                put(fp, flag, px + 1 + k, round(1.0 + j + wave), mix(g[a], g[b], 0.1 + 0.6 * fold))
        _outline(flag, OUTLINE)
        img.alpha_composite(flag)


def _round_shield(img: Image.Image, g: dict, cx: int, cy: int, r: float) -> None:
    layer, lp = _layer(img.width, img.height)
    for dy in range(-8, 9):
        for dx in range(-8, 9):
            d = math.hypot(dx, dy)
            if d > r:
                continue
            lit = (dx + dy) / r * 0.35
            if d > r - 1.4:
                col = mix(g["gold_light"], g["gold_dark"], 0.5 + lit)
            elif d < 1.7:
                col = g["steel_light"] if dx + dy < 0 else g["steel_dark"]
            elif d < 2.7:
                col = g["steel_dark"]
            else:
                a, b = ("field_light", "field_dark") if (dx < 0) == (dy < 0) else ("charge_light", "charge_dark")
                col = mix(g[a], g[b], 0.42 + lit + (0.16 if (dx + 8) % 4 == 0 else 0.0))
            put(lp, layer, cx + dx, cy + dy, col)
    _outline(layer, OUTLINE)
    img.alpha_composite(layer)


def deco_brute(img: Image.Image, g: dict) -> None:
    """Eine Palisade aus spitzen Stämmen, mit Seilen verschnürt; daran zwei Rundschilde und ein paar Pfeile, die stecken blieben."""
    layer, lp = _layer()
    for i, x0 in enumerate(range(BAR_X + 1, BAR_X + BAR_W - 3, 6)):
        if x0 + 5 > MID - 8 and x0 < MID + 8:
            continue
        h = 8 + round(4 * hash01(i, 3, 17))
        for dx in range(5):
            tip = (2, 1, 0, 1, 2)[dx]
            for y in range(TOP - h + tip, TOP):
                cut = y < TOP - h + tip + 2
                bark = hash01(x0 + dx, y // 2, 5) > 0.8
                col = g["linen"] if cut and dx < 3 else g["linen_dark"] if cut else g["wood_light"] if dx == 0 else g["wood_dark"] if dx == 4 or bark else g["wood"]
                put(lp, layer, x0 + dx, y, col)
        for dx in range(-1, 6):                                                    # das Seil
            put(lp, layer, x0 + dx, TOP - 4, g["linen"] if (x0 + dx) % 3 else g["linen_dark"])
            put(lp, layer, x0 + dx, TOP - 3, g["linen_dark"] if (x0 + dx) % 3 != 1 else g["linen"])
    _outline(layer, OUTLINE)
    img.alpha_composite(layer)
    for x0, y0, s in ((BAR_X + 63, TOP - 7, 1), (BAR_X + 113, TOP - 6, -1), (BAR_X + 172, TOP - 7, -1)):   # steckende Pfeile
        shaft, sp = _layer()
        for k in range(9):
            put(sp, shaft, x0 + s * round(k * 0.75), y0 - round(k * 0.62), g["wood_light"] if k < 6 else g["linen"])
            if k >= 6:
                put(sp, shaft, x0 + s * round(k * 0.75) - s, y0 - round(k * 0.62), g["charge"])
        _outline(shaft, OUTLINE)
        img.alpha_composite(shaft)
    for cx in FLAGS:
        _round_shield(img, g, cx, TOP - 7, 7.4)


def _rose(lp, layer, x: int, y: int, g: dict) -> None:
    art = (".lll.", "lmmdl", "lmdml", "mdmld", ".ddd.")
    for dy, row in enumerate(art):
        for dx, ch in enumerate(row):
            if ch != ".":
                put(lp, layer, x - 2 + dx, y - 2 + dy, {"l": g["f3"], "m": g["f2"], "d": g["f1"]}[ch])


def deco_fencer(img: Image.Image, g: dict) -> None:
    """Über der Leiste liegt sein Rapier, umrankt von Rosen in der Farbe des Reichs."""
    vine, vp = _layer()
    for x in range(BAR_X + 24, BAR_X + 178):
        if abs(x - MID) < 9:
            continue
        y = TOP - 4 + 2.6 * math.sin((x - BAR_X) * 0.21)
        put(vp, vine, x, round(y), g["leaf_dark"] if x % 5 else g["leaf"])
        if (x - BAR_X) % 7 == 3:
            up = -1 if hash01(x, 2, 3) > 0.45 else 1
            for k in range(3):
                put(vp, vine, x + k, round(y) + up * (1 + k // 2), g["leaf_light"] if k == 1 else g["leaf"])
                put(vp, vine, x + k, round(y) + up * (2 if k == 1 else 1), g["leaf"])
    _outline(vine, OUTLINE)
    img.alpha_composite(vine)
    sword, sp = _layer()
    y = TOP - 4
    for x in range(BAR_X + 26, BAR_X + 177):
        if abs(x - MID) < 8:
            continue
        put(sp, sword, x, y, g["blade_light"])
        if x < BAR_X + 170:
            put(sp, sword, x, y + 1, g["blade"] if x % 11 else g["blade_dark"])
    for k in range(12):                                                            # Griff und Knauf
        x = BAR_X + 6 + k
        put(sp, sword, x, y, g["leather_light"] if k % 3 else g["gold_light"])
        put(sp, sword, x, y + 1, g["leather"] if k % 3 else g["gold"])
    for dx, dy, key in ((-3, -1, "gold_light"), (-2, -1, "gold_light"), (-4, 0, "gold_light"), (-3, 0, "gem_light"), (-2, 0, "gem"), (-1, 0, "gold"), (-4, 1, "gold"),
                        (-3, 1, "gem"), (-2, 1, "gem"), (-1, 1, "gold_dark"), (-3, 2, "gold_dark"), (-2, 2, "gold_dark")):
        put(sp, sword, BAR_X + 6 + dx, y + dy, g[key])
    for dy in range(-8, 5):                                                        # Parierstange und Bügel
        put(sp, sword, BAR_X + 19, y + dy, g["gold_light"] if dy < 0 else g["gold"])
        put(sp, sword, BAR_X + 20, y + dy, g["gold"] if dy < 0 else g["gold_dark"])
    for k in range(40):
        a = math.pi * k / 39
        put(sp, sword, round(BAR_X + 13 - 7.5 * math.cos(a)), round(y - 1 - 6.5 * math.sin(a) ** 0.8), g["gold_light"] if k % 9 else g["gold"])
        put(sp, sword, round(BAR_X + 23.5 - 4.0 * math.cos(a)), round(y - 1 - 5.0 * math.sin(a)), g["gold"])
    _outline(sword, OUTLINE)
    img.alpha_composite(sword)
    bloom, bp = _layer()
    for i, x in enumerate(range(BAR_X + 37, BAR_X + 176, 21)):
        if abs(x - MID) < 11:
            continue
        _rose(bp, bloom, x, TOP - 4 + (-3 if i % 2 else 0), g)
    _outline(bloom, OUTLINE)
    img.alpha_composite(bloom)


def deco_fox(img: Image.Image, g: dict) -> None:
    """Unterholz: Farn, Gras und Pilze, dazwischen schnüren zwei Füchse."""
    wood, wp = _layer()
    for i, x in enumerate(range(BAR_X + 2, BAR_X + BAR_W - 2, 3)):
        if abs(x - MID) < 9:
            continue
        h = 3 + round(5 * hash01(i, 9, 21))
        fern = i % 4 == 0
        lean = 1 if hash01(i, 4, 4) > 0.5 else -1
        for k in range(h + (3 if fern else 0)):
            cx = x + round(k * k * 0.035 * lean)
            put(wp, wood, cx, TOP - 1 - k, g["leaf_light"] if k > h - 2 else g["leaf"] if i % 3 else g["leaf_dark"])
            if fern and k % 2 == 1:
                w = max(0, round((h + 3 - k) * 0.45))
                for d in range(1, w + 1):
                    put(wp, wood, cx - d, TOP - 1 - k + d // 2, g["leaf"])
                    put(wp, wood, cx + d, TOP - 1 - k + d // 2, g["leaf_light"] if d < 2 else g["leaf"])
    for x in (BAR_X + 14, BAR_X + 76, BAR_X + 122, BAR_X + 170):                    # Pilze
        for dy, row in enumerate((".rrr.", "rwrrw", ".sSs.", "..S..")):
            for dx, ch in enumerate(row):
                if ch != ".":
                    put(wp, wood, x + dx, TOP - 4 + dy, {"r": g["f2"], "w": g["linen"], "s": g["linen_dark"], "S": g["linen"]}[ch])
    _outline(wood, OUTLINE)
    img.alpha_composite(wood)
    fox = ("...............#...#..",
           "...............##.##..",
           "...............#####..",
           "WWw...........###e##..",
           "Ww###........#####WWk.",
           ".w####..########WWWW..",
           "..####LLLLLLL####WW...",
           "....############W.....",
           "....####.....###......",
           "...##..#......#.##....",
           "...k...k......k...k...")
    for x0, flip in ((BAR_X + 22, True), (BAR_X + 134, False)):
        beast, _ = _layer()
        _art(beast, fox, x0, TOP - 11, {"#": g["fur"], "L": g["fur_light"], "w": g["fur_light"], "W": g["linen"], "e": OUTLINE, "k": g["fur_dark"]}, flip)
        _outline(beast, OUTLINE)
        img.alpha_composite(beast)
    grass, gp = _layer()                                                            # Gras vor ihren Läufen
    for x in range(BAR_X + 1, BAR_X + BAR_W - 1):
        if abs(x - MID) >= 9 and hash01(x, 6, 6) > 0.35:
            for k in range(1 + round(2 * hash01(x, 7, 7))):
                put(gp, grass, x, TOP - 1 - k, g["leaf"] if k else g["leaf_dark"])
    img.alpha_composite(grass)


# =============================================================================================
# Hinter dem Medaillon: seine Waffen
# =============================================================================================

def _cross(paint, steep: float = 0.714):
    """Zwei gekreuzte Waffen: ``paint(s, along, across)`` gibt die Farbe an einer Stelle (längs, quer; quer > 0 außen)."""
    out = Image.new("RGBA", (BACK_W, BACK_H), CLEAR)
    for s in (-1, 1):
        layer, lp = _layer(BACK_W, BACK_H)
        ux, uy = s * math.sqrt(1 - steep * steep), -steep
        for y in range(BACK_H):
            for x in range(BACK_W):
                dx, dy = x + 0.5 - BCX, y + 0.5 - BCY
                col = paint(s, dx * ux + dy * uy, (dx * -uy + dy * ux) * s)
                if col:
                    put(lp, layer, x, y, col)
        _outline(layer, OUTLINE)
        out.alpha_composite(layer)
    return out


def back_knight(g: dict) -> Image.Image:
    """Zwei gekreuzte Langschwerter, die Griffe unten."""
    def paint(s, a, q):
        lit = q < 0
        if -20 < a < 37:
            w = 2.3 if a < 29 else 2.3 * (37 - a) / 8
            if abs(q) < w:
                return g["blade_dark"] if abs(q) < 0.45 and a < 25 else g["blade_light"] if lit else g["blade"]
        if -23 < a <= -20 and abs(q) < 8.0:
            return g["gold_light"] if a > -21.3 else g["gold_dark"] if abs(q) < 6.8 else g["gold"]
        if -31.5 < a <= -23 and abs(q) < 1.3:
            return g["leather_light"] if round(a) % 2 else g["leather_dark"]
        if -36 < a <= -31.5 and math.hypot(a + 33.6, q) < 2.5:
            return g["gem_light"] if math.hypot(a + 33.2, q + 0.4) < 0.8 else g["gem"] if math.hypot(a + 33.6, q) < 1.3 else g["gold"]
        return None
    return _cross(paint)


def back_brute(g: dict) -> Image.Image:
    """Zwei gekreuzte Streitäxte mit breiten, bärtigen Blättern."""
    def paint(s, a, q):
        if 15 < a < 34 and 0.6 < q < 14:
            edge = 13.2 - 0.085 * (a - 22.5) ** 2                                   # die Schneide: ein Bogen
            top = 22.0 + 0.62 * q                                                   # oben läuft das Blatt aus, unten zieht es sich zum Bart
            low = 20.5 - 0.40 * max(0.0, q - 3.0) ** 1.25
            if q < edge and low < a < top:
                return g["steel_light"] if q > edge - 1.6 else g["gold"] if abs(q - 4.2) < 0.7 else g["steel"] if a > 22.4 else g["steel_dark"]
        if 19.5 < a < 25.5 and -5.0 < q <= 0.6:                                     # der Dorn dahinter
            if abs(a - 22.5) < (5.4 + q) * 0.62 or q > -1.6:
                return g["steel"] if a > 22.5 else g["steel_dark"]
        if -33 < a < 28 and abs(q) < 1.6:
            if a > 26 or a < -31:
                return g["gold_light"] if q < 0 else g["gold_dark"]
            if -27 < a < -17:
                return g["leather_light"] if round(a) % 2 else g["leather_dark"]
            return g["wood_light"] if q < 0 else g["wood_dark"] if round(a * 1.3) % 7 == 0 else g["wood"]
        return None
    return _cross(paint, 0.75)


def back_fencer(g: dict) -> Image.Image:
    """Zwei gekreuzte Rapiere mit geschwungenen Körben, dahinter ein Kranz aus Lorbeer."""
    out = Image.new("RGBA", (BACK_W, BACK_H), CLEAR)
    for s in (-1, 1):
        for k in range(8):
            layer, lp = _layer(BACK_W, BACK_H)
            a = math.radians(90 - s * (16 + k * 17))
            cx, cy = BCX + math.cos(a) * 21.5, BCY + math.sin(a) * 21.5
            way = a - s * 1.05
            for t in range(17):
                r = t * 0.5
                w = 1.9 * math.sin(math.pi * (t + 1) / 18)
                for o in (-2, -1, 0, 1, 2):
                    if abs(o) <= w:
                        put(lp, layer, int(cx + math.cos(way) * r - math.sin(way) * o), int(cy + math.sin(way) * r + math.cos(way) * o),
                            g["leaf_light"] if o == 0 else g["leaf"] if o * s < 0 else g["leaf_dark"])
            _outline(layer, OUTLINE)
            out.alpha_composite(layer)

    def paint(s, a, q):
        if -19 < a < 40:
            w = 1.35 if a < 33 else 1.35 * (40 - a) / 7
            if abs(q) < w:
                return g["blade_light"] if q < 0 else g["blade"]
        ring = math.hypot((a + 19.5) * 1.25, q)
        if a > -22 and 4.6 < ring < 6.2 and a < -13.5:
            return g["gold_light"] if q < 0 else g["gold"]
        if -22.2 < a <= -20 and abs(q) < 8.4:
            return g["gold_light"] if q < 0 else g["gold_dark"]
        bow = math.hypot(a + 27.0, (q - 0.5) * 1.15)
        if 0 < q and 5.6 < bow < 7.1:
            return g["gold"]
        if -31 < a <= -22 and abs(q) < 1.1:
            return g["leather_light"] if round(a) % 2 else g["leather"]
        if -35 < a <= -31 and math.hypot(a + 32.8, q) < 2.2:
            return g["gem_light"] if a > -32.6 and q < 0 else g["gem"]
        return None
    out.alpha_composite(_cross(paint, 0.70))
    return out


def back_fox(g: dict) -> Image.Image:
    """Ein Falchion und eine Armbrust, gekreuzt."""
    def paint(s, a, q):
        if s < 0:                                                                  # links hinauf die breite, krumme Klinge
            if -17 < a < 34:
                bend = 0.0045 * (a + 17) ** 2
                lo, hi = -1.6 - bend * 0.35, 1.7 + 0.075 * (a + 17)
                if a > 25:
                    hi -= (a - 25) ** 1.35 * 0.32
                if lo < q < hi:
                    return g["blade_light"] if q > hi - 1.3 else g["blade_dark"] if q < lo + 1.0 else g["blade"]
            if -20 < a <= -17 and abs(q) < 6.0:
                return g["gold_light"] if a > -18.4 else g["gold_dark"]
            if -29 < a <= -20 and abs(q) < 1.4:
                return g["leather_light"] if round(a) % 2 else g["leather_dark"]
            if -33 < a <= -29 and math.hypot(a + 30.8, q) < 2.3:
                return g["gem"] if math.hypot(a + 30.8, q) < 1.1 else g["gold"]
            return None
        if -30 < a < 27 and abs(q) < (2.4 if a < -12 else 1.7):                    # rechts die Säule der Armbrust
            return g["gold"] if round(a) in (24, -13, -29) else g["wood_light"] if q < 0 else g["wood"]
        bow = a - (26.0 - 0.052 * q * q)                                           # der Bogen: in der Mitte dick, die Enden schmal
        if abs(q) < 13.5 and abs(bow) < 1.75 - abs(q) * 0.05:
            return g["steel_light"] if bow > 0.1 else g["steel_dark"] if bow < -0.9 else g["steel"]
        if abs(q) < 13.0 and abs(a - (11.0 + 0.45 * abs(q))) < 0.62 and abs(q) > 1.6:       # die gespannte Sehne
            return g["linen"]
        if 26 < a < 35 and abs(q) < (35 - a) * 0.34:
            return g["blade_light"] if q < 0 else g["blade"]
        return None
    return _cross(paint, 0.73)


# =============================================================================================
# Die Spitze rechts
# =============================================================================================

def _tip(g: dict, art, y: int, keys: dict) -> Image.Image:
    img = Image.new("RGBA", (TIP_W, TIP_H), CLEAR)
    _art(img, art, 0, TIP_H // 2 - y, {ch: g[k] for ch, k in keys.items()})
    _outline(img, OUTLINE)
    return img


def tip_knight(g: dict) -> Image.Image:
    """Die Spitze einer Turnierlanze mit ihrem Schirm."""
    art = ("....gG..................",
           "...ggGG.................",
           "..ggGGGG................",
           "gggGGGGGss..............",
           "fgGGGGGGSsss............",
           "fgGGGGGGcCfFcCss........",
           "FgGGGGGGcCfFcCSSsssss...",
           "FgGGGGGGcCfFcCSSSSSSSSss",
           "FgGGGGGGcCfFcCSSdddd....",
           "fgGGGGGGcCfFcCdd........",
           "fgDGGGGGSddd............",
           "gDDDGGGGdd..............",
           "..DDDGGG................",
           "...DDDD.................",
           "....DD..................")
    return _tip(g, art, 7, {"g": "gold_light", "G": "gold", "D": "gold_dark", "s": "blade_light", "S": "blade", "d": "blade_dark", "f": "field_light", "F": "field",
                            "c": "charge_light", "C": "charge"})


def tip_brute(g: dict) -> Image.Image:
    """Ein Axtblatt."""
    art = (".............ss...",
           "...........ssSs...",
           "..gg.....ssSSSss..",
           "wwgGss.ssSSSSSSs..",
           "wwgGSSSSSSSSSSSss.",
           "WWgGSSSGGSSSSSSSs.",
           "WWgGSSSgGSSSSSSSs.",
           "WWgGSSSSGGSSSSSSs.",
           "WWgGSSSSSSSSSSSSs.",
           "wwgGdddSSSSSSSSSs.",
           "wwgGd..ddSSSSSSss.",
           "..GG.....dSSSSSs..",
           "...........dSSSs..",
           "............dSs...",
           ".............d....")
    return _tip(g, art, 7, {"s": "steel_light", "S": "steel", "d": "steel_dark", "g": "gold_light", "G": "gold", "w": "wood_light", "W": "wood"})


def tip_fencer(g: dict) -> Image.Image:
    """Korb und Klinge eines Linkhanddolchs."""
    art = ("....ggG.................",
           "..gg..GG................",
           ".gg....GG...............",
           "gg.gG...G...............",
           "Gg..gG..Gg..............",
           "gGggGGrGGgss............",
           "gGrRrGRrGGSSsssss.......",
           "gGRrRGrRGGSSSSSSSSsssss.",
           "gGGGGGRGGgddddddd.......",
           "Gg..gG..Gg..............",
           "gg.gG...G...............",
           ".GG....GG...............",
           "..GG..GG................",
           "....GGG.................")
    return _tip(g, art, 7, {"g": "gold_light", "G": "gold", "r": "gem_light", "R": "gem", "s": "blade_light", "S": "blade", "d": "blade_dark"})


def tip_fox(g: dict) -> Image.Image:
    """Ein gefiederter Bolzen."""
    art = ("cc......................",
           "Fccc..............s.....",
           ".FFccc............ss....",
           "...FFccc..........Sss...",
           "gwwwwwwwwwwwwwwwwgSSSss.",
           "gWWWWWWWWWWWWWWWWGSSSSSs",
           "...CCFFF..........ddd...",
           ".CCFFF............dd....",
           "CFFF..............d.....",
           "CC......................")
    return _tip(g, art, 5, {"c": "charge_light", "C": "charge", "F": "field_light", "g": "gold_light", "G": "gold_dark", "w": "wood_light", "W": "wood_dark",
                            "s": "blade_light", "S": "blade", "d": "blade_dark"})


DECOS = {"knight": deco_knight, "brute": deco_brute, "fencer": deco_fencer, "fox": deco_fox}
BACKS = {"knight": back_knight, "brute": back_brute, "fencer": back_fencer, "fox": back_fox}
TIPS = {"knight": tip_knight, "brute": tip_brute, "fencer": tip_fencer, "fox": tip_fox}


# =============================================================================================
# Kronen, Rahmen, Schild
# =============================================================================================

CROWNS = {
    "barony": (".................",                                                # ein Reif, um den sich eine Perlenschnur windet
               ".................",
               ".................",
               "..o....o....o....",
               ".###############.",
               ".oo##oo##oo##oo#.",
               ".==oo==oo==oo==o.",
               "..=============.."),
    "county": (".................",                                                # neun Perlen
               ".................",
               "o...o...o...o...o",
               "#..###.###.###..#",
               "##.#g#.#g#.#g#.##",
               ".###############.",
               ".=o==o==o==o==o=.",
               "..=============.."),
    "march": (".................",                                                 # Blätter und Perlen im Wechsel
              "........#........",
              "#...o..###..o...#",
              "##..#.#####.#..##",
              ".##.#..###..#.##.",
              ".###############.",
              ".=g==o==g==o==g=.",
              "..=============.."),
    "principality": ("........#........",                                          # Laubkrone mit einem Bügel
                     ".......###.......",
                     "..#..#.#g#.#..#..",
                     "..##.#######.##..",
                     "#.####.###.####.#",
                     ".###############.",
                     ".=g=g==g=g==g=g=.",
                     "..=============.."),
    "duchy": (".................",                                                 # hohe Blätter
              "#.......#.......#",
              "##.....###.....##",
              ".##.#.##g##.#.##.",
              ".####.#####.####.",
              "..#############..",
              "..=g==g=g=g==g=..",
              "...===========..."),
    "kingdom": ("........o........",                                               # die hohe Krone
                "...o...###...o...",
                "o..#...#g#...#..o",
                "#.###.#####.###.#",
                "##g#####g#####g##",
                ".###############.",
                ".=g==g==g==g==g=.",
                "..=============.."),
}


def crown(rank: str, g: dict) -> Image.Image:
    art = CROWNS[rank]
    img = Image.new("RGBA", (19, 10), CLEAR)
    px = img.load()
    for y, row in enumerate(art):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            if ch == "g":
                col = g["gem_light"] if x % 2 else g["gem"]
            elif ch == "o":
                col = hexc("pearl:0.9") if x < 11 else hexc("pearl:0.6")
            elif ch == "=":
                col = mix(g["gold"], g["gold_dark"], 0.35) if x < 11 else g["gold_dark"]
            else:
                above = y > 0 and art[y - 1][x] != "."
                col = g["gold_light"] if not above else g["gold"] if x < 11 else mix(g["gold"], g["gold_dark"], 0.45)
            px[x + 1, y + 1] = col
    _outline(img, OUTLINE)
    return img


def frame(name: str, g: dict) -> Image.Image:
    bb.GEMS = (0.5,)
    pal = PALETTES[name]
    img = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)
    DECOS[name](img, g)
    bb.frame_border(img, pal)
    rb._poise_frame(img, g)
    bb.emblem(img, dict(pal, acc="field:0.62"))
    px = img.load()
    x0, x1, y0, y1 = BAR_X - 3, BAR_X + BAR_W + 2, BAR_Y - 3, BAR_Y + BAR_H + 2
    for x in range(x0 + 9, x1 - 4, 22):                                            # Schmucknägel
        if abs(x - MID) < 9:
            continue
        for y in (y0 + 1, y1 - 1):
            put(px, img, x - 1, y, g["gold_dark"])
            put(px, img, x, y, g["gold_light"])
            put(px, img, x + 1, y, g["gold"])
    for (cx, dx), (cy, dy) in (((x0, 1), (y0, 1)), ((x0, 1), (y1, -1)), ((x1, -1), (y0, 1)), ((x1, -1), (y1, -1))):
        for i in range(6):                                                         # beschlagene Ecken
            for j in range(3):
                if i + j < 6 and (i > 0 or j > 0):
                    put(px, img, cx + dx * i, cy + dy * j, OUTLINE if i == 0 or j == 0 else g["gold_light"] if j == 1 and dy > 0 else g["gold"])
    return img


#: der Schild in dreifacher Auflösung
SHIELD_X, SHIELD_Y, SHIELD_W, SHIELD_H = 116, 130, 51, 45


def _inside(x: float, y: float, inset: float) -> bool:
    """Innerhalb des Schilds (Mitte oben = 0, 0), um ``inset`` nach innen gerückt?"""
    half = SHIELD_W / 2 - inset
    if y < inset or y > SHIELD_H - inset * 1.35:
        return False
    k = max(0.0, (y - 21.0) / (SHIELD_H - 21.0 - inset * 0.35))
    return abs(x) < half * math.sqrt(max(0.0, 1 - k ** 2.3))


def shield(g: dict):
    """Rand aus Metall, darin das Wappen: Bild und je Bildpunkt (u, v, Ton) oder nichts."""
    img = Image.new("RGBA", (SHIELD_W, SHIELD_H), CLEAR)
    px = img.load()
    arms = {}
    for y in range(SHIELD_H):
        for x in range(SHIELD_W):
            dx, dy = x + 0.5 - SHIELD_W / 2, y + 0.5
            if not _inside(dx, dy, 0.0):
                continue
            if not _inside(dx, dy, 2.0):
                px[x, y] = OUTLINE
            elif not _inside(dx, dy, 4.6):
                lit = 0.5 - 0.5 * (dx / SHIELD_W * 1.3 + dy / SHIELD_H - 0.5)
                px[x, y] = mix(g["gold_dark"], g["gold_light"], max(0.0, min(1.0, 0.1 + lit)))
            elif not _inside(dx, dy, 5.6):
                px[x, y] = OUTLINE
            else:
                px[x, y] = (0, 0, 0, 255)
                u = (dx + 20.0) / 40.0
                v = 0.5 + (dy - 21.5) / 80.0
                bulge = 1.0 - (dx / 20.0) ** 2
                tone = 0.50 + 0.14 * bulge - 0.22 * (dy / SHIELD_H - 0.4) - 0.10 * dx / 20.0
                arms[x, y] = (min(0.999, max(0.0, u)), min(0.999, max(0.0, v)), tone)
    return img, arms


# =============================================================================================
# Das Ganze
# =============================================================================================

FILLS = {
    "knight": lambda x, y: _knight_fill(x, y), "brute": lambda x, y: _brute_fill(x, y), "fencer": lambda x, y: _fencer_fill(x, y), "fox": lambda x, y: _fox_fill(x, y),
}


def _knight_fill(x: int, y: int) -> float:
    """Kettengeflecht: versetzte Ringe."""
    row = y // 3
    cx, cy = ((x + (row % 2) * 4) % 8) - 3.5, (y % 3) - 1.0
    d = math.hypot(cx * 0.8, cy * 1.5)
    return 0.92 if abs(d - 2.0) < 0.55 and cy < 0.5 else 0.66 if abs(d - 2.0) < 0.9 else 0.34


def _brute_fill(x: int, y: int) -> float:
    """Risse wie in Glut: grobe Schollen mit hellen Fugen."""
    best = second = 9.0
    for i in range(-1, 2):
        for j in range(-1, 2):
            gx, gy = x // 16 + i, y // 5 + j
            px = (gx + 0.2 + 0.6 * hash01(gx % 16, gy, 91)) * 16                     # alle 256 Bildpunkte von vorn: nahtlos
            py = (gy + 0.2 + 0.6 * hash01(gx % 16, gy, 92)) * 5
            d = math.hypot((x - px) / 16, (y - py) / 5)
            if d < best:
                best, second = d, best
            elif d < second:
                second = d
    edge = second - best
    return 1.0 if edge < 0.07 else 0.7 if edge < 0.18 else 0.32 + 0.22 * hash01(round(best * 40), 7)


def _fencer_fill(x: int, y: int) -> float:
    """Rauten wie auf Seide, in jeder ein Stich."""
    u, v = (x + y * 2) % 16, (x - y * 2) % 16
    if u == 0 or v == 0:
        return 0.9
    centre = abs((x % 16) - 8) + abs(y - 4) * 2
    return 0.98 if centre < 1.5 else 0.42 + 0.2 * (1 - centre / 16)


def _fox_fill(x: int, y: int) -> float:
    """Fell: schräge Strähnen."""
    s = (x * 1.0 + y * 1.4 + 1.6 * math.sin(math.tau * x / 32)) % 8
    if s < 1.0:
        return 0.95 if hash01(x // 8, y // 3, 5) > 0.35 else 0.7
    return 0.32 + 0.38 * (1 - s / 8) + 0.08 * hash01(x, y, 8)


def _strips(name: str, img: Image.Image) -> None:
    pal = PALETTES[name]
    old = rb.PALETTES.get(name), rb.fill_value
    rb.PALETTES[name] = pal
    rb.fill_value = lambda n, x, y: FILLS[n](x, y)
    try:
        img.alpha_composite(rb.fill_strip(name), (0, 48))
        img.alpha_composite(rb.empty_strip(name), (0, 58))
        img.alpha_composite(rb.poise_strip(name), (64, 192))
    finally:
        rb.fill_value = old[1]
        if old[0] is None:
            del rb.PALETTES[name]


def layout(name: str) -> tuple[Image.Image, dict]:
    """Die ganze Textur in den Farben des laufenden Durchgangs."""
    key = "lord_" + name
    pal = PALETTES[name]
    g = colors(name)
    bb.ELEMENTS[key] = pal
    bb.BANNER_COLORS[key] = BANNER
    img = Image.new("RGBA", (256, 256), CLEAR)
    fr = frame(name, g)
    img.alpha_composite(fr, (0, 0))
    _strips(name, img)
    img.alpha_composite(bb.trail_strip(key), (0, 68))
    img.alpha_composite(bb.shine_strip(), (184, 58))
    gems = dict(pal, acc="gem:0.55", glow="gem:0.98")
    img.alpha_composite(bb.gem(gems, False), (204, 58))
    img.alpha_composite(bb.gem(gems, True), (214, 58))
    glow = bb.aura(key, fr)
    gp = glow.load()
    for side in (0, 1):
        for y in range(POISE_H):
            for x in range(POISE_W):
                gp[(MID - POISE_GAP - POISE_W + x) if side == 0 else (MID + POISE_GAP + x), POISE_Y + y] = CLEAR
    img.paste(glow, (0, 80))
    img.alpha_composite(bb.banner_tile(key), (64, 128))
    cap = bb.banner_cap(key)
    img.alpha_composite(cap, (80, 128))
    img.alpha_composite(cap.transpose(Image.FLIP_LEFT_RIGHT), (96, 128))
    sh, arms = shield(g)
    img.alpha_composite(sh, (SHIELD_X, SHIELD_Y))
    for i, rank in enumerate(RANKS):
        img.alpha_composite(crown(rank, g), (176, 128 + 10 * i))
    img.alpha_composite(BACKS[name](g), (64, 196))
    img.alpha_composite(TIPS[name](g), (140, 196))
    return img, {(SHIELD_X + x, SHIELD_Y + y): v for (x, y), v in arms.items()}


def coded(name: str) -> tuple[Image.Image, Image.Image, Image.Image]:
    """Drei Bilder (siehe oben): je Tonleiter ein Durchgang, in dem nur sie leuchtet; was dann noch da ist, ist fest."""
    global _pass
    used = sorted({v.split(":")[0] for v in list(PALETTES[name].values()) + list(BANNER.values()) if ":" in v} | {"field", "pearl"}, key=KEYS.index)
    saved = bb.hexc, rb.hexc
    bb.hexc = rb.hexc = hexc
    try:
        _pass = None
        base, arms = layout(name)
        const = np.asarray(base).astype(np.int32)
        passes = {}
        for key in used:
            _pass = key
            passes[key] = np.asarray(layout(name)[0]).astype(np.int32)[..., :3] - const[..., :3]
    finally:
        _pass = None
        bb.hexc, rb.hexc = saved
    h, w = const.shape[:2]
    weight = np.stack([np.clip(passes[k][..., 0], 0, 255) for k in used])
    place = np.stack([np.clip(passes[k][..., 1], 0, 255) for k in used])
    order = np.argsort(-weight, axis=0)
    total = weight.sum(axis=0)
    a, b, c = np.zeros((h, w, 4), np.uint8), np.zeros((h, w, 4), np.uint8), np.zeros((h, w, 4), np.uint8)
    number = np.array([KEYS.index(k) for k in used])
    rows, cols = np.mgrid[0:h, 0:w]
    w1, w2 = weight[order[0], rows, cols], weight[order[1], rows, cols]
    p1, p2 = place[order[0], rows, cols], place[order[1], rows, cols]
    grow = total / np.maximum(1, w1 + w2)
    at = lambda p, q: np.where(q > 0, np.clip(np.round(255.0 * p / np.maximum(1, q)), 0, 255), 0)  # noqa: E731
    a[..., 0], a[..., 1], a[..., 2], a[..., 3] = number[order[0]], at(p1, w1), np.clip(np.round(w1 * grow), 0, 255), const[..., 3]
    b[..., 0], b[..., 1], b[..., 2], b[..., 3] = number[order[1]], at(p2, w2), np.clip(np.round(w2 * grow), 0, 255), 255
    c[..., :3], c[..., 3] = np.clip(const[..., :3], 0, 255), 255
    for (x, y), (u, v, tone) in arms.items():
        a[y, x] = (lords.CREST, int(u * 256), 255, 255)
        b[y, x] = (int(v * 256), round(255 * max(0.0, min(1.0, tone))), 0, 255)
    clear = const[..., 3] == 0
    for part in (a, b, c):
        part[clear] = 0
    return tuple(Image.fromarray(p, "RGBA") for p in (a, b, c))


# =============================================================================================
# Vorschau
# =============================================================================================

def compose(images, table: np.ndarray, arms: np.ndarray) -> Image.Image:
    """Setzt die Farben ein (genau so rechnet LordBars.java)."""
    a, b, c = (np.asarray(i).astype(np.int32) for i in images)
    crest = a[..., 0] == lords.CREST
    k1, k2 = np.where(crest, 0, a[..., 0]), np.where(crest, 0, b[..., 0])
    rgb = c[..., :3] + table[k1, a[..., 1]] * a[..., 2:3] / 255.0 + table[k2, b[..., 1]] * b[..., 2:3] / 255.0
    au, av = np.minimum(19, a[..., 1] * 20 // 256), np.minimum(39, b[..., 0] * 40 // 256)
    rgb = np.where(crest[..., None], table[arms[av, au], b[..., 1]], rgb)
    out = np.zeros(a.shape, np.uint8)
    out[..., :3] = np.clip(np.round(rgb), 0, 255)
    out[..., 3] = a[..., 3]
    return Image.fromarray(out, "RGBA")


def bright(field: str, charge: str, border: str) -> str:
    """Die kräftigste Farbe des Reichs (wie LordTraits.bright)."""
    for color in (field, charge, border):
        if color not in ("black", "white"):
            return color
    return field if field == "white" else charge


def realm_texture(name: str, traits, images=None, faces=None) -> Image.Image:
    pal = traits.palette()
    field, charge, border = traits.colors[:3]
    bar = bright(field, charge, border)
    stops = {k: pal[k] if k in lords.CHOICES else lords.FIXED[k] for k in lords.KEYS}
    stops["bar"] = lords.DYES[bar]
    stops["deep"] = lords.FIXED["under"] if bar == "white" else lords.DYES[bar]
    table = np.stack([lords._ramp(stops[k]) for k in KEYS])
    tex = compose(images or coded(name), table, lords.arms_preview(traits.arms))
    tex.alpha_composite(tex.crop((176, 128 + 10 * RANKS.index(traits.rank), 195, 138 + 10 * RANKS.index(traits.rank))), (EMB_X - 10, 0))
    if faces:
        tex.alpha_composite(faces[0], (0, 128))
        tex.alpha_composite(faces[1], (0, 192))
    return tex


def scene(tex: Image.Image, hp: float, poise: float, zoom: int = 3) -> Image.Image:
    small = rb.scene(tex, hp, poise)
    out = small.resize((small.width * zoom, small.height * zoom), Image.NEAREST)
    sh = tex.crop((SHIELD_X, SHIELD_Y, SHIELD_X + SHIELD_W, SHIELD_Y + SHIELD_H)).resize((17 * zoom, 15 * zoom), Image.LANCZOS if zoom < 3 else Image.NEAREST)
    out.alpha_composite(sh, ((16 + MID - 8) * zoom, (19 + FRAME_H - 15) * zoom))
    return out


def main() -> None:
    if len(sys.argv) > 1:
        sys.path.insert(0, str(Path(sys.argv[2]).parent)) if len(sys.argv) > 2 else None
        T = lambda rank, f, c_, trim, gem, arms, steel="bright", leather="brown", fur="fox": lords.Traits(  # noqa: E731
            rank, "m1", "short", "", False, (f, c_, c_, trim, steel, leather, "black", fur, "fair", "brown", "blue", gem), tuple((x, "charge") for x in arms))
        rows = {
            "knight": (T("county", "blue", "yellow", "gold", "ruby", ("lion",)), T("kingdom", "red", "white", "silver", "sapphire", ("eagle",))),
            "brute": (T("duchy", "green", "white", "bronze", "topaz", ("bear",), "dark"), T("barony", "black", "yellow", "iron", "ruby", ("boar",))),
            "fencer": (T("principality", "purple", "yellow", "gold", "amethyst", ("rose",)), T("march", "white", "red", "silver", "ruby", ("lily",))),
            "fox": (T("county", "yellow", "black", "gold", "emerald", ("stag",), fur="fox"), T("kingdom", "green", "yellow", "copper", "ruby", ("wolf",), leather="green")),
        }
        tiles = []
        for name in STYLES:
            images = coded(name)
            tiles.append([scene(realm_texture(name, t, images), 0.78 if i == 0 else 0.36, 0.8 if i == 0 else 0.3) for i, t in enumerate(rows[name])])
        w, h = tiles[0][0].size
        out = Image.new("RGBA", (2 * (w + 12) + 12, len(tiles) * (h + 10) + 10), (74, 96, 80, 255))
        for j, row in enumerate(tiles):
            for i, tile in enumerate(row):
                out.alpha_composite(tile, (12 + i * (w + 12), 10 + j * (h + 10)))
        out.convert("RGB").save(sys.argv[1])
        return
    OUT.mkdir(parents=True, exist_ok=True)
    for name in STYLES:
        for part, image in zip("abc", coded(name)):
            image.save(OUT / f"lord_{name}_{part}.png")
        print("lord_" + name)


if __name__ == "__main__":
    main()

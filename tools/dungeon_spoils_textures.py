#!/usr/bin/env python3
"""
Texturen der Dungeonbeute (3.2.5) im Vanilla-Stil (siehe tools/item_style.py):

  * die Waffen im Inventar (schräg wie die Schwerter): Gruftklinge, Frostspeer, Gezeitenanker – in der Hand werden sie plastisch
    (tools/relief_models.py); der Frostspeer dazu in doppelter Auflösung wie der Wurfspeer (frost_spear_in_hand, 32 x 32);
  * die Wächterrüstung: Bilder im Inventar und die getragene Rüstung (wie tools/armor_art.py);
  * das Zubehör der Dungeons: Fallenfinder-Amulett, Ring der Spiegelbilder, Talisman der Wahrheit;
  * Schriftrolle der Heimkehr, Gewölbeschlüssel, Seelenglocke;
  * die Trophäen der vier Endgegner (Bilder: der Kopf auf dem Sockel) und die Schätze (Bilder und die Blocktexturen der Modelle);
  * die verschlossene Schatztruhe.

Aufruf: python3 tools/write_textures.py dungeon_spoils_textures – oder mit --preview DATEI ein Übersichtsbild.
"""
from __future__ import annotations

import math
import sys
from typing import Callable

from PIL import Image

import accessory_textures as acc
import armor_art
import item_style as st
import items_armor as armor
import items_gear as gear
import throwing_textures as throw

Px = tuple[str, int]

# =============================================================================
# Tonleitern
# =============================================================================

CRYPT_STEEL = st.ramp("#5b6178", dark=0.16, light=0.9, cool=280, chroma_dark=1.2)
BONE = st.ramp("#e2d8c0", dark=0.35, light=0.98)
GRIP = st.ramp("#4a3026", dark=0.12, light=0.72, cool=10)
SOUL = st.ramp("#4fd6ec", dark=0.35, light=1.0, cool=200, chroma_light=0.5)
ICE = st.ramp("#8ccff0", dark=0.34, light=0.99, cool=255, warm=200, chroma_light=0.3)
FROST_SHAFT = st.ramp("#3d5a80", dark=0.14, light=0.82, cool=260)
SILVER = st.ramp("#b8c2d8", dark=0.3, light=0.99, cool=255)
FROST_WRAP = st.ramp("#6f9fc4", dark=0.2, light=0.92, cool=240)
ANCHOR = st.ramp("#5f6b78", dark=0.16, light=0.88, cool=240, chroma_dark=1.3)
VERDIGRIS = st.ramp("#4c9c88", dark=0.2, light=0.9, cool=220, warm=170)
ROPE = st.ramp("#b39b6c", dark=0.25, light=0.92, cool=40)
GOLD = acc.METAL["gold"]
IRON = st.ramp("#8a929c", dark=0.2, light=0.94, chroma_dark=1.3)
IRON_DARK = st.ramp("#5a606a", dark=0.14, light=0.84, cool=250, chroma_dark=1.3)
RUBY = st.ramp("#d0283c", dark=0.2, light=0.95, cool=345, warm=20, chroma_dark=1.1)
SAPPHIRE = st.ramp("#2f6fd6", dark=0.2, light=0.97, cool=260, warm=220)
EMERALD = st.ramp("#26b85a", dark=0.24, light=0.95, cool=190, warm=110)
AMETHYST = st.ramp("#9a5ad6", dark=0.24, light=0.96, cool=285, warm=320)
AMBER = st.ramp("#ff9a1a", dark=0.32, light=1.0, cool=25, warm=85)
PARCHMENT = st.ramp("#e8dcbc", dark=0.4, light=1.0, cool=60, warm=80)
INK = st.ramp("#5a3d8a", dark=0.2, light=0.8, cool=280)
WAX = st.ramp("#b3242a", dark=0.2, light=0.9, cool=350, warm=30)
BELL_BRONZE = st.ramp("#6a5236", dark=0.14, light=0.84, cool=20, warm=80)
WOOD = st.ramp("#6a4a2e", dark=0.14, light=0.8, cool=20)
DARK_WOOD = st.ramp("#43301f", dark=0.1, light=0.66, cool=15)
STONE = st.ramp("#3a3640", dark=0.1, light=0.72, cool=280)
RUNESTONE = st.ramp("#7d7a74", dark=0.16, light=0.9, cool=260)
TROLL = st.ramp("#6f8a5a", dark=0.16, light=0.88, cool=160, warm=90)
TROLL_HAIR = st.ramp("#3b3a2a", dark=0.1, light=0.6, cool=60)
GHOST = st.ramp("#9fd8e0", dark=0.3, light=1.0, cool=230, warm=190, chroma_light=0.3)
HAT = st.ramp("#2c2a36", dark=0.08, light=0.56, cool=270)
WINE = st.ramp("#5e1022", dark=0.1, light=0.6, cool=340)
VELVET = st.ramp("#8e1b2c", dark=0.14, light=0.7, cool=345)
MIRROR_GLASS = st.ramp("#c9c2f2", dark=0.42, light=1.0, cool=270, warm=250, chroma_light=0.3)
WARDEN_PLATE = st.ramp("#5d6673", dark=0.16, light=0.9, cool=250, chroma_dark=1.3)
WARDEN_GLOW = st.fixed("#5a2a06", "#8a4408", "#c8680c", "#ff9a1a", "#ffc04a", "#ffe08a", "#fff6d0")
WHITE = st.ramp("#e8ecf2", dark=0.5, light=1.0, cool=250)


def render(s: st.Spr, ramps: dict[str, st.Ramp], prefer: tuple[str, ...] = ("A", "B", "C", "D", "E", "F", "G")) -> Image.Image:
    return s.outline(prefer=prefer).image(ramps)


# =============================================================================
# Schräg gelegte Gegenstände (unten links der Griff, oben rechts die Spitze)
# =============================================================================

LENGTH = math.hypot(14.8, 14.8)


def diagonal(fn: Callable[[float, float], Px | None]) -> st.Spr:
    """Ein Gegenstand entlang der Diagonale: {@code fn(s, off)} – s in Pixeln von unten links, off quer dazu (positiv: oben links,
    die Lichtseite) – gibt (Slot, Stufe) oder None."""
    s = st.Spr()
    p0 = (0.6, 15.4)
    ax, ay = 14.8 / LENGTH, -14.8 / LENGTH
    nx, ny = ay, -ax
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - p0[0], y + 0.5 - p0[1]
            along = dx * ax + dy * ay
            off = dx * nx + dy * ny
            if 0.0 <= along <= LENGTH:
                px = fn(along, off)
                if px is not None:
                    s.set(x, y, px)
    return s


def crypt_blade() -> Image.Image:
    """Gruftklinge: ein kleiner Schädel als Knauf, ein Griff aus dunklem Leder, die Parierstange aus Knochen, darüber die Klinge aus
    dunklem Stahl mit einer Hohlkehle, in der Seelenrunen glimmen."""
    def fn(s: float, off: float) -> Px | None:
        a = abs(off)
        lit = off > 0
        if s < 2.4:
            return ("B", 5 if lit else 3) if a < 1.3 else None
        if s < 5.6:
            return ("C", 4 if int(s * 2.2) % 2 == 0 else 2) if a < 0.62 else None
        if s < 7.0:
            if a < 0.62:
                return ("B", 4)
            return ("B", 5 if lit else 3) if a < 3.0 else None
        w = 1.55 * (1.0 - (s - 7.0) / (LENGTH - 7.0)) ** 0.5 + 0.35
        if a > w:
            return None
        if a < 0.36 and 9.0 < s < 18.0:
            return ("D", 5) if int(s * 1.7) % 4 == 0 else ("A", 3)
        return ("A", 6 if lit else 4)
    spr = diagonal(fn)
    return render(spr, {"A": CRYPT_STEEL, "B": BONE, "C": GRIP, "D": SOUL}, prefer=("A", "B", "C", "D"))


def frost_spear() -> Image.Image:
    """Frostspeer: ein Schaft aus dunklem, blau lasiertem Holz mit silbernen Ringen und einer frostblauen Wicklung, oben die lange,
    gezackte Spitze aus Eis."""
    def fn(s: float, off: float) -> Px | None:
        a = abs(off)
        lit = off > 0
        if s < 1.2:
            return ("B", 4) if a < 0.8 else None
        if s < 12.6:
            if a > 0.62:
                return None
            if 5.0 < s < 8.0:
                return ("C", 5 if int(s * 2) % 2 == 0 else 3)
            return ("A", 4 if lit else 2)
        if s < 13.6:
            return ("B", 5 if lit else 3) if a < 1.2 else None
        w = 1.6 * (1.0 - (s - 13.6) / (LENGTH - 13.6)) ** 0.75 + 0.3
        if a > w:
            return None
        if a < 0.4:
            return ("E", 6)
        return ("E", 5 if lit else 3)
    spr = diagonal(fn)
    return render(spr, {"A": FROST_SHAFT, "B": SILVER, "C": FROST_WRAP, "E": ICE}, prefer=("E", "B", "A", "C"))


def frost_spear_in_hand() -> Image.Image:
    """Der Frostspeer in der Hand (32 x 32, wie der Wurfspeer): die Spitze links oben – ein Eiskristall mit hellem Grat –, ein
    silberner Kragen, der blaue Schaft, die frostblaue Wicklung dort, wo die Speere von Minecraft ihren Griff haben, unten ein
    silberner Schuh."""
    img = throw.blank(32)

    def col(ramp: st.Ramp, level: int) -> tuple:
        return ramp[max(0, min(6, level))]

    def half(s: int) -> float:
        if s <= 3:
            return 0.5
        if s <= 14:
            return 0.5 + min(2.2, (s - 3) * 0.5)
        if s <= 16:
            return 1.7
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
            off = (x - y) - 0.5
            if abs(off) > hw:
                continue
            lit = off > 0
            edge = abs(off) > hw - 1.0
            if s <= 16:
                if s <= 3 or abs(off) < 0.6:
                    c = col(ICE, 6)
                elif edge:
                    c = col(ICE, 5 if lit else 3)
                else:
                    c = col(ICE, 4 if lit else 2)
                # Zacken: hier und da ein Splitter Reif
                if edge and s in (7, 11, 14):
                    c = col(WHITE, 6)
            elif s <= 19:
                c = col(SILVER, 5 if lit else 3)
            elif s >= 57:
                c = col(SILVER, 4 if lit else 2)
            elif 33 <= s <= 45:
                c = col(FROST_WRAP, (5 if (s // 2) % 2 == 0 else 4) if lit else (3 if (s // 2) % 2 == 0 else 2))
            elif s in (24, 29, 50):
                c = col(SILVER, 4 if lit else 2)
            else:
                c = col(FROST_SHAFT, 4 if lit else 2)
            throw.put(img, x, y, c)
    throw.outline(img)
    return img


def supersampled(fn: Callable[[float, float], str | None], n: int = 6, cover: float = 0.42,
                 levels: tuple[int, int, int] = (5, 4, 3)) -> st.Spr:
    """Wie {@code diagonal}, nur aus Formen: {@code fn(s, off)} gibt den Slot an jeder Stelle, jedes Pixel wird n x n mal
    abgetastet (so werden Ringe und Bögen rund) und bekommt den Slot, der es am meisten bedeckt – wenn genug davon da ist.
    Schattiert wird mit Kantenlicht (levels: hell, Mitte, dunkel): oben oder links frei hell, unten oder rechts frei dunkel."""
    p0 = (0.6, 15.4)
    ax, ay = 14.8 / LENGTH, -14.8 / LENGTH
    nx, ny = ay, -ax
    slots: dict[tuple[int, int], str] = {}
    for y in range(16):
        for x in range(16):
            count: dict[str, int] = {}
            for j in range(n):
                for i in range(n):
                    dx, dy = x + (i + 0.5) / n - p0[0], y + (j + 0.5) / n - p0[1]
                    slot = fn(dx * ax + dy * ay, dx * nx + dy * ny)
                    if slot is not None:
                        count[slot] = count.get(slot, 0) + 1
            if count and sum(count.values()) >= cover * n * n:
                slots[(x, y)] = max(sorted(count.items()), key=lambda e: e[1])[0]
    s = st.Spr()
    for (x, y), slot in slots.items():
        lit = (x - 1, y) not in slots or (x, y - 1) not in slots
        shade = (x + 1, y) not in slots or (x, y + 1) not in slots
        s.set(x, y, (slot, levels[0] if lit and not shade else levels[2] if shade and not lit else levels[1]))
    return s


def tide_anchor() -> Image.Image:
    """Gezeitenanker: unten der Ring, darüber quer der Stock, der lange Schaft aus dunklem Erz und oben die Krone mit den zwei
    Armen, die sich weit zum Ring zurückbiegen; an ihren Enden die Flunken, grün angelaufen. (Aus Formen gerastert: Ein Bogen,
    der nur bis zur Seite reicht, sähe schräg gelegt aus wie eine Spitzhacke – erst die weit zurückgebogenen Arme mit den
    Flunken, der hohle Ring und der Stock machen den Anker.)"""
    ring_s, ring_r, ring_w = 2.69, 1.3, 0.6     # die Mitte des Rings liegt auf einem Pixel: das bleibt als Loch frei
    stock_s0, stock_s1, stock_w = 5.9, 6.9, 2.5
    radius, crown, arm_w, reach = 4.8, 19.6, 0.62, math.radians(118.0)
    fluke_len, fluke_w = 2.6, 1.3
    centre = crown - radius

    def fn(s: float, off: float) -> str | None:
        if abs(math.hypot(s - ring_s, off) - ring_r) < ring_w:
            return "A"
        if stock_s0 < s < stock_s1 and abs(off) < stock_w:
            return "A"
        if abs(math.hypot(s - centre, off) - radius) < arm_w and math.atan2(abs(off), s - centre) <= reach:
            return "A"
        for side in (1.0, -1.0):
            # vom Armende weiter in Richtung des Bogens (zum Ring hin) eine Spitze mit breitem Fuß
            es, eo = centre + radius * math.cos(reach), side * radius * math.sin(reach)
            ts, to = -math.sin(reach), side * math.cos(reach)
            along = (s - es) * ts + (off - eo) * to
            across = -(s - es) * to + (off - eo) * ts
            if -0.6 < along < fluke_len and abs(across) < fluke_w * (1.0 - max(0.0, along) / fluke_len):
                return "B"
        if ring_s + ring_r < s < crown and abs(off) < 0.6:
            return "A"
        return None
    return render(supersampled(fn, levels=(6, 5, 4)), {"A": ANCHOR, "B": VERDIGRIS}, prefer=("A", "B"))


def return_scroll() -> Image.Image:
    """Schriftrolle der Heimkehr: ein Pergament, zusammengerollt, mit goldenen Knäufen, in der Mitte das rote Siegel, darauf violett
    leuchtende Zeichen."""
    def fn(s: float, off: float) -> Px | None:
        a = abs(off)
        lit = off > 0
        if s < 2.4 or s > LENGTH - 2.4:
            return ("B", 5 if lit else 3) if a < 1.5 else None
        if 9.0 < s < 11.8:
            if 9.6 < s < 11.2 and a < 2.5:
                return ("D", 5 if lit else 3)
            if a < 2.1:
                return ("D", 3)
        if a < 2.1:
            if a < 1.0 and int(s) % 3 == 0 and (3.0 < s < 8.5 or 12.5 < s < 18.0):
                return ("C", 4)
            level = 6 if off > 1.0 else 5 if off > -0.2 else 3 if off > -1.2 else 2
            return ("A", level)
        return None
    spr = diagonal(fn)
    return render(spr, {"A": PARCHMENT, "B": GOLD, "C": INK, "D": WAX}, prefer=("B", "D", "A", "C"))


def vault_key() -> Image.Image:
    """Gewölbeschlüssel: ein schwerer, alter Schlüssel – der Griff ein goldener Ring, der Schaft aus Eisen, der Bart mit einer
    Kerbe."""
    def fn(s: float, off: float) -> Px | None:
        a = abs(off)
        lit = off > 0
        d = math.hypot(s - 3.0, off)
        if d < 2.9:
            if d < 1.15:
                return None
            return ("B", 5 if lit else 3) if d > 2.0 else ("B", 4)
        if 5.8 < s < 6.9 and a < 1.35:
            return ("B", 4)
        if 5.8 < s < 19.6 and a < 0.62:
            return ("A", 4 if lit else 2)
        if 15.2 < s < 19.4 and -3.0 < off < -0.5:
            if 16.4 < s < 17.2 and off < -1.8:
                return None
            return ("A", 4 if s > 17.6 else 3)
        return None
    spr = diagonal(fn)
    return render(spr, {"A": IRON, "B": GOLD}, prefer=("B", "A"))


def soul_chime() -> Image.Image:
    """Seelenglöckchen: ein Griff aus dunklem Holz, die Glocke aus dunkler Bronze mit Goldkragen und Goldsaum, darunter als Klöppel
    eine Seelenflamme."""
    s = st.Spr()
    for x, y, px in ((7, 0, ("C", 4)), (8, 0, ("C", 3)), (6, 0, ("C", 3)), (9, 0, ("C", 2)), (7, 1, ("C", 5)), (8, 1, ("C", 3)),
                     (7, 2, ("C", 5)), (8, 2, ("C", 3))):
        s.set(x, y, px)
    widths = {3: 1.8, 4: 2.2, 5: 2.6, 6: 2.9, 7: 3.1, 8: 3.4, 9: 3.8, 10: 4.4, 11: 5.4}
    for y, w in widths.items():
        for x in range(16):
            dx = x + 0.5 - 8.0
            if abs(dx) > w:
                continue
            u = (dx + w) / (2 * w)
            if y == 11:
                s.set(x, y, ("B", 5 if u < 0.35 else 4 if u < 0.65 else 3))
            elif y == 3:
                s.set(x, y, ("B", 5 if u < 0.5 else 3))
            else:
                level = 5 if u < 0.22 else 4 if u < 0.45 else 3 if u < 0.7 else 2
                if y in (6, 7) and 0.3 < u < 0.7:
                    level = 1 if (x + y) % 2 == 0 else 2      # ein eingravierter Seelenring
                s.set(x, y, ("A", level))
    for x in range(5, 11):
        s.set(x, 12, ("A", 0))
    for x, y, lv in ((7, 12, 6), (8, 12, 5), (6, 13, 3), (7, 13, 5), (8, 13, 6), (9, 13, 3), (7, 14, 4), (8, 14, 3), (8, 15, 2)):
        s.set(x, y, ("D", lv))
    return render(s, {"A": BELL_BRONZE, "B": GOLD, "C": WOOD, "D": SOUL}, prefer=("D", "B", "A", "C"))


# =============================================================================
# Zubehör
# =============================================================================

def trap_finder_amulet() -> Image.Image:
    """Fallenfinder-Amulett: an einer Eisenkette eine Raute aus dunklem Eisen, darin ein Katzenauge aus Bernstein mit schmaler
    Pupille – das eiserne Auge, das sich nie schließt. (Erst war der Anhänger ein Dreieck: an der Kette sah er aus wie ein
    Glöckchen.)"""
    c = acc.Canvas()
    acc.chain(c, acc.METAL["iron"], bottom=6.5)
    frame = st.polygon([(7.5, 6.2), (12.6, 11.0), (7.5, 15.6), (2.4, 11.0)])
    c.shade(frame, IRON_DARK, "metal", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
    eye = st.polygon([(4.0, 11.0), (7.5, 8.8), (11.0, 11.0), (7.5, 13.2)])
    acc.gem_shade(c, eye, AMBER)
    for y in (10, 11, 12):
        c.put(7, y, AMBER, "pupil", 0)
        c.put(8, y, AMBER, "pupil", 0)
    return c.image(prefer=("pupil", "gem", "metal"))


def mirror_ring() -> Image.Image:
    """Ring der Spiegelbilder: ein Reif aus Mondsilber, darauf ein Splitter eines alten Spiegels (hell, mit einem Lichtstreif)."""
    return acc.ring(acc.METAL["moonsilver"], MIRROR_GLASS, "square")


def truth_talisman() -> Image.Image:
    """Talisman der Wahrheit: an einer Goldkette eine Goldscheibe, darauf ein offenes Auge mit einer Iris aus blauem Diamant."""
    c = acc.Canvas()
    acc.chain(c, GOLD, bottom=6.8)
    disc = acc.ell(7.5, 11.2, 4.1, 4.1)
    c.shade(disc, GOLD, "metal", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
    eye = acc.ell(7.5, 11.2, 2.7, 1.45)
    for p in eye:
        c.put(p[0], p[1], WHITE, "eye", 5 if p[1] <= 11 else 4)
    iris = acc.ell(7.5, 11.2, 1.25, 1.25)
    acc.gem_shade(c, iris, SAPPHIRE, sparkle=False)
    c.put(7, 11, SAPPHIRE, "gem", 0)
    c.put(8, 11, SAPPHIRE, "gem", 1)
    c.put(7, 10, SAPPHIRE, "gem", 6)
    return c.image(prefer=("gem", "eye", "metal"))


# =============================================================================
# Die Wächterrüstung
# =============================================================================

WARDEN_HELMET = """
................
................
................
.......f........
......fed.......
................
................
................
....0ts00st0....
.......00.......
.......00.......
................
"""

WARDEN_CHEST = """
................
................
..ed......dc....
................
................
.......ed.......
.......ts.......
.......sr.......
.......dc.......
................
................
................
....dddddddd....
"""

WARDEN_LEGS = """
................
................
..ffeeeeddddcc..
................
................
................
................
................
................
...d.......d....
"""

WARDEN_BOOTS = """
................
................
................
................
...fed....edc...
................
................
................
................
................
.ffeed....eddcc.
"""


def warden_icons(put: Callable[[str, Image.Image], None]) -> None:
    pieces = (("helmet", armor.CLOSED_HELMET), ("chestplate", armor.CHESTPLATE), ("leggings", armor.LEGGINGS), ("boots", armor.BOOTS))
    for (piece, shape), overlay in zip(pieces, (WARDEN_HELMET, WARDEN_CHEST, WARDEN_LEGS, WARDEN_BOOTS)):
        put(f"item/dungeon_warden_{piece}", armor.finish(armor.base(shape), overlay, {"A": WARDEN_PLATE, "B": gear.BRASS, "D": WARDEN_GLOW},
                                                      prefer=("A", "B", "D")))


def warden_design() -> armor_art.Design:
    """Die getragene Wächterrüstung: dunkler Stahl mit Messingsäumen, ein geschlossener Helm mit Messingkamm, in dessen Maske die
    Augen bernsteinfarben glimmen, auf der Brust ein glühender Stein in einer Messingfassung."""
    return armor_art.Design("dungeon_warden", {"A": WARDEN_PLATE, "B": gear.BRASS, "D": WARDEN_GLOW}, mask=True, d={
        "head_top": ["...ed...", "...fd...", "...fd...", "...fd...", "...fd...", "...fd...", "...fd...", "...ed..."],
        "head_front": ["...ed...", "...fd...", ".", "3ts33st3", "33333333", "34444443", "34444443"],
        "head_back": ["...ed...", "...fd...", "...ec..."],
        "body_front": [".", ".f....d.", "..f..d..", "...fd...", "...ed...", "...ts...", "...sr...", "...dc...", "...54...", ".",
                       "..dccb.."],
        "body_back": [".", ".", ".", "...ed...", "...dc..."],
        "arm_side": armor_art.TRIM_ARM,
        "boot_side": armor_art.TRIM_BOOT,
        "boot_front": armor_art.TRIM_BOOT + [".", ".", ".", "3563"],
        "belt_front": ["."] * 7 + ["fedtsdcb"],
        "belt_back": armor_art.TRIM_BELT,
        "belt_side": armor_art.TRIM_BELT_SIDE,
        "thigh_front": [".", ".", ".", ".", ".", "3663"],
    })


# =============================================================================
# Trophäen (Bilder: der Kopf des Endgegners auf dem Sockel)
# =============================================================================

def pedestal(s: st.Spr) -> None:
    """Der Sockel unten im Bild: polierter Schwarzstein mit Goldband."""
    for x in range(3, 13):
        s.set(x, 12, ("F", 5 if x < 8 else 4))
        s.set(x, 13, ("B", 5 if x < 6 else 4 if x < 10 else 3))
    for x in range(2, 14):
        s.set(x, 14, ("F", 3 if x < 9 else 2))
    for x in range(1, 15):
        s.set(x, 15, ("F", 2 if x < 9 else 1))


def shade_mask(s: st.Spr, mask: set[tuple[int, int]], slot: str, low: int = 2) -> None:
    lv = st.levels(st.light_field(mask, roundness=1.0), cuts=(-0.1, 0.35, 0.7, 0.9), low=low)
    for p in mask:
        s.set(p[0], p[1], (slot, lv[p]))


def crypt_king_trophy() -> Image.Image:
    """Der Gruftkönig: ein Schädel mit goldener Krone und Rubinen, in den Augenhöhlen Seelenfeuer."""
    s = st.Spr()
    skull = st.ellipse(7.5, 7.4, 3.6, 3.2) | {(x, y) for x in range(5, 11) for y in range(9, 12)}
    shade_mask(s, skull, "A")
    for x, y in ((5, 7), (6, 7), (9, 7), (10, 7), (5, 8), (10, 8)):
        s.set(x, y, ("A", 0))
    s.set(6, 8, ("D", 6))
    s.set(9, 8, ("D", 6))
    s.set(7, 9, ("A", 1))
    s.set(8, 9, ("A", 1))
    for x in range(5, 11):
        s.set(x, 11, ("A", 5 if x % 2 == 0 else 1))
    for x in range(4, 12):
        s.set(x, 4, ("B", 5 if x < 8 else 3))
    for x in (4, 7, 8, 11):
        s.set(x, 3, ("B", 4))
    for x in (4, 11):
        s.set(x, 2, ("B", 5))
    s.set(7, 2, ("B", 6))
    s.set(8, 2, ("B", 5))
    s.set(6, 4, ("E", 5))
    s.set(9, 4, ("E", 4))
    pedestal(s)
    return render(s, {"A": BONE, "B": GOLD, "D": SOUL, "E": RUBY, "F": STONE}, prefer=("B", "A", "E", "D", "F"))


def rune_warden_trophy() -> Image.Image:
    """Der Runenwächter: ein kantiger Kopf aus Stein, Runen glühen auf der Stirn, die Augen sind Glut."""
    s = st.Spr()
    head = {(x, y) for x in range(4, 12) for y in range(2, 12)} - {(4, 2), (11, 2), (4, 11), (11, 11)}
    shade_mask(s, head, "A")
    for x in range(4, 12):
        s.set(x, 6, ("A", 2))
    for x, y in ((5, 7), (6, 7), (9, 7), (10, 7)):
        s.set(x, y, ("D", 6 if x in (6, 9) else 4))
    for x, y in ((7, 3), (8, 3), (7, 4), (8, 5), (6, 4), (9, 4)):
        s.set(x, y, ("D", 5))
    for x in range(6, 10):
        s.set(x, 10, ("A", 1))
    pedestal(s)
    return render(s, {"A": RUNESTONE, "B": GOLD, "D": AMBER, "F": STONE}, prefer=("D", "A", "B", "F"))


def troll_father_trophy() -> Image.Image:
    """Der Trollvater: ein graugrüner Kopf mit wirrem Haar, kleinen Augen, einer dicken Nase und zwei Hauern."""
    s = st.Spr()
    head = st.ellipse(7.5, 7.0, 3.9, 4.0)
    shade_mask(s, head, "A")
    for x in range(4, 12):
        for y in (3, 4):
            if (x, y) in head:
                s.set(x, y, ("C", 3 if (x + y) % 2 == 0 else 2))
    s.set(5, 7, ("A", 0))
    s.set(10, 7, ("A", 0))
    s.set(6, 7, ("E", 6))
    s.set(9, 7, ("E", 6))
    for x, y, lv in ((7, 7, 5), (8, 7, 4), (7, 8, 5), (8, 8, 3), (6, 8, 4), (9, 8, 3)):
        s.set(x, y, ("A", lv))
    for x in range(6, 10):
        s.set(x, 10, ("A", 1))
    for x, y in ((5, 9), (5, 10), (10, 9), (10, 10)):
        s.set(x, y, ("B", 5))
    pedestal(s)
    return render(s, {"A": TROLL, "B": BONE, "C": TROLL_HAIR, "E": AMBER, "F": STONE}, prefer=("B", "A", "C", "E", "F"))


def ghost_captain_trophy() -> Image.Image:
    """Der Geisterkapitän: ein bleiches, durchscheinend blaues Gesicht unter einem schwarzen Dreispitz mit Goldborte."""
    s = st.Spr()
    face = st.ellipse(7.5, 8.2, 3.2, 3.4)
    shade_mask(s, face, "A")
    for x in range(2, 14):
        s.set(x, 5, ("C", 3 if x in (2, 13) else 2))
    for x in range(3, 13):
        s.set(x, 6, ("B", 5 if x < 8 else 3))
    for x in range(4, 12):
        s.set(x, 4, ("C", 3))
    for x in range(5, 11):
        s.set(x, 3, ("C", 4 if x < 8 else 2))
    s.set(7, 2, ("C", 3))
    s.set(8, 2, ("C", 2))
    s.set(6, 8, ("C", 0))
    s.set(9, 8, ("C", 0))
    s.set(6, 9, ("A", 3))
    s.set(9, 9, ("A", 3))
    for x in range(6, 10):
        s.set(x, 11, ("A", 2))
    pedestal(s)
    return render(s, {"A": GHOST, "B": GOLD, "C": HAT, "F": STONE}, prefer=("B", "C", "A", "F"))


def sand_pharaoh_trophy() -> Image.Image:
    """Der Sandpharao (3.3.3): die goldene Totenmaske mit türkisen Augen unter dem Kopftuch aus Gold und Lapis, Kobra und Bart."""
    s = st.Spr()
    face = {(x, y) for x in range(5, 11) for y in range(4, 11)}
    shade_mask(s, face, "B")
    for y in range(4, 12):
        for x in (3, 4, 11, 12):
            if y == 11 and x in (3, 12):
                continue
            s.set(x, y, ("C" if y % 2 == 0 else "B", 4 if x in (4, 11) else 2))
    for x in range(5, 11):
        s.set(x, 2, ("C" if x % 2 == 0 else "B", 4))
    for x in range(4, 12):
        s.set(x, 3, ("B" if x % 2 == 0 else "C", 5 if x < 8 else 3))
    s.set(7, 1, ("B", 6))
    s.set(8, 1, ("E", 4))
    for x in (6, 9):
        s.set(x, 6, ("D", 6))
        s.set(x, 5, ("C", 1))
    s.set(5, 6, ("C", 0))
    s.set(10, 6, ("C", 0))
    s.set(7, 7, ("B", 6))
    s.set(8, 7, ("B", 3))
    s.set(7, 9, ("E", 3))
    s.set(8, 9, ("E", 2))
    for y in (10, 11):
        s.set(7, y, ("C" if y == 10 else "B", 3))
        s.set(8, y, ("C" if y == 10 else "B", 2))
    pedestal(s)
    return render(s, {"B": GOLD, "C": SAPPHIRE, "D": SOUL, "E": RUBY, "F": STONE}, prefer=("B", "C", "D", "E", "F"))


# =============================================================================
# Schätze
# =============================================================================

def profile_shape(rows: dict[int, float], cx: float = 8.0) -> dict[int, list[tuple[int, float]]]:
    """Je Zeile die Pixel einer gedrehten Form (halbe Breite je Zeile) mit ihrer Lage von links (0) nach rechts (1)."""
    out: dict[int, list[tuple[int, float]]] = {}
    for y, w in rows.items():
        out[y] = [(x, (x + 0.5 - cx + w) / (2 * w)) for x in range(16) if abs(x + 0.5 - cx) <= w]
    return out


def metal_level(u: float) -> int:
    return 6 if u < 0.18 else 5 if u < 0.38 else 4 if u < 0.62 else 3 if u < 0.85 else 2


def golden_chalice_icon() -> Image.Image:
    """Goldkelch: eine weite Schale mit Rubinen, darin dunkler Wein, ein Schaft mit Knauf, ein breiter Fuß."""
    s = st.Spr()
    rows = {2: 5.2, 3: 5.0, 4: 4.6, 5: 4.0, 6: 3.2, 7: 2.0, 8: 0.9, 9: 1.7, 10: 0.9, 11: 0.9, 12: 2.6, 13: 3.8}
    for y, pixels in profile_shape(rows).items():
        for x, u in pixels:
            s.set(x, y, ("B", metal_level(u)))
    for x in range(4, 12):
        s.set(x, 2, ("D", 2 if x < 8 else 1))
    for x in (5, 8, 11):
        s.set(x, 4, ("E", 5))
    s.set(7, 4, ("E", 3))
    return render(s, {"B": GOLD, "D": WINE, "E": RUBY}, prefer=("B", "E", "D"))


def jeweled_crown_icon() -> Image.Image:
    """Juwelenkrone: ein Reif aus Gold mit drei Steinen, fünf Zacken mit Steinen obenauf, innen roter Samt."""
    s = st.Spr()
    for y in range(9, 13):
        for x in range(2, 14):
            u = (x - 2) / 11
            s.set(x, y, ("B", metal_level(u) - (1 if y == 12 else 0)))
    for x in range(3, 13):
        s.set(x, 8, ("C", 3 if x < 8 else 2))
    for px, tip in ((2, 4), (5, 6), (8, 3), (10, 6), (13, 4)):
        for y in range(tip + 1, 9):
            s.set(px, y, ("B", 5 if px < 8 else 3))
        s.set(px, tip, ("E" if px in (2, 13) else "F" if px == 8 else "G", 5))
    s.set(4, 10, ("E", 5))
    s.set(8, 10, ("F", 5))
    s.set(7, 10, ("F", 3))
    s.set(11, 10, ("G", 5))
    return render(s, {"B": GOLD, "C": VELVET, "E": RUBY, "F": SAPPHIRE, "G": EMERALD}, prefer=("E", "F", "G", "B", "C"))


def gem_casket_icon() -> Image.Image:
    """Edelsteinschatulle: dunkles Holz mit goldenen Ecken und Schloss, der Deckel offen, darin funkeln Steine."""
    s = st.Spr()
    for y in range(8, 14):
        for x in range(2, 14):
            corner = x in (2, 13) or y == 13
            s.set(x, y, ("B", 5 if x == 2 else 3) if corner else ("A", 4 if y < 10 else 3 if x < 8 else 2))
    s.set(7, 10, ("B", 5))
    s.set(8, 10, ("B", 4))
    s.set(7, 11, ("B", 3))
    s.set(8, 11, ("B", 2))
    for y in range(3, 7):
        for x in range(3 + (6 - y) // 2, 13 + (6 - y) // 2):
            if 0 <= x < 16:
                s.set(x, y, ("A", 5 if y < 5 else 4))
    for x in range(3, 13):
        s.set(x, 7, [("E", 5), ("F", 5), ("G", 5), ("E", 6), ("F", 4)][x % 5])
    return render(s, {"A": DARK_WOOD, "B": GOLD, "E": RUBY, "F": SAPPHIRE, "G": EMERALD}, prefer=("E", "F", "G", "B", "A"))


# =============================================================================
# Blocktexturen der Schätze und der Truhe (16 x 16, die Modelle nehmen die Stelle, an der ein Teil im Block liegt)
# =============================================================================

def flat(ramp: st.Ramp, fn: Callable[[int, int], int | None]) -> Image.Image:
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            lv = fn(x, y)
            if lv is not None:
                img.putpixel((x, y), ramp[max(0, min(6, lv))])
    return img


def overlay(img: Image.Image, pixels: dict[tuple[int, int], tuple]) -> Image.Image:
    for (x, y), c in pixels.items():
        img.putpixel((x, y), c)
    return img


def gold_texture(gems: dict[tuple[int, int], st.Ramp] | None = None) -> Image.Image:
    """Poliertes Gold: senkrechte Glanzstreifen, dazu Steine an den angegebenen Stellen."""
    img = flat(GOLD, lambda x, y: (5, 4, 4, 3, 5, 6, 4, 3)[(x + y // 6) % 8] - (1 if y % 5 == 4 else 0))
    for (x, y), ramp in (gems or {}).items():
        img.putpixel((x, y), ramp[5])
        if x + 1 < 16:
            img.putpixel((x + 1, y), ramp[3])
    return img


def mosaic() -> Image.Image:
    """Ein Mosaik aus geschliffenen Steinen (rot, blau, grün, violett) – jede Stelle eines Modells zeigt einen anderen."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    ramps = (RUBY, SAPPHIRE, EMERALD, AMETHYST)
    for y in range(16):
        for x in range(16):
            ramp = ramps[((x // 2) + (y // 2) * 3) % 4]
            lv = 5 if (x % 2 == 0 and y % 2 == 0) else 3 if (x + y) % 2 == 0 else 4
            img.putpixel((x, y), ramp[lv])
    return img


def chest_side(front: bool, top: bool) -> Image.Image:
    """Dunkles Holz in Brettern, Eisenbänder an den Kanten und über der Fuge (vorn darauf die Schlossplatte)."""
    def fn(x: int, y: int) -> int:
        if top:
            board = (y - 1) // 4
            return 3 + (board % 2) - (1 if (y - 1) % 4 == 3 else 0) + (1 if (x + board * 3) % 7 == 0 else 0)
        board = (y - 2) // 3
        return 3 + (board % 2) - (1 if (y - 2) % 3 == 2 else 0) + (1 if (x * 3 + board) % 9 == 0 else 0)
    img = flat(DARK_WOOD, fn)
    band: dict[tuple[int, int], tuple] = {}
    if top:
        for y in range(16):
            for x in (1, 2, 13, 14):
                band[(x, y)] = IRON_DARK[4 if x in (1, 13) else 3]
        for x in range(16):
            band[(x, 1)] = IRON_DARK[3]
            band[(x, 14)] = IRON_DARK[2]
        for x, y in ((1, 4), (14, 4), (1, 11), (14, 11)):
            band[(x, y)] = IRON[6]
    else:
        for y in range(16):
            for x in (1, 14):
                band[(x, y)] = IRON_DARK[4 if x == 1 else 3]
        for x in range(1, 15):
            band[(x, 5)] = IRON_DARK[4]
            band[(x, 6)] = IRON_DARK[2]
            band[(x, 15)] = IRON_DARK[2]
        for x, y in ((1, 3), (14, 3), (1, 9), (14, 9), (1, 13), (14, 13)):
            band[(x, y)] = IRON[6]
        if front:
            for x in range(5, 11):
                for y in range(5, 12):
                    band[(x, y)] = IRON_DARK[3 if x < 8 else 2]
            for x, y in ((5, 5), (10, 5), (5, 11), (10, 11)):
                band[(x, y)] = IRON[6]
    return overlay(img, band)


def chest_lock() -> Image.Image:
    """Das Vorhängeschloss: ein goldener Körper mit einem dunklen Schlüsselloch, darüber der Bügel aus Eisen."""
    img = gold_texture()
    for x in range(16):
        for y in range(16):
            if y < 6:
                img.putpixel((x, y), IRON[5 if x < 8 else 3])
    for x, y in ((7, 7), (8, 7), (7, 8), (8, 8), (7, 9)):
        img.putpixel((x, y), (20, 16, 12, 255))
    return img


def casket_wood() -> Image.Image:
    """Die Seiten der Schatulle: dunkles Holz, goldene Eckbeschläge und vorn ein kleines Schloss."""
    img = flat(DARK_WOOD, lambda x, y: 4 if (y % 3 == 0) else 3 if x % 5 else 2)
    pixels: dict[tuple[int, int], tuple] = {}
    for y in range(8, 16):
        for x in (3, 4, 11, 12):
            pixels[(x, y)] = GOLD[5 if x in (3, 11) else 3]
    for x in range(3, 13):
        pixels[(x, 15)] = GOLD[3]
        pixels[(x, 11)] = GOLD[4]
    for x, y in ((7, 12), (8, 12), (7, 13), (8, 13)):
        pixels[(x, y)] = GOLD[5 if x == 7 else 4]
    pixels[(7, 13)] = (24, 16, 10, 255)
    return overlay(img, pixels)


def casket_top() -> Image.Image:
    img = flat(DARK_WOOD, lambda x, y: 4 if (x + y) % 5 else 3)
    pixels: dict[tuple[int, int], tuple] = {}
    for x in range(3, 13):
        for y in (4, 11):
            pixels[(x, y)] = GOLD[4]
    for y in range(4, 12):
        for x in (3, 12):
            pixels[(x, y)] = GOLD[5 if x == 3 else 3]
    for x, y in ((7, 7), (8, 7), (7, 8), (8, 8)):
        pixels[(x, y)] = RUBY[5 if (x + y) % 2 == 0 else 3]
    return overlay(img, pixels)


# =============================================================================
# Seit 3.2.7: die Beute der Dungeonarten
# =============================================================================

COFFIN = st.ramp("#3e2a2c", dark=0.1, light=0.6, cool=330, chroma_dark=1.1)
SOUL_STEEL = st.ramp("#9eb4c4", dark=0.26, light=0.98, cool=245, warm=200, chroma_light=0.5)
BLACK_IRON = st.ramp("#4a4650", dark=0.1, light=0.8, cool=275, chroma_dark=1.2)
EMBER = st.fixed("#3a0802", "#6e1404", "#b02a06", "#e8560c", "#ff8c1a", "#ffc24a", "#fff0b0")
HAFT = st.ramp("#5b3a24", dark=0.12, light=0.78, cool=15)
SEA_SILVER = acc.METAL["sea_silver"]
TEAL_WRAP = st.ramp("#2f6e72", dark=0.14, light=0.8, cool=230)
PEARL = acc.GEM["pearl"]
BLACK_PEARL = st.ramp("#30304e", dark=0.1, light=0.9, cool=280, warm=200, chroma_light=0.6)
RIME = st.ramp("#d8eefc", dark=0.5, light=1.0, cool=230, warm=200, chroma_light=0.3)
BOW_WOOD = st.ramp("#3a5a86", dark=0.14, light=0.84, cool=255)
DEEP_GLASS = st.ramp("#3a2a6a", dark=0.1, light=0.7, cool=275)


def raster(fn: Callable[[float, float], Px | None], n: int = 5, cover: float = 0.45) -> st.Spr:
    """Aus Formen gerastert (Pixelkoordinaten, y nach unten): {@code fn(x, y)} gibt (Slot, Stufe) oder None; jedes Pixel wird n × n mal
    abgetastet und bekommt den Slot, der es am meisten bedeckt (mit der mittleren Stufe dort) – wenn genug davon da ist."""
    s = st.Spr()
    for y in range(16):
        for x in range(16):
            got: dict[str, list[int]] = {}
            for j in range(n):
                for i in range(n):
                    px = fn(x + (i + 0.5) / n, y + (j + 0.5) / n)
                    if px is not None:
                        got.setdefault(px[0], []).append(px[1])
            total = sum(len(v) for v in got.values())
            if total >= cover * n * n:
                slot = max(sorted(got), key=lambda k: len(got[k]))
                s.set(x, y, (slot, round(sum(got[slot]) / len(got[slot]))))
    return s


def along(x: float, y: float) -> tuple[float, float]:
    """(s, off) wie bei {@code diagonal}: s von unten links längs der Diagonale, off quer dazu (positiv: oben links)."""
    p0 = (0.6, 15.4)
    ax, ay = 14.8 / LENGTH, -14.8 / LENGTH
    nx, ny = ay, -ax
    dx, dy = x - p0[0], y - p0[1]
    return dx * ax + dy * ay, dx * nx + dy * ny


def grave_sickle() -> Image.Image:
    """Grabsichel: unten ein Knauf aus Knochen, der Stiel aus dunklem Sargholz mit zwei Knochenringen, oben ein Kragen aus Seelenstahl;
    von dort schwingt die Klinge im weiten Bogen nach oben und über die Spitze zurück – außen der dunkle Rücken, innen die helle
    Schneide, nahe dem Stiel eine glimmende Seelenrune."""
    cx, cy, radius = 7.6, 4.95, 3.85
    start, end = math.radians(90.0), math.radians(-163.0)      # vom Stiel (unten) über rechts und oben nach links

    def fn(x: float, y: float) -> Px | None:
        s, off = along(x, y)
        a = abs(off)
        # die Klinge
        ang = math.atan2(y - cy, x - cx)
        # Winkel auf den Weg vom Stiel (start) rückwärts bis zur Spitze (end) abbilden: t 0 am Stiel, 1 an der Spitze
        rel = (start - ang) % (2 * math.pi)
        span = (start - end) % (2 * math.pi)
        if rel <= span:
            t = rel / span
            r = math.hypot(x - cx, y - cy)
            half = 1.3 * (1.0 - t) ** 0.7 + 0.3
            mid = radius + 0.2 * (1.0 - t)
            d = r - mid
            if abs(d) <= half:
                if 0.06 < t < 0.3 and abs(d) < 0.45:
                    return ("D", 5 if t < 0.18 else 4)         # die Seelenrune nahe dem Stiel
                if d < -half * 0.35:
                    return ("A", 6 if t < 0.85 else 5)         # die Schneide (innen)
                if d > half * 0.45:
                    return ("A", 2)                            # der Rücken (außen)
                return ("A", 4 if ang < -1.2 else 3)
        # der Kragen am Ansatz der Klinge
        if 8.6 < s < 9.9 and a < 1.05:
            return ("A", 5 if off > 0 else 3)
        # Stiel mit Knochenringen und Knauf
        if s < 1.9:
            return ("B", 5 if off > 0 else 3) if a < 1.15 else None
        if s < 8.6 and a < 0.62:
            if 3.6 < s < 4.4 or 6.4 < s < 7.2:
                return ("B", 4)
            return ("C", 4 if off > 0 else 2)
        return None
    return render(raster(fn), {"A": SOUL_STEEL, "B": BONE, "C": COFFIN, "D": SOUL}, prefer=("A", "B", "C", "D"))


def ember_hammer() -> Image.Image:
    """Glutkernhammer: ein Knauf und Bänder aus Schwarzeisen am dunklen Stiel, oben quer der schwere Kopf aus Schwarzeisen – die beiden
    Schlagflächen etwas breiter, in der Mitte der Kern aus Glut, der durch Risse leuchtet."""
    def fn(x: float, y: float) -> Px | None:
        s, off = along(x, y)
        a = abs(off)
        lit = off > 0
        # der Kopf: ein schwerer Block quer zum Stiel (lang quer, schmal längs), die Ecken gebrochen
        if 11.9 < s < 17.1 and a < 4.0:
            if (s < 12.5 or s > 16.5) and a > 3.4:
                return None
            if abs(s - 14.5) < 0.95 and a < 2.6:
                return ("E", 6 if a < 0.8 else 5 if a < 1.6 else 4)   # der Kern aus Glut: ein Band quer durch den Kopf
            if abs(s - 14.5) < 1.5 and a < 2.0:
                return ("E", 2)                                 # der dunkle Rand der Glut
            if a > 3.35:
                return ("A", 5 if lit else 2)                   # die Schlagflächen
            if s > 16.5:
                return ("A", 5 if lit else 4)                   # die Oberkante im Licht
            if s < 12.5:
                return ("A", 2)
            return ("A", 3 if lit else 2)
        # Stiel, Bänder, Knauf
        if s < 1.7:
            return ("A", 5 if lit else 3) if a < 1.2 else None
        if s < 12.0 and a < 0.62:
            if 3.9 < s < 4.8 or 8.4 < s < 9.3:
                return ("A", 5 if lit else 3)
            return ("C", 4 if lit else 2)
        return None
    return render(raster(fn), {"A": BLACK_IRON, "C": HAFT, "E": EMBER}, prefer=("E", "A", "C"))


def tide_dagger() -> Image.Image:
    """Gezeitendolch: unten der Knauf, eine Perle, der Griff mit blaugrüner Wicklung, die Parierstange eine Welle aus grüner Bronze, deren
    Enden sich einrollen, darüber die kurze Klinge aus Meersilber mit einer hellen Mittellinie."""
    def fn(x: float, y: float) -> Px | None:
        s, off = along(x, y)
        a = abs(off)
        lit = off > 0
        if math.hypot(s - 1.6, off) < 1.3:
            return ("P", 6 if off > 0.3 and s < 1.7 else 5 if off > -0.4 else 3)
        if s < 2.7:
            return None
        if s < 5.4:
            return ("C", 5 if int(s * 2.4) % 2 == 0 else 3) if a < 0.62 else None
        if s < 6.6 or (a > 2.0 and s < 7.6):
            # die Welle: quer, an den Enden zur Klinge hin eingerollt
            if a < 3.0 and (s < 6.6 or a > 2.1):
                curl = s > 6.6
                return ("B", 3 if curl else 5 if lit else 4)
            if s >= 6.6:
                pass
            else:
                return None
        w = 1.25 * (1.0 - (s - 6.6) / 8.2) ** 0.6 + 0.2
        if s > 14.8 or a > w:
            return None
        if a < 0.3 and s < 13.0:
            return ("A", 6)
        if a > w - 0.45:
            return ("S", 5 if lit else 3)                       # die Schneide schimmert grünblau
        return ("A", 5 if lit else 4)
    return render(raster(fn), {"A": SILVER, "S": SEA_SILVER, "B": VERDIGRIS, "C": TEAL_WRAP, "P": PEARL}, prefer=("P", "B", "A", "S", "C"))


def rime_bow_icon(pull: int) -> Image.Image:
    """Raureifbogen (gehalten wie der Bogen von Minecraft): die Arme aus blau lasiertem Holz, außen eine Kruste aus Raureif, die
    Spitzen mit Eiskristallen beschlagen, in der Mitte der Griff mit silberner Wicklung und einem Eiskristall. Die Sehne ist ein
    heller Faden; gespannt wandert ihre Mitte nach unten rechts, und der Pfeil mit der Eisspitze wandert mit ihr zurück."""
    import weaver_textures as wt
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for (x, y), (t, side) in wt._bow_limb().items():
        tip = t < 0.12 or t > 0.88
        grip = abs(t - 0.5) < 0.1
        if grip:
            col = SILVER[5] if side > 0.35 else SILVER[2] if side < -0.35 else SILVER[4]
            if abs(t - 0.5) < 0.035:
                col = ICE[6]
        elif tip:
            col = ICE[6] if side > -0.2 else ICE[4]
        else:
            col = RIME[5] if side > 0.45 else BOW_WOOD[2] if side < -0.4 else BOW_WOOD[4]
            if side > 0.45 and int(t * 37) % 5 == 2:
                col = RIME[6]
        img.putpixel((x, y), col)
    throw.outline(img, (14, 22, 40, 255))
    top, bottom = (13, 2), (2, 13)
    nock = {0: None, 1: (9, 9), 2: (10, 10), 3: (11, 11)}[pull]
    string = wt._line(*top, *bottom) if nock is None else wt._line(*top, *nock) + wt._line(*nock, *bottom)
    for i, (x, y) in enumerate(string):
        img.putpixel((x, y), WHITE[5] if i % 3 else WHITE[6])
    if nock is not None:
        nx, ny = nock
        for k in range(1, 9):
            x, y = nx - k, ny - k
            img.putpixel((x, y), FROST_SHAFT[4] if k % 2 else FROST_SHAFT[3])
        for (x, y) in ((nx - 2, ny - 1), (nx - 1, ny - 2)):
            img.putpixel((x, y), WHITE[6])
        hx, hy = nx - 9, ny - 9
        for (x, y, col) in ((hx, hy, ICE[6]), (hx + 1, hy, ICE[4]), (hx, hy + 1, ICE[4])):
            if 0 <= x < 16 and 0 <= y < 16:
                img.putpixel((x, y), col)
    return img


def depth_compass_frames() -> list[Image.Image]:
    """Kompass der Tiefe (32 Bilder wie der Kompass von Minecraft: _16 zeigt nach oben, _24 nach rechts, _00 nach unten): ein rundes
    Gehäuse aus Schwarzeisen mit Öse, ein Zifferblatt aus violettem Tiefenglas mit vier Seelenmarken, die Nadel mit leuchtender
    Seelenspitze und eisernem Ende."""
    cxc, cyc = 7.5, 8.5
    base = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = base.load()
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - cxc, y + 0.5 - cyc
            d = math.hypot(dx, dy)
            if d < 4.6:
                px[x, y] = DEEP_GLASS[3] if d < 2.0 else DEEP_GLASS[2] if d < 3.6 else DEEP_GLASS[1]
            elif d < 6.7:
                light = -(dx + dy) / max(0.01, d) * 0.7071
                inner = d < 5.4
                level = 3 + round((-light if inner else light) * 1.6)
                px[x, y] = BLACK_IRON[max(1, min(6, level))]
    throw.outline(base, (16, 12, 22, 255))
    px = base.load()
    for (x, y, c) in ((7, 0, BLACK_IRON[6]), (8, 0, BLACK_IRON[5]), (6, 1, BLACK_IRON[5]), (9, 1, BLACK_IRON[3])):
        px[x, y] = c
    for (x, y) in ((7, 5), (11, 8), (7, 12), (3, 8)):
        px[x, y] = SOUL[4]
    for (x, y) in ((5, 7), (10, 10)):
        px[x, y] = DEEP_GLASS[5]                               # zwei Funken im Glas
    frames = []
    for frame in range(32):
        img = base.copy()
        p = img.load()
        a = (frame - 16) / 32.0 * math.tau
        sx, sy = math.sin(a), -math.cos(a)
        tail: dict[tuple[int, int], tuple] = {}
        tip: dict[tuple[int, int], int] = {}
        for i in range(49):
            t = -2.6 + 6.2 * i / 48
            q = (math.floor(cxc + sx * t), math.floor(cyc + sy * t))
            if t < -0.4:
                tail[q] = IRON[3] if t > -1.6 else IRON[2]
            elif t > 0.4:
                k = 3 if t < 1.3 else 4 if t < 2.2 else 5 if t < 3.0 else 6
                tip[q] = max(tip.get(q, 0), k)
        for q, c in tail.items():
            if q not in tip:
                p[q] = c
        for q, k in tip.items():
            p[q] = SOUL[k]
        p[7, 8] = BLACK_IRON[5]
        frames.append(img)
    return frames


def deathwatch_ring() -> Image.Image:
    """Ring der Totenwache: ein Reif aus Knochen, darauf in spitzovaler Fassung ein Seelenstein."""
    return acc.ring(BONE, SOUL, "marquise")


def forge_heart() -> Image.Image:
    """Essenherz: an einer Kette aus Schwarzeisen ein Herz aus glühender Kohle in einem Käfig aus Schwarzeisen (Rahmen und zwei Stäbe)."""
    c = acc.Canvas()
    acc.chain(c, BLACK_IRON, bottom=6.6)
    stone = acc.heart(7.5, 11.0, 3.5)
    frame = acc.grow(stone, 1) - stone
    c.shade(frame, BLACK_IRON, "metal", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
    # die Kohle glüht von innen: hell in der Mitte, dunkelrot am Rand, zwei dunkle Risse
    glow = {}
    for (x, y) in stone:
        d = math.hypot(x + 0.5 - 7.2, y + 0.5 - 10.9)
        glow[(x, y)] = 6 if d < 1.1 else 5 if d < 2.0 else 4 if d < 2.8 else 3
    for (x, y) in ((5, 12), (6, 12), (10, 10), (9, 13)):
        if (x, y) in stone:
            glow[(x, y)] = 1
    c.paint(stone, EMBER, "gem", glow)
    for (x, y) in ((7, 6), (8, 6)):
        c.put(x, y, BLACK_IRON, "metal", 4)
    return c.image(prefer=("gem", "metal"))


def frost_heart() -> Image.Image:
    """Frostherz: an einer Silberkette ein Herz aus Gletschereis in silberner Fassung, ringsum vier kleine Eiszacken wie bei einem
    Schneestern."""
    c = acc.Canvas()
    acc.chain(c, SILVER, bottom=6.4)
    crystal = acc.star(7.5, 11.0, 4.6, 1.9, 6)
    acc.gem_shade(c, crystal, ICE)
    core = acc.ell(7.5, 11.0, 1.3, 1.3)
    for (x, y) in core:
        c.put(x, y, WHITE, "core", 6 if (x, y) == (7, 10) else 5)
    for (x, y) in ((7, 6), (8, 6)):
        c.put(x, y, SILVER, "metal", 5)
    return c.image(prefer=("core", "gem", "metal"))


def catmull(points: list[tuple[float, float]], steps: int = 40) -> list[tuple[float, float]]:
    """Eine glatte Linie durch die Punkte (Catmull-Rom), {@code steps} Stücke je Abschnitt."""
    pts = [points[0]] + list(points) + [points[-1]]
    out = []
    for i in range(1, len(pts) - 2):
        p0, p1, p2, p3 = pts[i - 1], pts[i], pts[i + 1], pts[i + 2]
        for k in range(steps):
            t = k / steps
            t2, t3 = t * t, t * t * t
            out.append(tuple(0.5 * (2 * p1[j] + (-p0[j] + p2[j]) * t + (2 * p0[j] - 5 * p1[j] + 4 * p2[j] - p3[j]) * t2
                                    + (-p0[j] + 3 * p1[j] - 3 * p2[j] + p3[j]) * t3) for j in (0, 1)))
    out.append(points[-1])
    return out


# seit 3.3.3: das Sandgrab
SUN_BRONZE = st.ramp("#a8702e", dark=0.16, light=0.94, cool=20, warm=70, chroma_dark=1.15)
LAPIS = st.ramp("#2a4fb0", dark=0.16, light=0.9, cool=255, warm=220)
EBONY = st.ramp("#3a2a24", dark=0.1, light=0.62, cool=15)
CARNELIAN = st.ramp("#d0502a", dark=0.24, light=0.97, cool=10, warm=40)


def khopesh() -> Image.Image:
    """Chepesch: unten ein Knauf aus Lapislazuli, der Griff aus Ebenholz mit einem Goldband, ein kleines Parierstück aus Gold, dann der
    gerade Hals aus Sonnenbronze; darüber steigt die Sichel auf und biegt sich wie ein Fragezeichen nach vorn und hinab – außen die blanke
    goldene Schneide, innen der dunkle Rücken, im Bauch der Klinge eine Einlage aus Lapislazuli."""
    neck_end = 8.4
    spine = catmull([(6.5, 9.5), (7.1, 7.3), (8.2, 5.0), (9.9, 3.2), (11.9, 2.3), (13.5, 2.7), (14.4, 4.1), (14.3, 5.9)])
    n = len(spine)
    tang = []
    for i in range(n):
        (ax_, ay_), (bx_, by_) = spine[max(0, i - 1)], spine[min(n - 1, i + 1)]
        ln = math.hypot(bx_ - ax_, by_ - ay_) or 1.0
        tang.append(((bx_ - ax_) / ln, (by_ - ay_) / ln))
    run = [0.0]
    for i in range(1, n):
        run.append(run[-1] + math.hypot(spine[i][0] - spine[i - 1][0], spine[i][1] - spine[i - 1][1]))

    def half(t: float) -> float:
        """Die halbe Breite der Klinge: schmal am Hals, breit im Bauch, spitz am Haken."""
        if t < 0.45:
            return 0.6 + 1.2 * math.sin(t / 0.45 * math.pi / 2)
        return 0.22 + 1.58 * (1.0 - (t - 0.45) / 0.55) ** 0.85

    def fn(x: float, y: float) -> Px | None:
        s, off = along(x, y)
        a = abs(off)
        lit = off > 0
        # die Sichel: der nächste Punkt der Leitlinie, wie weit, auf welcher Seite
        k = min(range(n), key=lambda i: (x - spine[i][0]) ** 2 + (y - spine[i][1]) ** 2)
        dist = math.hypot(x - spine[k][0], y - spine[k][1])
        t = run[k] / run[-1]
        tx, ty = tang[k]
        outer = tx * (y - spine[k][1]) - ty * (x - spine[k][0]) < 0    # links der Laufrichtung: die gewölbte Seite
        w = half(t)
        inside = dist <= w and (k < n - 1 or dist < w) and (k > 0 or (x - spine[0][0]) * tx + (y - spine[0][1]) * ty > -0.2)
        if inside and s > neck_end - 0.4:
            if outer and dist > w - 0.55:
                return ("E", 6 if t < 0.7 else 5)                      # die Schneide außen
            if not outer and dist > w - 0.5:
                return ("A", 2)                                        # der Rücken innen
            if 0.14 < t < 0.62 and dist < 0.42 and w > 1.0:
                return ("L", 5 if t < 0.4 else 4)                      # die Einlage aus Lapislazuli
            return ("A", 5 if outer else 4) if t < 0.85 else ("A", 4)
        if 6.2 < s <= neck_end and a < 0.6:
            return ("A", 4 if lit else 3)                              # der Hals
        if 5.4 < s <= 6.2 and a < 1.25:
            return ("G", 5 if lit else 3)                              # das Parierstück
        if 1.9 < s <= 5.4 and a < 0.66:
            if 3.5 < s < 4.0:
                return ("G", 5 if lit else 4)                          # das Goldband
            return ("W", 4 if lit else 2)                              # der Griff aus Ebenholz
        if math.hypot(s - 1.3, off) < 1.05:
            return ("L", 5 if off > 0 else 3)                          # der Knauf
        return None
    return render(raster(fn), {"A": SUN_BRONZE, "E": GOLD, "G": GOLD, "W": EBONY, "L": LAPIS}, prefer=("E", "L", "A", "G", "W"))


def scarab_amulet() -> Image.Image:
    """Skarabäus-Amulett: an einer Goldkette ein geflügelter Skarabäus – Kopf und Flügeldecken aus Lapislazuli mit goldener Naht und
    goldenem Halsschild, seitlich die ausgebreiteten Flügel und Beine aus Gold, über dem Kopf die rote Sonnenscheibe aus Karneol, die er
    jeden Morgen heraufrollt."""
    c = acc.Canvas()
    acc.chain(c, GOLD, bottom=5.6)
    sun = acc.ell(7.5, 6.4, 1.3, 1.3)
    c.shade(sun, CARNELIAN, "sun", cuts=(-0.2, 0.3, 0.7, 0.9), low=2)
    head = acc.ell(7.5, 8.4, 1.4, 0.9)
    c.shade(head, LAPIS, "head", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
    body = acc.ell(7.5, 11.6, 3.0, 3.1)
    c.shade(body, LAPIS, "gem", cuts=(-0.1, 0.35, 0.7, 0.9), low=1)
    for y in range(10, 15):
        c.put(7, y, GOLD, "metal", 3)                                  # die Naht der Flügeldecken
    for x in range(6, 10):
        c.put(x, 9, GOLD, "metal", 4 if x < 8 else 3)                  # der Halsschild
    for (x, y, level) in ((3, 10, 5), (2, 10, 4), (1, 11, 3), (3, 11, 4), (12, 10, 4), (13, 10, 3), (14, 11, 2), (12, 11, 3)):
        c.put(x, y, GOLD, "wing", level)                               # die Flügel
    for (x, y) in ((4, 10), (11, 10), (4, 13), (11, 13)):
        c.put(x, y, GOLD, "metal", 3)                                  # die Beine
    return c.image(prefer=("sun", "gem", "head", "metal", "wing", "chain"))


def abyss_pearl() -> Image.Image:
    """Tiefenperle: an einer Kette aus Meersilber eine schwarze Perle mit grünblauem Schimmer, gefasst in eine kleine Muschel aus
    grüner Bronze."""
    c = acc.Canvas()
    acc.chain(c, SEA_SILVER, bottom=6.4)
    shell = st.polygon([(7.5, 15.4), (3.0, 10.6), (3.6, 9.2), (7.5, 11.0), (11.4, 9.2), (12.0, 10.6)])
    c.shade(shell, VERDIGRIS, "shell", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
    for (x, y) in shell:
        if (x + y) % 3 == 0 and y > 11:
            c.put(x, y, VERDIGRIS, "shell", 2)                 # die Rippen der Muschel
    pearl = acc.ell(7.5, 9.6, 2.9, 2.9)
    c.shade(pearl, BLACK_PEARL, "gem", cuts=(-0.3, 0.2, 0.6, 0.88), low=1)
    c.put(6, 8, BLACK_PEARL, "gem", 6)
    c.put(7, 8, BLACK_PEARL, "gem", 5)
    c.put(9, 11, SOUL, "sheen", 3)
    c.put(8, 11, SOUL, "sheen", 2)
    for (x, y) in ((7, 6), (8, 6)):
        c.put(x, y, SEA_SILVER, "metal", 4)
    return c.image(prefer=("gem", "sheen", "shell", "metal"))


# =============================================================================
# seit 3.3.4: die Beute des Spinnennests
# =============================================================================

CHITIN = st.ramp("#2a2236", dark=0.08, light=0.72, cool=280)
CHITIN_SHINE = st.ramp("#2c2238", dark=0.07, light=0.52, cool=285)
FANG = st.ramp("#4a3c64", dark=0.12, light=0.9, cool=280)
WEAVER_GEM = st.ramp("#3a2a56", dark=0.1, light=0.82, cool=285)
VENOM = st.ramp("#6ad03a", dark=0.3, light=0.98, cool=120, warm=90)
SILK = st.ramp("#e8e6de", dark=0.45, light=1.0, cool=60)
BLOOD_RED = st.ramp("#c8202a", dark=0.2, light=0.95, cool=350, warm=15)


def venom_fang() -> Image.Image:
    """Giftzahn: unten ein Knauf wie ein bernsteinfarbenes Spinnenauge, der Griff mit Seide umwickelt, die Parierstange zwei kurze Klauen
    aus Chitin, darüber die Klinge – ein schwarzer Fangzahn mit violettem Schimmer, leicht gebogen; in seiner Rinne glänzt grünes Gift,
    und an der Spitze hängt ein Tropfen."""
    def fn(x: float, y: float) -> Px | None:
        s, off = along(x, y)
        lit = off > 0
        r = math.hypot(s - 1.7, off)
        if r < 1.45:
            if r < 0.55:
                return ("P", 1)                                        # die Pupille
            return ("P", 6 if off > 0.25 and s < 1.9 else 5 if off > -0.5 else 3)
        if s < 2.9:
            return None
        if s < 5.5:
            # der Griff, mit Seide umwickelt: helle und dunkle Wicklungen im Wechsel
            if abs(off) < 0.95:
                band = int((s - 2.9) * 2.3) % 2 == 0
                return ("C", (6 if lit else 4) if band else (4 if lit else 2))
            return None
        if s < 6.6:
            # die Parierstange aus Chitin; ihre Enden sind zwei bleiche Klauen
            a = abs(off)
            if a < 1.9:
                return ("B", 5 if lit else 3)
            if a < 2.9:
                return ("E", 6 if lit else 4)
            return None
        if s < 7.5 and 1.7 < abs(off) < 2.7:
            return ("E", 5 if lit else 3)                              # die Klauen krümmen sich zur Klinge
        # die Klinge: ein gebogener Zahn (die Mitte weicht zur Schattenseite aus), breit am Ansatz, spitz am Ende
        u = (s - 6.6) / 8.4
        if u < 0.0 or u > 1.0:
            return None
        center = -0.85 * u * u
        w = 1.4 * (1.0 - u) ** 0.75 + 0.2
        d = off - center
        a = abs(d)
        if a > w:
            return None
        if u > 0.8:
            return ("V", 6 if d > 0 else 5)                            # die Spitze trieft vor Gift
        if a < 0.36 and 0.1 < u < 0.74:
            return ("V", 5 if u < 0.45 else 4)                         # die Giftrinne
        if d > w - 0.5:
            return ("A", 6)                                            # die Schneide glänzt
        return ("A", 4 if d > 0 else 3)
    return render(raster(fn), {"A": FANG, "B": CHITIN, "C": SILK, "E": BONE, "P": AMBER, "V": VENOM},
                  prefer=("V", "P", "E", "A", "B", "C"))


def weaver_ring() -> Image.Image:
    """Ring der Weberin: ein Reif aus Mondsilber, dessen Fassung eine Spinne ist – ihr Hinterleib ein schwarzvioletter Stein mit roter
    Sanduhr, ihre acht Beine die silbernen Krallen, die ihn halten."""
    c = acc.Canvas()
    silver = acc.METAL["moonsilver"]
    acc.ring_band(c, silver)
    for (x, y, level) in ((4, 2, 5), (3, 1, 6), (4, 3, 5), (3, 3, 5), (2, 2, 6), (4, 5, 4), (3, 5, 4), (2, 6, 5), (4, 6, 4), (3, 7, 4)):
        c.put(x, y, silver, "leg", level)                              # die Beine links
        c.put(15 - x, y, silver, "leg", max(2, level - 2))             # und rechts im Schatten
    body = acc.ell(7.5, 4.7, 2.5, 2.3)
    acc.gem_shade(c, body, WEAVER_GEM)
    head = {(7, 1), (8, 1)}
    c.shade(head, WEAVER_GEM, "head", cuts=(0.0, 0.4, 0.75, 0.93), low=2)
    c.put(7, 4, BLOOD_RED, "mark", 5)                                  # die Sanduhr
    c.put(8, 4, BLOOD_RED, "mark", 4)
    c.put(7, 5, BLOOD_RED, "mark", 3)
    c.put(8, 5, BLOOD_RED, "mark", 3)
    return c.image(prefer=("mark", "gem", "head", "leg", "metal"))


def spider_queen_trophy() -> Image.Image:
    """Die Spinnenkönigin (3.3.4): ihr schwarzer Kopf mit der Krone aus bleichen Dornen, die Spitzen aus Gold, acht bernsteinfarbene
    Augen und die Kieferklauen mit grünem Gift."""
    s = st.Spr()
    head = {(x, y) for x in range(4, 12) for y in range(5, 10)} - {(4, 9), (11, 9)}
    shade_mask(s, head, "A")
    for x, top in ((4, 2), (6, 1), (9, 1), (11, 2)):
        for y in range(top + 1, 5):
            s.set(x, y, ("C", 5 if x < 8 else 3))
        s.set(x, top, ("B", 6))                                        # die goldenen Spitzen
    for x in range(4, 12):
        s.set(x, 4, ("C", 5 if x < 8 else 3))                          # der Reif der Krone
    s.set(7, 3, ("B", 5))
    s.set(8, 3, ("B", 4))
    # acht Augen: zwei große vorn, daneben und darüber die kleinen
    for (x, y, level) in ((5, 6, 6), (6, 6, 5), (5, 7, 4), (6, 7, 4), (9, 6, 6), (10, 6, 5), (9, 7, 4), (10, 7, 4),
                          (7, 5, 3), (8, 5, 3), (4, 6, 3), (11, 6, 3)):
        s.set(x, y, ("D", level))
    # die Kieferklauen: zwei Wülste, darunter die nach innen gekrümmten Giftzähne
    for x in (5, 6, 9, 10):
        s.set(x, 10, ("A", 3 if x < 8 else 2))
    for (x, y) in ((5, 11), (10, 11)):
        s.set(x, y, ("A", 2))
    for (x, y) in ((6, 11), (9, 11)):
        s.set(x, y, ("G", 5))
    pedestal(s)
    return render(s, {"A": CHITIN_SHINE, "B": GOLD, "C": BONE, "D": AMBER, "F": STONE, "G": VENOM},
                  prefer=("D", "G", "B", "C", "A", "F"))


# =============================================================================
# seit 3.3.5: die Beute der Pilzhöhle
# =============================================================================

SHROOM_CAP = st.ramp("#b82a26", dark=0.16, light=0.82, cool=355, warm=15)
SHROOM_STEM = st.ramp("#e8dec6", dark=0.42, light=1.0, cool=40)
MYCEL_WHITE = st.ramp("#ece6f0", dark=0.45, light=1.0, cool=280)
GLOWCAP_TEAL = st.ramp("#36d6be", dark=0.3, light=1.0, cool=190, warm=165, chroma_light=0.4)
ROOT_WOOD = st.ramp("#5e4028", dark=0.12, light=0.78, cool=20)
MOSS_GREEN = st.ramp("#5a8a2e", dark=0.16, light=0.86, cool=110, warm=80)
HOOD_SHADOW = st.ramp("#2a2236", dark=0.06, light=0.4, cool=280)


def spore_club() -> Image.Image:
    """Sporenkeule: ein Griff aus Wurzelholz, mit weißen Myzelfäden umwickelt, unten ein knotiger Wurzelknauf; daraus wächst ein Stiel,
    der sich zur Knolle weitet, und oben ein gewölbter, roter Pilzhut mit weißen Tupfen, an dessen Rand türkise Lamellen leuchten."""
    spots = ((14.3, 2.0, 0.85), (16.3, -1.0, 0.75), (13.2, -2.4, 0.7), (17.4, 1.3, 0.6), (15.2, 0.4, 0.5))

    def fn(x: float, y: float) -> Px | None:
        s, off = along(x, y)
        lit = off > 0
        r = math.hypot(s - 1.7, off)
        if r < 1.45:
            return ("R", 5 if off > 0.35 else 3 if off > -0.45 else 2)          # der knotige Wurzelknauf
        if s < 2.9:
            return None
        if s < 8.6:
            if abs(off) < 0.9:
                band = int((s - 2.9) * 1.7) % 3 == 0
                return ("M", 5 if lit else 3) if band else ("R", 4 if lit else 2)
            return None
        if s < 11.2:
            w = 0.95 + (s - 8.6) * 0.5
            if abs(off) < w:
                return ("S", 5 if off > 0.25 else 4 if off > -0.45 else 2)       # der Stiel weitet sich zur Knolle
            return None
        # der Hut: eine Kuppel vom Rand (s = 11.2) bis zum Scheitel (s = 18.6)
        u = (s - 11.2) / 7.4
        if u > 1.0:
            return None
        half = 4.4 * math.sqrt(max(0.0, 1.0 - u * u))
        if abs(off) > half:
            return None
        if u < 0.12:
            return ("G", 6 if int((off + 6) * 1.3) % 2 == 0 else 4)               # die leuchtenden Lamellen am Rand
        for (ss, so, rr) in spots:
            if math.hypot(s - ss, off - so) < rr:
                return ("W", 6 if off > so else 5)                              # weiße Tupfen
        if math.hypot(s - 15.6, off - 2.2) < 0.9:
            return ("C", 5)                                                     # der Glanz
        return ("C", 4 if off > 0.8 else 3 if off > -1.4 else 2 if off > -3.0 else 1)
    return render(raster(fn), {"C": SHROOM_CAP, "G": GLOWCAP_TEAL, "M": MYCEL_WHITE, "R": ROOT_WOOD, "S": SHROOM_STEM, "W": SHROOM_STEM},
                  prefer=("G", "W", "C", "S", "M", "R"))


def mycel_amulet() -> Image.Image:
    """Myzelamulett: an einer Schnur aus geflochtenem Myzel hängt ein Glimmhütchen – ein gewölbter, türkis leuchtender Hut mit hellen
    Tupfen auf einem weißen Stiel, der aus einem Moospolster wächst."""
    c = acc.Canvas()
    acc.chain(c, MYCEL_WHITE, bottom=5.4)
    moss = acc.ell(7.5, 13.9, 3.4, 1.3)
    c.shade(moss, MOSS_GREEN, "moss", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
    for y in range(10, 13):
        c.put(7, y, SHROOM_STEM, "stem", 5)                                    # der Stiel
        c.put(8, y, SHROOM_STEM, "stem", 3)
    cap = {(x, y) for (x, y) in acc.ell(7.5, 10.2, 4.6, 4.0) if y <= 10}       # der gewölbte Hut (die obere Hälfte)
    acc.gem_shade(c, cap, GLOWCAP_TEAL)
    for x in range(4, 12):
        c.put(x, 10, GLOWCAP_TEAL, "rim", 3 if x < 8 else 2)                   # der Rand, darunter die Lamellen
    for (x, y, level) in ((6, 7, 6), (9, 8, 5), (5, 9, 5), (8, 6, 6)):
        c.put(x, y, SHROOM_STEM, "spot", level)                                # helle Tupfen
    return c.image(prefer=("spot", "gem", "rim", "stem", "moss", "chain"))


def mycelium_mother_trophy() -> Image.Image:
    """Die Myzelmutter (3.3.5): ihre Kapuze aus weißen Fäden, darin das Gesicht im Schatten mit zwei schmalen, türkis leuchtenden
    Augen, auf der Kapuze die Krone aus Glimmhütchen."""
    s = st.Spr()
    hood = {(x, y) for y in range(4, 12) for x in range(4, 12) if y >= 6 or (y == 5 and 5 <= x <= 10) or (y == 4 and 6 <= x <= 9)}
    shade_mask(s, hood, "C")
    face = {(x, y) for x in range(6, 10) for y in range(6, 11)}
    for (x, y) in face:
        s.set(x, y, ("A", 1 if y < 8 else 2))
    for x in (6, 9):
        s.set(x, 8, ("D", 6))                                                  # die Augen
    s.set(7, 8, ("D", 4))
    s.set(8, 8, ("D", 4))
    # die Krone: drei Glimmhütchen auf der Kapuze
    for (x, y, level) in ((6, 1, 5), (7, 1, 6), (8, 1, 6), (9, 1, 4), (4, 3, 5), (5, 3, 4), (10, 3, 5), (11, 3, 3)):
        s.set(x, y, ("D", level))
    for (x, y) in ((7, 2), (8, 2), (7, 3), (8, 3), (5, 4), (10, 4)):
        s.set(x, y, ("E", 5 if x < 8 else 3))                                  # die Stiele
    pedestal(s)
    return render(s, {"A": HOOD_SHADOW, "B": GOLD, "C": MYCEL_WHITE, "D": GLOWCAP_TEAL, "E": SHROOM_STEM, "F": STONE},
                  prefer=("D", "E", "B", "C", "A", "F"))


# =============================================================================
# seit 3.3.6: die Beute des Uhrwerks
# =============================================================================

BRASS = st.ramp("#d4a23a", dark=0.2, light=0.97, cool=25, warm=90, hue_dark=24)
CLOCK_BRONZE = st.ramp("#9a6428", dark=0.14, light=0.86, cool=20, warm=70)
ENAMEL = st.ramp("#efe6d0", dark=0.46, light=1.0, cool=60, warm=80)
BLUED = st.ramp("#2a3c8a", dark=0.12, light=0.8, cool=260, warm=230)
TOP_HAT = st.ramp("#2a2632", dark=0.06, light=0.5, cool=275)
OLD_SKIN = st.ramp("#e2b496", dark=0.36, light=0.98, cool=20, warm=40)
LOUPE_GOLD = st.ramp("#ffd24a", dark=0.42, light=1.0, cool=40, warm=90, chroma_light=0.4)


def wind_key() -> Image.Image:
    """Aufziehschlüssel: unten links der Bart aus Messing – zwei runde Flügel mit Löchern wie ein Schmetterling –, ein Kragen aus Bronze,
    der lange vierkantige Schaft, oben rechts ein Zahnrad aus Uhrbronze mit einer Messingnabe."""
    gear_s, gear_r = 17.2, 2.7

    def fn(x: float, y: float) -> Px | None:
        s, off = along(x, y)
        lit = off > 0
        # die Flügel des Barts: zwei Ringe zu beiden Seiten
        for so in (2.0, -2.0):
            d = math.hypot(s - 3.6, off - so)
            if d < 1.65:
                if d < 0.7:
                    return None                                                 # das Loch im Flügel
                return ("B", 6 if so > 0 and off > so else 5 if so > 0 else 3)
        if 2.2 < s < 5.2 and abs(off) < 0.8:
            return ("B", 5 if lit else 3)
        if 5.2 <= s < 6.4 and abs(off) < 1.3:
            return ("Z", 5 if lit else 2)                                       # der Kragen
        if 6.4 <= s < gear_s - gear_r + 0.6 and abs(off) < 0.72:
            return ("B", 6 if off > 0.3 else 4 if off > -0.3 else 2)            # der Schaft (eine helle und eine dunkle Fläche)
        # das Zahnrad am Ende: Messing, die Zähne und der Kranz aus Bronze, in der Mitte ein Loch
        r = math.hypot(s - gear_s, off)
        if r > gear_r + 0.8:
            return None
        a = math.atan2(off, s - gear_s)
        if r > gear_r:
            k = (a / (2 * math.pi) * 6.0) % 1.0
            if abs(k - 0.5) > 0.22:
                return None
            return ("Z", 5 if lit else 3)
        if r < 0.7:
            return None                                                         # das Vierkantloch
        if r > gear_r - 0.7:
            return ("Z", 5 if off > 0.5 else 3 if off > -0.8 else 2)
        return ("B", 6 if off > 0.6 else 5 if off > -0.6 else 3)
    return render(raster(fn), {"B": BRASS, "Z": CLOCK_BRONZE}, prefer=("B", "Z"))


def pocket_watch() -> Image.Image:
    """Taschenuhr: ein Gehäuse aus Messing mit geriffeltem Rand, oben die Krone mit dem Bügel und ein Stück Kette; das Zifferblatt aus
    hellem Email, Stundenstriche, zwei gebläute Zeiger."""
    c = acc.Canvas()
    case = acc.ell(7.5, 9.0, 5.6, 5.6)
    c.shade(case, BRASS, "case", cuts=(0.0, 0.35, 0.7, 0.92), low=2)
    face = acc.ell(7.5, 9.0, 4.1, 4.1)
    c.shade(face, ENAMEL, "face", cuts=(-0.3, 0.2, 0.6, 0.9), low=3)
    for (x, y) in ((7, 5), (8, 5), (11, 8), (11, 9), (7, 12), (8, 12), (4, 8), (4, 9)):
        c.put(x, y, CLOCK_BRONZE, "mark", 2)                                    # die Hauptstunden
    for (x, y) in ((7, 9), (7, 8), (7, 7), (7, 6), (8, 9), (9, 10), (10, 10)):
        c.put(x, y, BLUED, "hand", 4 if y < 9 else 3)                           # die Zeiger (kurz nach Mitternacht)
    c.put(8, 8, BRASS, "hub", 6)
    for (x, y, level) in ((7, 2, 5), (8, 2, 4), (7, 3, 4), (8, 3, 3)):
        c.put(x, y, BRASS, "crown", level)                                      # die Krone
    for (x, y, level) in ((6, 1, 4), (7, 0, 5), (8, 0, 4), (9, 1, 3)):
        c.put(x, y, BRASS, "bow", level)                                        # der Bügel
    for (x, y, level) in ((10, 1, 4), (11, 2, 3), (12, 2, 4), (13, 3, 3), (14, 4, 4)):
        c.put(x, y, BRASS, "chain", level)                                      # ein Stück Kette
    return c.image(prefer=("hand", "hub", "mark", "face", "crown", "bow", "chain", "case"))


def clockmaker_trophy() -> Image.Image:
    """Der Uhrmacher (3.3.6): sein schmales Gesicht unter dem hohen Zylinder mit Messingband, die weißen Brauen und der Spitzbart, vor dem
    rechten Auge die golden glühende Lupe."""
    s = st.Spr()
    hat = {(x, y) for x in range(5, 11) for y in range(0, 5)}
    shade_mask(s, hat, "A")
    for x in range(5, 11):
        s.set(x, 4, ("B", 5 if x < 8 else 4))                                  # das Messingband
    for x in range(3, 13):
        s.set(x, 5, ("A", 2 if x < 8 else 1))                                  # die Krempe
    face = {(x, y) for x in range(5, 11) for y in range(6, 11)}
    shade_mask(s, face, "C")
    for x in (5, 6, 9, 10):
        s.set(x, 6, ("E", 6))                                                  # die weißen Brauen
    s.set(9, 7, ("A", 0))                                                      # das linke Auge
    for (x, y, level) in ((5, 7, 6), (6, 7, 5), (5, 8, 4), (6, 8, 3)):
        s.set(x, y, ("D", level))                                              # die glühende Lupe
    s.set(4, 7, ("B", 4))
    s.set(4, 8, ("B", 3))
    s.set(7, 8, ("C", 3))                                                      # die Nase
    for (x, y, level) in ((6, 9, 6), (7, 9, 5), (8, 9, 5), (9, 9, 6), (7, 10, 5), (8, 10, 4), (7, 11, 4), (8, 11, 3)):
        s.set(x, y, ("E", level))                                              # Schnauzer und Spitzbart
    pedestal(s)
    return render(s, {"A": TOP_HAT, "B": BRASS, "C": OLD_SKIN, "D": LOUPE_GOLD, "E": WHITE, "F": STONE},
                  prefer=("D", "E", "B", "C", "A", "F"))


# =============================================================================
# Ausgabe
# =============================================================================

def build(put: Callable[[str, Image.Image], None]) -> None:
    put("item/crypt_blade", crypt_blade())
    put("item/frost_spear", frost_spear())
    put("item/frost_spear_in_hand", frost_spear_in_hand())
    put("item/tide_anchor", tide_anchor())
    put("item/return_scroll", return_scroll())
    put("item/vault_key", vault_key())
    put("item/soul_chime", soul_chime())
    put("item/trap_finder_amulet", trap_finder_amulet())
    put("item/mirror_ring", mirror_ring())
    put("item/truth_talisman", truth_talisman())
    warden_icons(put)
    design = warden_design()
    outer, inner = armor_art.adult(design)
    put("entity/equipment/humanoid/dungeon_warden", outer)
    put("entity/equipment/humanoid_leggings/dungeon_warden", inner)
    put("entity/equipment/humanoid_baby/dungeon_warden", armor_art.baby(design))
    put("item/crypt_king_trophy", crypt_king_trophy())
    put("item/rune_warden_trophy", rune_warden_trophy())
    put("item/troll_father_trophy", troll_father_trophy())
    put("item/ghost_captain_trophy", ghost_captain_trophy())
    put("item/sand_pharaoh_trophy", sand_pharaoh_trophy())
    put("item/golden_chalice", golden_chalice_icon())
    put("item/jeweled_crown", jeweled_crown_icon())
    put("item/gem_casket", gem_casket_icon())
    put("block/golden_chalice", gold_texture({(6, 7): RUBY, (9, 8): RUBY, (12, 7): RUBY, (3, 8): RUBY}))
    put("block/golden_chalice_wine", flat(WINE, lambda x, y: 3 if (x + y) % 4 else 4))
    put("block/jeweled_crown", gold_texture({(4, 13): RUBY, (7, 13): SAPPHIRE, (10, 13): EMERALD, (13, 13): RUBY}))
    put("block/jeweled_crown_gem", mosaic())
    put("block/jeweled_crown_velvet", flat(VELVET, lambda x, y: 4 if (x * 3 + y) % 5 else 3))
    put("block/gem_casket", casket_wood())
    put("block/gem_casket_top", casket_top())
    put("block/gem_casket_gems", mosaic())
    put("block/dungeon_locked_chest_side", chest_side(False, False))
    put("block/dungeon_locked_chest_front", chest_side(True, False))
    put("block/dungeon_locked_chest_top", chest_side(False, True))
    put("block/dungeon_locked_chest_lock", chest_lock())
    # seit 3.2.7: die Beute der Dungeonarten und der Kompass der Tiefe
    put("item/grave_sickle", grave_sickle())
    put("item/ember_hammer", ember_hammer())
    put("item/tide_dagger", tide_dagger())
    put("item/rime_bow", rime_bow_icon(0))
    for pull in (1, 2, 3):
        put(f"item/rime_bow_pulling_{pull - 1}", rime_bow_icon(pull))
    for index, frame in enumerate(depth_compass_frames()):
        put(f"item/depth_compass_{index:02d}", frame)
    put("item/deathwatch_ring", deathwatch_ring())
    put("item/forge_heart", forge_heart())
    put("item/frost_heart", frost_heart())
    put("item/abyss_pearl", abyss_pearl())
    # seit 3.3.3: die Beute des Sandgrabs
    put("item/khopesh", khopesh())
    put("item/scarab_amulet", scarab_amulet())
    # seit 3.3.4: die Beute des Spinnennests
    put("item/venom_fang", venom_fang())
    put("item/weaver_ring", weaver_ring())
    put("item/spider_queen_trophy", spider_queen_trophy())
    # seit 3.3.5: die Beute der Pilzhöhle
    put("item/spore_club", spore_club())
    put("item/mycel_amulet", mycel_amulet())
    put("item/mycelium_mother_trophy", mycelium_mother_trophy())
    # seit 3.3.6: die Beute des Uhrwerks
    put("item/wind_key", wind_key())
    put("item/pocket_watch", pocket_watch())
    put("item/clockmaker_trophy", clockmaker_trophy())


if __name__ == "__main__":
    sheet: dict[str, Image.Image] = {}
    build(lambda key, img: sheet.__setitem__(key.split("/")[-1] + ("" if key.startswith("item/") else "@" + key.split("/")[0]), img))
    small = {k: (v if v.size == (16, 16) else v.resize((16, 16), Image.NEAREST)) for k, v in sheet.items() if v.size in ((16, 16), (32, 32))}
    st.preview(small, sys.argv[sys.argv.index("--preview") + 1] if "--preview" in sys.argv else "dungeon_spoils.png", zoom=8, cols=8)

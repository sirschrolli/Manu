#!/usr/bin/env python3
"""
Die Bilder des neuen Zubehörs (1.0 Beta 11): sechzig Ringe, Amulette, Armreife und Gürtel aus allen Welten, Meteorring und
Meteoramulett, die Meteorarmbrust (ruhend, drei Stufen gespannt, mit Bolzen und mit Rakete geladen) und die Rezeptkarte der Küche.

Dieselbe Machart wie tools/accessory_textures.py (Licht von oben links, Umriss in der dunkelsten Stufe des Materials) – die Formen
von dort, dazu neue Fassungen (Meteorbrocken, Siegelplatte, Oval), neue Anhänger (gekreuzte Klingen, Wappenschild, Kristalldruse,
Auge, Medaillon, Mottenflügel, Blatt, Stern, Stundenglas, Muschel, Schuppe), Armreife mit Stein, Raute, drei Steinen, Einlage,
Nieten, Stacheln, Flügeln, Sternen, Fehlern oder Perlen, und Gürtel mit neuen Zeichen auf der Schnalle.

Aufruf:  python3 tools/write_textures.py jewelry_textures
         python3 tools/jewelry_textures.py --preview DATEI   (alle Bilder auf einem Bogen, vergrößert)
"""
from __future__ import annotations

import math
import sys
from pathlib import Path
from typing import Callable

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parent))

import accessory_textures as at  # noqa: E402
import item_style as st  # noqa: E402
from accessory_textures import Canvas, N, border, ell, gem_shade, grow, star  # noqa: E402

Mask = set[tuple[int, int]]

# ------------------------------------------------------------------------------------------------ Materialien

METAL = dict(at.METAL)
METAL.update({
    "steel": st.ramp("#9aa4b0", dark=0.24, light=0.96, cool=250),
    "meteoric": st.ramp("#5c565a", dark=0.14, light=0.82, cool=280, warm=30),
    "silver": st.ramp("#c9cfd8", dark=0.28, light=0.99, cool=250),
    "abyssite": st.ramp("#5b4a86", dark=0.14, light=0.84, cool=275),
    "nether_brick": st.ramp("#6a2e32", dark=0.12, light=0.72, cool=350, warm=20),
    "bronze": st.ramp("#b07a3a", dark=0.22, light=0.92, cool=30, warm=70),
})

GEM = dict(at.GEM)
GEM.update({
    "redstone": st.ramp("#d8261c", dark=0.20, light=0.92, cool=355, warm=30, chroma_dark=1.1),
    "flint": st.ramp("#5e5d62", dark=0.16, light=0.82, cool=260),
    "rabbit": st.ramp("#c79a6a", dark=0.30, light=0.96, cool=30, warm=60),
    "ruby": st.ramp("#c4223c", dark=0.20, light=0.94, cool=345, warm=15, chroma_dark=1.1),
    "jade": st.ramp("#3aa868", dark=0.22, light=0.95, cool=170, warm=120),
    "amber": st.ramp("#e8941e", dark=0.30, light=0.98, cool=30, warm=80),
    "ghast": st.ramp("#dfe8ec", dark=0.45, light=1.0, cool=220, warm=200),
    "magma": st.ramp("#e0561a", dark=0.22, light=0.96, cool=15, warm=60),
    "warped": st.ramp("#169c8f", dark=0.20, light=0.92, cool=200, warm=160),
    "quartz": st.ramp("#ece4d8", dark=0.45, light=1.0, cool=40, warm=60),
    "shulker": st.ramp("#9b6d9e", dark=0.22, light=0.94, cool=285, warm=320),
    "ender_eye": st.ramp("#3e9e76", dark=0.18, light=0.92, cool=200, warm=150),
    "chorus_pop": st.ramp("#c9a4d6", dark=0.30, light=0.99, cool=290, warm=330),
    "star": st.ramp("#ffe39a", dark=0.40, light=1.0, cool=50, warm=90),
    "fae_dust": st.ramp("#f2a8d8", dark=0.30, light=1.0, cool=320, warm=10),
    "moth": st.ramp("#d8cfb4", dark=0.36, light=1.0, cool=60, warm=80),
    "glimmer": st.ramp("#d6f07a", dark=0.34, light=1.0, cool=90, warm=70),
    "leaf": st.ramp("#5aa040", dark=0.20, light=0.92, cool=140, warm=100),
    "night_crystal": st.ramp("#3e4cc0", dark=0.16, light=0.92, cool=250, warm=220),
    "shadow": st.ramp("#5c2f86", dark=0.12, light=0.86, cool=280, warm=300),
    "soul": st.ramp("#3fd6d0", dark=0.20, light=0.98, cool=200, warm=170),
    "wisp": st.ramp("#9ee9ff", dark=0.34, light=1.0, cool=210, warm=180),
    "abyssite": st.ramp("#7a52c8", dark=0.16, light=0.92, cool=270, warm=300),
    "void": st.ramp("#6a44d0", dark=0.14, light=0.92, cool=265, warm=290),
    "nebula": st.ramp("#b07ae0", dark=0.20, light=0.98, cool=280, warm=320),
    "starlight": st.ramp("#d4ecff", dark=0.40, light=1.0, cool=230, warm=200),
    "comet": st.ramp("#8fd8ff", dark=0.30, light=1.0, cool=220, warm=190),
    "chronit": st.ramp("#c8a03a", dark=0.24, light=0.96, cool=40, warm=80),
    "glitch": st.ramp("#e03ad8", dark=0.20, light=0.98, cool=300, warm=200),
    "glitch_cyan": st.ramp("#30d8e0", dark=0.20, light=0.98, cool=200, warm=170),
    "coral": st.ramp("#e8507a", dark=0.24, light=0.98, cool=345, warm=20),
    "nautilus": st.ramp("#e6d4b8", dark=0.36, light=1.0, cool=40, warm=60),
    "nautilus_band": st.ramp("#b0603a", dark=0.22, light=0.90, cool=20, warm=50),
    "crab": st.ramp("#d8562c", dark=0.22, light=0.95, cool=15, warm=40),
    "leviathan": st.ramp("#2f9c9a", dark=0.18, light=0.94, cool=200, warm=170),
    "eye_white": st.ramp("#eae2d0", dark=0.40, light=1.0, cool=40, warm=60),
    "meteor_glow": st.ramp("#ff7a1a", dark=0.30, light=1.0, cool=20, warm=70),
    "rock": st.ramp("#6e6462", dark=0.16, light=0.80, cool=280, warm=30),
    "sand": st.ramp("#e2c070", dark=0.34, light=0.98, cool=40, warm=80),
    "glass": st.ramp("#cfe6ee", dark=0.40, light=1.0, cool=220, warm=200),
})

LEATHER = dict(at.LEATHER)
LEATHER.update({
    "purple": st.ramp("#5a3a6e", dark=0.14, light=0.76, cool=280),
    "blue": st.ramp("#34507a", dark=0.14, light=0.78, cool=240),
    "grey": st.ramp("#5c5a60", dark=0.14, light=0.78, cool=260),
    "cream": st.ramp("#b8a07a", dark=0.24, light=0.90, cool=40),
})

METAL_KEY = ("metal", "chain", "plate", "boss", "gold", "pole", "quill")


# ------------------------------------------------------------------------------------------------ Ringe

def rock_cracks(c: Canvas, stone: Mask, cracks: list[tuple[int, int]]) -> None:
    """
    Ein Meteorbrocken: graues, raues Gestein (gewölbt, oben links im Licht), darin ein zusammenhängender Riss, in dem es glüht –
    innen hell, an den Rändern des Risses dunkler Orange.
    """
    c.shade(stone, GEM["rock"], "rock", cuts=(-0.25, 0.25, 0.62, 0.88), low=2)
    for i, (x, y) in enumerate(cracks):
        if (x, y) in stone:
            c.put(x, y, GEM["meteor_glow"], "glow", 6 if i in (len(cracks) // 2, len(cracks) // 2 - 1) else 4)


def ring_with(metal: st.Ramp, stone: Mask, paint: Callable[[Canvas], None], prefer=("gem", "glow", "rock", "plate")) -> Image.Image:
    c = Canvas()
    band = at.ring_band(c, metal)
    setting = grow(stone, 1) - stone
    c.shade(setting | (band & grow(setting, 1)), metal, "metal", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
    paint(c)
    return c.image(prefer=prefer)


def ring2(metal: str, gem: str, cut: str) -> Image.Image:
    m = METAL[metal]
    g = GEM[gem]
    if cut == "meteor":                # ein glühender Meteorbrocken in Meteoreisen
        stone = st.polygon([(5.4, 2.0), (8.2, 1.2), (10.2, 2.8), (10.0, 5.8), (7.8, 7.2), (5.4, 6.6), (4.6, 4.0)])
        return ring_with(m, stone, lambda c: rock_cracks(c, stone, [(6, 3), (7, 4), (8, 4), (8, 5), (9, 6)]))
    if cut == "signet":                # ein Siegelring: flache Platte mit eingraviertem Raben
        plate = ell(7.5, 4.6, 3.4, 2.5)

        def paint(c: Canvas) -> None:
            c.shade(plate, m, "plate", cuts=(-0.1, 0.35, 0.7, 0.9), low=2)
            for (x, y) in ((6, 4), (7, 3), (8, 3), (9, 4), (7, 4), (8, 4), (6, 5), (8, 5), (5, 5), (9, 3)):
                c.put(x, y, m, "plate", 1)
            c.put(10, 3, g, "gem", 5)            # ein Rubinauge
        return ring_with(m, plate, paint)
    if cut == "oval":                  # ein hoher, ovaler Cabochon
        stone = ell(7.5, 4.4, 2.2, 2.9)
        return ring_with(m, stone, lambda c: gem_shade(c, stone, g))
    if cut == "twin":                  # zwei kleine Steine nebeneinander
        a, b = ell(5.9, 4.6, 1.7, 1.7), ell(9.1, 4.6, 1.7, 1.7)
        stone = a | b

        def paint(c: Canvas) -> None:
            gem_shade(c, a, g)
            gem_shade(c, b, g)
        return ring_with(m, stone, paint)
    return at.ring(m, g, cut)


RINGS: dict[str, tuple[str, str, str]] = {
    "meteor_ring": ("meteoric", "meteor_glow", "meteor"),
    "hewer_ring": ("copper", "redstone", "round"),
    "crown_jewel_ring": ("gold", "ruby", "square"),
    "raven_signet": ("blackiron", "ruby", "signet"),
    "jade_ring": ("gold", "jade", "oval"),
    "cinder_ring": ("gold", "blaze", "marquise"),
    "fortress_ring": ("nether_brick", "red", "square"),
    "shulker_ring": ("purpur", "shulker", "orb"),
    "star_shard_ring": ("gold", "star", "shard"),
    "phasmor_ring": ("blackiron", "phasit", "shard"),
    "dew_ring": ("gold", "fae_dust", "drop"),
    "glimmer_ring": ("rose_gold", "glimmer", "twin"),
    "dusk_ring": ("moonsilver", "night_crystal", "marquise"),
    "wisp_ring": ("moonsilver", "wisp", "orb"),
    "shepherd_ring": ("nightsteel", "soul", "drop"),
    "sky_iron_ring": ("sky_iron", "void_crystal", "round"),
    "nebula_ring": ("sky_iron", "nebula", "orb"),
    "chaos_ring": ("chaos_iron", "chaos", "shard"),
    "paradox_ring": ("chaos_iron", "chronit", "twin"),
    "coral_ring": ("sea_silver", "coral", "clover"),
    "undertow_ring": ("sea_silver", "aquamarine", "drop"),
}


# ------------------------------------------------------------------------------------------------ Amulette

def framed(c: Canvas, stone: Mask, metal: st.Ramp, gem: st.Ramp, sparkle: bool = True) -> None:
    frame = grow(stone, 1) - stone
    c.shade(frame, metal, "metal", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
    gem_shade(c, stone, gem, sparkle=sparkle)


def pendant2(kind: str, metal: str, gem: str) -> Image.Image:
    m = METAL[metal]
    g = GEM[gem]
    known = {"sun", "drop", "moon", "heart", "mountain", "feather", "chaos", "bloodmoon"}
    if kind in known:
        return at.pendant(kind, m, g)
    c = Canvas()
    at.chain(c, m)
    bail = {(7, 6)}
    if kind == "meteor":               # Meteoramulett: ein glühender Brocken, dahinter ein Schweif aus Funken
        stone = st.polygon([(5.0, 8.4), (8.6, 7.4), (11.2, 9.4), (11.4, 13.0), (8.8, 15.2), (5.2, 14.6), (3.8, 11.4)])
        cap = {(7, 7), (8, 7)}
        c.shade(cap, METAL["gold"], "gold", cuts=(0.0, 0.4, 0.75, 0.93), low=2)
        rock_cracks(c, stone, [(5, 10), (6, 11), (7, 11), (8, 12), (9, 12), (9, 13), (10, 14)])
        # ein paar Funken, als falle er noch
        for (x, y, lvl) in ((3, 9, 5), (2, 10, 3), (12, 9, 4)):
            c.put(x, y, GEM["meteor_glow"], "glow", lvl)
        bail = set()
    elif kind == "crossed":            # Fechteramulett: zwei gekreuzte Klingen, in der Mitte ein Stein
        for (x0, y0, x1, y1) in ((4, 8, 11, 15), (11, 8, 4, 15)):
            for (x, y) in st.line(x0, y0, x1, y1):
                c.put(x, y, m, "metal", 5 if y < 11 else 3)
        for (x, y) in ((5, 13), (6, 14), (10, 13), (9, 14)):      # die Parierstangen
            c.put(x, y, METAL["gold"], "gold", 3)
        stone = ell(7.5, 11.5, 1.3, 1.3)
        gem_shade(c, stone, g, sparkle=False)
        c.put(7, 11, g, "gem", 6)
    elif kind == "shield":             # Ritteramulett: ein Wappenschild mit goldenem Sparren
        shield = st.polygon([(3.6, 7.4), (11.4, 7.4), (11.2, 11.4), (7.5, 15.6), (3.8, 11.4)])
        rim = border(shield)
        field = shield - rim
        c.shade(rim, m, "metal", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
        c.shade(field, g, "gem", cuts=(-0.2, 0.3, 0.65, 0.9), low=2)
        chevron = {(x, y) for (x, y) in field if abs((x + 0.5) - 7.5) * 0.9 + (y + 0.5) in (12.5, 13.0, 13.5) or
                   12.0 <= abs((x + 0.5) - 7.5) * 0.9 + (y + 0.5) <= 13.4}
        for (x, y) in chevron:
            c.put(x, y, METAL["gold"], "gold", 4 if x < 8 else 3)
    elif kind == "crystal":            # Quarz- und Abyssitamulett: eine Druse aus drei Prismen
        for (pts, lvl) in (([(5.4, 9.4), (6.6, 8.0), (7.8, 9.4), (7.6, 15.0), (5.6, 15.0)], 0),
                           ([(7.6, 8.2), (8.9, 6.8), (10.2, 8.2), (10.0, 15.0), (7.8, 15.0)], 1),
                           ([(3.4, 11.4), (4.4, 10.2), (5.5, 11.4), (5.4, 15.0), (3.6, 15.0)], 2)):
            prism = st.polygon(pts)
            c.shade(prism, g, "gem", cuts=(-0.2, 0.3, 0.66, 0.9), low=2 if lvl < 2 else 1)
            top = min(prism, key=lambda p: (p[1], p[0]))
            c.put(top[0], top[1], g, "gem", 6)
        base = {(x, 15) for x in range(3, 11)}
        c.shade(base, m, "metal", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
        bail = {(8, 6)}
    elif kind == "eye":                # Enderamulett und Auge des Abgrunds: ein Auge in goldener Fassung
        eye = ell(7.5, 11.2, 4.2, 2.7)
        frame = grow(eye, 1) - eye
        c.shade(frame, m, "metal", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
        c.shade(eye, GEM["eye_white"], "white", cuts=(-0.3, 0.25, 0.6, 0.9), low=3)
        iris = ell(7.5, 11.2, 2.0, 2.0) & eye
        gem_shade(c, iris, g, sparkle=False)
        c.put(7, 11, g, "gem", 0)
        c.put(8, 11, g, "gem", 0)
        c.put(7, 10, g, "gem", 6)
    elif kind == "medallion":          # ein Medaillon mit Stein und einem kleinen Stern darin
        disc = ell(7.5, 11.2, 4.0, 4.0)
        rim = border(disc)
        inner = disc - rim
        c.shade(rim, m, "metal", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
        gem_shade(c, inner, g)
        for (x, y) in ((7, 9), (6, 11), (8, 11), (7, 12), (7, 11)):
            c.put(x, y, g, "gem", 6 if (x, y) == (7, 11) else 5)
    elif kind == "wings":              # Mottenamulett: eine Motte – breite Vorderflügel, kleine Hinterflügel, dunkler Leib
        fore_l = st.polygon([(7.0, 9.0), (2.0, 7.6), (1.4, 9.6), (3.0, 11.6), (7.0, 11.4)])
        fore_r = st.polygon([(8.0, 9.0), (13.0, 7.6), (13.6, 9.6), (12.0, 11.6), (8.0, 11.4)])
        hind_l = st.polygon([(7.0, 11.2), (3.6, 12.0), (4.2, 14.4), (7.0, 13.6)])
        hind_r = st.polygon([(8.0, 11.2), (11.4, 12.0), (10.8, 14.4), (8.0, 13.6)])
        wings = fore_l | fore_r | hind_l | hind_r
        c.shade(wings, g, "gem", cuts=(-0.3, 0.2, 0.6, 0.88), low=2)
        for (x, y) in border(wings):
            if y >= 11 or x <= 2 or x >= 12:
                c.put(x, y, g, "gem", 1)
        for (x, y) in ((4, 9), (10, 9)):                          # die Augenflecken
            c.put(x, y, METAL["gold"], "gold", 4)
            c.put(x + (1 if x < 7 else -1), y, METAL["gold"], "gold", 2)
        body = {(7, y) for y in range(8, 15)}
        c.shade(body, METAL["blackiron"], "body", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
        c.put(6, 7, METAL["blackiron"], "body", 2)                # die Fühler
        c.put(8, 7, METAL["blackiron"], "body", 2)
        bail = set()
    elif kind == "leaf":               # Ältestenamulett: ein Blatt mit goldener Ader
        leaf = st.polygon([(7.5, 7.6), (10.8, 10.2), (10.4, 13.2), (7.5, 15.6), (4.6, 13.2), (4.2, 10.2)])
        c.shade(leaf, g, "gem", cuts=(-0.2, 0.3, 0.65, 0.9), low=2)
        for y in range(8, 15):
            c.put(7, y, METAL["gold"], "gold", 4 if y < 11 else 3)
        for (x, y) in ((6, 11), (5, 12), (8, 11), (9, 12), (6, 13), (8, 13)):
            c.put(x, y, g, "gem", 2)
    elif kind == "night":              # Sternlichtamulett: ein Medaillon mit einem Stück Nachthimmel und funkelnden Sternen darin
        disc = ell(7.5, 11.2, 4.0, 4.0)
        rim = border(disc)
        sky = disc - rim
        c.shade(rim, m, "metal", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
        c.shade(sky, GEM["night_crystal"], "sky", cuts=(-0.4, 0.1, 0.5, 0.85), low=1)
        for (x, y, lvl) in ((6, 9, 6), (9, 10, 5), (5, 12, 5), (8, 13, 6), (10, 12, 4), (7, 11, 4)):
            c.put(x, y, g, "gem", lvl)
    elif kind == "hourglass":          # Stundenglas: zwei Glaskolben in goldenem Gestell, unten Sand
        top_bulb = st.polygon([(4.6, 8.4), (10.4, 8.4), (8.0, 11.6), (7.0, 11.6)])
        low_bulb = st.polygon([(7.0, 11.4), (8.0, 11.4), (10.4, 14.6), (4.6, 14.6)])
        glass = top_bulb | low_bulb
        c.shade(glass, GEM["glass"], "glass", cuts=(-0.2, 0.3, 0.7, 0.95), low=3)
        sand = {(x, y) for (x, y) in low_bulb if y >= 13} | {(7, 10), (7, 11), (7, 12)}
        for (x, y) in sand:
            c.put(x, y, GEM["sand"], "sand", 4 if x < 8 else 3)
        frame = {(x, 7) for x in range(4, 12)} | {(x, 15) for x in range(4, 12)} | {(4, y) for y in range(8, 15)} | {(11, y) for y in range(8, 15)}
        c.shade(frame, m, "metal", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
        c.put(7, 9, g, "gem", 5)
    elif kind == "shell":              # Nautilusamulett: eine Spiralmuschel mit braunen Bändern
        shell = ell(7.6, 11.4, 4.0, 3.8)
        c.shade(shell, g, "gem", cuts=(-0.2, 0.3, 0.65, 0.9), low=2)
        for i in range(36):
            t = i / 35
            a = t * math.pi * 3.2
            r = 0.6 + t * 3.0
            x, y = int(7.6 + math.cos(a) * r), int(11.4 + math.sin(a) * r * 0.95)
            if (x, y) in shell:
                c.put(x, y, GEM["nautilus_band"], "band", 2)
        cap = {(7, 7), (8, 7)}
        c.shade(cap, m, "metal", cuts=(0.0, 0.4, 0.75, 0.93), low=2)
    elif kind == "scale":              # Leviathanamulett: eine große, schillernde Schuppe in Seesilber
        stone = at.drop(7.5, 7.6, 15.4, 3.6, up=False)
        framed(c, stone, m, g)
        for (x, y) in ((6, 10), (7, 11), (8, 10), (9, 11), (7, 13)):
            if (x, y) in stone:
                c.put(x, y, GEM["aquamarine"], "sheen", 5)
    else:
        raise ValueError(kind)
    for (x, y) in bail:
        c.put(x, y, m, "chain", 3)
    return c.image(prefer=("gem", "glow", "gold", "metal"))


AMULETS: dict[str, tuple[str, str, str]] = {
    "meteor_amulet": ("meteor", "meteoric", "meteor_glow"),
    "fencer_amulet": ("crossed", "steel", "ruby"),
    "knight_amulet": ("shield", "steel", "night_crystal"),
    "amber_amulet": ("drop", "gold", "amber"),
    "ghast_amulet": ("drop", "gold", "ghast"),
    "quartz_amulet": ("crystal", "gold", "quartz"),
    "ender_amulet": ("eye", "mithril", "ender_eye"),
    "purpur_amulet": ("medallion", "purpur", "chorus_pop"),
    "moth_amulet": ("wings", "gold", "moth"),
    "elder_amulet": ("leaf", "gold", "leaf"),
    "umbra_amulet": ("moon", "nightsteel", "shadow"),
    "abyssite_amulet": ("crystal", "moonsilver", "abyssite"),
    "void_amulet": ("medallion", "sky_iron", "void"),
    "starlight_amulet": ("night", "silver", "starlight"),
    "hourglass_amulet": ("hourglass", "gold", "chronit"),
    "abyss_eye_amulet": ("eye", "chaos_iron", "ruby"),
    "nautilus_amulet": ("shell", "sea_silver", "nautilus"),
    "leviathan_amulet": ("scale", "sea_silver", "leviathan"),
}


# ------------------------------------------------------------------------------------------------ Armreife

def bracelet2(metal: str, gem: str, style: str, accent: str | None = None) -> Image.Image:
    m = METAL[metal]
    g = GEM[gem]
    a = METAL[accent] if accent else METAL["gold"]
    c = Canvas()
    band = at.bangle(c, m)
    if style == "stone":               # ein Stein auf der Außenseite, in einer Fassung
        stone = ell(3.0, 8.0, 1.8, 1.8)
        framed(c, stone, a, g)
    elif style == "rhombus":           # ein Stein in einer Raute
        stone = st.polygon([(3.2, 5.4), (5.3, 8.0), (3.2, 10.6), (1.1, 8.0)])
        framed(c, stone, a, g)
    elif style == "triple":            # drei kleine Steine übereinander
        for (cx, cy) in ((3.4, 4.0), (2.4, 8.0), (3.4, 12.0)):
            stone = ell(cx, cy, 1.15, 1.15)
            gem_shade(c, stone, g, sparkle=False)
            c.put(int(cx), int(cy) - 1 if int(cy) > 0 else int(cy), g, "gem", 6)
    elif style == "inlay":             # ein Band aus Stein um die Außenseite
        for (x, y) in band:
            if x <= 5 and abs((x + 0.5) - 3.2) <= 0.7 + 0.15 * abs((y + 0.5) - 8.0) ** 0.5 and 1 <= y <= 14:
                base = c.spr.get(x, y)
                c.put(x, y, g, "gem", max(2, min(6, (base[1] if base else 3) + 1)))
    elif style == "studs":             # Nieten oben und unten, in der Mitte ein Stein
        for (x, y) in ((3, 2), (2, 5), (2, 11), (3, 14)):
            if (x, y) in band:
                c.put(x, y, a, "boss", 5)
        stone = ell(2.8, 8.0, 1.5, 1.6)
        framed(c, stone, a, g)
    elif style == "spikes":            # Stacheln wie Lava oder Scheren, dazu ein kleiner Stein
        for (x, y, lvl) in ((1, 2, 4), (0, 5, 4), (0, 9, 3), (1, 13, 3), (12, 3, 2), (13, 8, 2), (12, 13, 2)):
            c.put(x, y, g, "spike", lvl)
        stone = ell(3.0, 8.0, 1.4, 1.4)
        gem_shade(c, stone, g)
    elif style == "wings":             # Mondfalterflügel auf der Außenseite
        wing = ell(2.6, 6.2, 1.9, 2.4) | ell(2.6, 10.2, 1.7, 2.0)
        c.shade(wing & band | wing, g, "gem", cuts=(-0.3, 0.2, 0.6, 0.88), low=2)
        for (x, y) in ((2, 6), (2, 10)):
            c.put(x, y, a, "gold", 5)
    elif style == "stars":             # Sterne aus Licht, verstreut, dazu ein Stein
        for (x, y) in ((2, 3), (4, 12), (1, 9), (12, 5), (12, 11)):
            if (x, y) in band:
                c.put(x, y, g, "spark", 6)
        stone = ell(3.0, 7.0, 1.5, 1.5)
        gem_shade(c, stone, g)
    elif style == "glitch":            # Risse in der Welt: farbige Fehlerpixel
        cyan = GEM["glitch_cyan"]
        for (x, y) in sorted(band):
            h = (x * 7 + y * 13) % 11
            if x <= 5 and h in (0, 3):
                c.put(x, y, g, "gem", 5)
            elif x <= 5 and h == 7:
                c.put(x, y, cyan, "cyan", 5)
        for (x, y) in ((2, 7), (3, 7), (2, 8)):
            c.put(x, y, g, "gem", 6)
    elif style == "pearls":            # eine Reihe Perlen auf der Außenseite
        for (cx, cy) in ((3.0, 3.6), (2.2, 6.6), (2.2, 9.6), (3.0, 12.6)):
            pearl = ell(cx, cy, 1.1, 1.1)
            gem_shade(c, pearl, g, sparkle=False)
            c.put(int(cx) - 1 if cx > 2.5 else int(cx), int(cy) - 1, g, "gem", 6)
    else:
        raise ValueError(style)
    return c.image(prefer=("gem", "boss", "gold", "spike", "spark", "cyan", "metal"))


BRACELETS: dict[str, tuple[str, str, str, str | None]] = {
    "hunter_bracelet": ("iron", "rabbit", "stone", "copper"),
    "silver_bracelet": ("silver", "amethyst", "studs", "silver"),
    "magma_bracelet": ("gold", "magma", "spikes", None),
    "glutsmith_bracelet": ("blackiron", "ember", "studs", "copper"),
    "phasit_bracelet": ("mithril", "phasit", "rhombus", "gold"),
    "rose_quartz_bracelet": ("gold", "rose_quartz", "triple", None),
    "moth_queen_bracelet": ("moonsilver", "moth", "wings", "gold"),
    "soul_bracelet": ("moonsilver", "soul", "stone", "nightsteel"),
    "comet_bracelet": ("sky_iron", "comet", "stars", None),
    "star_weaver_bracelet": ("silver", "starlight", "stars", None),
    "rift_bracelet": ("chaos_iron", "glitch", "glitch", None),
    "pearl_bracelet": ("gold", "pearl", "pearls", None),
    "sea_witch_bracelet": ("sea_silver", "aquamarine", "inlay", None),
}


# ------------------------------------------------------------------------------------------------ Gürtel

def belt2(leather: str, metal: str, emblem: str, mark: str) -> Image.Image:
    """Der Gürtel wie in accessory_textures.belt – mit weiteren Zeichen auf der Schnalle."""
    old = {"gem", "map", "flame", "heart"}
    lea, m, e = LEATHER[leather], METAL[metal], GEM[emblem]
    if mark in old:
        return at.belt(lea, m, e, mark)
    img = at.belt(lea, m, e, "gem")
    # das Zeichen über den Stein malen: die Schnalle innen ist 5..8 × 10..13
    c = Canvas()
    inner = {(x, y) for x in range(5, 9) for y in range(10, 14)}
    if mark == "compass":              # eine Kompassnadel
        for (x, y) in inner:
            c.put(x, y, GEM["map"], "face", 4 if (x + y) % 2 else 5)
        for (x, y, k, lvl) in ((7, 10, "red", 4), (6, 11, "red", 3), (6, 12, "metal", 3), (5, 13, "metal", 2)):
            c.put(x, y, GEM["red"] if k == "red" else m, k, lvl)
    elif mark == "claw":               # zwei Scheren
        for (x, y, lvl) in ((5, 10, 5), (6, 11, 4), (8, 10, 5), (7, 11, 4), (6, 12, 3), (7, 12, 3), (6, 13, 2), (7, 13, 2)):
            c.put(x, y, e, "gem", lvl)
    elif mark == "star":               # ein Stern
        for (x, y, lvl) in ((6, 10, 6), (7, 11, 6), (6, 11, 5), (7, 10, 5), (5, 11, 4), (8, 12, 4), (6, 12, 4), (7, 13, 3), (5, 13, 3)):
            c.put(x, y, e, "gem", lvl)
    elif mark == "moon":               # eine Sichel
        for (x, y, lvl) in ((5, 10, 4), (5, 11, 5), (5, 12, 5), (6, 13, 4), (7, 13, 3), (6, 10, 3)):
            c.put(x, y, e, "gem", lvl)
    elif mark == "leaf":               # ein Blatt
        for (x, y, lvl) in ((7, 10, 5), (6, 11, 5), (7, 11, 4), (5, 12, 4), (6, 12, 3), (5, 13, 2)):
            c.put(x, y, e, "gem", lvl)
    elif mark == "gear":               # ein Zahnrad
        for (x, y) in inner:
            if (x, y) not in ((5, 10), (8, 10), (5, 13), (8, 13)):
                c.put(x, y, e, "gem", 4 if (x + y) % 2 else 3)
        c.put(6, 11, m, "metal", 1)
        c.put(7, 12, m, "metal", 1)
    elif mark == "wave":               # Wellen
        for (x, y) in inner:
            lvl = 5 if (y == 11 and x % 2 == 0) or (y == 12 and x % 2 == 1) else 3
            c.put(x, y, e, "gem", lvl)
    else:
        raise ValueError(mark)
    over = c.image(outline=False)
    img = img.copy()
    img.alpha_composite(over)
    return img


BELTS: dict[str, tuple[str, str, str, str]] = {
    "ranger_belt": ("green", "iron", "map", "compass"),
    "merchant_belt": ("brown", "gold", "emerald", "gem"),
    "strider_belt": ("red", "gold", "warped", "gem"),
    "hover_belt": ("purple", "gold", "chorus_pop", "star"),
    "pixie_belt": ("green", "gold", "fae_dust", "leaf"),
    "nightsteel_belt": ("black", "nightsteel", "dusk_quartz", "moon"),
    "orbit_belt": ("blue", "sky_iron", "starlight", "star"),
    "chronit_belt": ("grey", "chaos_iron", "chronit", "gear"),
    "hour_warden_belt": ("black", "gold", "chronit", "gear"),
    "crab_belt": ("teal", "sea_silver", "crab", "claw"),
}


# ------------------------------------------------------------------------------------------------ Meteorarmbrust

WOOD = st.ramp("#5a4a44", dark=0.14, light=0.74, cool=280, warm=40)   # der Schaft aus Meteoreisen
LIMB = st.ramp("#f2a21a", dark=0.30, light=0.98, cool=25, warm=80)    # die Bügel aus Lohenruten
STRING = st.ramp("#d8d4cc", dark=0.40, light=1.0, cool=40, warm=60)
BOLT = st.ramp("#8a8e96", dark=0.20, light=0.94, cool=250)
FIREWORK = st.ramp("#c8382c", dark=0.18, light=0.92, cool=350, warm=30)


def crossbow(draw: float, load: str | None) -> Image.Image:
    """
    Die Meteorarmbrust schräg im Bild wie die Armbrust von Minecraft: der Kolben unten rechts, vorn oben links der Bügel quer dazu.
    (Bis 1.0 Beta 12 lag sie gespiegelt – Kolben unten links –, und weil sie die Haltung der Armbrust von Minecraft erbt, lag sie
    verkehrt herum in der Hand: der Bügel an der Faust, der Kolben vorn.)
    {@code draw}: wie weit die Sehne zurückgezogen ist (0 ruhend … 1 gespannt); {@code load}: eingelegt („arrow“, „rocket“) oder nichts.
    """
    c = Canvas()
    ux, uy = -1 / math.sqrt(2), -1 / math.sqrt(2)      # vom Kolben zur Spitze
    nx, ny = -1 / math.sqrt(2), 1 / math.sqrt(2)       # quer dazu
    bx, by = 13.8, 13.8                                 # das Ende des Kolbens
    length = 13.0

    def at_(u: float, v: float) -> tuple[float, float]:
        return bx + ux * u + nx * v, by + uy * u + ny * v
    # der Schaft: hinten breit (Kolben), vorn schmal
    pts = [at_(0.0, -1.5), at_(3.0, -1.4), at_(4.2, -0.9), at_(length, -0.8), at_(length, 0.8), at_(4.2, 0.9), at_(3.0, 1.6), at_(0.0, 1.6)]
    stock = st.polygon(pts)
    c.shade(stock, WOOD, "stock", cuts=(-0.2, 0.3, 0.7, 0.92), low=1)
    # glühende Risse im Meteoreisen
    for u in (1.4, 5.6, 8.2):
        x, y = at_(u, 0.2)
        c.put(int(x), int(y), GEM["meteor_glow"], "glow", 5)
    # der Abzug unter dem Schaft
    for (u, v) in ((5.0, 1.6), (5.4, 2.2)):
        x, y = at_(u, v)
        c.put(int(x), int(y), METAL["gold"], "trigger", 3)
    # der Bügel: quer zum Schaft vorn, nach vorn gewölbt, in der Mitte zwei Pixel stark; beim Spannen biegen sich die Enden zurück
    pu = length - 3.0
    flex = 1.2 * draw
    limb: Mask = set()
    tips = []
    for side in (-1, 1):
        prev = None
        for i in range(0, 25):
            t = i / 24
            v = side * 6.4 * t
            u = pu + 1.1 * (1 - t * t) - flex * t * t
            p = at_(u, v)
            limb.add((int(p[0]), int(p[1])))
            if t < 0.7:                                 # innen kräftiger
                q = at_(u - 0.7, v)
                limb.add((int(q[0]), int(q[1])))
            prev = p
        tips.append(prev)
    c.shade(limb, LIMB, "limb", cuts=(-0.1, 0.35, 0.72, 0.92), low=2)
    for tip in tips:                                    # die Spitzen der Bügel aus Meteoreisen
        c.put(int(tip[0]), int(tip[1]), WOOD, "stock", 2)
    # die Sehne: von Spitze zu Spitze, beim Spannen in der Mitte zurückgezogen
    back = 0.8 + 4.2 * draw
    mid = at_(pu - back, 0.0)
    for tip in tips:
        for (x, y) in st.line(int(round(tip[0])), int(round(tip[1])), int(round(mid[0])), int(round(mid[1]))):
            if c.spr.get(x, y) is None or c.spr.get(x, y)[0] not in ("limb",):
                c.put(x, y, STRING, "string", 5)
    # geladen: ein Bolzen (glühende Spitze) oder eine Rakete auf dem Schaft
    if load == "arrow":
        for k in range(0, 9):
            x, y = at_(pu - back + 0.6 + k * 0.9, 0.0)
            c.put(int(x), int(y), BOLT, "bolt", 4 if k < 7 else 5)
        tip = at_(length + 0.6, 0.0)
        c.put(int(tip[0]), int(tip[1]), GEM["meteor_glow"], "glow", 6)
        tip2 = at_(length - 0.3, 0.0)
        c.put(int(tip2[0]), int(tip2[1]), GEM["meteor_glow"], "glow", 5)
        f = at_(pu - back + 0.4, -0.9)
        c.put(int(f[0]), int(f[1]), GEM["feather"], "feather", 5)
    elif load == "rocket":
        for k in range(0, 7):
            for v in (-0.5, 0.5):
                x, y = at_(pu - back + 1.0 + k * 0.9, v)
                c.put(int(x), int(y), FIREWORK, "rocket", 4 if v < 0 else 3)
        tip = at_(pu - back + 7.6, 0.0)
        c.put(int(tip[0]), int(tip[1]), BOLT, "bolt", 5)
    return c.image(prefer=("glow", "limb", "string", "bolt", "rocket"))


CROSSBOW = {
    "meteor_crossbow": (0.0, None),
    "meteor_crossbow_pulling_0": (0.35, None),
    "meteor_crossbow_pulling_1": (0.7, None),
    "meteor_crossbow_pulling_2": (1.0, None),
    "meteor_crossbow_arrow": (1.0, "arrow"),
    "meteor_crossbow_firework": (1.0, "rocket"),
}


# ------------------------------------------------------------------------------------------------ Rezeptkarte

def recipe_card() -> Image.Image:
    """Eine Rezeptkarte: Pergament mit umgeknickter Ecke, Zeilen in Tinte, unten ein rotes Siegel mit einem Löffel."""
    paper = GEM["parchment"]
    ink = st.ramp("#5a3a24", dark=0.14, light=0.70, cool=20)
    c = Canvas()
    card = {(x, y) for x in range(3, 13) for y in range(2, 14)} - {(12, 2), (11, 2), (12, 3)}
    c.shade(card, paper, "paper", cuts=(-0.4, 0.15, 0.55, 0.9), low=3)
    for (x, y) in ((11, 3), (12, 4)):                  # die umgeknickte Ecke
        c.put(x, y, paper, "paper", 2)
    c.put(11, 2, paper, "paper", 1)
    for (y, x0, x1) in ((4, 5, 10), (6, 5, 11), (8, 5, 9), (10, 5, 10)):
        for x in range(x0, x1 + 1):
            if (x + y) % 3 != 0:
                c.put(x, y, ink, "ink", 2)
    seal = at.ell(9.5, 12.0, 2.0, 1.8)
    c.shade(seal, GEM["red"], "seal", cuts=(-0.2, 0.3, 0.7, 0.9), low=2)
    c.put(9, 11, GEM["red"], "seal", 5)
    c.put(10, 12, METAL["gold"], "spoon", 4)
    c.put(9, 12, METAL["gold"], "spoon", 3)
    return c.image(prefer=("seal", "ink"))


# ------------------------------------------------------------------------------------------------ Ausgabe

def items() -> dict[str, Image.Image]:
    out: dict[str, Image.Image] = {}
    for name, (metal, gem, cut) in RINGS.items():
        out[name] = ring2(metal, gem, cut)
    for name, (kind, metal, gem) in AMULETS.items():
        out[name] = pendant2(kind, metal, gem)
    for name, (metal, gem, style, accent) in BRACELETS.items():
        out[name] = bracelet2(metal, gem, style, accent)
    for name, (leather, metal, emblem, mark) in BELTS.items():
        out[name] = belt2(leather, metal, emblem, mark)
    for name, (draw, load) in CROSSBOW.items():
        out[name] = crossbow(draw, load)
    out["recipe_card"] = recipe_card()
    return out


def build(put: Callable[[str, Image.Image], None]) -> None:
    for name, img in items().items():
        put(f"item/{name}", img)


def preview(path: str) -> None:
    images = items()
    cols = 10
    rows = (len(images) + cols - 1) // cols
    cell = 96
    sheet = Image.new("RGBA", (cols * cell, rows * (cell + 14)), (58, 52, 64, 255))
    d = ImageDraw.Draw(sheet)
    for i, (name, img) in enumerate(images.items()):
        x, y = (i % cols) * cell, (i // cols) * (cell + 14)
        sheet.alpha_composite(img.resize((80, 80), Image.NEAREST), (x + 8, y + 2))
        d.text((x + 2, y + cell - 12), name[:15], fill=(230, 220, 200, 255))
    sheet.save(path)


if __name__ == "__main__":
    if len(sys.argv) > 2 and sys.argv[1] == "--preview":
        preview(sys.argv[2])
    else:
        print(len(items()), "Bilder")

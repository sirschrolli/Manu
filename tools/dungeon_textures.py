#!/usr/bin/env python3
"""
Texturen der Dungeons (3.2.5), selbst gezeichnet:

- block/dungeon_gate_<art>: der Schlund eines Dungeons, bewegt und kachelbar wie ein Netherportal – ein wogendes Feld, durch das
  helle Adern wandern, je Art in eigener Farbe und mit eigenem Treiben darin:
    Gruft (crypt)       violettes Dunkel, fahle Seelenfunken steigen langsam auf
    Schmiede (forge)    Glut und Schlacke, Funken stieben nach oben
    Eis (ice)           tiefes Frostblau, Schneeflocken sinken
    Versunkenes (sunken) Meergrün, Luftblasen perlen auf
- block/dungeon_exit: der Rückweg – warmes, goldweißes Licht, in dem es funkelt.
- item/dungeon_gate, item/dungeon_exit: ein steinerner Torbogen, darin der dunkle (bzw. goldene) Wirbel.

Aufruf (aus dem Projektordner):  python3 tools/write_textures.py dungeon_textures
Vorschau:                        python3 tools/dungeon_textures.py VORSCHAU.png
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path
from typing import Callable

import numpy as np
from PIL import Image

N = 16
FRAMES = 32

# Farbverläufe der Schlunde: (Wert, Farbe) von ganz dunkel bis zur hellsten Ader
RAMPS = {
    "crypt": [(0.0, (5, 3, 9)), (0.22, (22, 12, 34)), (0.42, (52, 30, 80)), (0.6, (98, 66, 140)), (0.76, (150, 120, 196)),
              (0.9, (206, 190, 236)), (1.0, (244, 240, 255))],
    "forge": [(0.0, (8, 2, 0)), (0.22, (44, 8, 2)), (0.42, (112, 24, 6)), (0.6, (196, 62, 12)), (0.76, (246, 132, 30)),
              (0.9, (255, 204, 96)), (1.0, (255, 246, 210))],
    "ice": [(0.0, (2, 6, 16)), (0.22, (8, 26, 58)), (0.42, (20, 66, 120)), (0.6, (50, 126, 186)), (0.76, (110, 190, 232)),
            (0.9, (190, 236, 255)), (1.0, (246, 254, 255))],
    "sunken": [(0.0, (1, 8, 8)), (0.22, (4, 34, 30)), (0.42, (10, 78, 66)), (0.6, (26, 130, 110)), (0.76, (76, 196, 168)),
               (0.9, (170, 240, 220)), (1.0, (236, 255, 248))],
    # seit 3.3.3: das Sandgrab – tiefes Braun, Ocker und Gold, feiner Sand rieselt hinab
    "tomb": [(0.0, (12, 7, 2)), (0.22, (46, 28, 8)), (0.42, (104, 66, 18)), (0.6, (170, 116, 38)), (0.76, (222, 170, 72)),
             (0.9, (250, 222, 140)), (1.0, (255, 248, 214))],
    # seit 3.3.4: das Spinnennest – Moderdunkel und Seidenweiß mit einem Hauch Gift; Seidenfäden sinken herab
    "nest": [(0.0, (6, 8, 4)), (0.22, (24, 28, 18)), (0.42, (58, 64, 44)), (0.6, (110, 118, 92)), (0.76, (172, 180, 150)),
             (0.9, (222, 228, 206)), (1.0, (250, 252, 240))],
    # seit 3.3.5: die Pilzhöhle – violettgraues Myzel, die Adern blass wie Pilzfleisch; türkise Sporen steigen auf
    "fungal": [(0.0, (8, 4, 10)), (0.22, (30, 18, 34)), (0.42, (66, 46, 70)), (0.6, (112, 92, 114)), (0.76, (164, 150, 160)),
               (0.9, (214, 226, 216)), (1.0, (236, 255, 246))],
    # seit 3.3.6: das Uhrwerk – tiefe Bronze, die Adern glänzen wie Messing; Funken rieseln herab wie vom Schleifstein
    "clockwork": [(0.0, (6, 4, 2)), (0.22, (32, 18, 6)), (0.42, (78, 44, 14)), (0.6, (140, 88, 30)), (0.76, (200, 146, 60)),
                  (0.9, (236, 204, 128)), (1.0, (250, 238, 200))],
    "exit": [(0.0, (70, 40, 8)), (0.22, (128, 84, 18)), (0.42, (190, 140, 40)), (0.6, (236, 190, 76)), (0.76, (255, 222, 128)),
             (0.9, (255, 244, 200)), (1.0, (255, 255, 255))],
}
SEEDS = {"crypt": 32501, "forge": 32502, "ice": 32503, "sunken": 32504, "exit": 32505, "tomb": 33301, "nest": 33401, "fungal": 33501,
         "clockwork": 33601}
# die Sporen der Pilzhöhle leuchten türkis
SPORE_GLOW = np.array([110, 250, 220])
# die Funken des Uhrwerks: bläulich weiß
SPARK = np.array([214, 236, 255])


def _ramp(heat: np.ndarray, ramp) -> np.ndarray:
    xs = [p[0] for p in ramp]
    return np.stack([np.interp(heat, xs, [c[1][j] for c in ramp]) for j in range(3)], -1)


def gate(kind: str) -> Image.Image:
    """
    Der Schlund als Bildfolge: wie der Abgrundriss ein verzerrtes Wellenfeld, dessen Nullstellen als helle Adern wandern – darüber
    das Treiben der Art (Funken, Flocken, Blasen). Nahtlos über 32 Bilder und über die Kanten.
    """
    rnd = random.Random(SEEDS[kind])
    yy, xx = np.mgrid[0:N, 0:N].astype(float)
    waves = [(k, rnd.choice([1, -1]), rnd.uniform(0, 2 * math.pi), a)
             for k, a in (((1, 0), 1.0), ((0, 1), 0.9), ((1, 1), 0.7), ((1, -1), 0.6), ((2, 1), 0.35), ((1, 2), 0.3))]
    warp_x = ((rnd.choice([1, 2]), rnd.choice([-1, 1])), rnd.uniform(0, 2 * math.pi))
    warp_y = ((rnd.choice([1, 2]), rnd.choice([-1, 1])), rnd.uniform(0, 2 * math.pi))
    ramp = RAMPS[kind]
    # das Treiben: (x, y, Geschwindigkeit in Kacheln je Umlauf, Helligkeit); Richtung je Art
    motes = [(rnd.uniform(0, N), rnd.uniform(0, N), rnd.choice([1, 1, 2]), rnd.uniform(0.55, 0.95)) for _ in range(5)]
    rising = kind in ("crypt", "forge", "sunken", "fungal")
    sheet = np.zeros((N * FRAMES, N, 4), dtype=np.uint8)
    for f in range(FRAMES):
        t = f / FRAMES
        (kx, ky), px0 = warp_x
        (qx, qy), py0 = warp_y
        px = xx + 1.6 * np.sin(2 * math.pi * (kx * xx + ky * yy) / N + 2 * math.pi * t + px0)
        py = yy + 1.6 * np.cos(2 * math.pi * (qy * xx - qx * yy) / N - 2 * math.pi * t + py0)
        v = np.zeros((N, N))
        total = 0.0
        for (k0, k1), m, ph, a in waves:
            v += a * np.sin(2 * math.pi * (k0 * px + k1 * py) / N + 2 * math.pi * m * t + ph)
            total += a
        v /= total
        ridge = (1 - np.abs(v)) ** (6.0 if kind != "exit" else 3.5)
        body = 0.5 + 0.5 * v
        if kind == "exit":
            heat = np.clip(0.42 + 0.26 * body + 0.4 * ridge, 0, 1)
        else:
            heat = np.clip(0.08 + 0.34 * body ** 1.5 + 0.6 * ridge, 0, 1)
        rgb = _ramp(heat, ramp)
        for mx, my, speed, b in motes:
            drift = t * N * speed
            y = (my - drift) % N if rising else (my + drift) % N
            sway = 0.8 if kind in ("ice", "crypt") else 0.4
            x = (mx + sway * math.sin(2 * math.pi * (t * speed + my / N))) % N
            ix, iy = int(x) % N, int(y) % N
            top = _ramp(np.array([1.0]), ramp)[0]
            if kind == "sunken":
                # eine Blase: heller Punkt, darüber ein Schimmer
                rgb[iy, ix] = rgb[iy, ix] * (1 - b) + top * b
                rgb[(iy - 1) % N, ix] = rgb[(iy - 1) % N, ix] * (1 - 0.35 * b) + top * 0.35 * b
            elif kind in ("tomb", "nest"):
                # ein rieselnder Faden Sand (im Nest ein sinkender Seidenfaden): das Korn, darüber zwei blassere
                for k, w in ((0, 1.0), (1, 0.55), (2, 0.25)):
                    jy = (iy - k) % N
                    a = b * w
                    rgb[jy, ix] = rgb[jy, ix] * (1 - a) + top * a
            elif kind == "fungal":
                # eine Spore: ein türkis leuchtender Punkt mit einem schwachen Hof, der beim Steigen pulsiert
                pulse = 0.7 + 0.3 * math.sin(2 * math.pi * (t * 2 + mx / N))
                for dx, dy, w in ((0, 0, 1.0), (1, 0, 0.3), (-1, 0, 0.3), (0, 1, 0.3), (0, -1, 0.3)):
                    jx, jy = (ix + dx) % N, (iy + dy) % N
                    a = b * w * pulse
                    rgb[jy, jx] = rgb[jy, jx] * (1 - a) + SPORE_GLOW * a
            elif kind == "clockwork":
                # ein Funke: bläulich weiß, dahinter eine kurze, verglühende Spur
                for k, w in ((0, 1.0), (1, 0.6), (2, 0.3)):
                    jy = (iy - k) % N
                    a = b * w
                    col = SPARK if k == 0 else _ramp(np.array([0.9]), ramp)[0]
                    rgb[jy, ix] = rgb[jy, ix] * (1 - a) + col * a
            elif kind == "exit":
                # Funkeln: ein Kreuz, das auf- und abschwillt
                pulse = 0.5 + 0.5 * math.sin(2 * math.pi * (t * 2 + mx / N))
                for dx, dy, w in ((0, 0, 1.0), (1, 0, 0.45), (-1, 0, 0.45), (0, 1, 0.45), (0, -1, 0.45)):
                    jx, jy = (ix + dx) % N, (iy + dy) % N
                    a = b * w * pulse
                    rgb[jy, jx] = rgb[jy, jx] * (1 - a) + np.array([255, 255, 255]) * a
            else:
                rgb[iy, ix] = rgb[iy, ix] * (1 - b) + top * b
        alpha = np.full((N, N, 1), 226.0 if kind != "exit" else 214.0)
        sheet[f * N:(f + 1) * N] = np.clip(np.concatenate([rgb, alpha], -1), 0, 255).astype(np.uint8)
    return Image.fromarray(sheet, "RGBA")


# =============================================================================
# Gegenstände: der Torbogen mit dem Wirbel
# =============================================================================

STONE = [(38, 38, 44), (62, 62, 70), (88, 88, 96), (112, 112, 120), (138, 138, 146)]


def icon(kind: str) -> Image.Image:
    """Ein Torbogen aus grauem Stein (Licht von links oben, Fugen), darin ein Wirbel mit drei Armen, der zur Mitte hin hell wird."""
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    px = img.load()
    cx, cy = 7.5, 7.5
    ramp = RAMPS[kind]
    for y in range(N):
        for x in range(N):
            fx, fy = x + 0.5, y + 0.5
            outer = abs(fx - 8) <= 7.6 and (fy >= cy or math.hypot(fx - 8, fy - cy) <= 7.6)
            inner = abs(fx - 8) <= 4.6 and (fy >= cy or math.hypot(fx - 8, fy - cy) <= 4.6) and fy <= 14
            if inner:
                r = math.hypot(fx - 8, fy - 9.5)
                th = math.atan2(fy - 9.5, fx - 8)
                arm = 0.5 + 0.5 * math.sin(3 * th + 3.2 * math.log(r + 0.6))
                heat = max(0.0, min(1.0, 0.12 + 0.42 * arm * (1 - r / 7) + 0.62 * max(0.0, 1 - r / 3.2)))
                if kind == "exit":
                    heat = min(1.0, heat * 0.75 + 0.3)
                c = _ramp(np.array([heat]), ramp)[0]
                px[x, y] = (int(c[0]), int(c[1]), int(c[2]), 255)
            elif outer:
                # Fugen: im Bogen strahlenförmig, in den Pfeilern waagerecht
                in_arch = fy < cy
                if in_arch:
                    ang = math.degrees(math.atan2(cy - fy, fx - 8))
                    seam = any(abs(ang - a) < 7 for a in (30, 60, 90, 120, 150))
                else:
                    seam = y in (10, 13) and (x <= 2 or x >= 13)
                edge = not (abs(fx - 8) <= 6.6 and (fy >= cy - 0.5 or math.hypot(fx - 8, fy - cy) <= 6.6)) or y == N - 1
                shade = 3 if (fx < 8) else 2
                if y >= 14:
                    shade = 2
                if seam:
                    shade = 1
                if edge:
                    shade = 0
                # Innenkante des Bogens: eine helle Kante oben links, dunkel unten rechts
                px[x, y] = STONE[shade] + (255,)
    # Licht auf der Innenkante oben links
    for y in range(N):
        for x in range(N):
            if px[x, y][3] and px[x, y][:3] in (tuple(STONE[2]), tuple(STONE[3])):
                right = px[min(x + 1, N - 1), y]
                if right[3] and right[:3] not in [tuple(s) for s in STONE]:
                    px[x, y] = STONE[4] + (255,)
    return img


# =============================================================================
# Die Fallen
# =============================================================================

# Stein je Art: (dunkel, mittel, hell) und eine Akzentfarbe (was in den Düsen glüht)
STONES = {
    "crypt": ((58, 58, 64), (92, 92, 98), (124, 124, 130), (120, 200, 90)),
    "forge": ((26, 22, 28), (44, 38, 46), (66, 58, 68), (255, 120, 30)),
    "ice": ((150, 176, 200), (190, 214, 232), (226, 240, 250), (120, 200, 255)),
    "sunken": ((40, 84, 78), (66, 128, 116), (100, 170, 152), (150, 255, 230)),
    "tomb": ((150, 116, 66), (196, 160, 98), (226, 200, 140), (255, 196, 80)),
    "nest": ((70, 54, 42), (106, 84, 64), (140, 114, 88), (154, 240, 74)),
    "fungal": ((54, 64, 50), (84, 98, 76), (118, 134, 106), (110, 250, 220)),
    "clockwork": ((74, 50, 26), (116, 80, 40), (160, 118, 62), (255, 196, 90)),
}


def _noise(rnd: random.Random, base, spread: int):
    return tuple(max(0, min(255, c + rnd.randint(-spread, spread))) for c in base)


def stone_block(kind: str, seed: int) -> Image.Image:
    """Mauerstein der Art: vier Quader im Verband, Fugen dunkler, Kanten oben links heller."""
    dark, mid, light, _ = STONES[kind]
    rnd = random.Random(seed)
    img = Image.new("RGBA", (N, N))
    px = img.load()
    for y in range(N):
        for x in range(N):
            row = y // 8
            off = 0 if row == 0 else 8
            seam = y % 8 == 7 or (x + off) % 16 == 15
            edge = y % 8 == 0 or (x + off) % 16 == 0
            c = dark if seam else (light if edge else mid)
            px[x, y] = _noise(rnd, c, 6) + (255,)
    return img


def dart_front(kind: str) -> Image.Image:
    """Eine steinerne Fratze: Stirnwulst, zwei tiefe Augenhöhlen, die Nase, ein breiter Schlitz als Mund."""
    dark, mid, light, _ = STONES[kind]
    img = stone_block(kind, 32511)
    px = img.load()
    rnd = random.Random(32512)
    hole = tuple(max(0, c // 4) for c in dark)
    # das Gesicht: eine hellere Platte
    for y in range(2, 15):
        for x in range(2, 14):
            px[x, y] = _noise(rnd, mid, 5) + (255,)
    for x in range(2, 14):
        px[x, 2] = light + (255,)
        px[x, 14] = dark + (255,)
    for y in range(2, 15):
        px[2, y] = light + (255,)
        px[13, y] = dark + (255,)
    # zornige Brauen: schräg zur Mitte hinab
    for x, y in ((4, 5), (5, 5), (6, 6), (7, 6)):
        px[x, y] = dark + (255,)
        px[x, y - 1] = light + (255,)
    for x, y in ((8, 6), (9, 6), (10, 5), (11, 5)):
        px[x, y] = dark + (255,)
        px[x, y - 1] = light + (255,)
    # tiefe Augen, schräg
    for x, y in ((4, 7), (5, 7), (6, 7), (5, 8), (6, 8)):
        px[x, y] = hole + (255,)
    for x, y in ((9, 7), (10, 7), (11, 7), (9, 8), (10, 8)):
        px[x, y] = hole + (255,)
    # Nüstern
    px[7, 9] = dark + (255,)
    px[8, 9] = dark + (255,)
    px[7, 8] = light + (255,)
    # der Mund: ein Schlitz (aus ihm fliegen die Pfeile), oben Zähne
    for x in range(3, 13):
        px[x, 11] = hole + (255,)
        px[x, 12] = dark + (255,)
        px[x, 10] = (light if x % 2 == 0 else hole) + (255,)
    # ein Riss
    for x, y in ((12, 3), (11, 4), (12, 5)):
        px[x, y] = dark + (255,)
    return img


def vent_top(kind: str) -> Image.Image:
    """Oben auf der Düse: eine Scheibe aus dunklem Eisen mit Schlitzen, aus denen es glimmt; ringsum der Stein der Art."""
    _, _, _, glow = STONES[kind]
    img = stone_block(kind, 32521)
    px = img.load()
    rnd = random.Random(32522)
    iron_dark = (34, 32, 36)
    iron = (70, 68, 74)
    iron_light = (110, 108, 116)
    for y in range(N):
        for x in range(N):
            r = math.hypot(x - 7.5, y - 7.5)
            if r <= 6.6:
                c = iron
                if r > 5.6:
                    c = iron_dark if (x + y) % 2 else iron
                elif x - 7.5 + y - 7.5 < -6:
                    c = iron_light
                px[x, y] = _noise(rnd, c, 4) + (255,)
    # die Schlitze: vier waagrechte, darin das Glimmen
    for sy in (4, 6, 9, 11):
        half = int(math.sqrt(max(0.0, 5.2 ** 2 - (sy - 7.5) ** 2)))
        for x in range(8 - half, 8 + half):
            mix = 0.55 if x in (8 - half, 7 + half) else 0.85
            px[x, sy] = tuple(int(iron_dark[k] * (1 - mix) + glow[k] * mix) for k in range(3)) + (255,)
    # Nieten
    for (rx, ry) in ((2, 2), (13, 2), (2, 13), (13, 13)):
        px[rx, ry] = iron_light + (255,)
    return img


def spikes_plate() -> Image.Image:
    """Die Lochplatte: dunkles Eisen mit Rand und Nieten, neun Löcher (wo die Stacheln sitzen)."""
    rnd = random.Random(32531)
    img = Image.new("RGBA", (N, N))
    px = img.load()
    for y in range(N):
        for x in range(N):
            c = (62, 58, 60)
            if x in (0, 15) or y in (0, 15):
                c = (40, 37, 40)
            elif x == 1 or y == 1:
                c = (88, 84, 88)
            px[x, y] = _noise(rnd, c, 5) + (255,)
    for cx in (3, 8, 13):
        for cy in (3, 8, 13):
            for dx in (-1, 0):
                for dy in (-1, 0):
                    px[cx + dx, cy + dy] = (14, 12, 14, 255)
            px[cx, cy - 1] = (96, 92, 96, 255)
    # Rost
    for _ in range(10):
        x, y = rnd.randrange(2, 14), rnd.randrange(2, 14)
        if px[x, y][0] > 30:
            px[x, y] = (104, 62, 40, 255)
    return img


def spike_metal() -> Image.Image:
    """Der Stahl der Stacheln: unten dunkel, zu den Spitzen hin hell, ein paar rote Flecken an den Spitzen."""
    rnd = random.Random(32541)
    img = Image.new("RGBA", (N, N))
    px = img.load()
    for y in range(N):
        for x in range(N):
            t = 1.0 - y / 15.0
            base = (int(70 + 120 * t), int(70 + 118 * t), int(76 + 120 * t))
            if x % 2 == 1:
                base = tuple(int(c * 0.82) for c in base)
            px[x, y] = _noise(rnd, base, 5) + (255,)
    for _ in range(6):
        x, y = rnd.randrange(0, 16), rnd.randrange(0, 4)
        px[x, y] = (128, 22, 20, 255)
    return img


def build(put: Callable[[str, Image.Image], None]) -> None:
    for kind in ("crypt", "forge", "ice", "sunken", "tomb", "nest", "fungal", "clockwork"):
        put(f"block/dungeon_gate_{kind}", gate(kind))
        put(f"block/dungeon_dart_trap_{kind}_front", dart_front(kind))
        put(f"block/dungeon_dart_trap_{kind}_side", stone_block(kind, 32501))
        put(f"block/dungeon_vent_{kind}", vent_top(kind))
    put("block/dungeon_exit", gate("exit"))
    put("block/dungeon_spikes_plate", spikes_plate())
    put("block/dungeon_spikes", spike_metal())
    put("item/dungeon_gate", icon("crypt"))
    put("item/dungeon_exit", icon("exit"))


def preview(path: str) -> None:
    """Je Schlund drei Bilder der Folge (3×3 gekachelt) und die beiden Gegenstände, achtfach vergrößert."""
    tiles = []
    for kind in ("crypt", "forge", "ice", "sunken", "tomb", "nest", "fungal", "clockwork", "exit"):
        sheet = gate(kind)
        row = []
        for f in (0, 10, 20):
            frame = sheet.crop((0, f * N, N, (f + 1) * N))
            big = Image.new("RGBA", (N * 3, N * 3))
            for i in range(3):
                for j in range(3):
                    big.paste(frame, (i * N, j * N))
            row.append(big.resize((N * 3 * 4, N * 3 * 4), Image.NEAREST))
        tiles.append(row)
    w = N * 3 * 4
    out = Image.new("RGBA", (w * 3 + 40 + 2 * N * 8, w * len(tiles) + 45), (40, 40, 48, 255))
    for r, row in enumerate(tiles):
        for c, img in enumerate(row):
            out.paste(img, (10 + c * (w + 5), 10 + r * (w + 5)), img)
    for k, kind in enumerate(("crypt", "exit")):
        ic = icon(kind).resize((N * 8, N * 8), Image.NEAREST)
        out.paste(ic, (w * 3 + 30, 10 + k * (N * 8 + 10)), ic)
    out.save(path)


if __name__ == "__main__":
    preview(sys.argv[1] if len(sys.argv) > 1 else "dungeon_preview.png")

#!/usr/bin/env python3
"""
Die Bilder zum Start der Welt (seit 1.0 Beta 17): die Frage „allein oder gemeinsam“ und der Warteraum.

  textures/gui/start/alone.png      168×78   Morgen über dem Land: der Weg zur Burg, ein Drache vor der Sonne; rechts der Hügel, auf dem man steht
  textures/gui/start/together.png   168×78   Nacht im Lager: Zelte, Banner, Wald und Mond; in der Mitte der Platz fürs Feuer
  textures/gui/start/lobby.png      384×102  dasselbe Lager breit, hinten die erleuchtete Burg
  textures/gui/start/fire.png       208×30   acht Bilder Flammen (je 26×30), unten Steine und Scheite
  textures/gui/sprites/lobby/       Kästchen (leer, mit Häkchen), Häkchen, Sanduhr

Alles Pixelkunst in GUI-Pixeln: wenige Farbstufen, geordnetes Rastern statt weicher Verläufe, Licht vom Feuer bzw. von der Sonne.
Die Figuren stellt das Spiel selbst davor (client/group/LobbyFigure).

Aufruf: python3 tools/start_screens.py [Ordner für eine Vorschau]
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/kingdomsatwar/textures/gui"
BAYER = np.array([[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]], dtype=float) / 16.0 + 1.0 / 32.0


def rgb(h: str) -> np.ndarray:
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], dtype=float)


def bayer(w: int, h: int) -> np.ndarray:
    return np.tile(BAYER, (h // 4 + 1, w // 4 + 1))[:h, :w]


class Canvas:
    """Ein Bild aus Farben (0 bis 255, Fließkomma), auf das in Schichten gemalt wird."""

    def __init__(self, w: int, h: int):
        self.w, self.h = w, h
        self.c = np.zeros((h, w, 3))
        self.y, self.x = np.mgrid[0:h, 0:w].astype(float)

    def gradient(self, stops: list[tuple[float, str]], steps: int = 34) -> None:
        """Senkrechter Verlauf in {steps} Stufen, dazwischen sacht gerastert."""
        t = self.y / (self.h - 1) * steps + (bayer(self.w, self.h) - 0.5) * 0.8
        t = np.clip(np.round(t), 0, steps) / steps
        at = [s for s, _ in stops]
        colors = np.array([rgb(c) for _, c in stops])
        for i in range(3):
            self.c[..., i] = np.interp(t, at, colors[:, i])

    def glow(self, cx: float, cy: float, rx: float, ry: float, color: str, strength: float, steps: int = 9, mask=None) -> None:
        """Ein Lichtschein, in Stufen gerastert, addiert."""
        d = np.sqrt(((self.x - cx) / rx) ** 2 + ((self.y - cy) / ry) ** 2)
        k = np.clip(1.0 - d, 0.0, 1.0) ** 1.5
        steps = steps * 2
        k = np.clip(np.floor(k * steps + 0.5 + (bayer(self.w, self.h) - 0.5) * 0.8), 0, steps) / steps
        if mask is not None:
            k = k * mask
        self.c += rgb(color) * (k * strength)[..., None]

    def put(self, x: int, y: int, color, a: float = 1.0) -> None:
        if 0 <= x < self.w and 0 <= y < self.h:
            c = rgb(color) if isinstance(color, str) else color
            self.c[y, x] = self.c[y, x] * (1 - a) + c * a

    def rect(self, x: int, y: int, w: int, h: int, color, a: float = 1.0) -> None:
        for j in range(int(y), int(y + h)):
            for i in range(int(x), int(x + w)):
                self.put(i, j, color, a)

    def image(self) -> Image.Image:
        return Image.fromarray(np.clip(self.c, 0, 255).astype(np.uint8), "RGB").convert("RGBA")


def noise(n: int, seed: int, scale: float, octaves: int = 4) -> np.ndarray:
    """Eindimensionales Rauschen (−1 bis 1) für Bergkämme."""
    rng = np.random.default_rng(seed)
    out = np.zeros(n)
    amp, total = 1.0, 0.0
    for _ in range(octaves):
        knots = rng.uniform(-1, 1, int(n / scale) + 4)
        p = np.arange(n) / scale
        i = p.astype(int)
        f = p - i
        f = f * f * (3 - 2 * f)
        out += amp * (knots[i] * (1 - f) + knots[i + 1] * f)
        total += amp
        amp *= 0.5
        scale = max(1.5, scale / 2.1)
    return out / total


def patches(w: int, h: int, seed: int, sx: float, sy: float) -> np.ndarray:
    """Zweidimensionales Rauschen (0 bis 1) aus weichen Flecken – für Hänge und Wiesen, ruhiger als einzelne Punkte."""
    rng = np.random.default_rng(seed)
    out = np.zeros((h, w))
    total = 0.0
    for amp in (1.0, 0.55):
        knots = rng.random((int(h / sy) + 3, int(w / sx) + 3))
        py, px = np.arange(h) / sy, np.arange(w) / sx
        iy, ix = py.astype(int), px.astype(int)
        fy, fx = (py - iy)[:, None], (px - ix)[None, :]
        fy, fx = fy * fy * (3 - 2 * fy), fx * fx * (3 - 2 * fx)
        a, b = knots[np.ix_(iy, ix)], knots[np.ix_(iy, ix + 1)]
        c, d = knots[np.ix_(iy + 1, ix)], knots[np.ix_(iy + 1, ix + 1)]
        out += amp * ((a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy)
        total += amp
        sx, sy = max(1.6, sx / 2.3), max(1.4, sy / 2.3)
    return out / total


def mountains(cv: Canvas, base: float, amp: float, seed: int, scale: float, dark: str, light: str, sun: int, snow: str | None = None) -> np.ndarray:
    """Ein Bergkamm in vier Tönen; die der Sonne ({sun}: −1 links, 1 rechts) zugewandten Hänge heller. Gibt seine Höhe je Spalte zurück."""
    top = base - amp * (0.5 + 0.5 * noise(cv.w, seed, scale))
    d, l = rgb(dark), rgb(light)
    slope = np.gradient(np.convolve(np.pad(top, 2, mode="edge"), np.ones(5) / 5, mode="valid"))
    b = bayer(cv.w, cv.h)
    rock = patches(cv.w, cv.h, seed + 100, 7.0, 4.0)
    for x in range(cv.w):
        for y in range(max(0, int(round(top[x]))), cv.h):
            deep = (y - top[x]) / max(1.0, cv.h - top[x])
            lit = 0.52 + 0.42 * np.clip(slope[x] * sun * 1.8, -1, 1) + 0.75 * (rock[y, x] - 0.5) - 0.65 * deep
            k = np.clip(math.floor(lit * 4 + (b[y, x] - 0.5) * 0.7 + 0.5), 0, 4) / 4
            cv.c[y, x] = d * (1 - k) + l * k
            if snow and y - top[x] < 1.4 + 3.2 * rock[y, x] and top[x] < base - amp * 0.62:
                cv.c[y, x] = rgb(snow) * (1.0 if slope[x] * sun > -0.1 else 0.86)
    return top


def pine(cv: Canvas, x: int, ground: int, size: int, dark: str, edge: str, side: int) -> None:
    """Eine Tanne; {edge} am Rand, der dem Licht zugewandt ist ({side}: −1 links, 1 rechts, 0 keiner)."""
    d, e = rgb(dark), rgb(edge)
    for j in range(size):
        y = ground - size + j
        tier = (j % max(3, size // 4)) / max(3, size // 4)
        half = (j / size) * size * 0.30 * (0.62 + 0.5 * tier)
        for i in range(-int(round(half)), int(round(half)) + 1):
            rim = side != 0 and (i * side >= round(half) - 0.5) and half >= 1
            cv.put(x + i, y, e if rim else d)
    cv.rect(x, ground, 1, 2, "#120c12")


def castle(cv: Canvas, x: int, y: int, body: str, light: str, window: str, s: int = 1, seed: int = 3) -> None:
    """Eine Burg auf ihrem Fels: {x}, {y} ist die Mitte ihres Fußes. {s}: Größe (1 oder 2)."""
    rng = np.random.default_rng(seed)

    def tower(cx: int, w: int, h: int, roof: int, flag: bool) -> None:
        cx, w, h = x + cx * s, w * s, h * s
        left = cx - w // 2
        cv.rect(left, y - h, w, h, body)
        cv.rect(left, y - h, max(1, s), h, light)                          # die helle Kante
        if roof:
            r = roof * s
            for j in range(r):
                half = (j + 1) * (w / 2 + s) / r
                for i in range(-int(round(half)), int(round(half)) + (w % 2)):
                    cv.put(cx + i, y - h - r + j, rgb(light) if i < -half * 0.35 else rgb(body) * 0.82)
            if flag:
                cv.rect(cx, y - h - r - 4 * s, 1, 4 * s, light)
                cv.rect(cx + 1, y - h - r - 4 * s, 3 * s, 2 * s, "#b8323c")
        else:
            for i in range(0, w, 2 * s):                                   # Zinnen
                cv.rect(left + i, y - h - s, s, s, body)
        for _ in range(max(1, h // (7 * s))):
            wx, wy = left + int(rng.integers(1, max(2, w - 1))), y - h + int(rng.integers(2, max(3, h - 2)))
            cv.rect(wx, wy, 1, s if s > 1 else 1, window)

    cv.rect(x - 15 * s, y - 7 * s, 30 * s, 7 * s, body)                    # die Mauer
    for i in range(-15 * s, 15 * s, 2 * s):
        cv.rect(x + i, y - 8 * s, s, s, body)
    cv.rect(x - 15 * s, y - 7 * s, 30 * s, 1, light, 0.6)
    tower(-14, 5, 12, 5, False)
    tower(14, 5, 13, 5, True)
    tower(-6, 6, 17, 0, False)
    tower(6, 5, 15, 6, False)
    tower(0, 7, 23, 8, True)
    cv.rect(x - 1 * s, y - 4 * s, 3 * s, 4 * s, "#0c0710")                 # das Tor, von innen hell
    cv.rect(x, y - 3 * s, 1 * s, 3 * s, window, 0.8)


DRAGON = """
..........................
.oo...................oo..
..ooo...............ooo...
...oooo...........oooo....
....ooooo..o....ooooo.....
.....ooooooooo.oooooo.....
......ooooooooooooooo.....
.......oooooooooooo.......
..........ooooooo.........
...o.....ooooooo..........
....ooooooo...o...........
......ooo.................
"""


def stamp(cv: Canvas, art: str, x: int, y: int, color, a: float = 1.0) -> None:
    for j, line in enumerate(art.strip("\n").split("\n")):
        for i, ch in enumerate(line):
            if ch == "o":
                cv.put(x + i, y + j, color, a)


def stars(cv: Canvas, count: int, seed: int, below: float, keep_out=()) -> None:
    rng = np.random.default_rng(seed)
    for _ in range(count):
        x, y = int(rng.integers(0, cv.w)), int((rng.random() ** 1.4) * below)
        if any(math.hypot(x - cx, y - cy) < r for cx, cy, r in keep_out):
            continue
        k = rng.random()
        cv.put(x, y, "#ffffff" if k > 0.86 else "#d9cdf5" if k > 0.45 else "#8c7cc0", 0.95 if k > 0.45 else 0.75)
        if k > 0.955:                                                      # ein paar große funkeln
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                cv.put(x + dx, y + dy, "#a99ade", 0.7)


def moon(cv: Canvas, cx: int, cy: int, r: int) -> None:
    cv.glow(cx, cy, r * 6.0, r * 5.0, "#8a7ad0", 0.45, 8)
    for y in range(cy - r, cy + r + 1):
        for x in range(cx - r, cx + r + 1):
            d = math.hypot(x - cx, y - cy)
            if d <= r + 0.2:
                shade = (x - cx) * 0.5 + (y - cy) * 0.7
                cv.put(x, y, "#fff6dc" if shade < r * 0.25 else "#e9dcc6")
    for dx, dy, s in ((-2, -1, 2), (2, 2, 2), (1, -3, 1), (-3, 3, 1)):     # Krater
        cv.rect(cx + dx, cy + dy, s, max(1, s - 1), "#d3c2b4")


def cloud(cv: Canvas, x: int, y: int, w: int, top: str, low: str) -> None:
    for i in range(w):
        t = i / (w - 1)
        h = 1 + int(round(2.2 * math.sin(t * math.pi) + 0.9 * math.sin(t * 13.0 + x)))
        for j in range(max(1, h)):
            cv.put(x + i, y - j, top if j == h - 1 else low, 0.9)


def tent(cv: Canvas, cx: int, ground: int, half: int, tall: int, cloth: tuple[str, str, str], light: int) -> None:
    """Ein Spitzzelt mit Stoffbahnen; {light}: von welcher Seite das Feuer scheint (−1 links, 1 rechts)."""
    dark, mid, bright = (rgb(c) for c in cloth)
    for j in range(tall):
        y = ground - tall + j
        w = half * (j / tall) ** 0.86 + 0.6
        for i in range(-int(round(w)), int(round(w)) + 1):
            t = i / max(1.0, w)
            lit = t * light
            c = bright if lit > 0.35 else mid if lit > -0.25 else dark
            if int((t + 1) * 3.5) % 2 == 0:                                # Bahnen
                c = c * 0.84
            if j > tall - 2:
                c = c * 0.7
            cv.put(cx + i, y, c)
    # der offene Eingang, innen warmes Licht
    for j in range(int(tall * 0.55)):
        y = ground - 1 - j
        w = (tall * 0.55 - j) * half / tall * 0.62
        off = int(round(light * half * 0.22))
        for i in range(-int(round(w)), int(round(w)) + 1):
            cv.put(cx + off + i, y, "#f0a040" if abs(i) < w * 0.45 and j < tall * 0.3 else "#5a2a18")
    cv.rect(cx, ground - tall - 4, 1, 5, "#6a4a2a")                        # Stange und Wimpel
    cv.rect(cx + 1, ground - tall - 4, 4, 2, "#c8363e")
    cv.put(cx + 5, ground - tall - 4, "#c8363e")


def banner(cv: Canvas, x: int, ground: int, tall: int, cloth: str, trim: str, light: int) -> None:
    cv.rect(x, ground - tall, 1, tall, "#7a5630")
    cv.rect(x - 4, ground - tall, 9, 1, "#8a6438")
    c, t = rgb(cloth), rgb(trim)
    for j in range(int(tall * 0.55)):
        for i in range(-3, 4):
            if j > tall * 0.55 - 3 and abs(i) > 3 - (j - tall * 0.55 + 3) * 1.2 and abs(i) < 1:
                continue
            shade = 1.12 if i * light > 0 else 0.8
            cv.put(x + i, ground - tall + 1 + j, (t if abs(i) == 3 or j == 0 else c) * shade)
    for dy, row in enumerate(("o.o.o", "ooooo", ".ooo.")):                 # eine kleine goldene Krone
        for dx, ch in enumerate(row):
            if ch == "o":
                cv.put(x - 2 + dx, ground - tall + 4 + dy, t * 1.12)


def ground(cv: Canvas, top: np.ndarray, dark: str, mid: str, light: str, seed: int, fire: tuple[float, float] | None, reach: float = 70.0) -> np.ndarray:
    """Wiese mit Halmen; {fire}: Mitte des Feuers – dorthin wird sie wärmer und heller. Gibt die Maske des Bodens zurück."""
    rng = np.random.default_rng(seed)
    d, m, l = rgb(dark), rgb(mid), rgb(light)
    mask = np.zeros((cv.h, cv.w))
    b = bayer(cv.w, cv.h)
    grain = rng.random((cv.h, cv.w))
    turf = patches(cv.w, cv.h, seed + 200, 11.0, 3.2)
    for x in range(cv.w):
        for y in range(max(0, int(round(top[x]))), cv.h):
            mask[y, x] = 1.0
            deep = y - top[x]
            k = np.clip(math.floor((0.95 - deep * 0.022 + (turf[y, x] - 0.5) * 1.3) * 3 + (b[y, x] - 0.5) * 0.5), 0, 3) / 3
            c = d * (1 - k) + m * k
            if grain[y, x] > 0.975:                                        # hier und da ein heller Halm
                c = m * 0.45 + l * 0.55
            if deep < 1.0:
                c = l
            cv.c[y, x] = c
        if grain[0, x] > 0.55:                                             # Halme am Rand
            for j in range(1 + int(grain[1, x] * 2.4)):
                cv.put(x, int(round(top[x])) - 1 - j, l if j == 0 else m)
    if fire:
        d2 = np.sqrt(((cv.x - fire[0]) / reach) ** 2 + ((cv.y - fire[1]) / (reach * 0.42)) ** 2)
        k = np.clip(1.0 - d2, 0, 1) ** 1.25
        k = np.clip(np.floor(k * 14 + 0.5 + (b - 0.5) * 0.8), 0, 14) / 14 * mask
        warm = rgb("#ffa24a")
        cv.c = cv.c * (1 + 0.9 * k[..., None]) + warm * (0.33 * k)[..., None]
    return mask


def vignette(cv: Canvas, strength: float) -> None:
    dx = (cv.x - cv.w / 2) / (cv.w / 2)
    dy = (cv.y - cv.h / 2) / (cv.h / 2)
    k = np.clip((np.abs(dx) ** 3 + np.abs(dy) ** 4 * 0.5), 0, 1)
    k = np.floor(k * 8 + bayer(cv.w, cv.h)) / 8
    cv.c *= (1 - strength * np.clip(k, 0, 1))[..., None]


# =====================================================================================================================
# Die Bilder
# =====================================================================================================================

def alone() -> Image.Image:
    cv = Canvas(168, 78)
    cv.gradient([(0.0, "#27316e"), (0.25, "#4c4d96"), (0.46, "#9a6aa4"), (0.62, "#e69a7c"), (0.76, "#ffcf86"), (1.0, "#ffe9b4")])
    sun = (52, 45)
    cv.glow(sun[0], sun[1], 74, 46, "#ffb45a", 0.55, 12)
    for y in range(78):                                                    # die Sonnenscheibe
        for x in range(168):
            if math.hypot(x - sun[0], y - sun[1]) < 8.3:
                cv.put(x, y, "#fff8d8")
    # Strahlen
    angle = np.arctan2(cv.y - sun[1], cv.x - sun[0])
    dist = np.hypot(cv.x - sun[0], cv.y - sun[1])
    rays = (np.sin(angle * 14.0) > 0.35) & (dist > 10) & (cv.y < sun[1] + 4)
    k = np.clip(1 - dist / 96, 0, 1) * rays
    k = np.floor(k * 5 + bayer(168, 78)) / 5
    cv.c += rgb("#ffcf8a") * (k * 0.16)[..., None]
    for x, y, w in ((60, 7, 34), (124, 22, 34), (4, 29, 22), (142, 11, 22)):
        cloud(cv, x, y, w, "#ffd9b0", "#d58fa0")
    mountains(cv, 58, 20, 11, 30, "#7d6a9e", "#c99aac", -1, "#ffe6cc")
    top = mountains(cv, 64, 15, 5, 24, "#51487e", "#8b6c98", -1)
    # die Burg auf ihrem Felsen vor der Sonne
    rock = patches(168, 78, 41, 6.0, 3.0)
    for x in range(58, 106):
        h = 14 - abs(x - 82) * 0.55 + 1.6 * math.sin(x * 1.7)
        for y in range(int(56 - max(0, h) * 0.7), 72):
            lit = rock[y, x] + (82 - x) * 0.012                            # links scheint die Sonne darauf
            cv.put(x, y, "#7a5f86" if lit > 0.72 else "#544672" if lit > 0.5 else "#3c3460")
    castle(cv, 82, 48, "#3a3058", "#c98f86", "#ffe08a", 1, 4)
    stamp(cv, DRAGON, 13, 7, "#2c1c40")
    stamp(cv, DRAGON.replace("ooo", "oo.", 40), 13, 6, "#ffb98a", 0.28)
    # Hügel im Mittelgrund mit dem Weg
    rng = np.random.default_rng(8)
    hill = 66 + 3.0 * np.sin(np.arange(168) * 0.045 + 0.6) + noise(168, 4, 14) * 1.5
    ground(cv, hill, "#2f3f45", "#46614f", "#8fa463", 3, None)
    for y in range(58, 78):                                                # der Weg windet sich zur Burg
        cx = 86 + 17 * math.sin((y - 58) * 0.33) * (y - 56) / 20
        w = 0.8 + (y - 58) * 0.26
        for x in range(int(cx - w), int(cx + w) + 1):
            if y > hill[min(167, max(0, x))]:
                cv.put(x, y, "#d8b184" if rng.random() > 0.3 else "#b98d6a")
    for x, s in ((8, 13), (15, 17), (23, 12), (150, 12), (157, 16), (164, 13)):
        pine(cv, x, int(hill[x]) + 2, s, "#26323f", "#c98f6a", 1 if x < 50 else -1)
    # vorn der Hügel, auf dem man steht
    x = np.arange(168)
    front = 80 - 13.0 * np.exp(-((x - 112) / 30.0) ** 2) + noise(168, 9, 9) * 0.8
    ground(cv, front, "#1d2a2c", "#33503d", "#c7bf6e", 5, None)
    cv.glow(70, 60, 60, 26, "#ffb45a", 0.10, 6)
    vignette(cv, 0.35)
    return cv.image()


def camp(w: int, h: int, fire: tuple[int, int], base: float, wide: bool) -> Image.Image:
    cv = Canvas(w, h)
    cv.gradient([(0.0, "#0d0b26"), (0.3, "#1c1642"), (0.52, "#3a2560"), (0.68, "#6e3a68"), (0.8, "#a8565c"), (1.0, "#c87850")], 22)
    m = (int(w * (0.83 if wide else 0.79)), int(h * 0.2))
    stars(cv, int(w * h * 0.011), 21, h * 0.56, ((m[0], m[1], 14),))
    moon(cv, m[0], m[1], 6 if wide else 5)
    for x, y, cw in (((30, 24, 52), (150, 14, 40), (262, 30, 58)) if wide else ((6, 20, 34), (60, 10, 26), (112, 27, 30))):
        cloud(cv, x, y, cw, "#6a4c86", "#3c2a62")
    mountains(cv, base - 7, 26 if wide else 20, 14, 40 if wide else 28, "#2c2050", "#5a3e74", 1, "#a890c8")
    mountains(cv, base - 2, 16 if wide else 12, 31, 26, "#20183c", "#40305c", 1)
    if wide:
        rock = patches(w, h, 43, 6.0, 3.0)
        for x in range(76, 142):                                           # der Burgfels
            hgt = 20 - abs(x - 109) * 0.6 + 1.8 * math.sin(x * 1.3)
            for y in range(int(base - 3 - max(0, hgt) * 0.62), int(base) + 4):
                cv.put(x, y, "#3a2c56" if rock[y, x] > 0.6 else "#1f1738")
        cv.glow(109, base - 24, 52, 34, "#d87a3a", 0.20, 6)
        castle(cv, 109, int(base) - 14, "#1c1532", "#54406e", "#ffc860", 1, 6)
    else:
        cv.glow(38, base - 14, 34, 22, "#d87a3a", 0.16, 6)
        castle(cv, 38, int(base) - 6, "#1c1532", "#54406e", "#ffc860", 1, 6)
    # der Wald: hinten dicht und dunkel, zum Feuer hin mit warmem Rand
    rng = np.random.default_rng(17)
    step = 7
    for x in range(-2, w + 6, step):
        size = int(rng.integers(15, 25)) + (5 if abs(x - fire[0]) > w * 0.3 else 0)
        if abs(x - fire[0]) < w * 0.10 or (wide and 82 < x < 138 and size > 16):
            size = int(size * 0.55)
        near = max(0.0, 1.0 - abs(x - fire[0]) / (w * 0.42))
        pine(cv, x + int(rng.integers(-2, 3)), int(base) + 3, size, "#120e20", "#7a4434" if near > 0.35 else "#2c2240", 1 if x < fire[0] else -1)
    x = np.arange(w)
    meadow = base + 1.6 * np.sin(x * 0.035 + 1.0) + noise(w, 6, 16) * 1.4
    mask = ground(cv, meadow, "#151a22", "#26352e", "#4c5a38", 12, fire, 118.0 if wide else 80.0)
    if wide:
        tent(cv, 34, int(base) + 15, 25, 31, ("#3a2032", "#7c3638", "#d8704a"), 1)
        tent(cv, 350, int(base) + 15, 25, 31, ("#242a48", "#3f5078", "#c08a5e"), -1)
        tent(cv, 74, int(base) + 7, 14, 18, ("#2c2438", "#5c4a4c", "#b07a50"), 1)
        tent(cv, 306, int(base) + 7, 14, 18, ("#2c2438", "#5c4a4c", "#b07a50"), -1)
        banner(cv, 8, int(base) + 17, 40, "#7a1f34", "#e2b24a", 1)
        banner(cv, 376, int(base) + 17, 40, "#7a1f34", "#e2b24a", -1)
    else:
        tent(cv, 12, int(base) + 9, 17, 24, ("#3a2032", "#7c3638", "#d8704a"), 1)
        tent(cv, 157, int(base) + 9, 17, 24, ("#242a48", "#3f5078", "#c08a5e"), -1)
    cv.glow(fire[0], fire[1] - 6, w * 0.30, h * 0.50, "#ff8a34", 0.24, 10)
    cv.glow(fire[0], fire[1], w * 0.20, h * 0.20, "#ffb050", 0.30, 9, mask)
    vignette(cv, 0.42)
    return cv.image()


FIRE_W, FIRE_H, FIRE_N = 26, 30, 8


def fire() -> Image.Image:
    sheet = Image.new("RGBA", (FIRE_W * FIRE_N, FIRE_H), (0, 0, 0, 0))
    px = sheet.load()
    rng = np.random.default_rng(2)
    phase = rng.uniform(0, 2 * math.pi, 6)
    colors = [(0.86, (255, 252, 222)), (0.64, (255, 226, 112)), (0.42, (255, 170, 52)), (0.22, (236, 98, 30)), (0.08, (164, 44, 28))]
    stones = [(3, 26, 4, 3), (7, 27, 4, 3), (11, 27, 4, 3), (15, 27, 4, 3), (19, 26, 4, 3)]
    for f in range(FIRE_N):
        ox = f * FIRE_W
        a = 2 * math.pi * f / FIRE_N
        for y in range(0, 27):
            t = (26 - y) / 26.0                                            # 0 unten, 1 oben
            sway = (1.6 * math.sin(a + t * 5.0) + 1.1 * math.sin(2 * a + t * 9.0 + phase[0])) * t
            for x in range(FIRE_W):
                dx = x + 0.5 - 13 - sway
                # drei Zungen: eine hohe in der Mitte, zwei kleinere daneben
                heat = 0.0
                for cx, tall, wide_, ph in ((0.0, 1.0, 6.4, 0.0), (-4.6, 0.62 + 0.10 * math.sin(a + 1.3), 3.6, 1.0), (4.8, 0.66 + 0.10 * math.sin(a + 3.6), 3.5, 2.0)):
                    top = tall * (0.93 + 0.07 * math.sin(2 * a + ph * 2.1))
                    if t >= top:
                        continue
                    u = t / top
                    half = wide_ * (1 - u) ** 0.72 * (0.62 + 0.75 * math.sin(min(1.0, u * 2.6 + 0.25) * math.pi / 2)) * (1.0 - 0.3 * u)
                    if abs(dx - cx * (1 - 0.35 * u)) < half:
                        e = 1 - abs(dx - cx * (1 - 0.35 * u)) / max(0.6, half)
                        heat = max(heat, (0.35 + 0.75 * e) * (1.08 - 0.75 * u))
                heat += 0.05 * math.sin(x * 2.1 + y * 1.7 + a * 3)
                for limit, c in colors:
                    if heat > limit:
                        px[ox + x, y] = (*c, 255 if limit > 0.1 else 215)
                        break
        # Scheite und Steine
        for i, (lx, ly, lw) in enumerate(((5, 24, 16), (7, 22, 12))):
            for x in range(lx, lx + lw):
                px[ox + x, ly] = (120, 74, 40, 255) if (x + i) % 5 else (255, 168, 60, 255)
                px[ox + x, ly + 1] = (74, 42, 26, 255)
            px[ox + lx, ly] = px[ox + lx + lw - 1, ly] = (196, 142, 88, 255)
        for x, y, w, h in stones:
            for i in range(w):
                for j in range(h):
                    if (i in (0, w - 1)) and j == 0 or y + j >= FIRE_H:
                        continue
                    px[ox + x + i, y + j] = (150, 132, 126, 255) if j == 0 else (98, 84, 90, 255) if j == 1 else (58, 48, 58, 255)
    return sheet


INK = (17, 12, 20, 255)
GOLD = [(74, 47, 18, 255), (122, 82, 30, 255), (176, 128, 44, 255), (226, 178, 74, 255), (255, 224, 142, 255), (255, 246, 214, 255)]

CHECK = """
.........oo
........oao
.......oabo
oo....oabo.
oao..oabo..
obaooabo...
.obaabo....
..obbo.....
...oo......
"""
TICK = """
......oo
.....oao
oo..oabo
oaooabo.
obaabo..
.obbo...
..oo....
"""
HOURGLASS = """
cccccccc
.c.dd.c.
.c.dd.c.
..c..c..
..c..c..
.c..d.c.
.c.ddd..
cccccccc
"""


def art(img: Image.Image, text: str, legend: dict[str, tuple], x0: int = 0, y0: int = 0) -> Image.Image:
    px = img.load()
    for y, line in enumerate(text.strip("\n").split("\n")):
        for x, ch in enumerate(line):
            if ch in legend and x0 + x < img.width and y0 + y < img.height:
                px[x0 + x, y0 + y] = legend[ch]
    return img


def box(on: bool) -> Image.Image:
    img = Image.new("RGBA", (11, 11), (0, 0, 0, 0))
    px = img.load()
    for x in range(11):
        for y in range(11):
            d = min(x, y, 10 - x, 10 - y)
            if d == 0:
                px[x, y] = GOLD[4 if (x + y) < 6 else 3 if y == 0 or x == 0 else 1 if x == 10 and y == 10 else 2]
            elif d == 1:
                px[x, y] = INK
            else:
                px[x, y] = (30, 22, 44, 255) if y > 3 else (22, 16, 33, 255)
    if on:
        art(img, CHECK, {"o": (92, 44, 10, 255), "a": GOLD[5], "b": GOLD[4]}, 0, 1)
    return img


def figure(img: Image.Image, x: float, feet: float, size: float) -> None:
    """Nur für die Vorschau: ein Klotz an der Stelle, an der im Spiel eine Figur steht."""
    px = img.load()
    tall, half = int(size * 1.8), size * 0.25
    for y in range(int(feet - tall), int(feet)):
        t = (feet - y) / tall
        w = half * (0.95 if t > 0.75 else 2.0 if t > 0.38 else 0.95)
        c = (190, 140, 110, 255) if t > 0.75 else (60, 120, 150, 255) if t > 0.38 else (60, 60, 130, 255)
        for i in range(int(x - w), int(x + w)):
            if 0 <= i < img.width and 0 <= y < img.height:
                px[i, y] = c


def main() -> None:
    out = ROOT / "start"
    icons = ROOT / "sprites/lobby"
    out.mkdir(parents=True, exist_ok=True)
    icons.mkdir(parents=True, exist_ok=True)
    pictures = {"alone": alone(), "together": camp(168, 78, (84, 70), 49.0, False), "lobby": camp(384, 102, (192, 78), 58.0, True), "fire": fire()}
    for name, img in pictures.items():
        img.save(out / f"{name}.png")
    green = {"o": (20, 44, 20, 255), "a": (196, 255, 150, 255), "b": (104, 206, 92, 255)}
    art(Image.new("RGBA", (8, 8), (0, 0, 0, 0)), TICK, green).save(icons / "tick.png")
    art(Image.new("RGBA", (8, 8), (0, 0, 0, 0)), HOURGLASS, {"c": GOLD[2], "d": GOLD[4]}).save(icons / "wait.png")
    box(False).save(icons / "check.png")
    box(True).save(icons / "check_on.png")
    print(f"{len(pictures)} Bilder in {out.name}/, 4 Zeichen in {icons.name}/")

    if len(sys.argv) > 1:                                                  # Vorschau: dreifach vergrößert, mit Klötzen statt Figuren
        flames = pictures["fire"].crop((0, 0, FIRE_W, FIRE_H))
        a, t, l = pictures["alone"].copy(), pictures["together"].copy(), pictures["lobby"].copy()
        figure(a, 112, 68, 27)
        for x, y, s in ((30, 63, 22), (138, 63, 22), (112, 70, 26), (56, 70, 26)):
            figure(t, x, y, s)
        t.alpha_composite(flames, (84 - 13, 70 - 30))
        l.alpha_composite(flames, (192 - 13, 79 - 30))
        for i in range(8):
            side, step = (-1 if i % 2 == 0 else 1), i // 2
            figure(l, 192 + side * (25 + 41.75 * (step + 0.5)), 81 - step * 1.8, 29 - step * 0.8)
        sheet = Image.new("RGBA", (384 * 3, (78 + 102) * 3 + 200), (24, 18, 34, 255))
        for img, x, y in ((a, 0, 0), (t, 168 * 3 + 30, 0), (l, 0, 78 * 3 + 12)):
            sheet.alpha_composite(img.resize((img.width * 3, img.height * 3), Image.NEAREST), (x, y))
        sheet.alpha_composite(pictures["fire"].resize((208 * 4, 30 * 4), Image.NEAREST), (0, 180 * 3 + 24))
        for i, name in enumerate(("tick", "wait", "check", "check_on")):
            icon = Image.open(icons / f"{name}.png")
            sheet.alpha_composite(icon.resize((icon.width * 6, icon.height * 6), Image.NEAREST), (860 + i * 72, 180 * 3 + 40))
        folder = Path(sys.argv[1])
        folder.mkdir(parents=True, exist_ok=True)
        sheet.save(folder / "vorschau.png")


if __name__ == "__main__":
    main()

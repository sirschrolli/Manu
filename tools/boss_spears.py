#!/usr/bin/env python3
"""
Die Speere der großen Gegner, seit 1.0 Beta 17 neu gebaut (vorher glatte, einfarbige Stufen): der Speer des Schöpfers, der Glutspeer,
der Gezeitenspeer, die Sternenlanze und der Weltenspeer.

Gebaut wie die Waffenkammer (tools/armory_models.py; Quader und gebogene Stränge aus tools/monster_gear_models.py): senkrecht um
x = z = 8, der Fuß unten, die Spitze oben. Jede Klinge hat einen Umriss aus Stufen, und ihr Bild liegt über alle Stufen wie aus einem
Guss: geschliffene Ränder, eine dunkle Fuge, Facetten, Adern. Was glüht, liegt als eigene, durchbrochene Schicht darüber – so bleibt das
Metall darunter sichtbar, statt im Licht zu verschwinden.

Höhe und Mitte jedes Speers sind dieselben wie vorher: Die Haltung in der Hand (SpearHold, Held.CREATOR_SCEPTER) ändert sich nicht.

Ausgabe: src/main/java/…/datagen/SpearShapes.java, dazu je Speer textures/item/<name>_model.png und …_model_glow.png (64×64) sowie die
Kopie des Gezeitenspeers für den Hügel im Atoll. Mit --preview DATEI zeichnet das Skript die Speere, ohne Spiel und ohne etwas zu schreiben.
"""
from __future__ import annotations

import math
import sys
from pathlib import Path
from typing import Callable

sys.path.insert(0, str(Path(__file__).resolve().parent))
import item_style as st  # noqa: E402
import monster_gear_models as mg  # noqa: E402
from armory_textures import ASHWOOD, GOLD, IVORY, LEATHER, OAK, STEEL, TASSEL, h01  # noqa: E402
from monster_gear_models import Shape, _sub  # noqa: E402
from PIL import Image  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/main/java/io/github/sirschrolli/kingdomsatwar/datagen/SpearShapes.java"
TEXTURES = ROOT / "src/main/resources/assets/kingdomsatwar/textures"
SIZE = 64
PER = SIZE / 16.0            # Pixel je UV-Einheit

Px = tuple[int, int, int, int]

# =============================================================================
# Farben
# =============================================================================
SUNLIGHT = st.fixed("#a4560e", "#d4841c", "#f0ac38", "#ffcf60", "#ffe898", "#fff6d0", "#ffffff")
SAPPHIRE = st.fixed("#0a1c5a", "#143a9a", "#1f62d8", "#3f92f6", "#7cc0ff", "#bfe4ff", "#ffffff")
FEATHER = st.fixed("#6d6a8a", "#9a98b6", "#bfbdd4", "#d9d8e8", "#ebebf5", "#f7f7fc", "#ffffff")
WHITE_LEATHER = st.ramp("#d8cfc0", dark=0.34, light=0.98, cool=40)
CRUST = st.ramp("#4a2a22", dark=0.09, light=0.6, cool=20)
BLACK_IRON = st.ramp("#4a4650", dark=0.1, light=0.76, cool=260)
EMBER = st.fixed("#6a1606", "#a82c08", "#e04a0c", "#ff7a18", "#ffa636", "#ffd670", "#fff6cc")
CHAR_LEATHER = st.ramp("#54302a", dark=0.1, light=0.72, cool=20)
DRIFTWOOD = st.ramp("#a08c72", dark=0.24, light=0.9, cool=40)
KELP = st.ramp("#2f6a48", dark=0.12, light=0.8, cool=190)
TIDE = st.fixed("#0a2f3c", "#0f4a58", "#15707a", "#1f9a9c", "#48c4bc", "#92e6da", "#e6fffa")
PEARL = st.fixed("#8a7a9a", "#b8a8c4", "#d8cce0", "#ecdff0", "#f8eef6", "#fff8f4", "#ffffff")
AQUA_GLOW = st.fixed("#0a5a6a", "#1290a0", "#24c0cc", "#5ce6e6", "#a0fbf4", "#d6fffb", "#ffffff")
ENAMEL = st.ramp("#dcdfea", dark=0.36, light=0.99, cool=270)
NIGHT = st.fixed("#0a0d2c", "#141a4c", "#1f2a72", "#30409c", "#5064c4", "#8496e4", "#c8d4ff")
STARSTEEL = st.fixed("#16308a", "#2a5cc4", "#4a8ae8", "#7ab6fa", "#aed8ff", "#dcf0ff", "#ffffff")
VIOLET_LEATHER = st.ramp("#5a3a8a", dark=0.14, light=0.8, cool=280)
CHAOS = st.ramp("#3a2a48", dark=0.09, light=0.62, cool=290)
CHAOS_GLOW = st.fixed("#5a1a0a", "#a8380e", "#ea6214", "#ff9430", "#ffc060", "#ffe6a8", "#fffbe8")
BONE = st.ramp("#d8cbae", dark=0.3, light=0.98, warm=80, chroma_light=0.5)
AMETHYST = st.fixed("#3a1a6a", "#5c30a0", "#8250d0", "#a878f0", "#c8a4ff", "#e6d2ff", "#ffffff")
FROSTWOOD = st.ramp("#4a5f86", dark=0.12, light=0.82, cool=250)
SILVER = st.ramp("#b9c4d4", dark=0.26, light=0.99, cool=250, chroma_dark=1.3)
SNOW = st.fixed("#8fb0d0", "#b4cfe6", "#cfe2f2", "#e2eff9", "#f0f8fd", "#fafdff", "#ffffff")
ICE = st.fixed("#1f5a92", "#3a86c4", "#5fb0e2", "#8fd2f4", "#bce8fb", "#e2f8ff", "#ffffff")
ICE_GLOW = st.fixed("#1668a8", "#2c96da", "#54c0f6", "#8adcff", "#b8eeff", "#e0faff", "#ffffff")


def lv(ramp, level: float) -> Px:
    return ramp[max(0, min(len(ramp) - 1, int(math.floor(level + 0.5))))]


# =============================================================================
# Malen
# =============================================================================

Painter = Callable[[int, int, int, int], Px | None]


class Atlas:
    """Ein Atlas (64×64) samt Leuchtebene; die Bereiche in Pixeln (x0, y0, x1, y1)."""

    def __init__(self, regions: dict[str, tuple[int, int, int, int]]):
        self.px = regions
        self.img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
        self.glow = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
        used = [[None] * SIZE for _ in range(SIZE)]
        for name, (x0, y0, x1, y1) in regions.items():
            for y in range(y0, y1):
                for x in range(x0, x1):
                    if used[y][x] is not None:
                        raise ValueError(f"Bereiche überschneiden sich: {name} und {used[y][x]} bei {x},{y}")
                    used[y][x] = name

    def uv(self) -> dict[str, tuple[float, float, float, float]]:
        return {k: tuple(v / PER for v in box) for k, box in self.px.items()}

    def paint(self, name: str, f: Painter, glow: bool = False) -> None:
        x0, y0, x1, y1 = self.px[name]
        w, h = x1 - x0, y1 - y0
        target = (self.glow if glow else self.img).load()
        for y in range(h):
            for x in range(w):
                c = f(x, y, w, h)
                if c is not None:
                    target[x0 + x, y0 + y] = c


def bevel(ramp, base: float = 4.0, pattern: Painter | None = None) -> Painter:
    """Ein gegossenes Metallstück: oben und links eine helle Kante, unten und rechts eine dunkle; innen das Muster."""
    def f(x, y, w, h):
        if y == 0:
            return lv(ramp, base + 2)
        if y == h - 1:
            return lv(ramp, base - 3)
        if x == 0:
            return lv(ramp, base + 1)
        if x == w - 1:
            return lv(ramp, base - 2)
        c = pattern(x - 1, y - 1, w - 2, h - 2) if pattern else None
        return c if c is not None else lv(ramp, base - (0.6 if (x + y) % 3 == 0 else 0))
    return f


def lid(ramp, base: float = 4.0) -> Painter:
    """Deckel: rundum ein heller, innen ein dunkler Ring, in der Mitte ein Knopf."""
    def f(x, y, w, h):
        d = min(x, y, w - 1 - x, h - 1 - y)
        if d == 0:
            return lv(ramp, base + (1.4 if x == 0 or y == 0 else -1.4))
        return lv(ramp, base - 2 if d == 1 else base + 1)
    return f


def leather(ramp, wire=None) -> Painter:
    """Schräg gewickelte Riemen: jeder mit heller Oberkante und dunkler Fuge; {wire}: dazwischen ein Draht."""
    def f(x, y, w, h):
        k = (y + x) % 5
        side = 0.6 if x == 0 else (-1.0 if x == w - 1 else 0.0)
        if k == 0:
            return lv(wire, 5 + side) if wire else lv(ramp, 1)
        if k == 1:
            return lv(ramp, 1 if wire else 5.4 + side)
        if k == 2:
            return lv(ramp, 5.0 + side)
        if k == 3:
            return lv(ramp, 4.0 + side)
        return lv(ramp, 2.6 + side)
    return f


def grain(ramp, seed: int, knots: int = 0) -> Painter:
    """Holz: Längsfasern in Bündeln, Risse, dazu {knots} Astlöcher."""
    def f(x, y, w, h):
        level = (5.0, 4.2, 2.8, 2.4)[min(3, int(x * 4 / w))]
        if h01(x, (y + int(h01(x, 7, seed) * 5)) // 5, seed) < 0.34:
            level -= 1.3
        elif h01(x, y // 3, seed + 3) < 0.2:
            level += 0.9
        for k in range(knots):
            ky = int((k + 0.35 + 0.3 * h01(k, 5, seed)) * h / knots)
            if x == w // 2 and y == ky:
                return lv(ramp, 0.6)
            if abs(y - ky) <= 1 and abs(x - w // 2) <= 1:
                level -= 1.2 if y > ky else -0.8
        return lv(ramp, level)
    return f


def facets(ramp, base: float = 3.4) -> Painter:
    """Ein geschliffener Stein: Tafel in der Mitte, vier Facetten, ein Glanzlicht oben links."""
    def f(x, y, w, h):
        dx = (x + 0.5) / w * 2 - 1
        dy = (y + 0.5) / h * 2 - 1
        if abs(dx) < 0.45 and abs(dy) < 0.45:
            return lv(ramp, base + (2.2 if dx < 0 and dy < 0 else 0.8))
        if abs(dy) >= abs(dx):
            return lv(ramp, base + (1.4 if dy < 0 else -2.0))
        return lv(ramp, base + (0.4 if dx < 0 else -1.2))
    return f


# =============================================================================
# Klingen aus Stufen
# =============================================================================

class Blade:
    """
    Eine Klinge aus übereinanderliegenden Stufen (y0, y1, halbe Breite, Versatz der Mitte). {@code grid} sagt zu jedem Pixel des
    Bereichs, wie weit er vom Rand weg ist (1 = Randpixel, 0 = außerhalb), damit das Bild dem Umriss folgt.
    """

    def __init__(self, rows: list[tuple[float, float, float, float]]):
        self.rows = rows
        self.x0 = min(8 + dx - hw for _, _, hw, dx in rows)
        self.x1 = max(8 + dx + hw for _, _, hw, dx in rows)
        self.y0 = min(r[0] for r in rows)
        self.y1 = max(r[1] for r in rows)

    def inside(self, x: float, y: float) -> bool:
        return any(y0 <= y < y1 and abs(x - 8 - dx) <= hw for y0, y1, hw, dx in self.rows)

    def center(self, y: float) -> tuple[float, float]:
        """(Mitte, halbe Breite) auf dieser Höhe, zwischen den Stufen weich."""
        mids = [((a + b) / 2, hw, dx) for a, b, hw, dx in self.rows]
        if y <= mids[0][0]:
            return 8 + mids[0][2], mids[0][1]
        for (ya, ha, da), (yb, hb, db) in zip(mids, mids[1:]):
            if y <= yb:
                t = (y - ya) / (yb - ya)
                return 8 + da + (db - da) * t, ha + (hb - ha) * t
        return 8 + mids[-1][2], mids[-1][1]

    def grid(self, w: int, h: int) -> list[list[int]]:
        ins = [[self.inside(*self.at(x, y, w, h)) for x in range(w)] for y in range(h)]
        dist = [[0] * w for _ in range(h)]
        for y in range(h):
            for x in range(w):
                if ins[y][x]:
                    d = 1
                    while all(0 <= x + i < w and 0 <= y + j < h and ins[y + j][x + i]
                              for i, j in ((d, 0), (-d, 0), (0, d), (0, -d))) and d < 12:
                        d += 1
                    dist[y][x] = d
        return dist

    def at(self, x: int, y: int, w: int, h: int) -> tuple[float, float]:
        return self.x0 + (x + 0.5) / w * (self.x1 - self.x0), self.y1 - (y + 0.5) / h * (self.y1 - self.y0)

    def plates(self, s: Shape, region: str, z0: float, z1: float, side: str, cap: str | None = None, glow: bool = False,
               grow: float = 0.0) -> None:
        """Die Stufen als Quader; vorn und hinten zeigt jede ihren Ausschnitt des Bereichs."""
        W, H = self.x1 - self.x0, self.y1 - self.y0
        su0, sv0, su1, sv1 = s.r(side)
        for y0, y1, hw, dx in self.rows:
            x0, x1 = 8 + dx - hw, 8 + dx + hw
            uv = _sub(s.r(region), (x0 - self.x0) / W, (self.y1 - y1) / H, (x1 - self.x0) / W, (self.y1 - y0) / H)
            strip = (su0, sv0 + (sv1 - sv0) * (self.y1 - y1) / H, su1, sv0 + (sv1 - sv0) * (self.y1 - y0) / H)
            s.box(x0 - grow, y0, z0, x1 + grow, y1, z1, uv, side=strip, cap=cap or (su0, sv0, su1, sv0 + (sv1 - sv0) * 0.04), glow=glow)

    def painter(self, f: Callable[[int, float, float, int, int], Px | None], w: int, h: int) -> Painter:
        """f(d, s, t, x, y): Randabstand in Pixeln, seitliche Lage −1 (links) … 1 (rechts), Höhe 0 (Fuß) … 1 (Spitze)."""
        dist = self.grid(w, h)

        def g(x, y, _w, _h):
            d = dist[y][x]
            mx, my = self.at(x, y, w, h)
            cx, hw = self.center(my)
            s = max(-1.0, min(1.0, (mx - cx) / max(0.2, hw)))
            return f(d, s, (my - self.y0) / (self.y1 - self.y0), x, y)
        return g

    def inset(self, by: float, top: float, bottom: float) -> "Blade":
        """Dieselbe Klinge, rundum um {by} schmaler, oben und unten gekürzt (für die Schicht aus Licht)."""
        rows = []
        for y0, y1, hw, dx in self.rows:
            a, b = max(y0, self.y0 + bottom), min(y1, self.y1 - top)
            if b - a > 0.05 and hw - by > 0.12:
                rows.append((a, b, hw - by, dx))
        return Blade(rows)


def ring(s: Shape, y: float, height: float, half: float, region: str, cap: str, glow: bool = False) -> None:
    s.box(8 - half, y, 8 - half, 8 + half, y + height, 8 + half, region, cap=cap, glow=glow)


def edge_glow(ramp) -> Painter:
    return lambda x, y, w, h: lv(ramp, 5.4 - 1.6 * y / max(1, h - 1))


# =============================================================================
# Der Speer des Schöpfers
# =============================================================================

def creator() -> tuple[Shape, Atlas]:
    """Ein Stab aus graviertem Gold mit blauen Steinen, sechs weißen Schwungfedern am Kragen und einer Klinge aus Sonnenlicht in
    goldener Fassung; um sie schwebt ein Strahlenkranz."""
    a = Atlas({
        "shaft": (0, 0, 3, 54), "shaft_side": (3, 0, 6, 54),
        "gold": (6, 0, 14, 7), "gold_top": (14, 0, 20, 6), "gem": (20, 0, 25, 6), "band": (6, 7, 14, 10),
        "grip": (6, 10, 11, 22), "feather": (12, 10, 16, 24), "feather_edge": (16, 10, 18, 24),
        "claw": (18, 10, 21, 18), "claw_edge": (21, 10, 23, 18), "ring": (6, 22, 9, 27), "ring_side": (9, 22, 12, 27),
        "ray": (18, 18, 21, 26), "ray_edge": (21, 18, 23, 26), "halo": (6, 27, 8, 32),
        "blade": (26, 0, 46, 42), "blade_edge": (46, 0, 48, 42), "core": (48, 0, 62, 40), "core_edge": (62, 0, 64, 40),
        "ridge": (24, 6, 26, 42),
    })
    s = Shape(a.uv())
    # Fuß: ein Saphir in vier goldenen Krallen
    s.box(7.4, -8.6, 7.4, 8.6, -7.0, 8.6, "gem", glow=True)
    for dx, dz, r in ((-1, -1, -14), (1, -1, 14), (-1, 1, -14), (1, 1, 14)):
        s.box(8 + dx * 0.72 - 0.2, -8.2, 8 + dz * 0.72 - 0.2, 8 + dx * 0.72 + 0.2, -6.8, 8 + dz * 0.72 + 0.2, "claw", side="claw_edge",
              rot=(0, 0, r))
    ring(s, -7.0, 1.3, 1.05, "gold", "gold_top")
    ring(s, -5.7, 0.5, 0.8, "band", "gold_top")
    # Schaft, Ringe und Griff
    s.box(7.4, -5.2, 7.4, 8.6, 14.8, 8.6, "shaft", side="shaft_side", cap="gold_top")
    for y in (-2.2, 2.6, 7.4):
        ring(s, y, 0.9, 0.86, "band", "gold_top")
    s.box(7.2, 9.2, 7.2, 8.8, 13.4, 8.8, "grip", cap="gold_top")
    ring(s, 13.4, 0.8, 0.98, "band", "gold_top")
    # Kragen mit einem Saphir vorn und hinten
    ring(s, 14.4, 2.0, 1.4, "gold", "gold_top")
    s.box(7.35, 14.7, 6.42, 8.65, 16.1, 6.62, "gem", glow=True)
    s.box(7.35, 14.7, 9.38, 8.65, 16.1, 9.58, "gem", glow=True)
    # die Schwungfedern: je Seite drei, nach außen kürzer und flacher
    for side in (-1, 1):
        for i, (angle, length) in enumerate(((30, 5.4), (50, 4.7), (71, 3.8))):
            x = 8 + side * 1.0
            y = 15.9 - i * 0.55
            depth = 0.72 - i * 0.14
            s.box(x - 0.68, y, 8 - depth / 2, x + 0.68, y + length, 8 + depth / 2, "feather", side="feather_edge", cap="feather_edge",
                  rot=(0, 0, -side * angle), pivot=(x, y, 8.0))
    # die Klinge
    ring(s, 16.4, 0.9, 1.0, "band", "gold_top")
    blade = Blade([(17.1, 18.1, 1.15, 0), (18.1, 19.1, 1.95, 0), (19.1, 20.4, 2.7, 0), (20.4, 22.0, 2.95, 0), (22.0, 23.6, 2.75, 0),
                   (23.6, 25.1, 2.4, 0), (25.1, 26.5, 1.95, 0), (26.5, 27.8, 1.5, 0), (27.8, 29.0, 1.05, 0), (29.0, 30.1, 0.62, 0),
                   (30.1, 31.0, 0.28, 0)])
    blade.plates(s, "blade", 7.7, 8.3, "blade_edge")
    core = blade.inset(0.78, 1.6, 0.9)
    core.plates(s, "core", 7.56, 8.44, "core_edge", glow=True)
    s.box(7.84, 18.2, 7.44, 8.16, 29.4, 8.56, "ridge", glow=True)
    # Widerhaken am Fuß der Klinge
    s.chain(6.2, 18.9, 118, [0, 22, 24], [1.2, 1.0, 0.8], (-0.5, -0.1), (0.5, 0.1), (0.6, 0.3), "claw", "claw_edge")
    s.chain(9.8, 18.9, -118, [0, -22, -24], [1.2, 1.0, 0.8], (-0.5, -0.1), (0.5, 0.1), (0.6, 0.3), "claw", "claw_edge")
    # der Strahlenkranz: zwölf Glieder, innen ein Lichtband, außen Strahlen
    cy, radius, n = 23.6, 4.25, 12
    seg = 2 * math.pi * radius / n
    for k in range(n):
        ang = k * 360.0 / n + 15
        c, d = math.cos(math.radians(ang)), math.sin(math.radians(ang))
        x, y = 8 + c * radius, cy + d * radius
        s.box(x - 0.36, y - seg / 2 - 0.1, 7.66, x + 0.36, y + seg / 2 + 0.1, 8.34, "ring", side="ring_side", cap="ring_side", rot=(0, 0, ang))
        x, y = 8 + c * (radius - 0.44), cy + d * (radius - 0.44)
        half = math.pi * (radius - 0.44) / n + 0.06
        s.box(x - 0.1, y - half, 7.8, x + 0.1, y + half, 8.2, "halo", rot=(0, 0, ang), glow=True)
    for ang, length in ((0, 1.7), (180, 1.7), (30, 1.0), (150, 1.0), (-30, 1.0), (-150, 1.0), (60, 1.4), (120, 1.4)):
        c, d = math.cos(math.radians(ang)), math.sin(math.radians(ang))
        s.chain(8 + c * (radius + 0.3), cy + d * (radius + 0.3), ang - 90, 0, [length * 0.55, length * 0.45], (-0.36, -0.12), (0.36, 0.12),
                (0.5, 0.24), "ray", "ray_edge")

    # --- Bilder
    def shaft(dim: float) -> Painter:
        def f(x, y, w, h):
            level = (5.2, 4.2, 2.8)[x] - dim
            k = (y - x * 2) % 11
            if k == 0:
                return lv(GOLD, 6)
            if k == 1:
                return lv(GOLD, 1)
            if k == 6 and x == 1:
                return lv(SAPPHIRE, 4)
            if k in (5, 7) and x == 1 or k == 6:
                return lv(GOLD, 1.6)
            return lv(GOLD, level)
        return f
    a.paint("shaft", shaft(0.0))
    a.paint("shaft_side", shaft(0.7))
    a.paint("gold", bevel(GOLD, 4.0, lambda x, y, w, h: lv(GOLD, 1.4) if (x + (1 if y > h // 2 else 0)) % 3 == 0 and 0 < y < h - 1
                          else lv(GOLD, 5.2) if (x + (1 if y > h // 2 else 0)) % 3 == 1 else None))
    a.paint("gold_top", lid(GOLD))
    a.paint("band", lambda x, y, w, h: lv(GOLD, 6) if y == 0 else lv(GOLD, 1.5) if y == h - 1 else lv(FEATHER, 5 if x % 4 else 1))
    a.paint("gem", facets(SAPPHIRE), glow=True)
    a.paint("grip", leather(WHITE_LEATHER, GOLD))

    def feather(x, y, w, h):
        if y < 3:
            return lv(GOLD, (6, 5, 3)[y] - (1.0 if x == w - 1 else 0))
        t = (y - 3) / (h - 4)
        if x == 2:
            return lv(FEATHER, 1.0 + (1 - t))                 # der Kiel
        barb = (y + abs(x - 2) * 2) % 4
        return lv(FEATHER, 5.6 - t * 1.4 - (1.8 if barb == 0 else 0) - (0.7 if x == w - 1 else 0))
    a.paint("feather", feather)
    a.paint("feather_edge", lambda x, y, w, h: lv(GOLD, 4) if y < 3 else lv(FEATHER, 2.2 + (y % 3 == 0)))
    a.paint("claw", lambda x, y, w, h: lv(GOLD, (5.6, 4.4, 2.4)[x] - (y / h) * 1.6 + (1 if y == 0 else 0)))
    a.paint("claw_edge", lambda x, y, w, h: lv(GOLD, 3.0 - x - (y / h)))
    a.paint("ring", lambda x, y, w, h: lv(GOLD, 6 if x == 0 else 1.2 if y == h // 2 else 4.2 if x == 1 else 2.4))
    a.paint("ring_side", lambda x, y, w, h: lv(GOLD, 3.6 - x - (1 if y == h // 2 else 0)))
    a.paint("ray", lambda x, y, w, h: lv(GOLD, (5.6, 4.6, 2.6)[x] + (0.8 if y < 2 else 0)))
    a.paint("ray_edge", lambda x, y, w, h: lv(GOLD, 2.8 - x))
    a.paint("halo", lambda x, y, w, h: lv(SUNLIGHT, 5.6 if y % 2 else 4.2), glow=True)

    def fassung(d, side, t, x, y):
        if d == 0:
            return lv(GOLD, 3)
        if d == 1:
            return lv(GOLD, 6 if side < 0.1 else 4)
        if d == 2:
            return lv(GOLD, 0.8 if y % 6 == 0 else 4.6 if side < 0 else 2.8)
        if d == 3:
            return lv(GOLD, 0.4)
        return lv(GOLD, 2.0 if (x + y) % 3 else 1.0)
    a.paint("blade", blade.painter(fassung, 20, 42))
    a.paint("blade_edge", lambda x, y, w, h: lv(GOLD, (4.4 if y % 6 else 1.4) - x * 1.4))

    def light(d, side, t, x, y):
        if d == 0:
            return None
        level = 3.3 + t * 1.6 + (0.8 if side < 0 else -0.8)
        k = (y + int(abs(side) * 7)) % 9
        if k == 0:
            level -= 2.2
        elif k == 1:
            level += 1.2
        if d == 1:
            level -= 1.4
        return lv(SUNLIGHT, level)
    a.paint("core", core.painter(light, 14, 40), glow=True)
    a.paint("core_edge", edge_glow(SUNLIGHT), glow=True)
    a.paint("ridge", lambda x, y, w, h: lv(SUNLIGHT, 6 if y % 9 < 6 else 3.6), glow=True)
    return s, a


# =============================================================================
# Der Glutspeer (Malleus)
# =============================================================================

def glut() -> tuple[Shape, Atlas]:
    """Schwarzes, gehämmertes Eisen, ein Griff aus angesengtem Leder, Widderhörner am Kragen – und eine geflammte Klinge aus erkalteter
    Lava, in deren Rissen es weiterglüht."""
    a = Atlas({
        "shaft": (0, 0, 3, 32), "shaft_side": (3, 0, 6, 32), "cracks": (6, 0, 9, 32), "wrap": (0, 32, 5, 45),
        "gold": (9, 0, 17, 5), "gold_top": (9, 5, 15, 11), "iron": (9, 11, 23, 16), "iron_top": (17, 0, 23, 5), "ember": (9, 16, 14, 21),
        "horn": (14, 16, 18, 28), "horn_edge": (18, 16, 20, 28), "rivet": (20, 16, 23, 19),
        "blade": (24, 0, 42, 40), "blade_edge": (42, 0, 44, 40), "lava": (44, 0, 62, 40), "lava_edge": (62, 0, 64, 40),
    })
    s = Shape(a.uv())
    ring(s, -4.4, 0.5, 0.55, "gold", "gold_top")
    ring(s, -3.9, 1.1, 0.95, "gold", "gold_top")
    s.box(7.28, -2.8, 7.28, 8.72, 1.6, 8.72, "wrap", cap="iron_top")
    ring(s, 1.6, 0.6, 0.86, "gold", "gold_top")
    s.box(7.42, 2.2, 7.42, 8.58, 12.4, 8.58, "shaft", side="shaft_side", cap="iron_top")
    s.box(7.38, 2.3, 7.38, 8.62, 12.3, 8.62, "cracks", glow=True)
    for y in (4.9, 8.7):
        ring(s, y, 0.8, 0.82, "gold", "gold_top")
    # das Parierstück mit Nieten und Glutstein, darüber die Widderhörner
    s.box(5.5, 12.2, 7.1, 10.5, 13.8, 8.9, "iron", cap="iron_top")
    for z0, z1 in ((6.86, 7.12), (8.88, 9.14)):
        s.box(7.25, 12.35, z0, 8.75, 13.65, z1, "ember", glow=True)
        for x in (5.8, 9.6):
            s.box(x, 12.7, z0 + 0.06, x + 0.6, 13.3, z1 - 0.06, "rivet")
    s.chain(5.9, 13.2, 62, [0, -34, -40, -38, -30], [1.1, 1.0, 0.9, 0.8, 0.7], (-0.55, -0.1), (0.55, 0.1), (1.2, 0.4), "horn", "horn_edge")
    s.chain(10.1, 13.2, -62, [0, 34, 40, 38, 30], [1.1, 1.0, 0.9, 0.8, 0.7], (-0.55, -0.1), (0.55, 0.1), (1.2, 0.4), "horn", "horn_edge")
    # die geflammte Klinge
    blade = Blade([(13.6, 14.5, 1.0, 0), (14.5, 15.4, 1.6, -0.08), (15.4, 16.5, 1.95, 0.06), (16.5, 17.6, 1.8, 0.16), (17.6, 18.7, 1.75, -0.08),
                   (18.7, 19.7, 1.5, -0.2), (19.7, 20.7, 1.25, 0.04), (20.7, 21.6, 0.95, 0.16), (21.6, 22.4, 0.62, 0.05), (22.4, 23.1, 0.36, -0.05),
                   (23.1, 23.6, 0.18, 0)])
    blade.plates(s, "blade", 7.62, 8.38, "blade_edge")
    blade.plates(s, "lava", 7.57, 8.43, "lava_edge", glow=True, grow=0.03)

    a.paint("shaft", hammered(BLACK_IRON, 3, 0.0))
    a.paint("shaft_side", hammered(BLACK_IRON, 5, 0.8))

    def cracks(x, y, w, h):
        # ein feiner, gezackter Riss, der sich den Schaft hinaufwindet
        path = int(1.5 + 1.4 * math.sin(y * 0.55) + 0.9 * math.sin(y * 1.7 + 1))
        if y % 13 in (5, 6, 7):
            return None
        return lv(EMBER, 3 + (y % 4 == 0) * 1.6) if x == max(0, min(2, path)) else None
    a.paint("cracks", cracks, glow=True)
    a.paint("wrap", leather(CHAR_LEATHER))
    a.paint("gold", bevel(GOLD, 3.8, lambda x, y, w, h: lv(GOLD, 1.2) if (x * 2 + y) % 5 == 0 else None))
    a.paint("gold_top", lid(GOLD, 3.8))

    def iron(x, y, w, h):
        if x in (1, w - 2) and y in (1, h - 2):
            return lv(GOLD, 5)
        return bevel(BLACK_IRON, 3.6, lambda i, j, k, m: lv(BLACK_IRON, 1.2) if (i + j * 2) % 6 == 0 else None)(x, y, w, h)
    a.paint("iron", iron)
    a.paint("iron_top", lid(BLACK_IRON, 3.6))
    a.paint("ember", facets(EMBER, 3.6), glow=True)
    # Hörner: Querrillen, zur Spitze hin vergoldet
    a.paint("horn", lambda x, y, w, h: lv(GOLD, (6, 5, 4, 2)[x]) if y < 3 else lv(BLACK_IRON, (5.4, 4.4, 3.4, 2.0)[x] - (2.0 if y % 2 else 0)))
    a.paint("horn_edge", lambda x, y, w, h: lv(GOLD, 3) if y < 3 else lv(BLACK_IRON, 2.8 - x - (1.2 if y % 2 else 0)))
    a.paint("rivet", facets(GOLD, 4.0))

    # Schollen aus Lava: Zellen um verstreute Punkte; auf den Grenzen glüht es
    seeds = [(h01(i, 1, 91) * 18, (i + h01(i, 2, 91)) * 40 / 17) for i in range(17)]

    def cell(x, y):
        d = sorted((math.hypot((x + 0.5 - sx) * 1.1, y + 0.5 - sy), i) for i, (sx, sy) in enumerate(seeds))
        return d[1][0] - d[0][0], d[0][1], seeds[d[0][1]]

    def crust(d, side, t, x, y):
        gap, i, (sx, sy) = cell(x, y)
        level = 3.0 + (h01(i, 3, 7) - 0.5) * 2.0
        level += 1.2 if y + 0.5 < sy - 0.6 else (-1.0 if y + 0.5 > sy + 1.0 else 0)      # jede Scholle oben im Licht
        if d == 1:
            level += 1.0
        if h01(x, y, 17) < 0.14:
            level -= 1
        return lv(CRUST, level)
    a.paint("blade", blade.painter(crust, 18, 40))
    a.paint("blade_edge", lambda x, y, w, h: lv(CRUST, 3.4 - x - (h01(x, y // 2, 5) < 0.4)))

    def lava(d, side, t, x, y):
        if d == 0:
            return None
        gap, _, _ = cell(x, y)
        if d == 1 and (side < 0 or t > 0.6):
            # die glühende Schneide (links und an der Spitze), an den Schollen unterbrochen
            return lv(EMBER, 3.0 + t * 2.4) if gap < 3.4 or t > 0.8 else None
        if gap < 1.0:
            return lv(EMBER, 5.4 - abs(side) * 2.6 + t * 0.6)
        if gap < 1.7:
            return lv(EMBER, 1.6)
        return None
    a.paint("lava", blade.painter(lava, 18, 40), glow=True)
    # an den Flanken blitzt die Glut nur in den Fugen zwischen den Schollen auf
    a.paint("lava_edge", lambda x, y, w, h: lv(EMBER, 4.8 - 2.0 * y / h) if (y + x) % 5 == 0 or y < 5 else None, glow=True)
    return s, a


def hammered(ramp, seed: int, dim: float) -> Painter:
    """Geschmiedetes Eisen: Dellen von Hammerschlägen, oben links hell, unten rechts dunkel."""
    def f(x, y, w, h):
        level = (4.8, 3.8, 2.6)[min(2, x)] - dim
        k = (y + (1 if x == 1 else 0) * 2 + int(h01(x, 1, seed) * 3)) % 5
        if k == 0:
            level += 1.4
        elif k == 3:
            level -= 1.4
        return lv(ramp, level)
    return f


# =============================================================================
# Der Gezeitenspeer (Karkinos)
# =============================================================================

def tide() -> tuple[Shape, Atlas]:
    """Ein Schaft aus gebleichtem Treibholz mit Seepocken, der Griff in Tang gewickelt, als Kragen eine goldene Muschel mit Perle – und
    eine Klinge wie eine brechende Welle: dunkles Wasser, Gischt an der Schneide."""
    a = Atlas({
        "shaft": (0, 0, 3, 34), "shaft_side": (3, 0, 6, 34), "wrap": (6, 0, 11, 13), "gold": (11, 0, 19, 5), "gold_top": (19, 0, 25, 6),
        "shell": (6, 13, 20, 22), "pearl": (20, 6, 25, 11), "barnacle": (11, 5, 14, 8), "wave": (20, 11, 25, 27), "wave_edge": (6, 22, 8, 38),
        "blade": (26, 0, 42, 40), "blade_edge": (42, 0, 44, 40), "water": (44, 0, 60, 40), "water_edge": (60, 0, 62, 40),
    })
    s = Shape(a.uv())
    ring(s, -3.6, 0.5, 0.55, "gold", "gold_top")
    ring(s, -3.1, 1.1, 0.92, "gold", "gold_top")
    s.box(7.28, -2.0, 7.28, 8.72, 2.2, 8.72, "wrap", cap="gold_top")
    s.box(7.42, 2.2, 7.42, 8.58, 13.6, 8.58, "shaft", side="shaft_side", cap="gold_top")
    for y in (5.9, 9.5):
        ring(s, y, 0.8, 0.84, "gold", "gold_top")
    for x, y, z in ((8.45, 4.2, 7.7), (7.25, 7.6, 7.9), (8.4, 11.2, 8.0), (7.7, 12.3, 7.2), (7.9, 3.4, 8.45)):
        s.box(x, y, z, x + 0.42, y + 0.5, z + 0.42, "barnacle")
    # die Muschel: drei Rippenstufen, nach oben breiter
    for y0, y1, half in ((13.0, 13.7, 1.3), (13.7, 14.4, 1.9), (14.4, 15.0, 2.25)):
        u = _sub(s.r("shell"), 0.5 - half / 4.5, (15.0 - y1) / 2.0, 0.5 + half / 4.5, (15.0 - y0) / 2.0)
        s.box(8 - half, y0, 7.1, 8 + half, y1, 8.9, u, side="gold", cap="gold_top")
    for z0, z1 in ((6.75, 7.12), (8.88, 9.25)):
        s.box(7.4, 13.5, z0, 8.6, 14.7, z1, "pearl", glow=True)
    # zwei Wellenkämme als Widerhaken
    s.chain(6.7, 14.4, 40, [0, -26, 58, 52], [1.5, 1.4, 1.0, 0.8], (-0.62, -0.1), (0.62, 0.1), (0.8, 0.3), "wave", "wave_edge")
    s.chain(9.3, 14.4, -40, [0, 26, -58, -52], [1.5, 1.4, 1.0, 0.8], (-0.62, -0.1), (0.62, 0.1), (0.8, 0.3), "wave", "wave_edge")
    blade = Blade([(14.9, 15.8, 0.95, 0), (15.8, 16.7, 1.4, 0), (16.7, 17.7, 1.55, 0), (17.7, 18.7, 1.4, 0), (18.7, 19.6, 1.12, 0),
                   (19.6, 20.4, 0.8, 0), (20.4, 21.2, 0.48, 0), (21.2, 21.8, 0.22, 0)])
    blade.plates(s, "blade", 7.62, 8.38, "blade_edge")
    blade.plates(s, "water", 7.58, 8.42, "water_edge", glow=True, grow=0.02)

    a.paint("shaft", grain(DRIFTWOOD, 31, 4))
    a.paint("shaft_side", grain(DRIFTWOOD, 37, 3))
    a.paint("wrap", leather(KELP))
    a.paint("gold", bevel(GOLD, 4.0, lambda x, y, w, h: lv(GOLD, 1.4) if y == (h // 2 if x % 4 < 2 else h // 2 - 1) else None))
    a.paint("gold_top", lid(GOLD))

    def shell(x, y, w, h):
        cx = (w - 1) / 2
        rib = int(abs(x - cx) / (0.55 + 0.45 * (1 - y / h)) + 0.5) % 2
        return lv(GOLD, (5.4 if rib == 0 else 2.6) - (0.8 if x > cx else 0) - (y / h) * 1.2 + (1.2 if y == 0 else 0))
    a.paint("shell", shell)
    a.paint("pearl", lambda x, y, w, h: lv(PEARL, 6 if (x, y) == (1, 1) else 5.2 - math.hypot(x - 1.5, y - 1.5) * 1.1), glow=True)
    a.paint("barnacle", lambda x, y, w, h: lv(DRIFTWOOD, 1 if x == 1 and y == 1 else 6 if y == 0 or x == 0 else 4))
    a.paint("wave", lambda x, y, w, h: lv(TIDE, 6 if x == 0 or y < 2 else 4.6 - x * 0.9 - (1.2 if (y + x) % 4 == 0 else 0)))
    a.paint("wave_edge", lambda x, y, w, h: lv(TIDE, 3.4 - x + (1.6 if y < 2 else 0)))

    def water(d, side, t, x, y):
        if d == 0:
            return lv(TIDE, 2)
        if d == 1:
            return lv(TIDE, 6 if side < 0 or t > 0.75 else 4)
        swell = math.sin((y + side * 3.0 * (1 if side < 0 else -1)) * 0.95)
        level = 2.2 + t * 1.6 + swell * 1.3 - abs(side) * 0.6
        if d == 2 and side < 0:
            level += 1.2
        return lv(TIDE, level)
    a.paint("blade", blade.painter(water, 16, 40))
    a.paint("blade_edge", lambda x, y, w, h: lv(TIDE, 4.6 - x * 1.6 - (y % 4 == 0)))

    def spray(d, side, t, x, y):
        if d == 0:
            return None
        # die leuchtende Ader in der Mitte und Gischt an der Schneide
        if abs(side) < 0.2 and 0.08 < t < 0.86 and y % 7 != 3:
            return lv(AQUA_GLOW, 5.8 - abs(t - 0.45) * 3.5)
        if d == 1 and side < 0 and h01(x, y, 3) < 0.5:
            return lv(AQUA_GLOW, 5.0)
        if (abs(side) < 0.55 and 0.15 < t < 0.7 and (y + int(abs(side) * 6)) % 7 == 0):
            return lv(AQUA_GLOW, 3.2)
        return None
    a.paint("water", blade.painter(spray, 16, 40), glow=True)
    return s, a


# =============================================================================
# Die Sternenlanze (Asteria)
# =============================================================================

def star() -> tuple[Shape, Atlas]:
    """Die Lanze der Sternenreiterin: weißer Schmelz mit goldener Wendel, eine Brechscheibe wie eine Sonne, ein nachtblauer Wimpel und eine
    Spitze aus Sternenstahl mit vier Zacken."""
    a = Atlas({
        "shaft": (0, 0, 3, 40), "shaft_side": (3, 0, 6, 40), "wrap": (6, 0, 11, 14), "gold": (11, 0, 19, 5), "gold_top": (19, 0, 25, 6),
        "disc": (6, 14, 18, 26), "disc_side": (6, 26, 18, 29), "pennant": (6, 29, 18, 39), "gem": (19, 6, 24, 11),
        "ray": (18, 12, 22, 26), "ray_edge": (22, 12, 24, 26),
        "blade": (26, 0, 38, 40), "blade_edge": (38, 0, 40, 40), "shine": (40, 0, 52, 40), "shine_edge": (52, 0, 54, 40), "foot": (54, 0, 60, 6),
    })
    s = Shape(a.uv())
    ring(s, -4.6, 0.5, 0.55, "gold", "gold_top")
    ring(s, -4.1, 1.1, 0.95, "gold", "gold_top")
    s.box(7.28, -3.0, 7.28, 8.72, 1.2, 8.72, "wrap", cap="gold_top")
    # die Brechscheibe: ein Teller mit Sonnenrand
    s.box(5.7, 1.2, 5.7, 10.3, 1.9, 10.3, "disc_side", cap="disc")
    s.box(6.4, 1.9, 6.4, 9.6, 2.5, 9.6, "disc_side", cap="disc")
    ring(s, 2.5, 0.7, 1.0, "gold", "gold_top")
    s.box(7.4, 3.2, 7.4, 8.6, 16.0, 8.6, "shaft", side="shaft_side", cap="gold_top")
    for y in (6.9, 11.3):
        ring(s, y, 0.8, 0.86, "gold", "gold_top")
    # der Wimpel (nach hinten, wie bisher)
    s.box(7.95, 12.3, 8.6, 8.05, 15.3, 12.6, "gold", side="pennant", cap="gold_top")
    ring(s, 16.0, 1.1, 1.0, "gold", "gold_top")
    # der Stern: ein Fuß über Eck und vier Zacken
    s.box(7.05, 16.9, 7.05, 8.95, 18.6, 8.95, "foot", glow=True, rot=(0, 45, 0))
    for ang in (90, -90):
        s.chain(8 - math.copysign(0.7, ang), 17.8, ang, 0, [1.3, 1.1, 0.8], (-0.62, -0.1), (0.62, 0.1), (0.9, 0.3), "ray", "ray_edge")
    s.box(7.62, 17.3, 5.0, 8.38, 18.2, 7.2, "ray_edge", side="gem")
    s.box(7.62, 17.3, 8.8, 8.38, 18.2, 11.0, "ray_edge", side="gem")
    blade = Blade([(18.0, 18.9, 0.8, 0), (18.9, 19.9, 1.15, 0), (19.9, 20.9, 1.0, 0), (20.9, 21.8, 0.78, 0), (21.8, 22.6, 0.54, 0),
                   (22.6, 23.4, 0.32, 0), (23.4, 24.0, 0.16, 0)])
    blade.plates(s, "blade", 7.5, 8.5, "blade_edge")
    blade.plates(s, "shine", 7.46, 8.54, "shine_edge", glow=True, grow=0.02)

    def shaft(dim):
        def f(x, y, w, h):
            k = (y - x * 2) % 9
            if k == 0:
                return lv(GOLD, 5.6 - dim)
            if k == 1:
                return lv(GOLD, 2.2)
            if k == 5 and x == 1:
                return lv(NIGHT, 3)
            return lv(ENAMEL, (5.6, 4.8, 3.2)[x] - dim - (0.9 if k == 2 else 0))
        return f
    a.paint("shaft", shaft(0.0))
    a.paint("shaft_side", shaft(0.8))
    a.paint("wrap", leather(VIOLET_LEATHER, GOLD))
    a.paint("gold", bevel(GOLD, 4.0, lambda x, y, w, h: lv(GOLD, 6) if (x % 4, y) == (1, h // 2) else lv(GOLD, 1.6) if x % 4 in (0, 2) and y == h // 2
                          else None))
    a.paint("gold_top", lid(GOLD))

    def disc(x, y, w, h):
        dx, dy = x - (w - 1) / 2, y - (h - 1) / 2
        r = math.hypot(dx, dy)
        ray = int((math.atan2(dy, dx) / math.tau * 16) % 16) % 2
        if r < 2.2:
            return lv(NIGHT, 3)
        if min(x, y, w - 1 - x, h - 1 - y) == 0:
            return lv(GOLD, 5.4 if x == 0 or y == 0 else 2)
        return lv(GOLD, 5) if ray else lv(ENAMEL, 5.2 - (0.8 if dy > 0 else 0))
    a.paint("disc", disc)
    a.paint("disc_side", lambda x, y, w, h: lv(GOLD, 6 if y == 0 else 1.4 if y == h - 1 else (5 if x % 3 else 2)))

    def pennant(x, y, w, h):
        # Schwalbenschwanz am freien Ende (rechts), goldener Saum, ein Stern
        if x > w - 5 and abs(y - (h - 1) / 2) < (x - (w - 5)) * 0.9:
            return None
        if y == 0 or y == h - 1 or x == 0:
            return lv(GOLD, 5 if y == 0 else 2.6)
        if (x, y) == (4, h // 2) or abs(x - 4) + abs(y - h // 2) == 1:
            return lv(ENAMEL, 6)
        return lv(NIGHT, 3.4 - (1 if (x + y // 3) % 4 == 0 else 0) + (0.6 if y < 3 else 0))
    a.paint("pennant", pennant)
    a.paint("gem", facets(STARSTEEL))
    a.paint("ray", lambda x, y, w, h: lv(STARSTEEL, (6, 4.4, 2.6, 1.4)[x] + (1 if y < 3 else 0) - (1.2 if y % 5 == 4 else 0)))
    a.paint("ray_edge", lambda x, y, w, h: lv(STARSTEEL, 3 - x * 1.4 + (1 if y < 3 else 0)))
    a.paint("foot", facets(STARSTEEL, 3.4), glow=True)

    def crystal(d, side, t, x, y):
        if d == 0:
            return lv(STARSTEEL, 2)
        level = (4.4 if side < -0.15 else 1.8 if side > 0.15 else 6) + t * 1.2
        k = (y + int(abs(side) * 5)) % 10
        if k == 0:
            level -= 1.8
        elif k == 1:
            level += 1.0
        if d == 1 and side < 0:
            level = max(level, 5.4)
        return lv(STARSTEEL, level)
    a.paint("blade", blade.painter(crystal, 12, 40))
    a.paint("blade_edge", lambda x, y, w, h: lv(STARSTEEL, 3.8 - x * 1.8 - (y % 5 == 0)))

    def shine(d, side, t, x, y):
        if d == 0:
            return None
        if abs(side) <= 0.16 and y % 10 > 1:
            return lv(STARSTEEL, 6)
        if d == 1 and side < 0:
            return lv(STARSTEEL, 5.4)
        # verstreute Funken
        return lv(STARSTEEL, 6) if h01(x, y, 77) < 0.045 else None
    a.paint("shine", blade.painter(shine, 12, 40), glow=True)
    return s, a


# =============================================================================
# Der Weltenspeer (Weltenfresser)
# =============================================================================

def world() -> tuple[Shape, Atlas]:
    """Aus dem Fangzahn des Weltenfressers: ein Schaft aus Chaosgestein mit glühenden Rissen, ein Kreuz aus vier verschlungenen Welten, ein
    Kranz aus Kronenzacken und der Zahn selbst – Elfenbein mit Wachstumsringen, durch das eine glühende Naht läuft."""
    a = Atlas({
        "shaft": (0, 0, 3, 38), "shaft_side": (3, 0, 6, 38), "cracks": (6, 0, 9, 38), "gold": (9, 0, 17, 5), "gold_top": (17, 0, 23, 6),
        "wrap": (9, 5, 14, 17), "meadow": (14, 6, 20, 11), "hell": (14, 11, 20, 16), "endstone": (14, 16, 20, 21), "ice": (14, 21, 20, 26),
        "shard": (9, 17, 13, 27), "shard_edge": (20, 6, 22, 16), "knob": (9, 27, 14, 32), "seam": (20, 16, 23, 19),
        "fang": (24, 0, 40, 44), "fang_edge": (40, 0, 42, 44), "glut": (42, 0, 58, 44), "glut_edge": (58, 0, 60, 44),
    })
    s = Shape(a.uv())
    s.box(7.5, -5.6, 7.5, 8.5, -4.6, 8.5, "knob", glow=True, rot=(0, 45, 0))
    ring(s, -4.7, 1.3, 0.95, "gold", "gold_top")
    s.box(7.28, -3.4, 7.28, 8.72, 0.6, 8.72, "wrap", cap="gold_top")
    # das Kreuz der vier Welten
    s.box(6.7, 0.6, 6.7, 9.3, 2.2, 9.3, "gold", cap="gold_top")
    s.box(4.6, 0.5, 7.1, 6.7, 2.4, 8.9, "meadow")
    s.box(9.3, 0.5, 7.1, 11.4, 2.4, 8.9, "hell")
    s.box(7.1, 0.5, 4.6, 8.9, 2.4, 6.7, "endstone")
    s.box(7.1, 0.5, 9.3, 8.9, 2.4, 11.4, "ice")
    s.box(7.42, 2.2, 7.42, 8.58, 15.6, 8.58, "shaft", side="shaft_side", cap="gold_top")
    s.box(7.38, 2.3, 7.38, 8.62, 15.5, 8.62, "cracks", glow=True)
    for y in (5.3, 10.6):
        ring(s, y, 0.8, 0.82, "gold", "gold_top")
    ring(s, 15.4, 1.2, 1.02, "gold", "gold_top")
    # der Kronenkranz
    s.chain(7.1, 16.0, 34, [0, -20, -18], [0.9, 0.8, 0.7], (-0.4, -0.08), (0.4, 0.08), (0.7, 0.24), "shard", "shard_edge", glow=True)
    s.chain(8.9, 16.0, -34, [0, 20, 18], [0.9, 0.8, 0.7], (-0.4, -0.08), (0.4, 0.08), (0.7, 0.24), "shard", "shard_edge", glow=True)
    s.box(7.66, 16.0, 6.0, 8.34, 18.0, 6.7, "shard", side="shard_edge", glow=True, rot=(-16, 0, 0), pivot=(8.0, 16.0, 6.6))
    s.box(7.66, 16.0, 9.3, 8.34, 18.0, 10.0, "shard", side="shard_edge", glow=True, rot=(16, 0, 0), pivot=(8.0, 16.0, 9.4))
    # der Fangzahn, leicht gebogen
    fang = Blade([(16.5, 17.5, 1.25, 0.0), (17.5, 18.6, 1.4, 0.03), (18.6, 19.7, 1.32, 0.08), (19.7, 20.8, 1.16, 0.12), (20.8, 21.8, 0.98, 0.12),
                  (21.8, 22.7, 0.78, 0.07), (22.7, 23.5, 0.56, -0.02), (23.5, 24.3, 0.36, -0.14), (24.3, 25.0, 0.18, -0.26)])
    fang.plates(s, "fang", 7.5, 8.5, "fang_edge")
    fang.plates(s, "glut", 7.46, 8.54, "glut_edge", glow=True, grow=0.02)

    def stone(seed, dim):
        def f(x, y, w, h):
            level = (4.6, 3.6, 2.4)[x] - dim
            r = h01(x, y // 2, seed)
            if r < 0.2:
                level -= 1.3
            elif r > 0.82:
                level += 1.2
            if y % 13 == 0:
                level -= 1.6
            return lv(CHAOS, level)
        return f
    a.paint("shaft", stone(41, 0.0))
    a.paint("shaft_side", stone(43, 0.7))

    def cracks(x, y, w, h):
        path = 1 + round(1.2 * math.sin(y * 0.8 + 0.6 * math.sin(y * 0.31)))
        if y % 11 in (8, 9, 10):
            return None
        return lv(CHAOS_GLOW, 2.6 + (y % 3 == 0) * 1.8) if x == max(0, min(2, path)) else None
    a.paint("cracks", cracks, glow=True)
    a.paint("gold", bevel(GOLD, 3.8, lambda x, y, w, h: lv(GOLD, 1.4) if (x + y * 2) % 4 == 0 else None))
    a.paint("gold_top", lid(GOLD, 3.8))
    a.paint("wrap", leather(LEATHER, GOLD))
    grass = st.ramp("#5fa43a", dark=0.2, light=0.9)
    dirt = st.ramp("#7a5636", dark=0.16, light=0.8)
    netherrack = st.ramp("#8a3030", dark=0.14, light=0.8, cool=330)
    endstone = st.ramp("#dcdc9c", dark=0.34, light=0.97)
    ice = st.ramp("#86b8f0", dark=0.36, light=0.98)
    a.paint("meadow", lambda x, y, w, h: lv(grass, 5.4 - (h01(x, 1, 3) < 0.4)) if y == 0 or y == 1 and h01(x, 2, 3) < 0.6 else
            lv(dirt, 4.4 - (1.4 if h01(x, y, 5) < 0.35 else 0) - (0.8 if y == h - 1 else 0)))
    a.paint("hell", lambda x, y, w, h: lv(CHAOS_GLOW, 4) if h01(x, y, 8) < 0.1 else
            lv(netherrack, 4.6 - (1.8 if h01(x, y, 6) < 0.4 else 0) - (y / h)))
    a.paint("endstone", lambda x, y, w, h: lv(endstone, 4.8 - (1.8 if h01(x, y, 9) < 0.3 else 0) - (0.8 if y == h - 1 else 0)))
    a.paint("ice", lambda x, y, w, h: lv(ice, 6 if (x + y) % 5 == 0 else 4.4 - (1.2 if (x - y) % 4 == 0 else 0)))
    a.paint("shard", lambda x, y, w, h: lv(AMETHYST, (5.6, 4.4, 2.8, 1.8)[x] + (1.4 if y < 3 else 0) - (y / h) * 1.2), glow=True)
    a.paint("shard_edge", lambda x, y, w, h: lv(AMETHYST, 3.4 - x * 1.4 - (y / h)), glow=True)
    a.paint("knob", facets(AMETHYST, 3.6), glow=True)
    a.paint("seam", facets(CHAOS_GLOW, 4.0), glow=True)

    def ivory(d, side, t, x, y):
        if d == 0:
            return lv(BONE, 3)
        # unten die dunkle Zahnwurzel, darüber Wachstumsringe, die sich zur Seite hin wölben
        level = 4.9 - side * 1.3 + (t - 0.4) * 1.2
        band = (y + int((1 - side * side) * 2.5)) % 6
        if band == 0:
            level -= 1.9
        elif band == 1:
            level += 0.9
        if t < 0.16:
            level -= 2.4 - t * 8
        if d == 1:
            level += 0.9 if side < 0 else -1.0
        return lv(BONE, level)
    a.paint("fang", fang.painter(ivory, 16, 44))
    a.paint("fang_edge", lambda x, y, w, h: lv(BONE, 3.8 - x * 1.4 - (1.4 if y % 6 == 0 else 0)))

    def seam(d, side, t, x, y):
        if d == 0 or not 0.03 < t < 0.88:
            return None
        line = 0.22 * math.sin(y * 0.6) + 0.1 * math.sin(y * 1.9)
        off = abs(side - line)
        if off < 0.17:
            return lv(CHAOS_GLOW, 5.8 - abs(t - 0.35) * 3)
        if off < 0.34:
            return lv(CHAOS_GLOW, 2.4)
        # Seitenrisse
        if t < 0.7 and y % 9 == 4 and off < 0.75 and (side > line) == ((y // 9) % 2 == 0):
            return lv(CHAOS_GLOW, 3.0)
        return None
    a.paint("glut", fang.painter(seam, 16, 44), glow=True)
    return s, a


# =============================================================================
# Ausgabe
# =============================================================================

def polished(ramp, blade: Blade, w: int, h: int, seed: int) -> Painter:
    """Geschmiedeter, geschliffener Stahl: heller Schliff am Rand, eine dunkle Fuge, dahinter die Dellen des Hammers und ein Mittelgrat."""
    def f(d, side, t, x, y):
        if d == 0:
            return lv(ramp, 1)
        if d == 1:
            return lv(ramp, 6 if side < 0 or t > 0.8 else 4.6)
        if d == 2:
            return lv(ramp, 1.8 if side > 0 else 2.6)
        if abs(side) < 0.14:
            return lv(ramp, 6 if t < 0.92 else 4)
        level = 4.4 if side < 0 else 2.8
        level += 1.0 if h01(x // 2, y // 2, seed) < 0.3 else (-1.0 if h01(x // 2, y // 2, seed + 1) < 0.25 else 0)
        return lv(ramp, level)
    return blade.painter(f, w, h)


# =============================================================================
# Die Wurfspeere: der einfache und der Frostspeer aus den Dungeons
# =============================================================================

def javelin() -> tuple[Shape, Atlas]:
    """Ein leichter Speer für die Hand eines Jägers: Eschenholz mit Astlöchern, ein Griff aus Lederriemen mit der Wurfschlinge, rote Kordel,
    zwei Federn unter der eisernen Tülle und ein schmales, geschliffenes Blatt."""
    a = Atlas({
        "shaft": (0, 0, 3, 36), "shaft_side": (3, 0, 6, 36), "wrap": (6, 0, 11, 14), "cord": (6, 14, 11, 19), "cord_top": (6, 19, 11, 24),
        "iron": (11, 0, 19, 6), "iron_top": (11, 6, 16, 11), "strap": (11, 11, 14, 25), "strap_edge": (14, 11, 15, 25),
        "feather": (16, 6, 21, 20), "feather_edge": (21, 6, 22, 20), "blade": (24, 0, 36, 32), "blade_edge": (36, 0, 38, 32),
    })
    s = Shape(a.uv())
    # der Schuh am Fuß
    s.box(7.72, -3.6, 7.72, 8.28, -2.7, 8.28, "iron", cap="iron_top")
    ring(s, -2.8, 1.0, 0.62, "iron", "iron_top")
    s.box(7.46, -1.8, 7.46, 8.54, 13.0, 8.54, "shaft", side="shaft_side", cap="iron_top")
    # der Griff: Riemen, oben und unten mit Kordel gebunden; daran die Wurfschlinge
    s.box(7.3, 4.6, 7.3, 8.7, 9.4, 8.7, "wrap", cap="cord_top")
    for y in (4.2, 9.3):
        ring(s, y, 0.6, 0.82, "cord", "cord_top")
    s.chain(8.7, 9.0, -128, [0, -30, -42, -40], [1.0, 1.0, 0.9, 0.8], (-0.16, -0.16), (0.16, 0.16), (0.5, 0.5), "strap", "strap_edge")
    # Tülle und Federn
    ring(s, 12.2, 0.55, 0.8, "cord", "cord_top")
    s.chain(7.2, 12.5, 160, [0, 10, 8], [1.2, 1.1, 0.9], (-0.5, -0.2), (0.5, 0.2), (0.22, 0.16), "feather", "feather_edge", z=8.35)
    s.chain(8.8, 12.5, -158, [0, -12, -8], [1.1, 1.0, 0.8], (-0.5, -0.2), (0.5, 0.2), (0.22, 0.16), "feather", "feather_edge", z=7.7)
    s.box(7.34, 12.7, 7.34, 8.66, 14.2, 8.66, "iron", cap="iron_top")
    s.box(7.5, 14.1, 7.42, 8.5, 15.0, 8.58, "iron", cap="iron_top")
    blade = Blade([(14.7, 15.3, 0.55, 0), (15.3, 15.9, 0.95, 0), (15.9, 16.7, 1.22, 0), (16.7, 17.5, 1.14, 0), (17.5, 18.2, 0.94, 0), (18.2, 18.8, 0.7, 0),
                   (18.8, 19.3, 0.46, 0), (19.3, 19.7, 0.24, 0)])
    blade.plates(s, "blade", 7.72, 8.28, "blade_edge")

    a.paint("shaft", grain(ASHWOOD, 41, 3))
    a.paint("shaft_side", grain(ASHWOOD, 47, 2))
    a.paint("wrap", leather(LEATHER))
    a.paint("cord", lambda x, y, w, h: lv(TASSEL, 5.2 - y * 0.7 - (1.8 if (x + y) % 3 == 0 else 0)))
    a.paint("cord_top", lid(TASSEL, 3.6))
    a.paint("iron", bevel(STEEL, 3.8, lambda x, y, w, h: lv(STEEL, 1.6) if h01(x, y, 53) < 0.24 else None))
    a.paint("iron_top", lid(STEEL, 3.6))
    a.paint("strap", lambda x, y, w, h: lv(LEATHER, (5.0, 4.0, 2.6)[x] - (1.4 if y % 4 == 3 else 0)))
    a.paint("strap_edge", lambda x, y, w, h: lv(LEATHER, 2.4 - (1.0 if y % 4 == 3 else 0)))

    def feather(x, y, w, h):
        # der Kiel hell, die Fahne braun gebändert, die Spitze dunkel
        if x == w // 2:
            return lv(IVORY, 6)
        band = (y + abs(x - w // 2)) % 5 < 2
        return lv(OAK if band or y < 3 else IVORY, (3.0 if y < 3 else 4.4) - (0.8 if x > w // 2 else 0))
    a.paint("feather", feather)
    a.paint("feather_edge", lambda x, y, w, h: lv(OAK, 2.6))
    a.paint("blade", polished(STEEL, blade, 12, 32, 59))
    a.paint("blade_edge", lambda x, y, w, h: lv(STEEL, 5.4 - x * 2.0 - (y % 5 == 0)))
    return s, a


def frost() -> tuple[Shape, Atlas]:
    """Der Frostspeer: ein Schaft aus dunklem, bereiftem Holz mit Silberringen, der Griff in weißes Fell gewickelt – und als Spitze ein
    Kristall aus Eis, das nie schmilzt. Kleinere Kristalle wachsen aus dem Kragen, in den Rissen schimmert kaltes Licht."""
    a = Atlas({
        "shaft": (0, 0, 3, 36), "shaft_side": (3, 0, 6, 36), "rime": (0, 36, 3, 64), "wrap": (6, 0, 11, 13), "silver": (11, 0, 19, 6),
        "silver_top": (11, 6, 17, 12), "gem": (17, 6, 22, 11), "ice": (6, 13, 11, 29), "ice_edge": (11, 13, 13, 29), "snow": (13, 12, 21, 16),
        "blade": (24, 0, 42, 40), "blade_edge": (42, 0, 44, 40), "core": (44, 0, 62, 40), "core_edge": (62, 0, 64, 40),
    })
    s = Shape(a.uv())
    s.chain(8.0, -2.9, 180, 0, [0.9, 0.7], (-0.42, -0.16), (0.42, 0.16), (0.8, 0.3), "ice", "ice_edge")
    ring(s, -3.0, 0.9, 0.8, "silver", "silver_top")
    s.box(7.42, -2.1, 7.42, 8.58, 12.4, 8.58, "shaft", side="shaft_side", cap="silver_top")
    s.box(7.39, -1.9, 7.39, 8.61, 12.3, 8.61, "rime", glow=True)
    # der Griff sitzt in der Mitte, wo die Hand den Speer hält
    s.box(7.24, 5.4, 7.24, 8.76, 10.0, 8.76, "wrap", cap="silver_top")
    for y in (1.6, 5.0, 9.8):
        ring(s, y, 0.7, 0.86, "silver", "silver_top")
    # der Kragen: Silber, darauf Schnee, vorn und hinten ein Stein
    s.box(6.3, 11.9, 7.05, 9.7, 13.4, 8.95, "silver", cap="silver_top")
    s.box(6.15, 13.2, 6.95, 9.85, 13.7, 9.05, "snow", cap="snow")
    for z0, z1 in ((6.8, 7.1), (8.9, 9.2)):
        s.box(7.4, 12.05, z0, 8.6, 13.25, z1, "gem", glow=True)
    # Kristalle, die aus dem Kragen wachsen
    s.chain(6.5, 12.9, 52, [0, -8, -6], [1.3, 1.2, 1.0], (-0.55, -0.16), (0.55, 0.16), (1.0, 0.3), "ice", "ice_edge")
    s.chain(9.5, 12.9, -50, [0, 8, 6], [1.2, 1.1, 0.9], (-0.5, -0.16), (0.5, 0.16), (0.9, 0.3), "ice", "ice_edge")
    s.chain(6.9, 13.4, 24, [0, -4], [1.3, 1.0], (-0.36, -0.14), (0.36, 0.14), (0.7, 0.3), "ice", "ice_edge", z=7.6)
    s.chain(9.2, 13.4, -22, [0, 5], [1.5, 1.1], (-0.38, -0.14), (0.38, 0.14), (0.7, 0.3), "ice", "ice_edge", z=8.4)
    blade = Blade([(13.6, 14.5, 1.05, 0), (14.5, 15.5, 1.55, -0.08), (15.5, 16.6, 1.8, 0.05), (16.6, 17.6, 1.62, 0.12), (17.6, 18.5, 1.3, 0.02),
                   (18.5, 19.3, 0.96, -0.06), (19.3, 20.0, 0.64, 0), (20.0, 20.6, 0.36, 0.03), (20.6, 21.0, 0.17, 0)])
    blade.plates(s, "blade", 7.56, 8.44, "blade_edge")
    blade.plates(s, "core", 7.52, 8.48, "core_edge", glow=True, grow=0.03)

    a.paint("shaft", grain(FROSTWOOD, 61, 2))
    a.paint("shaft_side", grain(FROSTWOOD, 67, 2))
    # Reif: funkelnde Punkte und feine Eisblumen, nach oben dichter
    a.paint("rime", lambda x, y, w, h: lv(ICE_GLOW, 5.4 if h01(x, y, 5) < 0.12 else 3.4) if h01(x, y, 71) < 0.08 + 0.3 * (1 - y / h) ** 2 else None, glow=True)
    a.paint("wrap", leather(WHITE_LEATHER, STEEL))
    a.paint("silver", bevel(SILVER, 4.2, lambda x, y, w, h: lv(SILVER, 1.4) if (x + (y % 2) * 2) % 4 == 0 else None))
    a.paint("silver_top", lid(SILVER, 4.0))
    a.paint("gem", facets(ICE_GLOW, 3.8), glow=True)
    a.paint("snow", lambda x, y, w, h: lv(SNOW, 6 if y == 0 else 5 - (y + (x % 3 == 0)) * 0.8))

    def shard(x, y, w, h):
        # drei Facetten: links hell, die Kante weiß, rechts dunkel; unten trüb vom Reif
        level = (4.6, 6.0, 3.6, 2.4, 1.6)[min(4, int(x * 5 / w))]
        return lv(ICE, level + (0.8 if y < 3 else 0) - (1.0 if (x + y * 2) % 7 == 0 else 0))
    a.paint("ice", shard)
    a.paint("ice_edge", lambda x, y, w, h: lv(ICE, 3.6 - x + (1.4 if y < 3 else 0)))

    # die Spitze: große, schräg geschnittene Facetten, die am Mittelgrat aufeinandertreffen
    def cut(d, side, t, x, y):
        if d == 0:
            return lv(ICE, 2)
        if d == 1:
            return lv(ICE, 6 if side < 0.2 or t > 0.7 else 4)
        band = int(t * 7 + abs(side) * 1.6)
        level = (4.6 if side < 0 else 2.6) + (0.9 if band % 2 == 0 else -0.7)
        if abs(side) < 0.12:
            level = 6
        if h01(x, y, 83) < 0.08:
            level += 1.4
        return lv(ICE, level)
    a.paint("blade", blade.painter(cut, 18, 40))
    a.paint("blade_edge", lambda x, y, w, h: lv(ICE, 4.4 - x * 1.6 + (1.0 if y % 6 == 0 else 0)))

    def core(d, side, t, x, y):
        if d == 0:
            return None
        # Sprünge im Eis, von der Mitte schräg nach oben, und der leuchtende Kern
        if d >= 3 and abs(side) < 0.16 and 0.1 < t < 0.8:
            return lv(ICE_GLOW, 5.6 - abs(t - 0.4) * 4)
        branch = (y + int(abs(side) * 9)) % 9
        if d >= 2 and 0.12 < t < 0.75 and branch == 0 and abs(side) < 0.7:
            return lv(ICE_GLOW, 4.0 - abs(side) * 2)
        if d == 1 and side < 0 and h01(x, y, 89) < 0.35:
            return lv(ICE_GLOW, 5.4)
        return None
    a.paint("core", blade.painter(core, 18, 40), glow=True)
    a.paint("core_edge", lambda x, y, w, h: lv(ICE_GLOW, 4.4) if y % 9 == 0 or y < 3 else None, glow=True)
    return s, a


SPEARS = {
    "FROST_SPEAR": ("frost_spear", frost, "Der Frostspeer"),
    "JAVELIN": ("javelin", javelin, "Der Wurfspeer"),
    "CREATOR_SCEPTER": ("creator_scepter", creator, "Der Speer des Schöpfers"),
    "GLUT_SPEAR": ("glut_spear", glut, "Der Glutspeer"),
    "TIDE_SPEAR": ("tide_spear", tide, "Der Gezeitenspeer"),
    "STAR_LANCE": ("star_lance", star, "Die Sternenlanze"),
    "WORLD_SPEAR": ("world_spear", world, "Der Weltenspeer"),
}

#: Speere, die auch als Block zu sehen sind (Blockmodelle sehen nur den Atlas der Blöcke): im Hügel des Atolls, auf dem Glutamboss.
IN_BLOCKS = {"tide_spear": "embedded_tide_spear", "glut_spear": "glut_anvil_spear"}


def java() -> str:
    out = [
        "package io.github.sirschrolli.kingdomsatwar.datagen;",
        "",
        "/**",
        " * Die Teile der Speere der großen Gegner (seit 1.0 Beta 17), senkrecht um x = z = 8 gebaut, im selben Format wie {@link ArmoryShapes}:",
        " * von x, y, z, bis x, y, z; UV vorn/hinten (u0, v0, u1, v1), UV der Seiten, UV oben/unten; Leuchten (0/1); eigene Drehung (Grad um X,",
        " * Y, Z) und ihr Drehpunkt (x, y, z).",
        " *",
        " * <p>ERZEUGT von tools/boss_spears.py – nicht von Hand ändern.",
        " */",
        "final class SpearShapes {",
        "    private SpearShapes() {}",
    ]
    for const, (name, _, title) in SPEARS.items():
        out += ["", f"    /** {title} */", f"    static final float[][] {const} = {name}();"]
    for const, (name, fn, _) in SPEARS.items():
        out += ["", f"    private static float[][] {name}() {{", "        return new float[][] {"]
        for p in fn()[0].parts:
            vals = [*p.lo, *p.hi, *p.uv, *p.side, *p.cap, 1.0 if p.glow else 0.0, *p.rot, *p.pivot]
            out.append("                {" + ", ".join(mg._f(v) for v in vals) + "},")
        out += ["        };", "    }"]
    return "\n".join(out + ["}"]) + "\n"


def preview(path: str) -> None:
    views = [((0, 0), 1.0), ((-32, 14), 1.0), ((90, 0), 1.0)]
    tiles = []
    for name, fn, _ in SPEARS.values():
        s, a = fn()
        lo = min(min(p.lo[1], p.hi[1]) for p in s.parts)
        hi = max(max(p.lo[1], p.hi[1]) for p in s.parts)
        shift = 8 - (lo + hi) / 2
        for p in s.parts:
            p.lo = (p.lo[0], p.lo[1] + shift, p.lo[2])
            p.hi = (p.hi[0], p.hi[1] + shift, p.hi[2])
            p.pivot = (p.pivot[0], p.pivot[1] + shift, p.pivot[2])
        size = 1000
        row = [mg.render(s, a.img, a.glow, v, size=size, scale=940 / (hi - lo + 1), tilt=False) for v, _ in views]
        w = 330
        for t in row:
            tiles.append(t.crop(((size - w) // 2, 0, (size + w) // 2, size)))
        print(name, len(s.parts), "Teile, Höhe", round(lo, 2), "…", round(hi, 2))
    w, h = tiles[0].size
    per = 9
    sheet = Image.new("RGBA", (w * per, h * ((len(tiles) + per - 1) // per)), (40, 40, 40, 255))
    for i, t in enumerate(tiles):
        sheet.paste(t, ((i % per) * w, (i // per) * h))
    sheet.save(path)


def main(argv: list[str]) -> None:
    if "--preview" in argv:
        preview(argv[argv.index("--preview") + 1])
        return
    for name, fn, _ in SPEARS.values():
        _, a = fn()
        a.img.save(TEXTURES / f"item/{name}_model.png")
        a.glow.save(TEXTURES / f"item/{name}_model_glow.png")
        if name in IN_BLOCKS:
            a.img.save(TEXTURES / f"block/{IN_BLOCKS[name]}.png")
            a.glow.save(TEXTURES / f"block/{IN_BLOCKS[name]}_glow.png")
    JAVA.write_text(java(), encoding="utf-8")
    print(f"geschrieben: {JAVA.relative_to(ROOT)} und {len(SPEARS)} Atlanten")


if __name__ == "__main__":
    main(sys.argv[1:])

#!/usr/bin/env python3
"""
Archäologie (3.3.9), alles selbst gezeichnet:

  * Gegenstände (textures/item/, 16 x 16 im Stil der Vanilla-Gegenstände, siehe tools/item_style.py): die alte Münze (altes Gold mit
    Grünspan, ein erhabener Stern wie im Mosaik der Grabung), die Tontafel (gebrannter Ton mit Keilschrift, eine Ecke abgebrochen),
    die vier Bruchstücke der Krone (Reif, Zacke, Edelstein, Lilie) und die Krone der alten Könige selbst;
  * für die Modelle (textures/block/archaeology/): das alte Gold der Krone (mit Gravur im Band), der rote Samt, Rubin, Saphir, Perle;
    für die Statuette Kalkstein, die bunte Bemalung (Lapis und Gold in Streifen, Türkis, Rot), die ockerfarbene Haut und das Gesicht.

Aufruf (aus dem Projektordner):
    python3 tools/archaeology_textures.py              # schreibt alle Bilder
    python3 tools/archaeology_textures.py --preview D  # nur eine Vorschau nach D
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import item_style as st  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures"

# Tonleitern (0 = Umriss dunkel … 6 = Glanzlicht)
GOLD = st.ramp("#c9a245", dark=0.24, light=0.96, chroma_light=0.55)
VERDIGRIS = st.ramp("#5c9c84", dark=0.26, light=0.88)
CLAY = st.ramp("#b0724a", dark=0.22, light=0.86)
RUBY = st.ramp("#cc2038", dark=0.2, light=0.93, chroma_light=0.6)
SAPPHIRE = st.ramp("#2e5ad2", dark=0.2, light=0.93, chroma_light=0.6)
PEARL = st.ramp("#e8e2d2", dark=0.46, light=1.0)
VELVET = st.ramp("#9c1c2e", dark=0.18, light=0.78)

Px = tuple[str, int]


class Canvas:
    """Ein Bild aus (Material, Stufe) je Pixel – am Ende mit Umriss (dunkelste Stufe des Materials) gemalt."""

    def __init__(self) -> None:
        self.px: dict[tuple[int, int], Px] = {}

    def put(self, x: int, y: int, slot: str, level: int) -> None:
        if 0 <= x < 16 and 0 <= y < 16:
            self.px[(x, y)] = (slot, st.clamp(level))

    def fill(self, pts, slot: str, level: int) -> None:
        for x, y in pts:
            self.put(x, y, slot, level)

    def shade(self, pts, slot: str, cuts=(0.25, 0.55, 0.8, 0.95), low: int = 2, radius: float | None = None) -> None:
        """Gewölbte Fläche (Licht von oben links)."""
        mask = set(pts)
        if not mask:
            return
        for (x, y), lvl in st.levels(st.light_field(mask, radius=radius), cuts, low).items():
            self.put(x, y, slot, lvl)

    def image(self, ramps: dict[str, list], prefer=(), outline: bool = True) -> Image.Image:
        s = st.Spr()
        for (x, y), p in self.px.items():
            s.set(x, y, p)
        if outline:
            s = s.outline(prefer=prefer)
        return s.image(ramps)


def disk(cx: float, cy: float, r: float) -> set[tuple[int, int]]:
    return st.ellipse(cx, cy, r, r)


def edge(mask: set[tuple[int, int]]) -> set[tuple[int, int]]:
    return {(x, y) for (x, y) in mask if any((x + dx, y + dy) not in mask for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))}


# =============================================================================
# Die alte Münze
# =============================================================================

def coin() -> Image.Image:
    """Ein abgegriffenes Goldstück (leicht unrund, unten rechts ein Rest Grünspan), ein Perlrand, in der Mitte erhaben der Stern."""
    c = Canvas()
    body = disk(7.5, 7.5, 6.3)
    body -= {(13, 5), (12, 2)}          # eine Scharte am Rand
    inner = {p for p in body if p not in edge(body)}
    field = {p for p in inner if p not in edge(inner)}
    # der Rand: oben links im Licht, unten rechts im Schatten; innen ein Perlrand; der Grund eine Stufe tiefer
    for (x, y) in edge(body):
        c.put(x, y, "A", 6 if x + y < 11 else 5 if x + y < 15 else 3)
    for (x, y) in edge(inner):
        c.put(x, y, "A", (4 if x + y < 15 else 3) if (x + y) % 2 else 2)
    for (x, y) in field:
        c.put(x, y, "A", 3 if (x * 5 + y * 3) % 7 else 2)
    # der Stern (wie im Mosaik der Grabung): acht Spitzen um die Mitte, erhaben – oben links Licht, unten rechts Schatten
    star = {(7, 4), (7, 5), (7, 6), (7, 7), (7, 8), (7, 9), (7, 10), (4, 7), (5, 7), (6, 7), (8, 7), (9, 7), (10, 7),
            (6, 6), (8, 6), (6, 8), (8, 8), (5, 5), (9, 5), (5, 9), (9, 9)}
    for (x, y) in star:
        c.put(x, y, "A", 5 if x + y > 14 else 6)
    c.put(7, 7, "A", 6)
    for (x, y) in star:
        for dx, dy in ((1, 0), (0, 1), (1, 1)):
            q = (x + dx, y + dy)
            if q not in star and q in field:
                c.put(q[0], q[1], "A", 1)
    # ein wenig Grünspan in den Tiefen unten rechts
    for (x, y) in [(10, 11), (11, 10), (11, 11), (9, 12), (12, 9), (10, 12)]:
        if (x, y) in body:
            c.put(x, y, "B", 3 if (x + y) % 2 else 4)
    return c.image({"A": GOLD, "B": VERDIGRIS}, prefer=("A", "B"))


# =============================================================================
# Die Tontafel
# =============================================================================

def tablet() -> Image.Image:
    """Gebrannter Ton, etwas schief, die rechte obere Ecke abgebrochen; Zeilen aus Keilen, ein Riss."""
    c = Canvas()
    body = st.polygon([(3.0, 1.6), (11.2, 1.0), (13.4, 3.4), (13.4, 14.2), (12.4, 14.9), (3.6, 15.0), (2.6, 14.0), (2.4, 2.4)])
    c.shade(body, "A", cuts=(0.15, 0.62, 0.9, 0.99), low=2, radius=1.6)
    # die Bruchkante oben rechts heller (frisch gebrochen), die Kante unten und rechts dunkler
    for (x, y) in edge(body):
        if x >= 11 and y <= 4:
            c.put(x, y, "A", 5)
    # Keilschrift: Zeilen mit Keilen (ein dunkler Kopf, rechts davon ein heller Schaft), unregelmäßig gesetzt
    rows = {4: [4, 7, 9], 6: [4, 6, 9, 11], 8: [5, 8, 10], 10: [4, 6, 8, 11], 12: [4, 7, 9]}
    for y, xs in rows.items():
        for x in xs:
            if (x, y) in body and (x + 1, y) in body:
                c.put(x, y, "A", 1)
                c.put(x + 1, y, "A", 2)
                if (x, y + 1) in body and (x * 7 + y) % 3 == 0:
                    c.put(x, y + 1, "A", 2)
    # ein feiner Riss von unten links
    for (x, y) in [(3, 11), (4, 12), (4, 13), (5, 14)]:
        if (x, y) in body:
            c.put(x, y, "A", 1)
    return c.image({"A": CLAY})


# =============================================================================
# Die Bruchstücke der Krone
# =============================================================================

def _rimmed_band(c: Canvas, pts: set[tuple[int, int]], top: dict[int, int], bottom: dict[int, int]) -> None:
    """Ein Stück des Reifs: oben ein heller Wulst, unten ein dunkler, dazwischen das Band mit Gravur."""
    for (x, y) in pts:
        lvl = 4
        if y == top.get(x):
            lvl = 6 if x < 9 else 5
        elif y == bottom.get(x):
            lvl = 2
        elif y == top.get(x, -9) + 1:
            lvl = 3
        elif (x + y) % 3 == 0:
            lvl = 3
        c.put(x, y, "A", lvl)


def circlet() -> Image.Image:
    """Ein gebogenes Stück des Reifs, beide Enden abgebrochen, darauf ein Saphir in seiner Fassung."""
    c = Canvas()
    pts = set()
    top: dict[int, int] = {}
    bottom: dict[int, int] = {}
    for x in range(1, 15):
        t = (x - 7.5) / 7.5
        y0 = round(5.0 + 4.6 * t * t)
        # die Bruchkanten: links schräg, rechts gezackt
        y1 = y0 + 4
        if x == 1:
            y0 += 2
        if x == 14:
            y0 += 1
            y1 -= 1
        if x == 13:
            y1 -= 1 if x % 2 else 0
        top[x] = y0
        bottom[x] = y1
        for y in range(y0, y1 + 1):
            pts.add((x, y))
    _rimmed_band(c, pts, top, bottom)
    # die Fassung und der Saphir in der Mitte
    for (x, y) in [(6, 6), (9, 6), (6, 9), (9, 9)]:
        c.put(x, y, "A", 5)
    gem = {(7, 6), (8, 6), (6, 7), (7, 7), (8, 7), (9, 7), (6, 8), (7, 8), (8, 8), (9, 8), (7, 9), (8, 9)}
    for (x, y) in gem:
        c.put(x, y, "C", 3 if x + y > 15 else 4)
    c.put(7, 7, "C", 6)
    c.put(8, 7, "C", 5)
    c.put(7, 6, "C", 5)
    c.put(9, 8, "C", 2)
    c.put(8, 9, "C", 2)
    return c.image({"A": GOLD, "C": SAPPHIRE}, prefer=("A", "C"))


def spike() -> Image.Image:
    """Eine Zacke der Krone mit einem Stück des Reifs darunter (beide Enden abgebrochen) und einer Perle auf der Spitze."""
    c = Canvas()
    # das Stück Reif: oben ein heller Wulst, unten ein dunkler, die Enden schräg gebrochen
    band = set()
    for x in range(2, 14):
        for y in range(10, 14):
            band.add((x, y))
    band -= {(2, 10), (2, 11), (13, 12), (13, 13), (12, 13)}
    for (x, y) in band:
        lvl = 6 if y == 10 and x < 8 else 5 if y == 10 else 2 if y == 13 else 3 if (x + y) % 3 == 0 else 4
        c.put(x, y, "A", lvl)
    # die Zacke: ein schlankes Dreieck, die linke Flanke im Licht, die rechte im Schatten, in der Mitte ein Grat
    for y in range(4, 10):
        half = 1.0 + (y - 4) * 0.62
        for x in range(16):
            d = x + 0.5 - 8.0
            if abs(d) <= half + 0.01:
                edge_px = abs(d) > half - 1.0
                c.put(x, y, "A", (6 if edge_px else 5) if d < 0 else (2 if edge_px else 3))
        c.put(7, y, "A", 6)
        c.put(8, y, "A", 4)
    # ein kleiner Saphir am Fuß der Zacke
    c.put(7, 11, "C", 5)
    c.put(8, 11, "C", 3)
    c.put(7, 12, "C", 3)
    c.put(8, 12, "C", 2)
    # die Perle
    for (x, y), lvl in {(7, 1): 6, (8, 1): 5, (6, 2): 5, (7, 2): 5, (8, 2): 4, (9, 2): 3, (7, 3): 4, (8, 3): 3}.items():
        c.put(x, y, "E", lvl)
    return c.image({"A": GOLD, "C": SAPPHIRE, "E": PEARL}, prefer=("E", "A", "C"))


def gem() -> Image.Image:
    """Der große Rubin der Krone in seiner Fassung: ein Oval mit Facetten, vier Krallen."""
    c = Canvas()
    setting = st.ellipse(8.0, 8.0, 5.6, 6.6)
    c.shade(setting, "A", cuts=(0.2, 0.55, 0.85, 0.97), low=2, radius=1.5)
    stone = st.ellipse(8.0, 8.0, 4.0, 5.0)
    for (x, y) in stone:
        # Facetten: oben links hell, die Tafel in der Mitte, unten rechts dunkel
        u = (x + 0.5 - 8.0) / 4.0
        v = (y + 0.5 - 8.0) / 5.0
        if abs(u) < 0.45 and abs(v) < 0.45:
            lvl = 4
        elif u + v < -0.3:
            lvl = 5
        elif u + v > 0.5:
            lvl = 2
        else:
            lvl = 3
        c.put(x, y, "C", lvl)
    c.put(6, 5, "C", 6)
    c.put(7, 5, "C", 6)
    c.put(6, 6, "C", 5)
    # die Krallen
    for (x, y) in [(4, 4), (11, 4), (4, 11), (11, 11)]:
        c.put(x, y, "A", 6 if x < 8 and y < 8 else 4)
    return c.image({"A": GOLD, "C": RUBY}, prefer=("A", "C"))


LILY = [
    "......##......",
    ".....####.....",
    ".....####.....",
    "....######....",
    ".##.######.##.",
    "####.####.####",
    "##.##.##.##.##",
    "#...######...#",
    "....######....",
    "...########...",
    "....######....",
    ".....####.....",
    ".....#..#.....",
]


def lily() -> Image.Image:
    """Die Lilie der Krone: das hohe Mittelblatt, zwei nach außen gebogene Seitenblätter, das Band darunter, ein Stück Reif."""
    c = Canvas()
    pts = set()
    for y, row in enumerate(LILY):
        for x, ch in enumerate(row):
            if ch == "#":
                pts.add((x + 1, y + 1))
    c.shade(pts, "A", cuts=(0.2, 0.55, 0.85, 0.97), low=2, radius=1.3)
    # das Band quer über die Blätter
    for x in range(5, 11):
        c.put(x, 10, "A", 5 if x < 8 else 4)
        c.put(x, 11, "A", 2)
    # ein Rubin im Band
    c.put(7, 10, "C", 5)
    c.put(8, 10, "C", 3)
    return c.image({"A": GOLD, "C": RUBY}, prefer=("A", "C"))


# =============================================================================
# Die Krone der alten Könige
# =============================================================================

CROWN = [
    # Spalten 0..15; A = Gold, v = Samt, r = Rubin, s = Saphir, p = Perle
    "................",
    ".......pp.......",
    "......AAAA......",
    "......AAAA......",
    ".p...vAAAAv...p.",
    ".A.AvvAAAAvvA.A.",
    ".AAAAvvAAvvAAAA.",
    "AA.AAAvAAvAAA.AA",
    "AAAAAAAAAAAAAAAA",
    "AAAAAAAAAAAAAAAA",
    "AAAsAAArrAAAsAAA",
    "AAAsAAArrAAAsAAA",
    "AAAAAAAAAAAAAAAA",
    "AAAAAAAAAAAAAAAA",
    "................",
    "................",
]


def crown() -> Image.Image:
    """Die Krone von vorn: drei Lilien und zwei Zacken mit Perlen, dazwischen der Samt, das Band mit Rubin und Saphiren, zwei Wülste."""
    c = Canvas()
    gold = set()
    for y, row in enumerate(CROWN):
        for x, ch in enumerate(row):
            if ch != ".":
                gold.add((x, y))
    # die Grundform (außen ein Pixel Rand frei für den Umriss): etwas schmaler
    gold = {(x, y) for (x, y) in gold if 1 <= x <= 14}
    c.shade({p for p in gold if CROWN[p[1]][p[0]] == "A"}, "A", cuts=(0.15, 0.5, 0.85, 0.97), low=2, radius=1.6)
    for (x, y) in gold:
        ch = CROWN[y][x]
        if ch == "v":
            c.put(x, y, "B", 2 if x in (5, 10) else 3)
        elif ch == "r":
            c.put(x, y, "C", 5 if (x, y) == (7, 10) else 4 if y == 10 else 2)
        elif ch == "s":
            c.put(x, y, "D", 5 if y == 10 else 2)
        elif ch == "p":
            c.put(x, y, "E", 6 if x <= 7 else 4)
    # das Band: oben ein heller Wulst, unten ein dunkler; dazwischen eine Gravur aus Punkten
    for x in range(1, 15):
        c.put(x, 8, "A", 6 if x < 6 else 5)
        c.put(x, 9, "A", 3)
        c.put(x, 12, "A", 4 if x < 8 else 3)
        c.put(x, 13, "A", 2)
        if CROWN[10][x] == "A":
            c.put(x, 10, "A", 4)
            c.put(x, 11, "A", 3 if x % 2 else 4)
    # Glanz auf der mittleren Lilie und dem Reichsapfel
    c.put(6, 2, "A", 6)
    c.put(7, 2, "A", 5)
    c.put(6, 3, "A", 5)
    c.put(7, 5, "A", 6)
    c.put(7, 6, "A", 5)
    return c.image({"A": GOLD, "B": VELVET, "C": RUBY, "D": SAPPHIRE, "E": PEARL}, prefer=("A", "E", "C", "D", "B"))


# =============================================================================
# Bilder für die Modelle (16 x 16, die UV folgen der Lage im Block)
# =============================================================================

def _noise_img(ramp: list, base: float, spread: float, seed: int, cell: float = 2.0, grain: float = 0.35) -> Image.Image:
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            v = base + spread * st.smooth_noise(seed, x, y, cell) + grain * 0.5 * st.noise(seed + 1, x, y)
            lvl = max(0.0, min(len(ramp) - 1.001, v))
            i = int(lvl)
            img.putpixel((x, y), st.blend(ramp[i], ramp[i + 1], lvl - i))
    return img


def crown_gold() -> Image.Image:
    """Altes Gold, oben heller; in den unteren drei Zeilen (das Band) eine Gravur aus Rauten zwischen zwei Linien."""
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            v = 3.6 + (1 - y / 15) * 0.9 + 0.55 * st.smooth_noise(311, x, y, 3.0) + 0.25 * st.noise(313, x, y)
            lvl = max(0.0, min(5.999, v))
            i = int(lvl)
            img.putpixel((x, y), st.blend(GOLD[i], GOLD[i + 1], lvl - i))
    px = img.load()
    for x in range(16):
        px[x, 13] = GOLD[5]
        px[x, 15] = GOLD[2]
        px[x, 14] = GOLD[2] if x % 4 == 1 else GOLD[3] if x % 4 in (0, 2) else GOLD[4]
    return img


def crown_velvet() -> Image.Image:
    img = _noise_img(VELVET, 3.0, 0.9, 401, cell=2.5)
    px = img.load()
    # der Flor: feine helle Fäden
    for y in range(16):
        for x in range(16):
            if (x * 3 + y * 5) % 11 == 0:
                px[x, y] = st.blend(px[x, y], VELVET[5], 0.45)
    return img


def gem_texture(ramp: list, seed: int) -> Image.Image:
    """Ein Edelstein: tiefe Farbe mit Lichtpunkten (die Steine sind ein, zwei Pixel groß – je Pixel ein anderer Schimmer)."""
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            n = st.noise(seed, x, y)
            lvl = 4 if n > 0.55 else 3 if n > -0.4 else 2
            if (x + y) % 5 == 0 and n > 0.2:
                lvl = 6
            img.putpixel((x, y), ramp[lvl])
    return img


def crown_pearl() -> Image.Image:
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            n = st.noise(509, x, y)
            lvl = 6 if n > 0.75 else 4 if n < -0.6 else 5
            img.putpixel((x, y), PEARL[lvl])
    return img


LIMESTONE = st.ramp("#e2d6bc", dark=0.42, light=0.98)
LAPIS = st.ramp("#2c4c9e", dark=0.2, light=0.85)
TURQUOISE = st.ramp("#2f9e96", dark=0.25, light=0.9)
OCHRE_RED = st.ramp("#a83a26", dark=0.2, light=0.85)
SKIN = st.ramp("#b8743e", dark=0.25, light=0.9)


def statuette_stone() -> Image.Image:
    """Kalkstein, fein gekörnt, hier und da ein Rest Farbe."""
    img = _noise_img(LIMESTONE, 3.9, 0.5, 601, cell=2.0)
    px = img.load()
    for y in range(16):
        for x in range(16):
            if st.noise(607, x, y) > 0.86:
                px[x, y] = LIMESTONE[3]
    return img


def statuette_paint() -> Image.Image:
    """
    Die Bemalung in Zeilen (die UV folgen der Höhe, v = 16 − y): oben die Streifen des Kopftuchs (Gold und Lapis im Wechsel), darunter
    der Halskragen (Türkis mit Goldperlen), weiter unten der Gürtel (Rot und Gold).
    """
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            if y <= 4:
                c = GOLD[5] if y % 2 == 0 else LAPIS[3]
            elif y == 5:
                c = GOLD[5] if x % 2 == 0 else TURQUOISE[4]
            elif y == 6:
                c = TURQUOISE[3]
            elif y == 7:
                c = OCHRE_RED[3]
            elif y == 8:
                c = GOLD[4] if x % 3 else OCHRE_RED[4]
            else:
                c = LAPIS[3] if (x + y) % 2 else LAPIS[2]
            px[x, y] = c
    return img


def statuette_skin() -> Image.Image:
    return _noise_img(SKIN, 3.6, 0.45, 701, cell=2.0)


def statuette_face() -> Image.Image:
    """Das Gesicht (oben links, 3 x 3): Stirn, die mit Kohle umrandeten Augen, der rote Mund; der Rest wie die Haut."""
    img = statuette_skin()
    px = img.load()
    for x in range(3):
        px[x, 0] = SKIN[4]
    px[0, 1] = (24, 20, 26, 255)
    px[1, 1] = SKIN[4]
    px[2, 1] = (24, 20, 26, 255)
    px[0, 2] = SKIN[3]
    px[1, 2] = OCHRE_RED[3]
    px[2, 2] = SKIN[3]
    return img


def images() -> dict[str, Image.Image]:
    return {
        "item/ancient_coin.png": coin(),
        "item/clay_tablet.png": tablet(),
        "item/crown_circlet.png": circlet(),
        "item/crown_spike.png": spike(),
        "item/crown_gem.png": gem(),
        "item/crown_lily.png": lily(),
        "item/ancient_crown.png": crown(),
        "block/archaeology/crown_gold.png": crown_gold(),
        "block/archaeology/crown_velvet.png": crown_velvet(),
        "block/archaeology/crown_ruby.png": gem_texture(RUBY, 801),
        "block/archaeology/crown_sapphire.png": gem_texture(SAPPHIRE, 803),
        "block/archaeology/crown_pearl.png": crown_pearl(),
        "block/archaeology/statuette_stone.png": statuette_stone(),
        "block/archaeology/statuette_paint.png": statuette_paint(),
        "block/archaeology/statuette_skin.png": statuette_skin(),
        "block/archaeology/statuette_face.png": statuette_face(),
    }


def preview(target: Path) -> None:
    imgs = images()
    zoom = 10
    cell = 16 * zoom + 8
    cols = 8
    rows = (len(imgs) + cols - 1) // cols
    sheet = Image.new("RGBA", (cols * cell, rows * cell), (139, 139, 139, 255))
    for i, img in enumerate(imgs.values()):
        big = img.resize((16 * zoom, 16 * zoom), Image.NEAREST)
        sheet.alpha_composite(big, ((i % cols) * cell + 4, (i // cols) * cell + 4))
    sheet.save(target)
    print(target)


def main() -> None:
    if len(sys.argv) >= 3 and sys.argv[1] == "--preview":
        preview(Path(sys.argv[2]))
        return
    for rel, img in images().items():
        path = TEX / rel
        path.parent.mkdir(parents=True, exist_ok=True)
        img.save(path)
    print(f"{len(images())} Bilder geschrieben")


if __name__ == "__main__":
    main()

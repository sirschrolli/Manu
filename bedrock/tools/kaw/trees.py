"""Die Bäume von Minecraft in neuer Gestalt (Java: worldgen/tree/ModTrees). Ein Stamm teilt sich in Äste, kann sich neigen und spreizt am Fuß Wurzeln;
an den Enden der Äste sitzt das Laub in der Form der Art: Wolke, Etagen, Schirm oder hängende Kuppel. Dieselben Maße wie in Java, aus festem Zufall.

  grow("oak_tree", 0) -> Tree, zu lesen wie ein aufgezeichnetes Muster (structures.Sample): palette, merged()"""
from __future__ import annotations

import math
from random import Random

import numpy as np

SIDES = {"east": (1, 0), "south": (0, 1), "west": (-1, 0), "north": (0, -1)}
AROUND = [(1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)]


def _round(value: float) -> int:
    return math.floor(value + 0.5)


# ------------------------------------------------------------------------------------------------------------ Das Laub: was gewünscht ist, rund um eine Stelle
def _disc(want: set, rng, at, y: int, r: float, fringe: tuple, c: float) -> None:
    reach = math.ceil(r) + 1
    for dx in range(-reach, reach + (2 if c else 1)):
        for dz in range(-reach, reach + (2 if c else 1)):
            if math.hypot(dx - c, dz - c) <= r + fringe[0] - rng.random() * fringe[1]:
                want.add((at[0] + dx, at[1] + y, at[2] + dz))


def _hang(want: set, rng, at, reach: int, top: int, bottom: int, chance: float, longest: int, inner: float, c: float) -> None:
    """Zweige, die vom Rand der Krone herabhängen."""
    for dx in range(-reach, reach + (2 if c else 1)):
        for dz in range(-reach, reach + (2 if c else 1)):
            if not chance or math.hypot(dx - c, dz - c) < inner:
                continue
            for dy in range(bottom, top + 1):
                x, y, z = at[0] + dx, at[1] + dy, at[2] + dz
                if (x, y, z) not in want:
                    continue
                if (x, y - 1, z) not in want and rng.random() < chance:
                    want.update((x, y - k, z) for k in range(1, rng.randint(1, longest) + 1))
                break


def cloud(want, rng, at, radius, height, c, hang=0.0):
    """Eine Wolke aus drei, vier runden Ballen (Eiche, Birke, Schwarzeiche)."""
    r, ry = radius + 0.5, max(1.2, height / 2 + 0.2)
    blobs = [(c, ry * 0.25, c, r, ry)]
    for _ in range(rng.randint(2, 3)):
        a, d = rng.random() * math.tau, r * (0.45 + rng.random() * 0.25)
        blobs.append((c + math.cos(a) * d, (rng.random() - 0.35) * ry, c + math.sin(a) * d, r * 0.62, ry * 0.78))
    reach, up = math.ceil(r * 1.35) + 1, math.ceil(ry * 1.3) + 1
    for dy in range(-up, up + 1):
        for dx in range(-reach, reach + (2 if c else 1)):
            for dz in range(-reach, reach + (2 if c else 1)):
                near = min(((dx - x) / w) ** 2 + ((dy - y) / h) ** 2 + ((dz - z) / w) ** 2 for x, y, z, w, h in blobs)
                if near <= 1 - rng.random() * 0.24:
                    want.add((at[0] + dx, at[1] + dy, at[2] + dz))
    _hang(want, rng, at, reach, up, -up, hang, 2, r * 0.45, c)


def tiers(want, rng, at, radius, height, c, spacing=2, droop=0.5):
    """Etagen, die nach unten breiter werden (Fichte)."""
    want.update((at[0] + dx, at[1], at[2] + dz) for dx in range(2 if c else 1) for dz in range(2 if c else 1))
    if rng.random() < 0.5:
        want.add((at[0], at[1] + 1, at[2]))
    count = max(1, (height - 1) // spacing)
    for depth in range(1, height + 1):
        tier, step = divmod(depth - 1, spacing)
        wide = 1.2 + (radius - 0.7) * min(1.0, (tier + 1) / count)
        r = wide if step == spacing - 1 else max(0.6, wide - (spacing - 1 - step) * 1.15)
        reach = math.ceil(r) + 1
        for dx in range(-reach, reach + (2 if c else 1)):
            for dz in range(-reach, reach + (2 if c else 1)):
                d = math.hypot(dx - c, dz - c)
                if d > r + 0.35 - rng.random() * 0.45:
                    continue
                x, y, z = at[0] + dx, at[1] - depth + 1, at[2] + dz
                want.add((x, y, z))
                if step == spacing - 1 and d > r - 1.2 and rng.random() < droop:
                    want.add((x, y - 1, z))


def umbrella(want, rng, at, radius, height, c):
    """Ein flacher Schirm (Akazie, Kiefer, Urwaldbaum)."""
    r = radius + 0.6
    want.update((at[0] + dx, at[1] - 1, at[2] + dz) for dx in range(-1, 3 if c else 2) for dz in range(-1, 3 if c else 2) if abs(dx - c) + abs(dz - c) <= 1.5)
    for dy in range(height):
        _disc(want, rng, at, dy, r if dy == 0 else r - dy * (r / height) * 0.85 - 0.3, (0.3, 0.6), c)


def weeping(want, rng, at, radius, height, c, hang=0.6):
    """Eine Kuppel, von deren Rand Zweige herabhängen (Kirsche, Sumpfeiche)."""
    r = radius + 0.5
    for dy in range(-1, height + 1):
        _disc(want, rng, at, dy, r * (0.75 if dy < 0 else math.sqrt(max(0.0, 1 - (dy / (height + 0.6)) ** 2))), (0.3, 0.5), c)
    _hang(want, rng, at, math.ceil(r) + 1, height, -1, hang, 3, r * 0.6, c)


# ------------------------------------------------------------------------------------------------------------------------------------- Die Arten (wie in Java)
#: Holz, Höhe (fest, dazu, dazu), Äste: Zahl, Länge, ab welchem Teil der Höhe, Anstieg; Knie, Wurzeln, 2 × 2 dick; Laub: Form, Halbmesser, Höhe, mehr
KINDS = {
    "oak_tree": ("oak", (4, 2, 1), ((2, 3), (2, 2), 0.65, 0.9), (0, 1), (0, 2), False, (cloud, (2, 2), (4, 4), {})),
    "great_oak_tree": ("oak", (6, 3, 2), ((4, 5), (3, 4), 0.45, 0.75), (0, 1), (1, 3), False, (cloud, (2, 3), (3, 4), {})),
    "birch_tree": ("birch", (6, 2, 1), ((1, 2), (1, 1), 0.6, 1.4), (0, 1), (0, 0), False, (cloud, (2, 2), (4, 5), {"hang": 0.3})),
    "tall_birch_tree": ("birch", (6, 2, 6), ((1, 2), (1, 1), 0.6, 1.4), (0, 1), (0, 0), False, (cloud, (2, 2), (4, 5), {"hang": 0.3})),
    "spruce_tree": ("spruce", (7, 3, 2), ((0, 0), (1, 1), 0.5, 0.5), (0, 0), (0, 1), False, (tiers, (3, 3), (1, 2), {"spacing": 2, "droop": 0.5})),
    "pine_tree": ("spruce", (9, 4, 1), ((2, 3), (1, 2), 0.8, 0.8), (0, 1), (0, 0), False, (umbrella, (2, 2), (2, 2), {})),
    "pine_giant": ("spruce", (13, 2, 12), ((3, 4), (2, 3), 0.8, 0.6), (0, 0), (3, 5), True, (umbrella, (2, 3), (3, 3), {})),
    "spruce_giant": ("spruce", (13, 2, 12), ((0, 0), (1, 1), 0.5, 0.5), (0, 0), (3, 5), True, (tiers, (4, 5), (3, 6), {"spacing": 3, "droop": 0.7})),
    "jungle_tree": ("jungle", (7, 6, 0), ((2, 3), (2, 3), 0.6, 0.5), (0, 0), (2, 4), False, (umbrella, (2, 3), (2, 2), {})),
    "jungle_giant": ("jungle", (10, 2, 19), ((3, 5), (3, 4), 0.55, 0.45), (0, 0), (4, 7), True, (umbrella, (3, 4), (2, 2), {})),
    "acacia_tree": ("acacia", (3, 2, 1), ((3, 4), (3, 4), 0.85, 0.55), (0, 1), (0, 0), False, (umbrella, (2, 3), (2, 2), {})),
    "dark_oak_giant": ("dark_oak", (5, 2, 1), ((3, 4), (2, 3), 0.5, 0.5), (0, 1), (2, 4), True, (cloud, (3, 3), (3, 3), {})),
    "pale_oak_giant": ("pale_oak", (5, 2, 1), ((3, 4), (2, 3), 0.5, 0.55), (0, 1), (2, 4), True, (cloud, (3, 3), (3, 3), {"hang": 0.3})),
    "swamp_oak_tree": ("oak", (4, 3, 0), ((2, 3), (2, 3), 0.5, 0.45), (1, 2), (1, 3), False, (weeping, (3, 3), (2, 2), {"hang": 0.35})),
    "cherry_tree": ("cherry", (5, 2, 1), ((2, 3), (3, 4), 0.55, 0.5), (0, 1), (0, 0), False, (weeping, (3, 3), (2, 2), {"hang": 0.6})),
}
#: Dieselbe Gestalt, mit Ranken (am Stamm, am Laub) und Kakaobohnen behängt – so wachsen sie in der Welt, aus Setzlingen ohne
DRESSED = {"jungle_vine_tree": ("jungle_tree", True, 0.2), "jungle_vine_giant": ("jungle_giant", True, 0.0), "swamp_oak_tree": ("swamp_oak_tree", False, 0.0)}
#: Ohne eigene Krone oben am Stamm: Die Akazie trägt nur Schirme auf den Ästen.
BARE = {"acacia_tree"}


class Tree:
    """Ein gewachsener Baum, zu lesen wie ein aufgezeichnetes Muster."""

    def __init__(self, name: str, cells: dict):
        self.name, palette = name, sorted(set(cells.values()))
        self.data = {"palette": palette, "block_entities": [], "entities": []}
        low = np.min(list(cells), axis=0)
        self.cells = np.full(np.max(list(cells), axis=0) - low + 1, -1, np.int32)
        for at, state in cells.items():
            self.cells[tuple(np.subtract(at, low))] = palette.index(state)
        self.corner = tuple(int(v) for v in low)

    def merged(self):
        return self.corner, self.cells


def _dress(rng, logs: dict, leaves: set, trunk: bool, cocoa: float) -> dict:
    """Ranken am Laub (jede vierte Seite, bis vier Blöcke lang), am Stamm (zwei von drei Seiten) und Kakaobohnen."""
    more = {}
    free = lambda p: p not in logs and p not in leaves and p not in more and p[1] >= 0

    def vine(at, side):
        more[at] = "minecraft:vine[" + ",".join(f"{k}={str(k == side).lower()}" for k in ("east", "north", "south", "up", "west")) + "]"

    if cocoa and rng.random() < cocoa * 3:      # hier je Spielart statt je Baum: Zwei von sechs tragen Bohnen
        for x, y, z in [p for p in logs if p[1] <= 2]:
            for side, (dx, dz) in SIDES.items():
                if rng.random() <= 0.25 and free((x - dx, y, z - dz)):
                    more[x - dx, y, z - dz] = f"minecraft:cocoa[age={rng.randint(0, 2)},facing={side}]"
    if trunk:
        for x, y, z in list(logs):
            for side, (dx, dz) in SIDES.items():
                if rng.random() < 2 / 3 and free((x - dx, y, z - dz)):
                    vine((x - dx, y, z - dz), side)
    for x, y, z in sorted(leaves):
        for side, (dx, dz) in SIDES.items():
            at = (x - dx, y, z - dz)
            if rng.random() < 0.25 and free(at):
                for k in range(5):
                    if not free((at[0], y - k, at[2])):
                        break
                    vine((at[0], y - k, at[2]), side)
    return more


def grow(name: str, n: int) -> Tree:
    shown, (name, trunk, cocoa) = name, DRESSED.get(name, (name, None, 0.0))
    wood, (base, a, b), (branches, length, begin, rise), lean, roots, thick, (shape, radius, tall, more) = KINDS[name]
    rng = Random(f"{name}/{n}")
    height = base + rng.randint(0, a) + rng.randint(0, b)
    crown = max(4, height - rng.randint(*tall)) if shape is tiers else rng.randint(*tall)
    size, w = rng.randint(*radius), 2 if thick else 1
    c = 0.5 if thick else 0.0
    logs = {}

    def log(x, y, z, axis="y"):
        logs.setdefault((x, y, z), f"minecraft:{wood}_log[axis={axis}]")

    def root(x, y, z, axis="y"):       # ringsum Rinde: Von oben sähe man sonst Jahresringe, als wäre dort gesägt worden
        logs.setdefault((x, y, z), f"minecraft:{wood}_wood[axis={axis}]")

    def column(x, y, z, axis="y"):
        for dx in range(w):
            for dz in range(w):
                log(x + dx, y, z + dz, axis)

    # der Stamm, an den Knien um einen Block zur Seite gerückt
    knees = rng.randint(*lean)
    way = rng.choice(list(SIDES.values()))
    bends = {min(max(_round(height * (0.35 + 0.45 * k / (knees + 0.5))), 2), max(2, height - 2)) for k in range(1, knees + 1)}
    ox = oz = 0
    off = []
    for y in range(height):
        if y in bends:
            axis = "x" if way[0] else "z"
            column(ox, y, oz, axis)
            ox, oz = ox + way[0], oz + way[1]
            column(ox, y, oz, axis)
        else:
            column(ox, y, oz)
        off.append((ox, oz))
    off.append((ox, oz))
    # Wurzelanläufe
    sides = list(SIDES.values())
    rng.shuffle(sides)
    for k in range(rng.randint(*roots)):
        dx, dz = sides[k % 4]
        side = (k // 4) % 2 if thick else 0
        x = (1 if dx > 0 else 0 if dx < 0 else side) if thick else 0
        z = (1 if dz > 0 else 0 if dz < 0 else side) if thick else 0
        for s in range(1, (2 if thick else 1) + rng.randint(0, 1) + 1):
            root(x + dx * s, 0, z + dz * s, "x" if dx else "z")
            if s == 1 and thick and rng.random() < 0.5:
                root(x + dx, 1, z + dz)
    # ein Block tiefer steckt das Holz im Boden: Am Hang hängt so weder Wurzel noch Stamm in der Luft
    for x, y, z in [p for p in logs if p[1] == 0 and (thick or p[::2] != (0, 0))]:
        root(x, -1, z)
    # die Äste, in einer Spirale von unten nach oben
    spots, count, turn = [], rng.randint(*branches), rng.random() * math.tau
    for i in range(count):
        angle = turn + i * math.tau / count + (rng.random() - 0.5) * (math.pi / max(2, count))
        f = 0.5 if count == 1 else i / (count - 1)
        start = min(max(_round(height * (begin + (1 - begin) * 0.85 * f)) - rng.randint(0, 1), 1), height - 1)
        dx, dz = math.cos(angle), math.sin(angle)
        axis = "y" if rise > 1 else "x" if abs(dx) > abs(dz) else "z"
        for s in range(1, rng.randint(*length) + 1):
            at = (_round(off[start][0] + c + dx * (c + s)), start + _round(rise * s), _round(off[start][1] + c + dz * (c + s)))
            log(*at, axis)
        spots.append(((at[0], at[1] + 1, at[2]), 0, 0.0))
    if name not in BARE or not spots:       # über mehreren Ästen ist die Krone am Stamm ein wenig größer: so schließt sie sich
        spots.append(((ox, height, oz), 1 if len(spots) >= 2 else 0, c))
    # das Laub: nur, was über andere Blätter höchstens sechs Schritte vom Holz entfernt ist
    leaves = set()
    for at, bonus, middle in spots:
        want = set()
        shape(want, rng, at, max(1, size + bonus), crown, middle, **more)
        edge = {(x + i, y + j, z + k) for x, y, z in logs for i, j, k in AROUND} & want
        seen = set(edge)
        for _ in range(6):
            leaves |= {p for p in edge if p not in logs}
            edge = {(x + i, y + j, z + k) for x, y, z in edge if (x, y, z) not in logs for i, j, k in AROUND} & want - seen
            seen |= edge
    leaf = f"minecraft:{wood}_leaves[distance=1,persistent=false,waterlogged=false]"
    leaves = {p for p in leaves if p[1] >= 0}
    return Tree(shown, {**({} if trunk is None else _dress(rng, logs, leaves, trunk, cocoa)), **dict.fromkeys(leaves, leaf), **logs})

"""Formen für den Drachenfriedhof: Schädel mit Hörnern, Brustkörbe, Wirbelsäulen, Klauen und Flügelknochen riesiger Drachen, dazu Rostfelsen und verdorrte Bäume.

Jede Form ist höchstens ein Chunk groß und ein `Tree` (trees.py), also zu lesen wie ein aufgezeichnetes Muster; der Fuß liegt bei (0, 0, 0), das ist der erste freie Block
über dem Boden – alles darunter steckt in der Erde. Gerechnet wird mit Röhren entlang von Bögen und mit runden Körpern, erst am Ende in Blöcke gerundet; darum kann
jedes Gerippe in jede Richtung zeigen."""
from __future__ import annotations

import math
from random import Random

from .blauregen import K, M, REACH, _axis, _round, curve, path
from .trees import AROUND, Tree

BONE, HORN, FANG = f"{K}dragon_bone_block[axis={{}}]", f"{K}petrified_horn[axis={{}}]", f"{K}dragon_fang[facing={{}},waterlogged=false]"
SIDES = {(1, 0, 0): "east", (-1, 0, 0): "west", (0, 1, 0): "up", (0, -1, 0): "down", (0, 0, 1): "south", (0, 0, -1): "north"}


def cubic(a, b, c, d, n=14) -> list:
    return [tuple((1 - t) ** 3 * p + 3 * t * (1 - t) ** 2 * q + 3 * t * t * (1 - t) * r + t ** 3 * s for p, q, r, s in zip(a, b, c, d)) for t in (k / n for k in range(n + 1))]


def way(p, q) -> tuple:
    """Die Himmelsrichtung, in die es von p nach q vor allem geht."""
    d = [b - a for a, b in zip(p, q)]
    i = max(range(3), key=lambda k: abs(d[k]))
    return tuple((1 if d[i] > 0 else -1) if k == i else 0 for k in range(3))


class Bones:
    """Ein Gerippe im Entstehen. `yaw`: Drehung in Grad, `pitch`: wie weit die Nase sich senkt, `roll`: Neigung zur Seite; `lift`: hebt oder senkt alles."""

    def __init__(self, yaw=0.0, pitch=0.0, roll=0.0, lift=0.0):
        self.cells, self.lift = {}, lift
        (a, b, c) = (math.radians(v) for v in (yaw, pitch, roll))
        ry = ((math.cos(a), 0, math.sin(a)), (0, 1, 0), (-math.sin(a), 0, math.cos(a)))
        rz = ((math.cos(b), math.sin(b), 0), (-math.sin(b), math.cos(b), 0), (0, 0, 1))
        rx = ((1, 0, 0), (0, math.cos(c), -math.sin(c)), (0, math.sin(c), math.cos(c)))
        mul = lambda m, n: tuple(tuple(sum(m[i][k] * n[k][j] for k in range(3)) for j in range(3)) for i in range(3))  # noqa: E731
        self.turn = mul(ry, mul(rz, rx))

    def world(self, p) -> tuple:
        x, y, z = (sum(row[k] * p[k] for k in range(3)) for row in self.turn)
        return x, y + self.lift, z

    def local(self, p) -> tuple:
        q = (p[0], p[1] - self.lift, p[2])
        return tuple(sum(self.turn[k][i] * q[k] for k in range(3)) for i in range(3))

    def put(self, at, state, over=True) -> None:
        if max(abs(at[0]), abs(at[2])) <= REACH and (over or at not in self.cells):
            self.cells[at] = state

    def tube(self, points: list, r0: float, r1: float, kind=BONE, tip=None) -> None:
        """Eine Röhre entlang der Punkte (in eigenen Maßen), vorn r0, hinten r1 dick; `tip`: so viel vom Ende ist Horn (0: nichts), und ganz außen sitzt ein Zahn."""
        line = [self.world(p) for p in points]
        for k, (p, q) in enumerate(zip(line, line[1:])):
            t = k / (len(line) - 1)
            r, axis = r0 + (r1 - r0) * t, _axis(*(b - a for a, b in zip(p, q)))
            state = (HORN if tip and t > 1 - tip else kind).format(axis)
            for at, _ in path([p, q]):
                self.put(at, state, False)
            if r <= 0.62:
                continue
            reach = math.ceil(r)
            for m in (0, 0.5):
                c = tuple(a + (b - a) * m for a, b in zip(p, q))
                x0, y0, z0 = _round(c)
                for dx in range(-reach, reach + 1):
                    for dy in range(-reach, reach + 1):
                        for dz in range(-reach, reach + 1):
                            at = (x0 + dx, y0 + dy, z0 + dz)
                            if math.dist(at, c) <= r:
                                self.put(at, state, False)
        if tip is not None:
            self.point(line[-2], line[-1])

    def point(self, p, q) -> None:
        """Ein Zahn als Spitze an einem Ende."""
        d = way(p, q)
        at = _round(q)
        at = next((a for a in (at, tuple(v + w for v, w in zip(at, d))) if a not in self.cells), tuple(v + 2 * w for v, w in zip(at, d)))
        if tuple(v - w for v, w in zip(at, d)) in self.cells:
            self.put(at, FANG.format(SIDES[d]))

    def fang(self, p, down: bool) -> None:
        """Ein Zahn im Kiefer; er hält nur an Knochen."""
        x, y, z = _round(self.world(p))
        step = -1 if down else 1
        for k in range(3):       # vom Kiefer weg die erste freie Stelle
            at = (x, y + step * k, z)
            if at not in self.cells:
                if (x, at[1] - step, z) in self.cells and "fang" not in self.cells[x, at[1] - step, z]:
                    self.put(at, FANG.format("down" if down else "up"))
                return

    def solid(self, inside, low=-3, high=14) -> None:
        """Füllt, was `inside(x, y, z)` (in eigenen Maßen) eine Achse nennt; None: Luft."""
        for x in range(-REACH, REACH + 1):
            for z in range(-REACH, REACH + 1):
                for y in range(low, high):
                    axis = inside(*self.local((x, y, z)))
                    if axis:
                        d = [0, 0, 0]
                        d["xyz".index(axis)] = 1
                        self.put((x, y, z), BONE.format(_axis(*(sum(row[k] * d[k] for k in range(3)) for row in self.turn))))

    def shape(self, name: str) -> Tree:
        """Fertig: Was am Rand des Stücks abgeschnitten wurde und nun in der Luft hinge, fällt weg."""
        cells, near = self.cells, [(i, j, k) for i in (-1, 0, 1) for j in (-1, 0, 1) for k in (-1, 0, 1) if (i, j, k) != (0, 0, 0)]
        edge = {p for p in cells if p[1] <= 0}
        held = set(edge)
        while edge:
            edge = {(x + i, y + j, z + k) for x, y, z in edge for i, j, k in near} & cells.keys() - held
            held |= edge
        return Tree(name, {p: s for p, s in cells.items() if p in held})


# =================================================================================================================== Schädel
def skull(n: int, yaw: float, pitch=4.0, roll=0.0, sink=-1.2, size=0.92, jaw=13.0) -> Tree:
    """Ein Drachenschädel, die Nase nach +x: Schädeldecke, Augenhöhlen, Schnauze mit Zähnen, offener Unterkiefer, zwei geschwungene Hörner. In Augen und Rachen glühen
    Knochenblüten."""
    b = Bones(yaw, pitch, roll, -sink)
    ball = lambda x, y, z, c, r: sum(((v - m) / s) ** 2 for v, m, s in zip((x, y, z), c, r))  # noqa: E731
    lerp = lambda a, c, t: a + (c - a) * max(0.0, min(1.0, t))  # noqa: E731
    wide = lambda x: lerp(2.9, 1.85, (x + 1) / 4.5) if x < 4 else lerp(1.75, 2.05, (x - 4) / 2.5) if x < 6.6 else 2.05 - (x - 6.6) * 0.75  # noqa: E731
    top = lambda x: lerp(5.9, 4.0, (x + 0.5) / 5) if x < 5 else 4.0 + 0.55 * math.sin(min(math.pi, (x - 5) * 1.15))  # noqa: E731
    hinge, open_ = (-3.4, 2.3), math.radians(jaw)

    def upper(x, y, z):
        a = abs(z)
        if ball(x, y, a, (0.3, 4.75, 3.0), (1.45, 1.2, 1.7)) < 1 or ball(x, y, a, (6.9, 4.7, 1.5), (0.85, 0.7, 0.8)) < 1:       # Augen, Nüstern
            return None
        if ball(x, y, a, (-0.1, 6.1, 2.2), (2.3, 0.75, 0.95)) < 1:       # Brauen
            return "x"
        if ball(x, y, z, (-2.6, 4.4, 0), (3.2, 2.7, 3.3)) < 1:
            return None if ball(x, y, z, (-2.3, 4.0, 0), (2.1, 1.6, 2.0)) < 1 or y < 2.4 and a < 1.6 else "y"
        if -1.6 < x < 8.2 and 2.35 < y < top(x) and a < wide(x) * (1 - 0.35 * max(0.0, (y - 3.4) / 2.6) ** 2):
            return None if y < 3.5 and a < wide(x) - 1.05 and x < 7 else "x"       # der Gaumen ist hohl
        if ball(x, y, a, (-1.4, 3.0, 2.9), (2.3, 0.8, 0.75)) < 1:       # Jochbein
            return "x"
        return None

    def lower(x, y, z):
        dx, dy, a = x - hinge[0], y - hinge[1], abs(z)
        u, v = dx * math.cos(open_) - dy * math.sin(open_), dx * math.sin(open_) + dy * math.cos(open_)       # der Kiefer hängt um das Gelenk nach unten
        if not (-0.4 < u < 10.9 and -2.3 < v < -1.05):
            return None
        w = wide(u + hinge[0])
        return "x" if w - 1.05 < a < w + 0.05 or u > 9.3 and a < w else None

    def inside(x, y, z):
        x, y, z = x / size, y / size, z / size
        return upper(x, y, z) or lower(x, y, z)

    b.solid(inside, -4, 12)
    s = lambda *p: tuple(v * size for v in p)  # noqa: E731
    for side in (-1, 1):
        if n % 3 == 2 and side == 1:       # ein Horn ist abgebrochen
            b.tube(curve(s(-3.4, 6.2, 2.1), s(-4.6, 7.2, 2.8), s(-5.0, 8.0, 3.1), 5), 1.2, 1.0, HORN)
        else:
            b.tube(cubic(s(-3.2, 6.0, 2.0 * side), s(-5.6, 7.6, 3.4 * side), s(-6.6, 9.6, 4.4 * side), s(-4.6, 11.8, 4.6 * side)), 1.25, 0.5, HORN, tip=1.0)
        b.tube(curve(s(-3.8, 3.4, 3.0 * side), s(-5.2, 3.8, 3.9 * side), s(-6.2, 4.8, 4.4 * side), 5), 0.7, 0.5, HORN, tip=1.0)
        for x in (1.6, 3.3, 5.0, 6.6):
            b.fang(s(x, 2.9, (wide(x) - 0.45) * side), True)
        for u in (4.6, 6.4, 8.2, 9.9):       # im Unterkiefer, nach oben
            x, y = hinge[0] + u * math.cos(open_) - 1.2 * math.sin(open_), hinge[1] - u * math.sin(open_) - 1.2 * math.cos(open_)
            b.fang(s(x, y, (wide(u + hinge[0]) - 0.5) * side), False)
    b.tube(curve(s(-4.2, 3.6, 0), s(-6.2, 3.0, 0.4), s(-6.8, -1.6, 0.8), 8), 1.25, 0.9)       # die ersten Halswirbel stützen den Kopf
    # Glut in Augen und Rachen: Knochenblüten auf dem Knochen
    spots = [s(0.3, 4.0, 2.5), s(0.3, 4.0, -2.5), s(-1.5, 3.2, 0)]
    for p in spots:
        x, y, z = _round(b.world(p))
        for dy in (1, 0, -1, -2):
            at = (x, y + dy, z)
            if at not in b.cells and "bone" in b.cells.get((x, y + dy - 1, z), ""):
                b.put(at, f"{K}bone_bloom")
                break
    return b.shape("dragon_skull")


# =================================================================================================================== Brustkorb und Wirbelsäule
def spikes(b: Bones, x: float, y: float, high: int, lean=0.35) -> None:
    """Der Dornfortsatz eines Wirbels: ein, zwei Blöcke hoch, oben ein Zahn."""
    b.tube([(x, y, 0), (x - lean * high * 0.5, y + high, 0)], 0.5, 0.5)
    b.point(b.world((x - lean * high * 0.5, y + high - 1, 0)), b.world((x - lean * high * 0.5, y + high, 0)))


def cage(n: int, yaw: float, pairs=7, high=9.0, wide=5.2, sink=0.5, pitch=0.0) -> Tree:
    """Rippen, die wie die Spanten eines Schiffs aus der Erde ragen: Der Drache liegt auf dem Rücken, oben ist der Brustkorb offen."""
    rng, b = Random(f"cage {n}"), Bones(yaw, pitch, rng_roll(n), -sink)
    for i in range(pairs):
        x = (i - (pairs - 1) / 2) * 2.05
        grow = math.sin(math.pi * (i + 1.1) / (pairs + 1.2)) ** 0.7
        for side in (-1, 1):
            h, w = high * grow * rng.uniform(0.9, 1.05), wide * (0.55 + 0.45 * grow)
            bend = cubic((x, -0.6, 0.6 * side), (x - 0.2, -0.6, w * 1.25 * side), (x - 0.6, h * 0.72, w * 1.3 * side), (x - 1.3, h, w * 0.34 * side), 18)
            if rng.random() < 0.13:       # gebrochen
                b.tube(bend[:rng.randint(8, 12)], 0.8, 0.6)
            else:
                b.tube(bend, 0.85 if h > 6 else 0.6, 0.5, tip=0)
    for k in range(29):
        x = (k - 14) / 2
        b.tube([(x, 0.15 if k % 4 else 0.45, 0), (x + 0.5, 0.15, 0)], 0.75 if k % 4 else 1.05, 0.75)
    return b.shape("dragon_ribs")


def rng_roll(n: int) -> float:
    return (0, 5, -6, 9)[n % 4]


def arches(n: int, yaw: float, pairs=6, high=7.4, wide=4.9, drop=0.9) -> Tree:
    """Der Drache liegt auf dem Bauch: Die Wirbelsäule läuft oben entlang, die Rippen stehen als Bögen zu beiden Seiten – man kann hindurchgehen."""
    rng, b = Random(f"arches {n}"), Bones(yaw, drop, 0, 0)
    ridge = lambda x: high - 0.035 * x * x  # noqa: E731
    for i in range(pairs):
        x = (i - (pairs - 1) / 2) * 2.4
        grow, y = 0.72 + 0.28 * math.sin(math.pi * (i + 0.8) / (pairs + 0.6)), ridge(x)
        for side in (-1, 1):
            w = wide * grow
            bend = cubic((x, y, 0.4 * side), (x, y + 0.7, w * 1.05 * side), (x - 0.7, y * 0.5, w * 1.35 * side), (x - 0.3, -1.6, w * 0.82 * side), 18)
            if rng.random() < 0.12:
                b.tube(bend[:rng.randint(7, 10)], 0.7, 0.5, tip=0)
            else:
                b.tube(bend, 0.72, 0.6)
        spikes(b, x, y + 0.6, 2 if grow > 0.85 else 1)
    b.tube([(k / 2, ridge(k / 2), 0) for k in range(-15, 16)], 1.05, 1.05)
    return b.shape("dragon_arches")


def tail(n: int, yaw: float, start: float, end: float, bend=2.6, big=1.05) -> Tree:
    """Ein Stück Wirbelsäule, das sich schlängelnd in die Erde senkt: vorn `start`, hinten `end` hoch, nach hinten dünner."""
    rng, b = Random(f"tail {n}"), Bones(yaw)
    line = []
    for k in range(31):
        t, x = k / 30, k / 2 - 7.5
        line.append((x, start + (end - start) * t ** 0.8 + 0.25 * math.sin(k * 1.1), bend * math.sin(t * 4.2 + n) * t))
    b.tube(line, big, 0.55)
    for k in range(2, 30, 4):
        x, y, z = line[k]
        size = big * (1 - 0.45 * k / 30)
        if y > -0.6:
            high = 2 if size > 0.85 else 1
            up = b.world((x, y + size * 0.6, z)), b.world((x, y + size * 0.6 + high, z))
            b.tube([(x, y, z), (x, y + size * 0.6 + high - 0.6, z)], 0.5, 0.5)
            b.point(*up)
            for side in (-1, 1):       # Querfortsätze
                b.tube([(x, y, z), (x, y - 0.2, z + (1.6 * size) * side)], 0.5, 0.5)
    return b.shape("dragon_tail")


# =================================================================================================================== Klaue und Flügel
def claw(n: int, yaw: float) -> Tree:
    """Eine Klaue, die aus der Erde greift: vier Finger und ein Daumen, die Krallen aus Horn."""
    rng, b = Random(f"claw {n}"), Bones(yaw, 0, 0, -0.4)
    b.tube([(-0.6, -2, 0), (0, 0.4, 0)], 2.0, 2.4)
    for k, (angle, high) in enumerate(((-62, 7.6), (-22, 9.4), (20, 9.8), (60, 8.0), (178, 6.0))):
        a = math.radians(angle + rng.uniform(-6, 6))
        c, s, h = math.cos(a), math.sin(a), high * rng.uniform(0.92, 1.06)
        at = lambda r, y: (r * c, y, r * s)  # noqa: E731, B023
        b.tube(cubic(at(1.6, 0.8), at(5.6, h * 0.35), at(6.4, h * 0.95), at(3.0 if k < 4 else 3.6, h), 16), 1.0, 0.6, tip=0.36)
    return b.shape("dragon_claw")


def wing(n: int, yaw: float) -> Tree:
    """Ein halb versunkener Flügel: Oberarm und Unterarm ragen auf, vom Handgelenk fächern lange Fingerknochen zurück in die Erde."""
    rng, b = Random(f"wing {n}"), Bones(yaw, 0, 0, 0)
    elbow, wrist = (-4.6, 7.6, 0.4), (0.4, 11.0, 0.0)
    b.tube(curve((-6.6, -2, 0.8), (-6.4, 4.5, 0.8), elbow, 8), 1.05, 0.95)
    b.tube(curve(elbow, (-3.0, 10.4, 0.2), wrist, 8), 0.95, 0.85)
    b.tube([wrist, (1.2, 12.4, 0), (1.0, 13.4, 0)], 0.5, 0.5, HORN, tip=1.0)
    for k, (x, z, up) in enumerate(((6.8, 1.2, 10.6), (4.6, 3.4, 8.8), (1.6, 4.8, 7.4), (-1.8, 4.6, 6.2))):
        bow = ((wrist[0] + x) / 2 + 1.6, up, (wrist[2] + z) / 2 + 0.6)
        line = curve(wrist, bow, (x, -1.4, z), 14)
        if k == 2 and n % 2:       # einer ist abgebrochen, das Ende liegt daneben
            b.tube(line[:8], 0.72, 0.5, tip=0)
        else:
            b.tube(line, 0.75, 0.5)
    return b.shape("dragon_wing")


def tusk(n: int) -> Tree:
    """Kleine Reste: ein, zwei Rippenspitzen oder ein Horn, die einzeln aus der Erde ragen, und ein paar Splitter."""
    rng, b = Random(f"tusk {n}"), Bones(rng_yaw := n * 57 % 360)
    assert rng_yaw >= 0
    for k in range(1 + n % 2):
        z, h = k * 2.4 - 0.6, rng.uniform(3.6, 6.4)
        kind = HORN if n % 3 == 1 else BONE
        b.tube(curve((-2.4, -1.5, z), (-2.8, h * 0.85, z), (0.8 + rng.random(), h, z), 10), 0.8, 0.5, kind, tip=0 if kind is BONE else 1.0)
    for _ in range(rng.randint(2, 4)):
        x, z = rng.randint(-4, 4), rng.randint(-4, 4)
        b.put((x, 0, z), rng.choice((FANG.format("up"), f"{K}dragon_bone_slab[type=bottom,waterlogged=false]", BONE.format(rng.choice("xz")))), False)
    return b.shape("bone_shards")


def hoard(n: int) -> Tree:
    """Was der Drache bewachte: ein flacher Haufen Knochensand unter den Rippen, darin eine halb versunkene Truhe und Stellen, an denen sich das Pinseln lohnt."""
    rng = Random(f"hoard {n}")
    cells, spots = {}, []
    for x in range(-3, 4):
        for z in range(-2, 3):
            if (x / 3.4) ** 2 + (z / 2.4) ** 2 > 1.05 - rng.random() * 0.2:
                continue
            cells[x, -2, z] = f"{K}rust_rock"
            cells[x, -1, z] = f"{K}bone_sand"
            if rng.random() < 0.24:
                spots.append((x, -1, z))
    chest = (rng.choice((-1, 1)), 0, 0)
    cells[chest] = f"{M}chest[facing={rng.choice(('north', 'south'))},type=single,waterlogged=false]"
    state = f"{M}suspicious_sand[dusted=0]"
    for p in spots[:4]:
        if p[::2] != chest[::2]:
            cells[p] = state
    cells[chest[0], 0, 1], cells[-chest[0], 0, -1] = f"{K}dragon_bone_slab[type=bottom,waterlogged=false]", f"{K}bone_bloom"
    out = Tree("dragon_hoard", cells)
    out.data["block_entities"] += [{"pos": list(chest), "nbt": {"id": "minecraft:chest", "LootTable": f"{K}chests/site/dragon_graveyard"}}] + [
        {"pos": list(p), "nbt": {"id": "minecraft:brushable_block", "LootTable": f"{K}archaeology/dragon_graveyard"}} for p in spots[:4] if cells[p] == state]
    return out


# =================================================================================================================== Fels und Holz
def spire(n: int) -> Tree:
    """Eine verwitterte Nadel aus Rostfels: Bänder verschiedener Härte, unter dem Hut ein schmaler Hals."""
    rng = Random(f"rust spire {n}")
    high, foot, cells = 6 + n * 5 % 9 + rng.randint(0, 2), 2.0 + rng.random() * 1.1, {}
    lean, turn, p = rng.uniform(0, 0.16), rng.random() * math.tau, rng.random() * math.tau
    for y in range(-2, high + 1):
        t = max(0.0, y / high)
        r = foot * (1 - 0.55 * math.sin(math.pi * min(1.0, t * 1.12)) ** 1.4) * (1.0 if t < 0.8 else 1.18 - 0.9 * (t - 0.8) * 2)
        band = f"{M}dripstone_block" if (y + n) % 7 == 3 and y < high - 1 else f"{M}granite" if (y + 2 * n) % 9 == 5 else f"{K}rust_rock"
        cx, cz = math.cos(turn) * lean * max(0, y), math.sin(turn) * lean * max(0, y)
        for x in range(-6, 7):
            for z in range(-6, 7):
                a = math.atan2(z - cz, x - cx)
                if math.hypot(x - cx, z - cz) <= r * (1 + 0.16 * math.sin(3 * a + p + y * 0.4)) + 0.15 - rng.random() * 0.25:
                    cells[x, y, z] = band
    return Tree("rust_spire", cells)


def boulder(n: int) -> Tree:
    """Ein Brocken Rostfels; in jedem zweiten steckt ein Fossil."""
    rng = Random(f"rust boulder {n}")
    a, b, c, cells = (rng.uniform(1.6, 2.9) for _ in range(3)), None, None, {}
    a, b, c = a
    for x in range(-4, 5):
        for y in range(-2, 4):
            for z in range(-4, 5):
                if (x / a) ** 2 + ((y - 0.2) / min(b, 2.4)) ** 2 + (z / c) ** 2 <= 1.05 - rng.random() * 0.16:
                    cells[x, y, z] = f"{M}granite" if y < 1 and rng.random() < 0.12 else f"{K}rust_rock"
    skin = [p for p in cells if p[1] >= 0 and any((p[0] + i, p[1] + j, p[2] + k) not in cells for i, j, k in AROUND)]
    if n % 2 == 0:
        for p in rng.sample(skin, min(len(skin), 2 + n % 3)):
            cells[p] = f"{K}rust_dragon_fossil"
    return Tree("rust_boulder", cells)


def dead_tree(n: int) -> Tree:
    """Ein verdorrter Baum: ein krummer Stamm, wenige lange Äste, die sich gabeln und außen zu dünnem Gezweig werden."""
    rng = Random(f"withered {n}")
    logs, thin, high = {}, set(), rng.randint(5, 8)
    wood = lambda at, axis: logs.setdefault(at, f"{K}withered_log[axis={axis}]")  # noqa: E731
    turn, bend = rng.random() * math.tau, rng.uniform(1.0, 2.2)
    line = curve((0, 0, 0), (math.cos(turn) * bend * 1.7, high * 0.5, math.sin(turn) * bend * 1.7), (math.cos(turn) * bend * 0.3, high, math.sin(turn) * bend * 0.3), 10)
    for at, axis in path(line):
        wood(at, axis)
    wood((0, -1, 0), "y")
    dx, dz = rng.choice([(1, 0), (0, 1), (-1, 0), (0, -1)])
    wood((dx, 0, dz), "x" if dx else "z")
    wood((dx, -1, dz), "y")

    def branch(start, angle: float, long: float, rise: float, solid: int) -> tuple:
        """Ein Ast: erst `solid` Blöcke Holz, dann Gezweig, das nach oben greift."""
        end = (start[0] + math.cos(angle) * long, start[1] + rise, start[2] + math.sin(angle) * long)
        arm = curve(start, (start[0] + math.cos(angle) * long * 0.85, start[1] + rise * 0.15, start[2] + math.sin(angle) * long * 0.85), end, 8)
        cells = [c for c in path(arm) if c[0] not in logs]
        for k, (at, axis) in enumerate(cells):
            if k < solid:
                wood(at, axis)
            else:
                thin.add(at)
        x, y, z = _round(end)
        thin.update((x, y + k, z) for k in range(1, rng.randint(2, 3)))
        return arm[4]

    count, start = rng.randint(3, 4), rng.random() * math.tau
    for i in range(count):
        a = start + i * math.tau / count + rng.uniform(-0.45, 0.45)
        fork = branch(line[min(10, 5 + 2 * i)], a, rng.uniform(2.8, 4.6), rng.uniform(1.6, 3.4), rng.randint(1, 2))
        if rng.random() < 0.7:
            branch(fork, a + rng.choice((-1.0, 1.0)), rng.uniform(1.4, 2.4), rng.uniform(1.0, 2.2), 0)
    x, y, z = _round(line[-1])
    thin.update((x, y + k, z) for k in range(1, rng.randint(2, 4)))
    twig = f"{K}withered_fence[east={{}},north={{}},south={{}},waterlogged=false,west={{}}]"
    thin = {p for p in thin if p not in logs}
    joined = lambda p: p in thin or p in logs  # noqa: E731
    cells = {**{(x, y, z): twig.format(*(str(joined(q)).lower() for q in ((x + 1, y, z), (x, y, z - 1), (x, y, z + 1), (x - 1, y, z)))) for x, y, z in thin}, **logs}
    return Tree("withered_tree", cells)

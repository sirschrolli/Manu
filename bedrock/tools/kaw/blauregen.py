"""Formen für das Blauregental: Blauregenbäume mit geschwungenen Stämmen, weiter Krone und langen hängenden Trauben, Büsche, Teiche mit Seerosen (einer mit
Brücke), eine überwachsene Laube und bemooste Findlinge, in denen Runenerz glüht.

Jede Form ist ein `Tree` (trees.py), also zu lesen wie ein aufgezeichnetes Muster; der Fuß liegt bei (0, 0, 0), das ist der erste freie Block über dem Boden."""
from __future__ import annotations

import math
from random import Random

from .common import MOD
from .trees import AROUND, Tree

K, M = f"{MOD}:", "minecraft:"
REACH = 7
_axis = lambda dx, dy, dz: "y" if abs(dy) >= max(abs(dx), abs(dz)) else "x" if abs(dx) >= abs(dz) else "z"  # noqa: E731


def _round(p) -> tuple:
    return tuple(math.floor(v + 0.5) for v in p)


def path(points: list) -> list:
    """Blöcke entlang einer Linie, jeder mit einer Fläche am nächsten: [(Stelle, Achse)]."""
    out, last = [], None
    for a, b in zip(points, points[1:]):
        n = max(2, math.ceil(max(abs(q - p) for p, q in zip(a, b)) * 4))
        axis = _axis(*(q - p for p, q in zip(a, b)))
        for k in range(n + 1):
            at = _round(p + (q - p) * k / n for p, q in zip(a, b))
            if at == last:
                continue
            while last and sum(abs(p - q) for p, q in zip(at, last)) > 1:       # über Eck: ein Block dazwischen, zuerst hinauf
                step = next(i for i in (1, 0, 2) if at[i] != last[i])
                last = tuple(v + (1 if at[i] > v else -1) if i == step else v for i, v in enumerate(last))
                if last != at:
                    out.append((last, axis))
            out.append((at, axis))
            last = at
    return out


def curve(a, c, b, n=8) -> list:
    """Ein Bogen von a nach b, zu c hin gezogen."""
    return [tuple((1 - t) ** 2 * p + 2 * t * (1 - t) * q + t * t * r for p, q, r in zip(a, c, b)) for t in (k / n for k in range(n + 1))]


#: Größe: Höhe des Stamms (von, bis), Äste (von, bis), Länge der Äste, Halbmesser der Ballen, längste Traube, zwei Stämme umeinander
SIZES = {"young": ((3, 4), (2, 3), (1.6, 2.2), 2.2, 2, False), "full": ((5, 6), (4, 5), (3.4, 4.2), 2.7, 5, False), "old": ((6, 7), (5, 6), (4.2, 4.8), 2.9, 7, True)}
#: Was die sechs Spielarten einer Farbe sind
KINDS = ("full", "young", "full", "old", "full", "old")


def tree(color: str, n: int) -> Tree:
    """Ein Blauregenbaum. Auf den Blättern liegt nichts Schweres: Kronen haben höchstens drei Lagen, die Pracht hängt darunter."""
    rng = Random(f"{color} wisteria {n}")
    high, arms, long, ball, longest, twin = SIZES[KINDS[n]]
    height = rng.randint(*high)
    logs, want = {}, set()

    def wood(at, axis, kind="log"):
        logs.setdefault(at, f"{K}wisteria_{kind}[axis={axis}]")

    # der Stamm: ein Bogen, bei den alten zwei Stränge, die sich umeinanderwinden
    turn, bend = rng.random() * math.tau, 0.5 + rng.random() * 0.7
    phase, waves = rng.random() * math.tau, 1.1 + rng.random() * 0.5
    sway = lambda t: bend * (math.sin(phase + waves * math.pi * t) - math.sin(phase))  # noqa: E731
    middle = lambda t: (math.cos(turn) * sway(t), height * t, math.sin(turn) * sway(t))  # noqa: E731
    steps = [k / 10 for k in range(11)]
    if twin:
        spin = rng.random() * math.tau
        for side in (0, math.pi):
            wind = lambda t: (0.75 * (1 - 0.35 * t), spin + side + t * 4.2)  # noqa: E731, B023
            line = []
            for t in steps:
                (x, y, z), (r, a) = middle(t), wind(t)
                line.append((x + r * math.cos(a) + 0.5, y, z + r * math.sin(a) + 0.5))
            for at, axis in path(line):
                wood(at, axis)
    else:
        for at, axis in path([middle(t) for t in steps]):
            wood(at, axis)
    foot = [at for at in logs if at[1] == 0]
    for x, _, z in foot:
        wood((x, -1, z), "y")
    for y in (0, -1):                       # wo der Setzling stand, steht immer Holz, auch zwischen zwei Strängen
        wood((0, y, 0), "y", "wood")
    ways = [(1, 0), (0, 1), (-1, 0), (0, -1)]
    rng.shuffle(ways)
    for dx, dz in ways[:{"young": 1, "full": 2, "old": 4}[KINDS[n]]]:       # Wurzeln
        x, _, z = rng.choice(foot)
        for s in range(1, 2 + (twin and rng.random() < 0.5)):
            at = (x + dx * s, 0, z + dz * s)
            if at not in logs:
                wood(at, "x" if dx else "z", "wood")
                wood((at[0], -1, at[2]), "y", "wood")

    # die Äste, erst steil, dann flach hinaus; an jedem Ende und in seiner Mitte ein flacher Ballen Laub
    count, start = rng.randint(*arms), rng.random() * math.tau
    top = middle(1.0)
    balls = [((top[0], top[1] + 0.9, top[2]), ball + 0.3)]
    for i in range(count):
        a = start + i * math.tau / count + (rng.random() - 0.5) * 0.7
        length = rng.uniform(*long)
        t = 0.62 + 0.33 * (i % 2) + rng.random() * 0.05
        sx, sy, sz = middle(t)
        end = (sx + math.cos(a) * length, sy + 1.1 + rng.random() * 1.2 + (1 - t) * height * 0.5, sz + math.sin(a) * length)
        bow = (sx + math.cos(a) * length * 0.45, end[1] + 0.9, sz + math.sin(a) * length * 0.45)
        for at, axis in path(curve((sx, sy, sz), bow, end)):
            wood(at, axis)
        balls += [((end[0], end[1] + 0.5, end[2]), ball), (tuple((p + q) / 2 + (0.4 if k == 1 else 0) for k, (p, q) in enumerate(zip(bow, end))), ball * 0.8)]
    for (cx, cy, cz), r in balls:
        flat = 1.75 if r > 2.5 else 1.5
        for dx in range(-4, 5):
            for dz in range(-4, 5):
                for dy in range(-1, 3):
                    x, y, z = _round((cx + dx, cy + dy, cz + dz))
                    near = ((x - cx) ** 2 + (z - cz) ** 2) / r ** 2 + ((y - cy) / (flat if y > cy else 1.0)) ** 2
                    if near <= 1.02 - rng.random() * 0.22 and abs(x) <= REACH and abs(z) <= REACH:
                        want.add((x, y, z))
    # nur, was über andere Blätter höchstens fünf Schritte vom Holz entfernt ist, bleibt
    edge = {(x + i, y + j, z + k) for x, y, z in logs for i, j, k in AROUND} & want
    leaves, seen = set(), set(edge)
    for _ in range(5):
        leaves |= {p for p in edge if p not in logs}
        edge = {(x + i, y + j, z + k) for x, y, z in edge if (x, y, z) not in logs for i, j, k in AROUND} & want - seen
        seen |= edge
    leaves = {p for p in leaves if p[1] >= 2}

    # die Trauben: am Rand dichter und länger, nebeneinander ähnlich lang – so wird ein Vorhang daraus
    vines, wave, tilt = {}, rng.random() * math.tau, rng.randint(2, 3)
    far = max(math.hypot(x, z) for x, _, z in leaves)
    for x, y, z in sorted(leaves):
        if (x, y - 1, z) in leaves or (x, y - 1, z) in logs:
            continue
        d = math.hypot(x - top[0] * 0.5, z - top[2] * 0.5) / far
        if d < 0.28 or rng.random() > 0.38 + 0.5 * d:
            continue
        curtain = 0.62 + 0.38 * math.sin(tilt * math.atan2(z, x) * 2 + wave)
        n_ = max(1, round(longest * (0.25 + 0.75 * d) * curtain * (0.7 + 0.5 * rng.random())))
        bottom = 1 if d > 0.85 and rng.random() < 0.3 else 2
        n_ = min(n_, y - bottom)
        for k in range(1, n_ + 1):
            at = (x, y - k, z)
            if at in logs or at in leaves:
                break
            vines[at] = k == n_
    # über jeder Spitze hängt die Traube weiter, unter ihr ist Schluss
    out = {}
    for x, y, z in vines:
        out[x, y, z] = f"{K}{color}_wisteria_vines_plant" if (x, y - 1, z) in vines else f"{K}{color}_wisteria_vines[age=25]"
    leaf = f"{K}{color}_wisteria_leaves[distance=1,persistent=false,waterlogged=false]"
    return Tree(f"{color}_wisteria_tree", {**out, **dict.fromkeys(leaves, leaf), **logs})


def bush(color: str, n: int) -> Tree:
    """Ein junger Strauch: ein Stück Holz, darum eine Kugel aus Blüten, die bis auf den Boden reicht."""
    rng = Random(f"{color} bush {n}")
    r, cells = 2.0 + rng.random() * 0.8, {}
    for x in range(-3, 4):
        for z in range(-3, 4):
            for y in range(0, 4):
                if (x * x + z * z) / r ** 2 + ((y - 0.4) / 2.1) ** 2 <= 1.05 - rng.random() * 0.25:
                    cells[x, y, z] = f"{K}{color}_wisteria_leaves[distance=1,persistent=false,waterlogged=false]"
    cells[0, 0, 0] = f"{K}wisteria_log[axis=y]"
    return Tree(f"{color}_wisteria_bush", cells)


#: Womit ein Teich ausgelegt ist
BED = ["clay"] * 4 + ["sand"] * 3 + ["gravel"] * 2 + ["moss_block"]


def pond(n: int, bridge=False) -> Tree:
    """Ein flacher Teich mit geschwungenem Ufer. Wasser steht einen Block tief im Boden; ringsum liegt ein Saum aus Gras, damit nichts ausläuft."""
    rng = Random(f"pond {n}")
    p, q, base = rng.random() * math.tau, rng.random() * math.tau, 4.7 if bridge else 3.9 + rng.random() * 0.9
    edge = lambda a: base + 0.9 * math.sin(2 * a + p) + 0.6 * math.sin(3 * a + q)  # noqa: E731
    cells, water, shore = {}, set(), []
    for x in range(-REACH, REACH + 1):
        for z in range(-REACH, REACH + 1):
            r = math.hypot(x, z) / edge(math.atan2(z, x))
            if r < 1:
                deep = 1 + int(2.3 * (1 - r))
                for y in range(1, deep + 1):
                    cells[x, -y, z] = f"{M}water[level=0]"
                cells[x, -deep - 1, z] = M + rng.choice(BED)
                water.add((x, z))
            elif math.hypot(x, z) < edge(math.atan2(z, x)) + 1.5:
                cells[x, -1, z], cells[x, -2, z] = f"{M}grass_block[snowy=false]", f"{M}dirt"
                shore.append((x, z))
            else:
                continue
            for y in range(3):
                cells[x, y, z] = f"{M}air"
    colors = [rng.choice(("violet", "white", "pink")), "violet"]
    for x, z in sorted(water):
        roll, rim = rng.random(), any((x + i, z + k) not in water for i, _, k in AROUND)
        if roll < 0.13:
            cells[x, 0, z] = f"{M}lily_pad"
        elif roll < 0.27:
            cells[x, 0, z] = f"{K}{rng.choice(colors)}_wisteria_petals"
        elif roll < 0.36 and not rim:
            deep = min(y for a, y, b in cells if (a, b) == (x, z))
            cells[x, deep + 1, z] = f"{M}seagrass"
        elif rim and roll > 0.93:
            cells[x, -1, z], cells[x, 0, z] = (f"{K}reeds[half={h},waterlogged={str(h == 'lower').lower()}]" for h in ("lower", "upper"))
            cells[x, -2, z] = f"{M}clay"
    for x, z in shore:
        if not any((x + i, z + k) in water for i, _, k in AROUND):
            continue
        roll = rng.random()
        if roll < 0.3:
            cells[x, 0, z] = f"{K}vale_iris"
        elif roll < 0.4:
            cells[x, 0, z] = f"{M}firefly_bush"
        elif roll < 0.62:
            cells[x, 0, z] = f"{M}short_grass"
        elif roll < 0.72:
            cells[x, 0, z] = f"{K}{rng.choice(colors)}_wisteria_petals"
    if bridge:
        _bridge(cells)
    return Tree("vale_pond", cells)


def _bridge(cells: dict) -> None:
    """Eine Bogenbrücke aus Blauregenholz, drei Blöcke breit, mit Geländer und zwei Laternen."""
    rise = [0.5, 1, 1.5, 2, 2, 2.5, 2.5]       # Höhe der Lauffläche über dem Ufer, von außen nach innen
    for x in range(-REACH, REACH + 1):
        h = rise[min(6, REACH - abs(x))]
        y = math.ceil(h) - 1
        for z in (-1, 0, 1):
            for up in range(0, 4):
                cells[x, up, z] = f"{M}air"
            cells[x, y, z] = f"{K}wisteria_planks" if h == int(h) else f"{K}wisteria_plank_slab[type=bottom,waterlogged=false]"
            if h == int(h) and y > 0 and abs(x) < 6 and z:
                cells[x, y - 1, z] = f"{K}wisteria_plank_slab[type=top,waterlogged=false]"
        for z in (-2, 2):
            for up in range(0, 4):
                cells.setdefault((x, up, z), f"{M}air")
            cells[x, y, z] = f"{K}wisteria_log[axis=x]" if abs(x) not in (0, 6) else f"{K}stripped_wisteria_log[axis=y]"
            cells[x, y + 1, z] = f"{K}wisteria_fence[east={str(x < 7).lower()},north=false,south=false,waterlogged=false,west={str(x > -7).lower()}]"
            if abs(x) == 6:
                cells[x, y + 2, z] = f"{K}rune_lantern[hanging=false,waterlogged=false]"
    for x in (-REACH, REACH):       # wo sie aufliegt, ist fester Boden
        for z in range(-2, 3):
            cells[x, -1, z], cells[x, -2, z] = f"{M}grass_block[snowy=false]", f"{M}dirt"


def arbor(n: int) -> Tree:
    """Eine alte Laube: sechs Pfosten, Balken darüber, alles von Blauregen überwachsen. Darin eine Bank, eine Laterne und ein vergessenes Fass."""
    rng = Random(f"arbor {n}")
    color, cells = ("violet", "white", "pink")[n % 3], {}
    for x in range(-4, 5):
        for z in range(-3, 4):
            inside = abs(x) <= 3 and abs(z) <= 2
            if inside or rng.random() < 0.6:
                cells[x, -1, z] = f"{M}moss_block" if rng.random() < 0.35 else f"{M}mossy_cobblestone" if inside and rng.random() < 0.55 else f"{M}grass_block[snowy=false]"
                cells[x, -2, z] = f"{M}dirt"
            for y in range(0, 5):
                cells[x, y, z] = f"{M}air"
    for x in (-3, 0, 3):
        for z in (-2, 2):
            for y in range(-1, 3):
                cells[x, y, z] = f"{K}stripped_wisteria_log[axis=y]"
    for x in range(-4, 5):
        for z in (-2, 2):
            cells[x, 3, z] = f"{K}wisteria_log[axis=x]"
    for x in range(-4, 5, 2):
        for z in range(-3, 4):
            cells[x, 4, z] = f"{K}stripped_wisteria_log[axis=z]"
    leaf = f"{K}{color}_wisteria_leaves[distance=1,persistent=true,waterlogged=false]"
    for x in range(-4, 5):
        for z in range(-3, 4):
            if (x, 4, z) in cells and "log" in cells[x, 4, z]:
                if rng.random() < 0.72:
                    cells[x, 5, z] = leaf
            elif rng.random() < 0.6:
                cells[x, 4, z] = leaf
    vine = lambda x, y, z, long: cells.update({(x, y - k, z): f"{K}{color}_wisteria_vines{'[age=25]' if k == long - 1 else '_plant'}" for k in range(long)})  # noqa: E731
    for x in range(-4, 5):
        for z in range(-3, 4):
            if rng.random() < (0.55 if abs(x) == 4 or abs(z) == 3 else 0.22) and cells.get((x, 3, z), "").endswith("air") and not cells[x, 4, z].endswith("air"):
                vine(x, 3, z, rng.randint(1, 3 if abs(x) == 4 or abs(z) == 3 else 1))
    cells[0, 3, 0] = f"{K}rune_lantern[hanging=true,waterlogged=false]"
    cells[0, 4, 0] = f"{K}stripped_wisteria_log[axis=z]"
    for x in (-1, 0, 1):
        cells[x, 0, -1] = f"{K}wisteria_plank_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]"
    for _ in range(9):
        x, z = rng.randint(-3, 3), rng.randint(-1, 2)
        if cells[x, 0, z].endswith("air"):
            cells[x, 0, z] = f"{K}{color}_wisteria_petals"
    cells[2, 0, 1] = f"{M}barrel[facing=up,open=false]"
    out = Tree("vale_arbor", cells)
    out.data["block_entities"].append({"pos": [2, 0, 1], "nbt": {"id": "minecraft:barrel", "LootTable": f"{K}chests/site/vale_arbor"}})
    return out


def rune_boulder(n: int) -> Tree:
    """Ein bemooster Findling, in dem Runenerz glüht."""
    rng = Random(f"rune boulder {n}")
    a, b, c, cells = 2.2 + rng.random(), 2.0 + rng.random(), 2.2 + rng.random(), {}
    for x in range(-3, 4):
        for y in range(-2, 4):
            for z in range(-3, 4):
                r = (x / a) ** 2 + ((y - 0.4) / b) ** 2 + (z / c) ** 2
                if r <= 1.05 - rng.random() * 0.15:
                    cells[x, y, z] = M + rng.choice(("stone", "stone", "andesite", "mossy_cobblestone", "cobblestone"))
    skin = [p for p in cells if p[1] >= 0 and any((p[0] + i, p[1] + j, p[2] + k) not in cells for i, j, k in AROUND)]
    rng.shuffle(skin)
    for p in skin[:rng.randint(3, 5)]:
        cells[p] = f"{K}rune_ore"
    for x, y, z in [p for p in cells if (p[0], p[1] + 1, p[2]) not in cells]:
        if rng.random() < 0.55 and "rune" not in cells[x, y, z]:
            cells[x, y, z] = f"{M}moss_block"
            if rng.random() < 0.5:
                cells[x, y + 1, z] = f"{M}moss_carpet" if rng.random() < 0.7 else f"{K}violet_wisteria_petals"
    return Tree("rune_boulder", cells)

"""Verschönerungen und Berichtigungen der übrigen Orte (siehe pflege.py): Höhlen und Buchten, die in Java von der Landschaft leben, bekommen ihren Fels mit;
Masten und Zierrat, die wie ein Kreuz aussähen, eine andere Form; kahle Wände Fenster."""
from __future__ import annotations

import math
import re

import numpy as np
from scipy import ndimage

from .pflege import AIR, BACK, K, M, SIDES, STEP, Work, _around, _noise_at, cone, is_air, is_full, is_soft, lantern, ring_stair, rule, slab, stairs, turn


# ---------------------------------------------------------------------------------------------------------------- an der Küste
def _leaves(kind: str) -> str:
    return f"{M}{kind}_leaves[distance=7,persistent=true,waterlogged=false]"


def _rock(x, y, z) -> str:
    """Fels in Flecken von drei Blöcken, wie in der Höhle selbst."""
    n = _noise_at(x // 3, y // 3, z // 3) * 0.75 + _noise_at(x, y, z) * 0.25
    return M + ("stone" if n < 0.42 else "andesite" if n < 0.6 else "cobblestone" if n < 0.7 else "tuff" if n < 0.82 else "mossy_cobblestone" if y < 5 else "stone")


#: So viele Stufen hat die Treppe auf die Klippe in den Mustern
COVE_STAIRS = 10


def _cove(x, y, z) -> bool:
    """Gehört (x, y, z) zum Hohlraum der Schmugglerhöhle? (SmugglerCove.inside)"""
    if z <= -25:
        t = -25 - z
        return t <= COVE_STAIRS and 0 <= x <= 1 and t <= y <= t + 3
    if z > 7 or y < 0:
        return False
    wide = 3.2 if z > 4 else 6.2 + math.sin(z * 0.45) * 0.8 - (1.6 if z > 0 else 0) if z >= -17 else 6.0
    if abs(x) > wide:
        return False
    return y <= (4 if z > 4 else 5 if z < -17 else round(2.5 + 4.5 * math.sqrt(max(0.0, 1 - (x / wide) ** 2))))


@rule(r"site/smuggler_cove/\d+")
def smuggler_cove(sample):
    """In Java gräbt sich die Schmugglerhöhle in eine Klippe. Auf Bedrock ist die Küste meist flach (und wird geebnet): Dort hingen Laternen und Tropfsteine in
    der Luft. Darum bringt sie ihren Felsen mit – mit Gras, Büschen und dem Ausstieg obenauf."""
    work = Work(sample)
    hollow = {}                                   # Säule -> oberste Schicht der Höhle
    for x, y, z in work.find(r""):
        if y >= 0:
            hollow[x, z] = max(y, hollow.get((x, z), -1))
    for x in range(-7, 8):
        for z in range(-36, 8):
            for y in range(15):
                if _cove(x, y, z):
                    hollow[x, z] = max(y, hollow.get((x, z), -1))
                    if work.at(x, y, z) == "":    # (wo in Java schon Luft war, sagt das Muster nichts)
                        work.put(x, y, z, AIR, True)
    # der Wasserarm: Sample.sea lässt Meerwasser weg, weil es sonst schon da ist – hier führt es weit ins Land
    for z in range(-16, 15):
        for x in range(-5, 3):
            if abs(x) <= (5.5 if z <= 0 else 4.6 if z <= 4 else 3.2 if z <= 7 else 2):
                for y in range(-3, 0):
                    if work.at(x, y, z) == "":
                        work.put(x, y, z, M + "water[level=0]", True)
    front, crown = 7, 10
    cells = [(x, z, top) for (x, z), top in hollow.items() if z <= front]
    back = min(z for _, z, _ in cells)
    x0, x1 = work.o[0], work.o[0] + work.cells.shape[0] - 1
    z0 = work.o[2]
    tops = {}
    for x in range(x0, x1 + 1):
        for z in range(z0, front + 2):
            high = max((top + 3 - 1.55 * math.hypot(x - a, z - c) for a, c, top in cells if abs(x - a) < 9 and abs(z - c) < 9), default=-9)
            wobble = 1.6 * (_noise_at(x // 3, 1, z // 3) - 0.5) + 1.2 * (_noise_at(x, 2, z) - 0.5)
            rim = min(x - x0, x1 - x, z - z0, 9 if z < front else 0)
            high = min(high + wobble, 1.5 + 2.6 * rim + wobble, crown if z <= back + 6 else 13)
            if z == front + 1:
                high = min(high, 3 + wobble) if abs(x) > 3 else -1
            if high >= 0.5:
                tops[x, z] = int(high)
    for (x, z), high in tops.items():
        for y in range(high + 1):
            if work.at(x, y, z) == "":
                work.put(x, y, z, _rock(x, y, z), True)
    # der Rücken: Gras, wo es flach genug ist, sonst nackter Fels
    for (x, z), high in tops.items():
        if work.at(x, high, z).startswith((M + "stone", M + "andesite", M + "cobblestone", M + "tuff", M + "mossy")) and work.at(x, high + 1, z) in ("", AIR):
            steep = max(abs(high - tops.get((x + a, z + c), 0)) for a, c in STEP.values())
            if high >= 2 and steep <= 2 and work.free(x, high + 1, z):
                work.put(x, high, z, M + "grass_block[snowy=false]", True)
                n = _noise_at(x, 9, z)
                if (x, z) in hollow and z < -31:
                    continue
                if n < 0.42:
                    work.put(x, high + 1, z, M + "short_grass" if n < 0.24 else M + "fern" if n < 0.3 else _leaves("oak") if n < 0.36 else M + "oxeye_daisy")
    for x, y, z in work.find(r"^minecraft:bush$"):              # die Büsche am Ausstieg standen auf nacktem Fels
        work.put(x, y - 1, z, M + "grass_block[snowy=false]", True)
    for x, y, z in work.find(r"^minecraft:glow_lichen"):
        sides = re.findall(r"(north|south|east|west)=true", work.at(x, y, z))
        if not any(work.full(x + STEP[d][0], y, z + STEP[d][1]) for d in sides):
            work.put(x, y, z, AIR, True)
    # zwei windschiefe Kiefern obenauf
    for x, z in ((-5, -21), (5, -12)):
        high = tops.get((x, z), 0)
        if high >= 3:
            for k in range(1, 6):
                work.put(x, high + k, z, M + "spruce_log[axis=y]", True)
            for k, r in ((3, 1.5), (4, 2.1), (5, 1.2), (6, 0.6)):
                for a in range(-2, 3):
                    for c in range(-2, 3):
                        if a * a + c * c <= r * r and (a or c or k > 5):
                            work.put(x + a, high + k, z + c, _leaves("spruce"))
    return work.done()


@rule(r"site/pirate_bay/\d+")
def pirate_bay(sample):
    """Palmen und Signalfeuer standen in Java auf der Anhöhe hinter der Bucht; hier ist das Ufer geebnet, sie kommen herunter auf den Boden."""
    work = Work(sample)
    solid = work.table(lambda s: bool(s) and not is_air(s) and not s.startswith(M + "water"))
    for spots in _pieces(solid):
        low = min(y for _, y, _ in spots) + work.o[1]
        if low < 2 or len(spots) > 120:
            continue
        kept = [(x, y, z, int(work.cells[x, y, z])) for x, y, z in spots]
        for x, y, z, _ in kept:
            work.cells[x, y, z] = -1
        for x, y, z, state in kept:
            work.cells[x, y - low, z] = state
    return work.done()


def _pieces(field: np.ndarray):
    """Zusammenhängende Stücke (auch über Ecken) als Listen von Zellen."""
    left = {tuple(int(v) for v in c) for c in np.argwhere(field)}
    around = [(a, b, c) for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1) if a or b or c]
    while left:
        todo, piece = [left.pop()], []
        while todo:
            x, y, z = todo.pop()
            piece.append((x, y, z))
            for a, b, c in around:
                at = (x + a, y + b, z + c)
                if at in left:
                    left.remove(at)
                    todo.append(at)
        yield piece


# ---------------------------------------------------------------------------------------------------------------- keine Kreuze
@rule(r"site/(star_raft|drift_raft|galleon)/\d+")
def masts(sample):
    """Ein Mast, der über seine Rah hinausragt, sieht von vorn wie ein Kreuz aus: Hier endet er an der Rah (beim Wrack ist sie zur Hälfte abgebrochen)."""
    work = Work(sample)
    wreck, wood = "galleon" in sample.name, re.compile(r"_log|_wood")
    columns = {}
    for x, y, z in work.find(r"(stripped_)?(dark_oak|spruce)_log\["):
        columns.setdefault((x, z), []).append(y)
    x, z = max(columns, key=lambda c: max(columns[c]))
    high = max(columns[x, z])
    yards = [y for y in range(high, 5, -1) if any(wood.search(work.at(x + dx, y, z + dz)) and wood.search(work.at(x - dx, y, z - dz)) for dx, dz in ((1, 0), (0, 1)))]
    yard = yards[-1] if wreck else yards[0]
    lamp = next((work.at(x, y, z) for y in range(yard + 1, high + 4) if "lantern" in work.at(x, y, z)), None)
    flag = next(((work.at(x, y, z), work.nbt(x, y, z)) for y in range(yard + 1, high + 8) if "_banner" in work.at(x, y, z)), None)
    for y in range(yard + 1, high + 9):
        for a in range(-3, 4):
            for c in range(-3, 4):
                if work.at(x + a, y, z + c):
                    work.put(x + a, y, z + c, AIR, True)
    if lamp:
        work.put(x, yard + 1, z, lamp, True)
    if flag:
        work.put(x, yard + 1, z, flag[0], True)
        if flag[1]:
            work.data(x, yard + 1, z, flag[1])
    if wreck:                                     # nur eine Hälfte der Rah hält noch, das Segel daran in Fetzen
        side = next(((dx, dz) for dx, dz in ((1, 0), (0, 1), (-1, 0), (0, -1)) if wood.search(work.at(x + dx, yard, z + dz))), None)
        for k in range(1, 6):
            for y in range(yard - 4, yard + 1):
                a, c = x - side[0] * k, z - side[1] * k
                for shift in (-1, 0, 1):
                    p = (a + shift * abs(side[1]), y, c + shift * abs(side[0]))
                    if re.search(r"_log|wool", work.at(*p)):
                        work.put(*p, AIR, True)
    return work.done()


@rule(r"site/dungeon_fungal/\d+")
def toadstool(sample):
    """Die weißen Tupfen auf dem Hut sind in Java Kreuze aus fünf Feldern; hier sind sie rund."""
    work = Work(sample)
    white, red = work.table(lambda s: s.startswith(M + "white_wool") or s.startswith(M + "mushroom_stem")), work.table(lambda s: s.startswith(M + "red_mushroom_block"))
    skin = work.number(next(s for s in work.java if s.startswith((M + "white_wool",)))) if any(s.startswith(M + "white_wool") for s in work.java) else None
    if skin is None:
        return work.done()
    wool = work.cells == skin
    grow = wool.copy()
    for a, c in ((1, 1), (1, -1), (-1, 1), (-1, -1)):
        # ein roter Block, der über Eck an zwei weiße grenzt, wird weiß: aus dem Kreuz wird ein runder Fleck
        near = np.zeros(wool.shape, bool)
        for b in (-1, 0, 1):
            near |= np.roll(np.roll(wool, a, 0), b, 1) & np.roll(np.roll(wool, c, 2), b, 1)
            near |= np.roll(np.roll(wool, a, 0), b, 1) & np.roll(wool, c, 2)
            near |= np.roll(wool, a, 0) & np.roll(np.roll(wool, c, 2), b, 1)
        grow |= near & red
    work.cells[grow & red] = skin
    return work.done()


@rule(r"tower/nature/\d+")
def crown(sample):
    """Auf der Spitze des Naturturms sitzt ein kleiner Baum: mit einer runden Krone statt eines Kreuzes aus Laub."""
    work = Work(sample)
    leaves = [at for at in work.find(r"_leaves") if at[1] > 40]
    if leaves:
        high = max(y for _, y, _ in leaves)
        x, _, z = next(at for at in leaves if at[1] == high)
        kind = work.at(*leaves[0])
        for dy, r in ((-2, 1.5), (-1, 2.3), (0, 1.5), (1, 0.5)):
            for a in range(-2, 3):
                for c in range(-2, 3):
                    if a * a + c * c <= r * r:
                        work.put(x + a, high + dy, z + c, kind)
    return work.done()


# ---------------------------------------------------------------------------------------------------------------- Dörfer
@rule(r"village/.*")
def signs(sample):
    """Hängeschilder, die an keiner Seitenwand hängen, sondern unter einem Balken: Auf Bedrock fielen sie ab, hier hängen sie an ihren Ketten."""
    java = sample.data["palette"]
    for state in [s for s in java if "_wall_hanging_sign[" in s]:
        facing = re.search(r"facing=(\w+)", state)[1]
        turn = {"south": 0, "west": 4, "north": 8, "east": 12}[facing]
        new = state.partition("[")[0].replace("_wall_hanging_sign", "_hanging_sign") + f"[attached=false,rotation={turn},waterlogged=false]"
        i = java.index(state)
        for _, _, _, cells in sample.parts:
            if cells is None:
                continue
            for x, y, z in np.argwhere(cells == i):
                sides = [(x + a, z + c) for a, c in ((STEP["west"], STEP["east"]) if facing in ("north", "south") else (STEP["north"], STEP["south"]))]
                held = any(0 <= a < cells.shape[0] and 0 <= c < cells.shape[2] and cells[a, y, c] >= 0 and is_full(java[cells[a, y, c]]) for a, c in sides)
                if not held and y + 1 < cells.shape[1] and cells[x, y + 1, z] >= 0 and is_full(java[cells[x, y + 1, z]]):
                    if new not in java:
                        java.append(new)
                    cells[x, y, z] = java.index(new)
    return sample


@rule(r"village/stilt/.*")
def landing(sample):
    """Auf die Stege des Pfahldorfs führt in Java nirgends etwas hinauf. Hier endet jeder Steg, der ins Freie läuft, in einer Treppe, so breit wie er; hat das Dorf keine zwei davon, auch der Platz
    in der Mitte, wo kein Steg an ihm beginnt. Die Treppe ersetzt die letzten Planken, der Kasten bleibt gleich. (Am Hang und im Wasser geht sie weiter hinab: `ascent` in world/build.js.)"""
    java, solid, deck = sample.data["palette"], set(), {}
    air = np.array([s.startswith(M + "air") for s in java])
    for i, (_, info, origin, cells) in enumerate(sample.parts):
        if cells is None:
            continue
        for at in np.argwhere(cells >= 0):
            number = cells[tuple(at)]
            if air[number]:
                continue
            x, y, z = (int(v) + o for v, o in zip(at, origin))
            solid.add((x, y, z))
            if y == 1 and info.get("kind") != "building" and java[number].endswith("_planks"):
                deck[x, z] = i
    found = {"road": [], "square": []}
    for i, (_, info, _, _) in enumerate(sample.parts):
        mine = [at for at, part in deck.items() if part == i]
        if info.get("kind") not in found or not mine:
            continue
        for side, (dx, dz) in STEP.items():
            far = max(x * dx + z * dz for x, z in mine)
            row = sorted(at for at in mine if at[0] * dx + at[1] * dz == far)
            ahead = [(x + dx * k, z + dz * k) for x, z in row for k in (1, 2, 3)]
            if len(row) == (3 if info["kind"] == "road" else 5) and (info["kind"] == "square" or far > 7) and not any((x, y, z) in solid for x, z in ahead for y in range(5)) \
                    and not any((x, y, z) in solid for x, z in row for y in (2, 3)) and all((x - dx, z - dz) in deck for x, z in row):
                found[info["kind"]].append((i, row, BACK[side]))
    for i, row, uphill in found["road"] + (found["square"] if len(found["road"]) < 2 else []):
        _, _, origin, cells = sample.parts[i]
        for x, z in row:
            at = (x - origin[0], 1 - origin[1], z - origin[2])
            state = f"{java[cells[at]].replace('_planks', '_stairs')}[facing={uphill},half=bottom,shape=straight,waterlogged=false]"
            if state not in java:
                java.append(state)
            cells[at] = java.index(state)
    return sample


# ---------------------------------------------------------------------------------------------------------------- Türme, in die niemand kommt
@rule(r"site/chain_keep/\d+")
def roof_ladder(sample):
    """Die Leiter auf das Dach der Kettenburg endet in Java unter einem Ecktürmchen, oben kommt niemand heraus. Sie rückt an derselben Wand einen Block weiter, neben das Türmchen."""
    work = Work(sample)
    for x, y, z in work.find(r":ladder\["):
        if work.name(x, y, z) != "ladder" or work.name(x, y + 1, z) == "ladder" or not work.full(x, y + 1, z):
            continue                            # (nicht die oberste Sprosse, oder oben ist frei)
        state, low = work.at(x, y, z), y
        facing = re.search(r"facing=(\w+)", state)[1]
        while work.name(x, low - 1, z) == "ladder":
            low -= 1
        back = STEP[BACK[facing]]
        for dx, dz in (STEP[side] for side in SIDES if side not in (facing, BACK[facing])):
            a, c, floor = x + dx, z + dz, low
            while floor > low - 3 and not work.full(a, floor - 1, c):
                floor -= 1
            if not work.full(a, floor - 1, c) or any(work.full(a, k, c) for k in (y + 1, y + 2)) or any(work.full(a, k, c) for k in range(floor, y)) \
                    or not all(work.full(a + back[0], k, c + back[1]) for k in range(floor, y + 1)):
                continue
            lid = work.at(a, y, c)              # die Bohle, durch die die Leiter jetzt geht, schließt das alte Loch
            for k in range(floor, y + 1):
                work.put(a, k, c, state, True)
            for k in range(low, y + 1):
                work.put(x, k, z, lid if k == y and is_full(lid) else AIR, True)
            break
    return work.done()


@rule(r"site/robber_castle/\d+")
def tower_door(sample):
    """Der nordöstliche Eckturm der Raubritterburg hat eine Tür zum Hof, aber dort steht in Java der Palas: Man käme nur in eine Nische neben dessen Kamin, und in den Turm kommt niemand.
    Jetzt führt aus dem Saal eine Tür in die Nische."""
    work = Work(sample)
    for quarter in range(4):
        def at(x, y, z):
            return _around((x, y, z), quarter)
        if work.name(*at(10, 1, -8)) == "spruce_door" and work.name(*at(9, 1, -7)) == "bricks" and all(work.full(*at(10, y, -5)) for y in (1, 2)) \
                and not any(work.full(*at(10, y, z)) for y in (1, 2) for z in (-4, -6, -7)):
            for y, half in ((1, "lower"), (2, "upper")):
                work.put(*at(10, y, -5), turn(f"{M}spruce_door[facing=north,half={half},hinge=left,open=false,powered=false]", quarter), True)
            return work.done()
    return sample


@rule(r"site/hortfeste/\d+")
def pen_gates(sample):
    """In den Ställen der Hortfeste hat jede Koppel ihr Tor in der Mitte – vor zweien steht dort aber ein Pfeiler der Arkaden, und niemand kommt hinein. Ihr Tor rückt einen Block
    daneben, zur Mitte des Hofs hin (so auch in Java seit 1.1; der Export ist älter)."""
    work = Work(sample)
    for x, y, z in work.find(r":crimson_fence_gate\["):
        state = work.at(x, y, z)
        front = STEP[re.search(r"facing=(\w+)", state)[1]]
        if not work.full(x + front[0], y, z + front[1]):
            continue
        beside = [(x + dx, z + dz) for dx, dz in STEP.values() if (dx, dz) not in (front, (-front[0], -front[1]))]
        for a, c in sorted(beside, key=lambda p: abs(p[0]) + abs(p[1])):
            fence = work.at(a, y, c)
            if work.name(a, y, c) == "crimson_fence" and not work.full(a + front[0], y, c + front[1]) and not work.full(a - front[0], y, c - front[1]):
                work.put(a, y, c, state, True)
                work.put(x, y, z, fence, True)
                break
    return work.done()


# ---------------------------------------------------------------------------------------------------------------- Muster auf Böden
@rule(r"arena/arcane_sphere/\w+")
def arcane_sphere(sample):
    """In Java liegt auf dem Boden der Arkansphäre ein Sechsstern aus zwei Dreiecken – auch das ist ein religiöses Zeichen. Wie in den Magiertürmen
    (structures.blossom) wächst hier eine Blüte mit sechs Blättern, ihre Spitzen tragen dieselben Lichter."""
    work = Work(sample)
    c0 = work.cell(0, 0, 0)
    x, z = np.meshgrid(np.arange(work.cells.shape[0]) + work.o[0], np.arange(work.cells.shape[2]) + work.o[2], indexing="ij")
    d, layer = np.hypot(x, z), work.cells[:, c0[1], :]
    lit = np.array([bool(re.search(r"lamp|lantern|glow|shroom|light", s.partition("[")[0])) for s in work.java] + [False])
    whole = np.array([is_full(s) for s in work.java] + [False])
    trim = int(np.bincount([layer[x_ + -work.o[0], -5 - work.o[2]] for x_ in (-4, -3, -2, 2, 3, 4)]).argmax())        # aus diesem Stein ist die Zacke des Sterns
    inner = (d > 1.6) & (d < 11.0) & whole[layer] & ~lit[layer]
    rest = layer[inner & (layer != trim)]
    layer[inner & (layer == trim)] = int(np.bincount(rest).argmax())
    # sechs Blätter: je zwei Bögen von der Mitte zur Spitze
    off = (np.arctan2(z, x) - np.radians(30) + np.pi / 6) % (np.pi / 3) - np.pi / 6
    along, across = d * np.cos(off), np.abs(d * np.sin(off))
    bulge = 2.5 * np.sin(np.pi * np.clip((along - 2.0) / 8.6, 0, 1)) ** 0.8
    layer[inner & (along > 1.8) & (along < 10.8) & (np.abs(across - bulge) < 0.62)] = trim
    return work.done()


@rule(r"(special/void_throne|arena/throne_realm)/\d+")
def rays(sample):
    """Acht Strahlen im Kreis – nur sind in Java die vier geraden durchgezogen und die schrägen gestrichelt: Von oben war das ein Kreuz im Kreis. Hier sind alle
    acht gestrichelt."""
    work = Work(sample)
    dark, light = work.table(lambda s: re.search(r"void_stone", s) is not None), work.number(K + "astral_marble")
    marble = work.table(lambda s: "astral_marble" in s)
    y = int(marble.sum(axis=(0, 2)).argmax())
    cx, cz = -work.o[0], -work.o[2]
    for k in range(4, 21):
        for a, c in ((k, 0), (-k, 0), (0, k), (0, -k)):
            sides = ((0, 1), (0, -1)) if c == 0 else ((1, 0), (-1, 0))
            if k % 2 == 0 and dark[cx + a, y, cz + c] and all(marble[cx + a + p, y, cz + c + q] for p, q in sides):
                work.cells[cx + a, y, cz + c] = light
    return work.done()


@rule(r"site/phase_sanctuary/\d+")
def phases(sample):
    """In der Mitte des Heiligtums lag ein Kreuz aus Phasit; hier ist es eine Raute."""
    work = Work(sample)
    phasit, purpur = (next(s for s in work.java if s.startswith(name)) for name in (K + "phasit_block", M + "purpur_pillar"))
    for x in range(-2, 3):
        for z in range(-2, 3):
            if work.name(x, -1, z) in ("phasit_block", "purpur_pillar"):
                work.put(x, -1, z, phasit if 0 < abs(x) + abs(z) <= 2 else purpur, True)
    return work.done()


@rule(r"special/soul_pen/\d+")
def soul_pen(sample):
    """Wo sich im Seelenpferch die vier Wege treffen, liegt ein runder Platz (sonst sähe man vom Drachen aus ein Kreuz)."""
    work = Work(sample)
    for x in range(-7, 8):
        for z in range(-7, 8):
            d = math.hypot(x, z)
            if d <= 6.6 and re.search(r"(grass|soil|moss_block|mud|bone_block|packed_mud|mud_bricks)", work.name(x, -1, z)) and is_soft(work.at(x, 0, z) or AIR):
                n = _noise_at(x, 0, z)
                work.put(x, -1, z, M + ("mud_bricks" if d > 5.4 or n < 0.35 else "packed_mud"), True)
                if work.at(x, 0, z) and not is_air(work.at(x, 0, z)):
                    work.put(x, 0, z, AIR, True)
    return work.done()


# ---------------------------------------------------------------------------------------------------------------- kahle Wände und Türme
@rule(r"site/coral_palace/\d+")
def coral_palace(sample):
    """Die vier Ecktürme des Korallenpalasts waren glatte bunte Säulen: Sie bekommen Muscheldächer, Bänder, Fenster und Seelichter."""
    work = Work(sample)
    coral = re.compile(r"minecraft:(tube|brain|bubble|fire|horn)_coral_block")
    towers = {}
    for x, y, z in work.find(coral.pattern):
        if y > 4:
            towers.setdefault((x > 0, z > 0), []).append((x, y, z))
    for spots in towers.values():
        xs, zs = [p[0] for p in spots], [p[2] for p in spots]
        cx, cz, top = round((min(xs) + max(xs)) / 2), round((min(zs) + max(zs)) / 2), max(p[1] for p in spots)
        body = coral.match(work.at(*max(spots, key=lambda p: p[1])))[0]
        wide = max(max(xs) - min(xs), max(zs) - min(zs)) // 2
        # ein Kranz unter dem Dach, darauf ein gedrehtes Muschelhaus aus zwei Farben
        for a in range(-wide - 1, wide + 2):
            for c in range(-wide - 1, wide + 2):
                d = math.hypot(a, c)
                if d <= wide + 1.2:
                    work.put(cx + a, top + 1, cz + c, ring_stair(M + "dark_prismarine_stairs", "top", a, c, wide + 1.2) if d > wide + 0.3 else M + "dark_prismarine", True)
        r, y = wide + 0.9, top + 2
        while r > 0.4:
            for a in range(-wide - 1, wide + 2):
                for c in range(-wide - 1, wide + 2):
                    d = math.hypot(a, c)
                    if d <= r:
                        turn = (math.atan2(c, a) + math.pi) * 4 / (2 * math.pi) + y * 0.55
                        work.put(cx + a, y, cz + c, body if int(turn) % 2 else M + "prismarine_bricks", True)
            y, r = y + 1, r - (0.45 if r > 1.4 else 0.55)
        work.put(cx, y, cz, M + "sea_lantern", True)
        # Fenster nach allen Seiten, dahinter Licht
        for level in (3, 9):
            for dx, dz in STEP.values():
                for k in range(wide + 1, 0, -1):
                    if coral.match(work.at(cx + dx * k, level, cz + dz * k)):
                        for b in (0, 1):
                            work.put(cx + dx * k, level + b, cz + dz * k, M + "sea_lantern" if b else M + "dark_prismarine", True)
                        break
    return work.done()


@rule(r"site/thorn_castle/\d+")
def thorn_castle(sample):
    """Die Rückseite des Dornenschlosses war eine große leere Wand: hohe Spitzbogenfenster, Wandpfeiler und Dornenranken."""
    work = Work(sample)
    closed = work.table(lambda s: is_full(s) and "leaves" not in s and "thorn" not in s)
    ids, counts = np.unique(work.cells[closed], return_counts=True)
    names = sorted(((int(n), work.java[i]) for i, n in zip(ids, counts)), reverse=True)
    trim = next(s for _, s in names if re.search(r"moonstone|quartz|calcite|white|light", s))
    pane = next((s.partition("[")[0] for _, s in sorted(((int((work.cells == i).sum()), s) for i, s in enumerate(work.java)), reverse=True) if "glass_pane" in s), M + "purple_stained_glass_pane")
    thorn = next((s for s in work.java if "thorn_hedge" in s or "thornbriar" in s), None)
    for side, (dx, dz) in STEP.items():
        # die größte ebene Außenwand dieser Seite
        for line, along, high in _faces(work, closed, side):
            low = 0
            middle = (along[0] + along[-1]) / 2
            columns = [round(middle + k * 5) for k in (-2, -1, 0, 1, 2) if along[0] + 2 <= middle + k * 5 <= along[-1] - 2]

            def at(t, y, out=0):
                return (line + dx * out, y, t) if dx else (t, y, line + dz * out)
            for t in columns:
                for base in (low + 3, low + 9):
                    if base + 5 > high or not all(work.full(*at(t + k, y)) for k in (-1, 0, 1) for y in range(base - 1, base + 6)):
                        continue
                    for y in range(base, base + 4):
                        work.put(*at(t, y), f"{pane}[east={'false' if dx else 'true'},north={'true' if dx else 'false'},south={'true' if dx else 'false'},waterlogged=false,west={'false' if dx else 'true'}]", True)
                    for k in (-1, 1):
                        for y in range(base - 1, base + 4):
                            work.put(*at(t + k, y), trim, True)
                    for k in (-1, 0, 1):
                        work.put(*at(t + k, base - 1), trim, True)
                    work.put(*at(t, base + 4), trim, True)
            for t in {round(c + 2.5) for c in columns} | {round(c - 2.5) for c in columns}:        # Wandpfeiler dazwischen
                if along[0] < t < along[-1]:
                    for y in range(low, high - 1):
                        if work.full(*at(t, y)):
                            work.put(*at(t, y, 1), trim if (y - low) % 6 == 5 or y == low else work.at(*at(t, y)))
            if thorn:
                for t in range(along[0], along[-1] + 1):
                    for y in range(low, low + int(6 * _noise_at(t // 2, 1, line))):
                        if work.full(*at(t, y)) and _noise_at(t, y, 5) < 0.7:
                            work.put(*at(t, y, 1), thorn)
    return work.done()


def _faces(work, closed, side):
    """Lange, leere Außenwände dieser Seite: (Ebene, [Stellen längs], Höhe) – mindestens zwölf Blöcke breit, zwölf hoch und fast ohne Fenster."""
    dx, dz = STEP[side]
    ahead = np.zeros_like(closed)
    for k in (1, 2, 3):
        ahead |= np.roll(np.roll(closed, -dx * k, 0), -dz * k, 2)
    bare, ground = (closed | work.table(lambda s: "thorn" in s)) & ~ahead, -work.o[1]
    for line in range(closed.shape[0 if dx else 2]):
        wall = bare[line] if dx else bare[:, :, line].T                    # [y, längs]
        tall = wall[ground + 1:ground + 13].sum(axis=0) >= 11
        start = None
        for t in range(len(tall) + 1):
            if t < len(tall) and tall[t]:
                start = t if start is None else start
            elif start is not None:
                if t - start >= 12:
                    middle = wall[ground:, (start + t) // 2]
                    high = int(np.flatnonzero(~middle)[0]) if not middle.all() else len(middle)
                    shift = work.o[2] if dx else work.o[0]
                    yield line + (work.o[0] if dx else work.o[2]), list(range(start + shift, t + shift)), high
                start = None


@rule(r"(site|shadow|special)/.*")
def chests_ahead(sample):
    """Truhen, die gegen eine Wand oder ein Fass blicken, drehen sich zum Raum hin."""
    from .pflege_burgen import chests
    java, blocked = sample.data["palette"], False
    origin, cells = sample.merged()
    for i, state in enumerate(java):
        if re.match(r"minecraft:(trapped_)?chest\[.*type=single", state):
            dx, dz = STEP[re.search(r"facing=(\w+)", state)[1]]
            for x, y, z in np.argwhere(cells == i):
                a, c = x + dx, z + dz
                blocked |= 0 <= a < cells.shape[0] and 0 <= c < cells.shape[2] and cells[a, y, c] >= 0 and is_full(java[cells[a, y, c]])
    if not blocked:
        return sample
    work = Work(sample)
    chests(work, make_room=False)
    return work.done()


# ---------------------------------------------------------------------------------------------------------------- was in der Luft hing
@rule(r"lair/water/zone")
def ribs(sample):
    """Die Walgerippe um das Wassernest: Ihre Rippen waren gepunktet (einzelne Knochen im Wasser), und wo zwei übereinander gerieten, schwebte der zweite Bogen
    hoch darüber (AbyssZone.ribs misst den Meeresgrund auf den eigenen Rippen). Hier sind es ganze Bögen, die im Sand stehen."""
    work = Work(sample)
    for x, y, z in work.find(r"minecraft:bone_block"):
        if y > 6:
            work.cells[work.cell(x, y, z)] = -1
    bones = set(work.find(r"minecraft:bone_block"))
    links = [(a, b, c) for a in range(-2, 3) for b in range(-2, 3) for c in range(-2, 3) if max(abs(a), abs(b), abs(c)) == 2]
    for x, y, z in sorted(bones):
        near = [(x + a, y + b, z + c) for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1) if (a or b or c)]
        if y < 2 and sum(p in bones for p in near) >= 2:
            continue
        for a, b, c in links:
            if (x + a, y + b, z + c) in bones and (a == 0 or c == 0):
                middle = (x + round(a / 2 + 0.01), y + round(b / 2 + 0.01), z + round(c / 2 + 0.01))
                if middle not in bones and middle[1] >= 0:
                    work.put(*middle, work.at(x, y, z))
    for spots in _pieces(work.table(lambda s: s.startswith(M + "bone_block"))):
        if min(y for _, y, _ in spots) + work.o[1] > 1:
            for spot in spots:
                work.cells[spot] = -1
    return work.done()


@rule(r"(site|shadow|special)/(?!error_zone|torn_bridge|clock_tower|void_|world_eater|sky_|floating|dragon_grave|end_quarry|phase_|star_).*")
def held_up(sample):
    """Einzelne Blöcke, die in Java in der Luft hängen, bekommen eine Kette zur Decke oder einen Pfosten zum Boden; was gar keinen Halt findet, verschwindet."""
    if sample.ground == "air":
        return sample
    work = Work(sample)
    thin = re.compile(r"water$|lava$|kelp|seagrass|vine|web$|coral|torch|banner|fire$|light$")
    solid = work.table(lambda s: bool(s) and not is_soft(s) and not thin.search(s.partition("[")[0]))
    found = False
    for spots in _pieces(solid):
        if len(spots) > 3:
            continue
        cells = [(x + work.o[0], y + work.o[1], z + work.o[2]) for x, y, z in spots]
        low, high = min(cells, key=lambda p: p[1]), max(cells, key=lambda p: p[1])
        if low[1] <= (31 if sample.ground == "rock" else 0) or not any(is_full(work.at(*p)) or re.search(r"_wall|bulb|sea_lantern", work.at(*p)) for p in cells):
            continue
        body, light = work.at(*low), bool(re.search(r"lantern|lamp|bulb|glow|light", work.at(*low)))
        up = next((k for k in range(1, 9) if work.full(high[0], high[1] + k, high[2])), None)
        down = next((k for k in range(1, 9) if work.full(low[0], low[1] - k, low[2])), None)
        found = True
        if "bell[" in body:                       # eine Glocke, deren Balken frei im Turm schwebt: Der Balken reicht jetzt von Wand zu Wand.
            for dx, dz in ((1, 0), (0, 1)):
                reach = [next((k for k in range(1, 5) if not is_air(work.at(high[0] + s * k * dx, high[1], high[2] + s * k * dz))), None) for s in (-1, 1)]
                if all(reach):
                    for k in range(1 - reach[0], reach[1]):
                        work.put(high[0] + k * dx, high[1], high[2] + k * dz, work.at(*high), True)
                    break
            continue
        if down and not light and down <= 3 or down and not up and down <= 6:
            for k in range(1, down):
                around = [work.at(low[0] + dx, low[1] - k, low[2] + dz) for dx, dz in STEP.values()]
                floor = next((a for a in around if is_full(a) and around.count(a) > 1), body)       # (ein Loch in der Diele bekommt Diele)
                work.put(low[0], low[1] - k, low[2], floor if not light else M + "polished_blackstone_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]", True)
        elif up:
            for k in range(1, up):
                work.put(high[0], high[1] + k, high[2], M + "iron_chain[axis=y,waterlogged=false]", True)
        else:
            kept = [(p, work.at(*p)) for p in cells]
            for p in cells:
                work.cells[work.cell(*p)] = -1
            if light:                             # eine Lampe rückt herunter, bis sie aufsitzt
                for drop in range(1, 4):
                    x, y, z = low[0], low[1] - drop, low[2]
                    if any(solid[c] for a in (-1, 0, 1) for b in (-1, 0) for d in (-1, 0, 1) if (c := work.cell(x + a, y + b, z + d))):
                        for (a, b, d), state in kept:
                            work.put(a, b - drop, d, state, True)
                        break
    return work.done() if found else sample


@rule(r"site/dune_ruin_\d/\d+")
def relics(sample):
    """Jede Dünenruine birgt drei Stellen verdächtigen Sand (DuneRuin.relics); am Obelisken verschwand in Java eine davon unter dem Weg."""
    finds = [e for e in sample.data["block_entities"] if "archaeology" in str(e["nbt"].get("LootTable"))]
    if not finds or len(finds) >= 3:
        return sample
    work = Work(sample)
    taken = [tuple(e["pos"]) for e in finds]
    spots = [(x, y, z) for x, y, z in work.find(r"^minecraft:sand$") if y == -1 and math.hypot(x, z) < 9.4 and work.at(x, 0, z) in ("", AIR)
             and all(abs(x - a) + abs(z - c) >= 6 for a, _, c in taken) and work.at(x, y - 1, z)]
    if not spots:
        return sample
    x, y, z = max(spots, key=lambda p: _noise_at(p[0], 77, p[2]))
    work.put(x, y, z, work.at(*taken[0]), True)
    work.data(x, y, z, {k: v for k, v in finds[0]["nbt"].items() if k not in ("x", "y", "z")})
    return work.done()


@rule(r"shadow/crystal_mine/\d+")
def crystal_mine(sample):
    """Die Halle und die Stollen liegen 26 Blöcke tief. In Java ist dort überall Fels; auf Bedrock ist das Land der Schattenwelt nur vierzehn Schichten dick, darunter
    ist nichts: Man stünde in offenen Stollen über dem Abgrund, und die Kristalle fielen von den Wänden. Darum bringt die Mine ihren Fels mit."""
    work = Work(sample)
    ours = work.cells >= 0
    lying = np.array([work.o[1] + k < -2 for k in range(ours.shape[1])])[None, :, None]
    hull = ndimage.binary_dilation(ours & lying, np.ones((3, 3, 3), bool), iterations=2) & ~ours & lying
    for cell in np.argwhere(hull):
        x, y, z = (int(v) + o for v, o in zip(cell, work.o))
        work.put(x, y, z, K + ("deep_shadow_stone[axis=y]" if y < -10 else "shadow_stone"), True)
    return work.done()


@rule(r"(site|tower|lair)/.*(ice|frost).*")
def icicles(sample):
    """Eiszapfen unter umgedrehten Treppen: In Java bleiben sie hängen, bis jemand sie anstößt, auf Bedrock fallen sie sofort."""
    work, loose = Work(sample), []
    for x, y, z in sorted(work.find(r"^kingdomsatwar:icicle"), key=lambda p: -p[1]):
        above = work.at(x, y + 1, z)
        if above and not is_full(above) and "icicle" not in above:
            loose.append((x, y, z))
            work.put(x, y, z, AIR, True)
    return work.done() if loose else sample


@rule(r"site/(ember|lost)_gate/\d+")
def gateway(sample):
    """Im Rahmen der Pforten ist wirklich Platz: Steht dort Gras oder ein Hang, ließe sich das Tor sonst nicht entzünden."""
    work = Work(sample)
    frame = work.find(r"^minecraft:(crying_)?obsidian")
    axis = min((0, 2), key=lambda a: len({p[a] for p in frame if p[1] > 1}))
    plane = max({p[axis] for p in frame}, key=lambda v: sum(p[axis] == v for p in frame))
    upright = [p for p in frame if p[axis] == plane]
    along = 2 - axis
    low, high = min(p[along] for p in upright), max(p[along] for p in upright)
    bottom, top = min(p[1] for p in upright), max(p[1] for p in upright)
    for a in range(low + 1, high):
        for y in range(bottom + 1, top):
            at = (a, y, plane) if axis == 2 else (plane, y, a)
            if not work.at(*at):
                work.put(*at, AIR, True)
    return work.done()


#: Bruchstücke des Abgrunds, von deren Rand etwas ins Nichts stürzt (WorldShardFeature: jedes dritte aufrechte; der Export hat keins davon getroffen)
FALLS = {"lands_7": "water", "ember_2": "lava", "shadow_7": "water", "seam_6": "water", "great_3": "water", "great_7": "water"}


@rule(r"feature/abyss/shards_(lands_7|ember_2|shadow_7|seam_6|great_3|great_7)")
def world_falls(sample):
    """Eine Quelle in der Oberfläche, am äußersten Rand: Dort ist bis ganz nach unten nichts mehr im Weg."""
    work = Work(sample)
    solid = work.table(is_full)
    X, Y, Z = solid.shape
    middle = np.argwhere(solid).mean(axis=0)
    best = None
    for x, y, z in np.argwhere(solid & ~np.concatenate([solid[:, 1:], np.zeros_like(solid[:, :1])], axis=1)):
        if y < middle[1] - 1:
            continue
        ways = [(a, c) for a, c in STEP.values() if not (0 <= x + a < X and 0 <= z + c < Z) or not (work.cells[x + a, :y + 1, z + c] >= 0).any()]
        beside = sum(0 <= x + a < X and 0 <= z + c < Z and solid[x + a, y, z + c] for a, c in STEP.values())
        if len(ways) == 1 and beside == 3 and solid[x, y - 1, z]:
            far = float(np.hypot(x - middle[0], z - middle[2]))
            best = max(best or (-1.0, 0, 0, 0), (far, int(x), int(y), int(z)))
    if best is None:
        return sample
    _, x, y, z = best
    x, y, z = x + work.o[0], y + work.o[1], z + work.o[2]
    work.put(x, y, z, f"{M}{FALLS[sample.name.split('shards_')[1]]}[level=0]", True)
    work.put(x, y + 1, z, AIR, True)
    return work.done()


# ---------------------------------------------------------------------------------------------------------------- Dächer und Lampen
@rule(r"site/(bell_tower|star_raft)/\d+")
def hut_roof(sample):
    """Das Wärterhaus am Glockenturm und die Kajüte des Sternenfloßes sind in Java Kisten mit flachem Deckel. Hier tragen sie ein Satteldach: der First längs, vorn und hinten steht
    es einen Block über. (Der Kasten des Musters bleibt, wie er ist: Nach ihm richtet sich, wo es steht. Wo er zu eng ist, fehlt der Überstand.)"""
    (left_end, _, near_end), cells = sample.merged()
    right_end, far_end = left_end + cells.shape[0] - 1, near_end + cells.shape[2] - 1
    work = Work(sample)
    lid = [(x, y, z) for x, y, z in work.find(r"minecraft:(spruce|dark_oak)_slab\[type=bottom") if y == 3 and (work.full(x, 2, z) or work.name(x, 2, z) in ("air", "lantern", ""))]
    if not lid:
        return sample
    wood = work.name(*lid[0]).replace("_slab", "")
    x0, x1, z0, z1 = min(x for x, _, _ in lid), max(x for x, _, _ in lid), min(z for _, _, z in lid), max(z for _, _, z in lid)
    if len(lid) != (x1 - x0 + 1) * (z1 - z0 + 1):          # kein geschlossener Deckel: lieber nichts anfassen
        return sample
    along_z = z1 - z0 >= x1 - x0                           # der First läuft über die lange Seite
    a0, a1, b0, b1 = (x0, x1, z0, z1) if along_z else (z0, z1, x0, x1)
    low, high = ("east", "west") if along_z else ("south", "north")

    def put(a, y, b, state):
        x, z = (a, b) if along_z else (b, a)
        if left_end <= x <= right_end and near_end <= z <= far_end:
            work.put(x, y, z, state, True)

    for k in range((a1 - a0) // 2 + 2):
        left, right, y = a0 - 1 + k, a1 + 1 - k, 3 + k
        for b in range(b0 - 1, b1 + 2):
            if left == right:
                put(left, y, b, slab(f"{M}{wood}_slab"))
                continue
            put(left, y, b, stairs(f"{M}{wood}_stairs", low))
            put(right, y, b, stairs(f"{M}{wood}_stairs", high))
            if b0 <= b <= b1:
                for a in range(left + 1, right):           # Decke und Giebel
                    if k == 0 or b in (b0, b1):
                        put(a, y, b, f"{M}{wood}_planks")
        if right - left <= 1:
            break
    return work.done()


@rule(r"site/caravanserai/\d+")
def roof_patches(sample):
    """Auf dem Flachdach der Karawanserei fehlen einzelne Platten, gleichmäßig verstreut: Das sieht nach Baufehler aus, nicht nach Verfall, und man fällt hinein. Einzelne Löcher werden
    zu Fliesen, die größeren Breschen bleiben."""
    work = Work(sample)
    wide, _, long = work.cells.shape
    flat = lambda x, z: work.name(x, 4, z) in ("smooth_sandstone", "cut_sandstone", "sandstone", "chiseled_sandstone")
    for x in range(work.o[0] + 1, work.o[0] + wide - 1):
        for z in range(work.o[2] + 1, work.o[2] + long - 1):
            if work.name(x, 4, z) in ("air", "") and work.name(x, 5, z) in ("air", "") and work.name(x, 3, z) not in ("ladder", "iron_chain") and all(flat(x + a, z + c) for a, c in STEP.values()):
                work.put(x, 4, z, f"{M}cut_sandstone" if (x * 7 + z * 13) % 3 == 0 else f"{M}smooth_sandstone", True)
    return work.done()


@rule(r"arena/arcane_sphere/\w+")
def lamp_bowls(sample):
    """Die Säulen der Arkansphären (Schaft, breites Kapitell, eine Lampe obenauf) sahen von fern aus wie Kreuze. Um jede Lampe liegt darum ein Rand aus Stufen: eine Lampenschale
    statt eines Balkens mit Kopf."""
    work = Work(sample)
    for x, y, z in work.find(r"shroomlight|sea_lantern|glowstone|froglight|copper_bulb|_lamp|_crystal"):
        sides = [(x + a, z + c) for a, c in STEP.values()]
        capital = [work.at(a, y - 1, c) for a, c in sides]
        if y < 3 or not all("_stairs[" in s for s in capital) or not all(work.free(a, y, c) for a, c in sides):
            continue
        rim = slab(capital[0].partition("[")[0].replace("_stairs", "_slab"))
        for a, c in sides + [(x + a, z + c) for a in (-1, 1) for c in (-1, 1)]:
            work.put(a, y, c, rim)
    return work.done()

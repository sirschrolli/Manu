"""Die Wasserstollen der Alten als ganzes Netz (Aqueduct in Java). Der Exporter kennt nur ein Beispiel aus fünf Teilen; in Java würfelt der Plan ein Netz aus bis zu
vierzig: eine Brunnenkammer, gewölbte Kanäle mit Rinne und Gehwegen, Säulenzisternen, Treppen zwischen den Ebenen, vergitterte Zuläufe, Nischen der
Wasserwärter und eingestürzte Enden. Hier würfelt `plan` nach denselben Regeln, einmal je Spielart, höchstens 112 Blöcke breit (eine Vorlage des
Weltgenerators darf 128 haben).

Zu jedem Netz führt ein Schacht: mit dem Brunnenhaus aus Java oder (Spielarten 3 und 4) mit einem verfallenen Brunnen im Gras. In Java haben sechs von zehn Netzen
gar keinen Zugang; hier soll man sie finden können.

Koordinaten wie im Muster: Boden der Brunnenkammer y = 0, Erdoberfläche y = 30. Jedes Teil baut in seinem eigenen Rahmen nach Süden (+z)."""
from __future__ import annotations

import math
import random

from .pflege import AIR, K, M, Work, _noise_at, rule, stairs, turn

REACH, SURFACE, LOWEST = 55, 30, -12
WELL, TUNNEL, CISTERN, STEPS = range(4)
ALCOVE, COLLAPSED, END, INLETS, GOES_ON = 1, 2, 4, 8, 16
WATER = M + "water[level=0]"
#: Himmelsrichtungen als Vierteldrehungen von Süden aus (im Uhrzeigersinn): (dx, dz), Merkmal des Ausgangs
TURNS = (((0, 1), 4), ((-1, 0), 8), ((0, -1), 1), ((1, 0), 2))
ALCOVES, CISTERNS = "kingdomsatwar:chests/site/aqueduct_alcove", "kingdomsatwar:chests/site/aqueduct_cistern"


def _spun(x, z, quarters):
    for _ in range(quarters):
        x, z = -z, x
    return x, z


def _box(at, quarters, x0, y0, z0, x1, y1, z1):
    (ax, az), (bx, bz) = _spun(x0, z0, quarters), _spun(x1, z1, quarters)
    x, y, z = at
    return x + min(ax, bx), y + y0, z + min(az, bz), x + max(ax, bx), y + y1, z + max(az, bz)


def _meets(boxes, box) -> bool:
    x0, y0, z0, x1, y1, z1 = box[0] + 1, box[1] + 1, box[2] + 1, box[3] - 1, box[4] - 1, box[5] - 1
    return any(b[3] >= x0 and b[0] <= x1 and b[4] >= y0 and b[1] <= y1 and b[5] >= z0 and b[2] <= z1 for b in boxes)


def plan(seed: int):
    """Würfelt ein Netz: Liste aus [Teil, Ort, Vierteldrehungen, Angaben] (Aqueduct.plan)."""
    dice = random.Random(f"wasserstollen:{seed}")
    outside = lambda box: min(box[0], box[2]) < -REACH or max(box[3], box[5]) > REACH or box[4] > SURFACE - 7 or box[1] < LOWEST - 5  # noqa: E731
    pieces, taken, open_ends = [[WELL, (0, 0, 0), 0, [0]]], [(-7, -2, -7, 7, 8, 7)], []
    for q, ((dx, dz), _) in enumerate(TURNS):
        if dice.random() < 0.9:
            open_ends.append(((7 * dx, 0, 7 * dz), q, 0, pieces[0]))
    tunnels = []

    def connected(parent, quarter):
        if parent[0] in (WELL, CISTERN):
            parent[3][0] |= TURNS[quarter][1]
        elif parent[0] == TUNNEL:
            parent[3][1] |= GOES_ON

    while open_ends and len(pieces) < 40:
        at, q, depth, parent = open_ends.pop(0)
        if depth > 7:
            continue
        (dx, dz), _ = TURNS[q]
        if depth and parent[0] == TUNNEL and dice.random() < 0.25:
            dy = -1 if at[1] > 4 or at[1] >= LOWEST + 4 and dice.random() < 0.5 else 1
            box = _box(at, q, -4, min(0, dy * 4) - 2, 0, 4, max(0, dy * 4) + 8, 7)
            if _meets(taken, box) or outside(box):
                continue
            piece = [STEPS, at, q, [dy, parent]]
            pieces.append(piece)
            taken.append(box)
            connected(parent, q)
            open_ends.append(((at[0] + 8 * dx, at[1] + 4 * dy, at[2] + 8 * dz), q, depth + 1, piece))
            continue
        long = 12 + 6 * dice.randrange(4)
        box = _box(at, q, -5, -2, 0, 5, 6, long - 1)
        while (_meets(taken, box) or outside(box)) and long > 12:
            long -= 6
            box = _box(at, q, -5, -2, 0, 5, 6, long - 1)
        if _meets(taken, box) or outside(box):
            continue
        roll = dice.random()
        end = depth >= 6 or roll < 0.15
        flags = (ALCOVE if dice.random() < 0.35 else 0) | (INLETS if dice.random() < 0.5 else 0) | (COLLAPSED if end and dice.random() < 0.5 else 0)
        piece = [TUNNEL, at, q, [long, flags]]
        pieces.append(piece)
        tunnels.append(piece)
        taken.append(box)
        connected(parent, q)
        if end:
            continue
        far = (at[0] + long * dx, at[1], at[2] + long * dz)
        if roll < 0.55:
            middle = (far[0] + 7 * dx, far[1], far[2] + 7 * dz)
            hall = (middle[0] - 7, middle[1] - 4, middle[2] - 7, middle[0] + 7, middle[1] + 9, middle[2] + 7)
            if _meets(taken, hall) or outside(hall):
                continue
            cistern = [CISTERN, middle, 0, [TURNS[(q + 2) % 4][1]]]
            pieces.append(cistern)
            taken.append(hall)
            piece[3][1] |= GOES_ON
            for step in (0, 1, 3):
                if dice.random() < (0.6 if step == 0 else 0.75):
                    (nx, nz), _ = TURNS[(q + step) % 4]
                    open_ends.append(((middle[0] + 7 * nx, middle[1], middle[2] + 7 * nz), (q + step) % 4, depth + 1, cistern))
        else:
            open_ends.append((far, q, depth + 1, piece))
    # eine Treppe, an die nichts mehr passte, führte ins blanke Gestein: Sie entfällt, der Kanal davor endet
    for piece in [p for p in pieces if p[0] == STEPS]:
        above, (dx, dz) = piece[3].pop(), TURNS[piece[2]][0]
        far = (piece[1][0] + 8 * dx, piece[1][1] + 4 * piece[3][0], piece[1][2] + 8 * dz)
        if not any(p[1] == far and p[2] == piece[2] and p[0] != CISTERN for p in pieces):
            pieces.remove(piece)
            above[3][1] &= ~GOES_ON
    for piece in tunnels:
        if not piece[3][1] & (GOES_ON | COLLAPSED):
            piece[3][1] |= END
    return pieces


class Part:
    """Ein Teil des Netzes in seinem eigenen Rahmen (Aqueduct.Works)."""

    def __init__(self, kind: int, at, quarters: int, info: list, ruined: bool):
        self.kind, self.origin, self.quarters, self.info, self.ruined = kind, at, quarters, info, ruined
        self.blocks, self.nbt = {}, {}
        (self.well, self.tunnel, self.cistern, self.steps)[kind]()

    # ---- Baustoffe
    def noise(self, x, y, z) -> float:
        return _noise_at(x + 3 * self.origin[0] + 7, y + self.origin[1], z + 5 * self.origin[2] - 11)

    def wall(self, x, y, z) -> str:
        n = self.noise(x, y, z)
        return M + ("stone_bricks" if n < 0.52 else "mossy_stone_bricks" if n < 0.72 else "cracked_stone_bricks" if n < 0.86 else "tuff_bricks")

    def walk(self, x, y, z) -> str:
        if abs(x) == 1:
            return M + "polished_tuff"
        n = self.noise(x, y + 50, z)
        return M + ("polished_andesite" if n < 0.7 else "andesite" if n < 0.85 else "mossy_stone_bricks")

    # ---- Setzen
    def set(self, x, y, z, state):
        self.blocks[x, y, z] = state
        self.nbt.pop((x, y, z), None)

    def full(self, x, y, z) -> bool:
        return self.blocks.get((x, y, z), "").endswith("bricks")

    def lamp(self, x, y, z, chain: int = 0):
        for k in range(1, chain + 1):
            self.set(x, y + k, z, M + "iron_chain[axis=y,waterlogged=false]")
        self.set(x, y, z, M + "lantern[hanging=true,waterlogged=false]")

    def chest(self, x, y, z, facing, loot, wet=False):
        self.set(x, y, z, f"{M}chest[facing={facing},type=single,waterlogged={str(wet).lower()}]")
        self.nbt[x, y, z] = {"id": M + "chest", "LootTable": loot}

    # ---- Kanal
    def tunnel(self):
        """Tonnengewölbe, Rinne in der Mitte, Gehwege, alle sechs Blöcke ein Gurtbogen; am Ende ein Gitter oder Geröll."""
        long, flags = self.info
        last = long - 4 if flags & COLLAPSED else long
        for z in range(long):
            rib = z % 6 == 3
            self.section(z, rib, z < last)
            if z >= last:
                for x in range(-2, 3):
                    high = 1 + int(self.noise(x, 1, z) * 3) + z - last
                    for y in range(min(4, high) + 1):
                        n = self.noise(x, y, z + 99)
                        self.set(x, y, z, M + ("cobblestone" if n < 0.5 else "mossy_cobblestone" if n < 0.8 else "andesite"))
                continue
            if rib and z % 12 == 3:
                self.lamp(0, 3, z, 1)
            if flags & INLETS and z % 12 == 9:
                self.inlet(z, 1 if self.noise(0, 9, z) < 0.5 else -1)
            for x in (-2, 2):
                y = 1 + int(self.noise(x, 3, z) * 2)
                if self.noise(x, 2, z) < 0.08 and self.full(x + (1 if x > 0 else -1), y, z):
                    self.set(x, y, z, M + f"glow_lichen[down=false,east={str(x > 0).lower()},north=false,south=false,up=false,waterlogged=false,west={str(x < 0).lower()}]")
        if flags & ALCOVE and last > 8:
            middle = last // 2
            self.alcove(middle + (1 if middle % 6 == 3 else 0), 1 if self.noise(1, 1, 1) < 0.5 else -1)
        if flags & END:
            z = long - 1
            for x in range(-2, 3):
                for y in range(1, 5):
                    bars = f"{M}iron_bars[east=true,north=false,south=false,waterlogged=false,west=true]"
                    self.set(x, y, z, bars if abs(x) <= 1 and y <= 3 else self.wall(x, y, z))
            self.set(0, 0, z, M + "stone_bricks")

    def section(self, z, rib, open_):
        for x in range(-3, 4):
            self.set(x, -1, z, M + "smooth_stone" if x == 0 else self.wall(x, -1, z))
            if abs(x) == 3:
                for y in range(6):
                    self.set(x, y, z, M + ("chiseled_tuff_bricks" if y in (0, 4) else "tuff_bricks") if rib else self.wall(x, y, z))
                continue
            for y in range(1, 4 if abs(x) == 2 else 5):
                if open_:
                    self.set(x, y, z, AIR)
            self.set(x, 0, z, (WATER if open_ else M + "gravel") if x == 0 else self.walk(x, 0, z))
        spring = M + ("tuff_brick_stairs" if rib else "stone_brick_stairs")
        for x, y in ((2, 4), (1, 5)):
            self.set(-x, y, z, stairs(spring, "west", "top", "straight"))
            self.set(x, y, z, stairs(spring, "east", "top", "straight"))
        self.set(0, 5, z, M + ("chiseled_tuff" if rib else "stone_bricks"))
        self.set(-2, 5, z, self.wall(-2, 5, z))
        self.set(2, 5, z, self.wall(2, 5, z))
        for x in (-1, 0, 1):
            self.set(x, 6, z, self.wall(x, 6, z))

    def inlet(self, z, side):
        """Ein vergitterter Zulauf: hinter dem Gitter steht Wasser."""
        wx = 3 * side
        for y in (1, 2):
            self.set(wx, y, z, f"{M}iron_bars[east=false,north=true,south=true,waterlogged=false,west=false]")
            self.set(wx + side, y, z, WATER)
            for a, c in ((2 * side, 0), (side, -1), (side, 1)):
                self.set(wx + a, y, z + c, self.wall(wx + a, y, z + c))
        for y in (0, 3):
            self.set(wx + side, y, z, self.wall(wx + side, y, z))
        self.set(wx - side, 1, z, M + "moss_carpet")

    def alcove(self, z, side):
        """Eine Nische der Wasserwärter: Truhe, Fass, Schleifstein, Laterne."""
        for dz in (-1, 0, 1):
            for d in (3, 4, 5):
                for y in range(5):
                    self.set(d * side, y, z + dz, AIR if d <= 4 and 1 <= y <= 3 else self.wall(d * side, y, z + dz))
            for d in (3, 4):
                self.set(d * side, 0, z + dz, self.walk(2, 0, z + dz))
        for dz in (-2, 2):                                    # die Seiten der Nische
            for y in range(1, 4):
                self.set(4 * side, y, z + dz, self.wall(4 * side, y, z + dz))
        self.chest(4 * side, 1, z, "west" if side > 0 else "east", ALCOVES)
        self.set(4 * side, 1, z - 1, M + "barrel[facing=up,open=false]")
        self.set(4 * side, 1, z + 1, M + "grindstone[face=floor,facing=north]")
        self.lamp(4 * side, 3, z)

    # ---- Treppe
    def steps(self):
        """Eine Treppe zwischen zwei Ebenen: Gewölbe und Wände steigen mit."""
        dy = self.info[0]
        for z in range(8):
            h, rib = z // 2 if dy > 0 else -((z + 1) // 2), z % 4 == 2
            for x in range(-3, 4):
                self.set(x, h - 1, z, self.wall(x, h - 1, z))
                if abs(x) == 3:
                    for y in range(h, h + 7):
                        self.set(x, y, z, M + "tuff_bricks" if rib else self.wall(x, y, z))
                    continue
                for y in range(h + 1, h + (5 if abs(x) == 2 else 6)):
                    self.set(x, y, z, AIR)
                self.set(x, h, z, self.walk(2, h, z))
                if z % 2:
                    self.set(x, h + 1, z, stairs(M + "stone_brick_stairs", "south" if dy > 0 else "north", "bottom", "straight"))
            for x, y in ((2, 5), (1, 6)):
                self.set(-x, h + y, z, stairs(M + "stone_brick_stairs", "west", "top", "straight"))
                self.set(x, h + y, z, stairs(M + "stone_brick_stairs", "east", "top", "straight"))
            self.set(0, h + 6, z, M + ("chiseled_tuff" if rib else "stone_bricks"))
            for x in range(-2, 3):
                self.set(x, h + 7, z, self.wall(x, h + 7, z))
            if z == 4:
                self.lamp(0, h + 5, z)

    # ---- Zisterne
    def cistern(self):
        """Eine Halle über einem tiefen, von unten leuchtenden Becken, aus dem vier Säulen mit Bögen steigen."""
        exits, top = self.info[0], 9
        for x in range(-7, 8):
            for z in range(-7, 8):
                pool = abs(x) <= 4 and abs(z) <= 4
                self.set(x, -4, z, self.wall(x, -4, z))
                if abs(x) == 7 or abs(z) == 7:
                    for y in range(-3, top + 1):
                        self.set(x, y, z, self.wall(x, y, z))
                    continue
                if pool:
                    self.set(x, -3, z, M + "smooth_stone")
                    for y in range(-2, 1):
                        self.set(x, y, z, WATER)
                else:
                    for y in range(-3, 0):
                        self.set(x, y, z, self.wall(x, y, z))
                    self.set(x, 0, z, WATER if x == 0 or z == 0 else self.walk(1 if abs(x) == 5 or abs(z) == 5 else 2, 0, z + x))
                for y in range(1, top):
                    self.set(x, y, z, AIR)
                self.set(x, top, z, self.wall(x, top, z))
        for q, ((dx, dz), bit) in enumerate(TURNS):
            lx, lz = -dz, dx
            for s in range(-2, 3):
                x, z = 7 * dx + s * lx, 7 * dz + s * lz
                for y in range(1, 5):
                    if exits & bit:
                        self.set(x, y, z, AIR)
                    elif abs(s) <= 1 and y <= 3:
                        self.set(x, y, z, M + ("chiseled_stone_bricks" if s == 0 else "mossy_stone_bricks"))
                if exits & bit:
                    self.set(x, 0, z, WATER if s == 0 else self.walk(2, 0, z))
            if exits & bit:                                    # ein Bogen über dem Ausgang
                x, z = 6 * dx, 6 * dz
                side = {(1, 0): "east", (-1, 0): "west", (0, 1): "south", (0, -1): "north"}
                self.set(x + 2 * lx, 5, z + 2 * lz, stairs(M + "tuff_brick_stairs", side[lx, lz], "top", "straight"))
                self.set(x - 2 * lx, 5, z - 2 * lz, stairs(M + "tuff_brick_stairs", side[-lx, -lz], "top", "straight"))
                for s in (-1, 0, 1):
                    self.set(x + s * lx, 6, z + s * lz, M + "tuff_bricks")
        for x, z in ((-2, -2), (2, -2), (-2, 2), (2, 2), (-5, -5), (5, -5), (-5, 5), (5, 5)):
            for y in range(-3 if abs(x) == 2 else 1, top):
                self.set(x, y, z, M + ("chiseled_stone_bricks" if y in (1, 6) else "tuff_bricks" if y == 7 else "stone_bricks"))
        for a in (-2, 2):
            for q, facing in ((-1, "west"), (1, "east")):
                self.set(q, 7, a, stairs(M + "stone_brick_stairs", facing, "top", "straight"))
            for q, facing in ((-1, "north"), (1, "south")):
                self.set(a, 7, q, stairs(M + "stone_brick_stairs", facing, "top", "straight"))
            self.set(0, 7, a, M + "chiseled_tuff")
            self.set(a, 7, 0, M + "chiseled_tuff")
            for i in (-1, 0, 1):
                self.set(i, 8, a, M + "tuff_bricks")
                self.set(a, 8, i, M + "tuff_bricks")
            self.lamp(0, 6, a)
            self.lamp(a, 6, 0)
        for x, z in ((0, 0), (0, -3), (0, 3), (-3, 0), (3, 0), (2, 2), (2, -2), (-2, 2), (-2, -2)):
            self.set(x, -3, z, M + "sea_lantern")
        self.lamp(0, 6, 0, 2)
        self.chest(3, -2, -1, "south", CISTERNS, wet=True)
        for x in range(-6, 7):
            for z in range(-6, 7):
                if (abs(x) == 6 or abs(z) == 6) and self.noise(x, 1, z) < 0.06 and self.blocks[x, 1, z] == AIR and self.blocks[x, 0, z] != WATER:
                    self.set(x, 1, z, M + "moss_carpet")

    # ---- Brunnenkammer
    def well(self):
        """Ein runder Raum mit Kuppel, in der Mitte das Becken unter dem Schacht, der bis an die Oberfläche reicht."""
        exits, shaft = self.info[0], SURFACE
        for x in range(-7, 8):
            for z in range(-7, 8):
                r = math.hypot(x, z)
                if r > 7.5:
                    continue
                dome = 5 + round(2 * math.sqrt(max(0, 1 - (r / 6.6) ** 2)))
                self.set(x, -1, z, self.wall(x, -1, z))
                if r > 6.4:
                    for y in range(dome + 2):
                        self.set(x, y, z, self.wall(x, y, z))
                    continue
                basin = abs(x) <= 1 and abs(z) <= 1
                self.set(x, 0, z, WATER if basin else M + ("polished_andesite" if (x + z) % 2 == 0 else "stone_bricks"))
                for y in range(1, dome + 1):
                    self.set(x, y, z, AIR)
                self.set(x, dome + 1, z, self.wall(x, dome + 1, z))
        ring = M + "stone_brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]"
        for x in range(-2, 3):
            for z in range(-2, 3):
                if abs(x) == 2 or abs(z) == 2:
                    self.set(x, 1, z, ring if (x + z) % 2 == 0 else M + "stone_bricks")
        for (dx, dz), bit in TURNS:
            if not exits & bit:
                continue
            for s in range(-2, 3):
                for d in (6, 7):
                    x, z = d * dx - s * dz, d * dz + s * dx
                    for y in range(1, 5):
                        self.set(x, y, z, AIR)
                    self.set(x, 0, z, WATER if s == 0 else self.walk(2, 0, z))
            for d in range(2, 6):
                self.set(d * dx, 0, d * dz, WATER)
        self.set(-4, 1, -3, M + "crafting_table")
        for x, y, z in ((-5, 1, -2), (-5, 1, -1), (-5, 2, -2)):
            self.set(x, y, z, M + "barrel[facing=up,open=false]")
        self.chest(4, 1, -3, "west", ALCOVES)
        self.set(4, 1, 3, M + "cauldron")
        self.lamp(-4, 5, 4, 1)
        self.lamp(4, 5, -4, 1)
        # der Schacht mit der Leiter
        for y in range(7, shaft + 1):
            for x in range(-2, 3):
                for z in range(-2, 3):
                    self.set(x, y, z, AIR if abs(x) <= 1 and abs(z) <= 1 else self.wall(x, y, z))
        for y in range(1, shaft + 1):
            self.set(0, y, -1, M + "ladder[facing=south,waterlogged=false]")
            if y < 7:
                self.set(0, y, -2, M + "stone_bricks" if y == 1 else self.wall(0, y, -2))
        # am Fuß der Leiter ein fester Tritt und eine Lücke im Rand: In Java stand man dort im Becken und kam kaum über die Mauer
        for x in (0, 1):
            self.set(x, 0, -1, M + "polished_tuff")
        self.set(2, 1, -1, AIR)
        for y in (11, 18, 25):                                  # im Schacht glimmt es an den Wänden
            self.set(1, y, 0, M + "glow_lichen[down=false,east=true,north=false,south=false,up=false,waterlogged=false,west=false]")
        (self.fallen if self.ruined else self.house)(shaft)

    def house(self, g):
        """Das Brunnenhaus: Rand aus Ziegeln, vier Pfosten, ein Satteldach, eine Haspel mit Kette."""
        post = M + "stone_brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]"
        for x in range(-3, 4):
            for z in range(-3, 4):
                if abs(x) > 1 or abs(z) > 1:
                    self.set(x, g, z, M + ("stone_bricks" if abs(x) == 3 or abs(z) == 3 else "polished_andesite"))
                    for y in range(g - 3, g):
                        if (x, y, z) not in self.blocks:
                            self.set(x, y, z, self.wall(x, y, z))
                for y in range(g + 1, g + 7):
                    self.set(x, y, z, AIR)
                if max(abs(x), abs(z)) == 2:
                    self.set(x, g + 1, z, post)
        self.set(0, g + 1, -2, AIR)
        for x in (-2, 2):
            for z in (-2, 2):
                for y in range(g + 2, g + 5):
                    self.set(x, y, z, M + "spruce_log[axis=y]")
            for y in (g + 2, g + 3):
                self.set(x, y, 0, M + "spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]")
        for x in range(-3, 4):
            for z, facing in ((-2, "south"), (2, "north")):
                self.set(x, g + 5, z, stairs(M + "spruce_stairs", facing, "bottom", "straight"))
                self.set(x, g + 5, z // 2, M + "spruce_planks")
                self.set(x, g + 6, z // 2, stairs(M + "spruce_stairs", facing, "bottom", "straight"))
            self.set(x, g + 6, 0, M + "spruce_slab[type=bottom,waterlogged=false]")
            self.set(x, g + 5, 0, AIR)
        for x in range(-2, 3):
            self.set(x, g + 4, 0, M + "stripped_spruce_log[axis=x]")
        self.lamp(0, g + 2, 0, 1)

    def fallen(self, g):
        """Ein verfallener Brunnen: Der Rand ist halb eingestürzt, das Dach längst fort, Moos und Farn wachsen darüber."""
        for x in range(-4, 5):
            for z in range(-4, 5):
                far, n = max(abs(x), abs(z)), self.noise(x, 200, z)
                if far <= 1:
                    for y in range(g + 1, g + 4):
                        self.set(x, y, z, AIR)
                    continue
                if far <= 3:
                    for y in range(g - 2, g):
                        if (x, y, z) not in self.blocks:
                            self.set(x, y, z, M + "dirt")
                    self.set(x, g, z, M + ("mossy_stone_bricks" if n < 0.4 else "mossy_cobblestone" if n < 0.6 else "moss_block" if n < 0.75 else "grass_block[snowy=false]"))
                    for y in range(g + 1, g + 4):
                        self.set(x, y, z, AIR)
                if far == 2 and not (x == 0 and z == -2):
                    if n < 0.75:
                        self.set(x, g + 1, z, self.wall(x, g + 1, z) if n > 0.15 else M + "mossy_cobblestone")
                    if n < 0.2:
                        self.set(x, g + 2, z, M + "mossy_stone_brick_slab[type=bottom,waterlogged=false]")
                elif 3 <= far and self.noise(x, 201, z) < 0.35:
                    ground = self.blocks.get((x, g, z), "")
                    if far == 4 and self.noise(x, 202, z) < 0.4:
                        self.set(x, g + 1, z, M + "mossy_cobblestone")
                    elif "grass" in ground or "moss_block" in ground:
                        self.set(x, g + 1, z, M + ("fern" if n < 0.6 else "short_grass"))
                    elif ground:
                        self.set(x, g + 1, z, M + "moss_carpet")
        for y in (g + 2, g + 3):                                 # ein Pfosten der Haspel steht noch
            self.set(2, y, 2, M + "spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]")
        self.set(2, g + 1, 2, M + "mossy_stone_bricks")

    # ---- Ins Muster
    def lay(self, work: Work):
        ox, oy, oz = self.origin
        for (x, y, z), state in self.blocks.items():
            a, c = _spun(x, z, self.quarters)
            work.put(ox + a, oy + y, oz + c, turn(state, self.quarters), True)
        for (x, y, z), nbt in self.nbt.items():
            a, c = _spun(x, z, self.quarters)
            work.data(ox + a, oy + y, oz + c, nbt)


#: Je Spielart der Würfel, der ein großes, ausgewogenes Netz gibt (gesucht mit `search`)
SEEDS = (3979, 2979, 921, 2291, 1371)


def search(count: int = 5, tries: int = 4000) -> list:
    """Die besten Netze unter vielen Würfen: viele Teile, mindestens drei Zisternen und zwei Treppen, Truhen – und jedes anders."""
    found = []
    for seed in range(tries):
        pieces = plan(seed)
        kinds = [p[0] for p in pieces]
        chests = 1 + kinds.count(CISTERN) + sum(p[0] == TUNNEL and bool(p[3][1] & ALCOVE) for p in pieces)
        if kinds.count(CISTERN) >= 3 and kinds.count(STEPS) >= 2 and 4 <= chests <= 13:
            found.append((len(pieces) + kinds.count(CISTERN), seed))
    return [seed for _, seed in sorted(found, reverse=True)[:count]]


@rule(r"site/aqueduct/\d+")
def aqueduct(sample):
    variant = int(sample.name.rsplit("/", 1)[1])
    work = Work(sample, grow=REACH, depth=20)
    work.cells[:] = -1
    sample.data["block_entities"] = []
    for piece in plan(SEEDS[variant]):
        Part(*piece, variant >= 3).lay(work)
    return work.done()


#: Zwei Spielarten mehr als im Export: Netze mit verfallenem Brunnen
EXTRA = {f"site/aqueduct/{n}": f"site/aqueduct/{n - 3}" for n in range(3, len(SEEDS))}


def derive(name: str, sample):
    sample.name = name
    return aqueduct(sample)

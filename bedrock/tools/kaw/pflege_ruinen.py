"""Die Burgruinen der Oberwelt. In Java ist eine Burgruine ein Hof von neun mal neun Blöcken mit vier Säulen (CastleRuinFeature); hier war es wirklich einmal eine
Burg: eine Ringmauer mit Wehrgang und Zinnen, vier Ecktürme in verschiedenen Stadien des Verfalls, ein Torbogen mit verrostetem Fallgitter, der Stumpf des
Bergfrieds mit der Truhe, dazwischen Geröll, Efeu und ein Baum, der durch die Mauern gewachsen ist. Wo Banditen hausen, brennt ihr Lagerfeuer.

Truhe und Banditen bleiben genau dort, wo sie in Java sind. Jede Spielart entsteht aus ihrer Nummer, also immer gleich."""
from __future__ import annotations

import math
import random
import re

import numpy as np

from .pflege import AIR, K, M, STEP, Work, _noise_at, is_full, rule, stairs

#: Halbe Kantenlänge der Ringmauer, Mitte und Halbmesser der Ecktürme
WALL, CORNER, ROUND = 10, 9, 3.3
WHOLE, BROKEN, STUMP, FALLEN = range(4)
GRASS = M + "grass_block[snowy=false]"
_SIDE = {(1, 0): "east", (-1, 0): "west", (0, 1): "south", (0, -1): "north"}


class Ruin:
    def __init__(self, work: Work, seed: int):
        self.w, self.seed, self.random = work, seed, random.Random(f"burgruine:{seed}")
        chest = work.find(r"^minecraft:chest\[")[0]
        self.chest = (chest, work.at(*chest))
        self.s, self.t = (1 if chest[0] > 0 else -1), (1 if chest[2] > 0 else -1)
        self.robbers = any("bandit" in e["id"] for e in work.sample.data["entities"])
        self.phase = [self.random.uniform(0, 6.28) for _ in range(4)]
        self.built = set()

    # ---- Baustoffe
    def noise(self, x, y, z) -> float:
        return _noise_at(x + 101 * self.seed, y, z - 67 * self.seed)

    def stone(self, x, y, z) -> str:
        n = self.noise(x, y, z) - (0.12 if y < 2 else 0)
        return K + ("mossy_wall_stones" if n < 0.24 else "medieval_stone" if n < 0.66 else "cracked_stone_blocks" if n < 0.85 else "weathered_stone_bricks")

    def rubble(self, x, z) -> str:
        n = self.noise(x, 31, z)
        return M + "cobblestone" if n < 0.3 else M + "mossy_cobblestone" if n < 0.6 else K + "cracked_stone_blocks" if n < 0.85 else K + "rough_fieldstone"

    def put(self, x, y, z, state: str):
        self.w.put(x, y, z, state, True)
        self.built.add((x, y, z))

    def at(self, x, y, z) -> str:
        return self.w.at(x, y, z)

    # ---- Bauen
    def build(self):
        w = self.w
        w.cells[:] = -1
        gate = -self.t                                   # das Tor liegt der Truhe gegenüber
        states = [WHOLE, BROKEN, STUMP, FALLEN]
        first = self.seed % 4
        # der stolzeste Turm steht nie über dem Bergfried
        corners = [(self.s, -self.t), (-self.s, -self.t), (-self.s, self.t), (self.s, self.t)]
        self.towers = {corner: states[(i * (1 if self.seed % 2 else 3) + (0 if first < 2 else 1)) % 4] if i < 3 else None for i, corner in enumerate(corners)}
        self.towers[corners[3]] = next(state for state in states if state not in self.towers.values())
        self.floor()
        self.curtain(gate)
        for (sx, sz), state in self.towers.items():
            self.tower(sx * CORNER, sz * CORNER, state)
        self.gate(gate)
        self.keep()
        self.settle()
        self.heaps()
        (self.camp if self.robbers else self.well)()
        self.tree()
        self.green()
        w.put(*self.chest[0], self.chest[1], True)
        x, y, z, facing = self.flag
        w.put(x, y, z, f"{M}{'black' if self.robbers else 'light_gray'}_wall_banner[facing={facing}]", True)
        w.data(x, y, z, {"id": M + "banner"})
        w.put(x, y - 1, z, AIR, True)

    def floor(self):
        """Der Hof: Pflaster, das im Gras verschwindet."""
        for x in range(-WALL, WALL + 1):
            for z in range(-WALL, WALL + 1):
                n = 0.6 * self.noise(x // 3, 40, z // 3) + 0.4 * self.noise(x, 41, z)
                self.w.put(x, -1, z, K + "cracked_stone_blocks" if n < 0.3 else K + "rough_fieldstone" if n < 0.4 else M + "coarse_dirt" if n < 0.5 else GRASS, True)

    def left(self, u: float) -> float:
        """Wie viel an der Stelle u der Ringmauer (0 … 80) noch steht: 0 nichts, 1 alles."""
        a, b, c, _ = self.phase
        return 0.5 + 0.42 * math.sin(u * 0.157 + a) + 0.3 * math.sin(u * 0.393 + b) + 0.12 * math.sin(u * 1.1 + c)

    def curtain(self, gate: int):
        for u in range(8 * WALL):
            side, along = divmod(u, 2 * WALL)
            a = along - WALL
            x, z = ((a, -WALL), (WALL, a), (-a, WALL), (-WALL, -a))[side]
            keep = 0.9 if z == gate * WALL and abs(x) <= 4 else 0.0
            high = 6.6 * max(keep, min(1.0, self.left(u)))
            full = int(high)
            for y in range(full):
                self.put(x, y, z, self.stone(x, y, z))
            self.w.put(x, -1, z, K + "rough_fieldstone", True)
            out = ((0, -1), (1, 0), (0, 1), (-1, 0))[side]
            corner = abs(x) >= CORNER - 2 and abs(z) >= CORNER - 2
            if full >= 6 and not corner:
                self.put(x, 6, z, f"{K}medieval_stone_battlement[facing={_SIDE[-out[0], -out[1]]}]")
                if self.noise(x, 44, z) > 0.25:                                # der Wehrgang
                    self.put(x - out[0], 4, z - out[1], M + "spruce_slab[type=top,waterlogged=false]")
                if a % 5 == 0:                                                 # auf Kragbalken
                    self.put(x - out[0], 3, z - out[1], stairs(M + "spruce_stairs", _SIDE[out], "top", "straight"))
            elif full and high - full > 0.5:
                self.put(x, full, z, K + "cracked_stone_block_slab[type=bottom,waterlogged=false]")
            if not corner and a % 5 == 0 and 3 <= full:                        # Strebe außen
                for y in range(min(full - 1, 3)):
                    self.put(x + out[0], y, z + out[1], self.stone(x + out[0], y, z + out[1]))
                self.put(x + out[0], min(full - 1, 3), z + out[1], stairs(K + "medieval_stone_stairs", _SIDE[-out[0], -out[1]], "bottom", "straight"))
            if not corner and a % 5 in (2, 3) and a % 10 < 5 and full >= 5 and a % 5 == 2 and z != gate * WALL:    # Schießscharte
                for y in (2, 3):
                    self.w.put(x, y, z, AIR, True)

    def tower(self, cx: int, cz: int, state: int):
        sx, sz = (1 if cx > 0 else -1), (1 if cz > 0 else -1)
        lean = self.random.uniform(0, 6.28)
        for dx in range(-5, 6):
            for dz in range(-5, 6):
                r, x, z = math.hypot(dx, dz), cx + dx, cz + dz
                if r > ROUND + 1:
                    continue
                tilt = dx * math.cos(lean) + dz * math.sin(lean)
                high = {WHOLE: 11, BROKEN: 7.5 - 1.1 * tilt, STUMP: 3.6 - 0.5 * tilt, FALLEN: 1.2 - 0.6 * tilt}[state]
                if state != WHOLE:
                    high += 1.6 * (self.noise(x, 50, z) - 0.5)
                if r > ROUND:                                                 # ein vorspringender Sockel, oben beim ganzen Turm ein Kranz
                    if state != FALLEN and high > 2:
                        self.put(x, 0, z, self.stone(x, 0, z))
                    if state == WHOLE:
                        self.put(x, 9, z, K + "medieval_stone_slab[type=top,waterlogged=false]")
                        self.put(x, 10, z, self.stone(x, 10, z))
                        if (round(math.degrees(math.atan2(dz, dx)) / 22.5)) % 2 == 0:
                            self.put(x, 11, z, self.stone(x, 11, z))
                    continue
                ring = r > ROUND - 1.15
                self.w.put(x, -1, z, K + ("rough_fieldstone" if ring else "cracked_stone_blocks"), True)
                for y in range(max(0, int(high))):
                    if ring:
                        self.put(x, y, z, self.stone(x, y, z))
                    elif state == WHOLE:
                        self.w.put(x, y, z, AIR, True)
                if state == WHOLE and not ring:
                    self.put(x, 5, z, M + "spruce_planks")
                    self.put(x, 9, z, M + "spruce_planks")
                elif state == BROKEN and not ring and high > 5.5 and self.noise(x, 51, z) > 0.35:
                    self.put(x, 5, z, M + "spruce_planks")
        # die Tür zum Hof, und im ganzen Turm eine Leiter bis hinauf
        if state in (WHOLE, BROKEN):
            for k in (2, 3, 4):
                for y in (0, 1):
                    if (cx - sx * k, cz) != (cx, cz):
                        self.w.put(cx - sx * k, y, cz, AIR, True)
                        self.built.discard((cx - sx * k, y, cz))
            for y in (2, 3):
                for a, c in ((sx * 3, 0), (0, sz * 3)):                       # Scharten nach außen
                    self.w.put(cx + a, y, cz + c, AIR, True)
        if state == WHOLE:
            for y in range(10):
                self.put(cx, y, cz - 2 * sz, f"{M}ladder[facing={'south' if sz > 0 else 'north'},waterlogged=false]")
            for y in (6, 7):
                self.w.put(cx - 3 * sx, y, cz, AIR, True)
            self.put(cx + sx, 2, cz + sz, self.lichen("south" if sz > 0 else "north"))
            self.put(cx + sx, 7, cz + sz, self.lichen("south" if sz > 0 else "north"))
            self.put(cx, 10, cz, M + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]" if self.robbers else M + "barrel[facing=up,open=false]")
            # ein zerschlissenes Banner an der Außenseite: das der Banditen oder ein längst verblichenes
            self.flag = (cx, 8, cz + 4 * sz, "south" if sz > 0 else "north")

    @staticmethod
    def lichen(face: str) -> str:
        return M + "glow_lichen[" + ",".join(f"{d}={'true' if d == face else 'false'}" for d in ("down", "east", "north", "south", "up")) + f",waterlogged=false,west={'true' if face == 'west' else 'false'}]"

    def gate(self, side: int):
        """Der Torbogen: zwei Pfeiler, dazwischen drei Blöcke breit der Weg, oben hängt das Fallgitter schief in seiner Führung."""
        z = side * WALL
        for x in range(-4, 5):
            for dz in (0, 1):
                zz = z + side * dz
                for y in range(8):
                    ax, opening = abs(x), abs(x) <= 1 and y <= 3
                    if opening:
                        self.w.put(x, y, zz, AIR, True)
                        self.built.discard((x, y, zz))
                    elif ax <= 1 and y == 4 or 2 <= ax <= 3 and y < (8 if x * self.s > 0 else 6) - (ax - 2) * dz or ax <= 1 and y == 5 and x * self.s >= 0:
                        self.put(x, y, zz, K + "medieval_stone" if ax == 2 or y == 4 else self.stone(x, y, zz))
            self.w.put(x, -1, z, K + "rough_fieldstone", True)
        for x in (-1, 1):                                                      # der Bogen
            for dz in (0, 1):
                self.put(x, 3, z + side * dz, stairs(K + "medieval_stone_stairs", "west" if x < 0 else "east", "top", "straight"))
        self.put(0, 3, z, M + "iron_bars[east=true,north=false,south=false,waterlogged=false,west=true]")
        for step in range(1, 5):                                               # der Weg hinein
            for x in (-1, 0, 1):
                if self.noise(x, 60, z - side * step) > 0.25:
                    self.w.put(x, -1, z - side * step, M + "dirt_path" if self.noise(x, 61, step) < 0.7 else K + "rough_fieldstone", True)

    def keep(self):
        """Der Bergfried, sieben mal sieben: außen steht noch eine hohe Ecke, zum Hof hin ist er eingestürzt."""
        s, t, nx, nz = self.s, self.t, self.s * 0.707, self.t * 0.707
        for a in range(1, 8):
            for c in range(1, 8):
                x, z, edge = s * a, t * c, a in (1, 7) or c in (1, 7)
                far = (a - 4) * 0.707 + (c - 4) * 0.707
                high = 5.8 + 1.15 * far + 2.2 * (self.noise(x, 70, z) - 0.5)
                self.w.put(x, -1, z, K + ("rough_fieldstone" if edge else "cracked_stone_blocks"), True)
                if not edge:
                    for y in range(9):
                        self.w.put(x, y, z, AIR, True)
                    if far > 1.2 and self.noise(x, 71, z) > 0.3 or a == 6 and c > 2 or c == 6 and a > 3:
                        self.put(x, 4, z, M + "dark_oak_planks" if self.noise(x, 72, z) < 0.6 else M + "dark_oak_slab[type=top,waterlogged=false]")
                    continue
                quoin = a in (1, 7) and c in (1, 7)
                for y in range(max(1, int(high))):
                    self.put(x, y, z, K + "stone_pillar[axis=y]" if quoin else self.stone(x, y, z))
                if not quoin and int(high) >= 7:                               # Fenster im Obergeschoss, unten Scharten
                    if (a if c in (1, 7) else c) in (3, 5):
                        self.w.put(x, 5, z, AIR, True)
                        self.w.put(x, 6, z, AIR, True)
                if not quoin and high - int(high) > 0.5:
                    self.put(x, int(high), z, K + "cracked_stone_block_slab[type=bottom,waterlogged=false]")
        # die Tür liegt zum Hof hin
        for y in range(3):
            self.w.put(s * 4, y, t, AIR, True)
            self.built.discard((s * 4, y, t))
        # ein kalter Kamin in der Außenwand
        for c in (4, 5, 6):
            self.put(s * 6, 0, t * c, K + "medieval_stone") if c != 5 else self.put(s * 6, 0, t * c, M + "campfire[facing=north,lit=false,signal_fire=false,waterlogged=false]")
            self.put(s * 6, 1, t * c, K + "medieval_stone") if c != 5 else None
            self.put(s * 6, 2, t * c, K + "medieval_stone_slab[type=bottom,waterlogged=false]" if c != 5 else K + "medieval_stone")
        self.put(s * 2, 0, t * 6, M + "cobweb")
        self.put(s * 3, 0, t * 6, M + "barrel[facing=up,open=false]") if self.robbers else self.put(s * 2, 1, t * 6, M + "cobweb")

    def settle(self):
        """Was ohne Halt in der Luft hinge, ist längst heruntergefallen."""
        held, todo = set(), [p for p in self.built if p[1] == 0]
        held.update(todo)
        while todo:
            x, y, z = todo.pop()
            for a in (-1, 0, 1):
                for b in (-1, 0, 1):
                    for c in (-1, 0, 1):
                        q = (x + a, y + b, z + c)
                        if abs(a) + abs(b) + abs(c) == 1 and q in self.built and q not in held:
                            held.add(q)
                            todo.append(q)
        for p in self.built - held:
            self.w.put(*p, AIR, True)
        self.built = held

    def heaps(self):
        """Geröll: unter jeder Bresche und um die gefallenen Türme ein Haufen, einzelne Steine bis vor die Mauer."""
        def pile(x, z, high):
            for y in range(high):
                if (x, y, z) not in self.built and (not self.at(x, y, z) or self.at(x, y, z) == AIR):
                    self.put(x, y, z, self.rubble(x + y, z))
            if self.noise(x, 80, z) < 0.45 and not self.at(x, high, z):
                self.put(x, high, z, K + "cracked_stone_block_slab[type=bottom,waterlogged=false]")

        for u in range(0, 8 * WALL):
            side, along = divmod(u, 2 * WALL)
            a = along - WALL
            if self.left(u) > 0.28 or abs(a) > WALL - 4:
                continue
            for depth in (-3, -2, -1, 0, 1, 2):
                r = WALL + depth
                x, z = ((a, -r), (r, a), (-a, r), (-r, -a))[side]
                if self.clear(x, z) and (n := self.noise(x, 81, z)) > 0.35 + 0.12 * abs(depth):
                    pile(x, z, 2 if n > 0.86 and depth in (-1, 0) else 1)
        for (sx, sz), state in self.towers.items():
            if state in (FALLEN, STUMP):
                for dx in range(-5, 6):
                    for dz in range(-5, 6):
                        r, x, z = math.hypot(dx, dz), sx * CORNER + dx, sz * CORNER + dz
                        if r < 5 and abs(x) <= 13 and abs(z) <= 13 and self.clear(x, z) and (n := self.noise(x, 82, z)) > (0.3 if state == FALLEN else 0.55) + 0.06 * r:
                            pile(x, z, 3 if n > 0.9 and r < 2.5 and state == FALLEN else 2 if n > 0.72 and r < 4 else 1)

    def clear(self, x, z) -> bool:
        """Kein Geröll im Tor, vor Türen und wo Truhe und Banditen stehen."""
        gate = -self.t
        if abs(x) <= 2 and z * gate >= 4 or abs(x) <= 2 and abs(z) <= 3:
            return False
        a, c = x * self.s, z * self.t
        return not (1 <= a <= 7 and 0 <= c <= 7)

    def camp(self):
        """Das Lager der Banditen im Hof: Feuer, Sitzstämme, Decken, ein Fass."""
        x, z = -4 * self.s, -3 * self.t
        for a in range(-2, 3):
            for c in range(-2, 3):
                for y in range(3):
                    self.w.put(x + a, y, z + c, AIR, True)
        self.put(x, 0, z, M + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
        self.w.put(x, -1, z, M + "coarse_dirt", True)
        for a in (-1, 0, 1):
            self.put(x + a, 0, z - 2 * self.t, M + "stripped_spruce_log[axis=x]") if a < 1 else None
        self.put(x - 2 * self.s, 0, z, M + "stripped_spruce_log[axis=z]")
        for c, color in ((-1, "brown"), (1, "gray")):
            self.put(x + 2 * self.s, 0, z + c, M + color + "_carpet")
            self.put(x + self.s, 0, z + 2 * self.t if c > 0 else z + 2 * self.t, M + "gray_carpet") if c > 0 else None
        self.put(x - 2 * self.s, 0, z + 2 * self.t, M + "barrel[facing=up,open=false]")

    def well(self):
        """Der alte Brunnen: ein Kranz aus Steinen, längst zugeschüttet."""
        x, z = -4 * self.s, -2 * self.t
        for a in (-1, 0, 1):
            for c in (-1, 0, 1):
                for y in range(3):
                    self.w.put(x + a, y, z + c, AIR, True)
                if a or c:
                    self.put(x + a, 0, z + c, K + "mossy_wall_stones" if a and c else f"{K}medieval_stone_stairs[facing={_SIDE[-a, -c]},half=bottom,shape=straight,waterlogged=false]")
        self.w.put(x, -1, z, M + "coarse_dirt", True)
        self.put(x, 0, z, M + "cobweb")
        for side in (-1, 1):
            self.put(x + side, 1, z + side, M + "spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]")
            self.put(x + side, 2, z + side, M + "spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]")

    def tree(self):
        """Ein Baum, der durch den gefallenen Turm gewachsen ist."""
        (sx, sz), _ = next(item for item in self.towers.items() if item[1] == FALLEN)
        x, z = sx * (CORNER - 1), sz * (CORNER - 1)
        high = 6 + self.seed % 2
        for y in range(4):
            self.w.put(x, y, z, AIR, True)
        self.w.put(x, -1, z, M + "coarse_dirt", True)
        for y in range(high):
            self.put(x, y, z, M + "oak_log[axis=y]")
        for a, c in STEP.values():
            if self.noise(x + a, 90, z + c) > 0.4:
                self.put(x + a, 0, z + c, M + "oak_wood[axis=y]")
        leaf = M + "oak_leaves[distance=1,persistent=true,waterlogged=false]"
        for dx in range(-4, 5):
            for dz in range(-4, 5):
                for dy in range(-2, 4):
                    r = math.hypot(math.hypot(dx, dz) / 3.4, (dy - 0.3) / 2.3) + 0.45 * (self.noise(x + dx, high + dy, z + dz) - 0.5)
                    at = (x + dx, high - 1 + dy, z + dz)
                    if r < 0.95 and not (dx == 0 and dz == 0 and dy < 1) and at not in self.built and (not self.at(*at) or self.at(*at) == AIR):
                        self.w.put(*at, leaf, True)

    def green(self):
        """Efeu an den Außenseiten, Moos auf den Steinen, Gras und Farn, wo Erde ist."""
        w = self.w
        solid = [p for p in self.built if is_full(self.at(*p))]
        for x, y, z in sorted(solid):
            for side, (dx, dz) in STEP.items():
                q = (x + dx, y, z + dz)
                if y >= 2 and not self.at(*q) and self.noise(x + 7 * dx, 95, z + 7 * dz) > 0.72 and max(abs(q[0]), abs(q[2])) <= 13:
                    back = {"south": "north", "north": "south", "west": "east", "east": "west"}[side]
                    long = 1 + int(3.5 * self.noise(q[0], 96, q[2]))
                    if is_full(self.at(x, y + 1, z)) and self.noise(x, y, z + 5) < 0.8:
                        continue                            # Ranken beginnen oben
                    for k in range(long + 1):
                        if y - k < 0 or self.at(q[0], y - k, q[2]):
                            break
                        w.put(q[0], y - k, q[2], M + "vine[" + ",".join(f"{d}={'true' if d == back else 'false'}" for d in ("east", "north", "south", "up", "west")) + "]", True)
        for x in range(-13, 14):
            for z in range(-13, 14):
                for y in range(0, 8):
                    if self.at(x, y, z) not in ("", AIR):
                        continue
                    below, n = self.at(x, y - 1, z) if y or abs(x) <= WALL and abs(z) <= WALL else "", self.noise(x, 97 + y, z)
                    if (x, z) in ((0, 0), (0, 1), (-1, 1)) or abs(x) <= 1 and z * -self.t >= 5:
                        break
                    if below == GRASS and y == 0:
                        if n < 0.5:
                            w.put(x, 0, z, M + ("short_grass" if n < 0.28 else "fern" if n < 0.38 else "oxeye_daisy" if n < 0.41 else "dandelion" if n < 0.44 else "poppy" if n < 0.46 else "bush"), True)
                        break
                    if below and is_full(below) and re.search(r"mossy|cobble|rough_field", below) and n < 0.22 and (x, y - 1, z) in self.built:
                        w.put(x, y, z, M + "moss_carpet", True)
                        break


@rule(r"feature/castle_ruin_\d+")
def castle_ruin(sample):
    work = Work(sample, grow=9)
    sample.data["block_entities"] = [e for e in sample.data["block_entities"] if e["nbt"].get("id") == M + "chest"]
    Ruin(work, int(sample.name.rsplit("_", 1)[1])).build()
    return work.done()

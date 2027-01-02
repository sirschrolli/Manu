"""Die Lehmdörfer der Wüste. In Java sind ihre Schenken, Werkstätten und Speicher glatte Kästen mit flachem, leerem Dach. Hier ragen Balkenköpfe aus der Mauer,
vor den oberen Fenstern sitzen hölzerne Erker, an einer Hausecke blüht es bis zur Brüstung hinauf, und auf den Dächern wird gelebt: ein Sonnensegel mit Tisch
und Krügen, Heu, Fässer oder eine Kuppel. Zur Dachterrasse führt eine Leiter an der Rückwand.

Grundriss, Räume, Türen, Truhen und Bewohner bleiben, wie sie sind; was dazukommt, steht außen an der Mauer (einen Block weit) oder auf dem Dach."""
from __future__ import annotations

import random
import re

import numpy as np

from .pflege import AIR, BACK, K, LEFT, M, STEP, Work, is_full, is_soft, rule, stairs

PLASTER = re.compile(r":(white|clay)_plaster$")
CLOTHS = ("orange", "red", "blue", "yellow", "cyan")
TABLE = K + "oak_table[east=false,north=false,south=false,west=false]"
FENCE = M + "dark_oak_fence[east=false,north=false,south=false,waterlogged=false,west=false]"
LEAVES = M + "flowering_azalea_leaves[distance=1,persistent=true,waterlogged=false]", M + "azalea_leaves[distance=1,persistent=true,waterlogged=false]"
#: Was unter dem Sonnensegel steht
GOODS = {"bakery": (M + "hay_block[axis=y]", M + "composter[level=5]"), "butchery": (M + "hay_block[axis=x]", M + "potted_cactus"),
         "bowyer": (M + "target[power=0]", M + "hay_block[axis=y]"), "barn": (M + "hay_block[axis=x]", M + "hay_block[axis=y]"),
         "herb_house": (M + "potted_azalea_bush", M + "composter[level=5]")}
TERRACE, DOME, MERLONS = ("tavern", "inn"), ("scriptorium", "map_house"), ("mercenary_hall",)


class _Part:
    """Ein Haus eines Dorfs, als wäre es ein Muster für sich."""

    def __init__(self, sample, i: int):
        self.name, self.data, self.parts = f"{sample.name}#{i}", sample.data, [sample.parts[i]]

    def merged(self):
        return self.parts[0][2], self.parts[0][3]


class House:
    def __init__(self, sample, i: int, others: set):
        info = sample.parts[i][1]
        self.kind, self.floor, self.others = info.get("building"), info["origin"][1], others
        self.part = _Part(sample, i)
        self.w = Work(self.part, grow=1)
        self.random = random.Random(f"lehm:{self.part.name}")

    def measure(self) -> bool:
        """Sucht das flache Dach: die oberste Lage aus Putz, die fast ganz ausgefüllt ist, und darüber nur noch die Brüstung."""
        plaster = self.w.table(lambda s: PLASTER.search(s) is not None)
        for y in range(plaster.shape[1] - 1, -1, -1):
            xs, zs = np.nonzero(plaster[:, y])
            if len(xs) < 12:
                continue
            w, d = xs.max() - xs.min() + 1, zs.max() - zs.min() + 1
            if len(xs) < 0.7 * w * d or min(w, d) < 3:
                return False
            self.deck = y + self.w.o[1]
            self.x0, self.x1, self.z0, self.z1 = xs.min() + self.w.o[0], xs.max() + self.w.o[0], zs.min() + self.w.o[2], zs.max() + self.w.o[2]
            # (die Mauerkrone rings um den Putz ist meist aus Haustein)
            full = self.w.table(is_full)[:, y]
            grown = []
            for lane, end in ((full[xs.min() - 1, zs.min():zs.max() + 1], "x0"), (full[xs.max() + 1, zs.min():zs.max() + 1], "x1"),
                              (full[xs.min():xs.max() + 1, zs.min() - 1], "z0"), (full[xs.min():xs.max() + 1, zs.max() + 1], "z1")):
                if lane.mean() > 0.8:
                    grown.append(end)
            for end in grown:
                setattr(self, end, getattr(self, end) + (1 if end[1] == "1" else -1))
            break
        else:
            return False
        if self.deck < self.floor + 3:
            return False
        self.plaster = next(s for s in (self.w.at(x, self.deck, z) for x in range(self.x0, self.x1 + 1) for z in range(self.z0, self.z1 + 1)) if PLASTER.search(s))
        doors = self.w.find(r"_door\[")
        self.front = min((min((abs(x - self.x0), "west"), (abs(x - self.x1), "east"), (abs(z - self.z0), "north"), (abs(z - self.z1), "south")) for x, y, z in doors), default=(0, "south"))[1]
        cloth = next((re.search(r":(\w+)_wool_slab", self.w.at(*at)) for at in self.w.find(r":(?!white)\w+_wool_slab")), None)
        self.cloth = cloth[1] if cloth else self.random.choice(CLOTHS)
        return True

    # -------------------------------------------------------------------------------------------------------- Mauern
    def wall(self, side: str):
        """Die Säulen einer Außenmauer von Ecke zu Ecke: (x, z)."""
        if side in ("north", "south"):
            return [(x, self.z0 if side == "north" else self.z1) for x in range(self.x0, self.x1 + 1)]
        return [(self.x0 if side == "west" else self.x1, z) for z in range(self.z0, self.z1 + 1)]

    def open(self, x, y, z) -> bool:
        """Draußen frei: weder das Haus noch ein anderes steht dort (am Hang hat jedes Haus seine eigene Höhe)."""
        state = self.w.at(x, y, z)
        return (is_soft(state) if state else y >= self.floor) and self.w.cell(x, y, z) is not None and (x, y, z) not in self.others and (x, y, z) not in self.w.busy

    def beams(self):
        """Balkenköpfe unter der Brüstung, vorn und hinten."""
        for side in (self.front, BACK[self.front]):
            (dx, dz), axis = STEP[side], "z" if side in ("north", "south") else "x"
            for x, z in self.wall(side)[1:-1:2]:
                if self.open(x + dx, self.deck, z + dz) and is_full(self.w.at(x, self.deck, z)):
                    self.w.put(x + dx, self.deck, z + dz, M + "dark_oak_slab[type=top,waterlogged=false]", True)

    def bays(self):
        """Hölzerne Erker vor den Fenstern im Obergeschoss (höchstens zwei, nie unter einem Balken)."""
        found = {}
        for x, y, z in self.w.find(r"glass_pane\["):
            side = next((s for s in STEP if (x, z) in self.wall(s)[2:-2]), None)
            if side and y >= self.floor + 4:
                found.setdefault((side, x, z), []).append(y)
        spots = sorted(found.items(), key=lambda item: (item[0][0] == self.front, item[0]))
        self.random.shuffle(spots)
        done = 0
        for (side, x, z), ys in spots:
            (dx, dz), (ax, az) = STEP[side], STEP[LEFT[side]]
            low, high = min(ys), max(ys)
            cells = [(x + dx + a * ax, y, z + dz + a * az) for a in (-1, 0, 1) for y in range(low - 1, high + 2)]
            if done == 2 or high + 1 >= self.deck or not all(self.open(*c) for c in cells) or not all(self.w.full(x + a * ax, low - 1, z + a * az) for a in (-1, 0, 1)):
                continue
            for a in (-1, 0, 1):
                cx, cz = x + dx + a * ax, z + dz + a * az
                self.w.put(cx, low - 1, cz, stairs(M + "dark_oak_stairs", BACK[side], "top"), True)
                for y in range(low, high + 1):
                    self.w.put(cx, y, cz, FENCE, True)
                self.w.put(cx, high + 1, cz, M + "dark_oak_slab[type=bottom,waterlogged=false]", True)
            done += 1

    def blossom(self):
        """An einer hinteren Ecke rankt es blühend hinauf."""
        back = BACK[self.front]
        (dx, dz), wall = STEP[back], self.wall(back)
        wall = wall if self.random.random() < 0.5 else wall[::-1]
        top = self.deck + (1 if self.random.random() < 0.6 else -1)
        for i, high in enumerate((top, max(self.floor + 1, top - 2 - self.random.randrange(2)), self.floor + self.random.randrange(2))):
            x, z = wall[i]
            for y in range(self.floor, high + 1):
                if not self.open(x + dx, y, z + dz) or not (self.w.full(x, y, z) or y > self.deck):
                    break
                self.w.put(x + dx, y, z + dz, LEAVES[self.random.random() < 0.35], True)

    def ladder(self) -> bool:
        """An der Rückwand hinauf aufs Dach, mit einer Lücke in der Brüstung."""
        back = BACK[self.front]
        for side in (back, LEFT[back], BACK[LEFT[back]]):
            dx, dz = STEP[side]
            for x, z in self.wall(side)[::-1][1:-1]:
                if all(self.open(x + dx, y, z + dz) and self.w.full(x, y, z) for y in range(self.floor, self.deck + 1)) and self.open(x - dx, self.deck + 1, z - dz):
                    for y in range(self.floor, self.deck + 1):
                        self.w.put(x + dx, y, z + dz, f"{M}ladder[facing={side},waterlogged=false]", True)
                    self.w.put(x, self.deck + 1, z, AIR, True)
                    return True
        return False

    # -------------------------------------------------------------------------------------------------------- Dächer
    def inner(self):
        """Die Fläche innerhalb der Brüstung."""
        return self.x0 + 1, self.x1 - 1, self.z0 + 1, self.z1 - 1

    def awning(self, wide: int, deep: int):
        """Ein Sonnensegel auf vier Pfosten in der ersten freien Ecke; gibt seine Fläche zurück."""
        x0, x1, z0, z1 = self.inner()
        y = self.deck + 1
        corners = [(x, z) for x in (x0, x1 - wide + 1) for z in (z0, z1 - deep + 1)]
        self.random.shuffle(corners)
        for ox, oz in corners:
            cells = [(ox + a, oz + b) for a in range(wide) for b in range(deep)]
            if ox < x0 or oz < z0 or not all(self.w.free(x, y + k, z) and self.w.full(x, y - 1, z) for x, z in cells for k in range(3)):
                continue
            for x, z in cells:
                stripe = (x - ox if wide >= deep else z - oz) % 2
                self.w.put(x, y + 2, z, f"{M}{'white' if stripe else self.cloth}_wool_slab[type=bottom,waterlogged=false]")
                if x in (ox, ox + wide - 1) and z in (oz, oz + deep - 1):
                    self.w.put(x, y, z, FENCE)
                    self.w.put(x, y + 1, z, FENCE)
            return ox, oz, wide, deep
        return None

    def terrace(self):
        """Die Schenke hat ihre besten Plätze auf dem Dach."""
        w, d = self.x1 - self.x0 - 1, self.z1 - self.z0 - 1
        spot = self.awning(5, 4) if w >= d else self.awning(4, 5)
        if not spot:
            return
        ox, oz, wide, deep = spot
        y = self.deck + 1
        if wide >= deep:
            for a in (1, 3):
                self.w.put(ox + a, y, oz + 1, TABLE)
                self.w.put(ox + a, y, oz + 2, stairs(M + "acacia_stairs", "south"))
        else:
            for a in (1, 3):
                self.w.put(ox + 1, y, oz + a, TABLE)
                self.w.put(ox + 2, y, oz + a, stairs(M + "acacia_stairs", "east"))
        self.w.put(ox + wide // 2, y + 1, oz + deep // 2, M + "lantern[hanging=true,waterlogged=false]")

    def shade(self):
        """Ein kleines Segel über dem, was in der Sonne trocknet oder kühl stehen soll."""
        spot = self.awning(3, 3)
        if not spot:
            return
        ox, oz, _, _ = spot
        y, goods = self.deck + 1, GOODS.get(self.kind) or self.random.choice(((M + "melon", M + "pumpkin"), (M + "potted_dead_bush", K + "oak_chair[facing=south]"),
                                                                              (M + "hay_block[axis=y]", M + "potted_flowering_azalea_bush")))
        for (a, b), state in zip(((1, 0), (0, 1)) if self.random.random() < 0.5 else ((1, 2), (2, 1)), goods):
            self.w.put(ox + a, y, oz + b, state)
        self.w.put(ox + 1, y, oz + 1, f"{M}{self.cloth}_carpet")

    def dome(self):
        """Eine Kuppel über dem Haus der Bücher und der Karten."""
        x0, x1, z0, z1 = self.inner()
        w, d, y = x1 - x0 + 1, z1 - z0 + 1, self.deck + 1
        r = min(w, d, 5)
        r -= 1 - r % 2
        if r < 3:
            return
        cx, cz = x0 + w // 2, z0 + d // 2
        half = r // 2
        cells = [(a, b) for a in range(-half, half + 1) for b in range(-half, half + 1) if r == 3 or abs(a) + abs(b) < 2 * half]
        if not all(self.w.free(cx + a, y + k, cz + b) for a, b in cells for k in range(4)):
            return
        for a, b in cells:
            self.w.put(cx + a, y, cz + b, self.plaster)
        copper = M + "waxed_oxidized_cut_copper"
        if r == 3:
            for a, b in cells:
                edge = max(abs(a), abs(b))
                self.w.put(cx + a, y + 1, cz + b, copper if not edge else stairs(copper + "_stairs", _inward(a, b)))
            self.w.put(cx, y + 2, cz, copper + "_slab[type=bottom,waterlogged=false]")
            return
        for a, b in cells:
            self.w.put(cx + a, y + 1, cz + b, copper)
            if max(abs(a), abs(b)) == half or abs(a) + abs(b) == 2 * half - 1:
                self.w.put(cx + a, y + 2, cz + b, stairs(copper + "_stairs", _inward(a, b)))
            else:
                self.w.put(cx + a, y + 2, cz + b, copper)
                self.w.put(cx + a, y + 3, cz + b, copper + "_slab[type=bottom,waterlogged=false]" if a or b else copper)
        self.w.put(cx, y + 4, cz, M + "sandstone_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]")

    def merlons(self):
        """Zinnen für die Halle der Söldner."""
        for side in STEP:
            for i, (x, z) in enumerate(self.wall(side)):
                if i % 2 == 0 and "slab" in self.w.at(x, self.deck + 1, z):
                    self.w.put(x, self.deck + 1, z, self.plaster, True)

    def build(self):
        if not self.measure():
            return None
        if self.kind in DOME:
            self.dome()
        elif self.kind in MERLONS:
            self.merlons()
        elif self.kind in TERRACE:
            if self.ladder():
                self.terrace()
        elif self.kind != "chapel":
            self.shade()
        self.beams()
        self.bays()
        self.blossom()
        return self.w.done().parts[0]


def _inward(a: int, b: int) -> str:
    """Die Himmelsrichtung zur Mitte hin."""
    if abs(a) >= abs(b):
        return "west" if a > 0 else "east"
    return "north" if b > 0 else "south"


@rule(r"village/clay/.*")
def clay(sample):
    java, solid = sample.data["palette"], []
    for _, info, origin, cells in sample.parts:
        if cells is None:
            solid.append(set())
            continue
        air = np.array([s.startswith(M + "air") for s in java] + [True])
        solid.append({tuple(int(v) + o for v, o in zip(c, origin)) for c in np.argwhere(~air[cells])})
    for i, (_, info, _, cells) in enumerate(sample.parts):
        if cells is None or info.get("kind") != "building" or info.get("building") in ("watchtower", "field", "windmill", "vineyard"):
            continue
        house = House(sample, i, set().union(*(s for j, s in enumerate(solid) if j != i)))
        part = house.build()
        if part:
            sample.parts[i] = part
    return sample

#!/usr/bin/env python3
"""Geht durch alle Bauwerke, ohne das Spiel zu starten, und meldet, was nicht stimmen kann.

    pruefe_bauwerke.py [--muster ORDNER|ARCHIV] [--paket ZIEL] [--nur haltlos,truhe] [--kurz] [NAME …]        NAME = Muster wie „site/crypt*“, sonst alle

Geprüft wird das Muster so, wie es ins Paket kommt (mit Ausbesserungen und Verschönerungen):
  schwebt     ein Bauteil ohne Verbindung zum Boden          haltlos    Laterne, Fackel, Bild, Teppich, Pflanze … ohne das, woran es hängt oder steht
  tür         eine Hälfte fehlt, zugemauert                  bett       eine Hälfte fehlt, kein Platz darüber
  truhe       zugedeckt, leer, Beutetabelle fehlt im Paket   unerreichbar   Truhe, Bett oder Altar, zu dem kein Weg führt (von außen, ohne zu graben)
  treppe      Stufen verkehrt herum                          dunkel     überdachte Räume, in denen es ganz finster ist
  wesen       steckt in einer Wand oder steht in der Luft    kreuz      ein freistehendes Kreuz (Balken über Balken)
Jede Zeile nennt Art, Muster und Stellen (x, y, z wie im Muster: y = 0 ist die erste Schicht über dem Boden)."""
import argparse
import collections
import re
import sys
import tempfile
from pathlib import Path

import numpy as np
from scipy import ndimage

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from kaw import structures  # noqa: E402
from kaw.common import MOD, Context  # noqa: E402
from kaw.vanillastates import parse  # noqa: E402

AIR = re.compile(r"minecraft:(cave_|void_)?air(\[|$)")
WATER = re.compile(r"minecraft:(water|bubble_column|kelp|kelp_plant|seagrass|tall_seagrass)(\[|$)")
#: Da geht man einfach hindurch
THROUGH = re.compile(r"minecraft:(\w*(torch|flower|_grass|fern|seagrass|kelp|kelp_plant|bush|sapling|tulip|orchid|bluet|daisy|poppy|dandelion|rose|lilac|peony|allium|cornflower|"
                     r"lily_of_the_valley|roots|sprouts|fungus|_mushroom|vines|vines_plant|button|pressure_plate|sign|banner|rail|coral_fan|wall_fan|hook|pickle|litter|petals|"
                     r"wildflowers|wheat|carrots|potatoes|beetroots|cane|wire|coral|tripwire|lever|nether_wart|blossom)|short_grass|vine|glow_lichen|ladder|light|fire|soul_fire|"
                     r"powder_snow|sweet_berry_bush|cave_vines\w*|weeping_vines\w*|twisting_vines\w*|small_dripleaf|spore_blossom|hanging_roots|pale_hanging_moss|"
                     r"structure_void|sculk_vein|pitcher_plant|torchflower|sunflower|closed_eyeblossom|open_eyeblossom|leaf_litter|cactus_flower|resin_clump|frogspawn)(\[|$)")
LOW = re.compile(r"minecraft:(\w*carpet|snow\[layers=[1-3]\]|lily_pad|repeater|comparator|pale_moss_carpet)(\[|$)")
DOOR = re.compile(r"\w+:\w*(door|fence_gate)\[")
CLIMB = re.compile(r"minecraft:(ladder|vine|scaffolding|weeping_vines\w*|twisting_vines\w*|cave_vines\w*)|" + MOD + r":\w*(ladder|vines|rope)\w*")
HIGH = re.compile(r"\w+:\w*(fence|wall)(\[|$)")
BARS = re.compile(r"\w+:(iron_bars|\w*pane|\w*bars)(\[|$)")
#: Woraus Beute kommt
CHEST = re.compile(r"minecraft:(trapped_)?chest\[|minecraft:barrel\[")
SOIL = re.compile(r"\w+:\w*(grass_block|dirt|podzol|mycelium|moss|farmland|soil|mud|rooted|nylium|clay|sand|moss_block|gravel)\w*(\[|$)")
FLOWER = re.compile(r"minecraft:(\w*tulip|poppy|dandelion|allium|azure_bluet|blue_orchid|oxeye_daisy|cornflower|lily_of_the_valley|short_grass|fern|tall_grass|large_fern|"
                    r"rose_bush|lilac|peony|sunflower|\w+_sapling|sweet_berry_bush)(\[|$)")
STEP = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}
AGAINST = {"north": "south", "south": "north", "west": "east", "east": "west", "up": "down", "down": "up"}
LIGHTS = {"torch": 14, "lantern": 15, "glowstone": 15, "shroomlight": 15, "lava": 15, "fire": 15, "campfire": 15, "froglight": 15, "end_rod": 14, "magma_block": 3,
          "candle": 6, "candles": 6, "beacon": 15, "crying_obsidian": 10, "amethyst_cluster": 5, "glow_lichen": 7, "sea_pickle": 9, "respawn_anchor": 9, "enchanting_table": 7}


class Kind:
    """Was ein Java-Zustand für den Rundgang bedeutet."""

    def __init__(self, ctx, state: str):
        name, self.props = parse(state)
        self.state, self.name, self.path = state, name, name.partition(":")[2]
        self.air = bool(AIR.match(state))
        self.water = bool(WATER.match(state)) or self.props.get("waterlogged") == "true"
        own = ctx.blocks.get(name) if name.startswith(MOD) else None
        look = None
        if own:
            look = next((v for v in own["looks"] if any(all(self.props.get(k) == w for k, w in s.items()) for s in v.get("states", [{}]))), own["looks"][0])
            boxes = look.get("collision") or []
            self.high = max((b[4] for b in boxes), default=0) / 16 if boxes else 0.0
            self.full = [0, 0, 0, 16, 16, 16] in boxes and look.get("occludes", False)
            self.light = max((v["light"] for v in [look]), default=0)
        else:
            self.high = 0.0 if self.air or THROUGH.match(state) or self.path in ("water", "lava", "bubble_column", "cobweb") else 1.0
            self.full = self.high == 1.0 and not re.search(
                r"slab|stairs|fence|wall|glass|pane|bars|door|leaves|lantern|chain|pot|candle|anvil|hopper|chest|bed(\[|$)|carpet|snow$|head|skull|bell|rod|cauldron|composter|stand|"
                r"campfire|ice|spawner|vault|dripstone|cluster|bud|lectern|grindstone|stonecutter|conduit|egg|cactus|bamboo|farmland|path|daylight|enchanting|dragon|lightning|piston|"
                r"sculk_s|shrieker|scaffold|frame|cake|azalea|dripleaf|decorated|mangrove_roots|chorus|tnt|slime|honey_block|bookshelf_|heavy_core|creaking", self.path)
            lit = self.props.get("lit") != "false"
            self.light = next((v for k, v in LIGHTS.items() if self.path == k or self.path.endswith("_" + k)), 0) if lit else 0
            if self.path == "redstone_lamp":
                self.light = 15 if lit else 0
            if self.path.endswith("bulb"):
                self.light = 15 if self.props.get("lit") == "true" else 0
        if LOW.match(state):
            self.high = 0.06
        if "slab" in self.path:
            self.high = 0.5 if self.props.get("type") == "bottom" else 1.0
        self.door = bool(DOOR.match(state))
        self.climb = bool(CLIMB.match(state))
        self.leaves = "leaves" in self.path
        if self.path.endswith("trapdoor") and "iron" not in self.path:          # Luken gehen auf: Man steht darauf und steigt hindurch
            self.climb = True
        if HIGH.match(state) and "gate" not in self.path:
            self.high = 1.5
        self.passable = self.air or self.high <= 0.1 or self.door and "iron" not in self.path or self.climb
        #: gibt Halt
        self.firm = not self.air and self.high >= 0.4 and not self.door


def cells_of(kinds, cells, attr, dtype=bool, outside=None):
    table = np.array([getattr(k, attr) for k in kinds] + [outside if outside is not None else dtype(0)], dtype=dtype)
    return table[cells]


class Survey:
    """Ein Bauwerk samt Gelände: `at(x, y, z)` in Feldern des Musters mit einem Rand von vier Blöcken."""
    RIM = 4

    def __init__(self, ctx, sample, cache, loot, part=None):
        """`part`: die Nummer eines Hauses im Dorf – jedes steht für sich auf eigener Höhe."""
        self.sample, self.loot, self.part, self.found = sample, loot, part, collections.OrderedDict()
        self.origin, cells = sample.merged() if part is None else sample.parts[part][2:]
        java = sample.data["palette"]
        for state in java:
            if state not in cache:
                cache[state] = Kind(ctx, state)
        self.kinds = [cache[state] for state in java]
        self.ground = sample.ground
        #: so hoch liegt die Oberfläche (erste freie Schicht)
        self.level = {"rock": 31}.get(self.ground, 0) if part is None else sample.parts[part][1]["origin"][1]
        r = self.RIM
        self.low = tuple(o - r for o in self.origin)
        shape = tuple(s + 2 * r for s in cells.shape)
        self.cells = np.full(shape, -1, np.int32)
        self.cells[r:-r, r:-r, r:-r] = cells
        self.y = np.arange(shape[1]) + self.low[1]
        self.untouched = self.cells < 0
        # das Gelände ringsum: unter der Oberfläche fest (Meer: Wasser), darüber Luft
        self.earth = np.zeros(shape, bool)
        solid_below = self.level if self.ground in ("land", "rock", "coast", "seabed") else None
        if solid_below is not None:
            self.earth[:, self.y < solid_below] = self.untouched[:, self.y < solid_below]
        elif self.ground == "edge":
            self.earth[:, self.y < 0] = self.untouched[:, self.y < 0]
        self.sea = np.zeros(shape, bool)
        if self.ground in ("water", "coast", "lava"):
            self.sea[:, self.y < 0] = self.untouched[:, self.y < 0]
        elif self.ground == "seabed":
            self.sea[:, self.y >= 0] = self.untouched[:, self.y >= 0]
        self.air = cells_of(self.kinds, self.cells, "air") | self.untouched & ~self.earth & ~self.sea
        self.passable = (cells_of(self.kinds, self.cells, "passable") | self.untouched) & ~self.earth
        self.high = cells_of(self.kinds, self.cells, "high", float)
        self.high[self.earth] = 1.0
        self.firm = cells_of(self.kinds, self.cells, "firm") | self.earth
        self.full = cells_of(self.kinds, self.cells, "full") | self.earth
        self.wet = cells_of(self.kinds, self.cells, "water") | self.sea
        self.climb = cells_of(self.kinds, self.cells, "climb")

    def note(self, what, text, *at):
        self.found.setdefault((what, text), []).append(at)

    def place(self, cell):
        return tuple(int(c + o) for c, o in zip(cell, self.low))

    def where(self, test):
        wanted = [i for i, k in enumerate(self.kinds) if test(k)]
        for x, y, z in np.argwhere(np.isin(self.cells, wanted)) if wanted else ():
            yield (int(x), int(y), int(z)), self.kinds[self.cells[x, y, z]]

    # ---------------------------------------------------------------------------------------------------- einzelne Prüfungen
    def floating(self):
        body = ~self.air & ~self.untouched & ~cells_of(self.kinds, self.cells, "passable")
        body |= self.firm & ~self.untouched
        labels, n = ndimage.label(body, np.ones((3, 3, 3), int))
        if not n:
            return
        near = ndimage.binary_dilation(self.earth | self.sea if self.ground != "seabed" else self.earth, np.ones((3, 3, 3), bool))
        if self.ground in ("land", "coast", "edge", "seabed", "water", "lava"):
            near[:, self.y <= self.level] = True
        held = set(np.unique(labels[near & body]).tolist())
        sizes = ndimage.sum_labels(body, labels, range(1, n + 1)).astype(int)
        if self.ground == "air" or not held - {0}:
            held.add(int(np.argmax(sizes)) + 1)
        for i in range(1, n + 1):
            if i in held or self.ground == "air" and sizes[i - 1] > 3:
                continue
            spots = np.argwhere(labels == i)
            names = collections.Counter(self.kinds[self.cells[tuple(s)]].path for s in spots)
            self.note("schwebt", f"{sizes[i - 1]} Blöcke {names.most_common(1)[0][0]}", *self.place(spots[0]))

    def held(self):
        def firm(cell, side):
            x, y, z = (a + b for a, b in zip(cell, STEP[side]))
            return bool(self.firm[x, y, z])

        def there(cell, side):
            x, y, z = (a + b for a, b in zip(cell, STEP[side]))
            return not self.air[x, y, z] and not self.sea[x, y, z]
        for cell, k in self.where(lambda k: not k.air and k.name.startswith(("minecraft:", MOD))):
            p, path, ok = k.props, k.path, True
            if path.endswith("lantern") and "hanging" in p:
                ok = there(cell, "up" if p["hanging"] == "true" else "down")
            elif re.search(r"wall_torch|wall_sign|ladder$|wall_banner|wall_head|wall_skull|tripwire_hook", path) and "facing" in p and "hanging" not in path:
                ok = firm(cell, AGAINST[p["facing"]])
            elif path.endswith("wall_hanging_sign"):
                ok = any(there(cell, s) for s in (("east", "west") if p["facing"] in ("north", "south") else ("north", "south")))
            elif path.endswith("_hanging_sign"):
                ok = there(cell, "up")
            elif re.search(r"torch$|carpet$|pressure_plate$|candle$|candles$|^potted_|^flower_pot$|_sign$|_banner$|^cake$|redstone_wire|repeater|comparator", path):
                ok = firm(cell, "down") or path.endswith("carpet") and there(cell, "down")
            elif path == "snow":
                ok = firm(cell, "down") or there(cell, "down")
            elif re.search(r"button$|^lever$", path):
                ok = firm(cell, {"floor": "down", "ceiling": "up"}.get(p.get("face"), AGAINST.get(p.get("facing"), "down")))
            elif path == "pointed_dripstone":
                ok = there(cell, "down" if p.get("vertical_direction") == "up" else "up")
            elif path == "chain" or path.endswith("_chain"):
                ends = {"x": ("west", "east"), "z": ("north", "south")}.get(p.get("axis"), ("up", "down"))
                ok = there(cell, ends[0]) or there(cell, ends[1])
            elif path == "vine":
                sides = [s for s in ("north", "south", "east", "west", "up") if p.get(s) == "true"]
                ok = any(firm(cell, s) for s in sides) or self.kinds[self.cells[cell[0], cell[1] + 1, cell[2]]].path == "vine"
            elif path == "frame":
                ok = firm(cell, AGAINST[p["facing"]])
            elif FLOWER.match(k.state) and p.get("half") != "upper":
                below = self.cells[cell[0], cell[1] - 1, cell[2]]
                ok = below < 0 or bool(SOIL.match(self.kinds[below].state))
            elif path == "bell":
                ok = {"floor": firm(cell, "down"), "ceiling": there(cell, "up")}.get(p.get("attachment"), firm(cell, p.get("facing", "north")))
            if not ok:
                self.note("haltlos", path, *self.place(cell))

    def doors(self):
        for cell, k in self.where(lambda k: k.path.endswith("door") and "trap" not in k.path and k.props.get("half") == "lower"):
            x, y, z = cell
            up = self.cells[x, y + 1, z]
            if up < 0 or self.kinds[up].name != k.name or self.kinds[up].props.get("half") != "upper":
                self.note("tür", f"{k.path}: obere Hälfte fehlt", *self.place(cell))
            for side in (k.props["facing"], AGAINST[k.props["facing"]]):
                dx, _, dz = STEP[side]
                if not (self.passable[x + dx, y, z + dz] or self.high[x + dx, y, z + dz] <= 0.5) or not self.passable[x + dx, y + 1, z + dz]:
                    self.note("tür", f"{k.path}: zugestellt ({self.name_at(x + dx, y, z + dz)}/{self.name_at(x + dx, y + 1, z + dz)})", *self.place(cell))
        for cell, k in self.where(lambda k: k.path.endswith("_bed") and k.props.get("part") == "foot"):
            dx, _, dz = STEP[k.props["facing"]]
            head = self.cells[cell[0] + dx, cell[1], cell[2] + dz]
            if head < 0 or self.kinds[head].name != k.name or self.kinds[head].props.get("part") != "head":
                self.note("bett", "Kopfende fehlt", *self.place(cell))
            elif self.full[cell[0], cell[1] + 1, cell[2]] or self.full[cell[0] + dx, cell[1] + 1, cell[2] + dz]:
                self.note("bett", "kein Platz darüber", *self.place(cell))

    def name_at(self, x, y, z):
        i = self.cells[x, y, z]
        return "Gelände" if i < 0 else self.kinds[i].path

    def chests(self):
        data = {tuple(e["pos"]): e["nbt"] for e in self.sample.data["block_entities"] if self.part is None or e["part"] == self.part}
        for cell, k in self.where(lambda k: CHEST.match(k.state)):
            at, (x, y, z) = self.place(cell), cell
            nbt = data.get(at) or {}
            table = nbt.get("LootTable")
            if k.path != "barrel" and self.full[x, y + 1, z]:
                self.note("truhe", f"zugedeckt von {self.name_at(x, y + 1, z)}", *at)
            if not table and not nbt.get("Items"):
                # (in Doppeltruhen steckt die Beute in einer Hälfte)
                other = any((data.get((at[0] + a, at[1], at[2] + c)) or {}).get("LootTable") for a, c in ((1, 0), (-1, 0), (0, 1), (0, -1))) and k.props.get("type") != "single"
                if k.path == "barrel":
                    self.note("fass", "leer", *at)
                elif not other:
                    self.note("truhe", "leer", *at)
            elif table and self.loot is not None and structures.loot_path(table) not in self.loot and not table.startswith("minecraft:"):
                self.note("truhe", f"Beutetabelle fehlt: {table}", *at)
            dx, _, dz = STEP.get(k.props.get("facing"), (0, 0, 0))
            if k.path != "barrel" and self.full[x + dx, y, z + dz]:
                self.note("truhe", f"blickt gegen {self.name_at(x + dx, y, z + dz)}", *at)

    def stairs(self):
        stairs = {i: k.props["facing"] for i, k in enumerate(self.kinds) if k.path.endswith("_stairs") and k.props.get("half") == "bottom" and k.props.get("shape") == "straight"}
        for x, y, z in np.argwhere(np.isin(self.cells, list(stairs))) if stairs else ():
            i = self.cells[x, y, z]
            dx, _, dz = STEP[stairs[i]]
            if stairs.get(self.cells[x - dx, y + 1, z - dz]) == stairs[i] and stairs.get(self.cells[x + dx, y - 1, z + dz]) == stairs[i] \
                    and self.air[x, y + 1, z] and self.passable[x, y + 2, z]:
                self.note("treppe", f"{self.kinds[i].path} verkehrt herum", *self.place((x, y, z)))

    def walk(self):
        """Alles, wohin man von außen ohne Graben kommt (gehen, springen, klettern, schwimmen, bis zu fünf Blöcke fallen)."""
        free = self.passable & np.concatenate([self.passable[:, 1:], np.ones_like(self.passable[:, :1])], axis=1)
        below = np.concatenate([np.ones_like(self.high[:, :1]), self.high[:, :-1]], axis=1)
        under = np.concatenate([np.zeros_like(self.climb[:, :1]), self.climb[:, :-1]], axis=1)
        half = ~self.passable & (self.high <= 0.51) & np.concatenate([self.passable[:, 1:], np.ones_like(self.passable[:, :1])], axis=1)
        half &= np.concatenate([self.passable[:, 2:], np.ones_like(self.passable[:, :2])], axis=1)
        swim = self.wet | self.climb | under
        stand = free & ((below >= 0.4) & (below < 1.4) | swim) | half
        shape, seen = self.cells.shape, np.zeros(self.cells.shape, bool)
        queue, r = collections.deque(), self.RIM
        rim = np.zeros(shape, bool)
        rim[[0, 1, -2, -1], :, :] = rim[:, :, [0, 1, -2, -1]] = True
        starts = stand & rim
        if self.ground == "air":
            starts = np.zeros(shape, bool)
            anchor = [a - o for a, o in zip((self.sample.info.get("anchors") or {}).get("arrival", (0, 0, 0)), self.low)]
            for cell in np.argwhere(stand):
                if self.y[cell[1]] >= 0:
                    starts[tuple(cell)] = True
                    break
            if all(0 <= a < s for a, s in zip(anchor, shape)) and stand[tuple(anchor)]:
                starts[tuple(anchor)] = True
        if self.ground == "lava":                 # über die Lava kommt man an jeden Rand, der höchstens zwei Blöcke hoch liegt
            open_side = ndimage.binary_dilation(self.cells < 0, np.array([[[0, 0, 0], [0, 1, 0], [0, 0, 0]], [[0, 1, 0], [1, 1, 1], [0, 1, 0]], [[0, 0, 0], [0, 1, 0], [0, 0, 0]]], bool))
            low = np.array([0 <= y - self.sample.info.get("lift", 0) <= 2 for y in self.y])[None, :, None]
            starts |= stand & open_side & low
        for cell in np.argwhere(starts):
            seen[tuple(cell)] = True
            queue.append(tuple(int(c) for c in cell))
        X, Y, Z = shape
        while queue:
            x, y, z = queue.popleft()
            steps = [(x, y + 1, z), (x, y - 1, z)] if swim[x, y, z] or y and swim[x, y - 1, z] else []
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                a, c = x + dx, z + dz
                if not (0 <= a < X and 0 <= c < Z):
                    continue
                # über halbe Stufen kommt man auch unter niedrigen Decken; einen ganzen Block hinauf braucht es Platz über dem Kopf
                for up in (0, 1) if y + 2 < Y and (self.passable[x, y + 2, z] or half[x, y, z]) else (0,):
                    if y + up < Y and stand[a, y + up, c]:
                        steps.append((a, y + up, c))
                if free[a, y, c]:
                    for down in range(1, 6):
                        if y - down < 0 or not (free[a, y - down, c] or half[a, y - down, c]):
                            break
                        if stand[a, y - down, c]:
                            steps.append((a, y - down, c))
                            break
            for s in steps:
                if 0 <= s[1] < Y and stand[s] and not seen[s]:
                    seen[s] = True
                    queue.append(s)
        self.seen = seen
        return seen

    def reach(self):
        bars = np.isin(self.cells, [i for i, k in enumerate(self.kinds) if BARS.match(k.state)])
        if self.sample.name.startswith("castle/"):          # das Fallgitter ist unten: So weit kommt, wer es überwindet
            self.passable |= bars
        seen = self.walk()
        close = ndimage.binary_dilation(seen, np.ones((5, 5, 5), bool))
        nah = ndimage.binary_dilation(seen, ndimage.generate_binary_structure(3, 1), iterations=2)
        for cell, k in self.where(lambda k: CHEST.match(k.state) or k.path.endswith("_bed") and k.props.get("part") == "foot" or k.path.endswith(("altar", "lectern", "_throne"))):
            if not nah[cell]:
                self.note("unerreichbar", ("ganz: " if not close[cell] else "") + k.path, *self.place(cell))

    def dark(self):
        """Überdachte Standplätze, an die weder Himmel noch Lampe reicht."""
        opaque = self.full
        light = np.maximum(cells_of(self.kinds, self.cells, "light", int), 0)
        sky = np.zeros(self.cells.shape, bool)
        sky[:, ::-1] = np.logical_and.accumulate(~opaque[:, ::-1], axis=1)
        light[sky] = 15
        light = light.astype(np.int8)
        for _ in range(14):
            spread = light.copy()
            for axis in range(3):
                for way in (1, -1):
                    shifted = np.roll(light, way, axis=axis)
                    edge = [slice(None)] * 3
                    edge[axis] = 0 if way == 1 else -1
                    shifted[tuple(edge)] = 0
                    np.maximum(spread, shifted - 1, out=spread)
            spread[opaque] = np.where(light[opaque] > 0, light[opaque], 0)
            if (spread == light).all():
                break
            light = spread
        inside = self.seen & ~sky & ~self.untouched & ~self.wet
        n, black = int(inside.sum()), int((inside & (light <= 1)).sum())
        self.brightness = (n, black)
        if n >= 20 and black > 0.3 * n:
            spot = np.argwhere(inside & (light <= 1))
            self.note("dunkel", f"{black} von {n} Standplätzen", *self.place(spot[len(spot) // 2]))

    def people(self):
        for e in self.sample.data["entities"]:
            if e["id"] in structures.NOT_PEOPLE or self.part is not None and e["part"] != self.part or not e["id"].startswith(("minecraft:", MOD)):
                continue
            x, y, z = (int(np.floor(v)) - o for v, o in zip(e["pos"], self.low))
            if not (0 <= x < self.cells.shape[0] and 1 <= y < self.cells.shape[1] - 1 and 0 <= z < self.cells.shape[2]):
                self.note("wesen", f"{e['id'].split(':')[1]} außerhalb", *e["pos"])
                continue
            if self.full[x, y, z] and self.high[x, y, z] >= 1:
                self.note("wesen", f"{e['id'].split(':')[1]} steckt in {self.name_at(x, y, z)}", *self.place((x, y, z)))
            elif not self.wet[x, y, z] and not (self.high[x, max(0, y - 3):y + 1, z] > 0.05).any():
                self.note("wesen", f"{e['id'].split(':')[1]} steht in der Luft", *self.place((x, y, z)))

    def crosses(self):
        """Ein Balken quer über einem Pfosten, ringsum nichts: Das sähe wie ein Kreuz aus."""
        body, green = ~self.air & ~self.untouched & ~self.sea, cells_of(self.kinds, self.cells, "leaves")
        green = ndimage.binary_dilation(green, np.ones((3, 3, 3), bool), iterations=2)
        for i, k in enumerate(self.kinds):          # was nur daran hängt, zählt nicht
            if re.search(r"vine|torch|lantern|chain|carpet|grass|flower|banner|sign|water|snow$|leaves|web|bush", k.path):
                body[self.cells == i] = False
        for axis in (0, 2):
            b = body if axis == 0 else body.transpose(2, 1, 0)
            c = b[1:-1, 2:-1, 1:-1]
            cross = c & b[:-2, 2:-1, 1:-1] & b[2:, 2:-1, 1:-1] & b[1:-1, 3:, 1:-1] & b[1:-1, 1:-2, 1:-1] & b[1:-1, :-3, 1:-1]
            for dx in (slice(None, -2), slice(2, None)):
                cross &= ~b[dx, 3:, 1:-1] & ~b[dx, 1:-2, 1:-1] & ~b[dx, :-3, 1:-1]
            for dz in (slice(None, -2), slice(2, None)):
                cross &= ~b[1:-1, 3:, dz] & ~b[1:-1, 1:-2, dz] & ~b[:-2, 2:-1, dz] & ~b[2:, 2:-1, dz]
            for x, y, z in np.argwhere(cross):
                cell = (x + 1, y + 2, z + 1) if axis == 0 else (z + 1, y + 2, x + 1)
                if green[cell]:                     # (die Äste eines Baums)
                    continue
                self.note("kreuz", self.kinds[self.cells[cell]].path, *self.place(cell))

    def all(self, only):
        tests = {"schwebt": self.floating, "haltlos": self.held, "tür": self.doors, "truhe": self.chests, "treppe": self.stairs, "unerreichbar": self.reach, "wesen": self.people,
                 "kreuz": self.crosses}
        for name, test in tests.items():
            if not only or name in only or name == "unerreichbar" and "dunkel" in only:
                test()
        if not only or "dunkel" in only:
            self.dark()
        return self.found


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("namen", nargs="*")
    ap.add_argument("--muster")
    ap.add_argument("--paket", type=Path, help="fertiges Paket: Gibt es die Beutetabellen?")
    ap.add_argument("--nur", default="")
    ap.add_argument("--stellen", type=int, default=3)
    args = ap.parse_args()
    ctx = Context(Path(tempfile.mkdtemp(prefix="kaw_pruefung_")))
    loot = None
    if args.paket:
        loot = {f.relative_to(args.paket / "bp").as_posix() for f in (args.paket / "bp/loot_tables").rglob("*.json")}
    source, cache, only = structures.Source(args.muster), {}, set(filter(None, args.nur.split(",")))
    total, seen = collections.Counter(), 0
    for name in source.names():
        if args.namen and not any(re.fullmatch(n.replace("*", ".*"), name) for n in args.namen):
            continue
        seen += 1
        sample = source.sample(name)
        houses = [i for i, (_, info, _, cells) in enumerate(sample.parts) if cells is not None and info.get("kind") == "building"] if name.startswith("village/") else []
        for part in houses or [None]:
            survey = Survey(ctx, sample, cache, loot, part)
            title = name if part is None else f"{name}#{part}:{sample.parts[part][1].get('building')}"
            for (what, text), spots in survey.all(only).items():
                if only and what not in only:
                    continue
                total[what] += len(spots)
                shown = " ".join(",".join(str(v) for v in s) for s in spots[:args.stellen])
                print(f"{what:12} {title:34} {len(spots):4}× {text}   {shown}{' …' if len(spots) > args.stellen else ''}", flush=True)
    print(f"{seen} Muster: " + (", ".join(f"{v} {k}" for k, v in total.most_common()) or "nichts gefunden"))


if __name__ == "__main__":
    main()

"""Verschönerungen der Bauwerke: Was die Java-Mod gebaut hat, bekommt hier Gesimse, Lisenen, Gärten, Höfe und eingerichtete Säle – nach Regeln, nicht von
Hand. `structures.Source.sample` ruft `improve(muster)` für jedes Muster; so sehen Kacheln, Vorschau (tools/bauwerk_schau.py) und Prüfung
(tools/pruefe_bauwerke.py) dasselbe.

Regeln dafür: Was eine Aufgabe hat, bleibt, wo es ist – Türen, Betten, Truhen, Pulte, Schilder, Altäre, Wesen, Anker, Posten, der Ursprung und die Nummer
der Spielart. Der Kasten wächst höchstens GROW Blöcke je Seite (und nicht über 48, wenn das Bauwerk heute hineinpasst), nie nach unten. Alles wird mit festem
Samen gewürfelt: Jeder Bau ergibt dasselbe.

    work = Work(muster)                             Koordinaten wie im Muster: y = 0 ist die erste freie Schicht über dem Boden
    work.put(x, y, z, "minecraft:lantern[…]")       setzt, wo Luft ist (over=True: auch sonst)
    work.stamp(VORLAGE, x, y, z, viertel)           eine Vorlage aus Buchstaben, um Vierteldrehungen gedreht (0 = Vorderseite nach Süden)
    work.done()                                     Treppenecken einpassen, Kasten zuschneiden, zurück ins Muster"""
from __future__ import annotations

import random
import re
from functools import lru_cache

import numpy as np

from .common import MOD
from .vanillastates import parse

GROW, WIDEST = 4, 48
#: Seiten im Uhrzeigersinn, beginnend mit der Vorderseite einer Vorlage
SIDES = ("south", "west", "north", "east")
STEP = {"south": (0, 1), "west": (-1, 0), "north": (0, -1), "east": (1, 0)}
BACK = {"south": "north", "north": "south", "west": "east", "east": "west"}
#: gegen den Uhrzeigersinn (von oben gesehen)
LEFT = {"north": "west", "west": "south", "south": "east", "east": "north"}
K = MOD + ":"
M = "minecraft:"
AIR = "minecraft:air"

_AIR = re.compile(r"minecraft:(cave_|void_)?air$")
#: Was beim Bauen weichen darf (Gras, Blumen, Schnee)
_SOFT = re.compile(r"minecraft:(short_grass|tall_grass|fern|large_fern|dead_bush|short_dry_grass|tall_dry_grass|bush|leaf_litter|dandelion|poppy|azure_bluet|oxeye_daisy|cornflower|"
                   r"allium|(red|orange|white|pink)_tulip|snow)$")
#: Kein voller Block: gibt Fackeln, Pflanzen und Lisenen keinen Halt
_PARTIAL = re.compile(r"stairs|slab|_wall$|fence|pane|bars|door|leaves|lantern|chain$|torch|carpet|banner|_bed$|candle|_pot|potted|sign$|button|plate|ladder|vine|rail|"
                      r"campfire|chest$|lectern|grindstone|stonecutter|bell$|anvil|cauldron|brewing|flower|tulip|grass$|fern|bush|sapling|web$|head$|skull|rod$|hopper|"
                      r"throne|chair|table$|bench|statue|topiary|chandelier|sconce|shutters|battlement|wheel|rug|stall|feast|frame$|snow$|lichen|roots|water$|lava$|fire$|"
                      r"coral|kelp|sprouts|crop|wheat|lavender|rose$|hedge|cluster|crystal$|icicle|dripstone|statuette|trophy|pedestal|barrier|curtain|composter|enchanting|cake|"
                      r"grapes|onions|cabbages|tomatoes|barley|hops|reeds|moss_carpet|azalea|dripleaf|cocoa|lever|hook|tripwire|repeater|redstone_wire|scaffold|tent$|kitchen$")
#: … und was nur so klingt
_WHOLE = re.compile(r"(kelp|coral)wood(_planks|_log|_wood)?$|_block$|_core$")


@lru_cache(maxsize=None)
def is_air(state: str) -> bool:
    return bool(_AIR.match(state))


@lru_cache(maxsize=None)
def is_soft(state: str) -> bool:
    return bool(_AIR.match(state) or _SOFT.match(state.partition("[")[0]))


@lru_cache(maxsize=None)
def is_full(state: str) -> bool:
    name = state.partition("[")[0].partition(":")[2]
    return bool(name) and not is_air(state) and (bool(_WHOLE.search(name)) or not _PARTIAL.search(name)) or "type=double" in state


@lru_cache(maxsize=None)
def turn(state: str, quarters: int) -> str:
    """Dreht einen Zustand um Vierteldrehungen im Uhrzeigersinn."""
    from .structures import turn_state
    for _ in range(quarters % 4):
        state = turn_state(state)
    return state


def stairs(block: str, facing: str, half: str = "bottom", shape: str = "auto") -> str:
    """`shape`: „auto“ = Ecken wie im Spiel nach den Nachbarn (Work.done rechnet sie aus)."""
    return f"{block}[facing={facing},half={half},shape={shape},waterlogged=false]"


def slab(block: str, kind: str = "bottom") -> str:
    return f"{block}[type={kind},waterlogged=false]"


def lantern(hanging: bool, block: str = "minecraft:lantern") -> str:
    return f"{block}[hanging={'true' if hanging else 'false'},waterlogged=false]"


CHAIN = "minecraft:iron_chain[axis=y,waterlogged=false]"


def _noise_at(x: int, y: int, z: int) -> float:
    """Eine feste Zufallszahl von 0 bis 1 je Stelle."""
    n = (int(x) * 374761393 + int(y) * 668265263 + int(z) * 2147483647) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65536


def _spin(origin, cells):
    """Eine Vierteldrehung im Uhrzeigersinn um den Ursprung (wie structures.turned)."""
    x0, y0, z0 = origin
    return (-(z0 + cells.shape[2] - 1), y0, x0), np.flip(cells, axis=2).transpose(2, 1, 0)


def _around(at, quarters: int):
    x, y, z = at
    for _ in range(quarters % 4):
        x, z = -z, x
    return x, y, z


class Work:
    """Ein Muster zum Umbauen: ein Feld mit Rand, dazu die Fragen, die ein Baumeister stellt."""
    TOP = 14

    def __init__(self, sample, quarters: int = 0, grow: int | None = None, depth: int = 0):
        """`quarters`: Das Muster wird für die Arbeit um so viele Vierteldrehungen gedreht (Burgen: das Tor nach Süden) und am Ende zurück.
        `grow`: so weit darf der Kasten nach jeder Seite wachsen, wenn es mehr sein muss als sonst; `depth`: ebenso nach unten."""
        self.sample, self.quarters = sample, quarters % 4
        origin, cells = sample.merged()
        self.java = sample.data["palette"] = [turn(state, quarters) for state in sample.data["palette"]]
        self.index = {state: i for i, state in enumerate(self.java)}
        for _ in range(self.quarters):
            origin, cells = _spin(origin, cells)
        self._turn_data(self.quarters)
        # so weit darf der Kasten wachsen
        self.reach = [min(GROW, (WIDEST - n) // 2) if n <= WIDEST else GROW for n in (cells.shape[0], cells.shape[2])]
        px, pz = self.reach = self.reach if grow is None else [grow, grow]
        self.o = (origin[0] - px, origin[1] - depth, origin[2] - pz)
        self.cells = np.full((cells.shape[0] + 2 * px, cells.shape[1] + depth + self.TOP, cells.shape[2] + 2 * pz), -1, np.int32)
        self.cells[px:px + cells.shape[0], depth:depth + cells.shape[1], pz:pz + cells.shape[2]] = cells
        self.random = random.Random(f"pflege:{sample.name}")
        self.fresh, self.busy = [], set()
        for e in sample.data["entities"]:
            if e["id"].endswith(("item_frame", "painting")):
                continue
            x, y, z = _around(tuple(int(np.floor(v)) for v in e["pos"]), self.quarters)
            self.busy |= {(x, y + k, z) for k in range(3)}

    def _turn_data(self, quarters: int):
        for e in self.sample.data["block_entities"]:
            e["pos"] = list(_around(e["pos"], quarters))

    # ---------------------------------------------------------------------------------------------------- Lesen
    def cell(self, x, y, z):
        at = (x - self.o[0], y - self.o[1], z - self.o[2])
        return at if all(0 <= a < n for a, n in zip(at, self.cells.shape)) else None

    def at(self, x, y, z) -> str:
        """Der Zustand dort; „“: nicht angefasst (über dem Boden Luft, darunter Gelände)."""
        c = self.cell(x, y, z)
        return "" if c is None or self.cells[c] < 0 else self.java[self.cells[c]]

    def name(self, x, y, z) -> str:
        return self.at(x, y, z).partition("[")[0].partition(":")[2]

    def free(self, x, y, z) -> bool:
        """Hier darf etwas hin: Luft oder Gras, und niemand steht dort."""
        state = self.at(x, y, z)
        return (y >= 0 if not state else is_soft(state)) and (x, y, z) not in self.busy and self.cell(x, y, z) is not None

    def full(self, x, y, z) -> bool:
        state = self.at(x, y, z)
        return is_full(state) if state else y < 0

    def table(self, test) -> np.ndarray:
        """Ein Feld aus Wahrheiten: `test(zustand)` für jede Zelle (nicht angefasst: test(„“))."""
        return np.array([bool(test(s)) for s in self.java] + [bool(test(""))])[self.cells]

    def find(self, pattern: str):
        """Alle Stellen, deren Zustand auf das Muster passt."""
        wanted = [i for i, s in enumerate(self.java) if re.search(pattern, s)]
        return [tuple(int(v) + o for v, o in zip(c, self.o)) for c in np.argwhere(np.isin(self.cells, wanted))] if wanted else []

    # ---------------------------------------------------------------------------------------------------- Setzen
    def number(self, state: str) -> int:
        if state not in self.index:
            self.index[state] = len(self.java)
            self.java.append(state)
        return self.index[state]

    def put(self, x, y, z, state: str, over: bool = False) -> bool:
        c = self.cell(x, y, z)
        if c is None or not over and not self.free(x, y, z):
            return False
        if "shape=auto" in state:
            self.fresh.append((x, y, z))
            state = state.replace("shape=auto", "shape=straight")
        self.cells[c] = self.number(state)
        return True

    def data(self, x, y, z, nbt: dict):
        """Daten eines Blocks (Banner, Rahmen)."""
        self.sample.data["block_entities"] = [e for e in self.sample.data["block_entities"] if tuple(e["pos"]) != (x, y, z)]
        self.sample.data["block_entities"].append({"part": 0, "pos": [x, y, z], "nbt": nbt})

    def nbt(self, x, y, z):
        return next((e["nbt"] for e in self.sample.data["block_entities"] if tuple(e["pos"]) == (x, y, z)), None)

    def stamp(self, pattern: "Pattern", x, y, z, quarter=0, words=None, over=False, need=True) -> bool:
        """Setzt eine Vorlage. `need`: nur, wenn alles frei ist (Bodenschichten unter y = 0 der Vorlage zählen nicht)."""
        todo = [(x + a, y + b, z + c, state, k) for a, b, c, state, k in pattern.cells(quarter % 4, words or {})]
        if need and not over and any(k >= 0 and not self.free(a, b, c) for a, b, c, _, k in todo):
            return False
        for a, b, c, state, k in todo:
            if state == "?":            # nur ein Platz, der frei bleiben muss
                continue
            self.put(a, b, c, state, over or k < 0)
        return True

    # ---------------------------------------------------------------------------------------------------- Abschluss
    def fit(self):
        """Treppen, die hier gesetzt wurden, bekommen die Ecke, die ihnen das Spiel gäbe."""
        def stair(x, y, z):
            state = self.at(x, y, z)
            return parse(state)[1] if "_stairs[" in state else None

        shapes = {}
        for x, y, z in self.fresh:
            mine = stair(x, y, z)
            if mine is None:
                continue
            facing, shape = mine["facing"], "straight"

            def near(side):
                dx, dz = STEP[side]
                return stair(x + dx, y, z + dz)
            for other, kind, flip in ((near(facing), "outer", True), (near(BACK[facing]), "inner", False)):
                if other and other["half"] == mine["half"] and other["facing"] not in (facing, BACK[facing]):
                    beside = near(BACK[other["facing"]] if flip else other["facing"])
                    if not beside or beside["facing"] != facing or beside["half"] != mine["half"]:
                        shape = f"{kind}_{'left' if other['facing'] == LEFT[facing] else 'right'}"
                        break
            shapes[x, y, z] = shape
        for at, shape in shapes.items():
            state = re.sub(r"shape=\w+", f"shape={shape}", self.at(*at))
            self.cells[self.cell(*at)] = self.number(state)
        self.fresh = []

    def done(self):
        """Zurück ins Muster: ein Bauteil, knapp um seinen Inhalt."""
        self.fit()
        used = self.cells >= 0
        spans = []
        for axis in range(3):
            hit = np.flatnonzero(used.any(axis=tuple(a for a in range(3) if a != axis)))
            spans.append((int(hit[0]), int(hit[-1]) + 1))
        (x0, x1), (y0, y1), (z0, z1) = spans
        name, info, _, _ = self.sample.parts[0]
        origin, cells, back = (self.o[0] + x0, self.o[1] + y0, self.o[2] + z0), self.cells[x0:x1, y0:y1, z0:z1], -self.quarters % 4
        for _ in range(back):
            origin, cells = _spin(origin, cells)
        self.sample.data["palette"] = [turn(state, back) for state in self.java]
        self._turn_data(back)
        self.sample.parts = [(name, info, origin, cells.copy())]
        return self.sample


class Pattern:
    """Eine Vorlage aus Buchstaben: Schichten von unten nach oben, Zeilen von Norden nach Süden, Zeichen von Westen nach Osten; die Vorderseite zeigt nach
    Süden, die Mitte liegt auf (0, 0). „.“ lässt stehen, „?“ muss nur frei sein. `first`: Höhe der untersten Schicht. `wall`: Die oberste Zeile liegt an
    einer Wand, dort ist z = 0."""

    def __init__(self, layers, legend: dict, first: int = 0, wall: bool = False):
        self.list, self.wall = [], wall
        for k, layer in enumerate(layers):
            rows = [row for row in layer.split("\n") if row.strip()] if isinstance(layer, str) else list(layer)
            rows = [row.strip() for row in rows]
            for r, row in enumerate(rows):
                for c, letter in enumerate(row):
                    if letter != ".":
                        self.list.append((c - len(row) // 2, first + k, r - (0 if wall else len(rows) // 2), "?" if letter == "?" else legend[letter], first + k))

    @lru_cache(maxsize=64)
    def _turned(self, quarter: int):
        out = []
        for x, y, z, state, k in self.list:
            for _ in range(quarter):
                x, z = -z, x
            out.append((x, y, z, state, k))
        return out

    def cells(self, quarter: int, words: dict):
        for x, y, z, state, k in self._turned(quarter):
            if state != "?":
                state = turn(re.sub(r"\{(\w+)\}", lambda m: words[m[1]], state), quarter)
            yield x, y, z, state, k


# ---------------------------------------------------------------------------------------------------------------- was Bauleute können
def ring_stair(block: str, half: str, dx: int, dz: int, r: float) -> str:
    """Eine Treppe im Ring um eine Mitte, wie VillageBuilder.ringStair in Java."""
    in_x, in_z = "west" if dx > 0 else "east", "north" if dz > 0 else "south"
    sx, sz = (dx > 0) - (dx < 0), (dz > 0) - (dz < 0)
    out_x = dx != 0 and np.hypot(dx + sx, dz) > r
    out_z = dz != 0 and np.hypot(dx, dz + sz) > r
    if out_x and out_z:
        facing, other = (in_x, in_z) if abs(dx) >= abs(dz) else (in_z, in_x)
        return stairs(block, facing, half, "outer_left" if other == LEFT[facing] else "outer_right")
    return stairs(block, in_x if out_x else in_z if out_z else in_x if abs(dx) >= abs(dz) else in_z, half, "straight")


def cone(work: Work, cx: int, cz: int, y: int, radius: float, block: str, stair: str) -> int:
    """Steiles Kegeldach, je Ring eine volle Schicht und eine aus Treppen (VillageBuilder.cone). Gibt die Höhe der Spitze zurück."""
    r = first = radius
    while r >= 1.0:
        inner = r - 2.2 if r == first else -1.0 if r < 2.0 else r - 1.5
        reach = int(np.ceil(r))
        for x in range(-reach, reach + 1):
            for z in range(-reach, reach + 1):
                d = np.hypot(x, z)
                if inner < d <= r:
                    work.put(cx + x, y, cz + z, block, True)
                    work.put(cx + x, y + 1, cz + z, ring_stair(stair, "bottom", x, z, r) if d > r - 1.0 else block, True)
        y, r = y + 2, r - 1.0
    work.put(cx, y, cz, block, True)
    return y


#: Welche Bauwerke von wem gepflegt werden: Muster des Namens -> Aufgabe (sie bekommt das Muster)
RULES = []


def rule(pattern: str):
    def add(job):
        RULES.append((re.compile(pattern), job))
        return job
    return add


def improve(sample):
    for pattern, job in RULES:
        if pattern.fullmatch(sample.name):
            sample = job(sample) or sample
    return sample


from . import pflege_burgen, pflege_esse, pflege_lehm, pflege_netze, pflege_orte, pflege_ruinen  # noqa: E402,F401  (melden ihre Regeln an)
from . import pflege_boden  # noqa: E402

#: Muster, die nicht im Export stehen, sondern aus einem anderen entstehen: Name -> das Muster, aus dem es entsteht
EXTRA = {**{name: base for name, (base, _, _) in pflege_boden.EXTRA.items()}, **pflege_netze.EXTRA}


def extra(source) -> list:
    """Die Namen der abgeleiteten Muster, deren Vorbild es in dieser Quelle gibt."""
    return [name for name, base in EXTRA.items() if base in source]


def derive(name: str, sample):
    return (pflege_netze if name in pflege_netze.EXTRA else pflege_boden).derive(name, sample)

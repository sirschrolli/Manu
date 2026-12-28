#!/usr/bin/env python3
"""Steht jedes Bauwerk Block für Block so da wie in Java? Vergleicht die fertigen Kacheln eines gebauten Pakets mit dem rohen Export der Java-Mod.

    KAW_JAVA=<Java-Mod> python3 tools/vergleiche_java.py PAKET [MUSTER …] [--was bauwerke,kampfwelten,generator,siedlung,dungeon,gewaechse] [--json DATEI] [--zeige N]

Gelesen wird beides von Grund auf: der Export ohne die Klasse `Sample` des Umwandlers, das Paket aus seinen Dateien (Kacheln, sites.js, puzzle.js, pieces.js, town_plans.js).
Jede Zelle, in der eine der beiden Seiten etwas sagt, ist
    gleich        derselbe Block mit denselben Zuständen und demselben Wasser wie in Java
    gewollt       eine der Regeln des Umwandlers hat sie verändert (mit Namen: sea, repair, tools/kaw/pflege*.py …), und das Paket hat genau das Ergebnis dieser Regel
    unerklärt     alles andere – das ist ein Fehler
Ebenso jede Angabe, die nicht im Zustand steht: Farbe der Betten und Banner, Muster, Beute, Pflanze im Topf, Drehung der Köpfe, Text und Farbe der Schilder, Doppeltruhen, Treppenecken.

`gleich` heißt bei Zellen zunächst: wie `vanillastates.translate` es übersetzt. Ob die Übersetzung selbst stimmt, sagt die Zeile „Zustände“: Eine zweite, davon unabhängige Tabelle
(`zustaende.py`, an Mojangs Server gemessen) liest jeden Bedrock-Zustand des Pakets zurück und vergleicht Eigenschaft für Eigenschaft mit Java."""
from __future__ import annotations

import argparse
import fnmatch
import json
import re
import subprocess
import sys
import tarfile
import tempfile
from collections import Counter, defaultdict
from pathlib import Path

import numpy as np

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from kaw import arenas, mcstructure, pflege, structures  # noqa: E402
from kaw.common import BEDROCK, MOD, Context  # noqa: E402
from kaw.blockstates import LAND  # noqa: E402
from kaw.vanillastates import entity, parse, translate  # noqa: E402
import zustaende as Z  # noqa: E402


class Words(dict):
    """Text -> laufende Nummer"""

    def __init__(self):
        super().__init__()
        self.list = []

    def __missing__(self, word):
        self[word] = number = len(self.list)
        self.list.append(word)
        return number


#: Alle Zustände von Java und alle von Bedrock, die irgendwo vorkommen
JAVA, BED = Words(), Words()


def key(name: str, states) -> str:
    """Ein Bedrock-Zustand als Text, Wahrheitswerte als 0 und 1 (so stehen sie in der Datei)."""
    return f"{name}[{','.join(f'{k}={v if isinstance(v, str) else int(v)}' for k, v in sorted(dict(states).items()))}]"


# ==================================================================================================================== Java
def varints(raw: bytes) -> np.ndarray:
    """Zahlen zu sieben Bit je Byte, das höchste Bit heißt: Es geht weiter (BedrockStructures.java)."""
    a = np.frombuffer(raw, np.uint8)
    last = a < 128
    word = np.concatenate(([0], np.cumsum(last)[:-1]))
    first = np.concatenate(([0], np.flatnonzero(last)[:-1] + 1))
    return np.bincount(word, weights=(a & 127) * 128.0 ** (np.arange(len(a)) - first[word])).astype(np.int64)


def read(source, name: str):
    """(Angaben, [(Name, Angaben, Ursprung, Feld x/y/z)]) – das Muster genau, wie Java es geschrieben hat."""
    data, numbers = json.loads(source.files[name + ".json"]()), varints(source.files[name + ".bin"]())
    whole, parts, at = np.repeat(numbers[0::2] - 1, numbers[1::2]).astype(np.int32), [], 0
    for part in data["parts"]:
        if "box" not in part:
            parts.append((part["name"], part["info"], None, None))
            continue
        x0, y0, z0, x1, y1, z1 = part["box"]
        sx, sy, sz = x1 - x0 + 1, y1 - y0 + 1, z1 - z0 + 1
        parts.append((part["name"], part["info"], (x0, y0, z0), whole[at:at + sx * sy * sz].reshape(sx, sz, sy).swapaxes(1, 2).copy()))
        at += sx * sy * sz
    if at != len(whole):
        raise ValueError(f"{name}: {len(whole)} Blöcke in der Datei, {at} in den Kästen")
    return data, parts


def merge(pieces: list):
    """Mehrere Felder in einem; das spätere gewinnt."""
    pieces = [(o, a) for o, a in pieces if a is not None]
    low = [min(o[k] for o, _ in pieces) for k in range(3)]
    high = [max(o[k] + a.shape[k] for o, a in pieces) for k in range(3)]
    out = np.full([b - a for a, b in zip(low, high)], -1, np.int32)
    for o, a in pieces:
        view = out[tuple(slice(o[k] - low[k], o[k] - low[k] + a.shape[k]) for k in range(3))]
        view[a >= 0] = a[a >= 0]
    return tuple(low), out


class History:
    """Ein Muster auf seinem Weg durch den Umwandler: wie es aus Java kommt, und welche Regel danach welche Zelle verändert hat."""

    def __init__(self, source, name: str, whole=True):
        """`whole`: alle Bauteile in einem Feld (ein Dorf bleibt in Teilen)."""
        self.name, self.whole, self.shots = name, whole, []
        base = pflege.EXTRA.get(name)
        data, parts = read(source, base or name)
        s = structures.Sample.__new__(structures.Sample)
        s.name, s.data, s.info, s.ground, s.world, s.parts = base or name, data, data["info"], data["ground"], data["world"], parts
        self.raw_data = list(data["block_entities"])
        self.entities = list(data["entities"])
        self.shoot("Java", s)
        s.frames()
        self.shoot("Rahmen als Block", s)
        for label, step in (("Meerwasser bleibt", lambda o, c: (o, s.sea(o, c))), ("Halt (repair)", lambda o, c: (o, structures.repair(s.data["palette"], c))),
                            ("Halt (bedded)", lambda o, c: structures.bedded(s.data["palette"], o, c)), ("Halt (stood)", lambda o, c: structures.stood(s.data["palette"], o, c))):
            s.parts = [(n, i, *((o, None) if c is None else step(o, c))) for n, i, o, c in s.parts]
            self.shoot(label, s)
        for pattern, job in pflege.RULES:
            if pattern.fullmatch(s.name):
                s = job(s) or s
                self.shoot(job.__name__, s)
        structures.settled(s)
        self.shoot("Treppenecke unter ihrem anderen Namen (sieht gleich aus)", s)
        if base:
            s = pflege.derive(name, s)
            self.shoot("anderer Boden", s)
        self.sample = s

    def shoot(self, label: str, s) -> None:
        table = np.array([JAVA[state] for state in s.data["palette"]] + [-1], np.int32)
        pieces = [(o, None if c is None else table[c]) for _, _, o, c in s.parts]
        self.shots.append((label, [merge(pieces)] if self.whole else pieces))

    def change(self, label: str, job) -> "History":
        """Noch eine Regel, die nicht in `pflege` steht."""
        job(self.sample)
        self.shoot(label, self.sample)
        return self

    def piece(self, i: int = 0) -> "Piece":
        return Piece([(label, *pieces[i]) for label, pieces in self.shots])


class Piece:
    """Ein Feld vor und nach dem Umwandler: `was` (Java), `now` (nach allen Regeln), `who` (Nummer der letzten Regel, die eine Zelle verändert hat; 0: keine)."""

    def __init__(self, shots: list):
        shots = [s for s in shots if s[2] is not None]
        self.labels = [label for label, _, _ in shots]
        low = np.min([o for _, o, _ in shots], axis=0)
        size = np.max([np.add(o, a.shape) for _, o, a in shots], axis=0) - low
        self.origin, last, self.who = tuple(int(v) for v in low), None, np.zeros(size, np.int16)
        for n, (_, o, a) in enumerate(shots):
            field = np.full(size, -1, np.int32)
            field[tuple(slice(p - q, p - q + w) for p, q, w in zip(o, low, a.shape))] = a
            if last is None:
                self.was = field
            else:
                self.who[field != last] = n
            last = field
        self.now = last

    def turn(self, quarters: int) -> "Piece":
        """Dasselbe um Vierteldrehungen im Uhrzeigersinn um den Ursprung: (x, z) -> (−z, x)."""
        out = self
        for _ in range(quarters):
            new = Piece.__new__(Piece)
            x0, y0, z0 = out.origin
            table = np.array([JAVA[turned(state)] for state in list(JAVA.list)] + [-1], np.int32)
            spin = lambda a: a.transpose(2, 1, 0)[::-1]  # noqa: E731
            new.labels, new.origin = out.labels, (-(z0 + out.was.shape[2] - 1), y0, x0)
            new.was, new.now, new.who = table[spin(out.was)], table[spin(out.now)], spin(out.who)
            out = new
        return out

    def shift(self, dy: int) -> "Piece":
        self.origin = (self.origin[0], self.origin[1] + dy, self.origin[2])
        return self


NEXT = {"north": "east", "east": "south", "south": "west", "west": "north"}


def turned(state: str) -> str:
    """Ein Java-Zustand nach einer Vierteldrehung im Uhrzeigersinn (Block.rotate in Java, hier eigens nachgebaut)."""
    name, p = parse(state)
    out = {}
    for k, v in p.items():
        if k in NEXT:
            out[NEXT[k]] = v
        elif k in ("facing", "vertical_direction"):
            out[k] = NEXT.get(v, v)
        elif k == "axis":
            out[k] = {"x": "z", "z": "x"}.get(v, v)
        elif k == "rotation":
            out[k] = str((int(v) + 4) % 16)
        elif k == "shape" and v.startswith("ascending_"):
            out[k] = "ascending_" + NEXT[v[10:]]
        elif k == "shape" and v in ("north_south", "east_west"):
            out[k] = {"north_south": "east_west", "east_west": "north_south"}[v]
        elif k == "shape" and set(v.split("_")) <= set(NEXT):
            a, b = (NEXT[w] for w in v.split("_"))
            out[k] = f"{a}_{b}" if a in ("north", "south") else f"{b}_{a}"
        else:
            out[k] = v
    return f"{name}[{','.join(f'{k}={out[k]}' for k in sorted(out))}]" if out else name


# ==================================================================================================================== Bedrock
class Pack:
    """Was im fertigen Paket steht."""

    def __init__(self, folder: Path):
        self.bp = folder / "bp"
        self.folder = self.bp / "structures/kaw"
        self.sites = structures.read_sites(self.script("world/generated/sites.js"))

    def script(self, name: str) -> str:
        return (self.bp / "scripts" / name).read_text(encoding="utf-8")

    def table(self, script: str, name: str):
        text = self.script(script)
        mark = f"export const {name} = "
        return json.JSONDecoder().raw_decode(text[text.index(mark) + len(mark):])[0]

    @staticmethod
    def tile(file: Path):
        """(Nummern in BED, Wasser, Blockentitäten) einer Datei"""
        tile = mcstructure.read(file)
        table = np.array([BED[key(name, states)] for name, states in tile.palette] + [-1], np.int32)
        return table[tile.blocks], tile.water if tile.water is not None else np.zeros(tile.blocks.shape, bool), tile.block_entities

    def assemble(self, files: list, corners: list):
        """(Ursprung, Feld, Wasser, Blockentitäten, doppelt gesetzte Zellen) aus Kacheln und ihren Ecken"""
        tiles = [(corner, *self.tile(self.folder / f"{file}.mcstructure")) for file, corner in zip(files, corners)]
        low = np.min([c for c, *_ in tiles], axis=0)
        size = np.max([np.add(c, a.shape) for c, a, *_ in tiles], axis=0) - low
        field, wet, data, twice = np.full(size, -1, np.int32), np.zeros(size, bool), {}, 0
        for corner, a, water, entities in tiles:
            for d in entities.values():                      # Eine Doppeltruhe, durch die eine Kachelgrenze läuft, bliebe getrennt (gemessen)
                if "pairx" in d and not (0 <= d["pairx"] < a.shape[0] and 0 <= d["pairz"] < a.shape[2]):
                    del d["pairx"], d["pairz"]
            spot = tuple(slice(c - o, c - o + w) for c, o, w in zip(corner, low, a.shape))
            mine = a >= 0
            twice += int((field[spot][mine] >= 0).sum())
            field[spot][mine] = a[mine]
            wet[spot][mine] = water[mine]
            data.update({tuple(int(p + c) for p, c in zip(at, corner)): d for at, d in entities.items()})
        return tuple(int(v) for v in low), field, wet, data, twice


class Translator:
    """Nummern in JAVA -> Nummern in BED, wie der Umwandler übersetzt"""

    def __init__(self, ctx):
        self.ctx, self.blocks, self.known, self.water = ctx, {}, np.empty(0, np.int32), np.empty(0, bool)

    def grow(self) -> None:
        done = len(self.known)
        if done == len(JAVA.list):
            return
        fresh = [self.block(state) for state in JAVA.list[done:]]
        self.known = np.concatenate([self.known, np.array([BED[key(b.name, b.states)] for b in fresh], np.int32)])
        self.water = np.concatenate([self.water, np.array([b.water for b in fresh], bool)])

    def block(self, state: str):
        if state not in self.blocks:
            self.blocks[state] = translate(self.ctx, state)
        return self.blocks[state]

    def __call__(self, field: np.ndarray):
        """(Feld in BED, Wasser)"""
        self.grow()
        return np.append(self.known, -1)[field], np.append(self.water, False)[field]


# ==================================================================================================================== Vergleich
class Result:
    def __init__(self, name: str):
        self.name, self.same, self.air, self.odd = name, 0, 0, []
        #: Regel -> Zahl der Zellen, die sie verändert hat
        self.meant, self.count = Counter(), 0
        #: Daten zu den Blöcken (Beute, Farbe, Schrift …): wie viele Angaben gleich, gewollt anders, unerklärt sind; Grund -> Zahl der gewollten; die unerklärten einzeln
        self.data, self.known, self.wrong = Counter(), Counter(), []

    @property
    def line(self) -> str:
        meant = sum(self.meant.values())
        return (f"{self.name}: {self.same} gleich ({self.air} davon Luft), {meant} gewollt, {self.count} unerklärt" + (f" [{', '.join(f'{k} {v}' for k, v in self.meant.most_common(4))}]" if meant else "")
                + (f"; Daten {self.data['gleich']} gleich, {self.data['gewollt']} gewollt, {self.data['unerklärt']} unerklärt" if self.data else ""))


class Compare:
    def __init__(self, folder: Path):
        self.ctx = Context(Path(tempfile.gettempdir()) / "kaw_cache" / "begehen_leer")
        self.pack, self.words = Pack(folder), Translator(self.ctx)
        self.sources = [structures.Source(), structures.Source(structures.GROWTH)]
        self.names = {structures.slug(n): (s, n) for s in self.sources for n in s.names()}
        self.histories, self.results = {}, []
        #: (Java, Bedrock, Wasser) -> wie oft: jede Übersetzung, die im Paket wirklich vorkommt
        self.pairs, self.told = Counter(), []
        #: Angabe (Farbe, Beute, Text …) -> wie oft sie stimmt; Gewächse, die kein Muster in Java haben
        self.told_right, self.drawn = Counter(), Counter()

    def history(self, name: str, whole=True) -> History:
        source, full = self.names[name]
        if (full, whole) not in self.histories:
            self.histories.clear()                          # (jedes Muster kommt nacheinander: mehr als das letzte braucht niemand)
            self.histories[full, whole] = History(source, full, whole)
        return self.histories[full, whole]

    def cells(self, name: str, piece: Piece, origin, field: np.ndarray, water: np.ndarray, excuse=None) -> Result:
        """Vergleicht ein Feld des Pakets mit seinem Muster. `excuse(at, Java-Zustand, Zustand im Paket)`: noch ein Grund, den keine der Regeln nennt (Anker des Weltgenerators)."""
        low = np.minimum(origin, piece.origin)
        size = np.maximum(np.add(origin, field.shape), np.add(piece.origin, piece.was.shape)) - low

        def lay(a, at, empty):
            out = np.full(size, empty, a.dtype)
            out[tuple(slice(p - q, p - q + w) for p, q, w in zip(at, low, a.shape))] = a
            return out
        (was, was_wet), (now, now_wet) = self.words(piece.was), self.words(piece.now)
        here, wet = lay(field, origin, -1), lay(water, origin, False)
        was, was_wet, now, now_wet, who = (lay(a, piece.origin, e) for a, e in ((was, -1), (was_wet, False), (now, -1), (now_wet, False), (piece.who, 0)))
        said = (here >= 0) | (was >= 0) | (now >= 0)
        same = said & (here == was) & (wet == was_wet)
        meant = said & ~same & (here == now) & (wet == now_wet) & (who > 0)
        odd = said & ~same & ~meant
        out = Result(name)
        out.same, out.air = int(same.sum()), int((same & (here == BED["minecraft:air[]"])).sum())
        for n, count in zip(*np.unique(who[meant], return_counts=True)):
            out.meant[piece.labels[n]] = int(count)
        java = lay(piece.now, piece.origin, -1)
        for at in np.argwhere(odd):
            at = tuple(at)
            spot = tuple(int(a + o) for a, o in zip(at, low))
            reason = excuse and excuse(spot, JAVA.list[java[at]] if java[at] >= 0 else None, BED.list[here[at]] if here[at] >= 0 else None)
            if reason:
                out.meant[reason] += 1
                continue
            out.count += 1
            if len(out.odd) < 400:
                out.odd.append((spot, JAVA.list[java[at]] if java[at] >= 0 else "–", BED.list[here[at]] + ("+Wasser" if wet[at] else "") if here[at] >= 0 else "–",
                                BED.list[now[at]] + ("+Wasser" if now_wet[at] else "") if now[at] >= 0 else "–"))
        # welche Übersetzungen kommen vor?
        good = (java >= 0) & ~odd
        pairs, counts = np.unique(np.stack([java[good], here[good], wet[good].astype(np.int32)]), axis=1, return_counts=True)
        for (j, b, w), n in zip(pairs.T, counts):
            self.pairs[int(j), int(b), bool(w)] += int(n)
        self.results.append(out)
        return out

    # ---------------------------------------------------------------------------------------------------- Bauwerke, die das Script setzt
    def sites(self, wanted):
        for kind, site in sorted(self.pack.sites.items()):
            for spec in site["variants"] + ([{**site["zone"], "zone": True}] if "zone" in site else []):
                if wanted and not any(fnmatch.fnmatch(spec["name"], w) for w in wanted):
                    continue
                yield from self.site(spec)

    def site(self, spec: dict):
        name = spec["name"]
        if "parts" in spec:
            past = self.history(name, False)
            for i, part in enumerate(spec["parts"]):
                n = part.get("n", i)
                yield self.tiled(f"{name}/{n}", part, past.piece(n), past, 0, n)
            return
        base = "arena_mirror" if name == "mirror_hall" else re.sub(r"_\d$", "", name) if "turn" in spec else name
        past = self.history(base) if name != "mirror_hall" else self.history(next(n for n in self.names if n.startswith("arena/mirror_realm")))
        if name.startswith("tower/") and "blossom" not in [label for label, _ in past.shots]:
            past.change("blossom", structures.blossom)
        if spec.get("zone") and "Landschaft: nur der oberste Boden" not in [label for label, _ in past.shots]:
            past.change("Landschaft: nur der oberste Boden", self.surface)
        yield self.tiled(name, spec, past.piece().turn(spec.get("turn", 0)), past, spec.get("turn", 0))

    @staticmethod
    def surface(sample) -> None:
        origin, cells = sample.merged()
        cells = cells.copy()
        cells[:, :max(0, -3 - origin[1]), :] = -1
        sample.parts = [(*sample.parts[0][:2], origin, cells)]

    def tiled(self, name: str, entry: dict, piece: Piece, past: History, turn=0, part=None) -> Result:
        files = [f"{name}_{i}" for i in range(len(entry["tiles"]))]
        origin, field, water, data, twice = self.pack.assemble(files, entry["tiles"])
        out = self.cells(name, piece, origin, field, water)
        if twice:
            out.wrong.append((None, "Kacheln", "jede Zelle einmal", f"{twice} Zellen zweimal"))
        if not entry.get("zone"):
            self.facts(out, piece, past, origin, field, data, entry.get("signs"), turn, part)
            self.bends(out, piece, entry)
            self.folk(out, past, entry, turn, part)
        return out

    def folk(self, out: Result, past: History, entry: dict, turn: int, part) -> None:
        """Bewohner, Wachen, Bosse, Boote: Steht jedes Wesen des Musters an seiner Stelle und blickt in seine Richtung? (Die Regeln des Umwandlers dürfen Wachen dazustellen.)"""
        def listed(entities):
            found = Counter()
            for e in entities:
                if e["id"] not in structures.NOT_PEOPLE and part in (None, e["part"]):
                    x, y, z = e["pos"]
                    for _ in range(turn):
                        x, z = 1 - z, x
                    found["minecraft:boat" if e["id"].endswith("_boat") else entity(e["id"]), round(x, 2), round(y, 2), round(z, 2), round((e.get("yaw") or 0) + 90 * turn) % 360] += 1
            return found
        java, meant = listed(past.entities), listed(past.sample.data["entities"])
        here = Counter((p[0], *(round(v, 2) for v in p[1:4]), round((p[5] if len(p) > 5 else {}).get("yaw", 0)) % 360) for p in entry.get("people", []))
        self.told_right["Wesen am Platz"] += sum((java & here).values())
        out.data["gleich"] += sum((java & here).values())
        out.data["gewollt"] += sum((here & meant - java).values())
        for who, n in ((here - (java | meant)) + ((java & meant) - here)).items():
            out.data["unerklärt"] += n
            out.wrong.append((who[1:4], "Wesen", java[who] and who, here[who] and who))

    # ---------------------------------------------------------------------------------------------------- Daten: Beute, Farben, Muster, Pflanzen, Schrift
    def _telling(self, field: np.ndarray) -> np.ndarray:
        """Zellen, deren Zustand schon sagt, dass zu ihnen Daten gehören (Betten, Banner, Köpfe, Töpfe …)"""
        for state in JAVA.list[len(self.told):]:
            self.told.append(bool(Z.facts(state, {})) if not re.search(r":(?:trial_spawner|vault)\b", state) else False)
        return np.array(self.told + [False])[field]

    def facts(self, out: Result, piece: Piece, past: History, origin, field, data: dict, signs=None, turn=0, part=None, held=()) -> None:
        def spin(at):
            x, y, z = at
            for _ in range(turn):
                x, z = -z, x
            return x, y, z
        mine = lambda list_: {spin(tuple(e["pos"])): e["nbt"] for e in list_ if part is None or e.get("part", 0) == part}  # noqa: E731
        before, after = mine(past.raw_data), mine(past.sample.data["block_entities"])
        signs = {tuple(s[:3]): s for s in signs or []}
        spots = {tuple(int(a + o) for a, o in zip(at, piece.origin)) for f in (piece.was, piece.now) for at in np.argwhere(self._telling(f))}

        def state(f, at, start, names):
            cell = tuple(a - o for a, o in zip(at, start))
            return names[f[cell]] if all(0 <= c < n for c, n in zip(cell, f.shape)) and f[cell] >= 0 else None
        for at in sorted((spots | set(before) | set(after) | set(data) | set(signs)).difference(held)):
            was, now, here = state(piece.was, at, piece.origin, JAVA.list), state(piece.now, at, piece.origin, JAVA.list), state(field, at, origin, BED.list)
            self.weigh(out, at, Z.facts(was, before.get(at)) if was else {}, Z.known(here, data.get(at), signs.get(at)) if here else {}, Z.facts(now, after.get(at)) if now else {})

    def weigh(self, out: Result, at, old: dict, has: dict, new: dict | None = None) -> None:
        """Hält die Angaben zu einem Block gegeneinander: `old` aus Java, `new` nach den Regeln des Umwandlers, `has` aus dem Paket."""
        new = old if new is None else new
        for k in sorted({*old, *new, *has}):
            empty = {"Muster": [], "Drehung": 0}.get(k)
            a, b, c = old.get(k, empty), new.get(k, empty), has.get(k, empty)
            if Z.alike(k, a, c):
                out.data["gleich"] += 1
                self.told_right[k] += 1
            elif Z.alike(k, b, c):
                out.data["gewollt"] += 1
                out.known["zusammen mit seinem Block verändert"] += 1
            elif reason := Z.why(k, b if b != empty else a, c):
                out.data["gewollt"] += 1
                out.known[reason] += 1
            else:
                out.data["unerklärt"] += 1
                out.wrong.append((at, k, b if b != empty else a, c))

    def bends(self, out: Result, piece: Piece, entry: dict) -> None:
        """Treppenecken: Beim Setzen rechnet Bedrock jede Ecke aus den Nachbarn (wie StairBlock.getStairsShape, nur zählt daneben allein eine Treppe aus demselben Stoff: tests/richtungen.js).
        Wo Java eine andere hat, muss sie in `corners` stehen."""
        field, stair = piece.now, {}
        for i in np.unique(field[field >= 0]):
            if "_stairs[" in JAVA.list[i]:
                name, p = parse(JAVA.list[i])
                stair[int(i)] = (p["facing"], p["half"], p["shape"], name)
        step = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}

        def at(x, y, z, side):
            x, z = x + step[side][0], z + step[side][1]
            return stair.get(int(field[x, y, z])) if 0 <= x < field.shape[0] and 0 <= z < field.shape[2] else None
        # (die Nummer nach den Ecken: ein Stiel, den build.js nach dem Setzen wieder zu seinem Kürbis neigt)
        kinds, listed = (*structures.CORNERS, "Stiel"), {}
        for i in range(0, len(entry.get("corners", [])), 4):
            listed[tuple(entry["corners"][i:i + 3])] = kinds[entry["corners"][i + 3]]
        stems = [i for i in np.unique(field[field >= 0]) if JAVA.list[i].startswith(("minecraft:attached_pumpkin_stem", "minecraft:attached_melon_stem"))]
        need = {tuple(int(a + o) for a, o in zip(spot, piece.origin)): "Stiel" for spot in np.argwhere(np.isin(field, stems))} if stems else {}
        for x, y, z in np.argwhere(np.isin(field, list(stair))) if stair else ():
            facing, half, shape, name = stair[int(field[x, y, z])]
            own, found = (lambda other: not other or other[0] != facing or other[1] != half or other[3] != name), "straight"
            ahead, behind = at(x, y, z, facing), at(x, y, z, Z.BACK[facing])
            cross = lambda other: other and other[1] == half and other[0] not in (facing, Z.BACK[facing])  # noqa: E731
            if cross(ahead) and own(at(x, y, z, Z.BACK[ahead[0]])):
                found = "outer_left" if ahead[0] == Z.LEFT[facing] else "outer_right"
            elif cross(behind) and own(at(x, y, z, behind[0])):
                found = "inner_left" if behind[0] == Z.LEFT[facing] else "inner_right"
            if found != shape:
                need[int(x) + piece.origin[0], int(y) + piece.origin[1], int(z) + piece.origin[2]] = shape
        out.data["Treppenecken von Hand"] += sum(shape != "Stiel" for shape in need.values())
        for spot in set(need) | set(listed):
            if need.get(spot) != listed.get(spot):
                out.data["unerklärt"] += 1
                out.wrong.append((spot, "Treppenecke", need.get(spot), listed.get(spot)))

    # ---------------------------------------------------------------------------------------------------- Kampfwelten
    def arenas(self, wanted):
        for rest, entry in sorted(self.pack.table("data/arenas.js", "STAGES").items()):
            name = "arena/" + rest
            if wanted and not any(fnmatch.fnmatch(name, w) for w in wanted):
                continue
            past = self.history(name)
            if rest.startswith("arcane_sphere") and "rosette" not in [label for label, _ in past.shots]:
                past.change("rosette", self.rosette)
            files = [f"arena/{rest.replace('/', '_')}_{i}" for i in range(len(entry["tiles"]))]
            origin, field, water, data, _ = self.pack.assemble(files, entry["tiles"])
            lift, piece = arenas.LIFT.get(rest, 0), past.piece()
            out = self.cells(name, piece.shift(lift), origin, field, water)
            self.facts(out, piece.shift(-lift), past, (origin[0], origin[1] - lift, origin[2]), field, {(x, y - lift, z): d for (x, y, z), d in data.items()})
            # (Unter dem Rand jeder Sphäre liegen acht Treppen gerade, wo das Spiel eine Ecke rechnet; sie liegen zu zweit nebeneinander, dort hielte auch eine von Hand gesetzte nicht)
            loose = Result(name)
            self.bends(loose, piece, entry)
            if count := loose.data["unerklärt"]:
                out.data["gewollt"] += count
                out.known["Treppe unter dem Rand der Bühne: Das Spiel macht eine Ecke daraus"] += count
            yield out

    @staticmethod
    def rosette(sample) -> None:
        origin, cells = sample.merged()
        arenas.rosette(sample, origin, cells)
        sample.parts = [(*sample.parts[0][:2], origin, cells)]

    # ---------------------------------------------------------------------------------------------------- Vorlagen für den Weltgenerator
    def generator(self, wanted):
        """Was der Weltgenerator selbst setzt: dieselben Muster, aber oben und unten getrennt, in Streifen geteilt, mit Anker, Drehpunkten und Platzhaltern."""
        puzzle, corners = self.pack.table("world/generated/puzzle.js", "PUZZLE"), self.pack.table("world/generated/pieces.js", "PIECES")
        for number, (kind, v, x, y, z, *_) in sorted(puzzle["anchors"].items(), key=lambda e: (e[1][0], e[1][1])):
            spec, title = self.pack.sites[kind]["variants"][v], f"{kind}_{v}"
            if title not in corners or wanted and not any(fnmatch.fnmatch(spec["name"], w) for w in wanted):
                continue

            def whole(title):
                spots = corners[title]
                files = [f"gen/{title}" + (f"_t{n}" if n else "") for n in range(len(spots) // 2)]
                return self.pack.assemble(files, [[spots[2 * n], 0, spots[2 * n + 1]] for n in range(len(files))])
            edge, field, water, told, _ = whole(title)
            anchor = [i for i, state in enumerate(BED.list) if state.startswith(f"{MOD}:site_anchor[")]
            spot = np.argwhere(np.isin(field, anchor))
            if len(spot) != 1:
                raise ValueError(f"{title}: {len(spot)} Anker")
            # die Ecke der ganzen Vorlage im Muster (leere Stücke am Rand schreibt der Umwandler nicht: Dann beginnt das Feld erst bei `edge`)
            corner = tuple(int(a - b - e) for a, b, e in zip((x, y, z), spot[0], edge))
            pieces, data = [(tuple(map(int, np.add(corner, edge))), field, water)], {tuple(map(int, np.add(at, corner))): d for at, d in told.items()}
            if f"{title}_below" in corners:
                edge, under, wet, told, _ = whole(f"{title}_below")
                pieces.append(((corner[0] + edge[0], corner[1] - under.shape[1], corner[2] + edge[2]), under, wet))
                data.update({(x + corner[0], y - edge[1] + corner[1] - under.shape[1], z + corner[2]): d for (x, y, z), d in told.items()})
            low = tuple(min(o[k] for o, _, _ in pieces) for k in range(3))
            size = [max(o[k] + a.shape[k] for o, a, _ in pieces) - low[k] for k in range(3)]
            all_, wet = np.full(size, -1, np.int32), np.zeros(size, bool)
            for o, a, w in pieces:
                part = tuple(slice(p - q, p - q + n) for p, q, n in zip(o, low, a.shape))
                all_[part], wet[part] = a, w
            past = self.history(spec["name"])
            if spec["name"].startswith("tower/") and "blossom" not in [label for label, _ in past.shots]:
                past.change("blossom", structures.blossom)

            def excuse(_, __, state):
                return state and ("Anker" if ":site_anchor[" in state else "Platzhalter gegen Bewuchs" if ":site_hush[" in state else "Drehpunkt" if state.startswith("minecraft:jigsaw[") else None)
            out, piece = self.cells(f"gen/{title}", past.piece(), low, all_, wet, excuse), past.piece()
            # (wo ein Anker oder Drehpunkt steht, kommt der richtige Block erst nach dem Setzen: Dessen Daten vergleicht `sites`)
            tools = {i for i, state in enumerate(BED.list) if excuse(None, None, state)}
            held = {tuple(int(a + o) for a, o in zip(at, low)) for at in np.argwhere(np.isin(all_, list(tools)))}
            self.facts(out, piece, past, low, all_, data, spec.get("signs"), held=held)
            yield out

    # ---------------------------------------------------------------------------------------------------- Gewächse und Felsen
    #: Was in Java nur auf dem Gelände liegt, wächst hier als Beet ringsum und steht nicht in der Vorlage (landscape.uncovered)
    LIES = re.compile(r"^minecraft:(?:moss_carpet|pale_moss_carpet|short_grass|fern|dead_bush|short_dry_grass|tall_dry_grass|leaf_litter|snow)\b|^kingdomsatwar:ash_layer\b")
    #: Formen, die der Umwandler im Ganzen umbaut -> warum
    RESHAPED = {"quicksand|quagmire": "fester Grund unter Treibsand (landscape.floored)", "badlands_spires": "Schichten wie die Badlands (landscape._banded)",
                "sea_kelpwood|sea_abysswood": "kürzer für flaches Wasser (flora._shorter)", "shard_|great_shard|void_debris|world_remnant": "schwebt frei in der Leere (flora._aloft)"}

    def growth(self, wanted):
        """Bäume, Büsche, Felsen (structures/kaw/feature) gegen export/gewaechse.tar.xz. Aus welchem Muster eine Vorlage entstand, steht nirgends: Es ist das, dem sie am meisten gleicht.
        Was keinem gleicht, ist hier gezeichnet (trees.py, flora.py: Bäume von Minecraft in neuer Gestalt, Korallen, Drachenknochen …) und hat kein Muster: `self.drawn`."""
        self.drawn, forms, air = Counter(), defaultdict(dict), BED["minecraft:air[]"]

        def plain(field):
            """Laub und Gras ohne die Nummer ihrer Gegend (flora.color): „shadow_tree_land2_0“ ist die Vorlage „shadow_tree_0“ in den Farben der zweiten Gegend, Java kennt nur die eine."""
            return np.array([BED[re.sub(rf"\b{LAND}=\d+", f"{LAND}=0", state)] for state in list(BED.list)] + [-1], np.int32)[field]
        for file in sorted((self.pack.folder / "feature").glob("*.mcstructure")):
            name, land, n, k = re.fullmatch(r"(.*?\D)(_land\d+)?_(\d+)(?:_(\d+))?", file.stem).groups()
            field, *more = self.pack.tile(file)
            forms[f"{name}{land or ''}_{n}", k is not None][int(k or 0)] = plain(field) if land else field, *more
        for (title, sliced), tiles in list(forms.items()):       # Scheiben eines Ganzen liegen übereinander; andere Stücke stehen für sich
            if sliced and (len(tiles) < 2 or len({(a.shape[0], a.shape[2]) for a, _, _ in tiles.values()}) > 1):
                del forms[title, sliced]
                forms.update({(f"{title}_{k}", None): {0: tile} for k, tile in tiles.items()})
        solid = lambda a: Counter(a[(a >= 0) & (a != air)].tolist())  # noqa: E731
        spots = lambda a: {int(b): np.argwhere(a == b) for b in np.unique(a[(a >= 0) & (a != air)])}  # noqa: E731
        source, past = self.sources[1], {}
        for name in source.names():
            piece = History(source, name).piece()
            field = self.words(piece.now)[0]
            past[name] = piece, field, solid(field), spots(field)
        dice = np.random.default_rng(1)

        def some(cells, n):
            return cells if len(cells) <= n else cells[dice.choice(len(cells), n, replace=False)]
        for (title, sliced), tiles in sorted(forms.items(), key=lambda e: e[0][0]):
            if wanted and not any(fnmatch.fnmatch(f"feature/{title}", w) for w in wanted):
                continue
            field, wet = (np.concatenate([tiles[k][i] for k in sorted(tiles)], axis=1) for i in (0, 1))
            mine, own, likely, best = spots(field), solid(field), [], (-1, None, None)
            for name, (_, _, has, _) in past.items():
                most = sum(min(n, has[b]) for b, n in own.items())
                likely.append((2 * most / max(1, sum(own.values()) + sum(has.values())), most, name))
            for _, most, name in sorted(likely, reverse=True)[:12]:
                if most <= best[0]:
                    continue
                piece, there, _, places = past[name]
                votes = Counter()                                    # Jedes Paar gleicher Blöcke stimmt für eine Verschiebung
                for b, cells in mine.items():
                    if b in places:
                        votes.update(map(tuple, (some(cells, 40)[:, None] - some(places[b], 400)[None]).reshape(-1, 3).tolist()))
                for shift, _ in votes.most_common(3):
                    low, high = np.maximum(shift, 0), np.minimum(np.add(shift, there.shape), field.shape)
                    if (high > low).all():
                        a, b = field[tuple(map(slice, low, high))], there[tuple(map(slice, low - shift, high - shift))]
                        best = max(best, (int(((a == b) & (a >= 0) & (a != air)).sum()), name, shift), key=lambda e: e[0])
            count, name, shift = best
            kind = re.sub(r"(?:_\d+)+$", "", title)
            if count < 0.85 * sum(own.values()) or sliced is not None and count < 0.5 * sum(past[name][2].values()):
                self.drawn[kind] += 1
                continue
            reshaped = next((why for pattern, why in self.RESHAPED.items() if re.search(pattern, kind)), None)
            piece = past[name][0]
            corner = tuple(int(o - s) for o, s in zip(piece.origin, shift))

            def excuse(at, state, here):
                if sliced is None and not all(0 <= a - c < n for a, c, n in zip(at, corner, field.shape)):
                    return "steht in einem anderen Stück"
                return "liegt auf dem Gelände: wächst als Beet ringsum" if state and not here and self.LIES.match(state) else reshaped
            out = self.cells(f"feature/{title}" + (" (Scheiben)" if sliced else ""), piece, corner, field, wet, excuse)
            out.source = name
            yield out

    # ---------------------------------------------------------------------------------------------------- Dungeons
    def dungeon(self, wanted):
        """Räume und Gänge baut das Script Block für Block (scripts/dungeon, aus der Java-Mod übersetzt). Verglichen werden hier alle Zustände, die in einem Dungeon jeder Bauform und Art
        vorkommen, und die kleinen Kacheln dungeon/teil (Betten, Banner, Köpfe, Töpfe: Ihre Farbe und Drehung kann kein Script setzen)."""
        with tempfile.TemporaryDirectory() as folder:
            subprocess.run(["node", str(Path(__file__).with_name("begehen_dungeon.mjs")), str(self.pack.bp / "scripts"), folder, "--ebenen", "3", "--samen", "2"], check=True, stdout=subprocess.DEVNULL)
            for file in sorted(Path(folder).glob("*.json")):
                data, out = json.loads(file.read_text(encoding="utf-8")), Result(f"dungeon/{file.stem}")
                for java, bed in data["states"]:
                    name, p = parse(bed)
                    wet, states = p.pop("waterlogged", "false") == "true" or java.partition("[")[0] in SOAKED, {k: {"true": 1, "false": 0}.get(v, int(v) if re.fullmatch(r"-?\d+", v) else v) for k, v in p.items()}
                    here = key(name, states)
                    self.pairs[JAVA[java], BED[here], wet] += 1
                    out.same += 1
                    if (part := data["parts"].get(java)) is not None:
                        tile, _, entities = self.pack.tile(self.pack.folder / f"dungeon/teil/{part}.mcstructure")
                        here, told = BED.list[tile[0, 0, 0]], entities.get((0, 0, 0))
                        self.pairs[JAVA[java], BED[here], wet] += 1
                        self.weigh(out, None, Z.facts(java, {}), Z.known(here, told, None))
                self.results.append(out)
                yield out

    # ---------------------------------------------------------------------------------------------------- Die eigene Siedlung
    def town(self, wanted):
        """Die Entwürfe (scripts/data/town_plans.js, town_royal.js) in allen vier Drehungen gegen export/bauplaene.tar.xz."""
        plan = lambda name: self.pack.table("data/town_plans.js", name)  # noqa: E731
        digit, names, states, palette, plans = {c: i for i, c in enumerate(plan("DIGITS"))}, plan("NAMES"), plan("STATES"), plan("PALETTE"), plan("PLANS")
        royal = self.pack.table("data/town_royal.js", "ROYAL")
        with tarfile.open(BEDROCK / "export/bauplaene.tar.xz") as tar:
            export = {Path(m.name).stem: json.loads(tar.extractfile(m).read()) for m in tar if m.name.endswith(".json") and (m.name.startswith("plans/") or m.name == "royal.json")}

        def number(text, at, n):
            value = 0
            for c in text[at:at + n]:
                value = value * len(digit) + digit[c]
            return value

        def state(piece, r):
            """(Zustand wie in der Datei, Wasser, Kachel mit den Daten) eines Bausteins in der Drehung `r`"""
            name, _, flags, *more = palette[piece]
            turns = [t for t in more if isinstance(t, str)]
            inner = turns[r] if len(turns) > 1 else turns[0] if turns else ""
            pairs = {states[int(k)]: {"true": 1, "false": 0}.get(v, int(v) if re.fullmatch(r"-?\d+", v) else v) for k, v in (q.split("=") for q in inner.split(",") if q)}
            special = next((m["s"] for m in more if isinstance(m, dict) and "s" in m), None)
            return key(names[name], pairs), "w" in flags and names[name] != "minecraft:water", special

        def cells(plan):
            x0, y0, z0, x1, _, z1 = plan["box"]
            sx, sz = x1 - x0 + 1, z1 - z0 + 1
            for i in range(0, len(plan["b"]), 5):
                cell = number(plan["b"], i, 3)
                yield (x0 + cell % sx, y0 + cell // (sx * sz), z0 + cell // sx % sz), number(plan["b"], i + 3, 2)

        def great():
            for px, pz, _, _, packed, *_ in royal["parts"]:
                for i in range(0, len(packed), 6):
                    cell, length, piece = number(packed, i, 3), number(packed, i + 3, 1) + 1, number(packed, i + 4, 2)
                    y, rest = divmod(cell, 48 * 48)
                    for k in range(length):
                        yield (px + rest % 48 - 16 + k, y + royal["box"][1], pz + rest // 48 - 16), piece
        jobs = [(f"{kind}_{p['n']}", cells(p), (0, 1, 2, 3)) for kind, list_ in sorted(plans.items()) for p in list_] + [("royal", great(), (0, 1, 2, 3))]
        for name, here, turns in jobs:
            if wanted and not any(fnmatch.fnmatch(f"siedlung/{name}", w) for w in wanted):
                continue
            data, here = export.pop(name), dict(here)
            rows = np.array(data["blocks"], np.int64).reshape(-1, 4).tolist() if "blocks" in data else [
                (x + k, y, z, p) for x, y, z, p, n in (map(int, run.split()) for run in data["runs"].split(",")) for k in range(n)]
            there = {(x, y, z): p for x, y, z, p in rows}
            for r in turns:
                out, seen = Result(f"siedlung/{name}/{r}"), {}
                for at in there.keys() | here.keys():
                    pair = there.get(at), here.get(at)
                    if pair not in seen:
                        if None in pair:
                            seen[pair] = [("Block", pair[0] and data["palette"][pair[0]]["states"][r], pair[1])]
                        else:
                            seen[pair] = self.brick(data["palette"][pair[0]]["states"], r, *state(pair[1], r))
                    if seen[pair]:
                        out.count += 1
                        out.odd.append((at, *seen[pair][0]))
                    else:
                        out.same += 1
                        out.air += self.words.block(data["palette"][pair[0]]["states"][r]).name == "minecraft:air"
                self.results.append(out)
                yield out
        #: Entwürfe, die nicht mehr gebaut werden (RETIRED in kaw/town.py)
        self.retired = sorted(export)

    def brick(self, java: list, r: int, here: str, wet: bool, special) -> list:
        """Ein Baustein: derselbe Zustand, dasselbe Wasser, dieselben Daten? Und hat Java ihn so gedreht, wie man einen Block dreht?"""
        block, want = self.words.block(java[r]), java[0]
        for _ in range(r):
            want = turned(want)
        out = []
        if key(block.name, block.states) != here:
            out.append(("Zustand", key(block.name, block.states), here))
        if block.water != wet:
            out.append(("Wasser", block.water, wet))
        if parse(want) != parse(java[r]):
            out.append(("Drehung", want, java[r]))
        old, data = Z.facts(java[r], {}), None
        if special:
            tile, _, entities = self.pack.tile(self.pack.folder / f"town/{special}_{r}.mcstructure")
            data = entities.get((0, 0, 0))
            if BED.list[tile[0, 0, 0]] != here:
                out.append(("Kachel", here, BED.list[tile[0, 0, 0]]))
        has = Z.known(here, data, None)
        old.pop("doppelt", None)              # (zwei gleiche Truhen nebeneinander verbindet das Spiel selbst, sobald das Script die zweite setzt: tests/richtungen.js)
        out += [(k, old.get(k), has.get(k)) for k in {*old, *has} if not Z.alike(k, old.get(k, []) if k == "Muster" else old.get(k), has.get(k))]
        self.pairs[JAVA[java[r]], BED[here], wet] += 1
        return out


#: Steht in Java immer im Wasser, auch ohne die Eigenschaft `waterlogged`
SOAKED = {f"minecraft:{n}" for n in ("kelp", "kelp_plant", "seagrass", "tall_seagrass", "bubble_column")}


def spelling(pairs: Counter) -> list:
    """Die Gegenprobe der Übersetzung selbst: jeder Bedrock-Zustand, der im Paket vorkommt, mit einer davon unabhängigen Tabelle zurückgelesen (zustaende.py).
    [(wie viele Zellen, Java, Bedrock, [(Eigenschaft, Java, Bedrock)])] für alle, die nicht übereinstimmen"""
    wrong = []
    for (java, bed, wet), n in pairs.items():
        if java < 0 or bed < 0:
            continue
        java, bed = JAVA.list[java], BED.list[bed]
        name, p = parse(java)
        try:
            out = Z.differs(java, bed) if java.startswith("minecraft:") else Z.own(java, bed)
        except (KeyError, IndexError, ValueError, TypeError) as error:
            out = [("unlesbar", type(error).__name__, str(error))]
        soaked = p.get("waterlogged") == "true" or name in SOAKED
        if soaked != wet:
            out.append(("Wasser", soaked, wet))
        if out:
            wrong.append((n, java, bed, out))
    return sorted(wrong, reverse=True, key=lambda e: e[0])


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("paket", type=Path)
    parser.add_argument("muster", nargs="*")
    parser.add_argument("--was", default="bauwerke,kampfwelten,generator,siedlung,dungeon,gewaechse")
    parser.add_argument("--json", type=Path, help="je Vorlage eine Zeile")
    parser.add_argument("--zeige", type=int, default=6, help="so viele unerklärte Zellen und Angaben je Bauwerk")
    args = parser.parse_args()
    compare = Compare(args.paket)
    jobs = {"bauwerke": compare.sites, "kampfwelten": compare.arenas, "generator": compare.generator, "siedlung": compare.town, "dungeon": compare.dungeon, "gewaechse": compare.growth}
    log, bad = args.json.open("w", encoding="utf-8") if args.json else None, 0
    for what in args.was.split(","):
        total, rules, reasons = Counter(), Counter(), Counter()
        for r in jobs[what](args.muster):
            total.update({"Vorlagen": 1, "gleich": r.same, "Luft": r.air, "gewollt": sum(r.meant.values()), "unerklärt": r.count, "rein": not r.meant and not r.count})
            total.update({f"D {k}": v for k, v in r.data.items()})
            rules.update(r.meant)
            reasons.update(r.known)
            if r.count or r.wrong or args.muster:
                print(r.line)
                for at, java, here, wanted in r.odd[:args.zeige]:
                    print("    ", at, java, "->", here, "statt", wanted)
                for at, fact, java, here in r.wrong[:args.zeige]:
                    print("    ", at, fact, "in Java", java, "hier", here)
            if log:
                log.write(json.dumps({"name": r.name, "same": r.same, "air": r.air, "meant": r.meant, "odd": r.count, "cells": r.odd[:60], "data": r.data, "known": r.known, "wrong": r.wrong[:60]},
                                     ensure_ascii=False, default=str) + "\n")
        bad += total["unerklärt"] + total["D unerklärt"]
        print(f"{what}: {total['Vorlagen']} Vorlagen, davon {total['rein']} Zelle für Zelle wie in Java; {total['gleich']} Zellen gleich ({total['Luft']} Luft), {total['gewollt']} gewollt, "
              f"{total['unerklärt']} unerklärt; Daten: {total['D gleich']} gleich, {total['D gewollt']} gewollt, {total['D unerklärt']} unerklärt"
              + (f"; {total['D Treppenecken von Hand']} Treppenecken von Hand" if total["D Treppenecken von Hand"] else ""))
        for title, counted in (("Zellen", rules), ("Daten", reasons)):
            if counted:
                print(f"    gewollte {title}:", ", ".join(f"{k} {v}" for k, v in counted.most_common()))
        if what == "gewaechse":
            print("    ohne Muster in Java (hier gezeichnet):", ", ".join(f"{k} {v}" for k, v in sorted(compare.drawn.items())))
    wrong = spelling(compare.pairs)
    print(f"Zustände: {len(compare.pairs)} Übersetzungen in {sum(compare.pairs.values())} Zellen zurückgelesen, {len(wrong)} stimmen nicht überein")
    for n, java, bed, out in wrong[:30]:
        print("    ", n, "Zellen", java, "->", bed, ", ".join(f"{k}: Java {a}, hier {b}" for k, a, b in out))
    print("Angaben, die stimmen:", ", ".join(f"{k} {v}" for k, v in compare.told_right.most_common()))
    return 1 if bad or wrong else 0


if __name__ == "__main__":
    sys.exit(main())

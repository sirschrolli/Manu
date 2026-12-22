"""Bauwerke: aus dem Export der Java-Mod (`export/bauwerke.tar.xz`, geschrieben von `gametest/BedrockStructures.java`) werden Kacheln
(`bp/structures/kaw/…mcstructure`) und ein Verzeichnis für die Scripts (`bp/scripts/world/generated/sites.js`).

Höhen: In jedem Bauwerk ist y = 0 die erste freie Schicht über dem Grund (Land, Meeresspiegel, Lavameer, Meeresboden – je nach `ground`); bei
Bauwerken im Fels (`rock`) liegt die Erdoberfläche bei y = 30. Was der Baumeister in Java nicht angefasst hat, steht als −1 in der Kachel und
lässt das Gelände stehen. Wesen stehen nie in den Kacheln, sondern als Liste `[Kennung, x, y, z, Anlass, Einzelheiten]`; `places.js` setzt sie,
wenn ein Spieler das Bauwerk zum ersten Mal betritt."""
from __future__ import annotations

import io
import json
import os
import re
import tarfile
from pathlib import Path

import numpy as np

from .common import BEDROCK, MOD
from .mcstructure import BLOCK_VERSION, Structure, byte, short
from .vanillastates import Block, entity, parse, translate

ARCHIVE = BEDROCK / "export/bauwerke.tar.xz"
#: Gewächse und Felsen der Weltgenerierung, je Datei unter worldgen/feature sechs Spielarten: `feature/<Pfad>_<n>`. Der Anker `origin` ist die
#: erste freie Schicht über dem Boden; was tiefer liegt, steckt darin. Eine fertige Kachel daraus:
#:     sample = Source(GROWTH).sample("feature/overworld/royal_meadows/grand_oaks_0"); corner, cells = sample.merged()
#:     Mason(ctx, sample).structure(corner, cells).write(ctx.bp / "structures/kaw/feature/grand_oak_0.mcstructure")
GROWTH = BEDROCK / "export/gewaechse.tar.xz"
#: Kantenlänge der Kacheln: So groß, dass es wenige Dateien bleiben, so klein, dass das Setzen ein Handy nicht anhält
TILE, TILE_HEIGHT = 32, 48
#: Wo der Exporter gebaut hat (Weltkoordinaten in den Daten der Wesen und Blockentitäten)
ORIGIN = (48008, 140, 52008)
COLORS = ("black", "red", "green", "brown", "blue", "purple", "cyan", "light_gray", "gray", "pink", "lime", "yellow", "light_blue", "magenta", "orange",
          "white")
#: Bannermuster von Minecraft (Bedrock kennt nur ihre Kürzel); unsere Wappentiere kann ein Banner dort nicht zeigen, sie werden zu ähnlichen Mustern
PATTERNS = {"border": "bo", "curly_border": "cbo", "bricks": "bri", "circle": "mc", "creeper": "cre", "cross": "cr", "diagonal_left": "ld",
            "diagonal_right": "rud", "diagonal_up_left": "lud", "diagonal_up_right": "rd", "flower": "flo", "globe": "glb", "gradient": "gra",
            "gradient_up": "gru", "half_horizontal": "hh", "half_horizontal_bottom": "hhb", "half_vertical": "vh", "half_vertical_right": "vhr",
            "mojang": "moj", "piglin": "pig", "rhombus": "mr", "skull": "sku", "small_stripes": "ss", "square_bottom_left": "bl", "square_bottom_right": "br",
            "square_top_left": "tl", "square_top_right": "tr", "straight_cross": "sc", "stripe_bottom": "bs", "stripe_center": "cs", "stripe_downleft": "dls",
            "stripe_downright": "drs", "stripe_left": "ls", "stripe_middle": "ms", "stripe_right": "rs", "stripe_top": "ts", "triangle_bottom": "bt",
            "triangle_top": "tt", "triangles_bottom": "bts", "triangles_top": "tts", "flow": "flw", "guster": "gus"}
#: Kreuze zeigt die Mod nirgends – auch nicht, wo ein Muster von Minecraft eins wäre
NO_CROSS = {"cr", "sc"}
EMBLEM = "mr"
#: Kennungen der Blockentitäten von Bedrock
ENTITY_IDS = {"chest": "Chest", "trapped_chest": "Chest", "barrel": "Barrel", "dispenser": "Dispenser", "dropper": "Dropper", "hopper": "Hopper",
              "decorated_pot": "DecoratedPot"}


#: Beutetabellen von Minecraft, die in Bedrock anders heißen
VANILLA_LOOT = {"chests/jungle_temple_dispenser": "chests/dispenser_trap", "archaeology/ocean_ruin_warm": "entities/warm_ocean_ruins_brushable_block",
                "archaeology/ocean_ruin_cold": "entities/cold_ocean_ruins_brushable_block", "archaeology/desert_pyramid":
                "entities/desert_pyramid_brushable_block", "archaeology/desert_well": "entities/desert_well_brushable_block",
                "archaeology/trail_ruins_common": "entities/trail_ruins_brushable_block_common",
                "archaeology/trail_ruins_rare": "entities/trail_ruins_brushable_block_rare"}


def loot_path(java: str) -> str:
    """„kingdomsatwar:chests/crypt“ -> `loot_tables/chests/crypt.json`: Die Tabellen heißen wie in Java (Absprache mit den Gegenständen)."""
    space, _, path = java.partition(":")
    if space == "minecraft":
        path = VANILLA_LOOT.get(path, path)
    return f"loot_tables/{path}.json"


# ---------------------------------------------------------------------------------------------------------------- Lesen
class Source:
    """Die Muster des Exports: aus dem Archiv (Bauwerke oder GROWTH, die Gewächse und Felsen) oder aus einem Ordner; zum Entwickeln nennt
    KAW_BAUWERKE einen Ordner für die Bauwerke."""

    def __init__(self, where: Path | None = None):
        where = Path(where or os.environ.get("KAW_BAUWERKE") or ARCHIVE)
        self.files = {}
        if where.is_dir():
            self.files = {f.relative_to(where).as_posix(): f.read_bytes for f in sorted(where.rglob("*")) if f.suffix in (".json", ".bin")}
        elif where.is_file():
            with tarfile.open(where) as tar:
                for member in tar:
                    if member.isfile():
                        data = tar.extractfile(member).read()
                        self.files[member.name.removeprefix("./")] = lambda data=data: data

    def names(self):
        return sorted(n[:-5] for n in self.files if n.endswith(".json"))

    def __contains__(self, name):
        return name + ".json" in self.files

    def sample(self, name) -> "Sample":
        return Sample(name, json.load(io.TextIOWrapper(io.BytesIO(self.files[name + ".json"]()), "utf-8")), self.files[name + ".bin"]())


def _numbers(raw: bytes) -> np.ndarray:
    """Zahlen veränderlicher Länge (sieben Bit je Byte, das höchste Bit: es geht weiter)."""
    a = np.frombuffer(raw, np.uint8)
    ends = np.flatnonzero(a < 128)
    starts = np.concatenate(([0], ends[:-1] + 1))
    length = ends - starts + 1
    values = np.zeros(len(ends), np.int64)
    for k in range(int(length.max(initial=0))):
        use = length > k
        values[use] |= (a[starts[use] + k].astype(np.int64) & 127) << (7 * k)
    return values


class Sample:
    """Ein Muster: `parts` = Liste (Name, Angaben, Ursprung des Kastens, Feld [x, y, z] mit Nummern der Palette, −1 = nicht angefasst)."""

    def __init__(self, name: str, data: dict, raw: bytes):
        self.name, self.data, self.info = name, data, data["info"]
        self.ground, self.world = data["ground"], data["world"]
        pairs = _numbers(raw)
        ids, runs = pairs[0::2], pairs[1::2]
        ends = np.cumsum(runs)
        self.parts, first, done = [], 0, 0
        for part in data["parts"]:
            if "box" not in part:
                self.parts.append((part["name"], part["info"], None, None))
                continue
            x0, y0, z0, x1, y1, z1 = part["box"]
            shape = (x1 - x0 + 1, z1 - z0 + 1, y1 - y0 + 1)
            size = shape[0] * shape[1] * shape[2]
            last = int(np.searchsorted(ends, done + size)) + 1
            cells = np.repeat(ids[first:last] - 1, runs[first:last]).astype(np.int32)
            self.parts.append((part["name"], part["info"], (x0, y0, z0), cells.reshape(shape).transpose(0, 2, 1)))
            first, done = last, done + size
        self.frames()

    def frames(self):
        """Rahmen sind in Java Wesen, in Bedrock Blöcke: Sie kommen als „minecraft:frame[facing=…]“ samt Inhalt ins Feld."""
        for e in self.data["entities"]:
            if e["id"] not in ("minecraft:item_frame", "minecraft:glow_item_frame") or self.parts[e["part"]][3] is None:
                continue
            _, _, origin, cells = self.parts[e["part"]]
            at = [int(v - o) for v, o in zip(e["nbt"]["block_pos"], ORIGIN)]
            cell = tuple(a - o for a, o in zip(at, origin))
            if not all(0 <= c < n for c, n in zip(cell, cells.shape)):
                continue
            state = f"minecraft:frame[facing={('down', 'up', 'north', 'south', 'west', 'east')[e['nbt']['Facing']]}]"
            if state not in self.data["palette"]:
                self.data["palette"].append(state)
            cells[cell] = self.data["palette"].index(state)
            self.data["block_entities"].append({"part": e["part"], "pos": at, "nbt": {"id": "minecraft:frame", "Item": e["nbt"].get("Item"),
                                                                                       "ItemRotation": e["nbt"].get("ItemRotation", 0)}})

    def merged(self):
        """Alle Bauteile in einem Feld."""
        boxes = [(o, a) for _, _, o, a in self.parts if a is not None]
        low = np.min([o for o, _ in boxes], axis=0)
        high = np.max([np.add(o, a.shape) for o, a in boxes], axis=0)
        cells = np.full(high - low, -1, np.int32)
        for o, a in boxes:
            x, y, z = np.subtract(o, low)
            view = cells[x:x + a.shape[0], y:y + a.shape[1], z:z + a.shape[2]]
            np.copyto(view, a, where=a >= 0)
        return tuple(int(v) for v in low), cells


# ---------------------------------------------------------------------------------------------------------------- Blockentitäten
def _color(name: str) -> int:
    return COLORS.index(name)


def _banner(block: Block, nbt: dict | None) -> dict:
    data = dict(block.entity)
    patterns = []
    for layer in (nbt or {}).get("patterns", []):
        pattern = layer["pattern"] if isinstance(layer["pattern"], str) else "kingdomsatwar:emblem"
        space, _, short_name = pattern.partition(":")
        code = PATTERNS.get(short_name, EMBLEM) if space == "minecraft" else EMBLEM
        if code not in NO_CROSS:
            patterns.append({"Color": _color(layer["color"]), "Pattern": code})
    if patterns:
        data["Patterns"] = patterns
    return data


def _plant(plant: Block) -> dict:
    return {"name": plant.name, "states": {k: byte(v) if isinstance(v, bool) else v for k, v in plant.states.items()}, "version": BLOCK_VERSION}


def block_entity(java: str, block: Block, nbt: dict | None, seed: int) -> dict | None:
    """Die Daten einer Blockentität für die Kachel; None: Das Spiel legt beim Setzen selbst eine an."""
    data = {k: v for k, v in (block.entity or {}).items()}
    kind = data.get("id")
    if kind == "Banner":
        return _banner(block, nbt)
    if kind == "Bed":
        return {"id": "Bed", "color": byte(data["color"][1]), "isMovable": byte(1)}
    if kind == "Skull":
        return {"id": "Skull", "SkullType": byte(data["SkullType"][1]), "Rotation": float(data["Rotation"]), "MouthMoving": byte(0), "MouthTickCount": 0}
    if kind == "FlowerPot":
        return {"id": "FlowerPot", **({"PlantBlock": _plant(data["PlantBlock"])} if "PlantBlock" in data else {})}
    if kind in ("Sign", "HangingSign", "Cauldron") or nbt is None:
        return None
    name = java.partition("[")[0].removeprefix("minecraft:")
    if name == "frame":
        item = nbt.get("Item") or {}
        return {"id": "ItemFrame", "isMovable": byte(1), "ItemDropChance": 1.0, "ItemRotation": float(nbt["ItemRotation"] * 45),
                **({"Item": {"Name": item["id"], "Count": byte(1), "Damage": short(0), "WasPickedUp": byte(0)}} if item else {})}
    if name in ("suspicious_sand", "suspicious_gravel"):
        return {"id": "BrushableBlock", "type": "minecraft:" + name, "brush_count": 0, "brush_direction": byte(6),
                "LootTable": loot_path(nbt["LootTable"]), "LootTableSeed": 0} if "LootTable" in nbt else None
    if name == "spawner":
        spawned = nbt.get("SpawnData", {}).get("entity", {}).get("id")
        if not spawned:
            return None
        return {"id": "MobSpawner", "EntityIdentifier": entity(spawned), "Delay": short(20), "MinSpawnDelay": short(nbt.get("MinSpawnDelay", 200)),
                "MaxSpawnDelay": short(nbt.get("MaxSpawnDelay", 800)), "SpawnCount": short(nbt.get("SpawnCount", 4)),
                "MaxNearbyEntities": short(nbt.get("MaxNearbyEntities", 6)), "RequiredPlayerRange": short(nbt.get("RequiredPlayerRange", 16)),
                "SpawnRange": short(nbt.get("SpawnRange", 4)), "DisplayEntityWidth": 0.6, "DisplayEntityHeight": 1.8, "DisplayEntityScale": 1.0}
    if "LootTable" in nbt and name in ENTITY_IDS:
        # (der Samen 0 heißt: jedes Mal neu gewürfelt)
        return {"id": ENTITY_IDS[name], "LootTable": loot_path(nbt["LootTable"]), "LootTableSeed": 0, "isMovable": byte(1),
                **({"sherds": ["minecraft:brick"] * 4} if name == "decorated_pot" else {"Findable": byte(0)})}
    return None


def _line(text):
    """Eine Zeile eines Schilds: Text oder Schlüssel (samt Werten)."""
    if isinstance(text, str):
        return text
    if "translate" in text:
        return {"translate": text["translate"], **({"with": {"rawtext": [_raw(w) for w in text["with"]]}} if text.get("with") else {})}
    return text.get("text", "")


def _raw(value):
    line = _line(value)
    return line if isinstance(line, dict) else {"text": line}


# ---------------------------------------------------------------------------------------------------------------- Wesen
#: Bosse und andere, die schlafend oder wartend an ihrem Platz stehen
BOSSES = {"cyclops", "basilisk", "necromancer", "thorn_queen", "gorrak", "troll_father", "rune_warden", "brood_mother", "crypt_king", "minotaur",
          "chain_lord", "ghost_captain", "chorus_warden", "fire_mage", "ice_mage", "lightning_mage", "nature_mage", "earth_mage", "water_mage",
          "elder_guardian", "pirate_captain"}
GUARDS = {"archer", "swordsman", "realm_archer", "realm_footman", "realm_crossbowman", "realm_knight", "realm_captain", "umbrer_guard"}


def occasion(kind: str, nbt: dict) -> str:
    """Wozu das Wesen da ist: „beruf:baker“, „wache“, „boss“ oder „bewohner“."""
    if nbt.get("Profession"):
        return "beruf:" + str(nbt["Profession"]).split(":")[-1].lower()
    return "boss" if kind in BOSSES else "wache" if kind in GUARDS else "bewohner"


def _near(value):
    """Ein Ort aus den Daten eines Wesens (Weltkoordinaten des Exporters) in Bauwerkskoordinaten."""
    if isinstance(value, dict):
        value = value.get("pos")
    if isinstance(value, list) and len(value) == 3 and all(isinstance(v, (int, float)) for v in value) and abs(value[0] - ORIGIN[0]) < 2000:
        return [int(v - o) for v, o in zip(value, ORIGIN)]
    return None


def person(entry: dict) -> list:
    nbt = entry.get("nbt", {})
    kind = entry["id"].split(":")[-1]
    details = {"yaw": entry["yaw"]} if entry.get("yaw") else {}
    if kind.endswith(("_boat", "_minecart")):
        if nbt.get("LootTable"):
            details["loot"] = loot_path(nbt["LootTable"]).removeprefix("loot_tables/").removesuffix(".json")
        return ["minecraft:boat" if kind.endswith("_boat") else entry["id"], *entry["pos"], "fahrzeug", details]
    for key, name in (("Bed", "bed"), ("Work", "work"), ("FrontDoor", "door"), ("Home", "home"), ("home_pos", "home")):
        at = _near(nbt.get(key))
        if at and name not in details:
            details[name] = at
    if "PostX" in nbt:
        details["home"] = [nbt["PostX"] - ORIGIN[0], nbt["PostY"] - ORIGIN[1], nbt["PostZ"] - ORIGIN[2]]
    for key, name in (("Variant", "variant"), ("Post", "post"), ("CallsSentinel", "sentinel"), ("Realm", "realm")):
        if nbt.get(key):
            details[name] = nbt[key]
    x, y, z = entry["pos"]
    return [entity(entry["id"]), x, y, z, occasion(kind, nbt)] + ([details] if details else [])


# ---------------------------------------------------------------------------------------------------------------- Kacheln
class Mason:
    """Übersetzt die Palette eines Musters und schneidet fertige Felder in Kacheln."""

    def __init__(self, ctx, sample: Sample):
        self.ctx, self.sample = ctx, sample
        self.java = sample.data["palette"]
        self.blocks = [translate(ctx, s) for s in self.java]
        keys, self.palette = {}, []
        self.table = np.zeros(len(self.blocks) + 1, np.int32)
        for i, block in enumerate(self.blocks):
            if block.key not in keys:
                keys[block.key] = len(self.palette)
                self.palette.append(block.key)
            self.table[i] = keys[block.key]
        self.table[-1] = -1
        self.wet = np.array([b.water for b in self.blocks] + [False])
        #: Blöcke, die auch ohne Eintrag im Export Daten brauchen (Betten, Banner, Köpfe, Töpfe)
        self.needy = np.array([b.entity is not None for b in self.blocks] + [False])
        self.data = {tuple(e["pos"]): e["nbt"] for e in sample.data["block_entities"]}

    def structure(self, origin, cells) -> Structure:
        entities = {}
        for x, y, z in np.argwhere(self.needy[cells]):
            i = cells[x, y, z]
            at = (int(x) + origin[0], int(y) + origin[1], int(z) + origin[2])
            found = block_entity(self.java[i], self.blocks[i], self.data.get(at), 0)
            if found:
                entities[int(x), int(y), int(z)] = found
        for at, nbt in self.data.items():
            x, y, z = (a - o for a, o in zip(at, origin))
            if (x, y, z) in entities or not (0 <= x < cells.shape[0] and 0 <= y < cells.shape[1] and 0 <= z < cells.shape[2]) or cells[x, y, z] < 0:
                continue
            i = cells[x, y, z]
            found = block_entity(self.java[i], self.blocks[i], nbt, 0)
            if found:
                entities[x, y, z] = found
        return Structure(self.table[cells], self.palette, self.wet[cells], entities)

    def marks(self, origin, cells):
        """Was Scripts finden müssen: Schilder (samt Text), Bücher auf Pulten und die Blöcke der Mod, die etwas tun."""
        signs, books, marks = [], [], []
        own = np.array([s.startswith(MOD + ":") and self.ctx.blocks[s.partition("[")[0]]["block_entity"] or s.partition("[")[0] in GATES for s in self.java]
                       + [False])
        for x, y, z in np.argwhere(own[cells]):
            name, props = parse(self.java[cells[x, y, z]])
            if props.get("half") == "upper":
                continue
            marks.append([name.split(":")[1], int(x) + origin[0], int(y) + origin[1], int(z) + origin[2]])
        for at, nbt in self.data.items():
            x, y, z = (a - o for a, o in zip(at, origin))
            if not (0 <= x < cells.shape[0] and 0 <= y < cells.shape[1] and 0 <= z < cells.shape[2]) or cells[x, y, z] < 0:
                continue
            if "front_text" in nbt:
                sides = [[_line(t) for t in nbt[side]["messages"]] for side in ("front_text", "back_text")]
                if any(any(s) for s in sides):
                    signs.append([*at, sides[0], *([sides[1]] if any(sides[1]) else [])])
            if "Book" in nbt:
                content = next(iter(v for k, v in nbt["Book"].get("components", {}).items() if k.endswith("written_book_content")), None)
                if content:
                    title = content.get("title")
                    books.append([*at, {"title": title.get("raw") if isinstance(title, dict) else title, "author": content.get("author"),
                                        "pages": [_raw(p.get("raw", p)) for p in content.get("pages", [])]}])
        return signs, books, marks


#: Tore zwischen den Welten (auch ohne eigene Daten ein Anker)
GATES = {f"{MOD}:{n}" for n in ("dungeon_gate", "dungeon_exit", "void_rift", "abyss_rift", "fae_portal", "tide_gate", "ancient_mirror", "return_mirror", "tilt",
                                "wishing_well", "sacrifice_altar", "seal_plate", "seal_socket", "golden_idol", "temple_door", "symbol_stone")}


def tiles(structure: Structure):
    """Schneidet in Kacheln, jede knapp um ihren Inhalt; gibt (Ecke, Kachel) zurück."""
    sx, sy, sz = structure.size
    used = structure.blocks >= 0
    for x in range(0, sx, TILE):
        for z in range(0, sz, TILE):
            for y in range(0, sy, TILE_HEIGHT):
                part = used[x:x + TILE, y:y + TILE_HEIGHT, z:z + TILE]
                if not part.any():
                    continue
                lo, hi = [], []
                for axis in range(3):
                    hit = np.flatnonzero(part.any(axis=tuple(a for a in range(3) if a != axis)))
                    lo.append(int(hit[0]))
                    hi.append(int(hit[-1]) + 1)
                corner = (x + lo[0], y + lo[1], z + lo[2])
                yield corner, structure.cut(*corner, x + hi[0], y + hi[1], z + hi[2])


def rows(cells, origin, low=-1, high=4) -> list:
    """Der Bauplatz: je Reihe (z) von wo bis wo das Bauwerk nahe dem Boden reicht; `[z der ersten Reihe, x0, x1, x0, x1, …]`."""
    a, b = max(0, low - origin[1]), min(cells.shape[1], high - origin[1] + 1)
    if a >= b:
        return []
    hit = (cells[:, a:b, :] >= 0).any(axis=1)
    zs = np.flatnonzero(hit.any(axis=0))
    if not len(zs):
        return []
    out = [int(zs[0]) + origin[2]]
    for z in range(int(zs[0]), int(zs[-1]) + 1):
        xs = np.flatnonzero(hit[:, z])
        out += [int(xs[0]) + origin[0], int(xs[-1]) + origin[0]] if len(xs) else [1, 0]
    return out


# ---------------------------------------------------------------------------------------------------------------- Umwandeln
def slug(name: str) -> str:
    return re.sub(r"[^a-z0-9_/]", "_", name.lower())


class Builder:
    def __init__(self, ctx):
        self.ctx, self.files, self.bytes, self.unknown = ctx, 0, 0, set()

    def tiles(self, name: str, origin, structure: Structure) -> list:
        """Schreibt die Kacheln eines Bauwerks und gibt ihre Ecken zurück (die Dateien heißen `name_0`, `name_1` …)."""
        corners = []
        for i, (corner, tile) in enumerate(tiles(structure)):
            self.bytes += tile.write(self.ctx.bp / "structures/kaw" / f"{name}_{i}.mcstructure")
            self.files += 1
            corners.append([c + o for c, o in zip(corner, origin)])
        return corners

    def single(self, name: str, sample: Sample) -> dict:
        """Ein Bauwerk aus einem Stück."""
        mason = Mason(self.ctx, sample)
        origin, cells = sample.merged()
        entry = {"name": name, "box": [*origin, *(o + s - 1 for o, s in zip(origin, cells.shape))]}
        entry["tiles"] = self.tiles(name, origin, mason.structure(origin, cells))
        if sample.ground in ("land", "coast", "edge", "rock"):
            entry["rows"] = rows(cells, origin, *((-1, 4) if sample.ground != "rock" else (29, 34)))
        self.details(entry, sample, mason, origin, cells)
        return entry

    def details(self, entry, sample, mason, origin, cells, part=None):
        signs, books, marks = mason.marks(origin, cells)
        people = [person(e) for e in sample.data["entities"] if (part is None or e["part"] == part) and e["id"] not in NOT_PEOPLE]
        for key, value in (("signs", signs), ("books", books), ("marks", marks), ("people", people)):
            if value:
                entry[key] = value
        info = sample.info
        for key in ("anchors", "posts"):
            if part is None and info.get(key):
                entry[key] = info[key]

    def village(self, name: str, sample: Sample) -> dict:
        """Ein Dorf: Jedes Haus steht für sich und findet auf Bedrock seine eigene Höhe; Wege legen sich Säule für Säule aufs Gelände."""
        mason = Mason(self.ctx, sample)
        parts = []
        for i, (kind, info, origin, cells) in enumerate(sample.parts):
            if cells is None:
                continue
            what = info.get("kind", "building")
            entry = {"kind": info.get("building", what), "box": [*origin, *(o + s - 1 for o, s in zip(origin, cells.shape))]}
            if what == "building":
                entry["floor"] = info["origin"][1]
            entry["tiles"] = self.tiles(f"{name}/{i}", origin, mason.structure(origin, cells))
            entry["rows"] = rows(cells, origin, info["origin"][1] - 1 if what == "building" else -1, (info["origin"][1] if what == "building" else 0) + 4)
            self.details(entry, sample, mason, origin, cells, i)
            parts.append(entry)
        first = sample.parts[0][1]
        return {"name": name, "layout": sample.info["layout"], "village": first.get("village"), "trade": first.get("trade"), "parts": parts}


#: Im Export Wesen, auf Bedrock Blöcke (Rahmen setzt Sample.frames)
NOT_PEOPLE = {"minecraft:item_frame", "minecraft:glow_item_frame", "minecraft:painting"}


def run(ctx) -> None:
    source = Source()
    if not source.files:
        ctx.warn("Bauwerke: kein Export (bedrock/export/bauwerke.tar.xz)")
        return
    builder = Builder(ctx)
    sites = {}
    for name in source.names():
        sample = source.sample(name)
        kind = sample.info["kind"]
        group, _, rest = name.partition("/")
        if group == "arena" or name.endswith("/zone"):
            continue        # die Kampfwelten und die Landschaft der Nester kommen eigens
        entry = sites.setdefault(kind, {"world": sample.world, "ground": sample.ground, "variants": []})
        if group == "village" and "umbrer" not in name:
            entry["variants"].append(builder.village(slug(name), sample))
        else:
            entry["variants"].append(builder.single(slug(name), sample))
        info = {k: v for k, v in sample.info.items() if k not in ("kind", "anchors", "posts", "tag")}
        entry["variants"][-1]["info"] = info
    text = json.dumps(sites, ensure_ascii=False, separators=(",", ":"))
    ctx.write("bp", "scripts/world/generated/sites.js", "// Umgewandelt aus der Java-Mod (tools/kaw/structures.py) – nicht von Hand ändern.\n"
              f"export const SITES = {text};\n")
    ctx.report(f"{len(sites)} Arten, {sum(len(s['variants']) for s in sites.values())} Spielarten, {builder.files} Kacheln, {builder.bytes / 1e6:.1f} MB")

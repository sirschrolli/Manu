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

from .common import BEDROCK, MOD, ROOT
from .loot import BORROWED, TRAP
from . import banners, puzzle, siterules
from .mcstructure import BLOCK_VERSION, Structure, byte, long, short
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
VANILLA_LOOT = {**BORROWED, "chests/jungle_temple_dispenser": TRAP, "archaeology/ocean_ruin_warm": "entities/warm_ocean_ruins_brushable_block",
                "archaeology/ocean_ruin_cold": "entities/cold_ocean_ruins_brushable_block", "archaeology/desert_pyramid":
                "entities/desert_pyramid_brushable_block", "archaeology/desert_well": "entities/desert_well_brushable_block",
                "archaeology/trail_ruins_common": "entities/trail_ruins_brushable_block_common",
                "archaeology/trail_ruins_rare": "entities/trail_ruins_brushable_block_rare"}


try:
    from . import pflege
except ImportError:
    pflege = None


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
        # die Dörfer mit Außenhöfen („hof_…“, am 24.12.2026 dazugekommen) zuletzt: In gespeicherten Welten stehen Dörfer mit der Nummer ihrer Spielart
        # (samt den Fassungen für anderen Boden, die pflege_boden.py daraus ableitet: „site/dig_site_sand/0“)
        return sorted([n[:-5] for n in self.files if n.endswith(".json")] + (pflege.extra(self) if pflege else []), key=lambda n: ("/hof_" in n, n))

    def __contains__(self, name):
        return name + ".json" in self.files or bool(pflege) and name in pflege.EXTRA and pflege.EXTRA[name] in self

    def sample(self, name) -> "Sample":
        if pflege and name in pflege.EXTRA:
            return pflege.derive(name, self.sample(pflege.EXTRA[name]))
        sample = Sample(name, json.load(io.TextIOWrapper(io.BytesIO(self.files[name + ".json"]()), "utf-8")), self.files[name + ".bin"]())
        # Verschönerungen (tools/kaw/pflege.py): Hier kommen alle vorbei, Kacheln wie ganze Vorlagen
        return settled(pflege.improve(sample) if pflege else sample)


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
        self.parts = [(n, i, *((o, None) if c is None else stood(self.data["palette"], *bedded(self.data["palette"], o, repair(self.data["palette"], self.sea(o, c)))))) for n, i, o, c in self.parts]

    def sea(self, origin, cells) -> np.ndarray:
        """Meerwasser bleibt, wie es ist (−1): Wasser zu setzen ist auf Bedrock teuer – jeder Block kommt in eine Warteschlange, und die wird mit
        ihrer Länge immer langsamer (eine Kachel voll Wasser hielt den Server vier Sekunden an)."""
        depth = self.data.get("depth") or (38 if self.ground == "seabed" else 24)
        low, high = {"seabed": (0, depth), "water": (-depth, 0), "coast": (-6, 0), "lava": (-6, 0)}.get(self.ground, (0, 0))
        wet = [i for i, state in enumerate(self.data["palette"]) if state in ("minecraft:water[level=0]", "minecraft:lava[level=0]")]
        a, b = max(0, low - origin[1]), min(cells.shape[1], high - origin[1])
        if a >= b or not wet:
            return cells
        out = cells.copy()
        out[:, a:b][np.isin(out[:, a:b], wet)] = -1
        return out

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


#: Schriftfarbe eines Schilds -> der Farbwert, den Bedrock dafür aufhebt (gemessen mit `getTextDyeColor`)
INK = {"black": 0x000000, "white": 0xF0F0F0, "red": 0xB02E26}


def _sign(kind: str, nbt: dict | None) -> dict | None:
    """Farbe, Leuchten und Wachs eines Schilds: die weiße oder blutrote Leuchtschrift über jedem Dorftor. Die Worte schreibt das Script darauf (world/build.js label), denn nur so
    liest sie jeder in seiner Sprache; Farbe und Wachs bleiben dabei."""
    sides = [(nbt or {}).get(side, {}) for side in ("front_text", "back_text")]
    if not (nbt or {}).get("is_waxed") and not any(side.get("has_glowing_text") or side.get("color", "black") != "black" for side in sides):
        return None
    front, back = ({"FilteredText": "", "HideGlowOutline": byte(0), "IgnoreLighting": byte(bool(side.get("has_glowing_text"))), "PersistFormatting": byte(1),
                    "SignTextColor": INK[side.get("color", "black")] - (1 << 24), "Text": "", "TextOwner": ""} for side in sides)
    return {"id": kind, "isMovable": byte(1), "FrontText": front, "BackText": back, "IsWaxed": byte(bool(nbt.get("is_waxed"))), "LockedForEditingBy": long(-1)}


def beside(java: str) -> tuple | None:
    """Hälfte einer Doppeltruhe: (Schritt nach x, Schritt nach z zur anderen Hälfte, ob sie selbst im Fenster zuerst kommt); None: Die Truhe steht allein. Die linke Hälfte hat die rechte im
    Uhrzeigersinn neben ihrer Blickrichtung (ChestBlock.getConnectedDirection), und die rechte kommt zuerst."""
    name, p = parse(java)
    if not name.endswith("chest") or p.get("type") not in ("left", "right"):
        return None
    x, z = WAYS[p["facing"]]
    return (-z, x, False) if p["type"] == "left" else (z, -x, True)


def block_entity(java: str, block: Block, nbt: dict | None, seed: int) -> dict | None:
    """Die Daten einer Blockentität für die Kachel; None: Das Spiel legt beim Setzen selbst eine an."""
    data = {k: v for k, v in (block.entity or {}).items()}
    kind = data.get("id")
    if other := beside(java):
        # (ohne das griffe eine Hälfte mit Beute nicht nach der anderen und eine leere nach der falschen: Aus vier Truhen in einer Reihe wurden eine einzelne, ein Paar, eine einzelne)
        return {"id": "Chest", "isMovable": byte(1), "Findable": byte(0), "pair": other, **({"LootTable": loot_path(nbt["LootTable"]), "LootTableSeed": 0} if "LootTable" in (nbt or {}) else {})}
    if kind in ("Sign", "HangingSign"):
        return _sign(kind, nbt)
    if kind == "CopperGolemStatue":
        return {"id": kind, "isMovable": byte(1), "Pose": data["Pose"]}
    if kind == "Lectern":
        # In den Bibliotheken der Dungeons liegt ein leeres Buch aufgeschlagen. Steht etwas darin (Tagebuch, Aufzeichnungen der Magier), bleibt das Pult hier leer, und scripts/events/
        # lectern.js zeigt den Text beim Antippen: Ob ein Gerät Textschlüssel in einem Buch auf dem Pult übersetzt, ist nicht geprüft.
        return None if nbt else {"id": kind, "isMovable": byte(1), "hasBook": byte(1), "page": 0, "totalPages": 1,
                                 "book": {"Name": "minecraft:writable_book", "Count": byte(1), "Damage": short(0), "WasPickedUp": byte(0)}}
    if kind == "Banner":
        return _banner(block, nbt)
    if kind == "Bed":
        return {"id": "Bed", "color": byte(data["color"][1]), "isMovable": byte(1)}
    if kind == "Skull":
        return {"id": "Skull", "SkullType": byte(data["SkullType"][1]), "Rotation": float(data["Rotation"]), "MouthMoving": byte(0), "MouthTickCount": 0}
    if kind == "FlowerPot":
        return {"id": "FlowerPot", **({"PlantBlock": _plant(data["PlantBlock"])} if "PlantBlock" in data else {})}
    if kind == "Cauldron" or nbt is None:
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
    if name == "trial_spawner":
        return trial_spawner(nbt)
    if name == "vault":
        return vault(nbt)
    if "LootTable" in nbt and name in ENTITY_IDS:
        # (der Samen 0 heißt: jedes Mal neu gewürfelt)
        return {"id": ENTITY_IDS[name], "LootTable": loot_path(nbt["LootTable"]), "LootTableSeed": 0, "isMovable": byte(1),
                **({"sherds": ["minecraft:brick"] * 4} if name == "decorated_pot" else {"Findable": byte(0)})}
    return None


#: Prüfungsspawner: Art im Namen der Java-Einstellung -> Wesen (in spitzen Klammern das Ereignis, mit dem es erscheint: ein kleiner Zombie)
TRIALS = {"poison_skeleton": "bogged", "baby_zombie": "zombie<minecraft:as_baby>"}


def trial_spawner(nbt: dict) -> dict:
    """In Java nennt der Block nur seine Einstellung („trial_chamber/slow_ranged/stray/normal“); in Bedrock trägt er sie selbst."""
    _, *group, kind, _ = nbt["normal_config"].split("/")
    mob, slow, breeze = entity("minecraft:" + TRIALS.get(kind, kind)), "slow_ranged" in group, kind == "breeze"
    pace = {"simultaneous_mobs": 4.0 if slow else 1.0 if breeze else 3.0, "simultaneous_mobs_added_per_player": 2.0 if slow else 0.5,
            "ticks_between_spawn": 160 if slow else 20, "total_mobs": 2.0 if breeze else 6.0, "total_mobs_added_per_player": 1.0 if breeze else 2.0, "spawn_range": 4,
            "target_cooldown_length": 36000, "spawn_potentials": [{"TypeId": mob, "Weight": 1}]}
    eject = lambda path, consumables, key: [{"data": f"loot_tables/spawners/{path}/consumables.json", "weight": consumables},  # noqa: E731
                                            {"data": f"loot_tables/spawners/{path}/key.json", "weight": key}]
    return {"id": "TrialSpawner", "isMovable": byte(1), "required_player_range": 14, "normal_config": {**pace, "loot_tables_to_eject": eject("trial_chamber", 1, 1)},
            "ominous_config": {**pace, **({"simultaneous_mobs": 2.0, "total_mobs": 4.0} if breeze else {}), "loot_tables_to_eject": eject("ominous/trial_chamber", 7, 3),
                               "items_to_drop_when_ominous": "loot_tables/spawners/trial_chamber/items_to_drop_when_ominous.json"},
            "spawn_data": {"TypeId": mob, "Weight": 1}}


def vault(nbt: dict) -> dict:
    config = nbt.get("config", {})
    return {"id": "Vault", "isMovable": byte(1), "config": {
        "activation_range": 4.0, "deactivation_range": 4.5, "loot_table": loot_path(config.get("loot_table", "minecraft:chests/trial_chambers/reward")),
        "override_loot_table_to_display": "", "key_item": {"Name": config["key_item"]["id"], "Count": byte(1), "Damage": short(0), "WasPickedUp": byte(0)}}}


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


def _keys(value):
    """Alle Textschlüssel in Schildern und Büchern"""
    if isinstance(value, dict):
        if "translate" in value:
            yield value["translate"]
        value = value.values()
    elif not isinstance(value, (list, tuple)):
        return
    for part in value:
        yield from _keys(part)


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
    for key, name in (("Variant", "variant"), ("Post", "post"), ("CallsSentinel", "sentinel"), ("Realm", "realm"), ("profession", "job"), ("look", "look"), ("home_radius", "radius")):
        if nbt.get(key):
            details[name] = nbt[key]
    x, y, z = entry["pos"]
    return [entity(entry["id"]), x, y, z, occasion(kind, nbt)] + ([details] if details else [])


# ---------------------------------------------------------------------------------------------------------------- Kacheln
#: Was keinen Halt gibt (weder für fallenden Sand noch für etwas, das an einer Wand hängt)
LOOSE = re.compile(r"^minecraft:(?:(?:cave_|void_)?air|water|lava|fire|soul_fire|bubble_column|cobweb|ladder|vine|glow_lichen|snow|lever|tripwire|scaffolding|"
                   r"\w*(?:torch|lantern|flower|grass|fern|seagrass|kelp|kelp_plant|bush|sapling|tulip|orchid|bluet|daisy|poppy|dandelion|rose|lilac|peony|"
                   r"roots|sprouts|fungus|_mushroom|vines|vines_plant|carpet|button|pressure_plate|sign|banner|rail|candle|chain|door|gate|skull|head|coral|coral_fan|"
                   r"wall_fan|pot|bars|pane|rod|dripleaf|dripleaf_stem|bell|amethyst_bud|cluster|wire|hook|pickle|egg|litter|petals|wildflowers|crop|wheat|"
                   r"carrots|potatoes|beetroots|cane|bamboo|cactus))(?:\[|$)")
#: Woraus ein Block wird, der auf Bedrock sofort herabfiele (in Java schwebt er, bis ihn jemand anstößt)
STEADY = {"sand": "minecraft:sandstone", "red_sand": "minecraft:red_sandstone", "gravel": "minecraft:andesite"}
#: Suchrichtungen: Seite -> Schritt
SIDES = {"north": (0, 0, -1), "east": (1, 0, 0), "south": (0, 0, 1), "west": (-1, 0, 0)}
BACK = {"north": "south", "south": "north", "east": "west", "west": "east"}


def repair(java: list, cells: np.ndarray) -> np.ndarray:
    """Was Java stehen lässt, Bedrock aber abwirft, bekommt Halt: schwebender Sand und Kies, Schleifsteine ohne Wand, Töpfe ohne Boden."""
    def number(state: str) -> int:
        if state not in java:
            java.append(state)
        return java.index(state)

    def firm(x, y, z) -> bool:
        if not (0 <= x < cells.shape[0] and 0 <= y < cells.shape[1] and 0 <= z < cells.shape[2]) or cells[x, y, z] < 0:
            return True         # (das Gelände)
        return not LOOSE.match(java[cells[x, y, z]])

    def where(pattern: str):
        wanted = [i for i, state in enumerate(java) if re.match(pattern, state)]
        return np.argwhere(np.isin(cells, wanted)) if wanted else ()

    changed = cells
    for x, y, z in where(r"minecraft:(suspicious_)?(sand|red_sand|gravel)(\[|$)"):
        if y and not firm(x, y - 1, z):
            name = java[cells[x, y, z]].partition("[")[0].removeprefix("minecraft:")
            changed = cells.copy() if changed is cells else changed
            if name.startswith("suspicious_"):
                changed[x, y - 1, z] = number(STEADY[name.removeprefix("suspicious_")])
            else:
                changed[x, y, z] = number(STEADY[name])
    for x, y, z in where(r"minecraft:grindstone\[.*face=wall"):
        facing = parse(java[cells[x, y, z]])[1]["facing"]
        turns = [facing, *(f for f in SIDES if f != facing)]
        held = next((f for f in turns if firm(*(a + b for a, b in zip((x, y, z), SIDES[BACK[f]])))), None)
        if held != facing:
            changed = cells.copy() if changed is cells else changed
            changed[x, y, z] = number(f"minecraft:grindstone[face={'wall' if held else 'floor'},facing={held or facing}]")
    for x, y, z in where(r"minecraft:(flower_pot|potted_\w+)$"):
        if y and (not firm(x, y - 1, z) or java[cells[x, y - 1, z]].startswith(("minecraft:chest", "minecraft:trapped_chest", "minecraft:lectern"))):
            changed = cells.copy() if changed is cells else changed
            changed[x, y, z] = number("minecraft:air")
    return changed


def bedded(java: list, origin, cells: np.ndarray):
    """Sand und Kies, unter denen das Muster das Gelände lässt, wie es ist, bekommen eine feste Lage: Liegt dort eine Höhle oder Wasser, fiele sonst auf
    Bedrock alles hinab (in der Kampfgrube waren es über vierhundert Blöcke). Gibt Ursprung und Feld zurück, wenn nötig eine Schicht tiefer."""
    found = {}
    for i, state in enumerate(java):
        name = state.partition("[")[0].removeprefix("minecraft:").removeprefix("suspicious_")
        if name in STEADY and state.startswith("minecraft:") or name.endswith("_concrete_powder"):
            found[i] = STEADY.get(name, "minecraft:stone")
    here = np.isin(cells, list(found))
    if not here.any():
        return origin, cells
    if here[:, 0, :].any():
        cells = np.concatenate([np.full((cells.shape[0], 1, cells.shape[2]), -1, cells.dtype), cells], axis=1)
        here = np.isin(cells, list(found))
        origin = (origin[0], origin[1] - 1, origin[2])
    bare = np.zeros_like(here)
    bare[:, :-1, :] = here[:, 1:, :] & (cells[:, :-1, :] < 0)
    if bare.any():
        cells = cells.copy()
        above = np.full_like(cells, -1)
        above[:, :-1, :] = cells[:, 1:, :]
        for i, firm in found.items():
            if firm not in java:
                java.append(firm)
            cells[bare & (above == i)] = java.index(firm)
    return origin, cells


def stood(java: list, origin, cells: np.ndarray):
    """Schleifsteine hält Java auch ohne Wand „an der Wand“; auf Bedrock fielen sie ab. Wo keine Wand ist, stehen sie hier auf dem Boden."""
    for i, state in enumerate(list(java)):
        if not state.startswith("minecraft:grindstone[") or "face=wall" not in state:
            continue
        dx, _, dz = SIDES[LEFT[LEFT[parse(state)[1]["facing"]]]]
        for x, y, z in np.argwhere(cells == i):
            a, c = x + dx, z + dz
            behind = cells[a, y, c] if 0 <= a < cells.shape[0] and 0 <= c < cells.shape[2] else -1
            if behind >= 0 and java[behind] != "minecraft:air":
                continue
            floor = state.replace("face=wall", "face=floor")
            if floor not in java:
                java.append(floor)
            cells[x, y, z] = java.index(floor)
    return origin, cells


CORNERS = ("straight", "inner_left", "inner_right", "outer_left", "outer_right")
LEFT = {"north": "west", "west": "south", "south": "east", "east": "north"}
RIGHT = {b: a for a, b in LEFT.items()}


class Stairs:
    """Alle Treppen eines Felds: Stelle -> (Blickrichtung, oben oder unten, Ecke, Block)."""

    def __init__(self, java: list, cells):
        kinds = {}
        for i, state in enumerate(java):
            if "_stairs[" in state:
                name, p = parse(state)
                kinds[i] = (p["facing"], p["half"], p["shape"], name)
        self.at = {tuple(map(int, spot)): kinds[int(cells[tuple(spot)])] for spot in np.argwhere(np.isin(cells, list(kinds)))} if kinds else {}

    @staticmethod
    def step(spot, side):
        return spot[0] + SIDES[side][0], spot[1], spot[2] + SIDES[side][2]

    def natural(self, spot, at=None) -> str:
        """Welche Ecke Bedrock dieser Treppe aus ihren Nachbarn gibt. Die Regel ist die von Java (StairBlock.getStairsShape), bis auf eins: Die Treppe daneben, die eine Ecke verhindert, muss hier
        aus demselben Stoff sein (gemessen: tests/richtungen.js). In einem Dach aus Fichte und Schwarzeiche entstünden sonst Ecken, wo in Java keine sind."""
        at = at or self.at
        facing, half, _, name = at[spot]
        for side, kind in ((facing, "outer"), (BACK[facing], "inner")):
            other = at.get(self.step(spot, side))
            if other and other[1] == half and other[0] not in (facing, BACK[facing]):
                beside = at.get(self.step(spot, BACK[other[0]] if kind == "outer" else other[0]))
                if not beside or beside[0] != facing or beside[1] != half or beside[3] != name:
                    return f"{kind}_{'left' if other[0] == LEFT[facing] else 'right'}"
        return "straight"


def corners(java: list, origin, cells) -> list:
    """Treppen, deren Ecke der Baumeister von Hand gelegt hat (Kegeldächer, Türme): Beim Setzen einer Kachel rechnet das Spiel jede Ecke nach
    ihren Nachbarn neu – was davon abweicht, setzt build.js danach zurecht. `[x, y, z, Ecke, …]`, Ecke = Stelle in CORNERS. Die Nummer danach
    meint einen Stiel, der sich zu seinem Kürbis neigt: Den richtet das Spiel auf, solange der Kürbis noch nicht liegt."""
    stairs = Stairs(java, cells)
    found = [(spot, CORNERS.index(shape)) for spot, (_, _, shape, _) in stairs.at.items() if stairs.natural(spot) != shape]
    stems = [i for i, state in enumerate(java) if state.startswith(("minecraft:attached_pumpkin_stem[", "minecraft:attached_melon_stem["))]
    found += [(tuple(map(int, spot)), len(CORNERS)) for spot in np.argwhere(np.isin(cells, stems))] if stems else []
    return [n for spot, number in found for n in (*(a + o for a, o in zip(spot, origin)), number)]


def settled(sample: Sample) -> Sample:
    """Liegen zwei Ecken von Hand unmittelbar nebeneinander, bleibt keine: Setzt build.js die eine zurecht, rechnet das Spiel die andere wieder um (gemessen: 276 von 336, vor allem die Spitzen
    der Türme und Kegeldächer). Jede Ecke hat aber zwei Namen: „nach Norden, außen links“ sieht genauso aus wie „nach Westen, außen rechts“. Unter dem passenden kommt das Spiel von selbst
    darauf – vier Ecken um eine Spitze etwa, wenn jede zur nächsten blickt."""
    palette = sample.data["palette"]
    for _, _, _, cells in sample.parts:
        stairs = Stairs(palette, cells) if cells is not None else None
        forced = {spot for spot, (_, _, shape, _) in stairs.at.items() if stairs.natural(spot) != shape} if stairs else set()
        while forced:
            group, open_ = set(), [forced.pop()]
            while open_:
                spot = open_.pop()
                group.add(spot)
                near = {stairs.step(spot, side) for side in SIDES} & forced
                forced -= near
                open_ += near
            if len(group) > 1:
                for spot, (facing, half, shape, name) in _untangled(stairs, group).items():
                    old = palette[int(cells[spot])]
                    new = re.sub(r"facing=\w+", f"facing={facing}", re.sub(r"shape=\w+", f"shape={shape}", old))
                    if new not in palette:
                        palette.append(new)
                    cells[spot] = palette.index(new)
                    stairs.at[spot] = facing, half, shape, name
    return sample


def _untangled(stairs: Stairs, group: set) -> dict:
    """Die Ecken der Gruppe, die einen anderen Namen brauchen, damit möglichst wenige nebeneinander von Hand zu setzen sind: Stelle -> (Blickrichtung, Hälfte, Ecke, Block)"""
    def twin(facing, half, shape, name):
        kind, _, hand = shape.partition("_")
        return (LEFT[facing], half, kind + "_right", name) if hand == "left" else (RIGHT[facing], half, kind + "_left", name)
    around = {n for spot in group for side in SIDES if (n := stairs.step(spot, side)) in stairs.at}
    free = sorted(spot for spot in group | around if stairs.at[spot][2] != "straight")
    seen = group | around | {n for spot in free for side in SIDES if (n := stairs.step(spot, side)) in stairs.at}

    def cost(turned: frozenset):
        at = {**stairs.at, **{spot: twin(*stairs.at[spot]) for spot in turned}}
        wrong = {spot for spot in seen if stairs.natural(spot, at) != at[spot][2]}
        return sum(stairs.step(spot, side) in wrong for spot in wrong for side in SIDES), len(wrong), len(turned)
    # (erst jede einzeln, dann zu zweit wenden, solange es besser wird)
    best = frozenset()
    least, better = cost(best), True
    while better and least[0]:
        better = False
        for turn in [{a} for a in free] + [{a, b} for i, a in enumerate(free) for b in free[i + 1:] if sum(abs(p - q) for p, q in zip(a, b)) <= 2]:
            if (now := cost(best ^ turn)) < least:
                best, least, better = best ^ turn, now, True
    return {spot: twin(*stairs.at[spot]) for spot in best}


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
        #: Blöcke, die auch ohne Eintrag im Export Daten brauchen (Betten, Banner, Köpfe, Töpfe, Doppeltruhen)
        self.needy = np.array([b.entity is not None or beside(s) is not None for b, s in zip(self.blocks, self.java)] + [False])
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
        numbers = self.table[cells]
        # Die Banner der Reiche mit Turm, Rabe, Löwe …: Das kann ein Banner von Minecraft hier nicht zeigen, dort hängt ein eigener Block (banners.py)
        for at, nbt in self.data.items():
            x, y, z = (a - o for a, o in zip(at, origin))
            if "patterns" not in nbt or not (0 <= x < cells.shape[0] and 0 <= y < cells.shape[1] and 0 <= z < cells.shape[2]) or cells[x, y, z] < 0:
                continue
            own = banners.block(self.ctx, self.java[cells[x, y, z]], nbt)
            if own:
                if own not in self.palette:
                    self.palette.append(own)
                numbers[x, y, z] = self.palette.index(own)
                entities.pop((x, y, z), None)
        return Structure(numbers, self.palette, self.wet[cells], entities)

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
            if (nbt.get("Item") or {}).get("id") == "minecraft:elytra":
                marks.append(["elytra", *at])
            # (wo Welten, die es schon gab, ihre Banner tauschen müssen: war/realm/banners.js)
            if "patterns" in nbt and (arms := banners.name_of(self.ctx, self.java[cells[x, y, z]], nbt)):
                marks.append([f"{arms}_banner", *at])
            if "Book" in nbt:
                content = next(iter(v for k, v in nbt["Book"].get("components", {}).items() if k.endswith("written_book_content")), None)
                if content:
                    title = content.get("title")
                    books.append([*at, {"title": title.get("raw") if isinstance(title, dict) else title, "author": content.get("author"),
                                        "pages": [_raw(p.get("raw", p)) for p in content.get("pages", [])]}])
        return signs, books, marks

    def chests(self, origin, cells) -> list:
        """Volle Truhen, aus denen eine Mimik werden könnte (Java: MimicLairs; bp/scripts/mobs/beasts/lairs.js): einzelne und trockene als [x, y, z, Beutetabelle]."""
        out = []
        for at, nbt in self.data.items():
            x, y, z = (a - o for a, o in zip(at, origin))
            if "LootTable" not in nbt or not (0 <= x < cells.shape[0] and 0 <= y < cells.shape[1] and 0 <= z < cells.shape[2]) or cells[x, y, z] < 0:
                continue
            name, props = parse(self.java[cells[x, y, z]])
            if name == "minecraft:chest" and props.get("type", "single") == "single" and props.get("waterlogged") != "true":
                out.append([*at, loot_path(nbt["LootTable"]).removeprefix("loot_tables/").removesuffix(".json")])
        return out


def honest(kind: str) -> bool:
    """Wo jede Truhe eine Truhe ist: in Dörfern und Burgen, in den Horten der Bosse, in Höhlen und Grotten – und in dem, was in Java gar kein Bauwerk ist, sondern ein Merkmal der Landschaft."""
    if not _HONEST:
        text = (ROOT / "src/main/java/io/github/sirschrolli/kingdomsatwar/entity/creature/mimic/MimicLairs.java").read_text(encoding="utf-8")
        for name in ("HONEST", "CAVES"):
            _HONEST.update(re.findall(r'"([a-z_]+)"', text[text.index(f"{name} = Set.of("):].split(";", 1)[0]))
        _HONEST.update(GROWN.values())
    return kind in _HONEST or kind.startswith("village_") or kind.endswith("_dragon_lair")


_HONEST: set = set()

#: Tore zwischen den Welten (auch ohne eigene Daten ein Anker)
GATES = {f"{MOD}:{n}" for n in ("dungeon_gate", "dungeon_exit", "void_rift", "abyss_rift", "fae_portal", "tide_gate", "ancient_mirror", "return_mirror", "tilt",
                                "wishing_well", "sacrifice_altar", "seal_plate", "seal_socket", "golden_idol", "temple_door", "symbol_stone")}


#: Mehr gesetzte Blöcke hat keine Kachel (außer einer einzelnen Schicht): Sie entsteht in einem einzigen Schritt, je Block etwa zwei Mikrosekunden auf
#: dem Server, auf einem Handy das Vierfache – und der Schritt soll nicht zu spüren sein.
FULL = 3000
#: Wohin ein Weg im Muster läuft
WAYS = {"east": (1, 0), "west": (-1, 0), "north": (0, -1), "south": (0, 1)}
#: Was am Block darüber hängt oder ohne ihn zerfällt
HANGS = re.compile(r"vines|hanging_(?:moss|roots)|spore_blossom|icicle|cocoon|kelp|tall_seagrass|chandelier|silk_strands")


def _hanging(palette) -> np.ndarray:
    """Je Eintrag der Palette: Braucht er den Block darüber?"""
    out = []
    for name, states in palette:
        s = dict(states)
        out.append(bool(HANGS.search(name) or s.get("hanging") in (True, 1) or s.get("kaw:hanging") in (True, 1) or s.get("attachment") == "hanging" or s.get("upper_block_bit") is False
                        or name.endswith("_door") and "trapdoor" not in name))
    return np.array(out + [False])


def _leaning(structure: Structure) -> np.ndarray:
    """Zellen, die zusammen mit der Zelle darüber gesetzt werden müssen (Türen, hohe Pflanzen, hängende Laternen, mehrteilige Blöcke)."""
    b = structure.blocks
    air = np.array([name == "minecraft:air" for name, _ in structure.palette] + [True])
    out = np.zeros(b.shape, bool)
    out[:, :-1, :] = _hanging(structure.palette)[b[:, :-1, :]] & (b[:, 1:, :] >= 0) & ~air[b[:, 1:, :]]
    parts = [(name, dict(states).get("minecraft:multi_block_part")) for name, states in structure.palette] + [(None, None)]
    many = np.array([part is not None for _, part in parts])
    for x, y, z in np.argwhere(many[b[:, :-1, :]]):
        name, part = parts[b[x, y, z]]
        above = parts[b[x, y + 1, z]]
        if above[0] == name and above[1] is not None and above[1] != part:
            out[x, y, z] = True
    return out


#: Was seitlich an einer Wand hängt: Liegt die Wand in der Nachbarkachel, steht sie beim Setzen vielleicht noch nicht
_SIDEWAYS = re.compile(r"ladder$|torch$|wall_banner$|" + MOD + r":(?!raven_|town_)\w+_banner$|wall_sign$|frame$|lever$|button$|tripwire_hook$|vine$|glow_lichen$|sculk_vein$|cocoa$|_wall_fan$|sconce$|hanging_sign$")


def _late(structure: Structure) -> np.ndarray:
    """Zellen am Rand einer Kachel, die an der Wand der Nachbarkachel hängen könnten: Sie kommen zuletzt, wenn alle Wände stehen."""
    hung = np.array([bool(_SIDEWAYS.search(name)) for name, _ in structure.palette] + [False])[structure.blocks]
    edge = np.zeros(structure.blocks.shape, bool)
    for axis in (0, 2):
        at = np.arange(structure.blocks.shape[axis]) % TILE
        edge |= ((at == 0) | (at == TILE - 1)).reshape([-1 if a == axis else 1 for a in range(3)])
    return hung & edge


def _slabs(used: np.ndarray):
    """Schnitthöhen einer Kachel, so dass keine Scheibe mehr als FULL Blöcke hat."""
    layers = used.sum(axis=(0, 2))
    cuts, full = [], 0
    for y, n in enumerate(layers):
        if full and full + n > FULL:
            cuts.append(y)
            full = 0
        full += int(n)
    return cuts


def tiles(structure: Structure):
    """Schneidet in Kacheln, jede knapp um ihren Inhalt, volle in Scheiben von unten nach oben; gibt (Ecke, Kachel) zurück."""
    sx, sy, sz = structure.size
    leaning, late = _leaning(structure), _late(structure)

    def tile(mine, x, y, z):
        lo, hi = [], []
        for axis in range(3):
            hit = np.flatnonzero(mine.any(axis=tuple(a for a in range(3) if a != axis)))
            lo.append(int(hit[0]))
            hi.append(int(hit[-1]) + 1)
        corner = (x + lo[0], y + lo[1], z + lo[2])
        piece = structure.cut(*corner, x + hi[0], y + hi[1], z + hi[2])
        piece.blocks[~mine[lo[0]:hi[0], lo[1]:hi[1], lo[2]:hi[2]]] = -1
        if piece.water is not None:
            piece.water &= piece.blocks >= 0
        piece.block_entities = {p: v for p, v in piece.block_entities.items() if piece.blocks[p] >= 0}
        return corner, piece.compact()

    for x in range(0, sx, TILE):
        for z in range(0, sz, TILE):
            for y in range(0, sy, TILE_HEIGHT):
                part = np.where(late[x:x + TILE, y:y + TILE_HEIGHT, z:z + TILE], -1, structure.blocks[x:x + TILE, y:y + TILE_HEIGHT, z:z + TILE])
                if not (part >= 0).any():
                    continue
                # zu welcher Scheibe gehört eine Zelle? Was hängt, geht mit seinem Halt.
                slab = np.zeros(part.shape, np.int16)
                for cut in _slabs(part >= 0):
                    slab[:, cut:, :] += 1
                lean = leaning[x:x + TILE, y:y + TILE_HEIGHT, z:z + TILE]
                for k in range(part.shape[1] - 2, -1, -1):
                    slab[:, k, :][lean[:, k, :]] = slab[:, k + 1, :][lean[:, k, :]]
                for number in range(int(slab.max()) + 1):
                    mine = (slab == number) & (part >= 0)
                    if mine.any():
                        yield tile(mine, x, y, z)
    # zuletzt, was an der Wand einer Nachbarkachel hängt
    for x in range(0, sx, TILE):
        for z in range(0, sz, TILE):
            mine = late[x:x + TILE, :, z:z + TILE]
            if mine.any():
                yield tile(mine, x, 0, z)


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


def doorstep(info: dict, out: int = 2) -> list:
    """Zwei Schritte vor der Haustür eines Dorfhauses: [x, z]. (VillagePlanner.tryPlace: Die Tür liegt in der vorderen Reihe, `door` Blöcke neben der Ecke.)"""
    a, b = info["door"], -out
    for _ in range(info["rotation"]):
        a, b = -b, a
    return [info["origin"][0] + a, info["origin"][2] + b]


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
            file = self.ctx.bp / "structures/kaw" / f"{name}_{i}.mcstructure"
            self.ctx._make_room(file)       # (sonst änderte sich das Grundpaket mit, siehe common.start_from)
            self.bytes += tile.write(file)
            self.files += 1
            corners.append([c + o for c, o in zip(corner, origin)])
        return corners

    def single(self, name: str, sample: Sample) -> dict:
        """Ein Bauwerk aus einem Stück."""
        mason = Mason(self.ctx, sample)
        origin, cells = sample.merged()
        entry = {"name": name, "box": [*origin, *(o + s - 1 for o, s in zip(origin, cells.shape))]}
        entry["tiles"] = self.tiles(name, origin, mason.structure(origin, cells))
        if sample.ground in ("land", "coast", "edge", "rock", "seabed"):
            entry["rows"] = rows(cells, origin, *((-1, 4) if sample.ground != "rock" else (29, 34)))
        self.details(entry, sample, mason, origin, cells)
        return entry

    def zone(self, name: str, sample: Sample) -> dict:
        """Die Landschaft um ein Drachennest: legt sich auf Bedrock Säule für Säule aufs Gelände (nur die obersten Schichten des Bodens)."""
        mason = Mason(self.ctx, sample)
        origin, cells = sample.merged()
        cells = cells.copy()
        cells[:, :max(0, -3 - origin[1]), :] = -1
        return {"name": name, "box": [*origin, *(o + s - 1 for o, s in zip(origin, cells.shape))], "tiles": self.tiles(name, origin, mason.structure(origin, cells))}

    def details(self, entry, sample, mason, origin, cells, part=None):
        signs, books, marks = mason.marks(origin, cells)
        for key in _keys([signs, books]):
            self.ctx.text_from(key, key)
        people = [person(e) for e in sample.data["entities"] if (part is None or e["part"] == part) and e["id"] not in NOT_PEOPLE]
        chests = [] if honest(sample.info.get("kind", "")) else mason.chests(origin, cells)
        for key, value in (("signs", signs), ("books", books), ("marks", marks), ("chests", chests), ("people", people), ("corners", corners(mason.java, origin, cells))):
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
            if i != len(parts):
                entry["n"] = i          # (Nummer der Kacheln, wenn vorher ein leeres Bauteil übersprungen wurde)
            if what == "building":
                entry["floor"] = info["origin"][1]
                if "door" in info:
                    entry["front"] = doorstep(info)
            # (ein Weg, der im Muster steigt oder auf einer Terrasse liegt: [Richtung x, z, Anfang x, z, Höhe des Belags je Schritt …] – der Bauhof zieht sie ab, sonst
            #  schwebte er in der Welt noch einmal so hoch über dem Land)
            #  (im Pfahldorf liegen die Stege überall zwei Blöcke höher als das Land: Das soll so sein)
            heights, usual = info.get("heights") or [] if what == "road" else [], 1 if sample.info.get("style") == "stilt" else -1
            if any(h != usual for h in heights):
                entry["slope"] = [*WAYS[info["direction"]], info["origin"][0], info["origin"][2], *(h - usual - 1 for h in heights)]
            low, high = (info["origin"][1] - 1, info["origin"][1] + 4) if what == "building" else (min(heights, default=-1), max(heights, default=-1) + 5)
            entry["tiles"] = self.tiles(f"{name}/{i}", origin, mason.structure(origin, cells))
            entry["rows"] = rows(cells, origin, low, high)
            self.details(entry, sample, mason, origin, cells, i)
            parts.append(entry)
        first = sample.parts[0][1]
        return {"name": name, "layout": sample.info["layout"], "village": first.get("village"), "trade": first.get("trade"), "parts": parts}


class Both:
    """Bauwerke und Gewächse zusammen: ein Muster nach seinem Namen."""

    def __init__(self, *sources):
        self.sources = sources

    def sample(self, name):
        sample = next(s for s in self.sources if name in s).sample(name)
        if name.startswith("tower/"):
            blossom(sample)
        return sample


#: Im Export Wesen, auf Bedrock Blöcke (Rahmen setzt Sample.frames)
NOT_PEOPLE = {"minecraft:item_frame", "minecraft:glow_item_frame", "minecraft:painting"}


#: Uferbauten und alles an Kanten: in Java nur nach Süden gebaut, hier viermal gedreht (die Seeseite muss zum Gelände passen)
FACING = ("coast", "edge")
#: Bauwerke, die in Java Merkmale der Landschaft sind (im Archiv der Gewächse): Muster -> Art
GROWN = {"feature/fae/mondhain": "mondhain", "feature/fae/mystik_stage": "mystik_stage", "feature/fae/moonstone_quarry": "moonstone_quarry",
         "feature/castle_ruin": "castle_ruin"}
_TURN = {"north": "east", "east": "south", "south": "west", "west": "north"}


def turn_state(state: str) -> str:
    """Dreht einen Java-Blockzustand um eine Vierteldrehung im Uhrzeigersinn."""
    name, props = parse(state)
    if not props:
        return state
    out = {}
    for key, value in props.items():
        if key in _TURN:                                                    # Verbindungen (Zäune, Mauern, Ranken)
            key = _TURN[key]
        elif value in _TURN:
            value = _TURN[value]
        elif key == "axis":
            value = {"x": "z", "z": "x"}.get(value, value)
        elif key == "rotation":
            value = str((int(value) + 4) % 16)
        elif key == "shape" and ("_south" in value or "_west" in value or "_east" in value or "_north" in value):      # Schienen
            value = {"north_south": "east_west", "east_west": "north_south"}.get(value) or "_".join(_TURN.get(w, w) for w in value.split("_"))
            value = {"west_south": "south_west", "east_south": "south_east", "west_north": "north_west", "east_north": "north_east"}.get(value, value)
        out[key] = value
    return f"{name}[{','.join(f'{k}={out[k]}' for k in sorted(out))}]"


def turned(sample: Sample, quarters: int) -> Sample:
    """Dasselbe Muster, um den Ursprung gedreht (90 Grad im Uhrzeigersinn je Schritt)."""
    for _ in range(quarters):
        other = Sample.__new__(Sample)
        other.name, other.info, other.ground, other.world = sample.name, sample.info, sample.ground, sample.world
        spin = lambda p: [-p[2], p[1], p[0]]  # noqa: E731
        other.data = {**sample.data, "palette": [turn_state(s) for s in sample.data["palette"]],
                      "block_entities": [{**e, "pos": spin(e["pos"])} for e in sample.data["block_entities"]],
                      # (Wesen stehen auf Bruchteilen von Blöcken: die Mitte des Blocks dreht um die Mitte des Ursprungsblocks)
                      "entities": [{**e, "pos": [round(1 - e["pos"][2], 2), e["pos"][1], e["pos"][0]], "yaw": e.get("yaw", 0) + 90, "nbt": {
                          k: v for k, v in e.get("nbt", {}).items() if k in ("Profession", "Variant", "LootTable", "Post")}} for e in sample.data["entities"]]}
        other.parts = []
        for name, info, origin, cells in sample.parts:
            if cells is None:
                other.parts.append((name, info, origin, cells))
                continue
            x0, y0, z0 = origin
            other.parts.append((name, info, (-(z0 + cells.shape[2] - 1), y0, x0), np.flip(cells, axis=2).transpose(2, 1, 0)))
        sample = other
    return sample


#: Der Boden im Heiligtum der Magiertürme (Höhe im Muster) und der Kreis, auf dem in Java die Spitzen des Sterns liegen
SANCTUM, STAR = 25, 5.6


def blossom(sample: Sample) -> None:
    """Im Heiligtum der Magiertürme liegt in Java ein Sechsstern im Ring (MageTowerBuilder.sanctum). Ein Stern aus zwei Dreiecken ist auch ein
    religiöses Zeichen; hier wächst aus der Mitte eine Blüte mit sechs Blättern – aus denselben Steinen, ihre Spitzen tragen dieselben Lichter."""
    for _, _, origin, cells in sample.parts:
        if cells is None or not origin[1] <= SANCTUM < origin[1] + cells.shape[1]:
            continue
        x, z = np.meshgrid(np.arange(cells.shape[0]) + origin[0], np.arange(cells.shape[2]) + origin[2], indexing="ij")
        d, layer = np.hypot(x, z), cells[:, SANCTUM - origin[1], :]
        names = [s.partition("[")[0] for s in sample.data["palette"]]
        lit = np.array([any(w in n for w in ("lamp", "lantern", "glow", "shroom", "light")) for n in names])
        ring = layer[(np.abs(d - STAR - 0.4) < 0.5) & (layer >= 0)]
        trim = int(np.bincount(ring[~lit[ring]]).argmax())
        inner = (d > 1.6) & (d < STAR - 0.1) & (layer >= 0) & ~lit[layer] & np.array([bool(_FULL.search(s)) for s in sample.data["palette"]])[layer]
        rest = layer[inner & (layer != trim)]
        layer[inner & (layer == trim)] = int(np.bincount(rest).argmax())
        petals = 3.75 + 1.75 * np.cos(6 * (np.arctan2(z, x) - np.radians(30)))
        layer[inner & (np.abs(d - petals) < 0.62)] = trim


#: Bodensteine ohne Zustand (Stufen, Löcher der Treppe und Luft bleiben liegen, wie sie sind)
_FULL = re.compile(r"^(?!minecraft:(?:cave_|void_)?air)[a-z_]+:[a-z_0-9]+$")


#: Was an einer Spielart schwer wiegt: steht als Text in der Tabelle und wird erst ausgepackt, wenn es jemand braucht (bp/scripts/core/packed.js)
HEAVY = ("parts", "rows", "tiles", "corners", "people", "marks", "chests", "books", "posts", "signs")


def footprint(part):
    """Rechteck, das ein Bauteil am Boden bedeckt: [x0, z0, x1, z1] – genau wie `footprint` in world/ground.js (die Probe „grundlast“ vergleicht beide)."""
    rows, box = part.get("rows"), part.get("box")
    if not rows:
        return [box[0], box[2], box[3], box[5]] if box else [0, 0, 0, 0]
    spans = [(a, b) for a, b in zip(rows[1::2], rows[2::2]) if a <= b]
    return [min(a for a, _ in spans), rows[0], max(b for _, b in spans), rows[0] + (len(rows) - 1) // 2 - 1]


def larder(sample) -> list:
    """Die Truhen der Vorratskammer als [x, y, z, karg?]: Wie viel darin liegt, bestimmt das Reich, das in der Burg wohnt, nicht ihr Bauplan (bp/scripts/war/realm/castle.js)."""
    tables = [(e["pos"], str(e["nbt"].get("LootTable", "")).rpartition("/")[2]) for e in sample.data["block_entities"]]
    return [[*map(int, at), int(table == "meagre_stores")] for at, table in tables if table in ("stores", "meagre_stores")]


def packed(sites):
    """Das Verzeichnis der Bauwerke als Script. Als Objekte belegte es neun Megabyte im Speicher des Servers, als Text eines."""
    plain = lambda value: json.dumps(value, ensure_ascii=False, separators=(",", ":"))
    out = {}
    for kind, site in sites.items():
        variants = []
        for spec in site["variants"]:
            light = {k: v for k, v in spec.items() if k not in HEAVY}
            marks = [footprint(part) for part in spec.get("parts", [spec])]
            light["span"] = [min(m[0] for m in marks), min(m[1] for m in marks), max(m[2] for m in marks), max(m[3] for m in marks)]
            if "parts" in spec:
                boxes = [part["box"] for part in spec["parts"]]
                light["whole"] = [min(b[i] for b in boxes) for i in range(3)] + [max(b[i] for b in boxes) for i in range(3, 6)]
                light["levels"] = [b[i] for b in boxes for i in (1, 4)]          # je Bauteil: von welcher bis zu welcher Höhe (places.js: `box`)
            variants.append([light, plain({k: v for k, v in spec.items() if k in HEAVY})])
        out[kind] = {**site, "variants": variants}
    return ("// Umgewandelt aus der Java-Mod (tools/kaw/structures.py) – nicht von Hand ändern. Je Spielart: was offen daliegt, und das Schwere als Text.\n"
            f'import {{ designs }} from "../../core/packed.js";\nexport const SITES = designs({plain(out)});\n')


def read_sites(text):
    """Liest dieses Script wieder als gewöhnliche Tabelle (für Werkzeuge; auch in der früheren Form)."""
    sites = json.loads(text[text.index("{", text.index("export const SITES")):text.rindex("}") + 1])
    for site in sites.values():
        site["variants"] = [{**v[0], **json.loads(v[1])} if isinstance(v, list) else v for v in site["variants"]]
    return sites


def run(ctx) -> None:
    source = Source()
    if not source.files:
        ctx.warn("Bauwerke: kein Export (bedrock/export/bauwerke.tar.xz)")
        return
    builder = Builder(ctx)
    sites, zones, hall = {}, {}, None
    grown = Source(GROWTH)
    #: (Art, Nummer der Spielart) -> (Quelle, Name des Musters)
    origins = {}

    def add(sites, kind, sample, built=None):
        entry = sites.setdefault(kind, {"world": sample.world, "ground": sample.ground, "variants": []})
        name = slug(sample.name)
        if built:
            built = [built]
        elif sample.ground in FACING:
            quarter = len(entry["variants"])
            quarters = [quarter] if quarter < 2 else [2, 3]         # (drei Muster, vier Richtungen: das letzte steht zweimal)
            built = [{**builder.single(f"{name}_{q}", turned(sample, q)), "turn": q} for q in quarters]
        else:
            built = [builder.single(name, sample)]
        for b in built:
            if honest(kind):
                b.pop("chests", None)
            b["info"] = {k: v for k, v in sample.info.items() if k not in ("kind", "anchors", "posts", "tag", "feature")}
            if kind == "realm_castle":
                b["info"]["stores"] = larder(sample)
            origins[kind, len(entry["variants"]) + built.index(b)] = sample.name
        entry["variants"] += built

    for name in source.names():
        sample = source.sample(name)
        kind = sample.info["kind"]
        group, _, rest = name.partition("/")
        if rest.startswith("mirror_realm"):
            hall = {**builder.single("mirror_hall", sample), "info": {}}
            continue
        if group == "arena":
            continue        # die Kampfwelten kommen eigens (arenas.py)
        if group == "tower":
            blossom(sample)
        if name.endswith("/zone"):
            zones[kind] = builder.zone(slug(name), sample)
            continue
        add(sites, kind, sample, builder.village(slug(name), sample) if group == "village" and "umbrer" not in name else None)
    for name in grown.names():
        if name.rpartition("_")[0] in GROWN:
            add(sites, GROWN[name.rpartition("_")[0]], grown.sample(name))
    for kind, zone in zones.items():
        sites[kind]["zone"] = zone
    rules = siterules.write(ctx, sites)
    puzzle.write(ctx, Both(source, grown), Mason, sites, origins, rules, translate)
    if hall:        # die Insel hinter den alten Spiegeln: hat kein Los, worlds/mirror.js setzt sie
        sites["mirror_hall"] = {"world": "mirror", "ground": "air", "variants": [hall]}
    ctx.write("bp", "scripts/world/generated/sites.js", packed(sites))
    ctx.report(f"{len(sites)} Arten, {sum(len(s['variants']) for s in sites.values())} Spielarten, {builder.files} Kacheln, {builder.bytes / 1e6:.1f} MB")

#!/usr/bin/env python3
"""Geht wie ein Spieler durch jedes Bauwerk eines gebauten Pakets: Kommt er zu jeder Truhe, jedem Bett, Arbeitsplatz, Altar, durch jede Tür, auf jede Treppe und Leiter?

    begehen.py PAKET [NAME …] [--java] [--einzeln] [--json DATEI]            NAME = Muster wie „site/crypt*“, sonst alle

Das Gegenstück zu gametest/WalkAudit.java der Java-Mod, hier für die fertigen Kacheln des Bedrock-Pakets und mit den Formen, die unsere Blöcke dort wirklich haben
(minecraft:collision_box, je Zustand). Der Spieler ist 0,6 breit und 1,8 hoch, steigt 0,5625 von selbst hinauf, springt 1,25, wenn über ihm Platz ist, fällt höchstens
drei Blöcke tief, klettert, schwimmt, öffnet Türen, Tore und Klappen, und zieht an verborgenen Schaltern. Er beginnt draußen rings um das Bauwerk; kommt er von dort an
nichts heran (es schwebt, es liegt im Fels), beginnt er am Eingang oder auf der größten Fläche darin.

--java geht dasselbe Muster noch einmal so ab, wie es die Java-Mod baut (Export, Formen der Java-Blöcke) und nennt nur, was dort besser zu erreichen war.
Die Suche selbst steht in begehen.c (wird mit gcc übersetzt)."""
from __future__ import annotations

import argparse
import ctypes as C
import fnmatch
import json
import os
import re
import subprocess
import sys
import tarfile
import tempfile
from collections import Counter, defaultdict
from functools import lru_cache
from pathlib import Path

import numpy as np

sys.dont_write_bytecode = True
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from kaw import firm, mcstructure, structures  # noqa: E402
from kaw.blocks import _looks, rotation  # noqa: E402
from kaw.blockstates import layout  # noqa: E402
from kaw.common import MOD, Context  # noqa: E402
from kaw.vanillastates import parse  # noqa: E402

BLOCK = 1600
HAZARD, CLIMB, WET, FLAP, ROOF, FREE = 1, 2, 4, 8, 16, 32
FULL = ((0, 0, 0, 16, 16, 16),)
AIR = "minecraft:air"


# ==================================================================================================================== Die Suche (begehen.c)
class World(C.Structure):
    _fields_ = [("sx", C.c_int32), ("sy", C.c_int32), ("sz", C.c_int32), ("cells", C.c_void_p), ("first", C.c_void_p), ("boxes", C.c_void_p), ("sight_first", C.c_void_p),
                ("sight", C.c_void_p), ("flags", C.c_void_p), ("inner", C.c_int32 * 6), ("step", C.c_int32), ("jump", C.c_int32), ("height", C.c_int32), ("drop", C.c_int32)]


@lru_cache(None)
def engine():
    source = HERE / "begehen.c"
    out = Path(tempfile.gettempdir()) / "kaw_cache" / f"begehen_{int(source.stat().st_mtime)}.so"
    if not out.exists():
        out.parent.mkdir(parents=True, exist_ok=True)
        part = out.with_suffix(f".{os.getpid()}")
        subprocess.run(["gcc", "-O3", "-march=native", "-shared", "-fPIC", "-o", part, source], check=True)
        part.replace(out)
    lib = C.CDLL(str(out))
    spots = C.POINTER(C.c_uint64)
    lib.explore.restype, lib.explore.argtypes = C.c_int64, [C.POINTER(World), C.c_void_p, C.c_int64, C.c_int, C.c_int64, C.POINTER(spots), C.POINTER(C.POINTER(C.c_int32))]
    lib.begin.restype, lib.begin.argtypes = C.c_int64, [C.POINTER(World), C.c_int, C.c_int32, C.c_int32, C.POINTER(spots)]
    lib.release.argtypes = [C.c_void_p]
    lib.reach.argtypes = [C.POINTER(World), C.c_void_p, C.c_int64, C.c_void_p, C.c_int64, C.c_void_p]
    lib.feet.argtypes = [C.POINTER(World), C.c_void_p, C.c_int64, C.c_void_p]
    lib.stand.restype, lib.stand.argtypes = C.c_int32, [C.POINTER(World), C.c_int, C.c_int, C.c_int]
    lib.is_clear.restype, lib.is_clear.argtypes = C.c_int, [C.POINTER(World)] + [C.c_int32] * 6 + [C.c_int]
    lib.floor_at.restype, lib.floor_at.argtypes = C.c_int32, [C.POINTER(World)] + [C.c_int32] * 4 + [C.c_int]
    return lib


# ==================================================================================================================== Formen
SIDES = {"north": (0, -1), "east": (1, 0), "south": (0, 1), "west": (-1, 0)}
RIGHT = {"north": "east", "east": "south", "south": "west", "west": "north"}
LEFT = {b: a for a, b in RIGHT.items()}
BACK = {"north": "south", "south": "north", "east": "west", "west": "east"}


def half(side: str, y0, y1) -> tuple:
    """Die Hälfte eines Blocks auf dieser Seite."""
    return {"north": (0, y0, 0, 16, y1, 8), "south": (0, y0, 8, 16, y1, 16), "west": (0, y0, 0, 8, y1, 16), "east": (8, y0, 0, 16, y1, 16)}[side]


def quarter(a: str, b: str, y0, y1) -> tuple:
    p, q = half(a, y0, y1), half(b, y0, y1)
    return (max(p[0], q[0]), y0, max(p[2], q[2]), min(p[3], q[3]), y1, min(p[5], q[5]))


def stairs(facing: str, top: bool, corner: str) -> tuple:
    low, high = ((8, 16), (0, 8)) if top else ((0, 8), (8, 16))
    boxes = [(0, low[0], 0, 16, low[1], 16)]
    if corner.startswith("outer"):
        boxes.append(quarter(facing, LEFT[facing] if corner.endswith("left") else RIGHT[facing], *high))
    else:
        boxes.append(half(facing, *high))
        if corner.startswith("inner"):
            boxes.append(quarter(BACK[facing], LEFT[facing] if corner.endswith("left") else RIGHT[facing], *high))
    return tuple(boxes)


def arms(sides, lo, hi, height, post=None) -> tuple:
    """Pfosten und Arme eines Zauns, einer Mauer, einer Scheibe."""
    out = [(post[0], 0, post[0], post[1], height, post[1])] if post else []
    reach = {"north": (lo, 0, lo, 0, hi, 8), "south": (lo, 0, lo, 8, hi, 16), "west": (0, lo, 0, lo, 8, hi), "east": (8, lo, 8, lo, 16, hi)}
    spans = {"north": (lo, 0, hi, 8), "south": (lo, 8, hi, 16), "west": (0, lo, 8, hi), "east": (8, lo, 16, hi)}
    del reach
    for side in sides:
        x0, z0, x1, z1 = spans[side]
        out.append((x0, 0, z0, x1, height, z1))
    return tuple(out)


def plate(facing: str, thick, y0=0, y1=16) -> tuple:
    """Eine Platte an der Rückwand: Der Block blickt nach `facing`."""
    return {"north": ((0, y0, 16 - thick, 16, y1, 16),), "south": ((0, y0, 0, 16, y1, thick),), "west": ((16 - thick, y0, 0, 16, y1, 16),), "east": ((0, y0, 0, thick, y1, 16),)}[facing]


#: Ohne Körper: Man geht hindurch
LOOSE = re.compile(
    r"^(?:(?:cave_|void_)?air|.*water|bubble_column|light(?:_block.*)?|structure_void|(?:soul_|copper_|redstone_)?(?:wall_)?torch|colored_torch.*|web|cobweb|.*(?:_sign|_banner)|.*button|lever|"
    r".*pressure_plate|.*rail|trip_?wire(?:_hook)?|vine|.*vines(?:_plant|_body_with_berries|_head_with_berries)?|glow_lichen|sculk_vein|resin_clump|short_grass|tall_grass|short_dry_grass|"
    r"tall_dry_grass|(?:large_)?fern|dead_?bush|bush|firefly_bush|.*sapling|mangrove_propagule|dandelion|golden_dandelion|poppy|blue_orchid|allium|azure_bluet|.*_tulip|oxeye_daisy|cornflower|"
    r"lily_of_the_valley|wither_rose|torchflower(?:_crop)?|sunflower|lilac|rose_bush|peony|pitcher_plant|pitcher_crop|(?:open|closed)_eyeblossom|pink_petals|wildflowers|leaf_litter|"
    r"(?:red|brown)_mushroom|(?:crimson|warped)_(?:fungus|roots)|nether_sprouts|nether_wart|wheat|carrots|potatoes|beetroots?|sweet_berry_bush|cave_vines.*|(?:melon|pumpkin)_stem|"
    r"attached_(?:melon|pumpkin)_stem|sugar_cane|reeds|kelp(?:_plant)?|(?:tall_)?seagrass|(?:dead_)?(?:brain|bubble|fire|horn|tube)_coral(?:_(?:wall_)?fan)?|coral_fan.*|spore_blossom|hanging_roots|"
    r"pale_hanging_moss|frog_?spawn|small_dripleaf(?:_block)?|cactus_flower|frame|glow_frame|jigsaw|end_portal|portal|nether_portal|eyeblossom|scaffolding)$")
CARPET = re.compile(r"^(?:.*carpet)$")


def slab(kind: str) -> tuple:
    return FULL if kind == "double" else ((0, 8, 0, 16, 16, 16),) if kind == "top" else ((0, 0, 0, 16, 8, 16),)


def door_panel(facing: str, hinge_right: bool, is_open: bool) -> tuple:
    """Die Platte einer Tür (Java: `facing` ist die Richtung, in die man blickt, wenn man von vorn davorsteht)."""
    side = facing if not is_open else (LEFT[facing] if hinge_right else RIGHT[facing])
    return plate(side, 3)


def low_shape(n: str, get, bedrock: bool):
    """Kleine und niedrige Blöcke, in beiden Fassungen gleich gebaut; None: kein solcher. `get(Name)`: ein Zustand als Text."""
    if CARPET.match(n):
        return ((0, 0, 0, 16, 1, 16),)
    if n in ("farmland", "dirt_path", "grass_path"):
        return ((0, 0, 0, 16, 15, 16),)
    if n in ("soul_sand", "mud"):
        return ((0, 0, 0, 16, 14, 16),)
    if n in ("chest", "trapped_chest", "ender_chest") or n.endswith("copper_chest"):
        return ((.4, 0, .4, 15.6, 15.2, 15.6),) if bedrock else ((1, 0, 1, 15, 14, 15),)
    if n.endswith("bed"):
        return ((0, 0, 0, 16, 4 if n == "straw_bed" else 9, 16),) if bedrock else ((0, 3, 0, 16, 9, 16),)
    if n == "enchanting_table":
        return ((0, 0, 0, 16, 12, 16),)
    if n == "end_portal_frame":
        return ((0, 0, 0, 16, 13, 16),)
    if n == "brewing_stand":
        return ((1, 0, 1, 15, 2, 15), (7, 0, 7, 9, 14, 9))
    if n.endswith("cauldron"):
        return ((0, 0, 0, 16, 4 if not bedrock else 5, 16), (0, 0, 0, 2, 16, 16), (14, 0, 0, 16, 16, 16), (0, 0, 0, 16, 16, 2), (0, 0, 14, 16, 16, 16))
    if n == "composter":
        bottom = max(2, min(15, 1 + 2 * int(get("level") or get("composter_fill_level") or 0)))
        return ((0, 0, 0, 16, bottom, 16), (0, 0, 0, 2, 16, 16), (14, 0, 0, 16, 16, 16), (0, 0, 0, 16, 16, 2), (0, 0, 14, 16, 16, 16))
    if n == "hopper":
        return ((4, 4, 4, 12, 10, 12), (0, 10, 0, 16, 11, 16), (0, 10, 0, 2, 16, 16), (14, 10, 0, 16, 16, 16), (0, 10, 0, 16, 16, 2), (0, 10, 14, 16, 16, 16))
    if n == "lectern":
        return ((0, 0, 0, 16, 14.4, 16),) if bedrock else ((0, 0, 0, 16, 2, 16), (4, 2, 4, 12, 14, 12))
    if n in ("stonecutter", "stonecutter_block"):
        return ((0, 0, 0, 16, 9, 16),)
    if n.endswith("campfire"):
        return ((0, 0, 0, 16, 7, 16),)
    if n.endswith("candle"):
        return ((5, 0, 5, 11, 6, 11),)
    if n.endswith("candle_cake") or n == "cake":
        return ((1, 0, 1, 15, 8, 15),)
    if n == "flower_pot" or n.startswith("potted_"):
        return ((5, 0, 5, 11, 6, 11),)
    if n.endswith("lantern") and n not in ("sea_lantern", "jack_o_lantern"):
        return ((5, 1, 5, 11, 10, 11),) if get("hanging") == "true" else ((5, 0, 5, 11, 8 if bedrock else 9, 11),)
    if n == "conduit":
        return ((4, 0, 4, 12, 8, 12),) if bedrock else ((5, 5, 5, 11, 11, 11),)
    if n == "sea_pickle":
        return () if bedrock else ((2, 0, 2, 14, 6, 14),)
    if n == "turtle_egg":
        return ((3, 0, 3, 12, 7, 12),)
    if n == "decorated_pot":
        return ((1, 0, 1, 15, 16, 15),)
    if n == "honey_block":
        return FULL if bedrock else ((1, 0, 1, 15, 15, 15),)
    if n in ("lily_pad", "waterlily"):
        return ((1, 0, 1, 15, 1.5, 15),)
    if n in ("sculk_sensor", "calibrated_sculk_sensor", "sculk_shrieker"):
        return ((0, 0, 0, 16, 8, 16),)
    if n in ("daylight_detector", "daylight_detector_inverted"):
        return ((0, 0, 0, 16, 6, 16),)
    if n in ("dried_ghast",):
        return ((3, 0, 3, 13, 10, 13),)
    if n in ("azalea", "flowering_azalea"):
        return ((0, 8, 0, 16, 16, 16), (6, 0, 6, 10, 8, 10))
    if n.endswith("copper_golem_statue"):
        return ((3, 0, 3, 13, 14, 13),)
    if n == "chorus_plant":
        return ((1, 0, 1, 15, 14, 15),) if bedrock else ((3, 0, 3, 13, 16, 13),)
    if n == "bamboo":
        return ((6.5, 0, 6.5, 9.5, 16, 9.5),)
    if n == "sniffer_egg":
        return ((1, 0, 2, 15, 16, 14),)
    if n == "heavy_core":
        return ((4, 0, 4, 12, 8, 12),)
    return None


BED_SIX = ("down", "up", "north", "south", "west", "east")
BED_FOUR = ("south", "west", "north", "east")
BED_STAIRS = ("east", "west", "south", "north")


#: Formen, auf die sich begehen.py auch im schlimmsten Fall verlässt (Treppen, Stufen, Leitern: auf dem Server von einem Probenspieler begangen, tests/begehbar.js)
SURE = re.compile(r"(?:stairs|slab|fence|fence_gate|_pane|bars|_wall|door|ladder|carpet|farmland|_path|soul_sand|mud|waterlily|lava|fire|cactus)$")


class Forms:
    """Zu jedem Zustand: Kollision, Umriss (beides Kästen in Pixeln) und Merkmale – für Bedrock aus dem Paket, für Java aus dem Export."""

    def __init__(self, pack: Path, worst=False):
        """`worst`: jeder Block von Minecraft, dessen Körper hier nur aus der Tabelle bekannt ist (SURE nennt die übrigen), zählt als ganzer Würfel."""
        self.worst = worst
        self.ctx = Context(Path(tempfile.gettempdir()) / "kaw_cache" / "begehen_leer")
        self.files, self.pack = {}, pack
        for file in (pack / "bp/blocks").rglob("*.json"):
            block = json.loads(file.read_text(encoding="utf-8"))["minecraft:block"]
            self.files[block["description"]["identifier"]] = block
        self.classes = {name: {c.rsplit(".", 1)[-1].rsplit("$", 1)[-1] for c in data["class"]} for name, data in self.ctx.blocks.items()}
        self.terrain = self._terrain()

    def _terrain(self) -> re.Pattern:
        """Gewachsener Boden: Darunter ist man nicht „unter Dach“ (Merkmal architect/terrain, wie in WalkAudit.indoors)."""
        return re.compile(r":(?:.*(?:leaves|_log|_wood|_stem|_hyphae|(?<!clay_)_soil|_sand|_moss|_mud|_grass|_ore|_nylium|podzol)|(?:shadow_|deep_shadow_|void_|tide_|fae|abyssal_|rime_|chaos_|)stone|dirt(?:_\w+)?|"
                          r"grass_block|coarse_dirt|rooted_dirt|podzol|mycelium|mud|sand|red_sand|sandstone|red_sandstone|gravel|clay|granite|diorite|andesite|deepslate|tuff|netherrack|basalt|smooth_basalt|"
                          r"blackstone|end_stone|snow_block|snow|ice|packed_ice|blue_ice|soul_soil|soul_sand|calcite|magma|magma_block|farmland|grass_path|volcanic_rock|shale|stormstone|ash_block|"
                          r"cinder_soil|moss_block|dripstone_block|(?:hardened_clay|terracotta|\w+_terracotta)|obsidian|world_seam|stardust|glacier_ice|frozen_soil|rubble|bone_block)$")

    # ------------------------------------------------------------------------------------------------ eigene Blöcke, Bedrock
    def own_bedrock(self, name: str, states: dict):
        block = self.files.get(name)
        if block is None:
            return FULL, FULL
        known = firm.GIVEN | {k: v["values"]["min"] if isinstance(v, dict) else v[0] for k, v in block["description"].get("states", {}).items()} | states
        parts = dict(block.get("components", {}))
        for case in block.get("permutations", []):
            if any(k in case["components"] for k in ("minecraft:collision_box", "minecraft:selection_box", "minecraft:transformation")) and firm.holds(case["condition"], known):
                parts.update(case["components"])
        turn = tuple(parts.get("minecraft:transformation", {}).get("rotation", (0, 0, 0)))
        return boxes(parts.get("minecraft:collision_box", True), turn, False), boxes(parts.get("minecraft:selection_box", True), turn, True)

    # ------------------------------------------------------------------------------------------------ eigene Blöcke, Java
    def own_java(self, name: str, p: dict):
        data = self.ctx.blocks[name]
        looks = self._java_looks(name)
        entry = looks[tuple(sorted(({**data["default"], **p}).items()))]
        tidy = lambda found: tuple(tuple(b) for b in found if b != "?")  # noqa: E731
        return tidy(entry["collision"]), tidy(entry["shape"])

    @lru_cache(None)
    def _java_looks(self, name):
        return _looks(self.ctx.blocks[name])

    # ------------------------------------------------------------------------------------------------ Blöcke von Minecraft
    def vanilla(self, n: str, s: dict, bedrock: bool):
        """Kollision eines Blocks von Minecraft. `s`: die Zustände, Werte als Text (Wahrheitswerte „true“, „false“)."""
        get = s.get
        if n.endswith("stairs"):
            if bedrock:
                corner = get("minecraft:corner", "none")
                return stairs(BED_STAIRS[int(get("weirdo_direction", 0))], get("upside_down_bit") == "true", "straight" if corner == "none" else corner)
            return stairs(get("facing"), get("half") == "top", get("shape", "straight"))
        if n.endswith("slab"):
            if bedrock:
                return FULL if "double" in n else slab(get("minecraft:vertical_half", "bottom"))
            return slab(get("type"))
        if n.endswith("fence_gate"):
            along = get("minecraft:cardinal_direction") if bedrock else get("facing")
            return ((0, 0, 6, 16, 24, 10),) if along in ("north", "south") else ((6, 0, 0, 10, 24, 16),)
        if n.endswith("fence"):
            key = "minecraft:connection_{}" if bedrock else "{}"
            return arms([d for d in SIDES if get(key.format(d)) == "true"], 6, 10, 24, (6, 10))
        if n.endswith(("_pane", "bars")) or n == "glass_pane":
            key = "minecraft:connection_{}" if bedrock else "{}"
            sides = [d for d in SIDES if get(key.format(d)) == "true"]
            return arms(sides, 7, 9, 16, (7, 9))
        if n.endswith("_wall"):
            if bedrock:
                # (gemessen: Eine Mauer von Minecraft ist in Bedrock ein einziger Kasten; wo sie abbiegt, füllt er auch den Winkel. Unsere eigenen sind wie in Java geformt.)
                sides, (lo, hi) = {d for d in SIDES if get(f"wall_connection_type_{d}", "none") != "none"}, (4, 12) if get("wall_post_bit") == "true" else (5, 11)
                return ((0 if "west" in sides else lo, 0, 0 if "north" in sides else lo, 16 if "east" in sides else hi, 24, 16 if "south" in sides else hi),)
            else:
                sides, post = [d for d in SIDES if get(d, "none") != "none"], get("up") == "true"
            return arms(sides, 5, 11, 24, (4, 12) if post else None)
        if n.endswith("trapdoor"):
            if bedrock:
                facing, top, wide = BED_STAIRS[int(get("direction", 0))], get("upside_down_bit") == "true", get("open_bit") == "true"
            else:
                facing, top, wide = get("facing"), get("half") == "top", get("open") == "true"
            return plate(facing, 3) if wide else ((0, 13, 0, 16, 16, 16),) if top else ((0, 0, 0, 16, 3, 16),)
        if n.endswith("door"):
            if bedrock:
                facing = LEFT[get("minecraft:cardinal_direction", "east")]
                return door_panel(facing, get("door_hinge_bit") == "true", get("open_bit") == "true")
            return door_panel(get("facing"), get("hinge") == "right", get("open") == "true")
        if n == "ladder":
            return plate(BED_SIX[int(get("facing_direction", 3))] if bedrock else get("facing"), 3)
        if n in ("snow", "snow_layer") and (bedrock is False or n == "snow_layer"):
            layers = int(get("height", 0)) + 1 if bedrock else int(get("layers", 1))
            return () if layers < 2 else ((0, 0, 0, 16, (layers - 1) * 2, 16),)
        if n.endswith("anvil"):
            facing = get("minecraft:cardinal_direction") if bedrock else get("facing")
            if bedrock:
                return ((2, 0, 0, 14, 16, 16),) if facing in ("north", "south") else ((0, 0, 2, 16, 16, 14),)
            wide = ((2, 0, 2, 14, 4, 14), (3, 4, 4, 13, 5, 12), (4, 5, 6, 12, 10, 10), (0, 10, 3, 16, 16, 13))
            return wide if facing in ("east", "west") else tuple((b[2], b[1], b[0], b[5], b[4], b[3]) for b in wide)
        if n == "grindstone":
            return ((2, 0, 2, 14, 16, 14),)
        if n == "bell":
            if get("attachment") not in ("floor", "standing"):
                return ((4, 4, 4, 12, 13, 12), (7, 13, 7, 9, 16, 9))
            high, along = (13, get("direction") in ("0", "2")) if bedrock else (16, get("facing") in ("north", "south"))
            return ((0, 0, 4, 16, high, 12),) if along else ((4, 0, 0, 12, high, 16),)
        if n.endswith("_hanging_sign"):
            # an der Wand: Man stößt nur an ihren Balken, unter der Decke gar nicht
            if bedrock:
                facing = None if get("hanging") == "true" else BED_SIX[int(get("facing_direction", 2))]
            else:
                facing = get("facing") if "_wall_" in n else None
            return () if facing is None else ((0, 14, 6, 16, 16, 10),) if facing in ("north", "south") else ((6, 14, 0, 10, 16, 16),)
        if n.endswith(("chain", "lightning_rod")) or n == "end_rod":
            wide = 1.5 if n.endswith("chain") else 2
            axis = get("pillar_axis") or get("axis")
            if axis is None:
                facing = BED_SIX[int(get("facing_direction", 1))] if bedrock else get("facing", "up")
                axis = {"up": "y", "down": "y", "north": "z", "south": "z"}.get(facing, "x")
            a, b = 8 - wide, 8 + wide
            return {"y": ((a, 0, a, b, 16, b),), "x": ((0, a, a, 16, b, b),), "z": ((a, a, 0, b, b, 16),)}[axis]
        if n.endswith(("skull", "head")):
            if bedrock:
                facing = BED_SIX[int(get("facing_direction", 1))]
            else:
                facing = get("facing", "up") if "wall" in n else "up"
            return {"north": ((4, 4, 8, 12, 12, 16),), "south": ((4, 4, 0, 12, 12, 8),), "west": ((8, 4, 4, 16, 12, 12),), "east": ((0, 4, 4, 8, 12, 12),)}.get(facing, ((4, 0, 4, 12, 8, 12),))
        if n.endswith("_shelf") and n != "bookshelf":
            facing = get("minecraft:cardinal_direction") if bedrock else get("facing")
            return plate(facing, 3) + tuple((*b,) for b in shelf(facing))
        if n == "cocoa":
            return ((5, 5, 5, 11, 12, 11),)
        if n.endswith("amethyst_bud") or n == "amethyst_cluster":
            high = {"small_amethyst_bud": 3, "medium_amethyst_bud": 4, "large_amethyst_bud": 5}.get(n, 7)
            a, b = (4, 12) if high == 3 else (3, 13)
            return {"up": ((a, 0, a, b, high, b),), "down": ((a, 16 - high, a, b, 16, b),), "north": ((a, a, 16 - high, b, b, 16),), "south": ((a, a, 0, b, b, high),),
                    "west": ((16 - high, a, a, 16, b, b),), "east": ((0, a, a, high, b, b),)}[get("minecraft:block_face" if bedrock else "facing", "up")]
        if n == "pointed_dripstone":
            return ((5, 0, 5, 11, 16, 11),)
        if n in ("big_dripleaf",):
            return ((0, 11, 0, 16, 15, 16),)
        found = low_shape(n, get, bedrock)
        if found is not None:
            return found
        if n == "cactus":
            return ((1, 0, 1, 15, 16, 15),)
        return () if LOOSE.match(n) else FULL

    # ------------------------------------------------------------------------------------------------ alles zusammen
    @lru_cache(None)
    def of(self, state: str, bedrock: bool) -> tuple:
        """(Kollision, Umriss, Merkmale) eines Zustands „name[a=b,…]“."""
        if state == "auftrieb:luft":
            return (), (), CLIMB
        name, s = parse(state)
        space, n = name.split(":")
        flags = 0
        if space == MOD:
            solid, sight = self.own_bedrock(name, {k: plain(v) for k, v in s.items()}) if bedrock else self.own_java(name, s)
            kinds = self.classes.get(name, set())
            if not bedrock and f"{MOD}:{n}" in VINES:
                flags |= CLIMB
            if kinds & {"DoorBlock", "FenceGateBlock"} and "SecretShelfBlock" not in kinds:
                solid = sight = ()
            if "TrapDoorBlock" in kinds:
                flags |= FLAP
            if n in ("quicksand", "quagmire"):
                solid = FULL                    # (ohne Körper, aber er sinkt so langsam, dass er hinüberkommt – WalkAudit rechnet ebenso)
        else:
            solid = self.vanilla(n, s, bedrock)
            if bedrock and self.worst and solid and solid != FULL and not SURE.search(n):
                solid = ((0, 0, 0, 16, 2 * int(s.get("height", 0)) + 2, 16),) if n == "snow_layer" else FULL
            sight = solid
            if n in ("lava", "flowing_lava", "fire", "soul_fire", "cactus") or n.endswith("campfire") and (s.get("lit") == "true" or s.get("extinguished") == "false"):
                solid, sight, flags = FULL, FULL if n == "cactus" else (), flags | HAZARD
            elif n in ("water", "flowing_water", "bubble_column", "kelp", "kelp_plant", "seagrass", "tall_seagrass"):
                flags |= WET
            elif n in ("ladder", "vine", "scaffolding", "weeping_vines", "weeping_vines_plant", "twisting_vines", "twisting_vines_plant", "cave_vines", "cave_vines_plant",
                       "cave_vines_body_with_berries", "cave_vines_head_with_berries"):
                flags |= CLIMB
            if n.endswith(("door", "fence_gate")) and not n.endswith("trapdoor") and n != "iron_door":
                solid = sight = ()
            if n.endswith("trapdoor") and n != "iron_trapdoor":
                flags |= FLAP
        if s.get("waterlogged") == "true":
            flags |= WET
        if solid and not self.terrain.search(name):
            flags |= ROOF
        return solid, sight, flags


VINES = {f"{MOD}:{n}" for n in ("star_vines", "star_vines_plant", "glimmer_vines", "glimmer_vines_plant", "glow_vines", "glow_vines_plant")}


def shelf(facing: str):
    return {"north": ((0, 12, 11, 16, 16, 13), (0, 0, 11, 16, 4, 13)), "south": ((0, 12, 3, 16, 16, 5), (0, 0, 3, 16, 4, 5)),
            "west": ((11, 12, 0, 13, 16, 16), (11, 0, 0, 13, 4, 16)), "east": ((3, 12, 0, 5, 16, 16), (3, 0, 0, 5, 4, 16))}[facing]


def plain(v: str):
    return v == "true" if v in ("true", "false") else int(v) if re.fullmatch(r"-?\d+", v) else v


@lru_cache(None)
def _turn(turn):
    return np.rint(rotation(*turn))


def boxes(box, turn, outline: bool) -> tuple:
    """Kästen aus einer Blockdatei, mit dem Block gedreht. Umrisse zählen x gespiegelt von der Mitte aus (so schreibt sie blocks.py)."""
    if box is False or box is None:
        return ()
    if box is True:
        return FULL
    out = []
    for b in box if isinstance(box, list) else [box]:
        if "min" in b:
            lo, hi = np.array(b["min"], float), np.array(b["max"], float)
        else:
            o, s = np.array(b["origin"], float), np.array(b["size"], float)
            lo = np.array([8 - o[0] - s[0], o[1], o[2] + 8]) if outline else o + (8, 0, 8)
            hi = lo + s
        a, c = ((v - 8) @ _turn(turn).T + 8 for v in (lo, hi))
        out.append(tuple(round(float(v), 3) for v in (*np.minimum(a, c), *np.maximum(a, c))))
    return tuple(out)


# ==================================================================================================================== Ein Bauwerk zum Begehen
def ground_state(ground: str, dx: int, dy: int, dz: int, depth: int, land=-1) -> str:
    """Was die Welt dort hat, wo das Muster nichts sagt (wie BedrockStructures.prepare)."""
    if ground == "land":
        return AIR if dy > land else "minecraft:dirt"
    if ground == "seabed":
        depth = depth or 38
        return AIR if dy >= depth else "minecraft:water[level=0]" if dy >= 0 else "minecraft:sand"
    if ground == "water":
        depth = depth or 24
        return AIR if dy >= 0 else "minecraft:water[level=0]" if dy >= -depth else "minecraft:sand"
    if ground == "lava":
        return AIR if dy >= 0 else "minecraft:lava[level=0]" if dy >= -6 and dz >= -12 else "minecraft:netherrack"
    if ground == "coast":
        if dz >= 7:
            return AIR if dy >= 0 else "minecraft:water[level=0]" if dy >= -6 else "minecraft:sand"
        return (AIR if dy >= 0 else "minecraft:sand") if dz >= 0 else AIR if dy > 10 else "minecraft:stone"
    if ground == "edge":
        return AIR if dz > 6 or dy >= 0 or dy < -(12 if dz <= 0 else 12 - dz * 3 // 2) else "minecraft:dirt"
    if ground == "rock":
        return AIR if dy > 30 else "minecraft:stone"
    return AIR


class Place:
    """Ein Bauwerk samt Gelände ringsum: `cells` = Nummern in `states` (Texte wie „minecraft:oak_stairs[facing=east,…]“)."""
    MARGIN = 4

    def __init__(self, name: str, origin, cells: np.ndarray, states: list, ground: str, depth=0, turn=0, land=None, water=None, holds=None, sea=None):
        """`cells`: −1 = dort steht, was die Welt hat; `holds`: {Stelle: Angaben der Blockentität}."""
        self.name, self.ground, self.holds = name, ground, holds or {}
        m, up = self.MARGIN, 6
        x0, y0, z0 = origin
        sx, sy, sz = cells.shape
        top = {"rock": 34, "coast": 14, "seabed": 4}.get(ground, 3)
        low, high = y0 - 3, max(y0 + sy + up, top + 1)
        if ground in ("land", "edge", "coast", "lava", "water") and land is None:
            low, high = min(low, -4), max(high, 5)
        self.origin = (x0 - m, low, z0 - m)
        self.states = [*states]
        known = {}

        def number(state):
            if state not in known:
                known[state] = len(self.states)
                self.states.append(state)
            return known[state]

        size = (sx + 2 * m, high - low, sz + 2 * m)
        field = np.zeros(size, np.int32)
        for iy in range(size[1]):
            dy = low + iy
            if land is not None:
                xs, zs = np.meshgrid(np.arange(size[0]) + self.origin[0], np.arange(size[2]) + self.origin[2], indexing="ij")
                height = land(xs, zs)
                field[:, iy] = np.where(dy > height, number(AIR if sea is None or dy >= sea else "minecraft:water[level=0]"), number("minecraft:dirt"))
            elif ground in ("coast", "edge", "lava"):
                # (Uferbauten sind viermal gedreht: `turn` Vierteldrehungen; die Seeseite liegt sonst im Süden)
                for ix in range(size[0]):
                    for iz in range(size[2]):
                        dx, dz = self.origin[0] + ix, self.origin[2] + iz
                        for _ in range((4 - turn) % 4):
                            dx, dz = -dz, dx
                        field[ix, iy, iz] = number(ground_state(ground, dx, dy, dz, depth))
            else:
                field[:, iy] = number(ground_state(ground, 0, dy, 0, depth))
        view = field[m:m + sx, y0 - low:y0 - low + sy, m:m + sz]
        np.copyto(view, cells, where=cells >= 0)
        if water is not None and water.any():
            # Wasser im selben Block: derselbe Zustand, nur nass
            for i in np.unique(cells[water & (cells >= 0)]):
                wet = number(states[i][:-1] + ",waterlogged=true]" if states[i].endswith("]") else states[i] + "[waterlogged=true]")
                view[water & (cells == i)] = wet
        self.cells = field
        self.inner = (m, y0 - low, m, m + sx - 1, y0 - low + sy - 1, m + sz - 1)

    def at(self, cell) -> tuple:
        return tuple(int(a + o) for a, o in zip(cell, self.origin))

    def state(self, x, y, z) -> str:
        c = self.cells
        return self.states[c[x, y, z]] if 0 <= x < c.shape[0] and 0 <= y < c.shape[1] and 0 <= z < c.shape[2] else AIR


# ==================================================================================================================== Ziele
CONTAINER = re.compile(r"^(?:chest|trapped_chest|barrel|(?:\w+_)?copper_chest|\w*shulker_box|decorated_pot|vault)$")
WORK = re.compile(r"^(?:crafting_table|furnace|lit_furnace|blast_furnace|lit_blast_furnace|smoker|lit_smoker|smithing_table|stonecutter|stonecutter_block|loom|cartography_table|fletching_table|"
                  r"brewing_stand|enchanting_table|(?:chipped_|damaged_)?anvil|grindstone|lectern|composter|(?:\w+_)?cauldron|jukebox|bell)$")
#: Eigene Blöcke, an denen man etwas tut
OWN_WORK = {"magic_table", "map_table", "tailor_table", "brew_kettle", "fermenting_barrel", "still", "smokehouse", "kitchen_stove", "bake_oven", "cutting_board", "rune_forge", "smithing_anvil",
            "inn_register", "jail_ledger", "recruitment_table", "mercenary_board", "wanted_board", "tourney_board", "glass_bench", "field_kitchen", "market_stall", "smithing_anvil"}
OWN_CALL = {"arena_seal", "atoll_core", "clock_heart", "creator_altar", "dragon_lair_core", "error_core", "flame_altar", "glut_anvil", "hoard_seal", "keeper_stone", "kraken_core", "organ_desk",
            "raven_banner", "serpent_altar", "shadow_throne_core", "soul_bell", "stage_hat", "starstone", "throne_seal", "void_throne", "weaver_nest", "witch_cauldron", "seal_socket", "seal_plate",
            "symbol_stone", "golden_idol", "sacrifice_altar", "wishing_well", "revive_shrine", "waystone", "dungeon_gate", "tide_gate", "ancient_mirror", "return_mirror", "fae_portal", "temple_door",
            "abyss_rift", "void_rift", "loose_book", "dungeon_locked_chest", "crystal_ball", "lift_crystal", "float_crystal"}
SOFT_ABOVE = re.compile(r"^minecraft:(?:dirt|coarse_dirt|grass_block|podzol|sand|red_sand|gravel|rooted_dirt|dirt_with_roots|mud|mycelium)(?:\[|$)")
IRON = re.compile(r"^minecraft:iron_(?:trap)?door\[")
SWITCH = re.compile(r"^minecraft:(?:\w*button|lever|\w*pressure_plate)(?:\[|$)")
SECRET = re.compile(rf"^{MOD}:(?:secret_(?:stone_bricks|mossy_stone_bricks|deepslate_bricks|bricks|shelf)|step_stone)(?:\[|$)")
LIFT = re.compile(rf"^{MOD}:lift_crystal(?:\[|$)")
RUG = re.compile(r":(?:\w*carpet|\w+_rug)(?:\[|$)")
FLAPS = re.compile(r"^(?!minecraft:iron_)\w+:\w*trapdoor(?:\[|$)")
PULL = re.compile(rf"^{MOD}:(?:loose_book|torch_sconce|candle_sconce)(?:\[|$)")


def where(place: Place, pattern) -> np.ndarray:
    """Alle Stellen, deren Zustand auf das Muster passt."""
    fits = np.array([bool(pattern.search(s) if hasattr(pattern, "search") else pattern(s)) for s in place.states])
    return np.argwhere(fits[place.cells])


def short(state: str) -> str:
    return state.partition("[")[0].split(":")[1]


def is_climb(forms: Forms, place: Place, bedrock: bool) -> np.ndarray:
    return np.array([bool(forms.of(s, bedrock)[2] & CLIMB) for s in place.states])


def head_piece(state: str) -> bool:
    return "head_piece_bit=true" in state or "part=head" in state or "minecraft:multi_block_part=1" in state


def targets(place: Place, forms: Forms, bedrock: bool) -> list:
    """[(Art, Name, Stelle)] im Bauwerk (Stellen im Feld)."""
    out = []
    kinds = {}
    for i, s in enumerate(place.states):
        name, p = parse(s)
        space, n = name.split(":")
        if space == "minecraft":
            kind = ("Truhe" if CONTAINER.match(n) else "Arbeitsplatz" if WORK.match(n) else "Bett" if n.endswith("bed") and head_piece(s) else
                    "Tür" if n.endswith("door") and not n.endswith("trapdoor") and p.get("upper_block_bit", p.get("half")) not in ("true", "upper") else None)
        else:
            classes = forms.classes.get(name, set())
            kind = ("Arbeitsplatz" if n in OWN_WORK else "Rufstein" if n in OWN_CALL else "Bett" if "AbstractBedBlock" in classes and head_piece(s) else
                    "Tür" if "DoorBlock" in classes and p.get("half", p.get("minecraft:vertical_half", p.get("upper_block_bit", "lower"))) not in ("upper", "top", "true")
                    and p.get("minecraft:multi_block_part", "0") == "0" else None)
        if kind:
            kinds[i] = (kind, n)
    a, b = place.inner[:3], place.inner[3:]
    region = place.cells[a[0]:b[0] + 1, a[1]:b[1] + 1, a[2]:b[2] + 1]
    if kinds:
        for x, y, z in np.argwhere(np.isin(region, list(kinds))):
            cell = (int(x + a[0]), int(y + a[1]), int(z + a[2]))
            kind, n = kinds[int(place.cells[cell])]
            if kind == "Truhe":
                if place.at(cell) not in place.holds:
                    continue                # leer: Zierrat
                if SOFT_ABOVE.match(place.state(cell[0], cell[1] + 1, cell[2])):
                    continue                # vergraben: Den Schatz will man ausgraben
            out.append((kind, n, cell))
    return out


# ==================================================================================================================== Begehen
class Walk:
    """Alles, was ein Rundgang ergab."""

    def __init__(self, forms: Forms, place: Place, bedrock: bool, height=2880, drop=3):
        self.forms, self.place, self.bedrock, self.lib = forms, place, bedrock, engine()
        self._open(place)
        table = [forms.of(s, bedrock) for s in place.states]
        scale = lambda found: [[round(v * 100) for v in b] for b in found]  # noqa: E731
        first, all_boxes, sight_first, sight = [0], [], [0], []
        for solid, outline, _ in table:
            all_boxes += scale(solid)
            first.append(len(all_boxes))
            sight += scale(outline)
            sight_first.append(len(sight))
        keep = lambda rows, kind, shape=None: np.ascontiguousarray(np.array(rows if len(rows) else [[0] * 6], kind))  # noqa: E731
        self.flags = np.array([f | (FREE if not solid else 0) * 0 for solid, _, f in table], np.uint8)
        self.arrays = (np.ascontiguousarray(place.cells.astype(np.uint16)), keep(first, np.int32), keep(all_boxes, np.int32), keep(sight_first, np.int32), keep(sight, np.int32), self.flags)
        sx, sy, sz = place.cells.shape
        self.world = World(sx, sy, sz, *(a.ctypes.data for a in self.arrays), (C.c_int32 * 6)(*place.inner), 900 if bedrock else 960, 2000, height, drop * BLOCK)

    def _open(self, place: Place) -> None:
        """Eiserne Türen mit Schalter daneben und Geheimgänge, die ein verborgener Schalter bewegt, stehen für ihn offen."""
        cells, number = place.cells, {}

        def set_to(cell, state):
            if state not in number:
                number[state] = len(place.states)
                place.states.append(state)
            cells[tuple(cell)] = number[state]

        # über einem Hubkristall steigt man auf (zweieinhalb Blöcke ringsum, zwanzig hoch: abyss/GravityField.java)
        for x, y, z in where(place, LIFT):
            for dx in range(-2, 3):
                for dz in range(-2, 3):
                    for k in range(y, min(y + 21, cells.shape[1])):
                        if dx * dx + dz * dz > 6 or not (0 <= x + dx < cells.shape[0] and 0 <= z + dz < cells.shape[2]):
                            break
                        if place.state(x + dx, k, z + dz) == AIR:
                            set_to((x + dx, k, z + dz), "auftrieb:luft")
        iron = where(place, IRON)
        if len(iron):
            switches = where(place, SWITCH)
            for cell in iron:
                if len(switches) and (np.abs(switches - cell).max(axis=1) <= 2).any():
                    set_to(cell, AIR)
        # ein Teppich oder Fell über einer Klappe: Wer es hebt, findet sie
        for x, y, z in where(place, RUG):
            if y and FLAPS.match(place.state(x, y - 1, z)):
                set_to((x, y, z), AIR)
        secret = where(place, SECRET)
        if len(secret):
            pulls = where(place, PULL)
            for cell in secret:
                if not len(pulls) or not (np.abs(pulls - cell).max(axis=1) <= 6).any():
                    continue
                state = place.state(*cell)
                if "step_stone" not in state:
                    set_to(cell, AIR)
                    continue
                facing = parse(state)[1].get("facing") or parse(state)[1].get("minecraft:cardinal_direction", "north")
                step = (cell[0] + SIDES[facing][0], cell[1], cell[2] + SIDES[facing][1])
                if place.state(*step).partition("[")[0] == AIR:
                    # (eine ausgefahrene Stufe: zum Trittstein schräg darüber hin, vom schräg darunter weg – StepStoneBlock.climb)
                    def stone(up, side, cell=cell, facing=facing):
                        there = place.state(cell[0] + SIDES[side][0], cell[1] + up, cell[2] + SIDES[side][1])
                        return "step_stone" in there and facing in (parse(there)[1].get("facing"), parse(there)[1].get("minecraft:cardinal_direction"))
                    left, right = LEFT[facing], RIGHT[facing]
                    climb = left if stone(1, left) else right if stone(1, right) else right if stone(-1, left) else left if stone(-1, right) else BACK[facing]
                    set_to(step, f"minecraft:stone_brick_stairs[facing={climb},half=bottom,shape=straight]" if not self.bedrock else
                           f"minecraft:stone_brick_stairs[minecraft:corner=none,upside_down_bit=false,weirdo_direction={BED_STAIRS.index(climb)}]")

    # ------------------------------------------------------------------------------------------------ Stellen
    def _take(self, pointer, n) -> np.ndarray:
        out = np.ctypeslib.as_array(pointer, (n,)).copy() if n else np.zeros(0, np.uint64)
        self.lib.release(pointer)
        return out

    def begin(self, mode: int, low=-10 ** 9, high=10 ** 9) -> np.ndarray:
        p = C.POINTER(C.c_uint64)()
        return self._take(p, self.lib.begin(self.world, mode, low, high, C.byref(p)))

    def explore(self, starts: np.ndarray, jumps: int, limit=30_000_000) -> np.ndarray:
        p = C.POINTER(C.c_uint64)()
        starts = np.ascontiguousarray(starts.astype(np.uint64))
        return self._take(p, self.lib.explore(self.world, starts.ctypes.data, len(starts), jumps, limit, C.byref(p), None))

    def route(self, starts: np.ndarray, goal, jumps=0) -> list | None:
        """Der kürzeste Weg von einem der Anfänge zu einer Stelle, für die `goal(ix, iz, f)` wahr ist: [(ix, iz, f)] in halben Blöcken und 1/1600 Höhe."""
        p, q = C.POINTER(C.c_uint64)(), C.POINTER(C.c_int32)()
        starts = np.ascontiguousarray(starts.astype(np.uint64))
        n = self.lib.explore(self.world, starts.ctypes.data, len(starts), jumps, 30_000_000, C.byref(p), C.byref(q))
        back = np.ctypeslib.as_array(q, (n,)).copy()
        self.lib.release(q)
        spots = self._take(p, n)
        ix, iz, f = (spots >> np.uint64(44)).astype(np.int64), (spots >> np.uint64(28) & np.uint64(0xFFFF)).astype(np.int64), (spots & np.uint64(0xFFFFFFF)).astype(np.int64) - KEY_F
        hit = np.flatnonzero(goal(ix, iz, f))
        if not len(hit):
            return None
        out, at = [], int(hit[0])
        while at >= 0:
            out.append((int(ix[at]), int(iz[at]), int(f[at])))
            at = int(back[at])
        return out[::-1]

    def reach(self, spots: np.ndarray, found: list) -> np.ndarray:
        """Je Ziel: greift er es von einer der Stellen aus?"""
        if not found or not len(spots):
            return np.zeros(len(found), bool)
        rows = []
        for _, _, cell in found:
            sight = self.forms.of(self.place.state(*cell), self.bedrock)[1]
            rows.append([*cell, round(100 * max([b[4] for b in sight] or [16]))])
        rows, out = np.ascontiguousarray(np.array(rows, np.int32)), np.zeros(len(found), np.uint8)
        spots = np.ascontiguousarray(spots)
        self.lib.reach(self.world, spots.ctypes.data, len(spots), rows.ctypes.data, len(rows), out.ctypes.data)
        return out > 0

    def feet(self, spots: np.ndarray) -> np.ndarray:
        out = np.zeros(self.place.cells.shape, np.uint8)
        spots = np.ascontiguousarray(spots)
        if len(spots):
            self.lib.feet(self.world, spots.ctypes.data, len(spots), out.ctypes.data)
        return out > 0

    def stand(self, x, y, z):
        """Höhe der Füße in diesem Block (Mitte) oder None."""
        f = self.lib.stand(self.world, int(x), int(y), int(z))
        return None if f < -10 ** 8 else f

    def clear(self, x0, y0, z0, x1, y1, z1, shut=1) -> bool:
        return bool(self.lib.is_clear(self.world, *(int(v) for v in (x0, y0, z0, x1, y1, z1)), shut))


KEY_F = 0x100000


def spot(ix, iz, f) -> int:
    return ix << 44 | iz << 28 | f + KEY_F


class Tour:
    """Ein ganzer Rundgang: von außen (oder vom Eingang), mit und ohne Springen, geduckt; dazu, was unerreichbar blieb."""

    def __init__(self, forms: Forms, place: Place, bedrock: bool, entrances=(), only=False):
        """`entrances`: Stellen, an denen er beginnt, wenn er von außen nichts erreicht (`only`: in jedem Fall)."""
        self.walk = walk = Walk(forms, place, bedrock)
        self.place, self.forms, self.bedrock = place, forms, bedrock
        self.targets = targets(place, forms, bedrock)
        starts = walk.begin(0)
        if only:
            starts = np.array([spot(2 * x + 1, 2 * z + 1, f) for x, y, z in entrances if (f := walk.stand(x, y, z)) is not None], np.uint64)
        self.inside = False
        self.any = walk.explore(starts, 2) if len(starts) else starts
        got = walk.reach(self.any, self.targets)
        inner = self._inner(self.any)
        # von außen kommt er nicht hinein: ab dem Eingang, sonst ab der größten zusammenhängenden Fläche darin
        if not only and ((len(self.targets) and not got.any()) or not inner):
            begin = [spot(2 * x + 1, 2 * z + 1, f) for x, y, z in entrances if (f := walk.stand(x, y, z)) is not None]
            best, best_got = None, got
            if begin:
                best = walk.explore(np.array(begin, np.uint64), 2)
                best_got = walk.reach(best, self.targets)
            if best is None or (len(self.targets) and not best_got.any()):
                best, best_got = self._largest(got)
            if best is not None and (best_got.any() if len(self.targets) else len(best) > inner):
                self.any, got, self.inside, starts = best, best_got, True, best[:1]
        self.starts, self.got = starts, got
        self.easy = walk.explore(starts, 1)
        self.easy_got = walk.reach(self.easy, self.targets)
        self.never = walk.explore(starts, 0)
        #: Je Ziel, das er so nicht erreicht: was es bräuchte
        self.how = {}
        for what, height, drop, jumps in (("nur mit Weitsprung", 2880, 3, 3), ("nur geduckt", 2400, 3, 3), ("nur mit tiefem Sturz", 2400, 32, 3)):
            rest = [i for i in range(len(got)) if not got[i] and i not in self.how]
            if not rest:
                break
            other = Walk(forms, place, bedrock, height, drop)
            more = other.reach(other.explore(self.any, jumps), [self.targets[i] for i in rest])
            self.how.update({i: what for i, reached in zip(rest, more) if reached})
        self.any_feet, self.easy_feet, self.never_feet = walk.feet(self.any), walk.feet(self.easy), walk.feet(self.never)

    def _inner(self, spots) -> int:
        """Zahl der Stellen im Bauwerk selbst."""
        if not len(spots):
            return 0
        a, b = self.place.inner[:3], self.place.inner[3:]
        x, z = (spots >> np.uint64(44)).astype(np.int64) // 2, (spots >> np.uint64(28) & np.uint64(0xFFFF)).astype(np.int64) // 2
        return int(((x >= a[0]) & (x <= b[0]) & (z >= a[2]) & (z <= b[2])).sum())

    def _largest(self, got):
        """Die Fläche, von der aus er am meisten erreicht (schwebende und verborgene Bauwerke)."""
        walk, seen, best = self.walk, np.zeros(self.place.cells.shape, bool), (None, got)
        tops = walk.begin(1)
        more = [t for t in tops]
        # auch die Böden im Innern: je Säule jede Standfläche in der Mitte des Blocks
        a, b = self.place.inner[:3], self.place.inner[3:]
        for x in range(a[0], b[0] + 1, 3):
            for z in range(a[2], b[2] + 1, 3):
                for y in range(a[1], b[1] + 1):
                    f = walk.stand(x, y, z)
                    if f is not None and f // BLOCK == y:
                        more.append(spot(2 * x + 1, 2 * z + 1, f))
        score = (-1, -1)
        for start in more:
            x, z, f = int(start) >> 45, (int(start) >> 29) & 0x7FFF, (int(start) & 0xFFFFFFF) - KEY_F
            cell = (x, min(self.place.cells.shape[1] - 1, (f + 16) // BLOCK), z)
            if x >= seen.shape[0] or z >= seen.shape[2] or seen[cell]:
                continue
            spots = walk.explore(np.array([start], np.uint64), 2)
            seen |= walk.feet(spots)
            seen[cell] = True
            here = walk.reach(spots, self.targets)
            if (int(here.sum()), len(spots)) > score:
                score, best = (int(here.sum()), len(spots)), (spots, here)
        return best

    # ------------------------------------------------------------------------------------------------ Treppen (wie WalkAudit.stairs)
    @staticmethod
    def _step(state: str):
        """Wohin eine gerade untere Stufe ansteigt, sonst None."""
        name, p = parse(state)
        if not name.endswith("_stairs") and name != f"{MOD}:secret_step":
            return None
        if "weirdo_direction" in p:
            return BED_STAIRS[int(p["weirdo_direction"])] if p.get("upside_down_bit") != "true" and p.get("minecraft:corner", "none") == "none" else None
        if "facing" in p:
            return p["facing"] if p.get("half") == "bottom" and p.get("shape") == "straight" else None
        if "minecraft:cardinal_direction" in p:          # eigene Treppen in Bedrock
            return OWN_UP[p["minecraft:cardinal_direction"]] if p.get("minecraft:vertical_half") == "bottom" and p.get("minecraft:corner", "none") in ("none", "straight") else None
        return None

    def stairs(self) -> list:
        """[(Stelle, Meldung)]: jede Treppe aus mindestens zwei Stufen, die man nicht ohne Springen hinaufkommt."""
        place, walk, out = self.place, self.walk, []
        up_of = [self._step(s) for s in place.states]
        turned = [bool(re.search(r"_stairs\[", s)) and "upside_down_bit=true" not in s and "half=top" not in s and "vertical_half=top" not in s for s in place.states]
        cells = place.cells
        shape = cells.shape
        inside = lambda c: all(0 <= v < n for v, n in zip(c, shape))  # noqa: E731
        up_at = lambda c: up_of[cells[c]] if inside(c) else None  # noqa: E731
        turn = lambda c: turned[cells[c]] if inside(c) else False  # noqa: E731
        a, b = place.inner[:3], place.inner[3:]
        region = np.isin(cells, [i for i, u in enumerate(up_of) if u])
        for x, y, z in np.argwhere(region):
            first = (int(x), int(y), int(z))
            if not all(lo <= v <= hi for v, lo, hi in zip(first, a, b)):
                continue
            up = up_at(first)
            dx, dz = SIDES[up]
            if up_at((x - dx, y - 1, z - dz)) == up:
                continue
            run = []
            s = first
            while up_at(s) == up and len(run) < 64:
                run.append(s)
                s = (s[0] + dx, s[1] + 1, s[2] + dz)
            if len(run) < 2 or self._width(first, up, up_at) > 3:
                continue
            right = SIDES[RIGHT[up]]
            left = SIDES[LEFT[up]]
            approach = (first[0] - dx, first[1], first[2] - dz)
            near = [approach, (approach[0] + right[0], approach[1], approach[2] + right[1]), (approach[0] + left[0], approach[1], approach[2] + left[1]),
                    (first[0] + right[0], first[1], first[2] + right[1]), (first[0] + left[0], first[1], first[2] + left[1])]
            used = lambda c: inside(c) and self.never_feet[c]  # noqa: E731
            if not any(used(c) for c in near) and not any(used(st) or used((st[0], st[1] + 1, st[2])) for st in run):
                continue
            last = run[-1]
            exits = []
            for d in (up, RIGHT[up], LEFT[up]):
                ex, ez = SIDES[d]
                side, n = (last[0] + ex, last[1], last[2] + ez), 0
                while d != up and n < 3 and up_at(side) == up:
                    beyond = (side[0] + dx, side[1] + 1, side[2] + dz)
                    if turn(beyond):
                        exits.append(beyond)
                    side, n = (side[0] + ex, side[1], side[2] + ez), n + 1
                e = (side[0], side[1] + 1, side[2])
                if up_at((e[0], e[1] - 1, e[2])) != up and (self._free(e, (last[1] + 1) * BLOCK) or turn(e)):
                    exits.append(e)
            low, high = first[1] * BLOCK, (last[1] + 1) * BLOCK
            if self._free(approach, low):
                if exits and not self._walks(approach, low, exits, high):
                    out.append((first, f"Treppe nicht begehbar ({len(run)} Stufen, {self._why(run, up)})"))
                elif exits and inside(approach) and not self.easy_feet[approach[0], max(0, approach[1] - 1):approach[1] + 1, approach[2]].any():       # (ein Pfad liegt etwas tiefer)
                    out.append((first, f"Treppe nur mit Springen zu betreten ({len(run)} Stufen)"))
        return out

    def _width(self, first, up, up_at) -> int:
        n = 1
        for side in (RIGHT[up], LEFT[up]):
            dx, dz = SIDES[side]
            for k in range(1, 5):
                if up_at((first[0] + dx * k, first[1], first[2] + dz * k)) != up:
                    break
                n += 1
        return n

    def _free(self, cell, level) -> bool:
        """Kann er in diesem Block etwa auf Höhe `level` stehen?"""
        x, y, z = cell
        cx, cz = x * BLOCK + 800, z * BLOCK + 800
        # (ein Boden bis eine halbe Stufe höher zählt; tiefer als 0,2 heißt: hier ist kein Antritt, etwa mitten in einer Wendeltreppe)
        f = self.walk.lib.floor_at(self.walk.world, cx, cz, level + 958, 958 + 320, 1)
        return f > -10 ** 8 and self.walk.clear(cx - 480, f, cz - 480, cx + 480, f + 2880, cz + 480)

    def _walks(self, approach, low, exits, high) -> bool:
        """Kommt er ohne Springen von unten nach oben?"""
        x, _, z = approach
        starts = []
        for ix in range(2 * x, 2 * x + 3):
            for iz in range(2 * z, 2 * z + 3):
                cx, cz = ix * 800, iz * 800
                f = self.walk.lib.floor_at(self.walk.world, cx, cz, low + 160, 2400, 1)
                if f > -10 ** 8 and self.walk.clear(cx - 480, f, cz - 480, cx + 480, f + 2880, cz + 480):
                    starts.append(spot(ix, iz, f))
        if not starts:
            return False
        spots = self.walk.explore(np.array(starts, np.uint64), 0, 400_000)
        bx, bz = (spots >> np.uint64(44)).astype(np.int64) // 2, (spots >> np.uint64(28) & np.uint64(0xFFFF)).astype(np.int64) // 2
        up = (spots & np.uint64(0xFFFFFFF)).astype(np.int64) - KEY_F >= high - 320
        return any((up & (bx == e[0]) & (bz == e[2])).any() for e in exits)

    def _why(self, run, up) -> str:
        dx, dz = SIDES[up]
        for i, s in enumerate(run):
            for ahead, feet in ((0.0, 1.0), (0.5, 1.5 if i + 1 < len(run) else 1.0)):
                cx, cz, f = int((s[0] + .5 + dx * ahead) * BLOCK), int((s[2] + .5 + dz * ahead) * BLOCK), int((s[1] + feet) * BLOCK)
                if not self.walk.clear(cx - 480, f, cz - 480, cx + 480, f + 2880, cz + 480):
                    for y in range((f + 16) // BLOCK, (f + 2880) // BLOCK + 1):
                        for ax in (cx - 480, cx + 479):
                            for az in (cz - 480, cz + 479):
                                c = (ax // BLOCK, y, az // BLOCK)
                                if self.forms.of(self.place.state(*c), self.bedrock)[0]:
                                    return f"Kopf stößt über Stufe {i + 1} an {short(self.place.state(*c))}"
        return "kein Durchgang"

    # ------------------------------------------------------------------------------------------------ Leitern, Türen, Stockwerke
    def ladders(self) -> list:
        """[(unterste Sprosse, Meldung)]: Leitern, an denen er unten nicht ansetzen oder oben nicht ankommen kann."""
        place, out = self.place, []
        climb = np.array([bool(re.match(r"minecraft:ladder(\[|$)", s)) for s in place.states])[place.cells]
        start = climb.copy()
        start[:, 1:] &= ~climb[:, :-1]
        for x, y, z in np.argwhere(start):
            top = y
            while top + 1 < climb.shape[1] and climb[x, top + 1, z]:
                top += 1
            if top - y < 1:
                continue
            low, high = self.any_feet[x, y, z], self.any_feet[x, top, z] or (top + 1 < climb.shape[1] and self.any_feet[x, top + 1, z])
            if low and high:
                continue
            if self.any_feet[x, y:top + 1, z].any() or self._beside(x, y, z) or self._beside(x, top + 1, z):
                out.append(((int(x), int(y), int(z)), f"Leiter ({top - y + 1} Sprossen): " + ("oben kommt man nicht an" if low else "unten kommt man nicht hin")))
        return out

    def _beside(self, x, y, z) -> bool:
        f = self.any_feet
        return any(0 <= x + dx < f.shape[0] and 0 <= z + dz < f.shape[2] and 0 <= y < f.shape[1] and f[x + dx, y, z + dz] for dx, dz in SIDES.values())

    def rooms(self, least=6) -> list:
        """[(Stelle, Größe)]: überdachte Räume (mindestens zwei mal zwei Felder, 2,5 Blöcke hoch), in denen er nie war. (WalkCheck.unreachedRoom)"""
        place, forms, bedrock = self.place, self.forms, self.bedrock
        solid = np.array([forms.of(s, bedrock)[0] == FULL and not forms.of(s, bedrock)[2] & HAZARD for s in place.states])[place.cells]
        empty = np.array([not forms.of(s, bedrock)[0] and not forms.of(s, bedrock)[2] & (WET | HAZARD) for s in place.states])[place.cells]
        blocked = ~empty
        a, b = place.inner[:3], place.inner[3:]
        built = np.array([bool(forms.of(s, bedrock)[2] & ROOF) and not re.search(r"wool|hay_block|bookshelf|barrel|chest|table|furnace|planks_never", s) for s in place.states])[place.cells]
        floor = np.zeros(place.cells.shape, bool)
        floor[:, 1:-2] = solid[:, :-3] & built[:, :-3] & empty[:, 1:-2] & empty[:, 2:-1] & empty[:, 3:]
        over = np.zeros(place.cells.shape, bool)
        run = np.zeros((place.cells.shape[0], place.cells.shape[2]), bool)
        for y in range(place.cells.shape[1] - 1, -1, -1):
            over[:, y] = run
            run = run | blocked[:, y]
        floor &= over
        mask = np.zeros_like(floor)
        mask[a[0]:b[0] + 1, a[1]:b[1] + 1, a[2]:b[2] + 1] = True
        floor &= mask
        from scipy import ndimage
        flat = np.zeros((3, 3, 3), int)
        flat[1, 1, 1] = flat[0, 1, 1] = flat[2, 1, 1] = flat[1, 1, 0] = flat[1, 1, 2] = 1
        label, count = ndimage.label(floor, structure=flat)
        out = []
        if not count:
            return out
        sizes = np.bincount(label.ravel())
        been = np.bincount(label[self.any_feet & floor], minlength=count + 1)
        easy = np.bincount(label[self.easy_feet & floor], minlength=count + 1)
        for k in range(1, count + 1):
            if sizes[k] < least or easy[k]:
                continue
            spots = np.argwhere(label == k)
            square = {(int(x), int(z)) for x, _, z in spots}
            if any((x + 1, z) in square and (x, z + 1) in square and (x + 1, z + 1) in square for x, z in square):
                out.append((tuple(int(v) for v in spots[len(spots) // 2]), int(sizes[k]), bool(been[k])))
        return out


#: Eigene Treppen: Zustand in Bedrock -> wohin sie steigt (aus dem Umwandler abgeleitet, siehe `learn`)
OWN_UP = {"north": "north", "south": "south", "east": "east", "west": "west"}


def learn(forms: Forms) -> None:
    """Welcher Zustand einer eigenen Treppe steigt wohin? (fragt den Umwandler, statt es zu wissen)"""
    from kaw.blockstates import bedrock_state
    name = next(n for n in forms.ctx.blocks if n.endswith("_stairs"))
    for facing in SIDES:
        _, states = bedrock_state(forms.ctx, name, {**forms.ctx.blocks[name]["default"], "facing": facing})
        OWN_UP[states["minecraft:cardinal_direction"]] = facing


# ==================================================================================================================== Bauwerke einlesen
def text(name: str, states) -> str:
    """Ein Bedrock-Zustand als Text."""
    inner = ",".join(f"{k}={str(bool(v)).lower() if isinstance(v, bool) else v}" for k, v in states)
    return f"{name}[{inner}]" if inner else name


#: Zustände, die in den Dateien als Byte stehen: Dort ist 1 wahr
BITS = re.compile(r"(?:_bit$|^minecraft:connection_|^hanging$|^lit$|^extinguished$|^bloom$|^ominous$|^tip$|^active$|^can_summon$|^drag_down$|^natural$)")


class Pack:
    """Die Bauwerke eines gebauten Pakets, aus ihren Kacheln zusammengesetzt."""

    def __init__(self, folder: Path, forms: Forms):
        self.folder, self.forms = folder / "bp/structures/kaw", forms
        self.sites = structures.read_sites((folder / "bp/scripts/world/generated/sites.js").read_text(encoding="utf-8"))
        self.flags = {}
        for name, block in forms.files.items():
            self.flags[name] = {k for k, v in block["description"].get("states", {}).items() if isinstance(v, list) and all(isinstance(e, bool) for e in v)}

    def state(self, name: str, states) -> str:
        """Bytes werden wieder zu Wahrheitswerten."""
        own = self.flags.get(name)
        return text(name, [(k, bool(v) if (k in own if own is not None and not k.startswith("minecraft:") else BITS.search(k)) and v in (0, 1) else v) for k, v in states])

    def assemble(self, name: str, tiles: list, box) -> tuple:
        """Setzt Kacheln zusammen: (Ursprung, Feld, Zustände, Wasser, Blockentitäten)."""
        origin = tuple(box[:3])
        cells = np.full([b - a + 1 for a, b in zip(box[:3], box[3:])], -1, np.int32)
        water, states, known, holds = np.zeros(cells.shape, bool), [], {}, {}
        for i, corner in enumerate(tiles):
            piece = mcstructure.read(self.folder / f"{name}_{i}.mcstructure")
            table = np.zeros(len(piece.palette) + 1, np.int32)
            for j, (block, values) in enumerate(piece.palette):
                s = self.state(block, values)
                if s not in known:
                    known[s] = len(states)
                    states.append(s)
                table[j] = known[s]
            table[-1] = -1
            x, y, z = (c - o for c, o in zip(corner, origin))
            sx, sy, sz = piece.blocks.shape
            spot_ = (slice(x, x + sx), slice(y, y + sy), slice(z, z + sz))
            np.copyto(cells[spot_], table[piece.blocks], where=piece.blocks >= 0)
            if piece.water is not None:
                water[spot_] |= piece.water
            for at, data in piece.block_entities.items():
                if data.get("LootTable") or data.get("Items") or data.get("id") == "Vault":
                    holds[tuple(int(a + c) for a, c in zip(at, corner))] = data
        return origin, cells, states, water, holds

    def corners(self, entry, origin, cells, states) -> None:
        """Handgelegte Treppenecken richtet das Script nach dem Setzen (hier stehen sie schon so in der Kachel)."""

    def places(self, wanted) -> "iter":
        """(Art, Nummer, Name, Teil, Eintrag, Boden)"""
        for kind, site in sorted(self.sites.items()):
            for v, spec in enumerate(site["variants"]):
                if wanted and not any(fnmatch.fnmatch(spec["name"], w) or fnmatch.fnmatch(kind, w) for w in wanted):
                    continue
                yield kind, v, spec, site["ground"]


def slope(layout_: str, variant: int):
    """Das Land, auf dem ein Dorf am Hang oder am Ufer gebaut ist (BedrockStructures.terrain)."""
    if layout_ == "hangdorf":
        return lambda x, z: -1 - np.rint((z if variant == 0 else x) * .22 + 2 * np.sin((x if variant == 0 else z) / 14)).astype(int)
    if layout_ == "uferdorf":
        def shore(x, z):
            out, along = (z, x) if variant == 0 else (x, z)
            return np.where(out < 27 + np.trunc(3 * np.sin(along / 9)), -1, np.maximum(-9, -1 - (out - 24) // 3))
        return shore
    return None


def java_place(sample, part=None, land=None, turn=0, sea=None) -> Place:
    """Dasselbe Muster, wie es die Java-Mod baut."""
    if part is None:
        origin, cells = sample.merged()
    else:
        _, _, origin, cells = sample.parts[part]
    holds = {tuple(e["pos"]): e["nbt"] for e in sample.data["block_entities"] if e["nbt"].get("LootTable") or e["nbt"].get("Items") or "config" in e["nbt"]}
    return Place(sample.name, origin, cells, list(sample.data["palette"]), sample.ground, sample.data.get("depth") or 0, turn, land, None, holds, sea)


# ==================================================================================================================== Die Siedlung
def turned_at(r: int, x, z) -> tuple:
    """Dreht eine Stelle eines Bauplans (wie `turn` in scripts/town/plans.js)."""
    return (x, z) if r == 0 else (-z, x) if r == 1 else (-x, -z) if r == 2 else (z, -x)


class Town:
    """Die Entwürfe der eigenen Siedlung (scripts/data/town_plans.js, town_royal.js) und dieselben Pläne aus dem Export der Java-Mod."""

    def __init__(self, folder: Path):
        script = (folder / "bp/scripts/data/town_plans.js").read_text(encoding="utf-8")
        const = lambda name, source=script: json.JSONDecoder().raw_decode(source[source.index(f"export const {name} = ") + len(f"export const {name} = "):])[0]  # noqa: E731
        self.digit = {c: i for i, c in enumerate(const("DIGITS"))}
        self.names, self.states, self.palette, self.plans = const("NAMES"), const("STATES"), const("PALETTE"), const("PLANS")
        self.royal = const("ROYAL", (folder / "bp/scripts/data/town_royal.js").read_text(encoding="utf-8"))
        self.export = {}
        with tarfile.open(structures.BEDROCK / "export/bauplaene.tar.xz") as tar:
            for member in tar:
                if member.name.endswith(".json") and (member.name.startswith("plans/") or member.name == "royal.json"):
                    self.export[Path(member.name).stem] = tar.extractfile(member).read()

    def number(self, text: str, at: int, n: int) -> int:
        value = 0
        for c in text[at:at + n]:
            value = value * len(self.digit) + self.digit[c]
        return value

    def state(self, number: int, r: int) -> str:
        name, _, flags, *turns = self.palette[number]
        turns = [t for t in turns if isinstance(t, str)]
        inner = turns[r] if len(turns) > 1 else turns[0] if turns else ""
        pairs = [(self.states[int(k)], v) for k, v in (p.split("=") for p in inner.split(",") if p)]
        if "w" in flags and self.names[name] != "minecraft:water":
            pairs.append(("waterlogged", "true"))
        return text(self.names[name], pairs)

    def cells(self, plan: dict) -> list:
        """[(x, y, z, Baustein)] eines Entwurfs."""
        x0, y0, z0, x1, _, z1 = plan["box"]
        sx, sz, out = x1 - x0 + 1, z1 - z0 + 1, []
        for i in range(0, len(plan["b"]), 5):
            cell = self.number(plan["b"], i, 3)
            out.append((x0 + cell % sx, y0 + cell // (sx * sz), z0 + cell // sx % sz, self.number(plan["b"], i + 3, 2)))
        return out

    def great(self) -> list:
        """Dasselbe für die Königsburg (Abschnitte von 16 mal 16 Säulen mit einem Rand ringsum, siehe tools/kaw/town.py)."""
        y0, out = self.royal["box"][1], []
        for px, pz, _, _, packed, *_ in self.royal["parts"]:
            for i in range(0, len(packed), 6):
                cell, length, piece = self.number(packed, i, 3), self.number(packed, i + 3, 1) + 1, self.number(packed, i + 4, 2)
                y, rest = divmod(cell, 48 * 48)
                z, x = divmod(rest, 48)
                out += [(px + x - 16 + k, y + y0, pz + z - 16, piece) for k in range(length)]
        return out

    def place(self, name: str, r: int, cells: list, state, chest, floor=-1) -> Place:
        spots = [(*turned_at(r, x, z), y, p) for x, y, z, p in cells]
        low = [min(s[0] for s in spots), min(s[2] for s in spots), min(s[1] for s in spots)]
        high = [max(s[0] for s in spots), max(s[2] for s in spots), max(s[1] for s in spots)]
        field, states, known = np.full([b - a + 1 for a, b in zip(low, high)], -1, np.int32), [], {}
        for x, z, y, p in spots:
            s = known.get(p)
            if s is None:
                value = state(p)
                s = known[p] = states.index(value) if value in states else len(states)
                if s == len(states):
                    states.append(value)
            field[x - low[0], y - low[1], z - low[2]] = s
        holds = {}
        if chest:
            x, z = turned_at(r, chest[0], chest[2])
            holds[x, chest[1], z] = True
        return Place(name, low, field, states, "land", 0, 0, lambda x, z: np.full_like(x, floor), None, holds)

    def tours(self, wanted, turns=(0, 1, 2, 3)):
        """(Name, Rundgang im Paket, Aufruf für Java, Stellen, an denen gearbeitet wird)"""
        fits = lambda name: not wanted or any(fnmatch.fnmatch(name, w) for w in wanted)  # noqa: E731
        for kind, plans in sorted(self.plans.items()):
            for plan in plans:
                key = f"{kind}_{plan['n']}"
                if not fits(f"siedlung/{key}"):
                    continue
                cells = self.cells(plan)
                data = json.loads(self.export[key])
                rows = np.array(data["blocks"], np.int64).reshape(-1, 4).tolist()
                for r in turns:
                    here = self.place(f"siedlung/{key}/{r}", r, cells, lambda p, r=r: self.state(p, r), plan.get("chest"))

                    def java(better, r=r, data=data, rows=rows, plan=plan, key=key):
                        return self.place(f"siedlung/{key}/{r}", r, rows, lambda p: data["palette"][p]["states"][r], plan.get("chest"))
                    spots = [(*turned_at(r, s[0], s[2]), s[1]) for s in (plan.get("work"), plan.get("door")) if s and s[1] >= 0]
                    yield here, java, [(x, y, z) for x, z, y in spots]
        if fits("siedlung/koenigsburg"):
            here = self.place("siedlung/koenigsburg", 0, self.great(), lambda p: self.state(p, 0), None)

            def royal(better):
                data = json.loads(self.export["royal"])
                rows = [(x + k, y, z, p) for x, y, z, p, n in (map(int, run.split()) for run in data["runs"].split(",")) for k in range(n)]
                return self.place("siedlung/koenigsburg", 0, rows, lambda p: data["palette"][p]["states"][0], None)
            x, y, z = self.royal["door"]
            yield here, royal, [(x, y, z)]


# ==================================================================================================================== Dungeons
#: Verborgene Kammern, Treppenräume und Schatzkammern öffnen sich erst später (wie in DungeonRoomGameTests)
LATER = ("SECRET", "STAIRS", "VAULT")


def dungeons(pack: Path, folder: Path, floors: int, seeds=1) -> None:
    """Lässt die Baumeister des Pakets je Bauform einen Dungeon rechnen (begehen_dungeon.mjs)."""
    subprocess.run(["node", HERE / "begehen_dungeon.mjs", pack / "bp/scripts", folder, "--ebenen", str(floors), "--samen", str(seeds)], check=True, stdout=subprocess.DEVNULL)


def dungeon_tours(folder: Path, wanted):
    """(Rundgang, Aufruf für Java, Räume)"""
    for file in sorted(folder.glob("*.json")):
        data = json.loads(file.read_text(encoding="utf-8"))
        name = f"dungeon/{data['name']}"
        if wanted and not any(fnmatch.fnmatch(name, w) for w in wanted):
            continue
        x0, y0, z0, x1, y1, z1 = data["box"]
        cells = np.fromfile(file.with_suffix(".bin"), np.uint16).reshape(x1 - x0 + 1, y1 - y0 + 1, z1 - z0 + 1).astype(np.int32) - 1
        holds = {tuple(c[:3]): True for c in data["chests"]}
        make = lambda which, name=name, cells=cells, data=data, holds=holds: Place(name, (x0, y0, z0), cells, [s[which] for s in data["states"]], "air", 0, 0, None, None, holds)  # noqa: E731
        yield make(1), lambda better, make=make: make(0), data


# ==================================================================================================================== Alles zusammen
class Muster:
    """Die Muster des Exports, roh wie in Java oder mit unseren Ausbesserungen."""

    def __init__(self):
        self.sources = [structures.Source(), structures.Source(structures.GROWTH)]
        self.names = {structures.slug(n): (s, n) for s in self.sources for n in s.names()}
        self.names["mirror_hall"] = self.names["arena/mirror_realm/0"]

    def get(self, name: str, better: bool):
        source, known = self.names[name]
        if better:
            return source.sample(known)
        if structures.pflege and known in structures.pflege.EXTRA:
            known = structures.pflege.EXTRA[known]
        return structures.Sample(known, json.loads(source.files[known + ".json"]()), source.files[known + ".bin"]())


class Judge:
    """Geht ein Bauwerk ab und vergleicht mit Java."""

    def __init__(self, folder: Path, java=False, worst=False):
        self.forms = Forms(folder, worst)
        learn(self.forms)
        self.pack, self.muster = Pack(folder, self.forms), Muster()
        self.java, self.count = java, Counter()

    def tours(self, spec, ground):
        """(Teil, Rundgang im Paket, Aufrufe für Java roh und ausgebessert)"""
        name, turn = spec["name"], spec.get("turn", 0)
        base = re.sub(r"_\d$", "", name) if "turn" in spec else name
        if "parts" not in spec:
            origin, cells, states, water, holds = self.pack.assemble(name, spec["tiles"], spec["box"])
            depth = self.depth(base)
            place = Place(name, origin, cells, states, ground, depth, turn, None, water, holds)

            def java(better):
                sample = self.muster.get(base, better)
                return java_place(structures.turned(sample, turn) if turn else sample, None, None, turn)
            yield None, place, java
            return
        pieces = [(part.get("n", i), part, self.pack.assemble(f"{name}/{part.get('n', i)}", part["tiles"], part["box"])) for i, part in enumerate(spec["parts"])]
        # das ganze Dorf auf dem Land, für das es entworfen ist
        low, high = [min(p["box"][k] for _, p, _ in pieces) for k in range(3)], [max(p["box"][k + 3] for _, p, _ in pieces) for k in range(3)]
        field, wet, states, known, all_holds = np.full([b - a + 1 for a, b in zip(low, high)], -1, np.int32), None, [], {}, {}
        wet = np.zeros(field.shape, bool)
        for _, _, (origin, cells, own, water, holds) in pieces:
            table = np.array([known.setdefault(s, len(known)) for s in own] + [-1], np.int32)
            view = tuple(slice(o - a, o - a + n) for o, a, n in zip(origin, low, cells.shape))
            np.copyto(field[view], table[cells], where=cells >= 0)
            np.copyto(wet[view], water, where=cells >= 0)
            all_holds.update(holds)
        states = list(known)
        variant = int(name[-1]) if name[-1].isdigit() else 0
        shape, sea = slope(spec["layout"], variant), -2 if spec["layout"] == "uferdorf" else None
        flat = shape or (lambda x, z: np.full_like(x, -1))
        # (ein Pfahldorf setzt der Bauhof ein Stück tiefer als im Muster: Stege und Häuser eine Stufe über dem Land statt zwei, siehe `village` in world/build.js)
        sink = "/stilt/" in name
        whole = Place(name, (low[0], low[1] - sink, low[2]), field, states, ground, 0, 0, flat, wet, {(a, b - sink, c): v for (a, b, c), v in all_holds.items()}, sea)

        def java_whole(better):
            return java_place(self.muster.get(base, better), None, flat, 0, sea)
        yield None, whole, java_whole
        if "/stilt/" in name:
            return                  # (Pfahlhäuser betritt man über die Stege des Dorfs)
        for number, part, (origin, cells, states, water, holds) in pieces:
            if "floor" not in part:
                continue
            land = lambda x, z, y=part["floor"]: np.full_like(x, y)  # noqa: E731
            place = Place(f"{name}/{number} ({part['kind']})", origin, cells, states, ground, 0, 0, land, water, holds)

            def java(better, number=number, land=land):
                return java_place(self.muster.get(base, better), number, land)
            yield number, place, java

    def depth(self, name):
        source, known = self.muster.names[name]
        if structures.pflege and known in structures.pflege.EXTRA:
            known = structures.pflege.EXTRA[known]
        return json.loads(source.files[known + ".json"]()).get("depth") or 0

    def look(self, spec, ground) -> list:
        return [self.walk(place, java, ("roh", "besser")) for _, place, java in self.tours(spec, ground)]

    def walk(self, place, java, kinds, spots=()) -> dict:
        """Geht einen Ort ab (`spots`: Stellen, an denen er stehen können muss) und, wenn etwas auffällt, dasselbe in Java."""
        tour = Tour(self.forms, place, True)
        found = self.findings(tour, spots)
        result = {"name": place.name, "inside": tour.inside, "targets": len(tour.targets) + len(spots), "reached": int(tour.got.sum()) + sum(self.near(tour.any_feet, tour, s) for s in spots),
                  "easy": int(tour.easy_got.sum()) + sum(self.near(tour.easy_feet, tour, s) for s in spots), "kinds": dict(Counter([k for k, _, _ in tour.targets] + ["Stelle"] * len(spots))), "found": found}
        if self.java and (found or tour.inside):
            for label in kinds:
                other = Tour(self.forms, java(label != "roh"), False)
                self.compare(result, tour, other, label, spots)
                result["inside_" + label] = other.inside
        return result

    def dungeon(self, place, java, data) -> dict:
        """Ein Dungeon: vom Tor aus jeder Raum (außer denen, die sich erst später öffnen) und jede Truhe darin."""
        doors = [[a - o for a, o in zip(at, place.origin)] for at in data["entrances"]]
        # (tiefere Ebenen: vom Fuß der Treppe; die Treppe selbst gibt der Wächter frei)
        for kind, _, floor, x0, y0, z0, x1, _, z1, *_ in data["rooms"]:
            if kind == "LANDING" and floor:
                doors += [[x - place.origin[0], y0 - place.origin[1], z - place.origin[2]] for x in range(x0 + 2, x1 - 1) for z in range(z0 + 2, z1 - 1)]
        out = None
        for label, spot_ in (("", place), *((("roh", java(False)),) if self.java else ())):
            tour = Tour(self.forms, spot_, not label, doors, True)
            found, rooms = [], 0
            for kind, form, floor, x0, y0, z0, x1, y1, z1, *_ in data["rooms"]:
                a = [v - o for v, o in zip((x0 + 1, y0 - 3, z0 + 1), place.origin)]
                b = [v - o for v, o in zip((x1, y0 + 4, z1), place.origin)]
                view = tuple(slice(max(0, p), q) for p, q in zip(a, b))
                rooms += 1
                if not tour.easy_feet[view].any() and kind not in LATER:
                    found.append({"art": "Raum", "was": f"{kind}/{form}", "wo": (x0, y0, z0), "wie": "nur mit Springen" if tour.any_feet[view].any() else "unerreichbar"})
            later = [[v - o for v, o in zip((r[3], r[4] - 6, r[5]), place.origin)] + [v - o for v, o in zip((r[6], r[7] + 6, r[8]), place.origin)] for r in data["rooms"] if r[0] in LATER]
            for i, (kind, n, cell) in enumerate(tour.targets):
                if not tour.easy_got[i] and not any(all(r[k] <= cell[k] <= r[k + 3] for k in range(3)) for r in later):
                    found.append({"art": kind, "was": n, "wo": place.at(cell), "wie": "nur mit Springen" if tour.got[i] else tour.how.get(i, "unerreichbar")})
            found += [{"art": "Treppe", "was": short(spot_.state(*cell)), "wo": place.at(cell), "wie": message} for cell, message in tour.stairs()]
            found += [{"art": "Leiter", "was": "ladder", "wo": place.at(cell), "wie": message} for cell, message in tour.ladders()]
            if out is None:
                out = {"name": place.name, "inside": tour.inside, "targets": len(tour.targets) + rooms, "reached": 0, "easy": 0, "kinds": dict(Counter([k for k, _, _ in tour.targets] + ["Raum"] * rooms)), "found": found}
                out["reached"] = out["targets"] - sum(f["wie"] not in ("nur mit Springen",) for f in found if f["art"] not in ("Treppe", "Leiter"))
                out["easy"] = out["targets"] - sum(f["art"] not in ("Treppe", "Leiter") for f in found)
            else:
                there = {(f["art"], tuple(f["wo"])): f["wie"] for f in found}
                for f in out["found"]:
                    f[label] = there.get((f["art"], tuple(f["wo"])), "geht")
        return out

    @staticmethod
    def near(feet, tour, at) -> bool:
        """War er mit den Füßen in diesem Block oder gleich daneben?"""
        x, y, z = (a - o for a, o in zip(at, tour.place.origin))
        return any(0 <= x + dx < feet.shape[0] and 0 <= z + dz < feet.shape[2] and feet[x + dx, max(0, y - 1):y + 2, z + dz].any() for dx, dz in ((0, 0), *SIDES.values()))

    def findings(self, tour: Tour, spots=()) -> list:
        """Alles, was nicht zu erreichen, nur geduckt oder drinnen nur mit einem Sprung zu erreichen ist."""
        out, place = [], tour.place
        for at in spots:
            if not self.near(tour.easy_feet, tour, at):
                out.append({"art": "Stelle", "was": "Eingang oder Arbeitsplatz", "wo": tuple(at), "wie": "nur mit Springen" if self.near(tour.any_feet, tour, at) else "unerreichbar"})
        for i, (kind, n, cell) in enumerate(tour.targets):
            if tour.easy_got[i]:
                continue
            how = "nur mit Springen" if tour.got[i] else tour.how.get(i, "unerreichbar")
            out.append({"art": kind, "was": n, "wo": place.at(cell), "wie": how})
        for cell, message in tour.stairs():
            out.append({"art": "Treppe", "was": short(place.state(*cell)), "wo": place.at(cell), "wie": message})
        for cell, message in tour.ladders():
            out.append({"art": "Leiter", "was": "ladder", "wo": place.at(cell), "wie": message})
        for cell, size, jump in tour.rooms():
            out.append({"art": "Raum", "was": f"{size} Felder", "wo": place.at(cell), "wie": "nur mit Springen" if jump else "unerreichbar"})
        return out

    def compare(self, result, tour, other, label, spots=()) -> None:
        """Schreibt zu jedem Fund, wie es in Java steht."""
        mine = {tuple(t[2]): i for i, t in enumerate(other.targets)}
        java = {(f["art"], tuple(f["wo"])): f for f in self.findings(other, spots)}
        been = other.any_feet
        for f in result["found"]:
            cell = tuple(a - o for a, o in zip(f["wo"], other.place.origin))
            if (f["art"], tuple(f["wo"])) in java:
                f[label] = java[f["art"], tuple(f["wo"])]["wie"]
            elif f["art"] in ("Treppe", "Leiter", "Stelle"):
                f[label] = "geht"
            elif f["art"] == "Raum":
                inside = all(0 <= v < n for v, n in zip(cell, been.shape))
                f[label] = "kein solcher Raum" if not inside or not been[cell] else "geht" if other.easy_feet[cell] else "nur mit Springen"
            else:
                f[label] = "geht" if cell in mine else "steht dort nicht"


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("paket", type=Path)
    parser.add_argument("namen", nargs="*")
    parser.add_argument("--java", action="store_true", help="mit der Java-Mod vergleichen")
    parser.add_argument("--json", type=Path, help="alle Ergebnisse in diese Datei (eine Zeile je Bauwerk)")
    parser.add_argument("--was", choices=("alles", "bauwerke", "siedlung", "dungeons"), default="alles")
    parser.add_argument("--ebenen", type=int, default=1, help="so viele Ebenen je Dungeon")
    parser.add_argument("--samen", type=int, default=1, help="so viele Dungeons je Bauform")
    parser.add_argument("--schlimm", action="store_true", help="unsichere Formen von Minecraft-Blöcken (Truhe, Amboss, Lesepult …) als ganze Würfel rechnen")
    parser.add_argument("--teil", default="0/1",help="nur jedes n-te Bauwerk: „0/2“ und „1/2“ zugleich in zwei Prozessen")
    args = parser.parse_args()
    judge = Judge(args.paket, args.java, args.schlimm)
    here, of = map(int, args.teil.split("/"))
    log = args.json.open("w", encoding="utf-8") if args.json else None
    total, kinds, bad = Counter(), Counter(), 0

    def jobs():
        if args.was in ("alles", "bauwerke"):
            for kind, v, spec, ground in judge.pack.places(args.namen):
                yield kind, v, spec["name"], lambda spec=spec, ground=ground: judge.look(spec, ground)
        if args.was in ("alles", "siedlung"):
            town = Town(args.paket)
            for place, java, spots in town.tours(args.namen):
                yield "siedlung", 0, place.name, lambda place=place, java=java, spots=spots: [judge.walk(place, java, ("roh",), spots)]
        if args.was in ("alles", "dungeons"):
            with tempfile.TemporaryDirectory() as folder:
                dungeons(args.paket, Path(folder), args.ebenen, args.samen)
                for place, java, data in dungeon_tours(Path(folder), args.namen):
                    yield "dungeon", 0, place.name, lambda place=place, java=java, data=data: [judge.dungeon(place, java, data)]

    for n, (kind, v, name, run) in enumerate(jobs()):
        if n % of != here:
            continue
        try:
            results = run()
        except Exception as error:  # noqa: BLE001
            print(f"!! {name}: {type(error).__name__}: {error}", flush=True)
            if not log:
                raise
            continue
        for r in results:
            total.update({"Bauwerke": 1, "Ziele": r["targets"], "erreicht": r["reached"], "ohne Springen": r["easy"]})
            kinds.update(r["kinds"])
            bad += bool(r["found"])
            if log:
                log.write(json.dumps({"kind": kind, "variant": v, **r}, ensure_ascii=False) + "\n")
                log.flush()
            else:
                print(f"{r['name']}: {r['reached']}/{r['targets']} Ziele" + (" (innen begonnen)" if r["inside"] else ""))
                for f in r["found"]:
                    print("   ", f["art"], f["was"], f["wo"], "–", f["wie"], *(f"[Java {k}: {f[k]}]" for k in ("roh", "besser") if k in f))
    print(dict(total), dict(kinds), f"{bad} Bauwerke mit Funden")
    return 0


if __name__ == "__main__":
    sys.exit(main())

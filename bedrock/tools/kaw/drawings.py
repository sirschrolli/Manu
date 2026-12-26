"""Bauzeichnungen: Jeder Entwurf der Siedlung schräg von oben, die Tür vorn, in Feder und Tusche – am Bauplan sieht man, was man baut (town/blueprint.js, town/windows.js).
Java zeigt vorher nur den Rahmen in der Welt.

    textures/kaw/gui/bau/<art>_<nummer>             SIZE Punkte groß, durchsichtiger Grund
    textures/kaw/gui/bau/klein/<art>_<nummer>       SMALL mal SMALL, das Symbol für Listen (verkleinert das Spiel die große Zeichnung selbst, lässt es einfach Punkte aus)

Eigene Blöcke tragen ihr eigenes Bild und ihre eigenen Formen. Die Blöcke von Minecraft haben hier nur eine von Hand gewählte Farbe und ein gezeichnetes Muster:
Aus dem Spiel kommt kein Bild ins Paket. Gezeichnet wird einmal je Export und Fassung dieser Datei, danach liegen die Bilder im Zwischenspeicher (KAW_CACHE)."""
import hashlib
import io
import json
import math
import os
import re
import shutil
import tarfile
import tempfile
from functools import lru_cache
from pathlib import Path

import numpy as np
from PIL import Image, ImageChops, ImageFilter

from .common import MOD

HOME = "textures/kaw/gui/bau"
#: So groß ist eine Zeichnung (doppelt so fein wie ihr Platz im Fenster, window_ui.py), so breit bleibt der Rand frei
SIZE, EDGE = (440, 256), 5
#: Seitenlänge der Symbole: genau so viele Punkte hat ihr Platz in einer Reihe am Fernseher
SMALL = 48
#: Punkte je Block beim Zeichnen: quer, in die Tiefe, in die Höhe. Beim Verkleinern wird daraus eine ruhige Fläche
C, S, K = 32, 16, 39
#: Licht von links vorn: oben, vorn, rechts
LIGHT = {"top": 1.08, "front": 0.94, "side": 0.68}
INK, PAPER = (52, 32, 18), (236, 220, 184)
GRASS = "minecraft:grass_block"

DYES = {"white": (226, 226, 220), "orange": (222, 122, 34), "light_blue": (92, 164, 206), "yellow": (232, 190, 62), "lime": (128, 178, 52), "pink": (222, 142, 168), "gray": (84, 88, 92),
        "cyan": (40, 132, 142), "purple": (122, 58, 158), "blue": (60, 74, 156), "brown": (118, 80, 50), "green": (92, 118, 44), "red": (162, 46, 40), "black": (38, 38, 44)}
WOODS = {"dark_oak": (76, 52, 30), "spruce": (122, 90, 54), "birch": (200, 182, 130), "mangrove": (124, 58, 50), "oak": (170, 136, 84)}
#: Was die Blöcke von Minecraft für eine Farbe und welches Muster haben (das erste, was passt, gilt)
TONES = [(re.compile(name), color, look) for name, color, look in (
    ("grass_block|moss_block|sweet_berry", (124, 154, 82), "speck"), ("dirt_path", (158, 132, 80), "speck"), ("farmland", (112, 80, 52), "furrow"), ("podzol|dirt|mud", (132, 98, 68), "speck"),
    ("mossy_(cobble|stone)", (118, 128, 98), "rubble"), ("cobblestone", (134, 132, 128), "rubble"), ("stone_brick", (130, 128, 126), "brick"), ("deepslate", (78, 78, 82), "brick"),
    ("^(red_)?brick", (156, 98, 80), "brick"), ("(coal|iron|copper)_ore", (128, 126, 124), "ore"), ("polished_diorite|calcite", (204, 202, 198), "plain"), ("andesite|tuff", (138, 138, 136), "speck"),
    ("granite|dripstone", (152, 110, 90), "speck"), ("gravel", (138, 132, 130), "speck"), ("red_sand", (190, 110, 50), "speck"), ("sand", (216, 202, 158), "speck"), ("concrete_powder", (36, 38, 44), "plain"),
    ("^stone$|stonecutter|stone_pressure|grindstone", (132, 132, 130), "speck"), ("(smoker|furnace)", (112, 110, 108), "oven"), ("cauldron|anvil", (74, 74, 78), "plain"),
    ("azalea_leaves|flowering_azalea", (112, 134, 70), "leaf"), ("spruce_leaves|spruce_sapling|fern", (74, 106, 66), "leaf"), ("leaves|sapling|azalea|bush|vine", (92, 128, 56), "leaf"),
    ("hay_block|target", (196, 164, 62), "straw"), ("pumpkin", (204, 124, 38), "log"), ("melon", (120, 146, 46), "log"), ("water", (84, 128, 190), "wave"), ("magma|campfire", (206, 104, 38), "speck"),
    ("lantern|candle|bell|gold", (238, 192, 84), "plain"), ("iron_(bars|chain|door|block)|lightning_rod|chain$", (150, 152, 154), "plain"), ("obsidian", (44, 36, 62), "plain"),
    ("quartz|smooth_stone", (206, 202, 194), "plain"), ("terracotta", (158, 98, 72), "plain"), ("rail|lever", (150, 132, 104), "plain"), ("lily_pad", (70, 126, 50), "plain"),
    ("bookshelf", (150, 110, 66), "books"), ("smithing_table", (66, 60, 62), "plain"), ("barrel|composter|chest|crafting|loom|lectern|cartography|brewing|ladder|decorated_pot", (150, 108, 62), "plank"),
    ("wheat", (206, 178, 78), "straw"), ("carrots|potatoes|beetroot", (96, 138, 58), "leaf"))]
#: Blumen: die Farbe ihrer Blüte
FLOWERS = {"poppy": (196, 44, 36), "cornflower": (82, 108, 206), "oxeye_daisy": (236, 236, 226), "white_tulip": (236, 236, 230), "pink_tulip": (226, 160, 190), "red_tulip": (200, 58, 40), "orange_tulip": (224, 132, 40),
           "azure_bluet": (232, 232, 214), "allium": (184, 122, 220), "lily_of_the_valley": (240, 240, 236), "blue_orchid": (70, 170, 220), "dandelion": (244, 212, 60), "rose_bush": (190, 40, 44), "peony": (220, 160, 206),
           "red_mushroom": (200, 50, 46), "garden_rose": (200, 44, 60), "lavender": (150, 112, 206), "barley": (206, 178, 98), "cabbages": (126, 172, 82), "onions": (150, 170, 90), "grapes": (112, 60, 136)}


def parse(state: str) -> tuple[str, dict]:
    name, _, rest = state.partition("[")
    return name, dict(p.split("=") for p in rest.rstrip("]").split(",") if p)


# ---------------------------------------------------------------------------------------------------------------- Farben und Muster
def noise(shape, seed: int) -> np.ndarray:
    return np.random.default_rng(seed).random(shape)


def pattern(color, look: str) -> np.ndarray:
    """Eine Fläche von 16 mal 16 Punkten in dieser Farbe mit einem einfachen, selbst gezeichneten Muster."""
    f = 1 + (noise((16, 16), 7) - 0.5) * 0.08
    line = 0.72
    if look == "plank":
        f[3::4] *= line
        f[0:3, 11] *= line
        f[8:11, 4] *= line
    elif look == "brick":
        f[7::8] *= line
        f[0:7, 7] *= line
        f[8:15, 15] *= line
    elif look == "rubble":
        f *= 1 + (noise((4, 4), 3).repeat(4, 0).repeat(4, 1) - 0.5) * 0.34
    elif look == "log":
        f[:, 2::5] *= 0.8
    elif look in ("speck", "ore", "leaf"):
        f *= 1 + (noise((8, 8), 5).repeat(2, 0).repeat(2, 1) - 0.5) * {"speck": 0.18, "ore": 0.16, "leaf": 0.5}[look]
    elif look in ("furrow", "straw"):
        f[2::4] *= 0.78
    elif look == "wave":
        f[4::6, ::2] *= 1.16
    elif look == "oven":
        f[8:14, 4:12] *= 0.4
    elif look == "books":
        f[2:7, 1:15:2] *= 0.6
        f[9:14, 1:15:2] *= 0.62
        f[7:9] *= 1.2
    tile = np.clip(np.array(color, np.float32) * f[..., None], 0, 255).astype(np.uint8)
    if look == "ore":
        tile[(noise((8, 8), 11).repeat(2, 0).repeat(2, 1)) > 0.84] = (206, 152, 110)
    return np.dstack([tile, np.full((16, 16), 255, np.uint8)])


class Looks:
    """Wie ein Block aussieht: seine Kästen (0 bis 1) und auf jedem ein Bild oder ein Muster."""

    def __init__(self, ctx):
        self.ctx, self.unknown = ctx, set()

    @lru_cache(maxsize=None)
    def own(self, name: str):
        file = self.ctx.source(f"assets/{MOD}/textures/block/{name}.png")
        if not file:
            return None
        image = Image.open(file).convert("RGBA")
        return np.asarray(image.crop((0, 0, image.width, image.width)).resize((16, 16), Image.BOX))

    @lru_cache(maxsize=None)
    def stuff(self, name: str) -> np.ndarray:
        """Das Bild eines Stoffs: eigener Block oder Farbe mit Muster."""
        space, _, own = name.partition(":")
        if space == MOD:
            stem = re.sub(r"_(stairs|slab|wall|battlement|pane)$", "", own)
            for one in (own, stem, f"{stem}s", f"{own}_side", f"{own}_stage3", f"{own}_bottom"):
                if (found := self.own(one)) is not None:
                    return found
        color = next((dye for key, dye in DYES.items() if own.startswith(key + "_") and re.search("wool|carpet|bed|banner|glass|candle", own)), None)
        if color:
            return pattern(color, "plain")
        for wood, tone in WOODS.items():
            if wood in own:
                bare, log = "stripped" in own, re.search("_(log|wood)$", own)
                if log and wood == "birch" and not bare:
                    return pattern((212, 208, 196), "log")
                return pattern(tuple(round(c * (1.1 if bare else 0.86 if log else 1)) for c in tone), "log" if log else "leaf" if "leaves" in own else "plank")
        for key, tone, look in TONES:
            if key.search(own):
                return pattern(tone, look)
        if "glass" in own:
            return pattern((176, 206, 214), "plain")
        self.unknown.add(name)
        return pattern((150, 134, 112), "plain")

    @lru_cache(maxsize=None)
    def model(self, name: str) -> tuple | None:
        """Die Kästen eines eigenen Blockmodells: [(von, bis, {seite: Stoff})]; nichts, wenn es eine Form von Minecraft hat (voller Block, Treppe …)"""
        file = self.ctx.source(f"assets/{MOD}/models/block/{name}.json")
        if not file:
            return None
        data = json.loads(file.read_text(encoding="utf-8"))
        chain, textures = data, dict(data.get("textures", {}))
        while "elements" not in chain and chain.get("parent", "").startswith(f"{MOD}:"):
            chain = json.loads(self.ctx.source(f"assets/{MOD}/models/{chain['parent'].split(':')[1]}.json").read_text(encoding="utf-8"))
            textures = {**chain.get("textures", {}), **textures}
        if "elements" not in chain and not chain.get("parent", "block/block").endswith("block/block"):
            return None

        def of(texture: str) -> str:
            for _ in range(5):
                if not texture.startswith("#"):
                    break
                texture = textures.get(texture[1:], "")
            return texture.replace("block/", "") if ":" in texture else f"minecraft:{texture.replace('block/', '')}"
        return tuple((tuple(v / 16 for v in e["from"]), tuple(v / 16 for v in e["to"]), {side: of(f["texture"]) for side, f in e.get("faces", {}).items()}) for e in chain.get("elements", ()))

    @lru_cache(maxsize=None)
    def states(self, name: str) -> dict:
        file = self.ctx.source(f"assets/{MOD}/blockstates/{name}.json")
        return json.loads(file.read_text(encoding="utf-8")) if file else {}

    def made(self, name: str, props: dict) -> list | None:
        """Ein eigener Block mit eigenem Modell, richtig gedreht."""
        data, chosen = self.states(name), []
        for key, variant in data.get("variants", {}).items():
            if all(props.get(k) == v for k, v in (p.split("=") for p in key.split(",") if p)):
                chosen.append(variant)
                break
        for part in data.get("multipart", ()):
            when = part.get("when", {})
            if any(all(props.get(k) in str(v).split("|") for k, v in one.items()) for one in when.get("OR", [when])):
                chosen.append(part["apply"])
        out = []
        for one in chosen:
            one = one[0] if isinstance(one, list) else one
            if (parts := self.model(one["model"].split("block/")[1])) is None:
                return None
            for (x0, y0, z0), (x1, y1, z1), faces in parts:
                order = ["north", "east", "south", "west"]
                for _ in range(one.get("y", 0) // 90):
                    x0, z0, x1, z1 = 1 - z1, x0, 1 - z0, x1
                    faces = {order[(order.index(k) + 1) % 4] if k in order else k: v for k, v in faces.items()}
                out.append(((x0, y0, z0, x1, y1, z1), faces))
        return out if chosen else None

    @lru_cache(maxsize=None)
    def boxes(self, state: str) -> tuple:
        """((Kasten), {seite: Stoff} oder Stoff) – von hinten unten nach vorn oben."""
        name, props = parse(state)
        space, own = name.split(":")
        box = lambda *b: (tuple(b), name)  # noqa: E731
        if re.search(r"^(air|light|barrier|structure_void)$", own):
            return ()
        toward = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}
        facing = props.get("facing", "north")

        def plate(side: str, thick: float, y0=0.0, y1=1.0, in_=0.0):
            """Eine dünne Platte an dieser Seite des Blocks."""
            return {"north": (in_, y0, 0, 1 - in_, y1, thick), "south": (in_, y0, 1 - thick, 1 - in_, y1, 1), "west": (0, y0, in_, thick, y1, 1 - in_), "east": (1 - thick, y0, in_, 1, y1, 1 - in_)}[side]
        back = {"north": "south", "south": "north", "west": "east", "east": "west"}[facing] if facing in toward else "south"
        if own.endswith("_stairs"):
            low, high = ((0, 0.5), (0.5, 1)) if props.get("half") == "bottom" else ((0.5, 1), (0, 0.5))
            dx, dz = toward[facing]
            left, right = (dz, -dx), (-dz, dx)                    # von der hohen Seite aus gesehen
            at = lambda *dirs: tuple((0, 0.5) if sum(d[i] for d in dirs) < 0 else (0.5, 1) for i in (0, 1))  # noqa: E731
            shape = props.get("shape", "straight")
            corners = {"straight": [((dx, dz), left), ((dx, dz), right)], "outer_left": [((dx, dz), left)], "outer_right": [((dx, dz), right)],
                       "inner_left": [((dx, dz), left), ((dx, dz), right), ((-dx, -dz), left)], "inner_right": [((dx, dz), left), ((dx, dz), right), ((-dx, -dz), right)]}[shape]
            return tuple(sorted([box(0, low[0], 0, 1, low[1], 1), *(box(x[0], high[0], z[0], x[1], high[1], z[1]) for x, z in (at(*c) for c in corners))], key=lambda b: (b[0][1], -b[0][0] - b[0][2])))
        if own.endswith("_slab"):
            return (box(0, 0.5, 0, 1, 1, 1) if props.get("type") == "top" else box(0, 0, 0, 1, 1 if props.get("type") == "double" else 0.5, 1),)
        if "trapdoor" in own or "shutters" in own:
            return (box(*plate(back, 0.19)),) if props.get("open") == "true" else (box(0, 0, 0, 1, 0.19, 1) if props.get("half") == "bottom" else box(0, 0.81, 0, 1, 1, 1),)
        if own.endswith("_door"):
            return ((plate(back, 0.19), f"{MOD}:castle_door_{'bottom' if props.get('half') == 'lower' else 'top'}" if space == MOD else name),)
        joined = [side for side in toward if props.get(side) in ("true", "low", "tall")]
        if re.search("_fence$|_wall$|_pane$|iron_bars", own):
            half, tall = (0.13, 1.0) if own.endswith("_fence") else (0.25, 1.0) if own.endswith("_wall") else (0.07, 1.0)
            bar = {"_fence": (0.07, 0.35, 0.95), "_wall": (0.19, 0, 0.88)}.get(own[own.rfind("_"):], (0.07, 0, 1))
            out = [box(0.5 - half, 0, 0.5 - half, 0.5 + half, tall, 0.5 + half)] if props.get("up") != "false" else []
            for side in joined:
                x, z = toward[side]
                out.append(box(0 if x < 0 else 0.5 if x else 0.5 - bar[0], bar[1], 0 if z < 0 else 0.5 if z else 0.5 - bar[0], 1 if x > 0 else 0.5 if x else 0.5 + bar[0], bar[2], 1 if z > 0 else 0.5 if z else 0.5 + bar[0]))
            return tuple(sorted(out, key=lambda b: -b[0][0] - b[0][2]))
        if own == "stained_window":
            color = f"minecraft:{props.get('figure', 'blue')}_stained_glass"
            return (((0.44, 0, 0, 0.56, 1, 1) if props.get("axis") == "z" else (0, 0, 0.44, 1, 1, 0.56), color),)
        if own.endswith("fence_gate"):
            return (box(0, 0.35, 0.43, 1, 0.95, 0.57) if facing in ("north", "south") else box(0.43, 0.35, 0, 0.57, 0.95, 1),)
        if "wall_banner" in own:
            return (box(*plate(back, 0.1, -0.7, 0.9, 0.1)),)
        if own.endswith("_banner"):
            return (((0.45, 0, 0.45, 0.55, 1.8, 0.55), "minecraft:spruce_log"), box(0.1, 0.2, 0.38, 0.9, 1.75, 0.46))
        if own.endswith("_bed"):
            return (box(0, 0.12, 0, 1, 0.56, 1),)
        if own.startswith("potted_"):
            plant = own[7:]
            return (((0.32, 0, 0.32, 0.68, 0.38, 0.68), "minecraft:brick"), *self.plant(plant, 0.38))
        if own in FLOWERS or own.endswith(("_sapling", "_tulip")) or own in ("fern", "wheat", "carrots", "potatoes", "beetroots", "sweet_berry_bush", "sugar_cane"):
            return self.plant(own, 0.0, props)
        if "carpet" in own or "pressure_plate" in own or own in ("rail", "lily_pad"):
            return (box(0, 0, 0, 1, 0.08, 1),)
        if own in ("ladder",):
            return (box(*plate(back, 0.14)),)
        if own in ("lantern", "steel_lantern"):
            up = 0.1 if props.get("hanging") == "true" else 0
            return (((0.3, up, 0.3, 0.7, up + 0.55, 0.7), "minecraft:lantern"),)
        small = {"candle": (0.42, 0, 0.42, 0.58, 0.42, 0.58), "campfire": (0, 0, 0, 1, 0.42, 1), "chest": (0.06, 0, 0.06, 0.94, 0.88, 0.94), "water": (0, 0, 0, 1, 0.88, 1), "farmland": (0, 0, 0, 1, 0.94, 1), "dirt_path": (0, 0, 0, 1, 0.94, 1),
                 "lightning_rod": (0.42, 0, 0.42, 0.58, 1, 0.58), "iron_chain": (0.44, 0, 0.44, 0.56, 1, 0.56), "bell": (0.28, 0.2, 0.28, 0.72, 0.9, 0.72), "anvil": (0.1, 0, 0.2, 0.9, 1, 0.8), "lectern": (0.15, 0, 0.15, 0.85, 1, 0.85),
                 "grindstone": (0.15, 0.1, 0.15, 0.85, 0.95, 0.85), "stonecutter": (0, 0, 0, 1, 0.56, 1), "brewing_stand": (0.3, 0, 0.3, 0.7, 0.8, 0.7), "decorated_pot": (0.08, 0, 0.08, 0.92, 1.1, 0.92), "lever": (0.4, 0, 0.4, 0.6, 0.5, 0.6)}
        for key, shape in small.items():
            if own.endswith(key):
                return (box(*shape),)
        if space == MOD and (own_boxes := self.made(own, props)) is not None:
            return tuple(sorted(own_boxes, key=lambda b: (b[0][1], -b[0][0] - b[0][2])))
        if own in ("timber_beam", "stone_pillar") or re.search("_log$|_wood$", own):
            return (((0, 0, 0, 1, 1, 1), {"axis": props.get("axis", "y"), "all": name}),)
        return (box(0, 0, 0, 1, 1, 1),)

    def plant(self, name: str, y: float, props=None) -> tuple:
        """Grün mit einer Blüte: mehr sieht man aus dieser Höhe nicht."""
        if name in ("wheat", "carrots", "potatoes", "beetroots", "barley", "cabbages", "onions"):
            high = 0.25 + 0.6 * int((props or {}).get("age", 3)) / (3 if name in ("beetroots", "barley", "cabbages", "onions") else 7)
            color = FLOWERS.get(name)
            return (((0.06, y, 0.06, 0.94, y + min(high, 0.85), 0.94), color or f"minecraft:{name}"),)
        bloom = FLOWERS.get(name)
        if not bloom:
            return (((0.2, y, 0.2, 0.8, y + 0.8, 0.8), f"minecraft:{name if 'sapling' in name else 'oak_leaves'}"),)
        return (((0.34, y, 0.34, 0.66, y + 0.42, 0.66), "minecraft:oak_leaves"), ((0.28, y + 0.42, 0.28, 0.72, y + 0.72, 0.72), bloom))

    @lru_cache(maxsize=None)
    def full(self, state: str) -> bool:
        """Verdeckt er alles hinter sich?"""
        boxes = self.boxes(state)
        return len(boxes) == 1 and boxes[0][0] == (0, 0, 0, 1, 1, 1) and not re.search("leaves|glass", state)


# ---------------------------------------------------------------------------------------------------------------- Die drei sichtbaren Seiten
SIDES = {"top": "up", "front": "north", "side": "west"}
#: Der Weg vom Auge ins Bild (Blick von links vorn, 30 Grad nach unten): so weit ist ein Punkt entfernt
FAR = (0.612, -0.5, 0.612)


@lru_cache(maxsize=None)
def cut(side: str, box: tuple) -> tuple | None:
    """Der Umriss einer Seite dieses Kastens im Bild: (links, oben, Maske, Zeile und Spalte im Bild des Stoffs, Entfernung)"""
    x0, y0, z0, x1, y1, z1 = box
    if x1 - x0 < 0.01 and side != "side" or y1 - y0 < 0.01 and side != "top" or z1 - z0 < 0.01 and side != "front":
        return None
    corners = {"top": [(x, y1, z) for x in (x0, x1) for z in (z0, z1)], "front": [(x, y, z0) for x in (x0, x1) for y in (y0, y1)], "side": [(x0, y, z) for y in (y0, y1) for z in (z0, z1)]}[side]
    xs, ys = [(z - x) * C for x, _, z in corners], [-(x + z) * S - y * K for x, y, z in corners]
    left, top, right, low = math.floor(min(xs)), math.floor(min(ys)), math.ceil(max(xs)), math.ceil(max(ys))
    across, down = np.meshgrid(np.arange(left, right) + 0.5, np.arange(top, low) + 0.5)
    e = 0.02
    if side == "front":
        x, z = z0 - across / C, np.full(across.shape, z0, np.float64)
        y = (-down - (x + z) * S) / K
        mask, u, v = (x >= x0 - e) & (x < x1 + e) & (y >= y0 - e) & (y < y1 + e), 1 - x, 1 - y
    elif side == "side":
        z, x = across / C + x0, np.full(across.shape, x0, np.float64)
        y = (-down - (x + z) * S) / K
        mask, u, v = (z >= z0 - e) & (z < z1 + e) & (y >= y0 - e) & (y < y1 + e), z, 1 - y
    else:
        p, q, y = across / C, -(down + y1 * K) / S, np.full(across.shape, y1, np.float64)
        x, z = (q - p) / 2, (p + q) / 2
        mask, u, v = (x >= x0 - e) & (x < x1 + e) & (z >= z0 - e) & (z < z1 + e), x, z
    spot = lambda t: (np.clip(t, 0, 0.9999) % 1 * 16).astype(np.intp)  # noqa: E731
    return left, top, mask, spot(v), spot(u), (x * FAR[0] + y * FAR[1] + z * FAR[2]).astype(np.float32)


class Drawer:
    def __init__(self, ctx):
        self.looks, self.sprites = Looks(ctx), {}

    def sprite(self, state: str, number: int, side: str):
        key = (state, number, side)
        if key not in self.sprites:
            box, stuff = self.looks.boxes(state)[number]
            shape = cut(side, box)
            if shape:
                left, top, mask, row, column, far = shape
                if isinstance(stuff, dict) and "axis" in stuff:
                    end = {"y": "top", "z": "front", "x": "side"}[stuff["axis"]] == side
                    name = stuff["all"]
                    tile = self.looks.own(f"{name.split(':')[1]}_{'top' if end else 'side'}") if name.startswith(MOD) else self.looks.stuff(name)
                    if not end and (stuff["axis"] == "x" or stuff["axis"] == "z" and side == "side"):
                        tile = tile.transpose(1, 0, 2)
                elif isinstance(stuff, dict):
                    tile = self.looks.stuff(stuff.get(SIDES[side]) or next(iter(stuff.values()), GRASS))
                elif isinstance(stuff, tuple):
                    tile = pattern(stuff, "leaf")
                elif stuff == GRASS and side != "top":
                    tile = pattern((134, 100, 68), "speck")
                else:
                    tile = self.looks.stuff(stuff)
                color = tile[row, column]
                mask = mask & (color[..., 3] > 100)
                shape = (left, top, mask, np.clip(color[..., :3] * LIGHT[side], 0, 255).astype(np.uint8), far) if mask.any() else None
            self.sprites[key] = shape
        return self.sprites[key]

    def draw(self, data: dict) -> Image.Image:
        """Ein Bauplan des Exports als Zeichnung."""
        cells = np.array(data["blocks"], np.int64).reshape(-1, 4)
        states = [e["states"][0] for e in data["palette"]]
        x0, _, z0, x1, _, z1 = data["bounds"]
        blocks = {(x, y, z): states[p] for x, y, z, p in cells.tolist() if y >= -1 and not re.search(":(cave_|void_)?air$", states[p])}
        for x in range(x0, x1 + 1):                                # worauf es steht: eine Scheibe Wiese, darunter Erde
            for z in range(z0, z1 + 1):
                blocks.setdefault((x, -1, z), GRASS)
        looks, plans = self.looks, []
        for x, y, z in sorted(blocks, key=lambda c: (-c[0] - c[2], c[1])):
            state = blocks[x, y, z]
            hides = {"top": (x, y + 1, z), "front": (x, y, z - 1), "side": (x - 1, y, z)}
            whole = looks.full(state)
            shut = {side for side, at in hides.items() if at in blocks and looks.full(blocks[at])}
            for i, (box, _) in enumerate(looks.boxes(state)):
                for side in ("top", "front", "side"):
                    if side in shut and (whole or {"top": box[4] >= 1, "front": box[2] <= 0, "side": box[0] <= 0}[side]):
                        continue
                    if found := self.sprite(state, i, side):
                        plans.append((found, (z - x) * C, -(x + z) * S - y * K, x * FAR[0] + y * FAR[1] + z * FAR[2], side))
        left, top = min(f[0] + a for f, a, _, _, _ in plans) - 4, min(f[1] + b for f, _, b, _, _ in plans) - 4
        wide, high = max(f[0] + a + f[2].shape[1] for f, a, _, _, _ in plans) - left + 4, max(f[1] + b + f[2].shape[0] for f, _, b, _, _ in plans) - top + 4
        color, far, face = np.zeros((high, wide, 3), np.uint8), np.full((high, wide), 99, np.float32), np.zeros((high, wide), np.uint8)
        kinds = {"top": 1, "front": 2, "side": 3}
        for (dx, dy, mask, tones, deep), a, b, base, side in plans:
            at = np.s_[dy + b - top:dy + b - top + mask.shape[0], dx + a - left:dx + a - left + mask.shape[1]]
            color[at][mask] = tones[mask]
            far[at][mask] = deep[mask] + base
            face[at][mask] = kinds[side]
        return self.finish(color, far, face)

    @staticmethod
    def finish(color: np.ndarray, far: np.ndarray, face: np.ndarray) -> Image.Image:
        """Tusche: Kanten, Schatten in den Winkeln, dann auf das Maß der Fenster verkleinert."""
        there = face > 0
        high, wide = face.shape
        times = min((SIZE[0] - 2 * EDGE) / wide, (SIZE[1] - 2 * EDGE) / high)
        width = max(1, round(0.55 / times))                       # so breit ist ein Strich vor dem Verkleinern
        rim, jump, fold = (np.zeros((high, wide), bool) for _ in range(3))
        for axis in (0, 1):
            a, b = (np.s_[1:], np.s_[:-1]) if axis == 0 else (np.s_[:, 1:], np.s_[:, :-1])
            gap = np.abs(far[a] - far[b])
            rim[a] |= there[a] != there[b]
            jump[a] |= there[a] & there[b] & (gap > 1.1)
            fold[a] |= there[a] & there[b] & (gap <= 1.1) & (face[a] != face[b])
        thick = lambda lines, n: Image.fromarray(lines.astype(np.uint8) * 255).filter(ImageFilter.MaxFilter(2 * n + 1))  # noqa: E731
        near, deep = far[there].min(), far[there].max()
        level = np.where(there, (far - near) / max(deep - near, 1) * 255, 255).astype(np.uint8)
        small = (max(1, wide // 4), max(1, high // 4))
        blurred = Image.fromarray(level).resize(small, Image.BOX).filter(ImageFilter.GaussianBlur(1.4 * C / 4)).resize((wide, high), Image.BILINEAR)
        hidden = np.clip((level.astype(np.int16) - np.asarray(blurred, np.int16)) * (deep - near) / 255 * 26, 0, 74).astype(np.uint8)      # was tiefer liegt als ringsum, liegt im Schatten
        image = Image.fromarray(np.dstack([color, there.astype(np.uint8) * 255]))
        image = Image.composite(Image.new("RGBA", image.size, (*(round(c * 0.8) for c in INK), 255)), image, Image.fromarray(np.where(there, hidden, 0).astype(np.uint8)))
        lines = ImageChops.lighter(thick(jump, width), thick(fold, max(1, width // 2)).point(lambda v: v * 34 // 100))
        size = (max(1, round(wide * times)), max(1, round(high * times)))
        # der Saum ringsum: erst breiter in der Farbe des Papiers, damit die Zeichnung auch auf Holz und in Grau steht
        solid = Image.fromarray(there.astype(np.uint8) * 255)
        pad = 2 * width + 4
        grown = Image.new("L", (wide + 2 * pad, high + 2 * pad))
        grown.paste(solid, (pad, pad))
        edge = grown.filter(ImageFilter.MaxFilter(2 * width + 1))
        full = Image.new("RGBA", grown.size, (*INK, 0))
        full.putalpha(edge)
        body = Image.composite(Image.new("RGBA", image.size, (*INK, 255)), image, lines)
        washed = Image.blend(body.convert("RGB"), Image.new("RGB", image.size, PAPER), 0.1)
        full.paste(washed, (pad, pad), solid)
        size = (round(full.width * times), round(full.height * times))
        done = full.resize(size, Image.LANCZOS)
        out = Image.new("RGBA", SIZE)
        out.paste(done, ((SIZE[0] - size[0]) // 2, (SIZE[1] - size[1]) // 2))
        return out


def small(image: Image.Image) -> Image.Image:
    """Dieselbe Zeichnung als Symbol: ohne Rand, unten bündig, etwas nachgeschärft."""
    image = image.crop(image.getbbox())
    times = min(SMALL / image.width, SMALL / image.height)
    image = image.resize((max(1, round(image.width * times)), max(1, round(image.height * times))), Image.LANCZOS)
    sharp = image.convert("RGB").filter(ImageFilter.UnsharpMask(1, 60, 0))
    image = Image.merge("RGBA", (*sharp.split(), image.getchannel("A").point(lambda a: 0 if a < 60 else min(255, a * 13 // 10))))
    out = Image.new("RGBA", (SMALL, SMALL))
    out.paste(image, ((SMALL - image.width) // 2, SMALL - image.height))
    return out


def folder(ctx, archive: Path) -> Path:
    """Alle Zeichnungen als fertige Bilder; gezeichnet wird nur, wenn sich Baupläne, eigene Blockbilder oder diese Datei geändert haben."""
    mark = hashlib.sha256(archive.read_bytes() + Path(__file__).read_bytes())
    for file in sorted(ctx.source(f"assets/{MOD}/textures/block/medieval_stone.png").parent.glob("*.png")):
        mark.update(file.read_bytes())
    home = Path(os.environ.get("KAW_CACHE") or Path(tempfile.gettempdir()) / "kaw_cache") / f"zeichnungen_{mark.hexdigest()[:12]}"
    if home.is_dir():
        return home
    part = home.with_name(f"{home.name}_{os.getpid()}")
    (part / "klein").mkdir(parents=True)
    drawer = Drawer(ctx)
    with tarfile.open(archive) as tar:
        for entry in tar:
            if entry.isfile() and entry.name.startswith("plans/"):
                data = json.load(io.TextIOWrapper(tar.extractfile(entry), "utf-8"))
                name, image = f"{data['type']}_{data['design']}.png", drawer.draw(data)
                for one, colors, target in ((image, 96, part / name), (small(image), 64, part / "klein" / name)):
                    one.quantize(colors, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE).save(target, optimize=True)
    if drawer.looks.unknown:
        ctx.warn(f"Bauzeichnungen: ohne eigene Farbe {sorted(drawer.looks.unknown)[:12]}")
    try:
        part.rename(home)
    except OSError:                                                # ein anderer Bau war schneller
        shutil.rmtree(part)
    return home


def build(ctx, archive: Path, retired: dict) -> int:
    """Legt die Zeichnungen aller Entwürfe, die noch gebaut werden, ins Paket."""
    count, home = 0, folder(ctx, archive)
    for file in sorted(home.glob("*.png")):
        kind, _, number = file.stem.rpartition("_")
        if int(number) >= retired.get(kind, 0):
            for name in (file.name, f"klein/{file.name}"):
                target = ctx.rp / HOME / name
                ctx._make_room(target)
                target.parent.mkdir(parents=True, exist_ok=True)
                shutil.copyfile(home / name, target)
            count += 1
    return count

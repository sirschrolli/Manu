"""Ein Java-Blockzustand als Bedrock-Blockzustand – die Stelle, an der Bauwerke, Gelände und Merkmale übersetzen.

Die eigenen Blöcke (`kingdomsatwar:…`) übersetzt `kaw.blocks.bedrock_state(ctx, name, java) -> (Kennung, {Zustand: Wert})` (Thema „Blöcke und
Oberwelt“); hier stehen nur die Blöcke von Minecraft. Wasser im Block (`waterlogged`) ist nie ein Zustand: Es gehört in die zweite Blockebene
der .mcstructure.

`translate(ctx, "minecraft:oak_stairs[facing=east,half=top,…]")` gibt einen `Block`: Kennung, Zustände, ob Wasser darin steht und was in die
Blockentität gehört (Farbe eines Betts, Pflanze im Topf …). Ob die Richtungen stimmen, hat eine Probe auf dem Bedrock-Server gemessen: Strahlen
durch jeden gesetzten Block, verglichen mit der Form in Java (`bp/scripts/tests/blockformen.js`)."""
from __future__ import annotations

import json
from dataclasses import dataclass, field
from functools import lru_cache
from pathlib import Path

#: Süden, Westen, Norden, Osten – so zählt Bedrock `direction`
FOUR = {"south": 0, "west": 1, "north": 2, "east": 3}
#: unten, oben, Norden, Süden, Westen, Osten – so zählt Bedrock `facing_direction`
SIX = {"down": 0, "up": 1, "north": 2, "south": 3, "west": 4, "east": 5}
STAIRS = {"east": 0, "west": 1, "south": 2, "north": 3}
OPPOSITE = {"north": "south", "south": "north", "east": "west", "west": "east", "up": "down", "down": "up"}
#: Türen: Bedrock nennt die Seite im Uhrzeigersinn neben der, in die Java blickt
CLOCKWISE = {"north": "east", "east": "south", "south": "west", "west": "north"}
CARDINAL = "minecraft:cardinal_direction"
COLORS = ("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red",
          "black")

#: Blöcke, die in Bedrock nur anders heißen
RENAMED = {
    "bricks": "brick_block", "cobweb": "web", "dead_bush": "deadbush", "dirt_path": "grass_path", "flowering_azalea_leaves": "azalea_leaves_flowered",
    "lily_pad": "waterlily", "magma_block": "magma", "terracotta": "hardened_clay", "nether_bricks": "nether_brick", "red_nether_bricks": "red_nether_brick",
    "end_stone_bricks": "end_bricks", "snow_block": "snow", "melon": "melon_block", "jack_o_lantern": "lit_pumpkin", "sugar_cane": "reeds",
    "nether_quartz_ore": "quartz_ore", "spawner": "mob_spawner", "note_block": "noteblock", "rooted_dirt": "dirt_with_roots", "stonecutter": "stonecutter_block",
    "light_gray_glazed_terracotta": "silver_glazed_terracotta", "tripwire": "trip_wire", "small_dripleaf": "small_dripleaf_block", "slime_block": "slime",
    "beetroots": "beetroot", "powered_rail": "golden_rail", "nether_portal": "portal", "stone_stairs": "normal_stone_stairs", "chain": "iron_chain",
    "cobblestone_stairs": "stone_stairs", "prismarine_brick_stairs": "prismarine_bricks_stairs", "end_stone_brick_stairs": "end_brick_stairs",
    "stone_slab": "normal_stone_slab", "moving_piston": "air", "cave_air": "air", "void_air": "air", "frogspawn": "frog_spawn",
    "waxed_copper_block": "waxed_copper", "oak_sign": "standing_sign", "oak_wall_sign": "wall_sign",
    "dark_oak_sign": "darkoak_standing_sign", "dark_oak_wall_sign": "darkoak_wall_sign", "oak_door": "wooden_door", "oak_trapdoor": "trapdoor",
    "oak_fence_gate": "fence_gate", "oak_button": "wooden_button", "oak_pressure_plate": "wooden_pressure_plate",
}
#: Köpfe: am Boden und an der Wand derselbe Block, die Art steht in der Blockentität
SKULLS = {"skeleton": 0, "wither_skeleton": 1, "zombie": 2, "player": 3, "creeper": 4, "dragon": 5, "piglin": 6}
#: Topfpflanzen, deren Block in Bedrock anders heißt
POTTED = {"azalea_bush": ("azalea", {}), "flowering_azalea_bush": ("flowering_azalea", {}), "dead_bush": ("deadbush", {}), "cactus": ("cactus", {"age": 0}),
          "mangrove_propagule": ("mangrove_propagule", {"hanging": False, "propagule_stage": 0}), "bamboo": ("bamboo", {"age_bit": False, "bamboo_leaf_size":
          "no_leaves", "bamboo_stalk_thickness": "thin"})}


@dataclass
class Block:
    name: str
    states: dict = field(default_factory=dict)
    water: bool = False
    entity: dict | None = None

    @property
    def key(self):
        return self.name, tuple(sorted(self.states.items()))


def parse(state: str) -> tuple[str, dict]:
    """„minecraft:oak_stairs[facing=east]“ -> (Name, {Eigenschaft: Wert})."""
    name, _, inner = state.partition("[")
    return name, dict(pair.split("=", 1) for pair in inner.rstrip("]").split(",")) if inner else {}


def yes(p: dict, key: str) -> bool:
    return p.get(key) == "true"


def _faces(p, bits):
    return sum(bit for side, bit in bits.items() if yes(p, side))


#: Riesenpilze: Welche Seiten die Kappe zeigen, ist eine von 16 Nummern
def _mushroom(name: str, p: dict) -> dict:
    up, down = yes(p, "up"), yes(p, "down")
    n, e, s, w = (yes(p, side) for side in ("north", "east", "south", "west"))
    if name == "mushroom_stem":
        return {"huge_mushroom_bits": 15 if up and down else 10}
    if up and down and n and e and s and w:
        return {"huge_mushroom_bits": 14}
    if not (up or down or n or e or s or w):
        return {"huge_mushroom_bits": 0}
    row, col = (0 if n else 2 if s else 1), (0 if w else 2 if e else 1)
    return {"huge_mushroom_bits": 1 + row * 3 + col}


def _directional(name: str, p: dict) -> dict | None:
    """Die Familien, nach dem Ende des Namens; None: kein Zustand bekannt (dann ist es ein einfacher Block)."""
    f = p.get("facing")
    if name.endswith("_stairs"):
        return {"weirdo_direction": STAIRS[f], "upside_down_bit": p["half"] == "top", "minecraft:corner": {"straight": "none"}.get(p["shape"], p["shape"])}
    if name.endswith("_slab"):
        return {"minecraft:vertical_half": "top" if p["type"] == "top" else "bottom"}
    if name.endswith("_trapdoor"):
        return {"direction": STAIRS[f], "open_bit": yes(p, "open"), "upside_down_bit": p["half"] == "top"}
    if name.endswith("_door"):
        return {CARDINAL: CLOCKWISE[f], "door_hinge_bit": p["hinge"] == "right", "open_bit": yes(p, "open"), "upper_block_bit": p["half"] == "upper"}
    if name.endswith("_fence_gate"):
        return {CARDINAL: f, "in_wall_bit": yes(p, "in_wall"), "open_bit": yes(p, "open")}
    if name.endswith(("_fence", "_pane")) or name.endswith("bars"):
        return {f"minecraft:connection_{side}": yes(p, side) for side in ("north", "east", "south", "west")}
    if name.endswith("_wall"):
        return {**{f"wall_connection_type_{side}": {"low": "short"}.get(p[side], p[side]) for side in ("north", "east", "south", "west")},
                "wall_post_bit": yes(p, "up")}
    if name.endswith("_button"):
        return {"button_pressed_bit": False, "facing_direction": {"floor": 1, "ceiling": 0}.get(p["face"], SIX[f])}
    if name.endswith("_pressure_plate"):
        return {"redstone_signal": 0}
    if name.endswith("_leaves") or name == "azalea_leaves_flowered":
        return {"persistent_bit": yes(p, "persistent"), "update_bit": False}
    if name.endswith("_sapling"):
        return {"age_bit": p.get("stage") == "1"}
    if name.endswith("_glazed_terracotta"):
        return {"facing_direction": SIX[f]}
    if name.endswith("_wall_sign") or name == "wall_sign":
        return {"facing_direction": SIX[f]}
    if name.endswith("_standing_sign") or name == "standing_sign":
        return {"ground_sign_direction": int(p["rotation"])}
    if name.endswith("_wall_hanging_sign"):
        return {"attached_bit": False, "facing_direction": SIX[f], "ground_sign_direction": 0, "hanging": False}
    if name.endswith("_hanging_sign"):
        # an zwei Ketten unter einem vollen Block zählt nur die Seite, an einer Kette die genaue Drehung
        return {"attached_bit": yes(p, "attached"), "facing_direction": (3, 4, 2, 5)[round(int(p["rotation"]) / 4) % 4],
                "ground_sign_direction": int(p["rotation"]), "hanging": True}
    if name.endswith("_shelf") and "side_chain" in p:
        return {CARDINAL: f, "powered_bit": yes(p, "powered"), "powered_shelf_type": 0}
    if name.endswith("_wall_fan"):
        return {"coral_direction": {"west": 0, "east": 1, "north": 2, "south": 3}[f]}
    if name.endswith("_coral_fan"):
        return {"coral_fan_direction": 0}
    if name.endswith("candle"):
        return {"candles": int(p["candles"]) - 1, "lit": yes(p, "lit")}
    if name.endswith("candle_cake"):
        return {"lit": yes(p, "lit")}
    if name.endswith("lantern") and "hanging" in p:
        return {"hanging": yes(p, "hanging")}
    if name.endswith("lightning_rod"):
        return {"facing_direction": SIX[f], "powered_bit": yes(p, "powered")}
    if name.endswith("copper_bulb"):
        return {"lit": yes(p, "lit"), "powered_bit": yes(p, "powered")}
    if name.endswith(("amethyst_bud", "amethyst_cluster")):
        return {"minecraft:block_face": f}
    if name.endswith("copper_golem_statue"):
        return {CARDINAL: f}
    if name.endswith("copper_chest"):
        return {CARDINAL: f}
    if "axis" in p and "facing" not in p:
        if name in ("bone_block", "hay_block"):
            return {"deprecated": 0, "pillar_axis": p["axis"]}
        if name == "portal":
            return {"portal_axis": p["axis"]}
        if name == "creaking_heart":
            return {"creaking_heart_state": p["creaking_heart_state"], "natural": yes(p, "natural"), "pillar_axis": p["axis"]}
        return {"pillar_axis": p["axis"]}
    return None


#: Glocken zeigen in Bedrock auf ihre Wand (auf dem Server gemessen: 0 hängt an der nördlichen)
BELL = {"north": 0, "east": 1, "south": 2, "west": 3}
#: Endstäbe ebenso: Waagerecht zählt die Seite, an der sie halten, nicht die, in die sie zeigen (tests/richtungen.js) – sonst säße der Fuß am freien Ende
ROD = {"down": 0, "up": 1, "south": 2, "north": 3, "east": 4, "west": 5}
VINES = {"south": 1, "west": 2, "north": 4, "east": 8}
MULTIFACE = {"down": 1, "up": 2, "south": 4, "west": 8, "north": 16, "east": 32}

#: Einzelne Blöcke: Java-Eigenschaften -> Zustände
SINGLE = {
    "bell": lambda p: {"attachment": {"floor": "standing", "ceiling": "hanging", "single_wall": "side", "double_wall": "multiple"}[p["attachment"]],
                       "direction": BELL[p["facing"]], "toggle_bit": False},
    "barrel": lambda p: {"facing_direction": SIX[p["facing"]], "open_bit": yes(p, "open")},
    "dispenser": lambda p: {"facing_direction": SIX[p["facing"]], "triggered_bit": False},
    "dropper": lambda p: {"facing_direction": SIX[p["facing"]], "triggered_bit": False},
    "hopper": lambda p: {"facing_direction": SIX[p["facing"]], "toggle_bit": False},
    "observer": lambda p: {"minecraft:facing_direction": p["facing"], "powered_bit": False},
    "ladder": lambda p: {"facing_direction": SIX[p["facing"]]},
    # (in Java ein Wesen: der Exporter nennt Seite und Inhalt, structures.py macht den Block daraus)
    "frame": lambda p: {"facing_direction": SIX[p["facing"]], "item_frame_map_bit": False, "item_frame_photo_bit": False},
    "end_rod": lambda p: {"facing_direction": ROD[p["facing"]]},
    "chest": lambda p: {CARDINAL: p["facing"]},
    "trapped_chest": lambda p: {CARDINAL: p["facing"]},
    "ender_chest": lambda p: {CARDINAL: p["facing"]},
    "stonecutter_block": lambda p: {CARDINAL: p["facing"]},
    "carved_pumpkin": lambda p: {CARDINAL: p["facing"]},
    "lit_pumpkin": lambda p: {CARDINAL: p["facing"]},
    "pumpkin": lambda p: {CARDINAL: "south"},
    "anvil": lambda p: {CARDINAL: p["facing"]},
    "chipped_anvil": lambda p: {CARDINAL: p["facing"]},
    "damaged_anvil": lambda p: {CARDINAL: p["facing"]},
    "campfire": lambda p: {CARDINAL: p["facing"], "extinguished": not yes(p, "lit")},
    "soul_campfire": lambda p: {CARDINAL: p["facing"], "extinguished": not yes(p, "lit")},
    "lectern": lambda p: {CARDINAL: p["facing"], "powered_bit": False},
    "loom": lambda p: {"direction": FOUR[p["facing"]]},
    "decorated_pot": lambda p: {"direction": FOUR[p["facing"]]},
    "grindstone": lambda p: {"attachment": {"floor": "standing", "ceiling": "hanging", "wall": "side"}[p["face"]], "direction": FOUR[p["facing"]]},
    "chiseled_bookshelf": lambda p: {"books_stored": sum(1 << i for i in range(6) if yes(p, f"slot_{i}_occupied")), "direction": FOUR[p["facing"]]},
    "bee_nest": lambda p: {"direction": FOUR[p["facing"]], "honey_level": int(p["honey_level"])},
    "beehive": lambda p: {"direction": FOUR[p["facing"]], "honey_level": int(p["honey_level"])},
    "tripwire_hook": lambda p: {"attached_bit": yes(p, "attached"), "direction": FOUR[p["facing"]], "powered_bit": False},
    "trip_wire": lambda p: {"attached_bit": yes(p, "attached"), "disarmed_bit": yes(p, "disarmed"), "powered_bit": False, "suspended_bit": True,
                            **{f"minecraft:connection_{side}": yes(p, side) for side in ("north", "east", "south", "west")}},
    "cocoa": lambda p: {"age": int(p["age"]), "direction": FOUR[p["facing"]]},
    "vine": lambda p: {"vine_direction_bits": _faces(p, VINES)},
    "glow_lichen": lambda p: {"multi_face_direction_bits": _faces(p, MULTIFACE)},
    "sculk_vein": lambda p: {"multi_face_direction_bits": _faces(p, MULTIFACE)},
    "resin_clump": lambda p: {"multi_face_direction_bits": _faces(p, MULTIFACE)},
    "snow_layer": lambda p: {"covered_bit": False, "height": int(p["layers"]) - 1},
    "farmland": lambda p: {"moisturized_amount": int(p["moisture"])},
    "cake": lambda p: {"bite_counter": int(p["bites"])},
    "composter": lambda p: {"composter_fill_level": int(p["level"])},
    "brewing_stand": lambda p: {f"brewing_stand_slot_{s}_bit": yes(p, f"has_bottle_{i}") for i, s in enumerate("abc")},
    "respawn_anchor": lambda p: {"respawn_anchor_charge": int(p["charges"])},
    "end_portal_frame": lambda p: {CARDINAL: p["facing"], "end_portal_eye_bit": yes(p, "eye")},
    "fire": lambda p: {"age": int(p["age"]), **{f"minecraft:connection_{side}": yes(p, side) for side in ("north", "east", "south", "west", "up")}},
    "soul_fire": lambda p: {"age": 0},
    "cactus": lambda p: {"age": int(p["age"])},
    "reeds": lambda p: {"age": int(p["age"])},
    "nether_wart": lambda p: {"age": int(p["age"])},
    "chorus_flower": lambda p: {"age": int(p["age"])},
    "chorus_plant": lambda p: {f"minecraft:connection_{side}": yes(p, side) for side in ("north", "east", "south", "west", "up", "down")},
    "wheat": lambda p: {"growth": int(p["age"])},
    "carrots": lambda p: {"growth": int(p["age"])},
    "potatoes": lambda p: {"growth": int(p["age"])},
    "beetroot": lambda p: {"growth": {0: 0, 1: 2, 2: 4, 3: 7}[int(p["age"])]},
    "sweet_berry_bush": lambda p: {"growth": int(p["age"])},
    "torchflower_crop": lambda p: {"growth": int(p["age"])},
    "melon_stem": lambda p: {"facing_direction": 0, "growth": int(p["age"])},
    "pumpkin_stem": lambda p: {"facing_direction": 0, "growth": int(p["age"])},
    "pink_petals": lambda p: {CARDINAL: p["facing"], "growth": int(p["flower_amount"]) - 1},
    "wildflowers": lambda p: {CARDINAL: p["facing"], "growth": int(p["flower_amount"]) - 1},
    "leaf_litter": lambda p: {CARDINAL: p["facing"], "growth": int(p["segment_amount"]) - 1},
    "tall_grass": lambda p: {"upper_block_bit": p["half"] == "upper"},
    "large_fern": lambda p: {"upper_block_bit": p["half"] == "upper"},
    "sunflower": lambda p: {"upper_block_bit": p["half"] == "upper"},
    "lilac": lambda p: {"upper_block_bit": p["half"] == "upper"},
    "rose_bush": lambda p: {"upper_block_bit": p["half"] == "upper"},
    "peony": lambda p: {"upper_block_bit": p["half"] == "upper"},
    "pitcher_plant": lambda p: {"upper_block_bit": p["half"] == "upper"},
    "pitcher_crop": lambda p: {"growth": int(p["age"]), "upper_block_bit": p["half"] == "upper"},
    "small_dripleaf_block": lambda p: {CARDINAL: p["facing"], "upper_block_bit": p["half"] == "upper"},
    "pointed_dripstone": lambda p: {"dripstone_thickness": {"tip_merge": "merge"}.get(p["thickness"], p["thickness"]), "hanging": p["vertical_direction"] == "down"},
    "sulfur_spike": lambda p: {"dripstone_thickness": {"tip_merge": "merge"}.get(p["thickness"], p["thickness"]), "hanging": p["vertical_direction"] == "down"},
    "sea_pickle": lambda p: {"cluster_count": int(p["pickles"]) - 1, "dead_bit": not yes(p, "waterlogged")},
    "turtle_egg": lambda p: {"turtle_egg_count": ("one_egg", "two_egg", "three_egg", "four_egg")[int(p["eggs"]) - 1],
                             "cracked_state": ("no_cracks", "cracked", "max_cracked")[int(p["hatch"])]},
    "suspicious_gravel": lambda p: {"brushed_progress": 0, "hanging": False},
    "suspicious_sand": lambda p: {"brushed_progress": 0, "hanging": False},
    "straw_bed": lambda p: {CARDINAL: p["facing"], "head_piece_bit": p["part"] == "head", "occupied_bit": False},
    "scaffolding": lambda p: {"bottom": yes(p, "bottom"), "stability": int(p["distance"]), "stability_check": False},
    "mangrove_propagule": lambda p: {"hanging": yes(p, "hanging"), "propagule_stage": int(p["age"])},
    "mangrove_roots": lambda p: {},
    "sculk_catalyst": lambda p: {"bloom": False},
    "sculk_shrieker": lambda p: {"active": False, "can_summon": yes(p, "can_summon")},
    "sculk_sensor": lambda p: {"sculk_sensor_phase": 0},
    "calibrated_sculk_sensor": lambda p: {CARDINAL: p["facing"], "sculk_sensor_phase": 0},
    "daylight_detector": lambda p: {"redstone_signal": 0},
    "tnt": lambda p: {"explode_bit": False},
    "bedrock": lambda p: {"infiniburn_bit": False},
    "structure_void": lambda p: {},
    "trial_spawner": lambda p: {"ominous": yes(p, "ominous"), "trial_spawner_state": 0},
    "vault": lambda p: {CARDINAL: p["facing"], "ominous": yes(p, "ominous"), "vault_state": "inactive"},
    "dried_ghast": lambda p: {CARDINAL: p["facing"], "rehydration_level": int(p.get("hydration", 0))},
    "sniffer_egg": lambda p: {"cracked_state": "no_cracks"},
    "pale_hanging_moss": lambda p: {"tip": yes(p, "tip")},
    "twisting_vines": lambda p: {"twisting_vines_age": int(p.get("age", 25))},
    "weeping_vines": lambda p: {"weeping_vines_age": int(p.get("age", 25))},
    "cave_vines": lambda p: {"growing_plant_age": int(p.get("age", 25))},
    "kelp": lambda p: {"kelp_age": int(p.get("age", 25))},
    "rail": lambda p: {"rail_direction": RAILS[p["shape"]]},
    "golden_rail": lambda p: {"rail_data_bit": yes(p, "powered"), "rail_direction": RAILS[p["shape"]]},
    "detector_rail": lambda p: {"rail_data_bit": False, "rail_direction": RAILS[p["shape"]]},
    "activator_rail": lambda p: {"rail_data_bit": yes(p, "powered"), "rail_direction": RAILS[p["shape"]]},
    "shelf_mushroom": lambda p: {CARDINAL: p["facing"], "growth": 0},
    "potent_sulfur": lambda p: {"potent_sulfur_state": p.get("potent_sulfur_state", "dry")},
}
RAILS = {"north_south": 0, "east_west": 1, "ascending_east": 2, "ascending_west": 3, "ascending_north": 4, "ascending_south": 5, "south_east": 6,
         "south_west": 7, "north_west": 8, "north_east": 9}
LEVERS = {("floor", "north"): "up_north_south", ("floor", "south"): "up_north_south", ("floor", "east"): "up_east_west", ("floor", "west"): "up_east_west",
          ("ceiling", "north"): "down_north_south", ("ceiling", "south"): "down_north_south", ("ceiling", "east"): "down_east_west",
          ("ceiling", "west"): "down_east_west"}
#: Blöcke, die nur in Bedrock eine Achse haben
UPRIGHT = ("quartz_block", "chiseled_quartz_block", "smooth_quartz", "purpur_block")
#: Lodernde Öfen sind in Bedrock eigene Blöcke
OVENS = ("furnace", "blast_furnace", "smoker")
#: Eigenschaften ohne Gegenstück (Wasser steht daneben, der Rest ist Technik)
IGNORED = {"waterlogged", "snowy", "distance", "power", "powered", "level", "instrument", "note", "locked", "has_record"}


def vanilla(name: str, p: dict) -> Block:
    """Ein Block von Minecraft (`name` ohne Namensraum)."""
    water = yes(p, "waterlogged")

    def out(block, states=None, entity=None, wet=water):
        return Block("minecraft:" + block, states or {}, wet, entity)

    # ---- Flüssigkeiten und Pflanzen, die immer im Wasser stehen
    if name in ("water", "lava"):
        level = int(p.get("level", 0))
        return out(name, {"liquid_depth": 0}) if level == 0 else out("flowing_" + name, {"liquid_depth": min(level, 15)})
    if name == "bubble_column":
        return out(name, {"drag_down": yes(p, "drag")}, wet=True)
    if name in ("seagrass", "tall_seagrass"):
        return out("seagrass", {"sea_grass_type": "default" if name == "seagrass" else "double_top" if p["half"] == "upper" else "double_bot"}, wet=True)
    if name in ("kelp", "kelp_plant"):
        return out("kelp", {"kelp_age": int(p.get("age", 25))}, wet=True)
    # ---- Betten, Banner, Köpfe, Töpfe: Farbe oder Art steht in der Blockentität
    if name.endswith("_bed") and name[:-4] in COLORS:
        return out("bed", {"direction": FOUR[p["facing"]], "head_piece_bit": p["part"] == "head", "occupied_bit": False},
                   {"id": "Bed", "color": ("byte", COLORS.index(name[:-4]))})
    if name.endswith("_wall_banner"):
        return out("wall_banner", {"facing_direction": SIX[p["facing"]]}, {"id": "Banner", "Base": 15 - COLORS.index(name[:-12]), "Type": 0})
    if name.endswith("_banner"):
        return out("standing_banner", {"ground_sign_direction": int(p["rotation"])}, {"id": "Banner", "Base": 15 - COLORS.index(name[:-7]), "Type": 0})
    for kind, number in SKULLS.items():
        tail = "skull" if kind in ("skeleton", "wither_skeleton") else "head"
        if name == f"{kind}_{tail}":
            return out(f"{kind}_{tail}", {"facing_direction": 1}, {"id": "Skull", "SkullType": ("byte", number), "Rotation": int(p["rotation"]) * 22.5})
        if name == f"{kind}_wall_{tail}":
            return out(f"{kind}_{tail}", {"facing_direction": SIX[p["facing"]]}, {"id": "Skull", "SkullType": ("byte", number), "Rotation": 0.0})
    if name == "flower_pot":
        return out(name, {"update_bit": False}, {"id": "FlowerPot"})
    if name.startswith("potted_"):
        plant, states = POTTED.get(name[7:], (name[7:], {"age_bit": False} if name.endswith("_sapling") else {}))
        return out("flower_pot", {"update_bit": True}, {"id": "FlowerPot", "PlantBlock": Block("minecraft:" + plant, states)})
    # ---- Fackeln, Öfen, Kessel, Hebel, Lampen
    for torch in ("torch", "soul_torch", "copper_torch"):
        if name == torch:
            return out(torch, {"torch_facing_direction": "top"})
        if name == torch.replace("torch", "wall_torch"):
            return out(torch, {"torch_facing_direction": OPPOSITE[p["facing"]]})
    if name in ("redstone_torch", "redstone_wall_torch"):
        side = "top" if name == "redstone_torch" else OPPOSITE[p["facing"]]
        return out("redstone_torch" if p.get("lit", "true") == "true" else "unlit_redstone_torch", {"torch_facing_direction": side})
    if name in OVENS:
        return out(("lit_" if yes(p, "lit") else "") + name, {CARDINAL: p["facing"]})
    if name in ("cauldron", "water_cauldron", "lava_cauldron", "powder_snow_cauldron"):
        kind = "water" if name == "cauldron" else name[:-9]
        fill = 0 if name == "cauldron" else 6 if name == "lava_cauldron" else int(p["level"]) * 2
        return out("cauldron", {"cauldron_liquid": kind, "fill_level": fill}, {"id": "Cauldron"})
    if name == "lever":
        return out(name, {"lever_direction": p["facing"] if p["face"] == "wall" else LEVERS[p["face"], p["facing"]], "open_bit": yes(p, "powered")})
    if name in ("redstone_ore", "deepslate_redstone_ore"):
        return out(("lit_" if yes(p, "lit") else "") + name)
    if name in UPRIGHT:
        return out(name, {"pillar_axis": "y"})
    if name == "redstone_lamp":
        return out("lit_redstone_lamp" if yes(p, "lit") else name)
    if name == "repeater":
        return out("powered_repeater" if yes(p, "powered") else "unpowered_repeater", {CARDINAL: p["facing"], "locked": False, "repeater_delay": int(p["delay"]) - 1})
    if name == "comparator":
        return out("unpowered_comparator", {CARDINAL: p["facing"], "output_lit_bit": False, "output_subtract_bit": p["mode"] == "subtract"})
    if name == "redstone_wire":
        return out(name, {"redstone_signal": 0, **{f"redstone_{side}": p[side] for side in ("north", "east", "south", "west")}})
    if name == "light":
        return out("light_block_" + p["level"])
    # ---- Pult mit Buch, Statue in einer Haltung: steht in der Blockentität
    if name == "lectern" and yes(p, "has_book"):
        return out(name, SINGLE[name](p), {"id": "Lectern"})
    if name.endswith("copper_golem_statue") and p.get("copper_golem_pose", "standing") != "standing":
        return out(name, _directional(name, p), {"id": "CopperGolemStatue", "Pose": ("standing", "sitting", "running", "star").index(p["copper_golem_pose"])})
    # ---- Ranken und Blätter aus mehreren Blöcken
    if name in ("cave_vines", "cave_vines_plant"):
        tip = name == "cave_vines"
        kind = "cave_vines" if not yes(p, "berries") else "cave_vines_head_with_berries" if tip else "cave_vines_body_with_berries"
        return out(kind, {"growing_plant_age": int(p.get("age", 25))})
    if name in ("twisting_vines_plant", "weeping_vines_plant"):
        return vanilla(name[:-6], p)
    if name in ("big_dripleaf", "big_dripleaf_stem"):
        return out("big_dripleaf", {CARDINAL: p["facing"], "big_dripleaf_head": name == "big_dripleaf", "big_dripleaf_tilt": "none"})
    if name == "bamboo":
        return out(name, {"age_bit": p["stage"] == "1", "bamboo_leaf_size": {"none": "no_leaves", "small": "small_leaves", "large": "large_leaves"}[p["leaves"]],
                          "bamboo_stalk_thickness": "thick" if p["age"] == "1" else "thin"})
    if name in ("attached_melon_stem", "attached_pumpkin_stem"):
        return out(name[9:], {"facing_direction": SIX[p["facing"]], "growth": 7})
    if name in ("red_mushroom_block", "brown_mushroom_block", "mushroom_stem"):
        return out(name, _mushroom(name, p))
    if name == "pale_moss_carpet":
        return out(name, {"upper_block_bit": not yes(p, "bottom"), **{f"pale_moss_carpet_side_{side}": {"low": "short"}.get(p[side], p[side])
                                                                      for side in ("north", "east", "south", "west")}})
    if name in ("piston", "sticky_piston"):
        return out(name, {"facing_direction": SIX[p["facing"]]})
    if name == "snow":
        return out("snow_layer", SINGLE["snow_layer"](p))

    # ---- alles Übrige: anderer Name, Familie nach dem Namensende oder einzelner Block
    if name.endswith("_slab") and p.get("type") == "double":
        base = RENAMED.get(name, name)
        return out(base.replace("cut_copper_slab", "double_cut_copper_slab") if "cut_copper_slab" in base else base[:-5] + "_double_slab",
                   {"minecraft:vertical_half": "bottom"}, wet=False)
    if name.endswith("_sign") and not name.endswith(("_wall_sign", "_hanging_sign")) and name not in RENAMED:
        block = name[:-5] + "_standing_sign"
    elif name.endswith("_wall_hanging_sign"):
        return Block("minecraft:" + name.replace("_wall_hanging_sign", "_hanging_sign"), _directional(name, p), water, {"id": "HangingSign"})
    else:
        block = RENAMED.get(name, name)
    if block in SINGLE:
        states = SINGLE[block](p)
    else:
        states = _directional(block if block.endswith("_sign") else name, p) or {}
        unknown = set(p) - IGNORED if not states else ()
        if unknown:
            raise KeyError(f"Zustand unbekannt: minecraft:{name} {sorted(unknown)}")
    if block.endswith("hanging_sign"):
        return out(block, states, {"id": "HangingSign"})
    if block.endswith("_sign"):
        return out(block, states, {"id": "Sign"})
    return out(block, states)


def translate(ctx, state: str) -> Block:
    """Ein Java-Zustand, wie ihn der Export schreibt."""
    name, props = parse(state)
    space, _, short = name.partition(":")
    if space == "minecraft":
        return vanilla(short, props)
    from kaw.blocks import bedrock_state
    known, states = bedrock_state(ctx, name, props)
    return Block(known, states, yes(props, "waterlogged"))


@lru_cache(maxsize=1)
def vanilla_entities() -> dict:
    """Eigene Wesen, die auf Bedrock das Wesen von Minecraft sind (`kingdomsatwar:evoker` -> `minecraft:evocation_illager`)."""
    file = Path(__file__).with_name("vanilla_ids.json")
    return json.loads(file.read_text(encoding="utf-8")) if file.is_file() else {}


def entity(name: str) -> str:
    """Die Kennung eines Wesens auf Bedrock; was nicht in der Tabelle steht, behält seine (`kingdomsatwar:…`)."""
    table = vanilla_entities()
    table = table.get("entities", table)
    return table.get(name) or table.get(name.split(":")[-1]) or name

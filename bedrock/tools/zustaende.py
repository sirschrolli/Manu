"""Bedrock-Zustände von Minecraft-Blöcken zurück in die Worte von Java: die Gegenprobe zu kaw/vanillastates.py.

Diese Tabelle ist eigens dafür geschrieben und benutzt nichts von dort. Wer dort eine Richtung verwechselt, fällt hier auf, weil beide einander widersprechen.
Was die Nummern bedeuten, hat ein Probenspieler auf Mojangs Server nachgemessen (tests/richtungen.js): Er stellt jeden Block aus allen vier Himmelsrichtungen hin.

    python3 tools/zustaende.py PROTOKOLL        hält das Protokoll dieser Probe gegen die Regeln, nach denen Java denselben Handgriff ausführt

`java(name, states)` -> (Java-Name, {Eigenschaft: Wert}). `differs(java, bedrock)` -> [(Eigenschaft, Java, Bedrock)] – Wert „?“: Das Spiel kennt sie hier nicht."""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from kaw.vanillastates import parse  # noqa: E402

SIX = ("down", "up", "north", "south", "west", "east")
FOUR = ("south", "west", "north", "east")
RISE = ("east", "west", "south", "north")
SIDES = ("north", "east", "south", "west")
BACK = {"north": "south", "south": "north", "east": "west", "west": "east"}
#: Eine Vierteldrehung gegen den Uhrzeigersinn
LEFT = {"north": "west", "west": "south", "south": "east", "east": "north"}
COLORS = ("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black")

#: Bedrock-Name -> Java-Name, wo beide verschieden heißen
NAMES = {
    "brick_block": "bricks", "web": "cobweb", "deadbush": "dead_bush", "grass_path": "dirt_path", "azalea_leaves_flowered": "flowering_azalea_leaves", "waterlily": "lily_pad",
    "magma": "magma_block", "hardened_clay": "terracotta", "nether_brick": "nether_bricks", "red_nether_brick": "red_nether_bricks", "end_bricks": "end_stone_bricks",
    "melon_block": "melon", "lit_pumpkin": "jack_o_lantern", "reeds": "sugar_cane", "quartz_ore": "nether_quartz_ore", "mob_spawner": "spawner", "noteblock": "note_block",
    "dirt_with_roots": "rooted_dirt", "stonecutter_block": "stonecutter", "silver_glazed_terracotta": "light_gray_glazed_terracotta", "trip_wire": "tripwire",
    "small_dripleaf_block": "small_dripleaf", "slime": "slime_block", "beetroot": "beetroots", "golden_rail": "powered_rail", "portal": "nether_portal",
    "normal_stone_stairs": "stone_stairs", "stone_stairs": "cobblestone_stairs", "prismarine_bricks_stairs": "prismarine_brick_stairs", "end_brick_stairs": "end_stone_brick_stairs",
    "normal_stone_slab": "stone_slab", "frog_spawn": "frogspawn", "waxed_copper": "waxed_copper_block", "standing_sign": "oak_sign", "wall_sign": "oak_wall_sign",
    "darkoak_standing_sign": "dark_oak_sign", "darkoak_wall_sign": "dark_oak_wall_sign", "wooden_door": "oak_door", "trapdoor": "oak_trapdoor", "fence_gate": "oak_fence_gate",
    "wooden_button": "oak_button", "wooden_pressure_plate": "oak_pressure_plate", "snow": "snow_block", "snow_layer": "snow",
}
#: Eigenschaften, die nur Java-Technik sind oder die das Spiel selbst wieder herstellt; Wasser vergleicht vergleiche_java.py für sich
TECHNIC = {"waterlogged", "distance", "snowy", "power", "powered", "instrument", "note", "locked", "has_record", "occupied", "triggered", "signal_fire", "bloom", "shrieking",
           "sculk_sensor_phase", "unstable", "dusted", "trial_spawner_state", "vault_state", "stage", "enabled"}


def flag(v) -> str:
    return "true" if int(v) else "false"


def java(name: str, s: dict) -> tuple[str, dict]:
    """`name` ohne Namensraum, `s`: die Zustände, wie sie in der Datei stehen (Zahlen oder Text)."""
    n, p = NAMES.get(name, name), {}
    way, face, turn = s.get("minecraft:cardinal_direction"), s.get("facing_direction"), s.get("direction")
    if n.endswith("stairs"):
        return n, {"facing": RISE[int(s["weirdo_direction"])], "half": "top" if int(s["upside_down_bit"]) else "bottom",
                   "shape": {"none": "straight"}.get(s["minecraft:corner"], s["minecraft:corner"])}
    if n.endswith("slab"):
        if "double" in n:
            n = n.replace("double_cut_copper_slab", "cut_copper_slab") if "double_cut_copper" in n else n.replace("_double_slab", "_slab")
            return NAMES.get(n, n), {"type": "double"}
        return n, {"type": s["minecraft:vertical_half"]}
    if n.endswith("trapdoor"):
        return n, {"facing": RISE[int(turn)], "open": flag(s["open_bit"]), "half": "top" if int(s["upside_down_bit"]) else "bottom"}
    if n.endswith("door"):
        return n, {"facing": LEFT[way], "hinge": "right" if int(s["door_hinge_bit"]) else "left", "open": flag(s["open_bit"]), "half": "upper" if int(s["upper_block_bit"]) else "lower"}
    if n.endswith("fence_gate"):
        return n, {"facing": way, "in_wall": flag(s["in_wall_bit"]), "open": flag(s["open_bit"])}
    if "minecraft:connection_north" in s:
        p = {side: flag(s[f"minecraft:connection_{side}"]) for side in (*SIDES, "up", "down") if f"minecraft:connection_{side}" in s}
        if n == "fire":
            p["age"] = str(s["age"])
        if n == "tripwire":
            p |= {"attached": flag(s["attached_bit"]), "disarmed": flag(s["disarmed_bit"])}
        return n, p
    if "wall_post_bit" in s:
        return n, {"up": flag(s["wall_post_bit"]), **{side: {"short": "low"}.get(s[f"wall_connection_type_{side}"], s[f"wall_connection_type_{side}"]) for side in SIDES}}
    if n.endswith("hanging_sign"):
        if not int(s["hanging"]):
            return n.replace("_hanging_sign", "_wall_hanging_sign"), {"facing": SIX[int(face)]}
        # (hängt es an zwei Ketten unter einem vollen Block, zählt in Bedrock nur die Seite, sonst die Sechzehnteldrehung)
        return n, {"attached": flag(s["attached_bit"]), "rotation": str(s["ground_sign_direction"]) if int(s["attached_bit"]) else str({"south": 0, "west": 4, "north": 8, "east": 12}[SIX[int(face)]])}
    if n.endswith("wall_sign"):
        return n, {"facing": SIX[int(face)]}
    if "ground_sign_direction" in s:
        return n.replace("_standing_sign", "_sign"), {"rotation": str(s["ground_sign_direction"])}
    if n.endswith("leaves"):
        return n, {"persistent": flag(s["persistent_bit"])}
    if "torch_facing_direction" in s:
        on, lit = s["torch_facing_direction"], {"redstone_torch": {"lit": "true"}, "unlit_redstone_torch": {"lit": "false"}}.get(n, {})
        n = n.replace("unlit_", "")
        return (n, lit) if on == "top" else (n.replace("torch", "wall_torch"), {"facing": BACK[on], **lit})
    if n in ("furnace", "blast_furnace", "smoker", "lit_furnace", "lit_blast_furnace", "lit_smoker"):
        return n.removeprefix("lit_"), {"facing": way, "lit": "true" if n.startswith("lit_") else "false"}
    if n in ("lit_redstone_ore", "lit_deepslate_redstone_ore", "lit_redstone_lamp"):
        return n.removeprefix("lit_"), {"lit": "true"}
    if n in ("redstone_ore", "deepslate_redstone_ore", "redstone_lamp"):
        return n, {"lit": "false"}
    if n == "cauldron":
        fill = int(s["fill_level"])
        if not fill:
            return n, {}
        return f"{s['cauldron_liquid']}_cauldron", {} if s["cauldron_liquid"] == "lava" else {"level": str(fill // 2)}
    if n in ("water", "lava", "flowing_water", "flowing_lava"):
        return n.removeprefix("flowing_"), {"level": str(s["liquid_depth"])}
    if n == "bed":
        return "bed", {"facing": FOUR[int(turn)], "part": "head" if int(s["head_piece_bit"]) else "foot"}
    if n == "straw_bed":
        return n, {"facing": way, "part": "head" if int(s["head_piece_bit"]) else "foot"}
    if n in ("standing_banner", "wall_banner"):
        return n, {"rotation": str(s["ground_sign_direction"])} if n == "standing_banner" else {"facing": SIX[int(face)]}
    if n.endswith(("_skull", "_head")):
        return (n, {}) if int(face) == 1 else (re.sub(r"_(skull|head)$", r"_wall_\1", n), {"facing": SIX[int(face)]})
    if n in ("bone_block", "hay_block") or "pillar_axis" in s:
        # (Purpur, Quarz und ihre Schwestern haben nur in Bedrock eine Achse)
        return n, {} if n in ("quartz_block", "chiseled_quartz_block", "smooth_quartz", "purpur_block") and s["pillar_axis"] == "y" else {"axis": s["pillar_axis"]}
    if n == "barrel":
        return n, {"facing": SIX[int(face)], "open": flag(s["open_bit"])}
    if n in ("dispenser", "dropper", "hopper", "ladder") or n.endswith(("lightning_rod", "glazed_terracotta")):
        return n, {"facing": SIX[int(face)]}
    if n == "end_rod":                       # waagerecht zählt Bedrock die Seite, an der er hält, Java die, in die er zeigt
        return n, {"facing": BACK.get(SIX[int(face)], SIX[int(face)])}
    if n == "frame":
        return n, {"facing": SIX[int(face)]}
    if n.endswith("_button"):
        side = SIX[int(face)]
        return n, {"face": {"up": "floor", "down": "ceiling"}.get(side, "wall"), **({} if side in ("up", "down") else {"facing": side})}
    if n == "lever":
        on, lies = s["lever_direction"], {"up": "floor", "down": "ceiling"}
        if on in SIDES:
            return n, {"face": "wall", "facing": on}
        where, a, b = on.split("_")
        return n, {"face": lies[where], "facing": (a, b)}
    if n.endswith("candle"):
        return n, {"candles": str(int(s["candles"]) + 1), "lit": flag(s["lit"])}
    if n.endswith("lantern") and "hanging" in s:
        return n, {"hanging": flag(s["hanging"])}
    if n.endswith("bulb"):
        return n, {"lit": flag(s["lit"])}
    if n in ("campfire", "soul_campfire"):
        return n, {"facing": way, "lit": "false" if int(s["extinguished"]) else "true"}
    if n in ("loom", "decorated_pot"):
        return n, {"facing": FOUR[int(turn)], **({"cracked": "false"} if n == "decorated_pot" else {})}
    if n in ("bee_nest", "beehive"):
        return n, {"facing": FOUR[int(turn)], "honey_level": str(s["honey_level"])}
    if n == "chiseled_bookshelf":
        return n, {"facing": FOUR[int(turn)], **{f"slot_{i}_occupied": flag(int(s["books_stored"]) >> i & 1) for i in range(6)}}
    if n == "grindstone":
        return n, {"face": {"standing": "floor", "hanging": "ceiling", "side": "wall"}[s["attachment"]], "facing": FOUR[int(turn)]}
    if n == "bell":
        kind = {"standing": "floor", "hanging": "ceiling", "side": "single_wall", "multiple": "double_wall"}[s["attachment"]]
        return n, {"attachment": kind, "facing": SIDES[int(turn)]}
    if n == "tripwire_hook":
        return n, {"attached": flag(s["attached_bit"]), "facing": FOUR[int(turn)]}
    if n == "cocoa":
        return n, {"age": str(s["age"]), "facing": FOUR[int(turn)]}
    if n in ("vine", "glow_lichen", "sculk_vein", "resin_clump"):
        bits = ({"south": 1, "west": 2, "north": 4, "east": 8}, "vine_direction_bits") if n == "vine" else ({"down": 1, "up": 2, "south": 4, "west": 8, "north": 16, "east": 32}, "multi_face_direction_bits")
        return n, {side: flag(int(s[bits[1]]) & bit) for side, bit in bits[0].items()} | ({"up": "?"} if n == "vine" else {})
    if n.endswith("wall_fan"):
        return n, {"facing": ("west", "east", "north", "south")[int(s["coral_direction"])]}
    if "minecraft:block_face" in s:
        return n, {"facing": s["minecraft:block_face"]}
    if n in ("mushroom_stem", "red_mushroom_block", "brown_mushroom_block"):
        bits = int(s["huge_mushroom_bits"])
        every = {side: "true" for side in (*SIDES, "up", "down")}
        if n == "mushroom_stem":
            return n, every if bits == 15 else every | {"up": "false", "down": "false"} if bits == 10 else {}
        if bits in (0, 14):
            return n, every if bits else dict.fromkeys(every, "false")
        row, col = divmod(bits - 1, 3)
        return n, {"up": "true", "down": "false", "north": flag(row == 0), "south": flag(row == 2), "west": flag(col == 0), "east": flag(col == 2)}
    if n == "snow":
        return n, {"layers": str(int(s["height"]) + 1)}
    if n == "farmland":
        return n, {"moisture": str(s["moisturized_amount"])}
    if n == "cake":
        return n, {"bites": str(s["bite_counter"])}
    if n == "composter":
        return n, {"level": str(s["composter_fill_level"])}
    if n == "brewing_stand":
        return n, {f"has_bottle_{i}": flag(s[f"brewing_stand_slot_{slot}_bit"]) for i, slot in enumerate("abc")}
    if n == "end_portal_frame":
        return n, {"facing": way, "eye": flag(s["end_portal_eye_bit"])}
    if n in ("cactus", "sugar_cane", "nether_wart", "chorus_flower", "soul_fire"):
        return n, {} if n == "soul_fire" else {"age": str(s["age"])}
    if n in ("wheat", "carrots", "potatoes", "sweet_berry_bush"):
        return n, {"age": str(s["growth"])}
    if n == "beetroots":
        return n, {"age": str({0: 0, 1: 1, 2: 1, 3: 2, 4: 2, 5: 2, 6: 2, 7: 3}[int(s["growth"])])}
    if n in ("melon_stem", "pumpkin_stem"):
        return (n, {"age": str(s["growth"])}) if int(face) < 2 else ("attached_" + n, {"facing": SIX[int(face)]})
    if n in ("pink_petals", "wildflowers", "leaf_litter"):
        return n, {"facing": way, "segment_amount" if n == "leaf_litter" else "flower_amount": str(int(s["growth"]) + 1)}
    if "upper_block_bit" in s:
        if n == "pale_moss_carpet":
            return n, {"bottom": flag(not int(s["upper_block_bit"])), **{side: {"short": "low"}.get(v := s[f"pale_moss_carpet_side_{side}"], v) for side in SIDES}}
        return n, {"half": "upper" if int(s["upper_block_bit"]) else "lower", **({"facing": way} if way else {})}
    if n == "seagrass":
        kind = s["sea_grass_type"]
        return ("seagrass", {}) if kind == "default" else ("tall_seagrass", {"half": "upper" if kind == "double_top" else "lower"})
    if n == "kelp":
        return n, {"age": str(s["kelp_age"])}
    if n == "bubble_column":
        return n, {"drag": flag(s["drag_down"])}
    if n == "pointed_dripstone":
        return n, {"vertical_direction": "down" if int(s["hanging"]) else "up", "thickness": {"merge": "tip_merge"}.get(s["dripstone_thickness"], s["dripstone_thickness"])}
    if n == "sea_pickle":
        return n, {"pickles": str(int(s["cluster_count"]) + 1)}
    if n == "turtle_egg":
        return n, {"eggs": str(("one_egg", "two_egg", "three_egg", "four_egg").index(s["turtle_egg_count"]) + 1), "hatch": str(("no_cracks", "cracked", "max_cracked").index(s["cracked_state"]))}
    if n == "rail":
        return n, {"shape": ("north_south", "east_west", "ascending_east", "ascending_west", "ascending_north", "ascending_south", "south_east", "south_west", "north_west",
                             "north_east")[int(s["rail_direction"])]}
    if n == "bamboo":
        return n, {"age": "1" if s["bamboo_stalk_thickness"] == "thick" else "0", "leaves": {"no_leaves": "none", "small_leaves": "small", "large_leaves": "large"}[s["bamboo_leaf_size"]]}
    if n in ("cave_vines", "cave_vines_head_with_berries", "cave_vines_body_with_berries"):
        return "cave_vines", {"berries": flag("berries" in n), "age": str(s["growing_plant_age"])}
    if n in ("weeping_vines", "twisting_vines"):
        return n, {"age": str(s[f"{n}_age"])}
    if n == "pale_hanging_moss":
        return n, {"tip": flag(s["tip"])}
    if n in ("trial_spawner", "vault"):
        return n, {"ominous": flag(s["ominous"]), **({"facing": way} if way else {})}
    if n == "sculk_shrieker":
        return n, {"can_summon": flag(s["can_summon"])}
    if n == "dried_ghast":
        return n, {"facing": way, "hydration": str(s["rehydration_level"])}
    if n.endswith("_shelf") and "powered_shelf_type" in s:
        return n, {"facing": way, "side_chain": {"0": "unconnected"}.get(str(s["powered_shelf_type"]), "?")}
    if n == "flower_pot" or n.endswith(("_pressure_plate", "_sapling")) or n in ("tnt", "suspicious_sand", "suspicious_gravel", "sculk_sensor", "sculk_catalyst") or n.endswith("_coral_fan"):
        return n, {}
    return n, {"facing": way} if way else {}


#: In Bedrock ein Block, in Java mehrere: der gemeinsame Name
COMMON = ((re.compile(r"^(?:white|orange|magenta|light_blue|yellow|lime|pink|gray|light_gray|cyan|purple|blue|brown|green|red|black)_(bed|wall_banner|banner)$"),
           lambda m: {"banner": "standing_banner"}.get(m[1], m[1])),
          (re.compile(r"^potted_\w+$"), lambda m: "flower_pot"), (re.compile(r"^(weeping_vines|twisting_vines|cave_vines|kelp)_plant$"), lambda m: m[1]),
          (re.compile(r"^(?:cave|void)_air$"), lambda m: "air"))
#: Eigenschaften, die ein Körper oder Stiel in Java gar nicht hat, in Bedrock aber schon
ONLY_TIP = {"kelp_plant", "weeping_vines_plant", "twisting_vines_plant", "cave_vines_plant"}
#: Das trägt in Bedrock die Blockentität: `facts` und `known` vergleichen es (die andere Hälfte einer Truhe, das Buch auf dem Pult, die Drehung eines Schädels, die Haltung einer Statue)
ELSEWHERE = re.compile(r"^(?:(?:trapped_)?chest type|lectern has_book|\w+_(?:skull|head) rotation|\w*copper_golem_statue copper_golem_pose)$")
#: Haltungen der Kupfergolem-Statue in der Reihenfolge ihrer Nummern (gemessen am Komparator: 1 bis 4)
POSES = ("standing", "sitting", "running", "star")


def differs(state: str, bed: str) -> list:
    """Vergleicht einen Java-Zustand (Minecraft) mit seinem Bedrock-Zustand. [(Eigenschaft, in Java, in Bedrock)]"""
    name, want = parse(state)
    known, _, inner = bed.partition("[")
    name, known = name.removeprefix("minecraft:"), known.removeprefix("minecraft:")
    s = dict(pair.split("=", 1) for pair in inner.rstrip("]").split(",") if pair)
    got_name, got = java(known, s)
    common = name
    for pattern, short in COMMON:
        if m := pattern.match(name):
            common = short(m)
    out = [] if common == got_name else [("Name", name, got_name)]
    for k, v in want.items():
        if k in TECHNIC or ELSEWHERE.match(f"{name} {k}"):
            continue
        have = got.get(k, "–")
        if isinstance(have, tuple) and v in have or have == "?" and v == "false":
            continue
        if name == "sea_pickle" and k == "waterlogged" or k == "facing" and want.get("face") in ("floor", "ceiling") and name.endswith("_button"):
            continue
        if have != v:
            out.append((k, v, have))
    if name == "sea_pickle" and (s["dead_bit"] == "0") != (want.get("waterlogged") == "true"):
        out.append(("lebt", want.get("waterlogged"), flag(s["dead_bit"] == "0")))
    return out


def own(state: str, bed: str) -> list:
    """Dasselbe für einen Block der Mod (Regeln in kaw/blockstates.py)."""
    (name, want), (known, _, inner), out = parse(state), bed.partition("["), []
    s = dict(pair.split("=", 1) for pair in inner.rstrip("]").split(",") if pair)
    if known != name:
        return [("Name", name, known)]
    linked = {side: s.get(f"minecraft:connection_{side}") == "1" for side in SIDES}
    for k, v in want.items():
        plain = s.get("kaw:" + k)
        if k in ("waterlogged", "distance") or k == "powered" and plain is None:
            continue
        if k == "facing":
            have = s.get("minecraft:cardinal_direction", s.get("minecraft:block_face"))
        elif k == "axis" and "minecraft:block_face" in s:
            have = {"up": "y", "down": "y", "north": "z", "south": "z", "east": "x", "west": "x"}[s["minecraft:block_face"]]
        elif k in ("half", "part") and "minecraft:multi_block_part" in s:
            order = ("foot", "head") if v in ("foot", "head") else ("lower", "upper") if k == "half" else ("lower", "middle", "upper")
            have = order[int(s["minecraft:multi_block_part"])]
        elif k == "part" and "kaw:x" in s:                       # die Siegelplatte, fünf mal fünf Stücke
            have = str(5 * int(s["kaw:z"]) + int(s["kaw:x"]))
        elif k == "half":
            have = s.get("minecraft:vertical_half")
        elif k == "type":
            have = "double" if s.get("kaw:double") == "1" else s.get("minecraft:vertical_half")
        elif k == "shape":
            have = {"none": "straight"}.get(s["minecraft:corner"], s["minecraft:corner"])
        elif k in SIDES and f"minecraft:connection_{k}" in s:
            have = flag(linked[k]) if v in ("true", "false") else "none" if not linked[k] else "tall" if s["kaw:tall"] == "1" else "low"
        elif k == "up" and "kaw:post" in s:                      # der Pfosten steht von selbst, wo die Mauer nicht gerade durchläuft
            have = flag(s["kaw:post"] == "1" or not any(linked.values()) or linked["north"] != linked["south"] or linked["west"] != linked["east"])
        elif k == "age" and int(v) > 7 and plain is not None:    # 26 Alter in Java, acht hier
            v, have = str(int(v) * 8 // 26), plain
        else:
            have = flag(plain) if plain in ("0", "1") and v in ("true", "false") else plain
        if have != v:
            out.append((k, v, have))
    return out


# ==================================================================================================================== Daten
#: Bannermuster: Kürzel in Bedrock -> Name in Java
PATTERNS = {"bs": "stripe_bottom", "ts": "stripe_top", "ls": "stripe_left", "rs": "stripe_right", "cs": "stripe_center", "ms": "stripe_middle", "drs": "stripe_downright", "dls": "stripe_downleft",
            "ss": "small_stripes", "cr": "cross", "sc": "straight_cross", "vh": "half_vertical", "vhr": "half_vertical_right", "hh": "half_horizontal", "hhb": "half_horizontal_bottom",
            "bl": "square_bottom_left", "br": "square_bottom_right", "tl": "square_top_left", "tr": "square_top_right", "bt": "triangle_bottom", "tt": "triangle_top", "bts": "triangles_bottom",
            "tts": "triangles_top", "mc": "circle", "mr": "rhombus", "bo": "border", "cbo": "curly_border", "bri": "bricks", "gra": "gradient", "gru": "gradient_up", "cre": "creeper", "sku": "skull",
            "flo": "flower", "moj": "mojang", "glb": "globe", "pig": "piglin", "flw": "flow", "gus": "guster"}
SKULLS = ("skeleton", "wither_skeleton", "zombie", "player", "creeper", "dragon", "piglin")
#: Pflanzen im Topf: Java-Name hinter „potted_“, wo er vom Namen der Pflanze in Bedrock abweicht
PLANTS = {"deadbush": "dead_bush", "azalea": "azalea_bush", "flowering_azalea": "flowering_azalea_bush"}
#: Die Schriftfarben (Farbstoffe) als Zahl, wie sie auf dem Schild steht
INK = {"white": 0xF0F0F0, "red": 0xB02E26, "black": 0}
#: Beutetabellen von Minecraft, die in Bedrock an anderer Stelle liegen
LOOT = {"archaeology/trail_ruins_common": "entities/trail_ruins_brushable_block_common", "archaeology/trail_ruins_rare": "entities/trail_ruins_brushable_block_rare",
        "archaeology/desert_pyramid": "entities/desert_pyramid_brushable_block", "archaeology/desert_well": "entities/desert_well_brushable_block",
        "archaeology/ocean_ruin_warm": "entities/warm_ocean_ruins_brushable_block", "archaeology/ocean_ruin_cold": "entities/cold_ocean_ruins_brushable_block"}


def words(text) -> str:
    """Eine Zeile Text ohne Form: Schlüssel und Wörter"""
    if isinstance(text, str):
        return text
    if isinstance(text, (list, tuple)):
        return "".join(map(words, text))
    inner = [text.get("text", ""), text.get("translate", "")] + [words(text[k]) for k in ("with", "extra", "rawtext") if k in text]
    return "|".join(w for w in inner if w)


def facts(state: str, nbt: dict | None) -> dict:
    """Was ein Java-Block außer seinem Zustand noch weiß: Farbe, Muster, Beute, Pflanze, Text …"""
    name, p = parse(state)
    name, nbt, out = name.removeprefix("minecraft:"), nbt or {}, {}
    if m := re.match(rf"^({'|'.join(COLORS)})_(?:bed|wall_banner|banner)$", name):
        out["Farbe"] = m[1]
        if not name.endswith("_bed"):
            out["Muster"] = [(layer["pattern"] if isinstance(layer["pattern"], str) else "eigenes", layer["color"]) for layer in nbt.get("patterns", [])]
    if m := re.match(r"^(\w+?)_(wall_)?(?:skull|head)$", name):
        out |= {"Kopf": m[1], "Drehung": "Wand" if m[2] else int(p["rotation"])}
    if name.startswith("potted_"):
        out["Pflanze"] = name[7:]
    if "LootTable" in nbt:
        out["Beute"] = nbt["LootTable"]
    if name == "chest" and p["type"] != "single":
        # (wo die andere Hälfte steht: die linke hat sie im Uhrzeigersinn neben ihrer Blickrichtung)
        out["doppelt"] = list({"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}[LEFT[p["facing"]] if p["type"] == "right" else BACK[LEFT[p["facing"]]]])
    if name == "spawner":
        out["Wesen"] = nbt.get("SpawnData", {}).get("entity", {}).get("id")
    if "front_text" in nbt:
        for side, short in (("front_text", "vorn"), ("back_text", "hinten")):
            text = nbt[side]
            if any(words(line) for line in text["messages"]):
                out |= {f"Text {short}": [words(line) for line in text["messages"]], f"Tinte {short}": text["color"], f"leuchtet {short}": bool(text["has_glowing_text"])}
        if nbt.get("is_waxed"):
            out["gewachst"] = True
    if p.get("has_book") == "true":
        out["Buch"] = True
    if name.endswith("copper_golem_statue"):
        out["Haltung"] = p["copper_golem_pose"]
    if name == "frame":
        out |= {"Inhalt": (nbt.get("Item") or {}).get("id"), "Drehung": nbt.get("ItemRotation", 0)}
    if name == "trial_spawner":
        out["Prüfung"] = nbt["normal_config"].split("/")[-2]
    if name == "vault":
        out |= {"Beute": nbt["config"].get("loot_table", "minecraft:chests/trial_chambers/reward"), "Schlüssel": nbt["config"]["key_item"]["id"]}
    return out


def known(state: str, data: dict | None, sign: list | None) -> dict:
    """Dasselbe aus einer Kachel: der Bedrock-Zustand, seine Blockentität und die Aufschrift aus sites.js [x, y, z, vorn, hinten]."""
    name, _, inner = state.partition("[")
    s = dict(pair.split("=", 1) for pair in inner.rstrip("]").split(",") if pair)
    name, data, out = name.removeprefix("minecraft:"), data or {}, {}
    kind = data.get("id")
    if name == "bed":
        out["Farbe"] = COLORS[data["color"]] if kind == "Bed" else "white"
    if name in ("wall_banner", "standing_banner"):
        out |= {"Farbe": COLORS[15 - data.get("Base", 0)], "Muster": [("minecraft:" + PATTERNS[layer["Pattern"]], COLORS[15 - layer["Color"]]) for layer in data.get("Patterns", [])]}
    if name.endswith(("_skull", "_head")):
        out |= {"Kopf": SKULLS[data["SkullType"]] if kind == "Skull" else re.sub("_(skull|head)$", "", name), "Drehung": round(data.get("Rotation", 0) / 22.5) if s["facing_direction"] == "1" else "Wand"}
    if name == "flower_pot" and "PlantBlock" in data:
        plant = data["PlantBlock"]["name"].removeprefix("minecraft:")
        out["Pflanze"] = PLANTS.get(plant, plant)
    if "LootTable" in data:
        path = data["LootTable"].removeprefix("loot_tables/").removesuffix(".json")
        out["Beute"] = path
    if data.get("pairx") is not None:
        out["doppelt"] = [data["pairx"] - data["x"], data["pairz"] - data["z"]]
    if kind == "MobSpawner":
        out["Wesen"] = data["EntityIdentifier"]
    if name.endswith("sign"):
        sides = [(sign or [0] * 4)[3:4], (sign or [])[4:5]]
        for text, short, key in ((sides[0], "vorn", "FrontText"), (sides[1], "hinten", "BackText")):
            if text and text[0] and any(words(line) for line in text[0]):
                look = data.get(key, {})
                ink = look.get("SignTextColor", 0) & 0xFFFFFF
                out |= {f"Text {short}": [words(line) for line in text[0]], f"Tinte {short}": next((c for c, v in INK.items() if v == ink), hex(ink)), f"leuchtet {short}": bool(look.get("IgnoreLighting", 0))}
        if data.get("IsWaxed"):
            out["gewachst"] = True
    if name == "lectern" and data.get("hasBook"):
        out["Buch"] = True
    if name.endswith("copper_golem_statue"):
        out["Haltung"] = POSES[data.get("Pose", 0)]
    if kind in ("ItemFrame", "GlowItemFrame"):
        out |= {"Inhalt": data.get("Item", {}).get("Name"), "Drehung": round(data.get("ItemRotation", 0) / 45)}
    if kind == "TrialSpawner":
        out["Prüfung"] = data["spawn_data"]["TypeId"]
    if kind == "Vault":
        out |= {"Beute": data["config"]["loot_table"].removeprefix("loot_tables/").removesuffix(".json"), "Schlüssel": data["config"]["key_item"]["Name"]}
    return out


#: Prüfungsspawner: Java nennt nur seine Einstellung, Bedrock das Wesen
TRIALS = {"poison_skeleton": "bogged", "baby_zombie": "zombie<minecraft:as_baby>"}
#: Kreuze zeigt die Mod nirgends
CROSSES = ("minecraft:cross", "minecraft:straight_cross")


def alike(key: str, java_value, bedrock_value) -> bool:
    """Meinen beide dasselbe? (Beutetabellen und Wesen heißen in Bedrock teils anders)"""
    if key == "Beute" and isinstance(java_value, str) and isinstance(bedrock_value, str):
        space, _, path = java_value.partition(":")
        return bedrock_value in (path, LOOT.get(path) if space == "minecraft" else path)
    if key == "Drehung" and isinstance(java_value, int) and isinstance(bedrock_value, int):
        return java_value % 16 == bedrock_value % 16
    if key == "Prüfung" and java_value:
        return bedrock_value == "minecraft:" + TRIALS.get(java_value, java_value)
    return java_value == bedrock_value


def why(key: str, java_value, bedrock_value) -> str | None:
    """Ein bekannter Grund, aus dem beide Seiten verschiedenes sagen; None: keiner, also ein Fehler."""
    if key == "Beute" and java_value and bedrock_value:
        if bedrock_value in (java_value.replace("minecraft:chests/bastion_", "chests/site/hortfeste_"), "chests/site/trap_dispenser" if java_value.endswith("jungle_temple_dispenser") else 0):
            return "Tabelle von Minecraft unter eigenem Namen (so kommt sie ausgedünnt)"
    if key == "Wesen" and java_value and bedrock_value and java_value.partition(":")[2] == bedrock_value.partition(":")[2]:
        return "Wesen von Minecraft statt der eigenen Fassung"
    if key == "Muster" and java_value:
        layers = [(pattern if pattern.startswith("minecraft:") else "minecraft:rhombus", color) for pattern, color in java_value if pattern not in CROSSES]
        if layers == [tuple(layer) for layer in bedrock_value or []]:
            return "Wappentier als Raute" if any(not pattern.startswith("minecraft:") for pattern, _ in java_value) else "Kreuz weggelassen"
    if key == "Buch" and java_value and not bedrock_value:
        return "Buch auf dem Pult: zu lesen (events/lectern.js), aber nicht zu sehen"
    return None


# ==================================================================================================================== Der Handgriff: was Java daraus macht
RIGHT = {b: a for a, b in LEFT.items()}
#: Wie ein Block sich stellt, wenn ein Spieler ihn auf den Boden setzt: mit der Front zu ihm, in seine Blickrichtung, quer dazu
TOWARD = set("furnace blast_furnace smoker chest ender_chest loom stonecutter carved_pumpkin jack_o_lantern beehive bee_nest lectern chiseled_bookshelf yellow_glazed_terracotta oak_trapdoor "
             "oak_shelf end_portal_frame leaf_litter pink_petals wildflowers dried_ghast waxed_copper_golem_statue vault".split())
ALONG = set("campfire soul_campfire bell grindstone decorated_pot oak_stairs oak_fence_gate oak_door bed straw_bed lever stone_button".split())
#: Halb gedreht sehen sie genauso aus (ein Zauntor nur, solange es zu ist: Beim Öffnen dreht es sich in beiden Fassungen von dem weg, der es öffnet)
EVEN = {"grindstone", "decorated_pot", "anvil", "bell", "oak_fence_gate"}
#: Sechzehnteldrehung einer Himmelsrichtung
SIXTEENTH = {"south": 0, "west": 4, "north": 8, "east": 12}


def placed(name: str, where: str, look: str) -> dict:
    """Die Eigenschaften, die Java einem Block gibt (`getStateForPlacement`), wenn ein Spieler mit Blick nach `look` ihn auf den Boden, an die Wand vor sich oder unter die Decke setzt."""
    away = BACK[look]
    if name.endswith("_button") and where != "Wand":         # (wie er dort liegt, längs oder quer, kennt Bedrock nicht)
        return {"face": "floor" if where == "Boden" else "ceiling"}
    if where == "Boden":
        if name in ("standing_banner", "oak_sign"):
            return {"rotation": str(SIXTEENTH[away])}
        if name in ("end_rod", "lightning_rod", "amethyst_cluster"):
            return {"facing": "up"}
        return {"facing": RIGHT[look] if name == "anvil" else away if name in TOWARD else look if name in ALONG else "?"}
    if where == "Decke":
        if name == "oak_hanging_sign":
            return {"rotation": str(SIXTEENTH[away])}
        return {"facing": "down" if name in ("end_rod", "lightning_rod", "amethyst_cluster") else look}
    if name in ("oak_log", "iron_chain"):
        return {"axis": "z" if look in ("north", "south") else "x"}
    if name in ("glow_lichen", "vine"):
        return {look: "true"}
    if name == "oak_wall_hanging_sign":                      # steht quer zur Wand: Welche der beiden Seiten vorn ist, entscheidet der Blick daneben
        return {"facing": (LEFT[look], RIGHT[look])}
    return {"facing": look if name in ("bell", "cocoa", "hopper") else away}


def hands(protocol: Path) -> int:
    """Hält das Protokoll von tests/richtungen.js gegen `placed`."""
    good, bad, seen = 0, 0, set()
    for line in protocol.read_text(encoding="utf-8", errors="replace").splitlines():
        found = re.search(r"\[KAW\] RICHTUNG (\[.*\])\s*$", line)
        if not found:
            continue
        where, item, look, blocks, *opened = json.loads(found[1])
        for state, cells in (("gesetzt", blocks), *(("geöffnet", o) for o in opened)):
            own = [(at, block, states) for at, block, states in cells if at == [0, 0, 0]]
            if not own:
                print(f"{where} {item} {look}: nichts zu messen ({[c[1] for c in cells]})")
                bad += 1
                continue
            _, block, states = own[0]
            name, have = java(block.removeprefix("minecraft:"), {k: int(v) if isinstance(v, bool) else v for k, v in states.items()})
            want = placed(name, where, look) | ({"open": "true"} if state == "geöffnet" else {})
            wrong = {k: (v, have.get(k)) for k, v in want.items() if have.get(k) != v and not (isinstance(v, tuple) and have.get(k) in v) and not (isinstance(have.get(k), tuple) and v in have[k])
                     and not (name in EVEN and state == "gesetzt" and k == "facing" and have.get(k) == BACK.get(v))}
            seen.add((where, name))
            good, bad = good + (not wrong), bad + bool(wrong)
            if wrong:
                print(f"{where} {item}, Blick {look}, {state}: " + ", ".join(f"{k} in Java {v}, hier {h}" for k, (v, h) in wrong.items()), f"({block} {json.dumps(states)})")
    print(f"{len(seen)} Blöcke von Hand gesetzt, {good} Handgriffe wie in Java, {bad} anders")
    return 1 if bad or not good else 0


if __name__ == "__main__":
    sys.exit(hands(Path(sys.argv[1])))

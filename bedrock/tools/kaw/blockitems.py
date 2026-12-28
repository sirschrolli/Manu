"""Die Blöcke als Gegenstände: Name und Beschreibung, Bild oder 3D-Ansicht in Inventar und Hand, Stapel, Brennwert, Platz im Kreativ-Inventar.

Bedrock macht aus jedem Block von selbst einen Gegenstand mit derselben Kennung. Wo Java ein flaches Bild zeigt oder der Gegenstand mehr kann
(brennt, kompostiert, ist selten, hat eine Beschreibung), ersetzt ihn eine eigene Datei bp/items/<name>.json (replace_block_item)."""
from __future__ import annotations

import json
import re

import numpy as np
from PIL import Image

from . import blockart
from .blockmodels import Element, corners
from .blockrules import java_tag, java_tags
from .common import MOD

try:
    from .itemtext import Texts      # Name und Beschreibung wie bei den Gegenständen
except ImportError:
    Texts = None
try:
    from . import tabs
except ImportError:
    tabs = None

FORMAT = "1.26.70"
#: Was man setzt und isst: Es liegt im Kreativ-Inventar nicht bei Blumen und Werkstätten, sondern unter „Nahrung“, an seinem Platz im Reiter der Java-Mod (items.py: catalog)
FOOD = ("hops", "grapes", "rice", "cheese_wheel", "feast")
#: Gruppen im Kreativ-Inventar: Kategorie, Schlüssel, Bild, Muster (der Name muss ganz passen), deutsch, englisch – die erste passende zählt
GROUPS = [
    ("items", "farming", "tomato", "|".join(FOOD), "Nahrung", "Food"),
    ("nature", "ores", "draconium_ore", r".*_ore|(rust_)?dragon_fossil", "Erze", "Ores"),
    ("construction", "stairs", "medieval_stone_stairs", r".*_stairs", "Treppen", "Stairs"),
    ("construction", "slabs", "medieval_stone_slab", r".*_slab", "Stufen", "Slabs"),
    ("construction", "walls", "medieval_stone_wall", r".*_(wall|battlement)(?<!dart_wall)", "Mauern und Zinnen", "Walls and Battlements"),
    ("construction", "fences", "glimmerwood_fence", r".*_fence(_gate)?", "Zäune und Tore", "Fences and Gates"),
    ("construction", "doors", "castle_door", r".*_(door|trapdoor|shutters)", "Türen und Läden", "Doors and Shutters"),
    ("construction", "glass", "stained_window", r"leaded_glass(_pane)?|stained_window|window_\w+|mirror_glass", "Glas und Fenster", "Glass and Windows"),
    ("nature", "trees", "glimmerwood_log", r".*_(log|wood|leaves|sapling)|.*mushroom_(cap|stem)|crystal_foliage|gnarled_roots|thorn_hedge", "Bäume und Laub", "Trees and Leaves"),
    ("construction", "wood", "timber_frame_cross", r".*_planks|.*timber_\w+", "Holz und Fachwerk", "Wood and Timber Framing"),
    ("construction", "roofs", "red_roof_tiles", r".*(roof(_tiles)?|shingles|plaster)", "Dächer und Putz", "Roofs and Plaster"),
    ("construction", "lights", "steel_lantern", r".*(_lantern|_sconce)|chandelier", "Laternen und Leuchter", "Lanterns and Chandeliers"),
    ("nature", "treasure", "draconium_block", r"(meteoric_iron|carbon|gemstone|konterit|aetherit|draconium|wyvernit|steel|mithril|salt|rose_quartz|sea_silver|chaos_iron|fire_opal"
     r"|phasit|tin|bronze|titanium|ruby|sapphire|echo_crystal|moonsilver|nightsteel|soul_crystal|abyssite|dusk_quartz|sky_iron|chronit|aquamarine|moonstone|gold_leaf|nacre)_block", "Metall und Edelstein",
     "Metal and Gems"),
    ("nature", "nests", "fire_dragon_egg", r".*_dragon_egg|spider_eggs|.*_cocoon|weaver_nest|silk_(block|strands)|moth_silk|star_(silk|weave|web)", "Eier, Nester und Seide",
     "Eggs, Nests and Silk"),
    ("nature", "sea", "purple_sea_anemone", r".*(anemone|_shells|_coral|_kelp|_algae)|tube_worms|hydrothermal_vent|vent_rock|sulfur_crust", "Leben im Meer", "Sea Life"),
    ("nature", "crystals", "amber_cluster", r".*(_crystal|_cluster)|star_quartz|glacier_ice|icicle|starstone", "Kristalle und Eis", "Crystals and Ice"),
    ("nature", "plants", "garden_rose", r".*(_vines|_reeds|_sprouts|_fern|_bell|_grass|_blossom|_rose|_flower|_lily|_bloom|_shroom|_mushroom)(?<!soul_bell)(?<!shadow_grass)(?<!fae_grass)"
     r"|lavender|moonflower|fireweed|glowcap|ghostcap|bramble|reeds|starlace|moonbell|thornbriar|puffball|.*_petals|vale_iris|dragon_thorn", "Blumen und Kräuter", "Flowers and Herbs"),
    ("nature", "ground", "shadow_grass", r".*(_soil|_moss|_mycelium|_sand|_grass|_farmland|_path)|ash_\w+|cinder_soil|peat|rubble|quicksand|quagmire|stardust|ember_vent|meteorite"
     r"|(glowing_)?volcanic_rock|shale|rime_stone|stormstone|charged_stormstone|rift_stone|fulgurite|abyssal_stone|(deep_)?shadow_stone|void_stone|chaos_stone|tide_stone"
     r"|faestone|world_seam|(cracked_)?red_earth|rust_rock|dragon_bone_block|petrified_horn|dragon_fang", "Böden und Gestein", "Soils and Rocks"),
    ("construction", "furniture", "throne", r"oak_(chair|bench|table)|throne|coffin|.*_rug|.*_statue|topiary_\w+|rose_arch|velvet_\w+|statue_pedestal|wagon_wheel|tent|loose_book",
     "Möbel und Garten", "Furniture and Garden"),
    ("construction", "treasures", "jeweled_crown", r".*_(trophy|crown|chalice|idol|casket)|statuette|clock_heart|crystal_ball", "Trophäen und Schätze", "Trophies and Treasures"),
    ("construction", "kingdom", "town_banner", r"town_banner|border_stone|waystone|(wanted|tourney)_board|(recruitment|map)_table|jail_ledger|prison_bunk|inn_register|tilt"
     r"|market_stall", "Königreich", "Kingdom"),
    ("construction", "workshops", "smithing_anvil", r".*(_anvil|_table|_bench|_kettle|_barrel|_stove|_oven|_board|_cauldron|_forge|_kitchen)|still|smokehouse", "Werkstätten und Küche", "Workshops and Kitchen"),
    ("construction", "traps", "dungeon_spikes", r"trap_plate|dart_wall|brittle_tile|boulder_trap|pendulum|symbol_stone|riddle_stone|secret_\w+|step_stone|spring_plate|snare|animal_trap"
     r"|dungeon_\w+|sacrifice_altar|revive_shrine|wishing_well", "Fallen und Verliese", "Traps and Dungeons"),
    ("construction", "legends", "serpent_altar", r".*_(altar|mirror|seal|throne|desk)|raven_banner|stage_hat|error_core|missing_block|static_block|keeper_stone|soul_bell",
     "Altäre und Legenden", "Altars and Legends"),
    ("construction", "stone", "medieval_stone", r".*", "Steine und Ziegel", "Stones and Bricks"),
]
FUEL = {"time_wood_blocks": 15, "time_wood_slabs": 7.5, "time_coal_block": 800, "time_boats": 60, "time_coal": 80}
COMPOST = {"low": 30, "low_medium": 50, "medium": 65, "medium_high": 85, "always_add_one": 100}
#: Gegenstände, die man nur auf Wasser setzt
ON_WATER = {"moon_lily"}
#: Fenstermuster -> Farben, in denen das Fenster im Kreativ-Inventar liegt (Grund, Motiv); „rose“ ist der Gegenstand des Blocks selbst, „cross“ das Baumfenster
WINDOWS = {"rose": ("blue", "red"), "lily": ("blue", "yellow"), "cross": ("red", "white"), "shield": ("light_blue", "red"), "star": ("purple", "yellow"),
           "sun": ("light_blue", "orange"), "moon": ("blue", "white"), "crown": ("purple", "red"), "dragon": ("green", "red"), "sword": ("red", "brown"),
           "lozenge": ("light_blue", "blue"), "frame": ("white", "blue")}
#: Merkmale (Tags) der Gegenstände, nach denen Rezepte fragen – die von Minecraft; die der Mod kommen alle mit
ITEM_TAGS = {"minecraft:planks", "minecraft:logs", "minecraft:logs_that_burn", "minecraft:wooden_slabs", "minecraft:stone_tool_materials",
             "minecraft:stone_crafting_materials"}


class BlockItems:
    def __init__(self, maker):
        self.maker, self.ctx = maker, maker.ctx
        self.texts = Texts(self.ctx) if Texts else None
        self.order = self._order()
        self.placed = {}      # Kennung -> Kategorie
        self.groups = {row[1]: [] for row in GROUPS}
        for name in self.order:
            category, key = next((r[0], r[1]) for r in GROUPS if re.fullmatch(r[3], name))
            self.groups[key].append(name)
            self.placed[name] = category

    def _order(self) -> list:
        """Alle Blöcke, die im Kreativ-Inventar liegen, in der Reihenfolge der Java-Mod."""
        ctx = self.ctx
        mine = [full.split(":")[1] for full, item in ctx.items.items() if item.get("block") == full]
        if tabs:
            read = tabs.read(ctx)
            listed = [n for tab, names in read.items() if tab != "_ohne" for n in names]
            mine = [n for n in dict.fromkeys(listed) if n in set(mine)]
        out = []
        for name in dict.fromkeys(mine):
            out += [f"window_{p}" if p != "rose" else name for p in WINDOWS] if name == "stained_window" else [name]
        return out

    # ------------------------------------------------------------------------------------------------ Java: wie der Gegenstand aussieht
    def definition(self, name: str) -> dict:
        return json.loads(self.ctx.source(f"assets/{MOD}/items/{name}.json").read_text(encoding="utf-8"))["model"]

    def flat(self, model: str) -> list | None:
        """Die Bilder eines flachen Gegenstands (layer0, layer1 …) oder None, wenn er ein Modell hat."""
        textures = {}
        while model:
            space, path = model.split(":") if ":" in model else ("minecraft", model)
            if space == "minecraft":
                return [textures[k] for k in sorted(textures) if k.startswith("layer")] if path in ("item/generated", "item/handheld") else None
            data = json.loads(self.ctx.source(f"assets/{space}/models/{path}.json").read_text(encoding="utf-8"))
            textures = {**data.get("textures", {}), **textures}
            if "elements" in data:
                return None
            model = data.get("parent")
        return None

    def picture(self, name: str, layers: list, tints: list) -> str:
        """Das flache Bild eines Gegenstands, angemeldet im Bildatlas der Gegenstände."""
        images = self.maker.images
        out = None
        for i, texture in enumerate(layers):
            texture = texture["sprite"] if isinstance(texture, dict) else texture
            pixels = images.frames(texture)[0].astype(float)
            if i < len(tints) and "value" in tints[i]:
                value = tints[i]["value"]
                pixels[..., :3] *= np.array([value >> 16 & 255, value >> 8 & 255, value & 255]) / 255
            if out is None:
                out = pixels
            else:
                a, b = pixels[..., 3:] / 255, out[..., 3:] / 255
                total = a + b * (1 - a)
                out = np.concatenate([np.where(total > 0, (pixels[..., :3] * a + out[..., :3] * b * (1 - a)) / np.maximum(total, 1e-9), 0), total * 255], -1)
        return self.save(name, np.rint(out).clip(0, 255).astype(np.uint8))

    def save(self, name: str, pixels: np.ndarray) -> str:
        path = f"textures/kaw/item/{name}"
        file = self.ctx.rp / (path + ".png")
        file.parent.mkdir(parents=True, exist_ok=True)
        Image.fromarray(pixels, "RGBA").save(file, optimize=True)
        return self.ctx.item_texture(name, path)

    def visual(self, name: str, spec, look) -> dict | None:
        """minecraft:item_visual: das Modell in Hand und Inventar, wenn es ein anderes ist als das des Blocks im Grundzustand."""
        maker = self.maker
        d = self.definition(name)
        kind = d["type"].split(":")[1]
        if kind == "composite":
            models = [(m["model"], [16 * v for v in m.get("transformation", {}).get("translation", (0, 0, 0))]) for m in d["models"] if m["type"].endswith(":model")]
        elif kind == "model":
            models = [(d["model"], (0, 0, 0))]
        else:
            return None
        shown = maker.models(models[0][0]).display
        usual = maker.models("minecraft:block/block").display
        if "multipart" in maker.blockstate(name):
            same = False
        else:
            v = maker.variant(name, spec.plan.java(next(iter(spec.plan.every()))))
            same = v["model"] == models[0][0] and len(models) == 1 and look.turn == (0, 0) and not v.get("uvlock")
        if same and shown == usual:
            return None
        elements = []
        for model, (x, y, z) in models:
            for e in maker.elements(model):
                move = lambda p: (p[0] + x, p[1] + y, p[2] + z)  # noqa: E731, B023
                elements.append(Element(move(e.lo), move(e.hi), e.faces, move(e.origin), e.turn))
        elements = _shrunk(elements)
        geometry, materials = maker.build(models[0][0].split("/")[-1], [("block", elements)], spec.colors(spec.plan.java(next(iter(spec.plan.every())))), spec,
                                          display=_display(shown, usual), item=True)
        return {"geometry": geometry, "material_instances": materials}

    # ------------------------------------------------------------------------------------------------ Bedrock
    def add(self, name: str, spec, look) -> tuple:
        """Meldet Name, Bild und Platz an. Gibt (Kategorie des Blocks, weitere Bausteine des Blocks) zurück."""
        ctx, full = self.ctx, f"{MOD}:{name}"
        ctx.text_from(f"tile.{full}.name", spec.data["name"])
        item = ctx.items.get(full)
        if item is None or item.get("block") != full:
            return None, {}
        if name == "stained_window":                                        # der Gegenstand zum Block ist die Rosette; ihre Farben schreibt das Script an jeden Stapel, eine feste Zeile widerspräche ihnen
            item = {**item, "name": f"block.{MOD}.stained_window.rose", "tooltip": []}
        if self.texts:
            shown = self.texts.add(name, item)
        else:
            shown = f"item.{full}"
            ctx.text_from(shown, item["name"])
        c = {k.split(":")[1]: v for k, v in item["components"].items()}
        out, own = {}, {}
        d = self.definition(name)
        flat_model = d["model"] if d["type"].endswith(":model") else next((case["model"]["model"] for case in d.get("cases", []) if case.get("when") == "gui"), None)
        layers = self.flat(flat_model) if isinstance(flat_model, str) else None
        if name == "stained_window":
            self.windows(full)
            out["minecraft:icon"] = {"textures": {"default": self.window_picture("rose")}}
        elif layers:
            out["minecraft:icon"] = {"textures": {"default": self.picture(name, layers, d.get("tints", []))}}
        else:
            visual = self.visual(name, spec, look)
            if visual:
                own["minecraft:item_visual"] = visual
        if c.get("max_stack_size", 64) != 64:
            out["minecraft:max_stack_size"] = c["max_stack_size"]
        if c.get("rarity", "common") != "common":
            out["minecraft:rarity"] = c["rarity"]
        if "is_fire" in str(c.get("damage_resistant")):
            out["minecraft:fire_resistant"] = {"value": True}
        if fuel := c.get("cooking_fuel"):
            out["minecraft:fuel"] = {"duration": FUEL[fuel["burn_time"].split("/")[1]]}
        if compost := c.get("compostable"):
            out["minecraft:compostable"] = {"composting_chance": COMPOST[compost["layers"].split("/")[1]]}
        if food := c.get("food"):
            out["minecraft:food"] = {"nutrition": food["nutrition"], "saturation_modifier": round(food["saturation"] / food["nutrition"] / 2, 3)}
            out["minecraft:use_animation"] = "eat"
            out["minecraft:use_modifiers"] = {"use_duration": 1.6, "movement_modifier": 0.35}
        if c.get("equippable", {}).get("slot") == "head":
            out["minecraft:wearable"] = {"slot": "slot.armor.head", "protection": 0}
        if name in ON_WATER:
            out["minecraft:liquid_clipped"] = True
        labels = sorted(t for t in java_tags(ctx, "item") if (t in ITEM_TAGS or t.startswith(MOD + ":") and not t.startswith(f"{MOD}:repairs_"))
                        and full in java_tag(ctx, t, "item"))
        if labels:
            out["minecraft:tags"] = {"tags": labels}
        category = self.placed.get(name)
        if not out and shown == f"item.{full}":
            return category, own
        out = {"minecraft:display_name": {"value": shown}, **out, "minecraft:block_placer": {"block": full, "replace_block_item": True}}
        self.write(name, out, category)
        return category, own

    def write(self, name: str, components: dict, category: str | None) -> None:
        description = {"identifier": f"{MOD}:{name}"}
        if category:
            description["menu_category"] = {"category": category}
        self.ctx.write("bp", f"items/{name}.json", {"format_version": FORMAT, "minecraft:item": {"description": description, "components": components}})

    # ------------------------------------------------------------------------------------------------ Buntglasfenster
    def window_picture(self, pattern: str) -> str:
        from .blockrules import DYES
        from .blockspecials import tinted, window_layers
        layers = window_layers(self.maker.images, pattern)
        ground, figure = (tinted(layers[k], DYES[c]) for k, c in zip(("ground", "figure"), WINDOWS[pattern]))
        lead = layers["lead"]
        out = np.where(lead[..., 3:] > 0, lead, np.where(figure[..., 3:] > 0, figure, ground))
        return self.save("window_" + pattern, out)

    def windows(self, full: str) -> None:
        """Je Muster ein eigener Gegenstand, der wie in Java heißt („Lilienfenster“); welche Farben er hat, steht als Beschreibung am Stapel (scripts/craft/glass.js)."""
        ctx = self.ctx
        for pattern in WINDOWS:
            de, en = ctx.name(f"window_pattern.{MOD}.{pattern}"), ctx.name(f"window_pattern.{MOD}.{pattern}", "en_US")
            ctx.text(f"window.{MOD}.{pattern}", de, en)
            if pattern == "rose":
                continue
            key = f"item.{MOD}:window_{pattern}"
            ctx.text_from(key, f"block.{MOD}.stained_window.{pattern}")
            self.write("window_" + pattern, {"minecraft:display_name": {"value": key}, "minecraft:icon": {"textures": {"default": self.window_picture(pattern)}},
                                             "minecraft:block_placer": {"block": full}}, self.placed.get("window_" + pattern))

    # ------------------------------------------------------------------------------------------------ Kreativ-Inventar
    def finish(self) -> None:
        ctx = self.ctx
        for category in ("construction", "nature"):
            entries = []
            for cat, key, icon, _, de, en in GROUPS:
                if cat == category and self.groups[key]:
                    ctx.text(f"{MOD}:group.{key}", f"Kingdoms at War: {de}", f"Kingdoms at War: {en}")
                    entries.append({"group_identifier": {"icon": f"{MOD}:{icon}", "name": f"{MOD}:group.{key}"}, "items": [f"{MOD}:{n}" for n in self.groups[key]]})
            ctx.catalog.append({"category_name": category, "groups": entries})
        ctx.report(f"{len(self.placed)} im Kreativ-Inventar")


def _shrunk(elements: list) -> list:
    """Bedrock zeichnet höchstens 30 Pixel in jede Richtung: Größere Ansichten werden im Ganzen verkleinert und in die Mitte gerückt."""
    points = np.concatenate([corners(e) for e in elements])
    lo, hi = points.min(0), points.max(0)
    factor = min(1.0, 29.5 / (hi - lo).max())
    middle = np.array([(lo[0] + hi[0]) / 2, 0, (lo[2] + hi[2]) / 2])
    if factor == 1 and abs(middle[[0, 2]] - 8).max() < 7:
        return elements
    put = lambda p: tuple((np.array(p, float) - middle) * factor + (8, 0, 8))  # noqa: E731
    return [Element(put(e.lo), put(e.hi), e.faces, put(e.origin), e.turn) for e in elements]


def _display(shown: dict, usual: dict) -> dict:
    """Die Ansichten (Java „display“), die vom Üblichen abweichen; das Übliche ist in Bedrock dasselbe wie in Java."""
    out = {}
    for hand in ("firstperson", "thirdperson"):      # fehlt die linke Hand, gilt in Java die rechte
        right, left = f"{hand}_righthand", f"{hand}_lefthand"
        if right in shown and shown.get(right) != usual.get(right) and shown.get(left) == usual.get(left):
            shown = {**shown, left: shown[right]}
    for place in ("gui", "firstperson_righthand", "firstperson_lefthand", "thirdperson_righthand", "thirdperson_lefthand", "ground", "fixed", "head"):
        value = shown.get(place)
        if value and value != usual.get(place):
            out[place] = {"rotation": value.get("rotation", [0, 0, 0]), "translation": value.get("translation", [0, 0, 0]), "scale": value.get("scale", [1, 1, 1])}
    return out

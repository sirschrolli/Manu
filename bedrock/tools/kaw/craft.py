"""Schritt „craft“: Handwerk und Angeln. Zeichnet die Zeichenseite E2 (Balken der Minispiele, Symbole) aus den Bildern der Java-Mod und schreibt
dazu scripts/data/craft_glyphs.js – dort steht, welches Zeichen was ist, damit Bild und Script nie auseinanderlaufen."""
import json
import re

from PIL import Image, ImageDraw

from . import worldbiomes
from .common import MOD

PAGE = 0xE200
GUI = "textures/gui"

#: Die Felder eines Balkens: Farbe oben, Farbe unten, Rand. Jedes gibt es ohne Zeiger und mit dem Zeiger an vier Stellen (0 bis 4).
CELLS = {
    "empty": ((58, 60, 72), (36, 37, 46), (20, 20, 26)),
    "fair": ((214, 160, 70), (160, 108, 38), (74, 46, 14)),
    "good": ((112, 208, 92), (62, 148, 56), (22, 66, 24)),
    "best": ((255, 232, 128), (244, 178, 44), (122, 76, 8)),
    "fill": ((124, 206, 255), (52, 132, 214), (16, 48, 96)),
    "bad": ((232, 92, 74), (164, 42, 36), (74, 14, 14)),
    "mark": ((250, 250, 252), (198, 202, 214), (84, 88, 102)),
    "done": ((116, 142, 110), (80, 104, 78), (34, 48, 34)),
}
POINTS = (None, 1, 5, 8, 12)

#: Symbole: Name -> (Bild unter textures/, Ausschnitt x, y, Breite, Höhe) – alles aus der Java-Mod
ICONS = {
    "stir": (f"{GUI}/kitchen/book", 400, 48, 16, 16), "heat": (f"{GUI}/kitchen/book", 416, 48, 16, 16),
    "flip": (f"{GUI}/kitchen/book", 432, 48, 16, 16), "chop": (f"{GUI}/kitchen/book", 448, 48, 16, 16),
    "yes": (f"{GUI}/kitchen/book", 400, 64, 9, 9), "no": (f"{GUI}/kitchen/book", 409, 64, 9, 9),
    "star": (f"{GUI}/kitchen/book", 432, 64, 9, 9), "star_empty": (f"{GUI}/kitchen/book", 441, 64, 9, 9),
    "hammer_iron": (f"{GUI}/smithing/forge", 16, 204, 10, 11), "hammer_steel": (f"{GUI}/smithing/forge", 30, 204, 10, 11),
    "hammer_gold": (f"{GUI}/smithing/forge", 44, 204, 10, 11),
    "chest": (f"{GUI}/fishing/minigame", 310, 116, 14, 12), "chest_open": (f"{GUI}/fishing/minigame", 326, 116, 14, 12),
    "bite": (f"{GUI}/fishing/minigame", 360, 116, 10, 16), "spark": (f"{GUI}/fishing/minigame", 372, 116, 9, 9),
    "coin_bronze": ("item/bronze_coin", 0, 0, 16, 16), "coin_silver": ("item/silver_coin", 0, 0, 16, 16), "coin_gold": ("item/gold_coin", 0, 0, 16, 16),
}
#: Der Fisch im Drill, je Seltenheit einer
FISH = ("river_perch", "goldfish", "swordfish", "anglerfish", "dragon_koi")


def mix(a, b, f):
    return tuple(round(x + (y - x) * f) for x, y in zip(a, b))


def cell(colors, point) -> Image.Image:
    """Ein Feld des Balkens (15 breit), wahlweise mit dem hellen Zeiger davor."""
    top, bottom, edge = colors
    out = Image.new("RGBA", (16, 16))
    d = ImageDraw.Draw(out)
    for y in range(3, 13):
        d.line((1, y, 13, y), fill=mix(top, bottom, (y - 3) / 9) + (255,))
    d.line((2, 4, 12, 4), fill=mix(top, (255, 255, 255), 0.45) + (255,))
    d.rectangle((0, 2, 14, 13), outline=edge + (255,))
    for x, y in ((0, 2), (14, 2), (0, 13), (14, 13)):
        out.putpixel((x, y), (0, 0, 0, 0))
        out.putpixel((min(max(x, 1), 13), min(max(y, 3), 12)), edge + (255,))
    if point is not None:
        d.rectangle((max(0, point - 1), 0, min(14, point + 3), 15), fill=(18, 16, 22, 255))
        d.rectangle((point, 1, min(14, point + 2), 14), fill=(255, 255, 255, 255))
        d.line((min(14, point + 2), 1, min(14, point + 2), 14), fill=(206, 214, 230, 255))
    return out


def button(kind: str) -> Image.Image:
    """Tasten: hoch (Springen), runter (Ducken), Finger (Antippen)."""
    out = Image.new("RGBA", (16, 16))
    d = ImageDraw.Draw(out)
    d.rounded_rectangle((0, 0, 14, 15), 3, fill=(64, 68, 84, 255), outline=(14, 14, 20, 255))
    d.line((3, 1, 11, 1), fill=(126, 132, 156, 255))
    light = (255, 255, 255, 255)
    if kind == "tap":
        d.rectangle((6, 3, 7, 10), fill=light)
        d.rectangle((4, 7, 10, 12), fill=light)
        d.rectangle((8, 6, 9, 8), fill=light)
        d.point((3, 8), fill=light)
        return out
    for i in range(2):
        for dx in range(5):
            y = 7 + 4 * i - (4 - dx) if kind == "jump" else 4 + 4 * i + (4 - dx)
            for w in (0, 1):
                out.putpixel((7 - dx, y + w), light)
                out.putpixel((7 + dx, y + w), light)
    return out


#: Der Topf von oben beim Rühren: acht Felder im Kreis (oben beginnend, im Uhrzeigersinn), je Zustand eine Farbe
DIAL = {"off": ((66, 60, 62), (40, 36, 40), (20, 18, 22)), "soft": ((150, 118, 62), (106, 78, 34), (46, 32, 12)), "target": ((255, 226, 118), (242, 170, 40), (116, 70, 6)),
        "spoon": ((140, 206, 255), (60, 132, 214), (18, 46, 92)), "hit": ((166, 246, 132), (72, 186, 66), (18, 78, 24))}


def dial(colors, direction: int) -> Image.Image:
    """Ein Feld des Rührkreises mit einem Pfeil in seine Richtung."""
    top, bottom, edge = colors
    out = Image.new("RGBA", (16, 16))
    d = ImageDraw.Draw(out)
    d.rounded_rectangle((0, 0, 14, 15), 3, fill=bottom + (255,), outline=edge + (255,))
    for y in range(1, 9):
        d.line((2 if y == 1 else 1, y, 12 if y == 1 else 13, y), fill=mix(top, bottom, (y - 1) / 8) + (255,))
    big = Image.new("L", (120, 120))
    ImageDraw.Draw(big).polygon([(60, 14), (100, 62), (74, 62), (74, 104), (46, 104), (46, 62), (20, 62)], fill=255)
    arrow = big.rotate(-45 * direction, resample=Image.BICUBIC).resize((11, 11), Image.LANCZOS)
    dark = Image.new("RGBA", (11, 11), edge + (0,))
    dark.putalpha(arrow.point(lambda a: 255 if a > 100 else 0))
    out.alpha_composite(dark, (2, 3))
    return out


def pot(frame: int) -> Image.Image:
    """Die Mitte des Rührkreises: Suppe mit einem Strudel, der sich dreht."""
    big = Image.new("RGBA", (120, 120))
    d = ImageDraw.Draw(big)
    d.ellipse((2, 2, 117, 117), fill=(52, 56, 68, 255))
    d.ellipse((14, 14, 105, 105), fill=(222, 140, 58, 255))
    for k in range(2):
        start = frame * 45 + k * 180
        d.arc((26, 26, 93, 93), start, start + 110, fill=(255, 206, 128, 255), width=9)
        d.arc((44, 44, 75, 75), start + 60, start + 170, fill=(255, 226, 164, 255), width=8)
    small = big.resize((15, 15), Image.LANCZOS)
    out = Image.new("RGBA", (16, 16))
    out.alpha_composite(small, (0, 0))
    return out


def bobber() -> Image.Image:
    out = Image.new("RGBA", (16, 16))
    d = ImageDraw.Draw(out)
    d.line((7, 0, 7, 3), fill=(30, 26, 30, 255))
    d.ellipse((2, 3, 12, 13), fill=(236, 236, 240, 255), outline=(40, 24, 26, 255))
    d.chord((2, 3, 12, 13), 180, 360, fill=(214, 58, 48, 255), outline=(40, 24, 26, 255))
    d.line((4, 5, 6, 5), fill=(255, 168, 150, 255))
    d.line((7, 13, 7, 15), fill=(120, 124, 136, 255))
    return out


def icon(ctx, name: str, box=None) -> Image.Image:
    """Ein Ausschnitt, zugeschnitten auf das, was zu sehen ist, links bündig und mittig in der Höhe (sonst klaffen im Text Lücken)."""
    source = ctx.source(f"assets/{MOD}/{'textures/' if not name.startswith('textures/') else ''}{name}.png")
    if source is None:
        ctx.warn(f"craft: Bild fehlt: {name}")
        return Image.new("RGBA", (16, 16))
    image = Image.open(source).convert("RGBA")
    if box:
        image = image.crop((box[0], box[1], box[0] + box[2], box[1] + box[3]))
    seen = image.getbbox()
    out = Image.new("RGBA", (16, 16))
    if seen:
        image = image.crop(seen)
        if max(image.size) > 16:
            image.thumbnail((16, 16), Image.LANCZOS)
        out.alpha_composite(image, (0, (16 - image.height) // 2))
    return out


def glyphs(ctx) -> None:
    sheet = Image.new("RGBA", (256, 256))
    names, cells = {}, {}
    place = 0

    def put(image: Image.Image) -> str:
        nonlocal place
        sheet.paste(image, (place % 16 * 16, place // 16 * 16))
        place += 1
        return chr(PAGE + place - 1)

    for name, colors in CELLS.items():
        cells[name] = "".join(put(cell(colors, point)) for point in POINTS)
    place = 48
    for name in ("jump", "sneak", "tap"):
        names[name] = put(button(name))
    names["bobber"] = put(bobber())
    for name, (path, *box) in ICONS.items():
        names[name] = put(icon(ctx, path, box))
    fish = "".join(put(icon(ctx, f"item/fish/{name}")) for name in FISH)
    place = 128
    runes = {name: put(icon(ctx, f"item/{name}_rune_stone")) for name in ("thurisaz", "kenaz", "isa", "ansuz", "berkano", "uruz", "ehwaz", "laguz")}
    place = 144
    compass = {name: "".join(put(dial(colors, i)) for i in range(8)) for name, colors in DIAL.items()}
    swirl = "".join(put(pot(i)) for i in range(4))
    target = ctx.rp / "font/glyph_E2.png"
    ctx._make_room(target)
    target.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(target, optimize=True)
    ctx.write("bp", "scripts/data/craft_glyphs.js",
              "// Zeichen des Handwerks (rp/font/glyph_E2.png) – erzeugt von tools/kaw/craft.py, nicht von Hand ändern.\n"
              "// CELLS: je Feldart fünf Zeichen (ohne Zeiger, Zeiger an Stelle 1 bis 4); FISH: je Seltenheit eines.\n"
              f"export const G = {json.dumps(names)};\nexport const CELLS = {json.dumps(cells)};\nexport const FISH = {json.dumps(fish)};\n"
              f"export const RUNES = {json.dumps(runes)};\n"
              "// DIAL: der Rührkreis, je Zustand acht Zeichen (oben beginnend, im Uhrzeigersinn); SWIRL: seine Mitte, vier Bilder\n"
              f"export const DIAL = {json.dumps(compass)};\nexport const SWIRL = {json.dumps(swirl)};\n")
    ctx.report(f"{len(names) + len(fish) + len(runes)} Symbole, {len(cells) * len(POINTS)} Balkenfelder")


#: Der Sud: in Java ein Gegenstand, dessen Farbe und Name an der Flasche hängen – in Bedrock je Sorte einer
MUST = {"ale": 0xD9A23A, "wheat_beer": 0xEFD27A, "dark_beer": 0x5A3218, "mead": 0xF0B640, "wine": 0x8E1530, "cider": 0xE0A040, "berry_wine": 0xC0204A, "cane_wine": 0xC8D07A,
        "spoiled": 0x5E5A2C}


def musts(ctx) -> None:
    bottle, liquid = (Image.open(ctx.source(f"assets/{MOD}/textures/item/{n}.png")).convert("RGBA") for n in ("brew_must", "brew_must_overlay"))
    for name, color in MUST.items():
        tinted = Image.new("RGBA", liquid.size)
        for y in range(liquid.height):
            for x in range(liquid.width):
                *rgb, a = liquid.getpixel((x, y))
                tinted.putpixel((x, y), tuple(v * (color >> shift & 255) // 255 for v, shift in zip(rgb, (16, 8, 0))) + (a,))
        image = bottle.copy()
        image.alpha_composite(tinted)
        path = f"textures/kaw/item/brew_must_{name}"
        target = ctx.rp / f"{path}.png"
        ctx._make_room(target)
        target.parent.mkdir(parents=True, exist_ok=True)
        image.save(target, optimize=True)
        ctx.write("bp", f"items/brew_must_{name}.json", {"format_version": "1.26.70", "minecraft:item": {
            "description": {"identifier": f"{MOD}:brew_must_{name}", "menu_category": {"category": "none"}},
            "components": {"minecraft:display_name": {"value": f"item.{MOD}:brew_must_{name}"}, "minecraft:icon": {"textures": {"default": ctx.item_texture(f"brew_must_{name}", path)}},
                           "minecraft:max_stack_size": 16}}})
        ctx.text_from(f"item.{MOD}:brew_must_{name}", f"item.{MOD}.brew_must.{name}")
    ctx.report(f"{len(MUST)} Sude")


#: enchantable-Platz -> Art des Stücks in den Scripts
KINDS = {"armor_head": "head", "armor_torso": "chest", "armor_legs": "legs", "armor_feet": "feet", "melee_spear": "spear", "cosmetic_head": "head"}
WORN = {"slot.armor.head": "head", "slot.armor.chest": "chest", "slot.armor.legs": "legs", "slot.armor.feet": "feet"}


def pieces(ctx) -> None:
    """Art und Stärke jedes eigenen Stücks (Schaden der Waffe, Rüstungspunkte) – aus dem fertigen Paket gelesen."""
    table = {}
    for file in sorted((ctx.bp / "items").glob("*.json")):
        text = file.read_text(encoding="utf-8")
        lasting = '"minecraft:durability"' not in text          # unzerbrechlich, aber verzauberbar: die Stücke des Schöpfers
        if lasting and '"minecraft:enchantable"' not in text:
            continue
        item = json.loads(text)["minecraft:item"]
        c = item["components"]
        slot = c.get("minecraft:enchantable", {}).get("slot")
        worn = WORN.get(c.get("minecraft:wearable", {}).get("slot"))
        kind = worn or KINDS.get(slot, slot)
        if not kind or not item["description"]["identifier"].startswith(MOD):
            continue
        damage = c.get("minecraft:damage", 0)
        table[item["description"]["identifier"].split(":")[1]] = [kind, c["minecraft:wearable"].get("protection", 0) if worn else damage.get("value", 0) if isinstance(damage, dict) else damage, *([1] if lasting else [])]
    rows = ",\n".join(f"{json.dumps(name)}:{json.dumps(value, separators=(',', ':'))}" for name, value in table.items())
    ctx.write("bp", "scripts/data/craft_pieces.js", "// Eigene Waffen, Werkzeuge und Rüstungen: Art, dazu Schaden oder Rüstungspunkte (1: unzerbrechlich) – erzeugt von tools/kaw/craft.py, nicht von Hand ändern.\n"
              f"export const PIECES = {{\n{rows}\n}};\n")
    ctx.report(f"{len(table)} Stücke")


def wisdom(ctx) -> None:
    """Wie viel Erfahrung jedes Wesen des Pakets gibt (Rune der Weisheit), welche eigenen Blöcke leuchten (die Fallen mögen es dunkel) und auf welchem
    Boden die Feldfrüchte halten (die wilden setzt craft/wild.js)."""
    table = {}
    for file in sorted((ctx.bp / "entities").glob("*.json")):
        entity = json.loads(file.read_text(encoding="utf-8")).get("minecraft:entity")
        reward = entity and entity.get("components", {}).get("minecraft:experience_reward", {}).get("on_death")
        if not reward:
            continue
        chance = re.search(r"random_integer\((\d+), (\d+)\)", reward)
        number = re.search(r"\? *(\d+)", reward)
        xp = int(number[1]) if number else round(sum(map(int, chance.groups())) / 2) if chance else 0
        if xp:
            table[entity["description"]["identifier"]] = xp
    lamps, soils = {}, {}
    for file in sorted((ctx.bp / "blocks").glob("*.json")):
        text = file.read_text(encoding="utf-8")
        if '"kaw:age"' in text and "minecraft:placement_filter" in text:
            block = json.loads(text)["minecraft:block"]
            ground = [part for condition in block["components"]["minecraft:placement_filter"]["conditions"] for part in condition.get("block_filter", [])]
            soils[file.stem] = {"ids": [g for g in ground if isinstance(g, str)], "tags": [tag for g in ground if isinstance(g, dict) for tag in re.findall(r"'([^']+)'", g.get("tags", ""))]}
        if "light_emission" not in text:
            continue
        block = json.loads(text)["minecraft:block"]
        light = max([block.get("components", {}).get("minecraft:light_emission", 0), *(p.get("components", {}).get("minecraft:light_emission", 0) for p in block.get("permutations", []))])
        if light >= 9:
            lamps[block["description"]["identifier"]] = light
    ctx.write("bp", "scripts/data/craft_nature.js", "// Erfahrung je Wesen, Licht je Block, Boden je Feldfrucht – erzeugt von tools/kaw/craft.py, nicht von Hand ändern.\n"
              f"export const XP = {json.dumps(table, separators=(',', ':'))};\nexport const LAMPS = {json.dumps(lamps, separators=(',', ':'))};\n"
              f"export const SOILS = {json.dumps(soils, separators=(',', ':'))};\n")
    ctx.report(f"{len(table)} Wesen mit Erfahrung, {len(lamps)} Leuchten, {len(soils)} Feldfrüchte")


#: Spielarten, die Bedrock als eigene Biome führt und Java nicht (mehr) kennt
VARIANTS = {
    "bamboo_jungle_hills": "bamboo_jungle", "birch_forest_hills": "birch_forest", "birch_forest_hills_mutated": "old_growth_birch_forest", "cold_taiga_hills": "snowy_taiga",
    "cold_taiga_mutated": "snowy_taiga", "deep_warm_ocean": "deep_lukewarm_ocean", "desert_hills": "desert", "desert_mutated": "desert", "extreme_hills_edge": "windswept_hills",
    "extreme_hills_plus_trees_mutated": "windswept_forest", "forest_hills": "forest", "ice_mountains": "snowy_plains", "jungle_edge_mutated": "sparse_jungle", "jungle_hills": "jungle",
    "jungle_mutated": "jungle", "legacy_frozen_ocean": "frozen_ocean", "mega_taiga_hills": "old_growth_pine_taiga", "mesa_plateau": "badlands", "mesa_plateau_mutated": "badlands",
    "mesa_plateau_stone_mutated": "wooded_badlands", "mushroom_island_shore": "mushroom_fields", "redwood_taiga_hills_mutated": "old_growth_spruce_taiga", "roofed_forest_mutated": "dark_forest",
    "savanna_plateau_mutated": "windswept_savanna", "swampland_mutated": "swamp", "taiga_hills": "taiga", "taiga_mutated": "taiga", "ice_caves": "frozen_peaks",
}


def biomes(ctx) -> None:
    """Welches Biom der Java-Fassung ein Biom von Bedrock ist – für Fische, Fallen und alles, was dort nach Biomen geht."""
    table = {new: old for old, new in worldbiomes.NAMES.items() if new != "the_end"} | VARIANTS
    ctx.write("bp", "scripts/data/craft_biomes.js", "// Biom von Bedrock -> sein Name in der Java-Fassung (nur, wo sie sich unterscheiden) – erzeugt von tools/kaw/craft.py, nicht von Hand ändern.\n"
              f"export const JAVA_BIOMES = {json.dumps(table)};\n")


def float_(ctx) -> None:
    """Der Schwimmer mit seiner Schnur: Die Schnur ist ein Balken von einem Block Länge, den die Bewegung zur Rutenspitze dreht und streckt."""
    image = Image.new("RGBA", (16, 16))
    d = ImageDraw.Draw(image)
    for y in range(8):                                              # oben Rot, unten Weiß, dazwischen ein dunkler Ring
        shade = ((238, 92, 72), (222, 62, 50), (206, 48, 42), (60, 34, 36), (244, 244, 246), (232, 232, 238), (212, 214, 224), (186, 190, 204))[y]
        d.line((0, y, 7, y), fill=shade + (255,))
    d.line((1, 0, 1, 2), fill=(255, 170, 150, 255))
    d.rectangle((8, 0, 9, 7), fill=(44, 38, 40, 255))               # Antenne und Öse
    d.rectangle((0, 8, 15, 11), fill=(232, 234, 240, 255))          # Schnur
    d.rectangle((8, 12, 9, 15), fill=(150, 154, 166, 255))          # Haken
    target = ctx.rp / "textures/kaw/entity/bobber.png"
    target.parent.mkdir(parents=True, exist_ok=True)
    ctx._make_room(target)
    image.save(target, optimize=True)


def shadows(ctx) -> None:
    """Der Schattenriss jeder Fischgestalt – so stehen im Fischbuch die Arten, die noch nie am Haken hingen."""
    count = 0
    for file in sorted((ctx.rp / "textures/kaw/item/fish").glob("*.png")):
        alpha = Image.open(file).convert("RGBA").getchannel("A").point(lambda a: a * 170 // 255)
        image = Image.new("RGBA", alpha.size, (22, 24, 34, 255))
        image.putalpha(alpha)
        target = ctx.rp / "textures/kaw/gui/fish_shadow" / file.name
        target.parent.mkdir(parents=True, exist_ok=True)
        ctx._make_room(target)
        image.save(target)
        count += 1
    ctx.report(f"{count} Schattenrisse")


#: Was an den Haken der Räucherkammer zu sehen ist (Zustand kaw:goods, Reihenfolge wie GOODS in scripts/craft/larder.js): erst roh, dann fertig
GOODS = ("venison", "minecraft:porkchop_raw", "minecraft:fish_raw", "minecraft:fish_salmon_raw", "raw_sausage", "smoked_meat", "smoked_ham", "smoked_fish", "smoked_salmon", "smoked_sausage",
         "minecraft:beef_raw", "minecraft:mutton_raw", "minecraft:chicken_raw", "minecraft:rabbit_raw")       # (nur hinten anfügen: Die Nummern stehen in den Welten)
#: Die drei Stangen (Höhe, Tiefe von vorn – SmokehouseRenderer) und in welcher Folge sich die Haken füllen (kaw:hang 1 bis 4): wie in Java von hinten nach vorn
RODS = ((11.25, 4.8), (12.0, 8.0), (12.75, 11.2))
FILL = (((2, -1),), ((2, 0), (2, 1)), ((1, -1), (1, 0), (1, 1)), ((0, -1), (0, 0), (0, 1)))


def hooks(ctx) -> None:
    """Hängt in das Modell der Räucherkammer, was darin räuchert: je Ware vier Gruppen von Haken, zu sehen nach den Zuständen kaw:hang und kaw:goods."""
    path = "blocks/smokehouse.json"
    if not (ctx.bp / path).is_file():
        return
    data = json.loads((ctx.bp / path).read_text(encoding="utf-8"))
    block = data["minecraft:block"]
    bones, visible = [], {}
    for number in range(len(GOODS)):
        for step, spots in enumerate(FILL, 1):
            name = f"hang{number}_{step}"
            visible[name] = f"q.block_state('kaw:goods') == {number} && q.block_state('kaw:hang') >= {step}"
            cubes = []
            for row, side in spots:
                height, depth = RODS[row]
                middle, z = -4 * side, depth + 0.4 * side - 8          # Bedrocks x läuft andersherum
                face = {"uv": [0, 0], "uv_size": [16, 16], "material_instance": f"hang{number}"}
                cubes.append({"origin": [middle - 2.5, round(height - 5, 3), round(z, 3)], "size": [5, 5, 0], "pivot": [middle, height, round(z, 3)], "rotation": [0, 0, 5 * side],
                              "uv": {"north": face, "south": face}})
            bones.append({"name": name, "pivot": [0, 0, 0], "cubes": cubes})
    for name in ("smokehouse", "smokehouse_low"):
        file = f"models/blocks/{name}.geo.json"
        model = json.loads((ctx.rp / file).read_text(encoding="utf-8"))
        shape = model["minecraft:geometry"][0]
        shape["bones"] = [b for b in shape["bones"] if not b["name"].startswith("hang")] + bones
        ctx.rewrite("rp", file, model)
    pictures = {f"hang{i}": {"render_method": "alpha_test_single_sided", "texture": ctx.terrain_texture(f"hang_{name.split(':')[-1]}", f"textures/items/{name[10:]}" if ":" in name else f"textures/kaw/item/{name}")}
                for i, name in enumerate(GOODS)}
    block["description"]["states"] |= {"kaw:hang": list(range(len(FILL) + 1)), "kaw:goods": list(range(len(GOODS)))}
    for parts in (block["components"], *(p["components"] for p in block.get("permutations", []))):
        shape = parts.get("minecraft:geometry")
        if shape is None:
            continue
        parts["minecraft:geometry"] = {"identifier": shape if isinstance(shape, str) else shape["identifier"], "bone_visibility": visible}
        parts["minecraft:material_instances"] |= pictures
    ctx.rewrite("bp", path, data)


def notes(ctx) -> None:
    """Was das Fischbuch über jede Art erzählt. Die 8.369 Notizen der Java-Mod sind aus rund 1.150 Sätzen gebaut – hier stehen die Sätze einmal
    und je Art ihre Nummern."""
    keys = [line.split(",", 1)[0] for line in (ctx.bp / "scripts/fishing/species.js").read_text(encoding="utf-8").split("`")[1].split("\n")]
    split = lambda text: re.split(r"(?<=[.!?…]) (?=[A-ZÄÖÜ„“\"'])", text)
    numbers, rows, missing = {}, [], 0
    for key in keys:
        de, en = ctx.name(f"fishing.{MOD}.note.{key}"), ctx.name(f"fishing.{MOD}.note.{key}", "en_US")
        if not de or not en:
            missing += 1
            rows.append("")
            continue
        a, b = split(de), split(en)
        if len(a) != len(b):
            a, b = [de], [en]
        row = []
        for pair in zip(a, b):
            if pair not in numbers:
                numbers[pair] = len(numbers)
                ctx.text(f"angeln.note.{numbers[pair]}", *pair)
            row.append(_base36(numbers[pair]))
        rows.append(".".join(row))
    if missing:
        ctx.warn(f"craft: {missing} Fische ohne Notiz")
    ctx.write("bp", "scripts/fishing/notes.js", "// Notizen des Fischbuchs: je Art (Reihenfolge wie species.js) die Nummern ihrer Sätze (angeln.note.<n>, zur Basis 36) – erzeugt von\n"
              f"// tools/kaw/craft.py, nicht von Hand ändern.\nexport const NOTES = `{chr(10).join(rows)}`;\n")
    ctx.report(f"{len(numbers)} Sätze fürs Fischbuch")


def _base36(n: int) -> str:
    out = ""
    while True:
        n, r = divmod(n, 36)
        out = "0123456789abcdefghijklmnopqrstuvwxyz"[r] + out
        if not n:
            return out


def run(ctx) -> None:
    glyphs(ctx)
    float_(ctx)
    shadows(ctx)
    hooks(ctx)
    notes(ctx)
    biomes(ctx)
    musts(ctx)
    pieces(ctx)
    wisdom(ctx)

"""Krieg und Reiche: was sich aus der Java-Mod umwandeln oder rechnen lässt.

  scripts/data/war.js                Angriffswerte der Waffen in der Hand eines Kämpfers; die Wappen und ihre Zeichen
  items, attachables, Bilder         Schilde mit den Wappen aller Reiche und des eigenen Heers (nur für Kämpfer, nicht im Kreativmenü)
  textures/kaw/gui/arms, glyph_E7    die Wappen für Menüs und als Zeichen im Text
  entity/<soldat>                    Haltungen der Hände, liegen, sitzen, reiten (rp/animations/krieg.animation.json) und die Rangabzeichen"""
import json

import numpy as np
from PIL import Image

from . import heraldry
from .mcstructure import Structure
from .structures import COLORS, EMBLEM, NO_CROSS, PATTERNS

STEP = 53

#: Was eine Waffe von Minecraft einem Wesen in Java an Angriff gibt (Attribut, ohne den Grundwert)
VANILLA = {"wooden_sword": 3, "golden_sword": 3, "stone_sword": 4, "copper_sword": 4, "iron_sword": 5, "diamond_sword": 6, "netherite_sword": 7,
           "wooden_axe": 6, "golden_axe": 6, "stone_axe": 8, "copper_axe": 8, "iron_axe": 8, "diamond_axe": 8, "netherite_axe": 9, "mace": 5, "trident": 8,
           "wooden_spear": 0, "golden_spear": 0, "stone_spear": 1, "copper_spear": 1, "iron_spear": 2, "diamond_spear": 3, "netherite_spear": 4}
SOLDIERS = ["swordsman", "archer", "knight", "captain", "spearman", "crossbowman", "shieldbearer", "man_at_arms", "lancer", "engineer", "field_surgeon"]
#: Die großen Reiche zuerst, dann die Entwürfe der kleinen: So stehen ihre Wappen auf der Zeichenseite
ARMS = ["army", "eisenmark", "rabenstein", "dornfels", "silberau", *(f"r{n}" for n in range(16))]


def attack(ctx) -> dict:
    out = {f"minecraft:{name}": value for name, value in VANILLA.items()}
    for name, item in ctx.items.items():
        for modifier in item["components"].get("minecraft:attribute_modifiers", []):
            if modifier.get("type") == "minecraft:attack_damage" and modifier.get("slot") in (None, "mainhand", "any", "hand"):
                out[name if ":" in name else f"kingdomsatwar:{name}"] = modifier["amount"]
    return out | {f"kingdomsatwar:lance_{name}": out["kingdomsatwar:knight_lance"] for name in (*LIVERIES, "army")}       # mit Wimpel (tourney.py)


def save(ctx, path: str, pixels) -> str:
    file = ctx.rp / (path + ".png")
    file.parent.mkdir(parents=True, exist_ok=True)
    file.unlink(missing_ok=True)                                          # auf einem Grundpaket ist es nur ein Verweis dorthin
    ctx.from_base.discard(file)
    (pixels if isinstance(pixels, Image.Image) else Image.fromarray(pixels, "RGBA")).save(file, optimize=True)
    return path


# ------------------------------------------------------------------------------------------------ Schilde
W, H = 28, 42                                                             # Vorderseite in Bildpunkten; zwei je Einheit des Modells


def shield_geometry(rows: list) -> dict:
    """Ein Dreieckschild aus Streifen, so breit wie sein Bild: vorn das Wappen, hinten Holz und Riemen, an den Kanten Metall."""
    cubes, y = [], 0
    while y < H:
        n = 1
        while y + n < H and rows[y + n] == rows[y] and n < 40:
            n += 1
        half = rows[y]
        edge = {"uv": [2, 46], "uv_size": [2, 2]}
        cubes.append({"origin": [8 - half / 2, 9 - (y + n) / 2, -7], "size": [half, n / 2, 1], "uv": {
            "south": {"uv": [W // 2 - half, y], "uv_size": [half * 2, n]}, "north": {"uv": [32 + W // 2 - half, y], "uv_size": [half * 2, n]},
            "east": edge, "west": edge, "up": edge, "down": edge}})
        y += n
    cubes.append({"origin": [7, -3, -8.5], "size": [2, 5, 1.5], "uv": {side: {"uv": [10, 46], "uv_size": [3, 6]} for side in ("north", "east", "west", "up", "down")}})
    return {"format_version": "1.16.0", "minecraft:geometry": [{"description": {
        "identifier": "geometry.kaw.item.shield_arms", "texture_width": 64, "texture_height": 64, "visible_bounds_width": 3, "visible_bounds_height": 3, "visible_bounds_offset": [0, 1, 0]},
        "bones": [{"name": "item", "pivot": [0, 24, 0], "binding": "q.item_slot_to_bone_name(c.item_slot)", "cubes": cubes}]}]}


def shield_back(rows: list) -> np.ndarray:
    """Die Rückseite: Bretter, darüber zwei Lederriemen."""
    out = np.zeros((H, W, 4), np.uint8)
    noise = np.random.default_rng(11).normal(0, 5, (H, W))
    for y in range(H):
        for x in range(W // 2 - rows[y], W // 2 + rows[y]):
            wood = np.array([122, 88, 54], float) * (0.8 if x % 7 == 0 else 1.0) + noise[y, x]
            if y in (9, 10, 11, 24, 25, 26):
                wood = np.array([74, 46, 30], float) * (1.15 if y in (9, 24) else 1)
            if x in (W // 2 - rows[y], W // 2 + rows[y] - 1) or y == 0:
                wood = wood * 0.6
            out[y, x] = (*np.clip(wood, 0, 255), 255)
    return out


def shields(ctx, emblems, coats: dict) -> None:
    rows = heraldry.outline(W, H, 0.42)
    # die Stufen des Bogens zu Streifen von zwei Bildpunkten zusammengefasst: weniger Quader
    rows = [rows[min(H - 1, y // 2 * 2 + 1)] for y in range(H)]
    ctx.write("rp", "models/entity/item/shield_arms.geo.json", shield_geometry(rows))
    back = shield_back(rows)
    hold = "animation.kaw.hold.steel_buckler"
    for name in ARMS:
        sheet = np.zeros((64, 64, 4), np.uint8)
        sheet[:H, :W] = heraldry.shield(emblems, coats[name], W, H, rows, 2, (W / 2, H * 0.40), (19, 22))
        sheet[:H, 32:32 + W] = back
        sheet[44:52, 0:8] = (*np.clip(heraldry.rgb(coats[name]["border"] or "steel") * 0.86, 0, 255).astype(np.uint8), 255)
        sheet[44:54, 8:16] = (74, 46, 30, 255)
        texture = save(ctx, f"textures/kaw/item/shield/{name}", sheet)
        icon = save(ctx, f"textures/kaw/gui/arms/{name}", arms_icon(emblems, coats[name]))
        item = f"kingdomsatwar:shield_{name}"
        ctx.write("bp", f"items/shield_{name}.json", {"format_version": "1.26.70", "minecraft:item": {
            "description": {"identifier": item, "menu_category": {"category": "none"}},
            "components": {"minecraft:display_name": {"value": "item.minecraft.shield"}, "minecraft:icon": {"textures": {"default": ctx.item_texture(f"shield_{name}", icon)}},
                           "minecraft:max_stack_size": 1, "minecraft:allow_off_hand": True}}})
        up = "(q.has_property('kingdomsatwar:hands') ? q.property('kingdomsatwar:hands') == 1 : 0.0)"          # auch andere können einen Schild aufheben
        ctx.write("rp", f"attachables/shield_{name}.json", {"format_version": "1.26.50", "minecraft:attachable": {"description": {
            "identifier": item, "materials": {"default": "entity_alphatest", "enchanted": "entity_alphatest_glint"},
            "textures": {"default": texture, "enchanted": "textures/misc/enchanted_item_glint"}, "geometry": {"default": "geometry.kaw.item.shield_arms"},
            "animations": {"first": f"{hold}.first", "first_off": f"{hold}.first_off", "third": f"{hold}.third", "third_off": "animation.kaw.war.shield_rest", "raised": f"{hold}_block.third_off"},
            "scripts": {"animate": [{"first": "c.is_first_person && c.item_slot == 'main_hand'"}, {"first_off": "c.is_first_person && c.item_slot == 'off_hand'"},
                                    {"third": "!c.is_first_person && c.item_slot == 'main_hand'"}, {"third_off": f"!c.is_first_person && c.item_slot == 'off_hand' && !({up})"},
                                    {"raised": f"!c.is_first_person && c.item_slot == 'off_hand' && {up}"}]},
            "render_controllers": ["controller.render.item_default"]}}})


def arms_icon(emblems, coat) -> np.ndarray:
    out = np.zeros((32, 32, 4), np.uint8)
    out[1:31, 3:29] = heraldry.shield(emblems, coat, 26, 30, heraldry.outline(26, 30, 0.4), 2, (13, 12.5), (17, 17))
    return out


# ------------------------------------------------------------------------------------------------ Zeichenseite E7
#: Die Felder der Reichskarte: hell und grau gemalt, das Script gibt ihnen die Farbe des Reichs. „#“ hell, „.“ das Feld, „-“ Schatten
TILES = {
    "land": None,
    "castle": ["................", "..#.##..##.#....", "..####..####....", "..####..####....", "...##----##.....", "...########.....", "...##.##.##.....", "...########.....", "...###--###.....", "...###--###.....", "...###--###.....", "................"],
    "town": ["................", ".......#........", "......###..#....", ".....#####.#....", "....#########...", "...###########..", "....#########...", "....##--#--##...", "....##--#--##...", "....##--#####...", "....##--#####...", "................"],
    "you": ["................", "......####......", ".....######.....", "....###--###....", "....##----##....", "....##----##....", "....###--###....", ".....######.....", "......####......", ".......##.......", ".......##.......", "................"],
}


#: Kleine Zeichen für den Text, hell gemalt und durchsichtig: Turniersieg, Tjost
SIGNETS = {
    "crown": ["................", "................", "..#....##....#..", "..#....##....#..", "..##..####..##..", "..###.####.###..", "..############..", "..############..", "..####-##-####..", "..############..", "..------------..", "..############..", "................", "................", "................", "................"],
    "lance": ["................", "................", "................", ".........#......", "........#.......", ".......#........", "......##........", ".....##.........", ".#.###..........", ".####...........",
              "..##............", ".#-##...........", "#...............", "................", "................", "................"],
}


def signet(rows) -> Image.Image:
    image = Image.new("RGBA", (16, 16))
    for y, row in enumerate(rows):
        for x, mark in enumerate(row):
            if mark != ".":
                image.putpixel((x, y), (255, 255, 255, 255) if mark == "#" else (150, 150, 150, 255))
    return image


def tile(marks) -> Image.Image:
    """Ein Feld der Karte, ganz ausgefüllt, damit die Reihen aneinanderstoßen."""
    image, seed = Image.new("RGBA", (16, 16)), np.random.default_rng(3)
    grain = seed.integers(-7, 8, (8, 8))
    for y in range(16):
        for x in range(16):
            tone = (206 if marks is None else 118) + int(grain[y // 2, x // 2])
            if x == 15 or y == 15:
                tone -= 26
            mark = marks[y - 2][x] if marks and 2 <= y < 14 else "."
            tone = {"#": 255, "-": 70}.get(mark, tone)
            image.putpixel((x, y), (tone, tone, tone, 255))
    return image


def small_arms(emblems, coat) -> np.ndarray:
    """Das Wappen für die Zeile im Text: Sie ist zehn Punkte hoch, größer deckte es die Buchstaben darüber und darunter zu."""
    out = np.zeros((16, 16, 4), np.uint8)
    out[3:14, 0:10] = heraldry.shield(emblems, coat, 10, 11, heraldry.outline(10, 11, 0.4), 1, (5, 4.5), (7, 7))
    return out


def glyphs(ctx, emblems, coats: dict) -> tuple:
    """Die Wappen als Zeichen (E700 …) und die Felder der Karte (E740 …), 16 Bildpunkte je Feld."""
    sheet = Image.new("RGBA", (256, 256))
    for i, name in enumerate(ARMS):
        sheet.paste(Image.fromarray(small_arms(emblems, coats[name]), "RGBA"), (i % 16 * 16, i // 16 * 16))
    for i, marks in enumerate(TILES.values()):
        sheet.paste(tile(marks), (i * 16, 64))
    for i, rows in enumerate(SIGNETS.values()):
        sheet.paste(signet(rows), (i * 16, 80))
    save(ctx, "font/glyph_E7", sheet)
    return {name: chr(0xE700 + i) for i, name in enumerate(ARMS)}, {name: chr(0xE740 + i) for i, name in enumerate(TILES)} | {name: chr(0xE750 + i) for i, name in enumerate(SIGNETS)}


# ------------------------------------------------------------------------------------------------ Waffenröcke
#: Was statt des Kreuzes auf den Waffenröcken steht: die Krone des eigenen Heers, eine Raute bei den kleinen Reichen
SIGNS = {"crown": ["........", "........", ".#.##.#.", ".######.", ".######.", ".======.", "........"],
         "lozenge": ["........", "...##...", "..####..", ".######.", ".=####=.", "..=##=..", "...==..."]}


def tabard(image: Image.Image, sign: str) -> Image.Image:
    """Malt ein Kreuz auf Brust und Rücken um (der Auftrag will keine); andere Zeichen bleiben, wie sie sind."""
    far = lambda a, b: sum(abs(i - j) for i, j in zip(a[:3], b[:3]))
    for x0 in (20, 32):
        for y0 in (20, 36):
            at = lambda x, y: image.getpixel((x0 + x, y0 + y))
            field, bar = at(1, 1), at(3, 2)
            if not bar[3] or far(field, bar) < 120 or far(at(1, 3), bar) > 90 or far(at(4, 5), bar) > 90 or far(at(6, 3), bar) > 90 or far(at(6, 1), field) > 90:
                continue
            for y in range(7):
                for x in range(1, 7):
                    if far(at(x, y), bar) < far(at(x, y), field):
                        image.putpixel((x0 + x, y0 + y), field)
                    mark = SIGNS[sign][y][x]
                    if mark != ".":
                        image.putpixel((x0 + x, y0 + y), bar if mark == "#" else (*(int(c * 0.78) for c in bar[:3]), 255))
    return image


#: Dieselbe Raute auf dem Umhang der Herrscher und Gesandten kleiner Reiche (links, oben auf dem Bogen)
CAPE, CAPE_SIGN = (78, 5), ["..##..", ".####.", "######", "=####=", ".=##=.", "..==.."]


def cape(image: Image.Image) -> Image.Image:
    """Malt ein Kreuz auf dem Umhang um; die Wappentiere der großen Reiche bleiben, wie sie sind."""
    if image.width < 128:
        return image
    far = lambda a, b: sum(abs(i - j) for i, j in zip(a[:3], b[:3]))
    at = lambda x, y: image.getpixel((CAPE[0] + x, CAPE[1] + y))
    field, bar = at(0, 0), at(2, 2)
    if not bar[3] or far(field, bar) < 120 or any(far(at(*p), bar) > 60 for p in ((2, 0), (3, 5), (0, 2), (5, 3))) or any(far(at(*p), bar) < 100 for p in ((0, 0), (5, 0), (0, 5), (5, 5))):
        return image
    for y, row in enumerate(CAPE_SIGN):
        for x, mark in enumerate(row):
            image.putpixel((CAPE[0] + x, CAPE[1] + y), {".": field, "#": bar, "=": (*(int(c * 0.78) for c in bar[:3]), 255)}[mark])
    return image


def tabards(ctx) -> None:
    for name, faces in (("swordsman", 4), ("knight", 2), ("shieldbearer", 3)):
        for face in range(faces):
            image = Image.open(ctx.source(f"assets/kingdomsatwar/textures/entity/soldier/{name}_{face + 1}.png")).convert("RGBA")
            save(ctx, f"textures/kaw/entity/{name}/{face}", tabard(image, "crown"))
    gold, dark, blue = (224, 180, 68, 255), (177, 133, 31, 255), (47, 80, 166, 255)
    for name, left, top, erase in (("knight", 5, 10, [(6, 11), (9, 11)]), ("shieldbearer", 9, 10, [(11, 9), (8, 11), (14, 11), (11, 13), (11, 14)])):
        egg = Image.open(ctx.source(f"assets/kingdomsatwar/textures/item/{name}_spawn_egg.png")).convert("RGBA")
        for spot in erase:
            egg.putpixel(spot, blue)
        for y, row in enumerate(["#.##.#", "######", "======"] if name == "knight" else ["#.#.#", "#####", "====="]):
            for x, mark in enumerate(row):
                egg.putpixel((left + x, top + y), {"#": gold, "=": dark, ".": blue}[mark])
        save(ctx, f"textures/kaw/item/{name}_spawn_egg", egg)


# ------------------------------------------------------------------------------------------------ Soldaten
#: Ein grünes Blatt (Heilkraut) statt des roten Kreuzes, das der Feldscher in Java auf der Schürze trägt
LEAF = ["..gG", ".gGG", "gGGg", "sgg."]
LEAF_TONES = {"g": (63, 138, 58, 255), "G": (108, 190, 84, 255), "s": (92, 74, 44, 255)}


def surgeon(ctx) -> None:
    for face in range(3):
        image = Image.open(ctx.source(f"assets/kingdomsatwar/textures/entity/soldier/field_surgeon_{face + 1}.png")).convert("RGBA")
        for top in (22, 38):
            for y in range(4):
                for x in range(4):
                    image.putpixel((22 + x, top + y), LEAF_TONES.get(LEAF[y][x], (222, 218, 205, 255)))
        save(ctx, f"textures/kaw/entity/field_surgeon/{face}", image)
    egg = Image.open(ctx.source("assets/kingdomsatwar/textures/item/field_surgeon_spawn_egg.png")).convert("RGBA")
    for y in range(11, 14):
        for x in range(6, 10):
            egg.putpixel((x, y), {"g": (47, 122, 46, 255), "G": (92, 176, 72, 255), "s": (92, 74, 44, 255)}.get(["..gG", ".gGg", "sGg."][y - 11][x - 6], (243, 239, 231, 255)))
    save(ctx, "textures/kaw/item/field_surgeon_spawn_egg", egg)


RANKS = ["veteran", "elite", "meister", "legende"]
#: Was die Hände tun (Eigenschaft kingdomsatwar:hands, scripts/war/army/men.js) und wie jemand ruht (kingdomsatwar:rest)
HANDS = ["none", "shield", "bow", "charge", "aim", "lance", "surrender", "bound", "work"]


def controllers(ctx) -> None:
    """Wechselt zwischen den Haltungen – das Spiel blendet dabei weich über."""
    def machine(states: dict) -> dict:
        return {"initial_state": next(iter(states)), "states": {name: {
            **({"animations": [clip]} if clip else {}), "transitions": [{other: when} for other, (_, when) in states.items() if other != name], "blend_transition": 0.15}
            for name, (clip, _) in states.items()}}
    hands = {pose: (f"war_{pose}" if i else None, f"query.property('kingdomsatwar:hands') == {i}") for i, pose in enumerate(HANDS)}
    lying, rest = "query.property('kingdomsatwar:rest')", {}
    rest["stand"] = (None, f"{lying} == 0 && !query.is_riding")
    rest["lie"] = ("war_lie", f"{lying} == 1 && !query.is_riding")
    rest["sit"] = ("war_sit", f"{lying} == 2 && !query.is_riding")
    rest["ride"] = ("war_ride", f"{lying} != 3 && query.is_riding")
    rest["crew"] = ("war_crew", f"{lying} == 3")                            # steht an einer Belagerungswaffe oder auf dem Turm
    ctx.write("rp", "animation_controllers/krieg.animation_controllers.json", {"format_version": "1.10.0", "animation_controllers": {
        "controller.animation.kaw.war.hands": machine(hands), "controller.animation.kaw.war.rest": machine(rest)}})


def looks(ctx, names: list, layered=True) -> None:
    """Trägt bei diesen Wesen die Haltungen des Heers ein und zeigt den Rang nach seiner Eigenschaft statt nach der Gestalt."""
    for name in names:
        file = ctx.rp / f"entity/{name}.entity.json"
        if not file.exists():
            ctx.warn(f"Kein Aussehen für {name}")
            continue
        client = json.loads(file.read_text(encoding="utf-8"))
        d = client["minecraft:client_entity"]["description"]
        d["animations"].update({"war_hands": "controller.animation.kaw.war.hands", "war_rest": "controller.animation.kaw.war.rest", **{
            f"war_{pose}": f"animation.kaw.war.hold_{pose}" for pose in HANDS[1:]},
            "war_lie": "animation.kaw.war.lie", "war_sit": "animation.kaw.war.sit", "war_ride": "animation.kaw.war.ride", "war_crew": "animation.kaw.war.crew"})
        animate = [a for a in d["scripts"]["animate"] if a not in ("war_hands", "war_rest")]
        d["scripts"]["animate"] = [*animate, "war_rest", "war_hands"]
        if layered and "s1" in d["geometry"]:
            for i, rank in enumerate(RANKS):
                d["textures"][f"rank{i + 1}"] = f"textures/kaw/entity/soldier_rank/{rank}"
            base = f"controller.render.kaw.{name}"
            d["render_controllers"] = [base, {"controller.render.kaw.war_rank": "query.property('kingdomsatwar:rank') > 0"}]
        ctx.rewrite("rp", str(file.relative_to(ctx.rp)), client)


def ranks(ctx) -> None:
    for rank in RANKS:
        save(ctx, f"textures/kaw/entity/soldier_rank/{rank}", Image.open(ctx.source(f"assets/kingdomsatwar/textures/entity/soldier/rank/{rank}.png")).convert("RGBA"))
    ctx.write("rp", "render_controllers/krieg_rang.render_controllers.json", {"format_version": "1.10.0", "render_controllers": {"controller.render.kaw.war_rank": {
        "arrays": {"textures": {"Array.rank": ["Texture.rank1", "Texture.rank1", "Texture.rank2", "Texture.rank3", "Texture.rank4"]}},
        "geometry": "Geometry.s1", "materials": [{"*": "Material.s1"}], "textures": ["Array.rank[query.property('kingdomsatwar:rank')]"],
        # (Ober- und Unterschenkel sind die Beine, seit das ganze Bein weggefallen ist: entity_looks.py, knees)
        "part_visibility": [{"*": True}, {"plume": False}, {"quiver": False}, {"cape": False}]}}})


# ------------------------------------------------------------------------------------------------ Krieger der Reiche
#: Waffenröcke: erst die großen Reiche, dann die Farben der kleinen (dieselbe Reihenfolge in scripts/war/realm/warriors.js)
LIVERIES = ["eisenmark", "rabenstein", "dornfels", "silberau", "black", "blue", "green", "purple", "red", "white", "yellow"]
ROLES = {"footman": 3, "archer": 3, "crossbowman": 2, "knight": 2, "captain": 1, "lord": 2, "envoy": 1}


def realm_looks(ctx) -> None:
    """Jeder Krieger trägt die Farben seines Reichs: Eigenschaft kingdomsatwar:livery = Waffenrock · 3 + Gesicht."""
    controllers, livery = {}, "query.property('kingdomsatwar:livery')"
    # der Turnierritter ist gerüstet wie die Ritter der Reiche; einen Federbusch tragen die der großen Reiche immer
    wearers = [*((f"realm_{role}", role, role, faces) for role, faces in ROLES.items()), ("tourney_knight", "knight", "tourney", ROLES["knight"])]
    for name, role, short, faces in wearers:
        file = ctx.rp / f"entity/{name}.entity.json"
        if not file.exists():
            ctx.warn(f"Kein Aussehen für {name}")
            continue
        order, paths = [], {}
        for n, coat in enumerate(LIVERIES):
            folder = coat if n < 4 else f"lesser/{coat}"
            for face in range(3):
                for wanted in (face % faces, 0):
                    source = ctx.source(f"assets/kingdomsatwar/textures/entity/realm/{folder}/{role if role == 'envoy' else f'{role}_{wanted + 1}'}.png")
                    if source:
                        break
                key = f"c{n}_{wanted}"
                if key not in paths:
                    paths[key] = save(ctx, f"textures/kaw/entity/realm/{coat}/{role}_{wanted}", cape(tabard(Image.open(source).convert("RGBA"), "lozenge")))
                order.append(key)
        client = json.loads(file.read_text(encoding="utf-8"))
        d = client["minecraft:client_entity"]["description"]
        d["textures"] = {"default": next(iter(paths.values())), **paths}
        base = json.loads((ctx.rp / f"render_controllers/{name}.render_controllers.json").read_text(encoding="utf-8"))["render_controllers"][f"controller.render.kaw.{name}"]
        plume = f"math.mod({livery}, 3) == 1" + (f" || {livery} < 12" if short == "tourney" else "")
        controllers[f"controller.render.kaw.war_{short}"] = {
            "geometry": base["geometry"], "materials": base["materials"], "textures": [f"Array.coat[{livery}]"], "arrays": {"textures": {"Array.coat": [f"Texture.{key}" for key in order]}},
            **({"part_visibility": [{"*": True}, {"plume": plume}]} if role == "knight" else {})}
        d["render_controllers"] = [f"controller.render.kaw.war_{short}"]
        ctx.rewrite("rp", str(file.relative_to(ctx.rp)), client)
    ctx.write("rp", "render_controllers/krieg_reiche.render_controllers.json", {"format_version": "1.10.0", "render_controllers": controllers})
    looks(ctx, [name for name, *_ in wearers if name != "realm_envoy"], layered=False)          # der Gesandte trägt keine Waffen (ihm fehlt die Eigenschaft)


def banner(file, name: str, state: str, turn: int, coat: dict) -> None:
    """Ein einzelnes Banner als Bauteil. Unsere Wappentiere zeigt Bedrock auf Bannern nicht: eine Raute in ihrer Farbe, wie an den Burgen."""
    patterns = []
    for pattern, color in coat["layers"]:
        space, _, short = pattern.partition(":")
        code = PATTERNS.get(short, EMBLEM) if space == "minecraft" else EMBLEM
        if code not in NO_CROSS:
            patterns.append({"Color": COLORS.index(color), "Pattern": code})
    if coat["border"]:
        patterns.append({"Color": COLORS.index(coat["border"]), "Pattern": "bo"})
    file.parent.mkdir(parents=True, exist_ok=True)
    file.unlink(missing_ok=True)
    Structure(np.zeros((1, 1, 1), np.int32), [(name, ((state, turn),))], block_entities={(0, 0, 0): {"id": "Banner", "Base": COLORS.index(coat["field"]), "Type": 0, "Patterns": patterns}}).write(file)


def banners(ctx, coats: dict) -> None:
    """Banner als kleine Bauteile (Farbe und Muster kann ein Script nicht setzen): das der Spieler für eroberte Burgen, die Fahnen aller Reiche für ihre Dörfer."""
    own = {"field": "blue", "border": "yellow", "layers": [("minecraft:rhombus", "yellow"), ("minecraft:circle", "blue")]}
    folder = ctx.bp / "structures/kaw/war"
    for turn in range(2, 6):
        banner(folder / f"banner_wall_{turn}.mcstructure", "minecraft:wall_banner", "facing_direction", turn, own)
    for turn in range(16):
        banner(folder / f"banner_pole_{turn}.mcstructure", "minecraft:standing_banner", "ground_sign_direction", turn, own)
    for name in ARMS:                                                     # nach Norden; das Script dreht sie beim Setzen
        banner(folder / f"flag_{name}.mcstructure", "minecraft:standing_banner", "ground_sign_direction", 8, own if name == "army" else coats[name])
    # das Banner, das ein gefallener Hauptmann zurücklässt: in der Farbe seines Reichs (auch die kennt nur eine Beutetafel)
    for value, dye in enumerate(COLORS):
        ctx.rewrite("bp", f"loot_tables/kaw/war/banner_{dye}.json", {"pools": [{"rolls": 1, "entries": [{"type": "item", "name": "minecraft:banner", "weight": 1, "functions": [{"function": "set_data", "data": value}]}]}]})


def table_cloth(ctx) -> None:
    """Das Tuch vorn am Feldherrentisch: die Krone des Heers statt des goldenen Kreuzes auf Blau."""
    image = Image.open(ctx.source("assets/kingdomsatwar/textures/block/recruitment_table_banner.png")).convert("RGBA")
    left = image.getbbox()[0]                                              # acht mal acht Punkte, oben die goldene Borte, unten die Fransen
    field, gold, dark = image.getpixel((left + 2, 1)), image.getpixel((left + 2, 0)), image.getpixel((left, 0))
    edge = image.getpixel((left, 1))
    for y, row in enumerate(["......", "#.##.#", "#.##.#", "######", "======", "......"], 1):
        for x, mark in enumerate(f"|{row}|"):
            image.putpixel((left + x, y), {"#": gold, "=": dark, ".": field, "|": edge}[mark])
    save(ctx, "textures/kaw/block/recruitment_table_banner", image)


def plain_shield(image: Image.Image) -> Image.Image:
    """Der gemalte Schild auf der Vorderseite eines Grenzsteins, der noch niemandem gehört: die Krone des Heers statt des goldenen Kreuzes."""
    gold = {(x, y) for x in range(5, 11) for y in range(7, 14) if image.getpixel((x, y))[0] > 170 and image.getpixel((x, y))[2] < 140}
    light, dark = image.getpixel((7, 9)), image.getpixel((8, 11))
    for x, y in gold:
        image.putpixel((x, y), image.getpixel((5 if x < 8 else 10, 10)))
    for y, row in enumerate(["#.##.#", "######", "======"], 9):
        for x, mark in enumerate(row, 5):
            if mark != ".":
                image.putpixel((x, y), light if mark == "#" else dark)
    return image


def border_stones(ctx) -> None:
    """Auf beide breiten Seiten eines Grenzsteins kommt ein Schild mit dem Wappen des Landes davor (Java: BorderStoneRenderer). Welches, sagen die Zustände
    kaw:front und kaw:back (dazu …_more für die Nummern ab 16); sichtbar ist immer nur der eine Schild (die Reihenfolge: STONE_ARMS in data/war.js)."""
    save(ctx, "textures/kaw/block/border_stone_front", plain_shield(Image.open(ctx.source("assets/kingdomsatwar/textures/block/border_stone_front.png")).convert("RGBA")))
    data = json.loads((ctx.rp / "models/blocks/border_stone.geo.json").read_text(encoding="utf-8"))
    block = json.loads((ctx.bp / "blocks/border_stone.json").read_text(encoding="utf-8"))
    bones, parts, visible = data["minecraft:geometry"][0]["bones"], block["minecraft:block"]["components"], {}
    bones[:] = [bone for bone in bones if bone["name"] == "block"]
    faces = {name: {**one, "render_method": "alpha_test_single_sided"} for name, one in parts["minecraft:material_instances"].items() if not name.startswith("w")}
    for i, arms in enumerate(ARMS, 1):
        faces[f"w{i}"] = {"texture": ctx.terrain_texture(f"border_arms_{arms}", f"textures/kaw/gui/arms/{arms}"), "render_method": "alpha_test_single_sided"}
        for side, face, z in (("front", "north", -3.66), ("back", "south", 3.66)):
            bones.append({"name": f"{side}{i}", "parent": "block", "pivot": [0, 0, 0],
                          "cubes": [{"origin": [-4.7, 1.2, z], "size": [9.4, 9.4, 0], "uv": {face: {"uv": [0, 0], "uv_size": [16, 16], "material_instance": f"w{i}"}}}]})
            visible[f"{side}{i}"] = f"q.block_state('kaw:{side}') + 16 * q.block_state('kaw:{side}_more') == {i}"
    parts["minecraft:geometry"] = {"identifier": "geometry.kaw.block.border_stone", "bone_visibility": visible}
    parts["minecraft:material_instances"] = faces
    states = block["minecraft:block"]["description"].setdefault("states", {})
    for side in ("front", "back"):
        states[f"kaw:{side}"] = {"values": {"min": 0, "max": 15}}
        states[f"kaw:{side}_more"] = {"values": {"min": 0, "max": 1}}
    # in der Hand und im Inventar trägt er schon das Wappen des Heers (das Bild aus Java zeigt dort ein Kreuz)
    held = parts["minecraft:item_visual"]
    path = f"models/blocks/{held['geometry']['identifier'].removeprefix('geometry.kaw.block.')}.geo.json"
    shown = json.loads((ctx.rp / path).read_text(encoding="utf-8"))
    bones = shown["minecraft:geometry"][0]["bones"]
    bones[:] = [bone for bone in bones if bone["name"] != "arms"]
    bones.append({"name": "arms", "parent": "block", "pivot": [0, 0, 0], "cubes": [
        {"origin": [-4.7, 1.2, z], "size": [9.4, 9.4, 0], "uv": {face: {"uv": [0, 0], "uv_size": [16, 16], "material_instance": "w1"}}} for face, z in (("north", -3.66), ("south", 3.66))]})
    held["material_instances"] = {**{name: {"texture": "kaw.border_stone" if name == "m2" else one["texture"], "render_method": "alpha_test_single_sided"} for name, one in held["material_instances"].items()}, "w1": faces["w1"]}
    ctx.rewrite("rp", path, shown)
    ctx.rewrite("rp", "models/blocks/border_stone.geo.json", data)
    ctx.rewrite("bp", "blocks/border_stone.json", block)


def run(ctx):
    values = attack(ctx)
    emblems, coats = heraldry.Emblems(ctx), heraldry.coats(ctx)
    shields(ctx, emblems, coats)
    signs, tiles = glyphs(ctx, emblems, coats)
    surgeon(ctx)
    tabards(ctx)
    ranks(ctx)
    controllers(ctx)
    looks(ctx, SOLDIERS)
    realm_looks(ctx)
    banners(ctx, coats)
    border_stones(ctx)
    table_cloth(ctx)
    ctx.rewrite("bp", "scripts/data/war.js", "// Erzeugt von tools/kaw/war.py: was eine Waffe einem Kämpfer an Angriff gibt; die Zeichen der Wappen und der Reichskarte (rp/font/glyph_E7.png).\n"
              f"export const ATTACK = {json.dumps(values, separators=(',', ':'))};\n"
              f"export const ARMS = {json.dumps(signs, separators=(',', ':'), ensure_ascii=False)};\n"
              f"export const STONE_ARMS = {json.dumps(ARMS, separators=(',', ':'))};\n"
              f"export const TILES = {json.dumps(tiles, separators=(',', ':'), ensure_ascii=False)};\n")
    ctx.report(f"{len(values)} Waffen, {len(coats)} Wappen, {len(SOLDIERS)} Arten von Soldaten")

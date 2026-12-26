"""Turnier und Reiterei: Lanzen mit dem Wimpel eines Reichs, die Schabracke über dem Rossharnisch (client/renderer/knight/CaparisonModel.java), die Ritter der
Turniere und die Stechpuppe, deren Balken nach einem Stoß kreist (knight/QuintainEntity.java – die Rechnung läuft hier im Spiel des Betrachters).

  items/lance_<farbe>, attachables          Lanzen für Ritter und Lanzenreiter (nicht im Kreativmenü)
  items/<harnisch>_barding_<farbe>          gefärbte Rossharnische (und knight_lance_<farbe>: Lanzen mit Wimpel), wie in Java aus der Werkbank
  items/hood|tabard|cloak_<farbe>           Zwischenstücke beim Färben von Kleidung in der Werkbank (craft/tailor.js)
  textures/kaw/entity/schabracke/<nr>       das Tuch: 1–11 die Reiche (Reihenfolge wie die Waffenröcke in war.py), 12 das eigene Heer, 13–28 die Farbstoffe"""
import json

import numpy as np
from PIL import Image

from . import attach, heraldry
from .armor import Part, bones
from .blockrules import DYES
from .itemmodel import ItemModels
from .war import LIVERIES, save

STEP = 56
P = "query.property('kingdomsatwar:{}')".format
ARMY = 0x3C44AA
BARDINGS = ("chain_barding", "steel_barding", "mithril_barding")
NAMES = {"chain_barding": ("Ketten-Rossharnisch", "Chain Barding"), "steel_barding": ("Stahl-Rossharnisch", "Steel Barding"), "mithril_barding": ("Mithril-Rossharnisch", "Mithril Barding")}
ADJECTIVES = {"white": ("weißer", "White"), "orange": ("orangefarbener", "Orange"), "magenta": ("magentafarbener", "Magenta"), "light_blue": ("hellblauer", "Light Blue"), "yellow": ("gelber", "Yellow"),
              "lime": ("hellgrüner", "Lime"), "pink": ("rosafarbener", "Pink"), "gray": ("grauer", "Gray"), "light_gray": ("hellgrauer", "Light Gray"), "cyan": ("türkisfarbener", "Cyan"),
              "purple": ("violetter", "Purple"), "blue": ("blauer", "Blue"), "brown": ("brauner", "Brown"), "green": ("grüner", "Green"), "red": ("roter", "Red"), "black": ("schwarzer", "Black")}
DATIVE = {"white": "weißem", "orange": "orangefarbenem", "magenta": "magentafarbenem", "light_blue": "hellblauem", "yellow": "gelbem", "lime": "hellgrünem", "pink": "rosafarbenem", "gray": "grauem",
          "light_gray": "hellgrauem", "cyan": "türkisfarbenem", "purple": "violettem", "blue": "blauem", "brown": "braunem", "green": "grünem", "red": "rotem", "black": "schwarzem"}
#: Kleidung, die man in der Werkbank färbt: Name mit dem Stamm der Farbe
GARMENTS = {"hood": ("{}e Kapuze", "{} Hood"), "tabard": ("{}er Wappenrock", "{} Tabard"), "cloak": ("{}er Umhang", "{} Cloak")}


def colors() -> list:
    """Die Farben der Tücher in der Reihenfolge der Eigenschaft kingdomsatwar:cloth (die Null ist: kein Tuch)."""
    shades = heraldry.shades()
    return [*(shades[name] for name in LIVERIES), ARMY, *DYES.values()]


def tinted(image: Image.Image, color: int) -> np.ndarray:
    pixels = np.asarray(image.convert("RGBA")).astype(float)
    pixels[..., :3] *= np.array([color >> 16 & 255, color >> 8 & 255, color & 255]) / 255
    return pixels


def over(below: np.ndarray, above: np.ndarray) -> np.ndarray:
    a = above[..., 3:] / 255
    return np.concatenate([below[..., :3] * (1 - a) + above[..., :3] * a, np.maximum(below[..., 3:], above[..., 3:])], -1).round().astype(np.uint8)


# ------------------------------------------------------------------------------------------------ Lanzen mit Wimpel
def lances(ctx) -> None:
    """Eine Lanze je Farbe. Der Wimpel hängt immer nach unten: Es gibt sie zweimal, mit dem Wimpel für die aufrechte und für die eingelegte Lanze."""
    models = ItemModels(ctx)
    up, low = (models.model(f"kingdomsatwar:item/knight_lance_in_hand_pennant_{way}") for way in ("zn", "xn"))
    assert up["elements"][:-1] == low["elements"][:-1], "die Lanzen unterscheiden sich nicht nur im Wimpel"
    whole = {**up, "elements": [*up["elements"], low["elements"][-1]]}
    sheet = attach.Sheet(models, whole)
    lance, pennants = whole["elements"][:-2], whole["elements"][-2:]
    shapes = [attach.held(f"geometry.kaw.item.{name}", {**whole, "elements": [*lance, pennant]}, sheet) for name, pennant in zip(("lance_pennant", "lance_pennant_low"), pennants)]
    ctx.write("rp", "models/entity/item/lance_pennant.geo.json", {"format_version": "1.16.0", "minecraft:geometry": shapes})
    couched = "(query.has_property('kingdomsatwar:hands') ? query.property('kingdomsatwar:hands') == 5 : query.is_using_item)"       # Kämpfer: ihre Hände; Spieler: gerade eingelegt
    ctx.write("rp", "render_controllers/kaw_lanze.render_controllers.json", {"format_version": "1.10.0", "render_controllers": {"controller.render.kaw.lance": {
        "arrays": {"geometries": {"Array.shapes": ["Geometry.default", "Geometry.low"]}}, "geometry": f"Array.shapes[{couched} ? 1 : 0]",
        "materials": [{"*": "variable.is_enchanted ? Material.enchanted : Material.default"}], "textures": ["variable.is_enchanted ? Texture.enchanted : Texture.default"]}}})
    plain = json.loads((ctx.rp / "attachables/knight_lance.json").read_text(encoding="utf-8"))["minecraft:attachable"]["description"]
    for name, color in zip((*LIVERIES, "army"), colors()):
        painted = attach.Sheet(models, whole, {0: (color >> 16 & 255, color >> 8 & 255, color & 255)})
        texture = save(ctx, f"textures/kaw/item/lance/{name}", painted.image(False))
        identifier = f"kingdomsatwar:lance_{name}"
        ctx.write("bp", f"items/lance_{name}.json", {"format_version": "1.26.70", "minecraft:item": {
            "description": {"identifier": identifier, "menu_category": {"category": "none"}},
            "components": {"minecraft:display_name": {"value": "item.kingdomsatwar:knight_lance"}, "minecraft:icon": {"textures": {"default": "kaw.knight_lance"}},
                           "minecraft:max_stack_size": 1, "minecraft:hand_equipped": True}}})
        ctx.write("rp", f"attachables/lance_{name}.json", {"format_version": "1.26.50", "minecraft:attachable": {"description": {
            **plain, "identifier": identifier, "textures": {"default": texture, "enchanted": "textures/misc/enchanted_item_glint"}, "geometry": {"default": "geometry.kaw.item.lance_pennant", "low": "geometry.kaw.item.lance_pennant_low"},
            "render_controllers": ["controller.render.kaw.lance"]}}})


def dyed_lances(ctx) -> None:
    """Gefärbte Ritterlanzen mit Wimpel für Spieler: je Farbstoff ein Gegenstand, der alles kann, was die schlichte kann."""
    models = ItemModels(ctx)
    up, low = (models.model(f"kingdomsatwar:item/knight_lance_in_hand_pennant_{way}") for way in ("zn", "xn"))
    model = {**up, "elements": [*up["elements"], low["elements"][-1]]}
    attachable = json.loads((ctx.rp / "attachables/lance_army.json").read_text(encoding="utf-8"))["minecraft:attachable"]["description"]
    lance, pennant = (Image.open(ctx.source(f"assets/kingdomsatwar/textures/item/{name}.png")) for name in ("knight_lance", "knight_lance_pennant"))

    def paint(name, color):
        save(ctx, f"textures/kaw/item/lance/{name}", attach.Sheet(models, model, {0: (color >> 16 & 255, color >> 8 & 255, color & 255)}).image(False))
        ctx.write("rp", f"attachables/{name}.json", {"format_version": "1.26.50", "minecraft:attachable": {"description": {
            **attachable, "identifier": f"kingdomsatwar:{name}", "textures": {**attachable["textures"], "default": f"textures/kaw/item/lance/{name}"}}}})
    variants(ctx, "knight_lance", np.asarray(lance.convert("RGBA")).astype(float), pennant, lambda dye: (f"Ritterlanze mit {DATIVE[dye]} Wimpel", f"Knight's Lance with {ADJECTIVES[dye][1]} pennant"), paint)


# ------------------------------------------------------------------------------------------------ Schabracke
def cloth(ctx, animals=("warhorse", "horse")) -> None:
    """Vier Tuchbahnen am Rumpf des Pferdes: seitlich bis über die Knie, vorn vor der Brust, hinten über der Kruppe. Sie schwingen mit den Beinen."""
    base, trim = (Image.open(ctx.source(f"assets/kingdomsatwar/textures/entity/caparison/{name}.png")) for name in ("caparison", "caparison_trim"))
    border = np.asarray(trim.convert("RGBA")).astype(float)
    for i, color in enumerate(colors(), 1):
        save(ctx, f"textures/kaw/entity/schabracke/{i}", over(tinted(base, color), border))
    body = Part("body")
    thin, flat = (-0.4, 0, 0), (0, 0, -0.35)
    body.add("kaw_tuch_l", (4.85, -8.2, 0)).box(0, 0, 0, 0, -17.5, 1, 16, 23, thin)
    body.add("kaw_tuch_r", (-4.85, -8.2, 0)).box(0, 0, -1, 0, -17.5, 1, 16, 23, thin, True)
    body.add("kaw_tuch_v", (0, -5, -17.2)).box(0, 40, -5.5, 0, -1, 11, 13, 1, flat)
    body.add("kaw_tuch_h", (0, -7.5, 5.2)).box(48, 0, -5.5, 0, 0, 11, 15, 1, flat)
    pace, step = "math.min(query.modified_move_speed, 1)", "math.abs(math.cos(query.modified_distance_moved * 38.17))"
    breeze, rears = "1.15 * math.sin(query.life_time * 91.7)", "variable.p_stand"
    side = f"1.72 + {pace} * (3.44 + 2.86 * {step})"
    ctx.write("rp", "animations/kaw_schabracke.animation.json", {"format_version": "1.8.0", "animations": {"animation.kaw.schabracke": {"loop": True, "bones": {
        "kaw_tuch_l": {"rotation": [0, 0, f"-({side}) - {breeze}"]}, "kaw_tuch_r": {"rotation": [0, 0, f"{side} + {breeze}"]},
        "kaw_tuch_v": {"rotation": [f"(1 - {rears}) * {step} * {pace} * -39 + {rears} * 43 + {breeze}", 0, 0]},
        "kaw_tuch_h": {"rotation": [f"(1 - {rears}) * ({step} * {pace} * 24.4 + {pace} * 14.3) + {rears} * 43 - {breeze}", 0, 0]}}}}})
    count = len(colors())
    names = [name for name in DYES]
    worn = lambda kinds: "query.is_item_name_any('slot.armor.body', " + ", ".join(f"'kingdomsatwar:{kind}'" for kind in kinds) + ")"
    choice = {"warhorse": P("cloth"), "horse": "variable.tuch"}
    controllers, geometries = {}, []
    for animal in animals:
        file = f"entity/{animal}.entity.json"
        client = json.loads((ctx.rp / file).read_text(encoding="utf-8"))
        d = client["minecraft:client_entity"]["description"]
        model = json.loads((ctx.rp / f"models/entity/{animal}.geo.json").read_text(encoding="utf-8"))["minecraft:geometry"][0]
        known = {b["name"]: b for b in model["bones"]}
        chain = [{k: v for k, v in known[name].items() if k != "cubes"} for name in ("root", "body")]
        at = known["body"]["pivot"]
        geometries.append({"description": {"identifier": f"geometry.kaw.{animal}_schabracke", "texture_width": 128, "texture_height": 64, "visible_bounds_width": 4, "visible_bounds_height": 3.3, "visible_bounds_offset": [0, 1.11, 0]},
                           "bones": [*chain, *(b for b in bones(body, "body", (at[0], 24 - at[1], at[2]), "tuch") if b["name"].startswith("kaw_"))]})
        for b in geometries[-1]["bones"][2:]:
            b["parent"] = "body"
        d["geometry"]["tuch"] = f"geometry.kaw.{animal}_schabracke"
        d["textures"].update({f"tuch_{i}": f"textures/kaw/entity/schabracke/{i}" for i in range(1, count + 1)})
        d["animations"]["tuch"] = "animation.kaw.schabracke"
        d["scripts"]["animate"] = [*(a for a in d["scripts"]["animate"] if a != "tuch" and not (isinstance(a, dict) and "tuch" in a)), {"tuch": f"{choice[animal]} > 0"}]
        if animal == "horse":
            # das Pferd von Minecraft kennt unsere Eigenschaften nicht: Es sieht am Harnisch nach, welches Tuch darüber liegt
            find = "0"
            for i, dye in reversed(list(enumerate(names, count - len(names) + 1))):
                find = f"({worn(f'{b}_{dye}' for b in BARDINGS)} ? {i} : {find})"
            pre = [line for line in d["scripts"]["pre_animation"] if "variable.tuch" not in line]
            for n, line in enumerate(pre):
                if line.startswith("variable.harnisch"):
                    for b in BARDINGS:
                        line = line.replace(f"'kingdomsatwar:{b}')", ", ".join(f"'kingdomsatwar:{x}'" for x in (b, *(f"{b}_{dye}" for dye in names))) + ")")
                    pre[n] = line
            d["scripts"]["pre_animation"] = [*pre, f"variable.tuch = variable.harnisch > 0 ? {find} : 0;"]
        controllers[f"controller.render.kaw.{animal}.tuch"] = {"geometry": "Geometry.tuch", "materials": [{"*": "Material.default"}],
                                                               "arrays": {"textures": {"Array.tuch": ["Texture.tuch_1", *(f"Texture.tuch_{i}" for i in range(1, count + 1))]}}, "textures": [f"Array.tuch[{choice[animal]}]"]}
        d["render_controllers"] = [*(c for c in d["render_controllers"] if not (isinstance(c, dict) and f"controller.render.kaw.{animal}.tuch" in c)), {f"controller.render.kaw.{animal}.tuch": f"{choice[animal]} > 0"}]
        ctx.rewrite("rp", file, client)
    ctx.write("rp", "models/entity/schabracke.geo.json", {"format_version": "1.12.0", "minecraft:geometry": geometries})
    ctx.write("rp", "render_controllers/kaw_schabracke.render_controllers.json", {"format_version": "1.10.0", "render_controllers": controllers})


def variants(ctx, base: str, icon, overlay, named, paint=None) -> None:
    """Zu einem Gegenstand sechzehn gefärbte: Bild aus Grundbild und getönter Auflage, Rezept aus ihm (oder einem anders gefärbten) und dem Farbstoff."""
    file, tag = f"items/{base}.json", f"kingdomsatwar:any_{base}"
    whole = json.loads((ctx.bp / file).read_text(encoding="utf-8"))
    plain = whole["minecraft:item"]
    tags = plain["components"].setdefault("minecraft:tags", {"tags": []})["tags"]
    if tag not in tags:
        tags.append(tag)
    ctx.rewrite("bp", file, whole)
    for dye, color in DYES.items():
        name = f"{base}_{dye}"
        picture = save(ctx, f"textures/kaw/item/{name}", over(icon, tinted(overlay, color)))
        parts = {**plain["components"], "minecraft:display_name": {"value": f"item.kingdomsatwar:{name}"}, "minecraft:icon": {"textures": {"default": ctx.item_texture(name, picture)}}}
        parts.pop("minecraft:dyeable", None)
        ctx.text(f"item.kingdomsatwar:{name}", *named(dye))
        ctx.write("bp", f"items/{name}.json", {"format_version": "1.26.70", "minecraft:item": {"description": {"identifier": f"kingdomsatwar:{name}", "menu_category": {"category": "equipment"}}, "components": parts}})
        ctx.write("bp", f"recipes/{name}.json", {"format_version": "1.26.70", "minecraft:recipe_shapeless": {
            "description": {"identifier": f"kingdomsatwar:{name}"}, "tags": ["crafting_table"], "ingredients": [{"tag": tag}, f"minecraft:{dye}_dye"], "unlock": [{"item": f"kingdomsatwar:{base}"}], "result": f"kingdomsatwar:{name}"}})
        if paint:
            paint(name, color)


def dyed(ctx) -> None:
    """Gefärbte Rossharnische: je Farbstoff ein Gegenstand, in der Werkbank aus Harnisch und Farbstoff (so sieht man das Tuch auch auf jedem Pferd)."""
    overlay = Image.open(ctx.source("assets/kingdomsatwar/textures/item/barding_caparison.png"))
    for barding in BARDINGS:
        icon = np.asarray(Image.open(ctx.source(f"assets/kingdomsatwar/textures/item/{barding}.png")).convert("RGBA")).astype(float)
        variants(ctx, barding, icon, overlay, lambda dye, b=barding: (f"{NAMES[b][0]} mit {ADJECTIVES[dye][0]} Schabracke", f"{NAMES[b][1]} with {ADJECTIVES[dye][1]} Caparison"))


def garments(ctx) -> None:
    """Kapuze, Wappenrock und Umhang aus der Werkbank (Java: hood_dyed, tabard_dyed, cloak_dyed). Ein Rezept kann in Bedrock keinem Gegenstand eine Farbe geben: Heraus kommt
    je Farbstoff ein Zwischenstück, und im Gepäck macht das Script daraus sofort das gefärbte Kleidungsstück (craft/tailor.js)."""
    load = lambda name: Image.open(ctx.source(f"assets/kingdomsatwar/textures/item/{name}.png")).convert("RGBA")      # noqa: E731
    for base, (german, english) in GARMENTS.items():
        cloth, trim = load(base), np.asarray(load(f"{base}_overlay")).astype(float)
        for dye, color in DYES.items():
            name, (de, en) = f"{base}_{dye}", ADJECTIVES[dye]
            picture = save(ctx, f"textures/kaw/item/{name}", over(tinted(cloth, color), trim))
            ctx.text(f"item.kingdomsatwar:{name}", german.format(de[:-2].capitalize()), english.format(en))
            ctx.write("bp", f"items/{name}.json", {"format_version": "1.26.70", "minecraft:item": {
                "description": {"identifier": f"kingdomsatwar:{name}", "menu_category": {"category": "equipment"}}, "components": {
                    "minecraft:display_name": {"value": f"item.kingdomsatwar:{name}"}, "minecraft:icon": {"textures": {"default": ctx.item_texture(name, picture)}}, "minecraft:max_stack_size": 1}}})
            ctx.write("bp", f"recipes/{name}.json", {"format_version": "1.26.70", "minecraft:recipe_shapeless": {
                "description": {"identifier": f"kingdomsatwar:{name}"}, "tags": ["crafting_table"], "ingredients": [f"kingdomsatwar:{base}", f"minecraft:{dye}_dye"],
                "unlock": [{"item": f"kingdomsatwar:{base}"}], "result": f"kingdomsatwar:{name}"}})


def shelve(ctx) -> None:
    """Im Kreativmenü stehen die gefärbten bei den schlichten. (Die Datei selbst schreibt erst der Abschluss des Baus aus `ctx.catalog`: Was man vorher in ihr ändert, ist
    danach wieder fort.)"""
    bases = (*BARDINGS, "knight_lance", *GARMENTS)
    for category in ctx.catalog:
        for group in category["groups"]:
            items = [i for i in group["items"] if not (isinstance(i, str) and any(i.startswith(f"kingdomsatwar:{b}_") for b in bases))]
            for b in bases:
                if f"kingdomsatwar:{b}" in items:
                    n = items.index(f"kingdomsatwar:{b}") + 1
                    items[n:n] = [f"kingdomsatwar:{b}_{dye}" for dye in DYES]
            group["items"] = items


# ------------------------------------------------------------------------------------------------ Turnierritter und Stechpuppe
def quintain(ctx) -> None:
    """Der Balken kreist im Spiel des Betrachters: Jeder Stoß (Zähler kingdomsatwar:strikes) gibt ihm Schwung, er läuft aus und kehrt in die Ruhelage zurück."""
    file = "entity/quintain.entity.json"
    client = json.loads((ctx.rp / file).read_text(encoding="utf-8"))
    d = client["minecraft:client_entity"]["description"]
    d["animations"] = {"balken": "animation.kaw.quintain.balken"}
    d["scripts"] = {"initialize": ["variable.spin = 0.0;", "variable.rate = 0.0;", "variable.home = 1.0;", "variable.seen = -1.0;", "variable.since = 100.0;"], "pre_animation": [
        "variable.dt = math.min(query.delta_time * 20.0, 2.0);", f"variable.now = {P('strikes')};", "variable.struck = variable.seen >= 0.0 && variable.now != variable.seen;", "variable.seen = variable.now;",
        f"variable.rate = variable.rate + (variable.struck ? {P('impulse')} : 0.0);", "variable.home = variable.struck ? 0.0 : (math.abs(variable.rate) < 3.0 ? 1.0 : variable.home);",
        "variable.since = variable.struck ? 0.0 : math.min(100.0, variable.since + variable.dt);", "variable.off = variable.spin - 360.0 * math.floor((variable.spin + 180.0) / 360.0);",
        "variable.rate = variable.home ? variable.rate - (variable.off * 0.02 + variable.rate * 0.28) * variable.dt : variable.rate * math.pow(0.93, variable.dt);",
        "variable.spin = variable.spin + variable.rate * variable.dt;", "variable.shake = variable.since < 30.0 ? math.sin(variable.since * 74.5) * math.exp(-variable.since / 7.0) * 2.5 : 0.0;"], "animate": ["balken"]}
    ctx.rewrite("rp", file, client)
    ctx.write("rp", "animations/kaw_quintain.animation.json", {"format_version": "1.8.0", "animations": {"animation.kaw.quintain.balken": {"loop": True, "bones": {
        "head": {"rotation": [0, "variable.spin", 0]}, "post": {"rotation": ["variable.shake * 0.4", 0, "variable.shake"]},
        "swing": {"rotation": ["math.clamp(variable.rate * 0.6, -25.0, 25.0)", 0, "-math.min(70.0, variable.rate * variable.rate * 0.06)"]}}}}})


def run(ctx) -> None:
    lances(ctx)
    cloth(ctx)
    dyed(ctx)
    dyed_lances(ctx)
    garments(ctx)
    shelve(ctx)
    quintain(ctx)
    ctx.report(f"{len(LIVERIES) + 1} Lanzen, {len(colors())} Tücher, {len(BARDINGS) * len(DYES)} gefärbte Rossharnische, {len(DYES)} gefärbte Lanzen, {len(GARMENTS) * len(DYES)} gefärbte Kleider")

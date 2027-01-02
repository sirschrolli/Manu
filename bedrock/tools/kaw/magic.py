"""Schritt „magic“: was die Künste der Waffen (bp/scripts/gear) und die Magie (bp/scripts/magic) an Tabellen und Bildern brauchen.

  scripts/data/magic.js          Schlagkraft und Pause jeder Waffe wie in Java, was die Glutspitzhacke schmilzt, Erfahrung aus Erzen
  aetherit_staff_<rang>_<zauber> der Stab in seinen sechs Stufen, der Kristall in der Farbe des gewählten Zaubers: In Bedrock kann ein Gegenstand sein
                                 Aussehen nicht nach gespeicherten Werten wählen, darum ist jede Fassung ein eigener Gegenstand (im Katalog steht nur
                                 der erste; die unterste Stufe und der Aether-Blitz haben keinen Zusatz: aetherit_staff, aetherit_staff_adept)
  attachables                    der Stab in der Hand (leuchtender Kristall) und ausgeholte Waffen: Kriegshammer, Sturmdreizack, Frostspeer, Stab
  textures/kaw/gui/magic/…       Bilder der Zauber für Menüs; font/glyph_E8.png dieselben als Zeichen im Text
  bp/entities                    eigene Monster bemerken, wer schwer zu sehen ist, erst aus kleinerer Entfernung (Dämmerrüstung; core/unseen.js)"""
import json
import re

from PIL import Image, ImageDraw, ImageFilter

from . import attach, swing
from .common import MOD
from .dazu_erze import ORBS
from .equipment import RIGHT, SPOTS, Equipment, display, pulled
from .itemmodel import save, tint
from .itemrender import flat, move, turn

STEP = 73
RANKS = ["apprentice", "adept", "mage", "magister", "archmage", "aetherlord"]
#: Zauber -> Farbe (Spell.color), in der der Kristall des Stabs glüht, solange dieser Zauber gewählt ist
SPELLS = {"aether_bolt": 0xC79BFF, "fire": 0xFF6A1A, "ice": 0x9FE8FF, "lightning": 0xFFE94A, "nature": 0x7FE05A, "earth": 0xC8A070, "water": 0x4FD0F0}
#: So viele Bilder zeigt ein funkelnder Kristall reihum, fünf in der Sekunde
TWINKLE, TWINKLES = "controller.render.kaw.staff_twinkle", 4
#: Was jeder Stab ist: gedrückt halten lädt auf (die Ruhezeit am Gegenstand setzt das Script), er verbrennt nicht und vergeht nicht (kein Knopf fürs Handy: siehe USABLE in items.py)
STAFF = {"minecraft:cooldown": {"category": "kaw_aetherit_staff", "duration": 0.1, "type": "use"}, "minecraft:use_modifiers": {"use_duration": 3600, "movement_modifier": 0.35},
         "minecraft:use_animation": "spear", "minecraft:hand_equipped": True, "minecraft:should_despawn": {"value": False}}
#: Schwere Waffen mit einer eigenen Fähigkeit: Ihre Abklingzeit am Gegenstand gehört der Fähigkeit, die Pause zwischen den Hieben rechnet das Script
SLOW = ["morning_star", "tuning_fork", "phase_blade", "keeper_maul", "soul_scythe", "sea_witch_staff", "shepherd_crook", "draconium_warhammer", "storm_trident", "tide_anchor",
        "minute_hand"]
#: Womit man ausholt wie mit einem Dreizack (gedrückt halten, loslassen)
RAISED = ["draconium_warhammer", "storm_trident", "frost_spear"]


def cast(power: float):
    """Zaubern in eigener Sicht (power 0 bis 1): Der Stab hebt sich und neigt den Kristall nach vorn. (In Java hält man auch ihn wie einen Dreizack über dem
    Kopf, zu sehen ist dann nur sein unteres Ende.)"""
    return move(0.56 - 0.17 * power, -0.52 + 0.13 * power, -0.72 - 0.14 * power) @ turn("z", 7 * power) @ turn("x", -24 * power)


#: Was die Glutspitzhacke von Minecrafts Erzen schmilzt (nur Rohstoffe und Erze, nie Stein)
VANILLA_SMELT = {
    "raw_iron": "iron_ingot", "raw_gold": "gold_ingot", "raw_copper": "copper_ingot", "ancient_debris": "netherite_scrap", "iron_ore": "iron_ingot", "gold_ore": "gold_ingot",
    "copper_ore": "copper_ingot", "coal_ore": "coal", "diamond_ore": "diamond", "emerald_ore": "emerald", "lapis_ore": "lapis_lazuli", "redstone_ore": "redstone", "quartz_ore": "quartz",
    "nether_gold_ore": "gold_ingot"}
#: Erfahrung beim Abbau von Minecrafts Erzen (von, bis)
VANILLA_XP = {"coal_ore": (0, 2), "diamond_ore": (3, 7), "emerald_ore": (3, 7), "lapis_ore": (2, 5), "redstone_ore": (1, 5), "quartz_ore": (2, 5), "nether_gold_ore": (0, 1)}


#: Kleine Zeichen für eine Zeile Text (ein Bildpunkt ist ein Punkt der Oberfläche, höher als neun passt nicht in eine Zeile): Tafel, Kraft, Mana, Ruhezeit
SMALL = {
    "slate": ({"o": 0x2E2440, "s": 0x7D6E96, "h": 0xA596BE, "d": 0x4A3C64, "g": 0xFFD27A}, ".ooooooo.|ohhhhhhso|ohdgggdso|ohdgdddso|ohdgdgdso|ohdgggdso|ohdddddso|ossssssso|.ooooooo."),
    "might": ({"o": 0x40200C, "a": 0xFF7A1E, "b": 0xFFC24A, "c": 0xFFF0B0}, "....o....|...oao...|..oaaao..|.oaabaao.|oaabbbaao|oaabcbaao|oaabcbaao|.oaaaaao.|..ooooo.."),
    "drop": ({"o": 0x14284E, "a": 0x3E7CE0, "b": 0x7FB6FF, "c": 0xE4F2FF}, "....o....|...oao...|...oao...|..oaaao..|.oabaaao.|oabcaaaao|oabbaaaao|.oaaaaao.|..ooooo.."),
    "clock": ({"o": 0x3A2A10, "g": 0xE6B24C, "w": 0xF6EEDC, "k": 0x4A3A2A}, "..ooooo..|.oggwggo.|ogwwkwwgo|ogwwkwwgo|owwwkkkwo|ogwwwwwgo|ogwwwwwgo|.oggwggo.|..ooooo.."),
}
#: Die Zeichenseite der Magie (glyph_E8.png): die sieben Zauber, die Zeichen, die durch Wände leuchten (weiß, das Script färbt sie), dann die kleinen
GLYPHS = [*SPELLS, "foe", "ore", "echo", "trap", "tablet", "rune", "mana", "lock", "gem", "xp", *SMALL]
CELL = 32


def glyphs(ctx) -> dict:
    """Zeichnet die Zeichenseite und gibt zurück, welches Zeichen was ist."""
    sheet = Image.new("RGBA", (16 * CELL, 16 * CELL))
    white, big = (255, 255, 255, 255), 4

    def drawn(paint) -> Image.Image:
        """Viermal so groß gemalt und verkleinert (weiche Kanten), mit einem Hauch Schein."""
        image = Image.new("RGBA", (CELL * big, CELL * big), (255, 255, 255, 0))
        paint(ImageDraw.Draw(image), big)
        halo = image.filter(ImageFilter.GaussianBlur(big * 2.2))
        halo.putalpha(halo.getchannel("A").point(lambda a: int(a * 0.55)))
        return Image.alpha_composite(halo, image).resize((CELL, CELL), Image.LANCZOS)

    def foe(pen, k):          # eine Raute aus vier Ecken, in der Mitte ein Punkt
        for dx, dy in ((0, -1), (1, 0), (0, 1), (-1, 0)):
            tip = (16 + dx * 12, 16 + dy * 12)
            for side in (-1, 1):
                end = (tip[0] - dx * 5 + dy * 5 * side, tip[1] - dy * 5 + dx * 5 * side)
                pen.line([(tip[0] * k, tip[1] * k), (end[0] * k, end[1] * k)], fill=white, width=int(2.6 * k))
            pen.ellipse([(tip[0] - 1.3) * k, (tip[1] - 1.3) * k, (tip[0] + 1.3) * k, (tip[1] + 1.3) * k], fill=white)
        pen.ellipse([13.6 * k, 13.6 * k, 18.4 * k, 18.4 * k], fill=white)

    def ore(pen, k):          # ein Kristall in einem Rahmen
        pen.polygon([(16 * k, 5 * k), (23 * k, 13 * k), (16 * k, 27 * k), (9 * k, 13 * k)], fill=(255, 255, 255, 215))
        pen.line([(9 * k, 13 * k), (23 * k, 13 * k)], fill=(150, 150, 160, 255), width=int(1.2 * k))
        pen.line([(16 * k, 5 * k), (13 * k, 13 * k), (16 * k, 27 * k), (19 * k, 13 * k), (16 * k, 5 * k)], fill=(150, 150, 160, 255), width=k)
        for x, y, dx, dy in ((2, 2, 1, 1), (30, 2, -1, 1), (2, 30, 1, -1), (30, 30, -1, -1)):
            pen.line([((x + dx * 6) * k, y * k), (x * k, y * k), (x * k, (y + dy * 6) * k)], fill=white, width=2 * k)

    def echo(pen, k):
        for r, a in ((13, 120), (8.5, 190), (4, 255)):
            pen.ellipse([(16 - r) * k, (16 - r) * k, (16 + r) * k, (16 + r) * k], outline=(255, 255, 255, a), width=int(2.2 * k))

    def trap(pen, k):
        pen.polygon([(16 * k, 4 * k), (29 * k, 27 * k), (3 * k, 27 * k)], outline=white, width=int(2.6 * k))
        pen.rectangle([14.6 * k, 12 * k, 17.4 * k, 19.5 * k], fill=white)
        pen.rectangle([14.6 * k, 21.4 * k, 17.4 * k, 24 * k], fill=white)

    def lock(pen, k):
        pen.arc([10 * k, 5 * k, 22 * k, 19 * k], 180, 360, fill=white, width=int(2.6 * k))
        pen.line([(11.2 * k, 12 * k), (11.2 * k, 16 * k)], fill=white, width=int(2.6 * k))
        pen.line([(20.8 * k, 12 * k), (20.8 * k, 16 * k)], fill=white, width=int(2.6 * k))
        pen.rounded_rectangle([7 * k, 15 * k, 25 * k, 27 * k], radius=2 * k, fill=white)
        pen.ellipse([14.2 * k, 18.6 * k, 17.8 * k, 22.2 * k], fill=(60, 60, 70, 255))

    def icon(path, k=0) -> Image.Image:
        image = Image.open(ctx.source(f"assets/{MOD}/textures/{path}.png")).convert("RGBA")
        image = image.crop((0, 0, image.width, image.width))
        k = k or max(1, CELL // image.width)
        return image.resize((image.width * k, image.height * k), Image.NEAREST)

    def small(colors, rows) -> Image.Image:
        rows = rows.split("|")
        image = Image.new("RGBA", (len(rows[0]), len(rows)))
        image.putdata([(*(colors[c] >> shift & 255 for shift in (16, 8, 0)), 255) if c in colors else (0, 0, 0, 0) for row in rows for c in row])
        return image

    pictures = {**{spell: icon(f"gui/sprites/spell/{spell}") for spell in SPELLS}, "foe": drawn(foe), "ore": drawn(ore), "echo": drawn(echo), "trap": drawn(trap), "lock": drawn(lock),
                "tablet": icon("item/fire_spell_tablet"), "rune": icon("item/fire_rune"), "mana": icon("item/mana_crystal"), "gem": icon("gui/sprites/magic_table/aetherit", 1),
                "xp": icon("gui/sprites/magic_table/experience", 1), **{name: small(*art) for name, art in SMALL.items()}}
    for i, name in enumerate(GLYPHS):
        image = pictures[name]
        sheet.alpha_composite(image, (i % 16 * CELL + (CELL - image.width) // 2, i // 16 * CELL + (CELL - image.height) // 2))
    save(sheet, ctx.rp / "font/glyph_E8.png")
    return {name: chr(0xE800 + i) for i, name in enumerate(GLYPHS)}


def weapons(ctx) -> tuple:
    """Schlagkraft mit der Faust und Ticks zwischen zwei Hieben, wie Java sie anzeigt; dazu, wer erhobene Schilde zerschlägt."""
    found, breaks = {}, {}
    for full, item in ctx.items.items():
        if seconds := item["components"].get("minecraft:weapon", {}).get("disable_blocking_for_seconds"):
            breaks[full.split(":")[1]] = round(seconds * 20)
        values = {m["type"].split(":")[1]: m["amount"] for m in item["components"].get("minecraft:attribute_modifiers", []) if m.get("slot") in ("mainhand", "hand")}
        if "attack_damage" in values and full.startswith(MOD):
            found[full.split(":")[1]] = [round(values["attack_damage"] + 1, 2), round(20 / (4 + values.get("attack_speed", 0)), 2)]
    return found, {name: found[name][1] for name in SLOW}, breaks


def tag(ctx, space: str, kind: str, name: str) -> set:
    """Alle Einträge eines Merkmals, Verweise aufgelöst: tag(ctx, "c", "item", "ores")."""
    file, out = ctx.source(f"data/{space}/tags/{kind}/{name}.json"), set()
    for value in json.loads(file.read_text(encoding="utf-8"))["values"] if file else ():
        value = value["id"] if isinstance(value, dict) else value
        if value.startswith("#"):
            out |= tag(ctx, value[1:].split(":")[0], kind, value.split(":")[1])
        else:
            out.add(value)
    return out


def smelting(ctx) -> dict:
    """Rohstoff oder Erz -> Barren oder Stein."""
    ores = tag(ctx, "c", "item", "raw_materials") | tag(ctx, "c", "item", "ores")
    out = {f"minecraft:{k}": f"minecraft:{v}" for k, v in VANILLA_SMELT.items()}
    out |= {f"minecraft:deepslate_{k}": f"minecraft:{v}" for k, v in VANILLA_SMELT.items() if k.endswith("_ore") and k not in ("quartz_ore", "nether_gold_ore")}
    for recipe in ctx.data("recipe").values():
        if recipe.get("type") != "minecraft:smelting":
            continue
        wanted = recipe["ingredient"]
        for item in [wanted] if isinstance(wanted, str) else wanted:
            if item in ores:
                out[item] = recipe["result"]["id"]
    return out


def ore_experience(ctx) -> dict:
    """Erz -> Erfahrung (von, bis), aus dem Quelltext der Blöcke der Mod und für die Erze von Minecraft."""
    out = {f"minecraft:{k}": list(v) for k, v in VANILLA_XP.items()}
    out |= {f"minecraft:deepslate_{k}": list(v) for k, v in VANILLA_XP.items() if k not in ("quartz_ore", "nether_gold_ore")}
    for file in sorted((ctx.main.parents[1] / "main/java/io/github/sirschrolli/kingdomsatwar/registry").glob("*.java")):
        text = file.read_text(encoding="utf-8")
        found = re.findall(r'"(\w+_ore)"\s*,\s*p -> new [\w.]*DropExperienceBlock\([\w.]*UniformInt\.of\((\d+), (\d+)\)', text)
        found += re.findall(r'\b\w*[oO]re\("(\w+_ore)"(?:, (?:true|false))?, (\d+), (\d+)', text)
        if fixed := re.search(r"static DeferredBlock<DropExperienceBlock> ore\(String name, boolean deep\).*?UniformInt\.of\((\d+), (\d+)\)", text, re.S):
            found += [(name, *fixed.groups()) for name in re.findall(r'= ore\("(\w+_ore)", (?:true|false)\)', text)]
        out |= {f"{MOD}:{name}": [int(low), int(high)] for name, low, high in found}
    for name, span in ORBS.items():
        out |= {full: list(span) for full in (f"{MOD}:{name}", f"{MOD}:deepslate_{name}") if full in ctx.blocks}
    return out


def layered(models, ref: str) -> dict:
    """Ein flaches Bild aus zwei Schichten: der Schaft und der glühende Kristall darüber."""
    model = dict(models.model(ref))
    elements = flat(models.texture(model["textures"]["layer0"]))
    for e in flat(models.texture(model["textures"]["layer1"])):
        faces = {k: {**f, "texture": "#layer1", "tintindex": 1} for k, f in e["faces"].items()}
        # ein Hauch dicker als der Schaft, damit nichts flimmert
        elements.append({"from": [e["from"][0], e["from"][1], 7.46], "to": [e["to"][0], e["to"][1], 8.54], "faces": faces, "light_emission": 15})
    model["elements"] = elements
    return model


class Staffs:
    """Der Stab und die ausgeholten Waffen in der Hand. Die Lagen kommen in eine eigene Datei, damit dieser Schritt allein laufen kann."""

    def __init__(self, ctx):
        self.ctx, self.equipment = ctx, Equipment(ctx)
        self.models = self.equipment.models

    HELD = ["variable.held = q.main_hand_item_use_duration > 0.0 ? q.main_hand_item_max_duration - (q.main_hand_item_use_duration - q.frame_alpha + 1.0) : -1.0;",
            "variable.power = math.clamp(variable.held / 10.0, 0.0, 1.0);"]

    def picture(self, image: Image.Image, path: str) -> None:
        file = self.ctx.rp / (path + ".png")
        self.ctx._make_room(file)
        save(image, file)

    def staff(self, rank: str, level: int, item: dict) -> None:
        """Eine Stufe des Stabs, einmal je Zauber: gleiche Gestalt und Haltung, nur Kristall und Bild im Inventar glühen in seiner Farbe."""
        eq, first_name = self.equipment, "aetherit_staff" + (f"_{rank}" if level else "")
        model = layered(self.models, f"{MOD}:item/aetherit_staff_{rank}")
        casting = self.models.model(f"{MOD}:item/aetherit_staff_{rank}_casting")
        shaft, crystal = (self.models.texture(model["textures"][k]) for k in ("layer0", "layer1"))
        d = {"identifier": "", "materials": {"default": "entity_emissive_alpha", "enchanted": "entity_alphatest_glint"},
             "textures": {"default": "", "plain": "", "enchanted": "textures/misc/enchanted_item_glint"}, "geometry": {"default": ""},
             "animations": {}, "scripts": {"pre_animation": self.HELD, "animate": []}, "render_controllers": ["controller.render.kaw.item"]}
        # Ab dem Magister funkelt der Kristall: In Java ein bewegtes Bild, hier wechseln sich vier seiner Bilder ab
        with Image.open(self.ctx.source(f"assets/{MOD}/textures/{model['textures']['layer1'].split(':')[-1]}.png")) as strip:
            strip = strip.convert("RGBA")
        wide = strip.width
        moments = [strip.crop((0, y, wide, y + wide)) for y in range(0, strip.height, max(wide, strip.height // TWINKLES))]
        if len(moments) > 1:
            d["render_controllers"] = [TWINKLE]
        fit = eq.fit("aetherit_staff", model)
        for spot, (when, side) in SPOTS.items():
            first = spot.startswith("first")
            shown = display(model, first, side)
            d["animations"][spot] = eq.holds.add(attach.as_bone(attach.first(shown, side, fit=fit) if first else attach.third(shown, side)), f"aetherit_staff.{spot}")
            d["scripts"]["animate"].append({spot: when})
        swing.strike(d, SPOTS, "aetherit_staff", "magic", eq.holds.animations)
        self.raise_up(d, casting, "aetherit_staff")
        for spell, value in SPELLS.items():
            color = (value >> 16, value >> 8 & 255, value & 255)
            name = first_name if spell == "aether_bolt" else f"{first_name}_{spell}"
            if name == first_name:
                d["textures"]["default"], _, d["geometry"]["default"], _ = eq.dress(name, model, {1: color})
            sheet = attach.Sheet(self.models, model, {1: color})
            bright = next(key for key in sheet.tiles if key[1])
            for i, moment in enumerate(moments):
                key, sheet.tiles[bright] = f"moment_{i}" if i else "default", (sheet.tiles[bright][0], moment)
                d["textures"][key] = f"textures/kaw/item3d/{name}" + (f"_{i}" if i else "")
                self.picture(sheet.image(True), d["textures"][key])
            d["textures"]["plain"], d["identifier"] = d["textures"]["default"], f"{MOD}:{name}"          # verzaubern lässt er sich nicht
            self.ctx.write("rp", f"attachables/{name}.json", {"format_version": "1.26.50", "minecraft:attachable": {"description": d}})
            icon = f"textures/kaw/item/aetherit_staff_{rank}" + ("" if spell == "aether_bolt" else f"_{spell}") + "_icon"
            picture = shaft.copy()
            picture.alpha_composite(tint(crystal, color))
            self.picture(picture, icon)
            own = json.loads(json.dumps(item))
            components = own["minecraft:item"]["components"]
            components |= STAFF
            if name != "aetherit_staff":
                own["minecraft:item"]["description"] |= {"identifier": f"{MOD}:{name}", "menu_category": {"category": "none", **({"is_hidden_in_commands": True} if name != first_name else {})}}
                components["minecraft:icon"] = {"textures": {"default": self.ctx.item_texture(name, icon)}}
            self.ctx.write("bp", f"items/{name}.json", own)

    def raise_up(self, d: dict, model: dict, label: str) -> None:
        """Ausgeholt wie mit einem Dreizack, solange er gehalten wird (Equipment.thrown für den Wurfspeer)."""
        eq = self.equipment
        shown = display(model, True, RIGHT)
        lay = [attach.as_bone(attach.first(shown, extra=(cast if label == "aetherit_staff" else attach.use_trident)(p), fit=eq.fit(label))) for p in (0.0, 1.0)]
        eq.replace(d, "first", "variable.held >= 0.0", "first_raise", eq.holds.add(pulled(*lay, "variable.power"), f"{label}_raise.first"))
        eq.replace(d, "third", "variable.held >= 0.0", "third_raise", eq.holds.add(attach.as_bone(attach.third(display(model, False, RIGHT))), f"{label}_raise.third"))
        swing.calm(d, "variable.held >= 0.0")

    def raised(self, name: str) -> None:
        file = self.ctx.rp / f"attachables/{name}.json"
        if not file.is_file():
            self.ctx.warn(f"magic: {name} hat kein Modell für die Hand")
            return
        value = json.loads(file.read_text(encoding="utf-8"))
        d = value["minecraft:attachable"]["description"]
        ref, _ = self.models.pick(self.models.definition(name), "firstperson_righthand", True)[0]
        if "first_raise" in d["animations"]:
            # Allein über ein fertiges Paket gebaut: Das Stück weiß schon, wie es ausholt, nur die Lagen fehlen in der neuen Datei
            if d["animations"]["first_raise"].endswith(f".{name}_raise.first") and name not in self.equipment_raised():
                self.raise_up({"animations": {}, "scripts": {"animate": [{"first": "1.0"}, {"third": "1.0"}]}}, self.models.model(ref), name)
            return
        d["scripts"]["pre_animation"] = d["scripts"].get("pre_animation", []) + self.HELD
        self.raise_up(d, self.models.model(ref), name)
        self.ctx._make_room(file)
        file.write_text(json.dumps(value, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")

    def equipment_raised(self) -> set:
        """Was der Schritt „equipment“ selbst ausholen lässt (Wurfspeer, Sturmdreizack …) – dessen Lagen stehen in seiner Datei."""
        file = self.ctx.rp / "animations/kaw_hold.animation.json"
        return set(re.findall(r"kaw\.hold\.(\w+)_raise\.first", file.read_text(encoding="utf-8"))) if file.is_file() else set()

    def finish(self) -> None:
        for file, struck in (("kaw_magic", False), ("kaw_magic_swing", True)):          # getrennt, warum: siehe Equipment.finish
            self.ctx.write("rp", f"animations/{file}.animation.json", {"format_version": "1.8.0", "animations": {
                k: v for k, v in self.equipment.holds.animations.items() if k.startswith("animation.kaw.swing.") == struck}})
        self.ctx.write("rp", "render_controllers/kaw_magic.render_controllers.json", {"format_version": "1.8.0", "render_controllers": {TWINKLE: {
            "arrays": {"textures": {"Array.moments": ["Texture.default", *(f"Texture.moment_{i}" for i in range(1, TWINKLES))]}}, "geometry": "Geometry.default",
            "materials": [{"*": "Material.default"}], "textures": [f"Array.moments[math.mod(math.floor(query.life_time * 5.0), {TWINKLES}.0)]"]}}})


#: Merkmal am Spieler -> Anteil der Reichweite, aus der ihn Monster noch bemerken (dieselbe Tabelle steht in bp/scripts/core/unseen.js)
DIM = {"kaw_dim_85": 0.85, "kaw_dim_72": 0.72, "kaw_dim_61": 0.61, "kaw_dim_52": 0.52, "kaw_dim_21": 0.21}


def unseen(ctx) -> int:
    """In der Zielsuche der eigenen Monster bekommt jede Stufe des Verborgenseins einen eigenen Eintrag mit kleinerem Umkreis. In Java ändert die Rüstung
    die Sichtbarkeit selbst; Bedrock kennt dafür nur Merkmale."""
    count = 0
    for file in sorted((ctx.bp / "entities").glob("*.json")):
        text = file.read_text(encoding="utf-8")
        if "nearest_attackable_target" not in text or "kaw_dim" in text:
            continue
        entity, found = json.loads(text), []

        def walk(node):
            for key, value in (node.items() if isinstance(node, dict) else enumerate(node) if isinstance(node, list) else ()):
                if key == "minecraft:behavior.nearest_attackable_target" and isinstance(value.get("entity_types"), list):
                    found.append(value)
                else:
                    walk(value)

        walk(entity)
        changed = False
        for search in found:
            entries = []
            for entry in search["entity_types"]:
                who = entry.get("filters")
                tests = who["all_of"] if isinstance(who, dict) and set(who) == {"all_of"} else [who]
                if {"test": "is_family", "subject": "other", "value": "player"} not in tests:
                    entries.append(entry)
                    continue
                far, tag = entry.get("max_dist", search.get("within_radius", 16)), {"test": "has_tag", "subject": "other"}
                entries.append({**entry, "filters": {"all_of": [*tests, {**tag, "operator": "!=", "value": "kaw_dim"}]}})
                entries += [{**entry, "filters": {"all_of": [*tests, {**tag, "value": name}]}, "max_dist": max(3, round(far * share))} for name, share in DIM.items()]
                changed = True
            search["entity_types"] = entries
        if changed:
            ctx.rewrite("bp", f"entities/{file.name}", entity)
            count += 1
    return count


def run(ctx) -> None:
    table, slow, breaks = weapons(ctx)
    smelt, experience = smelting(ctx), ore_experience(ctx)
    line = lambda name, value, note: f"/** {note} */\nexport const {name} = {json.dumps(value, separators=(',', ':'))};\n"
    ctx.write("bp", "scripts/data/magic.js", "// Erzeugt von tools/kaw/magic.py aus den Werten der Java-Mod, nicht von Hand ändern.\n"
              + line("WEAPONS", table, "Waffe -> [Schaden mit der Faust, Ticks zwischen zwei Hieben], wie Java sie anzeigt.")
              + line("SLOW", slow, "Schwere Waffen, deren Pause zwischen den Hieben das Script rechnet (die Abklingzeit am Gegenstand zeigt ihre Fähigkeit).")
              + line("BREAKS", breaks, "Waffen, die einen erhobenen Schild beiseiteschlagen -> so viele Ticks ist er dann unbrauchbar.")
              + line("SMELT", smelt, "Was die Glutspitzhacke schmilzt: Rohstoff oder Erz -> Ergebnis.")
              + line("ORE_XP", experience, "Erfahrungskugeln beim Abbau: Erz -> [von, bis].")
              + line("GLYPHS", glyphs(ctx), "Eigene Zeichen (rp/font/glyph_E8.png): Zauber und Zeichen, die durch Wände leuchten."))
    for spell in SPELLS:
        ctx.copy_texture(f"gui/sprites/spell/{spell}", f"gui/magic/{spell}")
    staffs = Staffs(ctx)
    if (file := ctx.bp / "items/aetherit_staff.json").is_file():
        item = json.loads(file.read_text(encoding="utf-8"))
        for level, rank in enumerate(RANKS):
            staffs.staff(rank, level, item)
        for name in RAISED:
            staffs.raised(name)
    staffs.finish()
    wary = unseen(ctx)
    ctx.report(f"{wary} Monster, {len(table)} Waffen, {len(smelt)} Schmelzrezepte, {len(experience)} Erze mit Erfahrung, {len(RANKS)} Stufen des Stabs in {len(SPELLS)} Farben")

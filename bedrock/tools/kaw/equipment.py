"""Was man in der Hand und am Leib sieht: 3D-Waffen, Werkzeuge, Schilde, Angeln, Bögen (hier), Rüstungen, Schwingen, Kleider (armor.py) als
Attachables. Die Lagen rechnet attach.py aus den „display“-Werten der Java-Modelle; tools/haltung.py zeichnet beide Rechnungen nebeneinander."""
import json
import re

import numpy as np

from . import armor, attach, maps, needle, sight, swing
from .common import MOD
from .itemmodel import ItemModels, color_of
from .itemrender import flat
from .items import kind, mine

FORMAT = "1.26.50"
#: Gegenstände ohne Waffe oder Werkzeug zu sein, die in der Hand trotzdem ihr 3D-Modell zeigen: was man benutzt oder vorzeigt. Dazu kommt alles, was Java als Relief
#: in die Hand legt (`carved`): Speisen, Barren, Schmuck, Münzen. (Der Rest zeigt sein Bild; das Spiel gibt ihm selbst einen Bildpunkt Tiefe.)
SHOWN = re.compile(r"totem_\w+|\w+_apple|dragon_horn|tide_horn|soul_chime|chronicle|rift_key|vault_key|return_scroll|master_die|basilisk_eye|\w+_seal_shard|shadow_heart"
                   r"|\w+_crystal|crab_claw|creator_spark|fish_bag|molten_glob|gemstone|crown_\w+|surveyors_rod|command_baton|mystic_deck|\w*backpack")
#: Flache Dinge, die trotzdem ein eigenes Modell brauchen, weil sich ihr Bild in der Hand ändert: der Wegkompass
FLAT = (needle.NAME,)
FACES3D = ("tool:sword", "tool:axe", "tool:pickaxe", "tool:shovel", "tool:hoe", "weapon", "spear", "throwing", "rod", "shield", "bow", "crossbow", "magic")
RIGHT, LEFT = "right", "left"
SPOTS = {"first": ("c.is_first_person && c.item_slot == 'main_hand'", RIGHT), "first_off": ("c.is_first_person && c.item_slot == 'off_hand'", LEFT),
         "third": ("!c.is_first_person && c.item_slot == 'main_hand'", RIGHT), "third_off": ("!c.is_first_person && c.item_slot == 'off_hand'", LEFT)}
RAISED = ("javelin", "frost_spear", "storm_trident")        # holt man zum Wurf aus wie einen Dreizack
#: Was die Hände eines Kämpfers gerade tun (scripts/war/blows.js); Spieler und andere haben diese Eigenschaft nicht
HANDS = "(q.has_property('kingdomsatwar:hands') ? q.property('kingdomsatwar:hands') : 0.0)"
SPEARS = {"glut_spear", "tide_spear", "star_lance", "world_spear", "bronze_spear", "sapphire_spear"} | attach.LIKE_SPEARS        # in Java mit vorgestrecktem Arm (Merkmal minecraft:spears, HeldLikeSpear)


def display(model: dict, first: bool, side: str) -> dict:
    """Die display-Werte einer Lage; ohne eigene für links gelten die von rechts (Java spiegelt sie)."""
    name = f"{'first' if first else 'third'}person_{side}hand"
    values = model["display"]
    return values.get(name) or values.get(name.replace("left", "right")) or {}


class Holds:
    """Sammelt die Lagen: Gegenstände, die man gleich hält, teilen sich eine Bewegung."""

    def __init__(self):
        self.animations, self.names = {}, {}

    def add(self, channels: dict, label: str) -> str:
        bones = {"item": {k: v if isinstance(v, list) else attach.vec(v, 3) for k, v in channels.items()}}
        scale = bones["item"].get("scale")
        if scale == [1, 1, 1]:
            del bones["item"]["scale"]
        key = json.dumps(bones, sort_keys=True)
        if key not in self.names:
            name = f"animation.kaw.hold.{label}"
            n = 2
            while name in self.animations:
                name = f"animation.kaw.hold.{label}_{n}"
                n += 1
            self.names[key] = name
            self.animations[name] = {"loop": True, "bones": bones}
        return self.names[key]


def pulled(start: dict, end: dict, power: str) -> dict:
    """Zwei Lagen und dazwischen gleitend, gesteuert von einem Ausdruck zwischen 0 und 1."""
    a = {k: np.array(v, float) for k, v in start.items()}
    b = {k: np.array(v, float) for k, v in end.items()}
    b["rotation"] = attach.nearest_angles(b["rotation"], a["rotation"])
    out = {}
    for k in ("position", "rotation", "scale"):
        out[k] = [attach.number(x) if abs(y - x) < 2e-3 else f"{attach.number(x)} + {attach.number(y - x)} * {power}".replace("+ -", "- ") for x, y in zip(a[k], b[k])]
    return out


def along(lays: list, way: str) -> dict:
    """Ein Weg durch mehrere gleichmäßig verteilte Lagen, gesteuert von einem Ausdruck zwischen 0 und 1: die erste und die letzte genau, dazwischen so
    gebogen, wie die übrigen es verlangen."""
    at, out = np.linspace(0, 1, len(lays)), {}
    for channel in ("position", "rotation", "scale"):
        rows = [np.array(lays[0][channel], float)]
        for lay in lays[1:]:
            rows.append(attach.nearest_angles(lay[channel], rows[-1]) if channel == "rotation" else np.array(lay[channel], float))
        whole = rows[-1] - rows[0]
        bend = np.array(rows) - rows[0] - at[:, None] * whole
        inner = (at * (1 - at))[1:-1]
        one, two = np.linalg.lstsq(np.column_stack([inner, inner * at[1:-1]]), bend[1:-1], rcond=None)[0]
        out[channel] = [attach.number(a) if max(abs(w), abs(b), abs(c)) < 2e-3 else
                        f"{attach.number(a)} + {way} * ({attach.number(w)} + (1.0 - {way}) * ({attach.number(b)} + {attach.number(c)} * {way}))".replace("+ -", "- ")
                        for a, w, b, c in zip(rows[0], whole, one, two)]
    return out


class Equipment:
    def __init__(self, ctx):
        self.ctx, self.models, self.holds = ctx, ItemModels(ctx), Holds()
        self.controllers, self.done, self.fits, self.shapes = {}, [], {}, {}

    # ---------------------------------------------------------------- Bilder und Modelle
    def dress(self, label: str, model: dict, colors=None, share=False) -> tuple:
        """Bild und Geometrie eines Modells: (Bild, Bild ohne Leuchten, Geometrie, leuchtet). `share`: Gleiche Geometrien stehen nur einmal im Paket."""
        sheet = attach.Sheet(self.models, model, colors)
        if single := sheet.single:
            path = plain = self.ctx.copy_texture(single, single)
        else:
            path = f"textures/kaw/item3d/{label}"
            plain = path + "_plain" if sheet.glows else path
            for file, glowing in {path: True, plain: False}.items():
                target = self.ctx.rp / (file + ".png")
                target.parent.mkdir(parents=True, exist_ok=True)
                self.ctx._make_room(target)
                sheet.image(glowing and sheet.glows).save(target, optimize=True)
        geometry = f"geometry.kaw.item.{label}"
        shape = attach.held(geometry, model, sheet)
        if share:                                                       # Reliefs mit demselben Umriss (Münzen, Barren, Ringe) teilen sich ein Modell
            alike = json.dumps([shape["bones"], {k: v for k, v in shape["description"].items() if k != "identifier"}], sort_keys=True)
            geometry = self.shapes.setdefault(alike, geometry)
        if geometry.endswith(f".{label}"):
            self.ctx.write("rp", f"models/entity/item/{label}.geo.json", {"format_version": "1.16.0", "minecraft:geometry": [shape]})
        return path, plain, geometry, sheet.glows

    def variant(self, name: str, using=False, stage=None, charged=None, context="thirdperson_righthand") -> tuple:
        ref, tints = self.models.pick(self.models.definition(name), context, using, stage, charged)[0]
        model = self.models.model(ref)
        if name in FLAT and not model["elements"]:
            model = model | {"elements": flat(self.models.texture(model["textures"]["layer0"]))}
        return ref, model, dict(enumerate(color_of(t) for t in tints))

    def carved(self, name: str) -> bool:
        """Liegt es in Java als Relief in der Hand (tools/relief_models.py: aus dem Bild gewölbt, in der Mitte dicker)? Was man anzieht, hat schon ein Attachable (armor.py, `carried`)."""
        return "minecraft:equippable" not in self.ctx.items[f"{MOD}:{name}"]["components"] and self.ctx.source(f"assets/{MOD}/items/{name}.json") is not None \
            and "/relief/" in self.variant(name)[0]

    def fit(self, name: str, model=None, side=RIGHT) -> np.ndarray:
        """Wie klein ein Gegenstand in eigener Sicht sein muss (sight.py) – einmal gemessen in Ruhe, dann gilt es für jede Haltung dieser Hand."""
        if (name, side) not in self.fits:
            model = model or self.variant(name)[1]
            self.fits[name, side] = sight.fit(model, display(model, True, side), side)
        return self.fits[name, side]

    @staticmethod
    def down(model: dict, shown: dict, side: str, art: str):
        """Wie weit etwas in Ruhe zum Rand rückt: Schilde und was sonst frei im Bild schwebte."""
        view = attach.first_view(shown, side)
        if art == "shield":
            return sight.shield_rest(model, view, side)
        return sight.lower(model, view, sight.NEAR, .1, side) if sight.floats(model, display(model, True, RIGHT)) else None

    # ---------------------------------------------------------------- Gegenstände
    def item(self, name: str, art: str) -> bool:
        ref, model, colors = self.variant(name)
        if not model["elements"]:
            return False
        spear = art == "spear" or name in attach.STABS
        path, plain, geometry, glows = self.dress(name, model, colors, share="/relief/" in ref)
        d = {"identifier": f"{MOD}:{name}", "materials": {"default": "entity_emissive_alpha" if glows else "entity_alphatest", "enchanted": "entity_alphatest_glint"},
             "textures": {"default": path, "enchanted": "textures/misc/enchanted_item_glint"}, "geometry": {"default": geometry},
             "animations": {}, "scripts": {"animate": []}, "render_controllers": ["controller.render.item_default"]}
        if plain != path:
            d["textures"]["plain"] = plain
            d["render_controllers"] = ["controller.render.kaw.item"]
        label = ref.split("/")[-1].replace("_in_hand", "")
        for spot, (when, side) in SPOTS.items():
            first = spot.startswith("first")
            fit = None if art == "shield" or not first else self.fit(name, model, side)
            shown = display(model, first, side)
            raised = spear and side == RIGHT            # nur den rechten Arm hebt das Spiel für einen Speer
            down = self.down(model, shown, side, art) if first else None
            if first and name == needle.NAME:
                fit, down = needle.view(self.models, model, shown, side)
            lay = attach.first(shown, side, raised, fit=fit, down=down) if first else attach.third(shown, side, raised, name in SPEARS)
            d["animations"][spot] = self.holds.add(attach.as_bone(lay), f"{label}.{spot}")
            d["scripts"]["animate"].append({spot: when})
        swing.strike(d, SPOTS, name, art, self.holds.animations)
        if art == "shield":
            self.shield(name, d)
        elif art == "bow":
            self.bow(name, d)
        elif art == "crossbow":
            self.crossbow(name, d)
        elif name in RAISED:
            self.thrown(name, model, d)
        elif name == needle.NAME:
            needle.turn(self, d)
        elif art == "spear":
            swing.charge(d, SPOTS, self.ctx.items[f"{MOD}:{name}"]["components"]["minecraft:kinetic_weapon"], self.holds.animations)
        elif "minecraft:consumable" in self.ctx.items[f"{MOD}:{name}"]["components"]:
            self.eaten(name, model, d, label)
        self.ctx.write("rp", f"attachables/{name}.json", {"format_version": FORMAT, "minecraft:attachable": {"description": d}})
        self.done.append(name)
        return True

    def replace(self, d: dict, spot: str, when: str, name: str, animation: str) -> None:
        """Eine Lage, die `when` an die Stelle der gewöhnlichen tritt."""
        for entry in d["scripts"]["animate"]:
            if spot in entry:
                base = entry[spot]
                entry[spot] = f"{base} && !({when})"
                d["animations"][name] = animation
                d["scripts"]["animate"].append({name: f"{base} && {when}"})
                return

    def shield(self, name: str, d: dict) -> None:
        """Mit Schilden deckt man sich in Bedrock, indem man schleicht; im Sattel gehen sie von selbst hoch (gear/shields.js) – zu sehen nur von außen, sonst nähmen sie dem Reiter die Sicht."""
        _, model, _ = self.variant(name, using=True)
        for spot, (_, side) in SPOTS.items():
            first = spot.startswith("first")
            shown = display(model, first, side)
            down = sight.lower(model, attach.first_view(shown, side), sight.SHIELD_UP) if first else None
            lay = attach.first(shown, side, down=down) if first else attach.third(shown, side)
            self.replace(d, spot, "q.is_sneaking" if first else "(q.is_sneaking || q.is_riding)", f"{spot}_block", self.holds.add(attach.as_bone(lay), f"{name}_block.{spot}"))

    def frames(self, name: str, d: dict, stages: list, index: str) -> None:
        """Mehrere Modelle nacheinander (gespannter Bogen): eigene Bilder und Geometrien, `index` wählt aus."""
        textures, geometries = ["Texture.default"], ["Geometry.default"]
        for i, options in enumerate(stages):
            _, model, colors = self.variant(name, **options)
            path, _, geometry, _ = self.dress(f"{name}_{i + 1}", model, colors)
            d["textures"][f"stage_{i + 1}"], d["geometry"][f"stage_{i + 1}"] = path, geometry
            textures.append(f"Texture.stage_{i + 1}")
            geometries.append(f"Geometry.stage_{i + 1}")
        controller = f"controller.render.kaw.{name}"
        self.controllers[controller] = {
            "arrays": {"textures": {"Array.textures": textures}, "geometries": {"Array.geometries": geometries}}, "geometry": f"Array.geometries[{index}]",
            "materials": [{"*": "variable.is_enchanted ? Material.enchanted : Material.default"}], "textures": [f"Array.textures[{index}]", "Texture.enchanted"]}
        d["render_controllers"] = [controller]

    def drawn(self, d: dict, busy: int) -> str:
        """`variable.held`: seit wie vielen Ticks gespannt wird, -1: gar nicht. Beim Spieler sagt es das Spiel; ein Soldat, dem sein Herr diese Waffe gab, schießt per Script:
        Bei ihm zählt mit, wer seine Hände fragt (`busy`: ihr Wert beim Spannen)."""
        d["scripts"]["initialize"] = ["variable.held = -1.0;"]
        return ("variable.held = q.main_hand_item_use_duration > 0.0 ? q.main_hand_item_max_duration - (q.main_hand_item_use_duration - q.frame_alpha + 1.0) : "
                f"({HANDS} == {busy} ? math.max(variable.held, 0.0) + q.delta_time * 20.0 : -1.0);")

    def bow(self, name: str, d: dict) -> None:
        d["scripts"]["pre_animation"] = [
            self.drawn(d, 2),
            "variable.power = math.clamp((math.pow(math.max(variable.held, 0.0) / 20.0, 2.0) + math.max(variable.held, 0.0) / 10.0) / 3.0, 0.0, 1.0);",
            "variable.stage = c.item_slot != 'main_hand' || variable.held < 0.0 ? 0.0 : (variable.held >= 18.0 ? 3.0 : (variable.held >= 13.0 ? 2.0 : 1.0));"]
        self.frames(name, d, [{"using": True, "stage": s} for s in (0.0, 0.7, 1.0)], "variable.stage")
        _, model, _ = self.variant(name, using=True, stage=1.0, context="firstperson_righthand")
        shown = display(model, True, RIGHT)
        lay = [attach.as_bone(attach.first(shown, extra=attach.use_bow(p), fit=self.fit(name))) for p in (0.0, 1.0)]
        moves = pulled(*lay, "variable.power")
        # das Zittern, wenn man lange hält
        moves["position"][1] = f"{moves['position'][1]} + (variable.power > 0.1 ? math.sin((variable.held - 0.1) * 74.5) * (variable.power - 0.1) * 0.1 : 0.0)"
        self.replace(d, "first", "variable.stage > 0.0", "first_pull", self.holds.add(moves, f"{name}_pull.first"))
        swing.calm(d, "variable.held >= 0.0")

    def crossbow(self, name: str, d: dict) -> None:
        d["scripts"]["pre_animation"] = [
            self.drawn(d, 3),
            "variable.power = math.clamp(variable.held / 25.0, 0.0, 1.0);",
            f"variable.loaded = q.item_is_charged(c.item_slot) || {HANDS} == 4;",
            "variable.stage = variable.loaded ? 4.0 : (c.item_slot != 'main_hand' || variable.held < 0.0 ? 0.0 : (variable.power >= 1.0 ? 3.0 : (variable.power >= 0.58 ? 2.0 : 1.0)));"]
        self.frames(name, d, [*({"using": True, "stage": s} for s in (0.0, 0.6, 1.0)), {"charged": "arrow"}], "variable.stage")
        _, model, _ = self.variant(name, context="firstperson_righthand")
        shown = display(model, True, RIGHT)
        lay = [attach.as_bone(attach.first(shown, extra=attach.use_crossbow(p), fit=self.fit(name))) for p in (0.0, 1.0)]
        self.replace(d, "first", "variable.stage > 0.0 && !variable.loaded", "first_pull", self.holds.add(pulled(*lay, "variable.power"), f"{name}_pull.first"))
        loaded = attach.as_bone(attach.first(shown, extra=attach.charged_crossbow(), fit=self.fit(name)))
        self.replace(d, "first", "variable.loaded", "first_loaded", self.holds.add(loaded, f"{name}_loaded.first"))
        swing.calm(d, "variable.held >= 0.0")

    def thrown(self, name: str, model: dict, d: dict) -> None:
        """Wurfspeer, Frostspeer, Sturmdreizack: ausgeholt wie ein Dreizack."""
        d["scripts"]["pre_animation"] = [
            "variable.held = q.main_hand_item_use_duration > 0.0 ? q.main_hand_item_max_duration - (q.main_hand_item_use_duration - q.frame_alpha + 1.0) : -1.0;",
            "variable.power = math.clamp(variable.held / 10.0, 0.0, 1.0);"]
        _, model, _ = self.variant(name, using=True, context="firstperson_righthand")
        shown = display(model, True, RIGHT)
        lay = [attach.as_bone(attach.first(shown, extra=attach.use_trident(p), fit=self.fit(name))) for p in (0.0, 1.0)]
        self.replace(d, "first", "variable.held >= 0.0", "first_raise", self.holds.add(pulled(*lay, "variable.power"), f"{name}_raise.first"))
        _, model, _ = self.variant(name, using=True)
        self.replace(d, "third", "variable.held >= 0.0", "third_raise", self.holds.add(attach.as_bone(attach.third(display(model, False, RIGHT))), f"{name}_raise.third"))
        swing.calm(d, "variable.held >= 0.0")

    def eaten(self, name: str, model: dict, d: dict, label: str) -> None:
        """Was man isst (die Äpfel der Macht): Mit eigenen Augen führt man es vor den Mund, und es wippt beim Kauen. Was das Spiel selbst zeichnet, bewegt
        es dabei auch selbst; ein Attachable bliebe reglos in der Hand. (Von außen hebt das Spiel den Arm.)"""
        d["scripts"]["pre_animation"] = [
            "variable.left = q.main_hand_item_use_duration > 0.0 ? q.main_hand_item_use_duration - q.frame_alpha + 1.0 : -1.0;",
            "variable.rest = math.clamp(variable.left / math.max(q.main_hand_item_max_duration, 1.0), 0.0, 1.0);",
            "variable.eaten = 1.0 - math.pow(variable.rest, 27.0);",
            "variable.bite = variable.rest < 0.8 ? math.abs(math.cos(variable.left * 45.0)) : 0.0;"]
        shown, fit = display(model, True, RIGHT), self.fit(name)
        down = self.down(model, shown, RIGHT, "")          # in Ruhe rückt der Apfel zum Rand; auf dem Weg zum Mund verliert sich das

        def lay(done, bite=0.0):
            return attach.as_bone(attach.first(shown, extra=attach.eating(done, bite), fit=fit, down=None if down is None else down * (1 - done) + np.eye(4) * done))

        moves = along([lay(done) for done in np.linspace(0, 1, 9)], "variable.eaten")
        bite = lay(1.0, 0.1)["position"] - lay(1.0)["position"]
        moves["position"] = [f"{text} + variable.bite * {attach.number(b)}".replace("+ variable.bite * -", "- variable.bite * ") for text, b in zip(moves["position"], bite)]
        self.replace(d, "first", "variable.left > 0.0", "first_eat", self.holds.add(moves, f"{label}_eat.first"))
        swing.calm(d, "variable.left > 0.0")

    def finish(self) -> None:
        self.controllers["controller.render.kaw.item"] = {
            "geometry": "Geometry.default", "materials": [{"*": "variable.is_enchanted ? Material.enchanted : Material.default"}],
            "textures": ["variable.is_enchanted ? Texture.plain : Texture.default", "Texture.enchanted"]}
        # Drei Dateien: Kann das Spiel in einer Datei eine einzige Formel nicht lesen, verwirft es die ganze. Wie etwas in der Hand liegt, soll nie daran
        # hängen, ob ein Schlag oder ein Flügel stimmt
        files = {"hold": {}, "swing": {}, "worn": {}}
        for name, animation in self.holds.animations.items():
            files[name.split(".")[2]][name] = animation
        files["use"] = {"animation.kaw.arms.use": swing.used()}
        for part, animations in files.items():
            self.ctx.write("rp", f"animations/kaw_{part}.animation.json", {"format_version": "1.8.0", "animations": animations})
        self.ctx.write("rp", "render_controllers/kaw_items.render_controllers.json", {"format_version": "1.8.0", "render_controllers": self.controllers})


def run(ctx) -> None:
    equipment = Equipment(ctx)
    for name in mine(ctx):
        art = kind(name, ctx.items[f"{MOD}:{name}"])
        if art in FACES3D or name in FLAT or SHOWN.fullmatch(name) or equipment.carved(name):
            equipment.item(name, art)
    armor.run(ctx, equipment)
    maps.hold(ctx, equipment)
    equipment.finish()
    ctx.report(f"{len(equipment.done)} Gegenstände in 3D, {len(equipment.holds.animations)} Haltungen")

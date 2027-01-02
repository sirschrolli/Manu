"""Was das Spiel seinen eigenen Wesen mitgibt – und unsere Gestalten bis 1.0.14 verloren hatten.

Eine Beschreibung von uns (`entity/creeper.entity.json`) tritt an die Stelle der von Minecraft, mit allem, was dort sonst noch hängt: dem weißen Aufblitzen des Kriechers, der blauen
Hülle nach dem Blitzschlag, Rüstung und Halsband des Wolfs, den Klängen, die das Gerät zu einer Bewegung spielt (der Tiefenhüter brüllte lautlos), Staub, Blasen und Funken. In Java
bleibt all das erhalten, weil unsere Zeichner die des Spiels erweitern. Die Aufzeichnung kennt es nicht: Sie zeigt nur die Ruhe und Haltungen, die an einem Schalter hängen.

Gefunden hat es ein Vergleich aller Beschreibungen mit Mojangs „bedrock-samples“: Welche Klänge, Teilchen, Schichten und Abfragen nennt das Spiel bei einem Wesen, die bei uns fehlen?
Bilder, Teilchen und Klänge von Minecraft stehen hier nur beim Namen; das Spiel hat sie selbst. Die Bewegungen sind die der Java-Mod (im Bogenmaß gerechnet, hier in Grad)."""
import copy

from . import rig
from .entity_looks import CUTOUT
from .entity_waves import _lean
from .golems import Figure

STEP = 47

#: Was am Boden aufstiebt, trägt Bild und Farbe des Blocks unter den Füßen
GROUND = "variable.{0}_particle_texture_coordinate = query.surface_particle_texture_coordinate; variable.{0}_particle_texture_size = query.surface_particle_texture_size; variable.{0}_particle_color = query.surface_particle_color;"
#: Bogenmaß je Tick -> Grad je Sekunde
TICKS = 20 * 57.2958


def inflated(model, more, only=None):
    """Dieselben Knochen und Kästen, rundum um `more` Bildpunkte größer (eine Hülle um das Wesen)."""
    bones = copy.deepcopy(model["bones"])
    for bone in bones:
        if only is not None and bone["name"] not in only:
            bone.pop("cubes", None)
        for cube in bone.get("cubes", ()):
            cube["inflate"] = rig.rnd(cube.get("inflate", 0) + more)
    return bones


def effects(f, sounds=None, particles=None):
    """Meldet Klänge und Teilchen an. Sie sollen auch zu hören sein, wenn man gerade wegsieht."""
    f.look.setdefault("sound_effects", {}).update(sounds or {})
    f.look.setdefault("particle_effects", {}).update(particles or {})
    for kind in ("sound_effects", "particle_effects"):
        if not f.look[kind]:
            del f.look[kind]
    f.scripts["should_update_effects_offscreen"] = "1.0"


def control(f, label, states, start="ruhe"):
    """Eine Steuerung mehr: Zustände mit Klängen, Teilchen und Bewegungen."""
    key = f"controller.animation.kaw.{f.name}.{label}"
    f.files.setdefault("states", {"format_version": "1.10.0", "animation_controllers": {}})["animation_controllers"][key] = {"initial_state": start, "states": states}
    f.look.setdefault("animations", {})[f"c_{label}"] = key
    animate = f.scripts.setdefault("animate", [])
    if f"c_{label}" not in animate:
        animate.append(f"c_{label}")


def once(f, label, when, sound):
    """Ein Klang jedes Mal, wenn `when` eintritt."""
    control(f, label, {"ruhe": {"transitions": [{"an": when}]}, "an": {"sound_effects": [{"effect": sound}], "transitions": [{"ruhe": f"!({when})"}]}})


def steady(f, label, when, *found):
    """Teilchen, solange `when` gilt: (Kürzel, Stelle) …"""
    control(f, label, {"ruhe": {"transitions": [{"an": when}]}, "an": {"particle_effects": [{"effect": e, **({"locator": at} if at else {})} for e, at in found], "transitions": [{"ruhe": f"!({when})"}]}})


def sounding(f, move, sound, at="0.0", particle=None):
    """Hängt einen Klang (und Teilchen) an eine vorhandene Bewegung."""
    key = f.look.get("animations", {}).get(move)
    if key in f.animations:
        f.animations[key].setdefault("sound_effects", {})[at] = {"effect": sound}
        if particle:
            f.animations[key].setdefault("particle_effects", {})[at] = particle


def spot(f, bone, **points):
    """Stellen an einem Knochen, an denen Teilchen entstehen."""
    for model in f.models:
        for b in model["bones"]:
            if b["name"] == bone:
                b.setdefault("locators", {}).update({name: rig.vec(*at) for name, at in points.items()})


def eased(f, name, target, rate):
    """`variable.<name>` läuft weich auf `target` zu."""
    f.start(f"variable.{name} = 0;")
    f.before(f"variable.{name} = variable.{name} + (({target}) - variable.{name}) * math.min(1, query.delta_time * {rate});")


def main(f):
    return f.controllers[f"controller.render.kaw.{f.name}"]


# ------------------------------------------------------------------------------------------------ Schichten


def creeper(f):
    """Bevor er zerspringt, blitzt er im Takt weiß auf; vom Blitz getroffen, wabert eine blaue Hülle um ihn."""
    # CreeperRenderer.getWhiteOverlayProgress: jedes zweite Zehntel der Lunte, mindestens halb hell; OverlayTexture macht daraus drei Viertel Deckkraft
    f.before("variable.blitz = math.mod(math.floor(query.swell_amount * 10), 2) ? math.clamp(query.swell_amount, 0.5, 1) * 0.75 : 0;")
    main(f)["overlay_color"] = {**{c: "variable.blitz > 0 ? 1.0 : this" for c in "rgb"}, "a": "variable.blitz > 0 ? variable.blitz : this"}
    f.look["materials"]["ladung"] = "charged_creeper"
    f.look["geometry"]["ladung"] = f.add_model("geometry.kaw.creeper_ladung", inflated(f.model(), 1.6), (64, 32))
    f.layer("ladung", "textures/entity/creeper/creeper_armor", geometry="ladung", material="ladung", when="query.is_powered",
            overlay_color={"r": 1.0, "g": 1.0, "b": 1.0, "a": 1.0}, uv_anim={"offset": ["query.life_time * 0.2", "query.life_time * 0.2"], "scale": [1, 1]}, light_color_multiplier=0.5, ignore_lighting=True)


def wither(f):
    """Bei halber Kraft hüllt ihn der Seelenschild ein (AschenkoenigRenderer.ShieldLayer): Schlieren wandern über eine knapp größere Hülle."""
    picture = f.ctx.copy_texture("entity/wither/seelenschild", "entity/wither_schild")
    size = f.model()["description"]
    f.look["materials"]["schild"] = "wither_boss_armor"
    f.look["geometry"]["schild"] = f.add_model("geometry.kaw.wither_schild", inflated(f.model(), 0.5), (size["texture_width"], size["texture_height"]))
    f.layer("schild", picture, geometry="schild", material="schild", when="query.is_shield_powered",
            uv_anim={"offset": ["math.cos(query.life_time * 22.92) * 3", "query.life_time * 0.2"], "scale": [1, 1]}, ignore_lighting=True)


def collar(f, material, when):
    """Das Halsband in seiner Farbe: Im Bild ist es weiß gemalt, gefärbt wird es wie in Java erst beim Zeichnen. Der Stoff von Minecraft tut dasselbe, wo das Bild deckt."""
    base, bands = f.model(), {name for name in when}
    size = base["description"]["texture_width"], base["description"]["texture_height"]
    band = [b if b["name"] in bands else {k: v for k, v in b.items() if k != "cubes"} for b in copy.deepcopy(base["bones"])]
    f.look["geometry"]["halsband"] = f.add_model(f"geometry.kaw.{f.name}_halsband", band, size)
    for bone in base["bones"]:                                   # (der Leib trägt keins mehr)
        if bone["name"] in bands:
            bone.pop("cubes", None)
    rule = main(f)
    rule["part_visibility"] = [part for part in rule.get("part_visibility", []) if next(iter(part)) not in bands]
    if rule["part_visibility"] in ([], [{"*": True}]):
        del rule["part_visibility"]
    f.look["materials"]["halsband"] = material
    key = f"controller.render.kaw.{f.name}.halsband"
    f.controllers[key] = {"geometry": "Geometry.halsband", "materials": [{"*": "Material.halsband"}], "textures": rule["textures"], **({"arrays": rule["arrays"]} if "arrays" in rule else {}),
                          **({"part_visibility": [{"*": True}] + [{name: condition} for name, condition in when.items()]} if len(when) > 1 else {})}
    f.look["render_controllers"].append({key: "query.is_tamed"})


def wolf(f):
    """Halsband, Rüstung samt Rissen, der Schwanz, der sagt, wie es ihm geht, und das Fell, das er sich trocken schüttelt."""
    collar(f, "wolf", {"collar": "1"})
    # Die Rüstung hat die Form des Wolfs von Minecraft (WolfArmorLayer); ihr Bild ist in Bedrock doppelt so hoch wie in Java, der obere Teil ist derselbe
    shot = f.ctx.drawings["wolf"]
    worn = next(n for n in shot["drawings"][shot["looks"]["extra"]["body:minecraft:wolf_armor"]] if n.get("type") == "armor_cutout_no_cull")
    geo, _ = rig.geometry("x", shot["models"][worn["m"]]["geometry"], (64, 32))
    f.look["geometry"]["ruestung"] = f.add_model("geometry.kaw.wolf_ruestung", geo["minecraft:geometry"][0]["bones"], (64, 64))
    wears = "query.is_item_name_any('slot.armor.body', 'minecraft:wolf_armor')"
    f.look["materials"].update(ruestung="entity_alphatest", risse="entity_alphablend")
    f.layer("ruestung", "textures/entity/wolf/wolf_armor", geometry="ruestung", material="ruestung", when=wears)
    # Sie hält 64 Treffer: Risse ab einem Zwanzigstel, knapp einem und gut zwei Dritteln (Crackiness.WOLF_ARMOR)
    f.before("variable.schaden = query.armor_damage_slot(4) / 64;")
    f.layer("risse", [f"textures/entity/wolf/wolf_armor_cracked_{level}" for level in ("low", "medium", "high")], geometry="ruestung", material="risse",
            index="variable.schaden > 0.68 ? 2 : (variable.schaden > 0.31 ? 1 : 0)", when=f"{wears} && variable.schaden > 0.05")
    # Der Schwanz (Wolf.getTailAngle, von 36 Grad der Ruhe aus): zornig steif nach hinten, zahm und munter hoch erhoben; mit jeder Wunde sinkt er
    f.stop("tail_angle")
    for kind in ("initialize", "pre_animation"):
        f.scripts[kind] = [line for line in f.scripts.get(kind, []) if "p_tail_angle" not in line]
    eased(f, "schwanz", "query.is_angry ? 52.2 : (query.is_tamed ? 63 - 72 * (1 - query.health / math.max(query.max_health, 1)) : 0)", 6)
    f.play("schwanz", {"tail": {"rotation": ["variable.schwanz", 0, 0]}})
    # Er schüttelt sich: eine Welle vom Kopf bis zur Schwanzspitze (WolfRenderState.getBodyRollAngle)
    f.stop("shake_anim")
    for kind in ("initialize", "pre_animation"):
        f.scripts[kind] = [line for line in f.scripts.get(kind, []) if "p_shake_anim" not in line]
    roll = lambda late: f"math.sin(math.clamp((query.shake_angle - {late}) / 1.8, 0, 1) * 180) * math.sin(math.clamp((query.shake_angle - {late}) / 1.8, 0, 1) * 1980) * 27"  # noqa: E731
    f.play("schuettelt", {bone: {"rotation": [0, 0, roll(late)]} for bone, late in (("real_head", 0), ("upper_body", 0.08), ("body", 0.16), ("real_tail", 0.2))}, when="query.is_shaking_wetness")


def cat(f):
    collar(f, "cat", {"collar": "variable.look != 5", "collar_fluffy": "variable.look == 5"})


def wildcat(f):
    """Die Wildkatze fasst Vertrauen, gehört aber niemandem: In Java trägt sie kein Halsband."""
    for model in f.models:
        for bone in model["bones"]:
            if bone["name"].startswith("collar"):
                bone.pop("cubes", None)


def sheep(f):
    """Ein Schaf namens „jeb_“ schillert in allen Farben (FarmSheepWoolLayer): alle 25 Ticks die nächste."""
    text = main(f)["textures"][0]
    f.before("variable.wolle = query.get_name == 'jeb_' ? math.mod(math.floor(query.life_time * 0.8), 16) : query.property('kingdomsatwar:wool');")
    main(f)["textures"] = [text.replace("query.property('kingdomsatwar:wool')", "variable.wolle")]


def leather(f):
    """Lederharnisch: Das Bild von Minecraft ist farblos, die Farbe (ungefärbt: braun) kommt vom Gegenstand. Seine Riemen sind darin fast durchsichtig; darum ein Stoff, der auch sie zeichnet."""
    plate = f.controllers.get(f"controller.render.kaw.{f.name}.panzer")
    if plate:
        f.look["materials"]["leder"] = "entity_emissive_alpha"
        plate["materials"] = [{"*": "query.armor_texture_slot(4) == 1 ? Material.leder : Material.panzer"}]
        plate["color"] = {**{c: f"query.armor_texture_slot(4) == 1 ? query.armor_color_slot(4, {i}) : 1" for i, c in enumerate("rgb")}, "a": 1.0}


def horse(f):
    """Ab und zu schlägt es mit dem Schweif (AbstractHorse.moveTail: im Mittel alle zehn Sekunden, acht Ticks lang)."""
    leather(f)
    f.start("variable.schweif = math.random(0, 10);")
    f.play("schweif", {"tail": {"rotation": [0, f"57.3 * math.cos(query.life_time * {0.7 * TICKS:.1f})", 0]}}, when="math.mod(query.life_time + variable.schweif, 10) < 0.4")


HARNESSES = ("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black")


def ghast(f):
    """Das Geschirr in seiner Farbe (CloudJellyRenderer); die Brille sitzt oben auf dem Kopf und kommt vor die Augen, sobald jemand aufsitzt."""
    shot = f.ctx.drawings["happy_ghast"]
    worn = next(n for n in shot["drawings"][shot["looks"]["extra"]["body:minecraft:white_harness"]] if n.get("type") == "armor_cutout_no_cull")
    geo, _ = rig.geometry("x", shot["models"][worn["m"]]["geometry"], (64, 64))
    bones = geo["minecraft:geometry"][0]["bones"]
    root, body = (next(b for b in f.model()["bones"] if b["name"] == name)["pivot"] for name in ("root", "body"))
    # (die Aufzeichnung legt die Lage in den Leib; das Geschirr rückt um dasselbe Stück mit)
    lift = [a - b for a, b in zip(root, next(b for b in bones if b["name"] == "root")["pivot"])]
    for bone in bones:
        bone["pivot"] = rig.vec(*(a + b for a, b in zip(bone["pivot"], lift)))
        for cube in bone.get("cubes", ()):
            cube["origin"] = rig.vec(*(a + b for a, b in zip(cube["origin"], lift)))
    f.look["geometry"]["geschirr"] = f.add_model("geometry.kaw.happy_ghast_geschirr", bones, (64, 64))
    f.look["materials"]["geschirr"] = "entity_alphatest"
    f.before("variable.geschirr = query.equipment_count > 0 ? " + "".join(f"(query.is_item_name_any('slot.armor.body', 'minecraft:{color}_harness') ? {i} : " for i, color in enumerate(HARNESSES, 1)) + "0" + ")" * len(HARNESSES) + " : 0;")
    f.layer("geschirr", [f"textures/entity/harness/harness_{color}" for color in HARNESSES], geometry="geschirr", material="geschirr", index="variable.geschirr - 1", when="variable.geschirr > 0")
    eased(f, "brille", "query.has_rider ? 0 : 1", 8)
    f.play("brille", {"goggles": {"rotation": ["-45 * variable.brille", 0, 0], "position": [0, "5 * variable.brille", 0]}}, when="variable.geschirr > 0")


# ------------------------------------------------------------------------------------------------ Bewegungen, die an etwas hängen, das die Aufzeichnung nicht schaltet


def absolute(x=None, y=None, z=None):
    """Eine Drehung an die Stelle dessen, was davor galt."""
    return {"rotation": [0 if a is None else f"{a} - this" for a in (x, y, z)]}


def enderman(f):
    """Trägt er einen Block, hält er beide Arme davor (den Block zeichnet das Spiel); im Zorn zittert er am ganzen Leib."""
    f.play("traegt", {"rightArm": absolute(-28.65, 0, 2.86), "leftArm": absolute(-28.65, 0, -2.86)}, when="query.is_carrying_block")
    f.play("zittert", {"root": {"position": ["math.random(-0.4, 0.4)", 0, "math.random(-0.4, 0.4)"]}}, when="query.is_angry")


def rider(f):
    """Aufgesessen – auf Spinne, Huhn, Knochenpferd, Dürrkamel: die Beine nach vorn und gespreizt (HumanoidModel, `isPassenger`). Bisher standen sie auf dem Rücken des Reittiers."""
    f.play("reitet", {"rightLeg": absolute(-81, 18, 4.5), "leftLeg": absolute(-81, -18, -4.5)}, when="query.is_riding")


def vex(f):
    """Stößt er herab, reißt er das Schwert hoch (VexModel.setArmsCharging; die Aufzeichnung zeigt es mit leeren Händen)."""
    bright_hands(f)
    f.play("schwert", {"rightArm": absolute(210, 15, "-63 - 5.73 * math.cos(query.life_time * 110)"), "leftArm": absolute(0, 0, 0)}, when="query.is_charging && query.is_item_equipped")


def fox(f):
    """Verfehlt er die Maus, steckt er kopfüber im Schnee. Und was er aufhebt, trägt er sichtbar im Maul (WildFoxHeldItemLayer): Das Spiel hängt es an den Knochen `held_item`."""
    f.play("steckt", _lean("(60)"), when="query.is_stunned")
    for model in f.models:
        if any(b["name"] == "head" for b in model["bones"]):
            model["bones"] = [b for b in model["bones"] if b["name"] != "held_item"] + [{"name": "held_item", "parent": "head", "pivot": [-2, 2.8, -12]}]


def gull(f):
    """Der gestohlene Fisch hängt der Sturmmöwe quer im Schnabel (StormGullRenderer.CarryLayer). Das Script gibt ihn ihr in die Hand – aber ihre Gestalt hatte keine, zu sehen war nichts."""
    for model in f.models:
        if any(b["name"] == "head" for b in model["bones"]):
            # (beide Hände: Ohne den zweiten Knochen läge etwas in der Linken zwischen ihren Füßen)
            model["bones"] = [b for b in model["bones"] if b["name"] not in ("rightItem", "leftItem")] + [{"name": n, "parent": "head", "pivot": [0, 9.8, -6.3]} for n in ("rightItem", "leftItem")]
    f.look["enable_attachables"] = True
    f.play("fang", {"rightItem": {"scale": 0.6}}, when="query.is_item_equipped")


def undead(f):
    """Ertrunkene reiten und schwimmen."""
    rider(f)
    drowned(f)


def tusker(f):
    """Keiler stoßen von unten zu (HoglinModel): Der Kopf fährt in zehn Ticks von 50 Grad hinauf auf minus 20 und zurück."""
    f.play("stoss", {"head": {"rotation": ["-70 * (1 - math.abs(1 - 2 * variable.attack_time))", 0, 0]}}, when="variable.attack_time > 0")


def parrot(f):
    """Sitzen und tanzen (ParrotModel): Die Aufzeichnung hat beides, aber hinter einer Aufzählung statt einem Schalter."""
    moves = f.ctx.models["parrot"]["animations"]
    kinds = moves["enum:pose"]["_values"]
    series = {k: v for k, v in moves["enum:pose"].items() if k != "_values"}
    bones = {f.look and {"left_leg": "leftLeg", "right_leg": "rightLeg"}.get(b, b): c for b, c in rig.pose(series, moves["idle"], kinds.index("SITTING"), len(kinds)).items()}
    eased(f, "sitzt", "query.is_sitting", 8)
    f.play("sitzt", bones, weight="variable.sitzt")
    sway, bob = f"math.cos(query.life_time * {TICKS:.1f})", f"-math.sin(query.life_time * {TICKS:.1f})"
    party = {part: {"position": [sway, bob, 0]} for part in ("body", "left_wing", "right_wing", "tail")}
    party["head"] = {"position": [sway, bob, 0], "rotation": ["0 - this", "0 - this", f"{22.92:.2f} * {bob[1:]}"]}
    party.update(leftLeg={"rotation": [0, 0, -20]}, rightLeg={"rotation": [0, 0, 20]})
    f.play("tanzt", party, when="query.is_dancing")


def magma(f):
    """Beim Sprung ziehen sich die Scheiben auseinander, und man sieht die Glut darin (LavaSlimeModel)."""
    f.play("dehnt", {f"cube{i}": {"position": [0, f"math.max(variable.druck, 0) * {1.7 * (4 - i):.1f}", 0]} for i in range(8) if i != 4})


def panda(f):
    """Fressen, erschrecken, niesen (PandaModel). Die ersten beiden nur im Sitzen."""
    chew = f"math.sin(query.life_time * {0.6 * TICKS:.1f})"
    f.play("frisst", {"head": {"rotation": [f"11.46 * {chew}", 0, 0]}, "right_front_leg": {"rotation": [f"-22.9 - 11.46 * {chew}", 0, 0]}, "left_front_leg": {"rotation": [f"-22.9 - 11.46 * {chew}", 0, 0]}},
           weight="variable.p_sit * query.is_eating")
    f.play("schreck", {"head": {"rotation": [34.4, 0, 0]}, "right_front_leg": {"rotation": [-51.6, 0, 0]}, "left_front_leg": {"rotation": [-51.6, 0, 0]}}, weight="variable.p_sit * query.is_scared")
    f.play("niest", {"head": {"rotation": ["query.sneeze_counter < 15 ? -45 * query.sneeze_counter / 14 : (query.sneeze_counter < 20 ? -45 + 9 * (query.sneeze_counter - 15) : 0)", 0, 0]}},
           when="query.sneeze_counter > 0")


def axolotl(f):
    """Schwimmen und kriechen (AxolotlModel): Beides hängt daran, dass er sich bewegt, und das schaltete die Aufzeichnung nicht – er glitt starr dahin."""
    eased(f, "zug", "query.is_moving || query.modified_move_speed > 0.02", 4)
    still = "(1 - variable.zug)"
    # Im Stand schwebt er (aufgezeichnet als „in_water“) oder liegt still („on_ground“); wer sich bewegt, tut das nicht
    f.scripts["animate"] = [{k: f"{w} * {still}" for k, w in e.items()} if isinstance(e, dict) and next(iter(e)) in ("in_water", "on_ground") else e for e in f.scripts["animate"]]
    s, c, tail = (f"math.{fn}(query.life_time * {pace * TICKS:.1f})" for fn, pace in (("sin", 0.33), ("cos", 0.33), ("cos", 0.297)))
    gill = f"(17.19 * {s} + 51.57)"
    f.play("schwimmt", {"body": {"rotation": [f"query.target_x_rotation + 7.45 * {s}", 0, 0], "position": [0, f"0.45 * {c}", 0]}, "head": {"rotation": [f"-13.41 * {s}", 0, 0]},
                        "top_gills": {"rotation": [f"-28.65 * {s} - 45.84", 0, 0]}, "left_gills": {"rotation": [0, gill, 0]}, "right_gills": {"rotation": [0, f"-{gill}", 0]},
                        "tail": {"rotation": [0, f"17.19 * {tail}", 0]}, "left_hind_leg": {"rotation": [108, f"-22.92 * {s}", 90]}, "right_hind_leg": {"rotation": [108, f"22.92 * {s}", -90]},
                        "left_front_leg": {"rotation": [108, f"5.73 - 11.46 * {c}", 90]}, "right_front_leg": {"rotation": [108, f"11.46 * {c} - 5.73", -90]}},
           weight="math.min(variable.zug, variable.p_in_water)")
    c, s = (f"math.{fn}(query.life_time * {0.11 * TICKS:.1f})" for fn in ("cos", "sin"))
    step, reach, gill = f"11.46 * ({c} * {c} - 2 * {c})", f"40.11 * {c}", f"(34.38 - 4.58 * ({c} * {c} + 2 * {s}))"
    f.play("kriecht", {"head": {"rotation": [0, f"5.16 * {c}", 0]}, "tail": {"rotation": [0, f"5.16 * {c}", 0]}, "top_gills": {"rotation": [gill, 0, 0]},
                       "left_gills": {"rotation": [0, f"-{gill}", 0]}, "right_gills": {"rotation": [0, gill, 0]}, "left_hind_leg": {"rotation": [54, f"85.94 - {step}", -5.73]},
                       "right_hind_leg": {"rotation": [54, f"-57.3 - {step}", 0]}, "left_front_leg": {"rotation": [63, f"90 - {reach}", 0]}, "right_front_leg": {"rotation": [63, f"-90 - {reach}", 0]}},
           weight="math.min(variable.zug, variable.p_on_ground) * (1 - variable.p_in_water)")


def drowned(f):
    """Im Wasser streckt er die Arme nach vorn oben und schlägt mit den Beinen (RevenantModel.setupSwimAnimation); mit dem Dreizack holt er über die Schulter aus."""
    eased(f, "schwimmt", "query.is_in_water && !query.is_on_ground && query.is_moving", 4)
    beat = f"math.sin(query.life_time * {0.1 * TICKS:.1f})"
    swim = {"rightArm": {"rotation": [f"-144 + 20.05 * {beat} - this", 0, "-8.6 - this"]}, "leftArm": {"rotation": [f"-144 - 20.05 * {beat} - this", 0, "8.6 - this"]},
            "leftLeg": {"rotation": [f"-31.5 * {beat} - this", 0, 0]}, "rightLeg": {"rotation": [f"31.5 * {beat} - this", 0, 0]}, "head": {"rotation": ["0 - this", 0, 0]}}
    f.play("schwimmt", swim, weight="variable.schwimmt")
    armed = "query.has_target && query.is_item_name_any('slot.weapon.mainhand', 'minecraft:trident') && variable.attack_time <= 0"
    eased(f, "ausgeholt", armed, 6)
    f.play("dreizack", {"rightArm": {"rotation": ["-180 - this", "0 - this", "0 - this"]}}, weight="variable.ausgeholt")


# ------------------------------------------------------------------------------------------------ Klänge und Teilchen


def warden(f):
    """Auftauchen, wittern, brüllen, graben: Das Spiel lässt all das vom Gerät spielen, zusammen mit der Bewegung."""
    effects(f, {name: f"mob.warden.{name}" for name in ("emerge", "sniff", "dig", "roar", "clicking")}, {"krumen": "minecraft:warden_dig"})
    crumbs = {"effect": "krumen", "pre_effect_script": GROUND.format("dig")}
    sounding(f, "emerge", "emerge", particle=crumbs)
    sounding(f, "digging", "dig", particle=crumbs)
    sounding(f, "sniff", "sniff")
    sounding(f, "roar", "roar", "1.25")
    once(f, "lauscht", "query.time_since_last_vibration_detection >= 0 && query.time_since_last_vibration_detection < 0.5", "clicking")


def breeze(f):
    """Er saust: ein stetes Wirbeln, am Boden stiebt es; Klänge beim Losfahren, Luftholen und Springen."""
    effects(f, {name: f"mob.breeze.{name}" for name in ("charge", "inhale", "slide", "whirl")}, {"staub": "minecraft:breeze_ground_particle"})
    f.play("wirbelt", None, animation_length=1.5, sound_effects={"0.0": {"effect": "whirl"}})
    dust = "variable.ground_particle_amount = {}; variable.ground_particle_initial_speed = math.random({}, {}); " + GROUND.format("ground")
    f.play("stiebt", None, when="query.is_on_ground && query.modified_move_speed < 0.1", animation_length=0.1, particle_effects={"0.0": {"effect": "staub", "pre_effect_script": dust.format(1, 2, 3)}})
    f.play("stiebt_mehr", None, when="query.is_on_ground && query.modified_move_speed >= 0.1", animation_length=0.1, particle_effects={"0.0": {"effect": "staub", "pre_effect_script": dust.format(5, 3, 4)}})
    once(f, "faehrt", "query.modified_move_speed > 0.1 && query.is_on_ground", "slide")
    once(f, "holt_luft", "query.facing_target_to_range_attack", "inhale")
    once(f, "springt", "query.is_jump_goal_jumping", "charge")


def armadillo(f):
    """Rollt sich ein, lugt hervor, rollt sich wieder auf."""
    effects(f, {"rollt": "mob.armadillo.roll", "liegt": "mob.armadillo.land", "lugt": "mob.armadillo.peek", "oeffnet": "mob.armadillo.unroll_start", "steht": "mob.armadillo.unroll_finish"})
    state = lambda name: f"query.property('minecraft:armadillo_state') == '{name}'"  # noqa: E731
    f.play("rollt", None, when="0", animation_length=0.6, sound_effects={"0.0": {"effect": "rollt"}, "0.475": {"effect": "liegt"}})
    f.animations[f"animation.kaw.{f.name}.rollt"]["loop"] = "hold_on_last_frame"
    away = [{"oeffnet": state("rolled_up_unrolling")}, {"steht": state("unrolled")}]
    control(f, "panzer", {
        # (wer beim Laden schon eingerollt daliegt, hat das nicht eben erst getan)
        "ruhe": {"transitions": [{"zu": "variable.rolled && query.life_time < 1"}, {"rollt": "variable.rolled"}]},
        "rollt": {"animations": ["rollt"], "transitions": [{"lugt": state("rolled_up_peeking")}, *away]},
        "zu": {"transitions": [{"lugt": state("rolled_up_peeking")}, *away]},
        "lugt": {"sound_effects": [{"effect": "lugt"}], "transitions": [{"zu": f"{state('rolled_up')} || {state('rolled_up_relaxing')}"}, *away]},
        "oeffnet": {"sound_effects": [{"effect": "oeffnet"}], "transitions": [{"steht": state("unrolled")}, {"zu": f"!{state('rolled_up_unrolling')}"}]},
        "steht": {"sound_effects": [{"effect": "steht"}], "transitions": [{"ruhe": "1"}]}})


def camel(f):
    """Es brummt, wenn es sich setzt, aufsteht oder losprescht."""
    effects(f, {"setzt": f"mob.{f.name}.sit", "erhebt": f"mob.{f.name}.stand", "prescht": f"mob.{f.name}.dash"})
    control(f, "laeger", {"ruhe": {"transitions": [{"liegt": "query.is_sitting && query.life_time < 1"}, {"setzt": "query.is_sitting"}]},
                          "setzt": {"sound_effects": [{"effect": "setzt"}], "transitions": [{"erhebt": "!query.is_sitting"}]}, "liegt": {"transitions": [{"erhebt": "!query.is_sitting"}]},
                          "erhebt": {"sound_effects": [{"effect": "erhebt"}], "transitions": [{"setzt": "query.is_sitting"}]}})
    once(f, "prescht", "query.has_dash_cooldown && !query.is_on_ground && !query.is_in_water && !query.is_riding", "prescht")


def creaking(f):
    """Er knarzt, wenn ihn ein Hieb nur schwanken lässt, und zuckt laut, wenn sein Herz zerbricht."""
    effects(f, {"schwankt": "mob.creaking.sway", "zuckt": "mob.creaking.twitch"})
    once(f, "schwankt", "query.property('minecraft:creaking_swaying_ticks') > 0", "schwankt")
    once(f, "zuckt", "query.property('minecraft:creaking_state') == 'twitching'", "zuckt")


def sniffer(f):
    effects(f, {name: f"mob.sniffer.{name}" for name in ("drop_seed", "sniffsniff", "searching", "long_sniff", "digging", "stand_up", "happy")})
    walks = "query.modified_move_speed > 0.005 && !query.is_searching && !query.is_digging && !query.timer_flag_1 && !query.timer_flag_2"
    f.play("schnieft", None, when=walks, animation_length=8, sound_effects={"0.0": {"effect": "sniffsniff"}})
    f.play("sucht", None, when="query.is_searching", animation_length=2, sound_effects={"0.0": {"effect": "searching"}, "1.0": {"effect": "searching"}})
    sounding(f, "digging", "digging")
    sounding(f, "digging", "drop_seed", "6.0")
    for label, flag, sound in (("wittert", 1, "long_sniff"), ("erhebt", 2, "stand_up"), ("freut", 3, "happy")):
        once(f, label, f"query.timer_flag_{flag}", sound)


def nautilus(f):
    effects(f, {"prescht": f"mob.{f.name}.dash"}, {"blasen": "minecraft:nautilus_bubbles_particle"})
    spot(f, "body", hinten=(0, 6, 15))
    once(f, "prescht", "query.has_dash_cooldown && query.is_in_water", "prescht")
    steady(f, "blasen", "query.is_in_water", ("blasen", "hinten"))


def dolphin(f):
    effects(f, None, {"kielwasser": "minecraft:dolphin_move_particle"})
    spot(f, "tail_fin", hinten=(0, 5, 18))
    steady(f, "kielwasser", "query.is_in_water", ("kielwasser", "hinten"))


def phantom(f):
    """Staubfahnen an beiden Schwingenspitzen."""
    effects(f, None, {"staub": "minecraft:phantom_trail_particle"})
    for side, sign in (("left", 1), ("right", -1)):
        tip = next(b for b in f.model()["bones"] if b["name"] == f"{side}_wing_tip")
        ends = [c["origin"][0] + (c["size"][0] if sign > 0 else 0) for c in tip["cubes"]]
        spot(f, f"{side}_wing_tip", **{f"spitze_{side}": (max(ends) if sign > 0 else min(ends), tip["pivot"][1], tip["pivot"][2] + 4)})
    steady(f, "staub", "query.is_alive", ("staub", "spitze_left"), ("staub", "spitze_right"))


def bee(f):
    """Nach dem Sammeln tropft Nektar. Beim Stich wirft sie sich herum, den Stachel voran (BeeModel: `rollAmount`) – und hat ihn danach nicht mehr."""
    effects(f, None, {"nektar": "minecraft:nectar_drip_particle"})
    spot(f, "body", bauch=(0, 2, 2))
    steady(f, "nektar", "query.property('minecraft:has_nectar')", ("nektar", "bauch"))
    f.play("sticht", {"bone": {"rotation": ["-175 * math.sin(variable.attack_time * 180)", 0, 0]}}, when="variable.attack_time > 0")
    f.play("stachel", {"stinger": {"scale": 0}}, when="query.mark_variant == 1")


def guardian(f):
    """Den Strahl zeichnet das Spiel selbst, das Bild dafür holt es sich unter dem Namen „beam“ – bei uns gab es ihn nicht, und der Wächter schoss unsichtbar. Das Auge sucht den, den er
    ansieht (aufgezeichnet war ein einziger Augenblick: Er schielte). Und der Fluch des Uralten zeigt ihn durchscheinend („ghost“)."""
    f.look["textures"]["beam"] = "textures/entity/guardian_beam"
    f.look["materials"]["ghost"] = "guardian_ghost"
    f.look["geometry"]["ghost"] = f.look["geometry"]["default"]
    main(f)["materials"] = [{"*": "query.is_ghost ? Material.ghost : Material.default"}]
    # Auch der Schwanz stand krumm und still. Er schlägt immer, beim Schwimmen viermal so schnell, an Land panisch (Guardian.aiStep: 0,125 / 0,5 / 2 Bogenmaß je Tick)
    tail = {f"tail{i}": f"{9 * (i + 1)} * math.sin(variable.schlag)" for i in range(3)}
    for name, key in f.look["animations"].items():
        if name in ("idle", "spikes"):
            for part in ("eye", *tail):
                f.animations[key]["bones"].pop(part, None)
    f.start("variable.eile = 0.125;")
    f.start("variable.schlag = 0;")
    f.before("variable.eile = query.is_in_water ? variable.eile + ((query.is_moving ? 0.5 : 0.125) - variable.eile) * math.min(1, query.delta_time * 4) : 2;")
    f.before(f"variable.schlag = math.mod(variable.schlag + query.delta_time * {rig.rnd(TICKS)} * variable.eile, 360);")
    f.play("schwanz", {part: {"rotation": [0, turn, 0]} for part, turn in tail.items()})
    f.play("blickt", {"eye": {"position": ["query.eye_target_x_rotation", "query.eye_target_y_rotation", 0]}})


def squid(f):
    """Tintenfische schwimmen in Stößen: Die Fangarme spreizen sich und schlagen zusammen, und der Leib dreht sich dabei um sich selbst (Squid.aiStep). Bei uns standen die Arme beim
    Schwimmen starr ab. Winkel und Drehung gibt das Spiel vor, wie den eigenen Tintenfischen auch."""
    f.stop("tentacle_angle")
    for part in ("pre_animation", "initialize"):
        f.scripts[part] = [line for line in f.scripts.get(part, []) if "p_tentacle_angle" not in line]
        if not f.scripts[part]:
            del f.scripts[part]
    arms = [b["name"] for b in f.model()["bones"] if b["name"].startswith("tentacle")]
    f.play("stoss", {**{arm: {"rotation": ["variable.squid.tentacle_angle", 0, 0]} for arm in arms}, "root": {"rotation": [0, "variable.squid.swim_rotation", 0]}})


def blaze(f):
    """Ehe sie schießt, steht die Lohe in Flammen (Blaze.isOnFire: geladen) – daran sieht man es kommen."""
    effects(f, None, {"flammen": "minecraft:mobflame_emitter"})
    steady(f, "lodert", "query.is_charged", ("flammen", None))


def bright_hands(f):
    """Wichtel und Plagegeist leuchten im Dunkeln, und was sie halten, mit ihnen."""
    f.look["held_item_ignores_lighting"] = True


def cube(f):
    """Was der Schwefelwürfel verschluckt, sieht man in ihm: der Block statt des Kerns, und so lange federt er nicht (BrimstoneCubeRenderer). Mit TNT im Bauch blitzt er im Takt weiß auf und
    schwillt kurz vor dem Knall an (TntRenderer)."""
    f.look["held_item_scale"] = 2.67                      # (in einer Hand ist ein Block nur drei Achtel so groß wie am Boden)
    shell, core = f.model(), f.model("_s1")
    shell["bones"] = [b for b in shell["bones"] if b["name"] != "rightItem"] + [{"name": "rightItem", "pivot": [4, 10.289, -4], "rotation": [-20, 135, 0]}]
    # (TNT zeichnet das Spiel nicht als Block, sondern mit einem Bild auf dem Kern; dessen Blatt ist 128 Punkte hoch und beginnt eine Zeile früher als unseres)
    packed = copy.deepcopy(core["bones"])
    for bone in packed:
        for box in bone.get("cubes", ()):
            box["uv"] = [0, 36]
    f.look["geometry"]["tnt"] = f.add_model("geometry.kaw.sulfur_cube_tnt", packed, (128, 128), like=core)
    f.scripts["hide_held_items"] = "variable.tnt"
    f.before("variable.voll = query.property('minecraft:sulfur_cube_archetype') != 'none';")
    f.before("variable.tnt = query.is_item_name_any('slot.weapon.mainhand', 'minecraft:tnt');")
    f.before("variable.blitz = query.fuse_time >= 0 && math.mod(math.floor(query.fuse_time / 5), 2) == 0;")
    f.before("variable.sprung = variable.voll ? 1 : variable.sprung;")
    f.before("variable.schwillt = query.fuse_time >= 0 ? 1 + 0.3 * math.pow(math.clamp(1 - query.fuse_time / 10, 0, 1), 4) : 1;")
    for axis in "XYZ":
        rule = f.scripts[f"scale{axis}"]
        if "schwillt" not in rule:
            f.scripts[f"scale{axis}"] = f"({rule}) * variable.schwillt"
    f.look["materials"]["tnt"] = CUTOUT
    f.layer("tnt", "textures/entity/sulfur_cube/sulfur_cube_tnt", geometry="tnt", material="tnt", when="variable.tnt",
            overlay_color={**{c: "variable.blitz ? 1.0 : this" for c in "rgb"}, "a": "variable.blitz ? 0.75 : this"})
    # Von innen nach außen: erst das TNT, dann der Kern (nur, wenn er leer ist), zuletzt die durchscheinende Hülle
    inner, plain = "controller.render.kaw.sulfur_cube.s1", [entry for entry in f.look["render_controllers"] if isinstance(entry, str)]
    f.look["render_controllers"] = [{"controller.render.kaw.sulfur_cube.tnt": "variable.tnt"}, *({entry: "!variable.voll"} if entry == inner else entry for entry in plain)]


def evoker(f):
    """Solange er zaubert, sprühen Funken in der Farbe des Zaubers aus beiden Händen."""
    effects(f, None, {"funken": "minecraft:evoker_spell"})
    spot(f, "rightArm", hand_rechts=(-6, 12, 0))
    spot(f, "leftArm", hand_links=(6, 12, 0))
    steady(f, "funken", "query.is_casting", ("funken", "hand_rechts"), ("funken", "hand_links"))


def ravager(f):
    effects(f, None, {"sterne": "minecraft:stunned_emitter"})
    spot(f, "head", stirn=(0, 34, -16))
    steady(f, "benommen", "query.is_stunned", ("sterne", "stirn"))


#: Wesen -> was es zurückbekommt
GIVEN = {"creeper": creeper, "wither": wither, "wolf": wolf, "cat": cat, "happy_ghast": ghast, "enderman": enderman, "hoglin": tusker, "zoglin": tusker, "parrot": parrot, "magma_cube": magma, "panda": panda,
         "axolotl": axolotl, "drowned": undead, "warden": warden, "breeze": breeze, "armadillo": armadillo, "camel": camel, "camel_husk": camel, "creaking": creaking, "sniffer": sniffer,
         "nautilus": nautilus, "zombie_nautilus": nautilus, "dolphin": dolphin, "phantom": phantom, "bee": bee, "evoker": evoker, "ravager": ravager, "wildcat": wildcat, "sheep": sheep,
         "vex": vex, "fox": fox, "guardian": guardian, "elder_guardian": guardian, "blaze": blaze, "allay": bright_hands, "sulfur_cube": cube,
         "squid": squid, "glow_squid": squid, "storm_gull": gull, **dict.fromkeys(("horse", "donkey", "mule", "zombie_horse", "skeleton_horse", "warhorse"), horse),
         **dict.fromkeys(("zombie", "husk", "zombie_villager", "skeleton", "stray", "bogged", "parched", "wither_skeleton", "zombified_piglin", "piglin", "piglin_brute"), rider)}


#: Wen Java auch im Dunkeln hell zeichnet (`getBlockLightLevel` des Zeichners: 15), und wie hell. Lohe und Magmawürfel standen in der Netherfestung als schwarze Schatten.
#: (Die Schimmermotte hat in Java nur Lichtstufe 8 von 15.)
BRIGHT = {"blaze": 1, "magma_cube": 1, "wither": 1, "glow_squid": 1, "moon_moth": 1, "glimmer_moth": 0.65}


def shine(f, light):
    main(f)["ignore_lighting"] = True
    if light < 1:
        main(f)["light_color_multiplier"] = light
    if f.name == "glow_squid":             # wer sie schlägt, dem löscht die Leuchtkrake für ein paar Sekunden das Licht (den Wert gibt das Spiel vor)
        dim = "(variable.glow_alpha ?? 0) > 0"
        main(f)["overlay_color"] = {**{c: f"{dim} ? 0.0 : this" for c in "rgb"}, "a": f"{dim} ? variable.glow_alpha : this"}


#: Minecrafts Tiere, die man anleinen kann (bei den eigenen steht es in ihrem Verhalten)
LEASHED = """allay armadillo axolotl bee camel camel_husk cat copper_golem dolphin frog glow_squid squid hoglin zoglin horse iron_golem llama trader_llama nautilus zombie_nautilus panda parrot hare sniffer
    snow_golem strider sulfur_cube wolf skeleton_horse zombie_horse""".split()


def leash(f):
    """Die Leine sitzt am Hals (Java: auf Höhe der Augen). Das Spiel sucht dafür an der Gestalt den Haken `lead`; keine von unseren hatte einen, und das Seil hing am Boden zwischen den Füßen."""
    found = False
    for model in f.models:
        bones = {b["name"]: b for b in model["bones"]}
        neck = next((name for name in ("neck", "neck1", "head_parts", "head", "body", "bone") if name in bones), None)
        if neck:
            _, y, z = bones[neck]["pivot"]
            bones[neck].setdefault("locators", {}).setdefault("lead", rig.vec(0, y - 2, z - 2.5) if "rightArm" in bones else rig.vec(0, y, z))
            found = True
    return found


def run(ctx):
    done = 0
    for name, give in GIVEN.items():
        f = Figure(ctx, name)
        if f.ready:
            give(f)
            f.save()
            done += 1
    for name, light in BRIGHT.items():
        f = Figure(ctx, name)
        if f.ready:
            shine(f, light)
            f.save()
    own = [file.stem for file in (ctx.bp / "entities").glob("*.json") if '"minecraft:leashable"' in file.read_text(encoding="utf-8")]
    leashed = 0
    for name in sorted({*LEASHED, *own}):
        f = Figure(ctx, name)
        if f.ready and leash(f):
            f.save()
            leashed += 1
    ctx.report(f"{done} Wesen von Minecraft haben ihre Klänge, Teilchen und Schichten wieder; {leashed} tragen die Leine am Hals")

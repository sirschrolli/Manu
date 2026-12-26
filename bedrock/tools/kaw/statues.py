"""Schritt „statues“: die Steinbilder in der Zisterne des Basilisken (StatueRenderer der Java-Mod) – fünf Leute, jeder in der Haltung, in der ihn der Stein fand.

Der Export hat nur das erste gezeichnet, und mit den Bewegungen der Bürger: Alle sieben sahen gleich aus und schüttelten die Faust. Hier bekommt jeder sein
Bild, was er trug, und seine Haltung; sonst regt sich nichts. Wer wo steht, setzt scripts/mobs/beasts/statue.js.

  kingdomsatwar:look     wer es war (LOOKS)            kingdomsatwar:stance     seine Haltung (STANCES)"""
import math

from . import rig
from .entity_looks import CUTOUT, Pictures, bone as named
from .spells import bone, geometry, shifted

STEP = 52
NAME = "stone_statue"
WOMAN = {"long_hair", "flap_front", "flap_back"}
#: Wer es war (StoneStatue.LOOKS) und was er trug (StatueRenderer.PARTS)
LOOKS = {"wanderer": {"brim", "crown", "flap_front", "flap_back", "pouch", "pack"}, "hunter": {"cap", "feather", "scroll"}, "scholar": {"flap_front", "flap_back", "satchel"},
         "archaeologist": {"brim", "crown", "satchel", "pouch", *WOMAN}, "shepherd": {"brim", "crown", "satchel", *WOMAN}}
#: Teile, die nicht jeder trägt
SWITCHED = {"brim", "crown", "cap", "lamp", "feather", "tall_hat", "pouch", "scroll", "hood", "satchel", "pack", *WOMAN}
#: Die Haltungen (StoneStatue.FENDING … AGHAST): Teil -> Drehung in Bogenmaß, wie CitizenModel und StatueModel sie setzen; `sink`: am Boden sitzend
STANCES = {
    "fending": {"head": (-0.1, -0.45, 0), "right_arm": (-2.75, 0, -0.12), "left_arm": (-1.15, 0, 0.1)},
    "fallen": {"head": (0.38, 0, 0), "right_arm": (-2.7, 0, -0.62), "left_arm": (-2.7, 0, 0.62), "right_leg": (-1.45, 0.28, 0), "left_leg": (-1.45, -0.28, 0), "flap_front": (-1.3, 0, 0),
               "sink": 10},
    "fleeing": {"head": (-0.15, 1.05, 0), "right_arm": (-1.25, 0, 0.15), "left_arm": (1.1, 0, -0.25), "right_leg": (0.63, 0, 0), "left_leg": (-0.63, 0, 0), "flap_front": (-0.6, 0, 0),
                "flap_back": (0.6, 0, 0)},
    "hiding": {"head": (0.4, 0, 0), "right_arm": (-1.9, -0.55, 0.2), "left_arm": (-1.9, 0.55, -0.2), "right_leg": (0.2, 0, 0), "left_leg": (-0.15, 0, 0)},
    "aghast": {"head": (-0.3, 0, 0), "right_arm": (-0.85, 0, 0.45), "left_arm": (-0.85, 0, -0.45), "right_leg": (0.4, 0, 0), "left_leg": (-0.1, 0, 0)},
}


def shape(parts: list, look: str) -> dict:
    """Der Bürger aus der Aufzeichnung, nur mit dem, was dieser trug."""
    spots, bones = {}, []
    for part in parts:
        name, parent = part["name"], part.get("parent")
        if name in SWITCHED - LOOKS[look] or parent and parent not in spots:
            continue
        x, y, z = part["at"]
        spots[name] = [a + b for a, b in zip(spots.get(parent, (0, 24, 0)), (x, -y, z))]
        cubes = [c for c in (rig.cube(raw, (0, 24, 0), (128, 64)) for raw in part["cubes"]) if c]
        turn = [math.degrees(r) for r in part["rot"]]
        bones.append(bone(named(name), parent and named(parent), spots[name], turn if any(turn) else None, shifted(cubes, spots[name])))
    return geometry(f"{NAME}.{look}", bones, (128, 64), 3, 3)


def stand(stance: dict) -> dict:
    bones = {named(part): {"rotation": [rig.rnd(math.degrees(r), 2) for r in turn]} for part, turn in stance.items() if part != "sink"}
    return {"loop": True, "bones": {**bones, **({"root": {"position": [0, -stance["sink"], 0]}} if "sink" in stance else {})}}


def run(ctx) -> None:
    pictures, parts = Pictures(ctx), ctx.models[NAME]["geometry"]
    look, stance = (f"query.property('kingdomsatwar:{name}')" for name in ("look", "stance"))
    ctx.write("rp", f"models/entity/{NAME}.geo.json", {"format_version": "1.12.0", "minecraft:geometry": [shape(parts, name) for name in LOOKS]})
    ctx.write("rp", f"animations/{NAME}.animation.json", {"format_version": "1.8.0", "animations": {f"animation.kaw.{NAME}.{name}": stand(turns) for name, turns in STANCES.items()}})
    ctx.write("rp", f"render_controllers/{NAME}.render_controllers.json", {"format_version": "1.8.0", "render_controllers": {f"controller.render.kaw.{NAME}": {
        "arrays": {"geometries": {"Array.leute": [f"Geometry.{name}" for name in LOOKS]}, "textures": {"Array.bilder": [f"Texture.{name}" for name in LOOKS]}},
        "geometry": f"Array.leute[{look}]", "materials": [{"*": "Material.default"}], "textures": [f"Array.bilder[{look}]"]}}})
    ctx.write("rp", f"entity/{NAME}.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": {
        "identifier": f"kingdomsatwar:{NAME}", "min_engine_version": "1.26.0", "materials": {"default": CUTOUT},
        "textures": {name: pictures.put(f"statue/{name}", pictures.load(f"kingdomsatwar:textures/entity/statue/{NAME}_{name}.png")) for name in LOOKS},
        "geometry": {name: f"geometry.kaw.{NAME}.{name}" for name in LOOKS}, "animations": {name: f"animation.kaw.{NAME}.{name}" for name in STANCES},
        "scripts": {"animate": [{name: f"{stance} == {i}"} for i, name in enumerate(STANCES)]}, "render_controllers": [f"controller.render.kaw.{NAME}"]}}})
    old = ctx.rp / f"textures/kaw/entity/{NAME}.png"
    if old.is_file():
        old.unlink()
    ctx.report(f"{len(LOOKS)} Leute, {len(STANCES)} Haltungen")

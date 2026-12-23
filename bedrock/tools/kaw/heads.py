"""Köpfe und Schädel (OwnHeads der Java-Mod): Die Blöcke von Minecraft tragen das Gesicht unserer Wesen – auf dem Boden, an der Wand, in der Hand und auf
dem Kopf. Das Spiel zeichnet sie alle nach der Beschreibung von `minecraft:skull`; hier steht unsere, mit denselben Namen (skeleton, wither, zombie,
creeper, piglin, dragon). Der Spielerkopf (default, steve) bleibt der von Minecraft, nur beim Namen genannt.

Jeder Kopf ist der Kopf des Wesens, wie er im Export steht, am Hals (24 hoch) angesetzt; der des Sternenfressers steht im Quelltext. Kinder gehen im Kopf
auf, damit das Spiel keinen Knochen vermisst; einen eigenen behalten nur, die es bewegt, wenn der Kopf Strom bekommt: der Kiefer des Drachen und die Ohren
des Borstlings."""
import math

import numpy as np

from . import armor, rig
from .entity_looks import euler

STEP = 47

#: Name im Spiel -> (Wesen im Export, Bild unter textures/entity, was in Java verborgen ist, Knochen, die eigen bleiben: Name bei uns -> Name im Spiel)
HEADS = {
    "skeleton": ("skeleton", "skeleton/gerippe_knochen", {"mushrooms", "flames"}, {}),
    "wither": ("skeleton", "skeleton/brandgebein", {"mushrooms"}, {}),
    "zombie": ("zombie", "undead/zombie_bauer", set(), {}),
    "creeper": ("creeper", "creeper/kriecher_wald", set(), {}),
    "piglin": ("piglin", "piglin/karmesin", set(), {"left_ear": "leftear", "right_ear": "rightear"}),
}
#: Knochen, die das Modell des Spiels noch hat (bei uns leer)
EMPTY = {
    "piglin": {"hat": ("head", [0, 24, 0]), "rightarm": ("body", [-5, 22, 0]), "rightItem": ("rightarm", [-6, 15, 1]), "leftarm": ("body", [5, 22, 0]), "leftItem": ("leftarm", [6, 15, 1]),
               "rightleg": ("body", [-1.9, 12, 0]), "leftleg": ("body", [1.9, 12, 0])},
    "dragon": {"snout": (None, [0, 24, 0])},
}


def spin(rotation):
    """Drehung aus Winkeln, wie Bedrock sie zählt (Umkehrung von `euler`)."""
    x, y, z = (math.radians(v) for v in rotation)
    rx = np.array([[1, 0, 0], [0, math.cos(x), math.sin(x)], [0, -math.sin(x), math.cos(x)]])
    ry = np.array([[math.cos(y), 0, math.sin(y)], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]])
    rz = np.array([[math.cos(z), math.sin(z), 0], [-math.sin(z), math.cos(z), 0], [0, 0, 1]])
    return rz @ ry @ rx


def about(pivot, rotation):
    """Drehung um einen Punkt als (Matrix, Versatz)."""
    r, p = spin(rotation), np.array(pivot, float)
    return r, p - r @ p


def join(a, b):
    """Erst b, dann a."""
    return a[0] @ b[0], a[0] @ b[1] + a[1]


STILL = np.eye(3), np.zeros(3)


def melt(cube, place):
    """Ein Quader aus einem gedrehten Kind, im Elternteil: Ein Quader darf selbst gedreht sein, also trägt er die Drehung des Kindes."""
    if "rotation" in cube:
        place = join(place, about(cube.get("pivot", (0, 0, 0)), cube["rotation"]))
    turn, move = place
    out = {k: v for k, v in cube.items() if k not in ("pivot", "rotation")}
    if np.abs(turn - np.eye(3)).max() < 1e-6:
        out["origin"] = rig.vec(*(np.array(cube["origin"]) + move))
    else:
        out |= {"origin": rig.vec(*(np.array(cube["origin"]) + turn.T @ move)), "pivot": [0, 0, 0], "rotation": rig.vec(*euler(turn))}
    return out


def gather(bones, keep, top="head"):
    """Der Kopf mit allem, was an ihm hängt: ein Knochen `head` und die, die eigen bleiben; der Hals liegt bei (0, 24, 0)."""
    known = {b["name"]: b for b in bones}
    neck = np.array([0, 24.0, 0]) - np.array(known[top]["pivot"], float)
    out = {top: {"name": top, "pivot": [0, 24, 0], "cubes": []}}

    def visit(name, holder, place):
        bone = known[name]
        if name in keep:
            holder = keep[name]
            out[holder] = {"name": holder, "parent": top, "pivot": rig.vec(*(np.array(bone["pivot"]) + neck)), **({"rotation": bone["rotation"]} if "rotation" in bone else {}), "cubes": []}
            place = STILL
        elif name != top and "rotation" in bone:
            place = join(place, about(bone["pivot"], bone["rotation"]))
        out[holder]["cubes"] += [melt(cube, place) for cube in bone.get("cubes", ())]
        for child in bones:
            if child.get("parent") == name:
                visit(child["name"], holder, place)

    visit(top, top, STILL)
    for bone in out.values():
        for cube in bone["cubes"]:                               # an den Hals rücken (bei gedrehten Quadern wandern Ecke und Drehpunkt gemeinsam)
            cube["origin"] = rig.vec(*(np.array(cube["origin"]) + neck))
            if "pivot" in cube:
                cube["pivot"] = rig.vec(*(np.array(cube["pivot"]) + neck))
    return list(out.values())


def model(identifier, bones, size):
    reach = max(max(abs(c["origin"][i]), abs(c["origin"][i] + c["size"][i])) for b in bones for c in b.get("cubes", ()) for i in (0, 2))
    return {"description": {"identifier": identifier, "texture_width": size[0], "texture_height": size[1], "visible_bounds_width": round(max(1.5, reach / 6), 1),
                            "visible_bounds_height": 2.5, "visible_bounds_offset": [0, 0.75, 0]}, "bones": bones}


def filled(name, bones):
    have = {b["name"] for b in bones}
    extra = [{"name": n, **({"parent": p} if p else {}), "pivot": at} for n, (p, at) in EMPTY.get(name, {}).items() if n not in have]
    if name == "piglin":
        extra.insert(0, {"name": "body", "pivot": [0, 24, 0]})
        next(b for b in bones if b["name"] == "head")["parent"] = "body"
    return bones + extra


def recorded(ctx, entity, hidden, keep):
    """Der Kopf eines aufgezeichneten Wesens."""
    shot = ctx.drawings[entity]
    main = next(n for n in shot["drawings"][shot["looks"]["base"]] if n["k"] == "model")["m"]
    parts, size = shot["models"][main]["geometry"], shot["models"][main].get("texture_size")
    names = {"head"}
    for part in parts:                                           # (Eltern stehen vor ihren Kindern)
        if part.get("parent") in names and part["name"] not in hidden:
            names.add(part["name"])
    return [p for p in parts], names, size


def devourer(root):
    """Kopf und Kiefer des Sternenfressers aus dem Quelltext, der Hals bei (0, 24, 0)."""
    head = next(p for p in root.parts if p.name == "head")
    head.at = np.zeros(3)
    jaw = next(p for p in head.parts if p.name == "jaw")
    head.parts.remove(jaw)
    skull = armor.bones(head, None, (0, 0, 0), "stern_")
    first = skull[0]["name"]
    for bone in skull:
        if bone["parent"] is None:
            del bone["parent"]
        elif bone["parent"] == first:
            bone["parent"] = "head"
    skull[0]["name"] = "head"
    chin = armor.bones(jaw, None, (0, 0, 0), "kiefer_")[0]
    return gather(skull, {}) + [{**{k: v for k, v in chin.items() if k != "parent"}, "name": "jaw"}]


def run(ctx):
    models, geometry, textures = [], {"default": "geometry.player_head", "steve": "geometry.player_head"}, {"default": "textures/entity/steve", "steve": "textures/entity/steve"}
    from PIL import Image
    for name, (entity, picture, hidden, keep) in HEADS.items():
        size = Image.open(ctx.source(f"assets/kingdomsatwar/textures/entity/{picture}.png")).size
        parts, names, _ = recorded(ctx, entity, hidden, keep)
        file, _ = rig.geometry(f"geometry.kaw.head.{name}", parts, size)
        bones = [b for b in file["minecraft:geometry"][0]["bones"] if b["name"] in names]
        models.append(model(f"geometry.kaw.head.{name}", filled(name, gather(bones, keep)), size))
        geometry[name], textures[name] = f"geometry.kaw.head.{name}", ctx.copy_texture(f"entity/{picture}", f"entity/head/{name}")
    # Der Sternenfresser: voll so groß, wie er ist – das Spiel verkleinert den Drachenkopf selbst auf drei Viertel
    root, size = armor.read_geometry("SternenfresserGeometry")
    models.append(model("geometry.kaw.head.dragon", filled("dragon", devourer(root)), size))
    geometry["dragon"], textures["dragon"] = "geometry.kaw.head.dragon", ctx.copy_texture("entity/ender_dragon/sternenfresser", "entity/head/dragon")
    ctx.write("rp", "models/entity/heads.geo.json", {"format_version": "1.12.0", "minecraft:geometry": models})
    ctx.write("rp", "entity/skull.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": {
        "identifier": "minecraft:skull", "min_engine_version": "1.26.0", "textures": textures, "geometry": geometry}}})
    ctx.report(f"{len(models)} Köpfe")

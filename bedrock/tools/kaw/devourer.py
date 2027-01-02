"""Der Sternenfresser (statt des Enderdrachen, SternenfresserRenderer der Java-Mod). Wesen, Kampf, Kristalle, Portal und Bewegung bleiben die von Minecraft:
Dieser Schritt legt nur unser Modell und unsere Bilder unter die Kennungen, die das Spiel für seinen Drachen nachschlägt.

Das Spiel setzt den Drachen selbst zusammen: Hals und Schwanz sind Kopien des einen Knochens `neck`, die linke Schwinge ist die gespiegelte rechte, und
Schwingenspitzen, Unterschenkel und Füße stehen im Modell so, als hingen sie am Ursprung. Darum hat unseres genau dieselben Knochen – mit unseren Kästen.
Anders als in Java: Jedes Glied von Hals und Schwanz sieht gleich aus, und das Leuchten der Sterne fehlt (dafür gäbe es im Spiel keinen Platz)."""
import numpy as np
from PIL import Image

from . import armor, heads

STEP = 48

#: Knochen des Spiels -> (Weg zu unserem Teil, Drehpunkt in Java-Maßen, Elternteil)
BONES = {
    "neck": (("neck1",), (0, 0, 0), None), "body": (("body",), (0, 4, 8), None),
    "wing": (("body", "right_wing"), (-12, 5, 2), None), "wingtip": (("body", "right_wing", "right_wing_tip"), (-56, 0, 0), None),
    "wing1": (("body", "right_wing"), (12, 5, 2), None), "wingtip1": (("body", "right_wing", "right_wing_tip"), (-56, 0, 0), None),
    **{f"{game}{part}{number}": (("body", f"{side}_{java}_leg", *(f"{side}_{java}_{p}" for p in path)), at, None)
       for number, side, sign in (("", "right", -1), ("1", "left", 1)) for game, java in (("rear", "hind"), ("front", "front"))
       for part, path, at in (("leg", (), (sign * (16 if game == "rear" else 12), 16 if game == "rear" else 20, 42 if game == "rear" else 2)),
                              ("legtip", ("leg_tip",), (0, 32, -4) if game == "rear" else (0, 20, -1)),
                              ("foot", ("leg_tip", "foot"), (0, 31, 4) if game == "rear" else (0, 23, 0)))},
}


def find(part, path):
    for name in path:
        part = next(p for p in part.parts if p.name == name)
    return part


def run(ctx):
    root, size = armor.read_geometry("SternenfresserGeometry")
    skull = heads.devourer(root)
    bones = [{"name": "root", "pivot": [0, 24, 0]}] + [b if b["name"] != "jaw" else {**b, "parent": "head"} for b in skull if b["name"] != "snout"]
    for name, (path, at, parent) in BONES.items():
        part = find(root, path)
        if name == "body":                                       # (in Java liegt sein Drehpunkt in der Mitte, im Spiel am Bauch)
            at = (0, 4, 8)
            shift = np.array([0, part.at[1] - at[1], 0])
            cubes = [armor.cube((u, v, box + shift, big, grow, mirror), at) for u, v, box, big, grow, mirror in part.boxes]
        else:
            cubes = [armor.cube(box, at) for box in part.boxes]
        bones.append({"name": name, "pivot": [at[0], 24 - at[1], at[2]], "cubes": cubes})
    ctx.write("rp", "models/entity/ender_dragon.geo.json", {"format_version": "1.12.0", "minecraft:geometry": [{"description": {
        "identifier": "geometry.dragon", "texture_width": size[0], "texture_height": size[1], "visible_bounds_width": 14, "visible_bounds_height": 13, "visible_bounds_offset": [0, 2, 0]},
        "bones": bones}]})
    source = lambda name: Image.open(ctx.source(f"assets/kingdomsatwar/textures/entity/ender_dragon/{name}.png")).convert("RGBA")
    folder = ctx.rp / "textures/entity/dragon"
    folder.mkdir(parents=True, exist_ok=True)
    # Beim Sterben löst er sich nach dem Muster im zweiten Bild auf: je heller dort, desto länger bleibt die Stelle (das Spiel liest es aus der Deckkraft)
    decay = np.asarray(source("sternenfresser_zerfall"))
    pattern = np.zeros_like(decay)
    pattern[..., :3], pattern[..., 3] = (40, 14, 70), decay[..., :3].max(-1)
    for name, image in (("dragon", source("sternenfresser")), ("dragon_exploding", Image.fromarray(pattern, "RGBA"))):
        ctx._make_room(folder / f"{name}.png")
        image.save(folder / f"{name}.png")
    ctx.report("Sternenfresser")

"""Schritt „foeshots“: Schreinling und Aschenkönig schießen mit unseren Geschossen (SchreinfunkeRenderer und SeelenschaedelRenderer der Java-Mod).

  minecraft:shulker_bullet                          der Schreinfunke: ein Stern aus Kristallnadeln, taumelt um alle drei Achsen, leuchtet, darum ein violetter Schein
  minecraft:wither_skull, …_dangerous               der Seelenschädel mit seinem Flammenschweif, das Gesicht voran; der gefährliche ist der weißblaue Zornschädel

Flug, Schaden und Klang bleiben die des Spiels: Hier wechseln nur Form und Bild unter den Kennungen, die es dafür nachschlägt."""
import math

import numpy as np
from PIL import Image

from . import rig
from .entity_looks import GLASSY, GLOWING, Pictures
from .spells import bone, geometry, model_at

STEP = 77

#: So hoch über seinem Ort schwebt der Funke (Bildpunkte), so groß ist er, so viel größer sein Schein, und so ist der getönt (Java: translate 0.15, scale 0.5 und 1.5,
#: 0x30B060FF)
LIFT, SIZE, HALO, VIOLET = 2.4, 0.5, 1.5, (0xB0, 0x60, 0xFF, 0x30)
#: 0,1 und 0,15 Bogenmaß je Tick, in Grad je Sekunde
SLOW, FAST = (rig.rnd(math.degrees(v) * 20, 2) for v in (0.1, 0.15))


def write(ctx, name: str, shapes: list, bones: dict, parts: dict, wearers: dict) -> None:
    """Form, Bewegung und je Teil ein Bild: `parts` Teil -> (Form, Werkstoff), `wearers` Wesen des Spiels -> { Teil: Bild }."""
    ctx.write("rp", f"models/entity/{name}.geo.json", {"format_version": "1.12.0", "minecraft:geometry": shapes})
    ctx.write("rp", f"animations/{name}.animation.json", {"format_version": "1.8.0", "animations": {f"animation.kaw.{name}.flug": {"loop": True, "bones": bones}}})
    ctx.write("rp", f"render_controllers/{name}.render_controllers.json", {"format_version": "1.8.0", "render_controllers": {
        f"controller.render.kaw.{name}.{part}": {"geometry": f"Geometry.{part}", "materials": [{"*": f"Material.{part}"}], "textures": [f"Texture.{part}"], "ignore_lighting": True}
        for part in parts}})
    for wearer, pictures in wearers.items():
        ctx.write("rp", f"entity/{wearer}.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": {
            "identifier": f"minecraft:{wearer}", "min_engine_version": "1.26.0", "materials": {part: material for part, (_, material) in parts.items()}, "textures": pictures,
            "geometry": {part: shape for part, (shape, _) in parts.items()}, "animations": {"flug": f"animation.kaw.{name}.flug"}, "scripts": {"animate": ["flug"]},
            "render_controllers": [f"controller.render.kaw.{name}.{part}" for part in parts]}}})


def spark(ctx, pictures: Pictures) -> None:
    (_, *star), size = model_at(ctx, "Schreinfunke", LIFT)
    centre, source = (0, LIFT, 0), "kingdomsatwar:textures/entity/shulker/schreinfunke{}.png"
    # (Java dreht nacheinander um y, x und z: drei Knochen ineinander. Der Schein ist derselbe Stern in einem vierten, der ihn vergrößert)
    nest = [bone("gier", pivot=centre), bone("nick", "gier", centre), bone("rolle", "nick", centre)]
    shapes = [geometry("schreinfunke", nest + [{**b, "parent": "rolle"} for b in star], size, 2, 2),
              geometry("schreinfunke.schein", [*nest, bone("hof", "rolle", centre), *({**b, "parent": "hof"} for b in star)], size, 2, 2)]
    halo = np.asarray(pictures.load(source.format("")), float) * np.array(VIOLET) / 255
    write(ctx, "schreinfunke", shapes, {
        "gier": {"rotation": [0, f"math.sin(query.life_time * {SLOW}) * 180", 0]}, "nick": {"rotation": [f"math.cos(query.life_time * {SLOW}) * 180", 0, 0]},
        "rolle": {"rotation": [0, 0, f"math.sin(query.life_time * {FAST}) * 360"], "scale": SIZE}, "hof": {"scale": HALO}},
        {"kern": ("geometry.kaw.schreinfunke", GLOWING), "schein": ("geometry.kaw.schreinfunke.schein", GLASSY)},
        {"shulker_bullet": {"kern": pictures.glowing("shulker/schreinfunke", source.format(""), source.format("_glow")),
                            "schein": pictures.put("shulker/schreinfunke_schein", Image.fromarray(halo.round().astype(np.uint8), "RGBA"))}})


def skull(ctx, pictures: Pictures) -> None:
    bones, size = model_at(ctx, "Seelenschaedel", 0)
    look = lambda kind: {"kern": pictures.glowing(f"wither/{kind}", *(f"kingdomsatwar:textures/entity/wither/{kind}{end}.png" for end in ("", "_glow")))}  # noqa: E731
    write(ctx, "seelenschaedel", [geometry("seelenschaedel", bones, size, 3, 2)], {"bahn": {"rotation": ["-query.target_x_rotation", "-query.target_y_rotation", 0]}},
          {"kern": ("geometry.kaw.seelenschaedel", GLOWING)}, {"wither_skull": look("seelenschaedel"), "wither_skull_dangerous": look("seelenschaedel_zorn")})


def run(ctx) -> None:
    pictures = Pictures(ctx)
    spark(ctx, pictures)
    skull(ctx, pictures)
    ctx.report("Schreinfunke, Seelenschädel, Zornschädel")

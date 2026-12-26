"""Der Faden aus Sternenlicht, an dem die Sternenweberin schläft (Java: StarWeaverRenderer.submit): zwei gekreuzte, leuchtende Bänder, die sich langsam drehen, von den Spinnwarzen
fünfzehn Blöcke senkrecht hinauf. Er ist da, solange sie kopfüber hängt (`variable.kopf`, entity_waves.py), auch als Moosling."""
import numpy as np
from PIL import Image

from .entity_looks import GLASSY
from .golems import Figure, put

STEP = 50
#: Blöcke in Java: Mitte des Leibs und Spinnwarzen dahinter, Länge und Breite des Fadens, Oberkante des Sternen-Mooslings. Die Weberin ist doppelt so groß: 8 Bildpunkte je Block
MIDDLE, SPINNERETS, LONG, WIDE, MOSS, BLOCK = 1.13, 2.9, 15.0, 0.12, 0.94 * 2.6, 8
COLOR = (200, 222, 255)


def picture(ctx) -> Image.Image:
    """Der weiche Strahl der Java-Mod (dort leuchtet er zum Hintergrund dazu): seine Helligkeit wird hier zur Deckkraft."""
    beam = Image.open(ctx.source("assets/kingdomsatwar/textures/entity/spell/beam.png")).convert("L").resize((8, 16), Image.BOX)
    out = np.empty((16, 8, 4), np.uint8)
    out[..., :3], out[..., 3] = COLOR, np.asarray(beam)
    return Image.fromarray(out, "RGBA")


def run(ctx) -> None:
    f = Figure(ctx, "star_weaver")
    if not f.ready:
        return
    top, wide, long = (MIDDLE + SPINNERETS) * BLOCK, WIDE * BLOCK, LONG * BLOCK
    band = {"origin": [-wide / 2, top, 0], "size": [wide, long, 0], "pivot": [0, top, 0], "uv": {side: {"uv": [0, 0], "uv_size": [8, 16]} for side in ("north", "south")}}
    f.look["geometry"]["faden"] = f.add_model("geometry.kaw.star_weaver_faden", [{"name": "faden", "pivot": [0, top, 0], "cubes": [band, {**band, "rotation": [0, 90, 0]}]}], (8, 16))
    f.look["materials"]["faden"] = GLASSY
    f.layer("faden", put(ctx, "textures/kaw/entity/star_weaver_faden", picture(ctx)), geometry="faden", material="faden", when="variable.kopf > 0.02 && query.is_alive", ignore_lighting=True)
    # Beim Kippen wandern die Spinnwarzen von hinten nach oben, der Faden mit ihnen
    hangs, far = "90 * variable.kopf", SPINNERETS * BLOCK
    f.play("faden", {"faden": {
        "position": [0, f"variable.moos ? {MOSS * BLOCK - top:.2f} : {far:.1f} * math.sin({hangs}) - {far:.1f}", f"variable.moos ? 0 : {far:.1f} * math.cos({hangs})"],
        "rotation": [0, "math.mod(query.life_time * 40, 360)", 0], "scale": ["variable.kopf", 1, "variable.kopf"]}}, when="variable.kopf > 0.02")
    f.save()
    ctx.report("der Faden der Sternenweberin")

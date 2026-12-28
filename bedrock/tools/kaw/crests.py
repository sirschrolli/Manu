"""Wappen auf Wappenrock und Umhang. In Java übernimmt der Schneidertisch das Muster eines Banners, und GarmentLayer zeichnet es über das Tuch. Was auf einem Banner ist, verrät Bedrock
keinem Script – darum sucht man sich das Wappen hier am Tisch aus: die sechzehn Zeichen der Mod, einfache Teilungen oder das ganze Wappen eines Reichs (craft/tailor.js, items/outfit.js).

  textures/kaw/outfit/crest_<name>_<farbe>    das Wappen allein, durchsichtig, auf dem Schnitt des Tuchs (zweimal: für die vordere und die hintere Seite)
  textures/kaw/gui/crest/<name>               dasselbe als kleiner Schild für die Auswahl
  scripts/data/crests.js                      die Reihenfolge – sie ist die Nummer im Kleider-Teil und darf sich nur hinten verlängern"""
import json

import numpy as np
from PIL import Image

from . import heraldry
from .war import ARMS, arms_icon, save

W, H, SHEET = 20, 40, 64
#: die Zeichen der Mod (Java: Bannermuster `kingdomsatwar:…`), dann Teilungen und Balken, wie sie auch der Webstuhl kennt; „border“ ist nur ein Bord
EMBLEMS = ("lion", "eagle", "dragon", "bear", "wolf", "boar", "stag", "raven", "swan", "crown", "tower", "sword", "key", "sun", "moon", "star")
PLAIN = ("half_horizontal", "half_vertical", "stripe_middle", "stripe_center", "stripe_downright", "chevron", "rhombus", "squares", "border")
#: Metall oder Schwarz: Farben wie die gelben, weißen und schwarzen Schichten eines Banners
TINTS = {"gold": 0xFED83D, "silver": 0xF9FFFE, "black": 0x1D1D21}
#: die ganzen Wappen: das eigene Heer und die Reiche, dazu die Raubritter (roter Rabe auf Schwarz; der Export kennt nur die Burgen der Reiche)
COATS = (*ARMS, "robber")
ROBBER = {"field": "black", "border": "red", "layers": [("kingdomsatwar:raven", "red")]}
NAMES = [f"{name}_{tint}" for name in (*EMBLEMS, *PLAIN) for tint in TINTS] + [f"arms_{name}" for name in COATS]
FRAME = 2


def coats(ctx) -> dict:
    return heraldry.coats(ctx) | {"robber": ROBBER}


def paths() -> dict:
    """Name des Bildes im Anbauteil -> Datei, in der Reihenfolge der Nummern."""
    return {f"crest_{name}": f"textures/kaw/outfit/crest_{name}" for name in NAMES}


def looks() -> list:
    """Jedes Wappen, das man tragen kann: (Nummer, Bild, Bild des Bords oder None). Nummer = 1 + Bord + 2 · Stelle in NAMES, so rechnet auch craft/tailor.js."""
    out = []
    for i, name in enumerate(NAMES):
        out.append((1 + 2 * i, f"crest_{name}", None))
        if not name.startswith(("arms_", "border_")):
            out.append((2 + 2 * i, f"crest_{name}", f"crest_border_{name.rsplit('_', 1)[1]}"))
    return out


def frame() -> np.ndarray:
    out = np.ones((H, W), bool)
    out[FRAME:-FRAME, FRAME:-FRAME] = False
    return out


def mark(ctx, name: str) -> tuple:
    """(Helligkeit 0 bis 1, wo es deckt) – ein Zeichen aus seinem Bannerbild, eine Teilung aus ihrer Formel."""
    if name == "border":
        return np.ones((H, W)), frame()
    shape = heraldry.shape(name, W, H)
    if shape is not None:
        return np.ones((H, W)), shape
    image = np.asarray(Image.open(ctx.source(f"assets/kingdomsatwar/textures/entity/banner/{name}.png")).convert("RGBA").crop((1, 1, 1 + W, 1 + H))).astype(float)
    return image[..., 0] / 255, image[..., 3] > 127


def sheet(layers: list, linen: np.ndarray) -> np.ndarray:
    """Die Schichten [(Helligkeit, wo, Farbe), …] auf dem Schnitt des Tuchs; die Falten des Stoffs scheinen durch."""
    tile, cover = np.zeros((H, W, 3)), np.zeros((H, W), bool)
    for tone, where, color in layers:
        rgb = heraldry.rgb(color) if isinstance(color, str) else np.array([color >> 16 & 255, color >> 8 & 255, color & 255], float)
        tile[where] = (tone[..., None] * rgb)[where]
        cover |= where
    out = np.zeros((SHEET, SHEET, 4))
    # vorn und hinten auf dem Tuch dasselbe, damit ein Tier von jeder Seite richtig herum steht; die Kanten nehmen die Farbe ihres Rands an
    for x in (1, 2 + W):
        out[1:1 + H, x:x + W, :3], out[1:1 + H, x:x + W, 3] = tile, cover * 255
    for edge, column in ((0, 0), (1 + W, W - 1)):
        out[1:1 + H, edge, :3], out[1:1 + H, edge, 3] = tile[:, column], cover[:, column] * 255
    out[0, 1:1 + W, :3], out[0, 1:1 + W, 3] = tile[0], cover[0] * 255
    out[..., :3] *= linen[..., :1] / 236
    return out.round().clip(0, 255).astype(np.uint8)


def write(ctx, linen: np.ndarray) -> None:
    """Alle Bilder, die kleinen Schilde für die Auswahl und die Liste für die Scripts."""
    emblems, known, where = heraldry.Emblems(ctx), coats(ctx), paths()
    for name in (*EMBLEMS, *PLAIN):
        tone, cover = mark(ctx, name)
        for tint, color in TINTS.items():
            save(ctx, where[f"crest_{name}_{tint}"], sheet([(tone, cover, color)], linen))
        layer = [] if name == "border" else [(f"kingdomsatwar:{name}", "gold")]
        save(ctx, f"textures/kaw/gui/crest/{name}", arms_icon(emblems, {"field": "blue", "border": "gold" if name == "border" else None, "layers": layer}))
    save(ctx, "textures/kaw/gui/arms/robber", arms_icon(emblems, ROBBER))          # (die der Reiche malt war.py)
    for name in COATS:
        coat = known[name]
        layers = [(*mark(ctx, pattern.split(":")[1]), color) for pattern, color in coat["layers"]]
        if coat["border"]:
            layers.append((np.ones((H, W)), frame(), coat["border"]))
        save(ctx, where[f"crest_arms_{name}"], sheet(layers, linen))
    ctx.write("bp", "scripts/data/crests.js", "// Erzeugt von tools/kaw/crests.py: die Wappen auf Kleidern in der Reihenfolge ihrer Nummern – erst Zeichen und Teilungen, je in jeder Farbe, dann die ganzen der Reiche\n"
              "// (mit der Farbe ihres Tuchs).\n"
              f"export const MARKS = {json.dumps([*EMBLEMS, *PLAIN])};\nexport const TINTS = {json.dumps(list(TINTS))};\nexport const COATS = {json.dumps({name: known[name]['field'] for name in COATS})};\n")

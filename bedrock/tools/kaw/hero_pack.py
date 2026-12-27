"""Der geöffnete Rucksack, der vor dem Spieler steht: dieselben Quader wie der Rucksack in der Hand und am Rücken (Modell der Java-Mod), nur dass die
Klappe hier ein eigener Knochen ist – und darunter sieht man, was so ein Rucksack enthält (selbst gemalt)."""
import json

import numpy as np
from PIL import Image

from . import attach
from .common import MOD

#: Name des Modells -> (Kennung der Geometrie, was mit der Klappe aufgeht)
PACKS = {"backpack": ("open_backpack", ("flap_", "handle_")), "large_backpack": ("open_large_backpack", ("flap_", "roll_", "handle_"))}
#: So sieht es von oben hinein aus: Pergamentrolle, Seil, Flasche, Apfel, Tuch – jeder Buchstabe eine Farbe
INSIDE = {
    "backpack": ["kkbbbbbbkk", "kPPpkrRrbk", "bPPpkRwRbb", "bppqkrRrgb", "kbbUUukGGk", "kkbuUukggk"],
    "large_backpack": ["kkbbbbbbbbkk", "kPPpkrRrbbSk", "bPPpkRwRbssb", "bPppkrRrbSsb", "bqqbbbbbgssb", "kbUUuuyyGGbk", "kkbuUukyykkk"],
}
COLORS = {"k": 0x1C0F06, "b": 0x2E1A0C, "P": 0xE9DDB8, "p": 0xC9B684, "q": 0x8E7A4C, "r": 0x8E1F1A, "R": 0xC63A2C, "w": 0xF2B8A2, "g": 0x3F7A3C, "G": 0x6FB05A,
          "U": 0x3E5FA8, "u": 0x2B4377, "y": 0xC9973A, "S": 0xB99A6B, "s": 0x8A6C42}
#: dort ist auf den Bildern der Rucksäcke Platz
FREE = (0, 48)


class Flat:
    """Ein einziges Bild, wie es ist (das Gegenstück zu attach.Sheet)."""

    def __init__(self, width: int, height: int):
        self.width, self.height = width, height

    def uv(self, face: dict, element: dict) -> tuple:
        u0, v0, u1, v1 = face["uv"]
        return u0 * self.width / 16, v0 * self.height / 16, u1 * self.width / 16, v1 * self.height / 16


def build(ctx) -> None:
    for name, (identifier, lid) in PACKS.items():
        model = json.loads(ctx.source(f"assets/{MOD}/models/item/{name}_3d.json").read_text(encoding="utf-8"))
        image = Image.open(ctx.source(f"assets/{MOD}/textures/item/{name}_3d.png")).convert("RGBA")
        rows = INSIDE[name]
        for y, row in enumerate(rows):
            for x, c in enumerate(row):
                v = COLORS[c]
                image.putpixel((FREE[0] + x, FREE[1] + y), (v >> 16 & 255, v >> 8 & 255, v & 255, 255))
        target = ctx.rp / f"textures/kaw/entity/{identifier}.png"
        ctx._make_room(target)
        target.parent.mkdir(parents=True, exist_ok=True)
        image.save(target, optimize=True)
        sheet = Flat(*image.size)
        moves = lambda e: e["name"].startswith(lid)
        body = next(e for e in model["elements"] if e["name"] == "body")
        lo, hi = np.array(body["from"], float), np.array(body["to"], float)
        # (dicht unter dem Rand: Aus den Augen eines Spielers, der davorsteht, verdeckte die Vorderwand sonst fast alles)
        content = {"origin": attach.vec([8 - hi[0] + .1, hi[1] - 1.2, lo[2] - 8 + .1]), "size": attach.vec([hi[0] - lo[0] - .2, 0, hi[2] - lo[2] - .2]),
                   "uv": {"up": {"uv": list(FREE), "uv_size": [len(rows[0]), len(rows)]}}}
        shape = attach.geometry(f"geometry.kaw.{identifier}", [
            {"name": "root", "pivot": [0, 0, 0], "rotation": [0, 180, 0]},                    # die Tasche vorn zeigt zu dem, den er anschaut
            {"name": "pack", "parent": "root", "pivot": [0, 0, 0], "cubes": [*attach.cubes(model, sheet, lambda e: not moves(e)), content]},
            {"name": "flap", "parent": "pack", "pivot": attach.vec([0, hi[1] + .5, lo[2] - 8]), "cubes": attach.cubes(model, sheet, moves)},
        ], image.size)
        ctx.write("rp", f"models/entity/{identifier}.geo.json", {"format_version": "1.16.0", "minecraft:geometry": [shape]})

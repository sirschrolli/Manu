"""Bilder für Menüs: zu jedem Gegenstand und Block der Java-Mod ein flaches Bild als Pfad unter textures/ – das vorhandene Inventarbild, das
gezeichnete Modell oder (bei Minecraft) der Name seines Bilds in Bedrock (progress_icons.json: nur Namen, keine Dateien)."""
from __future__ import annotations

import json
import random
from types import SimpleNamespace

from PIL import Image, ImageDraw, ImageOps

from .common import BEDROCK, MOD
from .itemmodel import ItemModels, color_of, save, tint

ICONS = json.loads((BEDROCK / "tools/kaw/progress_icons.json").read_text(encoding="utf-8"))
#: Blöcke, deren Bild nur aus Teilen von Minecraft besteht: Ein ähnliches steht dafür
INSTEAD = {"smithing_anvil": "anvil", "wagon_wheel": "barrel", "border_stone": "mossy_cobblestone"}
#: Was unsere Blöcke von Minecraft borgen, liegt hier nicht vor: Auf ihren Bildern vertritt es ein selbst gemalter Stoff (Art, Grundfarbe)
STUFFS = {"stone": ("fels", 0x7D7D7D), "deepslate": ("fels", 0x505052), "netherrack": ("fels", 0x622626), "end_stone": ("fels", 0xDBDE9E), "polished_deepslate": ("glatt", 0x484849),
          "cut_sandstone": ("glatt", 0xD9CE9F), "sandstone_top": ("glatt", 0xDFD6AA), "sandstone_bottom": ("fels", 0xD6CB9B), "anvil": ("glatt", 0x444444), "anvil_top": ("glatt", 0x4A4A4A),
          "iron_block": ("glatt", 0xDCDCDC), "obsidian": ("fels", 0x140F20), "white_wool": ("glatt", 0xE9ECEC), "oak_planks": ("bretter", 0xA2824E), "spruce_planks": ("bretter", 0x735531),
          "dark_oak_planks": ("bretter", 0x432B14), "bookshelf": ("bretter", 0x8A6A3E), "barrel_side": ("bretter", 0x6C5131), "barrel_top": ("bretter", 0x866438), "oak_log": ("stamm", 0x6D5532),
          "stripped_oak_log": ("stamm", 0xB19056), "stripped_spruce_log": ("stamm", 0x745A34), "stripped_dark_oak_log": ("stamm", 0x493924), "oak_log_top": ("ringe", 0x977949),
          "spruce_log_top": ("ringe", 0x6C502E), "stripped_spruce_log_top": ("ringe", 0x7A5F38), "cobblestone": ("fels", 0x7A7A7A)}
#: Würfel ohne eigene Form: welches Bild auf welcher Seite liegt (oben, rundum)
CUBES = {"block/cube_all": ("all", "all"), "block/cube_column": ("end", "side"), "block/cube_bottom_top": ("top", "side"), "block/grass_block": ("top", "side"), "block/cube_top": ("top", "side")}
#: So liegt ein Block im Inventar
TURNED = {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]}
#: Erze von Minecraft: Gestein, Farbe der Adern, welchem unserer Erze sie gleichen
ORES = {"coal_ore": ("stone", 0x3A3A3E, "carbon"), "copper_ore": ("stone", 0xE08A58, "rock_salt"), "iron_ore": ("stone", 0xE8C2A4, "mithril"), "gold_ore": ("stone", 0xFFE05A, "gemstone"),
        "lapis_ore": ("stone", 0x3A6BE0, "konterit"), "redstone_ore": ("stone", 0xF03030, "draconium"), "emerald_ore": ("stone", 0x35E070, "gemstone"), "diamond_ore": ("stone", 0x63F0EA, "aetherit"),
        "nether_quartz_ore": ("netherrack", 0xF4ECE4, "rock_salt"), "nether_gold_ore": ("netherrack", 0xFFD24A, "gemstone")}
DYES = {"white": 0xF4F6F5, "red": 0xB02E26, "blue": 0x3C44AA, "black": 0x24242A, "yellow": 0xFED83D, "green": 0x5E7C16, "orange": 0xF9801D, "purple": 0x8932B8}


def stuff(kind: str, tint: int, name: str) -> Image.Image:
    """Ein selbst gemalter Stoff, 16 mal 16: Fels ist gesprenkelt, Bretter liegen waagrecht, ein Stamm ist senkrecht gemasert, seine Schnittfläche hat Ringe."""
    rng, out, base = random.Random(name), Image.new("RGBA", (16, 16)), (tint >> 16 & 255, tint >> 8 & 255, tint & 255)
    streaks = [rng.uniform(-0.1, 0.1) for _ in range(16)]
    for y in range(16):
        for x in range(16):
            shade = 1 + rng.uniform(-0.05, 0.05)
            if kind == "fels":
                shade += rng.choice((-0.12, 0, 0, 0.09))
            elif kind == "bretter":
                shade += -0.3 if y % 4 == 3 else streaks[(y // 4 * 5 + x // 4) % 16] * 0.6
            elif kind == "stamm":
                shade += streaks[x]
            elif kind == "ringe":
                shade += -0.22 if max(abs(x - 7.5), abs(y - 7.5)) > 7 else (0.06 if int(max(abs(x - 7.5), abs(y - 7.5))) % 2 else -0.08)
            elif x in (0, 15) or y in (0, 15):
                shade -= 0.1
            out.putpixel((x, y), (*(max(0, min(255, round(c * shade))) for c in base), 255))
    return out


def shield() -> Image.Image:
    """Der hölzerne Schild (in Bedrock ist er ein Modell, ein Bild hat er dort nicht)."""
    out = Image.new("RGBA", (32, 32))
    pen = ImageDraw.Draw(out)
    pen.rectangle((7, 3, 24, 28), fill=(38, 38, 40, 255))
    pen.rectangle((8, 4, 23, 27), fill=(176, 178, 180, 255))
    pen.rectangle((8, 26, 23, 27), fill=(118, 120, 124, 255))
    pen.rectangle((22, 4, 23, 27), fill=(130, 132, 136, 255))
    out.paste(stuff("stamm", 0x8B6A3C, "schild").resize((24, 40), Image.Resampling.NEAREST).crop((0, 0, 12, 20)), (10, 6))
    for x in (13, 17):
        pen.line((x, 6, x, 25), fill=(92, 68, 38, 255))
    pen.rectangle((14, 13, 17, 18), fill=(120, 122, 126, 255))
    pen.rectangle((14, 13, 16, 16), fill=(206, 208, 212, 255))
    return out


def banner(tint: int) -> Image.Image:
    """Ein Banner an seiner Stange."""
    out, base = Image.new("RGBA", (32, 32)), (tint >> 16 & 255, tint >> 8 & 255, tint & 255)
    pen, shade = ImageDraw.Draw(out), lambda by: (*(max(0, min(255, round(c * by))) for c in base), 255)
    pen.rectangle((15, 2, 16, 31), fill=(110, 80, 44, 255))
    pen.rectangle((7, 27, 24, 29), fill=(0, 0, 0, 0))
    pen.rectangle((15, 26, 16, 31), fill=(110, 80, 44, 255))
    pen.rectangle((7, 4, 24, 26), fill=(30, 28, 30, 255))
    for x in range(8, 24):
        pen.line((x, 5, x, 25), fill=shade((1.0, 0.97, 0.9, 0.84, 0.88, 0.95)[(x - 8) % 6]))
    pen.rectangle((6, 2, 25, 4), fill=(134, 98, 54, 255))
    pen.line((6, 4, 25, 4), fill=(84, 60, 32, 255))
    return out


class Pictures:
    """Das Bild zu einem Gegenstand oder Block, wie es ein Menü braucht: ein Pfad unter textures/."""

    def __init__(self, ctx):
        self.ctx, self.models, self.found = ctx, ItemModels(ctx), {}
        self.list = []
        file = ctx.rp / "textures/item_texture.json"
        self.atlas = {**(json.loads(file.read_text(encoding="utf-8"))["texture_data"] if file.exists() else {}), **ctx.item_textures}

    def path(self, java_id: str) -> str:
        space, name = java_id.split(":")
        if space == "minecraft":
            if name in ORES:
                return self.vein(name)
            cloth = DYES.get(name.removesuffix("_banner")) if name.endswith("_banner") else None
            if name != "shield" and cloth is None:
                return ICONS[name]
            save(shield() if cloth is None else banner(cloth), self.ctx.rp / f"textures/kaw/item/minecraft_{name}.png")
            return f"kaw/item/minecraft_{name}"
        if solid := self.solid(name):
            return solid
        if name in INSTEAD:
            return ICONS[INSTEAD[name]]
        flat = self.ctx.rp / f"textures/kaw/item/{name}.png"
        if flat.exists():
            return f"kaw/item/{name}"
        file = self.ctx.bp / f"items/{name}.json"
        if file.exists():
            icon = json.loads(file.read_text(encoding="utf-8"))["minecraft:item"]["components"].get("minecraft:icon")
            key = icon["textures"]["default"] if isinstance(icon, dict) else icon
            if key in self.atlas:
                return self.atlas[key]["textures"].removeprefix("textures/")
        if (self.ctx.rp / f"textures/kaw/item/{name}_icon.png").exists():
            return f"kaw/item/{name}_icon"
        return self.block(name)

    def solid(self, name: str) -> str | None:
        """Würfel und Blöcke, die Bilder von Minecraft borgen (Erze, Werkbänke), wie im Inventar von Java schräg von oben; für das Geborgte stehen eigene Stoffe (STUFFS)."""
        if self.ctx.source(f"assets/{MOD}/items/{name}.json") is None:              # nur in Bedrock: kein Modell, das sich zeichnen ließe
            return None
        shape, tints = self.models.pick(self.models.definition(name), "gui")[0]
        model = self.models.model(shape)
        faces, textures, dyed = next((CUBES[p] for p in model["parents"] if p in CUBES), None), model["textures"], color_of(tints[0]) if tints else None
        stacked = len({(*part["from"], *part["to"]) for part in model["elements"]}) < len(model["elements"])
        if model["elements"]:
            refs = {face["texture"] for part in model["elements"] for face in part["faces"].values()}
            # die Adern eines Erzes liegen genau auf dem Gestein: ein Haar davor, sonst sähe man sie nicht
            model = {**model, "elements": [{**part, "from": [v - 0.02 * i for v in part["from"]], "to": [v + 0.02 * i for v in part["to"]]} for i, part in enumerate(model["elements"])]}
        elif faces:
            refs = {f"#{side}" for side in faces}
            model = {**model, "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": {side: {"texture": f"#{faces[side != 'up']}"} for side in ("up", "north", "south", "east", "west")}}]}
        else:
            return None

        def resolved(ref: str) -> str:
            while ref.startswith("#"):
                ref = textures.get(ref[1:], "?")
            return ref
        borrowed = {ref for ref in map(resolved, refs) if not ref.startswith(f"{MOD}:")}
        if not (borrowed or faces or stacked) or any(ref.split("/")[-1] not in STUFFS for ref in borrowed):
            return None
        from .itemrender import gui_icon

        def painted(ref: str) -> Image.Image:
            image = stuff(*STUFFS[ref.split("/")[-1]], ref) if ref in borrowed else self.models.texture(ref)
            return tint(image, dyed) if faces and ref == resolved(f"#{faces[0]}") else image     # das Gras oben ist grau und bekommt seine Farbe erst hier
        own = SimpleNamespace(texture=painted)
        save(gui_icon(own, {**model, "display": {"gui": TURNED, **model["display"]}}, 64), self.ctx.rp / f"textures/kaw/item/{name}_block.png")
        return f"kaw/item/{name}_block"

    def vein(self, name: str) -> str:
        """Ein Erz von Minecraft, damit es zwischen unseren nicht flach dasteht: unser gemalter Fels, darin die Adern eines unserer Erze in seiner Farbe."""
        from .itemrender import gui_icon
        rock, color, like = ORES[name]
        cube = lambda sheet, by: {"from": [-by] * 3, "to": [16 + by] * 3, "faces": {side: {"texture": sheet} for side in ("up", "north", "south", "east", "west")}}  # noqa: E731
        # (erst grau und hell, dann gefärbt: Licht und Schatten der Adern bleiben)
        plain = self.models.texture(f"{MOD}:block/{like}_ore_overlay")
        grey = ImageOps.autocontrast(plain.convert("L"), mask=plain.getchannel("A").point(lambda a: 255 if a > 127 else 0)).point(lambda v: 110 + v * 145 // 255)
        ore = tint(Image.merge("RGBA", (grey, grey, grey, plain.getchannel("A"))), (color >> 16 & 255, color >> 8 & 255, color & 255))
        own = SimpleNamespace(texture=lambda ref: stuff(*STUFFS[rock], name) if ref == "fels" else ore)
        save(gui_icon(own, {"elements": [cube("fels", 0), cube("adern", 0.02)], "textures": {}, "display": {"gui": TURNED}}, 64), self.ctx.rp / f"textures/kaw/item/minecraft_{name}.png")
        return f"kaw/item/minecraft_{name}"

    def block(self, name: str) -> str:
        """Blöcke mit eigenem Modell zeichnet der Umwandler wie im Inventar, von Würfeln nimmt er eine Seite."""
        ref = self.models.pick(self.models.definition(name), "gui")[0][0]
        model = self.models.model(ref)
        if model["elements"]:
            try:
                return (self.models.icon(name) or "").removeprefix("textures/")
            except FileNotFoundError:
                pass          # ein Teil trägt ein Bild von Minecraft: dann nur eine Seite
        textures = model["textures"]
        found = []
        for side in ("front", "all", "side", "north", "texture", "cross", "end", "top", *textures):
            ref = textures.get(side)
            while isinstance(ref, str) and ref.startswith("#"):
                ref = textures.get(ref[1:])
            if isinstance(ref, str) and ref.startswith(f"{MOD}:"):
                found.append(ref)
        if found:
            # Erze: unten das Gestein, darüber die durchsichtigen Adern
            layers = sorted((self.models.texture(ref) for ref in dict.fromkeys(found)), key=lambda t: t.getextrema()[3][0] < 255)
            image = layers[0].copy()
            for layer in layers[1:]:
                if layer.size == image.size and layer.getextrema()[3][0] < 255:
                    image.alpha_composite(layer)
            save(image, self.ctx.rp / f"textures/kaw/item/{name}_icon.png")
            return f"kaw/item/{name}_icon"
        self.ctx.warn(f"Fortschritte: kein Bild für {name}")
        return "kaw/item/chronicle"

    def __call__(self, java_id: str) -> str:
        if java_id not in self.found:
            path = self.path(java_id)
            if path not in self.list:
                self.list.append(path)
            self.found[java_id] = self.list.index(path)
        return str(self.found[java_id])

"""Bilder für Menüs: zu jedem Gegenstand und Block der Java-Mod ein flaches Bild als Pfad unter textures/ – das vorhandene Inventarbild, das
gezeichnete Modell oder (bei Minecraft) der Name seines Bilds in Bedrock (progress_icons.json: nur Namen, keine Dateien)."""
from __future__ import annotations

import json

from .common import BEDROCK, MOD
from .itemmodel import ItemModels, save

ICONS = json.loads((BEDROCK / "tools/kaw/progress_icons.json").read_text(encoding="utf-8"))
#: Blöcke, deren Bild nur aus Teilen von Minecraft besteht: Ein ähnliches steht dafür
INSTEAD = {"smithing_anvil": "anvil", "wagon_wheel": "barrel", "border_stone": "mossy_cobblestone"}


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
            return ICONS[name]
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

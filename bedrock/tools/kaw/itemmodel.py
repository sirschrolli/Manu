"""Die Gegenstandsmodelle der Java-Mod lesen: welches Modell in welcher Lage (im Inventar, in der Hand, beim Benutzen …), mit allem, was es
von seinen Eltern erbt, und das Bild fürs Inventar."""
import json
from functools import lru_cache

import numpy as np
from PIL import Image

#: Bilder und Haltungen der Eltern-Modelle von Minecraft („item/generated“, „item/handheld“ …) – nur die Zahlen, die die Mod erbt
VANILLA = {
    "item/generated": {"display": {
        "ground": {"translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]}, "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7]},
        "thirdperson_righthand": {"translation": [0, 3, 1], "scale": [0.55, 0.55, 0.55]},
        "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]}}},
}
_HAND = {"thirdperson_righthand": {"rotation": [0, -90, 55], "translation": [0, 4.0, 0.5], "scale": [0.85, 0.85, 0.85]},
         "thirdperson_lefthand": {"rotation": [0, 90, -55], "translation": [0, 4.0, 0.5], "scale": [0.85, 0.85, 0.85]},
         "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
         "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]}}
VANILLA["item/handheld"] = {"parent": "item/generated", "display": _HAND}
VANILLA["item/handheld_rod"] = {"parent": "item/handheld", "display": {
    "thirdperson_righthand": {"rotation": [0, 90, 55], "translation": [0, 4.0, 2.5], "scale": [0.85, 0.85, 0.85]},
    "thirdperson_lefthand": {"rotation": [0, -90, -55], "translation": [0, 4.0, 2.5], "scale": [0.85, 0.85, 0.85]},
    "firstperson_righthand": {"rotation": [0, 90, 25], "translation": [0, 1.6, 0.8], "scale": [0.68, 0.68, 0.68]},
    "firstperson_lefthand": {"rotation": [0, -90, -25], "translation": [0, 1.6, 0.8], "scale": [0.68, 0.68, 0.68]}}}
VANILLA["item/bow"] = {"parent": "item/generated", "display": {
    "thirdperson_righthand": {"rotation": [-80, 260, -40], "translation": [-1, -2, 2.5], "scale": [0.9, 0.9, 0.9]},
    "thirdperson_lefthand": {"rotation": [-80, -280, 40], "translation": [-1, -2, 2.5], "scale": [0.9, 0.9, 0.9]},
    "firstperson_righthand": _HAND["firstperson_righthand"], "firstperson_lefthand": _HAND["firstperson_lefthand"]}}
VANILLA["item/crossbow"] = {"parent": "item/generated", "display": {
    "thirdperson_righthand": {"rotation": [-90, 0, -60], "translation": [2, 0.1, -3], "scale": [0.9, 0.9, 0.9]},
    "thirdperson_lefthand": {"rotation": [-90, 0, 30], "translation": [2, 0.1, -3], "scale": [0.9, 0.9, 0.9]},
    "firstperson_righthand": {"rotation": [-90, 0, -55], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
    "firstperson_lefthand": {"rotation": [-90, 0, 35], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]}}}


class ItemModels:
    def __init__(self, ctx):
        self.ctx = ctx
        self.definition = lru_cache(None)(self._definition)
        self.model = lru_cache(None)(self._model)
        self.texture = lru_cache(256)(self._texture)

    def _definition(self, name: str) -> dict:
        return json.loads(self.ctx.source(f"assets/kingdomsatwar/items/{name}.json").read_text(encoding="utf-8"))["model"]

    def _model(self, ref: str) -> dict:
        """Ein Modell samt Eltern: textures, display, elements und die Kette der Eltern (parents)."""
        space, path = ref.split(":") if ":" in ref else ("minecraft", ref)
        if space == "minecraft":
            raw = VANILLA.get(path, {})
        else:
            file = self.ctx.source(f"assets/{space}/models/{path}.json")
            if file is None:
                self.ctx.warn(f"Modell fehlt: {ref}")
                return {"textures": {}, "display": {}, "elements": [], "parents": [ref]}
            raw = json.loads(file.read_text(encoding="utf-8"))
        base = self.model(raw["parent"]) if "parent" in raw else {"textures": {}, "display": {}, "elements": [], "parents": []}
        return {"textures": {**base["textures"], **raw.get("textures", {})}, "display": {**base["display"], **raw.get("display", {})},
                "elements": raw.get("elements", base["elements"]), "parents": [path] + base["parents"]}

    def pick(self, node: dict, context: str, using=False, stage=None, charged=None) -> list:
        """[(Modell, Farben)] in einer Lage (context: gui, firstperson_righthand …); `using`: wird benutzt, `stage`: 0 bis 1 beim Spannen."""
        kind = node["type"].split(":")[1]
        if kind == "model":
            return [(node["model"], node.get("tints", []))]
        if kind == "trimmed_armor":
            return self.pick(node["base_model"], context, using, stage, charged)
        if kind == "composite":
            return [entry for child in node["models"] for entry in self.pick(child, context, using, stage, charged)]
        if kind == "select":
            value = {"minecraft:display_context": context, "minecraft:charge_type": charged}.get(node["property"])
            for case in node["cases"]:
                if value is not None and value in ([case["when"]] if isinstance(case["when"], str) else case["when"]):
                    return self.pick(case["model"], context, using, stage, charged)
            return self.pick(node["fallback"], context, using, stage, charged)
        if kind == "condition":
            on = node["property"] in ("minecraft:using_item", "minecraft:fishing_rod/cast") and using
            return self.pick(node["on_true" if on else "on_false"], context, using, stage, charged)
        if kind == "range_dispatch":
            chosen = node.get("fallback")
            for entry in sorted(node["entries"], key=lambda e: e["threshold"]):
                if chosen is None or stage is not None and stage >= entry["threshold"]:
                    chosen = entry["model"]
            return self.pick(chosen, context, using, stage, charged)
        raise ValueError(f"Gegenstandsmodell {kind} kennt der Umwandler nicht")

    def _texture(self, ref: str) -> Image.Image:
        path = ref.split(":")[-1]
        file = self.ctx.source(f"assets/kingdomsatwar/textures/{path}.png")
        if file is None:
            raise FileNotFoundError(ref)
        with Image.open(file) as image:
            image = image.convert("RGBA")
        return image.crop((0, 0, image.width, image.width)) if image.height > image.width else image      # bewegte Bilder: das erste

    def icon(self, name: str) -> str | None:
        """Legt das Bild fürs Inventar an und gibt seinen Pfad für Bedrock zurück."""
        layers = []
        for ref, tints in self.pick(self.definition(name), "gui"):
            model = self.model(ref)
            if model["elements"]:
                from .itemrender import gui_icon
                layers.append((gui_icon(self, model), None))
                continue
            for i in range(5):
                if (layer := model["textures"].get(f"layer{i}")) is None:
                    break
                layers.append((layer, color_of(tints[i]) if i < len(tints) else None))
        if not layers:
            self.ctx.warn(f"Gegenstand ohne Bild: {name}")
            return None
        if len(layers) == 1 and isinstance(layers[0][0], str) and layers[0][1] is None:
            source = layers[0][0].split(":")[-1]
            return self.ctx.copy_texture(source, source)
        parts = [tint(self.texture(layer) if isinstance(layer, str) else layer, color) for layer, color in layers]
        size = max(p.width for p in parts)
        image = Image.new("RGBA", (size, size))
        for part in parts:
            image.alpha_composite(part if part.width == size else part.resize((size, size), Image.NEAREST))
        path = f"textures/kaw/item/{name}_icon"
        save(image, self.ctx.rp / (path + ".png"))
        return path


def color_of(source: dict):
    """Der Farbwert, mit dem eine Schicht gefärbt wird (None: gar nicht)."""
    value = source.get("value", source.get("default"))
    if not isinstance(value, int) or value & 0xFFFFFF == 0xFFFFFF:
        return None
    return value >> 16 & 255, value >> 8 & 255, value & 255


def tint(image: Image.Image, color) -> Image.Image:
    if color is None:
        return image
    a = np.asarray(image, dtype=np.float32).copy()
    a[..., :3] *= np.array(color, dtype=np.float32) / 255
    return Image.fromarray(a.round().clip(0, 255).astype(np.uint8), "RGBA")


def save(image: Image.Image, file) -> None:
    """Speichert klein: mit Farbtabelle, wo es ohne Verlust geht."""
    file.parent.mkdir(parents=True, exist_ok=True)
    image.save(file, optimize=True)

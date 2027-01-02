"""Bilder der Blöcke: kopiert, was die Java-Mod hat, färbt und legt zusammen, was Java erst im Spiel färbt oder übereinander zeichnet, und meldet
bewegte Bilder als Flipbook an. Bilder von Minecraft werden nur mit ihrem Pfad genannt, nie kopiert."""
from __future__ import annotations

import json
from functools import cached_property

import numpy as np
from PIL import Image

from . import blockart
from .common import MOD, short

#: Bilder von Minecraft: Name in Java -> Pfad in Bedrock (unter textures/blocks)
VANILLA = {
    "stone": "stone", "deepslate": "deepslate/deepslate", "cut_sandstone": "sandstone_smooth", "sandstone_top": "sandstone_top",
    "sandstone_bottom": "sandstone_bottom", "moss_block": "moss_block", "terracotta": "hardened_clay", "rooted_dirt": "dirt_with_roots",
    "oak_log": "log_oak", "oak_log_top": "log_oak_top", "quartz_block_bottom": "quartz_block_bottom", "calcite": "calcite", "stone_bricks": "stonebrick",
    "obsidian": "obsidian", "stripped_oak_log": "stripped_oak_log", "oak_planks": "planks_oak", "white_wool": "wool_colored_white",
    "red_wool": "wool_colored_red", "purple_wool": "wool_colored_purple", "torch": "torch_on", "netherrack": "netherrack", "barrel_side": "barrel_side",
    "barrel_top": "barrel_top", "stripped_spruce_log": "stripped_spruce_log", "stripped_spruce_log_top": "stripped_spruce_log_top",
    "spruce_log_top": "log_spruce_top", "spruce_planks": "planks_spruce", "end_stone": "end_stone", "bookshelf": "bookshelf",
    "polished_deepslate": "deepslate/polished_deepslate", "deepslate_bricks": "deepslate/deepslate_bricks", "stripped_dark_oak_log": "stripped_dark_oak_log",
    "iron_block": "iron_block", "gold_block": "gold_block", "flowering_azalea_leaves": "azalea_leaves_flowers", "rose_bush_top": "double_plant_rose_top",
    "birch_planks": "planks_birch", "campfire_fire": "campfire", "campfire_log_lit": "campfire_log_lit", "campfire_log": "campfire_log", "anvil": "anvil_base",
    "anvil_top": "anvil_top_damaged_0", "cobblestone": "cobblestone", "tuff": "tuff", "bricks": "brick", "dark_oak_planks": "planks_big_oak",
    "crying_obsidian": "crying_obsidian", "purpur_pillar_side": "purpur_pillar", "purpur_block": "purpur_block",
    "mossy_stone_bricks": "stonebrick_mossy", "dark_oak_log": "log_big_oak", "dark_oak_log_top": "log_big_oak_top", "blackstone": "blackstone",
    "polished_blackstone": "polished_blackstone", "smooth_stone": "stone_slab_top", "white_concrete": "concrete_white", "yellow_concrete": "concrete_yellow",
    "orange_concrete": "concrete_orange", "dirt": "dirt", "dark_prismarine": "prismarine_dark", "candle_lit": "candles/candle_lit",
    "hay_block_side": "hay_block_side", "hay_block_top": "hay_block_top", "flower_pot": "flower_pot", "fire_0": "fire_0", "fire_1": "fire_1",
    "sand": "sand", "mushroom_block_inside": "mushroom_block_inside",
}
#: Bewegte Bilder von Minecraft: Dauer eines Bildes in Ticks und, wo nötig, die Reihenfolge
# Bewegte Bilder, die Minecraft unter diesem Schlüssel selbst schon ablaufen lässt
GAME_KEYS = {"fire_0": "fire_0", "fire_1": "fire_1", "campfire_fire": "campfire_fire", "campfire_log_lit": "campfire_log_lit"}
# Wie viele Ticks ein Bild mindestens steht (siehe `_flipbook`; das erste passende Stück des Namens gilt), und was ganz stillsteht
SLOWER = {"dungeon_gate": 4, "dungeon_exit": 5, "_portal": 4, "tide_gate": 4, "_rift": 4, "flame_altar": 4, "flamme": 4, "static_block": 4, "error_core": 6, "arcane_barrier": 6,
          "giant_kelp": 6, "clockwork": 6, "cauldron": 6, "soul_bell": 6, "tentacles": 8, "_glow": 8, "quicksand": 10, "quagmire": 10}
STILL = ("brew_liquid",)
#: Diese Bilder von Minecraft haben Löcher
VANILLA_CUTOUT = {"torch", "campfire_fire", "candle_lit", "rose_bush_top", "flowering_azalea_leaves", "flower_pot", "fire_0", "fire_1", "campfire_log_lit",
                  "campfire_log"}
#: Bilder von Minecraft, die in Bedrock ganz anders aussehen: dafür eine eigene Zeichnung
DRAWN = {"conduit": ("kraken_core", blockart.kraken_core)}
OPAQUE, CUTOUT, BLEND = 0, 1, 2


class Images:
    def __init__(self, ctx):
        self.ctx, self._keys, self._pixels, self._covers, self._scale = ctx, {}, {}, {}, {}

    # ------------------------------------------------------------------------------------------------ Lesen
    def _file(self, texture: str):
        space, path = texture.split(":")
        return self.ctx.source(f"assets/{MOD}/textures/{path}.png") if space == MOD else None

    def own(self, texture: str) -> bool:
        return texture.startswith(MOD + ":")

    def frames(self, texture: str) -> np.ndarray:
        """Alle Einzelbilder eines unserer Bilder: [Bild, y, x, rgba]."""
        if texture not in self._pixels:
            pixels = np.array(Image.open(self._file(texture)).convert("RGBA"))
            height, size = pixels.shape[:2]
            if self.movement(texture):
                pixels = pixels.reshape(-1, size, size, 4)
            elif height != size:      # der Bildatlas von Bedrock mag nur quadratische Bilder: Rest frei lassen (siehe square)
                pixels = np.pad(pixels, ((0, max(0, size - height)), (0, max(0, height - size)), (0, 0)))[None]
            else:
                pixels = pixels[None]
            self._pixels[texture] = pixels
        return self._pixels[texture]

    def square(self, texture: str, uv: tuple) -> tuple:
        """Der Ausschnitt eines länglichen Bildes auf dem quadratischen."""
        if not self.own(texture):
            return uv
        if texture not in self._scale:
            width, height = Image.open(self._file(texture)).size
            side = max(width, height)
            self._scale[texture] = (1, 1) if self.movement(texture) else (width / side, height / side)
        a, b = self._scale[texture]
        return uv if a == b == 1 else (uv[0] * a, uv[1] * b, uv[2] * a, uv[3] * b)

    def movement(self, texture: str) -> dict | None:
        """Die Angaben zu einem bewegten Bild (frametime, interpolate, frames) oder None."""
        file = self._file(texture)
        meta = file.with_name(file.name + ".mcmeta")
        return json.loads(meta.read_text(encoding="utf-8")).get("animation") if meta.is_file() else None

    # ------------------------------------------------------------------------------------------------ Anmelden
    def key(self, layers, colors: dict | None = None) -> str:
        """Name im Bildatlas für ein oder mehrere übereinanderliegende Bilder; `colors`: Nummer der Färbung -> (r, g, b)."""
        parts = tuple((layer.texture, (colors or {}).get(layer.tint) if layer.tint >= 0 else None) for layer in layers)
        if parts not in self._keys:
            self._keys[parts] = self._register(parts)
        return self._keys[parts]

    def _register(self, parts) -> str:
        ctx = self.ctx
        names = [t.split(":")[1].removeprefix("block/").replace("/", "_") + (f"_{c[0]:02x}{c[1]:02x}{c[2]:02x}" if c else "") for t, c in parts]
        if len(parts) == 1 and not parts[0][1]:
            texture = parts[0][0]
            if self.own(texture):
                if self.square(texture, (0, 0, 16, 16)) != (0, 0, 16, 16):
                    return self.save(names[0], self.frames(texture))
                key = ctx.terrain_texture(names[0], ctx.copy_texture(texture.split(":")[1], "block/" + names[0]))
                move = self.movement(texture)
                if move:
                    self._flipbook(key, f"textures/kaw/block/{names[0]}", move, len(self.frames(texture)))
                return key
            name = texture.split(":")[1].removeprefix("block/")
            if name in DRAWN:
                key, draw = DRAWN[name]
                return self.save(key, draw()[None])
            if name not in VANILLA:
                ctx.warn(f"Bild von Minecraft unbekannt: {texture}")
                name = "stone"
            if name in GAME_KEYS:           # Minecraft bewegt dieses Bild schon selbst: kein zweites Mal ablaufen lassen
                return GAME_KEYS[name]
            return ctx.terrain_texture("mc_" + name, "textures/blocks/" + VANILLA[name])
        # färben und zusammenlegen; das bewegteste Bild gibt den Takt an
        stacks = [self.frames(t).astype(float) for t, _ in parts]
        count, size = max(len(s) for s in stacks), max(s.shape[2] for s in stacks)
        move = next((self.movement(t) for (t, _), s in zip(parts, stacks) if len(s) == count and count > 1), None)
        out = np.zeros((count, size, size, 4))
        for stack, (_, color) in zip(stacks, parts):
            k = size // stack.shape[2]
            if k > 1:
                stack = stack.repeat(k, 1).repeat(k, 2)
            layer = stack[np.arange(count) % len(stack)].copy()
            if color:
                layer[..., :3] *= np.array(color) / 255
            a, b = layer[..., 3:] / 255, out[..., 3:] / 255
            total = a + b * (1 - a)
            out[..., :3] = np.where(total > 0, (layer[..., :3] * a + out[..., :3] * b * (1 - a)) / np.maximum(total, 1e-9), 0)
            out[..., 3:] = total * 255
        name = "__".join(names)
        return self.save(name, np.rint(out).clip(0, 255).astype(np.uint8), move)

    def save(self, name: str, frames: np.ndarray, move: dict | None = None) -> str:
        """Schreibt ein selbst gemachtes Bild und meldet es an."""
        ctx, path = self.ctx, f"textures/kaw/block/{short(name, 56)}"
        if name.startswith(STILL):
            frames = frames[:1]
        file = ctx.rp / (path + ".png")
        file.parent.mkdir(parents=True, exist_ok=True)
        Image.fromarray(frames.reshape(-1, frames.shape[2], 4), "RGBA").save(file, optimize=True)
        key = ctx.terrain_texture(name, path)
        if len(frames) > 1:
            self._flipbook(key, path, move or {}, len(frames))
        return key

    def _flipbook(self, key: str, path: str, move: dict, count: int) -> None:
        """
        Bewegte Blockbilder laufen in Bedrock alle und immer, auch wenn keins davon zu sehen ist, und jedes neue Bild wird samt seinen Verkleinerungen
        in den großen Bildatlas kopiert – mit Überblenden sogar in jedem Augenblick. Auf einem Handy ist das zu spüren. Darum überblendet keins, und
        kein Bild wechselt öfter als nötig (`SLOWER`); die Getränke in Fässern und Kesseln stehen ganz still (`STILL`).
        """
        order = [f["index"] if isinstance(f, dict) else f for f in move.get("frames", ())]
        ticks = max(2, move.get("frametime", 1))
        ticks = max(ticks, next((least for part, least in SLOWER.items() if part in key), 2))
        # (beim Nachbauen über einem fertigen Paket steht das Bild schon in der Liste)
        self.ctx.flipbooks[:] = [f for f in self.ctx.flipbooks if f["atlas_tile"] != key]
        self.ctx.flipbooks.append({"flipbook_texture": path, "atlas_tile": key, "ticks_per_frame": ticks,
                                   **({"frames": order} if order else {}), "blend_frames": False})

    # ------------------------------------------------------------------------------------------------ Durchsichtigkeit
    def alpha(self, layers, uv) -> int:
        """Wie durchsichtig ein Ausschnitt ist: deckend, mit Löchern oder halb durchsichtig."""
        if any(layer.blend for layer in layers):
            return BLEND
        if not self.own(layers[0].texture):
            return CUTOUT if layers[0].texture.split("/")[-1] in VANILLA_CUTOUT else OPAQUE
        pixels = self._cover(tuple(layer.texture for layer in layers if self.own(layer.texture)))
        size = pixels.shape[2] / 16
        u0, u1 = sorted((uv[0], uv[2]))
        v0, v1 = sorted((uv[1], uv[3]))
        part = pixels[:, max(0, int(v0 * size)):max(1, int(np.ceil(v1 * size))), max(0, int(u0 * size)):max(1, int(np.ceil(u1 * size)))]
        if part.size == 0 or (part > 250).all():
            return OPAQUE
        # fast deckende oder fast leere Stellen zählen nicht als halb durchsichtig
        return CUTOUT if ((part > 250) | (part < 5)).all() else BLEND

    def _cover(self, textures: tuple) -> np.ndarray:
        """Deckkraft der übereinanderliegenden Bilder zusammen: [Bild, y, x]."""
        if textures not in self._covers:
            stacks = [self.frames(t)[..., 3] / 255 for t in textures]
            count, size = max(len(s) for s in stacks), max(s.shape[2] for s in stacks)
            free = np.ones((count, size, size))
            for stack in stacks:
                k = size // stack.shape[2]
                free *= 1 - stack.repeat(k, 1).repeat(k, 2)[np.arange(count) % len(stack)]
            self._covers[textures] = (1 - free) * 255
        return self._covers[textures]

    @cached_property
    def empty(self) -> str:
        """Ein leeres Bild für Blöcke, die man nicht sieht."""
        return self.save("leer", np.zeros((1, 16, 16, 4), np.uint8))

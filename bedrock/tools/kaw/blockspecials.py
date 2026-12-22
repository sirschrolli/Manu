"""Blöcke, deren Aussehen sich nicht Zustand für Zustand aus den Java-Modellen ergibt. Je Eintrag eine Funktion (maker, name, props, spec) -> Look."""
from __future__ import annotations

import numpy as np

from . import blockart
from .blockmodels import Element, Face, Layer, natural_uv


def tinted(pixels: np.ndarray, value: int) -> np.ndarray:
    out = pixels.astype(float)
    out[..., :3] *= np.array([value >> 16 & 255, value >> 8 & 255, value & 255]) / 255
    return np.rint(out).astype(np.uint8)


# ==================================================================================================================== Buntglas
def window_layers(images, pattern: str) -> dict:
    """Die drei Schichten eines Musters (eigene Zeichnung oder das Bild der Java-Mod)."""
    if pattern in blockart.WINDOWS:
        return blockart.window(pattern)
    return {k: images.frames(f"kingdomsatwar:block/window/{pattern}_{k}")[0] for k in ("ground", "figure", "lead")}


def _window_sheet(maker, pattern: str, layer: str, dyes: dict) -> str:
    """Ein Bogen mit allen 16 Farben einer Schicht (4 x 4 Felder); beim Grundglas liegt das Blei schon darauf."""
    layers = window_layers(maker.images, pattern)
    sheet = np.zeros((64, 64, 4), np.uint8)
    for i, value in enumerate(dyes.values()):
        tile = tinted(layers[layer], value)
        if layer == "ground":
            lead = layers["lead"]
            tile = np.where(lead[..., 3:] > 0, lead, tile)
        sheet[i // 4 * 16:i // 4 * 16 + 16, i % 4 * 16:i % 4 * 16 + 16] = tile
    return maker.images.save(f"fenster_{pattern}_{'grund' if layer == 'ground' else 'motiv'}", sheet[None])


def window(maker, name: str, props: dict, spec):
    """Buntglasfenster: 12 Muster in 16 x 16 Farben. Statt 3072 Bildern gibt es je Muster zwei Bögen mit allen Farben und in der einen
    Geometrie für jede Farbe zwei Knochen, von denen nur der passende zu sehen ist."""
    from .blockrules import DYES
    from .blocks import Look
    bones, visible = [], {}
    names = list(DYES)
    edge = Face((Layer("kingdomsatwar:block/window/edge"),), (0, 0, 16, 16), ao=False)
    lo, hi = (0, 0, 7.5), (16, 16, 8.5)
    bones.append(("rand", [Element(lo, hi, {s: Face(edge.layers, natural_uv(s, lo, hi), cull=s, ao=False) for s in ("down", "up", "west", "east")})]))
    for i, color in enumerate(names):
        tile = (i % 4 * 4, i // 4 * 4, i % 4 * 4 + 4, i // 4 * 4 + 4)
        back = Face((Layer("#ground"),), tile, ao=False)
        front = Face((Layer("#figure"),), tile, ao=False)
        bones.append((f"g{i}", [Element((0, 0, 8), (16, 16, 8), {"north": back, "south": back})]))
        # das Motiv ein Haar davor; die Bildpunkte beider Schichten überschneiden sich nie
        bones.append((f"f{i}", [Element((0, 0, 8 + d), (16, 16, 8 + d), {side: front}) for side, d in (("north", -0.03), ("south", 0.03))]))
        visible[f"g{i}"] = f"q.block_state('kaw:ground') == '{color}'"
        visible[f"f{i}"] = f"q.block_state('kaw:figure') == '{color}'"
    sheets = {"#ground": _window_sheet(maker, props["pattern"], "ground", DYES), "#figure": _window_sheet(maker, props["pattern"], "figure", DYES)}
    geometry, materials = maker.build("fenster", bones, {}, spec, shared=2, own=sheets, same=True)
    geometry["bone_visibility"] = visible
    turn = (0, 0) if props["axis"] == "x" else (0, -90 % 360)
    return Look(geometry, materials, turn, maker.images.key((Layer(f"kingdomsatwar:block/window/{props['pattern']}_lead"),)))


SPECIAL = {"stained_window": window}

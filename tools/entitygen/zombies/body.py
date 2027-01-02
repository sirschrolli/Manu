"""
Die Zombies mit Gelenken, für Vorschau und Film: dasselbe Modell wie im Spiel (models/undead.py) und dieselben Bilder, an Hüfte, Ellbogen, Knie und
Knöchel geteilt – so wie es im Spiel ``client/model/monster/ZombieJoints`` beim Laden tut. Dazu die Stümpfe für verlorene Glieder.
"""
from __future__ import annotations

from pathlib import Path

import numpy as np
from PIL import Image

from ..geometry import Model
from ..models import undead
from ..stage import Mesh
from .rig import DRIVEN, HIP_Y, PIVOTS, SHIN, THIGH, UPPER, WAIST

ROOT = Path(__file__).resolve().parents[3]
TEXTURES = ROOT / "src/main/resources/assets/kingdomsatwar/textures/entity/undead"
#: Was ein Körperteil verliert, wenn es abfällt: Knochen, die verschwinden, und der Stumpf, der dann zu sehen ist
LOST = {"arm_r": (("arm_r",), ("stump_arm_r",)), "arm_l": (("arm_l",), ("stump_arm_l",)),
        "legs": (("shin_r", "shin_l"), ("stump_leg_r", "stump_leg_l")), "head": (("head",), ("stump_head",))}
STUMPS = tuple(b for _, s in LOST.values() for b in s)
FLESH_V = 64                                 # dort beginnen im Bild der Vorschau die Stümpfe


def _cut(m: Model, bone: str, src, y0: float, y1: float, origin, thin: float = 0.0):
    """Ein Stück (von Zeile ``y0`` bis ``y1``) des Quaders ``src`` an den Knochen ``bone``; ``origin``: seine Ecke darin."""
    w, _, d = src.size
    c = m.cube(bone, origin, (w, y1 - y0, d), inflate=src.inflate - thin)
    c.uv = (src.uv[0], src.uv[1] + int(y0))
    return c


def build() -> Model:
    old = undead.build()
    old.pack()
    cube = {b: old.bones[b].cubes for b in old.bones}
    m = Model("zombie_gelenk", old.tex_w, old.tex_h + 32)
    for name in DRIVEN:
        parent, pivot = PIVOTS[name]
        m.bone(name, parent or "root", pivot=pivot)
    body = cube["body"][0]
    top = HIP_Y - WAIST
    _cut(m, "chest", body, 0, top, (-4, -top, -2))
    _cut(m, "hips", body, top - 1, 12, (-4, top - 1 - HIP_Y, -2), 0.06)
    head = cube["head"][0]
    _cut(m, "head", head, 0, 8, (-4, -8, -4))
    for extra in ("hat", "helm"):
        m.bone(extra, "head")
        for c in cube[extra]:
            m.cube(extra, c.origin, c.size, inflate=c.inflate).uv = c.uv
    for c in cube["jaw"]:
        m.cube("jaw", c.origin, c.size).uv = c.uv
    m.bone("skirt", "hips")
    for c in cube["skirt"]:
        m.cube("skirt", (c.origin[0], c.origin[1] - HIP_Y, c.origin[2]), c.size).uv = c.uv
    for c in cube["robe"]:
        m.cube("robe", (c.origin[0], c.origin[1] - HIP_Y + 1, c.origin[2]), c.size).uv = c.uv
    for side, name in (("r", "right"), ("l", "left")):
        arm, leg = cube[f"{name}_arm"][0], cube[f"{name}_leg"][0]
        a, k = int(UPPER) + 2, int(THIGH)
        _cut(m, f"arm_{side}", arm, 0, a, (-2, -2, -2))
        _cut(m, f"forearm_{side}", arm, a - 1, 12, (-2, -1, -2), 0.06)
        _cut(m, f"thigh_{side}", leg, 0, k, (-2, 0, -2))
        _cut(m, f"shin_{side}", leg, k - 1, k + SHIN, (-2, -1, -2), 0.06)
        _cut(m, f"foot_{side}", leg, k + SHIN - 1, 12, (-2, -1, -2), 0.03)
    # die Stümpfe: eine Scheibe Fleisch, darin der Knochen
    sx = {"r": -1, "l": 1}
    for side, x in sx.items():
        b = f"stump_arm_{side}"
        m.bone(b, "chest", pivot=(x * 3.6, PIVOTS["arm_r"][1][1], 0))
        m.cube(b, (-1.0, -1.6, -1.6), (2, 3, 3)).uv = (0, FLESH_V)
        m.cube(b, (x * 0.8 - 1.0, -0.6, -0.6), (2, 1, 1)).uv = (12, FLESH_V)
        b = f"stump_leg_{side}"
        m.bone(b, f"thigh_{side}", pivot=(0, THIGH, 0))
        m.cube(b, (-1.7, -0.6, -1.7), (3, 1, 3)).uv = (0, FLESH_V + 8)
        m.cube(b, (-0.6, 0.0, -0.6), (1, 2, 1)).uv = (20, FLESH_V)
    m.bone("stump_head", "chest", pivot=(0, -top, 0))
    m.cube("stump_head", (-1.5, -0.6, -1.5), (3, 1, 3)).uv = (0, FLESH_V + 8)
    m.cube("stump_head", (-0.5, -1.8, -0.5), (1, 2, 1)).uv = (20, FLESH_V)
    return m


def texture(variant: str) -> tuple[Image.Image, Image.Image | None]:
    """Das Bild aus der Mod, unten um Fleisch und Knochen der Stümpfe ergänzt (und das Leuchten der Augen)."""
    src = Image.open(TEXTURES / f"{variant}.png").convert("RGBA")
    k = src.width // 128
    img = Image.new("RGBA", (src.width, src.height + 32 * k))
    img.paste(src, (0, 0))
    rng = np.random.default_rng(5)
    a = np.asarray(img).copy()
    flesh = np.array([112, 34, 34]) + rng.integers(-26, 22, (32 * k, src.width, 1)) * np.array([1.0, 0.7, 0.7])
    bone = np.array([214, 204, 178]) + rng.integers(-22, 14, (32 * k, src.width, 1))
    y = src.height
    a[y:, :, :3] = np.clip(flesh, 0, 255)
    a[y:y + 8 * k, 12 * k:, :3] = np.clip(bone, 0, 255)[:8 * k, 12 * k:]
    a[y:, :, 3] = 255
    glow = TEXTURES / f"{variant}_glow.png"
    g = None
    if glow.exists():
        g = Image.new("RGBA", img.size)
        g.paste(Image.open(glow).convert("RGBA"), (0, 0))
    return Image.fromarray(a, "RGBA"), g


def hidden(lost=()) -> set:
    """Welche Knochen nicht zu sehen sind, wenn diese Glieder (``arm_r``, ``arm_l``, ``legs``, ``head``) fehlen."""
    out = set(STUMPS)
    for part in lost:
        gone, stump = LOST[part]
        out |= set(gone)
        out -= set(stump)
    return out


def mesh() -> Mesh:
    return Mesh(build())

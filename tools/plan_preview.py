#!/usr/bin/env python3
"""
Zeichnet Baupläne und Dorfgebäude, ohne das Spiel zu starten: Der Spieltest „plan_dump“ (gametest/PlanDumpGameTests) schreibt, was nach
dem Bauen wirklich dasteht, als Text; dieses Werkzeug setzt daraus mit den echten Modellen und Texturen Bilder zusammen.

    EXTRA_JVM="-Dkingdomsatwar.dump=ORDNER -Dkingdomsatwar.dump.what=town:house" … gametest --tests "kingdomsatwar:plan_dump"
    python3 tools/plan_preview.py ORDNER [--only muster] [--out ORDNER] [--innen] [--spalten 3] [--breite 640] [--jar minecraft.jar]

Je Bauplan ein Bild (vorn links, hinten rechts, mit --innen auch die Innenansichten), dazu Kontaktbögen (bogen_N.jpg). Truhen, Banner und
Schilder zeichnet Minecraft über eigene Modelle; hier stehen dafür einfache Kästen. Das Zeichnen selbst macht tools/plan_preview.c.
"""
from __future__ import annotations

import argparse
import ctypes
import fnmatch
import json
import math
import subprocess
import tempfile
import zipfile
from functools import lru_cache
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
JAR = Path("/home/claude/werk/localenv/libs/work/Manu/Manu/build/moddev/artifacts/minecraft-patched-26.3.0.98.jar")
DIRS = {"down": (0, -1, 0), "up": (0, 1, 0), "north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0)}
# Ecken jeder Fläche (0 = from, 1 = to) in der Reihenfolge von Minecraft
CORNERS = {
    "down": [(0, 0, 1), (0, 0, 0), (1, 0, 0), (1, 0, 1)], "up": [(0, 1, 0), (0, 1, 1), (1, 1, 1), (1, 1, 0)],
    "north": [(1, 1, 0), (1, 0, 0), (0, 0, 0), (0, 1, 0)], "south": [(0, 1, 1), (0, 0, 1), (1, 0, 1), (1, 1, 1)],
    "west": [(0, 1, 0), (0, 0, 0), (0, 0, 1), (0, 1, 1)], "east": [(1, 1, 1), (1, 0, 1), (1, 0, 0), (1, 1, 0)],
}


# ---------------------------------------------------------------------------------------------------------------------------------
# Modelle und Texturen
# ---------------------------------------------------------------------------------------------------------------------------------
class Assets:
    def __init__(self, jar: Path):
        self.zip = zipfile.ZipFile(jar)
        self.names = set(self.zip.namelist())
        self.folders = [ROOT / "src/generated/resources", ROOT / "src/main/resources"]
        self.tex_index: dict[str, int] = {}
        self.tex_data: list[np.ndarray] = []

    def read(self, path: str) -> bytes | None:
        for folder in self.folders:
            f = folder / path
            if f.is_file():
                return f.read_bytes()
        return self.zip.read(path) if path in self.names else None

    @staticmethod
    def split(ident: str) -> tuple[str, str]:
        return tuple(ident.split(":", 1)) if ":" in ident else ("minecraft", ident)  # type: ignore[return-value]

    @lru_cache(maxsize=None)
    def model(self, ident: str) -> dict:
        ns, path = self.split(ident)
        raw = self.read(f"assets/{ns}/models/{path}.json")
        if raw is None:
            return {"textures": {}, "elements": []}
        data = json.loads(raw)
        parent = self.model(data["parent"]) if "parent" in data else {"textures": {}, "elements": []}
        return {"textures": {**parent["textures"], **data.get("textures", {})}, "elements": data.get("elements", parent["elements"])}

    def texture(self, ident: str) -> int:
        if ident in self.tex_index:
            return self.tex_index[ident]
        ns, path = self.split(ident)
        raw = self.read(f"assets/{ns}/textures/{path}.png")
        if raw is None:
            img = np.zeros((16, 16, 4), np.uint8)
            img[...] = (255, 0, 255, 255)
        else:
            import io
            img = np.asarray(Image.open(io.BytesIO(raw)).convert("RGBA"))
            if img.shape[0] > img.shape[1] and self.read(f"assets/{ns}/textures/{path}.png.mcmeta") is not None:
                img = img[:img.shape[1]]
        self.tex_index[ident] = len(self.tex_data)
        self.tex_data.append(np.ascontiguousarray(img))
        return self.tex_index[ident]

    def atlas(self) -> tuple[np.ndarray, np.ndarray]:
        info = []
        off = 0
        for t in self.tex_data:
            info.append((off, t.shape[1], t.shape[0]))
            off += t.size
        return np.concatenate([t.reshape(-1) for t in self.tex_data]), np.array(info, np.int64)


GRASS, FOLIAGE = (0x91 / 255, 0xBD / 255, 0x59 / 255), (0x77 / 255, 0xAB / 255, 0x2F / 255)
WATER = (0x3F / 255, 0x76 / 255, 0xE4 / 255)


def tint_of(name: str) -> tuple[float, float, float]:
    if name.startswith("kingdomsatwar:"):
        return FOLIAGE if "leaves" in name and "ivy" in name else (1.0, 1.0, 1.0)
    n = name.split(":")[1]
    if n == "birch_leaves":
        return 0x80 / 255, 0xA7 / 255, 0x55 / 255
    if n == "spruce_leaves":
        return 0x61 / 255, 0x99 / 255, 0x61 / 255
    if "leaves" in n or n == "vine":
        return FOLIAGE
    if n in ("lily_pad",):
        return 0x20 / 255, 0x80 / 255, 0x30 / 255
    if "water" in n:
        return WATER
    if "stem" in n:
        return 0.6, 0.7, 0.2
    return GRASS


def rot(points: np.ndarray, axis: int, degrees: float, origin=(0.5, 0.5, 0.5)) -> np.ndarray:
    a = math.radians(degrees)
    c, s = math.cos(a), math.sin(a)
    p = points - np.array(origin)
    x, y, z = p[..., 0].copy(), p[..., 1].copy(), p[..., 2].copy()
    if axis == 0:
        y, z = y * c - z * s, y * s + z * c
    elif axis == 1:
        x, z = x * c + z * s, -x * s + z * c
    else:
        x, y = x * c - y * s, x * s + y * c
    return np.stack([x, y, z], -1) + np.array(origin)


class Quads:
    """Die Vierecke eines Blocks: Ecken, Texturkoordinaten, Textur, Abdeckseite, Färbung, Lichtseite."""

    def __init__(self):
        self.pos, self.uv, self.tex, self.cull, self.tint, self.normal, self.trans = [], [], [], [], [], [], []

    def add(self, pos, uv, tex, cull, tint, trans=False):
        n = np.cross(pos[1] - pos[0], pos[2] - pos[1])
        ln = np.linalg.norm(n)
        if ln < 1e-9:
            return
        self.pos.append(pos)
        self.uv.append(uv)
        self.tex.append(tex)
        self.cull.append(cull)
        self.tint.append(tint)
        self.normal.append(n / ln)
        self.trans.append(trans)


def default_uv(face: str, f, t) -> list[float]:
    return {"down": [f[0], 16 - t[2], t[0], 16 - f[2]], "up": [f[0], f[2], t[0], t[2]], "north": [16 - t[0], 16 - t[1], 16 - f[0], 16 - f[1]],
            "south": [f[0], 16 - t[1], t[0], 16 - f[1]], "west": [f[2], 16 - t[1], t[2], 16 - f[1]],
            "east": [16 - t[2], 16 - t[1], 16 - f[2], 16 - f[1]]}[face]


def nearest_dir(v) -> str:
    return max(DIRS, key=lambda d: sum(a * b for a, b in zip(DIRS[d], v)))


def world_uv(face: str, p: np.ndarray) -> np.ndarray:
    x, y, z = p[:, 0] * 16, p[:, 1] * 16, p[:, 2] * 16
    return np.stack({"down": (x, 16 - z), "up": (x, z), "north": (16 - x, 16 - y), "south": (x, 16 - y), "west": (z, 16 - y),
                     "east": (16 - z, 16 - y)}[face], -1)


def bake(assets: Assets, out: Quads, ident: str, rx: float, ry: float, uvlock: bool, tint) -> None:
    model = assets.model(ident)

    def tex(ref) -> str | None:
        for _ in range(12):
            if isinstance(ref, dict):
                ref = ref.get("sprite")
            if ref is None:
                return None
            if not ref.startswith("#"):
                return ref
            ref = model["textures"].get(ref[1:])
        return None

    for el in model["elements"]:
        f, t = np.array(el["from"], float), np.array(el["to"], float)
        for face, d in el.get("faces", {}).items():
            texture = tex(d["texture"])
            if texture is None:
                continue
            ti = assets.texture(texture)
            th, tw = assets.tex_data[ti].shape[:2]
            uv = d.get("uv") or default_uv(face, f, t)
            corners = [(uv[0], uv[1]), (uv[0], uv[3]), (uv[2], uv[3]), (uv[2], uv[1])]
            r = d.get("rotation", 0) // 90
            corners = [corners[(i + r) % 4] for i in range(4)]
            pos = np.array([[(t if c else f)[k] / 16 for k, c in enumerate(cc)] for cc in CORNERS[face]])
            er = el.get("rotation")
            if er:
                origin = [o / 16 for o in er.get("origin", [8, 8, 8])]
                if "axis" in er:
                    axis = "xyz".index(er["axis"])
                    ang = er.get("angle", 0)
                    if er.get("rescale"):
                        s = 1 / math.cos(math.radians(ang))
                        scale = np.array([s, s, s])
                        scale[axis] = 1
                        pos = (pos - origin) * scale + origin
                    pos = rot(pos, axis, ang, origin)
                else:
                    for axis, key in enumerate("xyz"):
                        if er.get(key):
                            pos = rot(pos, axis, er[key], origin)
            if rx:
                pos = rot(pos, 0, -rx)
            if ry:
                pos = rot(pos, 1, -ry)
            cull = d.get("cullface")
            if cull:
                v = np.array([DIRS[cull]], float)
                if rx:
                    v = rot(v, 0, -rx, (0, 0, 0))
                if ry:
                    v = rot(v, 1, -ry, (0, 0, 0))
                cull = nearest_dir(v[0])
            uvs = np.array(corners, float)
            if uvlock and not er and (rx or ry):
                v = rot(rot(np.array([DIRS[face]], float), 0, -rx, (0, 0, 0)), 1, -ry, (0, 0, 0))[0]
                uvs = world_uv(nearest_dir(v), pos)
            uvs = uvs * np.array([tw / 16, th / 16])
            # einen Hauch nach innen, damit am Rand nicht der Nachbarpunkt aufblitzt
            uvs = uvs + (uvs.mean(0) - uvs) * 0.002
            alpha = assets.tex_data[ti][..., 3]
            trans = bool(((alpha > 25) & (alpha < 250)).mean() > 0.2)
            out.add(pos, uvs, ti, cull, tint if d.get("tintindex", -1) >= 0 else (1.0, 1.0, 1.0), trans)


def box(assets: Assets, out: Quads, f, t, texture: str, uv=None, tint=(1.0, 1.0, 1.0), ry: float = 0) -> None:
    """Ein einfacher Kasten (für Truhen, Banner, Schilder)."""
    ti = assets.texture(texture)
    th, tw = assets.tex_data[ti].shape[:2]
    for face in DIRS:
        pos = np.array([[(t if c else f)[k] / 16 for k, c in enumerate(cc)] for cc in CORNERS[face]])
        if ry:
            pos = rot(pos, 1, -ry)
        u = (uv or {}).get(face) or default_uv(face, f, t)
        uvs = np.array([(u[0], u[1]), (u[0], u[3]), (u[2], u[3]), (u[2], u[1])], float) * np.array([tw / 16, th / 16])
        out.add(pos, uvs, ti, None, tint)


YAW = {"north": 0, "east": 90, "south": 180, "west": 270}


def special(assets: Assets, out: Quads, name: str, props: dict[str, str]) -> bool:
    n = name.split(":")[1]
    ry = YAW.get(props.get("facing", "north"), 0)
    if n.endswith("chest") and "ender" not in n:
        # die Truhe: Kasten mit Deckel und Schloss aus der Truhentextur (64 × 64)
        k = 16 / 64
        kind = props.get("type", "single")
        tex = "entity/chest/normal" + ("" if kind == "single" else "_" + kind)
        ns = name.split(":")[0]
        if ns != "minecraft":
            return False
        x0, x1 = (1, 15) if kind == "single" else (0, 15) if kind == "right" else (1, 16)
        w = x1 - x0
        side = {d: [28 * k, 33 * k, (28 + w) * k if d in ("north", "south") else 42 * k, 43 * k] for d in ("north", "south", "west", "east")}
        lid = {d: [28 * k, 14 * k, (28 + w) * k if d in ("north", "south") else 42 * k, 19 * k] for d in ("north", "south", "west", "east")}
        for d in side:
            side[d][1], side[d][3] = side[d][3], side[d][1]
            lid[d][1], lid[d][3] = lid[d][3], lid[d][1]
        side["up"] = side["down"] = [14 * k, 19 * k, (14 + w) * k, 33 * k]
        lid["up"] = lid["down"] = [28 * k, 0, (28 + w) * k, 14 * k]
        box(assets, out, (x0, 0, 1), (x1, 10, 15), tex, side, ry=ry)
        box(assets, out, (x0, 9, 1), (x1, 14, 15), tex, lid, ry=ry)
        if kind == "single":
            box(assets, out, (7, 7, 0), (9, 11, 1), tex, {d: [1 * k, 1 * k, 3 * k, 5 * k] for d in DIRS}, ry=ry)
        return True
    if n.endswith("wall_banner"):
        color = n[:-len("_wall_banner")]
        cloth = f"block/{color}_wool"
        box(assets, out, (1, -12, 13.5), (15, 14, 14.5), cloth, {d: [0, 0, 16, 16] for d in DIRS}, ry=ry)
        box(assets, out, (0, 14, 13), (16, 15, 15), "block/oak_planks", ry=ry)
        return True
    if n.endswith("_banner"):
        color = n[:-len("_banner")]
        ang = int(props.get("rotation", "0")) * 22.5 + 180
        box(assets, out, (7.5, 0, 7.5), (8.5, 28, 8.5), "block/oak_planks", {d: [0, 0, 1, 16] for d in DIRS}, ry=ang)
        box(assets, out, (1, 2, 6.5), (15, 28, 7.5), f"block/{color}_wool", {d: [0, 0, 16, 16] for d in DIRS}, ry=ang)
        return True
    if n in ("water", "lava"):
        level = int(props.get("level", "0"))
        h = 14.2 if level == 0 or level >= 8 else 14.2 * (8 - level) / 8
        ti = assets.texture("block/water_still" if n == "water" else "block/lava_still")
        pos = np.array([[c[0], h / 16, c[2]] for c in CORNERS["up"]], float)
        out.add(pos, np.array([(0, 0), (0, 16), (16, 16), (16, 0)], float) * 0.98, ti, "water", WATER if n == "water" else (1, 1, 1), n == "water")
        return True
    if n == "bell":
        box(assets, out, (5, 6, 5), (11, 13, 11), "block/gold_block")
        box(assets, out, (4, 4, 4), (12, 6, 12), "block/gold_block")
        return False
    return False


def matches(cond: dict | None, props: dict[str, str]) -> bool:
    if cond is None:
        return True
    if "OR" in cond:
        return any(matches(c, props) for c in cond["OR"])
    if "AND" in cond:
        return all(matches(c, props) for c in cond["AND"])
    return all(props.get(k, "") in str(v).lower().split("|") for k, v in cond.items())


def quads_of(assets: Assets, state: str, salt: int = 0) -> Quads:
    name, _, rest = state.partition("[")
    props = dict(p.split("=") for p in rest.rstrip("]").split(",")) if rest else {}
    out = Quads()
    if special(assets, out, name, props):
        return out
    ns, path = Assets.split(name)
    raw = assets.read(f"assets/{ns}/blockstates/{path}.json")
    if raw is None:
        return out
    data = json.loads(raw)
    tint = tint_of(name)
    chosen = []
    if "variants" in data:
        for key, v in data["variants"].items():
            if all(props.get(c.split("=")[0]) == c.split("=")[1] for c in key.split(",") if "=" in c):
                chosen.append(v[salt % len(v)] if isinstance(v, list) else v)
                break
    for part in data.get("multipart", []):
        if matches(part.get("when"), props):
            v = part["apply"]
            chosen.append(v[salt % len(v)] if isinstance(v, list) else v)
    for v in chosen:
        bake(assets, out, v["model"], v.get("x", 0), v.get("y", 0), v.get("uvlock", False), tint)
    return out


# ---------------------------------------------------------------------------------------------------------------------------------
# Szene
# ---------------------------------------------------------------------------------------------------------------------------------
def library() -> ctypes.CDLL:
    src = Path(__file__).with_suffix(".c")
    so = Path(tempfile.gettempdir()) / f"plan_preview_{int(src.stat().st_mtime)}.so"
    if not so.exists():
        subprocess.run(["gcc", "-O3", "-march=native", "-ffast-math", "-shared", "-fPIC", "-o", str(so), str(src), "-lm"], check=True)
    return ctypes.CDLL(str(so))


class Scene:
    def __init__(self, file: Path, assets: Assets, lib: ctypes.CDLL):
        self.assets, self.lib = assets, lib
        self.cams: list[tuple] = []
        self.cost = ""
        self.entrance = None
        palette: dict[int, tuple[int, int, str]] = {}
        blocks: list[tuple[int, int, int, int]] = []
        mode = 0
        for line in file.read_text(encoding="utf-8").splitlines():
            if mode:
                blocks.append(tuple(map(int, line.split())))  # type: ignore[arg-type]
            elif line.startswith("P "):
                _, i, light, solid, state = line.split(" ", 4)
                if state.startswith("minecraft:barrier"):   # der Boden der Testfläche
                    light, solid, state = 0, 1, "minecraft:grass_block[snowy=false]"
                palette[int(i)] = (int(light), int(solid), state)
            elif line.startswith("BOX "):
                self.box = tuple(map(int, line.split()[1:]))
            elif line.startswith("CAM "):
                self.cams.append(tuple(map(int, line.split()[1:])))
            elif line.startswith("COST "):
                self.cost = line[5:]
            elif line.startswith("ENTRANCE "):
                self.entrance = tuple(map(int, line.split()[1:]))
            elif line == "BLOCKS":
                mode = 1
        a = np.array(blocks, np.int32)
        self.lo = a[:, :3].min(0) - 1
        self.dim = a[:, :3].max(0) + 2 - self.lo + np.array([0, 6, 0])
        X, Y, Z = (int(v) for v in self.dim)
        self.opaque = np.zeros((Y, Z, X), np.uint8)
        emit = np.zeros((Y, Z, X), np.uint8)
        self.water = np.zeros((Y, Z, X), np.uint8)
        rel = a[:, :3] - self.lo
        lights = np.array([palette.get(i, (0, 0, ""))[0] for i in range(max(palette) + 1)], np.uint8)
        solids = np.array([palette.get(i, (0, 0, ""))[1] for i in range(max(palette) + 1)], np.uint8)
        waters = np.array(["minecraft:water" in palette.get(i, (0, 0, ""))[2] for i in range(max(palette) + 1)], np.uint8)
        self.opaque[rel[:, 1], rel[:, 2], rel[:, 0]] = solids[a[:, 3]]
        emit[rel[:, 1], rel[:, 2], rel[:, 0]] = lights[a[:, 3]]
        self.water[rel[:, 1], rel[:, 2], rel[:, 0]] = waters[a[:, 3]]
        sky, blk = np.zeros_like(emit), np.zeros_like(emit)
        # am Rand ist kein Himmel über den Nachbarspalten nötig: dort steht nichts
        lib.light(X, Y, Z, self.opaque.ctypes.data_as(ctypes.c_void_p), emit.ctypes.data_as(ctypes.c_void_p),
                  sky.ctypes.data_as(ctypes.c_void_p), blk.ctypes.data_as(ctypes.c_void_p))
        self.sky, self.blk = sky, blk
        pos, uv, tex, tint, normal, trans = [], [], [], [], [], []
        dirs = {k: np.array(v) for k, v in DIRS.items()}
        for i in np.unique(a[:, 3]):
            at = rel[a[:, 3] == i]
            q = quads_of(assets, palette[int(i)][2])
            for p, u, t, c, ti, n, tr in zip(q.pos, q.uv, q.tex, q.cull, q.tint, q.normal, q.trans):
                use = at
                if c == "water":
                    up = at + (0, 1, 0)
                    use = at[self.water[up[:, 1], up[:, 2], up[:, 0]] == 0]
                elif c is not None:
                    o = at + dirs[c]
                    o = np.clip(o, 0, self.dim - 1)
                    use = at[self.opaque[o[:, 1], o[:, 2], o[:, 0]] == 0]
                if not len(use):
                    continue
                pos.append(p[None] + use[:, None, :])
                uv.append(np.repeat(u[None], len(use), 0))
                tex.append(np.full(len(use), t, np.int32))
                tint.append(np.repeat(np.array(ti)[None], len(use), 0))
                normal.append(np.repeat(n[None], len(use), 0))
                trans.append(np.full(len(use), tr))
        self.pos = np.concatenate(pos).astype(np.float64)
        self.uv = np.concatenate(uv).astype(np.float32)
        self.tex = np.concatenate(tex)
        self.tint = np.concatenate(tint).astype(np.float32)
        self.normal = np.concatenate(normal)
        self.trans = np.concatenate(trans)
        self.shade()

    def cell(self, field: np.ndarray, c: np.ndarray, outside) -> np.ndarray:
        """Wert eines Feldes an den Zellen c (…, 3); außerhalb gilt {outside}."""
        inside = np.all((c >= 0) & (c < self.dim), -1)
        k = np.clip(c, 0, self.dim - 1)
        v = field[k[..., 1], k[..., 2], k[..., 0]].astype(np.float32)
        return np.where(inside, v, outside)

    def shade(self) -> None:
        n = self.normal
        base = 0.60 + 0.0 * n[:, 0]
        a = np.abs(n)
        base = (a[:, 0] * 0.68 + a[:, 2] * 0.85 + np.where(n[:, 1] > 0, n[:, 1] * 1.0, -n[:, 1] * 0.55)) / np.maximum(a.sum(1), 1e-6)
        axis = a.argmax(1)
        t1 = np.zeros((len(n), 3))
        t2 = np.zeros((len(n), 3))
        idx = np.arange(len(n))
        t1[idx, (axis + 1) % 3] = 1
        t2[idx, (axis + 2) % 3] = 1
        out = self.pos + n[:, None, :] * 0.02
        # Ecken, die auf einer Blockkante liegen, sehen vier Zellen; Ecken mitten im Block nur ihre eigene
        light = np.zeros(self.pos.shape[:2], np.float32)
        occ = np.zeros_like(light)
        total = np.zeros_like(light)
        for s1 in (-1, 1):
            for s2 in (-1, 1):
                c = np.floor(out + (t1[:, None] * s1 + t2[:, None] * s2) * 0.07).astype(int)
                op = self.cell(self.opaque, c, 0)
                sky, blk = self.cell(self.sky, c, 15), self.cell(self.blk, c, 0)
                l = np.maximum(sky / 15 * 1.0, blk / 15 * 0.92)
                light += np.where(op > 0, 0, l)
                total += np.where(op > 0, 0, 1)
                occ += op
        l = light / np.maximum(total, 1)
        # Flächen mitten im Block, deren Zelle selbst als dicht gilt: die Zelle daneben
        l = np.where(total == 0, 0.35, l)
        l = l / (4 - 3 * l) * 0.65 + l * 0.35
        l = 0.13 + 0.87 * l
        ao = 1 - 0.17 * np.minimum(occ, 3)
        self.light = (base[:, None] * l * ao).astype(np.float32)

    def render(self, eye, target, fov: float, w: int, h: int, sky_bg=True, ss: int = 2) -> Image.Image:
        W, H = w * ss, h * ss
        eye = np.array(eye, float) - self.lo
        target = np.array(target, float) - self.lo
        f = target - eye
        f /= np.linalg.norm(f)
        r = np.cross(f, (0, 1, 0))
        r /= np.linalg.norm(r)
        u = np.cross(r, f)
        p = self.pos - eye
        cam = np.stack([p @ r, p @ u, p @ f], -1).astype(np.float32)
        foc = H / 2 / math.tan(math.radians(fov) / 2)
        zb = np.full((H, W), 1e9, np.float32)
        t = np.linspace(0, 1, H)[:, None, None]
        bg = np.array([126, 171, 240]) * (1 - t) + np.array([206, 224, 246]) * t
        rgb = np.repeat(bg, W, 1).astype(np.uint8).copy()
        atlas, info = self.assets.atlas()
        for tr in (False, True):
            m = self.trans == tr
            if not m.any():
                continue
            order = np.argsort(-cam[m][:, :, 2].mean(1)) if tr else slice(None)
            arr = [np.ascontiguousarray(x[m][order]) for x in (cam, self.uv, self.light, self.tint, self.tex)]
            self.lib.raster(W, H, zb.ctypes.data_as(ctypes.c_void_p), rgb.ctypes.data_as(ctypes.c_void_p), ctypes.c_long(len(arr[0])),
                            *[x.ctypes.data_as(ctypes.c_void_p) for x in arr], atlas.ctypes.data_as(ctypes.c_void_p),
                            info.ctypes.data_as(ctypes.c_void_p), ctypes.c_float(foc), int(tr))
        img = Image.fromarray(rgb)
        return img.resize((w, h), Image.LANCZOS) if ss > 1 else img

    def around(self, yaw: float, pitch: float, w: int, h: int, fov: float = 32, box=None) -> Image.Image:
        """Rundblick auf das ganze Gebäude: aus der Richtung yaw (0 = von vorn), um pitch Grad von oben."""
        x0, y0, z0, x1, y1, z1 = box or self.box
        lo, hi = np.array([x0 - 1, min(y0, 0) if y0 > -3 else 0, z0 - 1], float), np.array([x1 + 2, y1 + 1, z1 + 2], float)
        c = (lo + hi) / 2
        a, b = math.radians(yaw), math.radians(pitch)
        d = np.array([math.sin(a) * math.cos(b), math.sin(b), -math.cos(a) * math.cos(b)])
        f = -d
        r = np.cross(f, (0, 1, 0))
        r /= np.linalg.norm(r)
        u = np.cross(r, f)
        th, tw = math.tan(math.radians(fov) / 2), math.tan(math.radians(fov) / 2) * w / h
        dist = 0.0
        for i in range(8):
            p = np.array([(hi if i >> k & 1 else lo)[k] for k in range(3)]) - c
            dist = max(dist, abs(p @ r) / tw - p @ f, abs(p @ u) / th - p @ f)
        return self.render(c + d * dist * 1.01, c, fov, w, h)

    def inside(self, cam, w: int, h: int) -> Image.Image:
        eye = np.array(cam[:3], float) + (0.5, 1.62, 0.5)
        look = np.array(cam[3:], float) + (0.5, 0.6, 0.5)
        d = look - eye
        eye = eye - d / np.linalg.norm(d) * (0.3, 0, 0.3)
        return self.render(eye, look, 75, w, h)


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("ordner", type=Path)
    ap.add_argument("--only", default="*")
    ap.add_argument("--out", type=Path)
    ap.add_argument("--innen", action="store_true")
    ap.add_argument("--spalten", type=int, default=3)
    ap.add_argument("--zeilen", type=int, default=3)
    ap.add_argument("--breite", type=int, default=640)
    ap.add_argument("--blick", default="-34,14;146,16;-50,38", help="Blickrichtungen yaw,pitch mit ; getrennt")
    ap.add_argument("--kamera", default="", help="weitere Innenansichten: x,y,z,x,y,z (Auge, Blickziel) mit ; getrennt")
    ap.add_argument("--jar", type=Path, default=JAR)
    args = ap.parse_args()
    out = args.out or args.ordner / "bilder"
    out.mkdir(parents=True, exist_ok=True)
    assets, lib = Assets(args.jar), library()
    w, h = args.breite, args.breite * 3 // 4
    tiles = []
    files = sorted(f for f in args.ordner.glob("*.txt") if any(fnmatch.fnmatch(f.stem, p) for p in args.only.split(",")))
    for file in files:
        scene = Scene(file, assets, lib)
        views = [scene.around(*(float(v) for v in b.split(",")), w, h) for b in args.blick.split(";") if b]
        views += [scene.inside([float(v) for v in c.split(",")], w, h) for c in args.kamera.split(";") if c]
        if args.innen:
            views += [scene.inside(c, w, h) for c in scene.cams]
        img = Image.new("RGB", (w * len(views), h))
        for i, v in enumerate(views):
            img.paste(v, (w * i, 0))
        d = ImageDraw.Draw(img)
        d.rectangle((0, 0, 9 * len(file.stem) + 8, 15), fill=(0, 0, 0))
        d.text((4, 2), file.stem, fill=(255, 230, 90))
        img.save(out / f"{file.stem}.png")
        tiles.append(img)
        print(file.stem, scene.box, "Kosten", scene.cost)
    per = args.spalten * args.zeilen
    for n in range(0, len(tiles), per):
        part = tiles[n:n + per]
        tw, th = max(t.width for t in part), h
        sheet = Image.new("RGB", (tw * min(args.spalten, len(part)), th * math.ceil(len(part) / args.spalten)), (20, 20, 24))
        for i, t in enumerate(part):
            sheet.paste(t, (i % args.spalten * tw, i // args.spalten * th))
        sheet.save(out / f"bogen_{n // per}.jpg", quality=88)
        print(out / f"bogen_{n // per}.jpg", sheet.size)


if __name__ == "__main__":
    main()

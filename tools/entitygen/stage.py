"""
Schaubühne für Mob-Modelle: zeichnet sie mit Tiefenpuffer, Perspektive, Minecraft-Licht, Boden und weichem Schatten – in jeder
Haltung, auch als Bildfolge (Film). Dazu das Einbacken der Umgebungsverdeckung in die gemalten Texturen (:func:`bake`).

Gerechnet wird in C (native/render.c, bei Bedarf mit gcc übersetzt). Koordinaten wie im Modell: 16 Einheiten = 1 Block, y nach
unten, der Boden liegt bei y = 24, vorne ist −z.

    mesh = Mesh(model)
    st = Stage(640, 640); st.camera(yaw=25, pitch=8); st.floor()
    st.draw(mesh, texture, glow, pose={"arm_r": Local(matrix)}); st.image().save("bild.png")
"""
from __future__ import annotations

import ctypes
import math
import os
import subprocess
import tempfile
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter

from .geometry import Model, face_rects
from .preview import FACE_NORMALS

_SRC = Path(__file__).with_name("native") / "render.c"
_LIB = None


def lib():
    """Die Zeichenbibliothek (einmal je Stand der Quelle übersetzt)."""
    global _LIB
    if _LIB is None:
        so = Path(tempfile.gettempdir()) / f"kaw_render_{int(_SRC.stat().st_mtime)}_{os.getuid()}.so"
        if not so.exists():
            subprocess.run(["gcc", "-O3", "-march=native", "-shared", "-fPIC", "-o", str(so), str(_SRC), "-lm"], check=True)
        _LIB = ctypes.CDLL(str(so))
    return _LIB


def _p(a):
    return a.ctypes.data_as(ctypes.c_void_p)


# =============================================================================================
# Drehungen
# =============================================================================================

def euler(rx: float, ry: float, rz: float) -> np.ndarray:
    """Wie ein ModelPart in Minecraft (Grad): zuerst x, dann y, dann z."""
    ax, ay, az = math.radians(rx), math.radians(ry), math.radians(rz)
    cx, sx, cy, sy, cz, sz = math.cos(ax), math.sin(ax), math.cos(ay), math.sin(ay), math.cos(az), math.sin(az)
    mx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    my = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    mz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return mz @ my @ mx


def world(model: Model, pose: dict | None = None) -> dict[str, tuple[np.ndarray, np.ndarray]]:
    """Lage jedes Knochens: (Drehung mit Maßstab, Ort). ``pose[knochen] = (Drehung oder None, Versatz oder None)``; die Drehung
    ersetzt die Ruhedrehung, der Versatz kommt zum Drehpunkt dazu."""
    pose = pose or {}
    out = {}

    def walk(b, r, p):
        rot, off = pose.get(b.name, (None, None))
        q = p + r @ (np.array(b.pivot) + (0 if off is None else np.asarray(off)))
        m = r @ (euler(*b.rotation) if rot is None else rot)
        out[b.name] = (m, q)
        for ch in b.children:
            walk(ch, m, q)

    walk(model.root, np.eye(3), np.zeros(3))
    return out


# =============================================================================================
# Netz
# =============================================================================================

_CORNERS = {
    "top": ((0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0)),
    "bottom": ((0, 1, 1), (1, 1, 1), (1, 1, 0), (0, 1, 0)),
    "front": ((0, 0, 0), (1, 0, 0), (1, 1, 0), (0, 1, 0)),
    "back": ((1, 0, 1), (0, 0, 1), (0, 1, 1), (1, 1, 1)),
    "west": ((0, 0, 1), (0, 0, 0), (0, 1, 0), (0, 1, 1)),
    "east": ((1, 0, 0), (1, 0, 1), (1, 1, 1), (1, 1, 0)),
}


class Mesh:
    """Die Flächen eines Modells als Felder (einmal vorbereitet, dann in jeder Haltung schnell gezeichnet)."""

    def __init__(self, model: Model):
        self.model = model
        self.bones = list(model.bones)
        index = {n: i for i, n in enumerate(self.bones)}
        co, no, bo, uv, fl = [], [], [], [], []
        for c in model.all_cubes():
            g = [c.inflate + n for n in c.nudge]
            lo = [c.origin[i] - g[i] for i in range(3)]
            hi = [c.origin[i] + c.size[i] + g[i] for i in range(3)]
            flat = min(hi[i] - lo[i] for i in range(3)) < 1e-4
            for face, (u, v, w, h) in face_rects(c).items():
                if (c.faces and face not in c.faces) or w == 0 or h == 0:
                    continue
                co.append([[(hi if k[i] else lo)[i] for i in range(3)] for k in _CORNERS[face]])
                no.append(FACE_NORMALS[face])
                bo.append(index[c.bone.name])
                uv.append([(u, v), (u + w, v), (u + w, v + h), (u, v + h)])
                fl.append(flat)
        self.corners = np.array(co, dtype=np.float64)
        self.normals = np.array(no, dtype=np.float64)
        self.bone = np.array(bo)
        self.uv = np.array(uv, dtype=np.float64)
        self.flat = np.array(fl)

    def hidden_mask(self, hidden) -> np.ndarray:
        """Flächen aller Knochen in ``hidden`` (samt ihren Kindern)."""
        if not hidden:
            return np.zeros(len(self.bone), dtype=bool)
        off = set()

        def walk(b, inside):
            inside = inside or b.name in hidden
            if inside:
                off.add(b.name)
            for ch in b.children:
                walk(ch, inside)

        walk(self.model.root, False)
        ids = [i for i, n in enumerate(self.bones) if n in off]
        return np.isin(self.bone, ids)


# =============================================================================================
# Bühne
# =============================================================================================

_L0 = np.array([0.2, -1.0, -0.7]) / math.sqrt(0.04 + 1 + 0.49)
_L1 = np.array([-0.2, -1.0, 0.7]) / math.sqrt(0.04 + 1 + 0.49)


def _floor_texture(n: int = 512, seed: int = 3) -> np.ndarray:
    """Steinplatten in Grau (für Vorschaubilder)."""
    rng = np.random.default_rng(seed)
    base = np.full((n, n), 0.0)
    for k, a in ((8, 9.0), (32, 6.0), (128, 4.0)):
        small = Image.fromarray(rng.random((k, k)).astype(np.float32))
        base += (np.asarray(small.resize((n, n), Image.BICUBIC)) - 0.5) * a
    img = np.zeros((n, n, 4), dtype=np.uint8)
    step = n // 16
    tone = rng.random((16, 32)) * 10 - 5
    for y in range(16):
        shift = (y % 2) * step // 2
        for x in range(17):
            x0, x1 = x * step - shift, (x + 1) * step - shift
            base[y * step:(y + 1) * step, max(0, x0):max(0, x1)] += tone[y, x]
            if 0 <= x0 < n:
                base[y * step:(y + 1) * step, x0:x0 + 1] -= 16
        base[y * step:y * step + 1, :] -= 16
    for i, c in enumerate((84, 86, 92)):
        img[..., i] = np.clip(c + base, 0, 255)
    img[..., 3] = 255
    return img


class Stage:
    def __init__(self, width: int, height: int, ss: int = 2, sky=((40, 44, 54), (74, 80, 94))):
        self.w, self.h, self.ss = width, height, ss
        self.W, self.H = width * ss, height * ss
        self.z = np.zeros((self.H, self.W), dtype=np.float32)
        top, bottom = (np.array(c, dtype=np.float32) for c in sky)
        t = np.linspace(0, 1, self.H, dtype=np.float32)[:, None, None]
        self.rgb = np.ascontiguousarray(np.broadcast_to(top * (1 - t) + bottom * t, (self.H, self.W, 3))).astype(np.float32).copy()
        self.camera()

    def camera(self, yaw: float = 25.0, pitch: float = 8.0, dist: float = 5.0, target=(0.0, 7.0, 0.0), fov: float = 34.0):
        """``yaw``: 0 = von vorn, 90 = von seiner linken Seite; ``dist`` in Blöcken; ``target`` in Modelleinheiten."""
        self.cam = euler(pitch, 0, 0) @ euler(0, yaw, 0)
        self.target = np.array(target, dtype=np.float64)
        self.dist = dist * 16.0
        self.f = self.H * 0.5 / math.tan(math.radians(fov) / 2)

    def project(self, pts: np.ndarray) -> np.ndarray:
        q = (pts - self.target) @ self.cam.T
        z = q[..., 2] + self.dist
        z = np.maximum(z, 0.5)
        return np.stack([self.W / 2 + q[..., 0] / z * self.f, self.H / 2 + q[..., 1] / z * self.f, 1.0 / z], axis=-1)

    def _emit(self, corners, uv, light, tex, glow, blend=0, opacity=1.0):
        """corners [n,4,3] Welt, uv [n,4,2] Texel, light [n,3]"""
        if len(corners) == 0:
            return
        s = self.project(corners)
        w = s[..., 2]
        v = np.concatenate([s, (uv[..., 0] * w)[..., None], (uv[..., 1] * w)[..., None]], axis=-1)
        n = len(corners)
        out = np.zeros((n * 2, 19), dtype=np.float32)
        for k, (a, b, c) in enumerate(((0, 1, 2), (0, 2, 3))):
            out[k::2, 0:5], out[k::2, 5:10], out[k::2, 10:15] = v[:, a], v[:, b], v[:, c]
            out[k::2, 15:18] = light
            out[k::2, 18] = opacity
        tex = np.ascontiguousarray(tex)
        g = None if glow is None else np.ascontiguousarray(glow)
        lib().draw(self.W, self.H, _p(self.z), _p(self.rgb), _p(out), n * 2, _p(tex), None if g is None else _p(g),
                   tex.shape[1], tex.shape[0], blend)

    def floor(self, size: float = 9.0, shadows=(), tex=None):
        """Der Boden (``size`` Blöcke im Quadrat); ``shadows``: Weltecken [n,4,3] der Flächen, die Schatten werfen."""
        tex = _floor_texture() if tex is None else tex
        tex = tex.copy()
        n = tex.shape[0]
        half = size * 8.0
        if len(shadows):
            mask = Image.new("L", (n, n), 0)
            from PIL import ImageDraw
            dr = ImageDraw.Draw(mask)
            for quad in shadows:
                pts = []
                for x, y, z in quad:
                    h = 24.0 - y
                    sx, sz = x + h * 0.18, z + h * 0.10            # die Sonne steht hoch, leicht schräg
                    pts.append(((sx + half) / (2 * half) * n, (sz + half) / (2 * half) * n))
                dr.polygon(pts, fill=255)
            m = np.asarray(mask.filter(ImageFilter.GaussianBlur(n / 170)), dtype=np.float32) / 255.0
            tex[..., :3] = (tex[..., :3] * (1 - 0.55 * m[..., None])).astype(np.uint8)
        # in Kacheln, damit nichts hinter die Kamera gerät
        k = 12
        g = np.linspace(-half, half, k + 1)
        t = np.linspace(0, n, k + 1)
        co, uv = [], []
        for i in range(k):
            for j in range(k):
                co.append([(g[i], 24, g[j + 1]), (g[i + 1], 24, g[j + 1]), (g[i + 1], 24, g[j]), (g[i], 24, g[j])])
                uv.append([(t[i], t[j + 1]), (t[i + 1], t[j + 1]), (t[i + 1], t[j]), (t[i], t[j])])
        self._emit(np.array(co, dtype=np.float64), np.array(uv, dtype=np.float64), np.ones((len(co), 3)), tex, None)

    @staticmethod
    def place(mesh: Mesh, pose=None, at=(0.0, 0.0), yaw: float = 0.0, scale: float = 1.0, hidden=()):
        """Weltecken und Normalen eines Modells in einer Haltung (um die Füße gedreht und vergrößert)."""
        tf = world(mesh.model, pose)
        rot = np.stack([tf[b][0] for b in mesh.bones])
        pos = np.stack([tf[b][1] for b in mesh.bones])
        keep = ~mesh.hidden_mask(hidden)
        b = mesh.bone[keep]
        pts = np.einsum("nij,nkj->nki", rot[b], mesh.corners[keep]) + pos[b][:, None, :]
        nrm = np.einsum("nij,nj->ni", rot[b], mesh.normals[keep])
        nrm /= np.maximum(np.linalg.norm(nrm, axis=1, keepdims=True), 1e-9)
        m = euler(0, yaw, 0)
        foot = np.array([0.0, 24.0, 0.0])
        pts = ((pts - foot) * scale) @ m.T + foot + np.array([at[0], 0.0, at[1]])
        return pts, nrm @ m.T, mesh.uv[keep], mesh.flat[keep]

    def draw(self, mesh: Mesh, texture, glow=None, pose=None, at=(0.0, 0.0), yaw=0.0, scale=1.0, hidden=(), light: float = 1.0,
             tint=(1.0, 1.0, 1.0)):
        pts, nrm, uv, flat = self.place(mesh, pose, at, yaw, scale, hidden)
        eye = self.target - self.cam.T @ np.array([0, 0, self.dist])
        front = np.einsum("ni,ni->n", nrm, pts.mean(axis=1) - eye) < 0
        keep = front | flat
        res = texture.width / mesh.model.tex_w
        lit = np.minimum(1.0, 0.4 + 0.6 * (np.maximum(0, nrm @ _L0) + np.maximum(0, nrm @ _L1))) * light
        lit = lit[:, None] * np.array(tint)
        self._emit(pts[keep], uv[keep] * res, lit[keep], np.asarray(texture.convert("RGBA")),
                   None if glow is None else np.asarray(glow.convert("RGBA")))

    def ribbon(self, base, tip, color=(255, 240, 210), opacity: float = 0.75):
        """Die Leuchtspur einer Klinge: base/tip = Folgen von Weltpunkten (älteste zuerst)."""
        n = len(base)
        if n < 2:
            return
        tex = np.zeros((16, 64, 4), dtype=np.uint8)
        a = np.linspace(0, 1, 64)[None, :] ** 1.6 * (0.25 + 0.75 * np.linspace(1, 0, 16)[:, None] ** 0.7)
        tex[..., :3] = color
        tex[..., 3] = np.clip(a * 255, 0, 255)
        b, t = np.array(base, dtype=np.float64), np.array(tip, dtype=np.float64)
        co = np.stack([t[:-1], t[1:], b[1:], b[:-1]], axis=1)
        u = np.linspace(0, 64, n)
        z = np.zeros(n - 1)
        uv = np.stack([np.stack([u[:-1], z], -1), np.stack([u[1:], z], -1), np.stack([u[1:], z + 15.99], -1),
                       np.stack([u[:-1], z + 15.99], -1)], axis=1)
        self._emit(co, uv, np.ones((n - 1, 3)), tex, None, blend=1, opacity=opacity)

    def image(self) -> Image.Image:
        a = np.clip(self.rgb, 0, 255)
        s = self.ss
        if s > 1:
            a = a.reshape(self.h, s, self.w, s, 3).mean(axis=(1, 3))
        return Image.fromarray(a.astype(np.uint8), "RGB")


# =============================================================================================
# Umgebungsverdeckung
# =============================================================================================

def occlusion(model: Model, pose=None, rays: int = 40, reach: float = 5.0, groups: dict[str, tuple[int, int]] | None = None,
              ground: bool = False, hidden=(), skip: bool = False) -> np.ndarray:
    """
    Wie sehr jeder Bildpunkt der Textur durch andere Teile verdeckt ist (0 frei … 1 verdeckt), in der Haltung ``pose``.
    ``groups``: Knochen → (Bits, in denen er Schatten wirft; Bits, von denen er Schatten bekommt) – vererbt sich an seine Kinder;
    ohne Angabe (1, 1). So dunkelt etwa eine Waffe den Leib nicht ab. ``hidden``: Knochen, die gerade nicht zu sehen sind (``skip``: sie werden
    selbst auch nicht gerechnet).
    """
    from .geometry import texel_to_local
    res = getattr(model, "tex_res", 1)
    tf = world(model, pose)
    grp = {}

    def walk(b, g):
        g = (groups or {}).get(b.name, g)
        grp[b.name] = g
        for ch in b.children:
            walk(ch, g)

    walk(model.root, (1, 1))
    gone = set()

    def off(b, inside):
        inside = inside or b.name in hidden
        if inside:
            gone.add(b.name)
        for ch in b.children:
            off(ch, inside)

    off(model.root, False)
    cubes = model.all_cubes()
    boxes, bg = [], []
    for c in cubes:
        r, p = tf[c.bone.name]
        g = c.inflate
        half = np.array([max(0.02, s / 2 + g) for s in c.size])
        mid = p + r @ (np.array(c.origin) + np.array(c.size) / 2)
        boxes.append(np.concatenate([r.T.reshape(-1), mid, half, [np.linalg.norm(half)]]))
        bg.append(0 if c.bone.name in gone else grp[c.bone.name][0])
    pts, nrm, own, pg, where = [], [], [], [], []
    for i, c in enumerate(cubes):
        if skip and c.bone.name in gone:
            continue
        r, p = tf[c.bone.name]
        g = c.inflate
        for face, (u0, v0, fw, fh) in face_rects(c).items():
            if c.faces and face not in c.faces:
                continue
            n = np.array(FACE_NORMALS[face], dtype=float)
            nw = r @ n
            for t in range(fh * res):
                for s in range(fw * res):
                    lp = np.array(texel_to_local(c, face, s, t, res)) + n * (g + 0.02)
                    pts.append(p + r @ lp)
                    nrm.append(nw)
                    own.append(i)
                    pg.append(grp[c.bone.name][1])
                    where.append((v0 * res + t, u0 * res + s))
    if ground:
        boxes.append(np.concatenate([np.eye(3).reshape(-1), [0, 28, 0], [80, 4, 80], [120]]))
        bg.append(1)
    pts = np.ascontiguousarray(np.array(pts, dtype=np.float32))
    nrm = np.ascontiguousarray(np.array(nrm, dtype=np.float32))
    own = np.array(own, dtype=np.int32)
    pg = np.array(pg, dtype=np.int32)
    boxes = np.ascontiguousarray(np.array(boxes, dtype=np.float32))
    bg = np.array(bg, dtype=np.int32)
    out = np.zeros(len(pts), dtype=np.float32)
    lib().occlusion(_p(pts), _p(nrm), _p(own), _p(pg), len(pts), _p(boxes), _p(bg), len(boxes), rays, ctypes.c_float(reach), _p(out))
    img = np.zeros((model.tex_h * res, model.tex_w * res), dtype=np.float32)
    w = np.array(where)
    img[w[:, 0], w[:, 1]] = out
    # Bildpunkte, deren Mitte in einem anderen Quader steckt, sind am Rand oft noch halb zu sehen: Sie bekommen den Wert ihrer Nachbarn
    # auf derselben Fläche (sonst säßen dort schwarze Punkte)
    for c in cubes:
        for u0, v0, fw, fh in face_rects(c).values():
            part = img[v0 * res:(v0 + fh) * res, u0 * res:(u0 + fw) * res]
            inside = part > 0.90
            if not inside.any():
                continue
            if inside.all():
                part[:] = 0.5
                continue
            val = np.where(inside, 0.0, part)
            known = (~inside).astype(np.float32)
            for _ in range(max(part.shape)):
                if known.all():
                    break
                pv, pk = np.pad(val * known, 1), np.pad(known, 1)
                sv = pv[:-2, 1:-1] + pv[2:, 1:-1] + pv[1:-1, :-2] + pv[1:-1, 2:]
                sk = pk[:-2, 1:-1] + pk[2:, 1:-1] + pk[1:-1, :-2] + pk[1:-1, 2:]
                new = (known == 0) & (sk > 0)
                val = np.where(new, sv / np.maximum(sk, 1), val)
                known = np.where(new, 1.0, known).astype(np.float32)
            part[:] = np.where(inside, np.minimum(val + 0.08, 0.9), part)
    return img


def bake(texture: Image.Image, ao: np.ndarray, strength: float = 0.75, tint=(0.90, 0.86, 0.94)) -> Image.Image:
    """Dunkelt die Textur nach der Verdeckung ab (in den Tiefen einen Hauch kühler)."""
    a = np.asarray(texture.convert("RGBA")).astype(np.float32)
    k = np.clip(ao * strength, 0, 0.85)[..., None]
    t = np.array(tint, dtype=np.float32)
    a[..., :3] *= (1 - k) * (1 - (1 - t) * k)
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGBA")

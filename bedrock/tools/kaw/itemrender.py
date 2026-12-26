"""Zeichnet Gegenstandsmodelle der Java-Mod: fürs Inventarbild (Schilde) und als Vergleich für die Vorschau der Haltungen."""
import math

import numpy as np
from PIL import Image

#: Seite eines Quaders: Ecken (0 = from, 1 = to) von links oben im Uhrzeigersinn, von außen gesehen
FACES = {
    "north": ((1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0)), "south": ((0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1)),
    "west": ((0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0)), "east": ((1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1)),
    "up": ((0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)), "down": ((0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0)),
}


def turn(axis: str, degrees: float) -> np.ndarray:
    a = math.radians(degrees)
    c, s = math.cos(a), math.sin(a)
    m = np.eye(4)
    i, j = {"x": (1, 2), "y": (2, 0), "z": (0, 1)}[axis]
    m[i, i], m[i, j], m[j, i], m[j, j] = c, -s, s, c
    return m


def move(x, y, z) -> np.ndarray:
    m = np.eye(4)
    m[:3, 3] = x, y, z
    return m


def scaled(x, y=None, z=None) -> np.ndarray:
    return np.diag([x, x if y is None else y, x if z is None else z, 1.0])


def element_matrix(rotation) -> np.ndarray:
    """Drehung eines Quaders um seinen Ursprung (CuboidRotation: erst x, dann y, dann z)."""
    if not rotation:
        return np.eye(4)
    if "axis" in rotation:
        m = turn(rotation["axis"], rotation["angle"])
    else:
        m = turn("z", rotation.get("z", 0)) @ turn("y", rotation.get("y", 0)) @ turn("x", rotation.get("x", 0))
    if rotation.get("rescale"):
        m = m @ scaled(*(1 / np.abs(m[:3, i]).max() for i in range(3)))
    origin = rotation["origin"]
    return move(*origin) @ m @ move(*(-v for v in origin))


def default_uv(lo, hi, face) -> list:
    x0, y0, z0, x1, y1, z1 = *lo, *hi
    return {"north": [16 - x1, 16 - y1, 16 - x0, 16 - y0], "south": [x0, 16 - y1, x1, 16 - y0], "west": [z0, 16 - y1, z1, 16 - y0],
            "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0], "up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0]}[face]


def display_matrix(display: dict, left=False) -> np.ndarray:
    """ItemTransform.apply: Punkte in Bildpunkten (0 bis 16) -> Blöcke um die Mitte des Gegenstands."""
    side = -1 if left else 1
    t, r, s = display.get("translation", [0, 0, 0]), display.get("rotation", [0, 0, 0]), display.get("scale", [1, 1, 1])
    return move(t[0] / 16 * side, t[1] / 16, t[2] / 16) @ turn("x", r[0]) @ turn("y", r[1] * side) @ turn("z", r[2] * side) @ scaled(*s) @ move(-.5, -.5, -.5) @ scaled(1 / 16)


def quads(models, model: dict, matrix: np.ndarray) -> list:
    """Alle Flächen: (vier Ecken, Texturstellen in Bildpunkten, Bild, Leuchten)."""
    out = []
    for e in model["elements"]:
        lo, hi = np.array(e["from"], float), np.array(e["to"], float)
        m = matrix @ element_matrix(e.get("rotation"))
        for face, spec in e["faces"].items():
            ref = spec["texture"]
            while ref.startswith("#"):
                ref = model["textures"][ref[1:]]
            image = models.texture(ref)
            u0, v0, u1, v1 = (c * image.width / 16 for c in spec.get("uv") or default_uv(lo, hi, face))
            corners = np.array([[*(hi[i] if k[i] else lo[i] for i in range(3)), 1] for k in FACES[face]])
            out.append(((m @ corners.T).T[:, :3], np.array([[u0, v0], [u1, v0], [u1, v1], [u0, v1]]), image, e.get("light_emission", 0) > 7))
    return out


def flat(image: Image.Image) -> dict:
    """Ein flaches Bild als Modell: vorn und hinten das Bild, an den Rändern ein Bildpunkt Tiefe (wie „builtin/generated“)."""
    a = np.asarray(image.convert("RGBA"))[..., 3] > 25
    n = 16 / image.width
    elements = [{"from": [0, 0, 7.5], "to": [16, 16, 8.5], "faces": {"south": {"uv": [0, 0, 16, 16], "texture": "#layer0"}, "north": {"uv": [16, 0, 0, 16], "texture": "#layer0"}}}]
    h, w = a.shape
    for y in range(h):
        for x in range(w):
            if not a[y, x]:
                continue
            uv = [x * n, y * n, (x + 1) * n, (y + 1) * n]
            open_ = {"west": x == 0 or not a[y, x - 1], "east": x == w - 1 or not a[y, x + 1], "up": y == 0 or not a[y - 1, x], "down": y == h - 1 or not a[y + 1, x]}
            faces = {k: {"uv": uv, "texture": "#layer0"} for k, v in open_.items() if v}
            if faces:
                elements.append({"from": [x * n, 16 - (y + 1) * n, 7.5], "to": [(x + 1) * n, 16 - y * n, 8.5], "faces": faces})
    return elements


def draw(faces: list, size, project, light=(0.2, 1.0, 0.7), ambient=0.6, image=None, depth=None):
    """Zeichnet Flächen mit Tiefenpuffer. `project` macht aus Punkten (n, 3) Bildstellen und Tiefe (n, 3), größer = näher; None: nicht zu sehen."""
    w, h = size
    image = np.zeros((h, w, 4)) if image is None else image
    depth = np.full((h, w), -1e9) if depth is None else depth
    light = np.array(light, float) / np.linalg.norm(light)
    for corners, uv, texture, bright in faces:
        normal = np.cross(corners[1] - corners[0], corners[3] - corners[0])
        length = np.linalg.norm(normal)
        p = project(corners)
        if length < 1e-9 or p is None:
            continue
        shade = 1.0 if bright else ambient + (1 - ambient) * abs(float(normal @ light) / length)
        tex = np.asarray(texture, float)
        # zwei Dreiecke, perspektivisch richtig (1/w steht in p[3])
        for tri in ((0, 1, 2), (0, 2, 3)):
            q, t = p[list(tri)], uv[list(tri)]
            (x0, y0), (x1, y1), (x2, y2) = q[:, :2]
            det = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
            if abs(det) < 1e-9:
                continue
            left, right = max(0, int(q[:, 0].min())), min(w, int(q[:, 0].max()) + 2)
            top, bottom = max(0, int(q[:, 1].min())), min(h, int(q[:, 1].max()) + 2)
            if left >= right or top >= bottom:
                continue
            px, py = np.meshgrid(np.arange(left, right) + .5, np.arange(top, bottom) + .5)
            a = ((y1 - y2) * (px - x2) + (x2 - x1) * (py - y2)) / det
            b = ((y2 - y0) * (px - x2) + (x0 - x2) * (py - y2)) / det
            c = 1 - a - b
            inside = (a >= -1e-6) & (b >= -1e-6) & (c >= -1e-6)
            iw = a * q[0, 3] + b * q[1, 3] + c * q[2, 3]
            z = a * q[0, 2] + b * q[1, 2] + c * q[2, 2]
            u = (a * t[0, 0] * q[0, 3] + b * t[1, 0] * q[1, 3] + c * t[2, 0] * q[2, 3]) / iw
            v = (a * t[0, 1] * q[0, 3] + b * t[1, 1] * q[1, 3] + c * t[2, 1] * q[2, 3]) / iw
            color = tex[np.clip(np.floor(v), 0, tex.shape[0] - 1).astype(int), np.clip(np.floor(u), 0, tex.shape[1] - 1).astype(int)]
            inside &= (color[..., 3] > 25) & (z > depth[top:bottom, left:right])
            depth[top:bottom, left:right][inside] = z[inside]
            lit = np.concatenate([color[..., :3] * shade, np.full(color.shape[:2] + (1,), 255.0)], -1)
            image[top:bottom, left:right][inside] = lit[inside]
    return image, depth


def picture(image: np.ndarray) -> Image.Image:
    return Image.fromarray(image.clip(0, 255).astype(np.uint8), "RGBA")


def gui_icon(models, model: dict, size=32) -> Image.Image:
    """Das Bild im Inventar: gedreht, wie es Java zeigt (ohne Perspektive), aber so groß, dass es das Feld füllt; vierfach gerechnet und verkleinert."""
    big = size * 4
    faces = quads(models, model, display_matrix(model["display"].get("gui", {})))
    points = np.concatenate([f[0] for f in faces])[:, :2]
    low, high = points.min(0), points.max(0)
    scale, middle = big * 0.94 / (high - low).max(), (low + high) / 2

    def project(p):
        return np.column_stack([big / 2 + (p[:, 0] - middle[0]) * scale, big / 2 - (p[:, 1] - middle[1]) * scale, p[:, 2], np.ones(len(p))])
    a, _ = draw(faces, (big, big), project)
    a = a.reshape(size, 4, size, 4, 4)
    solid = a[..., 3:4] / 255
    weight = solid.sum((1, 3))
    color = (a[..., :3] * solid).sum((1, 3)) / np.maximum(weight, 1e-6)
    return picture(np.concatenate([color, (weight > 7.5) * 255.0], -1))

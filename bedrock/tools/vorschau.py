"""Zeichnet Bedrock-Modelle ohne das Spiel: Geometrie, Textur und Bewegung, wie Bedrock sie rechnet.

Als Baustein: bild = render(geometrie, textur, pose=…, yaw=…, height=…). Als Programm:
    vorschau.py PAKET wesen[,wesen…] BILD.png [--bewegung idle@0.5] [--spalten 6]
liest PAKET/rp/entity/<wesen>.entity.json samt Modell, Bild und Bewegungen und legt eine Bildtafel an."""
import argparse
import json
import math
import re
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw


def matrix(rotation, order="zyx"):
    x, y, z = (math.radians(float(v)) for v in rotation)
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    # Bedrock dreht in seinen eigenen Achsen: Dieselben Zahlen wie in Java, aber y zeigt nach oben – x- und z-Drehung laufen dadurch andersherum
    rx = np.array([[1, 0, 0], [0, cx, sx], [0, -sx, cx]])
    ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    rz = np.array([[cz, sz, 0], [-sz, cz, 0], [0, 0, 1]])
    return rz @ ry @ rx


def molang(value, env):
    """Zahl oder einfache Formel (math.sin/cos in Grad, query.x, variable.x)."""
    if not isinstance(value, str):
        return float(value)
    text = re.sub(r"(query|variable|q|v)\.([a-z_]+)", lambda m: f"E('{m[2]}')", value.lower()).replace("math.", "M.")

    class M:
        sin = staticmethod(lambda d: math.sin(math.radians(d)))
        cos = staticmethod(lambda d: math.cos(math.radians(d)))
        abs, min, max = abs, min, max
        pow = staticmethod(pow)
        clamp = staticmethod(lambda v, a, b: max(a, min(b, v)))
    return float(eval(text, {"__builtins__": {}}, {"M": M, "E": lambda n: env.get(n, 0.0)}))


def at_time(channel, t, env):
    """Wert eines Kanals ([x,y,z] oder Schlüsselbilder) zur Zeit t."""
    if not isinstance(channel, dict):
        channel = channel if isinstance(channel, list) else [channel] * 3
        return np.array([molang(v, env) for v in channel])
    keys = sorted((float(k), v) for k, v in channel.items())
    value = lambda v: np.array([molang(x, env) for x in (v if isinstance(v, list) else [v] * 3)])
    if t <= keys[0][0]:
        return value(keys[0][1])
    for (a, va), (b, vb) in zip(keys, keys[1:]):
        if t <= b:
            f = (t - a) / (b - a)
            return value(va) * (1 - f) + value(vb) * f
    return value(keys[-1][1])


def pose_of(animations, env):
    """Mehrere (Animation, Zeit, Gewicht) zusammengezählt: { knochen: (drehung, versatz, maßstab) }."""
    out = {}
    for animation, t, weight in animations:
        for bone, channels in animation.get("bones", {}).items():
            r, p, s = out.get(bone, (np.zeros(3), np.zeros(3), np.ones(3)))
            if "rotation" in channels:
                r = r + at_time(channels["rotation"], t, env) * weight
            if "position" in channels:
                p = p + at_time(channels["position"], t, env) * weight
            if "scale" in channels:
                s = s * (1 + (at_time(channels["scale"], t, env) - 1) * weight)
            out[bone] = (r, p, s)
    return out


FACES = {  # Seite: Ecken (0 = kleiner Wert) in der Reihenfolge Textur links oben, rechts oben, rechts unten, links unten
    "north": [(0, 1, 0), (1, 1, 0), (1, 0, 0), (0, 0, 0)], "south": [(1, 1, 1), (0, 1, 1), (0, 0, 1), (1, 0, 1)],
    "east": [(0, 1, 1), (0, 1, 0), (0, 0, 0), (0, 0, 1)], "west": [(1, 1, 0), (1, 1, 1), (1, 0, 1), (1, 0, 0)],
    "up": [(0, 1, 1), (1, 1, 1), (1, 1, 0), (0, 1, 0)], "down": [(0, 0, 0), (1, 0, 0), (1, 0, 1), (0, 0, 1)]}


def quads(geometry, pose=None, hidden=()):
    """Alle Flächen als (4 Ecken, 4 Texturstellen)."""
    pose = pose or {}
    world, out = {}, []
    bones = {b["name"]: b for b in geometry["bones"]}

    def place(name):
        if name in world:
            return world[name]
        b = bones[name]
        base = place(b["parent"]) if b.get("parent") in bones else np.eye(4)
        r, p, s = pose.get(name, (np.zeros(3), np.zeros(3), np.ones(3)))
        pivot = np.array(b.get("pivot", [0, 0, 0]), float)
        m = np.eye(4)
        m[:3, :3] = matrix(np.array(b.get("rotation", [0, 0, 0]), float) + r) * s
        m[:3, 3] = pivot + p - m[:3, :3] @ pivot
        world[name] = base @ m
        return world[name]

    gone = set(hidden)
    for name, b in bones.items():
        m = place(name)
        if name in gone:
            continue
        for c in b.get("cubes", []):
            g = c.get("inflate", b.get("inflate", 0))
            lo = np.array(c["origin"], float) - g
            hi = np.array(c["origin"], float) + np.array(c["size"], float) + g
            w, h, d = c["size"]
            uv = c["uv"]
            if not isinstance(uv, dict):
                u, v = uv
                uv = {"east": (u, v + d, d, h), "north": (u + d, v + d, w, h), "west": (u + d + w, v + d, d, h), "south": (u + 2 * d + w, v + d, w, h),
                      "up": (u + d, v, w, d), "down": (u + d + w, v + d, w, -d)}
                if c.get("mirror", b.get("mirror")):
                    uv = {k: (a + e, f, -e, i) for k, (a, f, e, i) in uv.items()}
                    uv["east"], uv["west"] = uv["west"], uv["east"]
            else:
                uv = {k: (*x["uv"], *x.get("uv_size", (w, h))) for k, x in uv.items()}
            turn = np.eye(4)
            if "rotation" in c:
                pv = np.array(c.get("pivot", [0, 0, 0]), float)
                turn[:3, :3] = matrix(c["rotation"])
                turn[:3, 3] = pv - turn[:3, :3] @ pv
            for face, (u, v, du, dv) in uv.items():
                corners = np.array([[hi[i] if k[i] else lo[i] for i in range(3)] + [1] for k in FACES[face]], float)
                out.append(((m @ turn @ corners.T).T[:, :3], np.array([[u, v], [u + du, v], [u + du, v + dv], [u, v + dv]], float)))
    return out


def render(geometry, texture, pose=None, yaw=35, pitch=18, size=(220, 220), hidden=(), scale=None, center=None):
    """Zeichnet schräg von vorn (yaw 0: der Blick genau ins Gesicht)."""
    g = geometry["minecraft:geometry"][0] if "minecraft:geometry" in geometry else geometry
    tw, th = g["description"]["texture_width"], g["description"]["texture_height"]
    tex = np.asarray(texture.convert("RGBA"), float)
    a, b = math.radians(yaw), math.radians(pitch)
    # Betrachter steht vor dem Wesen (negatives z); rechts im Bild ist seine linke Seite (positives x)
    ry = np.array([[math.cos(a), 0, math.sin(a)], [0, 1, 0], [-math.sin(a), 0, math.cos(a)]])
    rx = np.array([[1, 0, 0], [0, math.cos(b), math.sin(b)], [0, -math.sin(b), math.cos(b)]])
    view = rx @ ry
    flaechen = [(q @ view.T, uv) for q, uv in quads(g, pose, hidden)]
    W, H = size
    image, depth = np.zeros((H, W, 4)), np.full((H, W), 1e9)
    if not flaechen:
        return Image.fromarray(image.astype(np.uint8))
    pts = np.concatenate([q for q, _ in flaechen])
    if scale is None:
        ext = pts.max(0) - pts.min(0)
        scale = min(W * 0.9 / max(ext[0], 1), H * 0.9 / max(ext[1], 1))
    if center is None:
        center = (pts.max(0) + pts.min(0)) / 2
    light = np.array([-0.35, 0.8, -0.5])
    light /= np.linalg.norm(light)
    for q, uv in flaechen:
        x, y, z = (q[:, 0] - center[0]) * scale + W / 2, H / 2 - (q[:, 1] - center[1]) * scale, q[:, 2]
        n = np.cross(q[1] - q[0], q[3] - q[0])
        ln = np.linalg.norm(n)
        if ln < 1e-9:
            continue
        shade = 0.62 + 0.38 * abs(float(n @ light) / ln)
        ex, ey = np.array([x[1] - x[0], y[1] - y[0]]), np.array([x[3] - x[0], y[3] - y[0]])
        det = ex[0] * ey[1] - ex[1] * ey[0]
        if abs(det) < 1e-6:
            continue
        x0, x1, y0, y1 = max(0, int(x.min())), min(W, int(x.max()) + 2), max(0, int(y.min())), min(H, int(y.max()) + 2)
        if x0 >= x1 or y0 >= y1:
            continue
        px, py = np.meshgrid(np.arange(x0, x1) + .5, np.arange(y0, y1) + .5)
        s = ((px - x[0]) * ey[1] - (py - y[0]) * ey[0]) / det
        t = ((py - y[0]) * ex[0] - (px - x[0]) * ex[1]) / det
        ok = (s >= 0) & (s <= 1) & (t >= 0) & (t <= 1)
        zz = z[0] + s * (z[1] - z[0]) + t * (z[3] - z[0])
        u = uv[0, 0] + s * (uv[1, 0] - uv[0, 0]) + t * (uv[3, 0] - uv[0, 0])
        v = uv[0, 1] + s * (uv[1, 1] - uv[0, 1]) + t * (uv[3, 1] - uv[0, 1])
        ui = np.clip((u / tw * tex.shape[1]).astype(int), 0, tex.shape[1] - 1)
        vi = np.clip((v / th * tex.shape[0]).astype(int), 0, tex.shape[0] - 1)
        c = tex[vi, ui]
        ok &= (c[..., 3] > 25) & (zz < depth[y0:y1, x0:x1])
        depth[y0:y1, x0:x1][ok] = zz[ok]
        c = np.concatenate([c[..., :3] * shade, np.full(c.shape[:2] + (1,), 255.0)], -1)
        image[y0:y1, x0:x1][ok] = c[ok]
    return Image.fromarray(np.clip(image, 0, 255).astype(np.uint8), "RGBA")


def truth(text, look, poses, kind=bool):
    """Rechnet eine Bedingung der Zeichensteuerung aus (oder mit `kind` eine Zahl): Gestalt und Haltungen gelten, alles andere ist 0."""
    text = str(text).lower().replace("query.property('kingdomsatwar:look')", str(look)).replace("query.property('kingdomsatwar:poses')", str(poses))
    text = text.replace("query.any(", "ANY(").replace("math.mod(", "MOD(").replace("math.floor(", "INT(")
    text = re.sub(r"(query|variable|q|v)\.[a-z_]+(\([^()]*\))?", "0", text)
    text = text.replace("&&", " and ").replace("||", " or ").replace("!=", "≠").replace("!", " not ").replace("≠", "!=").replace("true", "1").replace("false", "0")
    try:
        return kind(eval(text.strip(), {"__builtins__": {}}, {"MOD": lambda n, m: n % m, "INT": int, "ANY": lambda x, *rest: x in rest}))
    except Exception:
        return kind(1)


def load(paket, name, look=0, poses=0):
    """Modell, Bild und Bewegungen eines Wesens aus dem fertigen Ressourcenpaket – und welche Teile es in dieser Gestalt nicht zeigt."""
    rp = Path(paket) / "rp"
    d = json.loads((rp / f"entity/{name}.entity.json").read_text())["minecraft:client_entity"]["description"]
    geo = next(json.loads(f.read_text()) for f in [rp / f"models/entity/{name}.geo.json"] if f.exists())
    textures = list(d["textures"].values())
    tex = Image.open(rp / (textures[0] + ".png"))
    clips, hidden = {}, []
    file = rp / f"animations/{name}.animation.json"
    if file.exists():
        clips = {k.split(".")[-1]: v for k, v in json.loads(file.read_text())["animations"].items()}
    file = rp / f"render_controllers/{name}.render_controllers.json"
    if file.exists():
        first = next(iter(json.loads(file.read_text())["render_controllers"].values()))
        # je Gestalt ein eigenes Modell (kaw/weld.py): Eine Zahl wählt es aus
        if chosen := re.fullmatch(r"(?i)(array\.\w+)\[(.*)\]", str(first.get("geometry", ""))):
            shapes = next((v for k, v in first.get("arrays", {}).get("geometries", {}).items() if k.lower() == chosen[1].lower()), [])
            name_ = shapes[int(truth(chosen[2], look, poses, float)) % len(shapes)].split(".")[-1] if shapes else ""
            shape = d["geometry"].get(name_)
            geo["minecraft:geometry"].sort(key=lambda g: g["description"]["identifier"] != shape)
        rules = [(k, v) for part in first.get("part_visibility", []) for k, v in part.items()]
        for bone in (b["name"] for b in geo["minecraft:geometry"][0]["bones"]):
            shown = True
            for pattern, condition in rules:
                if re.fullmatch(pattern.replace("*", ".*"), bone):
                    shown = truth(condition, look, poses)
            if not shown:
                hidden.append(bone)
        for table in first.get("arrays", {}).get("textures", {}).values():
            pick = table[look % len(table)].split(".")[-1]
            if pick in d["textures"] and (rp / (d["textures"][pick] + ".png")).exists():
                tex = Image.open(rp / (d["textures"][pick] + ".png"))
            break
    return geo, tex, clips, d, hidden


def main():
    p = argparse.ArgumentParser()
    p.add_argument("paket"), p.add_argument("wesen"), p.add_argument("bild")
    p.add_argument("--bewegung", default="idle@0"), p.add_argument("--spalten", type=int, default=6), p.add_argument("--yaw", type=float, default=35)
    p.add_argument("--groesse", type=int, default=220), p.add_argument("--gestalt", type=int, default=0), p.add_argument("--haltungen", type=int, default=0)
    a = p.parse_args()
    names, tiles, n = a.wesen.split(","), [], a.groesse
    for name in names:
        geo, tex, clips, d, hidden = load(a.paket, name, a.gestalt, a.haltungen)
        for schritt in a.bewegung.split("|"):
            env, teile = {}, []
            for stueck in schritt.split("+"):
                clip, _, t = stueck.partition("@")
                t = float(t or 0)
                env.update({"life_time": t} if clip == "idle" else {})
                if clip in clips:
                    teile.append((clips[clip], t, 1.0))
            tile = Image.new("RGBA", (n, n + 14), (43, 39, 51, 255))
            tile.alpha_composite(render(geo, tex, pose_of(teile, env), a.yaw, size=(n, n), hidden=hidden))
            ImageDraw.Draw(tile).text((4, n), f"{name} {schritt}"[:40], fill=(230, 220, 190))
            tiles.append(tile)
    cols = min(a.spalten, len(tiles))
    sheet = Image.new("RGB", (cols * n, -(-len(tiles) // cols) * (n + 14)), (43, 39, 51))
    for i, tile in enumerate(tiles):
        sheet.paste(tile.convert("RGB"), (i % cols * n, i // cols * (n + 14)))
    sheet.save(a.bild)
    print(a.bild, sheet.size)


if __name__ == "__main__":
    main()

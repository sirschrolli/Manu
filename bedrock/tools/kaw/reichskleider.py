"""Kleider und Farben der Herrscher und Truppen. In Java stehen in ihren Bildern keine Farben, sondern je Bildpunkt eine Tonleiter („Stahl“, „Haar“, „Feld des
Wappens“) und eine Stelle darauf; gemischt wird erst im Spiel, für jedes Reich einmal (LordTextures, TroopTextures). Bedrock kann das nicht. Hier stehen die Bilder
fertig im Paket – in zwei Schichten, damit aus zwanzig Wappen mal allen Rüstungen nicht tausend große Bilder werden:

    stoff   was in den Farben des Reichs steht (Feld, Zeichen, Rand, Wappen): je Wappen ein kleines Bild
    rest    Haut, Haar, Stahl, Leder, Pelz: wenige feste Sätze, die zueinander passen

Jede Schicht ist ein eigenes Modell mit denselben Quadern, aber nur den Seiten, auf denen etwas von ihr zu sehen ist, und einem eigenen, eng gepackten Bild. Kommt auf
einer Seite beides vor, hat jede Schicht nur ihre Bildpunkte; sie liegen genau aufeinander und verdecken sich nie."""
import struct

import numpy as np
from PIL import Image

from . import heraldry, javageo, rig, weld

MAGIC = 0x4B474531
#: Für diese Farben gibt es Tonleitern; die anderen werden, was Java daraus macht (LordTraits.dye)
OTHER = {"brown": "red"}
CLOTH = (20, 40)                                                          # das Tuch eines Banners in Feldern


# ------------------------------------------------------------------------------------------- Modelle


def wardrobe(path) -> tuple:
    """Liest eine .geo-Datei (tools/entitygen/rulers/truppen_export.py): (Größe des Bilds in Einheiten, Teile wie in javageo.parts)."""
    raw, at = path.read_bytes(), 0

    def take(fmt):
        nonlocal at
        out = struct.unpack_from(">" + fmt, raw, at)
        at += struct.calcsize(">" + fmt)
        return out
    if take("i")[0] != MAGIC:
        raise ValueError(f"kein Modell: {path}")
    (width, height, count), parts = take("HHH"), []
    for _ in range(count):
        length, = take("H")
        name = raw[at:at + length].decode()
        at += length
        (parent,), pose, (number,), cubes = take("h"), take("6f"), take("H"), []
        for _ in range(number):
            (u, v), (x, y, z), (w, h, d), grow = take("HH"), take("3f"), take("HHH"), take("3f")
            cubes.append(javageo._box(u, v, (x, y, z, w, h, d), grow, False, (width, height)))
        parts.append({"name": name, "parent": parts[parent]["name"] if parent >= 0 else None, "at": list(pose[:3]), "rot": list(pose[3:]), "cubes": cubes})
    return (width, height), parts


# ------------------------------------------------------------------------------------------- Farben


def fine(ramp) -> np.ndarray:
    """256 Stufen einer Tonleiter aus wenigen Farben (LordTextures.fine)."""
    stops = np.array([[int(c[1:][i:i + 2], 16) for i in (0, 2, 4)] for c in ramp], float)
    x = np.arange(256) / 255 * (len(stops) - 1)
    k = np.minimum(x.astype(int), len(stops) - 2)
    return np.floor(stops[k] + (stops[k + 1] - stops[k]) * (x - k)[:, None] + 0.5)


def dye(data, color) -> str:
    return color if color in data["ramps"]["field"] else OTHER.get(color, "white")


def arms(data, emblems, coat, field) -> np.ndarray:
    """Das Wappen auf dem Tuch: je Feld (40 hoch, 20 breit) die Tonleiter seiner Farbe."""
    w, h = CLOTH
    out = np.tile(fine(data["ramps"]["field"][dye(data, field)]), (h, w, 1, 1))
    layers = [*coat["layers"], *([("minecraft:border", coat["border"])] if coat["border"] else [])]
    for pattern, color in layers:
        name = pattern.split(":")[1]
        where = heraldry.shape(name, w, h)
        if name == "border":
            where = np.ones((h, w), bool)
            where[2:-2, 2:-2] = False
        elif where is None:
            mark = np.array(Image.open(emblems.ctx.source(f"assets/kingdomsatwar/textures/entity/banner/{name}.png")).convert("RGBA").crop((1, 1, 1 + w, 1 + h))) if name != "sword" else None
            if mark is None:
                part = emblems.sized(name, round(w * 0.68), round(h * 0.56))[..., 1] > 0
                where = np.zeros((h, w), bool)
                y, x = round(h * 0.42 - part.shape[0] / 2), round((w - part.shape[1]) / 2)
                where[y:y + part.shape[0], x:x + part.shape[1]] = part
            else:
                where = mark[..., 3] > 127
        out[where] = fine(data["ramps"]["field"][dye(data, color)])
    return out


class Coded:
    """Ein kodiertes Bilderpaar der Java-Mod."""

    def __init__(self, ctx, data, path):
        self.data = data
        self.a, self.b = (np.array(Image.open(ctx.source(f"assets/kingdomsatwar/textures/entity/{path}_{x}.png")).convert("RGBA")).astype(int) for x in "ab")
        self.seen = self.a[..., 3] > 0
        keys = data["keys"]
        self.stuff = self.seen & np.isin(self.a[..., 0], [*(keys.index(k) for k in ("field", "charge", "border")), data["crest"]])

    def paint(self, chosen: dict, cloth=None) -> np.ndarray:
        """Das fertige Bild (h, w, 4): `chosen` nennt je Tonleiter die Wahl, `cloth` das Wappen (arms)."""
        data, a, b = self.data, self.a, self.b
        ramps = []
        for key in data["keys"]:
            kind = data["choices"].get(key)
            ramps.append(fine(data["ramps"][kind][chosen[key]] if kind and key in chosen else data["fixed"].get(key) or data["ramps"][kind][next(iter(data["ramps"][kind]))]))
        ramps, last = np.stack(ramps), len(ramps) - 1
        out = ramps[np.minimum(a[..., 0], last), a[..., 1]]
        share = (b[..., 2] / 255)[..., None]
        crest = a[..., 0] == data["crest"]
        mixed = (b[..., 2] > 0) & ~crest
        out = np.where(mixed[..., None], np.floor(out + (ramps[np.minimum(b[..., 0], last), b[..., 1]] - out) * share + 0.5), out)
        if cloth is not None:
            w, h = CLOTH
            out[crest] = cloth[np.minimum(h - 1, b[..., 0][crest] * h >> 8), np.minimum(w - 1, a[..., 1][crest] * w >> 8), b[..., 1][crest]]
        light = a[..., 2] / 128
        dark = 1 - np.minimum(light, 1)                                  # in den Tiefen einen Hauch kühler
        out = np.stack([out[..., 0] * light * (1 - 0.05 * dark), out[..., 1] * light * (1 - 0.08 * dark), out[..., 2] * light], -1)
        out = np.dstack([np.clip(np.floor(out + 0.5), 0, 255), np.where(self.seen, 255, 0)])
        out[~self.seen] = 0
        return out.astype(np.uint8)


# ------------------------------------------------------------------------------------------- Schichten


class Sheet:
    """Ein eng gepacktes Bild: nimmt Rechtecke aus einem großen auf und weiß danach, wo sie liegen."""

    def __init__(self):
        self.where = {}

    def add(self, rect):
        self.where.setdefault(rect, None)

    def pack(self):
        rects = sorted(self.where, key=lambda r: (-r[3], -r[2], r))
        area = sum(r[2] * r[3] for r in rects)
        best = None
        for width in range(64, 1025, 32):
            if width < max((r[2] for r in rects), default=1) or width * 1024 < area:
                continue
            x = y = high = 0
            place = {}
            for r in rects:
                if x + r[2] > width:
                    x, y, high = 0, y + high, 0
                place[r] = (x, y)
                x, high = x + r[2], max(high, r[3])
            height = (y + high + 7) // 8 * 8
            if best is None or (width * height * (1 + 0.15 * max(width / height, height / width))) < best[0]:
                best = width * height * (1 + 0.15 * max(width / height, height / width)), width, height, place
        _, self.width, self.height, self.where = best
        return self

    def cut(self, image, mask) -> np.ndarray:
        """Die Bildpunkte unter `mask`, umgepackt."""
        out = np.zeros((self.height, self.width, 4), np.uint8)
        whole = image * mask[..., None]
        for (x, y, w, h), (tx, ty) in self.where.items():
            out[ty:ty + h, tx:tx + w] = whole[y:y + h, x:x + w]
        return out


def melt(geometry, keep) -> set:
    """Schmilzt alles, was sich an diesen Modellen nie von selbst rührt, in das ein, woran es hängt (wie weld.py; hier weiß man es genau): `keep` bleiben eigene
    Knochen, also was sich bewegt und was mal zu sehen ist und mal nicht. Gibt die Namen der Knochen mit Quadern zurück."""
    bones = geometry["minecraft:geometry"][0]["bones"]
    names = {b["name"]: b for b in bones}
    for b in list(reversed(bones)):
        into = names.get(b.get("parent"))
        below = [c for c in bones if c.get("parent") == b["name"]]
        if into is None or b["name"] in keep or below and any(b.get("rotation", ())):
            continue
        weld.absorb(b, into)
        for child in below:
            child["parent"] = into["name"]
        bones.remove(b)
    return {b["name"] for b in bones if b.get("cubes")}


def rect(face, scale) -> tuple:
    (u, v), (w, h) = face["uv"], face["uv_size"]
    x0, x1, y0, y1 = (int(round(n * scale)) for n in (min(u, u + w), max(u, u + w), min(v, v + h), max(v, v + h)))
    return x0, y0, x1 - x0, y1 - y0


class Figure:
    """Ein Modell mit eigenem Bild, dessen Seiten auf Schichten verteilt werden. `scale`: Bildpunkte je Einheit."""

    def __init__(self, parts, size, scale):
        self.scale, self.bones, pivots = scale, [], {}
        for part in parts:
            parent = part.get("parent")
            pivot = pivots.get(parent, np.zeros(3)) + np.array(part["at"], float)
            pivots[part["name"]] = pivot
            bone = {"name": part["name"], "pivot": rig.vec(pivot[0], 24 - pivot[1], pivot[2])}
            if parent is not None:
                bone["parent"] = parent
            if any(abs(r) > 1e-4 for r in part["rot"]):
                bone["rotation"] = rig.vec(*np.degrees(part["rot"]))
            self.bones.append((bone, [c for c in (rig.cube(raw, pivot, size, True) for raw in part["cubes"]) if c]))
        self.parent = {b["name"]: b.get("parent") for b, _ in self.bones}

    def line(self, name) -> list:
        """Der Knochen und alle, an denen er hängt."""
        out = []
        while name:
            out.append(name)
            name = self.parent.get(name)
        return out

    def around(self, bones) -> set:
        """Diese Knochen, alles, woran sie hängen, und alles, was an ihnen hängt."""
        return {b for bone in bones for b in self.line(bone)} | {b["name"] for b, _ in self.bones if any(up in bones for up in self.line(b["name"]))}

    def fill(self, sheet, mask, only=None):
        """Merkt sich im Bild alle Seiten, auf denen `mask` etwas hat."""
        only = only and self.around(only)
        for bone, cubes in self.bones:
            if only is None or bone["name"] in only:
                for c in cubes:
                    for face in c["uv"].values():
                        x, y, w, h = r = rect(face, self.scale)
                        if w * h and mask[y:y + h, x:x + w].any():
                            sheet.add(r)

    def geometry(self, name, sheet, keep, only=None, bounds=(7, 5, 1.5)) -> tuple:
        """Das Modell mit den Seiten, die im Bild stehen: (Geometriedatei, Namen der Knochen mit Quadern). `keep` wie in melt."""
        kept = {}
        for bone, cubes in self.bones:
            if only is not None and bone["name"] not in only:
                continue
            out = []
            for c in cubes:
                faces = {}
                for side, face in c["uv"].items():
                    r = rect(face, self.scale)
                    spot = sheet.where.get(r)
                    if spot is None:
                        continue
                    (w, h), (x, y) = face["uv_size"], spot
                    faces[side] = {"uv": [x + (r[2] if w < 0 else 0), y + (r[3] if h < 0 else 0)], "uv_size": [rig.rnd(w * self.scale), rig.rnd(h * self.scale)]}
                if faces:
                    out.append({**{k: v for k, v in c.items() if k != "uv"}, "uv": faces})
            if out:
                kept[bone["name"]] = out
        needed = {n for name_ in kept for n in self.line(name_)}
        bones = [{**bone, **({"cubes": kept[bone["name"]]} if bone["name"] in kept else {})} for bone, _ in self.bones if bone["name"] in needed]
        width, height, middle = bounds
        out = {"format_version": "1.12.0", "minecraft:geometry": [{"description": {
            "identifier": name, "texture_width": sheet.width, "texture_height": sheet.height, "visible_bounds_width": width, "visible_bounds_height": height,
            "visible_bounds_offset": [0, middle, 0]}, "bones": bones}]}
        return out, melt(out, keep)


def save(ctx, path, pixels, colors=None) -> str:
    """Schreibt ein Bild; mit `colors` (höchstens 255) nur noch mit so vielen Farben und einer Farbtafel, wie sie auch Mojang für manche Wesen nimmt: ein Drittel der
    Größe, dem Auge gleich."""
    image, more = Image.fromarray(pixels, "RGBA"), {}
    if colors:
        solid = pixels[..., 3] > 0
        few = Image.fromarray(pixels[..., :3][solid][None], "RGB").quantize(colors, Image.MEDIANCUT, dither=Image.Dither.NONE)
        index = np.zeros(solid.shape, np.uint8)
        index[solid] = np.array(few)[0] + 1
        image, more = Image.fromarray(index, "P"), {"transparency": 0}
        image.putpalette([0, 0, 0, *few.getpalette()[:3 * colors]])
    file = ctx.rp / f"{path}.png"
    file.parent.mkdir(parents=True, exist_ok=True)
    ctx._make_room(file)
    if file.exists():
        file.unlink()
    image.save(file, optimize=True, **more)
    return path

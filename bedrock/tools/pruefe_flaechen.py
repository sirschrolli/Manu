"""Flackert etwas? Sucht im fertigen Paket Flächen, die genau aufeinander liegen und dort verschieden aussehen: Das Gerät zeigt dann je Bildpunkt mal die eine, mal die andere.

    pruefe_flaechen.py PAKET [--nur mimic,ent] [--alle] [--arten wesen,gegenstand,block] [--json DATEI]

Gerechnet wird in der Ruhehaltung, so wie das Spiel zeichnet: je Wesen, Gegenstand am Leib und Block alles, was zugleich zu sehen ist – auch Schichten mit eigenem Modell (die Truhe um
die Mimik, ein Sattel, ein Panzer), in jeder Gestalt. Ein Paar zählt, wenn beide Flächen in dieselbe Richtung schauen (oder gegeneinander, falls der Stoff beide Seiten zeichnet), sich
um mehr als AREA überdecken, dort beide deckend sind und sich ihre Farben deutlich unterscheiden. Ob man die Stelle sieht, sagen Strahlen, die von ihr nach außen gehen: Was in einem
anderen Körper steckt, zählt nicht. Zwei Flächen mit denselben vier Ecken („deckungsgleich“) flackern nicht, solange das Gerät ihre Reihenfolge einhält; sie stehen für sich.
Endet mit 1, wenn etwas Schweres übrig ist (Fläche mal Farbabstand mal Sicht über HEAVY)."""
import argparse
import itertools
import json
import math
import re
import sys
from collections import defaultdict
from pathlib import Path

import numpy as np
from PIL import Image
from scipy.spatial import cKDTree

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from kaw import molang  # noqa: E402

#: So nah (Bildpunkte) gelten zwei Flächen als eine; so viel müssen sie sich überdecken (Bildpunkte²); so verschieden müssen sie aussehen (größter Kanal, 0 bis 255)
NEAR, AREA, COLOR = .0195, .5, 24
#: ab diesem Produkt aus Fläche, Farbabstand (0 bis 1) und Sicht (0 bis 1) fällt es auf
HEAVY = .25
#: Proben je Kante; so viele davon werden auf Sicht geprüft
GRID, LOOKS = 12, 16
#: so viele Werte eines Schalters werden durchgespielt
MOST = 40
#: Ecken jeder Seite (1: obere Grenze) in der Reihenfolge ihres Bildes: links oben, rechts oben, rechts unten, links unten
SIDES = {"north": ((0, 1, 0), (1, 1, 0), (1, 0, 0), (0, 0, 0)), "south": ((1, 1, 1), (0, 1, 1), (0, 0, 1), (1, 0, 1)), "east": ((0, 1, 1), (0, 1, 0), (0, 0, 0), (0, 0, 1)),
         "west": ((1, 1, 0), (1, 1, 1), (1, 0, 1), (1, 0, 0)), "up": ((0, 1, 1), (1, 1, 1), (1, 1, 0), (0, 1, 0)), "down": ((0, 0, 0), (1, 0, 0), (1, 0, 1), (0, 0, 1))}


# ------------------------------------------------------------------------------------------------------------------------------------------------ Modelle

def about(pivot, angles) -> np.ndarray:
    """Drehung einer Geometriedatei um ihren Punkt: erst x, dann y, dann z; x und z laufen andersherum als in der Schule."""
    x, y, z = np.radians(np.asarray(angles, float) * (-1, 1, -1))
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    turn = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    m = np.eye(4)
    m[:3, :3] = turn
    m[:3, 3] = np.asarray(pivot, float) - turn @ np.asarray(pivot, float)
    return m


def fields(cube: dict, mirrored: bool) -> dict:
    """Seite -> (u, v, Breite, Höhe, Vierteldrehungen, Name des Stoffs)."""
    uv, (w, h, d) = cube.get("uv"), cube["size"]
    if uv is None:
        return {}
    if isinstance(uv, dict):
        return {k: (*x["uv"], *x.get("uv_size", (w, h)), int(x.get("uv_rotation", 0)) // 90, x.get("material_instance", k)) for k, x in uv.items() if k in SIDES and isinstance(x, dict) and "uv" in x}
    (u, v), (w, h, d) = uv, (math.floor(n + 1e-4) for n in (w, h, d))                        # (Bedrock rundet krumme Maße bei der Abwicklung ab)
    out = {"east": (u, v + d, d, h), "north": (u + d, v + d, w, h), "west": (u + d + w, v + d, d, h), "south": (u + 2 * d + w, v + d, w, h), "up": (u + d, v, w, d), "down": (u + d + w, v + d, w, -d)}
    if cube.get("mirror", mirrored):
        out = {k: (a + e, b, -e, f) for k, (a, b, e, f) in out.items()}
        out["east"], out["west"] = out["west"], out["east"]
    return {k: (*f, 0, k) for k, f in out.items()}


class Shape:
    """Ein Modell in Ruhe: alle Flächen im Raum (gerechnet erst, wenn jemand danach fragt)."""

    def __init__(self, geometry: dict):
        look = geometry.get("description", {})
        self.name, self.sheet, self.geometry = look.get("identifier", "?"), (look.get("texture_width", 64), look.get("texture_height", 64)), geometry
        self.bones = [b["name"] for b in geometry.get("bones", [])]
        #: ein Doppelbild, das eine Bewegung als Ganzes neben den Leib rückt (kaw/welten.py): Es liegt nur in Ruhe auf ihm
        self.twin = next((b["name"] for b in geometry.get("bones", []) if b["name"].startswith("bild_") and b.get("parent") not in self.bones), "")

    def __getattr__(self, name):
        if name in ("corners", "spots", "owner", "sides", "stuff", "of_bone", "labels"):
            self.measure(self.geometry)
            return self.__dict__[name]
        raise AttributeError(name)

    def area(self, face: int) -> float:
        a, b, _, d = self.corners[face]
        return float(np.linalg.norm(np.cross(b - a, d - a)))

    def measure(self, geometry: dict) -> None:
        bones, world = {b["name"]: b for b in geometry.get("bones", [])}, {}

        def place(name):
            if name not in world:
                b = bones[name]
                world[name] = np.eye(4)
                base = place(b["parent"]) if b.get("parent") in bones else np.eye(4)
                world[name] = base @ about(b.get("pivot", (0, 0, 0)), b["rotation"]) if any(b.get("rotation", ())) else base
            return world[name]
        self.labels, corners, spots, owner, sides, stuff, of_bone = [], [], [], [], [], [], []
        for number, (name, bone) in enumerate(bones.items()):
            for i, cube in enumerate(bone.get("cubes", [])):
                m, grow = place(name), cube.get("inflate", bone.get("inflate", 0))
                low = np.asarray(cube["origin"], float) - grow
                high = low + np.asarray(cube["size"], float) + 2 * grow
                if any(cube.get("rotation", ())):
                    m = m @ about(cube.get("pivot", bone.get("pivot", (0, 0, 0))), cube["rotation"])
                for side, (u, v, w, h, spin, what) in fields(cube, bone.get("mirror", False)).items():
                    points = np.where(np.array(SIDES[side], bool), high, low)
                    places = [(u, v), (u + w, v), (u + w, v + h), (u, v + h)]
                    owner.append(len(self.labels)), sides.append(side), stuff.append(what)
                    corners.append(points @ m[:3, :3].T + m[:3, 3])
                    spots.append([places[(k - spin) % 4] for k in range(4)])
                self.labels.append(f"{name}#{i}")
                of_bone.append(number)
        self.corners, self.spots = np.array(corners, float).reshape(-1, 4, 3), np.array(spots, float).reshape(-1, 4, 2)
        self.owner, self.sides, self.stuff, self.of_bone = np.array(owner, int), np.array(sides, object), np.array(stuff, object), np.array(of_bone, int)


class Layer:
    """Ein Modell mit seinem Bild, so wie eine Zeichenregel es zeigt."""

    def __init__(self, label, shape: Shape, pictures: dict, shown: np.ndarray, double: bool, bright=False):
        """`pictures`: Name des Stoffs -> Bild (RGBA) oder nichts, `*` für alle übrigen; `shown`: je Knochen, ob er zu sehen ist."""
        self.label, self.shape, self.double, self.bright, self.pictures, self.shown, self.closed = label, shape, double, bright, pictures, shown, {}
        #: wohin die ständigen Bewegungen jeden Knochen rücken (irgendein Augenblick)
        self.drift = np.zeros((len(shape.bones), 3))

    @property
    def faces(self) -> np.ndarray:
        shape = self.shape
        return np.nonzero(self.shown[shape.of_bone[shape.owner]])[0] if len(shape.owner) else np.zeros(0, int)

    def solid(self, cube: int) -> bool:
        """Ist dieser Quader rundum geschlossen und deckend? Dann sieht niemand, was an ihm anliegt."""
        if cube not in self.closed:
            faces, grid = np.nonzero(self.shape.owner == cube)[0], (np.arange(8) + .4637) / 8
            s, t = (g.ravel() for g in np.meshgrid(grid, grid))
            self.closed[cube] = len(faces) == 6 and all((self.colors(f, s, t)[:, 3] > 200).all() for f in faces)
        return self.closed[cube]

    def picture(self, face: int):
        return self.pictures.get(self.shape.stuff[face], self.pictures.get("*"))

    def colors(self, face: int, s, t) -> np.ndarray:
        """Farben (RGBA) an Stellen (0 bis 1) einer Fläche. Von einem Bild, das nur Minecraft hat, kennen wir die Farben nicht: Dort ist jeder Bildpunkt anders grau."""
        image = self.picture(face)
        spots = self.shape.spots[face]
        at = spots[0] + s[:, None] * (spots[1] - spots[0]) + t[:, None] * (spots[3] - spots[0])
        if image is None:
            x, y = np.floor(at + 1e-6).astype(int).T
            grey = 90 + (x * 73 + y * 151 + x * y * 31) % 80
            return np.column_stack([grey, grey, grey, np.full(len(s), 255)])
        high, wide = image.shape[:2]
        x, y = np.floor(at[:, 0] * wide / self.shape.sheet[0]).astype(int), np.floor(at[:, 1] * high / self.shape.sheet[1]).astype(int)
        return image[y % high, x % wide].astype(int)


def skin(arm: int) -> Layer:
    """Der Spieler, der Rüstung und Kleider trägt: Leib und zweite Hautschicht, Arme so breit. Seine Farben kennt niemand."""
    parts = (("body", (-4, 12, -2), (8, 12, 4), .25), ("head", (-4, 24, -4), (8, 8, 8), .5), ("rightArm", (-4 - arm, 12, -2), (arm, 12, 4), .25), ("leftArm", (4, 12, -2), (arm, 12, 4), .25),
             ("rightLeg", (-3.9, 0, -2), (4, 12, 4), .25), ("leftLeg", (-.1, 0, -2), (4, 12, 4), .25))
    bones = [{"name": f"{name}{layer or ''}", "cubes": [{"origin": at, "size": size, "uv": (16 * layer, 0), "inflate": grow * layer}]} for name, at, size, grow in parts for layer in (0, 1)]
    return Layer("haut", Shape({"description": {"identifier": f"spieler{arm}"}, "bones": bones}), {}, np.ones(len(bones), bool), True)


def fan(normal: np.ndarray) -> np.ndarray:
    """Neun Blickrichtungen vor einer Fläche: gerade und ringsum schräg."""
    side = np.cross(normal, (0, 1, 0) if abs(normal[1]) < .9 else (1, 0, 0))
    side /= np.linalg.norm(side)
    up = np.cross(side, normal)
    ring = [normal * .62 + (side * math.cos(a) + up * math.sin(a)) * .78 for a in np.arange(8) * math.pi / 4 + .2]
    return np.array([normal * .999 + side * .03 + up * .02, *ring])


class Scene:
    """Alles, was zugleich zu sehen ist, als ein Haufen Flächen."""

    def __init__(self, layers: list):
        self.layers = layers
        rows = [(n, f) for n, layer in enumerate(layers) for f in layer.faces]
        self.corners = np.concatenate([layer.shape.corners[layer.faces] for layer in layers]).reshape(-1, 4, 3) if rows else np.zeros((0, 4, 3))
        self.layer, self.face = np.array([r[0] for r in rows], int), np.array([r[1] for r in rows], int)
        self.cube = np.concatenate([layer.shape.owner[layer.faces] + 100000 * n for n, layer in enumerate(layers)]) if rows else np.zeros(0, int)
        self.measure()
        keep = self.size > .02
        self.corners, self.layer, self.face, self.cube = self.corners[keep], self.layer[keep], self.face[keep], self.cube[keep]
        self.measure()
        self.double = np.array([layer.double for layer in layers], bool)[self.layer] if len(self.layer) else np.zeros(0, bool)

    def measure(self):
        self.along, self.down = self.corners[:, 1] - self.corners[:, 0], self.corners[:, 3] - self.corners[:, 0]
        normal = np.cross(self.along, self.down)          # nach außen (von dort gesehen laufen die Ecken jeder Seite im Uhrzeigersinn)
        self.size = np.linalg.norm(normal, axis=1)
        self.normal = normal / np.maximum(self.size, 1e-9)[:, None]
        self.depth = np.einsum("ij,ij->i", self.normal, self.corners[:, 0])
        self.a2, self.d2 = np.maximum((self.along ** 2).sum(1), 1e-12), np.maximum((self.down ** 2).sum(1), 1e-12)

    def candidates(self) -> tuple:
        """Paare (kleinere, größere Fläche, gegeneinander?), die in einer Ebene liegen und sich vielleicht berühren."""
        if len(self.size) < 2:
            return np.zeros(0, int), np.zeros(0, int), np.zeros(0, bool)
        points = np.column_stack([self.normal * 20, self.depth])
        tree = cKDTree(points)
        same = tree.query_pairs(.1, output_type="ndarray").reshape(-1, 2)
        rows = np.nonzero(self.double)[0]
        far = cKDTree(-points[rows]).query_ball_tree(tree, .1) if len(rows) else []
        against = np.array([(a, b) for a, others in zip(rows, far) for b in others if a < b and self.double[b]], int).reshape(-1, 2)
        both, flip = np.concatenate([same, against]), np.arange(len(same) + len(against)) >= len(same)
        a, b = both.T
        low, high = self.corners.min(1), self.corners.max(1)
        fits = ((low[a] < high[b] + .02) & (low[b] < high[a] + .02)).all(1) & ((self.cube[a] != self.cube[b]) | flip)
        twins = np.array([layer.shape.twin for layer in self.layers])[self.layer]
        fits &= (self.layer[a] == self.layer[b]) | (twins[a] == twins[b])
        # Was in Ruhe nur an einem Fleck liegt, weil erst die Bewegung es verteilt (Zeichen über dem Zaubertisch, Wimpel einer Girlande), trifft sich im Spiel nie
        drift = np.concatenate([layer.drift for layer in self.layers])
        first = np.cumsum([0, *(len(layer.drift) for layer in self.layers)])
        bone = np.array([first[n] + self.layers[n].shape.of_bone[c - 100000 * n] for n, c in zip(self.layer, self.cube)], int)
        away = drift[bone[a]] - drift[bone[b]]
        fits &= (np.abs((away * self.normal[a]).sum(1)) < .1) & (np.abs(away).max(1) < 1)
        a, b, flip = a[fits], b[fits], flip[fits]
        # Wo sich zwei geschlossene, deckende Quader berühren, sieht niemand hin
        closed = np.isin(self.cube, [c for c in np.unique(self.cube[np.concatenate([a[flip], b[flip]])]) if self.layers[c // 100000].solid(c % 100000)])
        fits = ~(flip & closed[a] & closed[b])
        a, b, flip = a[fits], b[fits], flip[fits]
        swap = self.size[a] > self.size[b]
        return np.where(swap, b, a), np.where(swap, a, b), flip

    def sight(self, spots: np.ndarray, normal: np.ndarray, own: tuple) -> np.ndarray:
        """Aus wie vielen von neun Richtungen (0 bis 1) sieht man diese Stellen, wenn man vor der Fläche steht?"""
        rays = fan(normal)
        slope = self.normal @ rays.T                                                                                    # Fläche × Strahl
        blocks = np.where(self.double[:, None], np.abs(slope) > 1e-6, slope > 1e-6)
        blocks[list(own)] = False
        away = self.depth[:, None] - self.normal @ spots.T                                                              # Fläche × Stelle
        free = np.zeros(len(spots))
        for k, ray in enumerate(rays):
            rows = np.nonzero(blocks[:, k])[0]
            far = away[rows] / slope[rows, k][:, None]
            hit = far * (ray @ normal) > NEAR
            at = spots[None] + far[..., None] * ray - self.corners[rows, 0][:, None]
            s, t = np.einsum("fpi,fi->fp", at, self.along[rows]) / self.a2[rows][:, None], np.einsum("fpi,fi->fp", at, self.down[rows]) / self.d2[rows][:, None]
            hit &= (s > -1e-6) & (s < 1 + 1e-6) & (t > -1e-6) & (t < 1 + 1e-6)
            blocked = np.zeros(len(spots), bool)
            for r in np.nonzero(hit.any(1))[0]:
                where = hit[r] & ~blocked
                if where.any():
                    face = rows[r]
                    colors = self.layers[self.layer[face]].colors(self.face[face], np.clip(s[r][where], 0, .9999), np.clip(t[r][where], 0, .9999))
                    blocked[np.nonzero(where)[0][colors[:, 3] > 200]] = True
            free += ~blocked
        return free / len(rays)

    def pairs(self, quick=False) -> list:
        """Alle flackernden Stellen: [(Schwere, Fläche, Farbabstand, (Schicht, Fläche), (Schicht, Fläche), gegeneinander, deckungsgleich)], die spätere Fläche zuletzt.
        `quick`: ob man sie sieht, wird nur bei gegeneinander gerichteten gefragt (der Umwandler staffelt auch, was niemand sieht: kaw/layers.py)."""
        grid = (np.arange(GRID) + .4637) / GRID          # (nie genau auf der Grenze zweier Bildpunkte: Dort entschiede ein Rundungsfehler, welcher gilt)
        out = []
        for i, j, flip in zip(*self.candidates()):
            reach = self.corners[j] - self.corners[i][0]          # so weit reicht die große Fläche über die kleine: nur dort wird geprüft
            (s0, t0), (s1, t1) = (np.clip((f(reach @ self.along[i]) / self.a2[i], f(reach @ self.down[i]) / self.d2[i]), 0, 1) for f in (np.min, np.max))
            share = self.size[i] * (s1 - s0) * (t1 - t0) / GRID ** 2
            if share * GRID ** 2 < AREA:
                continue
            s, t = (g.ravel() for g in np.meshgrid(s0 + grid * (s1 - s0), t0 + grid * (t1 - t0)))
            spots = self.corners[i][0] + s[:, None] * self.along[i] + t[:, None] * self.down[i]
            away = spots - self.corners[j][0]
            s2, t2 = away @ self.along[j] / self.a2[j], away @ self.down[j] / self.d2[j]
            ok = (s2 > 0) & (s2 < 1) & (t2 > 0) & (t2 < 1) & (np.abs(away @ self.normal[j]) < NEAR)
            if ok.sum() * share < AREA:
                continue
            one, two = self.layers[self.layer[i]], self.layers[self.layer[j]]
            if one is two and one.picture(self.face[i]) is None:          # (Deckel und Kasten einer Truhe von Minecraft: ihr Bild, ihre Sache)
                continue
            first, second = one.colors(self.face[i], s[ok], t[ok]), two.colors(self.face[j], s2[ok], t2[ok])
            apart = np.abs(first[:, :3] - second[:, :3]).max(1)
            if one.bright != two.bright:                               # die eine leuchtet, die andere liegt im Schatten
                apart = np.maximum(apart, np.maximum(first[:, :3].max(1), second[:, :3].max(1)) // 3)
            if (one.picture(self.face[i]) is None) != (two.picture(self.face[j]) is None):          # (das eine Bild hat nur Minecraft: gewiss ein anderes)
                apart = np.maximum(apart, 60)
            bad = np.nonzero((first[:, 3] > 10) & (second[:, 3] > 10) & (apart > COLOR))[0]
            if len(bad) * share < AREA:
                continue
            some = bad[np.linspace(0, len(bad) - 1, min(LOOKS, len(bad))).astype(int)]
            view = np.ones(1) if quick and not flip else self.sight(spots[ok][some], self.normal[i], (i, j))
            if flip:
                view = np.maximum(view, self.sight(spots[ok][some], -self.normal[i], (i, j)))
            area, far = len(bad) * share * float((view > .1).mean()), float(apart[bad].mean()) / 255
            heavy = len(bad) * share * far * float(view.mean())
            if area >= AREA:
                alike = not flip and bool(np.abs(self.corners[i] - self.corners[j]).max() < 1e-4)
                a, b = sorted(((int(self.layer[i]), int(self.face[i])), (int(self.layer[j]), int(self.face[j]))))
                out.append((heavy, area, far, a, b, bool(flip), alike))
        return sorted(out, reverse=True)


# --------------------------------------------------------------------------------------------------------------------------------------------- Das Paket

class State(dict):
    """Was Fragen und Variablen gerade antworten; Unbekanntes ist 0."""

    def __contains__(self, name):
        return True

    def __missing__(self, name):
        if name == "property":
            return lambda which: self.get("property:" + which, 0)
        if name == "any":
            return lambda x, *rest: float(x in rest)
        return self.get(name + "()", 0)


class Any(State):
    """Irgendein Augenblick: Alles, wonach jemand fragt, hat einen krummen Wert."""

    def __missing__(self, name):
        found = super().__missing__(name)
        return found or 1.37 + sum(map(ord, name)) % 17 / 9


ANY = Any()


def value(text, state: State):
    if isinstance(text, (bool, int, float)):
        return float(text)
    asked = type(state)(state)
    asked.update({name[:-2]: (lambda *_, v=v: v) for name, v in state.items() if name.endswith("()")})
    for name in re.findall(r"(?:query|q)\.(\w+)\(", text.lower()):
        if name not in ("property", "any") and not dict.__contains__(asked, name):
            asked[name] = lambda *_: 0
    try:
        return float(molang.run(text, asked, asked))
    except (molang.MolangError, TypeError, ValueError):
        return 0.0


def atoms(text: str) -> set:
    text = text.lower()
    out = {"property:" + n for n in re.findall(r"property\('([\w:]+)'\)", text)}
    out |= {n + "()" for n in re.findall(r"(?:query|q)\.(\w+)\(", text) if n not in ("property", "any")}
    return out | {n for n in re.findall(r"(?:query|q|variable|v)\.([\w.]+)(?!\w*\()", text) if n not in ("property", "any") and n + "()" not in out}


class Pack:
    def __init__(self, folder: Path):
        self.rp, self.bp, self.images, self.shapes, self.done = folder / "rp", folder / "bp", {}, {}, {}
        self.geometries, self.rules, self.files, self.books, self.bodies, self.moves = {}, {}, {}, {}, (skin(4), skin(3)), None
        for f in sorted((self.rp / "models").rglob("*.json")):
            self.books[f] = json.loads(f.read_text(encoding="utf-8"))
            for g in self.books[f].get("minecraft:geometry", []):
                self.geometries[g["description"]["identifier"]] = g
                self.files[g["description"]["identifier"]] = f
        for f in sorted((self.rp / "render_controllers").rglob("*.json")):
            self.rules.update(json.loads(f.read_text(encoding="utf-8")).get("render_controllers", {}))
        file = self.rp / "textures/terrain_texture.json"
        self.terrain = json.loads(file.read_text(encoding="utf-8")).get("texture_data", {}) if file.is_file() else {}

    def image(self, path):
        if path not in self.images:
            file = next((f for end in (".png", ".tga") if (f := self.rp / f"{path}{end}").is_file()), None)
            self.images[path] = np.asarray(Image.open(file).convert("RGBA")) if file else None
        return self.images[path]

    def shape(self, name) -> Shape | None:
        if name not in self.shapes:
            self.shapes[name] = Shape(self.geometries[name]) if name in self.geometries else None
        return self.shapes[name]

    # ------------------------------------------------------------------------------------------------------- Wesen und Gegenstände am Leib
    @staticmethod
    def pick(look: dict, rule: dict, text: str, kind: str, plural: str, state: State):
        """Wofür „Geometry.x“, „Array.y[…]“ oder „… ? … : …“ gerade steht."""
        names = {f"{kind}.{k}".lower(): v for k, v in look.get({"texture": "textures", "geometry": "geometry", "material": "materials"}[kind], {}).items()}
        tables = {k.lower(): v for k, v in rule.get("arrays", {}).get(plural, {}).items()}
        for _ in range(8):
            text = text.strip()
            if text.startswith("(") and text.endswith(")"):
                text = text[1:-1]
                continue
            depth, cut, end, nested = 0, None, None, 0
            for i, c in enumerate(text):
                depth += (c in "([") - (c in ")]")
                if depth or c not in "?:":
                    continue
                if c == "?" and "??" in (text[i:i + 2], text[max(0, i - 1):i + 1]):
                    continue
                if c == "?" and cut is None:
                    cut = i
                elif c == "?":
                    nested += 1
                elif cut is not None and nested:
                    nested -= 1
                elif cut is not None:
                    end = i
                    break
            if end is not None:
                text = text[cut + 1:end] if value(text[:cut], state) else text[end + 1:]
                continue
            if chosen := re.fullmatch(r"(?i)(array\.\w+)\[(.*)\]", text, re.S):
                table = tables.get(chosen[1].lower())
                if not table:
                    return None
                text = table[int(value(chosen[2], state)) % len(table)]
                continue
            break
        return names.get(text.lower())

    def visible(self, shape: Shape, rule: dict, state: State) -> np.ndarray:
        shown = np.ones(len(shape.bones), bool)
        for row in rule.get("part_visibility", []):
            for pattern, when in row.items():
                match = re.compile(re.escape(pattern.lower()).replace(r"\*", ".*"))
                hits = [i for i, name in enumerate(shape.bones) if match.fullmatch(name.lower())]
                if hits:
                    shown[hits] = bool(value(when, state))
        return shown

    def drawn(self, look: dict, state: State) -> list:
        """Alles, was dieses Wesen gerade zeichnet: [(Schlüssel, Layer)] in der Reihenfolge des Zeichnens."""
        out = []
        for entry in look.get("render_controllers", []):
            name, when = (entry, "1") if isinstance(entry, str) else next(iter(entry.items()))
            if not value(when, state):
                continue
            rule = self.rules.get(name) or {"geometry": "Geometry.default", "materials": [{"*": "Material.default"}], "textures": ["Texture.default"]}
            shape = self.shape(self.pick(look, rule, str(rule.get("geometry", "")), "geometry", "geometries", state))
            if shape is None:
                continue
            shown = self.visible(shape, rule, state)
            path = self.pick(look, rule, str((rule.get("textures") or [""])[0]), "texture", "textures", state)
            stuff = next((self.pick(look, rule, str(v), "material", "materials", state) or "" for row in rule.get("materials", []) for v in row.values()), "")
            key = (shape.name, path, shown.tobytes(), stuff, name)
            if key not in self.done:
                self.done[key] = Layer(name.removeprefix("controller.render.kaw."), shape, {"*": self.image(path) if path else None}, shown, "one_sided" not in stuff and stuff != "entity",
                                       bool(rule.get("ignore_lighting")))
                self.done[key].drift = self.drift(look, shape)
            out.append((key, self.done[key]))
        return out

    def drift(self, look: dict, shape: Shape) -> np.ndarray:
        """Wohin die Bewegungen, die immer laufen, jeden Knochen rücken – in irgendeinem Augenblick, alle Variablen auf krummen Werten."""
        if self.moves is None:
            self.moves = {}
            for f in sorted((self.rp / "animations").rglob("*.json")) if (self.rp / "animations").is_dir() else ():
                self.moves.update(json.loads(f.read_text(encoding="utf-8")).get("animations", {}))
        own = defaultdict(lambda: np.zeros(3))
        for entry in look.get("scripts", {}).get("animate", []):
            for name, bone in (self.moves.get(look.get("animations", {}).get(entry), {}).get("bones", {}) if isinstance(entry, str) else {}).items():
                way = bone.get("position")
                if isinstance(way, list) and len(way) == 3 and not any(isinstance(v, dict) for v in way):
                    own[name.lower()] += [value(v, ANY) for v in way]
        parents, out = {b["name"]: b.get("parent") for b in shape.geometry.get("bones", [])}, []
        for name in shape.bones:
            total, seen = np.zeros(3), 0
            while name in parents and seen < 60:
                total, name, seen = total + own[name.lower()], parents[name], seen + 1
            out.append(total)
        return np.array(out).reshape(-1, 3)

    def states(self, look: dict) -> list:
        """Grundzustand, dann jeder Schalter für sich mit allen seinen Werten, dann alles zugleich."""
        rules = [(e, self.rules.get(e if isinstance(e, str) else next(iter(e)), {})) for e in look.get("render_controllers", [])]
        text = json.dumps([[None if isinstance(e, str) else list(e.values()), r.get("geometry"), r.get("textures"), r.get("part_visibility")] for e, r in rules])
        longest = max([len(t) for _, r in rules for tables in r.get("arrays", {}).values() for t in tables.values()] + [2])
        numbers = [int(float(n)) for n in re.findall(r"(?:==|>=|<=|>|<|!=)\s*(\d+)", text)]
        out, names = [State()], sorted(atoms(text))
        opened = State({n: 1 for n in names if not n.startswith("property:") and not (n == "armor_texture_slot()" and "harnisch" in names)})          # (nur ein Harnisch zugleich)
        for name in names:
            for v in range(1, min(MOST, max(longest, *(n + 2 for n in numbers), 2))):
                out.append(State({name: v}))
        return [*out, opened]

    def creatures(self, folder: str, key: str, shapes=None):
        """Jede Gestalt von jedem Wesen: (Name, Schalter, [Layer], Schlüssel). `shapes`: nur, wer eines dieser Modelle hat."""
        for f in sorted((self.rp / folder).rglob("*.json")):
            look = json.loads(f.read_text(encoding="utf-8"))[key]["description"]
            if shapes is not None and shapes.isdisjoint(look.get("geometry", {}).values()):
                continue
            seen = set()
            for state in self.states(look):
                found = self.drawn(look, state)
                mark = tuple(k for k, _ in found)
                if found and mark not in seen:
                    seen.add(mark)
                    drawn = [layer for _, layer in found]
                    if folder == "attachables" and any(self.files[layer.shape.name].parent.name in ("armor", "outfit") for layer in drawn):          # am Leib: Darunter steckt ein Spieler
                        for body in self.bodies:
                            yield f.stem, dict(state), [body, *drawn], ((body.shape.name, None, b"", "", "haut"), *mark)
                    else:
                        yield f.stem.removesuffix(".entity"), dict(state), drawn, mark

    # ------------------------------------------------------------------------------------------------------------------------------ Blöcke
    def tile(self, name):
        path = (self.terrain.get(name) or {}).get("textures")
        while isinstance(path, (list, dict)):
            path = path[0] if isinstance(path, list) else path.get("path")
        image = self.image(path) if path else None
        return image[:image.shape[1]] if image is not None and image.shape[0] > image.shape[1] and image.shape[0] % image.shape[1] == 0 else image

    def blocks(self):
        for f in sorted((self.bp / "blocks").rglob("*.json")):
            block = json.loads(f.read_text(encoding="utf-8"))["minecraft:block"]
            seen = set()
            for now, parts in self.permutations(block):
                shape, stuff = parts.get("minecraft:geometry"), parts.get("minecraft:material_instances") or {}
                shape = shape if isinstance(shape, dict) else {"identifier": shape}
                form = self.shape(shape.get("identifier"))
                if form is None:
                    continue
                shown = np.ones(len(form.bones), bool)
                for name, when in shape.get("bone_visibility", {}).items():
                    if name in form.bones:
                        shown[form.bones.index(name)] = when if isinstance(when, bool) else self.holds(when, now)
                key = (form.name, shown.tobytes(), json.dumps(stuff, sort_keys=True))
                if key in seen:
                    continue
                seen.add(key)
                if key not in self.done:
                    pictures, methods = {}, set()
                    for name, face in stuff.items():
                        while isinstance(face, str):
                            face = stuff.get(face)
                        if face:
                            pictures[name] = self.tile(face.get("texture"))
                            methods.add(face.get("render_method", "opaque"))
                    self.done[key] = Layer("block", form, pictures, shown, bool(methods & {"alpha_test", "double_sided", "alpha_test_to_opaque"}))
                yield f.stem, now, [self.done[key]], key

    def permutations(self, block: dict):
        """Jeder Zustand eines Blocks mit allem, was dann für ihn gilt: (Zustand, Bestandteile)."""
        base, more = block.get("components", {}), block.get("permutations", [])
        values = {k: v if isinstance(v, list) else list(range(v["values"]["min"], v["values"]["max"] + 1)) for k, v in block["description"].get("states", {}).items()}
        shape = base.get("minecraft:geometry")
        text = json.dumps([[p.get("condition", ""), (g.get("bone_visibility") if isinstance(g := p.get("components", {}).get("minecraft:geometry"), dict) else 0)] for p in more]
                          + [shape.get("bone_visibility") if isinstance(shape, dict) else 0])
        for name in set(re.findall(r"block_state\('([\w:]+)'\)", text)) - set(values):          # Zustände, die ein Baustein von Minecraft mitbringt (Himmelsrichtung …)
            values[name] = sorted(set(re.findall(re.escape(name) + r"'\)\s*[!=]=\s*'(\w+)'", text))) + ["-"] or [0, 1]
        asked = [k for k in values if k in text]
        for row in itertools.islice(itertools.product(*(values[k] for k in asked)), 4000):
            now, parts = dict(zip(asked, row)), dict(base)
            for p in more:
                if self.holds(p.get("condition", "1"), now):
                    parts.update(p.get("components", {}))
            yield now, parts

    @staticmethod
    def holds(text, now: dict) -> bool:
        text = re.sub(r"(?:query|q)\.block_state\('([\w:]+)'\)", lambda m: (lambda v: f"'{v}'" if isinstance(v, str) else str(int(v)))(now.get(m[1], 0)), str(text))
        try:
            return bool(molang.run(text, {}, {}))
        except molang.MolangError:
            return False


# --------------------------------------------------------------------------------------------------------------------------------------------- Ausgabe

def label(layer: Layer, face: int) -> str:
    return f"{layer.label}:{layer.shape.labels[layer.shape.owner[face]]}.{layer.shape.sides[face]}"


def search(pack: Pack, only=None, kinds=("wesen", "gegenstand", "block")) -> dict:
    """(Art, Name) -> {(Quader, Quader, gegeneinander, deckungsgleich): {(Seite, Seite): (Schwere, Fläche, Farbabstand, Beispiel, Modelle)}}; jede Stelle in ihrer schlimmsten Gestalt."""
    sources = {"wesen": lambda: pack.creatures("entity", "minecraft:client_entity"), "gegenstand": lambda: pack.creatures("attachables", "minecraft:attachable"), "block": pack.blocks}
    out, known = defaultdict(dict), {}
    for kind in kinds:
        for name, state, layers, mark in sources[kind]():
            if only and name not in only:
                continue
            if mark not in known:
                known[mark] = Scene(layers).pairs()
            for heavy, area, far, (la, fa), (lb, fb), flip, alike in known[mark]:
                a, b = label(layers[la], fa), label(layers[lb], fb)
                row = out[kind, name].setdefault((a.rsplit(".", 1)[0], b.rsplit(".", 1)[0], flip, alike), {})
                if row.get((a, b), (0,))[0] < heavy:
                    row[a, b] = (heavy, area, far, state, (layers[la].shape.name, layers[lb].shape.name))
    return out


def main() -> int:
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("paket"), p.add_argument("--nur"), p.add_argument("--alle", action="store_true", help="auch Leichtes und Deckungsgleiches"), p.add_argument("--json")
    p.add_argument("--zeilen", type=int, default=60), p.add_argument("--arten", default="wesen,gegenstand,block")
    a = p.parse_args()
    found = search(Pack(Path(a.paket)), set(a.nur.split(",")) if a.nur else None, tuple(a.arten.split(",")))
    rows = []
    for (kind, name), places in found.items():
        for (one, two, flip, alike), sides in places.items():
            worst, total, area = max(sides.values(), key=lambda r: r[0]), sum(r[0] for r in sides.values()), sum(r[1] for r in sides.values())
            rows.append((total, kind, name, one, two, area, sum(r[2] * r[1] for r in sides.values()) / area, sorted({s[0].rsplit(".", 1)[1] for s in sides}), flip, alike, worst[3], worst[4]))
    rows.sort(key=lambda r: -r[0])
    heavy, sure = [r for r in rows if r[0] >= HEAVY and not r[9]], [r for r in rows if r[9]]
    print(f"{len(heavy)} schwere Stellen an {len({r[1:3] for r in heavy})} Modellen, {len(rows) - len(heavy) - len(sure)} leichte, {len(sure)} deckungsgleiche an {len({r[1:3] for r in sure})} Modellen")
    for total, kind, name, one, two, area, far, sides, flip, alike, state, _ in (rows if a.alle else heavy)[:a.zeilen]:
        print(f"{total:7.2f}  {kind} {name}: {one} / {two}  {','.join(sides)}{' gegeneinander' if flip else ' deckungsgleich' if alike else ''}  {area:.1f} Bildpunkte², Farbabstand {far:.2f}"
              + (f"  {' '.join(f'{k}={v}' for k, v in state.items())}"[:80] if state else ""))
    if a.json:
        Path(a.json).write_text(json.dumps(rows, ensure_ascii=False, indent=0), encoding="utf-8")
    return 1 if heavy else 0


if __name__ == "__main__":
    sys.exit(main())

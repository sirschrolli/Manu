"""Aussehen der Wesen: Modell, Bilder, Bewegungen und ihre Steuerung (Ressourcenpaket).

Grundlage sind die Aufzeichnungen aus der Java-Mod: `drawings` sagt, was das Spiel je Gestalt zeichnet (Modell, Bild, Art, Lage, sichtbare
Teile), `models` und `clips` enthalten die abgetasteten Bewegungen. Leuchtende Stellen (Augen, Risse) kommen ins Hauptbild: Bei
„entity_emissive_alpha“ heißt eine halbdurchsichtige Bildstelle „leuchtet von selbst“ – das spart dem Handy einen zweiten Durchgang."""
import json
import math
import re

import numpy as np
from PIL import Image

from . import entity_deaths, entity_waves, faces, javageo, rig
from .rig import rnd

#: Teile, die in Bedrock so heißen müssen, damit Rüstung und Gegenstände daran hängen
NAMES = {"right_arm": "rightArm", "left_arm": "leftArm", "right_leg": "rightLeg", "left_leg": "leftLeg"}
LOOK = "query.property('kingdomsatwar:look')"
POSES = "query.property('kingdomsatwar:poses')"
#: Junge, deren eigene Zeichnung (Bild oder Modell) wir übernehmen; bei den Zweibeinern hängt zu viel am Modell der Großen (Rüstung, Haltung) – nur die jungen Borstlinge sehen in Java
#: ganz anders aus als die alten: ein Kopf so groß wie der Rest, große Augen, Schlappohren
OWN_YOUNG = set("deer moon_stag wild_boar horse donkey mule warhorse skeleton_horse zombie_horse squid glow_squid strider sniffer happy_ghast hoglin zoglin piglin zombified_piglin".split())
CUTOUT, GLOWING, GLASSY = "entity_alphatest", "entity_emissive_alpha", "entity_alphablend"


def bone(name):
    return NAMES.get(name, name)


# ---------------------------------------------------------------------------------------------- Bilder


class Pictures:
    """Holt Bilder der Java-Mod, backt Leuchten hinein und legt jedes nur einmal ab."""

    def __init__(self, ctx):
        self.ctx, self.done, self.cache = ctx, {}, {}

    def load(self, identifier):
        if identifier not in self.cache:
            namespace, path = identifier.split(":", 1)
            file = self.ctx.source(f"assets/{namespace}/{path}") if namespace == "kingdomsatwar" else None
            self.cache[identifier] = Image.open(file).convert("RGBA") if file else None
            if file is None and namespace == "kingdomsatwar":
                self.ctx.warn(f"Bild fehlt: {identifier}")
        return self.cache[identifier]

    @staticmethod
    def worn(name, x, y, z, size, axis):
        """Welche Stellen eines Kastens Leder sind (x, y von oben, z von hinten: 0 bis 1): Sitz und Blätter, darunter der Gurt; am Kopf nur Riemen.
        Das Sattelbild von Minecraft bedeckt den ganzen Leib, ist aber fast überall durchsichtig – ohne diese Regel ritte man ein Tier aus Leder."""
        w, h, d = size
        if np.prod(np.maximum(size, 0.5)) < 60:
            return np.ones_like(x, bool)
        along = np.abs(z - 0.5) * d
        if "reins" in name:
            return y > 0.86
        if any(part in name for part in ("bridle", "head", "mouth")):
            strap = np.abs(y - 0.55) * h < 0.9
            cheek = np.abs(z - 0.2) * d < 1.0
            return strap | cheek if axis != 1 else cheek
        half = min(5.6, d * 0.46)
        if axis == 1:
            return np.where(y < 0.5, along < half, along < 1.1)
        if axis == 0:
            return (y * h < min(8, h * 0.66)) & (along < half - 1) | (along < 1.1)
        return (y * h < 2) & (d <= 12)

    def leather(self, identifier, parts):
        """Sattel und Zaumzeug: Das Bild von Minecraft nehmen wir nicht mit – hier malt der Umwandler ein eigenes in Leder und Messing."""
        size = None
        faces = [(p["name"], c, f) for p in parts for c in p["cubes"] for f in c["faces"]]
        for _, cube, face in faces:
            v = np.array(face["v"], float)
            spread = v[:, :3].max(0) - v[:, :3].min(0)
            du, dv = v[:, 3].max() - v[:, 3].min(), v[:, 4].max() - v[:, 4].min()
            size_of = np.array(cube["max"], float) - np.array(cube["min"], float)
            axis = int(np.argmin(spread))
            if axis == 2 and du > 0 and dv > 0 and size_of[0] >= 1 and size_of[1] >= 1:
                size = (round(size_of[0] / du), round(size_of[1] / dv))
                break
        if size is None:
            size = (64, 64)
        rng = np.random.default_rng(7)
        picture = np.zeros((size[1], size[0], 4), np.uint8)
        for name, cube, face in faces:
            v = np.array(face["v"], float)
            x0, x1 = sorted((round(v[:, 3].min() * size[0]), round(v[:, 3].max() * size[0])))
            y0, y1 = sorted((round(v[:, 4].min() * size[1]), round(v[:, 4].max() * size[1])))
            if x1 <= x0 or y1 <= y0:
                continue
            low, dims = np.array(cube["min"], float), np.array(cube["max"], float) - np.array(cube["min"], float)
            small = np.prod(np.maximum(dims, 0.5)) < 14
            base = np.array([176, 146, 74] if small else [122, 74, 38], float)
            axis = int(np.argmin(v[:, :3].max(0) - v[:, :3].min(0)))
            shade = {1: 1.0, 0: 0.86, 2: 0.93}[axis]
            h, w = y1 - y0, x1 - x0
            # wo am Tier jeder Bildpunkt sitzt (die Fläche ist ein Rechteck: drei Ecken genügen)
            a = np.linalg.lstsq(np.c_[v[:, 3:5], np.ones(len(v))], v[:, :3], rcond=None)[0][:2]
            origin = v[0, :3] - v[0, 3] * a[0] - v[0, 4] * a[1]
            us, vs = np.meshgrid((np.arange(x0, x1) + 0.5) / size[0], (np.arange(y0, y1) + 0.5) / size[1])
            where = (origin + us[..., None] * a[0] + vs[..., None] * a[1] - low) / np.maximum(dims, 1e-3)
            mask = self.worn(name, where[..., 0], where[..., 1], where[..., 2], dims, axis)
            tone = base * shade * (1 + rng.uniform(-0.07, 0.07, (h, w, 1)))
            # dunkler Rand, eine helle Naht
            full = np.pad(mask, 1)
            inner = full[:-2, 1:-1] & full[2:, 1:-1] & full[1:-1, :-2] & full[1:-1, 2:]
            tone = np.where((mask & ~inner)[..., None], tone * 0.72, tone)
            if h > 3 and w > 3:
                again = np.pad(inner, 1)
                seam = inner & ~(again[:-2, 1:-1] & again[2:, 1:-1] & again[1:-1, :-2] & again[1:-1, 2:]) & ((np.indices(mask.shape).sum(0) % 2) == 0)
                tone = np.where(seam[..., None], np.array([196, 158, 104.0]), tone)
            region = picture[y0:y1, x0:x1]
            region[mask, :3] = np.clip(tone, 0, 255)[mask]
            region[mask, 3] = 255
        self.cache[identifier] = Image.fromarray(picture, "RGBA")

    @staticmethod
    def tint(image, tint):
        if not tint or tint == "ffffffff":
            return image
        a, r, g, b = (int(tint[i:i + 2], 16) / 255 for i in (0, 2, 4, 6))
        return Image.fromarray((np.asarray(image, float) * [r, g, b, a] + 0.5).astype(np.uint8), "RGBA")

    def glassy(self, identifier):
        """Hat das Bild nennenswert viele halbdurchsichtige Stellen?"""
        image = self.load(identifier)
        if image is None:
            return False
        alpha = np.asarray(image)[..., 3]
        some = (alpha > 0).sum()
        return some > 0 and ((alpha > 20) & (alpha < 235)).sum() > some * 0.02

    def put(self, name, picture):
        path = f"textures/kaw/entity/{name}"
        file = self.ctx.rp / (path + ".png")
        file.parent.mkdir(parents=True, exist_ok=True)
        picture.save(file)
        return path

    def plain(self, name, identifier, tint=None):
        key = (identifier, tint)
        if key not in self.done:
            image = self.load(identifier)
            if image is None:
                return None
            image = self.tint(image, tint)
            self.done[key] = self.put(name, image)
        return self.done[key]

    def glowing(self, name, base, glow, tint=None, glow_tint=None):
        """Grundbild und Leuchten in einem: je heller es leuchtet, desto durchsichtiger die Bildstelle (0 = nur Leuchten)."""
        key = (base, glow, tint, glow_tint)
        if key not in self.done:
            under, over = self.load(base), self.load(glow)
            if under is None:
                return None
            if over is None:
                return self.plain(name, base, tint)
            under, over = self.tint(under, tint), self.tint(over, glow_tint)
            if over.size != under.size:
                size = (max(over.width, under.width), max(over.height, under.height))
                under, over = under.resize(size, Image.NEAREST), over.resize(size, Image.NEAREST)
            b, g = np.asarray(under, float), np.asarray(over, float)
            light = g[..., :3] * (g[..., 3:] / 255)
            strength = light.max(-1, keepdims=True) / 255
            strength[strength < 0.05] = 0
            rgb = np.clip(b[..., :3] * (1 - strength) + np.minimum(b[..., :3] * 0.35 + light, 255) * strength, 0, 255)
            alpha = np.where(b[..., 3:] > 127, 255, 0) * (1 - strength * 0.97)
            solid = (b[..., 3:] > 127) | (strength > 0)
            alpha = np.where(solid, np.maximum(alpha, 3), 0)
            rgb = np.where(solid, rgb, 0)
            self.done[key] = self.put(name, Image.fromarray(np.concatenate([rgb, alpha], -1).round().astype(np.uint8), "RGBA"))
        return self.done[key]


# ---------------------------------------------------------------------------------------------- Lage


def euler(m):
    """Winkel (Grad) in der Zählweise von Bedrock zu einer Drehung (siehe vorschau.matrix)."""
    # matrix(x, y, z) = Rz · Ry · Rx mit umgekehrtem Sinn für x und z
    sy = -m[2, 0]
    y = math.asin(max(-1.0, min(1.0, sy)))
    if abs(sy) < 0.9999:
        x = math.atan2(-m[2, 1], m[2, 2])
        z = math.atan2(-m[1, 0], m[0, 0])
    else:
        x, z = 0.0, math.atan2(m[0, 1], m[1, 1])
    return [math.degrees(x), math.degrees(y), math.degrees(z)]


def placement(at):
    """Aus der aufgezeichneten Lage eines Modells: (Maßstab, Drehung 3×3, Versatz in Bildpunkten) gegenüber dem gewöhnlichen Stand."""
    m = np.array(at, float).reshape(4, 3).T            # Spalten x, y, z, Verschiebung
    scale = float(np.linalg.norm(m[:, 2]))
    if scale < 1e-6:
        return 1.0, np.eye(3), np.zeros(3)
    turn = m[:, :3] / scale
    flip = np.diag([-1.0, -1.0, 1.0])
    # Java-Modell j -> Welt: turn·s·j/16 + t; gewöhnlich: flip·j/16 + (0, 1.501, 0). Bedrock-Modell b = (jx, 24 - jy, jz)
    r_j = flip @ turn
    move_j = flip @ (m[:, 3] - np.array([0, 1.501, 0]) * scale) * 16
    # in Bedrock-Maßen: b' = F(r_j · F⁻¹(b)) mit F(j) = (jx, 24 - jy, jz)
    f = np.diag([1.0, -1.0, 1.0])
    r_b = f @ r_j @ f
    c = np.array([0, 24.0, 0])
    move_b = c - r_b @ c + f @ move_j / scale
    return scale, r_b, move_b


# ---------------------------------------------------------------------------------------------- Bedingungen


def any_of(expression, numbers, total):
    """Bedingung „die Gestalt ist eine von …“ – kurz geschrieben."""
    numbers = sorted(numbers)
    if len(numbers) == total:
        return "1"
    if len(numbers) == 1:
        return f"{expression} == {numbers[0]}"
    if numbers == list(range(numbers[0], numbers[-1] + 1)):
        if numbers[0] == 0:
            return f"{expression} < {numbers[-1] + 1}"
        if numbers[-1] == total - 1:
            return f"{expression} >= {numbers[0]}"
        return f"{expression} >= {numbers[0]} && {expression} <= {numbers[-1]}"
    if len(numbers) > total / 2:
        rest = [i for i in range(total) if i not in numbers]
        if len(rest) == 1:
            return f"{expression} != {rest[0]}"
        return "!query.any(" + ", ".join([expression, *map(str, rest)]) + ")"
    return "query.any(" + ", ".join([expression, *map(str, numbers)]) + ")"


def pose_on(bit):
    return f"math.mod(math.floor({POSES} / {2 ** bit}), 2)" if bit else f"math.mod({POSES}, 2)"


# ---------------------------------------------------------------------------------------------- Ein Wesen


class Look:
    #: Felder des Zeichenzustands, die für Bedrock keine Bedeutung haben oder anders gelöst sind
    IGNORE = set("""isFullyFrozen isInWater isAutoSpinAttack hasRedOverlay isInvisibleToPlayer bedOrientation wornHeadAnimationPos isInvisible isDiscrete
        displayFireAnimation lightCoords outlineColor pose ticksSinceKineticHitFeedback swimAmount ticksUsingItem isCrouching isFallFlying isVisuallySwimming
        isPassenger isUsingItem elytraRotX elytraRotY elytraRotZ mainArm rightArmPose leftArmPose useItemHand maxCrossbowChargeDuration breed look variant seed
        jeb woolColor glow visibility fade alpha tint collarColor capeLean capeFlap rank plume cape quiver""".split())

    def __init__(self, ctx, pictures, name, identifier, table):
        self.ctx, self.pictures, self.name, self.identifier, self.table = ctx, pictures, name, identifier, table
        self.moves = (ctx.models.get(name) or {}).get("animations", {})
        self.shot = faces.complete(name, ctx.drawings[name])
        self.clips = self.shot.get("clips", {})
        self.warnings = []
        self.textures, self.materials, self.geometries = {}, {}, {}
        self.controllers, self.animations, self.animate, self.pre, self.initialize = [], {}, [], [], []
        self.anim_controllers = {}
        self.poses, self.gestures, self.look_keys = {}, {}, []
        self.files = {}
        self.current()
        self.knees()
        self.added = self.undrawn()

    def current(self):
        """`java` in der Tabelle: Seit dem Export hat sich das Modell geändert (die Zähne der Mimik wurden eigene Knochen). Es gilt die Klasse, die jetzt im Quelltext steht."""
        if "java" in self.table:
            main = self.nodes(self.shot["looks"]["base"])[0]["m"]
            self.shot = {**self.shot, "models": {**self.shot["models"], main: {**self.shot["models"][main], "geometry": javageo.parts(self.ctx, self.table["java"])}}}

    def knees(self):
        """Soldaten haben zwei Paar Beine: ein ganzes und, nur beim Knien, Ober- und Unterschenkel, die im Stehen genau so liegen wie jenes (SoldierModel.kneel). Hier tragen sie immer
        die geteilten. Bis 1.0.11 verbarg das Knien das ganze Bein und damit auch, was daran hängt: Wer sich ergab, schwebte ohne Beine über dem Boden."""
        split = {f"{side}_{part}" for side in ("left", "right") for part in ("thigh", "shin")}
        whole = {f"{side}_{part}" for side in ("left", "right") for part in ("leg", "pants")}
        models = {k: m for k, m in self.shot["models"].items() if split | whole <= {p["name"] for p in m["geometry"]}}
        if not models:
            return

        def half(cube, top, bottom, knee):
            """Die Hose ist ein Kasten über dem Bein: der Teil von `top` bis `bottom`, ohne Schnittfläche (sie schiene unter dem Saum hervor), vom Knie aus gemessen."""
            faces, low, high = [], min(v[1] for f in cube["faces"] for v in f["v"]), max(v[1] for f in cube["faces"] for v in f["v"])
            for face in cube["faces"]:
                ys = [v[1] for v in face["v"]]
                if max(ys) - min(ys) < 1e-3:
                    if top <= ys[0] <= bottom:
                        faces.append({**face, "v": [[x, y - knee, z, a, b] for x, y, z, a, b in face["v"]]})
                    continue
                upper, lower = next(v[4] for v in face["v"] if v[1] == min(ys)), next(v[4] for v in face["v"] if v[1] == max(ys))
                cut = [min(max(y, top), bottom) for y in ys]
                faces.append({**face, "v": [[x, y - knee, z, a, upper + (y - low) / (high - low) * (lower - upper)] for (x, _, z, a, _), y in zip(face["v"], cut)]})
            grown = cube["min"][1] - low
            return {**cube, "min": [cube["min"][0], max(top, low) + grown - knee, cube["min"][2]], "max": [cube["max"][0], min(bottom, high) - grown - knee, cube["max"][2]], "faces": faces}

        for model in models.values():
            parts = {p["name"]: p for p in model["geometry"]}
            for side in ("left", "right"):
                leg, pants, thigh, shin = (parts[f"{side}_{part}"] for part in ("leg", "pants", "thigh", "shin"))
                (bare,), (cloth,), knee = leg["cubes"], pants["cubes"], shin["at"][1]
                sole = next(f for f in bare["faces"] if f["n"][1] > 0.5)
                lower = shin["cubes"][0]                         # (reicht zwei Bildpunkte in den Oberschenkel: Das Knie bleibt auch gebeugt geschlossen)
                lower["faces"] = [f if f["n"][1] < 0.5 else {**f, "v": [[*a[:3], *b[3:]] for a, b in zip(f["v"], sole["v"])]} for f in lower["faces"]]
                thigh["cubes"], shin["cubes"] = [thigh["cubes"][0], half(cloth, -99, knee, 0)], [lower, half(cloth, knee, 99, knee)]
                leg["cubes"], pants["cubes"] = [], []
        series = [s for source in (self.moves, self.clips) for e in source.values() if isinstance(e, dict) for s in (e.values() if set(e) == {"rest", "run"} else [e])]
        for shown in [n["parts"] for drawing in self.shot["drawings"] for n in drawing if n.get("m") in models and "parts" in n] + series:
            for part in split | whole:
                if isinstance(shown.get(part), dict):
                    shown[part].pop("v", None)

    # ------------------------------------------------------------------ Gestalten

    def undrawn(self):
        """`more` in der Tabelle: Gestalten, die der Export nicht mitgezeichnet hat – (Bild,) oder (Bild, Klasse des Modells)."""
        more, base = self.table.get("more", []), self.shot["looks"]["base"]
        if not more:
            return []
        self.shot = {**self.shot, "drawings": [*self.shot["drawings"]], "models": {**self.shot["models"]}}
        first, found = self.nodes(base)[0], []
        for picture, *model in more:
            node = {**first, "tex": f"kingdomsatwar:textures/entity/{picture}.png"}
            if model:
                node.update(m=model[0], parts={})
                self.shot["models"][model[0]] = {"geometry": javageo.parts(self.ctx, model[0])}
            found.append(([picture.split("/")[-1]], len(self.shot["drawings"])))
            self.shot["drawings"].append([node])
        return found

    def nodes(self, index):
        return [n for n in self.shot["drawings"][index] if n["k"] == "model" and "tex" in n]

    def looks(self):
        """Alle verschiedenen Gestalten: [(Schlüssel, Nummer der Zeichnung)]; die erste ist die gewöhnliche."""
        found, order = {}, []
        for entry in self.shot["looks"].get("list", []):
            if int(entry.get("Rank", "0")) > 2:
                continue
            draw = entry["draw"]
            key = "/".join(str(v).lower() for k, v in entry.items() if k != "draw")
            if draw not in found:
                found[draw] = [key]
                order.append(draw)
            else:
                found[draw].append(key)
        base = self.shot["looks"]["base"]
        return ([(found[d], d) for d in order if self.nodes(d)] or [(["basis"], base)]) + self.added

    # ------------------------------------------------------------------ Bauen

    def build(self):
        looks = self.looks()
        looks = [looks[i] for i in self.table.get("keep", range(len(looks)))]      # (manche Zeichnung zeigt nur etwas Umgehängtes, keine eigene Gestalt)
        self.look_keys = [keys for keys, _ in looks]
        drawn = [self.nodes(d) for _, d in looks]
        if not drawn or not drawn[0] or self.pictures.load(drawn[0][0]["tex"]) is None:
            return False
        self.look = self.table.get("look_variable") or (LOOK if len(looks) > 1 else "0")
        self.main = drawn[0][0]["m"]
        self.rename = {}
        self.models(drawn)
        self.pictures_and_layers(drawn)
        if self.table.get("reef"):
            self.reef()
        self.extras()
        self.movements()
        self.curl()
        return True

    def curl(self):
        """Eine Spinne krümmt im Tod die Beine unter den Leib (Java: SpiderRig.curl; rp/animations/spinne.animation.json). Umfallen lässt sie das Spiel."""
        if any({"right_front_shin", "right_front_foot", "left_back_foot"} <= {b["name"] for b in g["bones"]} for g in self.files["geo"].values()):
            self.animations["tot"] = "animation.kaw.spinne.tot"
            self.animate.append({"tot": "math.min(query.death_ticks / 10, 1)"})

    # ---- Modell

    def visible(self, node):
        """Welche Teile dieser Zeichnung zu sehen sind – ein verborgenes Teil verbirgt auch alles, was an ihm hängt."""
        parts = self.shot["models"][node["m"]]["geometry"]
        shown = {}
        for part in parts:
            v = node.get("parts", {}).get(part["name"], {}).get("v", 1)
            shown[part["name"]] = shown.get(part.get("parent"), True) and v == 1
        return shown

    def models(self, drawn):
        self.size = {}
        first = drawn[0][0]
        scales = []
        for nodes in drawn:
            scale, turn, move = placement(nodes[0]["at"])
            scales.append(rnd(scale, 4))
        scale, turn, move = placement(first["at"])
        if self.table.get("upright"):
            turn, move = np.eye(3), np.zeros(3)
        if first["at"][0] > 0 and abs(first["at"][8] + first["at"][0]) < 1e-3:
            # (nicht lebende Wesen sind mit Blick nach Süden aufgezeichnet – das ist auch in Bedrock die Grundrichtung)
            half = np.diag([-1.0, 1.0, -1.0])
            turn, move = turn @ half, move
        self.turn, self.move = turn, move
        self.scales = scales
        self.scale = scales[0]

    def geometry_of(self, model, suffix, drop=(), at=None):
        """Legt die Geometrie eines aufgezeichneten Modells an und gibt ihre Kennung zurück. `at`: eigene Lage, wenn es nicht die der Großen hat."""
        identifier = f"geometry.kaw.{self.name}{suffix}"
        if identifier in self.files.get("geo", {}):
            return identifier
        parts = self.shot["models"][model]["geometry"]
        image = self.size.get(model, (64, 64))
        geo, pivots = rig.geometry(identifier, parts, image, rename={p["name"]: bone(p["name"]) for p in parts}, drop=drop)
        g = geo["minecraft:geometry"][0]
        self.anchor_hands(g, parts, pivots)
        self.anchor_mouth(g)
        self.place(g, *((self.turn, self.move) if at is None or self.table.get("upright") else placement(at)[1:]))
        if self.name in entity_deaths.MOVED_WHOLE:
            for b in g["bones"]:
                b.setdefault("parent", entity_waves.ALL)
            g["bones"].insert(0, {"name": entity_waves.ALL, "pivot": [0, 0, 0]})
        self.files.setdefault("geo", {})[identifier] = g
        return identifier

    def anchor_hands(self, g, parts, pivots):
        """Wo Waffen und Werkzeug sitzen: dieselbe Stelle am Arm wie beim Spieler."""
        names = {p["name"] for p in parts}
        for arm, item, side in (("right_arm", "rightItem", -1), ("left_arm", "leftItem", 1)):
            if arm in names and item not in names:
                x, y, z = pivots[arm]
                g["bones"].append({"name": item, "parent": bone(arm), "pivot": rig.vec(x + side, 24 - y - 7, z + 1)})

    def anchor_mouth(self, g):
        """Was ein Tier im Maul trägt, hängt das Spiel an den Knochen „held_item“ (so auch beim Fuchs von Minecraft): vorn an der Schnauze."""
        holder = next((b for b in g["bones"] if b["name"] == bone(self.table.get("mouth", "")) and b.get("cubes")), None)
        if holder is None:
            return
        tip = min(holder["cubes"], key=lambda c: c["origin"][2])
        x, y, z = tip["origin"]
        g["bones"].append({"name": "held_item", "parent": holder["name"], "pivot": rig.vec(x + tip["size"][0] / 2 - 2, y - 0.7, z - 1)})

    @staticmethod
    def place(g, turn, move):
        """Baut Versatz und Drehung der aufgezeichneten Lage in die Wurzel ein."""
        if np.abs(turn - np.eye(3)).max() > 1e-3:
            shift = turn.T @ move
        else:
            shift = move
        if np.abs(shift).max() > 1e-2:
            for b in g["bones"]:
                b["pivot"] = rig.vec(*(np.array(b["pivot"], float) + shift))
                for c in b.get("cubes", []):
                    c["origin"] = rig.vec(*(np.array(c["origin"], float) + shift))
                    if "pivot" in c:
                        c["pivot"] = rig.vec(*(np.array(c["pivot"], float) + shift))
        if np.abs(turn - np.eye(3)).max() > 1e-3:
            for b in g["bones"]:
                if "parent" not in b:
                    b["parent"] = "lage"
            g["bones"].insert(0, {"name": "lage", "pivot": [0, 0, 0], "rotation": rig.vec(*euler(turn))})

    # ---- Bilder und Schichten

    def pictures_and_layers(self, drawn):
        total = len(drawn)
        for nodes in drawn:
            for n in nodes:
                image = self.pictures.load(n["tex"])
                if image is not None:
                    self.size.setdefault(n["m"], image.size)
        # Hauptmodell: Bild je Gestalt (mit eingebackenem Leuchten)
        mains, rest = [], []
        fleece, look = self.table.get("fleece"), self.look
        states = self.table.get("states")          # weitere Bilder je Gestalt (zornig, schlafend, mit Pollen): {"names": [Endung …], "index": Ausdruck}
        any_glow = any(len(ns) > 1 and self.is_glow(ns[0], n) for ns in drawn for n in ns[1:])
        # `fade`: So durchscheinend ist es (Molang, 0 bis 1). Was leuchtet, liegt dann als eigene Schicht darüber und bleibt hell
        fade = self.table.get("fade")
        glass = bool(fade) or any(n[0]["type"] != "entity_cutout" and self.pictures.glassy(n[0]["tex"]) for n in drawn)
        for i, nodes in enumerate(drawn):
            main, others = nodes[0], nodes[1:]
            glow = next((n for n in others if self.is_glow(main, n)), None)
            label = self.name if total == 1 else f"{self.name}/{i}"
            if fleece:
                mains += self.dyed(label, main, fleece["parts"], fleece["colors"])
                rest.append([])
                continue
            if glow is not None and not glass:
                others = [n for n in others if n is not glow and not (n["tex"] == glow["tex"] and n["m"] == glow["m"])]
                mains.append(self.pictures.glowing(label, main["tex"], glow["tex"], main.get("tint"), self.calm_tint(glow)))
                # In den anderen Bildern leuchtet nur, was sein eigenes Leuchtbild hat (der feuernde Ghast); der Basilisk als Stein hat keine glühenden Augen
                for ending in (states or {"names": [""]})["names"][1:]:
                    other = main["tex"][:-4] + ending
                    if self.pictures.ctx.source(f"assets/{other.replace(':', '/')}_glow.png"):
                        mains.append(self.pictures.glowing(label + ending, other + ".png", other + "_glow.png", main.get("tint"), self.calm_tint(glow)))
                    else:
                        mains.append(self.pictures.plain(label + ending, other + ".png", self.solid_tint(main)))
            elif states:
                mains += [self.pictures.plain(label + ending, main["tex"][:-4] + ending + ".png", self.solid_tint(main)) for ending in states["names"]]
            else:
                mains.append(self.pictures.plain(label, main["tex"], self.solid_tint(main)))
            rest.append(others)
        material = GLASSY if glass else GLOWING if any_glow else CUTOUT
        if material == GLOWING and any(n.get("type") == "entity_translucent_emissive" for ns in drawn for n in ns[:1]):
            material = GLASSY
        used = {}
        hidden_everywhere = None
        for i, nodes in enumerate(drawn):
            shown = self.visible(nodes[0])
            for part, yes in shown.items():
                used.setdefault(part, set())
                if yes:
                    used[part].add(i)
        switched = self.switched_parts()
        drop = {p for p, on in used.items() if not on and p not in switched}
        geometry = self.geometry_of(self.main, "", drop)
        others = {n[0]["m"] for n in drawn} - {self.main}
        self.geometries["default"] = geometry
        shapes = [self.main] + sorted(others)
        for j, model in enumerate(shapes[1:], 2):
            self.geometries[f"form{j}"] = self.geometry_of(model, f"_{j}")
        self.materials["default"] = material
        controller = {"geometry": "Geometry.default", "materials": [{"*": "Material.default"}], "textures": ["Texture.default"],
                      **({"color": {"r": 1.0, "g": 1.0, "b": 1.0, "a": fade}} if fade else {})}
        if len(set(mains)) > 1:
            names = []
            for i, path in enumerate(mains):
                key = "default" if i == 0 else f"look{i}"
                self.textures[key] = path or mains[0]
                names.append(f"Texture.{key}")
            if fleece:
                look = f"{self.look} * {len(fleece['colors'])} + {fleece['index']}"
            if states:
                look = states["index"] if total == 1 else f"{self.look} * {len(states['names'])} + {states['index']}"
            controller["arrays"] = {"textures": {"Array.look": names}}
            controller["textures"] = [f"Array.look[{look}]"]
        else:
            self.textures["default"] = mains[0]
        if others:
            order = ["Geometry.default" if n[0]["m"] == self.main else f"Geometry.form{shapes.index(n[0]['m']) + 1}" for n in drawn]
            controller.setdefault("arrays", {})["geometries"] = {"Array.form": order}
            controller["geometry"] = f"Array.form[{self.look}]"
        if drawn[0][0].get("bright") or drawn[0][0]["type"] == "entity_translucent_emissive":
            controller["ignore_lighting"] = True
        self.young(drawn, controller, label_of=lambda i: self.name if total == 1 else f"{self.name}/{i}")
        grown = self.only_grown(drawn, used)
        parts = []
        for part, on in used.items():
            if part in drop or part in switched:
                continue
            if len(on) < total or part in grown:
                condition = any_of(self.look, on, total) if len(on) < total else ""
                parts.append({bone(part): condition if part not in grown else f"({condition}) && !query.is_baby" if condition else "!query.is_baby"})
        for part, condition in switched.items():
            if part in used:
                parts.append({bone(part): condition})
        if parts:
            controller["part_visibility"] = [{"*": True}] + parts
        self.controllers.append(("", controller, None))
        self.layers(rest, total)

    def reef(self):
        """Rifffische färbt das Spiel selbst (Stoff `tropicalfish`): Körperform und Muster nennt es in `variable.TropicalFish`, dazu zwei Farben."""
        self.files["geo"] = {k: g for k, g in self.files["geo"].items() if k == self.geometries["default"]}
        self.shot = {**self.shot, "models": {**self.shot["models"], "large": {"geometry": javageo.parts(self.ctx, "ReefFishLargeGeometry")}}}
        picture = lambda name: self.pictures.plain(f"tropical_fish/{name}", f"kingdomsatwar:textures/entity/tropical_fish/rifffisch_{name}.png")
        self.size["large"] = self.size[self.main]
        self.geometries = {"default": self.geometries["default"], "b": self.geometry_of("large", "_b")}
        patterns = [f"{form}_muster_{i}" for form in "ab" for i in range(1, 7)]
        self.textures = {"default": picture("a"), "b": picture("b"), **{name: picture(name) for name in patterns}}
        self.materials = {"default": "tropicalfish"}
        self.controllers = [("", {"arrays": {"geometries": {"Array.form": ["Geometry.default", "Geometry.b"]},
                                             "textures": {"Array.body": ["Texture.default", "Texture.b"], "Array.pattern": [f"Texture.{name}" for name in patterns]}},
                                  "geometry": "Array.form[variable.TropicalFish.Base]", "materials": [{"*": "Material.default"}],
                                  "textures": ["Array.body[variable.TropicalFish.Base]", "Array.pattern[variable.TropicalFish.Pattern]"]}, None)]

    def cub(self):
        """Die Zeichnung des Jungen (nur, wenn es anders aussieht als die Großen)."""
        looks = self.shot["looks"]
        number = looks.get("extra", {}).get("baby", looks["base"])
        return self.nodes(number) if number != looks["base"] else None

    def young(self, drawn, controller, label_of):
        """Junge mit eigenem Bild (Kitz, Frischling) oder eigenem Modell (Fohlen: lange Beine). `scale_script` gleicht aus, dass Bedrock sie schon verkleinert."""
        self.own_young = False
        cub = self.cub()
        if not cub or self.name not in OWN_YOUNG:
            return
        main, base = cub[0], drawn[0][0]
        glow = next((n for n in cub[1:] if self.is_glow(main, n)), None)
        if main["tex"] != base["tex"]:
            ending, names = main["tex"][:-4].removeprefix(base["tex"][:-4]), []
            folder = "/baby/" in main["tex"]
            for i, nodes in enumerate(drawn):
                other = nodes[0]["tex"]
                own = main["tex"] if i == 0 else other.replace(other.split("/")[-1], "baby/" + other.split("/")[-1]) if folder else other[:-4] + ending + ".png"
                shine = glow and (glow["tex"] if i == 0 else own[:-4] + "_glow.png")
                key = "young" if i == 0 else f"young{i}"
                self.textures[key] = self.pictures.glowing(label_of(i) + "_jung", own, shine, main.get("tint"), self.calm_tint(glow)) if glow else self.pictures.plain(label_of(i) + "_jung", own, self.solid_tint(main))
                names.append(f"Texture.{key}")
            if len(names) > 1:
                controller.setdefault("arrays", {}).setdefault("textures", {})["Array.young"] = names
            grown = controller["textures"][0]
            controller["textures"] = [f"query.is_baby ? {names[0] if len(names) == 1 else f'Array.young[{self.look}]'} : {grown}"]
        if main["m"] != self.main:
            image = self.pictures.load(main["tex"])
            self.size.setdefault(main["m"], image.size)
            shown = self.visible(main)
            self.geometries["young"] = self.geometry_of(main["m"], "_jung", {p for p, yes in shown.items() if not yes}, main["at"])
            controller["geometry"] = f"query.is_baby ? Geometry.young : {controller['geometry']}"
            self.own_young = True

    def only_grown(self, drawn, used):
        """Teile, die nur die Großen haben: Was der Zeichnung des Jungen fehlt (Hörner, Kamm, Buckel), fehlt auch den Jungen der anderen Rassen."""
        cub = self.cub()
        if not cub or cub[0]["m"] != self.main:
            return set()
        big, small = self.visible(drawn[0][0]), self.visible(cub[0])
        gone = {p for p, yes in big.items() if yes and not small.get(p)}
        kinds = {p.split("_")[0] for p in gone}
        return gone | {p for p in used if not small.get(p) and p.split("_")[0] in kinds | set(self.table.get("only_grown", ()))}

    def dyed(self, label, node, parts, colors):
        """Wolle in jeder Farbe: Sie liegt auf demselben Bild wie der Leib, gefärbt wird nur ihr Stück davon – ein Durchgang statt zwei."""
        image = np.asarray(self.pictures.load(node["tex"]), float)
        h, w = image.shape[:2]
        mask = np.zeros((h, w, 1), bool)
        for part in self.shot["models"][node["m"]]["geometry"]:
            for face in (f for c in part["cubes"] for f in c["faces"]) if part["name"] in parts else ():
                v = np.array(face["v"], float)
                (u0, v0), (u1, v1) = v[:, 3:5].min(0) * [w, h], v[:, 3:5].max(0) * [w, h]
                mask[round(v0):round(v1), round(u0):round(u1)] = True
        out = []
        for i, color in enumerate(colors):
            rgb = np.array([int(color[j:j + 2], 16) / 255 for j in (0, 2, 4)] + [1])
            out.append(self.pictures.put(f"{label}_{i}", Image.fromarray(np.where(mask, image * rgb + 0.5, image).clip(0, 255).astype(np.uint8), "RGBA")))
        return out

    @staticmethod
    def is_glow(main, node):
        return node["m"] == main["m"] and node.get("type") in ("eyes", "kingdomsatwar_glow")

    @staticmethod
    def solid_tint(node):
        """Farbe ohne Durchsichtigkeit (Geister blenden sich im Spiel über die Zeit ein)."""
        tint = node.get("tint")
        return "ff" + tint[2:] if tint and tint[2:] != "ffffff" else None

    @staticmethod
    def calm_tint(node):
        """Pulsierendes Leuchten ist je nach Augenblick dunkel aufgezeichnet: mindestens drei Viertel hell."""
        tint = node.get("tint")
        if not tint:
            return None
        rgb = [int(tint[i:i + 2], 16) for i in (2, 4, 6)]
        top = max(rgb)
        if top < 1:
            return "ffbfbfbf"
        if top < 191:
            rgb = [min(255, round(c * 191 / top)) for c in rgb]
        return "ff" + "".join(f"{c:02x}" for c in rgb)

    def layers(self, rest, total):
        """Was über dem Hauptmodell liegt: zweite Bilder, andere Modelle (Wolle, Hülle, Platten …)."""
        keys = []
        for nodes in rest:
            count = {}
            for n in nodes:
                k = (n["m"], n["type"])
                count[k] = count.get(k, 0) + 1
                full = (*k, count[k])
                if full not in keys:
                    keys.append(full)
        for number, key in enumerate(keys, 1):
            per_look = []
            for nodes in rest:
                same = [n for n in nodes if (n["m"], n["type"]) == key[:2]]
                per_look.append(same[key[2] - 1] if len(same) >= key[2] else None)
            self.layer(f"s{number}", per_look, None)

    def layer(self, label, per_look, condition, bare=()):
        per_look = [n if n and self.pictures.load(n["tex"]) is not None else None for n in per_look]
        nodes = [n for n in per_look if n]
        if not nodes:
            return
        kind = nodes[0]["type"]
        model = nodes[0]["m"]
        for n in nodes:
            image = self.pictures.load(n["tex"])
            if image is not None:
                self.size.setdefault(model, image.size)
        self.geometries[label] = self.geometries["default"] if model == self.main else self.geometry_of(model, "_" + label)
        for b in self.files["geo"][self.geometries[label]]["bones"] if bare else ():     # Knochen bleibt, Kästen weg
            if b["name"] in {bone(p) for p in bare}:
                b.pop("cubes", None)
        glow = kind in ("eyes", "kingdomsatwar_glow", "energy_swirl", "entity_translucent_emissive", "breeze_wind") or nodes[0].get("bright")
        glass = kind not in ("entity_cutout", "armor_cutout_no_cull", "entity_cutout_cull") or self.pictures.glassy(nodes[0]["tex"])
        self.materials[label] = GLASSY if glass else CUTOUT
        controller = {"geometry": f"Geometry.{label}", "materials": [{"*": f"Material.{label}"}], "textures": [f"Texture.{label}"]}
        paths = {}
        for i, n in enumerate(per_look):
            if n:
                name = f"{self.name}_{label}" if len(nodes) == 1 else f"{self.name}_{label}/{i}"
                paths[i] = self.glow_only(name, n) if kind in ("eyes", "kingdomsatwar_glow") else self.pictures.plain(name, n["tex"], self.solid_tint(n))
        if len(set(paths.values())) > 1:
            names = []
            for i in range(len(per_look)):
                key = f"{label}_{i}"
                self.textures[key] = paths.get(i) or next(iter(paths.values()))
                names.append(f"Texture.{key}")
            controller["arrays"] = {"textures": {"Array.look": names}}
            controller["textures"] = [f"Array.look[{self.look}]"]
        else:
            self.textures[label] = next(iter(paths.values()))
        if glow:
            controller["ignore_lighting"] = True
        if kind in ("energy_swirl", "breeze_wind"):
            controller["uv_anim"] = {"offset": ["query.life_time * 0.2", "query.life_time * 0.2" if kind == "energy_swirl" else 0], "scale": [1, 1]}
        hidden = [{bone(p): False} for p, yes in self.visible(nodes[0]).items() if not yes]
        if hidden:
            controller["part_visibility"] = [{"*": True}] + hidden
        if len(nodes) < len(per_look):
            looks = any_of(self.look, [i for i, n in enumerate(per_look) if n], len(per_look))
            condition = looks if condition is None else f"({looks}) && ({condition})"
        self.controllers.append(("." + label, controller, condition))

    def glow_only(self, name, node):
        """Leuchten als eigene Schicht (über durchsichtigen Modellen): Helligkeit wird zur Deckkraft."""
        key = ("nur", node["tex"], node.get("tint"))
        if key not in self.pictures.done:
            image = self.pictures.load(node["tex"])
            if image is None:
                return None
            g = np.asarray(self.pictures.tint(image, self.calm_tint(node)), float)
            light = g[..., :3] * (g[..., 3:] / 255)
            top = light.max(-1, keepdims=True)
            rgb = np.where(top > 0, light / np.maximum(top, 1) * 255, 0)
            self.pictures.done[key] = self.pictures.put(name, Image.fromarray(np.concatenate([rgb, top], -1).round().astype(np.uint8), "RGBA"))
        return self.pictures.done[key]

    # ---- Schalter, die Teile zeigen oder verbergen

    def switched_parts(self):
        """Teile, die ein Schalter des Zeichenzustands ein- oder ausblendet (Sattel, Truhen, geschorene Wolle …)."""
        found = {}
        for key, condition in self.table.get("parts", {}).items():
            found[key] = condition
        return found

    # ---- Sattel, Panzer

    def extras(self):
        base = {(n["m"], n["tex"]) for n in self.nodes(self.shot["looks"]["base"])}
        armor = []
        for key, draw in self.shot["looks"].get("extra", {}).items():
            slot, _, item = key.partition(":")
            if not item:
                continue
            more = [n for n in self.nodes(draw) if (n["m"], n["tex"]) not in base]
            if not more:
                continue
            if slot == "saddle":
                parts = self.shot["models"][more[0]["m"]]["geometry"]
                tack = [p for p in parts if re.search("saddle|bridle|reins", p["name"])] or [p for p in parts if p["name"] in ("shell", "body") and p["cubes"]][-1:]
                if self.pictures.load(more[0]["tex"]) is None:
                    self.pictures.leather(more[0]["tex"], tack)
                # der Leib des Tiers steckt noch einmal im Sattelmodell: weg damit
                self.layer("sattel", [more[0]] * len(self.look_keys), "query.is_saddled", {p["name"] for p in parts if p["cubes"] and p not in tack})
            elif slot == "body":
                armor.append((item, more))
        for label, spec in self.table.get("layers", {}).items():
            self.own_layer(label, spec)
        condition = self.table.get("armor")
        if armor and self.table.get("armor_paths"):
            self.vanilla_armor(armor[0][1][0]["m"], self.table["armor_paths"], condition)
        elif armor and condition:
            self.armor([(i, m) for i, m in armor if all(n["tex"].startswith("kingdomsatwar:") for n in m)], condition)
        if armor and self.table.get("own_armor"):          # unsere Harnische an einem Tier, das auch die von Minecraft trägt
            self.armor([(i, m) for i, m in armor if all(n["tex"].startswith("kingdomsatwar:") for n in m)], self.table["own_armor"], "harnisch")

    def own_layer(self, label, spec):
        """Eine Schicht, die der Export nicht mitgezeichnet hat (Sattel des Greifen, die Truhe um die Mimik): Kästen je Knochen, wie in Java
        (u, v, x, y, z, Breite, Höhe, Tiefe[, Zugabe]). `texture` ist ein Bild der Mod oder, mit „textures/…“, eins von Minecraft (nur der Name)."""
        main = self.files["geo"].get(self.geometries["default"])
        path, size = spec["texture"], spec.get("size")
        if not path.startswith("textures/"):
            texture = f"kingdomsatwar:textures/entity/{path}.png"
            image = self.pictures.load(texture)
            if image is None:
                self.warnings.append(f"Schicht {label}: Bild fehlt")
                return
            path, size = self.pictures.plain(f"{self.name}_{label}", texture, None), image.size
        extra = []
        for name, cubes in spec["cubes"].items():
            holder = next(b for b in main["bones"] if b["name"] == bone(name))
            px, py, pz = holder["pivot"]
            extra.append({"name": f"{label}_{name}", "parent": holder["name"], "pivot": holder["pivot"], "cubes": [
                {"origin": rig.vec(px + x, py - y - h, pz + z), "size": [w, h, d], "uv": [u, v], **({"inflate": more[0]} if more else {})} for u, v, x, y, z, w, h, d, *more in cubes]})
        identifier = f"geometry.kaw.{self.name}_{label}"
        bones = [{k: v for k, v in b.items() if k in ("name", "parent", "pivot", "rotation")} for b in main["bones"]]
        self.files["geo"][identifier] = {"description": {**main["description"], "identifier": identifier, "texture_width": size[0], "texture_height": size[1]}, "bones": bones + extra}
        self.geometries[label], self.materials[label], self.textures[label] = identifier, CUTOUT, path
        self.controllers.append(("." + label, {"geometry": f"Geometry.{label}", "materials": [{"*": f"Material.{label}"}], "textures": [f"Texture.{label}"]}, spec.get("when")))

    def vanilla_armor(self, model, paths, index):
        """Panzer und Decken von Minecraft: nur beim Namen genannt, das Spiel hat die Bilder selbst."""
        size = self.table.get("armor_size", (64, 64))
        self.size.setdefault(model, size)
        self.geometries["panzer"] = self.geometry_of(model, "_panzer")
        self.materials["panzer"] = CUTOUT
        names = []
        for i, path in enumerate(paths, 1):
            self.textures[f"panzer_{i}"] = path
            names.append(f"Texture.panzer_{i}")
        self.controllers.append((".panzer", {"geometry": "Geometry.panzer", "materials": [{"*": "Material.panzer"}], "arrays": {"textures": {"Array.panzer": names}},
                                             "textures": [f"Array.panzer[{index} - 1]"]}, f"{index} > 0"))

    def armor(self, armor, index, name="panzer"):
        """Panzer: ein Bild je Gegenstand; `index` ist die Formel für die Nummer (0 = keiner)."""
        if not armor:
            return
        layers = max(len(m) for _, m in armor)
        for j in range(layers):
            nodes = [m[j] if len(m) > j else None for _, m in armor]
            label = f"{name}{j + 1}" if layers > 1 else name
            first = next(n for n in nodes if n)
            image = self.pictures.load(first["tex"])
            if image is None:
                continue
            self.size.setdefault(first["m"], image.size)
            self.geometries[label] = self.geometry_of(first["m"], "_" + label)
            glow = first["type"] == "eyes"
            self.materials[label] = GLASSY if glow else CUTOUT
            names = []
            for i, n in enumerate(nodes):
                key = f"{label}_{i + 1}"
                n = n or first
                self.textures[key] = self.glow_only(f"{self.name}_{key}", n) if glow else self.pictures.plain(f"{self.name}_{key}", n["tex"], self.solid_tint(n))
                names.append(f"Texture.{key}")
            controller = {"geometry": f"Geometry.{label}", "materials": [{"*": f"Material.{label}"}], "arrays": {"textures": {"Array.panzer": names}},
                          "textures": [f"Array.panzer[{index} - 1]"]}
            if glow:
                controller["ignore_lighting"] = True
            have = [i + 1 for i, n in enumerate(nodes) if n]
            self.controllers.append(("." + label, controller, f"{index} > 0" if len(have) == len(nodes) else " || ".join(f"{index} == {i}" for i in have)))
        self.armor_items = [item for item, _ in armor]

    # ------------------------------------------------------------------ Bewegungen

    def add_animation(self, name, bones, **more):
        if not bones:
            return False
        self.files.setdefault("anim", {})[f"animation.kaw.{self.name}.{name}"] = {**more, "bones": {self.bone_name(b): c for b, c in bones.items()}}
        self.animations[name] = f"animation.kaw.{self.name}.{name}"
        return True

    @staticmethod
    def bone_name(name):
        return bone(name)

    def play(self, name, weight=None):
        self.animate.append(name if weight is None else {name: weight})

    def eased(self, name, condition, seconds):
        """Eine Variable, die in `seconds` weich zwischen 0 und 1 wechselt."""
        variable = f"variable.p_{name}"
        self.initialize.append(f"{variable} = 0;")
        self.pre.append(f"{variable} = math.clamp({variable} + (({condition}) ? query.delta_time : -query.delta_time) * {rnd(1 / seconds, 2)}, 0, 1);")
        return variable

    def follow(self, name, moved, switch):
        """Eine Haltung, die das Gerät selbst erkennt (im Wasser, an der Wand, in Fahrt): `moved` ist ihre Stärke von 0 bis 1 oder (Stärke, Anfang).
        Ein Script darf sie weiterhin einschalten (`switch`)."""
        strength, begin = moved if isinstance(moved, tuple) else (moved, 0)
        variable = f"variable.p_{name}"
        self.initialize.append(f"{variable} = {begin};")
        self.pre.append(f"{variable} = {variable} + (math.max({strength}, {switch}) - {variable}) * math.min(1, query.delta_time * 5);")
        return variable

    def halted(self):
        """`halt`: Bei diesen wurde die Ruhe in voller Fahrt aufgezeichnet (geneigt, der Mantel weht waagerecht). Im Stand richtet sie der Unterschied zum Wert 0 wieder auf;
        die Formel sagt, wie weit die Fahrt schon da ist (1 = ganz wie aufgezeichnet)."""
        for field, share in self.table.get("halt", {}).items():
            series = self.moves[f"value:{field}"]
            count = max(len(v) for part in series.values() if isinstance(part, dict) for v in part.values() if isinstance(v, list))
            full = {part: {k: v[-1] if isinstance(v, list) else v for k, v in channels.items()} for part, channels in series.items() if isinstance(channels, dict)}
            if self.add_animation("halt", rig.pose(series, full, 0, count), loop=True):
                self.initialize.append("variable.halt = 1;")
                self.pre.append(f"variable.halt = variable.halt + (math.clamp(1 - {share}, 0, 1) - variable.halt) * math.min(1, query.delta_time * 5);")
                self.play("halt", "variable.halt")

    def beating(self):
        """Flügel- und Schwanzschläge: Kurven über eine Phase, die mit dem Tempo schneller läuft (entity_waves.py)."""
        spec = entity_waves.WAVES.get(self.name)
        if not spec:
            return
        self.initialize.append("variable.takt = math.random(0, 360);")
        # (nach zehn Runden von vorn: Dort beginnen auch die Kurven neu, die halb oder um ein Zehntel schneller laufen)
        self.pre.append(f"variable.takt = math.mod(variable.takt + query.delta_time * ({spec['speed']}), 3600);")
        if self.add_animation("takt", entity_waves.bones(self.name), loop=True):
            self.play("takt", spec.get("weight"))

    def whole(self):
        """Was Java erst beim Zeichnen am ganzen Leib dreht oder nur im Zusammenspiel zeigt (entity_waves.py, WHOLE)."""
        spec = entity_waves.WHOLE.get(self.name, {})
        self.initialize += spec.get("begin", [])
        self.pre += spec.get("also", [])
        if "gait" in spec:
            weight, gait, length = spec["gait"]
            times, moves = entity_waves.sampled(gait, length)
            if self.add_animation("galopp", rig.clip(moves, times), loop=True, animation_length=rnd(length, 4), anim_time_update="query.modified_distance_moved"):
                self.play("galopp", weight)
        for name, (weight, bones) in spec.get("clips", {}).items():
            if self.add_animation(name, bones, loop=True):
                self.play(name, weight)

    def movements(self):
        m = self.moves
        if "fly" in self.clips:
            self.dragon()
            return
        if "idle" not in m:
            return
        rest = m["idle"]
        if self.table.get("rest_as"):
            rest = self.clips.get(self.table["rest_as"], rest)
        self.rest = rest
        ticks = max((len(v) for part in rest.values() if isinstance(part, dict) for v in part.values() if isinstance(v, list)), default=480)
        bones, length = rig.idle(rest, ticks)
        self.add_animation("idle", bones, loop=True, **({"animation_length": length} if length else {}))
        if bones:
            self.play("idle")
        for name, bones in self.table.get("also_moves", {}).items():
            self.add_animation(name, bones, loop=True)
            self.play(name)
        self.walking(rest)
        look = rig.look(m["look_yaw"], m["look_pitch"], rest)
        if self.add_animation("look", look, loop=True):
            self.play("look", self.table.get("look_weight"))
        if "swing" in m:
            bones = rig.swing(m["swing"], rest)
            if self.add_animation("swing", bones, loop=True, animation_length=1, anim_time_update="variable.attack_time"):
                self.play("swing", "variable.attack_time > 0")
        self.holding_poses(rest)
        self.halted()
        self.beating()
        self.whole()
        self.gesture_clips(rest)
        self.baby()

    def walking(self, rest):
        m, table = self.moves, self.table
        if table.get("no_walk"):
            return
        bones, cycle = rig.walk(m["walk"], rest)
        if not bones:
            return
        # Stärke: Vergleich mit dem langsamen Gang – meist wächst der Ausschlag mit dem Tempo
        if self.add_animation("walk", bones, loop=True, animation_length=cycle, anim_time_update=table.get("walk_time", "query.modified_distance_moved")):
            self.play("walk", table.get("walk_weight", entity_waves.WHOLE.get(self.name, {}).get("walk", entity_waves.STEP)))
        # (gleich nach dem Gang: „this“ ist hier der schwingende Arm, noch ohne Hieb und Blick)
        if self.name in entity_waves.HOLDS and self.add_animation("haelt", entity_waves.HELD, loop=True):
            self.play("haelt", entity_waves.HOLDS[self.name])

    def holding_poses(self, rest):
        """Dauernde Haltungen (sitzt, wütend, geduckt …): je Haltung eine Bewegung, deren Stärke weich auf- und abgeht."""
        bit = 0
        rules = self.table.get("poses", {})
        for key, series in {**self.moves, **{k: v for k, v in self.clips.items() if isinstance(v, dict) and k.startswith("on:")}}.items():
            kind, _, field = key.partition(":")
            if kind not in ("flag", "value", "on") or field in self.IGNORE or field in self.table.get("skip", ()):
                continue
            if kind != "on" and f"on:{field}" in self.clips:
                continue        # die Fassung mit laufender Zeit ist die bessere
            name = re.sub(r"(?<!^)(?=[A-Z])", "_", field).lower()
            name = re.sub(r"^is_|_animation$|_amount$|_factor$", "", name)
            if kind == "on":
                moving, length = rig.idle(series, 240)
                still, _ = rig.idle(rest, 240)
                bones = self.grown(self.difference(moving, still))
                extra = {"animation_length": length} if length else {}
            else:
                count = max((len(v) for part in series.values() if isinstance(part, dict) for v in part.values() if isinstance(v, list)), default=1)
                bones, extra = rig.pose(series, rest, count - 1, count), {}
                if not bones and rules.get(name):      # am Ende der Reihe ist alles wieder wie in Ruhe (ein Sprung, der aufkommt): Es gilt ihre Mitte
                    bones = rig.pose(series, rest, count // 2, count)
            if not bones or name in self.poses:
                continue
            condition, moved = rules.get(name), self.table.get("moved", {}).get(name)
            if condition is None:
                condition = f"{pose_on(bit)}"
                self.poses[name] = bit
                bit += 1
                if bit > 20:
                    self.warnings.append("mehr als 20 Haltungen")
                    break
            elif condition == "":
                continue
            if name in entity_waves.WHOLE.get(self.name, {}).get("replaces", ()):      # der erste Augenblick einer Uhr oder ein fester Neigungswinkel: dort läuft er
                continue
            if self.add_animation(name, bones, loop=True, **extra):
                seconds = self.table.get("seconds", {}).get(name, 0.3)
                self.play(name, self.follow(name, moved, condition) if moved else self.eased(name, condition, seconds))

    @staticmethod
    def grown(bones):
        """Manche Haltung wurde an einem Kind aufgenommen (Zombies im Zorn): Dessen halbe Glieder gehören nicht dazu, sonst schrumpfte der Große."""
        if bones.get("head", {}).get("scale") != [0.75] * 3 or sum(e.get("scale") == [0.5] * 3 for e in bones.values()) < 4:
            return bones
        return {b: rest for b, e in bones.items() if (rest := {k: v for k, v in e.items() if k != "scale"})}

    @staticmethod
    def difference(moving, still):
        """Bewegung ohne das gewöhnliche Stehen: Formeln und Zahlen werden voneinander abgezogen, der Maßstab bleibt."""
        out = {}
        for b in set(moving) | set(still):
            entry = {}
            for kind in ("rotation", "position", "scale"):
                x, y = moving.get(b, {}).get(kind), still.get(b, {}).get(kind)
                if x == y or x is None and y is None:
                    continue
                if isinstance(x, dict) or isinstance(y, dict):
                    entry[kind] = x if x is not None else [0, 0, 0] if kind != "scale" else [1, 1, 1]
                    continue
                if kind == "scale":
                    if x is not None:
                        entry[kind] = x
                    continue
                x, y = x or [0, 0, 0], y or [0, 0, 0]
                values = []
                for a, c in zip(x, y):
                    if a == c:
                        values.append(0)
                    elif c == 0:
                        values.append(a)
                    elif isinstance(a, str) or isinstance(c, str):
                        values.append(f"({a})-({c})")
                    else:
                        values.append(rnd(a - c, 3))
                if any(v != 0 for v in values):
                    entry[kind] = values
            if entry:
                out[b] = entry
        return out

    # ---- Drachen

    def dragon(self):
        """Die Drachen sind mit ihren Federn aufgezeichnet. Stehen, Gehen, Galopp, Sitzen, Fliegen, Steigen, Sinken und Gleiten sind ganze
        Haltungen, deren Anteile zusammen immer eins ergeben; Angriffe und Launen kommen als Unterschied zur Ruhe obendrauf."""
        c = self.clips
        tamed = bool(c.get("_tamed"))
        if tamed:
            # Aufgezeichnet ist ein frisch geschlüpfter Drache: Kopf anderthalbmal so groß, kurzer Hals, kleine Schwingen (DragonModel, „Jungtiere“). Das gehört nur den Jungen
            # und kommt mit der Bewegung „young“ je nach Größe dazu – bis 1.0.7 galt es für alle und bei den Jungen doppelt: Ihre Köpfe stießen auf den Boden
            c = {name: self.full_grown(series) for name, series in c.items()}
            c["sit"] = self.curled(c["sit"])
        c = {name: series if name.endswith("_air") or name in ("fly", "climb", "dive", "glide") else self.tail_on_ground(series, name == "sit") for name, series in c.items()}
        flying, sits = "query.property('kingdomsatwar:flying')", "query.property('kingdomsatwar:mode') == 1"
        air = flying if tamed else f"{pose_on(0)}"
        self.initialize += ["variable.luft = 0;", "variable.sitz = 0;", "variable.gang = 0;", "variable.lauf = 0;", "variable.weg = 0;", "variable.steigt = 0;", "variable.gleitet = 0;",
                            "variable.neigung = 0;"]
        ease = lambda v, target, speed: f"variable.{v} = variable.{v} + (({target}) - variable.{v}) * math.min(1, query.delta_time * {speed});"
        size = self.scales[0]
        # wie schnell es läuft, in Schrittfolgen: der Weg je Schrittfolge wächst mit der Größe (minecraft:scale steckt schon in ground_speed)
        self.pre += [ease("luft", air, 5), ease("sitz", f"{sits} && !{flying}" if tamed else pose_on(1), 5),
                     ease("gang", "query.is_on_ground && query.modified_move_speed > 0.03", 8),
                     ease("lauf", "math.clamp((query.ground_speed - 3.2) / 2, 0, 1)" if tamed else "0", 4)]
        if tamed:
            # Steigwinkel in Grad; Schräglage aus der Drehung des Rumpfs (wie in Java: viermal die Wende je Tick, höchstens 32 Grad); auf schneller
            # Fahrt geradeaus wechseln ein paar kräftige Schläge mit Gleiten; der Schlag geht beim Steigen schneller
            self.initialize += ["variable.gier = query.body_y_rotation;", "variable.kurve = 0;", "variable.schlag = 0;", "variable.jung = 0;"]
            self.pre += ["t.winkel = math.atan2(query.vertical_speed, math.max(query.ground_speed, 1.6));",
                         ease("steigt", "math.clamp(t.winkel / 25, -1, 1)", 3),
                         ease("gleitet", "query.ground_speed > 4 && (t.winkel < -8 || (query.ground_speed > 16 && t.winkel < 12 && math.sin(query.life_time * 50) > 0.1))", 2.2),
                         ease("neigung", "math.clamp(t.winkel, -62, 50)", 3),
                         "t.wende = math.min_angle(query.body_y_rotation - variable.gier); variable.gier = query.body_y_rotation;",
                         ease("kurve", "query.delta_time > 0 ? math.clamp(-t.wende / (query.delta_time * 20) * 4, -34, 34) : variable.kurve", 2.6),
                         "variable.schlag = variable.schlag + query.delta_time * (1 + 0.35 * math.max(variable.steigt, 0) - 0.18 * math.clamp(query.ground_speed / 25, 0, 1));",
                         "variable.jung = math.clamp((1 - query.model_scale) / 0.72, 0, 1);"]
        else:
            self.pre += [ease("steigt", "math.clamp(query.vertical_speed / 4, -1, 1)", 3),
                         ease("gleitet", "query.vertical_speed < -0.6 && query.ground_speed > 4", 2.5),
                         ease("neigung", "math.clamp(query.vertical_speed * 6, -35, 35)", 3)]
        ground, fly = "(1 - variable.luft)", "variable.luft"
        ticks = 240

        def absolute(name, source, weight, time=None, length=None, loop=True):
            series = c[source]
            count = max((len(v) for part in series.values() if isinstance(part, dict) for v in part.values() if isinstance(v, list)), default=1)
            step = 1.0 if length is None else length / max(1, count - 1)
            moves = rig.tracks(series, count)
            times = np.arange(count) * (0.05 if length is None else step)
            if loop and length is None:          # Schleife: das Ende weich in den Anfang führen
                for e in moves.values():
                    for kind, v in e.items():
                        blend = np.linspace(0, 1, 21)[:, None]
                        v[-21:] = v[-21:] * (1 - blend) + v[0] * blend
            elif loop:                           # ein Schlag, eine Schrittfolge: Schwanz und Bartfäden schwingen in einem anderen Takt als der Flügel. Was am Ende bis zum
                for e in moves.values():         # Anfang fehlt, verteilt sich auf den ganzen Durchlauf – sonst zuckte der Drache an jeder Naht, einmal je Sekunde
                    for kind, v in e.items():
                        gap = v[-1] - v[0]
                        if kind == "rotation":
                            gap = gap - 360 * np.round(gap / 360)
                        v -= np.linspace(0, 1, len(v))[:, None] * gap
            more = {"animation_length": rnd(times[-1], 4)}
            if time:
                more["anim_time_update"] = time
            if self.add_animation(name, rig.clip(moves, times), loop=True, **more):
                self.play(name, weight)

        absolute("idle", "idle", f"{ground} * (1 - variable.sitz) * (1 - variable.gang)")
        if tamed:
            for name, note, share in (("walk", "_walk", "(1 - variable.lauf)"), ("run", "_run", "variable.lauf")):
                blocks = c[note]["blocks"]
                absolute(name, name, f"{ground} * (1 - variable.sitz) * variable.gang * {share}", f"query.anim_time + query.delta_time * query.ground_speed / ({rnd(blocks, 3)} * variable.groesse)", 1.0)
            absolute("sit", "sit", f"{ground} * variable.sitz")
        else:
            absolute("walk", "walk", f"{ground} * variable.gang")
        beat = 2 * math.pi / 6
        clock = "variable.schlag" if tamed else None
        absolute("fly", "fly", f"{fly} * (1 - variable.gleitet) * (1 - math.abs(variable.steigt))", clock, beat)
        absolute("climb", "climb", f"{fly} * (1 - variable.gleitet) * math.max(variable.steigt, 0)", clock, beat)
        absolute("dive", "dive", f"{fly} * (1 - variable.gleitet) * math.max(-variable.steigt, 0)", clock, beat)
        absolute("glide", "glide", f"{fly} * variable.gleitet")
        # Blick und Neigung im Flug
        parts = {p["name"] for p in self.shot["models"][self.main]["geometry"]}
        neck = sorted(p for p in parts if re.fullmatch(r"neck_?\d*", p))
        look = {}
        for n in neck + ["head"]:
            share = rnd(1 / (len(neck) + 1), 2)
            look[n] = {"rotation": [f"query.target_x_rotation * {rnd(share * 0.8, 2)}", f"query.target_y_rotation * {share}", 0]}
        self.add_animation("look", look, loop=True)
        self.play("look")
        if tamed:
            self.tame_dragon(neck, parts, beat)
        for g in self.files["geo"].values():      # Schwingen und Sturzflug ragen weit über die Ruhehaltung hinaus
            box = g["description"]
            box["visible_bounds_height"] = max(box["visible_bounds_height"], 9)
            box["visible_bounds_offset"] = [0, 1.2, 0]
        self.poses.update({"air": 0, "sleep": 1} if not tamed else {})
        rests = {False: c.get("base", c["idle"]), True: c.get("base_air", c["fly"])}
        names = {1: "bite", 2: "claw", 3: "tail_sweep", 4: "wing_buffet", 5: "roar", 6: "stomp", 7: "take_off", 8: "land", 9: "breath", 10: "air_breath", 11: "volley", 12: "rain",
                 13: "ring", 14: "erupt", 15: "special_1", 16: "special_2"}
        for key, series in c.items():
            if not isinstance(series, dict) or key in ("idle", "walk", "run", "sit", "fly", "climb", "dive", "glide", "base", "base_air", "_walk", "_run"):
                continue
            in_air = key.endswith("_air")
            plain = key[:-4] if in_air else key
            if plain.startswith("attack:"):
                name = names[int(plain[7:])]
            elif plain.startswith("mood:"):
                name = "mood_" + plain[5:]
            else:
                name = plain.replace(":", "_")
            bones, seconds = rig.gesture(series, rests[in_air])
            if bones and self.add_animation(name + ("_air" if in_air else ""), bones, animation_length=seconds,
                                            **({"loop": "hold_on_last_frame"} if name in ("state_awakening", "state_slumber", "death") else {})):
                self.gestures[name + ("_air" if in_air else "")] = rnd(seconds * 20, 0)
        if tamed:
            self.aimed_bites(neck)

    #: Was DragonModel einem Jungtier an Maßen gibt: Teil -> (Achsen, Faktor); „young“ in tame_dragon gibt genau das zurück
    HATCHLING = {"head": (("sx", "sy", "sz"), 1.55), "neck1": (("sz",), 0.75), "neck2": (("sz",), 0.75), "neck3": (("sz",), 0.75), "wing_l": (("sx", "sy", "sz"), 0.65), "wing_r": (("sx", "sy", "sz"), 0.65)}

    def full_grown(self, series):
        """Eine aufgezeichnete Reihe ohne die Maße des Jungtiers."""
        if not isinstance(series, dict):
            return series
        out = dict(series)
        for part, (axes, factor) in self.HATCHLING.items():
            if isinstance(out.get(part), dict):
                even = lambda v: [x / factor for x in v] if isinstance(v, list) else v / factor  # noqa: B023, E731
                out[part] = {k: even(v) if k in axes else v for k, v in out[part].items()}
        return out

    def curled(self, series, more=0.06):
        """Im Sitzen legt sich der Schwanz um den Leib: seit Java 1.1 enger als in der Aufzeichnung (DragonEntityMotion.sit: 0,36 statt 0,3 Bogenmaß an jedem Glied nach dem ersten)."""
        if not isinstance(series, dict):
            return series
        out = dict(series)
        for part in out:
            if re.fullmatch(r"tail[2-9]", part) and isinstance(out[part], dict):
                turn = out[part].get("ry", 0.0)
                out[part] = {**out[part], "ry": [x + more for x in turn] if isinstance(turn, list) else turn + more}
        return out

    def tail_on_ground(self, series, lies=False, ground=23.8):
        """Der Schwanz geht nicht durch den Boden: Jedes Glied, das tiefer reichte, hebt sich gerade so weit, dass es aufliegt. In Java zieht das Sitzen ihn an der Wurzel hinab statt
        hinaus (DragonEntityMotion.sit): Er steckte anderthalb Blöcke tief in der Erde, und wer seinen Drachen sitzen ließ, sah nur noch einen Stumpf; ebenso die Bosse, die sich
        aufbäumen. `lies`: Er liegt auf ganzer Länge auf. (Maße und Winkel wie in Java: y nach unten, Boden bei 24, Bogenmaß)"""
        parts = {p["name"]: p for p in self.shot["models"][self.main]["geometry"]}
        tail = sorted((p for p in parts if re.fullmatch(r"tail\d+", p)), key=lambda p: int(p[4:]))
        if not isinstance(series, dict) or not tail:
            return series

        def turned(x, y, z):
            cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
            return np.array([[cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx], [sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx], [-sy, cy * sx, cy * cx]])

        def now(part, i):
            """Drehung, Ort und Größe eines Teils im Augenblick `i`."""
            of = series.get(part, {})
            read = lambda k, rest=0.0: v[min(i, len(v) - 1)] if isinstance(v := of.get(k, rest), list) else v  # noqa: E731
            return ([r + read(k) for r, k in zip(parts[part]["rot"], rig.ROT)], np.array(parts[part]["at"], float) + [read(k) for k in rig.POS], np.array([read(k, 1.0) for k in rig.SCALE]))

        def hull(part):
            """Alle Ecken eines Glieds samt dem, was fest an ihm sitzt (Stacheln)."""
            points = [[(c["min"], c["max"])[k >> a & 1][a] for a in range(3)] for c in parts[part]["cubes"] for k in range(8)]
            for name, p in parts.items():
                if p.get("parent") == part and name not in tail and (more := hull(name)):
                    points += (np.array(more) @ turned(*p["rot"]).T + p["at"]).tolist()
            return points

        before, part = [], parts[tail[0]].get("parent")
        while part:
            before.insert(0, part)
            part = parts[part].get("parent")
        count = max((len(v) for e in series.values() if isinstance(e, dict) for v in e.values() if isinstance(v, list)), default=1)
        ends, bent, raised = {}, {link: [] for link in tail}, set()
        for link in tail:                                                # (es zählt die hintere Hälfte eines Glieds: Wo es ansetzt, bestimmt das vorige)
            points = np.array(hull(link) or [[0, 0, 0]], float)
            ends[link] = points[points[:, 2] >= points[:, 2].max() / 2].T
        for i in range(count):
            m, at, over = np.eye(3), np.zeros(3), 0.0                    # (`over`: so weit hob er sich bisher – das nächste Glied holt es ein, soweit der Boden es lässt)
            for part in before:
                turn, place, size = now(part, i)
                at, m = at + m @ place, m @ turned(*turn) * size
            for link in tail:
                (told, y, z), place, size = now(link, i)
                at, x = at + m @ place, told - over
                depth = lambda x: (m[1] @ (turned(x, y, z) * size) @ ends[link]).max() + at[1]  # noqa: B023, E731
                if lies or depth(x) > ground:
                    steps = [x + k / 10 for k in range(-12 if lies else 0, 17)]
                    up = next((k for k, s in enumerate(steps) if depth(s) <= ground), None)
                    if not up:                                           # (schon der Anfang des Glieds liegt zu tief oder zu hoch)
                        x = min(steps, key=depth) if up is None else steps[0]
                    else:
                        low, x = steps[up - 1], steps[up]
                        for _ in range(9):
                            half = (low + x) / 2
                            low, x = (half, x) if depth(half) > ground else (low, half)
                if abs(x - told) > 1e-6:
                    raised.add(link)
                bent[link].append(x - parts[link]["rot"][0])
                over, m = over + x - told, m @ turned(x, y, z) * size
        return {**series, **{link: {**series.get(link, {}), "rx": bent[link]} for link in raised}}

    def aimed_bites(self, neck):
        """Der gezielte Biss (DragonEntityMotion.snapBite, „dip“): Der Export kennt nur den geradeaus. Was Hals, Kopf und Brust anders machen, wenn es hinab zu einem
        kleinen Gegner geht oder hinauf zu einem fliegenden, spielt als eigene Geste daneben – ein Vielfaches des Bisses selbst, im Verhältnis der Zahlen aus Java."""
        straight = self.files["anim"].get(f"animation.kaw.{self.name}.bite")
        if not straight:
            return
        bones = straight["bones"]
        curve = lambda bone: {t: v[0] for t, v in bones.get(bone, {}).get("rotation", {}).items()}  # noqa: E731
        first = curve(neck[0])
        most = max(first.values(), default=0) or 1
        # (hinab nur gut halb so weit wie in Java: Dort fährt die Schnauze bis zu einem Dreiviertelblock tief in den Boden)
        for name, down, up in (("bite_deep", 0.55, 0), ("bite_down", 0.3, 0), ("bite_up", 0, 0.5), ("bite_high", 0, 1)):
            shares = {**{n: (0.55 * down - 0.5 * up) / 0.6 for n in neck}, "head": (0.3 * down - 0.2 * up) / -0.25, "body": (0.1 * down - 0.12 * up) / 0.05}
            moves = {bone: {"rotation": {t: [rnd(x * share, 2), 0, 0] for t, x in curve(bone).items()}} for bone, share in shares.items() if curve(bone)}
            if down:                                                                   # die Brust senkt sich
                moves.setdefault("body", {})["position"] = {t: [0, rnd(-1.2 * down * max(0, x) / most, 2), 0] for t, x in first.items()}
            if self.add_animation(name, moves, animation_length=straight["animation_length"]):
                self.gestures[name] = rnd(straight["animation_length"] * 20, 0)

    def tame_dragon(self, neck, parts, beat):
        """Was die eigenen Drachen dazu brauchen: Schräglage in Kurven, steiler Sturzflug, die Gestalt der Jungen, der Schlag der Schwingen im Ohr."""
        tail = sorted(p for p in parts if re.fullmatch(r"tail\d+", p))
        # (climb und dive neigen den Rumpf schon um 25 Grad; hier kommt dazu, was fehlt)
        rest = "(variable.neigung - 25 * variable.steigt * (1 - variable.gleitet))"
        lean = {"body": {"rotation": [f"-0.6 * {rest} * variable.luft", 0, "0.75 * variable.kurve * variable.luft"]}}
        for t in tail:
            lean[t] = {"rotation": [f"-0.05 * {rest} * variable.luft", "-0.05 * variable.kurve * variable.luft", 0]}
        self.add_animation("lean", lean, loop=True)
        self.play("lean")
        # Junge haben einen großen Kopf, einen kurzen Hals und kleine Schwingen. Kürzer wird der Hals, indem jedes Glied ein Stück in das vorige gleitet: Bis 1.0.11 war er wie in Java
        # gestaucht, und alles, was daran hängt, mit ihm – auf dem Hals der Jungen saß ein plattgedrückter, schiefer Kopf (gemeldet am 27.12.2026)
        young = {"head": {"scale": "1 + 0.55 * variable.jung"}}
        at = {b["name"]: b["pivot"] for b in self.files["geo"][self.geometries["default"]]["bones"]}
        for behind, link in zip(neck, neck[1:] + ["head"]):
            young.setdefault(link, {})["position"] = [0, 0, f"{rnd(0.38 * math.dist(at[behind], at[link]), 2)} * variable.jung"]
        for w in ("wing_l", "wing_r"):
            young[w] = {"scale": "1 - 0.35 * variable.jung"}
        self.add_animation("young", young, loop=True)
        self.play("young", "variable.jung > 0")          # (die Maße rechnen schon mit `jung`: als Gewicht noch einmal, wären Halbwüchsige zu erwachsen)
        self.files["anim"][f"animation.kaw.{self.name}.flap"] = {"loop": True, "animation_length": rnd(beat, 4), "anim_time_update": "variable.schlag",
                                                                "sound_effects": {str(rnd(beat * 0.3, 3)): {"effect": "flap"}}}
        self.animations["flap"] = f"animation.kaw.{self.name}.flap"
        controller = f"controller.animation.kaw.{self.name}.flap"
        self.anim_controllers[controller] = {"initial_state": "boden", "states": {
            "boden": {"transitions": [{"luft": "variable.luft > 0.4 && variable.gleitet < 0.5"}]},
            "luft": {"animations": ["flap"], "transitions": [{"boden": "variable.luft < 0.4 || variable.gleitet > 0.5"}]}}}
        self.animations["c_flap"] = controller
        self.play("c_flap")
        self.table.setdefault("description", {})["sound_effects"] = {"flap": "kaw.entity.dragon.flap"}

    # ---- Angriffe und Gesten

    def gesture_clips(self, rest):
        """Bewegungen mit Anfang und Ende. Die Scripts rufen sie mit play(wesen, "name"); `triggers` startet sie von selbst."""
        found = {}
        for source in (self.moves, self.clips):
            for key, series in source.items():
                if isinstance(series, dict) and set(series) == {"rest", "run"}:
                    name = re.sub(r"(?<!^)(?=[A-Z])", "_", key.split(":", 1)[-1] if key.startswith("state:") else key.replace(":", "_")).lower()
                    name = re.sub(r"_animation(_state)?$|_state$", "", name) or name
                    bones, seconds = rig.gesture(series["run"], series["rest"])
                    found[name] = (bones, seconds)
        for kind in ("attack", "special", "gesture"):
            still = self.clips.get(f"{kind}:rest")
            for key, series in self.clips.items():
                if still is None or not key.startswith(kind + ":") or key.endswith(":rest"):
                    continue
                bones, seconds = rig.gesture(series, still)
                found[f"{kind}_{key.split(':')[1]}"] = (bones, seconds)
        dying = entity_deaths.clip(self.name, self.shot["models"][self.main]["geometry"], rest)
        if dying and "death" not in found:
            found["death"] = dying
        triggers = self.table.get("triggers", {})
        for name, (bones, seconds) in found.items():
            if name in self.table.get("skip", ()):
                continue
            label = name if name not in self.animations else f"{name}_2"
            held = name in self.table.get("held", ()) or bool(dying) and name == "death"
            if not self.add_animation(label, entity_deaths.sized(self.name, name, bones), **({"loop": "hold_on_last_frame"} if held else {}), animation_length=seconds):
                continue
            self.gestures[label] = rnd(seconds * 20, 0)
            condition = triggers.get(name)
            if condition is None and name == "attack":
                condition = "variable.attack_time > 0"
            if condition:
                self.trigger(label, condition, held)

    def trigger(self, name, condition, held):
        controller = f"controller.animation.kaw.{self.name}.{name}"
        end = f"!({condition})" if held else "query.all_animations_finished"
        self.anim_controllers[controller] = {"initial_state": "aus", "states": {
            "aus": {"transitions": [{"an": condition}], "blend_transition": 0.15},
            "an": {"animations": [name], "transitions": [{"aus": end}], "blend_transition": 0.2}}}
        self.animations["c_" + name] = controller
        self.play("c_" + name)

    def baby(self):
        """Jungtiere: dasselbe Modell halb so groß (minecraft:scale), aber mit großem Kopf."""
        cub = self.cub()
        if not cub:
            return
        if cub[0]["m"] == self.main or self.own_young:
            # Was die Großen an Größe schon haben, bringt die Ruhe mit, auch dem eigenen Modell der Jungen. (Bis 1.0.11 zählte es dort doppelt: Fohlen standen mit den Hufen im
            # Boden, Eselfohlen schwebten, und der Geistling war doppelt so groß und steckte drei Blöcke tief in der Erde.)
            grown = self.nodes(self.shot["looks"]["base"])[0].get("parts", {})
            size = {p: rnd(c["sx"] / grown.get(p, {}).get("sx", 1), 3) for p, c in cub[0].get("parts", {}).items() if "sx" in c}
        else:
            names = {p["name"] for p in self.shot["models"][self.main]["geometry"]}
            size = {next((n for n in ("head", "head_parts", "neck") if n in names), None): 1.45}
        if self.add_animation("baby", {p: {"scale": s} for p, s in size.items() if p and abs(s - 1) > 0.01}, loop=True):
            self.play("baby", "query.is_baby")

    # ------------------------------------------------------------------ Schreiben

    def scale_script(self):
        scales = self.scales
        if self.table.get("scale"):
            return self.table["scale"]
        text = str(scales[0])
        for value in sorted(set(scales) - {scales[0]}):
            text = f"{any_of(self.look, [i for i, s in enumerate(scales) if s == value], len(scales))} ? {value} : ({text})"
        if self.own_young:              # (das eigene Modell der Jungen ist manchmal schon klein gebaut; Bedrock verkleinert sie noch einmal: `young_scale`)
            grow = rnd(abs(placement(self.cub()[0]["at"])[0]) / scales[0] / self.table.get("young_scale", 0.5), 3)
            if abs(grow - 1) > 1e-3:
                return f"query.is_baby ? {grow} : ({text})"
        return None if len(set(scales)) == 1 and abs(scales[0] - 1) < 1e-3 else text

    def write(self):
        ctx, name = self.ctx, self.name
        ctx.write("rp", f"models/entity/{name}.geo.json", {"format_version": "1.12.0", "minecraft:geometry": list(self.files["geo"].values())})
        if self.files.get("anim"):
            ctx.write("rp", f"animations/{name}.animation.json", {"format_version": "1.8.0", "animations": self.files["anim"]})
        if self.anim_controllers:
            ctx.write("rp", f"animation_controllers/{name}.animation_controllers.json", {"format_version": "1.10.0", "animation_controllers": self.anim_controllers})
        controllers, order = {}, []
        for suffix, controller, condition in self.controllers:
            key = f"controller.render.kaw.{name}{suffix}"
            controllers[key] = controller
            order.append(key if condition is None else {key: condition})
        ctx.write("rp", f"render_controllers/{name}.render_controllers.json", {"format_version": "1.8.0", "render_controllers": controllers})
        scripts = {}
        initialize = self.table.get("initialize", []) + self.initialize
        pre = self.table.get("pre_animation", []) + self.pre
        if initialize:
            scripts["initialize"] = initialize
        if pre:
            scripts["pre_animation"] = pre
        if self.animate:
            scripts["animate"] = self.animate
        scale = self.scale_script()
        if scale:
            scripts["scale"] = scale
        scripts.update(self.table.get("scripts", {}))
        description = {"identifier": self.identifier, "min_engine_version": "1.26.0", "materials": self.materials, "textures": self.textures,
                       "geometry": self.geometries, **({"animations": self.animations} if self.animations else {}),
                       **({"scripts": scripts} if scripts else {}), "render_controllers": order}
        if any(n.endswith("Item") for g in self.files["geo"].values() for n in [b["name"] for b in g["bones"]]):
            description["enable_attachables"] = True
        description.update(self.table.get("description", {}))
        egg = ctx.source(f"assets/kingdomsatwar/textures/item/{name}_spawn_egg.png")
        if egg:
            path = ctx.copy_texture(f"item/{name}_spawn_egg", f"item/{name}_spawn_egg")
            description["spawn_egg"] = {"texture": ctx.item_texture(f"{name}_spawn_egg", path), "texture_index": 0}
        ctx.write("rp", f"entity/{name}.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": description}})
        for twin, number in self.table.get("twins", {}).items():
            self.twin(twin, number, description, controllers)

    def twin(self, twin, number, description, controllers):
        """Ein Wesen des Spiels, das es bei uns nicht mehr gibt, das ein Ei oder eine alte Welt aber noch hervorbringt: Es bekommt dieselbe Gestalt, fest gewählt."""
        short = twin.split(":")[1]

        def fixed(data):
            text = json.dumps(data, ensure_ascii=False).replace(self.look, str(number)).replace(f"controller.render.kaw.{self.name}", f"controller.render.kaw.{short}")
            return json.loads(re.sub(r"query\.property\('kingdomsatwar:[a-z_]+'\)", "0", text))
        self.ctx.write("rp", f"render_controllers/{short}.render_controllers.json", {"format_version": "1.8.0", "render_controllers": fixed(controllers)})
        body = {k: v for k, v in description.items() if k != "spawn_egg"}
        self.ctx.write("rp", f"entity/{short}.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": {**fixed(body), "identifier": twin}}})

"""Rechnen für alles, was man in der Hand hält oder am Leib trägt: Java-Modelle von Gegenständen als Bedrock-Geometrie, und ihre Lage in der Hand.

Achsen: „Datei“ heißt hier das Maß der Bedrock-Modelle – Bildpunkte, y nach oben, der rechte Arm bei x = -5, vorn ist -z. Ein Java-Gegenstand steht
in einem Würfel von 0 bis 16; in der Datei wird daraus x' = 8 - x, y' = y, z' = z - 8.

Wie Bedrock ein Attachable anhängt (hergeleitet aus Mojangs Dreizack, Bogen und Schild): Der Punkt (0, 24, 0) des Attachables liegt auf dem
Drehpunkt des Knochens, an den `binding` es bindet (rightItem -6 15 1, leftItem 6 15 1), und macht dessen Bewegungen mit.

3. Person: Java dreht am Ende des Arms um -90° (x) und 180° (y), rückt um (1, 2, -10) und wendet die „display“-Werte an. Beides zusammen ist eine
einzige Lage gegenüber dem Knochen; der Arm selbst steht in beiden Spielen gleich.

Eigene Sicht: Bedrock zeichnet den Spieler mit einem verdrehten rechten Arm (animation.player.first_person.empty_hand). Das Auge steht vier
Bildpunkte über dem Drehpunkt des Rumpfs (EYE) und blickt nach +z; das Sichtfeld ist 70 Grad, senkrecht gemessen. Beides ist an einem Film von der PS5
eingemessen: Der Umriss eines gehaltenen Speers deckt sich dort auf einen Bildpunkt genau mit dieser Rechnung. ZOOM: Mojang hält Gegenstände anderthalbmal so weit weg und anderthalbmal so groß wie Java – im Bild ist das dasselbe."""
import math

import numpy as np
from PIL import Image

from .itemrender import default_uv, display_matrix, move, scaled, turn

EYE = np.array([0.0, 28.02, 0.0])
ZOOM = 1.5
HOLD = np.array([0.0, 24.0, 0.0])                      # dieser Punkt liegt auf dem Drehpunkt des Knochens
ARM = {"right": np.array([-5.0, 22, 0]), "left": np.array([5.0, 22, 0])}
ITEM = {"right": np.array([-6.0, 15, 1]), "left": np.array([6.0, 15, 1])}
#: der rechte Arm in eigener Sicht (Versatz, Drehung), dazu der Gegenstand; links bleibt der Arm, wie er ist
FIRST_ARM = ((13.5, -10, 12), (95, -45, 115))
FIRST_ITEM = (0, 0, -1)
#: was der Spieler mit einem Speer (Merkmal minecraft:is_spear) zusätzlich tut
SPEAR_FIRST = ((-1.5, 2, 3.5), (45, 55, -12.5))
SPEAR_THIRD = {"arm": -30.0, "item": (0, -1.5, -1.5)}
#: in Java gehalten wie ein Speer, ohne einer zu sein (item/HeldLikeSpear): Der Arm ist schräg nach vorn gehoben, in jeder Hand
LIKE_SPEARS = {"javelin", "frost_spear", "steel_halberd"}
#: Davon trägt in Bedrock das Merkmal minecraft:is_spear, was nur sticht: Erst damit hebt das Spiel den Arm und stößt zu, statt zu schlagen. Wurf- und
#: Frostspeer nicht – beim Ausholen zum Wurf spielte das Spiel sonst die Bewegung des Anlaufs mit
STABS = {"steel_halberd"}
#: so steht der Arm, wenn er etwas hält (beide Spiele), und so in Java mit einem Speer
ARM_HOLDS, ARM_JAVA_SPEAR = -18.0, math.degrees(-math.pi / 2 + 0.8)
MIRROR = np.diag([-1.0, 1, 1, 1])


# ------------------------------------------------------------------------------------------------ Drehungen und Knochen
def file_turn(x, y, z) -> np.ndarray:
    """Drehung eines Knochens oder Quaders in den Achsen der Datei (Grad): erst x, dann y, dann z; x und z laufen andersherum als üblich."""
    return turn("z", -z) @ turn("y", y) @ turn("x", -x)


def file_angles(m: np.ndarray) -> list:
    """Die Winkel zu einer Drehung – Umkehrung von file_turn."""
    sy = max(-1.0, min(1.0, -m[2, 0]))
    y = math.asin(sy)
    if abs(sy) < 0.99999:
        x, z = math.atan2(m[2, 1], m[2, 2]), math.atan2(m[1, 0], m[0, 0])
    else:
        x, z = 0.0, math.atan2(-m[0, 1], m[1, 1])
    return [-math.degrees(x), math.degrees(y), -math.degrees(z)]


def bone(pivot, position=(0, 0, 0), rotation=(0, 0, 0), scale=(1, 1, 1)) -> np.ndarray:
    """Was ein Knochen mit seinem Inhalt macht."""
    p = np.array(pivot, float)
    return move(*(p + position)) @ file_turn(*rotation) @ scaled(*scale) @ move(*-p)


def as_bone(m: np.ndarray, pivot=HOLD) -> dict:
    """Eine Lage als Kanäle eines Knochens mit diesem Drehpunkt: position, rotation, scale."""
    size = np.linalg.norm(m[:3, :3], axis=0)
    assert np.linalg.det(m[:3, :3]) > 0, "gespiegelte Lage"
    r = np.eye(4)
    r[:3, :3] = m[:3, :3] / size
    p = np.array([*pivot, 1.0])
    return {"position": (m @ p)[:3] - p[:3], "rotation": np.array(file_angles(r)), "scale": size}


def nearest_angles(angles, to) -> np.ndarray:
    """Dieselbe Drehung mit Zahlen möglichst nah an `to` (damit ein Übergang nicht einmal um sich selbst dreht)."""
    a, best = np.array(angles, float), None
    for x, y, z in (a, (a[0] + 180, 180 - a[1], a[2] + 180)):
        near = np.array([v + 360 * round((t - v) / 360) for v, t in zip((x, y, z), to)])
        if best is None or abs(near - to).sum() < abs(best - to).sum():
            best = near
    return best


# ------------------------------------------------------------------------------------------------ Lage in der Hand
#: Gegenstandswürfel (Datei) -> Gegenstandswürfel (Java)
TO_JAVA = move(8, 0, 8) @ MIRROR
#: Java-Modellraum der Wesen (Blöcke, y nach unten) -> Datei
FROM_ENTITY = move(0, 24, 0) @ np.diag([16.0, -16, 16, 1])


def third(display: dict, side="right", spear=False, java_spear=False) -> np.ndarray:
    """Lage in der Hand von außen (F5), gegenüber dem Knochen. `spear`: Bedrock hebt den Arm; `java_spear`: Java hebt ihn."""
    s = 1 if side == "right" else -1
    java = move(-5 * s / 16, 2 / 16, 0) @ turn("x", -90) @ turn("y", 180) @ move(s / 16, 2 / 16, -10 / 16) @ display_matrix(display, side == "left")
    at = FROM_ENTITY @ java @ TO_JAVA
    if spear or java_spear:
        # Beide Spiele heben den Arm mit einem Speer, Bedrock etwas weniger und nur den rechten: Der Speer soll trotzdem in dieselbe Richtung zeigen,
        # die Hand bleibt am Schaft
        grip = ITEM[side]
        at = move(*grip) @ file_turn((ARM_JAVA_SPEAR if java_spear else ARM_HOLDS) - (SPEAR_THIRD["arm"] if spear else ARM_HOLDS), 0, 0) @ move(*-grip) @ at
        if spear:
            at = move(*(-np.array(SPEAR_THIRD["item"], float))) @ at
    return move(*(HOLD - ITEM[side])) @ at


def first_view(display: dict, side="right", extra=None) -> np.ndarray:
    """Wo Java den Gegenstand in eigener Sicht zeichnet (Blöcke vor dem Auge: x rechts, y oben, z nach hinten)."""
    s = 1 if side == "right" else -1
    base = move(0.56 * s, -0.52, -0.72) if extra is None else extra
    return base @ display_matrix(display, side == "left") @ TO_JAVA


def first_bone(side="right", spear=False) -> np.ndarray:
    """Wohin Bedrock den Punkt HOLD und alles um ihn in eigener Sicht bringt (Datei -> Datei)."""
    position, rotation = np.array(FIRST_ITEM, float), (0, 0, 0)
    if side == "left":
        return bone(ITEM["left"], position) @ move(*(ITEM["left"] - HOLD))
    if spear:
        position, rotation = position + SPEAR_FIRST[0], SPEAR_FIRST[1]
    return bone(ARM["right"], *FIRST_ARM) @ bone(ITEM["right"], position, rotation) @ move(*(ITEM["right"] - HOLD))


def eye(view: np.ndarray, zoom=ZOOM) -> np.ndarray:
    """Java-Sicht (Blöcke) -> Datei, vor dem Auge von Bedrock."""
    k = 16 * zoom
    return move(*EYE) @ np.diag([k, k, -k, 1.0]) @ view


def first(display: dict, side="right", spear=False, extra=None, fit=None, down=None) -> np.ndarray:
    """Lage in eigener Sicht, gegenüber dem Knochen. `fit`: So weit schrumpft der Gegenstand um seinen Griff, `down`: so weit sinkt er (sight.py)."""
    view = first_view(display, side, extra)
    view = view if fit is None else view @ fit
    return np.linalg.inv(first_bone(side, spear)) @ eye(view if down is None else down @ view)


def use_bow(power: float) -> np.ndarray:
    """Java: so steht der gespannte Bogen vor dem Auge (power 0 bis 1)."""
    return (move(0.56 - 0.2785682, -0.52 + 0.18344387, -0.72 + 0.15731531) @ turn("x", -13.935) @ turn("y", 35.3) @ turn("z", -9.785) @ move(0, 0, power * 0.04)
            @ scaled(1, 1, 1 + power * 0.2) @ turn("y", -45))


def use_crossbow(power: float) -> np.ndarray:
    return (move(0.56 - 0.4785682, -0.52 - 0.094387, -0.72 + 0.05731531) @ turn("x", -11.935) @ turn("y", 65.3) @ turn("z", -9.785) @ move(0, 0, power * 0.04)
            @ scaled(1, 1, 1 + power * 0.2) @ turn("y", -45))


def charged_crossbow() -> np.ndarray:
    return move(0.56 - 0.641864, -0.52, -0.72) @ turn("y", 10)


def use_trident(power: float) -> np.ndarray:
    return (move(0.56 - 0.5, -0.52 + 0.7, -0.72 + 0.1) @ turn("x", -55) @ turn("y", 35.3) @ turn("z", -9.785) @ move(0, 0, power * 0.2) @ scaled(1, 1, 1 + power * 0.2) @ turn("y", -45))


def eating(done: float, bite=0.0) -> np.ndarray:
    """Java: so wandert vor den Mund, was man isst (done 0 bis 1), und wippt dabei auf und ab (bite, Blöcke)."""
    return move(0.6 * done, bite - 0.5 * done, 0) @ turn("y", 90 * done) @ turn("x", 10 * done) @ turn("z", 30 * done) @ move(0.56, -0.52, -0.72)


# ------------------------------------------------------------------------------------------------ Geometrie
def number(v, digits=3):
    v = round(float(v), digits)
    return int(v) if v == int(v) else v


def vec(values, digits=3) -> list:
    return [number(v, digits) for v in values]


class Sheet:
    """Ein Bild je Modell. Leuchtende Flächen bekommen ein eigenes Feld, in dem jede Bildstelle fast durchsichtig ist – bei
    „entity_emissive_alpha“ heißt das: leuchtet von selbst."""

    def __init__(self, models, model: dict, colors=None):
        self.models, self.model, self.tiles, self.colors = models, model, {}, colors or {}
        for e in model["elements"]:
            for face in e["faces"].values():
                self.tiles.setdefault(self.key(face, e), None)
        x = 0
        for key in self.tiles:
            image = models.texture(key[0])
            self.tiles[key] = (x, image)
            x += image.width
        self.width, self.height = x, max(i.height for _, i in self.tiles.values())

    def key(self, face, element) -> tuple:
        ref = face["texture"]
        while ref.startswith("#"):
            ref = self.model["textures"][ref[1:]]
        return ref, element.get("light_emission", 0) > 7, self.colors.get(face.get("tintindex"))

    @property
    def glows(self) -> bool:
        return any(key[1] for key in self.tiles)

    @property
    def single(self) -> str | None:
        """Das eine Bild, wenn es keines Umbaus bedarf."""
        key = next(iter(self.tiles))
        return key[0].split(":")[-1] if len(self.tiles) == 1 and not key[1] and key[2] is None else None

    def image(self, glowing: bool) -> Image.Image:
        out = Image.new("RGBA", (self.width, self.height))
        for (_, bright, color), (x, image) in self.tiles.items():
            a = np.asarray(image).astype(float).copy()
            if color is not None:
                a[..., :3] *= np.array(color) / 255
            solid = a[..., 3] > 25
            a[..., 3] = np.where(solid, 8 if bright and glowing else 255, 0)
            a[~solid] = 0
            out.paste(Image.fromarray(a.round().astype(np.uint8), "RGBA"), (x, 0))
        return out

    def uv(self, face, element) -> tuple:
        x, image = self.tiles[self.key(face, element)]
        lo, hi = element["from"], element["to"]
        name = next(k for k, v in element["faces"].items() if v is face)
        u0, v0, u1, v1 = (c * image.width / 16 for c in face.get("uv") or default_uv(lo, hi, name))
        return x + u0, v0, x + u1, v1


def cubes(model: dict, sheet: Sheet, keep=lambda e: True) -> list:
    """Die Quader eines Java-Gegenstands in den Achsen der Datei."""
    found = []
    for e in model["elements"]:
        if not keep(e):
            continue
        lo, hi = np.array(e["from"], float), np.array(e["to"], float)
        cube = {"origin": vec([8 - hi[0], lo[1], lo[2] - 8]), "size": vec(hi - lo)}
        r = e.get("rotation")
        if r:
            angles = {r["axis"]: r["angle"]} if "axis" in r else {k: r.get(k, 0) for k in "xyz"}
            if any(abs(a) > 1e-4 for a in angles.values()):
                assert not r.get("rescale"), "gedehnte Quader kennt der Umwandler nicht"
                o = r["origin"]
                cube["pivot"] = vec([8 - o[0], o[1], o[2] - 8])
                cube["rotation"] = vec([-angles.get("x", 0), -angles.get("y", 0), angles.get("z", 0)])
        cube["uv"] = {}
        for name, face in e["faces"].items():
            u0, v0, u1, v1 = sheet.uv(face, e)
            if name in ("up", "down"):          # hier beginnt Bedrock an der gegenüberliegenden Ecke
                u0, v0, u1, v1 = u1, v1, u0, v0
            cube["uv"][name] = {"uv": vec([u0, v0]), "uv_size": vec([u1 - u0, v1 - v0])}
        found.append(cube)
    return found


def geometry(identifier: str, bones: list, size, reach=3) -> dict:
    return {"description": {"identifier": identifier, "texture_width": size[0], "texture_height": size[1], "visible_bounds_width": reach, "visible_bounds_height": reach,
                            "visible_bounds_offset": [0, 1, 0]}, "bones": bones}


#: Um so viel wächst jeder Kasten eines Gegenstands: Wo zwei nur aneinanderstießen, blitzte so nah vor dem Auge der Hintergrund in feinen Punkten durch (Bild von der PS5, 27.12.2026)
SEAM = 0.008


def in_hand(found: list) -> list:
    """Ein einziger Knochen, der am Knochen der Hand hängt: Haltung und Schlag sind zwei Bewegungen auf ihm, das Spiel zählt sie zusammen."""
    return [{"name": "item", "pivot": [0, 24, 0], "binding": "q.item_slot_to_bone_name(c.item_slot)", "cubes": [{**c, "inflate": SEAM} if min(c["size"]) > 0 else c for c in found]}]


def held(identifier: str, model: dict, sheet: Sheet) -> dict:
    """Ein Gegenstand für die Hand."""
    return geometry(identifier, in_hand(cubes(model, sheet)), (sheet.width, sheet.height))

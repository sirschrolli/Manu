"""Zeichnet die Angelschnur nach, wie ein Gerät sie zeichnet, mit den Formeln aus dem gebauten Paket (rp/entity/bobber, rp/animations/handwerk): Ich-Sicht und F5,
sechs Blickrichtungen, drei Entfernungen. Dazu misst es, wie weit das Ende der Schnur von der gezeichneten Rutenspitze weg ist – still, beim Umsehen, beim Gehen.

    schnur_schau.py PAKET BILD.png [--rute iron_fishing_rod]        Bildtafel und Messung
    schnur_schau.py PAKET --pruefen                                 nur messen; Fehler, wenn die Schnur neben der Spitze endet"""
import argparse
import json
import math
import re
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
import haltung  # noqa: E402
from kaw import attach, itemrender as render, molang  # noqa: E402
from kaw.equipment import SPOTS  # noqa: E402
from kaw.line import EYE_HEIGHT, HAND, TIP  # noqa: E402

RAD = math.pi / 180
SCREEN = 1080                                            # Abweichungen in Bildpunkten eines Bildschirms mit so vielen Zeilen


def look(yaw, pitch) -> np.ndarray:
    """(rechts, oben, voraus) eines Blicks in den Achsen der Welt."""
    s, c, sp, cp = math.sin(yaw * RAD), math.cos(yaw * RAD), math.sin(pitch * RAD), math.cos(pitch * RAD)
    return np.array([[-c, 0, -s], [-s * sp, cp, c * sp], [-s * cp, -sp, c * cp]])


def aim(d) -> tuple:
    """Die Drehung (Neigung, Gier), mit der man in Richtung d schaut – so zählt Minecraft."""
    return -math.degrees(math.atan2(d[1], math.hypot(d[0], d[2]))), math.degrees(math.atan2(-d[0], d[2]))


class Client:
    """Ein Schwimmer auf einem Gerät: rechnet Bild für Bild wie das Spiel. `ways`: wie das Spiel „zur Kamera“ zählt (das steht nirgends genau), `lift`: ab wo es misst."""

    def __init__(self, package: Path, ways=lambda p, y: (p, y), lift=0.0, dumb=()):
        d = json.loads((package / "rp/entity/bobber.entity.json").read_text(encoding="utf-8"))["minecraft:client_entity"]["description"]
        self.moves = json.loads((package / "rp/animations/handwerk.animation.json").read_text(encoding="utf-8"))["animations"]
        self.start, self.work, self.ways, self.lift = d["scripts"]["initialize"], d["scripts"]["pre_animation"], ways, lift
        self.v, self.dumb = {}, dumb                          # dumb: Abfragen, die nur 0 liefern
        molang.runs(self.start, self.v, {})

    def frame(self, dt, at, camera, turn, told) -> None:
        d = np.array(camera) - at - (0, self.lift, 0)
        far, to = float(np.linalg.norm(d)), self.ways(*aim(d))
        ask = {"position": lambda i: float(at[int(i)]), "property": lambda name: told[name.split(":")[1]], "camera_rotation": lambda i: turn[int(i)],
               "rotation_to_camera": lambda i: to[int(i)], "distance_from_camera": far, "delta_time": dt, "body_y_rotation": 0.0}
        ask |= {name: (lambda i: 0.0) if name != "distance_from_camera" else 0.0 for name in self.dumb}
        molang.runs(self.work, self.v, ask)
        self.at = np.array(at, float)

    def links(self) -> list:
        """Die Glieder in der Welt: (Anfang, Ende, Dicke) – aus den Kanälen der Knochen, wie das Spiel sie anwendet."""
        out = []
        for channels in self.moves["animation.kaw.bobber.line"]["bones"].values():
            position, turn, size = ([molang.run(x, self.v, {}) for x in channels[k]] for k in ("position", "rotation", "scale"))
            m = attach.bone((0, 0, 0), position, turn, size)
            a, b = (m @ (0, 0, 0, 1))[:3], (m @ (0, 0, -16, 1))[:3]
            out.append((self.world(a), self.world(b), size[0] / 16))
        return out

    def world(self, p):
        return self.at + np.array([p[0], p[1], -p[2]]) / 16

    def float_at(self):
        return self.world([self.v["ox"] * 16, self.v["oy"] * 16 + self.v["bob"], -self.v["oz"] * 16])


class Angler:
    """Der Spieler und was der Server von ihm schickt (wie scripts/fishing/line.js)."""

    def __init__(self, package: Path, feet, yaw, pitch, side=1, fov=60.0, body=None, mine=True):
        text = (package / "bp/scripts/data/rods.js").read_text(encoding="utf-8")
        self.k = {name: json.loads(value) for name, value in re.findall(r"(\w+) = (\[[^\]]*\]|\d+)", text)}
        self.feet, self.yaw, self.pitch, self.side, self.fov, self.body, self.mine = np.array(feet, float), yaw, pitch, side, fov, yaw if body is None else body, mine

    @property
    def eye(self):
        return self.feet + (0, EYE_HEIGHT, 0)

    def outside(self):
        right, up, ahead = self.k["STAND"]
        s, c = math.sin(self.body * RAD), math.cos(self.body * RAD)
        return self.feet + (-c * right * self.side - s * ahead, up, -s * right * self.side + c * ahead)

    def told(self, state, hook) -> dict:
        turn, tip, d = self.k["TURN"], self.outside() - self.eye, self.outside() - hook - (0, 0.22, 0)
        pitch, yaw = aim(d)
        return {"state": float(state), "mine": float(self.side if self.mine else 0), "fov": float(self.fov), **{f"eye_{k}": float(np.float32(v % turn)) for k, v in zip("xyz", self.eye)},
                **{f"tip_{k}": float(v) for k, v in zip("xyz", tip)},
                "line_yaw": yaw, "line_pitch": pitch, "line_len": float(np.linalg.norm(d))}


class Eye:
    """Eine Kamera mit Sichtfeld."""

    def __init__(self, at, yaw, pitch, fov, size):
        self.at, self.axes, self.turn, self.size = np.array(at, float), look(yaw, pitch), (pitch, yaw), size
        self.f = size[1] / 2 / math.tan(fov * RAD / 2)

    def spot(self, points) -> np.ndarray:
        """Bildpunkte (x, y, Tiefe)."""
        q = (np.atleast_2d(points) - self.at) @ self.axes.T
        z = np.maximum(q[:, 2], 1e-3)
        return np.column_stack([self.size[0] / 2 + q[:, 0] / z * self.f, self.size[1] / 2 - q[:, 1] / z * self.f, q[:, 2]])


def hand_spot(side: int, size) -> np.ndarray:
    """Wo die Rutenspitze im Bild steht, das das Spiel von der Hand malt – aus Geometrie und Haltung, unabhängig von der Rechnung der Schnur."""
    m = np.linalg.inv(attach.eye(np.eye(4))) @ attach.first_bone("right" if side > 0 else "left") @ LAY["first" if side > 0 else "first_off"]
    x, y, z = (m @ TIP)[:3]
    f = size[1] / 2 / math.tan(HAND * RAD / 2)
    return np.array([size[0] / 2 + x / -z * f, size[1] / 2 - y / -z * f])


LAY = {}


def lays(package: Path) -> None:
    holds = json.loads((package / "rp/animations/kaw_hold.animation.json").read_text(encoding="utf-8"))["animations"]
    names = json.loads((package / "rp/attachables/iron_fishing_rod.json").read_text(encoding="utf-8"))["minecraft:attachable"]["description"]["animations"]
    for spot in SPOTS:
        b = holds[names[spot]]["bones"]["item"]
        LAY[spot] = attach.bone(attach.HOLD, *(b.get(k, d) for k, d in (("position", (0, 0, 0)), ("rotation", (0, 0, 0)), ("scale", (1, 1, 1)))))


# ------------------------------------------------------------------------------------------------ Messen
WAYS = {"wie Minecraft": lambda p, y: (p, y), "andersherum": lambda p, y: (-p, -y), "halb gedreht": lambda p, y: (p, y + 180), "gespiegelt": lambda p, y: (-p, 180 - y)}


def measure(package: Path) -> list:
    """(Fall, größte Abweichung, mittlere) in Bildpunkten: Ende der Schnur gegen Rutenspitze."""
    size, found = (1920, SCREEN), []
    wide = lambda t: 0.0

    def case(name, ways="wie Minecraft", lift=0.0, fov=60, side=1, yaw=lambda t: 40.0, pitch=lambda t: 12.0, walk=wide, far=10, behind=0.0, seconds=3.0, count=1.0, lag=0.12, mine=True, dumb=()):
        """`count`: ab hier zählt es (vorher pendelt sich ein, wie das Spiel zählt); `lag`: so spät weiß der Server, wo der Spieler ist."""
        client, start, errors = Client(package, WAYS[ways], lift, dumb), np.array([1000.5, 64, -2000.5]), []
        ahead = look(yaw(0), 0)[2]
        bob = start + ahead * far + (0, -0.6, 0)
        feet = lambda t: start + ahead * walk(max(t, 0))
        for n in range(int(seconds * 60)):
            t = n / 60
            a, late = Angler(package, feet(t), yaw(t), pitch(t), side, fov), Angler(package, feet(math.floor((t - lag) * 10) / 10), yaw(t - lag), pitch(t - lag), side, fov, mine=mine)
            camera = a.eye - look(yaw(t), pitch(t))[2] * behind
            client.frame(1 / 60, bob, camera, (pitch(t), yaw(t)), late.told(1, bob))
            if t < count:
                continue
            eye = Eye(camera, yaw(t), pitch(t), fov, size)
            end = eye.spot(client.links()[-1][1])[0]
            want = eye.spot(a.outside())[0][:2] if behind else hand_spot(side, size)
            errors.append(float(np.hypot(*(end[:2] - want))))
        found.append((name, max(errors), sum(errors) / len(errors)))
    case("Ich, still")
    case("Ich, linke Hand", side=-1)
    case("Ich, Sichtfeld 90", fov=90)
    case("Ich, umsehen (120°/s)", yaw=lambda t: 40 + 60 * math.sin(t * 2), pitch=lambda t: 12 + 15 * math.sin(t * 3))
    case("Ich, gehen (4,3 Blöcke/s)", walk=lambda t: max(0, t - 0.8) * 4.3, far=18)
    for name in list(WAYS)[1:]:
        case(f"Ich, zählt {name}", ways=name)
        case(f"Ich, zählt {name}, umsehen", ways=name, yaw=lambda t: 40 + 60 * math.sin(max(0, t - 1) * 2))
    case("Ich, misst ab der Mitte", lift=0.12, count=2.0)
    case("Ich, noch nicht als Angler gemeldet", mine=False)
    case("Ich, Gerät sagt nicht, wo der Schwimmer ist", dumb=("position",))
    case("Ich, Gerät sagt nicht, wo die Kamera ist", dumb=("distance_from_camera", "rotation_to_camera"))
    case("F5, Gerät sagt nicht, wo der Schwimmer ist", behind=4, dumb=("position",))
    case("F5, still", behind=4)
    case("F5, umsehen", behind=4, yaw=lambda t: 40 + 40 * math.sin(t), lag=0.05)
    case("F5, gehen", behind=4, walk=lambda t: max(0, t - 0.8) * 4.3, far=18)
    return found


# ------------------------------------------------------------------------------------------------ Zeichnen
def scene(size, eye: Eye, water: float) -> Image.Image:
    """Himmel, Ufer und Wasser mit einem Raster von zwei Blöcken – damit man sieht, wohin der Blick geht."""
    s = 2
    image = Image.new("RGB", (size[0] * s, size[1] * s))
    d = ImageDraw.Draw(image)
    yy = np.arange(size[1] * s) / s
    slope = -(yy - size[1] / 2) / eye.f
    for y in range(size[1] * s):
        v = eye.axes[2] + eye.axes[1] * slope[y]
        up = v[1] / np.linalg.norm(v)
        d.line((0, y, size[0] * s, y), fill=(tuple(int(a + (b - a) * min(1, up * 2.2)) for a, b in zip((196, 214, 226), (120, 168, 222))) if up > 0 else (58, 104, 150)))
    base = np.round(eye.at / 2) * 2
    for k in range(-24, 25, 2):
        for axis in (0, 2):
            ends = np.array([[base[0] + (k if axis == 0 else o), water, base[2] + (k if axis == 2 else o)] for o in np.linspace(-24, 24, 49)])
            p = eye.spot(ends)
            for a, b in zip(p, p[1:]):
                if a[2] > 0.2 and b[2] > 0.2:
                    d.line((a[0] * s, a[1] * s, b[0] * s, b[1] * s), fill=(74, 124, 170), width=1)
    return image


def draw_line(image: Image.Image, eye: Eye, client: Client, s=2) -> None:
    d = ImageDraw.Draw(image)
    centre = eye.spot(client.float_at())[0]
    if centre[2] > 0.2:
        r = max(1.5, 0.16 * eye.f / centre[2]) * s
        x, y = centre[:2] * s
        d.pieslice((x - r, y - r * 1.2, x + r, y + r * 1.2), 180, 360, fill=(214, 56, 46))
        d.pieslice((x - r, y - r * 1.2, x + r, y + r * 1.2), 0, 180, fill=(240, 240, 244))
    for a, b, thick in client.links():
        p = eye.spot(np.array([a + (b - a) * i / 6 for i in range(7)]))
        for q, w in zip(p, p[1:]):
            if q[2] > 0.05 and w[2] > 0.05:
                d.line((q[0] * s, q[1] * s, w[0] * s, w[1] * s), fill=(20, 16, 24), width=max(1, round(thick / ((q[2] + w[2]) / 2) * eye.f * s * 1.5)))


def first(package, bedrock, rod, yaw, pitch, far, size) -> Image.Image:
    a = Angler(package, (100.5, 64, 100.5), yaw, pitch)
    client, bob = Client(package), a.feet + look(yaw, 0)[2] * far + (0, -0.6, 0)
    for _ in range(90):
        client.frame(1 / 60, bob, a.eye, (pitch, yaw), a.told(1, bob))
    eye = Eye(a.eye, yaw, pitch, a.fov, size)
    image = scene(size, eye, bob[1] - 0.12)
    draw_line(image, eye, client)
    image = image.resize(size, Image.LANCZOS)
    f = size[1] / 2 / math.tan(HAND * RAD / 2)

    def project(p):
        return None if (p[:, 2] > -0.03).any() else np.column_stack([size[0] / 2 + p[:, 0] / -p[:, 2] * f, size[1] / 2 - p[:, 1] / -p[:, 2] * f, 1 / -p[:, 2], 1 / -p[:, 2]])
    a, _ = render.draw(bedrock.faces(rod, True, "right", {"cast": 1}), size, project)
    image.paste(render.picture(a), (0, 0), render.picture(a))
    return image


def third(package, bedrock, rod, yaw, pitch, far, size, body, seen_from) -> Image.Image:
    a = Angler(package, (100.5, 64, 100.5), yaw, pitch, body=body, mine=seen_from is None)
    client, bob = Client(package), a.feet + look(yaw, 0)[2] * far + (0, -0.6, 0)
    turn = (yaw, pitch) if seen_from is None else seen_from[:2]
    camera = a.eye - look(yaw, pitch)[2] * 4 if seen_from is None else a.eye - look(*seen_from[:2])[2] * seen_from[2]
    for _ in range(90):
        client.frame(1 / 60, bob, camera, (turn[1], turn[0]), a.told(1, bob))
    eye = Eye(camera, *turn, 60, size)
    image = scene(size, eye, bob[1] - 0.12)
    draw_line(image, eye, client)
    image = image.resize(size, Image.LANCZOS)
    faces = haltung.body(attach.bone(attach.ARM["right"], rotation=(-18, 0, 0)), np.eye(4)) + bedrock.faces(rod, False, "right", {"cast": 1})
    s, c = math.sin(a.body * RAD), math.cos(a.body * RAD)

    def project(p):
        q = p * 0.9375 / 16
        world = a.feet + np.column_stack([q[:, 0] * c - -q[:, 2] * s, q[:, 1], q[:, 0] * s + -q[:, 2] * c])
        spots = eye.spot(world)
        return None if (spots[:, 2] < 0.05).any() else np.column_stack([spots[:, 0], spots[:, 1], 1 / spots[:, 2], 1 / spots[:, 2]])
    drawn, _ = render.draw(faces, size, project)
    image.paste(render.picture(drawn), (0, 0), render.picture(drawn))
    return image


def main() -> int:
    p = argparse.ArgumentParser()
    p.add_argument("paket")
    p.add_argument("bild", nargs="?")
    p.add_argument("--rute", default="iron_fishing_rod")
    p.add_argument("--pruefen", action="store_true")
    a = p.parse_args()
    package = Path(a.paket)
    lays(package)
    bad = 0
    for name, worst, mean in measure(package):
        limit = 60 if "gehen" in name else 30 if "umsehen" in name else 12 if "Mitte" in name else 4
        bad += worst > limit
        print(f"{name:46s} schlechtestes Bild {worst:7.1f}  Mittel {mean:6.1f} Bildpunkte{'   ZU WEIT' if worst > limit else ''}")
    if a.pruefen:
        return bad
    bedrock, size, tiles = haltung.Bedrock(package), (320, 190), []
    looks = [(0, 10), (60, 4), (120, 22), (180, 0), (240, 35), (300, -8)]
    for far in (4, 9, 18):
        tiles.append([(f"Ich  {yaw}° / {pitch}°, {far} m", first(package, bedrock, a.rute, yaw, pitch, far, size)) for yaw, pitch in looks])
    for far in (4, 9, 18):
        row = []
        for i, (yaw, pitch) in enumerate(looks):
            seen = None if i % 2 == 0 else (yaw + (75 if i % 4 == 1 else -70), 14, 5.5)
            row.append((f"{'F5' if seen is None else 'Mitspieler'}  {yaw}° / {pitch}°, {far} m", third(package, bedrock, a.rute, yaw, pitch, far, size, yaw + (0, 30, -40)[i % 3], seen)))
        tiles.append(row)
    sheet = Image.new("RGB", (len(looks) * (size[0] + 6) + 6, len(tiles) * (size[1] + 22) + 6), (24, 26, 34))
    d = ImageDraw.Draw(sheet)
    for j, row in enumerate(tiles):
        for i, (label, tile) in enumerate(row):
            x, y = 6 + i * (size[0] + 6), 6 + j * (size[1] + 22)
            sheet.paste(tile, (x, y))
            d.text((x + 2, y + size[1] + 3), label, fill=(220, 222, 230))
    sheet.save(a.bild)
    return bad


if __name__ == "__main__":
    sys.exit(main())

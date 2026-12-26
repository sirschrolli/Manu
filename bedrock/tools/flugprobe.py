"""Prüft die Geschosse: Lage im Flug nach Java (die Zeichner der Java-Mod, Zeile für Zeile) und nach dem gebauten Paket (Modell, Bewegung).

    flugprobe.py PAKET --pruefen            alle, in mehreren Richtungen und Augenblicken; größte Abweichung
    flugprobe.py PAKET BILD.png             Bildtafel: Java links, Bedrock rechts, Flug schräg nach oben rechts"""
import argparse
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
import anprobe  # noqa: E402
import haltung  # noqa: E402
import vorschau  # noqa: E402
from kaw import itemrender as render, shots  # noqa: E402

WORLD = np.diag([16.0, 16, -16, 1])          # Weltachsen (Blick nach Süden) -> Datei
turn, move, scaled = render.turn, render.move, render.scaled
#: Gier, Neigung (Grad, nach oben positiv), Alter (Ticks), weiterer Zustand
STATES = [(0, 0, 0, {}), (35, 20, 7.3, {}), (-120, -40, 13, {}), (60, -25, 40, {"stuck": 1.0}), (10, 30, 25, {"look": 1.0, "wrapped": .9, "returning": 1.0})]


#: So weit (Grad) hat das Spiel ein eigenes Geschoss schon mit der Gier seines Leibs gedreht, bevor unsere Bewegung drankommt: Heraus muss dasselbe kommen, wie viel es auch
#: ist. Bola und Eisbrocken wirbeln ohnehin um die Hochachse, dort sieht es niemand.
BODY, WHIRLS = 57, ("thrown_bola", "ice_chunk")


def item_faces(item: str, m) -> list:
    models = haltung.MODELS
    model = dict(models.model(models.pick(models.definition(item), "none")[0][0]))
    if not model["elements"]:
        model["elements"] = render.flat(models.texture(model["textures"]["layer0"]))
    return render.quads(models, model, WORLD @ m @ move(-.5, -.5, -.5) @ scaled(1 / 16))


def java(name: str, yaw, pitch, age, state) -> list:
    """Flächen in den Achsen der Datei."""
    stuck = bool(state.get("stuck"))
    if name == "thrown_bola":
        wrapped = state.get("wrapped", 0)
        # (um welche Achse sie sich dreht, ist dasselbe; wo sie gerade steht, sieht niemand – verglichen wird mit der Drehung von Bedrock)
        angle = age / 20 * (80 if wrapped else 560)
        tilt = 9 * math.sin(math.radians(age / 20 * 401)) if wrapped else 0
        size = wrapped or .75
        if stuck:
            angle = 0
        return item_faces("bola", move(0, 1.1 / 16 if stuck and not wrapped else 0, 0) @ turn("x", tilt) @ turn("y", angle) @ turn("x", -90) @ scaled(size) @ move(.03, -.09, 0))
    if name in shots.THROWN:
        item, *_, spin, size, _, _ = shots.THROWN[name]
        ax, ay = {"thrown_axe": (.03, .22), "thrown_knife": (.25, .25)}.get(name, (.3, .3))
        m = turn("y", yaw - 90) @ turn("z", pitch)
        if name == "thrown_axe" and stuck:
            m = m @ turn("x", 180) @ turn("z", -120)
        else:
            m = m @ turn("z", -45 - (0 if stuck else age * spin))
        return item_faces(item, m @ scaled(size) @ move(-ax, -ay, 0))
    shot = haltung.CTX.drawings["crafted_arrow" if name.endswith("_arrow_shot") else name]
    out = []
    if name in shots.ARROWS or name == "storm_trident":
        parts = {p["name"]: p for p in next(iter(shot["models"].values()))["geometry"]}
        if name == "storm_trident":
            back = bool(state.get("returning"))
            m = turn("y", yaw + (180 if back else 0)) @ turn("x", -pitch if not back else pitch) @ turn("x", 90) @ scaled(-1.1, -1.1, 1.1) @ move(0, 10.7 / 16, 0) @ scaled(1 / 16)          # (Zinken voran, siehe shots.py)
            image = haltung.CTX.source("assets/kingdomsatwar/textures/entity/ventor/ventor.png")
        else:
            m = turn("y", yaw - 90) @ turn("z", pitch) @ scaled(.9 / 16)
            image = haltung.CTX.source(f"assets/kingdomsatwar/textures/entity/projectiles/{shots.ARROWS[name][0]}.png")
        image = Image.open(image).convert("RGBA")
        lay = {}
        for p in parts.values():
            at, rot = (p["at"], p["rot"]) if p["name"] != "root" else ([0, 0, 0], [0, 0, 0])
            grow = .8 if p["name"] == "back" else 1
            lay[p["name"]] = (lay[p["parent"]] if "parent" in p else WORLD @ m) @ move(*at) @ turn("z", math.degrees(rot[2])) @ turn("y", math.degrees(rot[1])) @ turn("x", math.degrees(rot[0])) @ scaled(grow)
            for cube in p["cubes"]:
                for face in cube["faces"]:
                    v = np.array(face["v"], float)
                    points = (lay[p["name"]] @ np.column_stack([v[:, :3], np.ones(4)]).T).T[:, :3]
                    if np.linalg.norm(np.cross(points[1] - points[0], points[3] - points[0])) > 1e-6:
                        out.append((points, v[:, 3:5] * image.size, image, False))
        return out
    if name == "ice_chunk":
        big = state.get("look", 0) == 1
        spin, size = age * (11 if big else 24), .8 if big else .42
        m = move(0, .5 * size, 0) @ turn("y", spin * .7 + 25) @ turn("x", spin) @ turn("z", 12) @ scaled(size, size * .82, size) @ move(-.5, -.5, -.5)
        image = Image.new("RGBA", (16, 16), (150, 190, 240, 255))
        for face in shot["drawings"][0][0]["quads"]:
            v = np.array(face["v"], float)
            out.append(((WORLD @ m @ np.column_stack([v[:, :3], np.ones(4)]).T).T[:, :3], v[:, 3:5] * 16, image, False))
        return out
    if name == "gladiator_net":
        open_ = max(.25, min(1, age / 7))
        m = turn("y", yaw) @ turn("x", -pitch) @ turn("z", math.degrees(age * .35)) @ scaled(open_)
        image = Image.open(haltung.CTX.source("assets/kingdomsatwar/textures/entity/ventor/net.png")).convert("RGBA")
        for i in range(12):
            a, b = (k * 2 * math.pi / 12 for k in (i, i + 1))
            v = np.array([*([math.cos(x) * .85, math.sin(x) * .85, -.35, .5 + math.cos(x) / 2, .5 + math.sin(x) / 2] for x in (a, b)), [0, 0, 0, .5, .5], [0, 0, 0, .5, .5]])
            out.append(((WORLD @ m @ np.column_stack([v[:, :3], np.ones(4)]).T).T[:, :3], v[:, 3:5] * 32, image, False))
        return out
    return out


class Flight:
    def __init__(self, package: Path):
        self.rp = package / "rp"
        self.animations = json.loads((self.rp / "animations/kaw_shots.animation.json").read_text(encoding="utf-8"))["animations"]

    def faces(self, name: str, yaw, pitch, age, state) -> list:
        d = json.loads((self.rp / f"entity/{name}.entity.json").read_text(encoding="utf-8"))["minecraft:client_entity"]["description"]
        body = 0 if name in WHIRLS else BODY
        env = {"head_y_rotation": yaw, "body_y_rotation": body, "target_y_rotation": yaw - body, "target_x_rotation": pitch, "life_time": age / 20, "position_delta": 0.0 if state.get("stuck") else 1.0, **{f"property({k})": v for k, v in state.items()}}
        for line in d["scripts"].get("pre_animation", []):
            variable, _, value = line.rstrip(";").partition(" = ")
            env[variable.removeprefix("variable.")] = haltung.molang(value, env)
        each = lambda v: v if isinstance(v, list) else [v] * 3  # noqa: E731
        pose = {bone: tuple(np.array([haltung.molang(v, env) for v in each(c.get(k, rest))]) for k, rest in (("rotation", 0), ("position", 0), ("scale", 1)))
                for bone, c in self.animations[d["animations"]["fly"]]["bones"].items()}
        g = json.loads((self.rp / f"models/entity/shots/{name}.geo.json").read_text(encoding="utf-8"))["minecraft:geometry"][0]
        for bone in g["bones"]:
            if "parent" not in bone:
                rest = pose.get(bone["name"], (np.zeros(3), np.zeros(3), np.ones(3)))
                pose[bone["name"]] = (rest[0] + [0, body, 0], *rest[1:])
        size = g["description"]["texture_width"], g["description"]["texture_height"]
        picture = self.rp / (d["textures"].get("default", next(iter(d["textures"].values()))) + ".png")
        image = Image.open(picture).convert("RGBA") if picture.exists() else Image.new("RGBA", size, (150, 190, 240, 255))
        a = np.asarray(image).copy()
        a[..., 3] = np.where(a[..., 3] > 0, 255, 0)
        image, k = Image.fromarray(a), haltung.molang(d["scripts"].get("scale", 1), env)
        found = vorschau.quads(g, pose)
        return [(q * k, uv * image.width / size[0], image, False) for q, uv in found]


def main() -> None:
    p = argparse.ArgumentParser()
    p.add_argument("paket", type=Path)
    p.add_argument("bild", nargs="?")
    p.add_argument("--pruefen", action="store_true")
    a = p.parse_args()
    flight = Flight(a.paket)
    names = [*shots.THROWN, *shots.ARROWS, "ice_chunk", "gladiator_net", "storm_trident"]
    if a.pruefen:
        worst = []
        for name in names:
            for state in STATES:
                one, two = java(name, *state), flight.faces(name, *state)
                if name == "gladiator_net":          # andere Flächen: nur Ausdehnung und Mitte vergleichen
                    x, y = (np.concatenate([f[0] for f in faces]) for faces in (one, two))
                    worst.append((round(float(max(np.abs(x.mean(0) - y.mean(0)).max(), np.abs(np.ptp(x, 0) - np.ptp(y, 0)).max() / 2)), 2), 0, name, state[:3]))
                    continue
                # in Java liegen manche Flächen doppelt (Vorder- und Rückseite); verglichen werden die Ecken
                x, y = (np.unique(np.round(np.concatenate([f[0] for f in faces]), 3), axis=0) for faces in (one, two))
                gap = max(np.abs(x[:, None] - y[None]).max(2).min(1).max(), np.abs(y[:, None] - x[None]).max(2).min(1).max())
                worst.append((round(float(gap), 3), 0, name, state[:3]))
        worst.sort(reverse=True)
        print(f"{len(worst)} Lagen; größte Abweichungen in Bildpunkten:", worst[:6])
        return
    rows = []
    for name in names:
        tiles = []
        for state in ((-50, 25, 5, {}), (-50, -20, 40, {"stuck": 1.0})):
            for faces in (java(name, *state), flight.faces(name, *state)):
                tiles.append(anprobe.view([(f[0] + [0, 17, 0], *f[1:]) for f in faces], 0, (150, 110), 34))
        row = Image.new("RGB", (4 * 154, 124), (24, 26, 34))
        for i, tile in enumerate(tiles):
            row.paste(tile.convert("RGB"), (i * 154, 14))
        ImageDraw.Draw(row).text((3, 1), f"{name}: Java                Bedrock                Java, steckt        Bedrock, steckt", fill=(230, 220, 190))
        rows.append(row)
    sheet = Image.new("RGB", (2 * 4 * 154, 124 * math.ceil(len(rows) / 2)))
    for i, row in enumerate(rows):
        sheet.paste(row, (row.width * (i % 2), 124 * (i // 2)))
    sheet.save(a.bild)
    print(a.bild, sheet.size)


if __name__ == "__main__":
    main()

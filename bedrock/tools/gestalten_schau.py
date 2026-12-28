#!/usr/bin/env python3
"""Was plastisch aus dem Boden bricht (kingdomsatwar:spell_fx, tools/kaw/spells.py), aus den Augen eines Spielers – ohne Spiel:

    gestalten_schau.py PAKET BILD.png GESTALT[,wert=zahl…] … [--zeit 4,12,30] [--auge 0,2.2,-9] [--neigung 14] [--grund stein] [--breit 420]

GESTALT heißt wie in rp/entity/spell_fx.entity.json (riss, loch, strahlen, beben, spitze …), die Werte wie die Eigenschaften des Wesens (count, size, far, life, yaw, tint, pace, h0, h1).
Beispiel:  gestalten_schau.py bau/grund /tmp/a.png riss,count=7,size=0.8,far=17.5,life=44,pace=4,tint=0xff6a1a loch,size=2.4,life=56,tint=0xc060ff,hoch=3
Je Gestalt eine Zeile, je Augenblick (Ticks) eine Spalte. Alle Lagen werden in der Reihenfolge ihrer Zeichner gemischt, wie auf dem Gerät; `hoch`: so viele Blöcke über dem Boden.
Der Rechner dafür (`Shapes`) dient auch kampf_schau.py."""
import argparse
import json
import re
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
import vorschau  # noqa: E402
from kaw import blick, molang  # noqa: E402

#: Unbenutzte Höhen heißen: überall eben (je Stelle eine 4)
FLAT = sum(4 * 8 ** i for i in range(6))
PLAIN = {"count": 1, "size": 1, "far": 0, "life": 30, "yaw": 0, "tint": 0xFFFFFF, "h0": FLAT, "h1": FLAT, "pace": 0}


class Shapes:
    def __init__(self, folder, name="spell_fx"):
        read = lambda path: json.loads((Path(folder) / "rp" / path).read_text(encoding="utf-8"))
        d = read(f"entity/{name}.entity.json")["minecraft:client_entity"]["description"]
        self.geometry = {g["description"]["identifier"]: g for g in read(f"models/entity/{name}.geo.json")["minecraft:geometry"]}
        self.moves, self.looks, self.client = read(f"animations/{name}.animation.json")["animations"], read(f"render_controllers/{name}.render_controllers.json")["render_controllers"], d
        self.pictures = {k: np.asarray(Image.open(Path(folder) / "rp" / (v + ".png")).convert("RGBA"), np.float64) for k, v in d["textures"].items()}
        self.numbers = {re.fullmatch(r"query\.property\('kingdomsatwar:form'\) == (\d+)", when)[1]: form for one in d["scripts"]["animate"] for form, when in one.items()}

    def pose(self, form, variables, queries):
        out = {}
        for bone, channels in self.moves[self.client["animations"][form]]["bones"].items():
            value = lambda key, plain: np.array([molang.run(v, variables, queries) for v in (channels[key] if isinstance(channels[key], list) else [channels[key]] * 3)], float) if key in channels else np.full(3, plain)
            out[bone] = value("rotation", 0.0), value("position", 0.0), value("scale", 1.0)
        return out

    def draw(self, view, image, depth, values, place, tick, camera):
        """`values`: die Eigenschaften des Wesens (samt form), `place`: sein Ort, `camera`: (Neigung, Drehung) der Kamera in Grad."""
        values = {**PLAIN, **values}
        queries = {"life_time": tick / 20, "property": lambda name: float(values.get(name.split(":")[1], 0)), "body_y_rotation": 0.0, "camera_rotation": lambda axis: camera[int(axis)]}
        variables = {}
        molang.runs(self.client["scripts"]["pre_animation"], variables, queries)
        form = self.numbers.get(str(int(values["form"])))
        if form is None:
            return
        pose = self.pose(form, variables, queries)
        for one in self.client["render_controllers"]:
            (controller, when), = one.items()
            if not molang.run(when, variables, queries):
                continue
            look = self.looks[controller]
            shape = look["geometry"].split(".")[-1]
            geo, picture = self.geometry[self.client["geometry"][shape]], self.pictures[look["textures"][0].split(".")[-1]]
            names = [b["name"] for b in geo["bones"]]
            hidden = [n for n in names if any(re.fullmatch(p.replace("*", ".*"), n) and not (v if isinstance(v, bool) else molang.run(v, variables, queries)) for part in look.get("part_visibility", []) for p, v in part.items())]
            tone = look.get("color")
            tint = [molang.run(tone[k], variables, queries) for k in "rgba"] if tone else [1, 1, 1, 1]
            over = [molang.run(look["overlay_color"][k], variables, queries) for k in "rgba"]
            slide = [molang.run(v, variables, queries) for v in look["uv_anim"]["offset"]] if "uv_anim" in look else [0, 0]
            size = geo["description"]["texture_width"], geo["description"]["texture_height"]
            blend(view, image, depth, vorschau.quads(geo, pose, hidden), picture, size, np.asarray(place, float), tint, over, slide, "alphablend" in self.client["materials"][shape])


def blend(view, image, depth, faces, texture, size, at, tint, over, slide, glass):
    """Wie blick.View.body, aber mit durchscheinenden Flächen (hinten zuerst) und den Farben des Zeichners."""
    ready = []
    for corners, uv in faces:
        q = corners / 16
        world = np.stack([q[:, 0], q[:, 1], -q[:, 2]], 1) + at                  # im Modell ist vorn -z
        ready.append((-np.linalg.norm(world.mean(0) - view.eye), world, uv))
    for _, world, uv in sorted(ready, key=lambda one: one[0]) if glass else ready:
        cut = view.box(world)
        e1, e2 = world[1] - world[0], world[3] - world[0]
        normal = np.cross(e1, e2)
        long = np.linalg.norm(normal)
        if cut is None or long < 1e-9:
            continue
        y0, y1, x0, x1 = cut
        rays = view.rays[y0:y1, x0:x1]
        with np.errstate(divide="ignore", invalid="ignore"):
            t = np.nan_to_num(((world[0] - view.eye) @ normal) / (rays @ normal), nan=-1, posinf=-1, neginf=-1)
        p = view.eye + rays * t[..., None] - world[0]
        u, v = np.cross(p, e2) @ normal / long ** 2, np.cross(e1, p) @ normal / long ** 2
        seen = (t > 0.05) & (u >= 0) & (u <= 1) & (v >= 0) & (v <= 1) & (t < depth[y0:y1, x0:x1])
        if not seen.any():
            continue
        u, v, h, w = u[seen], v[seen], *texture.shape[:2]
        iu = np.floor(((uv[0, 0] + u * (uv[1, 0] - uv[0, 0]) + v * (uv[3, 0] - uv[0, 0])) / size[0] + slide[0]) * w).astype(int) % w
        iv = np.floor(((uv[0, 1] + u * (uv[1, 1] - uv[0, 1]) + v * (uv[3, 1] - uv[0, 1])) / size[1] + slide[1]) * h).astype(int) % h
        rgba, rows, columns = texture[iv, iu], *np.nonzero(seen)
        rows, columns = rows + y0, columns + x0
        rgb = rgba[:, :3] * np.clip(tint[:3], 0, 1)
        rgb = rgb * (1 - over[3]) + np.array(over[:3]) * 255 * over[3]
        if glass:
            alpha = (rgba[:, 3:] / 255 * np.clip(tint[3], 0, 1))
            image[rows, columns] = image[rows, columns] * (1 - alpha) + rgb * alpha
        else:
            hard = rgba[:, 3] > 2
            image[rows[hard], columns[hard]] = rgb[hard]
            depth[rows[hard], columns[hard]] = t[seen][hard]


def main():
    a = argparse.ArgumentParser()
    a.add_argument("paket"), a.add_argument("bild"), a.add_argument("gestalt", nargs="+")
    a.add_argument("--zeit", default="4,12,30"), a.add_argument("--auge", default="0,2.2,-9"), a.add_argument("--neigung", type=float, default=14), a.add_argument("--grund", default="stein"), a.add_argument("--breit", type=int, default=420)
    a = a.parse_args()
    shapes, times, eye = Shapes(a.paket), [float(t) for t in a.zeit.split(",")], [*map(float, a.auge.split(","))]
    number = {form: n for n, form in shapes.numbers.items()}
    size = (a.breit, round(a.breit * 9 / 16))
    out = Image.new("RGB", (size[0] * len(times), (size[1] + 12) * len(a.gestalt)), (24, 24, 30))
    pen = ImageDraw.Draw(out)
    for i, text in enumerate(a.gestalt):
        form, *rest = text.split(",")
        values = {k: float(int(v, 16)) if v.startswith("0x") else float(v) for k, v in (one.split("=") for one in rest)}
        high = values.pop("hoch", 0.0)
        for k, tick in enumerate(times):
            view = blick.View(blick.vec(*eye), a.neigung, 0, size)
            image, depth = view.ground(blick.GROUNDS[a.grund])
            shapes.draw(view, image, depth, {**values, "form": number[form]}, (0, high, 0), tick, (a.neigung, 0.0))
            out.paste(Image.fromarray(np.clip(image, 0, 255).astype(np.uint8)), (k * size[0], i * (size[1] + 12) + 12))
            pen.text((k * size[0] + 3, i * (size[1] + 12)), f"{form} {tick:g}", fill=(230, 220, 190))
    out.save(a.bild)
    print(out.size)


if __name__ == "__main__":
    main()

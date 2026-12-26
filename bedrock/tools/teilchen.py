"""Teilchen ohne Spiel ansehen und prüfen: teilchen.py ZIEL BILD.png [name,name] [--anzahl 14 --streuung 0.35 --tempo 0.05 --fern 6]

Rechnet jede Formel der Teilchen wirklich aus (eigener kleiner Molang-Rechner) und zeichnet je Teilchen eine Reihe: die Wolke nach 0,05, 0,3, 0,8 und 1,6 Sekunden
in einem Ausschnitt von 4 × 4 Blöcken. Bilder aus dem Spiel selbst gibt es hier nicht – an ihrer Stelle steht eine Scheibe in der Farbe des Teilchens.
Fehler (unbekannte Variablen, falsche Formeln, fehlende Bilder) stehen am Ende."""
import argparse
import json
import math
import random
import sys
from pathlib import Path

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from kaw.molang import MolangError, run, runs  # noqa: E402

TIMES = (0.05, 0.3, 0.8, 1.6)
VIEW, CELL = 4.0, 150


class Particle:
    def __init__(self, components, shared, born):
        self.v = dict(shared, **{f"particle_random_{i}": random.random() for i in range(1, 5)}, particle_age=0.0)
        self.born = born
        self.c = components
        self.v["particle_lifetime"] = 1.0
        self.life = max(0.01, run(components["minecraft:particle_lifetime_expression"]["max_lifetime"], self.v))
        self.v["particle_lifetime"] = self.life
        self.p = [run(o, self.v) for o in components["minecraft:emitter_shape_point"].get("offset", [0, 0, 0])]
        self.start = list(self.p)
        speed = components.get("minecraft:particle_initial_speed", [0, 0, 0])
        self.s = [run(s, self.v) for s in (speed if isinstance(speed, list) else [0, speed, 0])]
        spin = components.get("minecraft:particle_initial_spin", {})
        self.angle, self.rate = run(spin.get("rotation", 0), self.v), run(spin.get("rotation_rate", 0), self.v)

    def step(self, dt):
        self.v["particle_age"] += dt
        if "minecraft:particle_motion_parametric" in self.c:
            self.p = [a + run(b, self.v) for a, b in zip(self.start, self.c["minecraft:particle_motion_parametric"]["relative_position"])]
            return
        motion = self.c.get("minecraft:particle_motion_dynamic", {})
        pull = [run(a, self.v) for a in motion.get("linear_acceleration", [0, 0, 0])]
        drag = run(motion.get("linear_drag_coefficient", 0), self.v)
        self.s = [(s + a * dt) * math.exp(-drag * dt) for s, a in zip(self.s, pull)]
        self.p = [p + s * dt for p, s in zip(self.p, self.s)]
        self.angle += self.rate * dt

    def look(self):
        for line in self.c.get("minecraft:particle_initialization", {}).get("per_render_expression", "").split(";"):      # was es je Bild einmal vorab rechnet
            name, _, formula = line.partition("=")
            if formula:
                self.v[name.strip().removeprefix("variable.")] = run(formula.strip(), self.v)
        board = self.c["minecraft:particle_appearance_billboard"]
        color = self.c["minecraft:particle_appearance_tinting"]["color"]
        uv = board["uv"]
        at = [run(x, self.v) for x in uv["uv"]]
        if "flipbook" in uv:
            book = uv["flipbook"]
            frame = min(int(book["max_frame"]) - 1, int(self.v["particle_age"] / self.life * book["max_frame"]))
            at = [run(b, self.v) + frame * s for b, s in zip(book["base_UV"], book["step_UV"])]
        return run(board["size"][0], self.v), at, [run(x, self.v) for x in uv["uv_size"]], [run(c, self.v) for c in color]


def cloud(effect, options, moments):
    components = effect["particle_effect"]["components"]
    shared = {"count": options["count"], "speed": options["speed"], "size": 1, "life": options.get("life", 1), "emitter_age": 0, "emitter_random_1": random.random(),
              **{f"spread.{a}": options["spread"] for a in "xyz"}, **{f"motion.{a}": options["motion"][i] for i, a in enumerate("xyz")}, **{f"color.{a}": c for a, c in zip("rgb", options["color"])}}
    # was die Quelle ausrechnet, etwa wie nah die Kamera ist
    runs([components.get("minecraft:emitter_initialization", {}).get("per_update_expression", "")], shared, {"distance_from_camera": options.get("far", 6.0)})
    dt, now, alive, pictures = 0.025, 0.0, [], []
    if "minecraft:emitter_rate_steady" in components:
        rate, active = components["minecraft:emitter_rate_steady"]["spawn_rate"], components["minecraft:emitter_lifetime_once"]["active_time"]
        births = [i / rate for i in range(int(rate * active))]
    else:
        births = [0.0] * max(1, int(run(components["minecraft:emitter_rate_instant"]["num_particles"], shared)))
    while now <= max(moments) + dt:
        while births and births[0] <= now:
            births.pop(0)
            alive.append(Particle(components, shared, now))
        for moment in moments:
            if abs(now - moment) < dt / 2:
                pictures.append([(p.p[:], p.angle, p.look()) for p in alive])
        for p in alive:
            p.step(dt)
        alive = [p for p in alive if p.v["particle_age"] < p.life]
        now += dt
    return pictures


def main():
    from PIL import Image, ImageDraw
    a = argparse.ArgumentParser()
    a.add_argument("ziel")
    a.add_argument("bild")
    a.add_argument("namen", nargs="?")
    a.add_argument("--anzahl", type=int, default=14)
    a.add_argument("--streuung", type=float, default=0.35)
    a.add_argument("--tempo", type=float, default=0.05)
    a.add_argument("--fern", type=float, default=6, help="so weit ist die Kamera weg: Manche werden dicht vor ihr kleiner und blasser")
    a = a.parse_args()
    rp = Path(a.ziel) / "rp"
    wanted = a.namen.split(",") if a.namen else None
    files = [f for f in sorted((rp / "particles/kaw").glob("*.json")) if not wanted or f.name.split(".")[0] in wanted]
    options = {"count": a.anzahl, "spread": a.streuung, "speed": a.tempo, "motion": (0, 0, 0), "color": (1, 1, 1), "far": a.fern}
    columns = 2 if len(files) > 8 else 1
    rows = math.ceil(len(files) / columns)
    sheet = Image.new("RGB", (columns * (len(TIMES) * CELL + 8), rows * (CELL + 16)), (70, 86, 104))
    pen, problems = ImageDraw.Draw(sheet), []
    for i, file in enumerate(files):
        effect = json.loads(file.read_text(encoding="utf-8"))
        name = file.name.split(".")[0]
        random.seed(3)
        try:
            pictures = cloud(effect, {**options, **({"motion": (0, 0, 0), "life": 0.5} if name == "trail" else {})}, TIMES)
        except (MolangError, KeyError) as e:
            problems.append(f"{name}: {e!r}")
            continue
        texture = effect["particle_effect"]["description"]["basic_render_parameters"]["texture"]
        source = None
        if texture.startswith("textures/kaw/"):
            if (rp / f"{texture}.png").is_file():
                source = Image.open(rp / f"{texture}.png").convert("RGBA")
            else:
                problems.append(f"{name}: Bild {texture} fehlt")
        x0, y0 = i % columns * (len(TIMES) * CELL + 8), i // columns * (CELL + 16)
        pen.text((x0 + 3, y0 + 1), name, fill=(255, 255, 255))
        for k, picture in enumerate(pictures):
            tile = Image.new("RGBA", (CELL, CELL), (58, 72, 88, 255))
            for (x, y, _), angle, (size, at, extent, color) in sorted(picture, key=lambda p: p[0][2]):
                scale = CELL / VIEW
                px = max(1, int(abs(size) * 2 * scale))
                tint = tuple(max(0, min(255, int(c * 255))) for c in color)
                if source:
                    piece = source.crop((round(at[0]), round(at[1]), round(at[0] + extent[0]), round(at[1] + extent[1]))).resize((px, px), Image.NEAREST)
                    bands = piece.split()
                    piece = Image.merge("RGBA", [b.point(lambda v, t=t: v * t // 255) for b, t in zip(bands, tint)])
                else:
                    piece = Image.new("RGBA", (px, px))
                    ImageDraw.Draw(piece).ellipse((0, 0, px - 1, px - 1), fill=tint)
                if angle % 360:
                    piece = piece.rotate(-angle, expand=True)
                tile.alpha_composite(Image.new("RGBA", tile.size), (0, 0))
                left, top = int(CELL / 2 + x * scale - piece.width / 2), int(CELL * 0.62 - y * scale - piece.height / 2)
                layer = Image.new("RGBA", tile.size)
                layer.paste(piece, (left, top))
                tile = Image.alpha_composite(tile, layer)
            sheet.paste(tile.convert("RGB"), (x0 + k * CELL, y0 + 14))
    sheet.save(a.bild)
    print(f"{len(files)} Teilchen, {len(problems)} Fehler")
    for p in problems:
        print("  ", p)
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()

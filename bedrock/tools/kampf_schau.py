"""Ein Bosskampf in Bildern, aus den Augen des Spielers – ohne Spiel, aber mit allem, was auf Mojangs Server wirklich geschah.

    kampf_schau.py PAKET PROTOKOLL BILD.png boss[.kunst,kunst] [--grund stein] [--zeit 4] [--breit 320] [--hinten 4] [--dunkel]
    kampf_schau.py PAKET PROTOKOLL nah boss[.kunst,kunst]          misst statt zu zeichnen: Wie lange steht der Körper dem Getroffenen vor den Augen?

PROTOKOLL kommt aus einer Probe mit „film“ (etwa „film,drachen1“, siehe tests/lib/film.js): Darin steht je Kunst, wo Boss und Spieler waren, welche Geste lief, jedes
Teilchen, jedes Geschoss und jede Requisite. Je Kunst eine Zeile: erstes Zeichen am Boden, kurz vor dem Treffer, kurz danach, Nachhall. `--hinten 4`: so viele Blöcke
hinter dem Spieler (0: aus seinen Augen)."""
import argparse
import functools
import json
import math
import random
import re
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
import gestalten_schau  # noqa: E402
import vorschau  # noqa: E402
from kaw import blick, molang  # noqa: E402

LINE = re.compile(r"\[KAW\] FILM (\S+) (\d+)/(\d+) (.*)$")
NO_SIGN = ("boss_burst", "boss_spray", "boss_ring", "boss_helix", "boss_line", "boss_stand", "hueter_stand")


def films(path):
    """boss.kunst -> Aufnahme."""
    parts = {}
    for line in Path(path).read_text(encoding="utf-8", errors="replace").splitlines():
        m = LINE.search(line)
        if m:
            parts.setdefault(m[1], {})[int(m[2])] = (int(m[3]), m[4])
    out = {}
    for name, pieces in parts.items():
        if len(pieces) == next(iter(pieces.values()))[0]:
            out[name] = json.loads("".join(pieces[i][1] for i in sorted(pieces)))
        else:
            print(f"{name}: Aufnahme unvollständig ({len(pieces)} Stücke)")
    return out


def at_time(track, tick):
    """Der Stand dieses Augenblicks aus [[Tick, Werte …], …], dazwischen gemittelt."""
    before = [row for row in track if row[0] <= tick]
    after = [row for row in track if row[0] > tick]
    if not before or not after:
        return (before[-1] if before else after[0])[1:] if track else None
    a, b = before[-1], after[0]
    f = (tick - a[0]) / (b[0] - a[0])
    return [x + (y - x) * f for x, y in zip(a[1:], b[1:])]


class Cast:
    """Modelle, Bilder und Bewegungen aus dem Paket; was es nicht gibt, bleibt unsichtbar."""
    def __init__(self, folder):
        self.folder = folder

    @functools.cached_property
    def shapes(self):
        return gestalten_schau.Shapes(self.folder)

    @functools.lru_cache(maxsize=200)
    def model(self, name, look, poses):
        try:
            return vorschau.load(self.folder, name, look, poses)
        except (FileNotFoundError, StopIteration, KeyError, IndexError) as error:
            print(f"kein Bild von {name}: {error!r}")
            return None

    @functools.lru_cache(maxsize=400)
    def scale(self, name, look=0):
        """Sein Maßstab auf dem Gerät (scripts.scale) mal dem auf dem Server."""
        out = 1.0
        try:
            text = json.loads((Path(self.folder) / f"rp/entity/{name}.entity.json").read_text(encoding="utf-8"))["minecraft:client_entity"]["description"].get("scripts", {}).get("scale", 1)
            out = float(molang.run(re.sub(r"query\.property\('kingdomsatwar:look'\)", str(look), str(text)), {}))
            e = json.loads((Path(self.folder) / f"bp/entities/{name}.json").read_text(encoding="utf-8"))["minecraft:entity"]
            out *= float(e["components"].get("minecraft:scale", {}).get("value", 1))
        except (OSError, KeyError, ValueError, TypeError):
            pass
        return out

    def draw(self, view, image, depth, name, look, poses, place, clips):
        """`clips`: [(Bewegung, Sekunde)]."""
        found = self.model(name, look, poses)
        if not found:
            return
        geo, texture, moves, about, hidden = found
        g = geo["minecraft:geometry"][0] if "minecraft:geometry" in geo else geo
        size = g["description"]["texture_width"], g["description"]["texture_height"]
        parts = [(moves[c], t, 1.0) for c, t in clips if c in moves]
        env = {"life_time": clips[-1][1] if clips else 0, "anim_time": clips[-1][1] if clips else 0}
        try:
            pose = vorschau.pose_of(parts, env)
        except Exception as error:  # noqa: BLE001  (Formeln, die der kleine Rechner nicht kennt)
            print(f"{name}: Haltung {[c for c, _ in clips]} nicht berechnet ({error!r})")
            pose = {}
        view.body(image, depth, vorschau.quads(g, pose, hidden), np.asarray(texture.convert("RGBA"), np.float64), size, (blick.vec(*place[0]), place[1], place[2] * self.scale(name, look)))


def moments(film, count):
    """Welche Augenblicke man sehen will: Zeichen, kurz vor dem Treffer, Treffer, Nachhall."""
    end, signs = film["b"][-1][0] if film["b"] else 40, [p[0] for p in film["p"] if not p[1].startswith(NO_SIGN)]
    first = signs[0] if signs else min(8, end)
    hits = [x for x in film["x"] if x > first] or film["x"]
    if hits:
        times = [min(first + 5, max(first + 1, hits[0] - 4)), hits[0] - 1, hits[0] + 3, hits[0] + 12]
    else:
        times = [first + 5] + [first + (end - first) * f for f in (0.3, 0.55, 0.8)]
    return [max(1, min(end, t)) for t in times[:count]]


def frame(cast, effects, sheets, film, tick, ground, size, behind):
    boss, me = at_time(film["b"], tick), at_time(film["m"], tick)
    eye = np.array([me[0], me[1] + 1.62, me[2]])
    aim = np.array([boss[0], boss[1] + film["h"] * 0.42, boss[2]])
    flat = blick.unit(np.array([aim[0] - eye[0], 0, aim[2] - eye[2]]))
    if behind:
        eye = eye - flat * behind + np.array([0, 1.2, 0])
    d = aim - eye
    yaw, pitch = math.degrees(math.atan2(-d[0], d[2])), max(-35, min(40, -math.degrees(math.atan2(d[1], math.hypot(d[0], d[2]) or 0.01)) * 0.7 + 4))
    view = blick.View(eye, pitch, yaw, size)
    image, depth = view.ground(blick.GROUNDS[ground], 0.0)
    gesture = next((g for g in reversed(film["g"]) if g[0] <= tick), None)
    clips = [("idle", tick / 20)] + ([(gesture[1], (tick - gesture[0]) / 20 * gesture[2])] if gesture and gesture[1] else [])
    cast.draw(view, image, depth, film["e"], film["l"], film["s"], (boss[:3], boss[3], 1), clips)
    formed = []
    for name, look, track, *form in film["o"]:
        if track and track[0][0] - 2 <= tick <= track[-1][0] + 1:
            now = at_time(track, tick)
            if form:
                formed.append((form[0], now, max(0, tick - track[0][0])))
            else:
                cast.draw(view, image, depth, name, int(look or 0), 0, (now[:3], now[3], 1), [("idle", tick / 20)])
    if behind:                                             # der Spieler selbst, als Klötzchen
        for low, high, wide in ((0, 0.75, 0.22), (0.75, 1.45, 0.25), (1.45, 1.95, 0.22)):
            for side in range(4):
                a = side * math.pi / 2
                out = np.array([math.cos(a), 0, math.sin(a)]) * wide
                view.picture(image, depth, np.array([me[0], me[1] + (low + high) / 2, me[2]]) + out, np.array([-math.sin(a), 0, math.cos(a)]) * wide, np.array([0, (high - low) / 2, 0]), np.full((2, 2, 4), 255.0), [0.25 + 0.2 * (side % 2), 0.45, 0.8, 1], False, True)
    for values, now, age in formed:                        # Zauberformen (Risse, Strahlen, Ringe …) zuletzt: Sie leuchten durch
        cast.shapes.draw(view, image, depth, {k: v for k, v in values.items() if v is not None}, blick.vec(*now[:3]), age, (pitch, yaw))
    random.seed(4)
    np.random.seed(4)
    calls = [(t, f"kingdomsatwar:{name}", {"x": x, "y": y, "z": z}, {**values, "color.r": (color >> 16 & 255) / 255, "color.g": (color >> 8 & 255) / 255, "color.b": (color & 255) / 255,
              **({f"dir.{k}": v for k, v in zip("xyz", way)} if way else {})}) for t, name, x, y, z, color, way, values in film["p"] if tick - 90 <= t <= tick]
    blick.paint(view, image, depth, calls, effects, sheets, tick / 20)
    return Image.fromarray(np.clip(image, 0, 255).astype(np.uint8))


def crowd(cast, film, step=4):
    """Wie viel vom Bild der Körper aus nächster Nähe (unter zwei Blöcken) einnimmt: (längste Zeit am Stück über einem Drittel in Ticks, größter Anteil)."""
    longest = run = 0
    most = 0.0
    for tick in range(0, film["b"][-1][0] + 1 if film["b"] else 1, step):
        boss, me = at_time(film["b"], tick), at_time(film["m"], tick)
        eye = np.array([me[0], me[1] + 1.62, me[2]])
        d = np.array([boss[0], boss[1] + film["h"] * 0.42, boss[2]]) - eye
        yaw, pitch = math.degrees(math.atan2(-d[0], d[2])), max(-35, min(40, -math.degrees(math.atan2(d[1], math.hypot(d[0], d[2]) or 0.01)) * 0.7 + 4))
        view = blick.View(eye, pitch, yaw, (48, 27))
        image, depth = np.zeros((27, 48, 3)), np.full((27, 48), np.inf)
        gesture = next((g for g in reversed(film["g"]) if g[0] <= tick), None)
        clips = [("idle", tick / 20)] + ([(gesture[1], (tick - gesture[0]) / 20 * gesture[2])] if gesture and gesture[1] else [])
        cast.draw(view, image, depth, film["e"], film["l"], film["s"], (boss[:3], boss[3], 1), clips)
        share = float((depth < 2).mean())
        most, run = max(most, share), run + step if share > 1 / 3 else 0
        longest = max(longest, run)
    return longest, most


def main():
    a = argparse.ArgumentParser()
    a.add_argument("paket"), a.add_argument("protokoll"), a.add_argument("bild"), a.add_argument("was")
    a.add_argument("--grund", default="stein"), a.add_argument("--zeit", type=int, default=4), a.add_argument("--breit", type=int, default=320), a.add_argument("--hinten", type=float, default=0)
    a = a.parse_args()
    boss, _, names = a.was.partition(".")
    wanted = names.split(",") if names else None
    reel = {n: f for n, f in films(a.protokoll).items() if n.startswith(boss + ".") and (not wanted or n.split(".", 1)[1] in wanted)}
    if not reel:
        raise SystemExit("nichts davon im Protokoll")
    effects, sheets = blick.packed(a.paket)
    cast, size = Cast(a.paket), (a.breit, round(a.breit * 9 / 16))
    if a.bild == "nah":
        for name, film in reel.items():
            ticks, share = crowd(cast, film)
            print(f"{name:44s}{ticks:4d} Ticks, höchstens {share:4.0%}{'   <<<' if ticks >= 8 else ''}", flush=True)
        return
    out = Image.new("RGB", (size[0] * a.zeit, (size[1] + 12) * len(reel)), (24, 24, 30))
    pen = ImageDraw.Draw(out)
    for i, (name, film) in enumerate(reel.items()):
        y = i * (size[1] + 12)
        for k, tick in enumerate(moments(film, a.zeit)):
            out.paste(frame(cast, effects, sheets, film, tick, a.grund, size, a.hinten), (k * size[0], y + 12))
            pen.text((k * size[0] + 3, y), f"{name.split('.', 1)[1]} {tick / 20:.2f} s" + (f"  Treffer bei {', '.join(f'{x / 20:.2f}' for x in film['x'][:4])}" if k == 0 and film["x"] else ""), fill=(235, 220, 180))
    out.save(a.bild)
    print(f"{len(reel)} Künste, {out.size[0]} × {out.size[1]}")


if __name__ == "__main__":
    main()

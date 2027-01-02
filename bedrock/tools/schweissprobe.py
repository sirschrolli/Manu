#!/usr/bin/env python3
"""Sieht nach dem Verschweißen (kaw/weld.py) noch alles aus wie vorher? schweissprobe.py VORHER NACHHER [--nur name,name]

    schweissprobe.py --anwenden PAKET ZIEL      schreibt PAKET (ohne Verschweißen gebaut, etwa das Grundpaket eines anderen Zweigs) verschweißt nach ZIEL

Vergleicht zwei Pakete mit eigener Rechnung (vorschau.py), nicht mit der des Bauschritts:
1. Gestalten: jedes Wesen (und jede Rüstung) in jedem Aussehen, jung, gezähmt, gesattelt, geschoren, in einer zufälligen Haltung aller Knochen, die sich bewegen können.
2. Bewegungen: jedes Wesen in jeder Bewegung, die seine Knochen kennt – auch in denen, die nur ein Script abspielt (sitzen, liegen, knien, arbeiten).
3. Namen: Jeder Knochen, den eine Bewegung, eine Zeichenregel, ein Anker oder das Spiel selbst beim Namen nennt (Hände, Kopf, Rüstung), ist noch da.
Zeichenaufträge, Flächen, Bildausschnitte müssen gleich sein und jede Ecke auf 0,03 Sechzehntel eines Blocks an ihrem Platz. Rückgabe 1, wenn etwas fehlt."""
import argparse
import itertools
import json
import random
import re
import shutil
import sys
from pathlib import Path

import numpy as np

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
import vorschau  # noqa: E402
from kaw import molang, weld  # noqa: E402

#: So weit darf eine Ecke daneben liegen, und so viele der Bewegungen, die nur Scripts spielen, probiert jedes Wesen (jedes andere)
FAR, SOME = 0.03, 12
FLAGS = ({}, {"is_baby": 1.0}, {"is_tamed": 1.0}, {"is_chested": 1.0, "is_saddled": 1.0}, {"is_sheared": 1.0})


class Any(dict):
    """Was niemand gesetzt hat, ist null."""

    def __missing__(self, key):
        return 0.0

    def __contains__(self, key):
        return True

    def __bool__(self):
        return True


def value(text, look=0, flags=None, **variables):
    if isinstance(text, (bool, int, float)):
        return float(text)
    ask = Any({"property": lambda name: float(look) if str(name).endswith(":look") else 0.0, "any": lambda x, *rest: float(x in rest), "life_time": 1.7, "anim_time": 0.4,
               "modified_move_speed": 0.7, "modified_distance_moved": 3.1, "target_x_rotation": 12.0, "target_y_rotation": -25.0, "is_alive": 1.0, **(flags or {})})
    for name in ("position", "position_delta", "bone_rotation", "camera_rotation", "rotation_to_camera", "has_property", "is_item_name_any", "get_equipped_item_name", "is_item_equipped",
                 "has_armor_slot", "item_is_charged", "equipped_item_any_tag"):
        ask[name] = lambda *_: 0.0
    try:
        return float(molang.run(text, Any({"look": float(look), **variables}), ask))
    except (molang.MolangError, ValueError, TypeError):
        return 1.0


class Pack:
    def __init__(self, folder: Path):
        rp = folder / "rp"
        self.shapes, self.renders, self.moves, self.steps, self.entities, self.looks = ({} for _ in range(6))
        read = lambda f: json.loads(f.read_text(encoding="utf-8"))  # noqa: E731
        for file in (rp / "models").rglob("*.json"):
            self.shapes.update({g["description"]["identifier"]: g for g in read(file).get("minecraft:geometry", [])})
        for name, key, into in (("render_controllers", "render_controllers", self.renders), ("animations", "animations", self.moves), ("animation_controllers", "animation_controllers", self.steps)):
            for file in (rp / name).rglob("*.json"):
                into.update(read(file).get(key, {}))
        for file in (rp / "entity").glob("*.json"):
            d = read(file)["minecraft:client_entity"]["description"]
            self.entities[d["identifier"]] = d
        for file in (rp / "attachables").rglob("*.json"):          # Rüstungen, Kleider, Schwingen: gleich geprüft, unter eigenem Namen
            d = read(file)["minecraft:attachable"]["description"]
            self.entities["am Leib:" + d["identifier"].split(":")[-1]] = d
        for file in (folder / "bp/entities").rglob("*.json"):
            d = read(file).get("minecraft:entity", {}).get("description", {})
            self.looks[d.get("identifier")] = (d.get("properties", {}).get("kingdomsatwar:look", {}).get("range") or [0, 0])[1] + 1

    def layers(self, name, look=0, flags=None):
        """Je Zeichenauftrag (Steuerung, Modell, ausgeblendete Knochen)."""
        d = self.entities[name]
        shapes = {k.lower(): v for k, v in d.get("geometry", {}).items()}
        for entry in d.get("render_controllers", []):
            render = entry if isinstance(entry, str) else next(iter(entry))
            c = self.renders.get(render, {})                      # Mojangs eigene (für Rüstungen) zeichnen einfach das Grundmodell
            text = str(c.get("geometry", "Geometry.default"))
            if chosen := re.fullmatch(r"(?i)(array\.\w+)\s*\[(.*)\]", text):
                row = next(v for k, v in c["arrays"]["geometries"].items() if k.lower() == chosen[1].lower())
                text = row[int(value(chosen[2], look, flags)) % len(row)]
            elif "?" in text:
                when, both = text.split("?", 1)
                text = both.split(":")[0 if value(when, look, flags) else 1].strip()
            shape = self.shapes.get(shapes.get(text.split(".")[-1].lower()))
            if shape is None:
                yield render, None, ()
                continue
            away = []
            for bone in shape["bones"]:
                shown = True
                for rule in c.get("part_visibility", []):
                    for pattern, when in rule.items():
                        if re.fullmatch(re.escape(pattern.lower()).replace(r"\*", ".*"), bone["name"].lower()):
                            shown = bool(value(when, look, flags))
                if not shown:
                    away.append(bone["name"])
            yield render, shape, away

    def drawn(self, name, pose, look=0, flags=None) -> list:
        out = []
        for render, shape, away in self.layers(name, look, flags):
            if shape is None:
                out.append((render, ("kein Modell",), np.zeros((4, 3))))
                continue
            own = {b["name"]: pose[b["name"].lower()] for b in shape["bones"] if b["name"].lower() in pose}
            out += [(render, tuple(np.round(uv, 3).ravel()), box) for box, uv in vorschau.quads(shape, own, away)]
        return sorted(out, key=lambda row: (row[0], str(row[1]), *np.round(row[2].mean(0), 1)))

    def bones(self, name) -> set:
        """Alle Knochen aller Modelle eines Wesens."""
        return {b["name"].lower() for shape in self.entities[name].get("geometry", {}).values() for b in self.shapes.get(shape, {}).get("bones", [])}


def apart(one: list, two: list):
    """Größter Abstand gleicher Flächen; nichts, wenn es nicht dieselben sind."""
    if [row[:2] for row in one] != [row[:2] for row in two]:
        return None
    worst = 0.0
    for _, group in itertools.groupby(zip(one, two), key=lambda pair: pair[0][:2]):
        olds, news = zip(*((a[2], b[2]) for a, b in group))
        left = list(news)
        for box in olds:                                     # spiegelgleiche Teile mit gleichem Bild können die Plätze tauschen
            far = [np.abs(box - other).max() for other in left]
            i = int(np.argmin(far))
            worst = max(worst, float(far[i]))
            left.pop(i)
    return worst


def movable(pack: Pack, d: dict) -> set:
    return {b.lower() for a in d.get("animations", {}).values() for b in pack.moves.get(a, {}).get("bones", {})}


def compare(old: Pack, new: Pack, only=()) -> int:
    worst, bad, shapes, poses, names = 0.0, [], 0, 0, 0
    listed = {a for d in old.entities.values() for a in d.get("animations", {}).values()}
    scripted = [a for a in old.moves if a not in listed]
    for name in sorted(old.entities):
        short = name.split(":")[-1]
        if only and short not in only:
            continue
        d = old.entities[name]
        renders = json.dumps([old.renders.get(r if isinstance(r, str) else next(iter(r)), {}) for r in d.get("render_controllers", [])])
        choice, own = random.Random(name), sorted(movable(old, d) | {"head", "body"})
        looks = 1
        if "part_visibility" in renders:
            rows = [len(v) for r in d["render_controllers"] for v in old.renders.get(r if isinstance(r, str) else next(iter(r)), {}).get("arrays", {}).get("textures", {}).values()]
            looks = old.looks.get(name, 1) if "property('kingdomsatwar:look')" in renders else max(rows or [1])
        for look in range(looks):
            for flags in FLAGS if "query.is_" in renders else FLAGS[:1]:
                pose = {b: (np.array([choice.uniform(-60, 60) for _ in range(3)]), np.array([choice.uniform(-3, 3) for _ in range(3)]), np.ones(3)) for b in own}
                far = apart(old.drawn(name, pose, look, flags), new.drawn(name, pose, look, flags))
                shapes += 1
                worst = max(worst, far or 0.0)
                if far is None or far > FAR:
                    bad.append(f"{short}, Aussehen {look} {flags or ''}: {'andere Flächen' if far is None else round(far, 3)}")
        # echte Bewegungen, auch die der Scripts
        have, last = old.bones(name), looks - 1
        theirs = [a for a in scripted if len(have & {b.lower() for b in old.moves[a].get("bones", {})}) > 1]
        theirs = choice.sample(theirs, min(SOME, len(theirs)))
        for a in dict.fromkeys([*d.get("animations", {}).values(), *theirs]):
            if not old.moves.get(a, {}).get("bones"):
                continue
            for t in (0.35,) if a in theirs else (0.1, 0.8):
                env = {"anim_time": t}
                pose = {}
                for bone, channels in old.moves[a]["bones"].items():
                    r, p, s = np.zeros(3), np.zeros(3), np.ones(3)
                    for channel in channels:
                        if channel not in ("rotation", "position", "scale"):
                            continue
                        at = track(channels[channel], t, last, env)
                        r, p, s = (at if channel == "rotation" else r), (at if channel == "position" else p), (at if channel == "scale" else s)
                    pose[bone.lower()] = (r, p, s)
                far = apart(old.drawn(name, pose, last), new.drawn(name, pose, last))
                poses += 1
                worst = max(worst, far or 0.0)
                if far is None or far > FAR * max(1.0, *(float(np.abs(s).max()) for _, _, s in pose.values())):
                    bad.append(f"{short}, {a} bei {t} s: {'andere Flächen' if far is None else round(far, 3)}")
        # beim Namen gebraucht
        called = movable(old, d) | weld.ENGINE | {b.lower() for a in scripted for b in old.moves[a].get("bones", {})}
        now = new.bones(name)
        for bone in sorted(have & called):
            names += 1
            if bone not in now:
                bad.append(f"{short}: Knochen „{bone}“ fehlt")
        for look in range(looks):
            for (_, was, _), (_, shape, _) in zip(old.layers(name, look), new.layers(name, look)):
                if shape is None:
                    if was is not None:                          # (sonst ist es eins von Mojang)
                        bad.append(f"{short}, Aussehen {look}: Modell fehlt")
                    continue
                id_ = shape["description"]["identifier"]          # neue Gestalten heißen wie ihr Grundmodell, dazu „.g“ und eine Zahl
                full = old.shapes.get(id_) or old.shapes.get(re.sub(r"\.g\d+$", "", id_), {"bones": []})
                there = {b["name"].lower() for b in shape["bones"]}
                for bone in {b["name"].lower() for b in full["bones"]} & called - there:
                    bad.append(f"{short}, Aussehen {look}: „{bone}“ fehlt im Modell der Gestalt")
    before, after = (sum(len(s["bones"]) for n in p.entities for _, s, _ in p.layers(n) if s) for p in (old, new))
    rules = [sum(len(r) for c in p.renders.values() for r in c.get("part_visibility", [])) for p in (old, new)]
    print(f"{shapes} Gestalten, {poses} Bewegungen und {names} Namen verglichen: größte Verschiebung {worst:.4f} Sechzehntel eines Blocks, {len(bad)} Fehler")
    print(f"Knochen je Bild, jedes Wesen einmal: {before} -> {after}; Zeichenregeln {rules[0]} -> {rules[1]}")
    for line in list(dict.fromkeys(bad))[:20]:
        print("  FEHLER", line)
    return 1 if bad else 0


def track(channel, t, look, env):
    """Ein Kanal zu einer Zeit; Kurven und Vor-/Nachwerte zählen wie Geraden (es geht nur darum, dass beide Pakete dasselbe bekommen)."""
    get = lambda v: np.array([value(x, look, env) for x in (v if isinstance(v, list) else [v] * 3)])  # noqa: E731
    if not isinstance(channel, dict):
        return get(channel)
    if "vector" in channel:
        return get(channel["vector"])
    keys = sorted((float(k), v.get("post", v.get("pre", v.get("vector", 0))) if isinstance(v, dict) else v) for k, v in channel.items() if re.fullmatch(r"-?[\d.]+", k))
    keys = [(k, v["vector"] if isinstance(v, dict) else v) for k, v in keys]
    if not keys:
        return np.zeros(3)
    times = [k for k, _ in keys]
    spots = np.array([get(v) for _, v in keys])
    return np.array([np.interp(t, times, spots[:, i]) for i in range(3)])


def apply(source: Path, target: Path) -> None:
    """Verschweißt ein fertiges Paket, ohne zu bauen (nur was der Schritt liest; Bilder und Verhaltenspaket werden verlinkt)."""
    for folder in ("entity", "models", "animations", "animation_controllers", "render_controllers", "attachables", "particles"):
        if (source / "rp" / folder).is_dir():
            shutil.copytree(source / "rp" / folder, target / "rp" / folder, copy_function=shutil.copyfile)
    for link in ("rp/textures", "bp"):
        (target / link).symlink_to((source / link).resolve())

    class Context:
        rp, bp, from_base = target / "rp", target / "bp", set()

        def write(self, pack, path, data):
            (target / pack / path).write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")

        def report(self, text):
            print(text)
    weld.run(Context())


def main() -> int:
    p = argparse.ArgumentParser()
    p.add_argument("vorher", type=Path)
    p.add_argument("nachher", type=Path)
    p.add_argument("--anwenden", action="store_true")
    p.add_argument("--nur", default="")
    a = p.parse_args()
    if a.anwenden:
        apply(a.vorher, a.nachher)
        return 0
    return compare(Pack(a.vorher), Pack(a.nachher), set(filter(None, a.nur.split(","))))


if __name__ == "__main__":
    sys.exit(main())

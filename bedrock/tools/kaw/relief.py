"""3D-Häute (seit Java 2.0, client/renderer/SkinRelief): Die zweite Hautschicht der Soldaten, Banditen, Piraten, Bürger und Reisenden – Helm, Kragen, Gürtel, Rüstung – ist aus der Nähe
nicht mehr aufgemalt, sondern steht hervor. Wie weit, sagt der Stoff: Eisen liegt über Leder, Leder über Tuch, Goldbeschläge ganz oben, Fugen tief.

Java errechnet das Relief im Spiel aus dem Bild; hier geschieht es beim Bauen: Je Haut (gleiche zweite Schicht: nur einmal) entsteht ein Modell, das nur aus dem Relief besteht. Ein Wesen
bekommt dazu ein Kernmodell ohne die aufgemalte Schicht. Aus der Nähe zeichnet das Gerät Kern und Relief, in der Ferne wie bisher das flache Modell."""
import hashlib
import json
import os
import re
import shutil

import numpy as np
from PIL import Image

from . import molang
from .rig import cube

STEP = 85          # nach allem, was Gestalten zeichnet, vor den Sichtkästen

#: Bis hierher (Blöcke) sieht man das Relief
NEAR = 20
#: Glied: Stelle der zweiten Schicht im Bild (u, v), Maße, Ecke im Modell (Java, ab dem Drehpunkt), wie weit das Relief höchstens hervorsteht, Knochen (der erste, den es gibt), Drehpunkt
LIMBS = {
    "head": (32, 0, 8, 8, 8, (-4, -8, -4), 1.0, ("hat", "head"), (0, 0, 0)),
    "body": (16, 32, 8, 12, 4, (-4, 0, -2), 0.86, ("jacket", "body"), (0, 0, 0)),
    "right_arm": (40, 32, 4, 12, 4, (-3, -2, -2), 0.74, ("rightArm",), (-5, 2, 0)),
    "left_arm": (48, 48, 4, 12, 4, (-1, -2, -2), 0.74, ("leftArm",), (5, 2, 0)),
    "right_leg": (0, 32, 4, 12, 4, (-2, 0, -2), 0.66, ("rightLeg",), (-1.9, 12, 0)),
    "left_leg": (0, 48, 4, 12, 4, (-2, 0, -2), 0.66, ("leftLeg",), (1.9, 12, 0))}
#: Beine mit Knie (gangart.py): was unter der sechsten Reihe liegt, hängt am Schienbein
SHINS, KNEE = {"right_leg": "right_shin", "left_leg": "left_shin"}, 6


def heights(pixels: np.ndarray) -> np.ndarray:
    """Wie hoch ein Bildpunkt dieser Farbe steht (0 bis 1): Gold über Eisen über Leder über Tuch, Fugen tief. In vier Stufen, damit gleich Hohes zu einer Fläche wird."""
    r, g, b = (pixels[..., k] / 255 for k in range(3))
    top, low = np.maximum(r, np.maximum(g, b)), np.minimum(r, np.minimum(g, b))
    light, vivid, spread = (top + low) / 2, np.where(top <= 0, 0, (top - low) / np.maximum(top, 1e-9)), np.maximum(top - low, 1e-9)
    warm, hue = (r > g) & (g >= b), np.where(top == low, 0, (g - low) / spread)
    out = np.full(light.shape, 0.6)
    out[vivid < 0.2] = np.where(light > 0.36, 0.8, 0.6)[vivid < 0.2]
    out[(vivid >= 0.2) & warm & (hue > 0.5) & (light > 0.42) & (vivid > 0.4)] = 1.0
    out[light < 0.14] = 0.4
    out[pixels[..., 3] <= 100] = 0
    return out


class Side:
    """Eine der sechs Seiten eines Glieds: Ursprung, wohin u und v im Raum zeigen, wohin sie blickt, und wie hoch jeder ihrer Bildpunkte steht."""

    def __init__(self, high, u, v, cols, rows, at, right, down, out, reach):
        self.u, self.v, self.cols, self.rows = u, v, cols, rows
        self.at, self.right, self.down, self.out = (np.array(x, float) for x in (at, right, down, out))
        self.high = high[v:v + rows, u:u + cols] * reach

    def point(self, a, b, c):
        return self.at + self.right * a + self.down * b + self.out * c


def sides(high, limb, sash=False) -> list:
    u, v, w, h, d, (x, y, z), reach, *_ = LIMBS[limb]
    if sash:
        u, v = FIRST[limb]
    return [Side(high, *place, reach) for place in (
        (u + d, v + d, w, h, (x, y, z), (1, 0, 0), (0, 1, 0), (0, 0, -1)), (u + d + w + d, v + d, w, h, (x + w, y, z + d), (-1, 0, 0), (0, 1, 0), (0, 0, 1)),
        (u, v + d, d, h, (x, y, z + d), (0, 0, -1), (0, 1, 0), (-1, 0, 0)), (u + d + w, v + d, d, h, (x + w, y, z), (0, 0, 1), (0, 1, 0), (1, 0, 0)),
        (u + d, v, w, d, (x, y, z + d), (1, 0, 0), (0, 0, -1), (0, -1, 0)), (u + d + w, v, w, d, (x, y + h, z + d), (1, 0, 0), (0, 0, -1), (0, 1, 0)))]


def across(all_sides, side, i, j, di, dj) -> float:
    """Die Höhe auf der Nachbarseite, wo dieser Randpunkt an sie stößt."""
    to, p = side.right * di + side.down * dj, side.point(i + 0.5 + di * 0.5, j + 0.5 + dj * 0.5, 0)
    for other in all_sides:
        if (other.out == to).all():
            a, b = (p - other.at) @ other.right, (p - other.at) @ other.down
            return float(other.high[min(other.rows - 1, max(0, int(np.floor(b)))), min(other.cols - 1, max(0, int(np.floor(a))))])
    return 0.0


def rectangles(high, first, last):
    """Möglichst große Rechtecke gleicher Höhe zwischen den Reihen `first` und `last`: (i0, j0, i1, j1, Höhe)."""
    done = np.zeros(high.shape, bool)
    for j in range(first, last):
        for i in range(high.shape[1]):
            h = high[j, i]
            if h <= 0 or done[j, i]:
                continue
            w = t = 1
            while i + w < high.shape[1] and not done[j, i + w] and high[j, i + w] == h:
                w += 1
            while j + t < last and not done[j + t, i:i + w].any() and (high[j + t, i:i + w] == h).all():
                t += 1
            done[j:j + t, i:i + w] = True
            yield i, j, i + w, j + t, h


def block(all_sides, side, i0, j0, i1, j1, h, size, cut=()) -> dict:
    """Ein Quader des Reliefs (Java-Maße, wie im Export). Eine Wand steht nur, wo daneben etwas tiefer liegt; an den Kanten des Glieds reicht er so weit hinaus, wie er hoch ist."""
    edges, walls = {}, {}
    for name, (di, dj), cells, rim in (("l", (-1, 0), [(i0, j) for j in range(j0, j1)], i0 == 0), ("r", (1, 0), [(i1 - 1, j) for j in range(j0, j1)], i1 == side.cols),
                                       ("t", (0, -1), [(i, j0) for i in range(i0, i1)], j0 == 0), ("b", (0, 1), [(i, j1 - 1) for i in range(i0, i1)], j1 == side.rows)):
        beside = [across(all_sides, side, i, j, di, dj) for i, j in cells] if rim else [side.high[j + dj, i + di] for i, j in cells]
        edges[name] = h - 0.03 if rim and max(beside) > 0 else 0                             # (einen Hauch weniger: sonst flimmert die Wand in der Fläche der Nachbarseite)
        walls[name] = min(beside) < h - 1e-6 or name in cut
    a0, a1, b0, b1 = i0 - edges["l"], i1 + edges["r"], j0 - edges["t"], j1 + edges["b"]
    p = lambda a, b, c: side.point(a, b, c)  # noqa: E731
    u, v = side.u, side.v

    def face(corners, u0, v0, u1, v1, normal):
        w, t = size
        spots = [(u1, v0), (u0, v0), (u0, v1), (u1, v1)]
        return {"n": [float(x) for x in normal], "v": [[*map(float, c), s / w, q / t] for c, (s, q) in zip(corners, spots)]}
    # (0,04: So blutet kein Nachbar ein, wie in Java)
    e = 0.04
    faces = [face((p(a1, b0, h), p(a0, b0, h), p(a0, b1, h), p(a1, b1, h)), u + i0 + e, v + j0 + e, u + i1 - e, v + j1 - e, side.out)]
    if walls["l"]:
        faces.append(face((p(a0, b0, h), p(a0, b0, 0), p(a0, b1, 0), p(a0, b1, h)), u + i0 + e, v + j0 + e, u + i0 + 1 - e, v + j1 - e, -side.right))
    if walls["r"]:
        faces.append(face((p(a1, b0, 0), p(a1, b0, h), p(a1, b1, h), p(a1, b1, 0)), u + i1 - 1 + e, v + j0 + e, u + i1 - e, v + j1 - e, side.right))
    if walls["t"]:
        faces.append(face((p(a1, b0, 0), p(a0, b0, 0), p(a0, b0, h), p(a1, b0, h)), u + i0 + e, v + j0 + e, u + i1 - e, v + j0 + 1 - e, -side.down))
    if walls["b"]:
        faces.append(face((p(a1, b1, h), p(a0, b1, h), p(a0, b1, 0), p(a1, b1, 0)), u + i0 + e, v + j1 - 1 + e, u + i1 - e, v + j1 - e, side.down))
    ends = np.array([p(a0, b0, 0), p(a1, b1, h)])
    return {"min": [float(x) for x in ends.min(0)], "max": [float(x) for x in ends.max(0)], "faces": faces}


def outer(raw) -> bool:
    """Gehört dieser Quader eines Modells zur aufgemalten zweiten Schicht?"""
    if (raw.get("inflate") or 0) < 0.2:
        return False
    uv = raw.get("uv")
    spots = [uv] if isinstance(uv, list) else [face["uv"] for face in (uv or {}).values()]
    return bool(spots) and all(any(u0 - 0.1 <= u <= u0 + 2 * (w + d) + 0.1 and v0 - 0.1 <= v <= v0 + d + h + 0.1 for u0, v0, w, h, d, *_ in LIMBS.values()) for u, v in spots)


class Skins:
    """Alle Reliefs, jedes nur einmal."""

    def __init__(self, ctx):
        self.ctx, self.known, self.count = ctx, {}, 0

    def of(self, texture, bones, sash=False, hood=False) -> str | None:
        """Das Reliefmodell zu diesem Bild auf diesem Gerippe; `None`: Nichts steht hervor. `sash`: ein Abzeichen, das über allem liegt; `hood`: Unter der Gugel bleibt der Leib
        flach (sie liegt eng an) – dort steht die aufgemalte Schicht im Reliefmodell."""
        file = self.ctx.rp / f"{texture}.png"
        if not file.is_file():
            return None
        image = np.array(Image.open(file).convert("RGBA"))
        scale = image.shape[0] // 64
        if image.shape[0] != 64 * max(1, scale) or image.shape[1] < 64:
            return None
        image = image[::max(1, scale), ::max(1, scale)]
        high = np.where(image[..., 3] > 100, 1.22, 0) if sash else heights(image.astype(float))
        parts = {}
        for limb, (*_, names, pivot) in LIMBS.items():
            bone = next((n for n in names if n in bones), None)
            if not bone:
                continue
            if hood and limb == "body":
                parts[bone] = [c for c in bones[bone].get("cubes", ()) if outer(c)]
                continue
            faces, shin = sides(high, limb, sash), SHINS.get(limb)
            spans = [(bone, 0, KNEE), (shin, KNEE, 12)] if shin in bones else [(bone, 0, 12)]
            for side in faces:
                for name, first, last in spans:
                    if side.rows == 12:
                        rows = (first, last)
                    elif len(spans) > 1:                                                      # die Kappen: oben am Schenkel, unten am Schienbein
                        if (side.out[1] < 0) != (first == 0):
                            continue
                        rows = (0, side.rows)
                    else:
                        rows = (0, side.rows)
                    for i0, j0, i1, j1, h in rectangles(side.high, *rows):
                        # (am Knie knickt das Bein: Dort braucht jede Hälfte ihren Rand)
                        cut = [e for e, edge in (("b", first == 0 and j1 == KNEE), ("t", first == KNEE and j0 == KNEE)) if len(spans) > 1 and side.rows == 12 and edge]
                        parts.setdefault(name, []).append(cube(block(faces, side, i0, j0, i1, j1, h, (image.shape[1], 64), cut), np.array(pivot, float), (image.shape[1], 64), single=True))
        if not parts:
            return None
        pick = [{"name": b["name"], "pivot": b["pivot"], **({"parent": b["parent"]} if "parent" in b else {}), **({"rotation": b["rotation"]} if "rotation" in b else {}),
                 **({"cubes": parts[b["name"]]} if b["name"] in parts else {})} for b in needed(bones, parts)]
        key = hashlib.md5(json.dumps([pick, image.shape[1]], sort_keys=True).encode()).hexdigest()
        if key not in self.known:
            name = f"geometry.kaw.relief_{len(self.known)}"
            self.known[key] = name
            self.count += sum(len(c) for c in parts.values())
            self.ctx.write("rp", f"models/entity/relief_{len(self.known) - 1}.geo.json", {"format_version": "1.12.0", "minecraft:geometry": [{"description": {
                "identifier": name, "texture_width": int(image.shape[1]), "texture_height": 64, "visible_bounds_width": 2.4, "visible_bounds_height": 3.4, "visible_bounds_offset": [0, 1.2, 0]}, "bones": pick}]})
        return self.known[key]


def needed(bones, parts) -> list:
    """Die Knochen mit Relief und alle, an denen sie hängen, in der Reihenfolge des Modells."""
    keep = set()
    for name in parts:
        while name:
            keep.add(name)
            name = bones[name].get("parent")
    return [b for b in bones.values() if b["name"] in keep]


#: Wer eine 3D-Haut trägt (die Zeichner mit SkinReliefLayer in Java)
PEOPLE = ("archer", "crossbowman", "engineer", "field_surgeon", "knight", "lancer", "captain", "man_at_arms", "shieldbearer", "spearman", "swordsman", "bandit", "bandit_archer", "bandit_captain", "pirate",
          "pirate_archer", "pirate_captain", "guild_herald", "tourney_knight", "wanderer", "archaeologist", "wandering_trader", "traveling_merchant", "villager", "dungeon_trader", "traveler", "citizen", "caravan_leader",
          "priest")
#: Stelle der ersten Schicht im Bild: Dort sind die Abzeichen der Ränge gemalt, sie liegen über allem
FIRST = {"head": (0, 0), "body": (16, 16), "right_arm": (40, 16), "left_arm": (32, 48), "right_leg": (0, 16), "left_leg": (16, 48)}
RANK, EMPTY = "controller.render.kaw.war_rank", "geometry.kaw.relief_leer"


def pictures(controller, textures) -> tuple | None:
    """(Ausdruck, [Bild je Nummer]) – oder nichts, wenn die Steuerung mehrere Bilder übereinander legt."""
    (first, *more) = controller["textures"]
    if more:
        return None
    if first.startswith("Texture."):
        return "0", [textures.get(first[8:])]
    array, expression = first[:-1].split("[", 1)
    return expression, [textures.get(x[8:]) for x in controller["arrays"]["textures"][array]]


def hooded(controller, expression, look) -> bool:
    """Trägt er mit diesem Aussehen eine Gugel?"""
    own = re.fullmatch(r"query\.property\('([\w:]+)'\)", expression)
    test = next((part["hood"] for part in controller.get("part_visibility", ()) if "hood" in part), None)
    return test is True or bool(own and test and molang.run(test, {}, {"property": lambda name: look if name == own[1] else 0, "any": lambda value, *among: value in among}))


def run(ctx) -> None:
    if keep := os.environ.get("KAW_RELIEF_ROH"):                                             # (zur Fehlersuche: das Ressourcenpaket, wie es an dieser Stelle des Baus aussieht)
        for part in ("entity", "render_controllers", "models/entity"):
            shutil.copytree(ctx.rp / part, f"{keep}/{part}", dirs_exist_ok=True)
    skins, controllers, made, people = Skins(ctx), {}, {}, 0
    for file in sorted((ctx.rp / "render_controllers").glob("*.json")):
        controllers |= json.loads(file.read_text(encoding="utf-8"))["render_controllers"]
    if any(key.startswith("controller.render.kaw.relief.") for key in controllers):
        return ctx.report("schon im Grundpaket (allein lässt sich die 3D-Haut nicht neu bauen: Sie braucht die Wesen, wie ihre eigenen Schritte sie hinterlassen)")
    ctx.write("rp", "models/entity/relief_leer.geo.json", {"format_version": "1.12.0", "minecraft:geometry": [{"description": {
        "identifier": EMPTY, "texture_width": 64, "texture_height": 64}, "bones": [{"name": "root", "pivot": [0, 24, 0]}]}]})
    models = {}
    for name in PEOPLE:
        for file in (ctx.rp / "models/entity").glob(f"{name}*.geo.json"):
            models |= {model["description"]["identifier"]: model for model in json.loads(file.read_text(encoding="utf-8"))["minecraft:geometry"]}
    for name in PEOPLE:
        file = ctx.rp / f"entity/{name}.entity.json"
        if not file.is_file():
            continue
        client = json.loads(file.read_text(encoding="utf-8"))
        look = client["minecraft:client_entity"]["description"]
        entries, some = [], False
        for entry in look["render_controllers"]:
            key, condition = (entry, None) if isinstance(entry, str) else next(iter(entry.items()))
            controller = controllers.get(key)
            shape = (controller or {}).get("geometry", "")
            model = models.get(look["geometry"].get(shape[9:])) if shape.startswith("Geometry.") else None
            found = pictures(controller, look["textures"]) if model else None
            if not found or key != RANK and sum(outer(c) for b in model["bones"] for c in b.get("cubes", ())) < 3:
                entries.append(entry)
                continue
            bones = {b["name"]: b for b in model["bones"]}
            shapes = [picture and skins.of(picture, bones, key == RANK, hooded(controller, found[0], look)) for look, picture in enumerate(found[1])]
            if not any(shapes):
                entries.append(entry)
                continue
            some, tag = True, f"{name}_{len(entries)}"
            near = f"query.distance_from_camera < {NEAR}" + (" && !query.is_baby" if name == "villager" else "")
            both = lambda test: f"({condition}) && {test}" if condition else test  # noqa: E731,B023
            entries.append({key: both(f"!({near})")})
            if key != RANK:
                core = json.loads(json.dumps(model))
                core["description"]["identifier"] = f"geometry.kaw.{tag}_kern"
                for bone in core["bones"]:
                    bone["cubes"] = [c for c in bone.get("cubes", ()) if not outer(c)]
                    if not bone["cubes"]:
                        bone.pop("cubes")
                ctx.write("rp", f"models/entity/{tag}_kern.geo.json", {"format_version": "1.12.0", "minecraft:geometry": [core]})
                look["geometry"][f"kern{len(entries)}"] = f"geometry.kaw.{tag}_kern"
                made[f"controller.render.kaw.relief.{tag}_kern"] = {**json.loads(json.dumps(controller)), "geometry": f"Geometry.kern{len(entries)}"}
                entries.append({f"controller.render.kaw.relief.{tag}_kern": both(near)})
            names = {}
            for shape in shapes:
                names.setdefault(shape or EMPTY, f"r{(shape or EMPTY).rsplit('_', 1)[1]}")
            look["geometry"] |= {short: full for full, short in names.items()}
            own = {**json.loads(json.dumps(controller)), "geometry": f"Array.relief[{found[0]}]"}
            own.setdefault("arrays", {})["geometries"] = {"Array.relief": [f"Geometry.{names[shape or EMPTY]}" for shape in shapes]}
            made[f"controller.render.kaw.relief.{tag}"] = own
            entries.append({f"controller.render.kaw.relief.{tag}": both(near)})
        if some:
            people += 1
            look["render_controllers"] = entries
            ctx.rewrite("rp", f"entity/{name}.entity.json", client)
    ctx.write("rp", "render_controllers/relief.render_controllers.json", {"format_version": "1.10.0", "render_controllers": made})
    ctx.report(f"{people} Arten von Leuten mit 3D-Haut: {len(skins.known)} Reliefs, {skins.count} Quader")

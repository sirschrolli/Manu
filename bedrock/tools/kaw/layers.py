"""Staffelt Flächen, die sich in genau einer Ebene überdecken: gekreuzte Balken, zwei Platten übereinander, Flughäute zwischen den Fingern eines Drachen.

Liegen zwei gleich gerichtete Flächen auf den Bildpunkt genau aufeinander und sehen verschieden aus, gewinnt an jeder Stelle mal die eine, mal die andere, und
bei jeder Bewegung flimmert es – in Java ebenso. Hier rückt der spätere Quader um STEP Bildpunkte nach außen (`inflate`), der nächste um das Doppelte: Zu sehen
ist das nicht, aber die Reihenfolge steht fest. Gerechnet wird in der Ruhehaltung; Teile, die sich gegeneinander drehen, treffen sich nur dort.

Läuft am Ende des Baus (secure.py). Ergebnisse bleiben im Zwischenspeicher (KAW_CACHE/ebenen.json), sie hängen am Modell und seinem Bild.

Dasselbe gibt es zwischen zwei Modellen, die ein Wesen zugleich zeichnet: Die Zähne der Mimik und die Wand ihrer Truhe flimmerten auf der PS5 (27.12.2026). Darum kümmert sich
`between`, nach schichten.py (erst dort steht fest, was übereinander liegt). Ob etwas übrig ist, sagt tools/pruefe_flaechen.py."""
import copy
import hashlib
import json
import math
import os
import tempfile
from pathlib import Path

import numpy as np
from PIL import Image

STEP = .05
#: … und so weit rückt ein ganzes Modell vor ein anderes desselben Wesens (`between`): Truhe und Zähne, Tier und Panzer sieht man auch von weitem
APART = .1
#: So nah (Bildpunkte) gelten zwei Ebenen als eine; so viel Fläche müssen sie teilen; so verschieden müssen sie aussehen (0 bis 255)
SAME, SHARE, COLOR = .0195, .3, 14
#: Um so viel größer muss die vordere Fläche sein, damit statt ihrer die kleine nach hinten rückt
BIG = 2.5
#: Ecken einer Fläche (1: obere Grenze) in der Reihenfolge ihres Bildes: links oben, rechts oben, rechts unten, links unten
SIDES = {"north": ((0, 1, 0), (1, 1, 0), (1, 0, 0), (0, 0, 0)), "south": ((1, 1, 1), (0, 1, 1), (0, 0, 1), (1, 0, 1)), "east": ((0, 1, 1), (0, 1, 0), (0, 0, 0), (0, 0, 1)),
         "west": ((1, 1, 0), (1, 1, 1), (1, 0, 1), (1, 0, 0)), "up": ((0, 1, 1), (1, 1, 1), (1, 1, 0), (0, 1, 0)), "down": ((0, 0, 0), (1, 0, 0), (1, 0, 1), (0, 0, 1))}


def matrix(angles) -> np.ndarray:
    """Drehung einer Geometriedatei (Grad): erst x, dann y, dann z; x und z laufen dort andersherum (wie in vorschau.py)."""
    x, y, z = np.radians(np.asarray(angles, float) * (-1, 1, -1))
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    return np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])


def about(pivot, turn) -> np.ndarray:
    m = np.eye(4)
    m[:3, :3] = turn
    m[:3, 3] = np.asarray(pivot, float) - turn @ np.asarray(pivot, float)
    return m


def fields(cube: dict, mirrored: bool) -> dict:
    """Seite -> Bildfeld (u, v, Breite, Höhe)."""
    uv, (w, h, d) = cube["uv"], cube["size"]
    if isinstance(uv, dict):
        return {k: (*x["uv"], *x.get("uv_size", (w, h))) for k, x in uv.items() if isinstance(x, dict) and "uv" in x}
    u, v = uv
    out = {"east": (u, v + d, d, h), "north": (u + d, v + d, w, h), "west": (u + d + w, v + d, d, h), "south": (u + 2 * d + w, v + d, w, h), "up": (u + d, v, w, d), "down": (u + d + w, v + d, w, -d)}
    if cube.get("mirror", mirrored):
        out = {k: (a + e, b, -e, f) for k, (a, b, e, f) in out.items()}
        out["east"], out["west"] = out["west"], out["east"]
    return out


def surfaces(geometry: dict) -> tuple:
    """(Quader der Reihe nach, zu jeder Fläche: Nummer des Quaders, vier Ecken im Raum, vier Bildstellen)"""
    bones, world, cubes, owner, corners, spots = {b["name"]: b for b in geometry.get("bones", [])}, {}, [], [], [], []

    def place(name):
        if name not in world:
            b = bones[name]
            world[name] = np.eye(4)          # (gegen Kreise)
            base = place(b["parent"]) if b.get("parent") in bones else np.eye(4)
            world[name] = base @ about(b["pivot"], matrix(b["rotation"])) if any(b.get("rotation", ())) else base
        return world[name]
    for name, bone in bones.items():
        for cube in bone.get("cubes", []):
            if "uv" not in cube:
                continue
            grow, m = cube.get("inflate", bone.get("inflate", 0)), place(name)
            low = np.asarray(cube["origin"], float) - grow
            high = low + np.asarray(cube["size"], float) + 2 * grow
            if any(cube.get("rotation", ())):
                m = m @ about(cube.get("pivot", bone.get("pivot", (0, 0, 0))), matrix(cube["rotation"]))
            for side, (u, v, w, h) in fields(cube, bone.get("mirror", False)).items():
                if side in SIDES:
                    points = np.where(np.array(SIDES[side], bool), high, low)
                    owner.append(len(cubes))
                    corners.append(points @ m[:3, :3].T + m[:3, 3])
                    spots.append(((u, v), (u + w, v), (u + w, v + h), (u, v + h)))
            cubes.append(cube)
    return cubes, np.array(owner, int), np.array(corners, float).reshape(-1, 4, 3), np.array(spots, float).reshape(-1, 4, 2)


def pairs(geometry: dict, images: list) -> list:
    """Welche zwei Quader sich irgendwo in einer Ebene überdecken und dort (auf einem der Bilder) verschieden aussehen: [(früherer, späterer)]."""
    cubes, owner, corners, spots = surfaces(geometry)
    if len(cubes) < 2:
        return []
    along, down = corners[:, 1] - corners[:, 0], corners[:, 3] - corners[:, 0]
    normal = np.cross(along, down)
    size = np.linalg.norm(normal, axis=1)
    keep = size > .1
    owner, corners, spots, along, down, normal = (a[keep] for a in (owner, corners, spots, along, down, normal))
    normal = normal / size[keep][:, None]
    depth = np.einsum("ij,ij->i", normal, corners[:, 0])
    low, high = corners.min(1), corners.max(1)
    wide, found = geometry["description"]["texture_width"], set()
    order = np.lexsort((depth, *(np.round(normal, 2) + 0.0).T))
    steps = (np.arange(8) + .4637) / 8          # (nie genau auf der Grenze zweier Bildpunkte)
    for i, a in enumerate(order):
        # in der Reihung stehen Flächen derselben Richtung beieinander, nach Tiefe geordnet
        for b in order[i + 1:]:
            if depth[b] - depth[a] > SAME or normal[a] @ normal[b] < .9999:
                break
            pair = tuple(sorted((int(owner[a]), int(owner[b]))))
            if pair[0] == pair[1] or pair in found or (low[a] >= high[b] + .02).any() or (low[b] >= high[a] + .02).any():
                continue
            if np.abs((corners[b] - corners[a][0]) @ normal[a]).max() > SAME:          # nur fast gleich gerichtet: Sie schneiden sich in einer Linie, das flimmert nicht
                continue
            # Proben auf der kleineren Fläche: Wo liegt der Punkt auf der anderen, und welche Farbe haben beide dort?
            one, two = (a, b) if size[keep][a] <= size[keep][b] else (b, a)
            # (nur dort, wo die andere überhaupt hinreicht: Wo Jacke und Hose sich treffen, ist der Streifen einen halben Bildpunkt hoch)
            reach = corners[two] - corners[one][0]
            (s0, t0), (s1, t1) = (np.clip((f(reach @ along[one]) / (along[one] @ along[one]), f(reach @ down[one]) / (down[one] @ down[one])), 0, 1) for f in (np.min, np.max))
            share = size[keep][one] * (s1 - s0) * (t1 - t0)
            if share < SHARE:
                continue
            s, t = (g.ravel() for g in np.meshgrid(s0 + steps * (s1 - s0), t0 + steps * (t1 - t0)))
            points = corners[one][0] + s[:, None] * along[one] + t[:, None] * down[one]
            away = points - corners[two][0]
            s2, t2 = away @ along[two] / (along[two] @ along[two]), away @ down[two] / (down[two] @ down[two])
            inside = (s2 > 0) & (s2 < 1) & (t2 > 0) & (t2 < 1)
            if inside.mean() * share < SHARE:
                continue
            at = [(spots[face][0] + x[:, None] * (spots[face][1] - spots[face][0]) + y[:, None] * (spots[face][3] - spots[face][0]))[inside] for face, x, y in ((one, s, t), (two, s2, t2))]
            for image in images:
                looks = [image[np.clip(p[:, 1].astype(int), 0, image.shape[0] - 1), np.clip(p[:, 0].astype(int), 0, image.shape[1] - 1)].astype(int) for p in (spot * image.shape[1] / wide for spot in at)]
                # (es zählt, wie viel davon verschieden aussieht, nicht der Durchschnitt: Adern und Finger auf einer sonst gleichen Flughaut flimmern auch)
                apart = (looks[0][:, 3] > 10) & (looks[1][:, 3] > 10) & (np.abs(looks[0][:, :3] - looks[1][:, :3]).max(1) > COLOR)
                if apart.sum() / len(s) * share >= SHARE:
                    found.add(pair)
                    break
    return sorted(found)


def lift(geometry: dict, images: list, apart=True) -> dict:
    """Nummer des Quaders -> um wie viele Stufen er nach außen rückt, damit keine zwei, die sich überdecken, auf derselben liegen. `apart`: auch Quader
    verschiedener Knochen (bei Blöcken nicht: Dort sind es oft Zustände, die nie zugleich zu sehen sind)."""
    work, total = copy.deepcopy(geometry), {}
    for _ in range(5):          # gehoben trifft einer womöglich auf den nächsten
        level, step = {}, {}
        for early, late in pairs(work, images):
            if apart or home(work, early) == home(work, late):
                level.setdefault(late, set()).add(early)
        if not level:
            break
        for late, others in sorted(level.items()):
            taken = {step.get(o, 0) for o in others}
            step[late] = next(k for k in range(1, len(taken) + 2) if k not in taken)
        spread(work, step)
        for number, levels in step.items():
            total[number] = total.get(number, 0) + levels
    return total


def home(geometry: dict, number: int) -> str:
    """Der Knochen, an dem ein Quader hängt."""
    for bone in geometry.get("bones", []):
        own = sum("uv" in c for c in bone.get("cubes", []))
        if number < own:
            return bone["name"]
        number -= own
    return ""


class Memory:
    """Ergebnisse früherer Bauten."""

    def __init__(self):
        self.file = Path(os.environ.get("KAW_CACHE") or Path(tempfile.gettempdir()) / "kaw_cache") / "ebenen.json"
        self.known, self.used = {}, {}
        try:
            self.known = json.loads(self.file.read_text(encoding="utf-8"))
        except (OSError, ValueError):
            pass

    def ask(self, geometry: dict, images: list, apart=True) -> dict:
        key = hashlib.sha1(json.dumps([5, geometry, STEP, SAME, SHARE, COLOR, apart], sort_keys=True).encode() + b"".join(image.tobytes() for image in images)).hexdigest()[:20]
        if key not in self.known:
            self.known[key] = {str(k): v for k, v in lift(geometry, images, apart).items()}
        self.used[key] = self.known[key]
        return {int(k): v for k, v in self.used[key].items()}

    def save(self) -> None:
        self.file.parent.mkdir(parents=True, exist_ok=True)
        part = self.file.with_suffix(f".{os.getpid()}")
        part.write_text(json.dumps(self.known if len(self.known) < 20000 else self.used), encoding="utf-8")
        part.replace(self.file)


def spread(geometry: dict, levels: dict) -> None:
    """Rückt die Quader nach außen; `levels` wie von `lift`."""
    number = 0
    for bone in geometry.get("bones", []):
        for cube in bone.get("cubes", []):
            if "uv" not in cube:
                continue
            if number in levels:
                cube["inflate"] = round(cube.get("inflate", bone.get("inflate", 0)) + STEP * levels[number], 3)
            number += 1


#: Seite -> (Achse, obere Grenze?)
AXIS = {"east": (0, 0), "west": (0, 1), "down": (1, 0), "up": (1, 1), "north": (2, 0), "south": (2, 1)}


def shove(cube: dict, bone: dict, side: str, way: float) -> None:
    """Schiebt eine Seite eines Quaders um `way` nach innen (ist er dafür zu dünn, den ganzen Quader); sein Bild bleibt."""
    axis, high = AXIS[side]
    if not isinstance(cube["uv"], dict):          # bei der gewöhnlichen Abwicklung hinge das Bild an den Maßen
        cube["uv"] = {name: {"uv": [u, v], "uv_size": [w, h]} for name, (u, v, w, h) in fields(cube, bone.get("mirror", False)).items() if w and h}
        cube.pop("mirror", None)
    origin, size = list(cube["origin"]), list(cube["size"])
    if size[axis] > 3 * way:
        size[axis] = round(size[axis] - way, 4)
        origin[axis] = round(origin[axis] + (0 if high else way), 4)
    else:
        origin[axis] = round(origin[axis] + (-way if high else way), 4)
    cube["origin"], cube["size"] = origin, size


def between(ctx) -> tuple:
    """Staffelt, was verschiedene Modelle eines Wesens oder eines Gegenstands am Leib in einer Ebene zeichnen: die Truhe um die Mimik, Panzer, Sattel, Schein. Vorn liegt, was Java später
    zeichnet: Es rückt um APART nach außen. Ist es viel größer als das, was es verdeckt, rückt stattdessen das Kleine nach innen – eine Truhe, in der eine Mimik steckt, darf nicht
    größer sein als eine echte, und ihre Zähne darf man erst sehen, wenn sich der Deckel hebt.

    Dazu, was innerhalb eines Modells noch offen ist: Zwei Quader stoßen aneinander, und durch die Löcher des einen (Fransen, Glocke einer Qualle) sieht man die Fuge. Dort lägen Deckel und
    Boden in einer Ebene; rückt der spätere Quader um STEP nach außen, sieht man von jeder Seite, was ihr zugewandt ist.
    Gibt zurück: {Modell: Stufen nach außen}, Zahl der Quader, die nach innen rückten, Zahl der Fugen."""
    from pruefe_flaechen import Pack, Scene, Shape
    pack, scenes = Pack(ctx.out), {}
    fresh = {shape for shape, file in pack.files.items() if file not in ctx.from_base}          # (das Grundpaket ist schon gestaffelt)
    for folder, key in (("entity", "minecraft:client_entity"), ("attachables", "minecraft:attachable")):
        for _, _, found, marks in pack.creatures(folder, key, fresh):
            if not fresh.isdisjoint(layer.shape.name for layer in found):
                scenes[marks] = found
    out, inside, seams = {}, set(), {}
    for turn in range(6):          # gehoben trifft eines womöglich auf das nächste
        level, back, single = {}, {}, {}
        for found in scenes.values():
            meet = {}
            for *_, (la, fa), (lb, fb), _, _ in Scene(found).pairs(quick=True):
                meet.setdefault((lb, la), []).append((fa, fb))
            for (lb, la), hits in sorted(meet.items()):
                a, b = found[la].shape, found[lb].shape
                if la == lb:
                    for early, late in sorted((int(a.owner[fa]), int(a.owner[fb])) for fa, fb in hits):
                        single[a.name, late] = max(single.get((a.name, late), 0), single.get((a.name, early), 0) + 1 if early != late else 1)
                if a.name == b.name:
                    continue
                if a.name in pack.geometries and all(b.area(fb) > BIG * a.area(fa) for fa, fb in hits):          # (der Spieler unter einer Rüstung gehört uns nicht)
                    for fa, _ in hits:
                        back.setdefault((a.name, int(a.owner[fa])), set()).add((a.sides[fa], b.name))
                elif turn < 2:          # das ganze Modell rückt vor: So bleibt darin alles, wie es zueinander stand
                    level[b.name] = max(level.get(b.name, 0), level.get(a.name, 0) + 1)
                else:                   # danach nur noch, was dabei auf etwas anderes traf
                    single.update({(b.name, int(b.owner[fb])): 1 for _, fb in hits})
        back = {(name, number): sides for (name, number), rows in back.items() if name not in level and (sides := {side for side, front in rows if front not in level})}
        if not level and not back and not single:
            break
        # Mehr als ein paar Stufen sähe man: Der Quader wäre aufgeblasen
        single = {place: steps for place, steps in single.items() if seams.get(place, 0) + steps <= 3}
        for place, steps in single.items():
            seams[place] = seams.get(place, 0) + steps
        cubes = {name: [(bone, cube) for bone in pack.geometries[name]["bones"] for cube in bone.get("cubes", [])] for name in {*level, *(name for name, _ in (*back, *single))}}
        for name, steps in level.items():
            for bone, cube in cubes[name]:
                cube["inflate"] = round(cube.get("inflate", bone.get("inflate", 0)) + APART * steps, 3)
            out[name] = out.get(name, 0) + steps
        for (name, number), steps in single.items():
            bone, cube = cubes[name][number]
            cube["inflate"] = round(cube.get("inflate", bone.get("inflate", 0)) + STEP * steps, 3)
        for (name, number), sides in back.items():
            for side in sorted(sides):
                shove(cubes[name][number][1], cubes[name][number][0], side, APART)
            inside.add((name, number))
        scenes = {marks: found for marks, found in scenes.items() if any(layer.shape.name in cubes for layer in found)}
        fresh = {name: Shape(pack.geometries[name]) for name in cubes}
        for layer in {id(layer): layer for found in scenes.values() for layer in found}.values():
            layer.shape = fresh.get(layer.shape.name, layer.shape)
    for file in sorted({pack.files[name] for name in (*out, *(name for name, _ in (*inside, *seams)))}):
        ctx.write("rp", file.relative_to(ctx.rp).as_posix(), pack.books[file])
    return out, len(inside), len(seams)


def run(ctx) -> None:
    if (ctx.rp / "entity").is_dir():
        out, inside, seams = between(ctx)
        ctx.report(f"{len(out)} Modelle rücken vor ein anderes desselben Wesens (höchstens {max(out.values(), default=0) * APART:.1f} Bildpunkte), {inside} Quader dahinter, {seams} an offenen Fugen auseinander")
        if max(out.values(), default=0) > 4:
            ctx.warn(f"layers: {max(out, key=out.get)} rückt {max(out.values())} Stufen vor, liegt dort etwas genau aufeinander?")


def one_sheet(geometry: dict, sheet_of) -> tuple:
    """Ein Blockmodell mit mehreren Stoffen auf einem gemeinsamen Bogen: (Abschrift des Modells, Bild). `sheet_of(Name des Stoffs)`: sein Bild oder nichts."""
    work = copy.deepcopy(geometry)
    wide, high = work["description"]["texture_width"], work["description"]["texture_height"]
    faces = [(side, face) for b in work.get("bones", []) for c in b.get("cubes", []) if isinstance(c.get("uv"), dict) for side, face in c["uv"].items()]
    sheets = {name: image for name in {face.get("material_instance", side) for side, face in faces} | {"*"} if (image := sheet_of(name)) is not None}
    if not sheets or any(face.get("material_instance", side) not in sheets for side, face in faces):
        return None, None
    scale = max(max(1, image.shape[1] // wide) for image in sheets.values())
    rows, at = [], {}
    for name, image in sorted(sheets.items()):
        at[name] = high * len(rows)
        first = image[:max(1, image.shape[1] * high // wide)]          # von einem bewegten Bild die erste Reihe
        rows.append(np.asarray(Image.fromarray(first).resize((wide * scale, high * scale), Image.NEAREST)))
    for side, face in faces:
        face["uv"] = [face["uv"][0], face["uv"][1] + at[face.get("material_instance", side)]]
    return work, np.concatenate(rows)

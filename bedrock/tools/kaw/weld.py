"""Verschweißt, was sich nie bewegt. Läuft ganz am Ende des Baus über alle Wesen und Rüstungen (common.finish), wenn jedes Modell und jede Bewegung steht.

Ein Gerät rechnet für jedes Wesen je Bild die Lage jedes einzelnen Knochens aus und schickt sie dem Grafikchip, auch wenn er sich nie rührt: Ärmel, Kragen,
Hutkrempe, jede Hornspitze für sich. Unsere Wesen hatten so doppelt bis viermal so viele Knochen wie die von Minecraft.

1. Gestalten: Ein Dorfbewohner trug alle Hüte bei sich, und dreizehn Regeln (`part_visibility`) fragten je Bild, welcher davon zu sehen ist. Hängen die Regeln
   nur an etwas mit wenigen festen Werten (Aussehen, Jungtier, gezähmt, geschoren), bekommt jede Gestalt ihr eigenes Modell, und eine Zahl wählt es aus.
2. Starre Knochen: Wen keine Bewegung, keine Regel und kein Script anfasst, der geht in seinem Elternknochen auf; seine Quader bleiben, wo sie sind.

Zu sehen ist davon nichts. Jedes neue Modell wird an zufälligen Haltungen Ecke für Ecke gegen das alte geprüft; liegt eine mehr als `CLOSE` daneben, bleibt das
alte. Dateien aus dem Grundpaket sind schon verschweißt."""
import copy
import itertools
import json
import random
import re
from collections import defaultdict

import numpy as np

from . import molang
from .attach import file_angles, file_turn

#: So weit darf eine Ecke höchstens wandern (Sechzehntel eines Blocks), und so viele Gestalten sind erlaubt
CLOSE, MOST = 0.01, 160
#: Knochen, die das Spiel selbst anspricht (Gehaltenes, Kopf, Leine, Rüstung am Leib)
ENGINE = {"root", "head", "hat", "helmet", "body", "waist", "cape", "jacket", "rightarm", "leftarm", "rightleg", "leftleg", "rightitem", "leftitem", "item", "held_item", "lead", "leash",
          "saddle", "rightsleeve", "leftsleeve", "rightpants", "leftpants", "belt", "rightsock", "leftsock", "helmetarmoroffset", "bodyarmoroffset", "leg0", "leg1", "leg2", "leg3"}
#: Mojangs eigene Bewegungen, die wir an Rüstungen und Schwingen benutzen, und welche Knochen sie anfassen (über die aus `ENGINE` hinaus)
THEIRS = {"animation.armor.": set(), "animation.elytra.": {"left_wing", "right_wing"}, "controller.animation.elytra.": set()}
#: … und ihre Zeichensteuerungen, die keinen Knochen beim Namen nennen
PLAINLY = {"controller.render.armor", "controller.render.item_default"}
#: Was ein Knochen an sich haben darf, ohne dass er mehr ist als ein Halter für Quader
PLAIN = {"name", "parent", "pivot", "rotation", "cubes", "mirror", "inflate"}
SWITCHES = {"is_baby", "is_tamed", "is_chested", "is_saddled", "is_sheared"}
LOOK = re.compile(r"query\.property\('(kingdomsatwar:\w+)'\)")
ATOM = re.compile(r"query\.property\('kingdomsatwar:\w+'\)|query\.(?!any\b)\w+|variable\.\w+|temp\.\w+|[cqvt]\.\w+|context\.\w+")


# ----------------------------------------------------------------------------------------------------------------------------------------------- Drehen

def move(m, x):
    return m[:3, :3] @ x + m[:3, 3]


def turned(pivot, rotation, shift=(0, 0, 0)) -> np.ndarray:
    m = np.eye(4)
    m[:3, :3] = file_turn(*rotation)[:3, :3]
    p = np.array(pivot, float)
    m[:3, 3] = p + shift - m[:3, :3] @ p
    return m


def corners(cube, bone) -> np.ndarray:
    """Die acht Ecken eines Quaders am unbewegten Knochen."""
    g = cube.get("inflate", bone.get("inflate", 0))
    lo = np.array(cube["origin"], float)
    ends = (lo - g, lo + np.array(cube["size"], float) + g)
    box = np.array([[*(ends[k[i]][i] for i in range(3)), 1] for k in itertools.product((0, 1), repeat=3)])
    if any(cube.get("rotation", ())):
        box = (turned(cube.get("pivot", (0, 0, 0)), cube["rotation"]) @ box.T).T
    return box


def posed(geometry, pose) -> list:
    """Ecken aller Quader in einer Haltung ({knochen: (Drehung, Versatz, Größe)}), je Quader mit seinem Bildausschnitt."""
    bones, places, out = {b["name"]: b for b in geometry["bones"]}, {}, []

    def place(name):
        if name not in places:
            b = bones[name]
            r, p, s = pose.get(name.lower(), ((0, 0, 0), (0, 0, 0), 1))
            m = turned(b.get("pivot", (0, 0, 0)), np.array(b.get("rotation", (0, 0, 0)), float) + r)
            pivot = np.array(b.get("pivot", (0, 0, 0)), float)
            m[:3, :3] *= s
            m[:3, 3] = pivot + p - m[:3, :3] @ pivot
            places[name] = (place(b["parent"]) if b.get("parent") in bones else np.eye(4)) @ m
        return places[name]
    for name, b in bones.items():
        for cube in b.get("cubes", []):
            out.append((json.dumps([cube["uv"], cube["size"], cube.get("mirror", b.get("mirror", False))], sort_keys=True), (place(name) @ corners(cube, b).T).T[:, :3]))
    return out


def same(old, new, moving) -> bool:
    """Stehen in zufälligen Haltungen alle Quader dort, wo sie waren? `moving`: Knochen, die sich bewegen dürfen."""
    chance = random.Random(4)
    for _ in range(2):
        pose = {n: ([chance.uniform(-70, 70) for _ in range(3)], [chance.uniform(-4, 4) for _ in range(3)], chance.choice((1, 1, 1.3))) for n in sorted(moving)}
        a, b = (sorted(posed(g, pose), key=lambda row: (row[0], *np.round(row[1].mean(0), 1))) for g in (old, new))
        if [r[0] for r in a] != [r[0] for r in b]:
            return False
        # gleiche Bildausschnitte (spiegelgleiche Hörner) können die Plätze tauschen: innerhalb eines Ausschnitts zählt der nächste
        for _, group in itertools.groupby(zip(a, b), key=lambda pair: pair[0][0]):
            ones, twos = zip(*((x[1], y[1]) for x, y in group))
            left = list(twos)
            for box in ones:
                far = [np.abs(box - other).max() for other in left]
                i = int(np.argmin(far))
                if far[i] > CLOSE * (1.3 if len(moving) else 1):
                    return False
                left.pop(i)
    return True


# -------------------------------------------------------------------------------------------------------------------------------------------- Schweißen

def absorb(bone, into) -> None:
    """Hängt die Quader eines starren Knochens an seinen Elternknochen, dorthin, wo sie waren."""
    whole = turned(bone.get("pivot", (0, 0, 0)), bone.get("rotation", (0, 0, 0)))
    spins = any(bone.get("rotation", ()))
    for cube in bone.get("cubes", []):
        cube = dict(cube)
        for key in ("inflate", "mirror"):
            if key in bone:
                cube.setdefault(key, bone[key])
            elif key in into:
                cube.setdefault(key, 0 if key == "inflate" else False)
        if spins:
            own = turned(cube.get("pivot", (0, 0, 0)), cube["rotation"]) if any(cube.get("rotation", ())) else np.eye(4)
            m = whole @ own
            middle = np.array(cube["origin"], float) + np.array(cube["size"], float) / 2
            at = move(m, middle)
            cube["origin"] = [round(float(v), 4) for v in np.array(cube["origin"], float) + at - middle]
            cube["pivot"] = [round(float(v), 4) for v in at]
            cube["rotation"] = [round(float(v), 4) for v in file_angles(m)]
        into.setdefault("cubes", []).append(cube)


def weld(geometry, busy) -> tuple:
    """(Modell ohne starre Knochen, wie viele weg sind). `busy(name)`: Den fasst jemand an."""
    new = copy.deepcopy(geometry)
    gone = 0
    while True:
        bones = {b["name"]: b for b in new["bones"]}
        children = defaultdict(list)
        for b in new["bones"]:
            children[b.get("parent")].append(b)
        for b in reversed(new["bones"]):
            into = bones.get(b.get("parent"))
            if into is None or set(b) - PLAIN or busy(b["name"].lower()):
                continue
            below = children[b["name"]]
            if below and any(b.get("rotation", ())):                 # seine Drehung trügen die Kinder nicht mit
                continue
            absorb(b, into)
            for child in below:
                child["parent"] = into["name"]
            new["bones"].remove(b)
            gone += 1
            break
        else:
            return new, gone


# ------------------------------------------------------------------------------------------------------------------------------------------ Das Paket

class Pack:
    def __init__(self, ctx):
        self.ctx, self.files, self.changed = ctx, {}, set()
        rp = ctx.rp
        self.animations, self.controllers, self.renders, self.models = ({} for _ in range(4))
        for folder, key, into in (("animations", "animations", self.animations), ("animation_controllers", "animation_controllers", self.controllers),
                                  ("render_controllers", "render_controllers", self.renders)):
            for f in sorted((rp / folder).rglob("*.json")) if (rp / folder).is_dir() else ():
                for name, value in self.read(f).get(key, {}).items():
                    into[name] = (f, value)
        for f in sorted((rp / "models").rglob("*.json")) if (rp / "models").is_dir() else ():
            for geometry in self.read(f).get("minecraft:geometry", []):
                self.models[geometry["description"]["identifier"]] = (f, geometry)
        self.entities, self.worn = {}, defaultdict(list)              # (Rüstung, Kleider, Gehaltenes: Modell -> wer es zeichnet)
        for f in sorted((rp / "entity").glob("*.json")) if (rp / "entity").is_dir() else ():
            d = self.read(f)["minecraft:client_entity"]["description"]
            self.entities[d["identifier"]] = (f, d)
        for f in sorted((rp / "attachables").rglob("*.json")) if (rp / "attachables").is_dir() else ():
            d = json.loads(f.read_text(encoding="utf-8"))["minecraft:attachable"]["description"]
            for shape in d.get("geometry", {}).values():
                self.worn[shape].append(d)
        self.users, self.drawers = defaultdict(list), defaultdict(list)
        for id_, (_, d) in self.entities.items():
            for shape in d.get("geometry", {}).values():
                self.users[shape].append(id_)
            for r in d.get("render_controllers", []):
                self.drawers[r if isinstance(r, str) else next(iter(r))].append(id_)
        # Was nur ein Script abspielt (playAnimation), steht bei keinem Wesen: Diese Knochen bleiben überall
        named = {a for _, d in self.entities.values() for a in d.get("animations", {}).values()}
        self.played = {b.lower() for a, (_, value) in self.animations.items() if a not in named for b in value.get("bones", {})}
        self.ranges, self.looks = {}, {}

    def read(self, f):
        if f not in self.files:
            self.files[f] = json.loads(f.read_text(encoding="utf-8"))
        return self.files[f]

    def save(self):
        for f in sorted(self.changed):
            self.ctx.write("rp", f.relative_to(self.ctx.rp).as_posix(), self.files[f])

    def values(self, id_, name):
        """Die Werte einer Eigenschaft, die der Server kennt (Zahl von … bis …, ja/nein), sonst nichts."""
        if id_ not in self.ranges:
            self.ranges[id_] = {}
            for f in (self.ctx.bp / "entities").rglob("*.json"):
                d = json.loads(f.read_text(encoding="utf-8")).get("minecraft:entity", {}).get("description", {})
                self.ranges[d.get("identifier")] = d.get("properties", {})
        p = self.ranges[id_].get(name, {})
        if p.get("type") == "bool":
            return [0, 1]
        if p.get("type") == "int" and p["range"][0] == 0:
            return list(range(p["range"][1] + 1))
        return None

    def bearers(self, shape) -> list:
        return [self.entities[id_][1] for id_ in self.users[shape]] + self.worn.get(shape, [])

    def moved(self, shape) -> set | None:
        """Alle Knochen, die eine Bewegung an einem der Träger dieses Modells anfasst; nichts, wenn eine davon nicht von uns ist."""
        out = set()
        for d in self.bearers(shape):
            for a in d.get("animations", {}).values():
                theirs = next((bones for start, bones in THEIRS.items() if a.startswith(start)), None)
                if a in self.animations:
                    out |= {b.lower() for b in self.animations[a][1].get("bones", {})}
                elif theirs is not None:
                    out |= theirs
                elif a not in self.controllers:
                    return None
        return out

    def busy(self, shape, moved):
        """Wen jemand anfasst: Bewegungen, das Spiel, Scripts, Zeichenregeln, Formeln, die einen Knochen beim Namen nennen."""
        patterns, words = [], ""
        for d in self.bearers(shape):
            for entry in d.get("render_controllers", []):
                name = entry if isinstance(entry, str) else next(iter(entry))
                if name in PLAINLY:
                    continue
                if name not in self.renders:
                    return None
                for part in ("part_visibility", "materials"):
                    patterns += [p.lower() for rule in self.renders[name][1].get(part, []) for p in rule if p != "*"]
            words += json.dumps([d.get("scripts", {}), d.get("locators", {}), d.get("particle_effects", {})])
            for a in d.get("animations", {}).values():
                text = json.dumps((self.animations.get(a) or self.controllers.get(a) or ("", ""))[1])
                words += " ".join(re.findall(r"'[^']*'|\"locator\": \"[^\"]*\"", text))
        told = {w.lower() for w in re.findall(r"['\"]([\w.]+)['\"]", words)}
        rules = [re.compile(re.escape(p).replace(r"\*", ".*")) for p in set(patterns)]
        fixed = moved | ENGINE | self.played | told
        return lambda name: name in fixed or any(r.fullmatch(name) for r in rules)


# ------------------------------------------------------------------------------------------------------------------------------------------ Gestalten

def asks(controller) -> list:
    return [(pattern, when) for rule in controller.get("part_visibility", []) for pattern, when in rule.items()]


def true(when, state) -> bool:
    if isinstance(when, (bool, int, float)):
        return bool(when)
    queries = {"property": lambda name: state.get(f"query.property('{name}')", 0), "any": lambda x, *rest: float(x in rest)}
    queries |= {k.removeprefix("query."): v for k, v in state.items() if k.startswith("query.") and "(" not in k}
    return bool(molang.run(when, {k.removeprefix("variable."): v for k, v in state.items() if k.startswith("variable.")}, queries))


def hidden(geometry, rules) -> set | None:
    """Welche Knochen diese Regeln ausblenden ([(Muster, sichtbar)]); nichts, wenn ein sichtbarer an einem ausgeblendeten hängt (was dann gilt, sagt niemand)."""
    out, bones = set(), {b["name"]: b for b in geometry["bones"]}
    for name in bones:
        shown = True
        for pattern, on in rules:
            if re.fullmatch(re.escape(pattern.lower()).replace(r"\*", ".*"), name.lower()):
                shown = on
        if not shown:
            out.add(name)
    for name, b in bones.items():
        if name not in out and b.get("cubes"):
            parent = b.get("parent")
            while parent in bones:
                if parent in out and bones[parent].get("cubes"):
                    return None
                parent = bones[parent].get("parent")
    return out


def shapes(pack) -> tuple:
    """Ersetzt Zeichenregeln durch je ein Modell je Gestalt; gibt (Steuerungen, Regeln, Modelle) zurück."""
    done = rules_gone = made = 0
    for name, (file, controller) in sorted(pack.renders.items()):
        rules, users = asks(controller), pack.drawers.get(name, [])
        plain = re.fullmatch(r"(?i)geometry\.(\w+)", str(controller.get("geometry", "")))
        if not rules or not users or not plain or file in pack.ctx.from_base:
            continue
        key = plain.group(1)
        atoms = sorted({a for _, when in rules if isinstance(when, str) for a in ATOM.findall(when)})
        spans = []
        for a in atoms:
            if asked := LOOK.fullmatch(a):
                found = [pack.values(id_, asked.group(1)) for id_ in users]
                spans.append(max(found, key=len) if all(found) else None)
            elif a.removeprefix("query.") in SWITCHES:
                spans.append([0, 1])
            elif a == "variable.look":                              # beim Erscheinen gewürfelt; so viele Bilder, so viele Werte
                lists = [v for t in [controller.get("arrays", {}).get("textures", {})] for v in t.values()]
                spans.append(list(range(len(lists[0]))) if len(lists) == 1 and "[variable.look]" in json.dumps(controller.get("textures")) else None)
            else:
                spans.append(None)
        if not all(spans) or not atoms or np.prod([len(s) for s in spans]) > MOST:
            continue
        # die Zahl mit den meisten Werten zuerst, dann ist sie der Zähler, und die Schalter springen um ganze Reihen
        order = sorted(range(len(atoms)), key=lambda i: -len(spans[i]))
        atoms, spans = [atoms[i] for i in order], [spans[i] for i in order]
        states = [dict(zip(reversed(atoms), values)) for values in itertools.product(*reversed(spans))]
        try:
            seen = [tuple(true(when, state) for _, when in rules) for state in states]
        except (molang.MolangError, TypeError, ValueError):
            continue
        kinds = list(dict.fromkeys(seen))
        models, fits = {}, True
        for id_ in users:
            shape = next((v for k, v in pack.entities[id_][1]["geometry"].items() if k.lower() == key.lower()), None)
            moved = pack.moved(shape) if shape in pack.models else None
            if moved is None or shape in pack.worn or pack.models[shape][0] in pack.ctx.from_base:
                fits = False
                break
            for n, kind in enumerate(kinds):
                old = pack.models[shape][1]
                away = hidden(old, [(p, on) for (p, _), on in zip(rules, kind)])
                if away is None or not any(b.get("cubes") for b in old["bones"] if b["name"] not in away):
                    fits = False
                    break
                models[shape, n] = (away, moved)
            if not fits:
                break
        if not fits:
            continue
        done += 1
        for (shape, n), (away, moved) in models.items():
            file_, old = pack.models[shape]
            id_ = pack.looks.setdefault((shape, frozenset(away)), f"{shape}.g{sum(k[0] == shape for k in pack.looks)}")
            for user in users:                                       # die Namen im Wesen gehören zu dieser Regel-Liste, die Modelle teilen sich alle
                d = pack.entities[user][1]
                if shape == next(v for k, v in d["geometry"].items() if k.lower() == key.lower()):
                    d["geometry"][f"g{done}_{n}"] = id_
                    pack.users[id_].append(user)
                    pack.changed.add(pack.entities[user][0])
            if id_ in pack.models:
                continue
            new = copy.deepcopy(old)
            new["description"]["identifier"] = id_
            for bone in new["bones"]:
                if bone["name"] in away:
                    bone.pop("cubes", None)
            pack.files[file_]["minecraft:geometry"].append(new)
            pack.models[id_] = (file_, new)
            pack.changed.add(file_)
            made += 1
        step, index = 1, []
        for a, span in zip(atoms, spans):
            index.append(a if step == 1 else f"{a} * {step}")
            step *= len(span)
        controller.setdefault("arrays", {})["geometries"] = {"Array.shape": [f"Geometry.g{done}_{kinds.index(k)}" for k in seen]}
        controller["geometry"] = f"Array.shape[{' + '.join(index)}]"
        del controller["part_visibility"]
        pack.changed.add(file)
        rules_gone += len(rules)
    return done, rules_gone, made


def run(ctx) -> None:
    pack = Pack(ctx)
    if not pack.entities:
        return
    drawn, rules, made = shapes(pack)
    before = after = kept = 0
    for shape, (file, old) in sorted(pack.models.items()):
        if file in ctx.from_base or not pack.bearers(shape):
            continue
        before += len(old["bones"])
        moved = pack.moved(shape)
        busy = pack.busy(shape, moved) if moved is not None else None
        new, gone = weld(old, busy) if busy else (old, 0)
        if gone and not same(old, new, {b["name"].lower() for b in new["bones"]} & (moved | {"head", "body"})):
            kept, gone = kept + 1, 0
        if gone:
            old["bones"] = new["bones"]
            pack.changed.add(file)
        after += len(old["bones"])
    pack.save()
    ctx.report(f"{drawn} Zeichenregeln-Listen ({rules} Regeln) durch {made} Modelle je Gestalt ersetzt, {before - after} von {before} Knochen verschweißt"
               + (f", {kept} Modelle ließen sich nicht verschweißen" if kept else ""))

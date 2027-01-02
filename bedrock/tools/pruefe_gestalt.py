"""Stehen die Wesen richtig da? Rechnet im fertigen Paket jede Bewegung aus, wie das Gerät es tut, und misst, was am 27.12.2026 niemand gemessen hatte.

    pruefe_gestalt.py PAKET [--nur fire_dragon,horse] [--alle]

1. Kopf: Bedrock vererbt eine ungleiche Größe an alles, was an einem Knochen hängt. Staucht eine Bewegung Hals oder Leib, sitzt darauf ein plattgedrückter Kopf (junge Drachen).
2. Junge: Sie stehen auf demselben Boden wie die Großen und sind kleiner als sie (der Geistling war doppelt so groß und steckte in der Erde, Fohlen standen mit den Hufen darin).
3. Haltungen am Boden (sitzen, knien, liegen): Nichts steckt tief im Boden, niemand schwebt (der Schwanz sitzender Drachen, Kniende ohne Beine).
Endet mit 1, wenn etwas nicht stimmt; `--alle` nennt auch die Maße, an denen nichts auszusetzen ist."""
import argparse
import json
import re
import sys
from functools import cached_property, lru_cache
from pathlib import Path

import numpy as np

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from kaw import molang  # noqa: E402
from vorschau import matrix  # noqa: E402

#: So viel länger als breit darf ein Kopf durch das werden, woran er hängt; so tief darf etwas im Boden stecken, so hoch darüber enden, was am Boden sitzt (Bildpunkte)
SQUASHED, DEEP, HIGH = 1.15, 6, 2.5
#: Haltungen am Boden – alles andere (Fliegen, Klettern, Eingraben) darf sein, wo es will
GROUNDED = re.compile(r"sit|sitting|kneel|lie|lie_down|lie_on_back|sleeping|yielded|rest")
#: Größe der Jungen, die nicht unser Paket festlegt, sondern das Spiel (die übrigen: halb so groß); der Nautilus wird vom Spiel nicht verkleinert
YOUNG = {"cat": 0.4, "panda": 0.4, "hare": 0.4, "camel": 0.45, "sniffer": 0.45, "armadillo": 0.6, "dolphin": 0.65, "turtle": 0.16, "happy_ghast": 0.2375, "nautilus": 1.0}
#: Bewegungen, in denen es sich verzerren darf: Sterben, Verschwinden, der Ruck der Leerenwesen nach einem Sprung durch den Raum (in Java ebenso)
DISSOLVES = re.compile(r"death|state_dying|w_weg|since_blink")


class Parser(molang.Parser):
    """Dazu, was Zeichensteuerungen und Bewegungen brauchen: Listen, Namen von Modellen, `this`."""

    def unary(self):
        value, kind = self.t[self.i] if self.i < len(self.t) else ("", "")
        head = value.partition(".")[0] if kind == "name" else ""
        if value in ("this", "true", "false") and kind == "name":
            self.i += 1
            return lambda v, q: q["this"] if value == "this" else float(value == "true")
        if head in ("geometry", "texture", "material"):
            self.i += 1
            return lambda v, q: value
        if head == "array":
            self.i += 1
            self.take("(")
            inner = self.choice()
            self.take(")")
            return lambda v, q: q["arrays"][value][int(inner(v, q)) % len(q["arrays"][value])]
        return super().unary()


compiled = lru_cache(maxsize=None)(lambda text: Parser(text.replace("[", "(").replace("]", ")").replace("->", ".")).whole())


class Known(dict):
    """Was niemand gesetzt hat, ist 0."""

    def __contains__(self, key):
        return True

    def __bool__(self):
        return True

    def __missing__(self, key):
        return 0.0


def value(expression, v, q):
    if not isinstance(expression, str):
        return float(expression)
    try:
        return compiled(expression)(v, q)
    except ZeroDivisionError:
        return 0.0


def at_time(channel, t, v, q, before):
    """Wert eines Kanals ([x, y, z] oder Schlüsselbilder) zur Zeit `t`; `before`: was davor schon galt (Molang: this)."""
    def three(entry, ahead=False):
        """`ahead`: der Wert, auf den es zuläuft – ein Schlüsselbild kann davor und danach verschiedene haben („pre“, „post“)."""
        if isinstance(entry, dict):
            entry = entry.get("pre", entry.get("post")) if ahead else entry.get("post", entry.get("pre"))
        out = []
        for i, x in enumerate(entry if isinstance(entry, list) else [entry] * 3):
            q["this"] = float(before[i])
            out.append(value(x, v, q))
        return np.array(out)
    if not isinstance(channel, dict) or "post" in channel or "pre" in channel:
        return three(channel)
    keys = sorted((float(k), x) for k, x in channel.items())
    after = next((i for i, (k, _) in enumerate(keys) if k >= t), None)
    if after is None or after == 0:
        return three(keys[-1 if after is None else 0][1])
    (a, x), (b, y) = keys[after - 1], keys[after]
    if t >= b:
        return three(y)
    return three(x) + (three(y, True) - three(x)) * (t - a) / (b - a)


class Pack:
    def __init__(self, folder):
        self.rp, self.bp, self.known = Path(folder) / "rp", Path(folder) / "bp", {}

    def corners(self, model):
        """Knochen -> alle Ecken seiner Quader in Ruhe (nichts, wenn er keine hat)."""
        key = model["description"]["identifier"]
        if key not in self.known:
            self.known[key] = {}
            for b in model["bones"]:
                boxes = []
                for c in b.get("cubes", []):
                    grow = c.get("inflate", b.get("inflate", 0))
                    ends = [[x - grow, x + w + grow] for x, w in zip(c["origin"], c["size"])]
                    box = np.array([[ends[a][k >> a & 1] for a in range(3)] for k in range(8)], float)
                    if "rotation" in c:
                        pivot = np.array(c.get("pivot", b.get("pivot", [0, 0, 0])), float)
                        box = (box - pivot) @ matrix(c["rotation"]).T + pivot
                    boxes.append(box)
                self.known[key][b["name"].lower()] = np.concatenate(boxes) if boxes else None
        return self.known[key]

    def all(self, pattern, key):
        return {k: x for f in sorted(self.rp.glob(pattern)) for k, x in json.loads(f.read_text(encoding="utf-8")).get(key, {}).items()}

    @cached_property
    def models(self):
        return {g["description"]["identifier"]: g for f in sorted(self.rp.glob("models/entity/**/*.json")) for g in json.loads(f.read_text(encoding="utf-8")).get("minecraft:geometry", [])}

    @cached_property
    def moves(self):
        return self.all("animations/**/*.json", "animations")

    @cached_property
    def renders(self):
        return self.all("render_controllers/**/*.json", "render_controllers")


class Creature:
    """Ein Wesen in einer Lage: `queries` sind Werte für query.…, `properties` seine Eigenschaften."""

    def __init__(self, pack, name, properties=(), **queries):
        self.pack, self.name = pack, name
        self.look = json.loads((pack.rp / f"entity/{name}.entity.json").read_text(encoding="utf-8"))["minecraft:client_entity"]["description"]
        self.moves = {k: pack.moves[a] for k, a in self.look.get("animations", {}).items() if a in pack.moves}
        given = dict(properties)
        self.q = Known({"property": lambda n: given.get(n, 0), "any": lambda x, *rest: float(x in rest), "is_on_ground": 1, "is_alive": 1, "model_scale": 1, "health": 20, "max_health": 20,
                        "delta_time": 0.05, "distance_from_camera": 4, "life_time": 1.0, **queries})
        for function in ("position", "position_delta", "armor_texture_slot", "equipped_item_any_tag", "is_item_name_any", "get_equipped_item_name", "is_item_equipped", "has_any_family", "bone_aabb"):
            self.q[function] = lambda *_: 0.0
        self.v = Known()
        scripts = self.look.get("scripts", {})
        for line in [*scripts.get("initialize", []), *scripts.get("pre_animation", []) * 8]:
            for part in (p.strip() for p in line.split(";") if "{" not in line):          # (Blöcke würfeln nur die Gestalt aus)
                if found := re.match(r"(?:variable|v|temp|t)\.(\w+)\s*=(?!=)\s*", part):
                    self.v[found[1].lower()] = value(part[found.end():], self.v, self.q)

    def weight(self, name):
        return next((value(w, self.v, self.q) for e in self.look.get("scripts", {}).get("animate", []) if isinstance(e, dict) for k, w in e.items() if k == name), None)

    def shape(self):
        """Das Modell, das die erste Zeichensteuerung jetzt zeigt, und welche Knochen sie verbirgt."""
        first = next(iter(self.look.get("render_controllers", [])), None)
        rule = self.pack.renders.get(first if isinstance(first, str) else next(iter(first or {}), None))
        if not rule:
            return None, set()
        self.q["arrays"] = {k.lower(): [x.lower() for x in names] for kind in rule.get("arrays", {}).values() for k, names in kind.items()}
        chosen = value(rule["geometry"], self.v, self.q)
        chosen = value(chosen, self.v, self.q) if str(chosen).startswith("array.") else chosen
        model = self.pack.models.get(next((g for k, g in self.look["geometry"].items() if f"geometry.{k}".lower() == chosen), None))
        shown = {}
        for pattern, when in ((p, w) for part in rule.get("part_visibility", []) for p, w in part.items()):
            for bone in model["bones"] if model else ():
                if re.fullmatch(re.escape(pattern).replace(r"\*", ".*"), bone["name"], re.I):
                    shown[bone["name"]] = bool(value(when, self.v, self.q))
        return model, {k for k, yes in shown.items() if not yes}

    def pose(self, played):
        """Mehrere (Bewegung, Zeit) zusammengezählt: Winkel und Wege als Summe, Größen als Produkt."""
        out = {}
        for move, t in played:
            for bone, channels in move.get("bones", {}).items():
                r, p, s = out.get(bone.lower(), (np.zeros(3), np.zeros(3), np.ones(3)))
                r = r + at_time(channels["rotation"], t, self.v, self.q, r) if "rotation" in channels else r
                p = p + at_time(channels["position"], t, self.v, self.q, p) if "position" in channels else p
                s = s * at_time(channels["scale"], t, self.v, self.q, s) if "scale" in channels else s
                out[bone.lower()] = (r, p, s)
        return out

    def size(self):
        return value(self.look.get("scripts", {}).get("scale", 1), self.v, self.q) * self.q["model_scale"]

    def measure(self, played):
        """(Stauchung des Kopfs, tiefster Punkt samt Knochen, höchster Punkt) in Bildpunkten der Welt."""
        model, hidden = self.shape()
        if not model:
            return None
        pose, world, bones, corners, squashed = self.pose(played), {}, {b["name"].lower(): b for b in model["bones"]}, {}, 1.0

        def place(name):
            if name not in world:
                b, (r, p, s) = bones[name], pose.get(name, (np.zeros(3), np.zeros(3), np.ones(3)))
                base, pivot, m = place(str(b.get("parent", "")).lower()) if str(b.get("parent", "")).lower() in bones else np.eye(4), np.array(b.get("pivot", [0, 0, 0]), float), np.eye(4)
                m[:3, :3] = matrix(np.array(b.get("rotation", [0, 0, 0]), float) + r) * s
                m[:3, 3] = pivot + p - m[:3, :3] @ pivot
                world[name] = base @ m
            return world[name]
        for name, b in bones.items():
            m, points = place(name), self.pack.corners(model)[name] if b["name"] not in hidden else None
            if points is not None:
                points = points @ m[:3, :3].T + m[:3, 3]
                if np.ptp(points, 0).max() > 0.05:                          # (auf nichts geschrumpft heißt verborgen)
                    corners[b["name"]] = points[:, 1] * self.size()
            parent = str(b.get("parent", "")).lower()
            if name in ("head", "head_parts") and parent in bones and b["name"] in corners:
                stretch = np.linalg.svd(world[parent][:3, :3], compute_uv=False)
                squashed = max(squashed, stretch[0] / max(stretch[2], 1e-6))
        if not corners:
            return None
        deepest = min(corners, key=lambda n: corners[n].min())
        return squashed, float(corners[deepest].min()), deepest, float(max(c.max() for c in corners.values()))


def moments(move, most=9):
    """Ein paar Zeitpunkte, über die ganze Bewegung verteilt."""
    length = move.get("animation_length") or 0
    return [length * i / (most - 1) for i in range(most)] if length else [0.0]


def faults(pack, name, told=None):
    """Alles, was an einem Wesen nicht stimmt, als Sätze. `told` sammelt die Maße."""
    out, told = [], told if told is not None else []
    grown = Creature(pack, name)
    idle, model = grown.moves.get("idle", {}), grown.shape()[0]
    if not model:
        return out
    parents, above = {b["name"].lower(): str(b.get("parent", "")).lower() for b in model["bones"]}, set()
    for part in ("head", "head_parts"):
        while part := parents.get(part):
            above.add(part)
    bent = {k: m for k, m in grown.moves.items() if not DISSOLVES.search(k) and any("scale" in c and bone.lower() in above for bone, c in m.get("bones", {}).items())}
    file = pack.bp / f"entities/{name}.json"
    groups = json.loads(file.read_text(encoding="utf-8"))["minecraft:entity"].get("component_groups", {}) if file.exists() else {}
    own = [g.get("minecraft:scale", {}).get("value") for g in groups.values() if "minecraft:is_baby" in g]
    uses = "is_baby" in json.dumps([grown.look, [pack.renders.get(r if isinstance(r, str) else next(iter(r))) for r in grown.look.get("render_controllers", [])]])
    has_young, low = bool(own or uses or name in YOUNG), {k: m for k, m in grown.moves.items() if GROUNDED.fullmatch(k) and grown.weight(k) is not None}
    if not (bent or has_young or low):
        return out
    still = grown.measure([(idle, 0.0)])
    if still is None:
        return out
    # 1. Kopf
    for key, move in bent.items():
        # (die Gestalt der jungen Drachen richtet sich nach der Größe: so klein, wie sie schlüpfen)
        owner = Creature(pack, name, model_scale=0.28) if key == "young" else grown
        worst = max((m[0] for t in moments(move) if (m := owner.measure([(move, t)]))), default=1.0)
        told.append(f"{name}: Kopf bei {key} {worst:.2f}")
        if worst > SQUASHED:
            out.append(f"{name}: In der Bewegung „{key}“ ist der Kopf um das {worst:.2f}-fache verzerrt (sein Hals oder Leib hat eine ungleiche Größe)")
    # 2. Junge
    if has_young:
        scale = next((x for x in own if x), YOUNG.get(name, 0.5))
        young = Creature(pack, name, is_baby=1, model_scale=scale)
        small = young.measure([(idle, 0.0)] + ([(young.moves["baby"], 0.0)] if "baby" in young.moves else []))
        told.append(f"{name}: Junges {small[1]:.1f} bis {small[3]:.1f}, groß {still[1]:.1f} bis {still[3]:.1f}")
        if small[3] - small[1] > 0.8 * (still[3] - still[1]):
            out.append(f"{name}: Das Junge ist {small[3] - small[1]:.0f} Bildpunkte hoch, das Große {still[3] - still[1]:.0f}")
        # (es liegt so weit unter oder über seinem Ort wie das Große, nur im Verhältnis kleiner – gilt auch für alles, was schwebt oder schwimmt)
        away = small[1] - still[1] * (small[3] - small[1]) / max(still[3] - still[1], 1e-6)
        if abs(away) > 0.8:
            out.append(f"{name}: Das Junge steht {abs(away):.1f} Bildpunkte zu {'tief' if away < 0 else 'hoch'} ({small[2]})")
    # 3. Haltungen am Boden
    whole = "fly" in grown.moves                                              # (bei Drachen ist jede Haltung vollständig, bei allen anderen ein Unterschied zum Stehen)
    for key, move in low.items() if abs(still[1]) <= 3 else ():
        found = [m for t in moments(move) if (m := grown.measure([(move, t)] if whole else [(idle, 0.0), (move, t)]))]
        deep, high = min(found, key=lambda m: m[1]), max(found, key=lambda m: m[1])
        told.append(f"{name}: {key} zwischen {deep[1]:.1f} ({deep[2]}) und {high[1]:.1f}")
        if deep[1] < -DEEP:
            out.append(f"{name}: In der Haltung „{key}“ steckt {deep[2]} {-deep[1]:.0f} Bildpunkte im Boden")
        if high[1] > HIGH:
            out.append(f"{name}: In der Haltung „{key}“ schwebt es {high[1]:.1f} Bildpunkte über dem Boden (fehlt ein Teil?)")
    return out


def search(folder, only=(), told=None) -> tuple:
    """(Fehler, Zahl der Wesen) eines ganzen Pakets – so ruft es check.py."""
    pack, wrong, names = Pack(folder), [], sorted(f.name.split(".")[0] for f in (Path(folder) / "rp/entity").glob("*.entity.json"))
    chosen = [n for n in names if not only or n in only]
    for name in chosen:
        try:
            wrong += faults(pack, name, told)
        except (molang.MolangError, KeyError, TypeError, ValueError) as e:
            wrong.append(f"{name}: ließ sich nicht ausrechnen ({type(e).__name__}: {e})")
    return wrong, len(chosen)


def main() -> int:
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("paket"), p.add_argument("--nur"), p.add_argument("--alle", action="store_true")
    a = p.parse_args()
    told = []
    wrong, count = search(a.paket, a.nur.split(",") if a.nur else (), told)
    print(f"{len(wrong)} Fehler an {count} Wesen, {len(told)} Maße genommen")
    print("\n".join("  " + line for line in wrong + (told if a.alle else [])))
    return 1 if wrong else 0


if __name__ == "__main__":
    sys.exit(main())

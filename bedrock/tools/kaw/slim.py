"""Schlank: macht billiger, was der Client je Bild für ein Wesen rechnet, ohne dass man es sieht. Läuft am Ende des Baus über alle Wesen (common.finish).

1. Formeln werden ausgerechnet, soweit es geht: „(3.29+6.88*sin(x))-(6.88*sin(x))“ ist 3.29, zwei Schwingungen im selben Takt sind eine.
2. Was eine Animation mehrmals fragt (query.property), fragt das Wesen einmal (`variable.q_…`).
3. Was man von weitem nicht sieht – Atmen, Schwanken, Zucken der Fühler –, steht für sich (`<name>_nah`) und blendet zwischen 24 und 32 Blöcken weich aus, bei großen Wesen
   entsprechend weiter draußen.
4. Haltungen (`poses`: Arme verschränkt, kniend …) rechnen nur, solange eine an ist.
5. Teilchen rechnen Größe, Farbe und Bild je Bild und Stück: Was darin mehrmals vorkommt (Breite und Höhe sind meist gleich), rechnet jedes einmal vorab
   (`per_render_expression`, wie Mojangs Portalfunken).

Jede neue Formel wird an zufälligen Werten gegen die alte geprüft; stimmt sie nicht genau genug überein, bleibt die alte. Dateien aus dem Grundpaket sind schon schlank."""
import json
import math
import random
import re
from collections import defaultdict
from functools import lru_cache

from . import molang

NEAR, FADE = 32, 8
#: So genau muss die neue Formel sein (Grad, Sechzehntel eines Blocks, Vielfaches), und so kleine Schwingungen sieht niemand
CLOSE = {"rotation": 0.06, "position": 0.012, "scale": 0.0015}
TINY = {"rotation": 0.03, "position": 0.006, "scale": 0.0007}
#: Was so weit wandert (Sechzehntel eines Blocks), sieht man auch von fern: die zwölf Klingen, die den Glutgeist umkreisen – sonst steckten sie dort alle in seinem Leib
ORBIT = 3
PURE = {name: f for name, f in molang.FUNCTIONS.items() if "random" not in name}


# ------------------------------------------------------------------------------------------------------------------------------------------- Formeln lesen

class Tree(molang.Parser):
    """Wie der Rechner, nur entsteht ein Baum: ("num", 2.0), ("name", "query.life_time"), ("call", name, args), ("bin", "+", a, b), ("neg"|"not", a), ("if", c, a, b)."""

    def choice(self):
        condition = self.level(0)
        if self.peek() != "?":
            return condition
        self.i += 1
        yes = self.choice()
        self.take(":")
        return ("if", condition, yes, self.choice())

    @staticmethod
    def join(sign, a, b):
        return ("bin", sign, a, b)

    def unary(self):
        sign = self.peek()
        if sign in ("-", "!"):
            self.i += 1
            return ("neg" if sign == "-" else "not", self.unary())
        if sign == "(":
            self.i += 1
            inner = self.choice()
            self.take(")")
            return inner
        if self.i >= len(self.t):
            raise molang.MolangError(f"hört zu früh auf: {self.text}")
        value, kind = self.t[self.i]
        self.i += 1
        if kind == "zahl":
            return ("num", value)
        if kind == "text":
            return ("text", value)
        if kind != "name":
            raise molang.MolangError(f"unerwartet „{value}“")
        value = re.sub(r"^q\.", "query.", re.sub(r"^v\.", "variable.", re.sub(r"^t\.", "temp.", value)))
        if self.peek() != "(":
            return ("name", value)
        self.i += 1
        inputs = []
        while self.peek() != ")":
            inputs.append(self.choice())
            if self.peek() == ",":
                self.i += 1
        self.take(")")
        return ("call", value, tuple(inputs))


# ----------------------------------------------------------------------------------------------------------------------------------------- Formeln schreiben

def number(x, digits=7):
    if x == 0:
        return "0"
    text = f"{x:.{digits}g}"
    return f"{float(text):.6f}".rstrip("0").rstrip(".") if "e" in text else text


RANK = {"??": 1, "||": 2, "&&": 3, "==": 4, "!=": 4, "<": 5, ">": 5, "<=": 5, ">=": 5, "+": 6, "-": 6, "*": 7, "/": 7}


def written(node, outer=0, digits=7):
    kind = node[0]
    if kind == "num":
        text = number(node[1], digits)
        return f"({text})" if node[1] < 0 and outer > 6 else text
    if kind == "text":
        return f"'{node[1]}'"
    if kind == "name":
        return node[1]
    if kind == "call":
        return f"{node[1]}({', '.join(written(a, 0, digits) for a in node[2])})"
    if kind in ("neg", "not"):
        text = ("-" if kind == "neg" else "!") + written(node[1], 8, digits)
        return f"({text})" if outer > 6 else text
    if kind == "if":
        text = f"{written(node[1], 1, digits)} ? {written(node[2], 0, digits)} : {written(node[3], 0, digits)}"
        return f"({text})" if outer else text
    rank = RANK[node[1]]
    left = number(node[2][1], digits) if node[2][0] == "num" else written(node[2], rank, digits)      # (ein Minus ganz vorn braucht keine Klammer)
    text = f"{left} {node[1]} {written(node[3], rank + 1, digits)}"
    return f"({text})" if rank < outer else text


# --------------------------------------------------------------------------------------------------------------------------------------------- Vereinfachen

def linear(node):
    """Ein Baum als Summe: (fester Teil, {Schlüssel: [Faktor, Baum]}) – gleiche Teile fallen zusammen oder heben sich auf."""
    kind = node[0]
    if kind == "num":
        return node[1], {}
    if kind == "neg":
        return scaled(linear(node[1]), -1)
    if kind == "bin" and node[1] in "+-":
        return added(linear(node[2]), scaled(linear(node[3]), 1 if node[1] == "+" else -1))
    if kind == "bin" and node[1] == "*":
        a, b = linear(node[2]), linear(node[3])
        if not a[1]:
            return scaled(b, a[0])
        if not b[1]:
            return scaled(a, b[0])
        # ein einzelner Summand zieht seinen Faktor heraus, damit aus „2*x*3*y“ „6*(x*y)“ wird
        factor, sides = 1.0, []
        for side in (a, b):
            if not side[0] and len(side[1]) == 1:
                f, tree = next(iter(side[1].values()))
                factor *= f
                sides.append(tree)
            else:
                sides.append(rebuilt(side))
        return single(("bin", "*", *sorted(sides, key=repr)), factor)
    if kind == "bin" and node[1] == "/":
        a, b = linear(node[2]), linear(node[3])
        if not b[1] and b[0]:
            return scaled(a, 1 / b[0])
        return single(("bin", "/", rebuilt(a), rebuilt(b)))
    if kind == "bin":
        a, b = simple(node[2]), simple(node[3])
        return single(("bin", node[1], a, b))
    if kind == "not":
        return single(("not", simple(node[1])))
    if kind == "if":
        condition, yes, no = simple(node[1]), simple(node[2]), simple(node[3])
        if condition[0] == "num":
            return linear(yes if condition[1] else no)
        return single(("if", condition, yes, no))
    if kind == "call":
        inputs = tuple(simple(a) for a in node[2])
        if node[1] in PURE and all(a[0] == "num" for a in inputs):
            return float(PURE[node[1]](*(a[1] for a in inputs))), {}
        if node[1] == "math.cos":                                    # als Sinus geschrieben, damit gleiche Takte zusammenfinden
            return linear(("call", "math.sin", (("bin", "+", inputs[0], ("num", 90.0)),)))
        if node[1] == "math.sin":
            phase, rest = linear(inputs[0])
            return single(("call", "math.sin", (rebuilt((phase % 360, rest)),)))
        return single(("call", node[1], inputs))
    return single(node)


def single(tree, factor=1.0):
    return 0.0, {repr(tree): [factor, tree]}


def scaled(form, factor):
    return form[0] * factor, {k: [f * factor, t] for k, (f, t) in form[1].items()} if factor else {}


def added(a, b):
    terms = {k: list(v) for k, v in a[1].items()}
    for k, (f, t) in b[1].items():
        if k in terms:
            terms[k][0] += f
        else:
            terms[k] = [f, t]
    return a[0] + b[0], {k: v for k, v in terms.items() if abs(v[0]) > 1e-9}


def beats(form):
    """Fasst Schwingungen mit gleichem Takt zusammen: A·sin(x+p) + B·sin(x+q) ist eine einzige."""
    rest, groups = {}, defaultdict(list)
    for key, (factor, tree) in form[1].items():
        if tree[0] == "call" and tree[1] == "math.sin":
            phase, inner = linear(tree[2][0])
            groups[repr(sorted((k, round(f, 6)) for k, (f, _) in inner.items()))].append((factor, phase, inner))
        else:
            rest[key] = [factor, tree]
    for waves in groups.values():
        x = sum(f * math.cos(math.radians(p)) for f, p, _ in waves)
        y = sum(f * math.sin(math.radians(p)) for f, p, _ in waves)
        if math.hypot(x, y) > 1e-7:
            tree = ("call", "math.sin", (rebuilt((math.degrees(math.atan2(y, x)) % 360, waves[0][2])),))
            rest[repr(tree)] = [math.hypot(x, y), tree]
    return form[0], rest


def rebuilt(form):
    """Aus einer Summe wieder ein Baum (der feste Teil zuerst)."""
    total = ("num", form[0]) if form[0] or not form[1] else None
    for factor, tree in form[1].values():
        size = abs(factor)
        part = tree if size == 1 else ("bin", "*", ("num", size), tree)
        if total is None:
            total = part if factor > 0 else ("neg", tree) if size == 1 else ("bin", "*", ("num", factor), tree)
        else:
            total = ("bin", "+" if factor > 0 else "-", total, part)
    return total


def simple(node):
    return rebuilt(beats(linear(node)))


class Guess(dict):
    """Zufällige, aber je Name feste Werte für alles, was eine Formel fragt."""

    def __init__(self, seed, queries=False):
        super().__init__()
        self.seed, self.queries = seed, queries

    def __contains__(self, key):
        return True

    def __bool__(self):
        return True

    def __missing__(self, key):
        chance = random.Random(f"{self.seed} {key}")
        value = chance.uniform(0, 40) if key == "life_time" else chance.uniform(-3, 3)
        if self.queries and key in ("property", "bone_rotation", "camera_rotation"):
            inner = Guess(f"{self.seed} {key}")
            self[key] = lambda *a: inner[repr(a)]
        else:
            self[key] = value
        return self[key]


def same(old, new, tolerance):
    tried = 0
    for seed in range(12):
        try:
            a = molang.run(old, Guess(seed), Guess(f"frage {seed}", True))
        except (ValueError, OverflowError):                          # mit diesen Werten rechnet schon die alte nicht (Wurzel aus Negativem)
            continue
        try:
            b = molang.run(new, Guess(seed), Guess(f"frage {seed}", True))
        except (ValueError, OverflowError):
            return False
        if abs(a - b) > tolerance * max(1, abs(a) / 60):
            return False
        tried += 1
    return tried > 3


PERIODIC = re.compile(r"query\.(?!life_time)|variable\.|temp\.")


@lru_cache(maxsize=None)
def split(text, channel):
    """Eine Formel -> (was bleibt, was nur von nahem zu sehen ist), je Zahl oder kürzester Text. Eine reine Schwingung um null geht ganz ins zweite."""
    try:
        form = beats(linear(Tree(text).whole()))
    except (molang.MolangError, ValueError, OverflowError, ZeroDivisionError):
        return text, 0
    still, waving = {}, {}
    for key, (factor, tree) in form[1].items():
        wave = tree[0] == "call" and tree[1] == "math.sin" and not PERIODIC.search(written(tree))
        if wave and abs(factor) < TINY[channel]:
            continue
        (waving if wave and not (channel == "position" and abs(factor) > ORBIT) else still)[key] = [factor, tree]

    def told(part):
        return round(part[0], 5) if not part[1] else written(rebuilt(part))
    rest, near = told((form[0], still)), told((0.0, waving))
    joined = " + ".join(f"({p})" for p in (rest, near))
    return (rest, near) if same(text, joined, CLOSE[channel]) else (text, 0)


# --------------------------------------------------------------------------------------------------------------------------------------------- Animationen

def channels(animation):
    """Alle Kanäle ohne Schlüsselbilder: (Knochen, Kanal, Werte)."""
    for bone, parts in animation.get("bones", {}).items():
        for channel, value in parts.items():
            if channel in CLOSE and not isinstance(value, dict):
                yield bone, channel, value


def whole(value):
    return value if isinstance(value, list) else [value]


def slimmed(animation, apart):
    """Vereinfacht eine Animation am Platz; mit `apart` kommt zurück, was nur von nahem zu sehen ist ({Knochen: {Kanal: Werte}})."""
    near = {}
    for bone, channel, value in list(channels(animation)):
        still, waving = [], []
        # Größen vervielfachen sich vielleicht statt sich zu addieren, und wer sich nach der Welt richtet, bleibt beisammen: dort wird nichts abgetrennt
        together = not apart or channel == "scale" or "relative_to" in animation["bones"][bone]
        for v in whole(value):
            a, b = split(v, channel) if isinstance(v, str) else (v, 0)
            if together and b:
                a, b = f"{a} + {b}" if a else b, 0
                if not same(v, a, CLOSE[channel]):
                    a = v
            still.append(a)
            waving.append(b)
        back = still if isinstance(value, list) else still[0]
        animation["bones"][bone][channel] = back
        if any(waving):
            near.setdefault(bone, {})[channel] = waving if isinstance(value, list) else waving[0]
    if not animation.get("override_previous_animation"):
        for bone in list(animation.get("bones", {})):              # was nichts bewegt, braucht niemand zu rechnen
            parts = animation["bones"][bone]
            for channel in list(parts):
                if channel in CLOSE and not isinstance(parts[channel], dict) and all(v == (1 if channel == "scale" else 0) for v in whole(parts[channel])):
                    del parts[channel]
            if not parts:
                del animation["bones"][bone]
        if "bones" in animation and not animation["bones"]:
            del animation["bones"]
    return near


ASKED = re.compile(r"query\.property\('kingdomsatwar:(\w+)'\)")


def asks_once(animation):
    """Fragt eine Animation dieselbe Eigenschaft oft, steht dort `variable.q_<name>`; das Wesen setzt sie je Bild einmal."""
    text = json.dumps(animation.get("bones", {}), ensure_ascii=False)
    often = {name for name in set(ASKED.findall(text)) if len(re.findall(rf"query\.property\('kingdomsatwar:{name}'\)", text)) > 3}
    if often and "bones" in animation:
        animation["bones"] = json.loads(ASKED.sub(lambda m: f"variable.q_{m.group(1)}" if m.group(1) in often else m.group(0), text))


# ---------------------------------------------------------------------------------------------------------------------------------------------------- Wesen

POSE = re.compile(r"(variable\.\w+) = math\.clamp\(\1 \+ \(\((math\.mod\((?:math\.floor\()?)query\.property\('kingdomsatwar:poses'\)((?: / \d+\))?, 2\))\) \? "
                  r"query\.delta_time : -query\.delta_time\) \* ([\d.]+), 0, 1\);")


def poses(lines):
    """Haltungen: Die Eigenschaft wird einmal gefragt, und solange keine an ist und keine mehr ausblendet, ist nichts zu rechnen."""
    if not any(POSE.fullmatch(line) for line in lines):
        return lines
    new = [POSE.sub(lambda m: f"{m[1]} = variable.poses + {m[1]} ? math.clamp({m[1]} + ({m[2]}variable.poses{m[3]} ? query.delta_time : -query.delta_time) * {m[4]}, 0, 1) : 0;", line)
           if POSE.fullmatch(line) else line for line in lines]
    return ["variable.poses = query.property('kingdomsatwar:poses');", *new]


def reach(description, models):
    """Ab hier sieht man das Atmen nicht mehr: 32 Blöcke bei Menschengröße, bei Großen im selben Verhältnis weiter."""
    tall = max((models.get(g, 2) for g in description.get("geometry", {}).values()), default=2)
    return NEAR * max(1, min(4, tall / 2.5))


# ------------------------------------------------------------------------------------------------------------------------------------------------ Teilchen

def cost(node):
    """Rechenschritte eines Baums."""
    kind = node[0]
    if kind in ("num", "text"):
        return 0
    if kind == "name":
        return 1
    if kind == "call":
        return 1 + sum(map(cost, node[2]))
    return 1 + sum(cost(part) for part in node[1:] if isinstance(part, tuple))


def branches(node):
    yield node
    for part in node[2] if node[0] == "call" else [p for p in node[1:] if isinstance(p, tuple)]:
        yield from branches(part)


def swapped(node, old, new):
    if node == old:
        return new
    if node[0] == "call":
        return node[0], node[1], tuple(swapped(a, old, new) for a in node[2])
    return tuple(swapped(p, old, new) if isinstance(p, tuple) else p for p in node)


def particle(effect):
    """Vereinfacht ein Teilchen am Platz; gibt zurück, ob sich etwas änderte."""
    parts = effect["components"]
    board, tint = parts.get("minecraft:particle_appearance_billboard", {}), parts.get("minecraft:particle_appearance_tinting", {})
    places = [(board["size"], i) for i in range(2)] if isinstance(board.get("size"), list) else []
    if isinstance(tint.get("color"), list):
        places += [(tint["color"], i) for i in range(len(tint["color"]))]
    uv = board.get("uv", {})
    if isinstance(uv.get("uv"), list):
        places += [(uv["uv"], i) for i in range(2)]
    trees, texts = [], []
    for holder, i in places:
        text = holder[i]
        if not isinstance(text, str) or ";" in text or "random" in text.replace("particle_random", ""):
            trees.append(None)
        else:
            try:
                tree = simple(Tree(text).whole())
                trees.append(tree if same(text, written(tree), 1e-4) else Tree(text).whole())
            except (molang.MolangError, ValueError, OverflowError, ZeroDivisionError):
                trees.append(None)
        texts.append(text)
    first, taken = [], json.dumps(effect)
    for n in range(1, 9):
        found = defaultdict(int)
        for tree in trees:
            for branch in branches(tree) if tree else ():
                if cost(branch) > 1:
                    found[branch] += 1
        best = max(found, key=lambda b: (found[b] - 1) * cost(b) - found[b] - 1, default=None)
        if best is None or (found[best] - 1) * cost(best) - found[best] - 1 <= 0:
            break
        name = f"variable.k{n}"
        if name in taken:
            return False
        # was schon vorab steht, darf das Neue benutzen: es kommt davor
        first = [(name, best)] + [(k, swapped(t, best, ("name", name))) for k, t in first]
        trees = [swapped(t, best, ("name", name)) if t else t for t in trees]
    new = [t if tree is None else round(tree[1], 5) if tree[0] == "num" else written(tree) for tree, t in zip(trees, texts)]
    if new == texts:
        return False
    for (holder, i), value in zip(places, new):
        holder[i] = value
    if first:
        # der Reihe nach: Was ein anderes braucht, steht dahinter
        ready, order = set(), []
        names = {k for k, _ in first}
        while len(order) < len(first):
            for k, t in first:
                if k not in ready and not {b[1] for b in branches(t) if b[0] == "name"} & (names - ready):
                    order.append(f"{k} = {written(t)};")
                    ready.add(k)
        setup = parts.setdefault("minecraft:particle_initialization", {})
        setup["per_render_expression"] = " ".join([*order, setup.get("per_render_expression", "")]).strip()
    return True


def particles(ctx):
    changed = 0
    for f in sorted((ctx.rp / "particles").rglob("*.json")) if (ctx.rp / "particles").is_dir() else ():
        if f in ctx.from_base:
            continue
        data = json.loads(f.read_text(encoding="utf-8"))
        if particle(data["particle_effect"]):
            ctx.write("rp", f.relative_to(ctx.rp).as_posix(), data)
            changed += 1
    return changed


def lives(ctx):
    """Wie lange die Teilchen leben (fest, je `life`), damit core/fx.js mitzählen kann, wie viele gerade fliegen."""
    from klangnamen import weights
    random.seed(20)                                                                       # (manche Dauer ist gewürfelt: gleiche Quellen, gleiche Datei)
    table = {id_: [w[2], w[3]] for id_, w in sorted(weights(ctx.rp / "particles").items())}
    ctx.write("bp", "scripts/data/lives.js", "// Erzeugt von tools/kaw/slim.py: eigenes Teilchen -> [Sekunden, dazu je `life`] (geschätzt aus seiner Datei).\n"
              f"export const LIVES = {json.dumps(table, separators=(',', ':'))};\n")


def run(ctx):
    dust = particles(ctx)
    lives(ctx)
    rp, base = ctx.rp, ctx.from_base
    entities = {f: json.loads(f.read_text(encoding="utf-8")) for f in sorted((rp / "entity").glob("*.json"))} if (rp / "entity").is_dir() else {}
    if not entities:
        return
    seen, held = defaultdict(set), set()                                # Animation -> wie Wesen sie nennen: „frei“ in animate, „bedingt“, sonst; und was Regler spielen
    for data in entities.values():
        d = data["minecraft:client_entity"]["description"]
        names, scripts = d.get("animations", {}), d.get("scripts", {})
        free = {x for x in scripts.get("animate", []) if isinstance(x, str)}
        for short, id_ in names.items():
            seen[id_].add("frei" if short in free else "sonst")
    for f in (rp / "attachables").glob("*.json"):                       # Rüstungen und Waffen bewegen sich mit, haben aber keine eigene Entfernung
        for id_ in re.findall(r'"(animation\.[\w.]+)"', f.read_text(encoding="utf-8")):
            held.add(id_)
    before = after = 0
    count = lambda text: len(re.findall(r"math\.\w+|query\.\w+|variable\.\w+|[-+*/<>?]", text))                # noqa: E731
    near_ids = set()
    for f in sorted((rp / "animations").glob("*.json")):
        data = json.loads(f.read_text(encoding="utf-8"))
        near_ids |= {id_[:-4] for id_ in data["animations"] if id_.endswith("_nah")}
        if f in base:
            continue
        added_ = {}
        old = json.dumps(data["animations"], ensure_ascii=False)
        for id_, animation in data["animations"].items():
            if id_.endswith("_nah") or not isinstance(animation, dict):
                continue
            apart = seen[id_] == {"frei"} and id_ not in held and animation.get("loop") is True and not {"override_previous_animation", "blend_weight"} & set(animation)
            near = slimmed(animation, apart)
            if near:
                added_[f"{id_}_nah"] = {k: v for k, v in animation.items() if k in ("loop", "animation_length", "anim_time_update")} | {"bones": near}
                near_ids.add(id_)
            asks_once(animation)
        data["animations"].update(added_)
        new = json.dumps(data["animations"], ensure_ascii=False)
        before, after = before + count(old), after + count(new)
        if new != old:
            ctx.write("rp", f.relative_to(rp).as_posix(), data)
    models = {}
    for f in (rp / "models").rglob("*.json"):
        for m in re.finditer(r'"identifier":\s*"(geometry\.[\w.]+)"[^{}]*?"visible_bounds_height":\s*([\d.]+)', f.read_text(encoding="utf-8")):
            models[m.group(1)] = float(m.group(2))
    used, still = {}, set()                                             # welche Eigenschaften eine Animation vom Wesen erwartet; welche gar nichts mehr tut
    for f in (rp / "animations").glob("*.json"):
        for id_, animation in json.loads(f.read_text(encoding="utf-8"))["animations"].items():
            used[id_] = set(re.findall(r"variable\.q_(\w+)", json.dumps(animation)))
            if isinstance(animation, dict) and not {"bones", "timeline", "sound_effects", "particle_effects"} & set(animation):
                still.add(id_)
    changed = 0
    for f, data in entities.items():
        if f in base:
            continue
        d = data["minecraft:client_entity"]["description"]
        names, scripts = d.get("animations", {}), d.get("scripts", {})
        animate, lines, new = scripts.get("animate", []), list(scripts.get("pre_animation", [])), []
        for x in animate:
            id_ = names.get(x) if isinstance(x, str) else None
            if id_ not in still:
                new.append(x)
            if id_ in near_ids and f"{x}_nah" not in names:
                names[f"{x}_nah"] = f"{id_}_nah"
                new.append({f"{x}_nah": "variable.nah"})
        slim = poses(lines)
        if any(isinstance(x, dict) and "variable.nah" in x.values() for x in new):
            far = reach(d, models)
            slim.append(f"variable.nah = math.clamp({number(far / FADE)} - query.distance_from_camera * {number(1 / FADE)}, 0, 1);")
        for name in sorted(set().union(*(used.get(id_, set()) for id_ in names.values()))):
            line = f"variable.q_{name} = query.property('kingdomsatwar:{name}');"
            if line not in slim:
                slim.insert(0, line)
        if slim != lines or new != animate:
            scripts["animate"] = new
            scripts["pre_animation"] = slim
            d["scripts"] = scripts
            ctx.write("rp", f.relative_to(rp).as_posix(), data)
            changed += 1
    print(f"{'schlank':12s} {dust} Teilchen; {changed} Wesen, {len(near_ids)} Bewegungen nur von nahem; Rechenschritte in den Animationen {before} -> {after}")

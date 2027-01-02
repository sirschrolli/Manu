"""Schichten: Von jedem Wesen liegt höchstens EINE durchscheinende Schicht auf demselben Leib, und keine liegt genau auf einer anderen.

Warum: Viele Wesen zeichnet Bedrock mehrmals übereinander – der Leib, darüber die leuchtenden Augen, ein Schimmer. Waren zwei davon durchscheinend (`entity_alphablend`), stand am
Gerät nicht fest, welche zuerst kommt. Auch eine durchsichtige Fläche merkt sich dort ihren Abstand; kam die Augenschicht zuerst, fiel der Leib dahinter durch, und zwar je Knochen
verschieden. Der Schattenpirscher bestand im Film des Nutzers vom 26.12.2026 darum jedes zweite Bild nur aus Unterarmen; ebenso Asteria, MissMystik, der Zerbrochene König, der Wilde
Jäger und alle Geister. Zwei Schichten genau aufeinander sind auch sonst Glückssache. Läuft am Ende des Baus (common.finish), vor dem Schweißen.

- Ist der Leib fast überall deckend, wird er es ganz (`entity_alphatest`: kommt immer vor allem Durchscheinenden); seine wenigen durchscheinenden Stellen wandern in die Schicht darüber.
- Ist der Leib selbst durchscheinend (Geister, alles, was verblasst), kommt der Schein in sein Bild; kräftige Stellen leuchten zusätzlich als feste Schicht davor (Augen in der Nacht).
- Jede Schicht über einem Leib bekommt ihr eigenes Modell: nur die Quader, auf denen sie etwas zeigt, einen Hauch größer (LIFT)."""
import copy
import json
import re
from collections import Counter

import numpy as np
from PIL import Image

from .layers import fields

#: ab dieser Deckkraft zählt ein Bildpunkt als deckend, ab dieser eine Stelle des Scheins als kräftig; so viel vom Leib darf durchscheinen, damit er trotzdem als fest gilt
SOLID, STRONG, FIRM = 245, 128, .35
#: Bei zwei Körpern ineinander (Kern und Schein) wird der Kern fest, wenn höchstens so viel an ihm deutlich durchscheint (unter dieser Deckkraft)
CORE, CLEAR = .1, 200
#: So viel größer ist jede Schicht über einem Leib (Bildpunkte je Seite; ein Sechzehntel Block hat einen). Feste Stellen vor einem durchscheinenden Leib stehen so viele Stufen davor:
#: Er kommt nach ihnen und darf sie auch weit weg, wo Abstände gröber gerechnet werden, nicht übermalen
LIFT, AHEAD = .02, 3
#: Wer überall leuchtet, bekommt am Gerät keinerlei Schatten; damit man seine Gestalt erkennt, ist er so in sein Bild gemalt
SHADE = {"up": 1, "north": .9, "south": .9, "west": .78, "east": .78, "down": .64}
BLEND, TEST = "entity_alphablend", "entity_alphatest"


def over(top: np.ndarray, below: np.ndarray) -> np.ndarray:
    """Legt ein Bild über ein anderes (RGBA, 0 bis 255)."""
    a, b = top[..., 3:] / 255, below[..., 3:] / 255
    alpha = a + b * (1 - a)
    color = np.where(alpha > 0, (top[..., :3] * a + below[..., :3] * b * (1 - a)) / np.maximum(alpha, 1e-6), 0)
    return np.rint(np.concatenate([color, alpha * 255], -1)).astype(np.uint8)


def cut(picture: np.ndarray, keep: np.ndarray, alpha=None) -> np.ndarray:
    """Nur die Bildpunkte, für die `keep` gilt (mit dieser Deckkraft), sonst nichts."""
    out = np.where(keep[..., None], picture, 0).astype(np.uint8)
    if alpha is not None:
        out[..., 3] = np.where(keep, alpha, 0)
    return out


def shown(geometry: dict, height: int, width: int) -> np.ndarray:
    """Welche Bildpunkte dieses Modell benutzt."""
    mask, look = np.zeros((height, width), bool), geometry["description"]
    sx, sy = width / look.get("texture_width", width), height / look.get("texture_height", height)
    for bone in geometry.get("bones", []):
        if "poly_mesh" in bone or "texture_meshes" in bone:
            mask[:] = True
        for cube in bone.get("cubes", []):
            mask |= area(cube, bone, (sx, sy), mask.shape)
    return mask


def span(field: tuple, sx: float, sy: float) -> tuple:
    """Der Fleck im Bild, den diese Seite eines Quaders zeigt."""
    u, v, w, h = field
    (x0, x1), (y0, y1) = sorted((u * sx, (u + w) * sx)), sorted((v * sy, (v + h) * sy))
    return slice(max(0, int(np.floor(y0 + 1e-3))), max(0, int(np.ceil(y1 - 1e-3)))), slice(max(0, int(np.floor(x0 + 1e-3))), max(0, int(np.ceil(x1 - 1e-3))))


def area(cube: dict, bone: dict, scale: tuple, shape: tuple) -> np.ndarray:
    mask = np.zeros(shape, bool)
    if "uv" in cube:
        for field in fields(cube, bone.get("mirror", False)).values():
            mask[span(field, *scale)] = True
    return mask


def shaded(picture: np.ndarray, geometries: list) -> np.ndarray:
    """Malt jeder Seite ihren Schatten ins Bild (benutzen zwei Seiten denselben Fleck, gilt die hellere)."""
    dim = np.zeros(picture.shape[:2])
    for geometry in geometries:
        look = geometry["description"]
        sx, sy = picture.shape[1] / look.get("texture_width", picture.shape[1]), picture.shape[0] / look.get("texture_height", picture.shape[0])
        for bone in geometry.get("bones", []):
            for cube in bone.get("cubes", []):
                for side, field in (fields(cube, bone.get("mirror", False)) if "uv" in cube else {}).items():
                    spot = span(field, sx, sy)
                    dim[spot] = np.maximum(dim[spot], SHADE.get(side, 1))
    out = picture.copy()
    out[..., :3] = np.rint(out[..., :3] * np.where(dim > 0, dim, 1)[..., None])
    return out


def lifted(geometry: dict, name: str, pictures: list, level=1) -> dict | None:
    """Das Modell einer Schicht: nur Quader, auf denen eines der Bilder etwas zeigt, einen Hauch größer. Nichts, wenn keiner übrig bleibt."""
    out, left = copy.deepcopy(geometry), 0
    out["description"]["identifier"] = name
    full = [p[..., 3] > 0 for p in pictures]
    for bone in out.get("bones", []):
        if "poly_mesh" in bone or "texture_meshes" in bone:
            left += 1
        keep = []
        for cube in bone.get("cubes", []):
            look = out["description"]
            if any((a & area(cube, bone, (a.shape[1] / look.get("texture_width", a.shape[1]), a.shape[0] / look.get("texture_height", a.shape[0])), a.shape)).any() for a in full):
                keep.append({**cube, "inflate": round(cube.get("inflate", bone.get("inflate", 0)) + LIFT * level, 4)})
        if keep:
            bone["cubes"] = keep
            left += len(keep)
        else:
            bone.pop("cubes", None)
    return out if left else None


def alike(one: dict, two: dict) -> bool:
    """Liegen diese beiden Modelle aufeinander? (die Hälfte der Quader des kleineren kommt genauso im anderen vor)"""
    if one is two or one["description"]["identifier"] == two["description"]["identifier"]:
        return True
    a, b = (Counter(json.dumps([bone["name"], cube.get("origin"), cube.get("size"), cube.get("rotation")]) for bone in g.get("bones", []) for cube in bone.get("cubes", [])) for g in (one, two))
    small = min(sum(a.values()), sum(b.values()))
    return small > 0 and sum((a & b).values()) >= small / 2


def one_body(pack, look: dict, one: dict, two: dict) -> bool:
    """Zeichnen diese beiden Regeln denselben Leib? Dasselbe Modell – oder dieselben Quader, der eine beleuchtet, der andere als Schein darüber. (Annis rote und blaugrüne Doppelbilder
    sind versetzte Körper für sich.)"""
    pairs = [(f, g) for f in pack.forms(look, one) for g in pack.forms(look, two)]
    if any(f["description"]["identifier"] == g["description"]["identifier"] for f, g in pairs):
        return True
    return not one.get("ignore_lighting") and bool(two.get("ignore_lighting")) and any(alike(f, g) for f, g in pairs)


class Pack:
    """Alles, was zum Zeichnen der Wesen gehört, aus den Dateien des Pakets."""

    def __init__(self, rp):
        self.rp, self.rules, self.shapes, self.users = rp, {}, {}, Counter()
        load = lambda f: json.loads(f.read_text(encoding="utf-8"))  # noqa: E731
        self.entities = {f: load(f) for f in sorted((rp / "entity").glob("*.json"))}
        for f in sorted((rp / "render_controllers").rglob("*.json")):
            data = load(f)
            for name, rule in data.get("render_controllers", {}).items():
                self.rules[name] = f, data, rule
        for f in sorted((rp / "models/entity").rglob("*.json")):
            data = load(f)
            for g in data.get("minecraft:geometry", []):
                self.shapes[g["description"]["identifier"]] = f, data, g
        for data in self.entities.values():
            self.users.update({self.name(c) for c in self.look(data).get("render_controllers", [])})

    look = staticmethod(lambda data: data["minecraft:client_entity"]["description"])
    name = staticmethod(lambda c: c if isinstance(c, str) else next(iter(c)))
    when = staticmethod(lambda c: "" if isinstance(c, str) else next(iter(c.values())))

    def materials(self, look: dict, rule: dict) -> set:
        known = {k.lower(): v for k, v in look.get("materials", {}).items()}
        return {known.get(v.split(".")[-1].lower(), v) for row in rule.get("materials", []) for v in row.values()}

    def listed(self, look: dict, rule: dict, value: str, kind: str) -> tuple:
        """(Rechnung, die auswählt, oder nichts; [Name in `look` …]) für „Texture.x“ oder „Array.y[…]“."""
        if chosen := re.fullmatch(r"(?i)(array\.\w+)\[(.*)\]", value, re.S):
            table = next((v for k, v in rule.get("arrays", {}).get(kind, {}).items() if k.lower() == chosen[1].lower()), [])
            return chosen[2], [v.split(".", 1)[-1] for v in table]
        return None, [value.split(".", 1)[-1]]

    def named(self, look: dict, key: str, name: str):
        return next((v for k, v in look.get(key, {}).items() if k.lower() == name.lower()), None)

    def forms(self, look: dict, rule: dict) -> list:
        """Die Modelle, die diese Regel zeichnen kann."""
        _, names = self.listed(look, rule, rule.get("geometry", ""), "geometries")
        return [self.shapes[i][2] for n in dict.fromkeys(names) if (i := self.named(look, "geometry", n)) in self.shapes]

    def pictures(self, look: dict, rule: dict):
        """(Rechnung, [Bild …]) oder nichts, wenn eines fehlt."""
        if len(rule.get("textures", [])) != 1:
            return None
        pick, names = self.listed(look, rule, rule["textures"][0], "textures")
        files = [self.rp / f"{self.named(look, 'textures', n)}.png" for n in names]
        if not files or not all(f.is_file() for f in files):
            return None
        return pick, [np.asarray(Image.open(f).convert("RGBA")) for f in files]


def faded(rule: dict) -> bool:
    """Blendet diese Regel ihr Wesen als Ganzes aus?"""
    return "color" in rule and str(rule["color"].get("a", 1)) not in ("1", "1.0")


def fit(pictures: list) -> list:
    """Alle Bilder so groß wie das größte."""
    high, wide = max(p.shape[0] for p in pictures), max(p.shape[1] for p in pictures)
    return [p if p.shape[:2] == (high, wide) else np.asarray(Image.fromarray(p).resize((wide, high), Image.NEAREST)) for p in pictures]


class Work:
    def __init__(self, ctx):
        self.ctx, self.pack, self.changed, self.count, self.new = ctx, Pack(ctx.rp), set(), Counter(), []

    def save_picture(self, path: str, picture: np.ndarray) -> None:
        file = self.ctx.rp / f"{path}.png"
        self.ctx._make_room(file)
        file.parent.mkdir(parents=True, exist_ok=True)
        Image.fromarray(picture, "RGBA").save(file)

    def paint(self, own: str, look: dict, rule: dict, part: str, pictures: list) -> None:
        """Gibt der Regel neue Bilder (je Gestalt eines)."""
        pick, _ = self.pack.listed(look, rule, rule["textures"][0], "textures")
        names = []
        for i, picture in enumerate(pictures):
            name = part if len(pictures) == 1 else f"{part}_{i}"
            look["textures"][name] = f"textures/kaw/entity/{own}_{name}"
            self.save_picture(look["textures"][name], picture)
            names.append(f"Texture.{name}")
        if len(names) == 1:
            rule["textures"] = names
        else:
            rule.setdefault("arrays", {}).setdefault("textures", {})[f"Array.{part}"] = names
            rule["textures"] = [f"Array.{part}[{pick}]"]

    def shape(self, own: str, look: dict, rule: dict, part: str, pictures: list, level=1) -> bool:
        """Gibt der Regel ihr eigenes, einen Hauch größeres Modell (`level`: die wievielte Schicht über dem Leib). Falsch, wenn darauf nichts zu sehen wäre."""
        pick, names = self.pack.listed(look, rule, rule["geometry"], "geometries")
        made = []
        for i, name in enumerate(names):
            id_ = self.pack.named(look, "geometry", name)
            file, data, geometry = self.pack.shapes[id_]
            fresh = lifted(geometry, f"{id_}.{part}", pictures, level)
            if fresh is None:
                return False
            known = fresh["description"]["identifier"]
            if known in self.pack.shapes:                                  # (zwei Wesen, ein Modell: Jedes braucht seine eigenen Quader)
                fresh["description"]["identifier"] = known = f"geometry.kaw.{own}.{part}{i or ''}"
            data["minecraft:geometry"].append(fresh)
            self.pack.shapes[known] = file, data, fresh
            self.changed.add(file)
            key = f"{part}{i or ''}"
            look["geometry"][key] = known
            made.append(f"Geometry.{key}")
        if len(made) == 1:
            rule["geometry"] = made[0]
        else:
            rule.setdefault("arrays", {}).setdefault("geometries", {})[f"Array.{part}"] = made
            rule["geometry"] = f"Array.{part}[{pick}]"
        return True

    def stuff(self, look: dict, rule: dict, name: str, material: str) -> None:
        look["materials"][name] = material
        rule["materials"] = [{"*": f"Material.{name}"}]

    def drop(self, look: dict, names: set) -> None:
        look["render_controllers"] = [c for c in look["render_controllers"] if self.pack.name(c) not in names]
        for name in names:
            file, data, _ = self.pack.rules[name]
            data["render_controllers"].pop(name, None)
            self.changed.add(file)

    def own_rule(self, look: dict, own: str, name: str) -> dict:
        """Die Regel dieses Namens; benutzt sie noch ein anderes Wesen, zuerst eine eigene Abschrift."""
        file, data, rule = self.pack.rules[name]
        self.changed.add(file)
        if self.pack.users[name] <= 1:
            return rule
        fresh = f"controller.render.kaw.{own}.{name.split('.')[-1]}_eigen"
        rule = data["render_controllers"][fresh] = copy.deepcopy(rule)
        self.pack.rules[fresh] = file, data, rule
        self.pack.users[name] -= 1
        self.pack.users[fresh] = 1
        look["render_controllers"] = [c if self.pack.name(c) != name else fresh if isinstance(c, str) else {fresh: self.pack.when(c)} for c in look["render_controllers"]]
        return rule

    # ------------------------------------------------------------------------------------------------------------ ein Wesen
    def creature(self, file, data) -> None:
        look, pack = Pack.look(data), self.pack
        own = look["identifier"].split(":")[-1]
        rows = [(pack.name(c), pack.when(c)) for c in look.get("render_controllers", []) if pack.name(c) in pack.rules]
        if len(rows) < 2 or not look.get("materials"):
            return
        before = json.dumps(data)
        self.same_body(own, look, rows)
        rows = [(pack.name(c), pack.when(c)) for c in look["render_controllers"] if pack.name(c) in pack.rules]
        self.cores(own, look, rows)
        self.apart(own, look, [(pack.name(c), pack.when(c)) for c in look["render_controllers"] if pack.name(c) in pack.rules])
        if json.dumps(data) != before:
            self.changed.add(file)

    def same_body(self, own: str, look: dict, rows: list) -> None:
        """Zwei oder mehr durchscheinende Schichten auf demselben Leib."""
        pack, left = self.pack, list(rows)
        while left:
            (name, when), rest = left[0], left[1:]
            rule = pack.rules[name][2]
            left = rest
            if pack.materials(look, rule) != {BLEND} or not pack.forms(look, rule):
                continue
            group = [n for n, w in rest if w == when and pack.materials(look, pack.rules[n][2]) == {BLEND} and one_body(pack, look, rule, pack.rules[n][2])]
            if not group:
                continue
            left = [r for r in rest if r[0] not in group]
            sheets = [pack.pictures(look, pack.rules[n][2]) for n in (name, *group)]
            if any(s is None for s in sheets) or len({s[0] for s in sheets if s[0]}) > 1 or len({len(s[1]) for s in sheets} - {1}) > 1:
                self.ctx.warn(f"schichten: {own} hat Schichten, deren Bilder nicht zueinander passen")
                continue
            self.join(own, look, name, group, sheets)

    def join(self, own: str, look: dict, name: str, group: list, sheets: list) -> None:
        pack = self.pack
        many = max(len(s[1]) for s in sheets)
        body, glows = [], []
        for i in range(many):
            first, *rest = fit([s[1][i if len(s[1]) > 1 else 0] for s in sheets])
            glow = rest[0]
            for one in rest[1:]:
                glow = over(one, glow)
            body.append(first)
            glows.append(glow)
        rule, glow_rule = self.own_rule(look, own, name), self.own_rule(look, own, group[0])
        forms = pack.forms(look, rule)
        names = {pack.name(c) for c in look["render_controllers"]}
        # (`own_rule` kann umbenannt haben)
        glow_name = next(n for n in names if pack.rules.get(n, (0, 0, None))[2] is glow_rule)
        masks = [np.logical_or.reduce([shown(g, *b.shape[:2]) for g in forms]) for b in body]
        covered = [m & (b[..., 3] > 10) for m, b in zip(masks, body)]
        share = max(((c & (b[..., 3] < SOLID)).sum() / max(1, c.sum()) for c, b in zip(covered, body)), default=0)
        pick = next((s[0] for s in sheets if s[0]), None)
        if pick and len(sheets[0][1]) == 1:                                # (nur der Schein wechselt: Dann wechselt jetzt auch der Leib)
            rule["textures"] = [f"Array.schicht[{pick}]"]
        if pick and len(sheets[1][1]) == 1:
            glow_rule["textures"] = [f"Array.schicht[{pick}]"]
        if share <= FIRM and not faded(rule):
            solid = [b[..., 3] >= SOLID for b in body]
            self.paint(own, look, rule, "fest", [cut(b, s, 255) for b, s in zip(body, solid)])
            self.stuff(look, rule, "fest", TEST)
            upper = [over(g, cut(b, ~s)) for g, b, s in zip(glows, body, solid)]
            kind = "schein"
            self.count["Leiber wurden fest"] += 1
        else:
            whole = [over(g, b) for g, b in zip(glows, body)]
            if min(((g[..., 3] > 10) & c).sum() / max(1, c.sum()) for g, c in zip(glows, covered)) >= .6:
                rule["ignore_lighting"] = True                             # (ein Geist, der überall leuchtet: Er braucht keine zweite Schicht)
                whole, upper = [shaded(w, forms) for w in whole], [np.zeros_like(w) for w in whole]
            else:
                upper = [cut(w, g[..., 3] >= STRONG, 255) for w, g in zip(whole, glows)]
            self.paint(own, look, rule, "ganz", whole)
            kind = "glanz"
            self.stuff(look, glow_rule, "glanz", TEST)
            self.count["durchscheinende Leiber tragen ihren Schein selbst"] += 1
        gone = set(group[1:]) & names
        if any((u[..., 3] > 0).any() for u in upper) and self.shape(own, look, glow_rule, kind, upper, AHEAD if kind == "glanz" else 1):
            self.paint(own, look, glow_rule, kind, upper)
        else:
            gone.add(glow_name)
        if gone:
            self.drop(look, gone)

    def cores(self, own: str, look: dict, rows: list) -> None:
        """Kern und Schein (zwei verschiedene Körper ineinander): Der Kern wird fest, dann kommt er immer zuerst."""
        pack = self.pack
        blended = [(n, w) for n, w in rows if pack.materials(look, pack.rules[n][2]) == {BLEND}]
        for name, when in blended:
            others = [n for n, w in blended if n != name and (not w or not when or w == when or not contrary(w, when))]
            if not others:
                continue
            rule = pack.rules[name][2]
            sheets, forms = pack.pictures(look, rule), pack.forms(look, rule)
            if sheets is None or not forms or faded(rule):
                continue
            covered = [np.logical_or.reduce([shown(g, *p.shape[:2]) for g in forms]) & (p[..., 3] > 10) for p in sheets[1]]
            if max((c & (p[..., 3] < CLEAR)).sum() / max(1, c.sum()) for c, p in zip(covered, sheets[1])) > CORE:
                continue
            rule = self.own_rule(look, own, name)
            part = f"kern{sum(k.startswith('kern') for k in look['materials']) or ''}"
            self.paint(own, look, rule, part, [cut(p, p[..., 3] >= STRONG, 255) for p in sheets[1]])
            self.stuff(look, rule, part, TEST)
            self.count["Kerne wurden fest"] += 1

    def apart(self, own: str, look: dict, rows: list) -> None:
        """Eine Schicht, die genau auf einer anderen liegt, bekommt ihr eigenes Modell einen Hauch davor."""
        pack, seen = self.pack, []
        for name, when in rows:
            rule = pack.rules[name][2]
            _, names = pack.listed(look, rule, rule.get("geometry", ""), "geometries")
            ids = {pack.named(look, "geometry", n) for n in names} & set(pack.shapes)
            level = sum(bool(ids & other) for other, w in seen if not (w and when and contrary(w, when)))
            sheets = pack.pictures(look, rule) if level else None
            if sheets is not None:
                rule = self.own_rule(look, own, name)
                if self.shape(own, look, rule, f"ueber{len(seen)}", sheets[1], level):
                    self.count["Schichten liegen einen Hauch darüber"] += 1
            seen.append((ids, when))

    def save(self) -> None:
        books = {**{f: d for f, d in self.pack.entities.items()}, **{f: d for f, d, _ in self.pack.rules.values()}, **{f: d for f, d, _ in self.pack.shapes.values()}}
        for file in sorted(self.changed):
            data = books[file]
            path = file.relative_to(self.ctx.rp).as_posix()
            self.ctx.write("rp", path, data)


def allowed(condition: str) -> tuple | None:
    """(Eigenschaft, Werte von 0 bis 63, bei denen diese Bedingung gilt), wenn sie nur nach einer Eigenschaft fragt."""
    asked = set(re.findall(r"query\.property\('([\w:]+)'\)", condition))
    text = re.sub(r"query\.any\(query\.property\('[\w:]+'\),([\d, ]+)\)", r"(v in (\1,))", condition)
    text = re.sub(r"query\.property\('[\w:]+'\)", "v", text).replace("&&", " and ").replace("||", " or ")
    text = re.sub(r"!(?!=)", " not ", text)
    if len(asked) != 1 or not re.fullmatch(r"(?:v|in|and|or|not|\d+|[<>=!]=|[<>(),]|\s)+", text):
        return None
    return asked.pop(), {v for v in range(64) if eval(text, {"__builtins__": {}}, {"v": v})}  # noqa: S307 (nur Zahlen und Vergleiche, siehe oben)


def contrary(one: str, two: str) -> bool:
    """Können diese beiden Bedingungen nie zugleich gelten?"""
    a, b = allowed(one), allowed(two)
    return bool(a and b and a[0] == b[0] and not a[1] & b[1])


def run(ctx) -> None:
    work = Work(ctx)
    for file, data in work.pack.entities.items():
        work.creature(file, data)
    work.save()
    ctx.report(", ".join(f"{n} {what}" for what, n in sorted(work.count.items())) or "nichts zu trennen")


def check(rp) -> list:
    """Wesen, bei denen am Gerät wieder etwas durchfallen könnte: zwei durchscheinende Schichten auf demselben Leib oder zwei Schichten mit demselben Modell."""
    pack, out = Pack(rp), []
    for data in pack.entities.values():
        look = Pack.look(data)
        rows = [(pack.name(c), pack.when(c)) for c in look.get("render_controllers", []) if pack.name(c) in pack.rules]
        for i, (a, x) in enumerate(rows):
            for b, y in rows[i + 1:]:
                if x and y and contrary(x, y):
                    continue
                one, two = pack.rules[a][2], pack.rules[b][2]
                pairs = [(f, g) for f in pack.forms(look, one) for g in pack.forms(look, two)]
                if any(f["description"]["identifier"] == g["description"]["identifier"] for f, g in pairs) and pack.pictures(look, two) is not None:
                    out.append(f"{look['identifier']}: {a} und {b} zeichnen dasselbe Modell genau aufeinander")
                elif pack.materials(look, one) == pack.materials(look, two) == {BLEND} and one_body(pack, look, one, two):
                    out.append(f"{look['identifier']}: {a} und {b} liegen beide durchscheinend auf demselben Leib")
    return out

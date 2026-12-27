"""Alle Blöcke der Java-Mod: Verhalten (bp/blocks), Aussehen (rp/models/blocks, Bilder), Klänge, Namen, Kreativ-Inventar.

Je Block entsteht für jeden seiner Bedrock-Zustände dasselbe Aussehen, dieselbe Form und dasselbe Licht wie in Java (blockstates.py übersetzt den
Zustand, blockmodels.py das Modell, blockimages.py die Bilder). Danach sucht `_fold` je Baustein die wenigen Zustände, von denen er wirklich
abhängt, und schreibt nur dafür Fälle (permutations). Was ein Block darüber hinaus kann, steht in blockrules.py."""
from __future__ import annotations

import itertools
import json
from dataclasses import replace

import numpy as np

from . import blockrules, blockspecials
from . import blockmasse
from .blockimages import BLEND, CUTOUT, OPAQUE, Images
from .blockmodels import CORNERS, NORMALS, Element, Models, corners, cube, digest, natural_uv, rotation, stacked, turned
from .blockstates import bedrock_state, layout  # noqa: F401  (auch für andere Themen: bedrock_state(ctx, name, {java-Eigenschaften}))
from .blockitems import BlockItems
from .common import MOD

FORMAT = "1.26.70"
FULL_BOX = ((0, 0, 0, 16, 16, 16),)
RENDER = {OPAQUE: "opaque", CUTOUT: "alpha_test_single_sided", BLEND: "blend"}


# ==================================================================================================================== Bedingungen
def _test(state: str, values, domain) -> str:
    """„Zustand hat einen dieser Werte“ in Molang."""
    query = f"q.block_state('{state}')"
    if all(isinstance(v, bool) for v in domain):
        return query if values[0] else "!" + query
    one = lambda v: f"{query} == '{v}'" if isinstance(v, str) else f"{query} == {v}"  # noqa: E731
    rest = [v for v in domain if v not in values]
    if len(rest) == 1:
        return one(rest[0]).replace("==", "!=")
    return one(values[0]) if len(values) == 1 else "(" + " || ".join(one(v) for v in values) + ")"


def _cover(combos: list, names: list, domains: dict) -> list:
    """Fasst Wertekombinationen zu wenigen „Kästen“ zusammen (je Zustand eine Menge von Werten); sie dürfen sich überschneiden."""
    wanted, left, boxes = set(combos), list(combos), []
    while left:
        box = [{v} for v in left[0]]
        for i, name in enumerate(names):      # so weit wachsen lassen, wie alles darin gesucht ist
            for value in domains[name]:
                if value not in box[i] and all(c in wanted for c in itertools.product(*(box[:i] + [{value}] + box[i + 1:]))):
                    box[i].add(value)
        boxes.append({n: [v for v in domains[n] if v in box[i]] for i, n in enumerate(names) if len(box[i]) < len(domains[n])})
        left = [c for c in left if not all(v in box[i] for i, v in enumerate(c))]
    return boxes


def _condition(box: dict, domains: dict) -> str:
    return " && ".join(_test(n, values, domains[n]) for n, values in box.items()) or "1.0"


def _depends(states: list, values: list, names: list) -> list:
    """Die wenigen Zustände, aus denen sich der Wert schon ergibt."""
    needed = list(names)
    for name in names:
        left = [n for n in needed if n != name]
        seen = {}
        if all(seen.setdefault(tuple(s[n] for n in left), v) == v for s, v in zip(states, values)):
            needed = left
    return needed


def expression(states: list, wanted: list, names: list, domains: dict) -> str | bool:
    """Molang, das genau in den Zuständen wahr ist, in denen `wanted` wahr ist."""
    if all(wanted):
        return True
    needed = _depends(states, wanted, names)
    combos = sorted({tuple(s[n] for n in needed) for s, w in zip(states, wanted) if w}, key=str)
    if not combos:
        return False
    parts = [_condition(box, domains) for box in _cover(combos, needed, domains)]
    return parts[0] if len(parts) == 1 else " || ".join(f"({p})" for p in parts)


# ==================================================================================================================== Geometrie
class Geometries:
    """Sammelt die Formen; gleiche Formen gibt es nur einmal."""

    def __init__(self, ctx):
        self.ctx, self._known, self._names = ctx, {}, set()

    def add(self, hint: str, bones: list, culls: list, display: dict | None = None, same=False) -> dict:
        """`bones`: [(Name, [Kasten …])], `culls`: [(Knochen, Nummer, Seite, Richtung)]. Gibt die Angaben für minecraft:geometry zurück."""
        key = digest([bones, sorted(culls), display or {}, same])
        if key not in self._known:
            name, n = hint, 2
            while name in self._names:
                name, n = f"{hint}_{n}", n + 1
            self._names.add(name)
            parts = [{"name": bone, "pivot": [0, 0, 0], "cubes": cubes} for bone, cubes in bones]
            if wrong := blockmasse.faults(parts):
                raise ValueError(f"Blockmodell {name}: {'; '.join(wrong)} – auf dem Gerät wäre der ganze Block ein Erdwürfel")
            lo, hi = blockmasse.extent(parts)
            wide = max(abs(lo[[0, 2]]).max(), abs(hi[[0, 2]]).max()) / 8
            geometry = {"description": {"identifier": f"geometry.kaw.block.{name}", "texture_width": 16, "texture_height": 16,
                                        "visible_bounds_width": _r(max(1, wide)), "visible_bounds_height": _r(max(1, (hi[1] - min(0, lo[1])) / 16)),
                                        "visible_bounds_offset": [0, _r((lo[1] + hi[1]) / 32), 0]},
                        "bones": parts}
            if display:
                geometry["item_display_transforms"] = display
            self.ctx.write("rp", f"models/blocks/{name}.geo.json", {"format_version": "1.21.0", "minecraft:geometry": [geometry]})
            out = {"identifier": f"geometry.kaw.block.{name}"}
            if culls:
                condition = {"condition": "same_block"} if same else {}
                self.ctx.write("rp", f"block_culling/{name}.json", {"format_version": "1.21.80", "minecraft:block_culling_rules": {
                    "description": {"identifier": f"kaw:{name}"},
                    "rules": [{"geometry_part": {"bone": b, "cube": i, "face": side}, "direction": to, **condition} for b, i, side, to in culls]}})
                out["culling"] = f"kaw:{name}"
            self._known[key] = out
        return dict(self._known[key])


def _r(v) -> float:
    return round(float(v), 3)


# ==================================================================================================================== Aussehen eines Zustands
class Look:
    """Was man in einem Zustand sieht: Geometrie, Material, Drehung."""

    def __init__(self, geometry, materials: dict, turn=(0, 0), particle=None, layered=False):
        self.geometry, self.materials, self.turn, self.particle = geometry, materials, turn, particle
        self.layered = layered      # ragt eine Bildschicht um Haaresbreite aus dem Würfel?


class Maker:
    def __init__(self, ctx):
        self.ctx = ctx
        self.models, self.images, self.shapes = Models(ctx), Images(ctx), Geometries(ctx)
        self._states = {}
        self.items = BlockItems(self)

    # ------------------------------------------------------------------------------------------------ Zustandsdateien
    def blockstate(self, name: str) -> dict:
        if name not in self._states:
            self._states[name] = json.loads(self.ctx.source(f"assets/{MOD}/blockstates/{name}.json").read_text(encoding="utf-8"))
        return self._states[name]

    def variant(self, name: str, props: dict) -> dict:
        """Das Modell zu einem Java-Zustand: {model, x, y, uvlock}, dazu „random“, wenn Java eine zufällige Drehung wählt."""
        for key, value in self.blockstate(name)["variants"].items():
            if all(props.get(k) == v for k, v in (p.split("=") for p in key.split(",") if p)):
                return {**value[0], "random": True} if isinstance(value, list) else value
        raise KeyError(f"{name}: kein Aussehen für {props}")

    # ------------------------------------------------------------------------------------------------ Kästen -> Geometrie und Material
    def joinable(self, base, face) -> bool:
        return base.uv == face.uv and base.turn == face.turn and all(self.images.own(layer.texture) for layer in base.layers + face.layers)

    def elements(self, model: str, x=0, y=0, lock=False) -> list:
        out = [turned(e, x, y, lock) for e in stacked(self.models(model).elements, self.joinable)]
        for e in out:
            e.faces = {side: replace(f, uv=self.images.square(f.layers[0].texture, f.uv)) for side, f in e.faces.items()}
        return out

    def build(self, hint: str, groups: list, colors: dict, spec: "blockrules.Spec", display=None, shared=None, own=None, same=False, item=False) -> tuple:
        """`groups`: [(Knochen, [Element …])]. Gibt (Geometrie, Material) zurück; `shared` zwingt eine durchsichtige Art für alle Zustände,
        `own` nennt schon angemeldete Bilder, `same` verdeckt Seiten nur zwischen gleichen Blöcken."""
        slots, materials, kinds = {}, {}, [OPAQUE]
        bones, culls = [], []
        if not item:
            groups = _fitted(groups)

        def slot(face):
            picture = (own or {}).get(face.layers[0].texture)
            if not picture:
                kinds.append(self.images.alpha(face.layers, face.uv))
            key = (picture or self.images.key(face.layers, colors), face.shade, face.ao)
            if key not in slots:
                slots[key] = f"m{len(slots)}" if slots else ""
                materials[slots[key] or "*"] = {"texture": key[0], **({} if face.shade else {"face_dimming": False}),
                                                **({} if face.ao else {"ambient_occlusion": 0.0})}
            return slots[key]

        for bone, elements in groups:
            cubes = []
            for element in elements:
                c = cube(element, slot)
                if not c["uv"]:
                    continue
                if not item:
                    culls += [(bone, len(cubes), side, face.cull) for side, face in element.faces.items() if face.cull and side in c["uv"]]
                cubes.append(c)
            if cubes:
                bones.append((bone, cubes))
        if bones and _thin(bones):
            # flach wie ein Blütenblatt: Ohne ein Stück, das man nicht sieht, lehnt das Spiel das Modell ab (blockmasse.py)
            bones[0][1].append(blockmasse.hidden("leer"))
            materials["leer"] = {"texture": self.images.empty}
            kinds.append(CUTOUT)
        method = spec.render or RENDER[max(kinds) if shared is None else max(shared, max(kinds))]
        for m in materials.values():
            m["render_method"] = method
        if not bones:
            return self.nothing()
        geometry = self.shapes.add(hint, bones, culls, display, same)
        return geometry, materials

    def nothing(self) -> tuple:
        """Ein Block, den man nicht sieht: ein kleiner Kasten mit leerem Bild."""
        return (self.shapes.add("leer", [("block", [blockmasse.hidden()])], []),
                {"*": {"texture": self.images.empty, "render_method": "alpha_test_single_sided"}})

    def whole(self, elements: list) -> Element | None:
        """Ein gewöhnlicher voller Würfel? Dann genügt der eingebaute, den das Spiel am schnellsten zeichnet."""
        if len(elements) != 1:
            return None
        e = elements[0]
        if e.turn is not None or e.lo != (0, 0, 0) or e.hi != (16, 16, 16) or len(e.faces) != 6:
            return None
        plain = all(f.uv == natural_uv(side, e.lo, e.hi) and not f.turn for side, f in e.faces.items())
        return e if plain else None

    def look(self, name: str, props: dict, spec) -> Look:
        """Das Aussehen eines Java-Zustands mit genau einem Modell."""
        v = self.variant(name, props)
        colors = spec.colors(props)
        x, y, lock = v.get("x", 0), v.get("y", 0), v.get("uvlock", False)
        model = self.models(v["model"])
        elements = self.elements(v["model"], x, y, True) if lock else self.elements(v["model"])
        hint = v["model"].split("/", 1)[-1].replace("/", "_") + (f"_x{x}" if lock and x else "") + (f"_y{y}" if lock and y else "")
        turn = (0, 0) if lock else ((-x) % 360, (-y) % 360)
        particle = self.images.key((_layer(model.particle),)) if model.particle else None
        elements = spec.reshape(props, elements)
        fire, own = blockspecials.flames(self.images, name, props)
        elements = [*elements, *fire]
        full = self.whole(elements)
        if full:
            geometry, materials = self.full(full, colors, spec, v.get("random"))
        elif self.is_cross(elements):
            face = next(iter(elements[0].faces.values()))
            geometry = {"identifier": "minecraft:geometry.cross"}
            materials = {"*": {"texture": self.images.key(face.layers, colors), "render_method": spec.render or "alpha_test_single_sided",
                               "face_dimming": False, "ambient_occlusion": 0.0}}
        else:
            geometry, materials = self.build(hint, [("block", elements)], colors, spec, shared=1 if own else None, own=own)
            if v.get("random"):
                materials["*"]["isotropic"] = True
        return Look(geometry, materials, turn, particle, any(-0.5 < min(e.lo) < 0 and e.turn is None for e in elements))

    def is_cross(self, elements: list) -> bool:
        """Zwei gekreuzte Flächen mit einem Bild: Dafür hat Bedrock eine eigene, schnelle Form."""
        if len(elements) != 2 or any(e.turn is None for e in elements):
            return False
        images = {(f.layers, f.uv, f.turn) for e in elements for f in e.faces.values()}
        points = np.concatenate([corners(e) for e in elements])
        return (len(images) == 1 and next(iter(images))[1:] == ((0, 0, 16, 16), 0) and sum(len(e.faces) for e in elements) == 4
                and np.allclose(points.min(0), (0.8, 0, 0.8), atol=0.01) and np.allclose(points.max(0), (15.2, 16, 15.2), atol=0.01))

    def full(self, e: Element, colors: dict, spec, random=False) -> tuple:
        faces = {side: (self.images.key(f.layers, colors), f.shade, f.ao) for side, f in e.faces.items()}
        kind = max(self.images.alpha(f.layers, f.uv) for f in e.faces.values())
        method = spec.render or RENDER[kind]
        walls = {faces[s] for s in ("north", "south", "west", "east")}
        common = faces["north"] if len(walls) == 1 else max(faces.values(), key=list(faces.values()).count)
        materials = {}
        for side, face in {"*": common, **faces}.items():
            if side != "*" and face == common and not (random and side in ("up", "down")):
                continue
            texture, shade, ao = face
            materials[side] = {"texture": texture, "render_method": method, **({} if shade else {"face_dimming": False}),
                               **({} if ao else {"ambient_occlusion": 0.0}), **({"isotropic": True} if random and side in ("up", "down") else {})}
        geometry = {"identifier": "minecraft:geometry.full_block"}
        if spec.glass and method != "opaque":
            geometry["culling"] = "kaw:glas"
        if "LeavesBlock" in spec.classes:
            geometry.update(culling="kaw:laub", culling_layer="minecraft:culling_layer.leaves")
        return geometry, materials

    def multipart(self, name: str, states: list, java: list, names: list, domains: dict, spec) -> Look:
        """Blöcke aus Stücken (Zäune, Mauern, Tische): eine Geometrie, je Stück ein Knochen, der nur in seinen Zuständen zu sehen ist."""
        groups, visible, model = [], {}, None
        for i, part in enumerate(self.blockstate(name)["multipart"]):
            apply = part["apply"][i % len(part["apply"])] if isinstance(part["apply"], list) else part["apply"]
            wanted = [_when(part.get("when"), props) for props in java]
            if not any(wanted):
                continue
            model = model or self.models(apply["model"])
            elements = self.elements(apply["model"], apply.get("x", 0), apply.get("y", 0), apply.get("uvlock", False))
            bone = f"p{i}"
            groups.append((bone, elements))
            shown = expression(states, wanted, names, domains)
            if shown is not True:
                visible[bone] = shown
        geometry, materials = self.build(name if name in blockrules.OWN_SHAPES else self.models_hint(name), groups, {}, spec)
        if visible:
            geometry["bone_visibility"] = visible
        return Look(geometry, materials, (0, 0), self.images.key((_layer(model.particle),)) if model.particle else None)

    def models_hint(self, name: str) -> str:
        """Kurzer Name für gemeinsame Formen: „mauer“ statt „medieval_stone_wall“."""
        for ending, hint in (("_wall", "mauer"), ("_fence", "zaun"), ("_pane", "scheibe")):
            if name.endswith(ending):
                return hint
        return name

    # ------------------------------------------------------------------------------------------------ Ein Block
    def block(self, name: str, block: dict) -> None:
        ctx, plan = self.ctx, layout(self.ctx, name)
        spec = blockrules.Spec(ctx, name, block, plan)
        spec.own_look = blockspecials.SPECIAL.get(name)
        states = list(plan.every())
        java = [plan.java(s) for s in states]
        names, domains = list(plan.values), plan.values
        looks = _looks(block)

        parts = [{} for _ in states]
        if "multipart" in self.blockstate(name) and not spec.own_look:
            one = self.multipart(name, states, java, names, domains, spec)
            seen = [one] * len(states)
        else:
            cache = {}
            seen = []
            for props in java:
                key = tuple(sorted((k, v) for k, v in props.items() if k not in spec.unseen))
                if key not in cache:
                    cache[key] = spec.own_look(self, name, props, spec) if spec.own_look else self.look(name, props, spec)
                seen.append(cache[key])
        kinds = {next(iter(s.materials.values()))["render_method"] for s in seen}
        for part, look, props, state in zip(parts, seen, java, states):
            info = looks[tuple(sorted((k, v) for k, v in props.items() if k != "land"))]      # (die Gegend kennt Java nicht als Zustand: blockstates.TINTED)
            part["minecraft:geometry"] = look.geometry if len(look.geometry) > 1 else look.geometry["identifier"]
            # was selbst leuchtet, bekommt wie in Java keine Schatten in den Ecken
            part["minecraft:material_instances"] = look.materials if not info["light"] else {k: {**m, "ambient_occlusion": 0.0} for k, m in look.materials.items()}
            part["minecraft:transformation"] = {"rotation": [look.turn[0], look.turn[1], 0]}
            part["minecraft:collision_box"] = _collision(spec.boxes(props, info["collision"]), look.turn)
            part["minecraft:selection_box"] = _selection(spec.outline(props, info["shape"]), look.turn)
            part["minecraft:light_emission"] = info["light"]
            whole = info["occludes"] and tuple(map(tuple, info["collision"])) == FULL_BOX
            # Bei Würfeln mit einer zweiten Bildschicht (Erze) lässt der Block ein wenig Licht herein, sonst bliebe die Schicht dunkel
            part["minecraft:light_dampening"] = (1 if look.layered else 15) if whole else 1 if "LeavesBlock" in spec.classes else 0
            part["minecraft:redstone_conductivity"] = {"redstone_conductor": bool(whole), "allows_wire_to_step_down": True}
            part["minecraft:loot"] = spec.loot(props)
            part.update(spec.per_state(props, state))
        spec.kinds = kinds
        base = spec.components(self, seen[0], states[0])
        base, cases = _fold(states, parts, names, domains, base, spec.default_values)
        category, more = self.items.add(name, spec, seen[0])
        base.update(more)
        description = {"identifier": f"{MOD}:{name}"}
        if category:
            description["menu_category"] = {"category": category}
        if plan.states:
            description["states"] = plan.states
        if plan.traits:
            description["traits"] = _traits(plan.traits)
        ctx.write("bp", f"blocks/{name}.json", {"format_version": FORMAT, "minecraft:block": {
            "description": description, "components": base, **({"permutations": cases} if cases else {})}})
        spec.finish(self, seen[0])

    def finish(self) -> None:
        self.items.finish()
        self.culling()

    def culling(self) -> None:
        """Verdecken bei Glas und Laub: Zwischen zwei gleichen Blöcken sieht man keine Wände."""
        all_sides = [("block", 0, side, side) for side in NORMALS]
        rules = {"glas": [{"geometry_part": {"bone": b, "cube": i, "face": s}, "direction": d, "condition": "same_block"} for b, i, s, d in all_sides],
                 "laub": [{"geometry_part": {"bone": b, "cube": i, "face": s}, "direction": d, **({"condition": "same_culling_layer"} if s in ("north", "west", "up")
                                                                                             else {})} for b, i, s, d in all_sides]}
        for key, value in rules.items():
            self.ctx.write("rp", f"block_culling/{key}.json", {"format_version": "1.21.80", "minecraft:block_culling_rules": {
                "description": {"identifier": f"kaw:{key}"}, "rules": value}})


def _thin(bones: list) -> bool:
    lo, hi = blockmasse.extent([{"name": bone, "cubes": cubes} for bone, cubes in bones])
    return blockmasse.inside(lo, hi) < 1


def _fitted(groups: list) -> list:
    """Bedrock zeichnet je Block höchstens 30 x 30 x 30 Pixel und nichts, was mehr als 14 über den Block hinausragt (blockmasse.py): Was ein wenig höher ist (Throne,
    Rabenbanner), wird gestaucht, was zu weit ausgreift (das Horn des Glutambosses), zur Mitte hin."""
    if not any(elements for _, elements in groups):
        return groups
    points = np.concatenate([corners(e) for _, elements in groups for e in elements])
    lo, hi = points.min(0), points.max(0)
    base, factor = np.array([8.0, min(lo[1], 0), 8.0]), np.ones(3)
    if hi[1] - lo[1] > 30:
        factor[1] = 29.9 / (hi[1] - lo[1])
    for axis in (0, 2):
        reach = max(8 - lo[axis], hi[axis] - 8)
        if reach > 22 or hi[axis] - lo[axis] > 30:
            factor[axis] = min(21.9 / reach, 29.9 / (hi[axis] - lo[axis]))
    if (factor == 1).all():
        return groups
    put = lambda p: tuple(float(v) for v in base + (np.array(p, float) - base) * factor)  # noqa: E731
    return [(bone, [Element(put(e.lo), put(e.hi), e.faces, put(e.origin), e.turn) for e in elements]) for bone, elements in groups]


def _layer(texture: str):
    from .blockmodels import Layer
    return Layer(texture)


def _when(rule, props: dict) -> bool:
    """Die Bedingungen in multipart: {„north“: „low|tall“}, OR, AND."""
    if rule is None:
        return True
    if "OR" in rule:
        return any(_when(r, props) for r in rule["OR"])
    if "AND" in rule:
        return all(_when(r, props) for r in rule["AND"])
    return all(props.get(k) in str(v).split("|") for k, v in rule.items())


def _looks(block: dict) -> dict:
    """Zustand (sortierte Paare) -> Form, Licht, Deckkraft aus dem Export."""
    out = {}
    for entry in block["looks"]:
        for state in entry.get("states", [None]):
            if state is None:
                return _Always(entry)
            out[tuple(sorted(state.items()))] = entry
    return out


class _Always(dict):
    def __init__(self, entry):
        super().__init__()
        self.entry = entry

    def __getitem__(self, key):
        return self.entry


def _back(box, turn) -> list:
    """Ein Kasten aus der Welt, zurückgedreht in die Lage vor der Drehung des Blocks (die dreht Bedrock dann wieder mit)."""
    if turn == (0, 0):
        return list(box)
    m = np.rint(rotation(turn[0], turn[1], 0))
    a, b = ((np.array(box[i:i + 3], float) - 8) @ m + 8 for i in (0, 3))
    return [*np.minimum(a, b), *np.maximum(a, b)]


def _collision(boxes, turn):
    out = []
    for box in boxes:
        lo, hi = np.maximum(box[:3], 0), np.minimum(box[3:], (16, 24, 16))
        if (hi - lo > 1e-6).all():
            b = [_r(v) for v in _back([*lo, *hi], turn)]
            out.append({"min": [_i(v) for v in b[:3]], "max": [_i(v) for v in b[3:]]})
    if not out:
        return False
    if out == [{"min": [0, 0, 0], "max": [16, 16, 16]}]:
        return True
    return sorted(out, key=json.dumps)[:32]


def _selection(boxes, turn):
    """Der Umriss: ein Kasten um alles. (In Bedrock zählt x hier wie in der Geometrie: gespiegelt von der Mitte aus.)"""
    boxes = [b for b in boxes if b != "?"]
    if not boxes:
        return False
    lo = np.clip(np.min([b[:3] for b in boxes], 0), 0, 16)
    hi = np.clip(np.max([b[3:] for b in boxes], 0), 0, 16)
    if (hi - lo <= 1e-6).any():
        return True
    b = [_r(v) for v in _back([*lo, *hi], turn)]
    if b == [0, 0, 0, 16, 16, 16]:
        return True
    return {"origin": [_i(_r(8 - b[3])), _i(b[1]), _i(_r(b[2] - 8))], "size": [_i(_r(b[k + 3] - b[k])) for k in range(3)]}


def _i(v: float):
    return int(v) if v == int(v) else v


def _traits(traits: dict) -> dict:
    out = {}
    for name, value in traits.items():
        value = dict(value)
        if value.get("y_rotation_offset") == 0:
            value.pop("y_rotation_offset")
        out[name] = value
    return out


def _fold(states: list, parts: list, names: list, domains: dict, base: dict, defaults: dict) -> tuple:
    """Trennt, was immer gilt, von dem, was vom Zustand abhängt, und schreibt dafür möglichst wenige Fälle."""
    base, cases = dict(base), {}
    for component in dict.fromkeys(k for part in parts for k in part):
        values = [json.dumps(part.get(component), sort_keys=True) for part in parts]
        # fehlt der Baustein in manchen Zuständen, bleibt er im Allgemeinen weg: Ein Fall kann nichts entfernen, nur ergänzen
        common = "null" if "null" in values else max(dict.fromkeys(values), key=values.count)
        if common != "null" and json.loads(common) != defaults.get(component):
            base[component] = json.loads(common)
        if len(set(values)) == 1:
            continue
        needed = _depends(states, values, names)
        for value in dict.fromkeys(values):
            if value == common:
                continue
            combos = sorted({tuple(s[n] for n in needed) for s, v in zip(states, values) if v == value}, key=str)
            for box in _cover(combos, needed, domains):
                cases.setdefault(_condition(box, domains), {})[component] = json.loads(value)
    return base, [{"condition": c, "components": v} for c, v in cases.items()]


def run(ctx):
    maker = Maker(ctx)
    for full, block in ctx.blocks.items():
        maker.block(full.split(":")[1], block)
    maker.finish()
    ctx.report(f"{len(ctx.blocks)} Blöcke, {sum(layout(ctx, name).count for name in ctx.blocks)} Zustände, {len(maker.shapes._names)} Formen")

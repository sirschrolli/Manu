"""Die Herrscher und Truppen der Reiche, wie sie in Java seit 2.0 aussehen: Modelle, Farben, Bewegungen und wie das Gerät sie mischt.

Was gerade geschieht, sagt je Wesen eine Eigenschaft: `kingdomsatwar:zug`, die Nummer der laufenden Bewegung (0: keine). Sie steht für zwei gleiche Reihen von
Bewegungen, damit eine in die nächste übergehen kann und auch zweimal dieselbe von vorn beginnt: 1 bis 70 die erste Reihe, 71 bis 140 die zweite; das Script nimmt
sie abwechselnd. Darunter mischt das Gerät selbst Stehen, Gehen, Zurückweichen und Rennen nach dem Weg, den das Wesen wirklich zurücklegt, und dreht den Kopf.

Die Nummern der Bewegungen, ihre Zeiten (wann ein Hieb trifft, wie weit er trägt) und was jeder Herrscher und jeder Krieger tragen kann, stehen für die Scripts in
data/reiche.js."""
import json
import re

import numpy as np
from PIL import Image

from . import heraldry, javageo, reichskleider, reichsleute
from .reichskleider import Coded, Figure, Sheet, arms, dye, fine, save, wardrobe
from .rig import rnd

STEP = 58

ROOT = "assets/kingdomsatwar"
#: So viele Bewegungen hat eine Reihe höchstens; so lange (Sekunden) dauert ein Übergang (RulerAnimator.FADE)
ROW, FADE = 70, 0.2
WAYS = ("geht", "weicht", "links", "rechts", "rennt")
STILL = {name + two for name in ("steht", *WAYS) for two in ("", "2")}
P = "query.property('kingdomsatwar:{}')".format

# ------------------------------------------------------------------------------------------- Herrscher
#: Die Gestalten in der Reihenfolge von RulerLook; die ersten vier tragen feste Farben
LORDS = ("harald", "morwen", "kasimir", "ansgar", "knight", "brute", "fencer", "fox")
GREAT = 4
RANKS = ("barony", "county", "march", "principality", "duchy", "kingdom")
#: Die Burgentwürfe in fester Reihenfolge (Eigenschaft kingdomsatwar:wappen); das eigene Heer steht nicht darin
DESIGNS = ("eisenmark", "rabenstein", "dornfels", "silberau", *(f"r{n}" for n in range(16)))
#: Haut, Haar, Augen, Stahl, Beschläge, Leder, Riemen, Pelz und Stein der kleineren Herrscher: Sätze, die zueinander passen. Java würfelt jedes für sich.
SETS = [dict(zip(("hair", "skin", "eye", "steel", "trim", "leather", "hide", "fur", "gem"), row.split())) for row in (
    "blond fair blue bright silver brown brown bear sapphire", "brown ruddy brown blue gold black black wolf ruby", "black tan amber dark bronze red black black topaz",
    "red pale green bright gold green tan fox emerald", "chestnut fair grey blue silver tan brown white amethyst", "grey ruddy blue bright bronze brown black wolf ruby",
    "white pale grey dark gold black black white amethyst")]


class Scene:
    """Was beide, Herrscher und Truppen, für ein Wesen zusammentragen."""

    def __init__(self, ctx):
        self.ctx, self.animations, self.controllers, self.renders, self.models = ctx, {}, {}, {}, []


def numbers(motion) -> dict:
    """Nummer jeder Bewegung, die keine des Gehens ist (ab 1)."""
    names = [name for name in motion.clips if name not in STILL]
    if len(names) > ROW:
        raise ValueError(f"{motion.name}: {len(names)} Bewegungen, höchstens {ROW}")
    return {name: i for i, name in enumerate(names, 1)}


def clips(scene, key, motion, rest, mark) -> dict:
    """Alle Bewegungen einer Kampfart. `mark`: Anfang ihrer Kurznamen am Wesen. Gibt { Kurzname: voller Name } zurück."""
    out = {}

    def put(name, value):
        scene.animations[f"animation.kaw.reich.{key}.{name}"] = value
        out[mark + name] = f"animation.kaw.reich.{key}.{name}"
    legs = lambda bone: bool(reichsleute.LEGS.fullmatch(bone))  # noqa: E731
    for name, clip in motion.clips.items():
        # die Ketten der heilen und der gebrochenen Rüstung: Hat eine Bewegung für jede Phase eine Fassung, genügt ihr die eigene
        phases = 2 if name.endswith("2") else 1 if name + "2" in motion.clips else 3
        chains = [c for c in motion.chains if c[1] & phases]
        if name in STILL:
            value = reichsleute.animation(motion, clip, rest, chains)
            if not name.startswith("steht"):
                value["anim_time_update"] = f"variable.schritt * {rnd(clip.seconds, 3)}"
            put(name, value)
            if name in ("geht", "geht2"):
                put(name + "_beine", {**{k: v for k, v in value.items() if k != "bones"}, "bones": {b: c for b, c in value["bones"].items() if legs(b.removesuffix("_0"))}})
        elif reichsleute.GUARDS.fullmatch(name):
            put(name, reichsleute.animation(motion, clip, rest, chains, lambda b: not legs(b)))
            put(name + "_beine", reichsleute.animation(motion, clip, rest, [], legs))
        else:
            put(name, reichsleute.animation(motion, clip, rest, chains))
    # der Kopf folgt dem Ziel: vier Zehntel der Hals, den Rest er selbst
    yaw, nod = "math.clamp(query.target_y_rotation + variable.hals, -60, 60) * variable.blick", "math.clamp(query.target_x_rotation, -35, 35) * variable.blick"
    put("blick", {"loop": True, "bones": {"neck_0": {"rotation": [f"0.4 * {nod}", f"0.4 * {yaw}", 0]}, "head_0": {"rotation": [f"0.6 * {nod}", f"0.6 * {yaw}", 0]}}})
    return out


def rows(scene, name, motion, mark, number) -> list:
    """Die beiden Reihen einer Kampfart als Steuerungen; gibt ihre Namen zurück."""
    out = []
    for row, first in (("a", 0), ("b", ROW)):
        states = {"ruh": {"transitions": [{clip: f"variable.zug == {first + n}"} for clip, n in number.items()], "blend_transition": FADE, "blend_via_shortest_path": True}}
        for clip, n in number.items():
            play = [mark + clip] + ([{f"{mark}{clip}_beine": "1 - variable.geht"}] if reichsleute.GUARDS.fullmatch(clip) else [])
            states[clip] = {"animations": play, "transitions": [{"ruh": f"variable.zug != {first + n}"}], "blend_transition": FADE, "blend_via_shortest_path": True}
        scene.controllers[f"controller.animation.kaw.reich.{name}.{row}"] = {"initial_state": "ruh", "states": states}
        out.append(f"controller.animation.kaw.reich.{name}.{row}")
    return out


def gait(motion, mark) -> list:
    """Stehen und Gehen mit ihren Gewichten (die Rechnung dazu steht in `before`)."""
    out = []
    for two, whole in (("", "variable.heil"), ("2", "variable.wund")):
        have = lambda name: name + two if name + two in motion.clips else name  # noqa: E731,B023
        runs = "rennt" + two in motion.clips
        out.append({mark + have("steht"): f"{whole} * (1 - variable.geht)"})
        out.append({mark + have("geht"): f"{whole} * variable.geht * variable.vor" + (" * (1 - variable.renn)" if runs else "")})
        for name, way in (("weicht", "rueck"), ("links", "links"), ("rechts", "rechts")):
            out.append({mark + have(name): f"{whole} * variable.geht * variable.{way}"})
        if runs:
            out.append({f"{mark}rennt{two}": f"{whole} * variable.geht * variable.vor * variable.renn"})
    out.append({f"{mark}geht_beine": "variable.tat * variable.geht * variable.deckt"})
    # gibt es keine eigene Fassung für die zweite Haltung, stünde dieselbe Bewegung zweimal da: Dann zählen beide Gewichte zusammen
    merged = {}
    for entry in out:
        (name, weight), = entry.items()
        merged[name] = f"{merged[name]} + {weight}" if name in merged else weight
    return [{name: weight} for name, weight in merged.items()]


def strides(motion, scale) -> list:
    """Blöcke je Doppelschritt beim Gehen, Weichen, Links- und Rechtsgehen und Rennen – erst heil, dann mit gebrochener Rüstung (oder im Kampf)."""
    out = []
    for two in ("", "2"):
        for name in WAYS:
            clip = motion.clips.get(name + two) or motion.clips.get(name) or motion.clips["geht"]
            out.append(rnd(max(0.4, clip.stride * scale), 3))
    return out


def before(stride: str, wund: str, deckt: str, soft: bool) -> list:
    """Was das Gerät je Bild ausrechnet, ehe es die Bewegungen mischt. `stride`: Länge eines Doppelschritts in Blöcken; `wund`: zweite Haltung?; `deckt`: Nummern der
    Bewegungen, bei denen die Beine weitergehen; `soft`: geht weich in die zweite Haltung über."""
    ease = "math.min(1, 7 * query.delta_time)"
    way = lambda name, n: f"variable.{name} = variable.{name} + (({P('gang')} == {n}) - variable.{name}) * {ease};"  # noqa: E731
    return [
        f"variable.zug = {P('zug')};", f"variable.nr = variable.zug > {ROW} ? variable.zug - {ROW} : variable.zug;",
        "variable.zeit = variable.zug == variable.zug0 ? variable.zeit + query.delta_time : 0;", "variable.zug0 = variable.zug;",
        f"variable.tat = math.clamp(variable.tat + (variable.zug ? {rnd(1 / FADE, 2)} : {-rnd(1 / FADE, 2)}) * query.delta_time, 0, 1);",
        f"variable.wut = variable.wut + ({wund} - variable.wut) * {ease};" if soft else f"variable.wut = {wund};",
        "variable.wund = (1 - variable.tat) * variable.wut;", "variable.heil = 1 - variable.tat - variable.wund;",
        "variable.geht = math.clamp(query.modified_move_speed * 5, 0, 1);", "variable.renn = math.clamp((query.modified_move_speed - 0.68) * 4.2, 0, 1);",
        way("vor", 0), way("rueck", 1), way("links", 2), way("rechts", 3),
        f"variable.schritt = math.mod(variable.schritt + math.max(0, query.modified_distance_moved - variable.weg) * 0.25 / ({stride}), 1);", "variable.weg = query.modified_distance_moved;",
        f"variable.deckt = {deckt};",
        f"variable.hals = variable.hals + ({P('neck')} - variable.hals) * math.min(1, 8 * query.delta_time);"]


START = [f"variable.{name} = {value};" for name, value in (("zug0", 0), ("zeit", 0), ("tat", 0), ("wut", 0), ("vor", 1), ("rueck", 0), ("links", 0), ("rechts", 0), ("schritt", 0), ("weg", 0),
                                                           ("hals", 0), ("blick", 0))]


def mix(values: list) -> str:
    """Die Schrittlänge aus den Gewichten der Gangarten."""
    a, b, c, d, e = values
    ahead = str(a) if a == e else f"({a} + {rnd(e - a, 3)} * variable.renn)"
    if a == b == c == d:
        return ahead
    return f"math.max(0.4, variable.vor * {ahead} + variable.rueck * {b} + variable.links * {c} + variable.rechts * {d})"


def shown(parents: dict, rules: dict, bones) -> list:
    """Welche Knochen wann zu sehen sind. Ein verborgenes Teil verbirgt in Bedrock nicht, was an ihm hängt: Darum gilt für jeden, was für alle über ihm gilt."""
    out = [{"*": True}]
    for bone in bones:
        tests, up = [], bone
        while up:
            for test in rules.get(up, ()):
                if test not in tests:
                    tests.append(test)
            up = parents.get(up)
        if tests:
            out.append({bone: " && ".join(tests) if len(tests) > 1 else tests[0]})
    return out


def during(motion, number, bone, plus=False) -> str:
    """Zu welchen Zeiten welcher Bewegungen ein Teil verschwindet (mit `plus`: erscheint), als Bedingung – oder leer."""
    spans = {}
    for clip in motion.clips.values():
        for name, start, end in clip.hides:
            if name == ("+" + bone if plus else bone) and clip.name in number:
                spans.setdefault((start, end if end < clip.ticks - 0.01 else None), []).append(number[clip.name])
    out = []
    for (start, end), clips_ in sorted(spans.items(), key=str):
        which = " || ".join(f"variable.nr == {n}" for n in clips_)
        when = [f"({which})" if len(clips_) > 1 else which] + ([f"variable.zeit >= {rnd(start / 20, 3)}"] if start > 0.01 else []) + ([f"variable.zeit < {rnd(end / 20, 3)}"] if end is not None else [])
        out.append(" && ".join(when))
    return " || ".join(f"({x})" for x in out) if len(out) > 1 else out[0] if out else ""


# ------------------------------------------------------------------------------------------- Herrscher: Bau
#: Klassen der Rüstung nach dem Rang (lords.json: Freiherr 1, Graf und Markgraf 2, darüber 3)
CLASS = {(1, 1): "variable.rang < 1", (2, 2): "variable.rang > 0 && variable.rang < 3", (3, 3): "variable.rang > 2", (1, 2): "variable.rang < 3", (2, 3): "variable.rang > 0"}


def java(ctx, path) -> str:
    return (ctx.main.parent / f"java/io/github/sirschrolli/kingdomsatwar/{path}.java").read_text(encoding="utf-8")


def ruler_values(ctx) -> dict:
    """Maße, Tempo und Klang der acht Gestalten (RulerLook)."""
    out = {}
    row = re.compile(r'^    [A-Z]+\("(\w+)", ([\d.]+)f, ([\d.]+), ([\d.]+), ([\d.]+)f, ([\d.]+), ([\d.]+)f, 0x(\w+), \(\) -> ModSounds\.(\w+)\.get\(\), ([\d.]+)f\)', re.M)
    for m in row.finditer(java(ctx, "entity/realm/ruler/RulerLook")):
        name, *values = m.groups()
        out[name] = dict(zip(("scale", "walk", "run", "turn", "distance", "poise"), map(float, values[:6])), color=int(values[6], 16), swing=values[7].lower(), pitch=float(values[8]))
    if tuple(out) != LORDS:
        raise ValueError(f"RulerLook: {tuple(out)}")
    return out


def ruler_times(ctx) -> dict:
    """Die Zeiten aller Bewegungen (RulerTimes): Gestalt -> Bewegung -> [Ticks, Schleife, Schrittlänge, { Zeichen: Ticks }, Weg nach vorn je Tick]."""
    out = {}
    numbers_ = lambda text: [rnd(float(x.strip().rstrip("F")), 3) for x in text.split(",") if x.strip()]  # noqa: E731
    for name, body in re.findall(r"private static List<Move> (\w+)\(\) \{(.*?)\n    \}", java(ctx, "entity/realm/ruler/RulerTimes"), re.S):
        out[name] = {}
        for clip, ticks, loop, stride, marks, way in re.findall(r'new Move\("(\w+)", ([\d.]+)F, (true|false), ([\d.]+)F, Map\.of\((.*?)\), new float\[\] \{([^}]*)\}\)', body):
            out[name][clip] = [rnd(float(ticks), 2), int(loop == "true"), rnd(float(stride), 3), {k: numbers_(v) for k, v in re.findall(r'"(\w+)", new float\[\] \{([^}]*)\}', marks)}, numbers_(way)]
    return out


def shining(base, glow) -> np.ndarray:
    """Was leuchtet, steht halb durchsichtig im selben Bild (wie Pictures.glowing in entity_looks.py): Das spart einen zweiten Durchgang."""
    b, g = base.astype(float), glow.astype(float)
    light = g[..., :3] * (g[..., 3:] / 255)
    strength = light.max(-1, keepdims=True) / 255
    strength[strength < 0.05] = 0
    rgb = np.clip(b[..., :3] * (1 - strength) + np.minimum(b[..., :3] * 0.35 + light, 255) * strength, 0, 255)
    alpha = np.where(b[..., 3:] > 127, np.maximum(255 * (1 - strength * 0.97), 3), 0)
    return np.concatenate([np.where(alpha > 0, rgb, 0), alpha], -1).round().astype(np.uint8)


def lords(scene) -> dict:
    """Das Wesen kingdomsatwar:realm_lord in acht Gestalten. Gibt zurück, was die Scripts davon wissen müssen."""
    ctx, data = scene.ctx, json.loads(scene.ctx.source(f"{ROOT}/ruler/lords.json").read_text(encoding="utf-8"))
    values, times = ruler_values(ctx), ruler_times(ctx)
    emblems, coats, info = heraldry.Emblems(ctx), heraldry.coats(ctx), designs(ctx)
    look = {"textures": {}, "geometry": {}, "animations": {}, "render": [], "materials": {"default": "entity_alphatest", "glow": "entity_emissive_alpha"}}
    out, states, decks, steps = {}, {}, [], []
    cloths = {d: arms(data, emblems, coats[d], info[d]["field"]) for d in DESIGNS}
    for i, name in enumerate(LORDS):
        motion = reichsleute.Motion(ctx.source(f"{ROOT}/ruler/{name}.moves"))
        rest, number, mark = reichsleute.stance(motion), numbers(motion), name[0:2] + "_"
        geom = name.capitalize() + "Geometry"
        text = java(ctx, f"client/model/geom/{geom}")
        size = [int(re.search(rf"TEXTURE_{side} = (\d+)", text).group(1)) for side in ("WIDTH", "HEIGHT")]
        parts = reichsleute.rigged(javageo.parts(ctx, geom), rest)
        parents = {p["name"]: p.get("parent") for p in parts}
        rules = {**{b: ["!variable.bruch"] for b in motion.whole}, **{b: ["variable.bruch"] for b in motion.broken}}
        for bone in {b for clip in motion.clips.values() for b, _, _ in clip.hides}:
            rules.setdefault(bone, []).append(f"!({during(motion, number, bone)})")
        when = f"variable.look == {i}"
        if i < GREAT:
            geometry(scene, f"reich_{name}", parts, size)
            look["geometry"][name] = f"geometry.kaw.reich_{name}"
            glow = ctx.source(f"{ROOT}/textures/entity/ruler/{name}_glow.png")
            for state in ("", "_broken"):
                pixels = np.array(Image.open(ctx.source(f"{ROOT}/textures/entity/ruler/{name}{state}.png")).convert("RGBA"))
                if glow:
                    pixels = shining(pixels, np.array(Image.open(glow).convert("RGBA")))
                look["textures"][f"{name}{state}"] = save(ctx, f"textures/kaw/entity/reich/{name}{state}", pixels, None if glow else 255)
            full = [p["name"] for p in parts if p["cubes"]]
            scene.renders[f"controller.render.kaw.reich.{name}"] = {
                "arrays": {"textures": {"Array.bild": [f"Texture.{name}", f"Texture.{name}_broken"]}}, "geometry": f"Geometry.{name}",
                "materials": [{"*": "Material.glow" if glow else "Material.default"}], "textures": ["Array.bild[variable.bruch]"], "part_visibility": shown(parents, rules, full)}
            look["render"].append({f"controller.render.kaw.reich.{name}": when})
        else:
            choice = data["looks"][name]
            for n, face in enumerate(choice["faces"]):
                rules.setdefault("face_" + face, []).append(f"variable.gesicht == {n}")
            for n, hair in enumerate(choice["hair"]):
                rules.setdefault("hair_" + hair, []).append(f"variable.haar == {n}")
                rules.setdefault(f"hair_{hair}_top", []).append("!variable.helm")
            for n, beard in enumerate(choice["beard"], 1):
                rules.setdefault("beard_" + beard, []).append(f"variable.bart == {n}")
            for n, rank in enumerate(RANKS):
                rules.setdefault("crown_" + rank, []).append(f"variable.rang == {n}")
            for bone, span in choice["classes"].items():
                rules.setdefault(bone, []).append(CLASS[tuple(span)])
            for bone in choice["regal"]:
                rules.setdefault(bone, []).append("variable.rang > 3")
            for bone in choice["helm"]:
                rules.setdefault(bone, []).append("variable.helm")
            pictures = [Coded(ctx, data, f"ruler/{name}{state}") for state in ("", "_broken")]
            figure = Figure(parts, size, pictures[0].a.shape[1] / size[0])
            for layer in ("rest", "stoff"):
                sheet = Sheet()
                masks = [p.stuff if layer == "stoff" else p.seen & ~p.stuff for p in pictures]
                figure.fill(sheet, masks[0] | masks[1])
                sheet.pack()
                file, full = figure.geometry(f"geometry.kaw.reich_{name}_{layer}", sheet)
                ctx.write("rp", f"models/entity/reich_{name}_{layer}.geo.json", file)
                look["geometry"][f"{name}_{layer}"] = f"geometry.kaw.reich_{name}_{layer}"
                table = []
                variants = SETS if layer == "rest" else DESIGNS
                for n, variant in enumerate(variants):
                    chosen = variant if layer == "rest" else {**SETS[0], **{k: dye(data, info[variant][v]) for k, v in (("field", "field"), ("charge", "charge"), ("border", "accent"))}}
                    for state, picture, mask in zip("hb", pictures, masks):
                        key = f"{name}_{layer[0]}{n}{state}"
                        pixels = sheet.cut(picture.paint(chosen, cloths.get(variant) if layer == "stoff" else None), mask)
                        look["textures"][key] = save(ctx, f"textures/kaw/entity/reich/{key}", pixels, 200 if layer == "rest" else 96)
                        table.append(f"Texture.{key}")
                pick = "variable.satz" if layer == "rest" else "variable.wappen"
                scene.renders[f"controller.render.kaw.reich.{name}_{layer}"] = {
                    "arrays": {"textures": {"Array.bild": table}}, "geometry": f"Geometry.{name}_{layer}", "materials": [{"*": "Material.default"}],
                    "textures": [f"Array.bild[{pick} * 2 + variable.bruch]"], "part_visibility": shown(figure.parent, rules, [b["name"] for b, _ in figure.bones if b["name"] in full])}
                look["render"].append({f"controller.render.kaw.reich.{name}_{layer}": when})
        look["animations"].update(clips(scene, name, motion, rest, mark))
        for row, controller in zip("ab", rows(scene, name, motion, mark, number)):
            look["animations"][f"{mark}reihe_{row}"] = controller
        states[name] = {"animations": [*gait(motion, mark), f"{mark}reihe_a", f"{mark}reihe_b", f"{mark}blick"],
                        "transitions": [{other: f"variable.look == {n}"} for n, other in enumerate(LORDS) if other != name]}
        guards = [f"variable.nr == {n}" for clip, n in number.items() if reichsleute.GUARDS.fullmatch(clip)]
        still = [f"variable.nr == {n}" for clip, n in number.items() if clip in ("taumelt", "kniet_nieder", "kniet", "faellt", "bruch", "steht_auf")]
        decks.append((" || ".join(guards) or "0", " || ".join(still)))
        way = strides(motion, values[name]["scale"])
        steps.append((mix(way[:5]), mix(way[5:])))
        if list(times[name]) != list(motion.clips):
            raise ValueError(f"RulerTimes und {name}.moves passen nicht zusammen")
        out[name] = {**values[name], "clips": {clip: [number.get(clip, 0), *times[name][clip]] for clip in motion.clips}}
        if i >= GREAT:
            out[name].update({k: data["looks"][name][k] for k in ("faces", "hair", "beard")})
    scene.controllers["controller.animation.kaw.reich.lord"] = {"initial_state": LORDS[0], "states": states}
    choose = lambda rows_: "".join(f"variable.look == {n} ? ({row}) : " for n, row in enumerate(rows_[:-1])) + f"({rows_[-1]})"  # noqa: E731
    stride = choose([f"variable.bruch ? {b} : {a}" if a != b else a for a, b in steps])
    look["animations"]["reich"] = "controller.animation.kaw.reich.lord"
    look["before"] = [f"variable.look = {P('gestalt')};", f"variable.bruch = {P('bruch')};",
                      *(f"variable.{k} = {P(k)};" for k in ("gesicht", "haar", "bart", "rang", "satz", "wappen")), f"variable.helm = {P('helm')} && !variable.bruch;",
                      *before(stride, "variable.bruch", choose([d for d, _ in decks]), False),
                      f"variable.blick = variable.blick + ((variable.zug ? ({choose([s for _, s in decks])} ? 0 : 0.3) : 0.85) - variable.blick) * math.min(1, 8 * query.delta_time);"]
    look["scale"] = choose([str(values[name]["scale"]) for name in LORDS]).replace("(", "").replace(")", "")
    client(scene, "realm_lord", look, ["reich"])
    return out


def designs(ctx) -> dict:
    """Farben der Burgentwürfe: { Entwurf: { field, charge, accent } } (aus den aufgezeichneten Bauwerken)."""
    import tarfile
    from io import TextIOWrapper

    from .common import BEDROCK
    out = {}
    with tarfile.open(BEDROCK / "export/bauwerke.tar.xz") as archive:
        for member in archive:
            if member.name.startswith("./castle/") and member.name.endswith(".json"):
                out[member.name[9:-5]] = json.load(TextIOWrapper(archive.extractfile(member), "utf-8"))["info"]
    return out


def geometry(scene, name, parts, size) -> None:
    """Ein Modell, das sein Bild behält."""
    from . import rig
    file, _ = rig.geometry(f"geometry.kaw.{name}", parts, size)
    file["minecraft:geometry"][0]["description"].update(BOUNDS)
    scene.ctx.write("rp", f"models/entity/{name}.geo.json", file)


#: Waffen und Umhänge ragen weit hinaus; was aus diesem Kasten ragt, verschwindet am Bildrand mit
BOUNDS = {"visible_bounds_width": 7, "visible_bounds_height": 5, "visible_bounds_offset": [0, 1.5, 0]}


def client(scene, name, look, animate) -> None:
    """Schreibt, wie das Gerät ein Wesen zeichnet."""
    description = {"identifier": f"kingdomsatwar:{name}", "min_engine_version": "1.26.0", "materials": look["materials"], "textures": look["textures"], "geometry": look["geometry"],
                   "animations": look["animations"], "scripts": {"initialize": START + look.get("start", []), "pre_animation": look["before"], "animate": animate,
                                                                 **({"scale": look["scale"]} if look.get("scale") else {})},
                   "render_controllers": look["render"]}
    scene.ctx.rewrite("rp", f"entity/{name}.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": description}})


def finish(scene) -> None:
    ctx = scene.ctx
    groups = {}
    for name, animation in scene.animations.items():
        groups.setdefault(name.split(".")[3], {})[name] = animation
    for key, some in groups.items():
        ctx.write("rp", f"animations/reich_{key}.animation.json", {"format_version": "1.8.0", "animations": some})
    ctx.write("rp", "animation_controllers/reich.animation_controllers.json", {"format_version": "1.10.0", "animation_controllers": scene.controllers})
    ctx.write("rp", "render_controllers/reich.render_controllers.json", {"format_version": "1.10.0", "render_controllers": scene.renders})


def run(ctx):
    scene = Scene(ctx)
    data = {"LORDS": lords(scene)}
    finish(scene)
    ctx.write("bp", "scripts/data/reiche.js", "// Erzeugt von tools/kaw/reiche.py: Bewegungen der Herrscher und Truppen (Nummer, Ticks, Schleife, Schrittlänge, Zeichen, Weg) und was sie tragen können.\n"
              + "".join(f"export const {k} = {json.dumps(v, separators=(',', ':'), ensure_ascii=False)};\n" for k, v in data.items()))
    ctx.report(f"{len(scene.animations)} Bewegungen, {len(scene.renders)} Schichten")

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

from . import heraldry, javageo, reichskleider, reichsleute, reichstiere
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


class Once(dict):
    """Jeder Name nur einmal: Es gibt den Ritter als Herrscher und den Ritter als Truppe."""

    def __setitem__(self, key, value):
        if key in self:
            raise ValueError(f"zweimal vergeben: {key}")
        super().__setitem__(key, value)


class Scene:
    """Was beide, Herrscher und Truppen, für ein Wesen zusammentragen."""

    def __init__(self, ctx):
        self.ctx, self.animations, self.controllers, self.renders = ctx, Once(), Once(), Once()


def swept(motion, scale=1.0, count=None) -> dict:
    """Die Leuchtspuren der Hiebe: { Bewegung: Knochen }."""
    out = {name: reichsleute.sweeps(motion, clip, scale, count) for name, clip in motion.clips.items() if name not in STILL and not reichsleute.GUARDS.fullmatch(name)}
    return {name: bones for name, bones in out.items() if bones}


def numbers(motion, bright=()) -> dict:
    """Nummer jeder Bewegung, die keine des Gehens ist (ab 1) – die mit einer Leuchtspur zuerst, dann genügt ein Vergleich, um zu wissen, ob eine zu zeichnen ist."""
    names = sorted((name for name in motion.clips if name not in STILL), key=lambda name: name not in bright)
    if len(names) > ROW:
        raise ValueError(f"{motion.name}: {len(names)} Bewegungen, höchstens {ROW}")
    return {name: i for i, name in enumerate(names, 1)}


def clips(scene, key, motion, rest, mark, bright) -> dict:
    """Alle Bewegungen einer Kampfart. `mark`: Anfang ihrer Kurznamen am Wesen, `bright`: ihre Leuchtspuren. Gibt { Kurzname: voller Name } zurück."""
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
            value = reichsleute.animation(motion, clip, rest, chains)
            value["bones"].update(bright.get(name, {}))
            put(name, value)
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
                                                           ("hals", 0), ("blick", 0), ("geht", 0), ("renn", 0))]


def mix(values: list) -> str:
    """Die Schrittlänge aus den Gewichten der Gangarten."""
    a, b, c, d, e = values
    ahead = str(a) if a == e else f"({a} + {rnd(e - a, 3)} * variable.renn)"
    if a == b == c == d:
        return ahead
    return f"math.max(0.4, variable.vor * {ahead} + variable.rueck * {b} + variable.links * {c} + variable.rechts * {d})"


def trail(scene, look, key, color, count, pick="0") -> None:
    """Eine Schicht für die Leuchtspuren: dieselben Blätter für alle, je Gestalt ein winziges Bild in ihrer Farbe (vom Heft, durchsichtig, zur Spitze, hell)."""
    source = np.array(Image.open(scene.ctx.source(f"{ROOT}/textures/entity/ruler/trail.png")).convert("RGBA"))
    along = np.array(Image.fromarray(source[::-1, 4:5, 3]).resize((1, 16), Image.BOX))[:, 0] * 0.8
    pixels = np.zeros((16, 16, 4), np.uint8)
    pixels[..., :3], pixels[..., 3] = [color >> 16 & 255, color >> 8 & 255, color & 255], along
    look["textures"][f"spur_{key}"] = save(scene.ctx, f"textures/kaw/entity/reich/spur_{key}", pixels)
    look["geometry"].setdefault("spur", f"geometry.kaw.reich_spur{count}")
    look["materials"]["spur"] = "entity_alphablend"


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
    out, states, decks, steps, shine = {}, {}, [], [], []
    cloths = {d: arms(data, emblems, coats[d], info[d]["field"]) for d in DESIGNS}
    for i, name in enumerate(LORDS):
        motion = reichsleute.Motion(ctx.source(f"{ROOT}/ruler/{name}.moves"))
        bright = swept(motion, values[name]["scale"], 3)
        rest, number, mark = reichsleute.stance(motion), numbers(motion, bright), name[0:2] + "_"
        trail(scene, look, name, {"harald": 0xFFF1DC, "morwen": 0xFFD9DC, "kasimir": 0xFFE7B0, "ansgar": 0xE4F6FF}.get(name, 0xFFFFFF), 3)
        shine.append(len(bright))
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
            full = geometry(scene, f"reich_{name}", parts, size, reichsleute.living(motion) | set(rules))
            look["geometry"][name] = f"geometry.kaw.reich_{name}"
            glow = ctx.source(f"{ROOT}/textures/entity/ruler/{name}_glow.png")
            for state in ("", "_broken"):
                pixels = np.array(Image.open(ctx.source(f"{ROOT}/textures/entity/ruler/{name}{state}.png")).convert("RGBA"))
                if glow:
                    pixels = shining(pixels, np.array(Image.open(glow).convert("RGBA")))
                look["textures"][f"{name}{state}"] = save(ctx, f"textures/kaw/entity/reich/{name}{state}", pixels, None if glow else 255)
            scene.renders[f"controller.render.kaw.reich.{name}"] = {
                "arrays": {"textures": {"Array.bild": [f"Texture.{name}", f"Texture.{name}_broken"]}}, "geometry": f"Geometry.{name}",
                "materials": [{"*": "Material.glow" if glow else "Material.default"}], "textures": ["Array.bild[variable.bruch]"], "part_visibility": shown(parents, rules, [p["name"] for p in parts if p["name"] in full])}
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
                file, full = figure.geometry(f"geometry.kaw.reich_{name}_{layer}", sheet, reichsleute.living(motion) | set(rules))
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
        look["animations"].update(clips(scene, name, motion, rest, mark, bright))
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
    # (was noch von der vorigen Bewegung übrig ist, vergeht im Übergang – erst danach dürfen die Blätter zu sehen sein)
    scene.renders["controller.render.kaw.reich.spur_lord"] = {
        "arrays": {"textures": {"Array.spur": [f"Texture.spur_{name}" for name in LORDS]}}, "geometry": "Geometry.spur", "materials": [{"*": "Material.spur"}],
        "textures": ["Array.spur[variable.look]"], "ignore_lighting": True}
    look["render"].append({"controller.render.kaw.reich.spur_lord": f"variable.zeit > {FADE} && variable.nr > 0 && variable.nr <= ({choose([str(n) for n in shine])})"})
    for count in (1, 2, 3):
        ctx.write("rp", f"models/entity/reich_spur{count}.geo.json", reichsleute.blades(f"geometry.kaw.reich_spur{count}", count))
    client(scene, "realm_lord", look, ["reich"])
    return out


# ------------------------------------------------------------------------------------------- Truppen
#: Beschläge, Stahl, Leder, Riemen, Pelz, Tuch, Stein. Die vier großen Reiche wie in Java (TroopTextures.choice); für die kleineren würfelt Java jedes für sich,
#: hier gibt es fünf Sätze, je Wappen einen, der zu seinen Farben passt
KIT = [dict(zip(("trim", "steel", "leather", "hide", "fur", "cloth", "gem"), row.split())) for row in (
    "silver dark black black wolf grey amethyst", "iron dark black black black night ruby", "gold warm brown brown bear ochre topaz", "silver bright tan brown white moss emerald",
    "silver bright brown black wolf grey ruby", "bronze warm brown brown bear ochre topaz", "iron dark black black black night amethyst", "gold blue red brown fox wine sapphire",
    "silver blue tan brown white moss emerald")]
#: So viele verschiedene Leute gibt es je Rolle (TroopLook.VARIETY)
VARIETY = 96
#: Wer im Sattel sitzt, geht nicht selbst: Ob sein Ross steht, trabt oder rennt (0, 1, 2), sagt das Script; der Takt läuft dann nach der Uhr
SEATED = ("rider", "riderbow", "reins")
SEATED_WAY = {"variable.geht": f"variable.geht = variable.geht + (({P('trab')} > 0) - variable.geht) * math.min(1, 7 * query.delta_time);",
              "variable.renn": f"variable.renn = variable.renn + (({P('trab')} > 1) - variable.renn) * math.min(1, 7 * query.delta_time);",
              "variable.schritt": "variable.schritt = math.mod(variable.schritt + query.delta_time * (1.7 + 0.5 * variable.renn), 1);"}


class Random:
    """java.util.Random: Aus derselben Nummer wird hier derselbe Krieger wie in Java."""

    def __init__(self, seed):
        self.seed = (seed ^ 0x5DEECE66D) & (1 << 48) - 1

    def bits(self, n):
        self.seed = (self.seed * 0x5DEECE66D + 0xB) & (1 << 48) - 1
        value = self.seed >> 48 - n
        return value - (1 << 32) if n == 32 and value >> 31 else value

    def below(self, bound):
        if bound & bound - 1 == 0:
            return bound * self.bits(31) >> 31
        while True:
            value = self.bits(31)
            if value - value % bound + bound - 1 < 1 << 31:
                return value % bound

    def coin(self):
        return self.bits(1) != 0


def java_hash(text) -> int:
    h = 0
    for c in text:
        h = (31 * h + ord(c)) & 0xFFFFFFFF
    return h - (1 << 32) if h >> 31 else h


def dressed(data, role, number) -> tuple:
    """TroopLook.dress: (Wahl je Zeile, Gesicht, Haar, Bart, Leute) – Nummern ab 1, 0 heißt: nicht zu sehen; beim Haar dazu, ob es oben unter der Mütze verschwindet."""
    outfit, berserker = data["roles"][role], role == "berserker"
    random = Random((number * 0x9E3779B97F4A7C15 ^ java_hash(role) * 31) & (1 << 64) - 1)
    random.bits(32)
    picks = [random.below(len(row)) for row in outfit["pick"]]
    wear = outfit["wear"] + [row[k] for row, k in zip(outfit["pick"], picks) if row[k]]
    helmet = next((p for p in reversed(wear) if p.startswith("h_")), None)
    female = not berserker and random.below(4) == 0
    faces = [f for f, v in data["faces"].items() if v["female"] == female]
    face = faces[random.below(len(faces))]
    if berserker:
        hair = "bald" if random.below(3) == 0 else "wild"
    elif female:
        hair = "tail" if random.coin() else "long" if random.coin() else "curls"
    else:
        hair = ("short", "short", "short", "tail", "long", "curls", "bald")[random.below(7)]
    beard = None if female or random.below(100) < (6 if berserker else 42) else data["beard"][random.below(len(data["beard"]))]
    under = lambda covers: helmet in data["closed"] or helmet in data[covers]  # noqa: E731
    return (picks, 0 if under("closed") else list(data["faces"]).index(face) + 1, 0 if under("coversHair") else data["hair"].index(hair) + 1,
            0 if not beard or under("coversFace") else data["beard"].index(beard) + 1, int(helmet in data["coversTop"]), random.below(len(data["people"])))


def roles(ctx) -> dict:
    """Die Werte der Rollen (WarriorRole)."""
    row = re.compile(r'^    [A-Z_]+\("(\w+)", ([\d., ]+)\)[,;]', re.M)
    names = ("health", "armor", "tough", "attack", "speed", "stand", "variants", "xp")
    return {m[1]: dict(zip(names, (rnd(float(x)) for x in m[2].split(",")))) for m in row.finditer(java(ctx, "war/WarriorRole"))}


def troops(scene) -> dict:
    """Alle Truppen und der Gesandte: ein Wesen je Rolle, alle aus demselben Kleiderschrank."""
    ctx = scene.ctx
    data = json.loads(ctx.source(f"{ROOT}/troop/troops.json").read_text(encoding="utf-8"))
    times = json.loads(ctx.source(f"{ROOT}/troop/times.json").read_text(encoding="utf-8"))
    emblems, coats, info, stats = heraldry.Emblems(ctx), heraldry.coats(ctx), designs(ctx), roles(ctx)
    models = {kind: wardrobe(ctx.source(f"{ROOT}/troop/{kind}.geo")) for kind in ("gear", "folk")}
    coded = {kind: Coded(ctx, data, f"troop/{kind}") for kind in models}
    masks = {"rest": coded["gear"].seen & ~coded["gear"].stuff, "stoff": coded["gear"].stuff, "leute": coded["folk"].seen}
    source = {"rest": "gear", "stoff": "gear", "leute": "folk"}
    # ---- was jede Rolle tragen kann: Knochen -> Bedingungen
    pieces, worn = {**data["gear"], **data["folk"]}, {}
    for role, outfit in data["roles"].items():
        rules, base, radix = {}, set(), 1
        choices = {}
        for piece in outfit["wear"]:
            base.update(pieces.get(piece, ()))
        for row, options in enumerate(outfit["pick"]):
            for k, piece in enumerate(options):
                if piece:
                    choices.setdefault(piece, []).append(f"variable.w{row} == {k}")
        if role == "guard":
            for k, house in enumerate((*DESIGNS[:GREAT], "")):
                for piece in data["guards"][house]:
                    choices.setdefault(piece, []).append(f"variable.wappen == {k}" if house else f"variable.wappen > {GREAT - 1}")
        for piece, tests in choices.items():
            for bone in pieces[piece]:
                if bone not in base:
                    rules.setdefault(bone, []).append(tests[0] if len(tests) == 1 else f"({' || '.join(tests)})")
        folk = {"n_neck_neck": []}
        for n, face in enumerate(data["faces"], 1):
            folk["face_" + face] = [f"variable.gesicht == {n}"]
        for n, hair in enumerate(data["hair"], 1):
            folk["hair_" + hair] = [f"variable.haar == {n}"]
            folk[f"hair_{hair}_top"] = ["!variable.muetze"]
        for n, beard in enumerate(data["beard"], 1):
            folk["beard_" + beard] = [f"variable.bart == {n}"]
        looks = [dressed(data, role, n) for n in range(VARIETY)]
        used = [{look[i] for look in looks} for i in range(1, 5)]
        drop = {f"face_{f}" for n, f in enumerate(data["faces"], 1) if n not in used[0]} | {f"beard_{b}" for n, b in enumerate(data["beard"], 1) if n not in used[2]}
        drop |= {f"hair_{h}{top}" for n, h in enumerate(data["hair"], 1) if n not in used[1] for top in ("", "_top")}
        folk = {b: t for b, t in folk.items() if b not in drop and not (b.endswith("_top") and used[3] == {0})}
        if role == "guard":                                                 # jedes Haus trägt einen geschlossenen Helm, nur Silberau nicht (h_swan): dort sieht man Gesicht und Bart
            folk = {b: [*t, f"variable.wappen == {DESIGNS.index('silberau')}"] if t else t for b, t in folk.items() if not b.startswith("hair_")}
        for piece in outfit["wear"]:                                       # bloße Hände und Arme gehören zu den Leuten
            folk.update({b: [] for b in data["folk"].get(piece, ())})
        worn[role] = {"rules": {**rules, **folk}, "bones": base | set(rules) | set(folk), "looks": looks, "radix": [len(r) for r in outfit["pick"]]}
    # ---- je Kampfart: Bewegungen und Gerippe
    groups = {}
    for role, outfit in data["roles"].items():
        groups.setdefault(outfit["moves"], []).append(role)
    groups["reins"] = ["footman"]                                          # (ein Fußknecht lenkt den Streitwagen)
    out, sheets, figures, motions = {}, {}, {}, {}
    for moves in groups:
        motion = motions[moves] = reichsleute.Motion(ctx.source(f"{ROOT}/ruler/troop_{moves}.moves"))
        for kind, (size, parts) in models.items():
            figures[moves, kind] = figures["sword", kind] if moves == "reins" else Figure(reichsleute.rigged(parts, reichsleute.stance(motion)), size, coded[kind].a.shape[1] / size[0])
    for layer, mask in masks.items():
        sheet = sheets[layer] = Sheet()
        for role, wear in worn.items():
            figures[data["roles"][role]["moves"], source[layer]].fill(sheet, mask, wear["bones"])
        for bone, moves in PROPS.values():
            if layer != "leute":
                figures[moves, "gear"].fill(sheet, mask, {bone})
        sheet.pack()
    # ---- Bilder
    common = {}
    for n, kit in enumerate(KIT):
        common[f"r{n}"] = save(ctx, f"textures/kaw/entity/reich/truppe_r{n}", sheets["rest"].cut(coded["gear"].paint(kit), masks["rest"]), 255)
    for n, design in enumerate(DESIGNS):
        colors = {k: dye(data, info[design][v]) for k, v in (("field", "field"), ("charge", "charge"), ("border", "accent"))}
        cloth = arms(data, emblems, coats[design], info[design]["field"])
        common[f"s{n}"] = save(ctx, f"textures/kaw/entity/reich/truppe_s{n}", sheets["stoff"].cut(coded["gear"].paint({**KIT[0], **colors}, cloth), masks["stoff"]), 160)
    for n, (skin, hair, eye) in enumerate(data["people"]):
        common[f"l{n}"] = save(ctx, f"textures/kaw/entity/reich/leute_{n}", sheets["leute"].cut(coded["folk"].paint({"skin": skin, "hair": hair, "eye": eye}), masks["leute"]), 128)
    kits = [n if n < GREAT else GREAT + kit_for(info[d], n) for n, d in enumerate(DESIGNS)]
    props(scene, figures, sheets, common, kits)
    # ---- Bewegungen, je Kampfart einmal
    played = {}
    for moves, motion in motions.items():
        bones = {b for role in groups[moves] for kind in models for b in figures[moves, kind].around(worn[role]["bones"])}
        rest = reichsleute.stance(motions["sword"] if moves == "reins" else motion)
        motion.chains = [c for c in motion.chains if any(link in bones for link, _ in c[2])]
        bright = swept(motion)
        number = numbers(motion, bright)
        played[moves] = clips(scene, f"troop_{moves}", motion, rest, "", bright), number, rows(scene, f"troop_{moves}", motion, "", number), len(bright)
        # (die Zeiten des Gesandten stehen nicht dabei: Er kämpft nicht)
        when = {clip: {"t": rnd(c.ticks, 2), "loop": c.loop, "stride": rnd(c.stride, 3), "marks": {}, "adv": []} for clip, c in motion.clips.items()} | times.get(moves, {})
        out[moves] = {"clips": {clip: [number.get(clip, 0), when[clip]["t"], int(when[clip]["loop"]), *(when[clip][k] for k in ("stride", "marks", "adv"))] for clip in motion.clips}}
    # ---- die Wesen
    people = {}
    for role, wear in worn.items():
        moves = data["roles"][role]["moves"]
        name, motion = f"realm_{role}", motions[moves]
        names, number, controllers, shine = played[moves]
        look = {"textures": dict(common), "geometry": {}, "animations": {**names, "reihe_a": controllers[0], "reihe_b": controllers[1]}, "render": [], "materials": {"default": "entity_alphatest"}}
        rules = {b: list(t) for b, t in wear["rules"].items()}
        for bone in data["fine"]:
            if bone in wear["bones"]:
                rules.setdefault(bone, []).append("variable.nah")
        rules.update(stages(data, motion, number, figures[moves, "gear"].around(wear["bones"]), rules))
        if "k_pavise_chest" in wear["bones"]:
            rules.setdefault("k_pavise_chest", []).append(f"!{P('gestellt')}")
        for layer in masks:
            figure = figures[moves, source[layer]]
            file, full = figure.geometry(f"geometry.kaw.{name}_{layer}", sheets[layer], reichsleute.living(motion) | set(rules), figure.around(wear["bones"]))
            if not full:
                continue
            ctx.write("rp", f"models/entity/{name}_{layer}.geo.json", file)
            look["geometry"][layer] = f"geometry.kaw.{name}_{layer}"
            table, pick = {"rest": ([f"Texture.r{k}" for k in kits], "variable.wappen"), "stoff": ([f"Texture.s{n}" for n in range(len(DESIGNS))], "variable.wappen"),
                           "leute": ([f"Texture.l{n}" for n in range(len(data["people"]))], P("leute"))}[layer]
            scene.renders[f"controller.render.kaw.reich.truppe_{role}_{layer}"] = {
                "arrays": {"textures": {"Array.bild": table}}, "geometry": f"Geometry.{layer}", "materials": [{"*": "Material.default"}], "textures": [f"Array.bild[{pick}]"],
                "part_visibility": shown(figure.parent, rules, [b["name"] for b, _ in figure.bones if b["name"] in full])}
            look["render"].append(f"controller.render.kaw.reich.truppe_{role}_{layer}")
        # (nur die Bilder der Schichten, die er hat: Ein Berserker trägt keine Farben)
        kept = {{"rest": "r", "stoff": "s", "leute": "l"}[layer] for layer in look["geometry"]}
        look["textures"] = {key: path for key, path in look["textures"].items() if key[0] in kept}
        if shine:
            trail(scene, look, "truppe", 0xF4F6FF, len(motion.trails))
            scene.renders.setdefault("controller.render.kaw.reich.spur", {"geometry": "Geometry.spur", "materials": [{"*": "Material.spur"}], "textures": ["Texture.spur_truppe"],
                                                                         "ignore_lighting": True})
            look["render"].append({"controller.render.kaw.reich.spur": f"variable.zeit > {FADE} && variable.nr > 0 && variable.nr <= {shine} && query.distance_from_camera < 40"})
        way = strides(motion, 1)
        guards = " || ".join(f"variable.nr == {n}" for clip, n in number.items() if reichsleute.GUARDS.fullmatch(clip)) or "0"
        still = " || ".join(f"variable.nr == {n}" for clip, n in number.items() if clip in ("taumelt", "kniet_nieder", "kniet", "faellt", "faellt2", "steht_auf"))
        a, b = mix(way[:5]), mix(way[5:])
        digits, step = [], 1
        for row, size in enumerate(wear["radix"]):
            digits.append(f"variable.w{row} = math.mod(math.floor({P('tracht')} / {step}), {size});")
            step *= size
        look["before"] = [
            f"variable.wappen = {P('wappen')};", *digits, f"variable.gesicht = math.mod({P('kopf')}, 9);", f"variable.haar = math.mod(math.floor({P('kopf')} / 9), 7);",
            f"variable.bart = math.mod(math.floor({P('kopf')} / 63), 5);", f"variable.muetze = {P('kopf')} >= 315;", "variable.nah = query.distance_from_camera < 20;",
            *([f"variable.geladen = {P('geladen')};"] if moves == "xbow" else []),
            *(line if moves not in SEATED else SEATED_WAY.get(line.split(" ")[0], line) for line in before(a if a == b else f"(variable.wut > 0.5 ? {b} : {a})", P("wut"), guards, True)),
            f"variable.blick = variable.blick + ((variable.zug ? ({still} ? 0 : 0.3) : 0.85) - variable.blick) * math.min(1, 8 * query.delta_time);"]
        play = [*gait(motion, ""), "reihe_a", "reihe_b", "blick"]
        if "schleicht" in motion.clips:                                     # der Meuchler schleicht sich an
            play = [{"geht": f"{e['geht']} * (1 - {P('leise')})"} if isinstance(e, dict) and "geht" in e else {"geht2": f"{e['geht2']} * (1 - {P('leise')})"}
                    if isinstance(e, dict) and "geht2" in e else e for e in play]
            play.insert(1, {"schleicht": f"(1 - variable.tat) * variable.geht * variable.vor * {P('leise')}"})
        if role == "footman":                                               # er lenkt auch die Streitwagen
            play = drives(scene, look, motions["reins"], played["reins"], play)
        client(scene, name, look, play)
        people[role] = {"moves": moves, "radix": wear["radix"], "looks": [pack(wear["radix"], *look_) for look_ in wear["looks"]], **stats.get(role, {})}
    return {"MOVES": out, "ROLES": people, "DESIGNS": list(DESIGNS)}


#: Was die Truppen ins Feld stellen und werfen (TroopPropRenderer): Wesen -> (Knochen in ihrer Hand, Kampfart)
PROPS = {"pavise": ("wp_pavise_root", "xbow"), "fire_pot": ("wp_pot_weapon_r", "pot")}


def props(scene, figures, sheets, common, kits) -> None:
    """Der Setzschild im Feld, leicht nach hinten geneigt (trifft ihn etwas, wackelt er), und der Feuertopf, der sich im Flug überschlägt."""
    ctx = scene.ctx
    moves = {"pavise": {"steht": {"rotation": [f"-7 + math.sin(query.anim_time * 2400) * math.min(query.hurt_time, 8) * 0.75", 0, 0]}},
             "fire_pot": {"steht": {"rotation": ["query.life_time * 480", 0, 0], "position": [0, 2.7, 0]}}}
    for name, (root, kind) in PROPS.items():
        layers = []
        for layer in ("rest", "stoff"):
            figure = figures[kind, "gear"]
            inside = {b["name"] for b, _ in figure.bones if root in figure.line(b["name"])}
            file, full = figure.geometry(f"geometry.kaw.{name}_{layer}", sheets[layer], {root}, figure.around({root}), (3, 3, 1))
            if not full:
                continue
            geometry = file["minecraft:geometry"][0]
            pivot = next(b["pivot"] for b in geometry["bones"] if b["name"] == root)
            moved = lambda at: [rnd(a - b, 4) for a, b in zip(at, pivot)]  # noqa: B023, E731
            bones = [{"name": "steht", "pivot": [0, 0, 0]}]
            for bone in geometry["bones"]:
                if bone["name"] not in inside:
                    continue
                bone = {**bone, "pivot": moved(bone["pivot"])}
                if bone.get("cubes"):
                    bone["cubes"] = [{**c, "origin": moved(c["origin"]), **({"pivot": moved(c["pivot"])} if "pivot" in c else {})} for c in bone["cubes"]]
                if bone["name"] == root:
                    bone.pop("rotation", None)
                    bone["parent"] = "steht"
                bones.append(bone)
            geometry["bones"] = bones
            ctx.write("rp", f"models/entity/{name}_{layer}.geo.json", file)
            layers.append(layer)
        textures = {"rest": [f"r{k}" for k in kits], "stoff": [f"s{n}" for n in range(len(DESIGNS))]}
        used = sorted({t for layer in layers for t in (textures[layer] if name == "pavise" else textures[layer][:1])})
        pick = P("wappen") if name == "pavise" else "0"
        for layer in layers:
            scene.renders[f"controller.render.kaw.reich.{name}_{layer}"] = {
                "arrays": {"textures": {"Array.bild": [f"Texture.{t}" for t in (textures[layer] if name == "pavise" else textures[layer][:1])]}}, "geometry": f"Geometry.{layer}",
                "materials": [{"*": "Material.default"}], "textures": [f"Array.bild[{pick}]"]}
        ctx.write("rp", f"animations/{name}.animation.json", {"format_version": "1.8.0", "animations": {f"animation.kaw.{name}": {"loop": True, "bones": moves[name]}}})
        ctx.write("rp", f"entity/{name}.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": {
            "identifier": f"kingdomsatwar:{name}", "materials": {"default": "entity_alphatest"}, "textures": {t: common[t] for t in used},
            "geometry": {layer: f"geometry.kaw.{name}_{layer}" for layer in layers}, "animations": {"steht": f"animation.kaw.{name}"}, "scripts": {"animate": ["steht"]},
            "render_controllers": [f"controller.render.kaw.reich.{name}_{layer}" for layer in layers]}}})


def pack(radix, picks, face, hair, beard, cap, people) -> list:
    """Die Eigenschaften tracht, kopf und leute zu einem Krieger."""
    step = dress = 0
    step = 1
    for size, k in zip(radix, picks):
        dress += k * step
        step *= size
    return [dress, face + 9 * hair + 63 * beard + 315 * cap, people]


def kit_for(info, n) -> int:
    """Welcher der fünf Sätze zu den Farben eines kleineren Reichs passt."""
    field = info["field"]
    return {"black": 2, "yellow": 1, "blue": 0, "light_blue": 4, "red": 3 if n % 2 else 0, "purple": 2 if n % 2 else 0, "green": 4 if n % 2 else 1, "lime": 4, "white": 4, "orange": 1}.get(field, n % 5)


def stages(data, motion, number, bones, rules) -> dict:
    """Bogen und Armbrust in ihren Spannungen, das Horn an den Lippen, der offene Brief: Was sonst nie zu sehen ist, zeigt eine Bewegung (TroopModel.stages)."""
    out = {}
    for bone in bones & {b for clip in motion.clips.values() for b, _, _ in clip.hides}:
        if bone not in data["shown"]:
            out[bone] = [*rules.get(bone, ()), f"!({during(motion, number, bone)})"]
    for bone in bones & set(data["shown"]):
        staged = re.fullmatch(r"(\w+_d)(\d)", bone)
        stage, group = (int(staged[2]), staged[1]) if staged else (-1, bone)
        shows, crossbow = during(motion, number, bone, True), group.startswith(("wp_cross", "wp_arba"))
        told = [n for clip, n in number.items() if any(h[0].startswith("+" + group) for h in motion.clips[clip].hides)]
        if crossbow:
            rest = {0: "!variable.geladen", 2: "variable.geladen"}.get(stage, "0")
            tells = " || ".join(f"variable.nr == {n}" for n in told)
            test = f"(({tells}) ? ({shows or 0}) : {rest})" if told else rest
        else:
            hidden = during(motion, number, bone)
            test = (f"!({hidden})" if hidden else "1") if stage == 0 else f"({shows or 0})"
        out[bone] = [*rules.get(bone, ()), test]
    return out


def drives(scene, look, motion, played, play) -> list:
    """Der Lenker eines Streitwagens: ein Fußknecht mit Zügeln in den Fäusten (Bewegungen „reins“) und dem Schwert in der Scheide."""
    names, number, _, _ = played
    # Hier heißen seine Bewegungen „z_…“: Unter ihrem einfachen Namen fände die Regie der Zügel „treibt“ und „reisst“ nicht und nähme bei Treffern die mit dem Schwert
    controllers = rows(scene, "lenker", motion, "z_", number)
    look["before"] += ["variable.geht = " + f"{P('lenkt')} ? {P('trab')} > 0 : variable.geht;", f"variable.renn = {P('lenkt')} ? {P('trab')} > 1 : variable.renn;",
                       f"variable.schritt = {P('lenkt')} ? math.mod(variable.schritt + query.delta_time * (1.7 + 0.5 * variable.renn), 1) : variable.schritt;"]
    look["animations"].update({f"z_{k}": v for k, v in names.items()})
    look["animations"].update({"z_reihe_a": controllers[0], "z_reihe_b": controllers[1], "fuss": "controller.animation.kaw.reich.fuss"})
    reins = [{f"z_{k}": w for k, w in e.items()} if isinstance(e, dict) else f"z_{e}" for e in [*gait(motion, ""), "reihe_a", "reihe_b", "blick"]]
    scene.controllers["controller.animation.kaw.reich.fuss"] = {"initial_state": "geht", "states": {
        "geht": {"animations": play, "transitions": [{"lenkt": P("lenkt")}]}, "lenkt": {"animations": reins, "transitions": [{"geht": f"!{P('lenkt')}"}]}}}
    for controller in ("rest", "stoff"):
        rows_ = scene.renders[f"controller.render.kaw.reich.truppe_footman_{controller}"]["part_visibility"]
        for rule in rows_[1:]:
            (bone, test), = rule.items()
            if bone.startswith("wp_"):
                rule[bone] = f"{test} && !{P('lenkt')}"
        known = {next(iter(r)) for r in rows_}
        bones = {b["name"] for f in [json.loads((scene.ctx.rp / f"models/entity/realm_footman_{controller}.geo.json").read_text())] for b in f["minecraft:geometry"][0]["bones"] if b.get("cubes")}
        rows_ += [{bone: f"!{P('lenkt')}"} for bone in sorted(bones - known) if bone.startswith("wp_")]
    return ["fuss"]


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


def geometry(scene, name, parts, size, keep) -> set:
    """Ein Modell, das sein Bild behält. Gibt die Namen der Knochen mit Quadern zurück."""
    from . import rig
    file, _ = rig.geometry(f"geometry.kaw.{name}", parts, size)
    file["minecraft:geometry"][0]["description"].update(BOUNDS)
    full = reichskleider.melt(file, keep)
    scene.ctx.write("rp", f"models/entity/{name}.geo.json", file)
    return full


#: Waffen und Umhänge ragen weit hinaus; was aus diesem Kasten ragt, verschwindet am Bildrand mit
BOUNDS = {"visible_bounds_width": 7, "visible_bounds_height": 5, "visible_bounds_offset": [0, 1.5, 0]}


def living(render) -> list:
    """Wer im Fallen schon zu Boden ging und dort lag, ist mit seinem Tod fort: Minecraft kippte den Liegenden sonst noch einmal auf die Seite."""
    pairs = [(entry, None) if isinstance(entry, str) else next(iter(entry.items())) for entry in render]
    return [{key: f"query.is_alive && ({test})" if test else "query.is_alive"} for key, test in pairs]


def client(scene, name, look, animate) -> None:
    """Schreibt, wie das Gerät ein Wesen zeichnet."""
    description = {"identifier": f"kingdomsatwar:{name}", "min_engine_version": "1.26.0", "materials": look["materials"], "textures": look["textures"], "geometry": look["geometry"],
                   "animations": look["animations"], "scripts": {"initialize": START + look.get("start", []), "pre_animation": look["before"], "animate": animate,
                                                                 **({"scale": look["scale"]} if look.get("scale") else {})},
                   "render_controllers": look["render"] if name == "realm_envoy" else living(look["render"])}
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
    data = {"LORDS": lords(scene), **troops(scene)}
    reichstiere.beasts(scene, DESIGNS, designs(ctx))
    for name in ("hound", "chariot"):
        data["ROLES"][name] = {"moves": "tier", **roles(ctx)[name]}
    finish(scene)
    ctx.write("bp", "scripts/data/reiche.js", "// Erzeugt von tools/kaw/reiche.py: Bewegungen der Herrscher und Truppen (Nummer, Ticks, Schleife, Schrittlänge, Zeichen, Weg) und was sie tragen können.\n"
              + "".join(f"export const {k} = {json.dumps(v, separators=(',', ':'), ensure_ascii=False)};\n" for k, v in data.items()))
    ctx.report(f"{len(scene.animations)} Bewegungen, {len(scene.renders)} Schichten")

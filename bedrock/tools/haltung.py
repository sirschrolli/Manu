"""Vergleicht, wie ein Gegenstand in der Hand sitzt: links nach der Rechnung von Java (Modell und „display“ der Java-Mod), rechts so, wie Bedrock das
gebaute Paket zeichnet (Attachable, Geometrie, Bewegung). Beide müssen gleich aussehen.

    haltung.py PAKET BILD.png steel_sword,dragon_shield@block,star_bow@pull=1 [--links]     Bildtafel: eigene Sicht und F5
    haltung.py PAKET --pruefen                                                              alle Gegenstände nur rechnen, größte Abweichung nennen
    haltung.py PAKET BILD.png steel_sword,steel_axe --schlag [--links] [--ohne-aussen]      Bilderreihe: sechs Augenblicke eines Schlags

Hinter @ steht ein Zustand: block (Schild erhoben), pull=0…1 (Bogen, Armbrust, Wurfspeer gespannt), loaded (Armbrust geladen), charge (Speer im Anlauf),
eat=32…0 (so viele Ticks isst man noch), use=0…1 (benutzt: der Arm schwingt)."""
import argparse
import json
import math
import re
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from kaw import attach, itemrender as render, magic, needle, sight, swing  # noqa: E402
from kaw.common import MOD, Context  # noqa: E402
from kaw.equipment import RAISED, SPEARS, Equipment, display  # noqa: E402
from kaw.itemmodel import ItemModels  # noqa: E402
from kaw.items import kind  # noqa: E402

#: Seiten eines Quaders in den Achsen der Datei: Ecken (0 = kleiner Wert), wie Bedrock die Texturstelle [u, v], [u+du, v] … an sie legt
FACES = {"north": ((0, 1, 0), (1, 1, 0), (1, 0, 0), (0, 0, 0)), "south": ((1, 1, 1), (0, 1, 1), (0, 0, 1), (1, 0, 1)),
         "east": ((0, 1, 1), (0, 1, 0), (0, 0, 0), (0, 0, 1)), "west": ((1, 1, 0), (1, 1, 1), (1, 0, 1), (1, 0, 0)),
         "up": ((0, 1, 1), (1, 1, 1), (1, 1, 0), (0, 1, 0)), "down": ((0, 0, 0), (1, 0, 0), (1, 0, 1), (0, 0, 1))}
JAVA_ARM = -18.0
#: holt man aus wie einen Dreizack
RAISED = {*RAISED, *magic.RAISED, "aetherit_staff"}


def molang(text, env) -> float:
    """Rechnet einen Ausdruck aus, mit den Werten aus `env` für q.x, c.x und variable.x; gesetzte Variablen bleiben darin stehen."""
    if not isinstance(text, str):
        return float(text)
    *steps, text = [part for part in text.split(";") if part.strip()]
    for step in steps:
        name, _, value = step.partition("=")
        env[name.strip().partition(".")[2]] = molang(value, env)
    text = text.strip().removeprefix("return ")
    text = text.replace("c.owning_entity->", "")          # Werte des Spielers, der den Gegenstand hält
    tokens = re.findall(r"\d+\.?\d*|\.\d+|[a-z_]+(?:\.[a-z_]+)*|'[^']*'|&&|\|\||\?\?|[<>=!]=|[-+*/()<>!?:,]", text.lower())
    at, lost = 0, False

    def take(*wanted):
        nonlocal at
        if at < len(tokens) and tokens[at] in wanted:
            at += 1
            return tokens[at - 1]
        return None

    def atom():
        nonlocal at
        if take("("):
            value = choice()
            assert take(")"), text
            return value
        if take("-"):
            return -atom()
        if take("!"):
            return float(not atom())
        word = tokens[at]
        at += 1
        if word[0].isdigit() or word[0] == ".":
            return float(word)
        if word[0] == "'":
            return word[1:-1]
        values = []
        if take("("):
            while not take(")"):
                values.append(choice())
                take(",")
        space, _, name = word.partition(".")
        if space != "math":
            which = values[-1 if name == "equipped_item_any_tag" else 0] if values else ""
            key = f"{name}({str(which).split(':')[-1]})" if values else name          # mit Angabe: „property(stuck)“, bei Marken die Marke, sonst nur der Name
            nonlocal lost
            lost |= space in ("v", "variable", "c", "context") and key not in env and name not in env
            return env.get(key, env.get(name, 0.0))
        return {"sin": lambda d: math.sin(math.radians(d)), "cos": lambda d: math.cos(math.radians(d)), "clamp": lambda v, lo, hi: max(lo, min(hi, v)), "pow": pow, "max": max, "min": min,
                "abs": abs, "sqrt": math.sqrt, "lerp": lambda one, two, t: one + (two - one) * t, "mod": math.fmod, "floor": math.floor, "asin": lambda v: math.degrees(math.asin(v))}[name](*values)

    def binary(level):
        steps = [("||",), ("&&",), ("==", "!=", "<", ">", "<=", ">="), ("+", "-"), ("*", "/")]
        if level == len(steps):
            return atom()
        value = binary(level + 1)
        while sign := take(*steps[level]):
            other = binary(level + 1)
            value = {"||": lambda: float(bool(value or other)), "&&": lambda: float(bool(value and other)), "==": lambda: float(value == other), "!=": lambda: float(value != other),
                     "<": lambda: float(value < other), ">": lambda: float(value > other), "<=": lambda: float(value <= other), ">=": lambda: float(value >= other),
                     "+": lambda: value + other, "-": lambda: value - other, "*": lambda: value * other, "/": lambda: value / other}[sign]()
        return value

    def choice():
        nonlocal lost
        lost = False
        value = binary(0)
        while take("??"):
            other, gone = binary(0), lost
            value, lost = (other if gone else value), False
        if take("?"):
            one = choice()
            assert take(":"), text
            two = choice()
            return one if value else two
        return value

    result = choice()
    assert at == len(tokens), f"Rest in {text}"
    return result


class Bedrock:
    """Das gebaute Paket, gelesen wie vom Spiel."""

    def __init__(self, package: Path):
        self.rp = package / "rp"
        self.animations = {}
        for file in ("kaw_hold", "kaw_swing", "kaw_magic", "kaw_magic_swing"):          # die letzte: Aetherit-Stab und was man wie ihn hebt (tools/kaw/magic.py)
            if (self.rp / f"animations/{file}.animation.json").is_file():
                self.animations |= json.loads((self.rp / f"animations/{file}.animation.json").read_text(encoding="utf-8"))["animations"]
        file = self.rp / "animations/kaw_use.animation.json"
        self.use = json.loads(file.read_text(encoding="utf-8"))["animations"]["animation.kaw.arms.use"] if file.is_file() else None
        self.controllers = json.loads((self.rp / "render_controllers/kaw_items.render_controllers.json").read_text(encoding="utf-8"))["render_controllers"]

    def seconds(self, name: str) -> float:
        """Wie lange ein Schlag dauert (minecraft:swing_duration)."""
        if not hasattr(self, "swings"):
            self.swings = {}
            for file in (self.rp.parent / "bp/items").glob("**/*.json"):
                d = json.loads(file.read_text(encoding="utf-8"))["minecraft:item"]
                self.swings[d["description"]["identifier"].split(":")[-1]] = d["components"].get("minecraft:swing_duration", {}).get("value", 0.3)
        return self.swings.get(name, 0.3)

    @staticmethod
    def moment(values, time: float, env: dict) -> np.ndarray:
        """Die Werte eines Kanals; mit Stützstellen die zu dieser Zeit."""
        if not isinstance(values, dict):
            return np.array([molang(v, env) for v in values])
        keys = sorted(values, key=float)
        times = [float(k) for k in keys]
        spots = np.array([[molang(v, env) for v in values[k]] for k in keys])
        return np.array([np.interp(time, times, spots[:, i]) for i in range(3)])

    def wave(self, state: dict, first: bool) -> dict | None:
        """Der Schwung beim Benutzen (core/arm.js), so weit er ist: Knochen -> Kanäle."""
        if "used" not in state:
            return None
        time, env = state["used"] * self.use["animation_length"], {"is_first_person": float(first)}
        return {bone: {channel: self.moment(values, time, env) for channel, values in channels.items()} for bone, channels in self.use["bones"].items()}

    def pose(self, d: dict, env: dict) -> dict:
        """Was die laufenden Bewegungen mit den Knochen machen: Name -> Kanäle (mehrere Bewegungen zählen zusammen)."""
        bones, playing = {}, 0
        if env.get("main_hand_item_use_duration"):          # was sich das Anbauteil dafür selbst ausrechnet
            for line in d["scripts"].get("pre_animation", []):
                key, _, text = line.removeprefix("variable.").rstrip(";").partition(" = ")
                env[key] = molang(text, env)
        for entry in d["scripts"]["animate"]:
            for key, when in entry.items() if isinstance(entry, dict) else ():
                if d["animations"][key] not in self.animations or not molang(when, env):          # (Mojangs eigene bewegen nur, was man am Leib trägt)
                    continue
                move = self.animations[d["animations"][key]]
                playing += "item" in move["bones"] and ".swing." not in d["animations"][key]          # ein Schlag kommt zur Haltung dazu
                time = molang(move["anim_time_update"], env) if "anim_time_update" in move else 0.0
                for name, channels in move["bones"].items():
                    channels = {c: v if isinstance(v, (list, dict)) else [v] * 3 for c, v in channels.items()}
                    own = bones.setdefault(name, {"position": np.zeros(3), "rotation": np.zeros(3), "scale": np.ones(3)})
                    for channel, values in channels.items():
                        value = self.moment(values, time, env)
                        own[channel] = own[channel] * value if channel == "scale" else own[channel] + value
        assert playing == 1, f"{d['identifier']}: {playing} Haltungen zugleich"
        return bones

    def arms(self, name: str, side: str, state: dict) -> dict:
        """Wie die Armhaltung (rp/animations/arme, abgespielt von gear/arms.js) die Arme stellt: Seite -> Winkel. Blick geradeaus."""
        art, held = kind_of(name), state.get("held", -1)
        clip = {"bow": "bow", "crossbow": "crossbow", "shield": f"guard_{side}"}.get(art) or (
            "cast" if name == "aetherit_staff" else "spear" if name in attach.LIKE_SPEARS - attach.STABS else "raise" if name in RAISED else "")
        if not clip or side == "left" and art != "shield" or art != "shield" and held < 0 and not state.get("loaded"):          # in Ruhe lassen sie den Arm, wo er ist
            return {}
        out = {}
        # (die Arme heben sich in den ersten Ticks; verglichen wird die fertige Haltung)
        env = {"main_hand_item_max_duration": 72000.0, "main_hand_item_use_duration": 72000.0 - max(held, 5) if held >= 0 else 0.0, "item_is_charged": float(state.get("loaded", 0)),
               "is_sneaking": state.get("is_sneaking", 0.0)}
        for bone, channels in json.loads((self.rp / "animations/arme.animation.json").read_text(encoding="utf-8"))["animations"][f"animation.kaw.arms.{clip}"]["bones"].items():
            own = "right" if bone.startswith("right") else "left"
            now = (attach.ARM_HOLDS if own == side else 0.0, 0.0, 0.0)
            env["is_sneaking"] = state.get("is_sneaking", 0.0) if art == "shield" else 0.0
            out[own] = tuple(v + molang(text, {**env, "": v}) for v, text in zip(now, channels["rotation"]))
            if art == "shield" and own == side and state.get("is_sneaking"):          # gedeckt wird geduckt: So weit gleicht der Arm den vorgebeugten Leib aus
                out[own] = (out[own][0] + 28, *out[own][1:])
        return out

    def faces(self, name: str, first: bool, side: str, state: dict, t=0.0) -> list:
        """Flächen in der Welt des Betrachters – eigene Sicht in Blöcken vor dem Auge, sonst Datei-Maß. `t`: wie weit der Schlag ist (0 bis 1)."""
        d = json.loads((self.rp / f"attachables/{name}.json").read_text(encoding="utf-8"))["minecraft:attachable"]["description"]
        spear = lifted(name) and side == "right"
        env = {"is_first_person": float(first), "item_slot": "main_hand" if side == "right" else "off_hand", "attack_time": t,
               "owner_identifier": "minecraft:player", **state}
        stages = swing.thrust(t, self.seconds(name)) if spear else ()
        if spear:
            up, out, back = stages
            env |= {"fp_melee_spear_attack_attachable_rotation_z": 40 * (up - back), "tp_melee_spear_attack_attachable_position_z": 6 * (back - out),
                    "tp_melee_spear_use_attachable_rotation_z": 90 * state.get("charge", 0.0), "couched": state.get("charge", 0.0)}
        bones = self.pose(d, env)
        stage = int(state.get("stage", 0)) if side == "right" else 0
        # Getragenes zeigt in der Hand sein flaches Bild (armor.carried)
        usual = "icon" if "icon" in d["geometry"] else "default"
        geometry, texture = d["geometry"].get(f"stage_{stage}", d["geometry"][usual]), d["textures"].get(f"stage_{stage}", d["textures"][usual])
        geometry = d["geometry"].get("cast", geometry) if state.get("cast") else geometry          # die ausgeworfene Rute (line.py)
        file = json.loads((self.rp / f"models/entity/item/{geometry.split('.')[-1]}.geo.json").read_text(encoding="utf-8"))["minecraft:geometry"][0]
        image = Image.open(self.rp / (texture + ".png")).convert("RGBA")
        solid = np.asarray(image).copy()
        bright = (solid[..., 3] > 0) & (solid[..., 3] < 128)
        solid[..., 3] = np.where(solid[..., 3] > 0, 255, 0)
        m = np.eye(4)
        for item in file["bones"]:          # von der Hand zum Gegenstand, jeder hängt am vorigen
            own = bones.get(item["name"], {})
            m = m @ attach.bone(item["pivot"], *(own.get(k, v) for k, v in (("position", (0, 0, 0)), ("rotation", (0, 0, 0)), ("scale", (1, 1, 1)))))
        if first:
            m = np.linalg.inv(attach.eye(np.eye(4))) @ swing.first_bone(t, side, stages, state.get("charge", 0.0), self.wave(state, True)) @ m
        else:
            m = swing.third_bones(t, stages, (side,), state.get("charge", 0.0), self.arms(name, side, state), self.wave(state, False))[side + "item"] @ m
        out = []
        for cube in item["cubes"]:
            lo = np.array(cube["origin"], float)
            hi = lo + cube["size"]
            at = m @ attach.bone(cube["pivot"], rotation=cube["rotation"]) if "rotation" in cube else m
            for face, uv in cube["uv"].items():
                corners = np.array([[*(hi[i] if k[i] else lo[i] for i in range(3)), 1] for k in FACES[face]])
                (u, v), (du, dv) = uv["uv"], uv["uv_size"]
                spots = np.array([[u, v], [u + du, v], [u + du, v + dv], [u, v + dv]], float)
                (x0, y0), (x1, y1) = spots.min(0).astype(int), np.ceil(spots.max(0)).astype(int)
                light = bool(bright[y0:max(y1, y0 + 1), x0:max(x1, x0 + 1)].any())
                out.append(((at @ corners.T).T[:, :3], spots, Image.fromarray(solid), light))
        return out


def move(v):
    return render.move(*v)


CTX = Context.__new__(Context)
MODELS = ItemModels(CTX)
FITS = {}
CTX.warnings = []


def lifted(name: str) -> bool:
    """Hebt Bedrock dafür den rechten Arm (Merkmal minecraft:is_spear)?"""
    return kind_of(name) == "spear" or name in attach.STABS


def kind_of(name: str) -> str:
    return kind(name, CTX.items[f"{MOD}:{name}"])


def stabs(name: str) -> bool:
    """Sticht man in Java damit zu (minecraft:attack_animation „stab“), statt zu schlagen?"""
    return CTX.items[f"{MOD}:{name}"]["components"].get("minecraft:attack_animation", {}).get("type") == "stab"


def java_faces(name: str, first: bool, side: str, state: dict, t=0.0) -> list:
    """Dasselbe nach Java: Modell und „display“ der Mod, Sicht und Arm wie im Quelltext von Minecraft. `t`: wie weit der Schlag ist."""
    context = f"{'first' if first else 'third'}person_{side}hand"
    t = state.get("used", t)          # wer etwas benutzt, schwingt den Arm wie beim Schlag
    power, art = state.get("power", 0.0), kind_of(name)
    using = side == "right" and ("held" in state and state["held"] >= 0 or state.get("is_sneaking"))
    options = {"using": bool(using or side == "left" and state.get("is_sneaking"))}
    if art in ("bow", "crossbow") and using:
        options["stage"] = power
    if state.get("loaded") and side == "right":
        options = {"charged": "arrow"}
    ref, _ = MODELS.pick(MODELS.definition(name), context, **options)[0]
    model = MODELS.model(ref)
    solid = bool(model["elements"])
    if not solid:          # der Stab: zwei flache Bilder übereinander; sonst ein flaches Bild
        model = magic.layered(MODELS, ref) if "layer1" in model["textures"] else {**model, "elements": render.flat(MODELS.texture(model["textures"]["layer0"]))}
    shown = display(model, first, side)
    if first:
        extra, down, fit = None, None, np.eye(4)
        # In eigener Sicht ist manches kleiner oder tiefer als in Java, damit es nicht im Weg ist (kaw/sight.py)
        if art == "shield" and state.get("is_sneaking"):
            down = sight.lower(model, attach.first_view(shown, side), sight.SHIELD_UP)
        elif solid and (art == "shield" or not using and not state.get("loaded")):
            down = Equipment.down(model, shown, side, art)
        if art != "shield":
            if (name, side) not in FITS:
                calm = MODELS.model(MODELS.pick(MODELS.definition(name), "thirdperson_righthand")[0][0])
                calm = model if name == "aetherit_staff" else calm
                FITS[name, side] = sight.fit(calm, display(calm, True, side), side) if calm["elements"] else np.eye(4)          # flache Bilder bleiben, wie sie sind
            fit = attach.TO_JAVA @ FITS[name, side] @ np.linalg.inv(attach.TO_JAVA)
        if name == needle.NAME:          # sein ganzes Zifferblatt soll zu sehen sein
            fit, down = needle.view(MODELS, model, shown, side)
            fit = attach.TO_JAVA @ fit @ np.linalg.inv(attach.TO_JAVA)
        if using and art == "bow":
            extra = attach.use_bow(state["bent"])
        elif art == "crossbow" and side == "right" and (using or state.get("loaded")):
            extra = attach.charged_crossbow() if state.get("loaded") else attach.use_crossbow(power)
        elif using and name in RAISED:
            extra = magic.cast(power) if name == "aetherit_staff" else attach.use_trident(power)
        elif left := state.get("main_hand_item_use_duration"):          # ItemInHandRenderer.applyEatTransform
            done = 1 - (left / 32) ** 27
            extra = attach.eating(done, abs(math.cos(math.radians(left * 45))) * .1 if left / 32 < .8 else 0)
            down = None if down is None else down * (1 - done) + np.eye(4) * done
        s = 1 if side == "right" else -1
        if t:
            extra = swing.stab(t, side) if stabs(name) and "used" not in state else swing.whack(t, side)
        elif state.get("charge") and side == "right":
            extra = swing.couched()
        m = (move((0.56 * s, -0.52, -0.72)) if extra is None else extra) @ render.display_matrix(shown, side == "left") @ fit
        return render.quads(MODELS, model, m if down is None else down @ m)
    (arm, _), stab = java_arms(name, side, t, using, state.get("charge", 0.0), state)
    s = 1 if side == "right" else -1
    m = arm @ render.turn("x", -90) @ render.turn("y", 180) @ move((s / 16, 2 / 16, -10 / 16)) @ stab @ render.display_matrix(shown, side == "left")
    return render.quads(MODELS, model, attach.FROM_ENTITY @ m)


def java_use(name: str, s: int, state: dict) -> tuple | None:
    """Java, F5: Winkel des haltenden und des anderen Arms, solange jemand etwas benutzt (HumanoidModel.poseRightArm, AnimationUtils); Blick geradeaus."""
    art, held = kind_of(name), state.get("held", -1) >= 0
    d = math.degrees
    if art == "shield" and state.get("is_sneaking"):
        return (d(-.9424779), -30 * s, 0), (0, 0, 0)
    if s < 0:
        return None
    if art == "bow" and held:
        return (-90, d(-.1), 0), (-90, d(.5), 0)
    if art == "crossbow" and state.get("loaded"):
        return (-90 + d(.1), d(-.3), 0), (d(-1.5), d(.6), 0)
    if art == "crossbow" and held:
        p = min(1.0, state["held"] / 25)
        return (d(-.97079635), d(-.8), 0), (d(-.97079635) * (1 - p) - 90 * p, d(.4 + .45 * p), 0)
    if name == "aetherit_staff" and held:          # anders als in Java, wo er wie ein Dreizack hinter dem Kopf hängt: Der Arm streckt sich vor
        return (-95, -10, 0), (-30, 0, -14)
    if name in RAISED and held:
        return (-180, 0, 0), (0, 0, 0)
    return None


def java_arms(name: str, side: str, t=0.0, using=False, charge=0.0, state=None) -> tuple:
    """Java, F5: ((Lage des haltenden Arms, die des anderen), was ein Stoß oder der Anlauf am Gegenstand tut)."""
    s = 1 if side == "right" else -1
    forward = CTX.items[f"{MOD}:{name}"]["components"].get("minecraft:kinetic_weapon", {}).get("forward_movement", 0.0)
    (x, y, z), trunk, stab = swing.java_third(t, stabs(name), side, forward)
    if charge:
        x -= 30 * charge
        one, two = move((0, -0.03125, 0.125)), move((0, 0, 0.125))
        stab = move((0, 0, -forward * charge)) @ one @ render.turn("x", -70 * charge) @ np.linalg.inv(one) @ two @ render.turn("y", 90 * charge) @ np.linalg.inv(two)
    if poses := java_use(name, s, state or {}):          # spannt, lädt, holt aus oder deckt
        put = lambda k, turns: move((-5 * k / 16, 2 / 16, 0)) @ render.turn("z", turns[2]) @ render.turn("y", turns[1]) @ render.turn("x", turns[0])  # noqa: E731
        return tuple(put(k, turns) for k, turns in zip((s, -s), poses)), stab
    start = attach.ARM_JAVA_SPEAR if name in SPEARS and not using else JAVA_ARM
    turned = 0 if stabs(name) else trunk          # beim Stoß bleiben die Arme vorn, nur die Schultern gehen mit
    a = math.radians(trunk)
    at = lambda k: move((-5 * k * math.cos(a) / 16, 2 / 16, 5 * k * math.sin(a) / 16))  # noqa: E731
    own = at(s) @ render.turn("z", z) @ render.turn("y", turned + y) @ render.turn("x", start + x)
    return (own, at(-s) @ render.turn("y", turned) @ render.turn("x", turned)), stab


# ------------------------------------------------------------------------------------------------ Zeichnen
SKIN, SHIRT, PANTS = (196, 146, 112), (92, 132, 168), (74, 74, 104)


def body(right: np.ndarray, left: np.ndarray, trunk=None) -> list:
    """Ein Spieler aus sechs Quadern; `right`, `left`, `trunk`: was mit Armen und Rumpf geschieht (Datei-Maß)."""
    still = np.eye(4)
    parts = [((-4, 24, -4), (8, 8, 8), still, SKIN), ((-4, 12, -2), (8, 12, 4), still if trunk is None else trunk, SHIRT), ((-3.9, 0, -2), (4, 12, 4), still, PANTS),
             ((-.1, 0, -2), (4, 12, 4), still, PANTS), ((-8, 12, -2), (4, 12, 4), right, SKIN), ((4, 12, -2), (4, 12, 4), left, SKIN)]
    out = []
    for origin, size, m, color in parts:
        lo, hi = np.array(origin, float), np.array(origin, float) + size
        image = Image.new("RGBA", (1, 1), (*color, 255))
        for k in FACES.values():
            corners = np.array([[*(hi[i] if c[i] else lo[i] for i in range(3)), 1] for c in k])
            out.append(((m @ corners.T).T[:, :3], np.zeros((4, 2)), image, False))
    return out


def java_body(name: str, side: str, t=0.0, charge=0.0, state=None) -> list:
    own, other = java_arms(name, side, t, charge=charge, state=state)[0]
    both = {side: own, "left" if side == "right" else "right": other}
    trunk = swing.java_third(t, stabs(name), side)[1]
    fixed = {k: attach.FROM_ENTITY @ m @ np.linalg.inv(attach.FROM_ENTITY @ move((-5 * (1 if k == "right" else -1) / 16, 2 / 16, 0))) for k, m in both.items()}
    return body(fixed["right"], fixed["left"], attach.FROM_ENTITY @ render.turn("y", trunk) @ np.linalg.inv(attach.FROM_ENTITY))


def bedrock_body(bedrock: Bedrock, name: str, side: str, t=0.0, charge=0.0, state=None) -> list:
    bones = swing.third_bones(t, swing.thrust(t, bedrock.seconds(name)) if lifted(name) and side == "right" else (), (side,), charge, bedrock.arms(name, side, state or {}),
                              bedrock.wave(state or {}, False))
    return body(bones["right"], bones["left"], bones["body"])


def picture_first(faces: list, size=(300, 190)) -> Image.Image:
    w, h = size
    f = h / 2 / math.tan(math.radians(35))

    def project(p):
        if (p[:, 2] > -0.03).any():
            return None
        return np.column_stack([w / 2 + p[:, 0] / -p[:, 2] * f, h / 2 - p[:, 1] / -p[:, 2] * f, 1 / -p[:, 2], 1 / -p[:, 2]])
    return paint(faces, size, project)


def picture_third(faces: list, yaw: float, size=(190, 190), pitch=12) -> Image.Image:
    """Von schräg vorn; links im Bild ist die rechte Seite des Spielers."""
    w, h = size
    a, b = math.radians(yaw), math.radians(pitch)

    def project(p):
        x, y, z = p[:, 0], p[:, 1] - 15, p[:, 2]
        x, z = x * math.cos(a) + z * math.sin(a), -x * math.sin(a) + z * math.cos(a)
        y, z = y * math.cos(b) + z * math.sin(b), -y * math.sin(b) + z * math.cos(b)
        return np.column_stack([w / 2 + x * h / 46, h / 2 - y * h / 46, -z, np.ones(len(p))])
    return paint(faces, size, project)


def paint(faces, size, project) -> Image.Image:
    a, _ = render.draw(faces, size, project)
    tile = Image.new("RGBA", size, (58, 66, 84, 255))
    tile.alpha_composite(render.picture(a))
    return tile


#: Benutzen: an diesen wird nachgemessen, wie der Arm dabei schwingt (er tut es bei allen gleich)
WAVED = ("flame_whip", "soul_scythe", "draconium_warhammer", "dragon_horn", "creator_scepter")
#: Essen: so viele Ticks bleiben noch (Anfang, Weg zum Mund, wippend, letzter Bissen)
BITES = (32, 31.5, 31, 30, 29, 26, 25, 24, 21.5, 14, 3.3, 1)


def states(text: str) -> tuple:
    name, _, rest = text.partition("@")
    state = {}
    if rest == "block":
        state = {"is_sneaking": 1.0}
    elif rest.startswith("pull"):
        power = float(rest.partition("=")[2] or 1)
        art = kind_of(name)
        held = power * {"bow": 20, "crossbow": 25}.get(art, 10)
        state = {"held": held, "power": power, "bent": min(1.0, (power * power + power * 2) / 3)}
        if art == "bow":
            state["stage"] = 3 if held >= 18 else 2 if held >= 13 else 1
            state["power"] = power
        elif art == "crossbow":
            state["stage"] = 3 if power >= 1 else 2 if power >= .58 else 1
    elif rest == "loaded":
        state = {"loaded": 1.0, "stage": 4, "held": -1.0}
    elif rest == "charge":
        state = {"charge": 1.0}
    elif rest.startswith("use"):
        state = {"used": float(rest.partition("=")[2] or .3)}
    elif rest.startswith("eat"):
        state = {"main_hand_item_use_duration": float(rest.partition("=")[2] or 14), "main_hand_item_max_duration": 32.0, "frame_alpha": 1.0}
    if "held" not in state:
        state["held"] = -1.0
    return name, state


def texel(face, i: int) -> tuple:
    """Die Farbe knapp innerhalb einer Ecke."""
    u, v = face[1][i] * 0.98 + face[1].mean(0) * 0.02
    image = face[2]
    r, g, b, a = image.getpixel((min(image.width - 1, max(0, int(u))), min(image.height - 1, max(0, int(v)))))
    return (r, g, b) if a > 25 else None


def far(a: list, b: list, scale=1.0) -> tuple:
    """(größter Abstand gleicher Ecken in Bildpunkten, Ecken mit falscher Farbe)"""
    worst, wrong = 0.0, 0
    for p, q in zip(a, b, strict=True):
        for i in range(4):
            distance = np.abs(q[0] - p[0][i]).max(1)
            j = int(distance.argmin())
            worst = max(worst, float(distance[j]))
            wrong += texel(p, i) != texel(q, j) and len(set(map(tuple, np.round(p[0], 4)))) == 4
    return worst * scale, wrong


def compare(bedrock: Bedrock, text: str, side: str) -> tuple:
    name, state = states(text)
    shown = dict(state)
    if "bent" in shown:
        shown["power"] = shown["bent"] if kind_of(name) == "bow" else shown["power"]
    one, two = java_faces(name, True, side, state), bedrock.faces(name, True, side, shown)
    three, four = java_faces(name, False, side, state), bedrock.faces(name, False, side, shown)
    return one, two, three, four


#: die sechs Augenblicke eines Schlags (variable.attack_time)
MOMENTS = (0.05, 0.15, 0.3, 0.5, 0.7, 0.88)


def series(bedrock: Bedrock, text: str, side: str, yaw=60.0, outside=True) -> Image.Image:
    """Ein Schlag in sechs Augenblicken: oben Java, darunter Bedrock, erst mit eigenen Augen, dann von schräg vorn."""
    name, state = states(text)
    rows = [("Java", [picture_first(java_faces(name, True, side, state, t), (200, 126)) for t in MOMENTS]),
            ("Bedrock", [picture_first(bedrock.faces(name, True, side, state, t), (200, 126)) for t in MOMENTS])]
    if outside:
        rows += [("Java F5", [picture_third(java_faces(name, False, side, state, t) + java_body(name, side, t), yaw, (200, 150)) for t in MOMENTS]),
                 ("Bedrock F5", [picture_third(bedrock.faces(name, False, side, state, t) + bedrock_body(bedrock, name, side, t), yaw, (200, 150)) for t in MOMENTS])]
    sheet = Image.new("RGB", (6 * 202, 14 + sum(tiles[0].height + 2 for _, tiles in rows)), (24, 26, 34))
    draw = ImageDraw.Draw(sheet)
    draw.text((3, 1), f"{text} {'rechts' if side == 'right' else 'links'}, attack_time {' '.join(map(str, MOMENTS))}", fill=(230, 220, 190))
    y = 14
    for title, tiles in rows:
        for i, tile in enumerate(tiles):
            sheet.paste(tile.convert("RGB"), (i * 202, y))
        draw.text((4, y + 2), title, fill=(230, 220, 190))
        y += tiles[0].height + 2
    return sheet


def pointing(before: np.ndarray, now: np.ndarray, hand: np.ndarray) -> np.ndarray:
    """Wohin die Spitze zeigt (Länge 1): vom handnahen zum fernsten Ende, beide in Ruhe bestimmt."""
    away = np.linalg.norm(before - hand, axis=1)
    way = now[away.argmax()] - now[away.argmin()]
    return way / np.linalg.norm(way)


def check_swing(bedrock: Bedrock, name: str) -> tuple:
    """(Abstand zu Java mitten im Schlag in Bildpunkten oder nichts, was falsch ist) – für eine Waffe."""
    state, wrong, worst = {"held": -1.0}, [], None
    corners = lambda faces: np.concatenate([f[0] for f in faces])  # noqa: E731
    mine = {t: bedrock.faces(name, True, "right", state, t) for t in (0.0, *MOMENTS)}
    kind = "spear" if lifted(name) else swing.kinds(name, kind_of(name))[0]
    if kind == "whack":
        worst = max(far(java_faces(name, True, "right", state, t), mine[t], 16)[0] for t in MOMENTS)
    elif kind in ("stab", "lunge", "spear"):
        ahead = pointing(corners(mine[0.0]), corners(mine[0.3]), np.array([0.6, -0.6, -0.6]))
        if ahead[2] > -0.45:
            wrong.append(f"sticht nicht nach vorn {np.round(ahead, 2)}")
    k = math.tan(math.radians(35))
    for t, faces in mine.items():
        p = corners(faces)
        p = p[p[:, 2] < -0.05]
        if not ((np.abs(p[:, 0]) < k * 16 / 9 * -p[:, 2]) & (np.abs(p[:, 1]) < k * -p[:, 2])).any():
            wrong.append(f"bei {t} nicht im Bild")
    still, hit = (corners(bedrock.faces(name, False, "right", state, t)) for t in (0.0, 0.3))
    if kind != "push" and np.ptp(still, axis=0).max() > 18 and pointing(still, hit, np.array([-6.0, 13, -1]))[2] > 0.2:
        wrong.append("von außen schlägt das untere Ende zu")
    return worst, wrong


def stack(pictures: list) -> Image.Image:
    sheet = Image.new("RGB", (max(r.width for r in pictures), sum(r.height for r in pictures)))
    y = 0
    for row in pictures:
        sheet.paste(row, (0, y))
        y += row.height
    return sheet


def main() -> None:
    p = argparse.ArgumentParser()
    p.add_argument("paket", type=Path)
    p.add_argument("bild", nargs="?")
    p.add_argument("gegenstaende", nargs="?")
    p.add_argument("--links", action="store_true")
    p.add_argument("--pruefen", action="store_true")
    p.add_argument("--schlag", action="store_true")
    p.add_argument("--ohne-aussen", action="store_true")
    p.add_argument("--yaw", type=float)
    a = p.parse_args()
    bedrock = Bedrock(a.paket)
    if a.pruefen:
        worst, n, swings, bad = [], 0, [], []
        for file in sorted((a.paket / "rp/attachables").glob("*.json")):
            name, shape = file.stem, json.loads(file.read_text(encoding="utf-8"))["minecraft:attachable"]["description"]["geometry"].get("default", "")
            if f"{MOD}:{name}" not in CTX.items or not (a.paket / f"rp/models/entity/item/{shape.split('.')[-1]}.geo.json").exists():
                continue
            art = kind_of(name)
            distance, wrong = check_swing(bedrock, name)
            swings += [(round(distance, 2), name)] if distance is not None else []
            bad += [f"{name}: {w}" for w in wrong]
            for state in ("", *(["@block"] if art == "shield" else ["@pull=0", "@pull=1"] if art in ("bow", "crossbow") or name in RAISED else []), *(["@loaded"] if art == "crossbow" else []),
                          *([f"@use={used}" for used in (.05, .3, .6)] if name in WAVED else []),
                          *([f"@eat={left}" for left in BITES] if "minecraft:consumable" in CTX.items[f"{MOD}:{name}"]["components"] else [])):
                for side in ("right", "left") if state in ("", "@block") else ("right",):
                    one, two, three, four = compare(bedrock, name + state, side)
                    near, colors = far(one, two, 16)
                    if name not in SPEARS and not (lifted(name) and side == "right"):          # beim Speer hebt Bedrock den Arm anders
                        more, others = far(three, four)
                        near, colors = max(near, more), colors + others
                    worst.append((round(near, 3), colors, name + state, side))
                    n += 1
        worst.sort(reverse=True)
        print(f"{n} Haltungen; größte Abweichung in Bildpunkten:", worst[0], "Ecken mit falscher Farbe:", sum(w[1] for w in worst), [w for w in worst if w[1]][:5])
        swings.sort(reverse=True)
        print(f"{len(swings)} Hiebe wie in Java; größte Abweichung mitten im Schlag in Bildpunkten:", swings[:3], "Falsch:", bad or "nichts")
        return
    if a.schlag:
        sheet = stack([series(bedrock, text, side, a.yaw or 60, not a.ohne_aussen) for text in a.gegenstaende.split(",") for side in (("right", "left") if a.links else ("right",))])
        sheet.save(a.bild)
        print(a.bild, sheet.size)
        return
    rows, yaw = [], a.yaw or 35
    for text in a.gegenstaende.split(","):
        for side in ("right", "left") if a.links else ("right",):
            one, two, three, four = compare(bedrock, text, side)
            name, state = states(text)
            three, four = three + java_body(name, side, state.get("used", 0.0), state.get("charge", 0.0), state), four + bedrock_body(bedrock, name, side, 0.0, state.get("charge", 0.0), state)
            tiles = [picture_first(one), picture_first(two), *(picture_third(faces, angle) for angle in (yaw, 180 - yaw) for faces in (three, four))]
            width = sum(t.width + 4 for t in tiles)
            row = Image.new("RGB", (width, 206), (24, 26, 34))
            x = 0
            for tile, title in zip(tiles, (f"{text} {side}: Java", "Bedrock", "Java F5", "Bedrock F5", "Java", "Bedrock")):
                row.paste(tile.convert("RGB"), (x, 14))
                ImageDraw.Draw(row).text((x + 3, 1), title, fill=(230, 220, 190))
                x += tile.width + 4
            rows.append(row)
    sheet = stack(rows)
    sheet.save(a.bild)
    print(a.bild, sheet.size)


if __name__ == "__main__":
    main()

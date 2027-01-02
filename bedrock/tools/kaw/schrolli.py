"""Schrolli der Schöpfer: Körper, Bilder und Bewegungen aller drei Gestalten.

Beim Aufzeichnen der Java-Mod stand er nur schwebend da. Hier entsteht er ganz: das vollständige Modell (Räder mit Augen, Strahlenkranz, Flammenkranz,
Beine, die Klinge aus Licht), je Gestalt ein Bild, in das sein Leuchten schon hineingerechnet ist (ein Durchgang statt drei), und seine Haltungen –
SchrolliModel.setupAnim, hier Zeile für Zeile nachgerechnet und Tick für Tick abgetastet.

- Was immer läuft (Schweben, Atmen, Schwingen, Räder, Flammen, Schritte), steht als Formel in den Bewegungen idle, gestalt und schritt.
- Gesten attack_<Nummer der Kunst> (Reihenfolge wie SchrolliEntity.Attack), death. Ihre Dauer kommt nach data/looks.js.
- Haltungen (kingdomsatwar:poses): flash (er leuchtet auf), true_form, almighty, ground (Beine und Klinge)."""
import json
import math
import re

import numpy as np
from PIL import Image

from . import rig
from .entity_looks import NAMES
from .rig import rnd

NAME = "schrolli"
WINGS = ("upper", "mid", "lower")
#: Reihenfolge von SchrolliEntity.Attack
ATTACKS = """NONE AWAKEN ASCEND LANCES HALO PILLARS STARFALL SMITE SUNBEAM ORB FEATHERS JUDGMENT SERAPHS BLINK GALE SUNWHEEL CHOIR WORD TIMESTOP PLANETS SUPERNOVA GENESIS
CONSTELLATION TWIN_HALOS APOCALYPSE EYE_BEAMS COMET WORLD_SPLIT RECREATION DESCEND RISE STRIKE SLASHES DASH WHIRL PLUNGE GUARD COUNTER WORLD_BLADE TRANSCEND LIGHT_CAGE
BLACK_HOLE SUNFALL PRISM BLADES FLARE SOLAR_JUDGMENT SUN_CLEAVE STUNNED EXIT""".split()
TICKS = dict(AWAKEN=150, ASCEND=230, LANCES=72, HALO=90, PILLARS=100, STARFALL=112, SMITE=64, SUNBEAM=128, ORB=110, FEATHERS=80, JUDGMENT=100, SERAPHS=64, BLINK=48, GALE=66, SUNWHEEL=172,
             CHOIR=108, WORD=86, TIMESTOP=132, PLANETS=132, SUPERNOVA=178, GENESIS=158, CONSTELLATION=128, TWIN_HALOS=124, APOCALYPSE=212, EYE_BEAMS=138, COMET=118, WORLD_SPLIT=100,
             RECREATION=172, DESCEND=46, RISE=34, STRIKE=80, SLASHES=74, DASH=66, WHIRL=64, PLUNGE=86, GUARD=76, COUNTER=30, WORLD_BLADE=134, TRANSCEND=290, LIGHT_CAGE=100, BLACK_HOLE=150,
             SUNFALL=132, PRISM=176, BLADES=112, FLARE=124, SOLAR_JUDGMENT=236, SUN_CLEAVE=84, STUNNED=80, EXIT=64)
GROUND = {"STRIKE", "SLASHES", "DASH", "WHIRL", "PLUNGE", "GUARD", "COUNTER", "WORLD_BLADE", "SUN_CLEAVE"}
#: Diese sehen in der Wahren Gestalt anders aus (mehr Hiebe): zweite Fassung „…_wahr“
TWICE = {"STRIKE", "SLASHES", "DASH"}
D = math.pi / 180
clamp = lambda v, a, b: max(a, min(b, v))


def bump(x, rise, hold, end):
    """Hüllkurve 0…1 wie Anim.bump: weich hinauf, halten, weich hinab."""
    if x < 0 or x >= end:
        return 0.0
    if x < rise:
        return math.sin(x / rise * math.pi / 2)
    return 1.0 if x < hold else math.cos((x - hold) / (end - hold) * math.pi / 2)


class Part:
    """Ein Knochen, wie ModelPart ihn kennt (Winkel im Bogenmaß, y nach unten)."""
    __slots__ = ("x", "y", "z", "rx", "ry", "rz", "sx", "sy", "sz", "rest")

    def __init__(self, raw):
        self.rest = (*raw["at"], *raw["rot"])
        self.reset()

    def reset(self):
        self.x, self.y, self.z, self.rx, self.ry, self.rz = self.rest
        self.sx = self.sy = self.sz = 1.0

    def values(self):
        return np.array([math.degrees(self.rx), math.degrees(self.ry), math.degrees(self.rz), self.x, -self.y, self.z, self.sx, self.sy, self.sz])


class Model:
    def __init__(self, parts):
        self.p = {raw["name"]: Part(raw) for raw in parts}

    def wing(self, w, joint, weight, degrees, axis="rz"):
        for side, sign in (("left", 1), ("right", -1)):
            part = self.p[f"wing_{WINGS[w]}_{side}" + ("", "_mid", "_tip")[joint]]
            setattr(part, axis, getattr(part, axis) + sign * degrees * D * weight)

    def add(self, name, w, x, y, z):
        part = self.p[name]
        part.rx, part.ry, part.rz = part.rx + x * D * w, part.ry + y * D * w, part.rz + z * D * w

    def toward(self, name, w, x, y, z):
        """Auf eine feste Haltung zu (gewichtet) – statt sie hinzuzufügen."""
        if w <= 0:
            return
        part, w = self.p[name], min(w, 1.0)
        part.rx, part.ry, part.rz = (a + (b * D - a) * w for a, b in ((part.rx, x), (part.ry, y), (part.rz, z)))

    def sword(self, w, ax, ay, az, fx, bx):
        self.toward("right_arm", w, ax, ay, az), self.toward("right_forearm", w, fx, 0, 0), self.toward("blade", w, bx, 0, -10)

    def off(self, w, ax, ay, az, fx):
        self.toward("left_arm", w, ax, ay, az), self.toward("left_forearm", w, fx, 0, 0)

    def legs(self, w, lx, lsx, rx, rsx):
        self.toward("left_leg", w, lx, 0, -5), self.toward("left_shin", w, lsx, 0, 0), self.toward("left_foot", w, -(lx + lsx), 0, 0)
        self.toward("right_leg", w, rx, 0, 5), self.toward("right_shin", w, rsx, 0, 0), self.toward("right_foot", w, -(rx + rsx), 0, 0)

    def crouch(self, w, c):
        self.legs(w, -16 - 46 * c, 14 + 62 * c, 14 + 10 * c, 16 + 58 * c)

    def plant(self, side):
        leg, shin, foot = (self.p[f"{side}_{n}"] for n in ("leg", "shin", "foot"))
        a, b = leg.rx, leg.rx + shin.rx
        c = b + foot.rx
        sole = 2.8 * math.cos(c) + (5.7 * math.sin(c) if c > 0 else -1.9 * math.sin(c))
        drop = 23.4 - (11 * math.cos(a) + 9.6 * math.cos(b)) * math.cos(leg.rz) - sole
        leg.y += drop
        return drop

    # ------------------------------------------------------------------------------------------------ SchrolliModel.setupAnim ohne das, was immer läuft
    def pose(self, attack="NONE", a=0.0, g=0.0, truly=False, death=0.0, stride=0.0, phase=0.0):
        """Setzt die Haltung und gibt alle Werte zurück: { Knochen: [Drehung, Ort, Maßstab] }."""
        for part in self.p.values():
            part.reset()
        n = TICKS.get(attack, 0)
        v = dict.fromkeys("raise bothUp point haloWind haloThrow orbWind orbThrow smiteUp slam spread wingsUp beat kneel sing sweepArm stab dive glare".split(), 0.0)
        match attack:
            case "LANCES": v["raise"] = bump(a, 8, 50, 66)
            case "HALO": v["haloWind"], v["haloThrow"] = bump(a, 10, 14, 17), bump(a - 15, 3, 8, 22)
            case "PILLARS": v["raise"], v["stab"] = bump(a, 6, 72, 92), bump(a - 30, 3, 5, 12) + bump(a - 64, 3, 5, 12)
            case "STARFALL" | "APOCALYPSE": v["bothUp"] = bump(a, 12, n - 16, n - 2)
            case "SMITE": v["smiteUp"], v["slam"] = bump(a, 8, 30, 34), bump(a - 32, 2, 8, 26)
            case "SUNBEAM" | "CONSTELLATION": v["point"] = bump(a, 14, n - 16, n - 2)
            case "ORB": v["orbWind"], v["orbThrow"] = bump(a, 10, 16, 19), bump(a - 17, 2, 8, 22)
            case "FEATHERS":
                v["wingsUp"] = bump(a, 12, 60, 76)
                v["spread"], v["beat"] = 0.4 * v["wingsUp"], sum(bump(a - t, 2, 3, 8) for t in (17, 31, 45))
            case "JUDGMENT": v["point"], v["raise"] = bump(a, 8, 64, 70), bump(a - 64, 3, 14, 30)
            case "SERAPHS" | "TWIN_HALOS": v["spread"] = bump(a, 10, n - 16, n - 2)
            case "BLINK": v["sweepArm"] = bump(a - 16, 2, 6, 16)
            case "GALE": v["wingsUp"], v["beat"] = bump(a, 24, 28, 31), bump(a - 29, 2, 6, 22)
            case "SUNWHEEL": v["spread"] = bump(a, 20, 150, 168)
            case "CHOIR": v["sing"] = bump(a, 10, 92, 106)
            case "WORD": v["bothUp"], v["spread"], v["glare"] = bump(a, 24, 54, 58), bump(a - 54, 2, 10, 28), bump(a, 6, 58, 64)
            case "TIMESTOP": v["raise"] = bump(a, 10, 110, 128)
            case "PLANETS": v["bothUp"], v["orbThrow"] = bump(a, 8, 40, 46), sum(bump(a - t, 2, 6, 14) for t in (45, 65, 85))
            case "SUPERNOVA":
                v["bothUp"], v["spread"] = bump(a, 16, 138, 146), bump(a - 138, 3, 12, 36)
                v["wingsUp"] = v["bothUp"]
            case "GENESIS": v["point"], v["spread"] = bump(a, 20, 106, 112), bump(a - 108, 2, 12, 46)
            case "EYE_BEAMS": v["glare"], v["spread"] = bump(a, 6, 112, 120), 0.35 * bump(a, 20, 112, 128)     # (in Java nur der gesenkte Blick; die Arme ein wenig geöffnet)
            case "COMET": v["dive"], v["kneel"], v["smiteUp"] = bump(a, 6, 66, 70), bump(a - 68, 2, 10, 34), bump(a - 36, 4, 30, 36)
            case "WORLD_SPLIT": v["raise"], v["stab"] = bump(a, 10, 22, 26) + bump(a - 44, 6, 56, 60), bump(a - 22, 2, 6, 16) + bump(a - 56, 2, 6, 16)
            case "RECREATION": v["bothUp"] = v["sing"] = bump(a, 16, 150, 168)
            case "STUNNED": v["kneel"] = bump(a, 8, 66, 80)
            case "AWAKEN":
                v["spread"] = v["wingsUp"] = bump(a, 10, 80, 100)
                v["raise"] = bump(a - 88, 6, 46, 62)
            case "ASCEND":
                v["bothUp"], v["spread"] = bump(a, 20, 64, 72), bump(a - 110, 10, 80, 118)
                v["wingsUp"] = max(v["bothUp"], v["spread"])
            case "TRANSCEND":
                v["bothUp"], v["spread"] = bump(a, 20, 74, 84), bump(a - 150, 10, 100, 138)
                v["wingsUp"] = max(v["bothUp"], v["spread"])
            case "LIGHT_CAGE": v["raise"], v["stab"] = bump(a, 8, 50, 64), bump(a - 46, 2, 5, 12)
            case "BLACK_HOLE": v["point"], v["spread"] = bump(a, 10, 116, 124), bump(a - 122, 2, 10, 26)
            case "SUNFALL": v["bothUp"] = bump(a, 10, 108, 124)
            case "PRISM": v["spread"], v["sing"] = bump(a, 12, 150, 170), bump(a, 20, 140, 160)
            case "BLADES": v["raise"], v["stab"] = bump(a, 4, 96, 110), sum(bump(a - t, 2, 4, 10) for t in (6, 42, 76))
            case "FLARE": v["point"], v["wingsUp"] = bump(a, 8, 100, 120), bump(a, 12, 96, 118) * 0.6
            case "SOLAR_JUDGMENT":
                v["bothUp"], v["spread"] = bump(a, 14, 208, 214), bump(a - 214, 2, 8, 22)
                v["wingsUp"] = v["bothUp"]
        for key in ("raise", "stab", "beat", "orbThrow", "spread"):
            v[key] = min(1.0, v[key])
        turn = 1 - 2 * clamp((a - 17) / 4, 0, 1)
        for key, moves in {
            "raise": (("right_arm", -125, 0, 14), ("right_forearm", 20, 0, 0), ("scepter", 105, 0, 0)), "stab": (("right_arm", 40, 0, 0), ("body", 6, 0, 0)),
            "bothUp": (("right_arm", -140, 0, 20), ("right_forearm", 20, 0, 0), ("scepter", 120, 0, 0), ("left_arm", -145, 0, -14), ("left_forearm", 50, 0, 0), ("orb", 95, 0, 0), ("head", -20, 0, 0), ("body", -6, 0, 0)),
            "point": (("right_arm", -64, 0, 6), ("right_forearm", 24, 0, 0), ("scepter", -40, 0, 0), ("left_arm", -30, 0, -10)),
            "haloWind": (("right_arm", -150, 0, -20), ("right_forearm", -60, 0, 0)), "haloThrow": (("right_arm", -80, 0, 0), ("right_forearm", 20, 0, 0), ("body", 8, -12, 0)),
            "orbWind": (("left_arm", -140, 0, 10), ("left_forearm", -40, 0, 0)), "orbThrow": (("left_arm", -62, 0, 0), ("left_forearm", 40, 0, 0), ("body", 8, 12, 0)),
            "smiteUp": (("right_arm", -150, 0, 10), ("left_arm", -150, 0, -10), ("scepter", 100, 0, 0), ("body", -8, 0, 0)),
            "slam": (("right_arm", -30, 0, 0), ("right_forearm", -20, 0, 0), ("scepter", -60, 0, 0), ("left_arm", -40, 0, -6), ("body", 22, 0, 0), ("head", -12, 0, 0)),
            "spread": (("right_arm", 26, 0, 80), ("left_arm", 18, 0, -82), ("right_forearm", 24, 0, 0), ("left_forearm", 40, 0, 0), ("head", -10, 0, 0)),
            "sing": (("head", -22, 0, 0), ("right_arm", 0, 0, 22), ("left_arm", 0, 0, -22)), "sweepArm": (("right_arm", -70, 70 * turn, 0), ("body", 0, -18 * turn, 0)),
            "glare": (("head", 10, 0, 0),), "kneel": (("body", 28, 0, 0), ("head", 18, 0, 0), ("right_arm", 30, 0, 10), ("left_arm", 30, 0, -10)),
        }.items():
            for name, *turned in moves:
                self.add(name, v[key], *turned)

        shield = whirl = 0.0
        airborne = self.ground(attack, a, g, truly, stride, phase)
        match attack:
            case "GUARD": shield, v["beat"] = bump(a, 6, 66, 70), max(v["beat"], bump(a - 67, 2, 4, 9))
            case "WHIRL": whirl = bump(a - 10, 6, 36, 46)
            case "PLUNGE": v["beat"], v["dive"], v["wingsUp"] = bump(a - 9, 2, 4, 12), bump(a - 38, 2, 8, 10), bump(a - 18, 6, 20, 24)
            case "DESCEND": v["dive"], v["spread"], v["wingsUp"] = bump(a - 7, 4, 16, 19), bump(a - 24, 3, 8, 22), bump(a, 4, 6, 9)
            case "RISE": v["wingsUp"], v["beat"] = bump(a, 6, 10, 13), bump(a - 12, 2, 4, 14)
            case "DASH": v["dive"] = min(1.0, 0.6 * (bump(a - 19, 2, 12, 18) + bump(a - 41, 2, 12, 18)))
        for w in range(3):
            pick = lambda *values: values[w]
            for joint, weight, degrees, axis in (
                    (0, g, pick(6, 6, 12), "rz"), (0, g, -14, "ry"), (0, shield, pick(70, 78, 70), "ry"), (1, shield, 58, "ry"), (2, shield, 38, "ry"), (0, shield, pick(22, 4, -18), "rz"),
                    (0, whirl, pick(30, 0, -26), "rz"), (0, whirl, -10, "ry"), (0, v["wingsUp"], pick(-30, -30, -18), "rz"), (1, v["wingsUp"], -12, "rz"), (0, v["wingsUp"], 18, "ry"),
                    (0, v["beat"], pick(46, 38, 38), "rz"), (1, v["beat"], 18, "rz"), (0, v["beat"], -26, "ry"), (0, v["spread"], -10, "rz"), (0, v["spread"], 10, "ry"),
                    (0, v["dive"], pick(50, 30, 30), "rz"), (0, v["dive"], 40, "ry"), (0, v["kneel"], 28, "rz"), (1, v["kneel"], 14, "rz"), (0, death, 32, "rz"), (1, death, 20, "rz")):
                self.wing(w, joint, weight, degrees, axis)
        if attack == "WORLD_BLADE":
            grow, edge = bump(a - 6, 24, 104, 124), self.p["blade_edge"]
            edge.sy, edge.sx, edge.sz = 1 + 3 * grow, 1 + 0.9 * grow, 1 + 0.9 * grow
        if g >= 0.999 and not airborne:
            self.p["body"].y += (self.plant("left") + self.plant("right")) * 0.5
        if g > 0.01:
            left, right = self.p["left_leg"].rx, self.p["right_leg"].rx
            self.p["robe_front"].rx -= max(0.0, -min(left, right)) * 0.8 * g
            self.p["robe_back"].rx += max(0.0, max(left, right)) * 0.8 * g
            for side in ("front", "back", "left", "right"):
                self.p[f"robe_{side}_low"].sy = 1 - 0.22 * g
        limit = {"ASCEND": 70, "TRANSCEND": 84}.get(attack)
        if limit and a < limit:                                     # seine Gestalt bebt, ehe sie zerbricht
            shake = a / limit
            self.p["body"].rx += math.sin(a * 2.3) * 0.05 * shake
            self.p["body"].rz += math.sin(a * 2.9) * 0.05 * shake
            self.add("head", shake, -28, 0, 0)
        for name, x, y, z in (("body", -14, 0, 0), ("head", -26, 0, 0), ("right_arm", 10, 0, 34), ("left_arm", 10, 0, -34)):
            self.add(name, death, x, y, z)
        if death:                                                   # die Räder lösen sich und sinken fort
            for name, down, axis, turned in (("true_ring_a", 24, "rx", 1.4), ("true_ring_b", 16, "rz", 1.1), ("almighty_ring", 30, "rx", 1.2)):
                part = self.p[name]
                part.y += death * down
                setattr(part, axis, getattr(part, axis) + death * turned)
            self.p["almighty_flames"].sx = self.p["almighty_flames"].sy = 1 - death * 0.8
        return {name: part.values() for name, part in self.p.items()}

    def ground(self, attack, a, g, truly, stride, phase):
        """Kampfhaltung, Schritte und die Hiebe der Klinge; wahr, solange er in der Luft ist."""
        if g <= 0:
            return False
        sword, off, legs, crouch = self.sword, self.off, self.legs, self.crouch
        body, head = (lambda w, x, y=0, z=0: self.toward("body", w, x, y, z)), (lambda w, x: self.toward("head", w, x, 0, 0))
        sword(g, -12, 0, 30, -40, -75), off(g, -40, -10, 14, -48), body(g, 6, 10), crouch(g, 0)
        if stride > 0.01:
            swing = math.sin(phase) * 24 * stride
            p = self.p
            p["left_leg"].rx -= swing * D
            p["right_leg"].rx += swing * D
            p["left_shin"].rx += max(0.0, math.sin(phase + 1.3)) * 30 * stride * D
            p["right_shin"].rx += max(0.0, math.sin(phase + 1.3 + math.pi)) * 30 * stride * D
            p["left_foot"].rx += swing * 0.4 * D
            p["right_foot"].rx -= swing * 0.4 * D
            p["body"].rz += math.sin(phase) * 2 * stride * D
            p["left_arm"].rx += swing * 0.5 * D
        match attack:
            case "DESCEND":
                land = bump(a - 24, 1.5, 6, 22)
                crouch(land, 0.85), sword(land, -22, 0, 48, -20, 100), off(land, -30, 0, -55, -20), body(land, 24), head(land, -16)
                return a < 24
            case "RISE":
                dip = bump(a, 6, 10, 14)
                crouch(dip, 0.7), body(dip, 16)
            case "STRIKE":
                hits = (16, 30, 44, 62) if truly else (18, 36, 60)
                for i, h in enumerate(hits):
                    if i == len(hits) - 1:                          # der Spaltschlag: beide Hände über dem Kopf, dann hinab
                        up, down = bump(a - (h - 14), 8, 13, 14), bump(a - (h - 1), 1.5, 9, 20)
                        sword(up, -172, 0, 8, -22, 164), off(up, -168, 0, -12, -26), body(up, -10), head(up, -12), crouch(up, 0.15)
                        sword(down, -62, 0, -6, -16, 195), off(down, -64, 0, 16, -16), body(down, 26), head(down, -14), crouch(down, 0.6)
                        continue
                    wind, cut = bump(a - (h - 9), 6, 8, 9), bump(a - (h - 1), 1.5, 4, 12)
                    if i % 2 == 0:
                        sword(wind, -165, 30, 25, -30, 150), body(wind, -4, 28), off(wind, -60, 0, 20, -40)
                        sword(cut, -55, -45, -15, -10, 185), body(cut, 14, -24), off(cut, -20, 0, -30, -30)
                    else:
                        sword(wind, -55, -45, -15, -10, 185), body(wind, 14, -24)
                        sword(cut, -150, 50, 35, -20, 160), body(cut, -4, 26), off(cut, -40, 0, -10, -40)
                    crouch(max(wind, cut), 0.25)
            case "SLASHES":
                for i, h in enumerate((16, 30, 44, 58) if truly else (18, 34, 50)):
                    wind, cut, side = bump(a - (h - 7), 5, 6, 7), bump(a - (h - 1), 1.5, 3, 10), 1 if i % 2 == 0 else -1
                    sword(wind, -52, 72 * side, 10 * side, -10, 178), body(wind, 8, 30 * side)
                    sword(cut, -52, -78 * side, -10 * side, -10, 178), body(cut, 12, -30 * side)
                    off(max(wind, cut), -30, 0, -40 * side, -30), crouch(max(wind, cut), 0.4)
            case "DASH":
                for go in (20, 42) if truly else (20,):
                    aim, run = bump(a - (go - 18), 8, 17, 18), bump(a - (go - 1), 1.5, 12, 20)
                    sword(aim, 20, 0, 26, -30, -80), off(aim, -70, 0, 10, -20), body(aim, 18, 22), crouch(aim, 0.7)
                    sword(run, -88, 0, 0, 0, 178), off(run, 12, 0, -24, -20), body(run, 26, -8), legs(run, -48, 30, 34, 8)
            case "WHIRL":
                wind, spin = bump(a, 8, 15, 17), bump(a - 15, 2, 30, 40)
                sword(wind, -80, 80, 0, -5, 175), body(wind, 2, 34), off(wind, -70, -20, 30, -30), crouch(wind, 0.5)
                sword(spin, -84, 58, 0, -4, 178), off(spin, -20, 0, -70, -10), body(spin, 8, 10), crouch(spin, 0.35)
            case "PLUNGE":
                dip, hold, kneel = bump(a, 6, 9, 11), bump(a - 10, 6, 36, 37), bump(a - 46, 1, 28, 40)
                crouch(dip, 0.8), sword(dip, -40, 0, 20, -40, 120)
                sword(hold, -150, 0, -6, -40, 10), off(hold, -150, 0, 10, -40), body(hold, 6), legs(hold if a < 38 else 0, -60, 90, -20, 70)
                fall = bump(a - 38, 2, 8, 9)
                sword(fall, -60, 0, -10, -40, 280), off(fall, -60, 0, 14, -40), legs(fall, -10, 10, 10, 10)
                crouch(kneel, 1), sword(kneel, -48, 0, -8, -30, 258), off(kneel, -48, 0, 16, -30), body(kneel, 30), head(kneel, -20)
                return 10 < a < 46
            case "GUARD":
                w = bump(a, 6, 66, 72)
                sword(w, -55, -10, -15, -50, 105), off(w, -52, 0, 26, -50), body(w, 4), legs(w, -22, 26, 22, 22)
            case "COUNTER":
                wind, cut = bump(a, 3, 6, 8), bump(a - 7, 1.5, 6, 16)
                sword(wind, -80, -80, -10, -20, 190), body(wind, 6, -30)
                sword(cut, -80, 85, 15, -10, 185), body(cut, 12, 32), off(max(wind, cut), -30, 0, -40, -30), crouch(max(wind, cut), 0.45)
            case "SUN_CLEAVE":
                lift, chop = bump(a - 2, 12, 29, 32), bump(a - 32, 1.5, 22, 46)
                sword(lift, -176, 0, 8, -10, 170), off(lift, -170, 0, -12, -14), body(lift, -10), head(lift, -18), crouch(lift, 0.2)
                sword(chop, -58, 0, -6, -12, 196), off(chop, -60, 0, 16, -14), body(chop, 30), head(chop, -16), crouch(chop, 0.75)
            case "WORLD_BLADE":
                up, sweep, lift, chop = bump(a - 2, 10, 40, 44), bump(a - 42, 2, 20, 24), bump(a - 62, 10, 22, 24), bump(a - 85, 1.5, 18, 40)
                sword(up, -176, 0, 10, -6, 182), off(up, -172, 0, -12, -10), body(up, -8), head(up, -22)
                sword(sweep, -62, 60, -5, 0, 167), off(sweep, -20, 0, -60, -10), body(sweep, 10, 16), crouch(sweep, 0.5)
                sword(lift, -172, 0, 8, -15, 160), off(lift, -168, 0, -12, -20), body(lift, -8)
                sword(chop, -60, 0, -6, -10, 175), off(chop, -62, 0, 16, -12), body(chop, 28), crouch(chop, 0.7)
        return False


# ---------------------------------------------------------------------------------------------------------------- Bewegungen
KINDS = (("rotation", slice(0, 3), 0.0), ("position", slice(3, 6), 0.0), ("scale", slice(6, 9), 1.0))


def track(frames, bases, step=1) -> dict:
    """Haltungen minus Grundhaltung -> Schlüsselbilder je Knochen."""
    times = np.arange(len(frames)) * step * 0.05
    out = {}
    for name in frames[0]:
        for kind, part, rest in KINDS:
            now, base = np.array([f[name][part] for f in frames]), np.array([b[name][part] for b in bases])
            d = now / np.where(np.abs(base) < 1e-6, 1, base) if kind == "scale" else now - base
            if np.abs(d - rest).max() > (0.05 if kind == "rotation" else 0.004):
                out.setdefault(NAMES.get(name, name), {})[kind] = rig.keyframes(times, d, kind)
    return out


def clips(model) -> tuple:
    """Alle Gesten und ihre Dauer in Ticks."""
    found, ticks = {}, {}
    tempo = "query.anim_time + query.delta_time * query.property('kingdomsatwar:tempo')"
    for number, attack in enumerate(ATTACKS):
        if attack in ("NONE", "EXIT"):
            continue
        n = TICKS[attack]
        # Landung und Aufschwung: Beine und Klinge wachsen dabei (so schnell wie im Spiel: 0,09 je Tick)
        grown = (lambda a: 1.0) if attack in GROUND else (lambda a: clamp((a - 24) * 0.17, 0, 1)) if attack == "DESCEND" else (lambda a: clamp(1 - (a - 12) * 0.17, 0, 1)) if attack == "RISE" else (lambda a: 0.0)
        for truly in (False, True) if attack in TWICE else (False,):
            frames, bases = [model.pose(attack, a, grown(a), truly) for a in range(n + 1)], [model.pose("NONE", 0, grown(a)) for a in range(n + 1)]
            clip = f"attack_{number}" + ("_wahr" if truly else "")
            found[clip] = {"animation_length": rnd(n / 20), "anim_time_update": tempo, "bones": track(frames, bases)}
            ticks[clip] = n
    n = 260
    frames = [model.pose("NONE", 0, 0, death=clamp(a / n, 0, 1)) for a in range(0, n + 1, 5)]
    found["death"] = {"animation_length": n / 20, "loop": "hold_on_last_frame", "bones": track(frames, [model.pose()] * len(frames), 5)}
    ticks["death"] = n
    return found, ticks


#: Molang: Sinus von t·k (t in Ticks, k im Bogenmaß je Tick)
wave = lambda k, amp, shift=0.0, fn="sin": f"{rnd(amp, 3)} * math.{fn}(query.life_time * {rnd(k * 20 / D, 2)} + {rnd(shift / D, 1)})"
#: So weit sind Beine und Klinge geformt; so weit die Wahre Gestalt, der Allmächtige
G, TRUE, ALL = "variable.p_ground", "variable.p_true_form", "variable.p_almighty"


def always() -> dict:
    """Was immer läuft: schweben, atmen, wehen, Räder, Flammen, Beine und Klinge."""
    b = {}

    def put(name, **channels):
        entry = b.setdefault(name, {})
        for kind, value in channels.items():
            old = entry.setdefault(kind, [1, 1, 1] if kind == "scale" else [0, 0, 0])
            entry[kind] = [v if o in (0, 1) else f"{o} + {v}" if v != 0 else o for o, v in zip(old, value)]
    put("body", position=[0, f"(-1.1 * (1 - {G})) * math.sin(query.life_time * {rnd(0.06 * 20 / D, 2)})", 0], rotation=[wave(0.045, 1.72), 0, 0])
    for w, name in enumerate(WINGS):
        amp = 9 if w == 1 else 7
        for j, joint in enumerate(("", "_mid", "_tip")):
            beat = f"math.sin(variable.fluegel - {rnd((w * 0.55 + j * 0.5) / D, 1)}) * {rnd(amp * (1 if j == 0 else 0.6), 2)} * (1 - 0.55 * {G})"
            sweep = f"math.cos(variable.fluegel - {rnd(w * 0.55 / D, 1)}) * 3" if j == 0 else 0
            put(f"wing_{name}_left{joint}", rotation=[0, sweep, beat])
            put(f"wing_{name}_right{joint}", rotation=[0, f"-({sweep})" if sweep else 0, f"-({beat})"])
    for i, side in enumerate(("front", "back", "left", "right")):
        for bone, amp, late in ((f"robe_{side}", 3, 0), (f"robe_{side}_low", 6, 0.8)):
            put(bone, rotation=[wave(0.07, amp, i * 1.3 - late), 0, 0] if i < 2 else [0, 0, wave(0.07, amp, i * 1.3 - late)])
    put("hair_back", rotation=["4 + " + wave(0.08, 4), 0, 0])
    put("hair_tip", rotation=[wave(0.08, 7, -0.7), 0, 0])
    put("rightArm", rotation=[0, 0, wave(0.05, 2)])
    put("leftArm", rotation=[0, 0, wave(0.05, -2, 0.8)])
    spin = lambda k: f"query.life_time * {rnd(k * 20 / D, 2)}"
    put("halo", rotation=[0, 0, spin(0.012)])
    put("halo_inner", rotation=[0, 0, spin(-0.03)])
    put("scepter_head", rotation=[0, spin(0.05), 0])
    # die Wahre Gestalt und der Allmächtige
    put("crown", scale=[f"1 + 0.45 * {TRUE} + 0.25 * {ALL}"] * 3)
    put("true_rings", rotation=[wave(0.017, 6.88), 0, 0], scale=[f"math.max(0.01, {TRUE})"] * 3)
    put("true_ring_a", rotation=[wave(0.013, 20.05), spin(0.035), 0])
    put("true_ring_b", rotation=[0, spin(-0.026), wave(0.011, 17.19, 1)])
    put("true_corona", rotation=[0, 0, spin(-0.018)], scale=[f"math.max(0.01, {TRUE})"] * 3)
    put("almighty_ring_spin", rotation=[0, spin(0.02), 0])
    put("almighty_ring", rotation=[0, 0, wave(0.011, 4.58)], scale=[f"math.max(0.01, {ALL})"] * 3)
    put("almighty_flames", rotation=[0, 0, spin(0.012)], scale=[f"math.max(0.01, {ALL})"] * 3)
    for k in range(32):
        put(f"almighty_flame_{k}", rotation=[0, 0, wave(0.21, 4.58, k * 2.3)], scale=[1, f"0.8 + {wave(0.31, 0.28, k * 1.7)} + {wave(0.83, 0.1, k * 0.6)}", 1])
    # Beine und Klinge formen sich aus Licht, Zepter und Weltkugel vergehen dafür
    form, melt = f"math.min(1, {G} * 1.25 + 0.001)", f"math.max(0.001, 1 - {G} * 1.6)"
    for leg in ("leftLeg", "rightLeg"):
        put(leg, scale=[1, form, 1])
    put("blade", scale=[form] * 3)
    put("scepter", scale=[melt] * 3)
    put("orb", scale=[melt] * 3)
    return b


def steps(model) -> dict:
    """Lange, ruhige Schritte: ein ganzer Doppelschritt, über den zurückgelegten Weg abgespielt."""
    still, n = model.pose("NONE", 0, 1), 32
    return track([model.pose("NONE", 0, 1, stride=1, phase=2 * math.pi * i / n) for i in range(n + 1)], [still] * (n + 1))


# ---------------------------------------------------------------------------------------------------------------- Bilder und Modell
FORMS = ("", "_true", "_almighty")


def round_studs(image):
    """Die Zierden auf der Stola werden runde Knöpfe (vier Zeilen statt drei) – nichts daran soll wie ein Zeichen aussehen."""
    a = np.array(image)
    for top in (97, 106):
        if (a[top, 30:34] != a[top - 1, 30:34]).any():
            a[top + 3, 30:34], a[top + 2, 30:34] = a[top, 30:34], a[top + 1, 30:34]
    return Image.fromarray(a)


#: Welche Seite eines Kastens (Bedrock) wohin schaut
SIDES = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (-1, 0, 0), "west": (1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}


def shading(model: dict) -> np.ndarray:
    """Wie hell jede Bildstelle steht (0…1, 640 × 640), nach der Lage ihrer Fläche in Ruhe: oben hell, vorn und hinten etwas dunkler, die Seiten noch etwas, unten am dunkelsten.

    Er leuchtet in Java mit vollem Licht, aber jede Fläche behält ihren Schatten. Auf dem Gerät nimmt `ignore_lighting` ihn weg: Dann ist jeder Kasten ringsum gleich weiß, und
    Weltkugel, Stern und Schwingen sehen aus wie Klötze (Film von der PS5, 26.12.). Darum steht der Schatten hier im Bild. Teilen sich Flächen eine Bildstelle, gilt ihr Mittel."""
    turns, bones = {}, {b["name"]: b for b in model["bones"]}

    def turned(x, y, z):          # Bedrocks Drehsinn: x und z laufen andersherum als y
        (cx, sx), (cy, sy), (cz, sz) = ((math.cos(a * D), math.sin(a * D)) for a in (x, y, z))
        return np.array([[cz, sz, 0], [-sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, sx], [0, -sx, cx]])

    def world(name):
        if name not in turns:
            b = bones[name]
            turns[name] = (world(b["parent"]) if b.get("parent") in bones else np.eye(3)) @ turned(*b.get("rotation", (0, 0, 0)))
        return turns[name]
    lamps = [np.array(v) / np.linalg.norm(v) for v in ((0.35, 1, -0.65), (-0.35, 1, 0.65))]          # wie Lighting.setupLevel, die Seiten etwas heller
    total, count = np.zeros((640, 640)), np.zeros((640, 640))
    for name, b in bones.items():
        for c in b.get("cubes", ()):
            m = world(name) @ turned(*c.get("rotation", (0, 0, 0)))
            for side, face in (c["uv"].items() if isinstance(c["uv"], dict) else ()):
                n = m @ np.array(SIDES[side], float)
                light = min(1.0, 0.4 + 0.6 * sum(max(0.0, float(n @ lamp)) for lamp in lamps))
                (u, v), (du, dv) = face["uv"], face.get("uv_size", (0, 0))
                x0, x1, y0, y1 = (int(round(k)) for k in (min(u, u + du), max(u, u + du), min(v, v + dv), max(v, v + dv)))
                total[y0:max(y1, y0 + 1), x0:max(x1, x0 + 1)] += light
                count[y0:max(y1, y0 + 1), x0:max(x1, x0 + 1)] += 1
    return np.where(count > 0, total / np.maximum(count, 1), 1.0)


def textures(ctx, model: dict) -> None:
    """Je Gestalt ein Bild: Das Leuchten (in Java zwei weitere Durchgänge, die Licht addieren) und die Schatten der Flächen sind hineingerechnet."""
    folder = "assets/kingdomsatwar/textures/entity/schrolli/"
    load = lambda name: np.asarray(round_studs(Image.open(ctx.source(f"{folder}{name}.png")).convert("RGBA")), float)
    light_of = shading(model)[..., None]
    for i, form in enumerate(FORMS):
        base, glow = load(f"schrolli{form}"), load(f"schrolli{form}_glow")
        shine = (0.88, 0.7, 0.62)[i]
        # (warme Schatten: Rot verliert am wenigsten, sonst wird das Gold oliv) Auch was leuchtet, behält einen Hauch davon: Sonst wäre der Stern ein Fleck
        light = glow[..., :3] * glow[..., 3:] / 255 * (1 - np.array([0.3, 0.38, 0.46]) * (1 - light_of))
        dim = base[..., :3] * (1 - np.array([0.48, 0.6, 0.72]) * (1 - light_of))
        # Licht addieren, ohne die hellen Stellen auszubrennen
        out = 255 - (255 - dim) * (1 - light * shine / 255)
        picture = np.concatenate([out, np.where(glow[..., 3:] > 0, np.maximum(base[..., 3:], 254), base[..., 3:])], -1)
        save(ctx, f"textures/kaw/entity/schrolli{'' if not i else f'_{i}'}.png", Image.fromarray(picture.round().clip(0, 255).astype(np.uint8), "RGBA"))
    # der Lichthof der Sonne hinter dem Allmächtigen: warmer Schein, darin acht Strahlen
    n = 128
    y, x = (np.mgrid[0:n, 0:n] + 0.5) / n * 2 - 1
    r, a = np.hypot(x, y), np.arctan2(y, x)
    glow = np.clip(1 - r, 0, 1)
    rays = np.clip(np.cos(a * 4), 0, 1) ** 18 * np.clip(1 - r * 1.02, 0, 1) * 0.8 + np.clip(np.cos(a * 4 + math.pi), 0, 1) ** 26 * np.clip(1 - r * 1.35, 0, 1) * 0.6
    alpha = np.clip(glow ** 1.6 * 0.72 + rays * 0.5, 0, 1)
    heat = np.clip(glow * 1.5, 0, 1)[..., None]
    color = np.array([255, 150, 48]) * (1 - heat) + np.array([255, 240, 190]) * heat
    save(ctx, "textures/kaw/entity/schrolli_hof.png", Image.fromarray(np.concatenate([color, alpha[..., None] * 235], -1).round().astype(np.uint8), "RGBA"))


def save(ctx, path, image):
    file = ctx.rp / path
    ctx._make_room(file)
    file.parent.mkdir(parents=True, exist_ok=True)
    file.unlink(missing_ok=True)
    image.save(file, optimize=True)


def body(parts) -> dict:
    data, _ = rig.geometry("geometry.kaw.schrolli", parts, (640, 640), NAMES)
    model = data["minecraft:geometry"][0]
    model["description"].update({"visible_bounds_width": 16, "visible_bounds_height": 14, "visible_bounds_offset": [0, 4, 0]})
    bones = {b["name"]: b for b in model["bones"]}
    # auf der Weltkugel sitzt ein geschliffener Stein, kein Aufsatz
    orb = bones["orb"]["cubes"]
    gem = orb[5]
    x, y, z = (gem["origin"][i] + gem["size"][i] / 2 for i in range(3))
    faces = {side: dict(face) for side, face in gem["uv"].items()} if isinstance(gem["uv"], dict) else gem["uv"]
    del orb[5:]
    orb.append({"origin": rig.vec(x - 0.8, y - 1.0, z - 0.8), "size": [1.6, 1.6, 1.6], "pivot": rig.vec(x, y - 0.2, z), "rotation": [45, 0, 45], "uv": faces if isinstance(faces, dict) else {f: {"uv": [faces[0] + 1, faces[1] + 1], "uv_size": [1, 1]} for f in ("north", "south", "east", "west", "up", "down")}})
    # der Lichthof: eine Scheibe hinter dem Rücken, 144 Bildpunkte groß (neun Blöcke im Spiel, mit ihm wachsend)
    halo = {"description": {"identifier": "geometry.kaw.schrolli.hof", "texture_width": 128, "texture_height": 128, "visible_bounds_width": 16, "visible_bounds_height": 14, "visible_bounds_offset": [0, 4, 0]},
            "bones": [{"name": "root", "pivot": [0, 24, 0]}, {"name": "body", "parent": "root", "pivot": [0, 24, 0]},
                      {"name": "hof", "parent": "body", "pivot": [0, 46, 12], "cubes": [{"origin": [-48, -2, 14], "size": [96, 96, 0], "uv": {side: {"uv": [0, 0], "uv_size": [128, 128]} for side in ("north", "south")}}]}]}
    data["minecraft:geometry"].append(halo)
    return data


def remember(ctx, name, ticks, fresh=False) -> None:
    """Trägt Gesten und ihre Dauer (Ticks) dort ein, wo das Script sie nachschlägt (data/looks.js); `fresh`: statt aller bisherigen."""
    file = ctx.bp / "scripts/data/looks.js"
    text = file.read_text(encoding="utf-8")
    line = re.search(r"^export const CLIPS = (.*);$", text, re.M)
    known = json.loads(line.group(1))
    known[name] = ticks if fresh else {**known.get(name, {}), **ticks}
    ctx._make_room(file)
    file.unlink(missing_ok=True)
    file.write_text(text[:line.start(1)] + json.dumps(known, separators=(",", ":")) + text[line.end(1):], encoding="utf-8")


def prepare(ctx) -> None:
    """Läuft vor dem Schritt der Bosse (er trägt dann noch Hals, Tempo und Teile zum Verschwinden ein)."""
    entity = ctx.rp / f"entity/{NAME}.entity.json"
    if not entity.is_file():
        return ctx.warn("Schrolli: kein umgewandeltes Wesen")
    parts = ctx.models[NAME]["geometry"]
    model, shape = Model(parts), body(parts)
    textures(ctx, shape["minecraft:geometry"][0])
    found, ticks = clips(model)

    def put(path, value):
        file = ctx.rp / path
        ctx._make_room(file)
        file.unlink(missing_ok=True)
        file.write_text(json.dumps(value, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    put(f"models/entity/{NAME}.geo.json", shape)
    stand = track([model.pose("NONE", 0, 1)], [model.pose()])
    moves = {"idle": {"loop": True, "bones": always()}, "ground": {"loop": True, "bones": stand},
             "walk": {"loop": True, "animation_length": 1.6, "anim_time_update": "query.modified_distance_moved * 0.107", "bones": steps(model)},
             "look": {"loop": True, "bones": {"head": {"rotation": ["math.clamp(query.target_x_rotation, -35, 35) * 0.6", "math.clamp(query.target_y_rotation, -50, 50) * 0.8", 0]}}},
             "hof": {"loop": True, "bones": {"hof": {"rotation": [0, 0, "query.life_time * 9"], "scale": ["math.max(variable.hof, 0) * (1 + 0.07 * math.sin(query.life_time * 80))"] * 3}}}, **found}
    put(f"animations/{NAME}.animation.json", {"format_version": "1.8.0", "animations": {f"animation.kaw.{NAME}.{k}": v for k, v in moves.items()}})
    pose = lambda bit: f"math.mod(math.floor(query.property('kingdomsatwar:poses') / {2 ** bit}), 2)"
    truly, almighty = pose(3), pose(4)
    put(f"render_controllers/{NAME}.render_controllers.json", {"format_version": "1.8.0", "render_controllers": {
        f"controller.render.kaw.{NAME}": {
            "arrays": {"textures": {"Array.gestalt": ["Texture.default", "Texture.wahr", "Texture.allmacht"]}}, "geometry": "Geometry.default", "materials": [{"*": "Material.default"}],
            "textures": [f"Array.gestalt[{almighty} ? 2 : {truly}]"], "ignore_lighting": True,
            # sein ganzer Leib leuchtet auf: weiß, bei der Neuschöpfung violett (Haltung ascension), der Allmächtige wie Glut
            "overlay_color": {"r": f"{pose(1)} ? 0.78 : 1.0", "g": f"{pose(1)} ? 0.56 : (0.96 - 0.18 * {ALL})", "b": f"{pose(1)} ? 1.0 : (0.88 - 0.35 * {ALL})",
                              # (die Neuschöpfung schimmert nur, wie in Java: 0,3 und langsam auf und ab)
                              "a": f"variable.p_flash * ({pose(1)} ? 0.3 + 0.18 * math.sin(query.life_time * 286) : 0.82)"},
            "part_visibility": [{"*": True}, {"true_*": f"{TRUE} > 0.02"}, {"almighty_*": f"{ALL} > 0.02"}, *[{part: f"{G} > 0.01"} for part in ("leftLeg", "rightLeg", "left_shin", "right_shin", "left_foot", "right_foot", "blade*")],
                                {"scepter*": f"{G} < 0.62"}, {"orb": f"{G} < 0.62"}]},
        f"controller.render.kaw.{NAME}.hof": {"geometry": "Geometry.hof", "materials": [{"*": "Material.default"}], "textures": ["Texture.hof"], "ignore_lighting": True}}})
    client = json.loads(entity.read_text(encoding="utf-8"))
    d = client["minecraft:client_entity"]["description"]
    d["materials"] = {"default": "entity_alphablend"}
    d["textures"] = {"default": "textures/kaw/entity/schrolli", "wahr": "textures/kaw/entity/schrolli_1", "allmacht": "textures/kaw/entity/schrolli_2", "hof": "textures/kaw/entity/schrolli_hof"}
    d["geometry"] = {"default": "geometry.kaw.schrolli", "hof": "geometry.kaw.schrolli.hof"}
    d.pop("enable_attachables", None)          # sein Speer gehört zum Modell, in die Hand nimmt er nichts
    d["animations"] = {k: f"animation.kaw.{NAME}.{k}" for k in moves}
    scripts = d["scripts"]
    scripts["animate"] = ["idle", "look", {"ground": G}, {"walk": f"{G} * math.min(query.modified_move_speed * 1.6, 1)"}, {"hof": "variable.hof > 0.01"}]
    scripts["initialize"] = [line for line in scripts["initialize"] if "variable.p_" in line] + ["variable.fluegel = 0;"]
    scripts["pre_animation"] = [line for line in scripts["pre_animation"] if "variable.p_" in line or line.startswith("variable.poses ")] + ["variable.fluegel = variable.fluegel + query.delta_time * (69 + math.min(92, query.modified_move_speed * 60));"]
    # Aufleuchten: sonst in einem Wimpernschlag, mit der Haltung „wing“ in Sekunden, dazu mit „attack_time“ über den ganzen Tod (schrolli_licht.js, shine)
    bit = lambda n: f"math.mod(math.floor(variable.poses / {2 ** n}), 2)"
    speed = f"({bit(2)} ? ({bit(5)} ? ({bit(0)} ? 0.14 : 0.29 - 0.085 * {TRUE}) : 3.33) : ({bit(5)} ? -0.5 : -3.33))"
    scripts["pre_animation"] = [f"variable.p_flash = variable.poses + variable.p_flash ? math.clamp(variable.p_flash + query.delta_time * {speed}, 0, 1) : 0;" if line.startswith("variable.p_flash ") else line
                                for line in scripts["pre_animation"]]
    # Der Lichthof kommt erst eine Sekunde nach der Gestalt und wächst langsam (im Tod erlischt er wie in Java): Auch durchsichtige Flächen merken sich auf dem Gerät ihren Abstand,
    # und was an Funken danach hinter ihnen entsteht, fehlt dann. Im Film vom 26.12. schnitt er so eine Ecke aus dem Lichtblitz der Verwandlung
    scripts["initialize"].append("variable.hof = -0.5;")
    scripts["pre_animation"].append(f"variable.hof = math.clamp(variable.hof + query.delta_time * ({bit(4)} ? ({bit(0)} && {bit(2)} && {bit(5)} ? -0.14 : 0.5) : -4), -0.5, 1);")
    # er wächst mit jeder Gestalt: um drei, dann noch einmal um zweieinhalb Zehntel
    scripts["scale"] = f"2 * (1 + 0.3 * {TRUE} + 0.25 * {ALL})"
    d["render_controllers"] = [{f"controller.render.kaw.{NAME}.hof": "variable.hof > 0.02"}, f"controller.render.kaw.{NAME}"]
    put(f"entity/{NAME}.entity.json", client)
    remember(ctx, NAME, ticks, fresh=True)
    ctx.report(f"Schrolli: {len(parts)} Knochen, {len(found)} Gesten, drei Gestalten")


# ---------------------------------------------------------------------------------------------------------------- Requisiten aus Licht
#: Farben (Gestalt kingdomsatwar:look), dieselbe Reihenfolge wie LIGHT in bp/scripts/boss/welten/schrolli_licht.js
LIGHT = (0xFFD24A, 0xFFF6D8, 0xFFE89A, 0xFFA838, 0xB070FF, 0x80E8FF, 0xFF80C8, 0xFF5A20)
SIZE = {"kingdomsatwar:size": {"type": "float", "range": [0.0, 12.0], "default": 1.0, "client_sync": True}}
#: Größe, Länge … ändern sich im Client weich
SMOOTH = lambda name, prop, speed: ([f"variable.{name} = query.property('kingdomsatwar:{prop}');"],
                                    [f"variable.{name} = variable.{name} + (query.property('kingdomsatwar:{prop}') - variable.{name}) * math.min(1, query.delta_time * {speed});"])
rgb = lambda c: np.array([c >> 16 & 255, c >> 8 & 255, c & 255], float)
pale = lambda c, f: rgb(c) * (1 - f) + 255 * f


def paint(color, alpha):
    """Farbe (3 oder Feld × 3) und Deckkraft (Feld) zu einem Bild."""
    alpha = np.clip(np.asarray(alpha, float), 0, 1)
    out = np.zeros((*alpha.shape, 4))
    out[..., :3], out[..., 3] = color, alpha * 255
    return Image.fromarray(out.round().astype(np.uint8), "RGBA")


def beam_picture(color):
    """32 × 32: links oben ein Schein, der nach oben und unten ausläuft, rechts oben derselbe quer, unten der gleißende Kern."""
    out = Image.new("RGBA", (32, 32))
    f = 1 - np.abs((np.arange(16) + 0.5) / 8 - 1)
    soft = 0.10 + 0.50 * f ** 1.2
    out.paste(paint(rgb(color), np.repeat(soft[:, None], 16, 1)), (0, 0))
    out.paste(paint(rgb(color), np.repeat(soft[None, :], 16, 0)), (16, 0))
    out.paste(paint(pale(color, 0.72), np.ones((16, 32))), (0, 16))
    return out


def long_box(thick, core):
    """Ein Balken nach vorn (−z), einen Block lang: Seiten mit auslaufendem Schein oder der volle Kern."""
    side, top = ([2, 18, 12, 12],) * 2 if core else ([0, 0, 16, 16], [16, 0, 16, 16])
    return {"origin": [-thick / 2, -thick / 2, -16], "size": [thick, thick, 16], "uv": {f: {"uv": uv[:2], "uv_size": uv[2:]} for f, uv in (("east", side), ("west", side), ("up", top), ("down", top), ("north", side), ("south", side))}}


def cage(radius=54.4, height=73.6):
    """Acht Stäbe im Kreis, jeder um seine eigene Achse dicker zu machen."""
    bones = [{"name": "root", "pivot": [0, 0, 0]}]
    for k in range(8):
        a = k * math.pi / 4
        x, z = radius * math.cos(a), radius * math.sin(a)
        box = lambda t, uv: {"origin": rig.vec(x - t / 2, 0, z - t / 2), "size": rig.vec(t, height, t), "uv": {f: {"uv": uv[:2], "uv_size": uv[2:]} for f in ("north", "south", "east", "west", "up")}}
        bones.append({"name": f"stab{k}", "parent": "root", "pivot": rig.vec(x, 0, z), "cubes": [box(3.4, [2, 18, 12, 12]), box(8, [16, 0, 16, 16])]})
    return bones


def crescent(half=64, bulge=17.6, count=12):
    """Eine Sichel: stehende Klinge entlang eines Bogens, der in der Mitte vorausläuft, dazu ein flacher Schein (halbe Breite in Bildpunkten)."""
    cubes, at = [], lambda x: (half * x, -bulge * (1 - x * x))
    for i in range(count):
        a, b = -1 + 2 * i / count, -1 + 2 * (i + 1) / count
        (ax, az), (bx, bz), mid = at(a), at(b), (a + b) / 2
        x, z, length, turn = (ax + bx) / 2, (az + bz) / 2, math.hypot(bx - ax, bz - az) + 0.4, math.degrees(math.atan2(bz - az, bx - ax))
        tall = 15.2 * (1 - mid * mid) ** 0.6 + 1
        for size, uv, faces in (((length, tall * 0.8, 0), [0, 18, 32, 12], ("north", "south")), ((length, tall * 2, 0), [0, 0, 16, 16], ("north", "south")), ((length, 0, 13), [0, 0, 16, 16], ("up", "down"))):
            cubes.append({"origin": rig.vec(x - size[0] / 2, 13.6 - size[1] / 2, z - size[2] / 2), "size": rig.vec(*size), "pivot": rig.vec(x, 13.6, z), "rotation": rig.vec(0, turn, 0),
                          "uv": {f: {"uv": uv[:2], "uv_size": uv[2:]} for f in faces}})
    return [{"name": "root", "pivot": [0, 0, 0], "cubes": cubes}]


FRAMES = 6


def slash_picture(color, frame):
    """Spur eines Hiebs, 64 × 16: Die Schneide fährt von links nach rechts, dahinter verblasst das Band; oben ist außen."""
    v, u = (np.mgrid[0:16, 0:64] + 0.5) / np.array([16, 64])[:, None, None]
    head = 0.12 + 1.12 * (frame + 1) / (FRAMES - 1)
    behind = head - u
    trail = np.where(behind > 0, np.clip(1 - behind / 0.75, 0, 1) ** 1.5, 0) * np.clip(u / 0.06, 0, 1) * np.clip((1 - u) / 0.06, 0, 1)
    edge = np.clip(1 - np.abs(v - 0.13) / 0.13, 0, 1)
    fade = 1 if frame < FRAMES - 2 else 0.6 if frame == FRAMES - 2 else 0.3
    alpha = trail * (0.62 * np.clip(1 - v, 0, 1) ** 1.3 + 0.75 * edge) * fade
    heat = np.clip(edge * 1.2, 0, 1)[..., None]
    return paint(rgb(color) * (1 - heat) + pale(color, 0.8) * heat, alpha)


def band(inner=40, outer=112, spread=80, count=16):
    """Ein flacher Bogen vor ihm, von −spread bis +spread Grad."""
    bones = [{"name": "root", "pivot": [0, 0, 0]}, {"name": "bogen", "parent": "root", "pivot": [0, 0, 0], "cubes": []}]
    for i in range(count):
        turn = -spread + 2 * spread * (i + 0.5) / count
        wide = 2 * outer * math.sin(math.radians(spread / count)) + 0.6
        uv = {"uv": [rnd(64 * i / count), 0], "uv_size": [rnd(64 / count), 16]}
        bones[1]["cubes"].append({"origin": rig.vec(-wide / 2, 0, -outer), "size": rig.vec(wide, 0, outer - inner), "pivot": [0, 0, 0], "rotation": rig.vec(0, turn, 0),
                                  "uv": {"up": {"uv": [uv["uv"][0], 16], "uv_size": [uv["uv_size"][0], -16]}, "down": uv}})
    return bones


def swirl_picture(dark):
    """Wirbelnde Arme um eine leere Mitte (128 × 128)."""
    n = 96
    y, x = (np.mgrid[0:n, 0:n] + 0.5) / n * 2 - 1
    r, a = np.hypot(x, y), np.arctan2(y, x)
    arms = 0.5 + 0.5 * np.cos(3 * a + 7.5 * np.log(np.maximum(r, 0.05)))
    body = np.clip((r - 0.2) / 0.16, 0, 1) * np.clip((1 - r) / 0.45, 0, 1)
    alpha = body * (0.30 + 0.7 * arms ** 1.6)
    if dark:
        return paint(np.array([30.0, 12, 54]), np.clip(body * 1.1, 0, 1) * (0.45 + 0.4 * arms))
    heat = np.clip(1.25 - r * 1.5, 0, 1)[..., None]
    return paint(rgb(0xB070FF) * (1 - heat) + pale(0xD8A8FF, 0.6) * heat, alpha)


def ball(radius, uv):
    """Eine Kugel aus dreizehn Quadern, deren Ecken alle auf ihr liegen. (Drei reichten nicht: Von unten sah man auf der PS5 schwarze Kisten.)"""
    shapes = [(0.92, 0.28, 0.28), (0.28, 0.92, 0.28), (0.28, 0.28, 0.92), (0.67, 0.67, 0.32), (0.67, 0.32, 0.67), (0.32, 0.67, 0.67), (0.577, 0.577, 0.577),
              *((0.8, 0.46, 0.385), (0.8, 0.385, 0.46), (0.46, 0.8, 0.385), (0.385, 0.8, 0.46), (0.46, 0.385, 0.8), (0.385, 0.46, 0.8))]
    return [{"origin": rig.vec(*(-radius * k for k in s)), "size": rig.vec(*(2 * radius * k for k in s)), "uv": {f: {"uv": uv[:2], "uv_size": uv[2:]} for f in ("north", "south", "east", "west", "up", "down")}} for s in shapes]


def disc(half, faces, uv=(0, 0, 96, 96)):
    if "up" in faces:
        return {"origin": [-half, 0, -half], "size": [half * 2, 0, half * 2], "uv": {f: {"uv": list(uv[:2]), "uv_size": list(uv[2:])} for f in faces}}
    return {"origin": [-half, -half, 0], "size": [half * 2, half * 2, 0], "uv": {f: {"uv": list(uv[:2]), "uv_size": list(uv[2:])} for f in faces}}


PITCH = "query.target_x_rotation"
LOOK, STAGE = "query.property('kingdomsatwar:look')", "query.property('kingdomsatwar:stage')"
names = lambda: [f"@licht{i}" for i in range(len(LIGHT))]
#: Wie welten.THINGS (dort steht, was die Felder heißen)
THINGS = {
    # ein Strahl von seinem Ort nach vorn: Länge und Dicke in Blöcken
    "lichtstrahl": {
        "size": [0.2, 0.2], "look": len(LIGHT), "material": "entity_alphablend", "sheet": [32, 32], "wide": [90, 60],
        "properties": {"kingdomsatwar:laenge": {"type": "float", "range": [0.0, 96.0], "default": 1.0, "client_sync": True}, "kingdomsatwar:dicke": {"type": "float", "range": [0.0, 8.0], "default": 1.0, "client_sync": True}},
        "parts": [("strahl", [{"name": "root", "pivot": [0, 0, 0]}, {"name": "balken", "parent": "root", "pivot": [0, 0, 0], "cubes": [long_box(6.4, True), long_box(10, False), long_box(16, False)]}], names(), LOOK)],
        "images": {f"licht{i}": (lambda c=c: beam_picture(c)) for i, c in enumerate(LIGHT)}, "first": SMOOTH("dicke", "dicke", 9)[0], "before": SMOOTH("dicke", "dicke", 9)[1],
        "moves": {"strahl": ("1", {"root": {"rotation": [PITCH, 0, 0]}, "balken": {"rotation": [0, 0, "query.life_time * 260"], "scale": [*["variable.dicke * math.min(1, query.life_time * 9) * (1 + 0.09 * math.sin(query.life_time * 2100))"] * 2, "query.property('kingdomsatwar:laenge')"]}})}},
    # Lichtkäfig: Stäbe wachsen um sein Opfer; stage 1: Sie ziehen sich zur Mitte zusammen
    "lichtkaefig": {
        "size": [0.2, 0.2], "stages": 2, "look": len(LIGHT), "material": "entity_alphablend", "sheet": [32, 32], "wide": [9, 7],
        "parts": [("kaefig", cage(), names(), LOOK)], "images": {f"licht{i}": (lambda c=c: beam_picture(c)) for i, c in enumerate(LIGHT)},
        "first": ["variable.zu = 0;"], "before": [f"variable.zu = math.clamp(variable.zu + {STAGE} * query.delta_time * 2, 0, 1);"],
        "moves": {"stehen": ("1", {"root": {"rotation": [0, "variable.zu * 34", 0], "scale": ["math.max(0.02, 1 - variable.zu)", 1, "math.max(0.02, 1 - variable.zu)"]},
                                  **{f"stab{k}": {"scale": [*["0.24 + 0.9 * math.min(1, query.life_time / 1.9) * math.min(1, query.life_time / 1.9)", "math.min(1, query.life_time * 4)", "0.24 + 0.9 * math.min(1, query.life_time / 1.9) * math.min(1, query.life_time / 1.9)"]]} for k in range(8)}})}},
    # eine Sichel aus Licht, acht Blöcke breit
    "lichtsichel": {
        "size": [0.2, 0.2], "look": len(LIGHT), "material": "entity_alphablend", "sheet": [32, 32], "wide": [12, 4], "properties": SIZE,
        "parts": [("sichel", crescent(), names(), LOOK)], "images": {f"licht{i}": (lambda c=c: beam_picture(c)) for i, c in enumerate(LIGHT)},
        "scale": "query.property('kingdomsatwar:size') * math.min(1, 0.6 + query.life_time * 3)"},
    # die Spur eines Hiebs: Bogen vor ihm, gekippt um kingdomsatwar:kipp, gespiegelt mit stage 1
    "lichthieb": {
        "size": [0.2, 0.2], "stages": 2, "look": len(LIGHT), "material": "entity_alphablend", "sheet": [64, 16], "wide": [22, 22],
        "properties": {**SIZE, "kingdomsatwar:kipp": {"type": "float", "range": [-180.0, 180.0], "default": 0.0, "client_sync": True}},
        "parts": [("hieb", band(), [f"@spur{i}_{f}" for i in range(len(LIGHT)) for f in range(FRAMES)], f"{LOOK} * {FRAMES} + math.min({FRAMES - 1}, math.floor(query.life_time * 20))")],
        "images": {f"spur{i}_{f}": (lambda c=c, f=f: slash_picture(c, f)) for i, c in enumerate(LIGHT) for f in range(FRAMES)}, "scale": "query.property('kingdomsatwar:size')",
        "moves": {"bogen": ("1", {"root": {"rotation": [PITCH, 0, "query.property('kingdomsatwar:kipp')"]}, "bogen": {"scale": [f"{STAGE} == 1 ? -1 : 1", 1, 1]}})}},
    # ein Schwarzes Loch: dunkler Kern in einem gleißenden Ring, darum wirbelnde Scheiben (Halbmesser: kingdomsatwar:size)
    "schwarzesloch": {
        "size": [0.2, 0.2], "material": "entity_alphablend", "sheet": [96, 96], "wide": [34, 34], "properties": SIZE,
        "parts": [("dunkel", [{"name": "root", "pivot": [0, 0, 0]}, {"name": "kern", "parent": "root", "pivot": [0, 0, 0], "cubes": ball(5.7, [44, 44, 4, 4])},
                             *[{"name": f"rauch{i}", "parent": "root", "pivot": [0, 0, 0], "rotation": [0, 90 * i, 0]} for i in range(2)], *[{"name": f"qualm{i}", "parent": f"rauch{i}", "pivot": [0, 0, 0], "cubes": [disc(13, ("north", "south"))]} for i in range(2)]], ["@dunkel"], None),
                  ("hell", [{"name": "root", "pivot": [0, 0, 0]}, {"name": "lage1", "parent": "root", "pivot": [0, 0, 0], "rotation": [24, 0, 0]}, {"name": "scheibe1", "parent": "lage1", "pivot": [0, 0, 0], "cubes": [disc(16, ("up", "down"))]},
                            {"name": "lage2", "parent": "root", "pivot": [0, 0, 0], "rotation": [24, 0, 12]}, {"name": "scheibe2", "parent": "lage2", "pivot": [0, 0, 0], "cubes": [disc(10.5, ("up", "down"))]},
                            *[{"name": f"wand{i}", "parent": "root", "pivot": [0, 0, 0], "rotation": [0, 90 * i, 0]} for i in range(2)], *[{"name": f"arme{i}", "parent": f"wand{i}", "pivot": [0, 0, 0], "cubes": [disc(12, ("north", "south"))]} for i in range(2)]], ["@hell"], None)],
        "images": {"dunkel": lambda: with_core(swirl_picture(True), (4, 2, 10, 255)), "hell": lambda: with_core(swirl_picture(False), None)},
        "scale": "variable.groesse * math.min(1, query.life_time * 2.4) * (1 + 0.04 * math.sin(query.life_time * 800))", "first": SMOOTH("groesse", "size", 6)[0], "before": SMOOTH("groesse", "size", 6)[1],
        "moves": {"wirbel": ("1", {"scheibe1": {"rotation": [0, "query.life_time * -100", 0]}, "scheibe2": {"rotation": [0, "query.life_time * -220", 0]}, **{f"{n}{i}": {"rotation": [0, 0, f"query.life_time * {-180 if i else 180}"]} for n in ("qualm", "arme") for i in range(2)}})}},
}


def with_core(image, color):
    """In der (leeren) Mitte des Wirbels: die Farbe des Kerns, oder ein Ring aus Licht."""
    a = np.array(image)
    if color:
        a[40:56, 40:56] = color
        return Image.fromarray(a)
    n = len(a)
    y, x = (np.mgrid[0:n, 0:n] + 0.5) / n * 2 - 1
    ring = np.clip(1 - np.abs(np.hypot(x, y) - 0.34) / 0.05, 0, 1)
    out = a.astype(float)
    out[..., :3] = out[..., :3] * (1 - ring[..., None]) + np.array([255, 244, 255]) * ring[..., None]
    out[..., 3] = np.maximum(out[..., 3], ring * 255)
    return Image.fromarray(out.round().astype(np.uint8))


#: Die Geschosse des Schöpfers (divine_shot), geführt vom Script: 0 Speer, 1 Feder, 2 Pfeil, 3 Heiligenschein, 4 Weltkugel, 5 Erde, 6 Glut, 7 Eis, 8 Leere, 9 Sonne, 10 Globus,
#: 11 große Sonne, 12 Stern (nur Licht)
SHOT = "schoepferlicht"
SCALES = (1.4, 1.1, 0.5, 1.5, 0.42, 3.2, 3.2, 3.2, 3.2, 3.2, 3.2, 2.6, 1.0)
GLOWS = (0, 0, 0, 3.4, 1.6, 7, 7, 7, 7, 7, 7, 6.4, 2.4)
GLOW_COLORS = (0, 0, 0, 0xFFD24A, 0xFFE89A, 0x9AD8FF, 0xFF7A30, 0xA8E8FF, 0xB070FF, 0xFFB040, 0xFFE89A, 0xFFB040, 0xFFD24A)


def star_picture(color, strong):
    """Weicher Schein mit vier langen und vier kurzen Strahlen."""
    n = 64
    y, x = (np.mgrid[0:n, 0:n] + 0.5) / n * 2 - 1
    r, a = np.hypot(x, y), np.arctan2(y, x)
    glow = np.clip(1 - r, 0, 1)
    rays = np.clip(1 - (np.abs(x) * np.abs(y)) ** 0.5 * 5.5, 0, 1) * np.clip(1 - r, 0, 1) * strong
    heat = np.clip(glow ** 3 * 1.6 + rays, 0, 1)[..., None]
    return paint(rgb(color) * (1 - heat) + pale(color, 0.85) * heat, glow ** 1.8 * 0.6 + rays)


def shots(ctx) -> None:
    from .welten import aligned, movements, puppet
    read = lambda path: json.loads((ctx.rp / path).read_text(encoding="utf-8"))
    if not (ctx.rp / "entity/divine_shot.entity.json").is_file():
        return ctx.warn("Schrolli: divine_shot fehlt")
    models, client, controllers = read("models/entity/divine_shot.geo.json"), read("entity/divine_shot.entity.json"), read("render_controllers/divine_shot.render_controllers.json")
    x, y, z = aligned(models, "divine_shot", SHOT, {"fly": [0, 0, -180]})
    shine = {"description": {"identifier": f"geometry.kaw.{SHOT}_schein", "texture_width": 64, "texture_height": 64, "visible_bounds_width": 40, "visible_bounds_height": 40, "visible_bounds_offset": [0, 0, 0]},
             "bones": [{"name": "schein", "pivot": [0, 0, 0]}, *[{"name": f"kreuz{i}", "parent": "schein", "pivot": [0, 0, 0], "rotation": turn} for i, turn in enumerate(([0, 0, 0], [0, 90, 0], [90, 0, 0]))],
                       *[{"name": f"stern{i}", "parent": f"kreuz{i}", "pivot": [0, 0, 0], "cubes": [disc(8, ("north", "south"), (0, 0, 64, 64))]} for i in range(3)]]}
    for g in models["minecraft:geometry"]:
        g["description"].update({"visible_bounds_width": 40, "visible_bounds_height": 40})
    models["minecraft:geometry"].append(shine)
    pick = lambda values: "".join(f"{LOOK} == {i} ? {v} : (" for i, v in enumerate(values[:-1])) + str(values[-1]) + ")" * (len(values) - 1)
    d = client["minecraft:client_entity"]["description"]
    d["identifier"] = f"kingdomsatwar:{SHOT}"
    d.pop("spawn_egg", None)
    d["geometry"] = {**{k: v.replace("divine_shot", SHOT) for k, v in d["geometry"].items()}, "schein": f"geometry.kaw.{SHOT}_schein"}
    shown = sorted({c for c in GLOW_COLORS if c})
    d["textures"].update({f"schein{i}": f"textures/kaw/entity/{SHOT}_{i}" for i in range(len(shown))})
    for i, color in enumerate(shown):
        save(ctx, f"textures/kaw/entity/{SHOT}_{i}.png", star_picture(color, 0.9 if color in (0xFFB040, 0xFFD24A) else 0.25))
    first, before = SMOOTH("groesse", "size", 8)
    d["scripts"] = {"initialize": first, "pre_animation": [*before, f"variable.mass = {pick(SCALES)};", f"variable.schein = {pick([rnd(g / s, 2) for g, s in zip(GLOWS, SCALES)])};"], "scale": "variable.groesse * variable.mass", "animate": ["flug", "schein"]}
    d["animations"] = {"flug": f"animation.kaw.{SHOT}.flug", "schein": f"animation.kaw.{SHOT}.schein"}
    fixed = {}
    for name, c in controllers["render_controllers"].items():
        c = json.loads(json.dumps(c))
        # die Weltkugel, Eis und Leere tragen einen Ring, die Sonnen nicht
        c.setdefault("part_visibility", [{"*": True}]).append({"ring*": f"query.any({LOOK}, 4, 7, 8, 10)"})
        for table in (c.get("arrays", {}).get("textures", {}), c.get("arrays", {}).get("geometries", {})):
            for key, entries in table.items():
                table[key] = [*entries, entries[-1]]
        fixed[name.replace("divine_shot", SHOT)] = c
    fixed[f"controller.render.kaw.{SHOT}.schein"] = {"arrays": {"textures": {"Array.schein": [f"Texture.schein{shown.index(c) if c else 0}" for c in GLOW_COLORS]}}, "geometry": "Geometry.schein", "materials": [{"*": "Material.default"}],
                                                     "textures": [f"Array.schein[{LOOK}]"], "ignore_lighting": True}
    old = [c if isinstance(c, dict) else {c: "1"} for c in d["render_controllers"]]
    d["render_controllers"] = [{name.replace("divine_shot", SHOT): f"({when}) && {LOOK} < 12" for c in old for name, when in c.items() if name == n} for n in [k for c in old for k in c]] + [{f"controller.render.kaw.{SHOT}.schein": f"{LOOK} > 2"}]
    moves = {"flug": ("1", {"richtung": {"rotation": [PITCH, 0, 0], "position": [0, -y, -z]},
                            "rolle": {"rotation": [0, f"{LOOK} == 3 ? query.life_time * 700 : ({LOOK} > 3 ? query.life_time * 50 : 0)", f"{LOOK} < 3 ? query.life_time * 360 : 0"]}}),
             "schein": ("1", {"schein": {"scale": "variable.schein"}, **{f"stern{i}": {"rotation": [0, 0, "query.life_time * 40"]} for i in range(3)}})}
    ctx.write("rp", f"models/entity/{SHOT}.geo.json", models)
    ctx.write("rp", f"entity/{SHOT}.entity.json", client)
    ctx.write("rp", f"render_controllers/{SHOT}.render_controllers.json", {"format_version": "1.8.0", "render_controllers": fixed})
    ctx.write("rp", f"animations/{SHOT}.animation.json", movements(SHOT, moves))
    ctx.write("bp", f"entities/{SHOT}.json", puppet(SHOT, [0.4, 0.4], 1, len(SCALES), SIZE))

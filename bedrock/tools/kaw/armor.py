"""Was man am Leib trägt: Rüstungen samt ihren 3D-Teilen, Schwingen, Kronen, Kleider und Rucksäcke als Attachables.

In Java liegen die 3D-Teile als eigene Schichten über der flachen Rüstung; ihre Quader stehen im Quelltext: die meisten in einer erzeugten Klasse
(ArmorPartsGeometry, wird hier gelesen), einige von Hand geschrieben (hier nachgebaut). In Bedrock hängen sie an Knochen mit denselben Namen wie
beim Träger (head, body, rightArm …), das Spiel überträgt dessen Haltung.

Maße: Java misst y nach unten und legt jedes Teil an den Drehpunkt seines Körperteils; in der Datei zeigt y nach oben, der Boden ist 0. x, z und alle
Winkel bleiben (siehe rig.py)."""
import json
import math
import re
from functools import partial
from types import SimpleNamespace

import numpy as np
from PIL import Image

from . import attach, crests, dazu_kampf_form, swing, wingart, wings
from .common import MOD, ROOT
from .entity_looks import CUTOUT, GLOWING, Pictures
from .itemrender import display_matrix, move, scaled, turn

CLIENT = ROOT / "src/main/java/io/github/sirschrolli/kingdomsatwar/client"
FORMAT = "1.26.50"
SPARKLE = "textures/misc/enchanted_actor_glint"
#: Körperteil in Java -> (Knochen, Drehpunkt in Java)
BODY = {"head": ("head", (0, 0, 0)), "body": ("body", (0, 0, 0)), "left_arm": ("leftArm", (5, 2, 0)), "right_arm": ("rightArm", (-5, 2, 0)),
        "left_leg": ("leftLeg", (1.9, 12, 0)), "right_leg": ("rightLeg", (-1.9, 12, 0))}
#: Platz -> (Name der Grundrüstung, Schalter der Hautschicht darunter, Körperteile)
SLOTS = {"head": ("helmet", "helmet", ("head",)), "chest": ("chestplate", "chest", ("body", "left_arm", "right_arm")),
         "legs": ("leggings", "leg", ("body", "left_leg", "right_leg")), "feet": ("boots", "boot", ("left_leg", "right_leg"))}
#: die Rüstungen von Minecraft in Bedrock: Satz -> (Kennungen, Bilder, Material). Für Kupfer bringt das Spiel keine eigene Beschreibung mit, und wo ihr Bild
#: liegt, steht nirgends: Unsere ist gebaut wie die der anderen und hat ein eigenes Bild (`coppery`)
VANILLA = {"leather": ("leather", "leather", "armor_leather"), "chainmail": ("chainmail", "chain", "armor"), "copper": ("copper", None, "armor"), "iron": ("iron", "iron", "armor"),
           "gold": ("golden", "gold", "armor"), "diamond": ("diamond", "diamond", "armor"), "netherite": ("netherite", "netherite", "armor"),
           "turtle": ("turtle", "turtle", "armor")}
D = math.pi / 180


# ------------------------------------------------------------------------------------------------ Teile, wie Java sie beschreibt
class Part:
    """Ein Teil: Quader um seinen Drehpunkt, darunter weitere Teile (Bildpunkte und Bogenmaß, y nach unten)."""

    def __init__(self, name="", at=(0, 0, 0), turn=(0, 0, 0)):
        self.name, self.at, self.turn = name, np.array(at, float), np.array(turn, float)
        self.boxes, self.parts = [], []

    def box(self, u, v, x, y, z, w, h, d, grow=0.0, mirror=False):
        self.boxes.append((u, v, np.array([x, y, z], float), np.array([w, h, d], float), np.ones(3) * np.array(grow, float), mirror))
        return self

    def add(self, name, at=(0, 0, 0), turn=(0, 0, 0)):
        self.parts.append(Part(name, at, turn))
        return self.parts[-1]

    @property
    def empty(self) -> bool:
        return not self.boxes and all(p.empty for p in self.parts)

    def all_boxes(self):
        yield from self.boxes
        for p in self.parts:
            yield from p.all_boxes()


NUMBER = r"-?\d+\.?\d*"
STEP = re.compile(rf"\.texOffs\((\d+), (\d+)\)|\.mirror\((false)?\)|\.addBox\(((?:{NUMBER}F?(?:, )?)+)(?:new CubeDeformation\(([^)]*)\))?\)")
CHILD = re.compile(r"(?:PartDefinition (\w+) = )?(\w+)\.addOrReplaceChild\(\"(\w+)\", CubeListBuilder\.create\(\)(.*?),\s*PartPose\.(ZERO|offset|offsetAndRotation)(?:\(([^)]*)\))?\);", re.S)


def numbers(text: str) -> list:
    return [float(x) for x in re.findall(NUMBER, text or "")]


def read_geometry(name: str) -> tuple:
    """Eine erzeugte Klasse mit createMesh(): (oberstes Teil, Bildgröße)."""
    text = (CLIENT / f"model/geom/{name}.java").read_text(encoding="utf-8")
    known = {"root": Part("root")}
    for variable, parent, label, chain, kind, pose in CHILD.findall(text):
        values = numbers(pose) + [0.0] * 6
        part = known[parent].add(label, values[:3], values[3:6])
        u, v, mirror = 0, 0, False
        for step in STEP.finditer(chain):
            if step[1]:
                u, v = int(step[1]), int(step[2])
            elif step[4]:
                grow = numbers(step[5]) or [0.0]
                part.box(u, v, *numbers(step[4]), grow if len(grow) == 3 else grow[0], mirror)
            else:
                mirror = step[3] is None
        assert len(part.boxes) == chain.count(".addBox("), label
        if variable:
            known[variable] = part
    assert sum(1 for _ in known["root"].all_boxes()) == text.count(".addBox("), name
    size = [int(re.search(rf"TEXTURE_{side} = (\d+)", text)[1]) for side in ("WIDTH", "HEIGHT")]
    return known["root"], size


def java_table(file: str, variable: str) -> dict:
    """Eine Zuordnung aus dem Quelltext: Map.of("a", "b", …) oder Map.entry("a", "b")."""
    text = (CLIENT / file).read_text(encoding="utf-8")
    body = re.search(rf"\b{variable} = (.*?);", text, re.S)[1]
    words = re.findall(r'"(\w+)"', body)
    return dict(zip(words[::2], words[1::2], strict=True))


# ------------------------------------------------------------------------------------------------ Ausrüstung des Schöpfers (Java: CreatorGearLayer)
def java_numbers(variable: str) -> list:
    """Eine Zahlentafel aus CreatorGearLayer: float[][] NAME = {{…}, …}."""
    text = (CLIENT / "creator/CreatorGearLayer.java").read_text(encoding="utf-8")
    body = re.search(rf"\b{variable} = \{{(.*?)\}};", text, re.S)[1]
    return [numbers(row) for row in re.findall(r"\{([^{}]*)\}", body)]


def wing_tables() -> dict:
    return {n: java_numbers(n) for n in ("KINDS", "FIXED", "PRIMARIES", "ARMS", "SPREAD")}


def creator_wings() -> tuple:
    """Zwei Flügel aus einzelnen Federn: (Teil am Leib, Bewegungen). Maße und Bild aus der Java-Mod, Haltungen in wings.py."""
    root = Part("body")
    wings.model(root, wing_tables(), wings.REST)
    return root, wing_moves()


def wing_moves() -> dict:
    """Name -> Bewegung, für alle fünf Paar Schwingen dieselben."""
    return wings.animations(wing_tables()) | {"above": above("kaw_wing_l0", "kaw_wing_r0")}


def ring(part: Part, count: int, radius: float, box) -> None:
    """Glieder im Kreis."""
    for k in range(count):
        a = k * 2 * math.pi / count
        for r, values in box(k, radius):
            part.add("segment", (math.cos(a) * r, 0, math.sin(a) * r), (0, -(a + math.pi / 2), 0)).box(*values)


def creator_halo() -> tuple:
    """Der Lichtring über dem Kopf: schwebt sacht und dreht sich langsam."""
    root = Part("head")
    spin = root.add("kaw_halo", (0, -11.2, .9), (-.32, 0, 0)).add("kaw_halo_spin")
    ring(spin, 16, 4.6, lambda k, r: [(r, (64, 0, -1, -.5, -.5, 2, 1, 1)), (r - 1.05, (78, 0, -.75, -.25, -.25, 1.5, .5, .5))]
         + ([(r, (72, 0, -.5, -1.15, -.5, 1, 1, 1))] if k % 4 == 0 else []))
    return root, {"spin": {"loop": True, "bones": {"kaw_halo": {"position": [0, "math.sin(query.life_time * 91.67) * -0.35", 0]}, "kaw_halo_spin": {"rotation": [0, "query.life_time * 22.92", 0]}}}}


#: die Räder: Halbmesser, Glieder, Höhe über dem Boden, Neigung (Grad). In Java liegen sie eng um die Hüfte und schneiden durch die Schwingen; hier schweben sie
#: weiter unten um die Beine, dort ist auch hinter den gefalteten Federn Platz
RING, LINKS, RING_AT, LEAN = 12.0, 30, 6.5, 12.0


def creator_rings() -> tuple:
    """Zwei Räder um die Beine, schräg zueinander und gegenläufig: (Teil am Leib, Bewegungen). „spin“ läuft immer, der Rest nach Zustand."""
    root, spin = Part("body"), {}
    holder = root.add("kaw_rings", (0, 24 - RING_AT, 0))
    for i, label in enumerate(("kaw_ring_a", "kaw_ring_b")):
        way = 1 - 2 * i
        tilt = np.radians((LEAN * .35 if i else LEAN, 74.48 if i else 0, LEAN if i else LEAN * .35)) * (way, 1, way)
        ring(holder.add(label, (0, 0, 0), tilt).add(label + "_spin"), LINKS, RING, lambda k, r: [(r, (72 if k % 3 == 0 else 64 if k % 3 == 1 else 80, 4, -1.25, -.65, -.65, 2.5, 1.3, 1.3))])
        spin[label] = {"position": [0, wings.wave(.4, 68.75, i * -120.32), 0], "rotation": [wings.wave(2.5, 34.38, i * -57.3), 0, wings.wave(2.5, 41.2, 90 + i * 40)]}
        spin[label + "_spin"] = {"rotation": [0, f"query.life_time * {40 if i == 0 else -52}", 0]}
    still = lambda **k: {"loop": True, "bones": {"kaw_rings": k}}  # noqa: E731
    return root, {"spin": {"loop": True, "bones": spin},
                  "sneak": still(rotation=[-28, 0, 0], position=[0, .5, -2.6]),          # der Leib beugt sich, die Räder bleiben waagerecht um die Beine
                  "ride": still(position=[0, 6.5, 0], scale=.8), "sleep": still(position=[0, 3, 0], scale=.75),
                  "air": still(position=[0, -1, 0], rotation=[wings.wave(4, 120), 0, wings.wave(4, 120, 90)], scale=.85),
                  # im Gleiten und Schwimmen eng um die Beine: Von hinten sähe man sonst durch sie hindurch auf den Weg
                  "glide": still(position=[0, -2, 0], scale=.68), "swim": still(position=[0, -1, 0], scale=.72)}


# ------------------------------------------------------------------------------------------------ Kleider und Rucksack (Java: GarmentLayer, BackpackLayer)
#: Farben der Kleider: erst ungefärbt (je Stück eine andere), dann die 16 von Minecraft in ihrer gewohnten Reihenfolge
UNDYED = {"hood": 0x6E4F33, "tabard": 0xE8E0CC, "cloak": 0x8A2B2B}
DYES = {"white": 0xF9FFFE, "orange": 0xF9801D, "magenta": 0xC74EBD, "light_blue": 0x3AB3DA, "yellow": 0xFED83D, "lime": 0x80C71F, "pink": 0xF38BAA, "gray": 0x474F52,
        "light_gray": 0x9D9D97, "cyan": 0x169C9C, "purple": 0x8932B8, "blue": 0x3C44AA, "brown": 0x835432, "green": 0x5E7C16, "red": 0xB02E26, "black": 0x1D1D21}
#: Schwingen, die im Gleitflug an die Stelle der Elytren treten (Reihenfolge = Nummer)
WINGS = ("fae_elytra", "glitch_wings", "star_wings", "wyvernit_glider", "creator_wings")
PACKS = {"backpack": (.66, 7.75, 3.0, .34), "large_backpack": (.6, 9.0, 2.0, .36)}          # Größe, Mitte der Höhe, Rückwand, wie tief am Rücken
#: Was jemand trägt, steht als eine Zahl im Schadenswert des unsichtbaren Kleider-Teils (siehe bp/scripts/items/outfit.js):
#: Kapuze + 18 · (Wappenrock + 18 · (Umhang oder Schwinge + 23 · Rucksack)); 0 = nichts, 1 = ungefärbt, 2 bis 17 = Farben
CODES = 18 * 18 * 23 * 3
#: Trägt er ein Wappen, liegt statt „outfit“ ein „outfit_<Nummer>“ da (crests.looks). Es sitzt auf Wappenrock und Umhang; hat er beide an und nur eines trägt es, steht das in der Zahl:
#: CODES + BOTH · (0 nur der Wappenrock, 1 nur der Umhang) + Kapuze + 18 · (Wappenrock − 1 + 17 · (Umhang − 1)). Mehr geht nicht: Über 32766 merkt sich das Spiel eine 0 (gemessen)
BOTH = 18 * 17 * 17
WORN = ["variable.worn = query.armor_damage_slot(4);", f"variable.rest = math.mod(math.max(variable.worn - {CODES}.0, 0.0), {BOTH}.0);",
        f"variable.code = variable.worn < {CODES}.0 ? variable.worn : math.mod(variable.rest, 18.0) + 18.0 * (math.mod(math.floor(variable.rest / 18.0), 17.0) + 1.0) + 324.0 * (math.floor(variable.rest / 306.0) + 1.0);"]
BACK = "variable.back = math.mod(math.floor(variable.code / 324.0), 23.0);"
CODE = [*WORN, "variable.hood = math.mod(variable.code, 18.0);", "variable.tabard = math.mod(math.floor(variable.code / 18.0), 18.0);", BACK, "variable.pack = math.floor(variable.code / 7452.0);",
        f"variable.only = variable.worn < {CODES}.0 ? 0.0 : math.floor((variable.worn - {CODES}.0) / {BOTH}.0) + 1.0;"]
#: Ein Brustpanzer liest die Nummer des Wappens an Marken ab, eine je Zweierstufe (kaw:w1, kaw:w2, kaw:w4 …): 1 + Bord + 2 · Stelle in crests.NAMES
BITS = [1 << i for i in range((2 * len(crests.NAMES)).bit_length())]
CREST = ["variable.crest = " + " + ".join(f"{bit}.0 * query.equipped_item_any_tag('slot.armor.body', 'kaw:w{bit}')" for bit in BITS) + " - 1.0;", "variable.mark = math.floor(variable.crest / 2.0);"]
#: Wo hängt was: der Umhang (nicht unter Schwingen oder Rucksack), der Wappenrock – und wo davon das Wappen
CLOAK, TABARD = "variable.back > 0.0 && variable.back < 18.0 && variable.pack < 1.0", "variable.tabard > 0.0"
MARKED_CLOAK, MARKED_TABARD = f"{CLOAK} && variable.only != 1.0", f"{TABARD} && variable.only != 2.0"
#: Schwingen liegen über dem, was sonst noch am Rücken hängt: über einem Rucksack und über einem Wappenrock (Bildpunkte). Geduckt neigen sie sich an den Leib: Der Boden
#: des Rucksacks stach dann hindurch
UNDER = [*WORN, "variable.under = (variable.code >= 7452.0) * (5.2 + query.is_sneaking * 1.2) + (math.mod(math.floor(variable.code / 18.0), 18.0) > 0.0) * 0.7;"]


def above(*bones) -> dict:
    return {"loop": True, "bones": {b: {"position": [0, 0, "variable.under"]} for b in bones}}


ARMORED = "variable.armored"


def drape(holder: Part, name: str, at, lengths, grow=0.0) -> None:
    """Ein Tuch, groß wie das eines Banners (20 × 40 Bildpunkte), aus Bahnen untereinander: Jede ist ein Glied an der vorigen, so fällt es weich.
    `grow`: um so viel liegt es darüber (das Wappen auf dem Tuch)."""
    top = 0
    for i, length in enumerate(lengths):
        holder = holder.add(f"kaw_{name}" + ("" if i == 0 else f"_{i}"), at)
        holder.box(0, top, -10, 0, -.5, 20, length, 1, grow)
        at, top = (0, length, 0), top + length


#: Was an Rüstungen weich ist (in Java alles starr), am Namen des Teils zu erkennen: Drachenschweife, Federbüsche, Zipfel – und eigene Umhänge
CHAIN = re.compile(r"\w+_(tail|plume|hood_tip)_(\d+|tip)|(\w+)_(feather)")
CAPE = re.compile(r"\w+_(cape|coat)(_hem|_mid|_tip|_low)?")
#: Brustpanzer mit eigenem Umhang: Darüber hängt kein zweiter
CAPED = ("konterit_chestplate", "moonstone_chestplate", "dusk_cloak", "starwalker_chestplate", "voidwalker_chestplate")
LEG = "variable.leg = math.min(math.abs(math.cos(query.modified_distance_moved * 38.17) * query.modified_move_speed * 80.2), 70.0);"


#: Ein Rucksack über einem Brustpanzer: so weit reicht er unter den Hals, so weit hinter der Leibesmitte beginnt er (Bildpunkte)
PACK_LOW, PACK_WALL = 11.3, 5.3


def beneath(part, low, back):
    """Wie weit ein Stück Umhang nach hinten darf, wenn ein Rucksack darüber hängt (Grad); nichts, wenn es erst darunter beginnt."""
    if low > PACK_LOW - .8:
        return None
    rear, end = (max((b[2][a] + b[3][a] + b[4][a] for b in part.boxes), default=0) for a in (2, 1))
    return max(0.0, math.degrees(math.atan2(PACK_WALL - back - rear, max(1.0, min(low + end, PACK_LOW) - low))) - math.degrees(part.turn[0]))


def soft_parts(parts: dict) -> list:
    """Gibt allen weichen Teilen einen eigenen Knochen: [(Knochen, Art, Glied, (Neigung in Ruhe, Grenze unter einem Rucksack))], das oberste Glied ist 0."""
    found = []

    def walk(part, depth, low, back):
        name = part.name.removeprefix("kaw_")          # (dieselben Teile kommen für Spieler und Rüstungsständer noch einmal)
        kind = CHAIN.fullmatch(name) or CAPE.fullmatch(name)
        low, back = low + part.at[1], back + part.at[2]
        if kind:
            kind = next(k for k in kind.groups() if k in ("tail", "plume", "hood_tip", "feather", "cape", "coat"))
            part.name = f"kaw_{name}"
            found.append((part.name, "cape" if kind == "coat" else kind, depth, (math.degrees(part.turn[0]), beneath(part, low, back))))
        for child in part.parts:
            walk(child, depth + 1 if kind else 0, low, back)
    for part in parts.values():
        walk(part, 0, 0, 0)
    return found


def soft_moves(found: list) -> dict:
    """Zustand -> Bewegung der weichen Teile einer Rüstung. Winkel wie in der Datei: x positiv = nach hinten."""
    wave, leg = wings.wave, "variable.leg"
    step = lambda reach, late: f"query.modified_move_speed * {attach.number(reach)} * math.sin(query.modified_distance_moved * 38.17 - {late})"  # noqa: E731
    flap = "query.cape_flap_amount"
    turns = {
        "tail": lambda i: {"ground": (wave(1.2 + .4 * i, 62, 35 * i), f"{wave(2.4 + 1.5 * i, 74, 40 * i)} + {step(3 + 1.5 * i, 35 * i)}"),
                           # im Sattel liegt er über dem Rücken des Reittiers, im Wasser und in der Luft zieht er gestreckt hinterher
                           "ride": (f"{44 if i == 0 else 3}.0 + {wave(1.2, 62, 35 * i)}", wave(2 + i, 74, 40 * i)), "sneak": ("-10.0" if i == 0 else 0, wave(2.4 + 1.5 * i, 74, 40 * i)),
                           "swim": (f"{-22 if i == 0 else -8}.0", wave(5 + 1.5 * i, 200, 45 * i)), "glide": (f"{-20 if i == 0 else -8}.0 + {wave(1.5, 420, 50 * i)}", wave(2 + i, 260, 45 * i)),
                           "sleep": ("-24.0" if i == 0 else "-10.0", 0)},
        "plume": lambda i: {"ground": (f"{wave(.8 + .5 * i, 95, 30 * i)} + {step(1 + .5 * i, 30 * i)}", wave(.6 + .5 * i, 71, 40 * i)),
                            "glide": (f"-3.0 + {wave(1 + .6 * i, 700, 50 * i)}", wave(1 + .5 * i, 610, 60 * i))},
        "hood_tip": lambda i: {"ground": (f"{wave(1 + i, 80, 35 * i)} + {step(2.0 + i, 35 * i)}", wave(1.2 + i, 66, 40 * i))},
        "feather": lambda i: {"ground": (f"{wave(2, 90)} + {step(3, 40)}", 0)},
        "cape": lambda i: {"ground": ((f"{flap} * 62.0 + {leg} * 0.08 + {wave(.7, 70)}", f"{flap} * 14.0 + {leg} * 0.3 + {wave(1.4, 70, 55)}", f"{flap} * 10.0 + {leg} * 0.2 + {wave(2, 70, 105)}")[min(i, 2)], 0),
                           "sneak": ((f"{flap} * 40.0 - 2.0", f"{leg} * 0.35 - 14.0", f"{leg} * 0.2 - 8.0")[min(i, 2)], 0),
                           "ride": ((f"6.0 + {flap} * 50.0 + {wave(1.1, 110)}", f"24.0 + {wave(1.6, 110, 60)}", f"22.0 + {wave(2, 110, 110)}")[min(i, 2)], 0),
                           "swim": (f"{5 if i == 0 else 0}.0 + {wave(5 + 2 * i, 190, 60 * i)}", 0), "glide": (f"{4 if i == 0 else 0}.0 + {wave(3 + 2 * i, 760, 70 * i)}", 0), "sleep": ("-4.0" if i == 0 else "-6.0", 0)}}
    out = {}
    for state in ("ground", "sneak", "ride", "swim", "glide", "sleep"):
        bones = {}
        for bone, kind, i, (tilt, limit) in found:
            of = turns[kind](i)
            x, y = of.get(state, of["ground"])
            if kind == "cape":
                # Unter einem Rucksack liegt der Umhang am Rücken an, nur was darunter hervorschaut, weht. (Bis 1.0.12 wehte er beim Laufen, Reiten und Fallen mitten hindurch.)
                main = turns[kind](0).get(state, turns[kind](0)["ground"])[0]
                held = attach.number(-tilt) if i == 0 else f"math.min({x}, {attach.number(limit)})" if limit is not None else f"{main} + {x}"
                x = f"variable.pack > 0.0 ? ({held}) : ({x})"          # (gesetzt von clothe; kein „??“: Kann das Spiel es in einer Bewegung nicht lesen, wirft es die ganze Datei weg)
            if x or y:
                bones[bone] = {"rotation": [x, y, 0]}
        out[state] = {"loop": True, "bones": bones}
    return {state: move for state, move in out.items() if state == "ground" or move != out["ground"]}


def cloth_moves() -> dict:
    """Wie Umhang und Wappenrock fallen. Der Umhang hängt an drei Gliedern (Nacken, Hüfte, Saum), der Wappenrock vorn und hinten an zweien (Hals, Hüfte).
    `variable.leg`: wie weit die Beine gerade auseinander sind (Grad) – unterhalb der Hüfte weicht das Tuch ihnen aus. Winkel um x: positiv = nach hinten."""
    still = lambda name, **k: {f"kaw_{name}": k}  # noqa: E731
    turn = lambda x: {"rotation": [x, 0, 0]}  # noqa: E731

    def fall(cloak, front, back) -> dict:
        names = ("cloak", "cloak_1", "cloak_2"), ("front", "front_1"), ("behind", "behind_1")
        return {"loop": True, "bones": {f"kaw_{n}": turn(v) for row, values in zip(names, (cloak, front, back)) for n, v in zip(row, values) if v != 0}}
    wave, leg = wings.wave, "variable.leg"
    return {
        # über einem Brustpanzer liegt alles etwas weiter außen, der Umhang auch über einem Wappenrock
        "cloth_fit": {"loop": True, "bones": {
            **still("cloak", position=[0, f"{ARMORED} * 0.48", f"{ARMORED} * 1.05 + (variable.tabard > 0.0) * 0.9"]), **still("front", position=[0, 0, f"{ARMORED} * -0.95"]),
            # (Java streckt die Riemen über einem Panzer auf 1,34: Ihre Enden standen dort um ein Fünfzigstel Bildpunkt aus dem Kopf heraus, zwei braune Flecken am Kinn und im Nacken)
            **still("behind", position=[0, 0, f"{ARMORED} * 0.95"]), **still("straps", position=[0, ARMORED, 0], scale=[1, 1, f"1.0 + {ARMORED} * 0.31"]),
            **still("collar", scale=f"1.0 - {ARMORED}"), **{k: v for name in PACKS for k, v in still(name, position=[0, 0, ARMORED]).items()}}},
        "cloth_stand": fall((f"6.0 + query.cape_flap_amount * 78.0 + {wave(.8, 70)}", f"query.cape_flap_amount * 14.0 + {leg} * 0.2 + {wave(1.4, 70, 50)}",
                       f"query.cape_flap_amount * 10.0 + {leg} * 0.2 + {wave(2, 70, 100)}"),
                      (0, f"{leg} * -0.92 - 0.5 - {wave(.8, 85)}"), (0, f"{leg} * 0.92 + 0.5 + {wave(.8, 85, 60)}")),
        # geduckt beugt sich der Leib vor, die Beine stehen: Am Rücken liegt das Tuch an, ab der Hüfte hängt es senkrecht
        "cloth_sneak": fall((f"3.0 + query.cape_flap_amount * 40.0 + {wave(.6, 70)}", f"{leg} * 0.3 - 12.0", f"{leg} * 0.4 - 14.0 + {wave(1.5, 70, 80)}"),
                      (0, f"-28.5 - {leg} * 0.92"), (0, f"{leg} * 0.92 - 26.0")),
        # im Sattel liegt es vorn auf den Schenkeln, hinten über dem Reittier
        "cloth_ride": fall((f"8.0 + query.cape_flap_amount * 60.0 + {wave(1.2, 110)}", f"14.0 + {wave(1.5, 110, 60)}", f"34.0 + {wave(2, 110, 110)}"), (0, "-76.0"), (0, f"48.0 + {wave(1, 110)}")),
        "cloth_swim": fall((f"9.0 + {wave(5, 190)}", wave(8, 190, 60), wave(11, 190, 120)), (0, f"-4.0 - {wave(4, 190)}"), (0, f"6.0 + {wave(5, 190, 60)}")),
        "cloth_glide": fall((f"8.0 + {wave(3, 760)}", wave(5, 760, 70), wave(8, 760, 140)), (0, f"2.0 + {wave(3, 700)}"), (0, f"6.0 + {wave(5, 760, 70)}")),
        "cloth_sleep": fall((-1, 0, 0), (0, 0), (0, 0))}


#: was die Kleider in jedem Zustand spielen (dazu immer „cloth_fit“)
CLOTHS = {"ground": ["cloth_stand"], **{state: [f"cloth_{state}"] for state in ("sneak", "ride", "swim", "glide", "sleep")}}
#: nie vor den eigenen Augen, und nicht an einem Brustpanzer, den man in der Hand hält (ohne Antwort des Spiels bleibt es zu sehen)
SEEN = "!context.is_first_person && !(c.item_slot == 'main_hand' || c.item_slot == 'off_hand')"


def outfit_parts() -> dict:
    """Die Schnitte: Name -> (Teile am Körper, Bildgröße, Maßstab)."""
    head, body = Part("head"), Part("body")
    head.box(0, 0, -4, -8, -4, 8, 8, 8, .7).add("tip", (0, -8.2, 3.6), (-.95, 0, 0)).box(32, 0, -1.5, 0, 0, 3, 2, 5)
    body.add("kaw_collar").box(0, 16, -4.5, -.4, -2.6, 9, 3, 5.2, .55)
    straps, size, long, draped = Part("body"), np.array([.4, .475, .5]), np.array([.5, .5, .6]), {}
    # das Tuch selbst, einen Hauch darüber das Wappen, darüber sein Bord
    for over, grow in (("", 0.0), ("_crest", .2), ("_bord", .3)):
        rock, back = Part("body"), Part("body")
        drape(rock, "front", np.array([0, 0, -2.45]) / size, (25, 15), grow)
        drape(rock, "behind", np.array([0, 0, 2.45]) / size, (25, 15), grow)
        drape(back, "cloak", np.array([0, 0, 2.1]) / long, (15, 13, 12), grow)
        draped |= {f"tabard{over}": ({"body": rock}, (64, 64), size), f"cloak{over}": ({"body": back}, (64, 64), long)}
    holder = straps.add("kaw_straps")
    for x in (-3.5, 1.5):
        holder.box(0, 0, x, 0, -3, 2, 8, 1).box(0, 9, x, -1, -3, 2, 1, 6)
    return {"hood": ({"head": head, "body": body}, (64, 32), 1.0), **draped, "straps": ({"body": straps}, (32, 16), 1.0)}


def on_back(pack: str) -> np.ndarray:
    """Gegenstandswürfel (Datei) -> am Rücken des ruhenden Körpers (Datei), ohne Brustpanzer."""
    size, middle, wall, low = PACKS[pack]
    java = move(0, low, .125 + .01) @ turn("z", 180) @ scaled(size) @ move(0, -(middle - 8) / 16, -(wall - 8) / 16) @ move(-.5, -.5, -.5) @ scaled(1 / 16)
    return attach.FROM_ENTITY @ java @ attach.TO_JAVA


def cloth() -> np.ndarray:
    """Selbst gemalter Stoff für das Tuch, grau (wird gefärbt): Leinen mit weichen Falten, Saum und Naht."""
    rng = np.random.default_rng(11)
    y, x = np.mgrid[0:64, 0:64].astype(float)
    folds = np.cos((x - 11 + np.sin(y / 9) * .8) / 20 * 2 * np.pi * 2.5) * (6 + y / 41 * 12)          # nach unten tiefer
    a = 226 + folds + ((x + y) % 2) * 5 - 2.5 + rng.normal(0, 3, (64, 64)) - np.clip(y - 30, 0, 12) * .8
    a[39:41] -= 38
    a[38] -= 12
    a[1:3] += 8
    out = np.zeros((64, 64, 4), np.uint8)
    out[..., :3] = a.clip(0, 255)[..., None]
    out[:41, :42, 3] = 255
    return out


# ------------------------------------------------------------------------------------------------ nach Bedrock
def cube(box, pivot, scale=1.0, turn=None) -> dict:
    """Ein Quader in den Achsen der Datei, sein Teil liegt bei `pivot` (Java). Wo Größe und Wuchs glatt sind, genügt die Ecke der Abwicklung, sonst steht
    jede Seite einzeln da."""
    u, v, at, size, grow, mirror = box
    at, real, grow = at * scale, size * scale, grow * scale
    lo = np.array([pivot[0] + at[0], 24 - pivot[1] - at[1] - real[1], pivot[2] + at[2]])
    w, h, d = size
    if np.all(scale == np.ones(3)) and grow.max() - grow.min() < 1e-6 and all(x == round(x) for x in size) and min(size) > 0:
        out = {"origin": attach.vec(lo), "size": attach.vec(size), "uv": [int(u), int(v)]}
        if abs(grow[0]) > 1e-6:
            out["inflate"] = attach.number(grow[0])
        if mirror:
            out["mirror"] = True
    else:
        faces = {"north": (u + d, v + d, w, h), "south": (u + d + w + d, v + d, w, h), "east": (u, v + d, d, h), "west": (u + d + w, v + d, d, h),
                 "up": (u + d, v, w, d), "down": (u + d + w, v + d, w, -d)}
        if mirror:
            faces = {k: (a + e, b, -e, f) for k, (a, b, e, f) in faces.items()}
            faces["east"], faces["west"] = faces["west"], faces["east"]
        out = {"origin": attach.vec(lo - grow), "size": attach.vec(real + 2 * grow),
               "uv": {k: {"uv": attach.vec([a, b]), "uv_size": attach.vec([e, f])} for k, (a, b, e, f) in faces.items() if abs(e) > 1e-6 and abs(f) > 1e-6}}
    if turn is not None:
        out |= {"pivot": attach.vec([pivot[0], 24 - pivot[1], pivot[2]]), "rotation": attach.vec(turn / D, 2)}
    return out


def bones(part: Part, parent: str, base, prefix: str, scale=1.0) -> list:
    """Ein Teil samt Kindern als Knochen. Einen eigenen Knochen bekommt nur, was sich bewegt (Name mit kaw_) oder gedreht ist und Kinder hat; alles
    andere geht in seinem Elternteil auf."""
    out = []

    def place(p, parent, base, holder):
        pivot = base + p.at * scale
        turned = np.abs(p.turn).max() > 1e-6
        moves = p.name.startswith("kaw_")
        if holder is None or moves or turned and any(not c.empty for c in p.parts):
            holder = {"name": p.name if moves else f"{prefix}{len(out)}", "parent": parent, "pivot": attach.vec([pivot[0], 24 - pivot[1], pivot[2]])}
            if turned:
                holder["rotation"] = attach.vec(p.turn / D, 2)
                turned = False
            holder["cubes"] = []
            out.append(holder)
        holder["cubes"] += [cube(b, pivot, scale, p.turn if turned else None) for b in p.boxes]
        for child in p.parts:
            place(child, holder["name"], pivot, holder)

    place(part, parent, np.array(base, float), None)
    for b in out:
        if not b["cubes"]:
            del b["cubes"]
    return out


def settled(name: str, parent: str, cubes: list, lay: np.ndarray) -> dict:
    """Ein Knochen, dessen Quader schon an ihrem Platz liegen: Größe und Versatz stecken in den Zahlen, nur die Drehung bleibt am Knochen. Was sich nicht
    bewegt, braucht so keine Bewegung – und sitzt auch, wenn das Gerät einmal keine abspielt."""
    k = attach.as_bone(lay)
    size, at = k["scale"], attach.HOLD + k["position"]
    assert np.ptp(size) < 1e-4 or not any("rotation" in c for c in cubes), "ungleich gestreckt"
    spot = lambda v: attach.vec((np.array(v, float) - attach.HOLD) * size + at, 4)  # noqa: E731
    made = [{**c, "origin": spot(c["origin"]), "size": attach.vec(np.array(c["size"], float) * size, 4), **({"pivot": spot(c["pivot"])} if "pivot" in c else {})} for c in cubes]
    turn = {"rotation": attach.vec(k["rotation"], 3)} if np.abs(k["rotation"]).max() > 1e-3 else {}
    return {"name": name, "parent": parent, "pivot": attach.vec(at, 4), **turn, "cubes": made}


def skeleton(used) -> list:
    """Die Knochen des Trägers, an denen etwas hängt – mit denselben Namen, Drehpunkten und Eltern wie bei ihm."""
    out = [{"name": "waist", "pivot": [0, 12, 0]}, {"name": "body", "parent": "waist", "pivot": [0, 24, 0]}]
    for name, at in BODY.values():
        if name in used and name != "body":
            out.append({"name": name, "parent": "body", "pivot": attach.vec([at[0], 24 - at[1], at[2]])})
    return out


def worn(identifier: str, parts: dict, size, reach=4, scale=1.0) -> dict:
    """Eine getragene Geometrie aus {Körperteil: Teil}."""
    used = {BODY[k][0] for k in parts}
    found = skeleton(used)
    for i, (where, part) in enumerate(parts.items()):
        name, at = BODY[where]
        found += bones(part, name, at, f"kaw_{'abcdef'[i]}", scale)
    return attach.geometry(identifier, found, size, reach)


# ------------------------------------------------------------------------------------------------ von Hand geschriebene Teile (Java: MonsterArmorLayer)
def pelt() -> dict:
    head = Part("head")
    head.box(0, 0, -2, -9.2, -9, 4, 3, 4, .15).box(16, 0, -1, -9.55, -9.5, 2, 1, 1).box(24, 0, -4.5, -9.6, -5.6, 9, 1, 1, .1)
    head.box(28, 8, -1.6, -6.4, -8.7, 1, 2, 1, -.15).box(34, 8, .6, -6.4, -8.7, 1, 2, 1, -.15).box(40, 8, -3.5, -7.4, -5.08, .8, .5, 0).box(40, 10, 2.7, -7.4, -5.08, .8, .5, 0)
    for x, outward, u in ((-2.9, -.22, 0), (2.9, .22, 14)):
        ear = head.add("ear", (x, -8.9, -1.6), (.12, 0, outward)).box(u, 8, -1.5, -2, -.5, 3, 2, 1, .1)
        ear.add("tip", (0, -1.9, 0)).box(u + 8, 8, -1, -1, -.5, 2, 1, 1, -.05)
    body = Part("body").box(0, 12, -5, -.9, -3, 10, 3, 6, .6)
    mantle = body.add("wolf_cape", (0, .3, 3.1), (.1, 0, 0)).box(0, 32, -5, 0, 0, 10, 5, 1, .15)
    mantle.add("wolf_cape_hem", (0, 4.8, .15), (.08, 0, 0)).box(0, 40, -4.5, 0, 0, 9, 6, 1, .1)
    arms = {side: Part(side).box(0, 22, x, -3.9, -3, 6, 2, 6, .3).box(24, 22, x, -2.1, -3, 6, 2, 6, .62) for side, x in (("left_arm", -2), ("right_arm", -4))}
    tail = Part("tail")
    root = tail.add("wolf_tail_0", (0, 10.4, 3), (.55, 0, 0)).box(48, 0, -1, 0, -1, 2, 3, 2, .4)
    root.add("wolf_tail_1", (0, 3, 0), (.2, 0, 0)).box(48, 6, -1, 0, -1, 2, 3, 2, .7).add("wolf_tail_tip", (0, 3.3, 0), (.15, 0, 0)).box(48, 12, -1, 0, -1, 2, 2, 2, .45)
    cuffs = {side: Part(side).box(24, 32, -3, 5.6, -3, 6, 2, 6, .35) for side in ("left_leg", "right_leg")}
    return {"head": {"head": head}, "chest": {"body": body, **arms}, "legs": {"body": tail}, "feet": cuffs}


def ember() -> dict:
    head = Part("head").box(32, 0, -4.5, -8.1, -5.6, 9, 1, 1, .05)
    for x, outward in ((-3.2, -.5), (3.2, .5)):
        horn = head.add("horn", (x, -8.4, -1.4), (-.3, 0, outward)).box(0, 0, -1, -3, -1, 2, 3, 2, .2)
        horn = horn.add("second", (0, -2.9, 0), (-.45, 0, -outward * .25)).box(8, 0, -1, -3, -1, 2, 3, 2, -.15)
        horn = horn.add("third", (0, -2.7, 0), (-.55, 0, -outward * .3)).box(16, 0, -.5, -2, -.5, 1, 2, 1, .15)
        horn.add("tip", (0, -1.9, 0), (-.55, 0, 0)).box(20, 0, -.5, -2, -.5, 1, 2, 1, -.12)
    for i in range(4):
        head.add("fin", (0, -8.7, -3.4 + i * 2.3), (-.45, 0, 0)).box(24, 0, -.5, -2, -1, 1, 2, 2, .25 - i * .12)
    body = Part("body")
    for i in range(4):
        grow = .25 - i * .12
        spike = body.add("spike", (0, 1.2 + i * 3.1, 2.4), (.75, 0, 0)).box(0, 8, -1, -1, 0, 2, 2, 3, grow)
        spike.add("tip", (0, 0, 2.7), (.3, 0, 0)).box(10, 8, -.5, -.5, 0, 1, 1, 2, grow * .5)
    arms = {}
    for side, x, s in (("left_arm", -2.5, 1), ("right_arm", -4.5, -1)):
        arms[side] = Part(side).box(0, 16, x, -3.7, -3.5, 7, 2, 7, .1)
        for i in range(2):
            arms[side].add("spike", (2.4 * s, -3.5, -1.3 + i * 2.6), (0, 0, .5 * s)).box(28, 16, -.5, -3, -.5, 1, 3, 1, .1 - i * .1)
    return {"head": {"head": head}, "chest": {"body": body, **arms}}


#: Sätze mit eigenen Teilen, die nicht in ArmorPartsGeometry stehen: von Hand geschriebene der Java-Mod und die, die es nur in Bedrock gibt
OWN_PARTS = {"werewolf_pelt": pelt, "ember_scale": ember, **{name: partial(make, Part) for name, make in dazu_kampf_form.PARTS.items()}}


# ------------------------------------------------------------------------------------------------ Attachables
class Armor:
    def __init__(self, ctx, equipment):
        self.ctx, self.equipment, self.pictures = ctx, equipment, Pictures(ctx)
        self.controllers, self.animations, self.sheets, self.done, self.steering = equipment.controllers, equipment.holds.animations, {}, [], {}
        self.shapes = set()          # schon geschriebene Modelle: Spieler und Rüstungsständer teilen sie sich
        self.covered = []          # Brustpanzer, die auch die Kleider zeichnen
        root, self.size = read_geometry("ArmorPartsGeometry")
        self.parts = {p.name: p for p in root.parts}
        self.sets = java_table("armor/ArmorPartsLayer.java", "SETS")
        self.controllers["controller.render.kaw.armor_parts"] = {
            "geometry": "Geometry.parts", "materials": [{"*": "variable.is_enchanted ? Material.parts_enchanted : Material.parts"}],
            "textures": ["variable.is_enchanted ? Texture.parts_plain : Texture.parts", "Texture.enchanted"]}

    # ---- Bilder der 3D-Teile, das Leuchten hineingebacken
    def sheet(self, folder: str, name: str) -> tuple:
        """(Bild mit Leuchten, Bild ohne, Feld der leuchtenden Stellen)"""
        if name not in self.sheets:
            base, glow = (f"{MOD}:textures/entity/{folder}/{name}{end}.png" for end in ("", "_glow"))
            light = np.asarray(self.pictures.load(glow), float)
            self.sheets[name] = (self.pictures.glowing(name, base, glow), self.pictures.plain(name + "_plain", base), light[..., 3] * light[..., :3].max(-1) > 25 * 255)
        return self.sheets[name]

    def add_parts(self, d: dict, label: str, parts: dict, size, sheet: tuple, reach=4) -> None:
        """Die zweite Schicht: 3D-Teile mit eigenem Bild."""
        lit, plain, light = sheet
        if soft := soft_parts(parts):
            self.soften(d, label, soft)
        scale = light.shape[1] / size[0]
        glows = any(light[int(v * scale):math.ceil((v + s[1] + s[2]) * scale), int(u * scale):math.ceil((u + 2 * (s[0] + s[2])) * scale)].any()
                    for p in parts.values() for u, v, _, s, _, _ in p.all_boxes())
        d["materials"] |= {"parts": GLOWING if glows else CUTOUT, "parts_enchanted": "entity_alphatest_glint"}
        d["textures"] |= {"parts": lit if glows else plain, "parts_plain": plain}
        d["geometry"]["parts"] = f"geometry.kaw.armor.{label}"
        file = f"models/entity/armor/{label}.geo.json"
        if label not in self.shapes:
            self.shapes.add(label)
            self.ctx.write("rp", file, {"format_version": "1.16.0", "minecraft:geometry": [worn(d["geometry"]["parts"], parts, size, reach)]})
        d["render_controllers"].append("controller.render.kaw.armor_parts")

    def soften(self, d: dict, label: str, soft: list) -> None:
        """Schweife schwingen, Federbüsche wippen, Umhänge fallen."""
        moves = soft_moves(soft)
        names, plays = self.moving(label, moves, {state: [state] for state in moves} if len(moves) > 1 else None)
        d.setdefault("animations", {}).update(names)
        d["scripts"].setdefault("animate", []).extend(plays)
        if any(kind == "cape" for _, kind, *_ in soft):
            d["scripts"].setdefault("pre_animation", []).append(LEG)

    # ---- Grundrüstung
    def base(self, identifier: str, slot: str, picture: str, material="armor") -> dict:
        piece, layer, _ = SLOTS[slot]
        return {"identifier": identifier, "materials": {"default": material, "enchanted": material + "_enchanted"}, "textures": {"default": picture, "enchanted": SPARKLE},
                "geometry": {"default": f"geometry.humanoid.armor.{piece}"}, "animations": {"offset": f"animation.armor.{piece}.offset"},
                "scripts": {"parent_setup": f"variable.{layer}_layer_visible = 0.0;", "animate": [{"offset": "query.owner_identifier == 'minecraft:player'"}]},
                "render_controllers": ["controller.render.armor"]}

    def write(self, name: str, d: dict) -> None:
        if d["identifier"] == f"{MOD}:{name}" and name.partition("_")[0] != "outfit":          # (die Kleider-Teile hält niemand in der Hand)
            self.carried(name, d)
        self.ctx.write("rp", f"attachables/{name}.json", {"format_version": FORMAT, "minecraft:attachable": {"description": d}})
        self.done.append(name)

    def carried(self, name: str, d: dict) -> None:
        """Was man anziehen kann, kann man auch in der Hand halten. Das Spiel zeigt dann womöglich dasselbe Attachable: Die Schwingen stünden am Rücken oder
        schwebten vor dem Auge. In der Hand schrumpft das Getragene deshalb auf nichts, und man hält das Bild des Gegenstands, flach wie jedes andere.
        Alle Bedingungen sind so gestellt, dass ohne Antwort des Spiels das Getragene zu sehen bleibt."""
        from .equipment import SPOTS, display
        file = self.ctx.bp / f"items/{name}.json"
        if not file.is_file():          # die Krone der alten Könige ist ein Block, den zeigt das Spiel in der Hand selbst
            return
        icon = json.loads(file.read_text(encoding="utf-8"))["minecraft:item"]["components"]["minecraft:icon"]
        picture = self.ctx.item_textures[icon if isinstance(icon, str) else icon["textures"]["default"]]["textures"]
        d["textures"] |= {"icon": picture if isinstance(picture, str) else picture[0], "icon_glint": "textures/misc/enchanted_item_glint"}
        d["materials"] |= {"icon": CUTOUT, "icon_enchanted": CUTOUT + "_glint"}
        d["geometry"]["icon"] = "geometry.kaw.item.icon"
        _, model, _ = self.equipment.variant(name)
        for spot, (when, side) in SPOTS.items():
            shown = display(model, spot.startswith("first"), side)
            lay = attach.first(shown, side) if spot.startswith("first") else attach.third(shown, side)
            d.setdefault("animations", {})[spot] = self.equipment.holds.add(attach.as_bone(lay), f"icon.{spot}")
            d["scripts"].setdefault("animate", []).append({spot: when})
        held = "c.item_slot == 'main_hand' || c.item_slot == 'off_hand'"
        d["animations"]["away"] = "animation.kaw.worn.away"
        d["scripts"]["animate"].append({"away": held})
        swing.strike(d, SPOTS, name, "", self.animations)
        d["render_controllers"] = [*d["render_controllers"], {"controller.render.kaw.icon": held}]
        if "animation.kaw.worn.away" not in self.animations:
            self.animations["animation.kaw.worn.away"] = {"loop": True, "bones": {b: {"scale": 0} for b in ("waist", "body", "head", "hat", "rightArm", "leftArm", "rightLeg", "leftLeg")}}
            self.controllers["controller.render.kaw.icon"] = {"geometry": "Geometry.icon", "materials": [{"*": "variable.is_enchanted ? Material.icon_enchanted : Material.icon"}],
                                                             "textures": ["Texture.icon", "Texture.icon_glint"]}
            # ein Bildpunkt Tiefe aus neun Lagen: Ein Modell genügt für jedes Bild
            sides = {"south": {"uv": [0, 0, 16, 16]}, "north": {"uv": [16, 0, 0, 16]}}
            sheets = {"elements": [{"from": [0, 0, 7.5 + i / 8], "to": [16, 16, 7.5 + i / 8], "faces": sides} for i in range(9)]}
            flat = SimpleNamespace(uv=lambda face, element: face["uv"])
            self.ctx.write("rp", "models/entity/item/icon.geo.json", {"format_version": "1.16.0", "minecraft:geometry": [
                attach.geometry("geometry.kaw.item.icon", attach.in_hand(attach.cubes(sheets, flat)), (16, 16))]})

    def java_parts(self, group: str, slot: str) -> dict:
        found = {bone: self.parts[f"{group}_{slot}_{bone}"] for bone in SLOTS[slot][2]}
        return {k: p for k, p in found.items() if not p.empty}

    def picture(self, layer: str, name: str) -> str:
        return self.ctx.copy_texture(f"entity/equipment/{layer}/{name}", f"armor/{name}" + ("_legs" if layer.endswith("leggings") else ""))

    def coppery(self, slot: str) -> str:
        """Das Bild der Kupferrüstung: unser Stahl, in Kupfertönen von Dunkelbraun bis Rosé."""
        layer, end = ("humanoid_leggings", 2) if slot == "legs" else ("humanoid", 1)
        path = f"textures/kaw/armor/copper_{end}"
        steel = np.asarray(Image.open(self.ctx.source(f"assets/{MOD}/textures/entity/equipment/{layer}/steel.png")).convert("RGBA")).astype(float)
        solid = steel[..., 3] > 0
        light = steel[..., :3] @ (0.3, 0.59, 0.11)
        low, high = light[solid].min(), light[solid].max()
        steps = np.array([(58, 24, 18), (132, 62, 42), (200, 106, 74), (240, 164, 124), (255, 218, 188)], float)
        out = steel.copy()
        for i in range(3):
            out[..., i] = np.interp((light - low) / (high - low), np.linspace(0, 1, len(steps)), steps[:, i])
        out[~solid] = 0
        file = self.ctx.rp / f"{path}.png"
        self.ctx._make_room(file)
        file.parent.mkdir(parents=True, exist_ok=True)
        Image.fromarray(out.round().astype(np.uint8), "RGBA").save(file)
        return path

    def suit(self, name: str, slot: str, asset: str) -> None:
        """Ein Teil einer gewöhnlichen Rüstung der Mod."""
        d = self.base(f"{MOD}:{name}", slot, self.picture("humanoid_leggings" if slot == "legs" else "humanoid", asset))
        own = OWN_PARTS.get(asset)
        if own:
            if parts := own().get(slot):
                self.add_parts(d, f"{asset}_{slot}", parts, (64, 64), self.sheet("equipment_parts", asset))
        elif group := self.sets.get(asset):
            if parts := self.java_parts(group, slot):
                self.add_parts(d, f"{group}_{slot}", parts, self.size, self.sheet("armor_parts", "armor_parts"))
        if slot == "head" and asset.endswith("crown"):          # unter einer Krone bleibt das Haar zu sehen
            d["scripts"]["parent_setup"] = "variable.helmet_layer_visible = 1.0;"
        if slot == "chest":
            self.clothe(d, name not in CAPED)
        self.write(name, d)


    # ---- was eine eigene Gestalt hat
    def single(self, name: str, geometry: dict, textures: dict, material: str, moves=None, setup=None, states=None, start=None, like="", more=None) -> None:
        """Ein Teil, das nur aus seiner eigenen Geometrie besteht. `moves`: Name -> Bewegung; `states`: Zustand -> welche davon dann laufen (sonst immer);
        `like`: wessen Bewegungen es sind, wenn mehrere dieselben haben; `more`: eine eigene, die dazu immer läuft."""
        d = {"identifier": f"{MOD}:{name}", "materials": {"default": material, "enchanted": "entity_alphatest_glint"}, "textures": {**textures, "enchanted": SPARKLE},
             "geometry": {"default": geometry["description"]["identifier"]}, "scripts": {}, "render_controllers": ["controller.render.kaw.item"]}
        self.ctx.write("rp", f"models/entity/armor/{name}.geo.json", {"format_version": "1.16.0", "minecraft:geometry": [geometry]})
        if setup:
            d["scripts"]["parent_setup"] = setup
        if moves:
            d["animations"], d["scripts"]["animate"] = self.moving(like or name, moves, states, start)
        if more:
            extra, plays = self.moving(name, {"more": more})
            d["animations"] |= extra
            d["scripts"]["animate"] += plays
        if "above" in (moves or {}):          # Schwingen
            d["scripts"]["pre_animation"] = list(UNDER)
            self.clothe(d, False, plate=False)
        self.write(name, d)

    def moving(self, name: str, moves: dict, states=None, start=None) -> tuple:
        """Meldet Bewegungen an: (Namen im Attachable, was es abspielt)."""
        names = {k: f"animation.kaw.worn.{name}.{k}" for k in moves}
        self.animations |= {names[k]: move for k, move in moves.items()}
        plays = {k for run in (states or {}).values() for e in run for k in ([e] if isinstance(e, str) else e)}
        always = [k for k in moves if k not in plays]
        if states:
            names["states"] = f"controller.animation.kaw.worn.{name}"
            self.steering[names["states"]] = wings.controller(states, start)
            always.append("states")
        return names, always

    def creator(self) -> None:
        lit, _, _ = self.sheet("equipment_parts", "creator_gear")
        even = wingart.twin(np.asarray(self.pictures.load(f"{MOD}:textures/entity/equipment_parts/creator_gear.png").convert("RGBA")), java_numbers("KINDS"))
        pictures, size = {"default": lit, "plain": self.pictures.put("creator_gear_plain", Image.fromarray(even, "RGBA"))}, (128, 64)
        hair = "variable.helmet_layer_visible = 1.0;"
        only = lambda *names: {"ground": [], **{k: [k] for k in names}}  # noqa: E731
        for name, (part, moves), where, scale, material, setup, states in (
                ("creator_halo", creator_halo(), "head", 1.0, GLOWING, hair, None),
                ("creator_rings", creator_rings(), "body", 1.0, GLOWING, None, only("sneak", "ride", "sleep", "air", "glide", "swim")),
                ("creator_wings", creator_wings(), "body", wings.SCALE, GLOWING + "_one_sided", None, wings.PLAYS)):
            geometry = worn(f"geometry.kaw.armor.{name}", {where: part}, size, 7 if scale > 1 else 4, scale)
            self.single(name, geometry, pictures, material, moves, setup, states, "air" if scale > 1 else None)

    def crown(self, name="shattered_crown") -> None:
        """Die Krone des Zerbrochenen Königs: Reif und schwebende Splitter statt einer flachen Schicht."""
        root, size = read_geometry("ShatteredCrownGeometry")
        d = self.base(f"{MOD}:{name}", "head", self.picture("humanoid", name))
        d["geometry"]["default"] = f"geometry.kaw.armor.{name}"
        d["scripts"]["parent_setup"] = "variable.helmet_layer_visible = 1.0;"
        self.ctx.write("rp", f"models/entity/armor/{name}.geo.json",
                       {"format_version": "1.16.0", "minecraft:geometry": [worn(d["geometry"]["default"], {"head": root.parts[0]}, size)]})
        self.write(name, d)

    def hat(self, name: str) -> None:
        """Ein Gegenstand auf dem Kopf (Java: CustomHeadLayer und die Lage „head“ des Modells)."""
        _, model, colors = self.equipment.variant(name, context="head")
        sheet = attach.Sheet(self.equipment.models, model, colors)
        path = f"textures/kaw/item3d/{name}"
        (self.ctx.rp / path).parent.mkdir(parents=True, exist_ok=True)
        sheet.image(sheet.glows).save(self.ctx.rp / (path + ".png"), optimize=True)
        geometry = attach.geometry(f"geometry.kaw.armor.{name}", [*skeleton({"head"}), settled("kaw_hat", "head", attach.cubes(model, sheet), on_head(model))], (sheet.width, sheet.height), 4)
        self.single(name, geometry, {"default": path, "plain": path}, GLOWING if sheet.glows else CUTOUT, setup="variable.helmet_layer_visible = 1.0;")

    def wings(self, name: str) -> None:
        """Vier Paar Schwingen, die in Java gefärbte Elytren sind: eigene Gestalt und eigenes Bild (wingart.py), Bewegungen wie die des Schöpfers."""
        if not hasattr(self, "feathers"):
            self.feathers = np.asarray(self.pictures.load(f"{MOD}:textures/entity/equipment_parts/creator_gear.png"))
        tables, root, scale = wingart.tables(name, wing_tables()), Part("body"), wingart.SIZES[name]
        wings.model(root, tables, wings.REST, scale)
        lit, plain = (self.pictures.put(label, Image.fromarray(image, "RGBA")) for label, image in zip((name, name + "_plain"), wingart.paint(name, self.feathers, tables["KINDS"])))
        self.single(name, worn(f"geometry.kaw.armor.{name}", {"body": root}, wingart.SHEET, 7, scale), {"default": lit, "plain": plain}, GLOWING + "_one_sided", wing_moves(),
                    None, wings.PLAYS, "air", "creator_wings", wingart.JUMPS.get(name))

    def elytra(self) -> None:
        """Gleiten kann man in Bedrock nur mit den Elytren von Minecraft. Wer mit unseren Schwingen in die Luft geht, trägt sie darum für den Flug als
        Elytren (bp/scripts/items/wings.js); welche es sind, steht im Kleider-Teil, und hier bekommen sie ihr Aussehen. Ohne Eintrag bleibt alles
        wie im Spiel (nur beim Namen genannt)."""
        made = {w: json.loads((self.ctx.rp / f"attachables/{w}.json").read_text(encoding="utf-8"))["minecraft:attachable"]["description"] for w in WINGS}
        moves = {k: f"animation.elytra.{k}" for k in ("default", "gliding", "sneaking", "sleeping", "swimming")}
        look, ours, steer = "variable.back - 18.0", "variable.back >= 18.0", "controller.animation.kaw.worn.creator_wings"
        self.controllers["controller.render.kaw.wings"] = {
            "arrays": {"geometries": {"Array.shapes": [f"Geometry.{w}" for w in WINGS]}, "textures": {"Array.lit": [f"Texture.{w}" for w in WINGS], "Array.plain": [f"Texture.{w}_plain" for w in WINGS]}},
            "geometry": f"Array.shapes[{look}]", "materials": [{"*": "variable.is_enchanted ? Material.wings_enchanted : Material.wings"}],
            "textures": [f"variable.is_enchanted ? Array.plain[{look}] : Array.lit[{look}]", "Texture.enchanted"]}
        self.steering[steer + "_elytra"] = wings.controller(wings.PLAYS, "hop")
        self.animations["animation.kaw.worn.elytra.above"] = above("left_wing", "right_wing")
        jumps = {w: made[w]["animations"]["more"] for w in wingart.JUMPS}
        d = {
            "identifier": "minecraft:elytra", "materials": {"default": "elytra", "enchanted": "elytra_glint", "wings": GLOWING + "_one_sided", "wings_enchanted": "entity_alphatest_glint"},
            "textures": {"default": "textures/models/armor/elytra", "enchanted": SPARKLE, **{w: made[w]["textures"]["default"] for w in WINGS}, **{f"{w}_plain": made[w]["textures"]["plain"] for w in WINGS}},
            "geometry": {"default": "geometry.elytra", **{w: made[w]["geometry"]["default"] for w in WINGS}},
            "animations": {"default_controller": "controller.animation.elytra.default", **moves, "states": steer + "_elytra", "above": "animation.kaw.worn.elytra.above", "over": "animation.kaw.worn.creator_wings.above",
                           **jumps, **{k: f"animation.kaw.worn.creator_wings.{k}" for run in wings.PLAYS.values() for e in run for k in ([e] if isinstance(e, str) else e)}},
            "scripts": {"parent_setup": "variable.chest_layer_visible = 0.0;", "pre_animation": [*UNDER, BACK],
                        "animate": [{"default_controller": f"!({ours})"}, {"above": f"!({ours})"}, {"states": ours}, {"over": ours}, *({w: f"variable.back == {18 + WINGS.index(w)}.0"} for w in jumps)]},
            "render_controllers": [{"controller.render.armor": f"!({ours})"}, {"controller.render.kaw.wings": ours}]}
        self.clothe(d, False, plate=False)
        self.write("minecraft/elytra", d)

    # ---- Kleider: ein unsichtbar getragenes Teil zeigt, was im Zubehör steckt
    def dye(self, name: str, gray: np.ndarray, color: int) -> str:
        rgb = np.array([color >> 16, color >> 8 & 255, color & 255]) / 255
        out = gray.astype(float).copy()
        out[..., :3] *= rgb
        path = f"textures/kaw/outfit/{name}"
        file = self.ctx.rp / (path + ".png")
        file.parent.mkdir(parents=True, exist_ok=True)
        Image.fromarray(out.round().clip(0, 255).astype(np.uint8), "RGBA").save(file, optimize=True)
        return path

    def wardrobe(self) -> None:
        """Bilder, Schnitte, Bewegungen und Zeichner der Kleider – für das Kleider-Teil und für alle Brustpanzer."""
        parts = outfit_parts()
        hood, linen = np.asarray(self.pictures.load(f"{MOD}:textures/entity/garment/hood.png")), cloth()
        textures = {f"hood_{i}": self.dye(f"hood_{i}", hood, c) for i, c in enumerate((UNDYED["hood"], *DYES.values()))}
        textures |= {f"cloth_{i}": self.dye(f"cloth_{i}", linen, c) for i, c in enumerate(DYES.values(), 1)}
        textures |= {f"cloth_{k}": self.dye(f"cloth_{k}", linen, UNDYED[k]) for k in ("tabard", "cloak")}
        textures["straps"] = self.ctx.copy_texture("entity/backpack_straps", "outfit/straps")
        crests.write(self.ctx, linen)
        geometry, files = {}, []
        for key, (where, size, scale) in parts.items():
            geometry[key] = f"geometry.kaw.outfit.{key}"
            files.append(worn(geometry[key], where, size, scale=scale))
        for key in PACKS:
            _, model, colors = self.equipment.variant(key, context="none")
            sheet = attach.Sheet(self.equipment.models, model, colors)
            geometry[key], textures[key] = f"geometry.kaw.outfit.{key}", self.ctx.copy_texture(sheet.single, sheet.single)
            hung = settled(f"kaw_{key}", "body", attach.cubes(model, sheet), on_back(key))
            for c in hung["cubes"]:                    # (einen Hauch größer als in Java: Seine Seiten lagen genau in der Ebene der Muschel am Rücken der Aquamarinrüstung)
                c["inflate"] = round(c.get("inflate", 0) + .04, 4)
            files.append(attach.geometry(geometry[key], [*skeleton(()), hung], (sheet.width, sheet.height)))
        self.ctx.write("rp", "models/entity/outfit/outfit.geo.json", {"format_version": "1.16.0", "minecraft:geometry": files})
        names, plays = self.moving("outfit", cloth_moves(), CLOTHS)
        names["cloth_states"] = names.pop("states")
        colors = [f"Texture.cloth_{i}" for i in range(1, 17)]
        layers = {"hood": ("Geometry.hood", ["Texture.hood_0", *(f"Texture.hood_{i}" for i in range(1, 17))], "variable.hood - 1.0", "variable.hood > 0.0 && !query.has_head_gear"),
                  "tabard": ("Geometry.tabard", ["Texture.cloth_tabard", *colors], "variable.tabard - 1.0", TABARD), "cloak": ("Geometry.cloak", ["Texture.cloth_cloak", *colors], "variable.back - 1.0", CLOAK),
                  "straps": ("Geometry.straps", ["Texture.straps"], None, "variable.pack > 0.0"), "pack": (None, [f"Texture.{k}" for k in PACKS], "variable.pack - 1.0", "variable.pack > 0.0")}
        # Wappen und Bord: am Brustpanzer eines von allen (nach der Nummer), am Kleider-Teil mit dieser Nummer nur seines
        marks, borders = [f"Texture.{name}" for name in crests.paths()], [f"Texture.crest_border_{tint}" for tint in crests.TINTS]
        any_crest, any_bord, own_crest, own_bord = {}, {}, {}, {}
        for part, when in (("tabard", MARKED_TABARD), ("cloak", MARKED_CLOAK)):
            any_crest[f"{part}_crest"] = (f"Geometry.{part}_crest", marks, "variable.mark", f"variable.crest >= 0.0 && {when}")
            any_bord[f"{part}_bord"] = (f"Geometry.{part}_bord", borders, "math.mod(variable.mark, 3.0)", f"variable.crest >= 0.0 && math.mod(variable.crest, 2.0) > 0.0 && {when}")
            own_crest[f"{part}_crest_own"] = (f"Geometry.{part}_crest", ["Texture.crest"], None, when)
            own_bord[f"{part}_bord_own"] = (f"Geometry.{part}_bord", ["Texture.bord"], None, when)
        for key, (shape, pictures, index, _) in (layers | any_crest | any_bord | own_crest | own_bord).items():
            controller = {"geometry": shape or f"Array.shapes[{index}]", "materials": [{"*": "Material.cloth"}], "textures": [f"Array.pictures[{index}]" if index else pictures[0]]}
            if index:
                controller["arrays"] = {"textures": {"Array.pictures": pictures}}
                if shape is None:
                    controller["arrays"]["geometries"] = {"Array.shapes": [f"Geometry.{k}" for k in PACKS]}
            self.controllers[f"controller.render.kaw.outfit_{key}"] = controller
        shown = lambda group: {key: when for key, (_, _, _, when) in group.items()}  # noqa: E731
        self.clothes = {"textures": textures, "geometry": geometry, "animations": names, "plays": ["cloth_states" if e == "states" else e for e in plays],
                        "steps": [*CODE, f"{ARMORED} = query.has_armor_slot(1);", LEG], "layers": shown(layers), "marked": shown(any_crest | any_bord), "crest": shown(own_crest), "bord": shown(own_bord)}

    def clothe(self, d: dict, cloak=True, plate=True) -> None:
        """Ein Brustpanzer zeichnet mit, was jemand darüber trägt. Ob das Spiel den Platz des Kleider-Teils bei Spielern zeichnet, steht nirgends sicher; den
        Brustplatz zeichnet es, und die Zahl im Kleider-Teil kennt dort jedes Anbauteil (am Gerät gesehen: So findet die Elytra ihre Schwingen).
        Das Kleider-Teil selbst zeichnet nur, wenn im Brustplatz keiner von diesen sitzt – so ist nie etwas doppelt. `plate`: Schwingen sitzen auch dort, sind aber
        kein Panzer – Rucksack, Riemen und Wappenrock liegen dann am Leib an (in Java schwebten sie einen Bildpunkt darüber)."""
        own, scripts = self.clothes, d["scripts"]
        self.covered.append(next(iter(d.get("item", {})), d["identifier"]))
        d["materials"]["cloth"] = CUTOUT
        d["textures"] |= own["textures"] | crests.paths()
        d["geometry"] |= own["geometry"]
        d.setdefault("animations", {}).update(own["animations"])
        steps = scripts.setdefault("pre_animation", [])
        steps += [line if plate or not line.startswith(f"{ARMORED} =") else f"{ARMORED} = 0.0;" for line in (*own["steps"], *CREST) if line not in steps]
        scripts.setdefault("animate", []).extend({e: "variable.code > 0.0"} for e in own["plays"])
        d["render_controllers"] = [*d["render_controllers"], *({f"controller.render.kaw.outfit_{k}": f"{SEEN} && {when}"} for k, when in (own["layers"] | own["marked"]).items() if cloak or not k.startswith("cloak"))]

    def outfit(self) -> None:
        """Das Kleider-Teil: ein Gegenstand in einem Platz, den kein Fenster zeigt, und eines für jedes Wappen. Kommt nach allen Brustpanzern dran."""
        own = self.clothes
        self.ctx.text(f"item.{MOD}:outfit", "Kleidung", "Clothes")
        alone = "variable.alone = !query.is_item_name_any('slot.armor.chest', " + ", ".join(f"'{n}'" for n in self.covered) + ");"
        for number, crest, bord in [(0, None, None), *crests.looks()]:
            name, pictures = f"outfit_{number}" if number else "outfit", crests.paths()
            self.ctx.write("bp", f"items/{name}.json", {"format_version": "1.26.70", "minecraft:item": {"description": {"identifier": f"{MOD}:{name}"}, "components": {
                "minecraft:display_name": {"value": f"item.{MOD}:outfit"}, "minecraft:icon": {"textures": {"default": "kaw.cloak"}}, "minecraft:max_stack_size": 1,
                "minecraft:wearable": {"slot": "slot.armor.body", "protection": 0},
                "minecraft:durability": {"max_durability": CODES + (2 * BOTH if number else 0), "damage_chance": {"min": 0, "max": 0}},
                **({"minecraft:tags": {"tags": [f"kaw:w{bit}" for bit in BITS if number & bit]}} if number else {})}}})
            layers = own["layers"] | (own["crest"] if crest else {}) | (own["bord"] if bord else {})
            self.write(name, {
                "identifier": f"{MOD}:{name}", "materials": {"default": CUTOUT, "cloth": CUTOUT},
                "textures": own["textures"] | ({"crest": pictures[crest]} if crest else {}) | ({"bord": pictures[bord]} if bord else {}), "geometry": own["geometry"], "animations": own["animations"],
                "scripts": {"pre_animation": [*own["steps"], alone], "animate": own["plays"]},
                "render_controllers": [{f"controller.render.kaw.outfit_{k}": f"variable.alone && {SEEN} && {when}"} for k, when in layers.items()]})

    def vanilla(self) -> None:
        """Auch die Rüstungen von Minecraft bekommen ihre 3D-Teile, wie in Java am Spieler und auf Rüstungsständern: dieselbe Fassung wie im Spiel (nur
        beim Namen genannt), darüber unsere Schicht. Wesen behalten die flache."""
        for group, (item, picture, material) in VANILLA.items():
            for slot, (piece, _, _) in SLOTS.items():
                parts = self.java_parts(group, slot)
                if not parts:
                    continue
                identifier = f"minecraft:{item}_{piece}"
                for owner, end, shape in (("player", "player", "player"), ("armor_stand", "stand", "humanoid")):
                    d = self.base(f"{identifier}.{end}", slot, f"textures/models/armor/{picture}_{2 if slot == 'legs' else 1}" if picture else self.coppery(slot), material)
                    d["item"] = {identifier: f"query.owner_identifier == 'minecraft:{owner}'"}
                    d["geometry"]["default"] = f"geometry.{shape}.armor.{piece}"
                    if owner == "player":
                        d["scripts"]["animate"] = ["offset"]
                    else:
                        del d["animations"], d["scripts"]["animate"]
                    self.add_parts(d, f"{group}_{slot}", parts, self.size, self.sheet("armor_parts", "armor_parts"))
                    if slot == "chest" and owner == "player":
                        self.clothe(d)
                    self.write(f"minecraft/{item}_{piece}" + ("" if owner == "player" else "_stand"), d)


def on_head(model: dict) -> np.ndarray:
    """Gegenstandswürfel (Datei) -> am ruhenden Kopf (Datei)."""
    java = move(0, -.25, 0) @ turn("y", 180) @ scaled(.625, -.625, -.625) @ display_matrix(model["display"].get("head", {}))
    return attach.FROM_ENTITY @ java @ attach.TO_JAVA


def run(ctx, equipment) -> None:
    armor = Armor(ctx, equipment)
    armor.wardrobe()
    for name, gear in worn_items(ctx):
        slot, asset = gear["slot"], (gear.get("asset_id") or "").split(":")[-1]
        if name == "shattered_crown":
            armor.crown()
        elif slot in SLOTS and ctx.source(f"assets/{MOD}/textures/entity/equipment/humanoid/{asset}.png"):
            armor.suit(name, slot, asset)
        elif slot == "chest" and asset == name:
            armor.wings(name)
        elif slot == "head" and not asset:
            armor.hat(name)
    armor.creator()
    armor.elytra()
    armor.vanilla()
    armor.outfit()
    ctx.write("rp", "animation_controllers/kaw_worn.animation_controllers.json", {"format_version": "1.10.0", "animation_controllers": armor.steering})
    ctx.report(f"{len(armor.done)} Teile zum Anziehen")


def worn_items(ctx):
    from .items import mine
    # (die Krone der alten Könige ist ein Block, den man auch aufsetzen kann)
    for name in [*mine(ctx), "ancient_crown"]:
        if gear := ctx.items[f"{MOD}:{name}"]["components"].get("minecraft:equippable"):
            yield name, gear

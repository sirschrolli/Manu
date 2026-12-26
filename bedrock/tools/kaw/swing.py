"""Der Schlag: wie sich eine Waffe bewegt, während man zuschlägt.

Was Minecraft selbst zeichnet (ein gewöhnliches Schwert, in Bedrock wie in Java), holt in eigener Sicht aus und fährt schräg über das Bild. Was ein
Attachable zeichnet, hängt dagegen am rechten Arm, und der boxt: Er schlägt zu wie eine leere Faust und dreht sich dabei um die Schulter. Eine Waffe
kippte so mit der flachen Seite voran weg, statt zuzuschlagen. Deshalb läuft während des Schlags eine zweite Bewegung auf demselben Knochen „item“:
Sie nimmt den Faustschlag zurück und führt die Waffe stattdessen so, wie die Java-Mod es tut. Das Spiel zählt Versatz und Drehung beider Bewegungen
zusammen, die Zutat gilt also immer für eine bestimmte Ruhehaltung (`extra`).

Die Schläge stehen in einer eigenen Datei (animations/kaw_swing): Wäre eine ihrer Formeln falsch, verwürfe das Spiel die ganze Datei, und mit ihr alles,
was sonst darin steht. Genau das ist in 1.0.3 geschehen – mit den Schlägen gingen alle Haltungen verloren, und jeder Gegenstand schwebte.

Wie weit der Schlag ist, steht beim Spieler in variable.attack_time (0 bis 1, für andere lesbar). Die Bewegung hängt glatt an der Wurzel daraus und ist
am Anfang und Ende null – sieben Wellen (Sinus, doppelter Sinus …) treffen sie auf einen Bildpunkt genau. Ausgerechnet wird das im Spiel mit einem
Sinus, einem Kosinus und je Kanal einer kurzen Reihe.

Von außen (F5) schlägt der Arm in beiden Spielen ähnlich, und die Waffe macht ihn einfach mit. Nur was man aufrecht trägt (Stab, Sense), schlüge dabei
mit dem unteren Ende zu, und Wurfspeer und Dreizack zeigten in die Luft: Die neigen sich selbst nach vorn.

Echte Speere (Merkmal minecraft:is_spear) hebt und stößt das Spiel; hier kommt nur dazu, was sein eigener Speer auch selbst tut."""
import math

import numpy as np

from .attach import ARM, ARM_HOLDS, FIRST_ARM, FIRST_ITEM, HOLD, ITEM, SPEAR_FIRST, SPEAR_THIRD, STABS, as_bone, bone, eye, nearest_angles, number
from .itemrender import move, turn


def sin(degrees: float) -> float:
    return math.sin(math.radians(degrees))


def ease(kind: str, x: float) -> float:
    """Weiche Übergänge von 0 nach 1, wie beide Spiele sie für den Speer benutzen."""
    x = max(0.0, min(1.0, x))
    if kind == "sine":
        return (1 - math.cos(math.pi * x)) / 2
    if kind == "quad":
        return x * x
    if kind == "back":
        return 1 + 2.70158 * (x - 1) ** 3 + 1.70158 * (x - 1) ** 2
    return 0.0 if x <= 0 else 1.0 if x >= 1 else 2 ** (20 * x - 10) / 2 if x < .5 else (2 - 2 ** (10 - 20 * x)) / 2


# ------------------------------------------------------------------------------------------------ Bedrock
def punch(t: float) -> tuple:
    """Eigene Sicht: was der rechte Arm bei einem Schlag dazubekommt (Versatz, Drehung); t = variable.attack_time, 0 bis 1."""
    k = sin((1 - t) * 180)
    back = k * (1 - t) ** 2
    far, tilt = sin(k * t * 112), sin(back * 280)
    return (max(-15.5 * far, -7) * far, sin(back * 200) * 7.5 - k * t * 15, sin(k * t * 120) * 1.75), (-60 * tilt, 40 * tilt, 20 * tilt)


def thrust(t: float, seconds: float) -> tuple:
    """Heben, Stoßen, Zurückziehen des Speers (je 0 bis 1), wenn der ganze Stoß so viele Sekunden dauert (minecraft:swing_duration)."""
    return ease("sine", t * seconds / .05), ease("quad", (t * seconds - .05) / .15), ease("expo", 1 - (1 - t) * seconds / .6)


def first_bone(t: float, side="right", spear=(), charge=0.0, wave=None) -> np.ndarray:
    """Wohin Bedrock den Punkt HOLD in eigener Sicht bringt, mitten im Schlag. `spear`: bei einem Speer (Merkmal minecraft:is_spear), wie weit er
    gehoben, gestoßen, zurückgezogen ist (thrust) – ihn stößt das Spiel statt zu schlagen. `charge`: 1 = eingelegt zum Anlauf. `wave`: was ein Script den
    rechten Arm dazu tun lässt (Knochen -> Kanäle, siehe `used`)."""
    arm = lambda shift, tilt: bone(ARM["right"], np.array(FIRST_ARM[0]) + shift, np.array(FIRST_ARM[1]) + tilt)  # noqa: E731
    more = (wave["rightArm"]["position"], wave["rightArm"]["rotation"]) if wave else (0, 0)
    item = np.array(FIRST_ITEM, float)
    if side == "left":          # der linke Arm bleibt, wie er ist
        return bone(ITEM["left"], item) @ move(*(ITEM["left"] - HOLD))
    to_item = move(*(ITEM["right"] - HOLD))
    if len(spear):
        up, out, back = spear
        shift, tilt = np.array(SPEAR_FIRST[0]) + (4 * (up - out), 3 * (back - up), 26 * (up - out)), np.array(SPEAR_FIRST[1]) + (0, 20 * (up - back + charge), 60 * (back - up - charge))
        return arm(*more) @ bone(ITEM["right"], item + shift, tilt) @ to_item
    return arm(*(more if wave else punch(t))) @ bone(ITEM["right"], item) @ to_item


def third_turn(t: float) -> tuple:
    """F5: was der schlagende Arm an Drehung dazubekommt (heben, zur Seite)."""
    s = sin((1 - (1 - t) ** 4) * 180)
    return -30 * (1.2 * s + sin(t * 180)), 90 * s - 30 if s > 1e-9 else 0.0


def third_bones(t: float, spear=(), holds=("right",), charge=0.0, using=None, wave=None) -> dict:
    """F5: Lagen von Rumpf und Armen und der beiden Hände (diese für den Punkt HOLD), mitten im Schlag oder (`charge`) im Anlauf. `using`: Seite -> Winkel
    der Arme, wenn jemand spannt, ausholt oder deckt (rp/animations/arme). `wave`: was ein Script dazutut (siehe `used`)."""
    body = bone(HOLD, rotation=(0, 10 * sin(360 * math.sqrt(t)), 0) if wave is None else wave["body"]["rotation"])
    lift, aside = third_turn(t)
    arms = {side: [ARM_HOLDS if side in holds else 0.0, 0.0] for side in ARM}
    hand = {side: ((0, 0, 0), 0.0) for side in ARM}
    if len(spear):
        up, out, back = spear
        arms["right"] = [SPEAR_THIRD["arm"] + 90 * up - 120 * out + 30 * back - 30 * charge, -10 * sin(360 * math.sqrt(t))]
        hand["right"] = (SPEAR_THIRD["item"], 60 * (out - back + charge))
    else:
        arms["right"] = [arms["right"][0] + lift, aside]
        arms["left"][0] += lift / 3
    out = {"body": body}
    for side, (x, y) in arms.items():
        turns = (using or {}).get(side, (x, y, 0))
        out[side] = body @ bone(ARM[side], rotation=turns if wave is None else np.array(turns, float) + wave[side + "Arm"]["rotation"])
        shift, tilt = hand[side]
        out[side + "item"] = out[side] @ bone(ITEM[side], shift, (tilt, 0, 0)) @ move(*(ITEM[side] - HOLD))
    return out


# ------------------------------------------------------------------------------------------------ Java
def whack(t: float, side="right") -> np.ndarray:
    """Java, eigene Sicht: So holt die Hand aus und schlägt (Blöcke vor dem Auge; statt der ruhenden Hand)."""
    s = 1 if side == "right" else -1
    root = math.sqrt(t)
    hit = sin(root * 180)
    return (move(s * (0.56 - 0.4 * hit), -0.52 + 0.2 * sin(root * 360), -0.72 - 0.2 * sin(t * 180)) @ turn("y", s * (45 - 20 * sin(t * t * 180)))
            @ turn("z", s * -20 * hit) @ turn("x", -80 * hit) @ turn("y", s * -45))


def stab(t: float, side="right") -> np.ndarray:
    """Java, eigene Sicht: der Stoß mit Speer und Lanze."""
    return stabbing(ease("sine", t / .05), ease("back", (t - .05) / .15), ease("expo", (t - .4) / .6), 1 if side == "right" else -1)


def stabbing(up: float, out: float, back: float, s=1, near=0.65) -> np.ndarray:
    """Der Stoß aus seinen drei Teilen: gehoben, gestoßen, zurück (0 bis 1); `near`: wie weit man vorher ausholt (Blöcke)."""
    return (move(s * 0.56, -0.52, -0.72) @ move(s * 0.1 * (up - out), -0.075 * (up - back), near * (up - out)) @ turn("x", -70 * (up - back)) @ move(0, 0, -0.25 * (back - out)))


def couched(charge=1.0) -> np.ndarray:
    """Java, eigene Sicht: der eingelegte Speer im Anlauf (ohne das Rollen um seine eigene Achse)."""
    around = move(0, 0.1, 0)
    return move(0.56 + 0.1 * charge, -0.52, -0.72) @ around @ turn("x", -65 * charge) @ np.linalg.inv(around)


def java_third(t: float, stabs: bool, side="right", forward=0.0) -> tuple:
    """Java, F5: Drehungen des schlagenden Arms (x, y, z in Grad, zur Haltung dazu), Drehung des Rumpfs und die Lage, die ein Stoß dem Gegenstand gibt
    (`forward`: forward_movement aus minecraft:kinetic_weapon)."""
    s = 1 if side == "right" else -1
    body = s * math.degrees(0.2) * sin(math.sqrt(t) * 360)
    if stabs:
        up, out, back = ease("sine", t / .05), ease("quad", (t - .05) / .15), ease("expo", (t - .4) / .6)
        around = move(0, -0.125, 0.125)
        return (90 * up - 120 * out + 30 * back, 0, 0), body, around @ turn("x", -70 * (out - back)) @ np.linalg.inv(around) @ move(0, forward * (out - back), 0)
    lift = math.degrees(1.2) * sin((1 - (1 - t) ** 4) * 180) + math.degrees(0.525) * sin(t * 180)
    return (-lift, 2 * body, -math.degrees(0.4) * sin(t * 180)), body, np.eye(4)


# ------------------------------------------------------------------------------------------------ der Ausgleich
WAVES = 7
#: So liest ein Attachable, wie weit der Schlag seines Trägers ist (nur Spieler geben den Wert frei, deshalb fragt `strike` vorher nach dem Träger).
#: NIE mit „?? 0.0“ dahinter: Links von „??“ darf nur ein eigener Wert stehen. Mit einem Pfeil davor liest das Spiel die Formel nicht – und wirft dann die
#: GANZE Datei weg, in der sie steht (so geschehen in 1.0.3: keine Haltung wirkte mehr, alles schwebte). tools/formelprobe.py lässt den echten Server lesen
TIME = "c.owning_entity->v.attack_time"
#: am Anfang jeder ersten Achse: daraus Sinus und Kosinus (Winkel 0 bis 180 Grad über die Wurzel der Zeit)
SETUP = f"variable.beat = math.sqrt({TIME}) * 180.0; variable.beat_sin = math.sin(variable.beat); variable.beat_cos = math.cos(variable.beat); return "


def counter(t: float, hand) -> np.ndarray:
    """Was sich in eigener Sicht vor die Ruhehaltung schieben muss, damit die Waffe `hand` folgt (Zeit -> Lage der Hand vor dem Auge) statt der Faust."""
    before = eye(np.eye(4))
    return np.linalg.inv(first_bone(t)) @ before @ hand(t) @ np.linalg.inv(hand(0.0)) @ np.linalg.inv(before) @ first_bone(0.0)


def lean(t: float, forward) -> np.ndarray:
    """Dasselbe von außen: Der Arm hebt sich beim Schlag und nähme die Waffe mit nach hinten; stattdessen neigt sie sich um `forward` (Zeit -> Grad)
    nach vorn und bleibt dabei halb in Blickrichtung. Gedreht wird nur um die Hand."""
    lift, aside = third_turn(t)
    return np.linalg.inv(bone(HOLD, rotation=(ARM_HOLDS + lift, aside, 0))) @ bone(HOLD, rotation=(ARM_HOLDS + forward(t), aside / 2, 0))


def upon(hold: dict) -> np.ndarray:
    """Die Ruhehaltung einer Waffe (Kanäle des Knochens „item“) als Lage."""
    return bone(HOLD, *(hold.get(k, v) for k, v in (("position", (0, 0, 0)), ("rotation", (0, 0, 0)), ("scale", (1, 1, 1)))))


def extra(lays: list, hold: dict) -> np.ndarray:
    """Was der Knochen „item“ zu seiner Ruhehaltung dazubekommen muss, um diese Lagen einzunehmen: je Lage Versatz und Drehung. Das Spiel zählt die
    Kanäle mehrerer Bewegungen zusammen. Dieselbe Drehung lässt sich auf mehrere Arten in Winkeln schreiben; genommen wird der glatteste Weg, der in der
    Ruhehaltung beginnt und (beim Schlag) wieder dort endet."""
    still, at = np.array(hold.get("rotation", (0, 0, 0)), float), np.array(hold.get("position", (0, 0, 0)), float)
    found = [as_bone(lay) for lay in lays]
    turns = np.array([[360 * i, 360 * j, 360 * k] for i in (-1, 0, 1) for j in (-1, 0, 1) for k in (-1, 0, 1)], float)
    ways, cost, back = [], None, []
    for channels in found:
        x, y, z = nearest_angles(channels["rotation"], still)
        same = np.concatenate([np.array(v, float) + turns for v in ((x, y, z), (x + 180, 180 - y, z + 180), (x - 180, 180 - y, z - 180))])
        if cost is None:
            step, cost = None, np.where(np.abs(same - still).max(1) < 0.01, 0.0, 1e9) if np.abs(same - still).max(1).min() < 0.01 else np.abs(same - still).sum(1)
        else:
            reach = cost[:, None] + (np.abs(ways[-1][:, None, :] - same[None, :, :]) ** 1.5).sum(2)
            step, cost = reach.argmin(0), reach.min(0)
        ways.append(same)
        back.append(step)
    ends = np.abs(ways[-1] - still).max(1)
    at_end = int(np.where(ends < 0.01, cost, np.inf).argmin()) if len(lays) > 1 and ends.min() < 0.01 else int(cost.argmin())
    angles = []
    for same, step in zip(ways[::-1], back[::-1]):
        angles.append(same[at_end])
        at_end = int(step[at_end]) if step is not None else at_end
    return np.column_stack([np.array([c["position"] for c in found]) - at, np.array(angles[::-1]) - still])


def waves(lay, hold: dict, n=WAVES) -> dict:
    """Ein Schlag (Zeit -> was sich vor die Ruhehaltung `hold` schiebt) als kurze Formeln, die zu ihr dazukommen."""
    times = np.linspace(0, 1, 201)
    values = extra([lay(t) @ upon(hold) for t in times], hold)
    x = np.sqrt(times) * math.pi
    base = np.column_stack([np.sin(x) * np.cos(x) ** k for k in range(n)])
    found = np.linalg.lstsq(base, values, rcond=None)[0]
    out = {}
    for channel, columns in (("position", found[:, :3]), ("rotation", found[:, 3:])):
        out[channel] = []
        for i in range(3):
            row = [number(v, 1) for v in columns[:, i]]
            text = str(row[-1])
            for v in row[-2::-1]:
                text = f"{v} + variable.beat_cos * ({text})"
            out[channel].append(f"{SETUP}variable.beat_sin * ({text});" if i == 0 else f"variable.beat_sin * ({text})")
    return out


def thrusting(tilt: float):
    """Ein Stoß aus dem Handgelenk, für Stichwaffen, die in Bedrock keine Speere sind: Die Spitze senkt sich um `tilt` Grad nach vorn, stößt zu und kommt
    zurück – ohne dabei hinter dem Auge zu verschwinden wie beim Speer."""
    def hand(t: float) -> np.ndarray:
        down, out, back = ease("sine", t / .1), ease("sine", (t - .04) / .16), ease("sine", (t - .4) / .6)
        near = 0.12 * ease("sine", t / .05) * (1 - out)
        return move(0.56 - 0.12 * (down - back), -0.52 + 0.06 * (down - back), -0.72 + near - 0.42 * (out - back)) @ turn("x", -tilt * (down - back))
    return hand


def smashing(t: float) -> np.ndarray:
    """Hämmer, Keulen und Doppeläxte: ausholen über die Schulter, mit Wucht vor die Füße, ein kurzer Rückprall, langsam zurück. (Java schwingt auch sie wie ein
    Schwert.)"""
    up = ease("sine", t / .26) * (1 - ease("quad", (t - .26) / .17))
    down = ease("quad", (t - .26) / .17) * (1 - ease("sine", (t - .56) / .44))
    bounce = sin(min(max((t - .43) / .13, 0), 1) * 180)
    return (move(0.56 - 0.04 * up - 0.26 * down, -0.52 + 0.20 * up + 0.06 * down + 0.05 * bounce, -0.72 + 0.04 * up - 0.24 * down)
            @ turn("z", -7 * up + 12 * down) @ turn("x", 30 * up - 82 * down + 13 * bounce))


def sweeping(t: float) -> np.ndarray:
    """Sense und Sichel mähen: Die Klinge legt sich flach und zieht von rechts nach links durch das Bild."""
    back = ease("sine", t / .22) * (1 - ease("sine", (t - .22) / .25))
    over = ease("sine", (t - .18) / .32) * (1 - ease("sine", (t - .58) / .42))
    return (move(0.56 + 0.08 * back - 0.50 * over, -0.52 + 0.03 * back + 0.07 * over, -0.72 + 0.03 * back - 0.20 * over)
            @ turn("y", -28 * back + 34 * over) @ turn("z", -10 * back + 66 * over) @ turn("x", -30 * over))


def pushing(t: float) -> np.ndarray:
    """Ein kleiner Ruck nach vorn: Bogen, Armbrust, Schild und Landkarte sind keine Hiebwaffen."""
    hit = sin(math.sqrt(t) * 180)
    return move(0.56 - 0.05 * hit, -0.52 + 0.03 * hit, -0.72 - 0.14 * hit) @ turn("x", -8 * hit)


def chop(t: float) -> float:
    """Wie weit sich ein aufrecht gehaltener Stab von außen nach vorn neigt: Der Kopf schlägt zu, nicht das untere Ende."""
    return 85 * ease("sine", t / .22) * (1 - ease("sine", (t - .35) / .65)) - 25 * sin(min(t / .12, 1) * 180)


def level(t: float) -> float:
    """Dasselbe für einen Speer, der schräg nach oben zeigt: Er senkt sich und stößt waagerecht zu."""
    return 38 * ease("sine", t / .12) * (1 - ease("sine", (t - .4) / .6))


def steady(t: float) -> float:
    """Was schon waagerecht liegt (der Dreizack), bleibt es."""
    return 0.0


#: Schlagart -> was sich dabei vor die Ruhehaltung schiebt; mit eigenen Augen und von außen
FIRST = {"whack": whack, "stab": thrusting(70), "lunge": thrusting(10), "push": pushing, "smash": smashing, "sweep": sweeping}
THIRD = {"chop": chop, "level": level, "steady": steady}
#: Damit sticht man zu. (Echte Speere tragen das Merkmal minecraft:is_spear, für sie hebt und stößt das Spiel selbst.) Der Speer des Schöpfers zeigt
#: schon in Ruhe nach vorn
STABBING = {"javelin": ("stab", "level"), "frost_spear": ("stab", "level"), "storm_trident": ("stab", "steady"), "creator_scepter": ("lunge", "chop")}
#: Womit man zuschlägt wie mit einem Hammer, und womit man mäht
HEAVY = {"bannhammer", "miner_hammer", "keeper_maul", "draconium_warhammer", "ember_hammer", "morning_star", "troll_club", "bog_club", "spore_club", "tide_anchor", "steel_double_axe", "labrys"}
MOWING = {"soul_scythe", "grave_sickle"}
#: Das trägt man von außen gesehen aufrecht, wie einen Wanderstab
UPRIGHT = {"shepherd_crook", "soul_scythe", "sea_witch_staff", "aetherit_staff"}


def kinds(name: str, art: str) -> tuple:
    """(Schlagart mit eigenen Augen, Schlagart von außen oder nichts)"""
    first = "push" if art in ("bow", "crossbow", "shield", "map") or name.endswith("backpack") else "smash" if name in HEAVY else "sweep" if name in MOWING else "whack"
    return STABBING.get(name) or (first, "chop" if name in UPRIGHT else "")


#: wie weit ein Speer gerade gesenkt ist (0 bis 1): Das Spiel rechnet es für seine eigenen Speere aus und lässt es jedes Attachable lesen
LOWERED = "c.owning_entity->v.fp_melee_spear_attack_attachable_rotation_z"
#: so weit schiebt es ihn von außen gesehen durch die Hand nach vorn (Bildpunkte), und so weit dreht es ihn im Anlauf um seine Achse (Grad)
SLID, ROLLED = (f"c.owning_entity->v.tp_melee_spear_{part}" for part in ("attack_attachable_position_z", "use_attachable_rotation_z"))


def lowered(now: np.ndarray, hand: np.ndarray, hold: dict) -> np.ndarray:
    """Echte Speere hebt und stößt das Spiel; was ein Attachable selbst dazutun muss, ist das Senken der Spitze – so, dass sie wie in Java nach vorn
    zeigt. `now`: wo das Spiel die Hand dann hat, `hand`: wo sie sein soll. Ergebnis: Versatz und Drehung zusätzlich zur Ruhehaltung `hold`."""
    before, rest = eye(np.eye(4)), upon(hold)
    turned = np.linalg.inv(now) @ before @ hand @ np.linalg.inv(whack(0.0)) @ np.linalg.inv(before) @ first_bone(0.0, spear=(0, 0, 0))
    return extra([rest, turned @ rest], hold)[1]


def times(factor: str, values) -> list:
    return [f"{factor} * ({number(v, 3)})" for v in values]


def rolled(hold: dict) -> dict:
    """Von außen dreht sich ein Speer im Anlauf um seine Achse (die z-Achse der Hand): Der Winkel zählt einfach dazu, der Versatz dreht sich mit."""
    x, y, _ = hold.get("position", (0, 0, 0))
    turned = lambda a, b: f"{number(a, 3)} * (math.cos({ROLLED}) - 1.0) + {number(b, 3)} * math.sin({ROLLED})" if max(abs(a), abs(b)) > .05 else 0  # noqa: E731
    return {"position": [turned(x, -y), turned(y, x), 0], "rotation": [0, 0, f"-{ROLLED}"]}


def both(*parts: dict) -> dict:
    """Mehrere Zutaten auf einmal."""
    out = {}
    for channel in ("position", "rotation"):
        rows = [part[channel] for part in parts if channel in part]
        out[channel] = [" + ".join(str(v) for v in values if v != 0) or 0 for values in zip(*rows)]
    return {channel: values for channel, values in out.items() if any(v != 0 for v in values)}


def animation(kind: str, hold: dict) -> dict:
    """Was der Knochen „item“ bei dieser Schlagart zu seiner Ruhehaltung `hold` dazubekommt."""
    if kind == "spear":
        # Bedrock holt zum Stoß so weit aus, dass der Speer hinter dem Auge verschwände: Davon bleibt ein Drittel
        whole = lowered(first_bone(0.0, spear=(1, 1, 0)), stabbing(1, 1, 0), hold)
        drawn = lowered(first_bone(0.0, spear=(1, 0, 0)), stabbing(1, 0, 0, near=0.35), hold) - whole
        pulled = f"({LOWERED} * 0.025 + {SLID} * 0.1667)"          # gehoben, aber noch nicht gestoßen
        return both({"position": times(LOWERED, whole[:3] / 40), "rotation": times(LOWERED, whole[3:] / 40)}, {"position": times(pulled, drawn[:3])})
    if kind == "couch":
        lay = lowered(first_bone(0.0, spear=(0, 0, 0), charge=1.0), couched(), hold)
        return {"position": times("variable.couched", lay[:3]), "rotation": times("variable.couched", lay[3:])}
    if kind == "slide":
        return both({"position": [0, 0, SLID]}, rolled(hold))
    if kind == "lance":          # man trägt sie steiler: Sie rutschte beim Stoß aus der Hand und zeigte in die Luft, also senkt sie sich stattdessen
        rest = upon(hold)
        down = extra([rest, bone(HOLD, rotation=(42, 0, 0)) @ rest], hold)[1]
        return both({"position": times(SLID, down[:3] / -6), "rotation": times(SLID, down[3:] / -6)}, rolled(hold))
    lay = (lambda t: counter(t, FIRST[kind])) if kind in FIRST else (lambda t: lean(t, THIRD[kind]))
    return waves(lay, hold, 9 if kind in ("stab", "smash", "sweep") else WAVES)


def play(d: dict, key: str, kind: str, spot: str, when: str, animations: dict) -> None:
    """Eine Schlagart an ein Attachable hängen: eine zweite Bewegung auf demselben Knochen, das Spiel zählt sie zur Ruhehaltung `spot` dazu. Was gleich
    gehalten wird, teilt sie sich."""
    hold = d["animations"][spot]
    name = d["animations"][key] = f"animation.kaw.swing.{kind}.{hold.removeprefix('animation.kaw.hold.')}"
    if name not in animations:
        animations[name] = {"loop": True, "bones": {"item": animation(kind, animations[hold]["bones"]["item"])}}
    d["scripts"]["animate"].append({key: when})


def strike(d: dict, spots: dict, name: str, art: str, animations: dict) -> None:
    """Der Schlag mit eigenen Augen und, wo es nötig ist, von außen. `spots`: die Bedingungen der Lagen (equipment.SPOTS)."""
    player = f"{spots['third'][0]} && q.owner_identifier == 'minecraft:player'"          # andere sagen nicht, wie weit ihr Schlag ist
    if art == "spear" or name in STABS:
        play(d, "swing", "spear", "first", f"{spots['first'][0]} && {LOWERED} != 0.0", animations)
        play(d, "swing_outside", "lance" if name == "knight_lance" else "slide", "third", player, animations)
        return
    first, third = kinds(name, art)
    play(d, "swing", first, "first", f"{spots['first'][0]} && {TIME} > 0.0", animations)
    if third:
        play(d, "swing_outside", third, "third", f"{player} && {TIME} > 0.0", animations)


def charge(d: dict, spots: dict, kinetic: dict, animations: dict) -> None:
    """Speer und Lanze im Anlauf: eingelegt nach der Verzögerung aus minecraft:kinetic_weapon, bis der Schwung verbraucht ist."""
    delay = kinetic["delay_ticks"]
    end = delay + kinetic["damage_conditions"]["max_duration_ticks"]
    d["scripts"]["pre_animation"] = [
        "variable.held = q.main_hand_item_use_duration > 0.0 ? q.main_hand_item_max_duration - (q.main_hand_item_use_duration - q.frame_alpha + 1.0) : -1.0;",
        f"variable.couched = math.clamp(math.min(variable.held / {delay}.0, ({end}.0 - variable.held) / 5.0), 0.0, 1.0);"]
    play(d, "couched", "couch", "first", f"{spots['first'][0]} && variable.couched > 0.0", animations)


#: Benutzen: so lange schwingt der Arm (Sekunden, in Java sechs Ticks), und an so vielen Stellen steht, wie er liegt – am schnellen Anfang dichter
USED, STOPS = 0.3, 10


def used() -> dict:
    """Der Schwung beim Benutzen. Löst man in Java eine Fähigkeit aus, holt der Arm aus wie zum Schlag; Bedrock schwingt ihn nur beim Schlagen und Abbauen.
    gear/lib.js (`wave`) spielt diese Bewegung deshalb auf dem Spieler ab: in eigener Sicht genau der Weg, den die Hand in Java nimmt (der ganze Arm samt
    allem, was er hält), von außen Arme und Rumpf wie dort."""
    before, rest, last = eye(np.eye(4)), bone(ARM["right"], *FIRST_ARM), np.array(FIRST_ARM[1], float)
    seen = lambda one, other: f"variable.is_first_person ? {number(one, 2)} : {number(other, 2)}"  # noqa: E731
    bones = {"rightArm": {"position": {}, "rotation": {}}, "leftArm": {"rotation": {}}, "body": {"rotation": {}}}
    for t in np.linspace(0, 1, STOPS + 1) ** 2:
        arm = as_bone(before @ whack(t) @ np.linalg.inv(whack(0.0)) @ np.linalg.inv(before) @ rest, ARM["right"])
        last = nearest_angles(arm["rotation"], last)
        outside, body, _ = java_third(t, False)
        at = f"{t * USED:.4f}"
        bones["rightArm"]["position"][at] = [seen(v, 0) for v in arm["position"] - FIRST_ARM[0]]
        bones["rightArm"]["rotation"][at] = [seen(*v) for v in zip(last - FIRST_ARM[1], outside)]
        bones["leftArm"]["rotation"][at] = [seen(0, body), 0, 0]
        bones["body"]["rotation"][at] = [0, seen(0, body), 0]
    return {"animation_length": USED, "bones": bones}


def calm(d: dict, when: str) -> None:
    """Solange `when` gilt (gespannt, zum Wurf erhoben), gilt eine andere Haltung: Dann kommt kein Schlag dazu."""
    for entry in d["scripts"]["animate"]:
        for key in entry.keys() & {"swing", "swing_outside"}:
            entry[key] += f" && !({when})"

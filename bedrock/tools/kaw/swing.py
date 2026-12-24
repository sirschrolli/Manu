"""Der Schlag: wie sich eine Waffe bewegt, während man zuschlägt.

Was Minecraft selbst zeichnet (ein gewöhnliches Schwert, in Bedrock wie in Java), holt in eigener Sicht aus und fährt schräg über das Bild. Was ein
Attachable zeichnet, hängt dagegen am rechten Arm, und der boxt: Er schlägt zu wie eine leere Faust und dreht sich dabei um die Schulter. Eine Waffe
kippte so mit der flachen Seite voran weg, statt zuzuschlagen. Deshalb sitzt über dem Knochen „item“ der Knochen „swing“: Er nimmt den Faustschlag
zurück und führt die Waffe stattdessen so, wie die Java-Mod es tut. Weil er vor der Haltung der einzelnen Waffe steht, reicht dafür je Schlagart eine
einzige Bewegung.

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


def first_bone(t: float, side="right", spear=(), charge=0.0) -> np.ndarray:
    """Wohin Bedrock den Punkt HOLD in eigener Sicht bringt, mitten im Schlag. `spear`: bei einem Speer (Merkmal minecraft:is_spear), wie weit er
    gehoben, gestoßen, zurückgezogen ist (thrust) – ihn stößt das Spiel statt zu schlagen. `charge`: 1 = eingelegt zum Anlauf."""
    item = np.array(FIRST_ITEM, float)
    if side == "left":          # der linke Arm bleibt, wie er ist
        return bone(ITEM["left"], item) @ move(*(ITEM["left"] - HOLD))
    to_item = move(*(ITEM["right"] - HOLD))
    if len(spear):
        up, out, back = spear
        shift, tilt = np.array(SPEAR_FIRST[0]) + (4 * (up - out), 3 * (back - up), 26 * (up - out)), np.array(SPEAR_FIRST[1]) + (0, 20 * (up - back + charge), 60 * (back - up - charge))
        return bone(ARM["right"], *FIRST_ARM) @ bone(ITEM["right"], item + shift, tilt) @ to_item
    shift, tilt = punch(t)
    return bone(ARM["right"], np.array(FIRST_ARM[0]) + shift, np.array(FIRST_ARM[1]) + tilt) @ bone(ITEM["right"], item) @ to_item


def third_turn(t: float) -> tuple:
    """F5: was der schlagende Arm an Drehung dazubekommt (heben, zur Seite)."""
    s = sin((1 - (1 - t) ** 4) * 180)
    return -30 * (1.2 * s + sin(t * 180)), 90 * s - 30 if s > 1e-9 else 0.0


def third_bones(t: float, spear=(), holds=("right",), charge=0.0) -> dict:
    """F5: Lagen von Rumpf und Armen und der beiden Hände (diese für den Punkt HOLD), mitten im Schlag oder (`charge`) im Anlauf."""
    body = bone(HOLD, rotation=(0, 10 * sin(360 * math.sqrt(t)), 0))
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
        out[side] = body @ bone(ARM[side], rotation=(x, y, 0))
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
#: So liest ein Attachable, wie weit der Schlag seines Trägers ist. „??“ gilt für alle, die es nicht verraten (nur Spieler geben den Wert frei): Ohne es
#: schriebe das Spiel in jedem Bild einen Fehler ins Protokoll
TIME = "(c.owning_entity->v.attack_time ?? 0.0)"
#: am Anfang jeder ersten Achse: daraus Sinus und Kosinus (Winkel 0 bis 180 Grad über die Wurzel der Zeit)
SETUP = f"variable.beat = math.sqrt({TIME}) * 180.0; variable.beat_sin = math.sin(variable.beat); variable.beat_cos = math.cos(variable.beat); return "


def counter(t: float, hand) -> np.ndarray:
    """Was „swing“ in eigener Sicht tun muss, damit die Waffe `hand` folgt (Zeit -> Lage der Hand vor dem Auge) statt der Faust."""
    before = eye(np.eye(4))
    return np.linalg.inv(first_bone(t)) @ before @ hand(t) @ np.linalg.inv(hand(0.0)) @ np.linalg.inv(before) @ first_bone(0.0)


def lean(t: float, forward) -> np.ndarray:
    """Dasselbe von außen: Der Arm hebt sich beim Schlag und nähme die Waffe mit nach hinten; stattdessen neigt sie sich um `forward` (Zeit -> Grad)
    nach vorn und bleibt dabei halb in Blickrichtung. Gedreht wird nur um die Hand."""
    lift, aside = third_turn(t)
    return np.linalg.inv(bone(HOLD, rotation=(ARM_HOLDS + lift, aside, 0))) @ bone(HOLD, rotation=(ARM_HOLDS + forward(t), aside / 2, 0))


def waves(lay, n=WAVES) -> dict:
    """Eine Lage im Lauf des Schlags (Zeit -> Matrix) als kurze Formeln für die Kanäle von „swing“."""
    times, last, values = np.linspace(0, 1, 401), np.zeros(3), []
    for t in times:
        channels = as_bone(lay(t))
        last = nearest_angles(channels["rotation"], last)
        values.append([*channels["position"], *last])
    x = np.sqrt(times) * math.pi
    base = np.column_stack([np.sin(x) * np.cos(x) ** k for k in range(n)])
    found = np.linalg.lstsq(base, np.array(values), rcond=None)[0]
    out = {}
    for channel, columns in (("position", found[:, :3]), ("rotation", found[:, 3:])):
        if np.abs(columns).max() < .05:
            continue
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


def pushing(t: float) -> np.ndarray:
    """Ein kleiner Ruck nach vorn: Bogen, Armbrust, Schild und Landkarte sind keine Hiebwaffen."""
    hit = sin(math.sqrt(t) * 180)
    return move(0.56 - 0.05 * hit, -0.52 + 0.03 * hit, -0.72 - 0.14 * hit) @ turn("x", -8 * hit)


def resting(t: float) -> np.ndarray:
    """Die Hand bleibt, wo sie ist (gespannter Bogen, erhobener Speer): Auch die Faust stört dann nicht."""
    return whack(0.0)


def chop(t: float) -> float:
    """Wie weit sich ein aufrecht gehaltener Stab von außen nach vorn neigt: Der Kopf schlägt zu, nicht das untere Ende."""
    return 85 * ease("sine", t / .22) * (1 - ease("sine", (t - .35) / .65)) - 25 * sin(min(t / .12, 1) * 180)


def level(t: float) -> float:
    """Dasselbe für einen Speer, der schräg nach oben zeigt: Er senkt sich und stößt waagerecht zu."""
    return 38 * ease("sine", t / .12) * (1 - ease("sine", (t - .4) / .6))


def steady(t: float) -> float:
    """Was schon waagerecht liegt (der Dreizack), bleibt es."""
    return 0.0


#: Schlagart -> was „swing“ dabei tut; mit eigenen Augen und von außen
FIRST = {"whack": whack, "stab": thrusting(70), "lunge": thrusting(10), "push": pushing, "still": resting}
THIRD = {"chop": chop, "level": level, "steady": steady}
#: Damit sticht man zu. (Echte Speere tragen das Merkmal minecraft:is_spear, für sie hebt und stößt das Spiel selbst.) Der Speer des Schöpfers zeigt
#: schon in Ruhe nach vorn
STABBING = {"javelin": ("stab", "level"), "frost_spear": ("stab", "level"), "storm_trident": ("stab", "steady"), "creator_scepter": ("lunge", "chop")}
#: Das trägt man von außen gesehen aufrecht, wie einen Wanderstab
UPRIGHT = {"shepherd_crook", "soul_scythe", "sea_witch_staff", "aetherit_staff"}


def kinds(name: str, art: str) -> tuple:
    """(Schlagart mit eigenen Augen, Schlagart von außen oder nichts)"""
    return STABBING.get(name) or ("push" if art in ("bow", "crossbow", "shield", "map") else "whack", "chop" if name in UPRIGHT else "")


#: wie weit ein Speer gerade gesenkt ist (0 bis 1): Das Spiel rechnet es für seine eigenen Speere aus und lässt es jedes Attachable lesen
LOWERED = "(c.owning_entity->v.fp_melee_spear_attack_attachable_rotation_z ?? 0.0)"
#: so weit schiebt es ihn von außen gesehen durch die Hand nach vorn (Bildpunkte), und so weit dreht es ihn im Anlauf um seine Achse (Grad)
SLID, ROLLED = (f"(c.owning_entity->v.tp_melee_spear_{part} ?? 0.0)" for part in ("attack_attachable_position_z", "use_attachable_rotation_z"))


def lowered(now: np.ndarray, hand: np.ndarray) -> dict:
    """Echte Speere hebt und stößt das Spiel; was ein Attachable selbst dazutun muss, ist das Senken der Spitze – so, dass sie wie in Java nach vorn
    zeigt. `now`: wo das Spiel die Hand dann hat, `hand`: wo sie sein soll."""
    before = eye(np.eye(4))
    return as_bone(np.linalg.inv(now) @ before @ hand @ np.linalg.inv(whack(0.0)) @ np.linalg.inv(before) @ first_bone(0.0, spear=(0, 0, 0)))


def thrusts() -> dict:
    """Der Stoß eines Speers in eigener Sicht. Bedrock holt dafür so weit aus, dass er hinter dem Auge verschwindet: Davon bleibt ein Drittel."""
    whole = lowered(first_bone(0.0, spear=(1, 1, 0)), stabbing(1, 1, 0))
    drawn = lowered(first_bone(0.0, spear=(1, 0, 0)), stabbing(1, 0, 0, near=0.35))["position"] - whole["position"]
    pulled = f"({LOWERED} * 0.025 + {SLID} * 0.1667)"          # gehoben, aber noch nicht gestoßen
    return {"position": [f"{LOWERED} * {number(v / 40, 3)} + {pulled} * ({number(w, 1)})" for v, w in zip(whole["position"], drawn)],
            "rotation": [f"{LOWERED} * {number(v / 40, 3)}" for v in whole["rotation"]]}


def animation(kind: str) -> tuple:
    """(Name, Bewegung) einer Schlagart."""
    if kind == "spear":
        moves = thrusts()
    elif kind == "couch":
        lay = lowered(first_bone(0.0, spear=(0, 0, 0), charge=1.0), couched())
        moves = {channel: [f"variable.couched * {number(v, 2)}" for v in lay[channel]] for channel in ("position", "rotation")}
    elif kind == "slide":
        moves = {"position": [0, 0, SLID], "rotation": [0, 0, f"-{ROLLED}"]}
    elif kind == "lance":          # man trägt sie steiler: Sie rutschte beim Stoß aus der Hand und zeigte in die Luft, also senkt sie sich stattdessen
        moves = {"rotation": [f"{SLID} * -7", 0, f"-{ROLLED}"]}
    else:
        moves = waves((lambda t: counter(t, FIRST[kind])) if kind in FIRST else (lambda t: lean(t, THIRD[kind])))
    return f"animation.kaw.swing.{kind}", {"loop": True, "bones": {"swing": moves}}


def play(d: dict, key: str, kind: str, when: str, animations: dict) -> None:
    """Eine Schlagart an ein Attachable hängen."""
    d["animations"][key], move = animation(kind)
    animations.setdefault(d["animations"][key], move)
    d["scripts"]["animate"].append({key: when})


def strike(d: dict, spots: dict, name: str, art: str, animations: dict) -> None:
    """Der Schlag mit eigenen Augen und, wo es nötig ist, von außen. `spots`: die Bedingungen der Lagen (equipment.SPOTS)."""
    if art == "spear" or name in STABS:
        play(d, "swing", "spear", f"{spots['first'][0]} && {LOWERED} != 0.0", animations)
        play(d, "swing_outside", "lance" if name == "knight_lance" else "slide", f"{spots['third'][0]} && q.owner_identifier == 'minecraft:player'", animations)
        return
    first, third = kinds(name, art)
    play(d, "swing", first, f"{spots['first'][0]} && {TIME} > 0.0", animations)
    if third:          # nur bei Spielern: Andere sagen nicht, wie weit ihr Schlag ist
        play(d, "swing_outside", third, f"{spots['third'][0]} && q.owner_identifier == 'minecraft:player' && {TIME} > 0.0", animations)


def charge(d: dict, spots: dict, kinetic: dict, animations: dict) -> None:
    """Speer und Lanze im Anlauf: eingelegt nach der Verzögerung aus minecraft:kinetic_weapon, bis der Schwung verbraucht ist."""
    delay = kinetic["delay_ticks"]
    end = delay + kinetic["damage_conditions"]["max_duration_ticks"]
    d["scripts"]["pre_animation"] = [
        "variable.held = q.main_hand_item_use_duration > 0.0 ? q.main_hand_item_max_duration - (q.main_hand_item_use_duration - q.frame_alpha + 1.0) : -1.0;",
        f"variable.couched = math.clamp(math.min(variable.held / {delay}.0, ({end}.0 - variable.held) / 5.0), 0.0, 1.0);"]
    play(d, "couched", "couch", f"{spots['first'][0]} && variable.couched > 0.0", animations)


def calm(d: dict, spots: dict, when: str, animations: dict) -> None:
    """Solange `when` gilt (gespannt, zum Wurf erhoben), bleibt die Waffe ruhig, auch wenn das Spiel gerade noch zuschlägt."""
    for entry in d["scripts"]["animate"]:
        for key in entry.keys() & {"swing", "swing_outside"}:
            entry[key] += f" && !({when})"
    play(d, "swing_busy", "still", f"{spots['first'][0]} && {TIME} > 0.0 && {when}", animations)

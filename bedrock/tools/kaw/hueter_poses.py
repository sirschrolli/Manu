"""Gesten von Hand für die Hüter und Mini-Bosse, die in Java keine eigenen haben (dort bewegen sie sich nur wie Zombie oder Gerippe).

Eine Geste ist eine Reihe von Haltungen: [(Tick, Haltung, Übergang), …]. Eine Haltung nennt nur, was sich ändert – Winkel in Grad, wie in Java:

    r, l      rechter, linker Arm (x: minus = nach vorn und hinauf, y: plus = beim rechten Arm nach außen, z: rechts plus / links minus = abgespreizt,
              solange er hängt – über den Kopf gehoben ist es umgekehrt)
    rf, lf    Unterarme (x), wo es sie gibt
    lean      Oberkörper nach vorn, twist: um die Hochachse (plus = rechte Schulter zurück), roll: zur Seite
    head      Kopf (x, y, z)
    low       so viele Bildpunkte in die Knie (Ausfallschritt), hop: vom Boden, step: nach vorn
    tilt      so weit neigt sich der Stab, den er sonst aufrecht hält
    sonst     der Name eines Knochens und seine Drehung („jaw“, „tail“, „right_shin“)

Übergang: "ease" (weich, Vorgabe), "in" (beschleunigt: ein Schlag), "out" (bremst). Body macht daraus Bewegungen für die Knochen eines Wesens."""
import math

from .rig import rnd

FEET = 24          # Höhe des Drehpunkts der Wurzel (alle umgewandelten Modelle)
SMOOTH = {"ease": lambda f: f * f * (3 - 2 * f), "in": lambda f: f * f * f, "out": lambda f: 1 - (1 - f) ** 3, "line": lambda f: f}
VALUES = {"r": 3, "l": 3, "head": 3, "rf": 1, "lf": 1, "lean": 1, "twist": 1, "roll": 1, "low": 1, "hop": 1, "step": 1, "tilt": 1, "rl": 3, "ll": 3}


class Body:
    """Welche Knochen sich wie bewegen. `spine`: Knochen, die den Oberkörper samt Armen und Kopf tragen, mit ihrem Anteil – ohne ihn neigt sich das ganze Wesen."""

    def __init__(self, spine=None, fore=(None, None), arms=("rightArm", "leftArm"), legs=("rightLeg", "leftLeg"), head="head", width=5, leg=12, still=False, rest=None, upright=None):
        self.spine, self.fore, self.arms, self.legs, self.head, self.width, self.leg, self.still = spine, fore, arms, legs, head, width, leg, still
        self.rest = rest or ((0, 0, 0), (0, 0, 0))     # so hält er die Arme von sich aus: Die Winkel der Gesten gelten trotzdem ab „hängt gerade herab“
        self.upright = upright                         # der Stab in der rechten Hand bleibt senkrecht

    def bones(self, pose) -> dict:
        """Haltung -> { Knochen: (Drehung, Versatz) }."""
        get = lambda k: pose.get(k, 0 if VALUES.get(k, 3) == 1 else (0, 0, 0))
        out = {}

        def add(bone, rotation=(0, 0, 0), position=(0, 0, 0)):
            if not bone:
                return
            r, p = out.get(bone, ((0, 0, 0), (0, 0, 0)))
            out[bone] = (tuple(a + b for a, b in zip(r, rotation)), tuple(a + b for a, b in zip(p, position)))

        lean, twist, roll, low = get("lean"), get("twist"), get("roll"), get("low")
        if self.spine:
            for bone, share in self.spine:
                add(bone, (lean * share, twist * share, roll * share))
        else:
            # ganze Gestalt um die Füße neigen, die Beine bleiben senkrecht unter der Hüfte
            a = math.radians(lean)
            add("root", (lean, 0, roll), (0, -FEET * (1 - math.cos(a)), -(FEET - self.leg) * math.sin(a)))
            for leg in self.legs:
                add(leg, (-lean, 0, 0))
            t = math.radians(twist)
            add("body", (0, twist, 0))
            for arm, side in zip(self.arms, (1, -1)):
                add(arm, (0, twist, 0), (0, 0, side * math.sin(t) * self.width))
        add(self.arms[0], get("r"))
        add(self.arms[1], get("l"))
        add(self.fore[0], (get("rf"), 0, 0))
        add(self.fore[1], (get("lf"), 0, 0))
        add(self.head, get("head"))
        if low and not self.still:
            a = math.degrees(math.acos(max(0.2, 1 - low / self.leg)))
            add(self.legs[0], (a * 0.9, 0, 0))
            add(self.legs[1], (-a * 0.9, 0, 0))
        add(self.legs[0], get("rl"))
        add(self.legs[1], get("ll"))
        add("root", (0, 0, 0), (0, get("hop") - low, -get("step")))
        if self.upright:
            r = get("r")
            add(self.upright, (get("tilt") - r[0] - get("rf"), 0, -r[2]))
        for bone, turn in pose.items():
            if bone not in VALUES:
                add(bone, turn)
        return out

    def clip(self, keys) -> dict:
        """Reihe von Haltungen -> { Knochen: { rotation, position } } mit Schlüsselbildern; Punkte auf gerader Strecke fallen weg."""
        keys = [(t, {k: tuple(a - b for a, b in zip(v, self.rest[k == "l"])) if k in ("r", "l") else v for k, v in pose.items()}, how) for t, pose, how in keys]
        frames = []
        for (t0, a, _), (t1, b, how) in zip(keys, keys[1:]):
            for t in range(t0, t1):
                f = SMOOTH[how]((t - t0) / (t1 - t0))
                frames.append((t, self.bones(self.between(a, b, f))))
        frames.append((keys[-1][0], self.bones(keys[-1][1])))
        out = {}
        for bone in sorted({b for _, f in frames for b in f}):
            for kind, channel in ((0, "rotation"), (1, "position")):
                line = [(t, f.get(bone, ((0, 0, 0), (0, 0, 0)))[kind]) for t, f in frames]
                if any(any(abs(v) > 0.01 for v in p) for _, p in line):
                    out.setdefault(bone, {})[channel] = {f"{rnd(t / 20, 2)}": [rnd(v, 1 if kind == 0 else 2) for v in p] for t, p in thin(line, 0.5 if kind == 0 else 0.04)}
        return out

    @staticmethod
    def between(a, b, f):
        out = {}
        for k in {*a, *b}:
            n = VALUES.get(k, 3)
            x, y = a.get(k, 0 if n == 1 else (0, 0, 0)), b.get(k, 0 if n == 1 else (0, 0, 0))
            out[k] = x + (y - x) * f if n == 1 else tuple(p + (q - p) * f for p, q in zip(x, y))
        return out


def thin(line, slack):
    """Lässt Punkte weg, die (fast) auf der Strecke zwischen ihren Nachbarn liegen."""
    keep = [line[0]]
    i = 0
    while i < len(line) - 1:
        j = len(line) - 1
        while j > i + 1:
            (t0, a), (t1, b) = line[i], line[j]
            if all(all(abs(p[k] - (a[k] + (b[k] - a[k]) * (t - t0) / (t1 - t0))) <= slack for k in range(3)) for t, p in line[i + 1:j]):
                break
            j -= 1
        keep.append(line[j])
        i = j
    return keep


# ---------------------------------------------------------------------------------------------------------------- Bausteine: Treffer in Tick `hit`, Dauer `n`
def keys(*steps):
    return [(int(t), pose, how[0] if how else "ease") for t, pose, *how in steps]


def hieb(hit=5, n=14, **more):
    """Hieb von oben rechts nach unten links."""
    up = {"r": (-165, 12, -14), "l": (18, 0, -10), "rf": -40, "twist": 24, "lean": -5, **more}
    down = {"r": (-30, -34, 0), "l": (26, 0, -16), "rf": -8, "twist": -26, "lean": 14, "low": 1.4, "step": 1.5}
    return keys((0, {}), (hit - 2, up, "out"), (hit, down, "in"), (hit + 3, down), (n, {}))


def wucht(hit, n, deep=1.0):
    """Beide Arme hoch, dann mit aller Kraft auf den Boden."""
    up = {"r": (-172, 0, -16), "l": (-172, 0, 16), "rf": -30, "lf": -30, "lean": -11, "head": (-14, 0, 0), "hop": 0.6}
    down = {"r": (-42, -14, 0), "l": (-42, 14, 0), "rf": -14, "lf": -14, "lean": 30 * deep, "head": (6, 0, 0), "low": 3 * deep, "step": 1}
    return keys((0, {}), (hit * 0.5, up, "out"), (hit - 3, {**up, "lean": -14}), (hit, down, "in"), (hit + 5, down), (n, {}))


def stoss(hit, n):
    """Die Waffe (oder die Faust) fährt in den Boden und bleibt dort, bis der Riss läuft."""
    up = {"r": (-168, 0, -10), "l": (-60, 24, -8), "rf": -34, "lf": -40, "lean": -8, "twist": 16}
    down = {"r": (-62, -16, 0), "l": (-34, 10, -8), "rf": -10, "lf": -20, "lean": 28, "twist": -8, "low": 3, "head": (-16, 0, 0), "step": 1.5}
    return keys((0, {}), (hit * 0.55, up, "out"), (hit - 3, up), (hit, down, "in"), (n - 6, down), (n, {}))


def ruf(hit, n):
    """Beide Arme weit zur Seite und hinauf: etwas erhebt sich."""
    side = {"r": (-24, 0, 62), "l": (-24, 0, -62), "rf": -24, "lf": -24, "lean": 7, "head": (12, 0, 0), "low": 1}
    up = {"r": (-156, 0, -34), "l": (-156, 0, 34), "rf": -12, "lf": -12, "lean": -11, "head": (-30, 0, 0)}
    return keys((0, {}), (hit * 0.4, side), (hit, up), (hit + 3, {**up, "lean": -14}), (n, {}))


def sog(hit, n):
    """Er greift weit nach vorn und zieht, dreimal, dann stößt er alles fort."""
    wide = {"r": (-86, 28, 0), "l": (-86, -28, 0), "lean": 14, "step": 1, "rf": -6, "lf": -6}
    near = {"r": (-54, -30, 6), "l": (-54, 30, -6), "lean": -7, "rf": -76, "lf": -76, "head": (6, 0, 0)}
    out = {"r": (-70, 60, 24), "l": (-70, -60, -24), "lean": 12, "head": (-18, 0, 0), "low": 1.6}
    third = hit / 3
    return keys((0, {}), (third * 0.5, wide, "out"), (third, near), (third * 1.5, wide), (third * 2, near), (third * 2.5, wide), (hit - 1, near), (hit + 2, out, "out"), (hit + 5, out), (n, {}))


def zauber(hit, n, jerks=0, every=4):
    """Die rechte Hand hebt sich, dann weist sie nach vorn; bei jedem weiteren Einschlag (jerks) zuckt sie."""
    up = {"r": (-164, 6, -14), "l": (-26, 0, -30), "rf": -20, "lf": -40, "lean": -8, "twist": 14, "head": (-16, 0, 0)}
    out = {"r": (-92, -10, 0), "l": (14, 0, -26), "rf": -4, "lf": -14, "lean": 12, "twist": -18, "low": 1, "step": 1}
    steps = [(0, {}), (hit * 0.5, up, "out"), (hit - 3, {**up, "lean": -10}), (hit, out, "in")]
    for i in range(1, jerks):
        steps += [(hit + i * every - 2, {**out, "r": (-118, -10, 0)}), (hit + i * every, out, "in")]
    return keys(*steps, (min(n - 5, hit + max(1, jerks) * every), out), (n, {}))


def fessel(hit, n):
    """Die linke Hand streckt sich nach dem Ziel und schließt sich um es."""
    out = {"l": (-94, -8, 0), "r": (16, 0, 22), "lf": -4, "twist": 22, "lean": 10, "step": 1}
    clench = {"l": (-128, 16, 0), "r": (-30, 0, 26), "lf": -58, "twist": 4, "lean": -8, "head": (-8, 0, 0)}
    return keys((0, {}), (hit * 0.45, out, "out"), (hit - 3, {**out, "lean": 13}), (hit, clench, "in"), (n - 3, clench), (n, {}))


def schwinden(gone=10, hit=17, n=23):
    """Er zieht sich in sich zusammen und vergeht; hinter dem Ziel holt er aus und schlägt zu."""
    fold = {"r": (-62, -48, 0), "l": (-62, 48, 0), "rf": -50, "lf": -50, "lean": 22, "head": (18, 0, 0), "low": 3.4}
    up = {"r": (-168, 12, -14), "l": (10, 0, -14), "rf": -30, "twist": 26, "lean": -8}
    down = {"r": (-28, -34, 0), "l": (28, 0, -18), "twist": -28, "lean": 18, "low": 2, "step": 2}
    return keys((0, {}), (gone - 1, fold), (gone, fold), (hit - 3, up, "out"), (hit, down, "in"), (hit + 3, down), (n, {}))


def bruellen(n=30, shake=5):
    """Tief Luft holen, dann vorgebeugt brüllen, dass der Kopf zittert."""
    back = {"r": (22, 0, 30), "l": (22, 0, -30), "rf": -34, "lf": -34, "lean": -16, "head": (-24, 0, 0)}
    out = {"r": (12, 0, 58), "l": (12, 0, -58), "rf": -46, "lf": -46, "lean": 20, "head": (-26, 0, 0), "low": 2}
    start = int(n * 0.32)
    steps = [(0, {}), (start, back), (start + 4, out, "out")]
    for i in range(shake):
        at = start + 4 + (i + 1) * (n * 0.45) / shake
        steps.append((at, {**out, "head": (-26 + (5 if i % 2 else -5), 7 if i % 2 else -7, 0)}, "line"))
    return keys(*steps, (n, {}))


def wurf(lift, n):
    """Er hebt etwas Schweres über den Kopf (bis Tick `lift`) und schleudert es."""
    grab = {"r": (-34, -14, 0), "l": (-34, 14, 0), "rf": -20, "lf": -20, "lean": 40, "low": 3.5, "head": (-10, 0, 0)}
    up = {"r": (-174, 0, -4), "l": (-174, 0, 4), "rf": -26, "lf": -26, "lean": -16, "head": (-8, 0, 0)}
    away = {"r": (-58, -8, 0), "l": (-58, 8, 0), "rf": -4, "lf": -4, "lean": 28, "low": 2, "step": 3}
    return keys((0, {}), (lift * 0.35, grab, "out"), (lift * 0.75, up), (lift - 2, {**up, "lean": -20}), (lift + 1, away, "in"), (lift + 5, away), (n, {}))


def wirbel(ein, dauer, n):
    """Arme (und Waffe) waagerecht gestreckt; drehen lässt ihn das Script."""
    wind = {"r": (-20, 40, 40), "l": (-20, -20, -20), "twist": 34, "lean": 6, "low": 2}
    wide = {"r": (-8, 0, 88), "l": (-8, 0, -88), "lean": 10, "low": 2.4, "rf": -6, "lf": -6, "head": (4, 0, 0)}
    return keys((0, {}), (ein - 3, wind, "out"), (ein, wide, "in"), (ein + dauer, wide), (n, {}))


def griff(catch, hold, n):
    """Die linke Hand packt zu (Tick `catch`), hebt hoch und drückt, dann schleudert sie fort."""
    reach = {"l": (-70, -24, 0), "r": (20, 0, 14), "lf": -6, "lean": 26, "twist": 24, "low": 2.5, "step": 2}
    held = {"l": (-104, 6, 0), "r": (10, 0, 14), "lf": -34, "lean": -6, "twist": 6, "head": (-6, 0, 0)}
    up = {"l": (-168, 0, 10), "r": (14, 0, 16), "lf": -30, "lean": -14, "twist": 14}
    away = {"l": (-50, 14, 0), "r": (24, 0, 18), "lf": -4, "lean": 26, "twist": -16, "step": 2}
    end = catch + hold
    steps = [(0, {}), (catch, reach, "in"), (catch + 6, held)]
    for at in range(catch + 14, end - 10, 8):
        steps += [(at, {**held, "lf": -48, "lean": -2}), (at + 4, held)]
    return keys(*steps, (end - 4, up), (end, away, "in"), (min(n - 4, end + 4), away), (n, {}))


def stab(hit, n, holds=0):
    """Den Stab hoch in die Luft gestoßen, die freie Hand dazu."""
    up = {"r": (-150, 0, -8), "l": (-120, 0, 26), "rf": -10, "lf": -24, "lean": -10, "head": (-24, 0, 0)}
    low = {"r": (-20, 0, 6), "l": (-40, 20, -6), "rf": -30, "lf": -40, "lean": 14, "low": 1}
    return keys((0, {}), (hit * 0.4, low), (hit, up, "out"), (hit + holds + 3, {**up, "lean": -13}), (n, {}))


def fall_over(n=24, width=5) -> dict:
    """Tod: Er kippt zur Seite, wie es alle Wesen tun – nur dass er danach nicht im Boden steckt. Gilt für die Wurzel jedes Modells."""
    rotation, position = {}, {}
    for t in range(0, n + 1, 2):
        f = SMOOTH["in"](min(1, t / (n * 0.7))) if t < n * 0.7 else 1
        bounce = 3 * math.sin((t - n * 0.7) / (n * 0.3) * math.pi) if t > n * 0.7 else 0
        a = math.radians(90 * f - bounce)
        rotation[f"{rnd(t / 20, 2)}"] = [0, 0, rnd(math.degrees(a), 1)]
        position[f"{rnd(t / 20, 2)}"] = [rnd(FEET * math.sin(a), 2), rnd(-FEET * (1 - math.cos(a)) + width * math.sin(a), 2), 0]
    return {"root": {"rotation": rotation, "position": position}}


# ---------------------------------------------------------------------------------------------------------------- Minotaurus (Haltungen wie in MinotaurRenderer)
def scharren(aim=26, far=60):
    """Der Huf scharrt, der Kopf senkt sich – dann stürmt er vornüber, die Hörner voran."""
    low = {"lean": 24, "head": (26, 0, 0), "l": (20, 0, 0), "r": (17, 0, 0), "tail": (-29, 0, 0)}
    run = {"lean": 43, "head": (11, 0, 0), "l": (52, 0, -14), "r": (40, 0, 14), "tail": (-52, 0, 0)}
    steps = [(0, {}), (5, low)]
    for i, t in enumerate(range(8, aim - 3, 4)):
        steps.append((t, {**low, "rl": (-37 if i % 2 == 0 else 20, 0, 0), "right_shin": (6 if i % 2 == 0 else 28, 0, 0)}))
    return keys(*steps, (aim, run, "in"), (aim + far, run))


def benommen(n=60):
    steps = [(0, {})]
    for i, t in enumerate(range(6, n - 5, 6)):
        side = 1 if i % 2 else -1
        steps.append((t, {"roll": 7 * side, "lean": 10, "head": (20, 20 * side, 0), "l": (-9, 0, 0), "r": (-6, 0, 0), "labrys": (-40, 0, 0)}))
    return keys(*steps, (n, {}))


def axtwirbel(ein=12, dauer=40, n=60):
    up = {"r": (-158, 0, 14), "l": (-143, 0, -14), "labrys": (0, 0, 69), "lean": -7, "head": (-14, 0, 0)}
    wide = {"r": (-11, 0, 77), "l": (-11, 0, -77), "labrys": (52, 0, 0), "lean": 6, "low": 1.5}
    return keys((0, {}), (ein - 4, up, "out"), (ein, wide, "in"), (ein + dauer, wide), (n, {}))


def huf(hit=20, n=32):
    rear = {"rl": (-77, 0, 0), "right_shin": (32, 0, 0), "lean": -11, "l": (-80, 0, -17), "r": (-69, 0, 17), "head": (-17, 0, 0)}
    down = {"lean": 18, "l": (-17, 0, 0), "r": (-11, 0, 0), "rl": (-9, 0, 0), "low": 1.5}
    return keys((0, {}), (hit * 0.55, rear, "out"), (hit - 3, {**rear, "lean": -14}), (hit, down, "in"), (hit + 5, down), (n, {}))


def nacken(n=30, arm=52):
    """Kopf in den Nacken, die Arme weit: das Gebrüll von Minotaurus und Troll."""
    out = {"head": (-43, 0, 0), "r": (-20, 0, arm), "l": (-20, 0, -arm), "lean": -10}
    steps = [(0, {}), (3, {"head": (14, 0, 0), "lean": 8}), (9, out, "out")]
    for i, t in enumerate(range(12, n - 6, 3)):
        steps.append((t, {**out, "head": (-43 + (4 if i % 2 else -4), 6 if i % 2 else -6, 0)}, "line"))
    return keys(*steps, (n, {}))


# ---------------------------------------------------------------------------------------------------------------- Troll-Vater
def brocken(lift=22, n=34):
    """Mit beiden Händen in den Boden gegriffen, der Brocken über den Kopf gestemmt und geworfen."""
    grab = {"r": (-40, -10, 0), "l": (-40, 10, 0), "lean": 34, "head": (-8, 0, 0), "low": 2}
    up = {"r": (-166, 0, -12), "l": (-166, 0, 12), "lean": -7, "head": (-14, 0, 0)}
    away = {"r": (-63, 0, 0), "l": (-63, 0, 0), "lean": 20, "step": 2}
    return keys((0, {}), (lift * 0.32, grab, "out"), (lift * 0.7, up), (lift - 2, {**up, "lean": -12}), (lift + 1, away, "in"), (lift + 5, away), (n, {}))


# ---------------------------------------------------------------------------------------------------------------- Zyklop (Haltungen wie in CyclopsRenderer)
def findling(lift=24, n=36):
    grab = {"l": (-40, 6, 0), "lf": -10, "lean": 30, "low": 3, "twist": -10}
    up = {"l": (-172, 0, 6), "lf": -5, "lean": -9, "head": (-6, 0, 0)}
    away = {"l": (-66, 11, 6), "lf": -11, "lean": 14, "twist": -13, "step": 2}
    return keys((0, {}), (lift * 0.35, grab, "out"), (lift * 0.7, up), (lift - 2, {**up, "lean": -13}), (lift + 1, away, "in"), (lift + 5, away), (n, {}))


def keule(hit=20, n=40):
    """Die Keule weit über den Kopf und mit aller Kraft herab."""
    up = {"r": (-169, 20, -60), "rf": -11, "l": (-52, 0, -14), "lf": -23, "lean": -16, "head": (-7, 0, 0), "jaw": (14, 0, 0)}
    down = {"r": (-31, 7, -6), "rf": 9, "lean": 29, "head": (-11, 0, 0), "low": 2.5, "step": 2}
    return keys((0, {}), (hit * 0.6, up, "out"), (hit - 3, {**up, "lean": -19}), (hit, down, "in"), (hit + 8, down), (n, {}))


def packen(catch=10, hold=56, n=74):
    """Die Linke greift, hebt die Beute vor das Auge, drückt – und schleudert sie fort."""
    reach = {"l": (-86, 14, 3), "lf": -9, "lean": 12, "step": 1}
    look = {"l": (-95, 22, 0), "lf": -7, "head": (3, 5, 0), "jaw": (7, 0, 0)}
    steps = [(0, {}), (catch, reach, "in"), (catch + 8, look)]
    for t in (catch + 18, catch + 36):
        steps += [(t, {**look, "lf": -26, "jaw": (14, 0, 0)}, "in"), (t + 5, look)]
    end = catch + hold
    return keys(*steps, (end - 5, {"l": (-172, 0, 6), "lean": -13, "twist": 12}), (end, {"l": (-52, 10, 6), "lean": 20, "twist": -20, "step": 2}, "in"), (n - 4, {"l": (-40, 8, 4), "lean": 12}), (n, {}))


def keulenhieb(hit=8, n=17):
    up = {"r": (-155, 14, -29), "twist": 14, "lean": -4}
    down = {"r": (-46, 9, -17), "rf": -11, "twist": -20, "lean": 12, "step": 1}
    return keys((0, {}), (hit - 3, up, "out"), (hit, down, "in"), (hit + 3, down), (n, {}))


def hammer(hit=22, n=40):
    up = {"r": (-149, 17, -23), "l": (-160, 0, 17), "lf": -17, "head": (-17, 0, 0), "jaw": (23, 0, 0), "lean": -12}
    down = {"r": (-31, 7, -6), "rf": 9, "l": (-40, 0, 6), "lf": -11, "lean": 29, "head": (-11, 0, 0), "low": 3}
    return keys((0, {}), (hit * 0.5, up, "out"), (hit - 3, {**up, "lean": -15}), (hit, down, "in"), (hit + 7, down), (n, {}))


# ---------------------------------------------------------------------------------------------------------------- Nekromant (Haltungen wie in NecromancerRenderer)
def erheben(hit=24, last=20, n=52):
    up = {"r": (-140, 0, 17), "rf": -9, "l": (-157, 0, 26), "lf": -6, "head": (-26, 0, 0), "lean": -7, "cape": (9, 0, 0)}
    low = {"r": (-20, 0, 0), "l": (-54, 0, 3), "lf": -12, "lean": 16, "head": (9, 0, 0)}
    return keys((0, {}), (hit * 0.4, low), (hit, up, "out"), (hit + last, {**up, "lean": -10}), (n, {}))


def bolzen(shots=(12, 18, 24), n=32):
    out = {"l": (-89, 0, 6), "r": (-43, 0, 0), "twist": -13, "tilt": -20}
    steps = [(0, {}), (shots[0] - 3, {**out, "l": (-60, 0, 10), "lf": -50, "twist": 4}, "out")]
    for t in shots:
        steps += [(t, out, "in"), (t + 3, {**out, "l": (-72, 0, 8), "lf": -34})]
    return keys(*steps[:-1], (n - 4, out), (n, {}))


def klaue(hit=18, n=30):
    down = {"lean": 16, "head": (9, 0, 0), "l": (-54, 0, 3), "lf": -12, "r": (-20, 0, 0)}
    up = {"lean": -6, "head": (-10, 0, 0), "l": (-124, 0, 6), "lf": -40, "r": (-26, 0, 0)}
    return keys((0, {}), (hit * 0.4, down, "out"), (hit - 2, down), (hit, up, "in"), (hit + 5, up), (n, {}))


def umhang(n=16):
    fold = {"l": (-63, 0, 54), "lf": -34, "r": (-46, 0, -17), "lean": 9, "head": (20, 0, 0), "cape": (31, 0, 0)}
    return keys((0, {}), (6, fold), (n - 5, fold), (n, {}))


def ernte(hit=30, n=48):
    float_ = {"r": (-17, 0, 72), "l": (-17, 0, -72), "head": (-23, 0, 0), "cape": (17, 0, 0), "hop": 6, "lean": -4}
    steps = [(0, {}), (10, float_, "out")]
    for i, t in enumerate(range(14, hit + 9, 4)):
        steps.append((t, {**float_, "hop": 6.8 if i % 2 else 5.4, "cape": (24 if i % 2 else 12, 0, 0)}))
    return keys(*steps, (n, {}))


# ---------------------------------------------------------------------------------------------------------------- Runenwächter (Haltungen wie in RuneWardenRenderer)
def golem(hit=4, n=14):
    """Beide Arme reißen hoch und werfen ihn in die Luft."""
    low = {"r": (14, 0, 0), "l": (14, 0, 0), "lean": 8}
    up = {"r": (-128, 0, 0), "l": (-128, 0, 0), "lean": -5}
    return keys((0, {}), (hit - 2, low), (hit, up, "in"), (hit + 3, up), (n, {}))


def pranken(hit=18, n=30):
    up = {"r": (-169, 0, 0), "l": (-169, 0, 0), "head": (-17, 0, 0), "lean": -6}
    down = {"r": (-43, 0, 0), "l": (-43, 0, 0), "head": (26, 0, 0), "lean": 16}
    return keys((0, {}), (hit * 0.55, up, "out"), (hit - 3, up), (hit, down, "in"), (hit + 6, down), (n, {}))


def blick(n=62):
    gaze = {"r": (20, 0, 13), "l": (20, 0, -13), "head": (4, 0, 0), "lean": 5}
    return keys((0, {}), (8, gaze, "out"), (n - 8, gaze), (n, {}))


def ritzen(n=40):
    """Er zeichnet mit der Rechten in die Luft."""
    base = {"r": (-100, 0, 0), "l": (-20, 0, 0)}
    steps = [(0, {}), (6, base, "out")]
    for t, y, x in ((10, -22, -118), (14, 20, -118), (18, 20, -84), (22, -22, -84), (26, 0, -100)):
        steps.append((t, {**base, "r": (x, y, 0)}))
    return keys(*steps, (n, {}))


def panzer(n=90):
    hug = {"r": (-74, -34, 0), "l": (-74, 34, 0), "head": (11, 0, 0), "lean": 4}
    burst = {"r": (-60, 40, 30), "l": (-60, -40, -30), "head": (-14, 0, 0), "lean": -6}
    return keys((0, {}), (8, hug, "out"), (n - 12, hug), (n - 9, burst, "out"), (n - 5, burst), (n, {}))


# ---------------------------------------------------------------------------------------------------------------- Gruftkönig
def bogen(hit=14, n=28):
    """Das Schwert weit ausgeholt und waagerecht durchgezogen."""
    back = {"r": (-84, 78, 0), "l": (-50, 0, -10), "twist": 38, "lean": 4, "low": 1}
    through = {"r": (-84, -62, 0), "l": (10, 0, -30), "twist": -36, "lean": 12, "low": 2, "step": 2}
    return keys((0, {}), (hit * 0.6, back, "out"), (hit - 2, back), (hit + 1, through, "in"), (hit + 5, through), (n, {}))


# ---------------------------------------------------------------------------------------------------------------- Wer was kann
MAN = Body()
#: Körper, deren Oberkörper Arme und Kopf trägt
SCHOLAR = Body(spine=[("body", 1)], legs=(None, None), still=True, rest=((-35, 0, -19), (-35, 0, 19)))
WIGHT = Body(spine=[("body", 1)], fore=("right_forearm", "left_forearm"), leg=15)
HOLLOW = Body(spine=[("body", 0.35), ("belly", 0.35), ("chest", 0.3)], fore=("right_forearm", "left_forearm"), leg=17)
BULL = Body(spine=[("body", 1)], fore=("right_forearm", "left_forearm"), leg=14)
TROLL = Body(spine=[("body", 1)], leg=9)
GIANT = Body(spine=[("body", 1)], fore=("right_forearm", "left_forearm"), leg=17)
GOLEM = Body(leg=16, width=11)
CASTER = Body(spine=[("body", 1)], fore=("right_forearm", "left_forearm"), legs=(None, None), still=True, upright="staff")
#: Wach strecken die Gerippe ihre Arme nach vorn wie in Java (Haltung „aggressive“, mini.js)
ROUSED = Body(rest=((-90, -6, 0), (-90, 6, 0)))

#: Wesen -> (Körper, { Geste: Haltungen }). Die Ticks sind die der Künste (boss/hueter/*.js): Riss 14, Kreise 18 bis 26, Sprung 10 + 7.
GESTURES = {
    "gorrak": (MAN, {"hieb": hieb(), "ruf": bruellen(26), "chain": sog(18, 30), "stomp": wucht(18, 28), "prisoners": ruf(26, 34), "brand": stoss(14, 34)}),
    "chain_lord": (ROUSED, {"hieb": hieb(), "ruf": bruellen(26), "whip": stoss(14, 32), "shackle": fessel(18, 26), "quake": wucht(18, 28), "drag": sog(18, 30)}),
    "ghost_captain": (Body(rest=((-120, -6, 0), (-120, 6, 0))), {"hieb": hieb(), "ruf": ruf(16, 26), "cannonade": zauber(24, 48, 4), "board": schwinden(), "crew": ruf(26, 34), "maelstrom": sog(20, 32)}),
    "chorus_warden": (Body(leg=30, width=5), {"hieb": hieb(), "ruf": bruellen(26), "phase": schwinden(), "hedge": stoss(14, 34), "blossoms": zauber(22, 46, 4), "vermin": ruf(24, 32)}),
    "shadow_archivist": (SCHOLAR, {"hieb": hieb(), "ruf": ruf(16, 26), "pages": zauber(22, 50, 5), "shackle": fessel(18, 26), "whirl": wucht(18, 28, 0.6), "readers": ruf(26, 34)}),
    "void_keeper": (HOLLOW, {"hieb": hieb(), "ruf": ruf(16, 26), "rift": schwinden(), "beacon": stoss(14, 34), "flash": wucht(18, 28, 0.7), "echoes": ruf(22, 30)}),
    "thorn_queen": (WIGHT, {"ruf": bruellen(26), "vines": stoss(14, 34), "roses": zauber(26, 46, 3), "bramble": fessel(18, 26), "court": ruf(26, 34)}),
    "crypt_king": (ROUSED, {"hieb": hieb(), "ruf": ruf(16, 26), "raise": ruf(28, 38), "cleave": bogen(14, 28), "chill": wucht(20, 32), "bones": stoss(14, 36)}),
    "rune_warden": (GOLEM, {"hieb": golem(), "ruf": pranken(16, 26), "slam": pranken(18, 30), "beam": blick(64), "mines": ritzen(40), "ward": panzer(92)}),
    "minotaur": (BULL, {"ruf": nacken(30), "charge": scharren(), "stun": benommen(60), "whirl": axtwirbel(), "stomp": huf(), "roar": nacken(30)}),
    "troll_father": (TROLL, {"ruf": nacken(30, 54), "boulder": brocken(), "stomp": wucht(18, 30), "roar": nacken(36, 54), "spin": wirbel(10, 50, 66)}),
    "cyclops": (GIANT, {"hieb": keulenhieb(), "ruf": hammer(20, 34), "boulder": findling(), "smash": keule(), "grab": packen(), "rockfall": hammer(22, 40)}),
    "necromancer": (CASTER, {"ruf": erheben(16, 6, 28), "raise": erheben(), "bolt": bolzen(), "grasp": klaue(), "blink": umhang(), "harvest": ernte()}),
}

#: Haltungen, die beim Umwandeln fehlen: Wesen -> { Name: Knochen }. Mit „look“ folgt der Kopf dem Blick (nur, wo es das Modell nicht von selbst tut).
#: Statt Knochen auch („clip“, Geste, Sekunde): ein festgehaltenes Bild daraus, oder („ganz“, Knochen): Winkel ab „hängt gerade“, nicht ab der Ruhehaltung.
STANCES = {
    # (die Arme lässt er dort, wo sie auf dem Thron lagen: „aggressive“ ist von da aus aufgezeichnet und streckt sie nach vorn)
    "crypt_king": {"awake": {"rightLeg": {"rotation": [81, -18, -4.5]}, "leftLeg": {"rotation": [81, 18, 4.5]}}},
    "rune_warden": {"awake": {"head": "look"}},
    "minotaur": {"awake": {"head": "look"}}, "necromancer": {"awake": {"head": "look"}},
    # die Hüter im Schlaf: der Steinhüter zusammengesunken, Kuno mit erhobener Lanze, der Stundenwächter mitten in der Bewegung erstarrt …
    "stone_keeper": {"dormant": ("clip", "attack_1", 1.0)}, "robber_knight": {"dormant": ("clip", "attack_1", 1.0)}, "hour_warden": {"dormant": ("clip", "attack_2", 0.1)},
    # … Meerhexe und Seelenhirte in Trance über ihrem Stab
    "sea_witch": {"dormant": ("ganz", {"head": [25.8, 0, 0], "leftArm": [-71.6, -43, 8.6], "rightArm": [-54.4, 25.8, 0], "staff": [54.4, 0, 0]})},
    "soul_shepherd": {"dormant": {"head": {"rotation": [31.5, 0, 0]}, "chest": {"rotation": [8, 0, 0]}, "body": {"rotation": [2.3, 0, 0]}, "leftArm": {"rotation": [10.3, 0, 4.6]},
                                  "rightArm": {"rotation": [5.7, 0, 0]}, "jaw": {"rotation": [-14.3, 0, 0]}}},
    # geblendet: die Linke auf dem Auge, mit der Rechten schwingt er die Keule ins Leere
    "cyclops": {"sit": {"head": "look"}, "blind": {
        "leftArm": {"rotation": [-110, 30, -18]}, "left_forearm": {"rotation": [-58, 0, 0]}, "right_forearm": {"rotation": [-17, 0, 0]},
        "rightArm": {"rotation": ["-57 + 34 * math.sin(query.life_time * 286)", "29 + 17 * math.sin(query.life_time * 195)", -34]}}},
}

#: Wer beim Tod zur Seite fällt, und wie dick er dabei liegt (Bildpunkte)
FALLS = {"gorrak": 5, "chain_lord": 4, "ghost_captain": 4, "chorus_warden": 4, "shadow_archivist": 4, "void_keeper": 4, "thorn_queen": 4, "crypt_king": 4, "necromancer": 4, "rune_warden": 8,
         "minotaur": 7, "troll_father": 9, "cyclops": 7, "sand_pharaoh": 5, "jackal_warden": 4, "clockmaker": 4, "brass_sentinel": 8, "fungal_colossus": 7, "mycelium_mother": 7,
         "robber_knight": 5, "moth_queen": 6}

"""Gesten, die die Aufzeichnung verlor. Der Export lässt jede Bewegung eines Modells einmal ablaufen. Verlangt das Modell dazu noch etwas anderes – der Fisch muss im Wasser sein, der Widder
wirklich benommen, der Kobold schon die Hacke halten –, so blieb die Aufnahme leer: Hai und Anglerfisch bissen mit geschlossenem Maul zu, der Nachtwidder scharrte nicht und taumelte nicht.

Hier stehen sie nach den Formeln der Java-Modelle, zwanzigmal in der Sekunde abgetastet. Die Scripts spielen sie wie jede andere mit play(wesen, "name")."""
import math

from .golems import Figure
from .hueter import Looks
from .rig import rnd

STEP = 49


def bump(x, up, hold, end):
    """Anim.bump: steigt bis `up`, hält bis `hold`, fällt bis `end`."""
    if x < 0 or x >= end:
        return 0.0
    if x < up:
        return math.sin(x / up * math.pi / 2)
    return 1.0 if x < hold else math.cos((x - hold) / (end - hold) * math.pi / 2)


def shark(t):
    opens, snaps = bump(t, 0.12, 0.22, 0.32), bump(t - 0.28, 0.05, 0.12, 0.42)
    return {"jaw": (opens * 0.95 - snaps * 0.05, 0, 0), "head": (-opens * 0.35 + snaps * 0.1, snaps * math.sin(t * 40) * 0.12, 0), "body": (-opens * 0.12, 0, 0)}


def anglerfish(t):
    opens, shuts = bump(t, 0.1, 0.2, 0.3), bump(t - 0.26, 0.04, 0.2, 0.6)
    return {"jaw": (opens * 1.1 - shuts * 0.15, 0, 0), "body": (-opens * 0.25, 0, 0), "rod": (-opens * 0.45, 0, 0), "rod_tip": (-opens * 0.4, 0, 0), "tail": (0, math.sin(t * 30) * opens * 0.4, 0)}


def scrape(t):
    """Zweimal scharrt der rechte Vorderhuf."""
    paw = bump(t - 0.3, 0.12, 0.2, 0.4) + bump(t - 0.9, 0.12, 0.2, 0.4)
    return {"right_front_leg": (0.9 * paw, 0, 0), "right_front_leg.position": (0, 0, 0.6 * paw), "jaw": (0.15 * paw, 0, 0)}


def stun(t):
    """Fünfzig Ticks benommen: Der Kopf pendelt, das Maul steht offen, die Vorderbeine spreizen sich."""
    fade, sway = min(1.0, t * 4, (2.5 - t) * 6), t * 20 * 0.35
    return {"head": (0.25 * fade, 0, math.sin(sway) * 0.3 * fade), "body": (0, 0, math.sin(sway + 0.6) * 0.06 * fade), "left_front_leg": (0, 0, -0.12 * fade), "right_front_leg": (0, 0, 0.12 * fade),
            "jaw": (0.3 * fade, 0, 0)}


def hack(t):
    """Ein Schlag mit der Hacke, als Unterschied zur Haltung „dig“ (dort ist sie unten)."""
    p = min(1.0, t / 0.5)
    lift = math.sin(p / 0.75 * math.pi / 2) if p < 0.75 else math.cos((p - 0.75) / 0.25 * math.pi / 2)
    return {"rightArm": (-1.6 * lift, 0, 0), "right_forearm": (-0.6 * lift, 0, 0), "body": (-0.18 * lift, 0, 0)}


def dash(t):
    """Der kräftige Flossenschlag der Riesenschildkröte, wenn ihr Reiter springt: Der Takt schnellt vor, und die Flossen holen weit aus (GiantTurtleModel, `dash`)."""
    push, beat = bump(t, 0.2, 0.3, 0.8), 5 * t
    flap = math.sin(beat + 2 * push) * (0.65 + 0.5 * push) - math.sin(beat) * 0.65
    sweep, lag = (math.cos(beat + 2 * push) - math.cos(beat)) * 0.22, (math.sin(beat + 2 * push - 0.9) - math.sin(beat - 0.9)) * 0.35
    return {"left_flipper": (0, sweep, flap), "right_flipper": (0, -sweep, -flap), "left_flipper_tip": (0, 0, lag), "right_flipper_tip": (0, 0, -lag)}


#: Wesen -> Geste -> (Dauer in Sekunden, Winkel im Bogenmaß zu jedem Augenblick)
GESTURES = {"shark": {"attack": (0.7, shark)}, "anglerfish": {"attack": (0.9, anglerfish)}, "night_ram": {"prepare": (1.5, scrape), "stun": (2.5, stun)}, "kobold": {"hit": (0.5, hack)},
            "giant_turtle": {"dash": (0.8, dash)}}


def track(values):
    """Stützstellen je Zwanzigstelsekunde; was auf der Geraden zwischen seinen Nachbarn liegt, fällt weg."""
    kept = [0]
    for i in range(1, len(values) - 1):
        a, share = kept[-1], (i - kept[-1]) / (i + 1 - kept[-1])
        if any(abs(values[i][k] - (values[a][k] + (values[i + 1][k] - values[a][k]) * share)) > 0.25 for k in range(3)):
            kept.append(i)
    return {f"{rnd(i * 0.05, 2)}": [rnd(x, 2) for x in values[i]] for i in [*kept, len(values) - 1]}


def dive(f):
    """Der Seelenreiher legt im Sturz die Schwingen zum V an und streckt den Hals wie einen Speer (SoulHeronModel, `tuck`); so lange schlägt er nicht."""
    side = lambda sign: f"{rnd(-0.95 * 57.2958 * sign, 2)} - 34.38 * math.sin({180 if sign > 0 else 0} + 630.25 * query.life_time)"  # noqa: E731
    held = {"left_wing": ["0.0", "0.0", side(1)], "right_wing": ["0.0", "0.0", side(-1)], **{bone: [rnd(turn * 57.2958, 2), 0, 0] for bone, turn in
            {"body": 0.35, "neck1": -0.6, "neck2": 2.44, "neck3": -1.83, "head": -0.09}.items()}}
    f.animations[f"animation.kaw.{f.name}.dive"] = {"animation_length": 1.6, "bones": {
        bone: {"rotation": {"0.0": [0, 0, 0], "0.25": turn, "1.2": turn, "1.6": [0, 0, 0]}} for bone, turn in held.items()}}
    f.look["animations"]["dive"] = f"animation.kaw.{f.name}.dive"
    return 32


def run(ctx) -> None:
    looks, count = Looks(ctx), 0
    clips = looks.parts["CLIPS"]
    for name, moves in GESTURES.items():
        f = Figure(ctx, name)
        if not f.ready:
            continue
        for clip, (seconds, pose) in moves.items():
            frames = [pose(i * 0.05) for i in range(round(seconds / 0.05))]
            bones = {}
            for key in frames[0]:
                bone, _, channel = key.partition(".")
                size = 1 if channel else 57.2958
                values = [[x * size for x in frame[key]] for frame in frames] + [[0, 0, 0]]
                bones.setdefault(bone, {})[channel or "rotation"] = track(values)
            f.animations[f"animation.kaw.{name}.{clip}"] = {"animation_length": seconds, "bones": bones}
            f.look.setdefault("animations", {})[clip] = f"animation.kaw.{name}.{clip}"
            clips.setdefault(name, {})[clip] = round(seconds * 20)
            count += 1
        f.save()
    heron = Figure(ctx, "soul_heron")
    if heron.ready:
        clips.setdefault("soul_heron", {})["dive"] = dive(heron)
        heron.save()
        count += 1
    looks.save()
    ctx.report(f"{count} Gesten, die die Aufzeichnung verlor")

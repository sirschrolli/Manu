"""Gangarten, die die Aufzeichnung nicht zeigt: Java nimmt das Gehen eines Wesens in seiner Ruhe auf. Wo der Gang von einem Zustand abhängt, fehlte er deshalb oder kam zu viel:

  Zyklop    aufgezeichnet im Sitzen – wach glitt er über den Boden, ohne ein Bein zu rühren
  Mimik     aufgezeichnet als Truhe – auf ihren Beinen glitt sie ebenso, und die Zunge stand ihr steif wie ein Brett aus dem Maul
  Papagei   aufgezeichnet im Flug – zu Fuß trippelte er nicht
  Vögel     am Boden aufgezeichnet – im Flug ruderten sie mit den Beinen, als liefen sie; auch der Greif unter seinem Reiter

Und manche Modelle greifen schon bei halbem Tempo voll aus (`Math.min(1, walkAnimationSpeed * 1.5f)`): Ohne den Faktor trippelten Spinnen, Salamander und Magier nur halb so weit.

Alle Formeln sind die der Java-Modelle, hier in Grad; `query.modified_distance_moved` ist `walkAnimationPos`, `query.modified_move_speed` ist `walkAnimationSpeed`."""
from .golems import Figure
from .rig import rnd

STEP = 47

MOVED, SPEED = "query.modified_distance_moved", "math.min(query.modified_move_speed, 1)"
ELEMENTS = ("fire", "ice", "lightning", "nature", "earth", "water")
#: Wesen -> (so viel weiter greift es aus, in dieser Haltung ruhen die Beine)
STRIDE = {**dict.fromkeys(("spider", "cave_spider", "ice_spider", "web_weaver", "spiderling", "crystal_crawler", "stone_keeper"), (1.5, None)),
          **dict.fromkeys(("mushroomling", "spider_queen", "spider_knight", "reef_colossus", "glutschmied"), (1.4, None)),
          **{f"{e}_mage": (2, None) for e in ELEMENTS}, "shattered_king": (2, None), "ember_salamander": (1.6, "bask"), "mire_snapper": (2, "withdraw"),
          **dict.fromkeys(("owl", "raven", "carrier_pigeon", "storm_gull", "flamingo", "griffin"), (1, "fly")), "soul_heron": (1, "flying")}


def degrees(radians):
    return rnd(radians * 57.2958, 2)


def stride(f, gain, still):
    """Wie weit die Beine ausgreifen und wann sie still hängen."""
    weight = SPEED if gain == 1 else f"math.min({gain} * query.modified_move_speed, 1)"
    if still:
        weight += f" * (1 - variable.p_{still})"
        if not any(f"variable.p_{still} =" in line for line in f.scripts.get("pre_animation", [])):
            f.ctx.warn(f"gangart: {f.name} kennt die Haltung „{still}“ nicht")
            return
    f.scripts["animate"] = [{"walk": weight} if isinstance(entry, dict) and "walk" in entry else entry for entry in f.scripts.get("animate", [])]


def cyclops(f):
    """Ein schwerer, wiegender Gang: die Beine weit, das Knie beugt sich beim Zurückschwingen (CyclopsRenderer.Model). `p_sit` ist eins, wenn er steht."""
    step = f"{degrees(0.45)} * {MOVED}"
    swing = lambda radians: {"rotation": [f"{degrees(radians)} * math.cos({step})", 0, 0]}  # noqa: E731
    f.play("schreitet", {"rightLeg": swing(0.42), "leftLeg": swing(-0.42), "leftArm": swing(-0.42 * 0.7), "rightArm": swing(0.42 * 0.15),
                         "right_shin": {"rotation": [f"{degrees(0.5)} * math.max(0, -math.sin({step}))", 0, 0]}, "left_shin": {"rotation": [f"{degrees(0.5)} * math.max(0, math.sin({step}))", 0, 0]}},
           when=f"{SPEED} * variable.p_sit")


def mimic(f):
    """Auf den Beinen: Die Truhe wippt und schaukelt, die Beine gehen im Kreuzgang. Bei offenem Deckel hängt die Zunge heraus und schlackert (MimicModel)."""
    step = f"{degrees(0.9)} * {MOVED}"
    leg = lambda sign: {"rotation": [f"{sign * degrees(0.85)} * math.sin({step})", 0, 0]}  # noqa: E731
    f.play("trabt", {"body": {"position": [0, f"0.9 * math.abs(math.sin({step}))", 0], "rotation": [degrees(-0.05), 0, f"{degrees(0.07)} * math.sin({step})"]},
                     "left_front_leg": leg(1), "right_hind_leg": leg(1), "right_front_leg": leg(-1), "left_hind_leg": leg(-1)}, when=f"{SPEED} * variable.p_legs")
    wave = lambda size, rate, shift=0.0: f"{degrees(size)} * math.sin({degrees(rate * 20)} * query.life_time + {degrees(shift)})"  # noqa: E731
    wag = f"({wave(0.22, 0.32)} + {degrees(0.2)} * math.sin({step}) * {SPEED})"
    f.play("zunge", {"tongue": {"rotation": [degrees(-0.12), 0, 0]}, "tongue_mid": {"rotation": [f"{degrees(0.42)} + {wave(0.08, 0.21)}", wag, 0]},
                     "tongue_tip": {"rotation": [f"{degrees(0.55)} + {wave(0.12, 0.27, 1)}", f"0.8 * {wag}", 0]}}, when="variable.p_lid > 0.05")


def parrot(f):
    """Zu Fuß trippelt er (ParrotModel, Haltung STANDING)."""
    leg = lambda shift: {"rotation": [f"{degrees(1.4)} * math.cos({degrees(0.6662)} * {MOVED} + {shift})", 0, 0]}  # noqa: E731
    f.play("trippelt", {"leftLeg": leg(0), "rightLeg": leg(180)}, when=f"{SPEED} * (1 - variable.p_flap_angle) * (1 - variable.sitzt)")


OWN = {"cyclops": cyclops, "mimic": mimic, "parrot": parrot}


def run(ctx):
    done = 0
    for name in (*STRIDE, *OWN):
        f = Figure(ctx, name)
        if not f.ready:
            continue
        if name in OWN:
            OWN[name](f)
        else:
            stride(f, *STRIDE[name])
        f.save()
        done += 1
    ctx.report(f"{done} Wesen gehen, wie sie sollen")

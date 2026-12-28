"""Gangarten, die die Aufzeichnung nicht zeigt: Java nimmt das Gehen eines Wesens in seiner Ruhe auf. Wo der Gang von einem Zustand abhängt, fehlte er deshalb oder kam zu viel:

  Zyklop    aufgezeichnet im Sitzen – wach glitt er über den Boden, ohne ein Bein zu rühren
  Mimik     aufgezeichnet als Truhe – auf ihren Beinen glitt sie ebenso, und die Zunge stand ihr steif wie ein Brett aus dem Maul
  Papagei   aufgezeichnet im Flug – zu Fuß trippelte er nicht
  Vögel     am Boden aufgezeichnet – im Flug ruderten sie mit den Beinen, als liefen sie; auch der Greif unter seinem Reiter
  Werwolf   aufrecht aufgezeichnet – auf allen vieren ging er im selben Schritt weiter, statt zu galoppieren
  Riesenschildkröte   an Land aufgezeichnet – im Wasser kroch sie weiter, und ihre Flossen schlugen auch in voller Fahrt nur im Takt der Ruhe
  Glutwurm  in der Lava schlängelte er zweimal zugleich: im Takt der Lava und im Takt des Wegs
  Tiefenaal, Schlickkrake   hier hängt nur die Stärke am Tempo, nicht der Schritt am Weg: Aufgezeichnet ist ein Standbild, das sie im Schwimmen schief zog

Und manche Modelle greifen schon bei halbem Tempo voll aus (`Math.min(1, walkAnimationSpeed * 1.5f)`): Ohne den Faktor trippelten Spinnen, Salamander und Magier nur halb so weit.

Alle Formeln sind die der Java-Modelle, hier in Grad; `query.modified_distance_moved` ist `walkAnimationPos`, `query.modified_move_speed` ist `walkAnimationSpeed`."""
import json

from .golems import Figure
from .rig import rnd

STEP = 47

MOVED, SPEED = "query.modified_distance_moved", "math.min(query.modified_move_speed, 1)"
ELEMENTS = ("fire", "ice", "lightning", "nature", "earth", "water")
#: Wesen -> (so viel weiter greift es aus, in dieser Haltung ruhen die Beine)
STRIDE = {**dict.fromkeys(("spider", "cave_spider", "ice_spider", "web_weaver", "spiderling", "crystal_crawler", "stone_keeper"), (1.5, None)),
          **dict.fromkeys(("mushroomling", "spider_queen", "spider_knight", "reef_colossus", "glutschmied"), (1.4, None)),
          **{f"{e}_mage": (2, None) for e in ELEMENTS}, "shattered_king": (2, None), "ember_salamander": (1.6, "bask"), "mire_snapper": (2, "withdraw"),
          **dict.fromkeys(("owl", "raven", "carrier_pigeon", "storm_gull", "flamingo", "griffin"), (1, "fly")), "soul_heron": (1, "flying"),
          "werewolf": (1, "run"), "giant_turtle": (1, "swimming"), "ember_wyrm": (1, "in_lava")}
AWAKE = "variable.p_wake"
#: Wer schlafend aufgezeichnet ist, sah nie jemanden an: der Splitterwächter, die Erzmagier und acht Wächter der Dungeons, auch mitten im Kampf.
#: Wesen -> (Knochen, Anteil der Drehung, höchstens so weit, Anteil des Nickens, höchstens so weit, in dieser Haltung)
GAZE = {"shard_warden": ("head", 1, 50, 0.6, 30, "variable.p_open"), "clockmaker": ("head", 1, 45, 0.6, 25, AWAKE), "spider_queen": ("head", 0.7, 35, 0.5, 25, AWAKE),
        "spider_knight": ("helm", 1, 50, 0.7, 30, AWAKE), "fungal_colossus": ("head", 1, 40, 0.6, 20, AWAKE), "mycelium_mother": ("head", 1, 50, 0.7, 25, AWAKE),
        "brass_sentinel": ("head", 1, 35, 0.5, 20, AWAKE), "sand_pharaoh": ("head", 1, 45, 0.6, 30, AWAKE), "jackal_warden": ("head", 1, 50, 0.7, 30, AWAKE),
        **{f"{e}_mage": ("head", 1, 75, 1, 75, "(1 - variable.p_dormant) * (1 - variable.p_dying)") for e in ELEMENTS},
        "void_maw": ("bell", 0, 0, 0.5, 40, "variable.p_open"), "ember_wyrm": ("head", 0.4, 30, 0, 0, "variable.p_rear")}
#: Und in dieser Haltung hält einer den Kopf still: im Panzer, im Flug, gesenkt zum Stoß, abgelaufen
CALM = {"mire_snapper": "withdraw", "giant_turtle": "hiding", "soul_heron": "flying", "night_ram": "lowered", "frost_tortoise": "flag_blend", "clockwork_soldier": "flag_blend"}


def gaze(f, bone, turn, sideways, nod, updown, when):
    """Der Blick zum Gegner. Wen ein Script lenkt, dessen Kopf dreht `variable.hals` weiter, als das Spiel ihn dreht (bosses.py)."""
    if "look" in f.look.get("animations", {}):
        return
    yaw = "query.target_y_rotation + variable.hals" if "variable.hals = 0;" in f.scripts.get("initialize", []) else "query.target_y_rotation"
    f.play("look", {bone: {"rotation": [f"{nod} * math.clamp(query.target_x_rotation, -{updown}, {updown})" if nod else 0, f"{turn} * math.clamp({yaw}, -{sideways}, {sideways})" if turn else 0, 0]}},
           when=when)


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


def werewolf(f):
    """Auf allen vieren galoppiert er: Vorder- und Hinterläufe greifen paarweise aus, der Rücken streckt und krümmt sich (WerewolfModel). Die Haltung selbst ist aufgezeichnet („run“)."""
    beat = f"math.sin({degrees(0.6662 * 1.15)} * {MOVED})"
    turn = lambda radians: {"rotation": [f"{degrees(radians)} * {beat} * {SPEED}", 0, 0]}  # noqa: E731
    bend = lambda sign: {"rotation": [f"{degrees(0.5)} * math.max(0, {sign}{beat})", 0, 0]}  # noqa: E731
    f.play("galopp", {"body": turn(0.12), "head": turn(-0.12 * 0.9), "hips": turn(-0.1), "leftArm": turn(-0.75), "rightArm": turn(-0.75), "left_forearm": bend(""), "right_forearm": bend(""),
                      "leftLeg": turn(0.85), "rightLeg": turn(0.85), "left_shin": bend("-"), "right_shin": bend("-"), "tail": {"rotation": [f"{degrees(0.25)} * {beat}", 0, 0]}},
           when="variable.p_run")


def giant_turtle(f):
    """Im Wasser schlägt sie die Flossen im eigenen Takt: in Fahrt fast dreimal so schnell und weiter ausholend (GiantTurtleModel, `stroke`). Aufgezeichnet ist sie im Stillstand."""
    f.start("variable.schlag = math.random(0, 360);")
    f.before(f"variable.schlag = math.mod(variable.schlag + query.delta_time * ({degrees(0.09 * 20)} + {degrees(0.16 * 20)} * {SPEED}), 3600);")
    key = f.look["animations"]["swimming"]
    text = json.dumps(f.animations[key])
    for old, new in (("103.13 * query.life_time", "variable.schlag"), ("51.57 * query.life_time", "0.5 * variable.schlag"), ("22.92 * math.sin", f"({degrees(0.4)} + {degrees(0.25)} * {SPEED}) * math.sin")):
        if old not in text and new not in text:
            f.ctx.warn(f"gangart: giant_turtle – „{old}“ steht nicht mehr in der Aufzeichnung")
        text = text.replace(old, new)
    f.animations[key] = json.loads(text)


def drifter(f):
    """Aal und Krake schwimmen, sie gehen nicht: Ihre Welle wird mit dem Tempo schneller und weiter – genau das zeigt schon die Haltung „drift“ (DeepEelModel, SiltKrakenModel: `move`)."""
    f.scripts["animate"] = [{"drift": f"math.max(variable.p_drift, {SPEED})"} if isinstance(e, dict) and "drift" in e else e
                            for e in f.scripts["animate"] if not (isinstance(e, dict) and "walk" in e)]


def vampire(f):
    """Auf der Jagd streckt er die Krallen vor, statt mit den Armen zu schlenkern (VampireModel: Schwung mal `1 - hunt`)."""
    swing = f"{degrees(0.4)} * math.cos({degrees(0.6662)} * {MOVED})"
    f.play("krallen", {"rightArm": {"rotation": [f"-{swing}", 0, 0]}, "leftArm": {"rotation": [swing, 0, 0]}}, when=f"{SPEED} * variable.p_hunt")


def kobold(f):
    """Schleicht er mit Fackel oder Hacke, bleibt der Arm, der sie hält, wo er ist (KoboldModel: `prowl * (1 - carry)`, `prowl * (1 - dig)`)."""
    f.play("fackelarm", {"leftArm": {"rotation": [degrees(0.9), 0, 0]}, "left_forearm": {"rotation": [degrees(0.6), 0, 0]}}, when="variable.p_prowl * variable.p_carry")
    f.play("hackenarm", {"rightArm": {"rotation": [degrees(0.9), 0, 0]}}, when="variable.p_prowl * variable.p_dig")


OWN = {"cyclops": cyclops, "mimic": mimic, "parrot": parrot, "werewolf": werewolf, "giant_turtle": giant_turtle, "deep_eel": drifter, "silt_kraken": drifter, "vampire": vampire,
       "kobold": kobold}


def run(ctx):
    done = 0
    for name in dict.fromkeys((*STRIDE, *OWN, *GAZE, *CALM)):
        f = Figure(ctx, name)
        if not f.ready:
            continue
        if name in STRIDE:
            stride(f, *STRIDE[name])
        if name in OWN:
            OWN[name](f)
        if name in GAZE:
            gaze(f, *GAZE[name])
        if name in CALM:
            f.scripts["animate"] = [{"look": f"1 - variable.p_{CALM[name]}"} if entry == "look" else entry for entry in f.scripts["animate"]]
        f.save()
        done += 1
    ctx.report(f"{done} Wesen gehen und blicken, wie sie sollen")

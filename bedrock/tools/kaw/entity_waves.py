"""Was in Java eine Uhr im Wesen antreibt: Flügelschläge und Schwanzschläge (flap, swim, flapTime, swimPhase wachsen dort mit jedem Tick, je nach Tempo schneller).

Die Aufzeichnung kennt davon nur den ersten Augenblick, die Schwingen stünden also still. Hier stehen die Kurven aus den Modellen der Java-Mod noch einmal; das Gerät
rechnet sie über die Phase `variable.takt` (Grad) und legt auf die aufgezeichnete Ruhe, was sich seit dem Augenblick der Aufzeichnung (`at`) geändert hat.

WAVES, je Wesen:
  speed     Grad je Sekunde (Molang). Java zählt je Tick im Bogenmaß: x je Tick sind hier x · 1146
  at        Phase, in der die Ruhe aufgezeichnet ist
  waves     (Knochen, Kanal, Achse, Ausschlag, Kurve, Vielfaches der Phase, Verzug in Grad) – Winkel in Grad, Wege in Bildpunkten nach oben.
            Ausschlag: eine Zahl oder (in der Ruhe, Molang)
  weight    Stärke im Ganzen (Molang), sonst voll

Das Zweite entgeht der Aufzeichnung ganz, weil in der Ruhe nichts davon zu sehen ist: Manches dreht Java erst beim Zeichnen am ganzen Leib (setupRotations: Krabben
laufen seitwärts, Spinnen richten sich an der Wand auf, Vögel legen sich in die Kurve, Fische liegen an Land auf der Seite), manches wirkt nur im Zusammenspiel
(segeln statt schlagen im Flug, galoppieren im Lauf, der Umhang im Wind) oder hängt an einer Aufzählung statt an einem Regler (die Armbrust im Anschlag).

WHOLE, je Wesen:
  begin     Anfangswerte, also: Vorarbeit je Bild (Molang)
  clips     Name -> (Stärke oder None, Knochen)
  gait      ein schnellerer Gang über den Weg: (Stärke, Knochen aus `sampled`, Länge); `walk` ist dann die Stärke des gewöhnlichen
  replaces  aufgezeichnete Haltungen, an deren Stelle das hier tritt (ihre Nummer behalten sie, denn die Scripts nennen sie noch)"""
import math

SIDES = (("left", 1), ("right", -1))
#: Der Knochen, an dem das ganze Wesen hängt: Er dreht um die Füße (die Wurzel der Java-Modelle, „root“, sitzt anderthalb Blöcke darüber). Den legt entity_looks.py an.
ALL = "ganz"
TURNS = 1146
STEP = "math.min(query.modified_move_speed, 1)"


def _rate(still, moving=0.0, most=0.0, rising=0.0):
    """Java: still + min(most, Tempo · moving) + max(0, Steigen) · rising, alles je Tick (Blöcke je Tick, Bogenmaß)."""
    text = f"{still * TURNS:.1f}"
    if moving:
        text += f" + math.min({most * TURNS:.1f}, query.ground_speed * {moving * TURNS / 20:.2f})"
    if rising:
        text += f" + math.max(0, query.vertical_speed) * {rising * TURNS / 20:.2f}"
    return text


def _ray(amount, lag, twist, lift):
    """Die Schwingen eines Rochens: eine Welle vom Leib zur Spitze, die Hinterkante schwingt nach; der Leib hebt und senkt sich dagegen."""
    out = [("body", "position", 1, lift, "sin", 1, 0), ("body", "rotation", 0, 1.72, "cos", 1, 0), ("head", "rotation", 0, 2.29, "sin", 1, 22.9)]
    for side, sign in SIDES:
        for i, part in enumerate(("", "_mid", "_tip")):
            out += [(f"{side}_wing{part}", "rotation", 2, sign * math.degrees(amount[i]), "sin", 1, math.degrees(lag * i)),
                    (f"{side}_wing{part}", "rotation", 0, math.degrees(twist) * (i + 1), "cos", 1, math.degrees(lag * i))]
        out.append((f"{side}_pelvic", "rotation", 2, sign * 8.59, "sin", 1, 51.6))
    return out


_TAIL = [("tail", "rotation", 0, 2.86, "sin", 0.5, 0), ("tail_mid", "rotation", 0, 5.16, "sin", 0.5, 51.6), ("tail_tip", "rotation", 0, 7.45, "sin", 0.5, 103.1)]
_FAIRY = [wave for side, sign in SIDES for wave in (
    (f"{side}_wing", "rotation", 1, sign * 18, "sin", 1, 0), (f"{side}_wing", "rotation", 2, sign * 5, "cos", 1, 0),
    (f"{side}_wing_lower", "rotation", 1, sign * 13, "sin", 1, 40.1), (f"{side}_wing_lower", "rotation", 2, sign * 4, "cos", 1, 40.1))]


def _swimmer():
    """Meerleute: Der Schwanz schlägt in einer Welle bis in die Flosse, beim Schwimmen (`variable.zug`) kräftiger."""
    beat = lambda share, lag: (5.157 * share, f"({5.157 * share:.2f} + {12.03 * share:.2f} * variable.zug)", "sin", 1, lag)  # noqa: E731
    waves = [("tail1", "rotation", 0, *beat(0.35, 0)), ("tail2", "rotation", 0, *beat(0.8, 40.1)), ("tail3", "rotation", 0, *beat(1, 80.2)),
             ("tail4", "rotation", 0, *beat(1.15, 120.3)), ("fluke", "rotation", 0, *beat(1.35, 160.4)),
             ("torso", "rotation", 0, -1.15, "(-1.15 - 1.72 * variable.zug)", "sin", 1, -34.4), ("swim", "position", 1, -0.45, "(-0.45 + 0.45 * variable.zug)", "sin", 1, 0)]
    for side, sign in (("l", 1), ("r", -1)):
        waves += [(f"fluke_{side}", "rotation", 2, sign * 3.44, f"({sign} * (3.44 + 3.44 * variable.zug))", "sin", 1, 183.3),
                  (f"veil_{side}", "rotation", 2, sign * 4.58, f"({sign} * (4.58 + 3.44 * variable.zug))", "sin", 1.1, -28.6)]
    return {"speed": _rate(0.09, 2.2, 0.45), "waves": [(b, c, a, (still, text), *rest) for b, c, a, still, text, *rest in waves], "weight": "variable.p_in_water"}


WAVES = {
    # ---- Schwingen
    "night_wing": {"speed": "148.97", "at": -14.95, "waves": [
        *(wave for side, sign in SIDES for wave in ((f"{side}_wing_base", "rotation", 2, sign * 22, "cos", 1, 0), (f"{side}_wing_tip", "rotation", 2, sign * 24, "cos", 1, 40.1),
                                                    (f"ear_{side[0]}", "rotation", 2, sign * 6.88, "cos", 1, 0))),
        ("tail_base", "rotation", 0, -6, "cos", 2, 0), ("tail_tip", "rotation", 0, -8, "cos", 2, 45.8), ("head", "rotation", 0, 2.29, "sin", 2, 0)]},
    "phantom": {"speed": "148.97", "at": 163.2, "waves": [
        *((f"{side}_wing_{part}", "rotation", 2, sign * 16, "cos", 1, 0) for side, sign in SIDES for part in ("base", "tip")),
        *((f"tail_{part}", "rotation", 0, -5, "cos", 2, 0) for part in ("base", "tip"))]},
    "star_ray": {"speed": _rate(0.05, 0.35, 0.12, 0.4), "waves": _ray((0.32, 0.42, 0.5), 0.65, 0.08, 0.7) + _TAIL},
    "asteria": {"speed": _rate(0.07, 0.12, 0.1, 0.3), "waves": _ray((0.3, 0.4, 0.48), 0.65, 0.08, 0.8) + _TAIL
                + [("rider", "position", 1, -0.25, "sin", 1, -34.4), ("torso", "rotation", 0, 1.72, "sin", 1, -51.6)]},
    "miss_mystik": {"speed": _rate(0.8, 1.25, 0.5), "waves": _FAIRY},
    "mystik_image": {"speed": _rate(0.8), "waves": _FAIRY},
    "seraphling": {"speed": _rate(0.55), "waves": [wave for side, sign in SIDES for i, (row, wide) in enumerate((("upper", 28), ("lower", 20))) for wave in (
        (f"wing_{row}_{side}", "rotation", 2, sign * wide, "sin", 1, 34.4 * i), (f"wing_{row}_{side}_tip", "rotation", 2, sign * 14, "sin", 1, 34.4 * i + 28.6))]},
    # ---- Im Meer
    "manta_ray": {"speed": _rate(0.045, 0.4, 0.14, 0.25), "waves": _ray((0.26, 0.36, 0.46), 0.7, 0.07, 0.8)
                  + [("tail", "rotation", 0, 3.44, "sin", 0.5, 0), ("tail_tip", "rotation", 0, 5.73, "sin", 0.5, 51.6)], "weight": "0.2 + 0.8 * variable.p_in_water"},
    "shark": {"speed": _rate(0.12, 1.6, 0.5), "weight": "variable.p_in_water", "waves": [
        ("body", "rotation", 1, 2.29, "sin", 1, 0), ("head", "rotation", 1, -4.58, "sin", 1, -17.2), ("tail", "rotation", 1, 14.9, "sin", 1, 51.6),
        ("tail_end", "rotation", 1, 20.63, "sin", 1, 97.4), ("caudal", "rotation", 1, 24.06, "sin", 1, 137.5), ("dorsal", "rotation", 2, 1.72, "sin", 1, 28.6)]},
    "anglerfish": {"speed": _rate(0.06, 1.4, 0.4), "weight": "variable.p_in_water", "waves": [
        ("tail", "rotation", 1, 12.6, "sin", 1, 0), ("tail_fin", "rotation", 1, 18.33, "sin", 1, 51.6)]},
    "mermaid": _swimmer(), "triton": _swimmer(),
    # ---- Im Fall: Die Schwingen stehen ab (aufgezeichnete Haltung) und schlagen schnell darum herum
    **{name: {"speed": _rate(2.0), "weight": f"variable.p_{pose}", "waves": [(left, "rotation", 2, -57.3, "sin", 1, 0), (right, "rotation", 2, 57.3, "sin", 1, 0)]}
       for name, pose, left, right in (("chicken", "flap_speed", "wing_l", "wing_r"), ("goose", "flap_speed", "left_wing", "right_wing"), ("parrot", "flap_angle", "left_wing", "right_wing"))},
}


def bones(name) -> dict:
    """Die Wellen eines Wesens als „bones“ einer Bedrock-Animation."""
    spec, out = WAVES[name], {}
    at = spec.get("at", 0)
    for bone, channel, axis, wide, curve, times, lag in spec["waves"]:
        still, text = wide if isinstance(wide, tuple) else (wide, f"{round(wide, 2)}")
        begun = still * getattr(math, curve)(math.radians(at * times - lag))
        phase = "variable.takt" + (f" * {times}" if times != 1 else "") + (f" - {round(lag, 1)}" if lag > 0 else f" + {round(-lag, 1)}" if lag < 0 else "")
        part = f"{text} * math.{curve}({phase})" + (f" - {round(begun, 2)}" if begun > 0.004 else f" + {round(-begun, 2)}" if begun < -0.004 else "")
        values = out.setdefault(bone, {}).setdefault(channel, [0, 0, 0])
        values[axis] = part if values[axis] == 0 else f"{values[axis]} + {part}"
    return out


# ---- Der ganze Leib und das Zusammenspiel
# Vorzeichen: Was Java beim Zeichnen um die Querachse oder die Hochachse dreht, zählt am Knochen anders herum, die Längsachse gleich.


def _ease(name, target, rate, begin=0):
    """Eine Variable, die ihrem Ziel nachzieht (Java: Anim.follow, `rate` je Sekunde): Anfang und Vorarbeit je Bild."""
    return {"begin": [f"variable.{name} = {begin};"], "also": [f"variable.{name} = variable.{name} + (({target}) - variable.{name}) * math.min(1, query.delta_time * {rate});"]}


def _banking(factor, most, rate, share="1"):
    """Schräglage in Kurven, `variable.kurve` in Grad: `factor` je Grad Drehung im Tick, höchstens `most`."""
    target = f"math.clamp(t.wende * {factor}, -{most}, {most})" + (f" * {share}" if share != "1" else "")
    return {"begin": ["variable.gier = query.body_y_rotation;", "variable.kurve = 0;"], "also": [
        "t.wende = query.delta_time > 0 ? math.min_angle(query.body_y_rotation - variable.gier) / (query.delta_time * 20) : 0; variable.gier = query.body_y_rotation; "
        f"variable.kurve = variable.kurve + ({target} - variable.kurve) * math.min(1, query.delta_time * {rate});"]}


def _nose(low, high, rate, slowest=1, share="1"):
    """Neigung nach der Flugbahn, `variable.nase` in Grad (steigend: Nase hoch, also negativ)."""
    target = f"math.clamp(-math.atan2(query.vertical_speed, math.max(query.ground_speed, {slowest})), {low}, {high})" + (f" * {share}" if share != "1" else "")
    return _ease("nase", target, rate)


def _lean(angle, height=0.0, forward=0.0):
    """Das ganze Wesen um die Querachse neigen, um einen Punkt `height` Bildpunkte über den Füßen; `forward` rückt es dazu nach vorn (Molang)."""
    if not height:
        return {ALL: {"rotation": [angle, 0, 0]}}
    return {ALL: {"rotation": [angle, 0, 0], "position": [0, f"{height} - {height} * math.cos({angle})", f"{height} * math.sin({angle})" + (f" - {forward}" if forward else "")]}}


def _roll(angle, height=0.0, lean=None):
    """Um die Längsachse legen (und dabei neigen), um einen Punkt `height` Bildpunkte über den Füßen."""
    down = f"{height} * math.cos({lean})" if lean else f"{height}"
    place = [f"-{down} * math.sin({angle})", f"{height} - {down} * math.cos({angle})", f"{height} * math.sin({lean})" if lean else 0]
    return {ALL: {"rotation": [lean or 0, 0, angle], **({"position": place} if height else {})}}


def _sail(beat, inner, outer, dihedral, droop, sweep=6.88, bob=0.35):
    """Segeln statt schlagen: hebt den aufgezeichneten Schlag auf und stellt die Schwingen in ein flaches V, die Spitzen neigen sich."""
    phase = f"query.life_time * {math.degrees(beat * 20):.2f}"
    out = {"body": {"position": [0, f"{bob} * math.sin({phase} + 80.2)", 0]}}
    for side, sign in (("l", 1), ("r", -1)):
        out[f"wing_{side}"] = {"rotation": [0, f"{-sign * sweep} * math.cos({phase})" if sweep else 0, f"{-sign} * ({math.degrees(inner):.2f} * math.sin({phase}) + {math.degrees(dihedral):.2f})"]}
        out[f"wing_{side}_tip"] = {"rotation": [0, 0, f"{-sign} * ({math.degrees(outer):.2f} * math.sin({phase} - 40.1) - {math.degrees(droop):.2f})"]}
    return out


def _all(*parts, **more):
    """Mehrere Beiträge zu einem Eintrag."""
    out = {"begin": [], "also": [], "clips": {}}
    for part in (*parts, more):
        for key, value in part.items():
            if key == "clips":
                out["clips"] |= value
            elif key in ("begin", "also"):
                out[key] += value
            else:
                out[key] = value
    return out


def _beats(rising, sinking, slow, between, rate, above=1, below=0, by_target=True):
    """Wann ein Vogel schlägt (`variable.schwung` 1) und wann er segelt: steigend immer, sinkend nie, dazwischen in Schüben (jeder zu seiner Zeit)."""
    chase = " || query.has_target" if by_target else ""
    out = _ease("schwung", f"query.vertical_speed > {rising}{chase} ? {above} : (query.vertical_speed < -{sinking} ? {below} : "
                           f"(math.sin(query.life_time * {slow} + variable.eigen) > {between[0]} ? {between[1]} : {between[2]}))", rate, 1)
    return {"begin": ["variable.eigen = math.random(0, 360);", *out["begin"]], "also": out["also"]}


_FLYING = "variable.p_fly"


def _bird(height, sail, pitch=True, bank=5.157, most=40.1, beats=None):
    """Begleitvögel: legen sich in die Kurve, heben die Nase beim Steigen, schlagen in Schüben und segeln dazwischen."""
    clips = {"kurve": (None, _roll("variable.kurve", height)), "segeln": (f"{_FLYING} * (1 - variable.schwung)", sail)}
    if pitch:
        clips["nase"] = (_FLYING, {"body": {"rotation": ["variable.nase", 0, 0]}, "head": {"rotation": ["-0.6 * variable.nase", 0, 0]}})
    return _all(beats or _beats(0.4, 0.8, 80.21, (0.3, 0.85, 0.1), 5), _banking(-bank, most, 4, _FLYING), _nose(-34.4, 34.4, 4) if pitch else {}, clips=clips)


def _griffin():
    phase = "query.life_time * 343.77"
    lean = "(1 - 0.5 * variable.p_ridden)"
    sail = {bone: {"position": [0, f"0.8 * math.sin({phase} + 80.2)", 0]} for bone in ("body", "left_front_leg", "right_front_leg", "left_hind_leg", "right_hind_leg")}
    dive = {f"{side}_front_leg": {"rotation": [-91.7, 0, 0]} for side, _ in SIDES}
    for side, sign in (("l", 1), ("r", -1)):
        sail[f"wing_{side}"] = {"rotation": [0, f"{-sign * 4.58} * math.cos({phase})", f"{-sign} * (40.11 * math.sin({phase}) + 5.73)"]}
        sail[f"wing_{side}_mid"] = {"rotation": [0, 0, f"{-sign} * (17.19 * math.sin({phase} - 31.5) - 2.29)"]}
        sail[f"wing_{side}_tip"] = {"rotation": [0, 0, f"{-sign} * (21.77 * math.sin({phase} - 57.3) + 6.88)"]}
        dive[f"wing_{side}"] = {"rotation": [0, sign * -42.97, sign * -11.46]}
        dive[f"wing_{side}_mid"] = {"rotation": [0, sign * 31.51, 0]}
        dive[f"wing_{side}_tip"] = {"rotation": [0, sign * -48.7, 0]}
    return _all(_ease("sturz", "query.vertical_speed < -8.1 && query.vertical_speed * query.vertical_speed + query.ground_speed * query.ground_speed > 182", 6),
                _beats(0.6, 1, 57.3, (0.55, 0.9, 0.05), 4, by_target=False), _banking(-4.011, 34.4, 3, f"{_FLYING} * {lean}"), _nose(-40.1, 63, 4, share=lean),
                clips={"kurve": (None, _roll("variable.kurve", 15.2, f"variable.nase * {_FLYING}")), "segeln": (f"{_FLYING} * (1 - variable.schwung * (1 - variable.sturz))", sail),
                       "sturz": (f"{_FLYING} * variable.sturz", dive)})


def _curving(factor, most, rate, tails, torso=False):
    """Rochen in der Kurve: der Leib legt sich schräg, der Peitschenschwanz zieht nach außen."""
    bones = {"body": {"rotation": [0, 0, "variable.kurve"]}, **{tail: {"rotation": [0, "-0.3 * variable.kurve", 0]} for tail in tails}}
    if torso:
        bones["torso"] = {"rotation": [0, 0, "-0.45 * variable.kurve"]}
    return _all(_banking(factor, most, rate), clips={"kurve": (None, bones)})


def _climbing(share, most):
    """Rochen im Steigen: Nase hoch, der Schwanz folgt."""
    bones = {"body": {"rotation": [f"math.clamp(-variable.steigen * {share}, -{most}, {most})", 0, 0]},
             **{tail: {"rotation": ["math.clamp(variable.steigen * 1.146, -6.88, 6.88)", 0, 0]} for tail in ("tail", "tail_mid", "tail_tip")}}
    return _all(_ease("steigen", "query.vertical_speed", 8), clips={"steigen": (None, bones)})


def _wall(height, near):
    """An der Wand: um die Mitte des Leibs aufgerichtet, der Bauch zur Wand und etwas an sie heran."""
    return {"clips": {"wand": (None, _lean("(-90 * variable.p_climb)", height, f"{near} * variable.p_climb"))}}


def _fish(tail, wide, fast_wide, place, sway=4.3, land_sway=4.3, land_speed=687.55):
    """Fische schlängeln sich leicht; an Land liegen sie auf der Seite. Der Schwanz ist an Land aufgezeichnet, wo er heftiger schlägt: im Wasser ruhiger."""
    dry = "(1 - variable.nass)"
    root = {"rotation": [f"{land_sway} * {dry} * math.sin(query.life_time * {land_speed})", f"{-sway} * variable.nass * math.sin(query.life_time * 687.55)", f"90 * {dry}"],
            "position": [f"{v} * {dry}" if v else 0 for v in place]}
    calmer = f"{fast_wide} * math.sin(query.life_time * {land_speed}) - {wide} * math.sin(query.life_time * 687.55)" if land_speed != 687.55 else \
        f"{round(fast_wide - wide, 2)} * math.sin(query.life_time * 687.55)"
    return _all(_ease("nass", "query.is_in_water", 8, 1), clips={"schwimmt": (None, {ALL: root}), "wasser": ("variable.nass", {tail: {"rotation": [0, calmer, 0]}})})


def _sway():
    """Das schwere Wanken der Golems beim Gehen."""
    return _all(_ease("wanken", "query.modified_move_speed > 0.01 ? 1 : 0", 8),
                clips={"wanken": (None, {ALL: {"rotation": [0, 0, "variable.wanken * (math.abs(math.mod(query.modified_distance_moved + 6, 13) - 6.5) - 3.25) * 2"]}})})


def _cape(share=1.0, most=60):
    """Der Umhang weht beim Laufen nach hinten und bewegt sich leicht im Wind."""
    lean = f"math.clamp(query.modified_move_speed * {round(55 * share, 1)}, 0, {most})"
    return {"clips": {"umhang": (None, {"cape": {"rotation": [
        f"{lean} + math.sin(query.modified_distance_moved * 25.78) * query.modified_move_speed * 6 + math.sin(query.life_time * 103.13) * 1.5", 0, 0]}})}}


# ---- Arme: Java stellt sie nach einer Aufzählung (IllagerArmPose, PiglinArmPose, ArmPose). `this` ist, was die Bewegungen davor ergeben haben: „x - this“ setzt also fest auf x.
_HEAD_X, _HEAD_Y = "query.target_x_rotation", "query.target_y_rotation"
CROSSBOW = "query.is_item_name_any('slot.weapon.mainhand', 'minecraft:crossbow')"
BOW = "query.is_item_name_any('slot.weapon.mainhand', 'minecraft:bow')"
POTION = "query.is_item_name_any('slot.weapon.mainhand', 'minecraft:potion')"
#: Der Zentaur spannt: So sagt es sein Script (Haltung „aim“, sein erstes Bit)
DRAWS = "math.mod(query.property('kingdomsatwar:poses'), 2)"


def _arms(right, left):
    return {bone: {"rotation": [v if v == 0 else f"{v} - this" for v in turn]} for bone, turn in (("rightArm", right), ("leftArm", left)) if turn}


#: Die Armbrust liegt im Anschlag und folgt dem Blick
_AIMED = _arms((f"-84.27 + {_HEAD_X}", f"-17.19 + {_HEAD_Y}", "0"), (f"-85.94 + {_HEAD_X}", f"34.38 + {_HEAD_Y}", "0"))
#: Der Bogen im Anschlag: die linke Hand hält ihn, die rechte liegt an der Sehne
_DRAWN = _arms((f"-90 + {_HEAD_X}", f"-5.73 + {_HEAD_Y}", "0"), (f"-90 + {_HEAD_X}", f"28.65 + {_HEAD_Y}", "0"))
#: Spannt er sie gerade? Das sagt das Spiel selbst (variable.attack_state: 0 nichts, 1 im Anschlag, 2 spannt; es gibt sie nur bei Plünderern und Piglins)
_LOADING = f"({CROSSBOW} && ((variable.attack_state ?? 0) == 2 || query.is_using_item))"
#: Dabei hält die rechte Hand die Armbrust tief vor dem Leib, die linke zieht die Sehne zurück (Java: 25 Ticks lang)
_LOADS = _arms(("-55.62", "-45.84", "0"), ("-55.62 - 34.38 * variable.gespannt", "22.92 + 25.78 * variable.gespannt", "0"))
_WAVING = "math.cos(query.life_time * 763.41)"
_CHEER = {"jubel": ("query.is_celebrating", _arms((f"{_WAVING} * 2.86", "0", "153"), (f"{_WAVING} * 2.86", "0", "-135")))}


#: Wer etwas in der Hand hält, hebt den Arm ein wenig und schwingt ihn beim Gehen nur halb so weit (Java: ArmPose.ITEM) – aber nur bei diesen, Zombies etwa nicht.
#: Soldaten nur, solange ihre Hände nichts Besonderes tun (Eigenschaft kingdomsatwar:hands: 0 nichts, 1 der Schild am linken Arm).
_SOLDIERS = ("archer", "swordsman", "spearman", "crossbowman", "shieldbearer", "man_at_arms", "engineer", "field_surgeon", "knight", "captain", "lancer", "bandit", "bandit_archer", "bandit_captain",
             "realm_archer", "realm_crossbowman", "realm_footman", "realm_knight", "realm_captain", "realm_lord", "tourney_knight")
HOLDS = {**{name: "query.is_item_equipped && query.property('kingdomsatwar:hands') < 2" for name in _SOLDIERS},
         **{name: "query.is_item_equipped" for name in ("pirate", "pirate_captain", "citizen", "villager", "wandering_trader", "fortune_teller", "witch")}}
HELD = {"rightArm": {"rotation": ["-18 - 0.5 * this", 0, 0]}}


#: Wohin die Arme im Kampf festgesetzt sind (Grad, None: frei) – die Kampfstile (combat_poses.py) rechnen ihre Schläge von hier aus
FIGHTING = {"pillager": {"rightArm": (-84.27, -17.19, 0), "leftArm": (-85.94, 34.38, 0)}, "vindicator": {"rightArm": (-108, 9, 2.86), "leftArm": (0, -9, -2.86)},
            "illusioner": {"rightArm": (-90, -5.73, 0), "leftArm": (-54, -22.92, 90)}, "piglin": {"rightArm": (-103.13, None, None)}, "piglin_brute": {"rightArm": (-103.13, None, None)},
            **{name: {"rightArm": (-90, -5.73, 0), "leftArm": (-90, 28.65, 0)} for name in ("skeleton", "stray", "bogged", "parched")}}


def _axe():
    """Die Waffe über der Schulter, der Hieb von oben; die leere Hand schwingt mit."""
    swing = "math.clamp(variable.attack_time, 0, 1)"
    blow, back = f"math.sin({swing} * 180)", f"math.sin((1 - (1 - {swing}) * (1 - {swing})) * 180)"
    sway, bob = "(2.86 + 2.86 * math.cos(query.life_time * 103.13))", "2.86 * math.sin(query.life_time * 76.78)"
    return _all(_ease("hieb", "query.has_target", 10), clips={"waffe": ("variable.hieb", _arms(
        (f"-108 + 8.59 * math.cos(query.life_time * 103.13) + {bob} + {blow} * 126 - {back} * 22.9", "9", sway),
        (f"28.65 * math.cos(query.life_time * 217.72) - {bob} + {blow} * 68.75 - {back} * 22.9", "-9", f"-{sway}"))), **_CHEER})


def _crossbow(ready):
    """Armbrustschützen: erst spannen, dann anlegen. `ready`: wann sie im Anschlag liegt, wenn sie nicht gespannt wird."""
    return {"begin": ["variable.spannt = 0;", "variable.gespannt = 0;"],
            "also": [f"variable.spannt = {_LOADING}; variable.gespannt = variable.spannt ? math.min(1, variable.gespannt + query.delta_time * 0.8) : 0;"],
            "clips": {"spannt": ("variable.spannt", _LOADS), "armbrust": (f"!variable.spannt && {ready}", _AIMED)}}


def _piglin():
    dance = "query.life_time * 763.94"
    return _all(_crossbow(f"query.has_target && {CROSSBOW}"), clips={
        "waffe": (f"query.has_target && query.is_item_equipped && !{CROSSBOW} && variable.attack_time <= 0", {"rightArm": {"rotation": ["-103.13 - this", 0, 0]}}),
        "staunt": ("query.is_admiring", {"head": {"rotation": ["28.65 - this", "0 - this", 0]}, "leftArm": {"rotation": ["-51.57 - this", "28.65 - this", 0]}}),
        "tanz": ("query.is_celebrating", {
            "head": {"position": ["math.sin(query.life_time * 190.99)", f"-0.4 - math.sin({dance})", 0]}, "body": {"position": [0, f"-0.35 * math.sin({dance})", 0]},
            "right_ear": {"rotation": [0, 0, "30 + 10 * math.sin(query.life_time * 572.96) - this"]}, "left_ear": {"rotation": [0, 0, "-30 - 10 * math.cos(query.life_time * 572.96) - this"]},
            "rightArm": {"rotation": [0, 0, f"70 + 10 * math.cos({dance}) - this"], "position": [0, f"0.5 - 0.5 * math.sin({dance})", 0]},
            "leftArm": {"rotation": [0, 0, f"-70 - 10 * math.cos({dance}) - this"], "position": [0, f"-0.5 - 0.5 * math.sin({dance})", 0]}})})


def _sleeves():
    """Die Umbrer mit einem Beruf: im Stehen gefaltete Hände, beim Gehen schwingende Ärmel, beim Handeln die vorgezeigte Ware. (Aufgezeichnet ist bei ihnen der Arm eines Wächters,
    der einen Speer hält; die Haltung „show“ hebt den rechten Arm hier noch einmal fest.)"""
    swing = f"31.51 * math.cos(query.modified_distance_moved * 38.17) * {STEP}"
    return {"also": ["variable.falt = math.clamp(1 - query.modified_move_speed * 2.5, 0, 1);"], "clips": {"haende": (None, _arms(
        (f"(1 - variable.p_show) * ((1 - variable.falt) * {swing} - 35.52 * variable.falt) - 60.16 * variable.p_show", "11.46 * variable.p_show",
         "(variable.p_show - 1) * 19.48 * variable.falt - 6.88 * variable.p_show"),
        (f"(variable.falt - 1) * {swing} - 35.52 * variable.falt", 0, "19.48 * variable.falt")))}}


# ---- Schnellere Gänge: je Teil die Drehung um die Querachse (Bogenmaß) und der Weg nach oben (Bildpunkte) an der Stelle g des Laufs


def _gallop(g):
    """Zentaur: paarweise, vorn und hinten versetzt; der Mensch leicht vorgebeugt, Schweif und Haar wehen."""
    front, hind = lambda lag: g + lag, lambda lag: g + math.pi + lag
    rock = math.sin(g + 0.6) * 0.07
    knee = lambda phase: max(0.0, math.sin(phase)) * 1.4  # noqa: E731
    return {"left_front_leg": (math.cos(g) * 1.05, 0), "right_front_leg": (math.cos(front(0.45)) * 1.05, 0), "left_hind_leg": (math.cos(hind(0.25)) * 1.05, 0),
            "right_hind_leg": (math.cos(hind(0.7)) * 1.05, 0), "left_front_shin": (knee(g), 0), "right_front_shin": (knee(front(0.45)), 0),
            "left_hind_shin": (-0.7 * knee(hind(0.25)), 0), "right_hind_shin": (-0.7 * knee(hind(0.7)), 0), "body": (rock, max(0.0, math.sin(g)) * 1.2),
            "tail": (-0.35, 0), "tail_hair": (-0.2, 0), "tail_end": (-0.15 - math.sin(g) * 0.12, 0), "torso": (0.12 - rock * 0.7, 0), "ponytail": (0.5, 0), "ponytail_tip": (0.2, 0),
            "braid_l": (-0.1, 0), "braid_r": (-0.1, 0)}


def _bound(g):
    """Schneeleopard in vollem Lauf: Vorder- und Hinterläufe greifen paarweise aus, der Leib streckt sich."""
    back = lambda lag: g + math.pi + lag  # noqa: E731
    bound = math.sin(g)
    return {"left_front_leg": (math.sin(g + 0.25) * 1.05, 0), "right_front_leg": (bound * 1.05, 0), "left_hind_leg": (math.sin(back(0.25)) * 0.95, 0), "right_hind_leg": (math.sin(back(0)) * 0.95, 0),
            "left_front_shin": (max(0.0, math.cos(g + 0.25)) * 0.9, 0), "right_front_shin": (max(0.0, math.cos(g)) * 0.9, 0), "left_hind_shin": (max(0.0, -math.cos(g + 0.25)) * 0.8, 0),
            "right_hind_shin": (max(0.0, -math.cos(g)) * 0.8, 0), "body": (bound * 0.09, abs(math.cos(g)) * 1.1), "neck": (-bound * 0.12, 0), "tail1": (0.35, 0)}


def _faster(gait, pace, when, rate):
    """Ein Gang, der den Schritt ablöst: `pace` ist der Vorschub der Phase je Bildpunkt Weg (Java: walkAnimationPos · pace)."""
    return _all(_ease("galopp", when, rate), walk=f"{STEP} * (1 - variable.galopp)", gait=(f"{STEP} * variable.galopp", gait, 2 * math.pi / pace))


def sampled(gait, length, steps=32):
    """Ein Gang als Reihe von Haltungen: (Zeiten, { Teil: { Kanal: Werte } }) für rig.clip."""
    import numpy as np
    shots = [gait(2 * math.pi * i / steps) for i in range(steps + 1)]
    moves = {}
    for part in shots[0]:
        turn, lift = (np.array([shot[part][i] for shot in shots]) for i in (0, 1))
        still = np.zeros_like(turn)
        moves[part] = {"rotation": np.stack([np.degrees(turn), still, still], 1), **({"position": np.stack([still, lift, still], 1)} if np.abs(lift).max() > 0 else {})}
    return np.arange(steps + 1) * (length / steps), moves


WHOLE = {
    # ---- Laufen und Klettern
    "giant_crab": _all(_ease("seitlich", "query.modified_move_speed > 0.06 ? 1 : 0", 5), clips={"seitwaerts": (None, {ALL: {"rotation": [0, "-90 * variable.seitlich", 0]}})}),
    "spider": _wall(8, 3.52), "cave_spider": _wall(5.6, 2.46),
    "brood_mother": _all(_wall(8, 3.52), clips={"baeumt": (None, {ALL: {"rotation": ["-34 * variable.p_threat", 0, 0], "position": [
        0, "8.8 * math.sin(34 * variable.p_threat)", "8.8 - 8.8 * math.cos(34 * variable.p_threat)"]}})}),
    "iron_golem": _sway(), "rune_warden": _sway(),
    # (im Kampf hält der Zentaur den Bogen im Anschlag; spannt er, zieht der linke Arm weiter herum)
    "centaur": _all(_faster(_gallop, 0.45, "query.modified_move_speed > 0.5 ? 1 : 0", 4), {
        "begin": ["variable.zug = 0;"], "also": [f"variable.zug = {DRAWS} ? math.min(1, variable.zug + query.delta_time) : 0;"]},
        clips={"zug": ("variable.zug", {"leftArm": {"rotation": [0, 14.32, 0]}})}),
    "snow_leopard": _faster(_bound, 0.42, "query.ground_speed > 3.8 && !query.is_riding ? 1 : 0", 4),
    # (der Urelch hebt im Trab nur die Läufe höher)
    "primeval_elk": _all(_ease("galopp", "query.ground_speed > 3.2 ? 1 : 0", 3), walk=f"{STEP} * (1 + 0.5 * variable.galopp)"),
    # ---- Fliegen
    "raven": _bird(5.6, _sail(0.9, 0.95, 0.55, 0.14, 0.2)), "owl": _bird(5.6, _sail(0.6, 1.0, 0.5, 0.08, 0.12)), "carrier_pigeon": _bird(5.6, _sail(1.5, 1.05, 0.6, 0.12, 0.15)),
    "storm_gull": _bird(6.4, _sail(0.95, 0.95, 0.55, 0.16, 0.24), beats=_beats(0.4, 0.8, 80.21, (0.35, 0.85, 0.1), 5)),
    # (als Truhe hebt sie den Deckel mitunter einen Spalt weit, 0,08 wie in Java, und eine gute Sekunde lang)
    "mimic": {"begin": ["variable.spalt = 0;"], "also": ["variable.spalt = math.clamp(variable.spalt + (query.property('kingdomsatwar:mouth') == 3 ? query.delta_time : -query.delta_time) * 0.8, 0, 0.08);",
                                                         "variable.p_lid = math.max(variable.p_lid, variable.spalt);"]},
    # (nachts schläft er auf einem Bein, den Kopf im Gefieder)
    "flamingo": _all(_bird(11.2, _sail(0.55, 0.85, 0.5, 0.08, 0.12, 0, 0.4), False, 4.584, 34.4, _beats(0.4, 1, 103.13, (0.1, 0.95, 0.3), 5, below=0.15, by_target=False)),
                     _ease("schlaf", "query.time_of_day > 0.79 || query.time_of_day < 0.21 ? 1 : 0", 2), clips={"schlaf": ("variable.p_rest * variable.schlaf * (1 - variable.p_fly)", {
                         "neck1": {"rotation": [-11.46, 0, 0]}, "neck2": {"rotation": [-80.21, 0, 0]}, "neck3": {"rotation": [-57.3, 0, 0]}, "head": {"rotation": [51.57, 28.65, 0]}})}),
    "griffin": _griffin(),
    "star_ray": _all(_curving(4, 32, 1.6, ("tail", "tail_mid", "tail_tip")), _climbing(6.303, 25.78), replaces=("flap", "bank", "climb")),
    "asteria": _all(_curving(3.5, 28, 2, ("tail", "tail_mid", "tail_tip"), True), _climbing(4.584, 22.92), replaces=("flap", "bank", "climb")),
    "night_wing": _all(_nose(-60, 60, 4), clips={"nase": (None, _lean("variable.nase"))}, replaces=("flap_time",)),
    "phantom": {"clips": {"nase": (None, _lean(f"-{_HEAD_X}"))}},
    "wild_huntsman": _all(_nose(-30, 30, 3.25, 4), clips={"nase": (None, _lean("variable.nase", 13.9))}),
    "ghost_rider": _all(_nose(-30, 30, 3.25, 4), clips={"nase": (None, _lean("variable.nase", 16))}),
    **{name: {"replaces": ("flap",)} for name in ("miss_mystik", "mystik_image", "seraphling")},
    # ---- Schwimmen
    "manta_ray": _all(_curving(5, 30, 2, ("tail",)), {"begin": ["variable.rolle = 1;"], "also": ["variable.rolle = query.is_in_water ? 0 : math.min(1, variable.rolle + query.delta_time * 0.9);"]},
                      clips={"rolle": (None, _roll("(math.sin(variable.rolle * 90) * 360)", 5.65))}, replaces=("flap", "bank")),
    "giant_turtle": {"clips": {"nase": (None, _lean(f"({_HEAD_X} * variable.p_swimming)", 9.6))}},
    **{name: {"clips": {"nase": (None, _lean("(0 - query.body_x_rotation)", 8))}} for name in ("squid", "glow_squid")},
    "cod": _fish("tail_fin", 25.78, 38.67, (-1.6, 1.6, -1.6)), "tropical_fish": _fish("tail", 25.78, 38.67, (-3.2, 1.6, 0)),
    "salmon": _fish("body_back", 14.32, 18.62, (-3.2, 1.6, 0), 4.3, 5.59, 1168.83),
    "pufferfish": {"clips": {"schwebt": (None, {ALL: {"position": [0, "1.28 * math.cos(query.life_time * 57.3)", 0]}})}},
    # Wer schwimmt, liegt waagerecht im Wasser, die Arme am Leib; das Haar der Meerjungfrau strömt nach hinten
    **{name: _all(_ease("zug", "query.is_in_water ? math.clamp((query.ground_speed - 0.5) / 1.4, 0, 1) : 0", 2), replaces=("swim_phase",), clips={"zug": ("variable.zug", {
        bone: {"rotation": turn} for bone, turn in {"swim": [90, 0, 0], "head": [-65.6, 0, 0], "leftArm": [17.2, 0, 24.6], "rightArm": [17.2, 0, -24.6], **hair}.items()})})
       for name, hair in (("mermaid", {"hair_back": [53.3, 0, 0], "hair_tip": [6.9, 0, 0], "locks_l": [57.3, 0, 0], "locks_r": [57.3, 0, 0]}), ("triton", {}))},
    # ---- Liegen, sitzen, hängen
    "cat": {"clips": {"liegt": (None, {ALL: {"rotation": [0, 0, "90 * variable.p_lie_down"], "position": ["-6.4 * variable.p_lie_down", "2.4 * variable.p_lie_down", "1.6 * variable.p_lie_down"]}})}},
    # (der Fuchs auf der Lauer: tief geduckt; im Sprung auf die Maus Nase voran)
    "fox": _all(_ease("sprung", "query.is_stalking && !query.is_on_ground ? 1 : 0", 10), _ease("lauert", "query.is_stalking && query.is_on_ground ? 1 : 0", 4), clips={
        "sprung": ("variable.sprung", _lean(_HEAD_X)), "lauert": ("variable.lauert", {"body": {"rotation": [6, 0, 0], "position": [0, -3, 0]}, "head": {"position": [0, -3, 0]}})}),
    "panda": {"clips": {
        "sitzt": (None, {ALL: {"rotation": ["-90 * variable.p_sit", 0, 0], "position": [
            0, "12.8 * variable.p_sit - 16 * variable.p_sit * math.cos(90 * variable.p_sit)", "-16 * variable.p_sit * math.sin(90 * variable.p_sit)"]}}),
        "liegt": (None, {ALL: {"rotation": ["-180 * variable.p_lie_on_back", 0, 0], "position": [0, "20.8 * variable.p_lie_on_back", 0]}}),
        "rollt": (None, {ALL: {"rotation": ["11.25 * query.roll_counter", 0, 0], "position": [
            0, "query.roll_counter < 8 ? 2 * query.roll_counter : (query.roll_counter < 16 ? 6.4 + 1.2 * query.roll_counter : 51.2 - 1.6 * query.roll_counter)", 0]}})}},
    # im Schlaf kopfüber am Faden (im Tod liegt sie am Boden und zieht nur die Beine ein)
    "star_weaver": _all(_ease("kopf", "variable.p_hang > 0.5 && !query.is_on_ground ? 1 : 0", 5), clips={"kopfueber": (None, _lean("(90 * variable.kopf)", 9.04))}),
    # wächst aus dem Boden
    "vineling": {"clips": {"keimt": (None, {ALL: {"position": [0, "query.life_time < 1 ? -25.6 * (1 - query.life_time * query.life_time) : 0", 0]}})}},
    # ---- Umhänge und Arme
    **{name: _cape() for name in ("captain", "knight", "lancer", "bandit_captain", "pirate_captain", "realm_knight", "realm_captain", "realm_lord", "realm_envoy")},
    "tourney_knight": _cape(1.3, 70),
    # (Plünderer jubeln nicht mit den Armen: Wer eine Armbrust hat, hält sie im Anschlag)
    "pillager": _crossbow(CROSSBOW),
    "vindicator": _axe(),
    # Die Hexe hat nur dann einen Trank in der Hand, wenn sie ihn trinkt: die Flasche zum Mund, den Kopf in den Nacken, die Nase zuckt
    "witch": _all(_ease("trinkt", f"query.is_using_item || {POTION} ? 1 : 0", 7), clips={
        "trinkt": ("variable.trinkt", {"rightArm": {"rotation": ["-106 + 2.86 * math.sin(query.life_time * 1031.32) - this", "-31.51 - this", "0 - this"]}, "head": {"rotation": ["-25.78 - this", 0, 0]}}),
        "nase": (POTION, {"nose": {"rotation": ["3.44 * math.sin(query.life_time * 687.55)", 0, 0], "position": [0, "-0.25 * math.sin(query.life_time * 916.73)", 0]}})}),
    "umbrer": _sleeves(),
    # Der Priester faltet im Stehen die Hände (so ist seine Ruhe aufgezeichnet; „folded“ löst sie); beim Gehen schwingen die Arme
    "priest": {"clips": {"arme": ("variable.p_folded", {side: {"rotation": [f"{sign}57.3 * math.cos(query.modified_distance_moved * 38.17) * query.modified_move_speed", 0, 0]}
                                                         for side, sign in (("rightArm", "-"), ("leftArm", ""))})}},
    "evoker": _all(_ease("hieb", "query.is_casting", 10), clips={"zauber": ("variable.hieb", _arms((f"{_WAVING} * 14.32", "0", "135"), (f"{_WAVING} * 14.32", "0", "-135"))), **_CHEER}),
    "illusioner": _all(_ease("hieb", "query.has_target", 10), clips={"bogen": ("variable.hieb", _arms(
        (f"-90 + {_HEAD_X}", f"-5.73 + {_HEAD_Y}", "0"), (f"-54 + {_HEAD_X}", f"-22.92 + {_HEAD_Y}", "90")))}),
    "piglin": _piglin(),
    "piglin_brute": {"clips": {"waffe": ("query.has_target && query.is_item_equipped && variable.attack_time <= 0", {"rightArm": {"rotation": ["-103.13 - this", 0, 0]}})}},
    **{name: {"clips": {"bogen": (f"variable.p_aggressive * {BOW}", _DRAWN)}} for name in ("skeleton", "stray", "bogged", "parched")},
}

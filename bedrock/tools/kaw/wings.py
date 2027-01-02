"""Die Schwingen des Schöpfers: Federn und Bild aus der Java-Mod (CreatorGearLayer), Haltungen für Bedrock neu.

In Java stehen die Schwingen auch in Ruhe halb offen. Hier falten sie sich wie bei einem Vogel: Der Oberarm (l0) zeigt zur Seite, der Unterarm (l1) hinauf, die
Hand (l2) wieder hinab, und die Federn drehen sich dabei gegen die Arme, sodass alle nach unten hängen – die langen Handschwingen innen am Körper, ihre
goldenen Spitzen schauen unten heraus. Dafür sind die Federn in Gruppen gefasst (g…), jede dreht sich um ihren Ansatz am Arm.

Die gefaltete Haltung steckt schon im Modell. Bewegungen kommen nur dazu: Spielte das Gerät sie einmal nicht ab, lägen die Schwingen immer noch richtig an.

Alle Winkel gelten für den linken Flügel (x, y, z in Grad wie in Java: z negativ hebt an, y negativ streicht nach hinten); der rechte ist sein Spiegelbild.
Versätze in Bildpunkten der Datei (y nach oben)."""
import numpy as np

from .attach import number

SCALE = 1.3
#: bis zu welcher Stelle am Arm (Bildpunkte vom Gelenk) eine Gruppe von Federn reicht; an der Hand ist die letzte Gruppe die einzelne Feder am Daumen
EDGES = ((1.3, 2.7, 4.1, 9), (1.6, 3.6, 9), (1.7, 9))
THUMB = -60
#: mittlerer Winkel der Federn einer Gruppe gegenüber ihrem Arm, wie Java sie anlegt
LEANS = ((43.5, 36, 30, 22), (3, -1, -6), (-8, -28, -72))


def folded(upper=-14, fore=-122, hand=80, sweep=-10, tilt=6, inner=(12, 9, 6, 3), middle=(5, 6, 7), outer=(7, 8, 5), long=(17, 15, 13, 11, 9, 7, 5), reach=5.0,
           depth=(1.6, -1.0, -1.0)) -> dict:
    """Eine gefaltete Haltung aus Richtungen im Raum: der Arme (`upper`, `fore`, `hand`) und der Federn (0 = senkrecht nach unten, positiv = zur Mitte).
    `reach`: So weit gleiten die Handschwingen aus dem gefalteten Flügel hinab; `depth`: Abstand der drei Lagen hintereinander."""
    return {"l0": (tilt, sweep, upper), "l1": (0, 0, fore - upper), "l2": (0, 0, hand - fore), "s0": (0, 0, depth[0]), "s1": (0, 0, depth[1]), "s2": (0, 0, depth[2]),
            "g0": tuple(w - upper - r for w, r in zip(inner, LEANS[0])), "g1": tuple(w - fore - r for w, r in zip(middle, LEANS[1])),
            "g2": tuple(w - hand - r for w, r in zip(outer, LEANS[2])), "p": tuple(w - hand for w in long), "sp": (reach, 0, 0)}


def spread(l0, l1, l2, long, fan=1.0) -> dict:
    """Eine offene Haltung: Die Federn liegen am Arm wie in Java, die Handschwingen `long` aufgefächert."""
    return {"l0": l0, "l1": l1, "l2": l2, "g0": (0, 0, 0, 0), "g1": (0, 0, 0), "g2": (0, 0, 0), "p": tuple(a * fan for a in long)}


def mix(a: dict, b: dict, k: float) -> dict:
    """Zwischen zwei Haltungen."""
    def between(x, y):
        return tuple(between(i, j) for i, j in zip(x, y)) if isinstance(x, tuple) else x + (y - x) * k
    zero = {"s0": (0, 0, 0), "s1": (0, 0, 0), "s2": (0, 0, 0), "sp": (0, 0, 0)}
    return {n: between(a.get(n, zero.get(n)), b.get(n, zero.get(n))) for n in {**a, **b}}


def joints(pose: dict) -> dict:
    """Haltung -> Winkel und Versatz je Gelenk (Name ohne Seite)."""
    out = {}
    for b in range(3):
        out[f"{b}"] = np.array(pose[f"l{b}"], float), np.array(pose.get(f"s{b}", (0, 0, 0)), float)
        for g, a in enumerate(pose[f"g{b}"]):
            out[f"{b}g{g}"] = np.array([0, 0, a], float), np.zeros(3)
    for i, a in enumerate(pose["p"]):
        out[f"p{i}"] = np.array([0, -8, a], float), np.array(pose.get("sp", (0, 0, 0)), float)
    return out


def model(root, tables: dict, rest: dict, scale=SCALE) -> None:
    """Hängt beide Flügel in der Haltung `rest` an das Teil `root` (Maße von Java, y nach unten); `scale`: so groß werden sie danach."""
    kinds, fixed, primaries, arms = (tables[n] for n in ("KINDS", "FIXED", "PRIMARIES", "ARMS"))
    lies = joints(rest)
    for side, s in (("l", 1), ("r", -1)):
        def joint(holder, name, at):
            turn, shift = lies[name]
            return holder.add(f"kaw_wing_{side}{name}", np.array(at) + shift * (s, -1, 1) / scale, np.radians(turn * (1, s, s)))

        def feather(part, kind, at=(0, 0, 0), turn=(0, 0, 0)):
            w, h, u, v = kinds[int(kind)]
            part.add("feather", at, np.radians(turn)).box(u, v, -w / 2, 0, 0, w, h, 0, mirror=s < 0)

        at, holder = np.array([s * 1.6, .6, 2.3]) / scale, root
        for b, (length, height, depth, u, v, y, z) in enumerate(arms):
            holder = joint(holder, f"{b}", at)
            holder.box(u, v, 0 if s > 0 else -length, y, z, length, height, depth, -.15 if b == 2 else -.32, s < 0)
            groups = {}
            for row in fixed:
                if int(row[0]) == b:
                    groups.setdefault(len(LEANS[2]) - 1 if b == 2 and row[5] < THUMB else next(i for i, e in enumerate(EDGES[b]) if row[1] < e), []).append(row)
            for g, rows in sorted(groups.items()):
                pivot = np.array([s * sum(r[1] for r in rows) / len(rows), .1, 1.0 if b == 2 else 1.2])
                part = joint(holder, f"{b}g{g}", pivot)
                for _, x, fy, fz, kind, rz, ry, rx in rows:
                    feather(part, kind, np.array([s * x, fy, fz]) - pivot, (rx, s * ry, s * rz))
            at = (s * length, 0, 0)
        for i, (x, z, kind, _) in enumerate(primaries):
            feather(joint(holder, f"p{i}", (s * x, 0, z)), kind)


def motion(pose: dict, rest: dict, extra=None) -> dict:
    """Bewegung aus der Ruhe `rest` in die Haltung `pose`, dazu Formeln: `extra` nennt je Gelenk drei Zutaten zur Drehung (Text oder 0). „p“ und „g“ meinen alle
    Handschwingen und alle Gruppen."""
    now, still, extra, out = joints(pose), joints(rest), extra or {}, {}
    for name in now:
        turn, shift = now[name][0] - still[name][0], now[name][1] - still[name][1]
        more = extra.get(name) or (extra.get("p") if name.startswith("p") else extra.get("g") if "g" in name else None) or (0, 0, 0)
        if callable(more):
            more = more(int(name[1:]))
        for side, s in (("l", 1), ("r", -1)):
            channels = {}
            if np.abs(turn).max() > 1e-6 or any(more):
                channels["rotation"] = [total(v * sign, text, sign) for v, text, sign in zip(turn, more, (1, s, s))]
            if np.abs(shift).max() > 1e-6:
                channels["position"] = [number(v, 3) for v in shift * (s, 1, 1)]
            if channels:
                out[f"kaw_wing_{side}{name}"] = channels
    return out


def total(value: float, text, sign: int):
    """Zahl und Formel in einem Kanal; auf der rechten Seite läuft die Formel andersherum."""
    value = number(value, 3)
    if not text:
        return value
    text = f"({text})" if sign > 0 else f"-1.0 * ({text})"
    return f"{value} + {text}" if value else text


def wave(reach: float, pace: float, late=0.0) -> str:
    """Eine Schwingung: Ausschlag, Grad je Sekunde, Verzug in Grad."""
    return f"{number(reach, 2)} * math.sin(query.life_time * {number(pace, 2)}{f' - {number(late, 1)}' if late else ''})"


# ------------------------------------------------------------------------------------------------ die Haltungen
REST = folded()
#: der Takt der Schritte, derselbe wie der seiner Beine
STEP = "math.cos(query.modified_distance_moved * 38.17)"
#: So schnell schlagen sie im Schweben und im Gleiten (Grad je Sekunde)
BEAT, GLIDE_BEAT = 400, 367
#: im Gleiten: wie steil es abwärts geht (0 bis 1), und wie kräftig sie schlagen (je steiler hinauf, desto weiter)
DIVE = "math.clamp(-query.movement_direction(1) * 1.7 - 0.6, 0.0, 1.0)"
POWER = "math.clamp(0.8 + query.movement_direction(1) * 1.2, 0.2, 1.3)"
#: im freien Fall reißt der Wind sie hinauf (0 bis 1)
SINKING = "math.clamp((-query.vertical_speed - 7.0) / 8.0, 0.0, 1.0)"
#: So lange (Sekunden) öffnen sie sich beim Springen nur halb; wer dann noch in der Luft ist, schlägt
HOP = .55


def poses(tables: dict) -> dict:
    """Name -> Haltung."""
    long = tuple(row[3] for row in tables["PRIMARIES"])
    glide = spread(*(tuple(row) for row in tables["SPREAD"]), long)          # weit offen wie in Java
    air = spread((-6, -14, -20), (-3, -4, 12), (0, 2, 20), long, .92)
    return {"rest": REST, "walk": {**mix(REST, air, .1), "s0": (0, 0, REST["s0"][2] + 1.3)}, "glide": glide, "air": air, "hop": mix(REST, air, .4), "fall": spread((-4, -26, -58), (0, -6, 10), (0, 0, 10), long, .7),
            "dive": {**mix(REST, glide, .3), "l0": (-4, -18, -16)}, "sneak": folded(upper=-6, fore=-116, hand=84, sweep=2, tilt=-10, long=(15, 13, 11, 10, 8, 7, 6), reach=5.5),
            "ride": {**mix(REST, air, .34), "l0": (14, -34, -26)}, "swim": folded(upper=-10, fore=-120, hand=82, sweep=-4, tilt=10, reach=6.5),
            "sleep": folded(upper=2, fore=-112, hand=86, sweep=8, tilt=0, depth=(.6, -.7, -.7), reach=4)}


def animations(tables: dict) -> dict:
    """Name -> Bewegung: was in jedem Zustand zur Ruhehaltung im Modell dazukommt."""
    at, calm = poses(tables), 80
    breathe = {"0": (0, wave(1.1, calm), wave(-1.0, calm)), "1": (0, 0, wave(1.4, calm, 25)), "g": (0, 0, wave(-.5, calm, 25)), "p": lambda i: (0, 0, wave(.35 + .12 * i, calm, 40))}
    rise = "math.clamp(0.75 + query.vertical_speed * 0.06, 0.55, 1.15)"          # im Steigen kräftiger, im Sinken sachter
    flap = lambda reach, late: f"{rise} * {wave(reach, BEAT, late)}"  # noqa: E731
    glide = lambda reach, late=0: f"{POWER} * {wave(reach, GLIDE_BEAT, late)}"  # noqa: E731
    flutter = {"0": (0, wave(3, 900), wave(4, 1100)), "1": (0, 0, wave(4, 1000, 60)), "2": (0, 0, wave(5, 1100, 120)), "p": lambda i: (0, 0, wave(1 + .4 * i, 1300, 40 * i))}
    moves = {
        "rest": (REST, breathe),
        # Schritte: Sie schwingen im Takt, öffnen sich ein wenig und wehen nach hinten, weg von den Armen; das Gewicht ist das Lauftempo
        "walk": (at["walk"], {"0": (f"9.0 + 1.5 * {STEP}", "-6.0", f"2.0 * {STEP}"), "1": (0, 0, f"-2.5 * {STEP}"),
                                             "p": lambda i: (0, 0, f"{number(.4 + .25 * i, 2)} * math.cos(query.modified_distance_moved * 76.34)")}),
        "hop": (at["hop"], None),
        # der Schlag: erst der Oberarm, dann mit Verzug Unterarm, Hand und Federn, so läuft er wie eine Welle nach außen
        "air": (at["air"], {"0": (flap(6, 80), flap(-17, 75), flap(25, 0)), "1": (0, flap(-7, 100), flap(13, 55)), "2": (0, flap(-6, 130), flap(13, 95)),
                            "p": lambda i: (0, 0, flap(1.0 + .9 * i, 130))}),
        "fall": (at["fall"], flutter),
        # im Gleiten liegt der Körper waagerecht, deshalb geht der Schlag um y; im Sturz liegen sie halb an und flattern
        "glide": (at["glide"], {"0": (0, glide(20), 0), "1": (0, glide(12, 40), 0), "2": (0, glide(10, 75), 0)}),
        "dive": (at["dive"], {"0": (0, wave(1.5, 1200), 0), "2": (0, 0, wave(2, 1300, 70)), "p": lambda i: (0, 0, wave(.6 + .2 * i, 1400, 50 * i))}),
        "sneak": (at["sneak"], {"0": (0, wave(.8, calm), 0)}),
        "ride": (at["ride"], {**breathe, "0": (wave(1.2, 130), wave(1.5, calm), wave(-1.5, 130, 40))}),
        "swim": (at["swim"], {"0": (wave(3, 277), wave(3, 277, 60), wave(2, 277)), "1": (0, 0, wave(2.5, 277, 40)), "p": lambda i: (0, 0, wave(.8 + .3 * i, 277, 90))}),
        "sleep": (at["sleep"], {"0": (0, 0, wave(-.6, 60))})}
    out = {name: {"loop": True, "bones": motion(pose, REST, extra)} for name, (pose, extra) in moves.items()}
    out["hop"] |= {"loop": "hold_on_last_frame", "animation_length": HOP}
    return out


#: Zustände, die allen anderen vorgehen
FIRST = {"sleep": "query.is_sleeping", "glide": "query.is_gliding", "swim": "query.is_swimming || query.is_crawling", "ride": "query.is_riding"}
LOOSE = "!query.is_on_ground && !query.is_in_water"


def controller(plays: dict, start: str | None = None) -> dict:
    """Welcher Zustand wann gilt; `plays`: Zustand -> was dann läuft. Fehlt einer, gilt weiter „ground“. Die weichen Übergänge macht das Spiel, wie bei seinen
    eigenen Elytren. `start`: So hängt das Teil da, wenn es mitten in der Luft angelegt wird (hop oder air) – sonst finge es jedes Mal gefaltet an."""
    leave, states = {"sneak": "query.is_sneaking", "hop": LOOSE, "air": LOOSE}, {}
    urgent = lambda name: [{k: v} for k, v in FIRST.items() if k in plays and k != name]  # noqa: E731
    if start:
        states["start"] = {"animations": plays[start], "transitions": [*urgent(""), {start: LOOSE}, {"ground": "1.0"}]}
    for name, play in plays.items():
        if name == "ground":
            turns = [{k: leave[k]} for k in ("sneak", "hop" if "hop" in plays else "air") if k in plays]
        elif name == "hop":
            turns = [{"ground": f"!({LOOSE})"}, {"air": "query.all_animations_finished"}]
        else:
            turns = [{"ground": f"!({FIRST.get(name) or leave[name]})"}]
        states[name] = {**({"animations": play} if play else {}), "transitions": [*urgent(name), *turns], "blend_transition": BLENDS.get(name, .3)}
    return {"initial_state": "start" if start else "ground", "states": states}


#: was die Schwingen in jedem Zustand spielen
PLAYS = {"ground": ["rest", {"walk": "math.min(query.modified_move_speed, 1.0)"}], "sneak": ["sneak"], "hop": ["hop"],
         "air": [{"air": f"1.0 - {SINKING}"}, {"fall": SINKING}], "glide": [{"glide": f"1.0 - {DIVE}"}, {"dive": DIVE}],
         "swim": ["swim"], "ride": ["ride"], "sleep": ["sleep"]}
#: Dauer der Übergänge aus einem Zustand hinaus (Sekunden)
BLENDS = {"ground": .25, "sneak": .2, "hop": .35, "air": .35, "glide": .35}

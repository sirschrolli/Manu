"""Vom abgetasteten Java-Modell zu Bedrock: Geometrie und Bewegungen.

Maße: In Java zeigt y nach unten und der Boden liegt bei 24; in Bedrock zeigt y nach oben und der Boden liegt bei 0. x und z und alle Winkel
(Grad statt Bogenmaß, gleiche Reihenfolge) bleiben, wie sie sind – vergleiche den rechten Arm des Spielers: Drehpunkt (-5, 2, 0) dort,
(-5, 22, 0) hier. Ein Teil darf sich in Java gegenüber seiner Ruhe verschieben; in Bedrock ist das der Kanal „position“."""
import math

import numpy as np

EPS = 1e-3


def rnd(v, n=3):
    v = round(float(v), n)
    return int(v) if v == int(v) else v


def vec(*v, n=3):
    return [rnd(x, n) for x in v]


# ------------------------------------------------------------------------------------------- Geometrie


def cube(raw, pivot, size, single=False):
    """Ein Quader. Wo die Textur wie gewohnt abgewickelt ist, genügt ihre Ecke; sonst (und mit `single` immer) steht jede Seite einzeln da."""
    tw, th = size
    lo, hi = np.array(raw["min"], float), np.array(raw["max"], float)
    w, h, d = hi - lo
    faces = {}
    for f in raw["faces"]:
        v = np.array(f["v"], float)
        v[:, 3] *= tw
        v[:, 4] *= th
        # Seite an ihrer Ebene erkennen (die Normale dreht sich bei gespiegelten Quadern mit)
        spread = v[:, :3].max(0) - v[:, :3].min(0)
        axis = int(np.argmin(spread))
        side = v[0, axis] < (lo[axis] + hi[axis]) / 2
        if hi[axis] - lo[axis] < EPS and "n" in f:
            # Flache Quader (Flughäute, Flossen, Haare): Vorder- und Rückseite liegen in derselben Ebene, nur die Normale unterscheidet sie
            normal = np.array(f["n"], float)
            if abs(normal[axis]) < 0.5:
                axis = int(np.argmax(np.abs(normal)))
                side = v[0, axis] < (lo[axis] + hi[axis]) / 2
            else:
                side = normal[axis] < 0
        name = [("x-", "x+"), ("y-", "y+"), ("z-", "z+")][axis][0 if side else 1]
        faces[name] = v
    if not faces:
        return None
    grown = np.concatenate(list(faces.values()))
    grow = [None, None, None]          # Wuchs je Achse, nach außen positiv; Java verkleinert viele Quader (negativ), oft je Achse verschieden
    for axis in range(3):
        for sign, edge, pick in (("-", lo, np.min), ("+", hi, np.max)):
            if "xyz"[axis] + sign in faces or len(faces) >= 3:
                shift = pick(grown[:, axis]) - edge[axis]
                grow[axis] = shift if sign == "+" else -shift
                break
    known = [g for g in grow if g is not None]
    even = not known or max(known) - min(known) < 5e-3
    inflate = known[0] if known and even else 0.0
    if not even:
        g = np.array([x or 0.0 for x in grow])
        lo, hi = lo - g, hi + g
    out = {"origin": vec(pivot[0] + lo[0], 24 - (pivot[1] + hi[1]), pivot[2] + lo[2]), "size": vec(*(hi - lo))}
    if abs(inflate) > EPS:
        out["inflate"] = rnd(inflate)

    def at(name, **want):
        """Texturstelle der Ecke einer Seite: at("z-", x=0, y=0) – 0 ist der kleinere Wert der Achse."""
        v = faces[name]
        for row in v:
            if all((row["xyz".index(a)] > (v[:, "xyz".index(a)].min() + v[:, "xyz".index(a)].max()) / 2) == bool(s) for a, s in want.items()):
                return row[3], row[4]
        return v[0, 3], v[0, 4]

    whole = all(abs(x - round(x)) < EPS for x in (w, h, d))
    if len(faces) == 6 and whole and even and not single:          # (bei krummen Maßen rundet Bedrock die Abwicklung ab – dann lieber jede Seite einzeln)
        (ul, vt), (ur, vb) = at("z-", x=0, y=0), at("z-", x=1, y=1)
        mirror = ul > ur + EPS
        u0, v0 = min(ul, ur) - d, vt - d
        # stimmt die ganze Abwicklung? (linke Spalte ist die Seite x-, bei Spiegelung x+)
        first = at("x+" if mirror else "x-", z=1, y=0)
        top = at("y-", x=0 if not mirror else 1, z=1)
        if abs(first[0] - u0) < .02 and abs(first[1] - vt) < .02 and abs(top[0] - (u0 + d)) < .02 and abs(top[1] - v0) < .02 \
                and abs(u0 - round(u0)) < .02 and abs(v0 - round(v0)) < .02 and abs(vb - vt - h) < .02:
            out["uv"] = [int(round(u0)), int(round(v0))]
            if mirror:
                out["mirror"] = True
            return out
    # Einzelne Seiten: Oben beginnt Bedrock an der Ecke (x klein, z groß), unten an (x klein, z klein) – so schreibt auch Mojang gewöhnliche
    # Abwicklungen aus. (Andersherum stünden beide Flächen um 180° gedreht.)
    uv = {}
    for name, bed, start, end in (("z-", "north", dict(x=0, y=0), dict(x=1, y=1)), ("z+", "south", dict(x=1, y=0), dict(x=0, y=1)),
                                  ("x-", "east", dict(z=1, y=0), dict(z=0, y=1)), ("x+", "west", dict(z=0, y=0), dict(z=1, y=1)),
                                  ("y-", "up", dict(x=0, z=1), dict(x=1, z=0)), ("y+", "down", dict(x=0, z=0), dict(x=1, z=1))):
        if name in faces:
            if np.sort(faces[name][:, :3].max(0) - faces[name][:, :3].min(0))[1] < EPS:
                continue                      # (nur eine Linie: die schmale Seite eines flachen Quaders)
            (us, vs), (ue, ve) = at(name, **start), at(name, **end)
            uv[bed] = {"uv": vec(us, vs), "uv_size": vec(ue - us, ve - vs)}
    out["uv"] = uv
    return out


def geometry(name, parts, size, rename=None, locators=None, drop=()):
    """`parts` wie im Export. Gibt die Geometriedatei zurück und je Teil seinen Drehpunkt (Java-Maße)."""
    rename = rename or {}
    pivots, bones = {}, []
    lo, hi = np.full(3, 1e9), np.full(3, -1e9)
    for part in parts:
        parent = part.get("parent")
        base = pivots.get(parent, np.zeros(3))
        pivot = base + np.array(part["at"], float)
        pivots[part["name"]] = pivot
        if part["name"] in drop:
            continue
        bone = {"name": rename.get(part["name"], part["name"]), "pivot": vec(pivot[0], 24 - pivot[1], pivot[2])}
        if parent is not None:
            bone["parent"] = rename.get(parent, parent)
        if any(abs(r) > 1e-4 for r in part["rot"]):
            bone["rotation"] = vec(*(math.degrees(r) for r in part["rot"]))
        cubes = [] if part.get("skip") else [c for c in (cube(raw, pivot, size) for raw in part["cubes"]) if c]
        for c in cubes:
            lo, hi = np.minimum(lo, c["origin"]), np.maximum(hi, np.array(c["origin"]) + c["size"])
        if cubes:
            bone["cubes"] = cubes
        if locators and part["name"] in locators:
            bone["locators"] = locators[part["name"]]
        bones.append(bone)
    if lo[0] > hi[0]:
        lo, hi = np.zeros(3), np.full(3, 16.0)
    reach = max(abs(lo[0]), abs(hi[0]), abs(lo[2]), abs(hi[2]))
    return {"format_version": "1.12.0", "minecraft:geometry": [{"description": {
        "identifier": name, "texture_width": size[0], "texture_height": size[1],
        # großzügig: Was schwingt, darf nicht am Bildrand verschwinden
        "visible_bounds_width": rnd(max(1.5, reach / 8 * 1.6), 1), "visible_bounds_height": rnd(max(1.5, (hi[1] - min(0, lo[1])) / 16 * 1.5), 1),
        "visible_bounds_offset": [0, rnd(max(0.5, hi[1] / 32), 2), 0]}, "bones": bones}]}, pivots


# ------------------------------------------------------------------------------------------- Bewegungen

ROT, POS, SCALE = ("rx", "ry", "rz"), ("x", "y", "z"), ("sx", "sy", "sz")


def _track(channels, names, count, rest):
    """Drei Kanäle als Feld (count, 3) in Bedrock-Maßen oder None, wenn nichts davon vorkommt."""
    if not any(n in channels for n in names):
        return None
    out = np.zeros((count, 3))
    for i, n in enumerate(names):
        v = channels.get(n, rest)
        out[:, i] = v if not isinstance(v, list) else np.array(v[:count], float)
    if names is ROT:
        out = np.degrees(out)
    elif names is POS:
        out[:, 1] *= -1
    return out


def tracks(series, count):
    """Aus einer abgetasteten Reihe je Teil: { teil: { "rotation": Feld, "position": …, "scale": … } }."""
    out = {}
    longest = max((len(v) for c in series.values() if isinstance(c, dict) for v in c.values() if isinstance(v, list)), default=count)
    count = min(count, longest)
    for part, channels in series.items():
        if part.startswith("_") or not isinstance(channels, dict):
            continue
        entry = {}
        for key, names, rest in (("rotation", ROT, 0.0), ("position", POS, 0.0), ("scale", SCALE, 1.0)):
            t = _track(channels, names, count, rest)
            if key == "scale" and isinstance(channels.get("v"), list):
                shown = (np.array(channels["v"][:count], float) > 0.9).astype(float)[:, None]
                t = (np.ones((count, 3)) if t is None else t) * shown
            if t is not None:
                entry[key] = t
        if entry:
            out[part] = entry
    return out


def minus(a, b):
    """Bewegung `a` ohne den Anteil von `b` (beides tracks); Maßstab wird geteilt."""
    out = {}
    for part in set(a) | set(b):
        entry = {}
        for key in ("rotation", "position", "scale"):
            x, y = a.get(part, {}).get(key), b.get(part, {}).get(key)
            if x is None and y is None:
                continue
            rest = 1.0 if key == "scale" else 0.0
            n = len(x) if x is not None else None
            if x is None:
                n = max(len(t) for p in a.values() for t in p.values()) if a else len(y)
                x = np.full((n, 3), rest)
            if y is None:
                y = np.full((1, 3), rest)
            y = y[:n] if len(y) >= n else np.repeat(y[:1], n, 0)
            d = x / np.where(np.abs(y) < 1e-6, 1.0, y) if key == "scale" else x - y
            if np.abs(d - rest).max() > (0.004 if key != "rotation" else 0.05):
                entry[key] = d
        if entry:
            out[part] = entry
    return out


def _simplify(times, values, tolerance):
    """Weglassen, was auf der Geraden zwischen seinen Nachbarn liegt (Douglas-Peucker über die drei Kanäle)."""
    keep = {0, len(times) - 1}
    stack = [(0, len(times) - 1)]
    while stack:
        a, b = stack.pop()
        if b - a < 2:
            continue
        f = ((times[a + 1:b] - times[a]) / (times[b] - times[a]))[:, None]
        off = np.abs(values[a + 1:b] - (values[a] + (values[b] - values[a]) * f)).max(1)
        i = int(np.argmax(off))
        if off[i] > tolerance:
            keep.add(a + 1 + i)
            stack += [(a, a + 1 + i), (a + 1 + i, b)]
    return sorted(keep)


def keyframes(times, values, kind):
    tolerance = {"rotation": 0.6, "position": 0.06, "scale": 0.01}[kind]
    if np.abs(values - values[0]).max() < tolerance / 3:
        return vec(*values[0], n=2 if kind == "rotation" else 3)
    keep = _simplify(times, values, tolerance)
    return {f"{times[i]:.4g}": vec(*values[i], n=2 if kind == "rotation" else 3) for i in keep}


def clip(moves, times, rename=None):
    """Bewegung als „bones“ einer Bedrock-Animation."""
    rename = rename or {}
    bones = {}
    for part, entry in moves.items():
        bone = {kind: keyframes(times, values, kind) for kind, values in entry.items()}
        bones[rename.get(part, part)] = bone
    return bones


# ---- Stehen: Summen von Sinuskurven werden wieder zu Formeln

#: Ab so viel Grad in der aufgezeichneten Zeit gilt eine gleichmäßige Drehung als endlos
TURNING = 45


def _fit(values, dt, tolerance, most=3):
    """Zerlegt eine Reihe in Mittelwert und bis zu drei Sinuskurven: (mittel, [(kreisfrequenz, a, b)…], tempo) oder None. Was sich ohne Ende dreht
    (Räder, Kronen, kreisende Splitter), bekommt dazu ein Tempo – als Schleife schnellte es sonst alle zwölf Sekunden zurück. Die Frequenzen werden
    gemeinsam nachgezogen (Gauß-Newton), bis sie genau stimmen: Schon ein Promille daneben gäbe es eine zweite, fast gleiche Welle, die den Fehler nur
    in den 24 aufgezeichneten Sekunden aufhebt – nach Minuten schlägt der Falter dann doppelt so weit oder gar nicht mehr."""
    t = np.arange(len(values)) * dt
    bin_ = 2 * math.pi / (len(t) * dt)
    speed = float(np.polyfit(t, values, 1)[0]) if len(t) > 2 else 0.0
    turns = tolerance >= 0.5 and abs(speed) * t[-1] >= TURNING
    base = [np.ones_like(t)] + ([t] if turns else [])
    k, freq = len(base), []

    def solve(freq):
        m = np.column_stack(base + [f(q * t) for q in freq for f in (np.sin, np.cos)])
        c, *_ = np.linalg.lstsq(m, values, rcond=None)
        return m, c, values - m @ c

    m, c, rest = solve(freq)
    if not turns:
        c, rest = np.array([values.mean()]), values - values.mean()
    for _ in range(most):
        if np.abs(rest).max() < tolerance:
            break
        n = len(rest) * 8
        power = np.abs(np.fft.rfft(rest * np.hanning(len(rest)), n))
        power[:3] = 0
        freq = freq + [2 * math.pi * int(np.argmax(power)) / (n * dt)]
        m, c, rest = solve(freq)
        for _ in range(20):
            slopes = [t * (c[k + 2 * i] * np.cos(q * t) - c[k + 1 + 2 * i] * np.sin(q * t)) for i, q in enumerate(freq)]
            move = np.linalg.lstsq(np.column_stack([m] + slopes), values, rcond=None)[0][-len(freq):]
            move = np.clip(move, -bin_ / 4, bin_ / 4)
            for _ in range(6):
                near = [max(q + float(x), bin_ * 3 / 8) for q, x in zip(freq, move)]
                better = solve(near)
                if better[2] @ better[2] <= rest @ rest:
                    break
                move = move / 2
            else:
                break
            freq, (m, c, rest) = near, better
            if np.abs(move).max() < 1e-7:
                break
    waves = [(q, float(c[k + 2 * i]), float(c[k + 1 + 2 * i])) for i, q in enumerate(freq)]
    # Wellen, die viel größer sind als das Aufgezeichnete, heben sich nur in diesem Stück auf (einmaliges Hinlegen, kein Schwingen)
    if np.abs(rest).max() >= tolerance * 1.05 or sum(math.hypot(a, b) for _, a, b in waves) > 1.5 * np.ptp(values):
        return None
    return float(c[0]), waves, float(c[1]) if turns else 0.0


def _formula(mean, waves, speed, digits):
    parts = [f"query.life_time*{rnd(speed, 2)}"] if speed else []
    parts += [f"{rnd(mean, digits)}"] if abs(mean) > 10 ** -digits / 2 or not waves and not parts else []
    for w, a, b in waves:
        amplitude, phase = math.hypot(a, b), math.degrees(math.atan2(b, a))
        # (zweimal gerundet: Zwei Reihen mit derselben Frequenz sollen dieselbe Zahl bekommen, auch wenn sie genau zwischen zwei Hundertsteln liegt)
        parts.append(f"{rnd(amplitude, digits)}*math.sin(query.life_time*{rnd(round(math.degrees(w), 4), 2)}+{rnd(phase % 360, 1)})")
    return "+".join(parts)


def idle(series, ticks=480, rename=None):
    """Das Stehen: wo es geht als Formel über query.life_time (läuft endlos ohne Naht), sonst als Schleife. Gibt (bones, länge) zurück."""
    rename = rename or {}
    moves = tracks(series, ticks)
    bones, length = {}, None
    ticks = max((len(v) for e in moves.values() for v in e.values()), default=ticks)
    loop = 240 if ticks > 240 else max(20, ticks - 1)
    for part, entry in moves.items():
        bone = {}
        for kind, values in entry.items():
            digits = 2 if kind == "rotation" else 3
            tolerance = {"rotation": 0.5, "position": 0.05, "scale": 0.008}[kind]
            if kind == "rotation":          # (manche zählt Java nur bis zu einer vollen Drehung)
                values = np.degrees(np.unwrap(np.radians(values), axis=0))
            formulas = []
            for i in range(3):
                v = values[:, i]
                if np.abs(v - v.mean()).max() < tolerance / 4:
                    formulas.append(rnd(v.mean(), digits))
                    continue
                fit = _fit(v, 0.05, tolerance)
                if fit is None:
                    formulas = None
                    break
                formulas.append(_formula(*fit, digits))
            if formulas is not None:
                if any(isinstance(f, str) or abs(f - (1 if kind == "scale" else 0)) > 1e-3 for f in formulas):
                    bone[kind] = formulas
            else:
                # keine glatten Kurven (Zucken, Blinzeln): zwölf Sekunden Schleife, das Ende weich in den Anfang geblendet
                looped = values[:loop + 1].copy()
                if kind == "rotation":      # ganze Drehungen mehr sieht man am Ende nicht
                    ahead = looped[-1] - looped[0]
                    looped -= np.linspace(0, 1, len(looped))[:, None] * np.where(np.abs(ahead) > 180, ahead - 360 * np.round(ahead / 360), 0)
                blend = np.linspace(0, 1, 21)[:, None]
                end = looped[0] + (360 * np.round((looped[-1] - looped[0]) / 360) if kind == "rotation" else 0)
                looped[loop - 20:loop + 1] = looped[loop - 20:loop + 1] * (1 - blend) + end * blend
                bone[kind] = keyframes(np.arange(loop + 1) * 0.05, looped, kind)
                length = loop * 0.05
        if bone:
            bones[rename.get(part, part)] = bone
    return bones, length


# ---- Gehen


def walk(series, rest, samples=128, way=37.699112, rename=None):
    """Ein Schrittzyklus über den Weg (query.modified_distance_moved), abzüglich der Ruhe. Gibt (bones, länge des Zyklus) zurück."""
    moves = minus(tracks(series, samples), {p: {k: v[:1] for k, v in e.items()} for p, e in tracks(rest, 480).items()})
    if not moves:
        return {}, 0
    # kürzeste Periode, die für alle Teile stimmt
    period = samples
    for divide in (8, 4, 2):
        n = samples // divide
        if all(np.abs(v - np.roll(v, n, 0)).max() < (1.2 if k == "rotation" else 0.12 if k == "position" else 0.02) for e in moves.values() for k, v in e.items()):
            period = n
            break
    times = np.arange(period + 1) * (way / samples)
    closed = {p: {k: np.concatenate([v[:period], v[:1]]) for k, v in e.items()} for p, e in moves.items()}
    return clip(closed, times, rename), rnd(period * way / samples, 4)


def look(yaw, pitch, rest, rename=None):
    """Kopf und alles, was mitschaut: Anteil je Grad Blickrichtung."""
    rename = rename or {}
    bones = {}
    for series, query in ((pitch, "query.target_x_rotation"), (yaw, "query.target_y_rotation")):
        t = tracks(series, 3)
        for part, entry in t.items():
            r = entry.get("rotation")
            if r is None or len(r) < 3:
                continue
            slope = (r[2] - r[0]) / 60.0
            for axis in range(3):
                if abs(slope[axis]) > 0.02:
                    bone = bones.setdefault(rename.get(part, part), {"rotation": [0, 0, 0]})["rotation"]
                    term = f"{query}*{rnd(slope[axis])}" if abs(slope[axis] - 1) > 0.01 else query
                    bone[axis] = term if bone[axis] == 0 else f"{bone[axis]}+{term}"
    return bones


def swing(series, rest, rename=None):
    """Der Hieb über variable.attack_time (0..1)."""
    moves = minus(tracks(series, 21), {p: {k: v[:1] for k, v in e.items()} for p, e in tracks(rest, 480).items()})
    return clip(moves, np.arange(21) / 20.0, rename)


def gesture(run, rest, ticks=240, rename=None):
    """Eine Bewegung mit Anfang und Ende (Biss, Stampfer …). Gibt (bones, dauer in Sekunden) zurück."""
    moves = minus(tracks(run, ticks), tracks(rest, ticks))
    last = 0
    for e in moves.values():
        for k, v in e.items():
            still = 1.0 if k == "scale" else 0.0
            busy = np.nonzero(np.abs(v - still).max(1) > (0.4 if k == "rotation" else 0.04 if k == "position" else 0.01))[0]
            if len(busy):
                last = max(last, int(busy[-1]))
    if last < 2:
        return {}, 0
    n = min(max(len(v) for e in moves.values() for v in e.values()), last + 3)
    cut = {p: {k: v[:n] for k, v in e.items()} for p, e in moves.items()}
    return clip(cut, np.arange(n) * 0.05, rename), rnd((n - 1) * 0.05)


def pose(series, rest, index=0, count=1, rename=None):
    """Eine stehende Haltung (sitzt, kniet …) als Unterschied zur Ruhe."""
    t = {p: {k: v[index:index + 1] for k, v in e.items()} for p, e in tracks(series, count).items()}
    moves = minus(t, {p: {k: v[:1] for k, v in e.items()} for p, e in tracks(rest, 480).items()})
    return clip(moves, np.zeros(1), rename)

"""Die Herrscher und Truppen der Reiche, wie sie in Java seit 2.0 aussehen und sich bewegen – das Werkzeug dafür: liest ihre Modelle
(client/model/geom/*Geometry.java, assets/…/troop/*.geo) und ihre Bewegungen (assets/…/ruler/*.moves, siehe tools/entitygen/rulers/export.py) und macht
daraus Geometrie und Animationen für Bedrock.

- In der .moves-Datei steht je Bild (vierzig in der Sekunde) die ganze Haltung: die Drehung jedes gesteuerten Knochens, nicht der Unterschied zu seiner Ruhe.
  Bedrock mischt zwei Bewegungen, indem es ihre Winkel zusammenzählt; bei großen Winkeln käme dazwischen Unsinn heraus. Darum hängt jeder gesteuerte Knochen an
  einem Halter („arm_r_0“), der seine Drehung im Stand schon hat, und in der Bewegung steht nur, was davon abweicht (`stance`, `rigged`).
- Umhang, Haar und Bart rechnet das Java-Spiel beim Zeichnen. Hier schwingen sie schon in der Bewegung: Der Stoff wird dafür einmal durchgerechnet
  (`bake`, dieselbe Rechnung wie RulerAnimator.swing), bei Schleifen so lange, bis er sich wiederholt.
- Schlüsselbilder stehen nur dort, wo die Gerade dazwischen mehr als `TURN` Grad (Stoff: `SWAY`) neben der wirklichen Drehung läge."""
import hashlib
import inspect
import json
import math
import os
import re
import struct
import tempfile
from pathlib import Path

import numpy as np

from . import rig
from .rig import rnd



#: Erlaubte Abweichung zwischen zwei Schlüsselbildern: Glieder (Grad), Stoff und Haar (Grad), Orte (Einheiten)
TURN, SWAY, SHIFT = 1.6, 3.0, 0.08
MAGIC = 0x4B524C32
GRAVITY = 16 * 14.0
SWING_LIMIT, SWING_MORE = 56.0, 9.0


# ------------------------------------------------------------------------------------------- Lesen


class _In:
    def __init__(self, raw):
        self.raw, self.at = raw, 0

    def take(self, fmt, size):
        out = struct.unpack_from(">" + fmt, self.raw, self.at)
        self.at += size
        return out

    def byte(self):
        return self.take("b", 1)[0]

    def ubyte(self):
        return self.take("B", 1)[0]

    def ushort(self):
        return self.take("H", 2)[0]

    def floats(self, n):
        return self.take(f"{n}f", 4 * n)

    def shorts(self, n):
        out = np.frombuffer(self.raw, ">i2", n, self.at).astype(float)
        self.at += 2 * n
        return out

    def text(self):
        n = self.ushort()
        self.at += n
        return self.raw[self.at - n:self.at].decode()


class Motion:
    """Alle Bewegungen einer Kampfart: bones [(Name, Elternnummer, Drehpunkt)], chains, whole/broken (Knochen je Phase), clips {Name: Clip}."""

    def __init__(self, path):
        r = _In(path.read_bytes())
        if r.take("i", 4)[0] != MAGIC:
            raise ValueError(f"keine Bewegungen: {path}")
        self.name, self.bones, moved = r.text(), [], []
        for _ in range(r.ubyte()):
            name, parent, pivot, number = r.text(), r.byte(), r.floats(3), r.byte()
            self.bones.append((name, parent, np.array(pivot)))
            if number >= 0:
                moved.append((number, name))
        moved = [name for _, name in sorted(moved)]
        self.whole, self.broken = ([r.text() for _ in range(r.ubyte())] for _ in range(2))
        self.trails = [(self.bones[r.ubyte()][0], r.floats(6), r.ubyte()) for _ in range(r.ubyte())]
        self.chains = []
        for _ in range(r.ubyte()):
            parent, phases = r.ubyte(), r.ubyte()
            links = [(r.text(), r.floats(7)) for _ in range(r.ubyte())]
            self.chains.append((parent, phases, links, r.floats(8)))
        self.clips = {}
        for _ in range(r.ushort()):
            clip = Clip(r, self.bones, moved)
            self.clips[clip.name] = clip
        if r.at != len(r.raw):
            raise ValueError(f"{path}: {len(r.raw) - r.at} Bytes übrig")


class Clip:
    def __init__(self, r, bones, moved):
        self.name, (self.ticks,), self.loop, (self.stride,) = r.text(), r.floats(1), r.ubyte() == 1, r.floats(1)
        self.frames = r.ushort()
        self.hides = [(r.text(), *r.floats(2)) for _ in range(r.ubyte())]
        self.turn, self.shift = {}, {}
        for name, _, _ in bones:
            n = self.frames if r.ubyte() else 1
            q = r.shorts(4 * n).reshape(-1, 4) / 32767
            self.turn[name] = matrices(q / np.linalg.norm(q, axis=1, keepdims=True))
        for name in moved:
            n = self.frames if r.ubyte() else 1
            self.shift[name] = r.shorts(3 * n).reshape(-1, 3) / 512

    @property
    def seconds(self):
        return self.ticks / 20


# ------------------------------------------------------------------------------------------- Drehungen


def matrices(q):
    x, y, z, w = q.T
    return np.stack([np.stack([1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)], -1), np.stack([2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)], -1),
                     np.stack([2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)], -1)], -2)


def turned(e):
    """Drehmatrizen zu Winkeln (x, y, z) im Bogenmaß: erst um x, dann y, dann z – wie ModelPart und Bedrock."""
    x, y, z = np.asarray(e, float).reshape(-1, 3).T
    cx, sx, cy, sy, cz, sz = np.cos(x), np.sin(x), np.cos(y), np.sin(y), np.cos(z), np.sin(z)
    return np.stack([np.stack([cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx], -1), np.stack([sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx], -1),
                     np.stack([-sy, cy * sx, cy * cx], -1)], -2)


def angles(m):
    """Winkel zu Drehmatrizen, von Bild zu Bild ohne Sprung (jede Drehung hat zwei Schreibweisen und beliebig viele volle Umdrehungen)."""
    y = np.arcsin(np.clip(-m[:, 2, 0], -1, 1))
    x, z = np.arctan2(m[:, 2, 1], m[:, 2, 2]), np.arctan2(m[:, 1, 0], m[:, 0, 0])
    ways = np.stack([np.stack([x, y, z], -1), np.stack([x + math.pi, math.pi - y, z + math.pi], -1)], 1)
    out, last = np.zeros((len(m), 3)), np.zeros(3)
    for i, way in enumerate(ways):
        near = way + np.round((last - way) / (2 * math.pi)) * 2 * math.pi
        last = out[i] = near[np.argmin(np.abs(near - last).sum(1))]
    return out


def apart(a, b):
    """Winkel zwischen Drehungen, in Grad."""
    return np.degrees(np.arccos(np.clip((np.einsum("nij,nij->n", a, b) - 1) / 2, -1, 1)))


def _thin(t, count, off_between):
    """Nummern der Bilder, die bleiben: Dazwischen liegt nichts weiter daneben als erlaubt (`off_between(a, b, f)` gibt die Abweichungen geteilt durch die Grenze)."""
    keep, stack = {0, count - 1}, [(0, count - 1)]
    while stack:
        a, b = stack.pop()
        if b - a < 2:
            continue
        off = off_between(a, b, ((t[a + 1:b] - t[a]) / (t[b] - t[a]))[:, None])
        i = int(np.argmax(off))
        if off[i] > 1:
            keep.add(a + 1 + i)
            stack += [(a, a + 1 + i), (a + 1 + i, b)]
    return sorted(keep)


def _stamp(t):
    return f"{t:.3f}".rstrip("0").rstrip(".") or "0"


def turning(t, m, limit):
    """Kanal „rotation“ zu einer Reihe von Drehungen (oder None: ungedreht)."""
    if len(m) == 1 or apart(m, np.repeat(m[:1], len(m), 0)).max() < limit / 4:
        out = [rnd(v, 1) for v in np.degrees(angles(m[:1])[0])]
        return None if out == [0, 0, 0] else out
    e = angles(m)
    keep = _thin(t, len(m), lambda a, b, f: apart(turned(e[a] + (e[b] - e[a]) * f), m[a + 1:b]) / limit)
    out = {_stamp(t[i]): [rnd(v, 1) for v in np.degrees(e[i])] for i in keep}
    # Hat er sich dabei einmal um sich selbst gedreht, steht er am Ende bei 360 Grad: dieselbe Haltung, aber beim Übergang in die nächste drehte er sich zurück
    last = angles(m[-1:])[0]
    if np.degrees(np.abs(e[-1] - last)).max() > 90:
        out[_stamp(t[-1])] = {"pre": out[_stamp(t[-1])], "post": [rnd(v, 1) for v in np.degrees(last)]}
    return out


def moving(t, v, limit=SHIFT):
    """Kanal „position“ (Java-Maße hinein, Bedrock-Maße heraus)."""
    v = v * [1, -1, 1]
    if len(v) == 1 or np.abs(v - v[0]).max() < limit / 2:
        out = [rnd(x, 2) for x in v[0]]
        return None if out == [0, 0, 0] else out
    keep = _thin(t, len(v), lambda a, b, f: np.abs(v[a + 1:b] - (v[a] + (v[b] - v[a]) * f)).max(1) / limit)
    return {_stamp(t[i]): [rnd(x, 2) for x in v[i]] for i in keep}


# ------------------------------------------------------------------------------------------- Umhang, Haar, Bart


def places(motion, clip):
    """Wo jeder gesteuerte Knochen in jedem Bild ist: Drehungen (Bild, Knochen, 3, 3) und Orte (Bild, Knochen, 3)."""
    n, turns, spots = clip.frames, [], []
    whole = lambda v: np.repeat(v, n, 0) if len(v) == 1 else v
    for name, parent, pivot in motion.bones:
        r, p = whole(clip.turn[name]), np.repeat(pivot[None], n, 0)
        if name in clip.shift:
            p = p + whole(clip.shift[name])
        if parent >= 0:
            p = np.einsum("nij,nj->ni", turns[parent], p) + spots[parent]
            r = np.einsum("nij,njk->nik", turns[parent], r)
        turns.append(r)
        spots.append(p)
    return np.stack(turns, 1), np.stack(spots, 1)


class Cloth:
    """Gedachte Gewichte an den Enden der Glieder: bleiben zurück, schwingen aus, hängen senkrecht (RulerAnimator.swing, tools/entitygen/rulers/cloth.py)."""

    def __init__(self, chains):
        self.chains, self.state, self.time = chains, {}, 0.0

    def step(self, turns, spots, dt, shift):
        out = {}
        self.time += dt
        for number, (parent, _, links, (pitch0, pitch1, roll0, roll1, stiff, drag, weight, wind)) in enumerate(self.chains):
            r, base, before, now = turns[parent], spots[parent] + shift, self.state.get(number), []
            lean = math.degrees(math.acos(max(-1.0, min(1.0, float(r[1, 1]))))) + 5                  # lehnt sich der Leib selbst weiter vor, liegt der Stoff auf ihm
            for i, (bone, (x, y, z, rx, ry, rz, length)) in enumerate(links):
                base = base + r @ np.array([x, y, z])
                rest = turned(np.radians([rx, ry, rz]))[0]
                hang = r @ rest
                if before is None:
                    q = old = base + hang @ np.array([0, length, 0.0])
                else:
                    old, older = before[i]
                    gust = np.array([math.sin(self.time * 1.7 + number + i * 0.7), 0, math.sin(self.time * 2.3 + number * 1.3 + i * 0.5)]) * wind * 16 * 1.2
                    q = old + (old - older) * (1 - drag) ** (dt * 40) + (np.array([0, GRAVITY * weight, 0]) + gust) * dt * dt
                d = q - base
                far = np.linalg.norm(d)
                d = d / far if far > 1e-6 else hang[:, 1]
                limit, side = math.radians(min(180.0, max(SWING_LIMIT + SWING_MORE * i, lean))), math.hypot(d[0], d[2])
                if side > 1e-4 and d[1] < math.cos(limit):
                    d = np.array([d[0] / side * math.sin(limit), math.cos(limit), d[2] / side * math.sin(limit)])
                lo = hang.T @ d
                px, pz = math.degrees(math.asin(max(-1.0, min(1.0, lo[2])))), math.degrees(math.atan2(-lo[0], lo[1]))
                if abs(pz) > 90:                                                                       # nach oben geklappt
                    pz, px = math.copysign(180 - abs(pz), pz), math.copysign(180 - abs(px), px)
                back = (1 - stiff) ** (dt * 40)
                px, pz = max(pitch0, min(pitch1, px * back)), max(roll0, min(roll1, pz * back))
                local = rest @ turned(np.radians([px, 0, pz]))[0]
                r = r @ local
                now.append((base + r @ np.array([0, length, 0.0]), old))
                out[bone] = local
            self.state[number] = now
        return out


def bake(motion, clip, chains):
    """Der Stoff zu einer Bewegung: { Glied: Drehungen (Bild, 3, 3) }."""
    if not chains:
        return {}
    turns, spots = places(motion, clip)
    n, cloth, dt = clip.frames, Cloth(chains), 1 / 40
    out = {bone: np.zeros((n, 3, 3)) for _, _, links, _ in chains for bone, _ in links}
    if clip.loop and n > 2:
        rounds = max(3, math.ceil(100 / n))                                                          # zweieinhalb Sekunden genügen, bis er sich wiederholt
        for turn in range(rounds):
            for f in range(n - 1):
                for bone, m in cloth.step(turns[f], spots[f], dt, np.array([0, 0, -clip.stride * 16 * (turn + f / (n - 1))])).items():
                    out[bone][f] = m
        for m in out.values():
            m[n - 1] = m[0]
    else:
        for _ in range(40):
            cloth.step(turns[0], spots[0], dt, np.zeros(3))
        for f in range(n):
            for bone, m in cloth.step(turns[f], spots[f], dt, np.zeros(3)).items():
                out[bone][f] = m
    return out


# ------------------------------------------------------------------------------------------- Heraus
#: Bewegungen, bei denen er weitergeht: oben die Deckung, unten der Gang (RulerAnimator.guards, overlay)
GUARDS = re.compile(r"wall|parade|abwehr|stemmt|laedt|schildwall|trommelt.*|spannt.*")
LEGS = re.compile(r"hips|thigh.*|shin.*|foot.*|skirt.*|tasset.*")


def stance(motion, clip="steht") -> dict:
    """Die Drehung im Stand, für jeden gesteuerten Knochen und jedes wehende Glied."""
    out = {name: motion.clips[clip].turn[name][0] for name, _, _ in motion.bones}
    out.update({bone: turned(np.radians([rx, ry, rz]))[0] for _, _, links, _ in motion.chains for bone, (_, _, _, rx, ry, rz, _) in links})
    return out


def living(motion) -> set:
    """Alles, was sich bewegt: die gesteuerten Knochen, die wehenden Glieder und ihre Halter."""
    names = [name for name, _, _ in motion.bones] + [bone for _, _, links, _ in motion.chains for bone, _ in links]
    return {name + end for name in names for end in ("", "_0")}


def rigged(parts, rest) -> list:
    """Die Teile eines Modells (wie in javageo.parts), bereit für die Bewegungen: Vor jedem Knochen aus `rest` steht sein Halter."""
    out = []
    for p in parts:
        if p["name"] in rest:
            out.append({**p, "name": p["name"] + "_0", "rot": list(angles(rest[p["name"]][None])[0]), "cubes": []})
            out.append({**p, "parent": p["name"] + "_0", "at": [0, 0, 0], "rot": [0, 0, 0]})
        else:
            out.append(p)
    return out


def animation(motion, clip, rest, chains=None, only=None) -> dict:
    """Eine Bewegung für Bedrock. `chains`: diese wehenden Ketten rechnen (sonst alle); `only(knochen)`: nur diese Knochen. Gerechnet wird jede nur einmal (ein paar
    Zehntelsekunden, zusammen Minuten): Danach liegt sie im Zwischenspeicher, bis sich ihr Inhalt oder diese Rechnung ändert."""
    if os.environ.get("KAW_OHNE_VORRAT"):
        return _animation(motion, clip, rest, chains, only)
    mark = hashlib.sha256("".join(inspect.getsource(f) for f in (matrices, turned, angles, apart, _thin, _stamp, turning, moving, places, Cloth, bake, _animation)).encode()
                          + repr((TURN, SWAY, SHIFT, GRAVITY, SWING_LIMIT, SWING_MORE)).encode())
    for name, _, _ in motion.bones:
        mark.update(f"{name}{clip.turn[name].shape}{bool(only and not only(name))}".encode() + clip.turn[name].tobytes() + rest[name].tobytes())
    for name, shift in clip.shift.items():
        mark.update(name.encode() + shift.tobytes())
    mark.update(repr((clip.name, clip.ticks, clip.loop, clip.stride, clip.frames, motion.bones, motion.chains if chains is None else chains)).encode())
    file = Path(os.environ.get("KAW_CACHE") or Path(tempfile.gettempdir()) / "kaw_cache") / "reich" / f"{mark.hexdigest()[:24]}.json"
    if file.exists():
        return json.loads(file.read_text())
    out = _animation(motion, clip, rest, chains, only)
    file.parent.mkdir(parents=True, exist_ok=True)
    part = file.with_name(f"{file.name}.{os.getpid()}")
    part.write_text(json.dumps(out, separators=(",", ":")))
    part.replace(file)
    return out


def _animation(motion, clip, rest, chains, only) -> dict:
    t, bones, chains = np.linspace(0, clip.seconds, clip.frames), {}, motion.chains if chains is None else chains

    def put(bone, channel, value):
        if value is not None:
            bones.setdefault(bone, {})[channel] = value
    for name, _, _ in motion.bones:
        if only and not only(name):
            continue
        put(name, "rotation", turning(t, rest[name].T @ clip.turn[name], TURN))
        if name in clip.shift:
            put(name + "_0", "position", moving(t, clip.shift[name]))
    for bone, m in bake(motion, clip, chains).items():
        if not only or only(bone):
            put(bone, "rotation", turning(t, rest[bone].T @ m, SWAY))
    return {**({"loop": True} if clip.loop else {"loop": "hold_on_last_frame"}), "animation_length": rnd(clip.seconds, 3), "bones": bones}


# ------------------------------------------------------------------------------------------- Leuchtspuren
#: So viele Stücke zeichnet jede Klinge höchstens zugleich in die Luft; so lange (Sekunden) steht eines (RulerAnimator.TRAIL_TICKS); so weit (Grad) dreht sich die Klinge
#: höchstens in einem; so schnell (Einheiten je Tick) muss ihre Spitze sein, damit überhaupt etwas leuchtet, und so schnell, damit es ganz hell ist
PIECES, LINGER, ARC, SLOW, FAST = 9, 0.225, 17.0, 5.0, 14.0


def sweeps(motion, clip, scale=1.0, count=None) -> dict:
    """Wo eine Klinge schnell durch die Luft fährt, blitzt für einen Augenblick ihr Weg auf. Java zeichnet dafür ein Band aus den letzten Lagen der Klinge; hier liegt es in
    Stücken schon in der Bewegung: Jedes ist ein flaches Blatt (Knochen spur0, spur1 …, 16 mal 16 Einheiten, die Spitze der Klinge bei x = 0, zum Heft hin -16), das an
    seiner Stelle erscheint, zur Spitze hin schmaler wird und wieder verschwindet. `count`: So viele Klingen haben Blätter im Modell. Gibt die Knochen der Bewegung zurück
    ({} – nichts leuchtet)."""
    if not motion.trails or clip.loop or clip.frames < 4:
        return {}
    turns, spots = places(motion, clip)
    names, out, t = [n for n, _, _ in motion.bones], {}, np.linspace(0, clip.seconds, clip.frames)
    phases = 2 if clip.name.endswith("2") else 3
    for number, (bone, (ax, ay, az, bx, by, bz), phase) in enumerate(motion.trails):
        if not phase & phases:
            continue
        k = names.index(bone)
        a, b = (np.einsum("nij,j->ni", turns[:, k], np.array(p)) + spots[:, k] for p in ((ax, ay, az), (bx, by, bz)))
        step = np.linalg.norm(np.diff(b, axis=0), axis=1) * scale / np.diff(t) / 20                    # Einheiten je Tick
        bright = np.clip((step - SLOW) / (FAST - SLOW), 0, 1)
        blade = (b - a) / np.linalg.norm(b - a, axis=1, keepdims=True)
        pieces, i = [], 0
        while i < len(step):
            if bright[i] < 0.08:
                i += 1
                continue
            j = i + 1
            while j < len(step) and bright[j] >= 0.08 and math.degrees(math.acos(max(-1, min(1, float(blade[i] @ blade[j + 1]))))) < ARC and np.linalg.norm(b[j + 1] - b[i]) < 14:
                j += 1
            pieces.append((i, j, float(bright[i:j].mean())))
            i = j
        ring = [f"spur{number * PIECES + n}" for n in range(PIECES)]
        for bone_ in ring if pieces else ():
            out[bone_] = {"position": {"0": [0, 0, 0]}, "rotation": {"0": [0, 0, 0]}, "scale": {"0": [0, 0, 0]}}
        for n, (i, j, light) in enumerate(pieces):
            x, way = unit(blade[i] + blade[j]), b[j] - b[i]
            z = unit(way - (way @ x) * x)
            m = np.stack([x, np.cross(z, x), z], -1)
            length, wide = float(np.linalg.norm(b[j] - a[j]) + np.linalg.norm(b[i] - a[i])) / 2 * (0.45 + 0.55 * light), float(np.linalg.norm(way)) * 1.12
            middle, start, end = (b[i] + b[j]) / 2, float(t[j]), float(t[j]) + LINGER
            bone_ = out[ring[n % PIECES]]
            before = {c: list(bone_[c].values())[-1] for c in ("position", "rotation")}
            last = {c: v["post"] if isinstance(v, dict) else v for c, v in before.items()}
            shut = float(list(bone_["scale"])[-1])
            if start <= shut:                                                                         # dieses Blatt steht noch: Es verschwindet eben früher
                bone_["scale"].pop(_stamp(shut))
                bone_["scale"][_stamp(start - 0.002)] = [0, 0, 0]
            bone_["position"][_stamp(start)] = {"pre": last["position"], "post": [rnd(middle[0], 2), rnd(24 - middle[1], 2), rnd(middle[2], 2)]}
            bone_["rotation"][_stamp(start)] = {"pre": last["rotation"], "post": [rnd(v, 1) for v in np.degrees(angles(m[None])[0])]}
            full = [rnd(length / 16, 3), 1, rnd(wide / 16, 3)]
            bone_["scale"][_stamp(start)] = {"pre": [0, 0, 0], "post": full}
            bone_["scale"][_stamp(end)] = {"pre": [rnd(full[0] * 0.2, 3), 1, full[2]], "post": [0, 0, 0]}
    if out:                                                                                            # wer hier nichts zeichnet, darf auch nicht herumliegen
        out.update({f"spur{n}": {"scale": [0, 0, 0]} for n in range((count or len(motion.trails)) * PIECES) if f"spur{n}" not in out})
    return out


def unit(v):
    return v / max(1e-9, float(np.linalg.norm(v)))


def blades(name, count) -> dict:
    """Die Blätter für die Leuchtspuren von `count` Klingen."""
    leaf = {"origin": [-16, 0, -8], "size": [16, 0, 16], "uv": {side: {"uv": [0, 0], "uv_size": [16, 16]} for side in ("up", "down")}}
    return {"format_version": "1.12.0", "minecraft:geometry": [{"description": {
        "identifier": name, "texture_width": 16, "texture_height": 16, "visible_bounds_width": 7, "visible_bounds_height": 5, "visible_bounds_offset": [0, 1.5, 0]},
        "bones": [{"name": f"spur{n}", "pivot": [0, 0, 0], "cubes": [leaf]} for n in range(count * PIECES)]}]}

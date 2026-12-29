"""
Prüft, ob eine Waffe (oder ein Schild) in irgendeinem Bild einer Bewegung im Körper steckt – und räumt sie aus dem Weg.

Jeder Quader des Modells wird als gedrehter Kasten im Raum gerechnet; wo sich zwei Kästen schneiden, sagt der Satz von der trennenden
Achse, wie tief und in welche Richtung man die Waffe schieben müsste (:func:`contact`). :func:`clear` schiebt den Griff Bild für Bild
gerade so weit heraus und glättet den Weg, bis nichts mehr durch den Leib geht.

    python3 -m entitygen.rulers.durchdringung harald [Bewegung …]      (im Ordner tools)
"""
from __future__ import annotations

import sys

import numpy as np

from ..geometry import Model
from ..stage import world

#: so tief (Einheiten) darf sich etwas berühren, ohne dass man es sieht
TOLERANCE = 0.35


class Boxes:
    """Alle Quader eines Modells als Kästen: Mitte, halbe Kanten, Knochen."""

    def __init__(self, model: Model, hidden=()):
        self.model = model
        gone = set()

        def walk(b, off):
            off = off or b.name in hidden
            if off:
                gone.add(b.name)
            for c in b.children:
                walk(c, off)
        walk(model.root, False)
        self.names, mid, half, bone = [], [], [], []
        for b in model.bones.values():
            if b.name in gone:
                continue
            for c in b.cubes:
                self.names.append(b.name)
                mid.append([c.origin[i] + c.size[i] / 2 for i in range(3)])
                half.append([max(0.02, c.size[i] / 2 + c.inflate) for i in range(3)])
                bone.append(b.name)
        self.mid, self.half = np.array(mid), np.array(half)
        self.bone = np.array(bone)
        self.group = np.array([self._group(b) for b in self.bone])

    def _group(self, name: str) -> str:
        """Zu welchem Körperteil ein Knochen gehört (der nächste Knochen der Bewegung über ihm)."""
        b = self.model.bones[name]
        while b is not None:
            if b.name in GROUPS:
                return GROUPS[b.name]
            b = b.parent
        return "?"

    def place(self, pose) -> tuple[np.ndarray, np.ndarray]:
        tf = world(self.model, pose)
        r = np.stack([tf[b][0] for b in self.bone])
        p = np.stack([tf[b][1] for b in self.bone])
        return np.einsum("nij,nj->ni", r, self.mid) + p, r


GROUPS = {"hips": "torso", "belly": "torso", "chest": "torso", "neck": "head", "head": "head", "arm_r": "arm_r", "forearm_r": "fore_r", "hand_r": "hand_r",
          "weapon_r": "weapon_r", "arm_l": "arm_l", "forearm_l": "fore_l", "hand_l": "hand_l", "weapon_l": "weapon_l", "thigh_r": "leg_r", "shin_r": "leg_r",
          "foot_r": "leg_r", "thigh_l": "leg_l", "shin_l": "leg_l", "foot_l": "leg_l", "shoulder_r": "shoulder_r", "shoulder_l": "shoulder_l",
          "skirt_f": "skirt", "skirt_f2": "skirt", "skirt_b": "skirt", "skirt_b2": "skirt", "tasset_r": "skirt", "tasset_l": "skirt"}


def contact(ca, ra, ha, cb, rb, hb):
    """Kästen a[i] gegen b[i]: (Tiefe, Richtung), Tiefe ≤ 0: sie berühren sich nicht. Richtung: dahin müsste a."""
    n = len(ca)
    d = ca - cb
    axes = [ra[:, :, i] for i in range(3)] + [rb[:, :, i] for i in range(3)]
    for i in range(3):
        for j in range(3):
            axes.append(np.cross(ra[:, :, i], rb[:, :, j]))
    best = np.full(n, 1e9)
    way = np.zeros((n, 3))
    for ax in axes:
        ln = np.linalg.norm(ax, axis=1)
        ok = ln > 1e-4
        u = np.where(ok[:, None], ax / np.maximum(ln, 1e-9)[:, None], 0.0)
        ea = np.abs(np.einsum("nij,ni->nj", ra, u)) * ha
        eb = np.abs(np.einsum("nij,ni->nj", rb, u)) * hb
        s = np.einsum("ni,ni->n", d, u)
        pen = ea.sum(1) + eb.sum(1) - np.abs(s)
        pen = np.where(ok, pen, 1e9)
        take = pen < best
        best = np.where(take, pen, best)
        way = np.where(take[:, None], u * np.where(s >= 0, 1.0, -1.0)[:, None], way)
    return best, way


#: was sich nicht durchdringen darf: Waffe → Körperteile (die eigene Hand hält sie, der eigene Unterarm liegt daran an)
AGAINST = {
    "weapon_r": ("torso", "head", "leg_r", "leg_l", "arm_l", "arm_r", "shoulder_l", "shoulder_r", "fore_l", "skirt"),
    "weapon_l": ("torso", "head", "leg_r", "leg_l", "arm_r", "arm_l", "shoulder_l", "shoulder_r", "fore_r", "skirt"),
}


class Probe:
    """Misst die Durchdringung einer Haltung. ``coarse``: ohne kleine Zierteile (schneller, zum Ausweichen)."""

    def __init__(self, model: Model, hidden=(), soft=("skirt",), coarse: bool = False, shield: bool = False):
        self.boxes = Boxes(model, hidden)
        b = self.boxes
        vol = np.prod(b.half * 2, axis=1)
        self.rad = np.linalg.norm(b.half, axis=1)
        keep_w = vol > (0.10 if coarse else 0.0)
        keep_b = vol > (2.2 if coarse else 0.4)
        self.sets = {w: (np.where((b.group == w) & keep_w)[0], np.where(np.isin(b.group, parts + (("weapon_l",) if shield and w == "weapon_r" else ())) & keep_b)[0])
                     for w, parts in AGAINST.items()}
        self.soft = soft

    def measure(self, pose, both: bool = False, ground: float | None = None) -> dict:
        """Waffe → (Tiefe, Richtung, Körperteil, Teil der Waffe, Ort) der schlimmsten Stelle. ``ground``: so weit darf sie in den Boden."""
        b = self.boxes
        c, r = b.place(pose)
        out = {}
        for w, (iw, ib) in self.sets.items():
            if not len(iw):
                continue
            best = (0.0, None, "", "", None)
            if len(ib):
                dist = np.linalg.norm(c[iw][:, None] - c[ib][None], axis=2)
                i, j = np.where(dist < self.rad[iw][:, None] + self.rad[ib][None])
                if both:                                                              # beide Hände am selben Schaft: beide Unterarme liegen daran
                    keep = ~np.isin(b.group[ib[j]], ("fore_l", "fore_r"))
                    i, j = i[keep], j[keep]
                if len(i):
                    a, q = iw[i], ib[j]
                    pen, way = contact(c[a], r[a], b.half[a], c[q], r[q], b.half[q])
                    score = np.where(np.isin(b.group[q], self.soft), pen * 0.35, pen)
                    k = int(np.argmax(score))
                    if score[k] > 0:
                        best = (float(score[k]), way[k], str(b.group[q[k]]), b.names[a[k]], touch(c[a[k]], r[a[k]], b.half[a[k]], c[q[k]], r[q[k]], b.half[q[k]]))
            if ground is not None:
                low = c[iw, 1] + (np.abs(r[iw, 1, :]) * b.half[iw]).sum(1) - GROUND_Y
                k = int(np.argmax(low))
                if low[k] - ground > best[0]:
                    corner = c[iw[k]] + r[iw[k]] @ (b.half[iw[k]] * np.sign(r[iw[k], 1, :]))
                    best = (float(low[k] - ground), np.array([0.0, -1.0, 0.0]), "boden", b.names[iw[k]], corner)
            if best[1] is not None:
                out[w] = best
        return out


GROUND_Y = 24.0


def touch(ca, ra, ha, cb, rb, hb) -> np.ndarray:
    """Ungefähr die Stelle, an der sich zwei Kästen durchdringen: der Punkt auf der längsten Achse von a, der b am nächsten liegt."""
    k = int(np.argmax(ha))
    t = np.linspace(-1, 1, 13)[:, None] * ha[k]
    pts = ca + t * ra[:, k]
    lo = (pts - cb) @ rb
    d = np.linalg.norm(np.maximum(np.abs(lo) - hb, 0), axis=1) + 0.02 * np.linalg.norm(lo, axis=1)
    return pts[int(np.argmin(d))]


# =============================================================================================
# Ausweichen
# =============================================================================================

def _turn(w: np.ndarray) -> np.ndarray:
    """Drehvektor (Bogenmaß) → Drehmatrix."""
    a = float(np.linalg.norm(w))
    if a < 1e-9:
        return np.eye(3)
    x, y, z = w / a
    c, s, k = np.cos(a), np.sin(a), 1 - np.cos(a)
    return np.array([[c + x * x * k, x * y * k - z * s, x * z * k + y * s], [y * x * k + z * s, c + y * y * k, y * z * k - x * s],
                     [z * x * k - y * s, z * y * k + x * s, c + z * z * k]])


def clear(clip, states: list, pose_of, probe: Probe, ground: float | None = 0.15, tolerance: float = 0.22, rounds: int = 11, hides=()) -> tuple[list, float]:
    """
    Räumt die Waffen aus dem Körper: je Bild ein Versatz des Griffs und eine kleine Drehung der Waffe um die Faust, über die Zeit geglättet.
    ``pose_of(state)`` rechnet eine Haltung aus. Gibt die neuen Zustände und die schlimmste verbliebene Tiefe zurück.
    """
    from .rig import matrix, quat
    n = len(states)
    move = {w: np.zeros((n, 6)) for w in ("weapon_r", "weapon_l")}
    keys = {"weapon_r": ("rh", "rq"), "weapon_l": ("lh", "lq")}

    def applied(f: int):
        s = states[f].copy()
        for w, (h, q) in keys.items():
            c = move[w][f]
            if not c.any():
                continue
            s[h] = s[h] + c[:3]
            s[q] = quat(_turn(c[3:]) @ matrix(s[q]))
        return s

    def shown(w: str, f: int) -> bool:
        return not any(f / 2.0 >= t0 and f / 2.0 < t1 and (bone in ("shield", "shield_c") and w == "weapon_l" or bone not in ("shield", "shield_c") and w == "weapon_r")
                       for t0, t1, bone in hides)

    active = np.ones(n, dtype=bool)
    worst = 0.0
    for turn_ in range(rounds):
        worst = 0.0
        hot = np.zeros(n, dtype=bool)
        for f in range(n):
            if not active[f]:
                continue
            if turn_ == 0 and f > 0:                                                  # wie im vorigen Bild anfangen: so weicht sie immer nach derselben Seite aus
                for w in move:
                    move[w][f] = move[w][f - 1] * 0.86
            both = float(states[f]["lhold"][0]) > 0.5
            first = None
            for step in range(9):
                res = probe.measure(pose_of(applied(f)), both, ground)
                res = {w: h for w, h in res.items() if shown(w, f) and not (w == "weapon_l" and both)}
                deep = max((h[0] for h in res.values()), default=0.0)
                first = deep if first is None else first
                if deep <= tolerance * (0.6 if turn_ < rounds - 1 else 1.0):
                    break
                for w, (depth, way, part, _, at) in res.items():
                    if depth <= tolerance * 0.5:
                        continue
                    if w == "weapon_r" and part in ("fore_l", "weapon_l", "arm_l") and not both:       # der andere Arm weicht mit aus
                        move["weapon_l"][f][:3] -= way * depth * 0.6
                        depth *= 0.55
                    if w == "weapon_l" and part in ("fore_r", "arm_r"):
                        move["weapon_r"][f][:3] -= way * depth * 0.4
                        depth *= 0.7
                    grip = states[f][keys[w][0]] + move[w][f][:3]
                    lever = at - grip
                    l2 = float(lever @ lever)
                    share = l2 / (l2 + 45.0)
                    d = depth * 1.08 + 0.04
                    move[w][f][:3] += way * d * (1 - share)
                    if l2 > 1.0:
                        move[w][f][3:] += np.cross(lever, way) / l2 * d * share
            hot[f] = first > tolerance
            worst = max(worst, first)
        if not hot.any():
            break
        # glätten: weiche Übergänge, an den Enden einer Folge bleibt der Anschluss zur Grundhaltung
        for w in move:
            v = move[w]
            if not v.any():
                continue
            k = np.exp(-0.5 * (np.arange(-4, 5) / (1.5 if turn_ < rounds * 0.5 else 1.0 if turn_ < rounds - 2 else 0.6)) ** 2)
            k /= k.sum()
            pad = np.concatenate([v[-4:], v, v[:4]]) if clip.loop else np.concatenate([np.repeat(v[:1], 4, 0), v, np.repeat(v[-1:], 4, 0)])
            move[w] = np.stack([np.convolve(pad[:, j], k, "valid") for j in range(6)], axis=1)
        near = np.convolve(hot.astype(float), np.ones(11), "same") > 0
        active = near if not clip.loop else near | (np.convolve(np.roll(hot, 6).astype(float), np.ones(11), "same") > 0) | (np.convolve(np.roll(hot, -6).astype(float), np.ones(11), "same") > 0)
    return [applied(f) for f in range(n)], worst


def report(name: str, only=()):
    from . import export
    m = export.model(name)
    mod = export.module(name)
    probes = {broken: Probe(m, mod.WHOLE if broken else mod.BROKEN) for broken in (False, True)}
    total = bad = 0
    rows = []
    for clip in export.clips(name):
        if only and clip.name not in only:
            continue
        second = clip.name.endswith("2") or clip.name in SECOND.get(name, ())
        pr = probes[second]
        worst = (0.0, None, 0)
        n = 0
        hides = getattr(clip, "hide", [])
        states = clip.states()
        for f, pose in enumerate(clip.poses()):
            pose = {k: v for k, v in pose.items() if k != "_world"}
            total += 1
            res = pr.measure(pose, float(states[f]["lhold"][0]) > 0.5)
            t = f / 2.0
            for w, hit in res.items():
                if any(h[2] in w or t >= h[0] and t < h[1] for h in hides):
                    continue
                if hit[0] > TOLERANCE:
                    n += w == "weapon_r" or "weapon_r" not in res or res["weapon_r"][0] <= TOLERANCE
                    if hit[0] > worst[0]:
                        worst = (hit[0], (w, hit[2], hit[3]), t)
        bad += n
        if n:
            rows.append((worst[0], f"  {clip.name:14s} {n:4d} Bilder, schlimmstens {worst[0]:.1f} bei {worst[2]:.1f}: {worst[1]}"))
    for _, r in sorted(rows, reverse=True):
        print(r)
    print(f"{name}: {bad} von {total} Bildern mit Durchdringung über {TOLERANCE}")
    return bad


SECOND = {
    "harald": ("dreischlag", "wirbel", "sprung", "erdspalter"), "morwen": ("reigen", "federsturm", "sensenwurf", "rueckschnitt"),
    "kasimir": ("zwilling", "kreuzsprung", "sonnenrad"), "ansgar": ("klingentanz", "pfeilschritt"),
}


if __name__ == "__main__":
    report(sys.argv[1], sys.argv[2:])

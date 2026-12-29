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
    """Misst die Durchdringung einer Haltung."""

    def __init__(self, model: Model, hidden=(), two_handed=lambda pose: False, soft=("skirt",)):
        self.boxes = Boxes(model, hidden)
        b = self.boxes
        self.rad = np.linalg.norm(b.half, axis=1)
        self.sets = {w: (np.where(b.group == w)[0], np.where(np.isin(b.group, parts))[0]) for w, parts in AGAINST.items()}
        self.fore = {"weapon_r": "fore_r", "weapon_l": "fore_l"}
        self.soft = soft

    def measure(self, pose, both: bool = False) -> dict:
        """Waffe → (Tiefe, Richtung, Körperteil, Teil der Waffe) der schlimmsten Stelle."""
        b = self.boxes
        c, r = b.place(pose)
        out = {}
        for w, (iw, ib) in self.sets.items():
            if not len(iw) or not len(ib):
                continue
            dist = np.linalg.norm(c[iw][:, None] - c[ib][None], axis=2)
            i, j = np.where(dist < self.rad[iw][:, None] + self.rad[ib][None])
            if both:                                                                  # beide Hände am selben Schaft: beide Unterarme liegen daran
                keep = ~np.isin(b.group[ib[j]], ("fore_l", "fore_r"))
                i, j = i[keep], j[keep]
            if not len(i):
                continue
            a, q = iw[i], ib[j]
            pen, way = contact(c[a], r[a], b.half[a], c[q], r[q], b.half[q])
            soft = np.isin(b.group[q], self.soft)
            score = np.where(soft, pen * 0.35, pen)
            k = int(np.argmax(score))
            if score[k] > 0:
                out[w] = (float(score[k]), way[k], b.group[q[k]], b.names[a[k]], float(c[a[k]] @ np.array([0, 1, 0])))
        return out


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
            res = pr.measure(pose, both=float(states[f]["lhold"][0]) > 0.5)
            t = f / 2.0
            for w, hit in res.items():
                if any(h[2] in w or t >= h[0] and t < h[1] for h in hides):
                    continue
                if hit[0] > TOLERANCE:
                    n += 1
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

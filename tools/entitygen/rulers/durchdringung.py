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
    "weapon_r": ("torso", "head", "leg_r", "leg_l", "arm_l", "arm_r", "shoulder_l", "shoulder_r", "fore_l", "hand_l", "skirt", "weapon_l"),
    "weapon_l": ("torso", "head", "leg_r", "leg_l", "arm_r", "arm_l", "shoulder_l", "shoulder_r", "fore_r", "hand_r", "skirt"),
    "hand_r": ("torso", "head", "leg_r", "leg_l"),
    "hand_l": ("torso", "head", "leg_r", "leg_l"),
}
#: so viel tiefer dürfen diese Teile ineinander (Stoff gibt nach, eine Faust liegt auch einmal an)
GIVE = {"skirt": 0.9, "hand": 0.35}


class Probe:
    """Misst die Durchdringung einer Haltung. ``coarse``: ohne kleine Zierteile (schneller)."""

    def __init__(self, model: Model, hidden=(), coarse: bool = False, loose=()):
        """``loose``: was frei schwingt (Umhang, Haar, Bart) und deshalb selbst ausweicht."""
        self.boxes = Boxes(model, tuple(hidden) + tuple(loose))
        b = self.boxes
        vol = np.prod(b.half * 2, axis=1)
        self.rad = np.linalg.norm(b.half, axis=1)
        keep_w = vol > (0.10 if coarse else 0.0)
        keep_b = vol > (2.2 if coarse else 0.4)
        self.sets = {w: (np.where((b.group == w) & (keep_w if w.startswith("weapon") else vol > 4.0))[0],
                         np.where(np.isin(b.group, parts) & (keep_b if w.startswith("weapon") else vol > 6.0))[0])
                     for w, parts in AGAINST.items()}
        self.give = np.array([GIVE.get(g, 0.0) for g in b.group])

    def contacts(self, pose, both: bool = False, ground: float | None = None, most: int = 5) -> list:
        """Alle Stellen, an denen etwas ineinandersteckt: (Waffe oder Faust, Tiefe, Richtung hinaus, Körperteil, Ort); je Körperteil die ``most`` tiefsten."""
        b = self.boxes
        c, r = b.place(pose)
        out = []
        for w, (iw, ib) in self.sets.items():
            if both and w in ("weapon_l", "hand_l") or not len(iw):                      # die linke Faust liegt am Schaft der rechten Waffe
                continue
            if len(ib):
                d2 = ((c[iw][:, None] - c[ib][None]) ** 2).sum(axis=2)
                i, j = np.where(d2 < (self.rad[iw][:, None] + self.rad[ib][None]) ** 2)
                if both:                                                              # beide Hände am selben Schaft: beide Unterarme liegen daran
                    keep = ~np.isin(b.group[ib[j]], ("fore_l", "fore_r", "hand_l", "hand_r", "weapon_l"))
                    i, j = i[keep], j[keep]
                if len(i):
                    a, q = iw[i], ib[j]
                    pen, way = contact(c[a], r[a], b.half[a], c[q], r[q], b.half[q])
                    pen = pen - self.give[q] - GIVE.get(w[:4], 0.0)
                    hit = np.where(pen > 0.02)[0]
                    if len(hit):
                        hit = hit[np.argsort(-pen[hit])]
                        seen: dict = {}
                        for k in hit:
                            g = str(b.group[q[k]])
                            if seen.get(g, 0) >= most:
                                continue
                            seen[g] = seen.get(g, 0) + 1
                            out.append((w, float(pen[k]), way[k], g, touch(c[a[k]], r[a[k]], b.half[a[k]], c[q[k]], r[q[k]], b.half[q[k]])))
            if ground is not None and w.startswith("weapon"):
                low = c[iw, 1] + (np.abs(r[iw, 1, :]) * b.half[iw]).sum(1) - GROUND_Y - ground
                k = int(np.argmax(low))
                if low[k] > 0.02:
                    out.append((w, float(low[k]), np.array([0.0, -1.0, 0.0]), "boden", c[iw[k]] + r[iw[k]] @ (b.half[iw[k]] * np.sign(r[iw[k], 1, :]))))
        return out

    def measure(self, pose, both: bool = False, ground: float | None = None) -> dict:
        """Waffe → (Tiefe, Richtung, Körperteil, Ort) der schlimmsten Stelle. ``ground``: so weit darf sie in den Boden."""
        out: dict = {}
        for w, depth, way, part, at in self.contacts(pose, both, ground):
            if depth > out.get(w, (0.0,))[0]:
                out[w] = (depth, way, part, at)
        return out


GROUND_Y = 24.0


def of(name: str, model: Model, broken: bool) -> Probe:
    """Die Prüfung für einen der vier Herrscher in einer der beiden Phasen."""
    from . import cloth, export
    mod = export.module(name)
    loose = [b for c in cloth.CHAINS[name] for b in c.bones]
    if name in export.LESSER:                                     # gerechnet wird mit allen Rüstungen zugleich; Haar, Bart und Helmschmuck geben nach
        loose += [b for b in model.bones if b.startswith(("hair_", "beard_"))] + list(mod.LOOSE)
    return Probe(model, mod.WHOLE if broken else mod.BROKEN, loose=loose)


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

#: eine Drehung zählt so viel wie ein Versatz in diesem Abstand (Einheiten)
LEVER = 10.0
KEYS = {"weapon_r": ("rh", "rq", 0), "weapon_l": ("lh", "lq", 6)}


def _turn(w: np.ndarray) -> np.ndarray:
    """Drehvektor (Bogenmaß) → Drehmatrix."""
    a = float(np.linalg.norm(w))
    if a < 1e-9:
        return np.eye(3)
    x, y, z = w / a
    c, s, k = np.cos(a), np.sin(a), 1 - np.cos(a)
    return np.array([[c + x * x * k, x * y * k - z * s, x * z * k + y * s], [y * x * k + z * s, c + y * y * k, y * z * k - x * s],
                     [z * x * k - y * s, z * y * k + x * s, c + z * z * k]])


def _stiffness(n: int, loop: bool, own: float = 0.03, first: float = 1.0, second: float = 8.0):
    """Was ein Ausweichen kostet: sein Betrag, sein Tempo, sein Ruck (je Kanal gleich)."""
    import scipy.sparse as sp

    rows = [sp.identity(n) * own]
    if n > 2:
        i = np.arange(n)
        if loop:
            one = sp.csr_matrix((np.concatenate([-np.ones(n), np.ones(n)]), (np.concatenate([i, i]), np.concatenate([i, (i + 1) % n]))), (n, n))
            two = sp.csr_matrix((np.concatenate([np.ones(n), -2 * np.ones(n), np.ones(n)]), (np.concatenate([i, i, i]), np.concatenate([(i - 1) % n, i, (i + 1) % n]))), (n, n))
        else:
            one = sp.diags([-np.ones(n - 1), np.ones(n - 1)], [0, 1], (n - 1, n))
            two = sp.diags([np.ones(n - 2), -2 * np.ones(n - 2), np.ones(n - 2)], [0, 1, 2], (n - 2, n))
            ends = np.zeros(n)
            ends[[0, 1, -2, -1]] = 2.0                                               # am Anfang und am Ende schließt die Grundhaltung an
            rows.append(sp.diags(ends))
        rows += [one.T @ one * first, two.T @ two * second]
    return sp.kron(sum(rows), sp.identity(12)).tocsc()


def _jumps(x: np.ndarray, loop: bool) -> np.ndarray:
    return np.diff(np.concatenate([x, x[:1]]) if loop else x, axis=0)


def _left(bone: str) -> bool:
    """Gehört dieser verborgene Knochen zur linken Hand?"""
    return bone in ("shield", "shield_c") or bone.endswith("_l")


def clear(clip, states: list, pose_of, probe: Probe, ground: float = 0.15, tolerance: float = 0.28, rounds: int = 42, hides=(), log=None) -> tuple[list, float]:
    """
    Räumt die Waffen aus dem Körper. Gesucht ist für jedes Bild ein Versatz der Fäuste und eine kleine Drehung der Waffen, so klein und so
    weich über die Zeit wie möglich, bei dem nichts mehr durcheinandergeht: Jede Berührung sagt, in welche Richtung und wie weit es frei
    wäre (eine Halbebene), das Ganze ist dann ein kleines Ausgleichsproblem über alle Bilder zugleich. Wo sich die Richtungen
    widersprechen (die Waffe steckt mitten drin), probiert :func:`kick` ganze Auswege durch.

    ``pose_of(state)`` rechnet eine Haltung aus. Gibt die neuen Zustände und die schlimmste verbliebene Tiefe zurück.
    """
    import scipy.sparse as sp
    from scipy.sparse.linalg import splu

    from .rig import matrix, quat
    n = len(states)
    x = np.zeros((n, 12))
    both = np.array([float(s["lhold"][0]) > 0.5 for s in states])

    def applied(f: int, v: np.ndarray):
        if not v.any():
            return states[f]
        s = states[f].copy()
        for h, q, o in KEYS.values():
            c = v[o:o + 6]
            if c.any():
                s[h] = s[h] + c[:3]
                s[q] = quat(_turn(c[3:] / LEVER) @ matrix(s[q]))
        return s

    shown = [{w: not any(f / 2.0 >= t0 and f / 2.0 < t1 and _left(bone) == (w == "weapon_l") for t0, t1, bone in hides) for w in KEYS} for f in range(n)]

    def look(f: int, v: np.ndarray) -> list:
        """Alle Berührungen dieses Bildes als Halbebenen: (Tiefe, Richtung in den zwölf Zahlen, Waffe)."""
        s = applied(f, v)
        out = []
        for w, depth, way, part, at in probe.contacts(pose_of(s), bool(both[f]), ground):
            if not shown[f][w[:6] + w[-2:] if w.startswith("weapon") else "weapon" + w[-2:]]:
                continue
            g = np.zeros(12)
            side = "weapon" + w[-2:]
            h, _, o = KEYS[side]
            lever = at - s[h]
            if w.startswith("weapon"):
                g[o:o + 3] = way
                g[o + 3:o + 6] = np.cross(lever, way) / LEVER
            else:                                                                     # der Unterarm oder die Faust selbst: sie gehen mit dem Griff
                g[o:o + 3] = way * 0.8
            other = {"fore_l": 6, "arm_l": 6, "hand_l": 6, "weapon_l": 6, "fore_r": 0, "arm_r": 0, "hand_r": 0, "weapon_r": 0}.get(part)
            if other is not None and other != o and not both[f]:                       # der andere Arm weicht mit aus
                g[other:other + 3] -= way * (0.35 if part.startswith("arm") else 0.8)
                if part.startswith("weapon"):
                    g[other + 3:other + 6] -= np.cross(at - s["lh" if other else "rh"], way) / LEVER
            if both[f]:
                g[6:] = 0
            out.append((depth, g, w))
        return out

    def deepest(hits) -> float:
        return max((h[0] for h in hits), default=0.0)

    stiff = _stiffness(n, clip.loop)
    known: list[list] = [[] for _ in range(n)]                                      # Halbebenen je Bild: (Richtung, Mindestwert, Alter)
    hits = [look(f, x[f]) for f in range(n)]
    best, best_cost, best_deep = x.copy(), 1e18, 0.0
    stuck, last = 0, 1e18
    rng = np.random.default_rng(11)
    for turn_ in range(rounds):
        deep = np.array([deepest(h) for h in hits])
        over = np.maximum(0.0, deep - tolerance)
        cost = float((over ** 2).sum() * 40 + over.max() * 4 + 0.02 * (x ** 2).sum() + 1.6 * (_jumps(x, clip.loop) ** 2).sum())
        if cost < best_cost - 1e-9:
            best, best_cost, best_deep = x.copy(), cost, float(deep.max(initial=0.0))
        if log is not None:
            log.append((float(deep.max(initial=0.0)), int((over > 0).sum())))
        if deep.max(initial=0.0) <= tolerance:
            break
        stuck = stuck + 1 if cost > last * 0.90 else 0
        last = min(last, cost)
        if stuck >= 4 and turn_ < rounds - 5:
            f0 = int(np.argmax(deep))
            x, f_a, f_b = kick(x, f0, deep, hits, look, deepest, tolerance, clip.loop, rng, both)
            for f in range(f_a, f_b):
                known[f % n] = []
                hits[f % n] = look(f % n, x[f % n])
            stuck, last = 0, 1e18
            continue
        gi, gj, gv, rhs = [], [], [], []
        row = 0
        for f in range(n):
            known[f] = [(g, least, age + 1) for g, least, age in known[f] if age < 5]
            known[f] += [(g, float(g @ x[f]) + depth + 0.16, 0) for depth, g, _ in hits[f] if depth > 0.06]
            for g, least, age in known[f]:
                if float(g @ x[f]) >= least + 0.05 and age > 0:
                    continue
                k = np.nonzero(g)[0]
                w = 5.5 * 0.72 ** age / max(1.0, len(known[f]) / 3.0) ** 0.5            # viele Berührungen in einem Bild zählen nicht vielfach
                gi += [row] * len(k)
                gj += list(f * 12 + k)
                gv += list(g[k] * w)
                rhs.append(least * w)
                row += 1
        if not row:
            break
        G = sp.csr_matrix((gv, (gi, gj)), (row, n * 12))
        sol = splu((stiff + G.T @ G).tocsc()).solve(G.T @ np.array(rhs)).reshape(n, 12)
        step = sol - x
        size = np.abs(step).max(axis=1, keepdims=True)
        new = x + step * np.minimum(1.0, 2.4 / np.maximum(size, 1e-9))
        for f in range(n):
            if hits[f] or np.abs(new[f] - x[f]).max() > 0.02:
                hits[f] = look(f, new[f])
        x = new
    return [applied(f, best[f]) for f in range(n)], best_deep


def kick(x, f0, deep, hits, look, deepest, tolerance, loop, rng, both):
    """Ein Ausweg: Um das Bild ``f0`` herum wird die Waffe als Ganzes nach vielen Seiten versetzt und gedreht; der beste Weg bleibt."""
    n = len(x)
    a = b = f0
    while b - a < n - 1 and deep[(a - 1) % n if loop else max(0, a - 1)] > tolerance and (loop or a > 0):
        a -= 1
    while b - a < n - 1 and deep[(b + 1) % n if loop else min(n - 1, b + 1)] > tolerance and (loop or b < n - 1):
        b += 1
    ramp = 7
    lo, hi = a - ramp, b + ramp + 1
    if not loop:
        lo, hi = max(0, lo), min(n, hi)
    elif hi - lo > n:
        lo, hi = 0, n
    fs = np.arange(lo, hi)
    shape = np.clip(np.minimum((fs - lo + 1) / (ramp + 1.0), (hi - fs) / (ramp + 1.0)), 0, 1)
    shape = shape * shape * (3 - 2 * shape) if not (loop and hi - lo >= n) else np.ones(len(fs))
    sample = np.unique(np.linspace(max(lo, a - 2) if not loop else a - 2, min(hi - 1, b + 2) if not loop else b + 2, min(8, b - a + 5)).round().astype(int))
    off = 0
    worst = max(hits[f0], key=lambda h: h[0], default=None)
    if worst is not None and worst[2].endswith("_l") and not both[f0]:
        off = 6
    tries = [np.zeros(12)]
    for size in (1.6, 3.4):
        for k in range(6):
            for sign in (-1, 1):
                d = np.zeros(12)
                d[off + k] = sign * size
                tries.append(d)
    for i in range(24):
        d = np.zeros(12)
        d[off:off + 6] = rng.normal(0, 1.3 if i < 10 else 2.6, 6)
        tries.append(d)

    def cost(d):
        c = 0.0
        for f in sample:
            i = f % n
            j = int(np.argmin(np.abs(fs - f)))
            v = max(0.0, deepest(look(i, x[i] + d * shape[j])) - tolerance)
            c += v * v
        return c / len(sample) + 0.03 * float(d @ d)
    vals = [cost(d) for d in tries]
    order = np.argsort(vals)
    base, val = tries[order[0]], vals[order[0]]
    for scale in (1.6, 0.8, 0.5):                                                    # von dort aus noch ein wenig weitersuchen
        for _ in range(7):
            d = base.copy()
            d[off:off + 6] += rng.normal(0, scale, 6)
            v = cost(d)
            if v < val:
                base, val = d, v
    x = x.copy()
    for j, f in enumerate(fs):
        x[f % n] = x[f % n] + base * shape[j]
    return x, lo, hi


def report(name: str, only=()):
    from . import export
    m = export.model(name)
    mod = export.module(name)
    probes = {broken: of(name, m, broken) for broken in (False, True)}
    total = bad = 0
    rows = []
    for clip in export.clips(name):
        if only and clip.name not in only:
            continue
        second = export.second(name, clip.name)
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
            res = {w: h for w, h in res.items() if not any(t >= t0 and t < t1 and _left(bone) == w.endswith("_l") for t0, t1, bone in hides)}
            n += any(h[0] > TOLERANCE for h in res.values())
            for w, hit in res.items():
                if hit[0] > max(TOLERANCE, worst[0]):
                    worst = (hit[0], (w, hit[2]), t)
        bad += n
        if n:
            rows.append((worst[0], f"  {clip.name:14s} {n:4d} Bilder, schlimmstens {worst[0]:.1f} bei {worst[2]:.1f}: {worst[1]}"))
    for _, r in sorted(rows, reverse=True):
        print(r)
    print(f"{name}: {bad} von {total} Bildern mit Durchdringung über {TOLERANCE}")
    return bad


if __name__ == "__main__":
    report(sys.argv[1], sys.argv[2:])

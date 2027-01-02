"""
Formen für die Küche (seit 2.0 Vorschau 9): Jede Speise ist ein kleiner Körper aus Kugeln, Kapseln, Drehkörpern und Platten, beschrieben durch ihren Abstand
zur Oberfläche. Daraus entstehen das 3D-Modell für Hand und Tisch (voxel.py) und das feine Bild fürs Inventar (bild.py) – beide aus derselben Form.

Maße in Bildpunkten eines Blocks (1/16): x nach rechts, y nach oben, z zum Betrachter; ein Gericht steht um (8, 0, 8) auf y = 0.
"""
from __future__ import annotations

import math
from typing import Callable, Sequence

import numpy as np

V = np.ndarray
Sdf = Callable[[V], V]


def _v(a) -> V:
    return np.asarray(a, dtype=np.float32)


# ------------------------------------------------------------------ Grundkörper (alle geben den Abstand zur Oberfläche, innen negativ)

def kugel(m, r: float) -> Sdf:
    m = _v(m)
    return lambda p: np.linalg.norm(p - m, axis=-1) - r


def ei(m, r: Sequence[float]) -> Sdf:
    """Ellipsoid mit den Halbachsen r = (x, y, z)."""
    m, r = _v(m), _v(r)

    def f(p: V) -> V:
        q = (p - m) / r
        k0 = np.linalg.norm(q, axis=-1)
        k1 = np.linalg.norm(q / r, axis=-1)
        return np.where(k1 < 1e-6, -float(r.min()), k0 * (k0 - 1.0) / np.maximum(k1, 1e-6))
    return f


def kasten(m, h: Sequence[float], rund: float = 0.0) -> Sdf:
    """Quader um m mit den halben Kantenlängen h, Kanten mit {@code rund} gerundet."""
    m, h = _v(m), _v(h) - rund

    def f(p: V) -> V:
        q = np.abs(p - m) - h
        return np.linalg.norm(np.maximum(q, 0.0), axis=-1) + np.minimum(q.max(axis=-1), 0.0) - rund
    return f


def walze(m, r: float, h: float, rund: float = 0.0) -> Sdf:
    """Stehender Zylinder: Mitte m, Halbmesser r, halbe Höhe h."""
    m = _v(m)

    def f(p: V) -> V:
        q = p - m
        dx = np.hypot(q[..., 0], q[..., 2]) - (r - rund)
        dy = np.abs(q[..., 1]) - (h - rund)
        return np.minimum(np.maximum(dx, dy), 0.0) + np.hypot(np.maximum(dx, 0.0), np.maximum(dy, 0.0)) - rund
    return f


def kapsel(a, b, r1: float, r2: float | None = None) -> Sdf:
    """Stab mit runden Enden von a nach b; am Ende b mit dem Halbmesser r2."""
    a, b = _v(a), _v(b)
    r2 = r1 if r2 is None else r2
    ab = b - a
    n = float(ab @ ab) or 1e-9

    def f(p: V) -> V:
        t = np.clip((p - a) @ ab / n, 0.0, 1.0)
        return np.linalg.norm(p - a - t[..., None] * ab, axis=-1) - (r1 + (r2 - r1) * t)
    return f


def strang(punkte: Sequence[Sequence[float]], r: float, r2: float | None = None) -> Sdf:
    """Ein gebogener Strang durch die Punkte (Wurst, Nudel, Henkel)."""
    n = len(punkte) - 1
    r2 = r if r2 is None else r2
    return vereint(*[kapsel(punkte[i], punkte[i + 1], r + (r2 - r) * i / n, r + (r2 - r) * (i + 1) / n) for i in range(n)])


def bogen(m, radius: float, von: float, bis: float, r: float, n: int = 10, achse: str = "y", hub: float = 0.0, r2: float | None = None) -> Sdf:
    """Kreisbogen (Grad) um m in der Ebene quer zur Achse, der dabei um {@code hub} steigt."""
    pts = []
    for i in range(n + 1):
        t = i / n
        w = math.radians(von + (bis - von) * t)
        c, s = math.cos(w) * radius, math.sin(w) * radius
        d = hub * t
        pts.append((m[0] + c, m[1] + d, m[2] + s) if achse == "y" else (m[0] + c, m[1] + s, m[2] + d) if achse == "z" else (m[0] + d, m[1] + s, m[2] + c))
    return strang(pts, r, r2)


def ring(m, radius: float, r: float, flach: float = 1.0) -> Sdf:
    """Liegender Ring (flach < 1: gedrückt)."""
    m = _v(m)

    def f(p: V) -> V:
        q = p - m
        return np.hypot(np.hypot(q[..., 0], q[..., 2]) - radius, q[..., 1] / flach) * min(1.0, flach) - r * min(1.0, flach)
    return f


def drehkoerper(m, profil: Sequence[tuple[float, float]], rund: float = 0.0) -> Sdf:
    """Drehkörper um die senkrechte Achse durch m: {@code profil} ist das Vieleck (Abstand von der Achse, Höhe), geschlossen."""
    m = _v(m)
    pts = np.asarray(profil, dtype=np.float32)
    nxt = np.roll(pts, -1, axis=0)

    def f(p: V) -> V:
        q = p - m
        x, y = np.hypot(q[..., 0], q[..., 2]), q[..., 1]
        d = np.full(x.shape, 1e9, np.float32)
        s = np.ones(x.shape, np.float32)
        for (ax, ay), (bx, by) in zip(pts, nxt):
            ex, ey = bx - ax, by - ay
            wx, wy = x - ax, y - ay
            t = np.clip((wx * ex + wy * ey) / max(ex * ex + ey * ey, 1e-9), 0.0, 1.0)
            d = np.minimum(d, (wx - ex * t) ** 2 + (wy - ey * t) ** 2)
            c1, c2, c3 = y >= ay, y < by, ex * wy > ey * wx
            s = np.where((c1 & c2 & c3) | (~c1 & ~c2 & ~c3), -s, s)
        return s * np.sqrt(d) - rund
    return f


def vieleck(m, punkte: Sequence[tuple[float, float]], h: float, rund: float = 0.0) -> Sdf:
    """Liegende Platte mit dem Umriss {@code punkte} (x, z um m), halbe Dicke h."""
    m = _v(m)
    pts = np.asarray(punkte, dtype=np.float32)
    nxt = np.roll(pts, -1, axis=0)

    def f(p: V) -> V:
        q = p - m
        x, y = q[..., 0], q[..., 2]
        d = np.full(x.shape, 1e9, np.float32)
        s = np.ones(x.shape, np.float32)
        for (ax, ay), (bx, by) in zip(pts, nxt):
            ex, ey = bx - ax, by - ay
            wx, wy = x - ax, y - ay
            t = np.clip((wx * ex + wy * ey) / max(ex * ex + ey * ey, 1e-9), 0.0, 1.0)
            d = np.minimum(d, (wx - ex * t) ** 2 + (wy - ey * t) ** 2)
            c1, c2, c3 = y >= ay, y < by, ex * wy > ey * wx
            s = np.where((c1 & c2 & c3) | (~c1 & ~c2 & ~c3), -s, s)
        a = s * np.sqrt(d) + rund
        b = np.abs(q[..., 1]) - h + rund
        return np.minimum(np.maximum(a, b), 0.0) + np.hypot(np.maximum(a, 0.0), np.maximum(b, 0.0)) - rund
    return f


# ------------------------------------------------------------------ Verknüpfen und Verformen

def vereint(*f: Sdf) -> Sdf:
    def g(p: V) -> V:
        d = f[0](p)
        for h in f[1:]:
            d = np.minimum(d, h(p))
        return d
    return g


def weich(k: float, *f: Sdf) -> Sdf:
    """Vereint mit weichem Übergang der Breite k."""
    def g(p: V) -> V:
        d = f[0](p)
        for h in f[1:]:
            e = h(p)
            t = np.maximum(k - np.abs(d - e), 0.0) / k
            d = np.minimum(d, e) - t * t * k * 0.25
        return d
    return g


def ohne(f: Sdf, *weg: Sdf) -> Sdf:
    def g(p: V) -> V:
        d = f(p)
        for h in weg:
            d = np.maximum(d, -h(p))
        return d
    return g


def schnitt(*f: Sdf) -> Sdf:
    def g(p: V) -> V:
        d = f[0](p)
        for h in f[1:]:
            d = np.maximum(d, h(p))
        return d
    return g


def halbraum(m, n) -> Sdf:
    """Alles auf der Seite von m, in die n NICHT zeigt."""
    m, n = _v(m), _v(n)
    n = n / np.linalg.norm(n)
    return lambda p: (p - m) @ n


def schale(f: Sdf, dick: float) -> Sdf:
    return lambda p: np.abs(f(p)) - dick


def dicker(f: Sdf, um: float) -> Sdf:
    return lambda p: f(p) - um


def _dreh(x: float, y: float, z: float) -> V:
    rx, ry, rz = (math.radians(w) for w in (x, y, z))
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    mx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    my = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    mz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return (my @ mx @ mz).astype(np.float32)


def gedreht(f: Sdf, um, x: float = 0.0, y: float = 0.0, z: float = 0.0) -> Sdf:
    """Dreht um den Punkt {@code um}: erst um z, dann um x, dann um y (Grad)."""
    um, r = _v(um), _dreh(x, y, z)
    return lambda p: f((p - um) @ r + um)       # (Zeilenvektoren: p·R ist die Umkehrung von R·p)


def geschoben(f: Sdf, um) -> Sdf:
    um = _v(um)
    return lambda p: f(p - um)


def skaliert(f: Sdf, um, s: float) -> Sdf:
    um = _v(um)
    return lambda p: f((p - um) / s + um) * s


# ------------------------------------------------------------------ Rauschen (überall gleich, ohne Zufall zur Laufzeit)

def _hash(ix: V, iy: V, iz: V, saat: int) -> V:
    h = (ix.astype(np.int64) * 374761393 + iy.astype(np.int64) * 668265263 + iz.astype(np.int64) * 2147483647 + saat * 1274126177) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF).astype(np.float32) / 65535.0


def rauschen(p: V, zelle: float = 1.0, saat: int = 0) -> V:
    """Weiches Rauschen 0 bis 1 im Raum."""
    q = p / zelle
    i = np.floor(q)
    t = q - i
    t = t * t * (3.0 - 2.0 * t)
    x, y, z = i[..., 0], i[..., 1], i[..., 2]
    s = np.zeros(x.shape, np.float32)
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                w = (t[..., 0] if dx else 1 - t[..., 0]) * (t[..., 1] if dy else 1 - t[..., 1]) * (t[..., 2] if dz else 1 - t[..., 2])
                s += w * _hash(x + dx, y + dy, z + dz, saat)
    return s


def huckelig(f: Sdf, hoehe: float, zelle: float, saat: int = 0) -> Sdf:
    """Eine unruhige Oberfläche (Kruste, Reis, Hackfleisch)."""
    return lambda p: f(p) - (rauschen(p, zelle, saat) - 0.5) * 2.0 * hoehe


def gewellt(f: Sdf, m, hoehe: float, wellen: float, achse: str = "um") -> Sdf:
    """Ein welliger Rand (Salat, Törtchenform): Wellen rings um die senkrechte Achse durch m."""
    m = _v(m)

    def g(p: V) -> V:
        q = p - m
        return f(p) - np.sin(np.arctan2(q[..., 2], q[..., 0]) * wellen) * hoehe
    return g
